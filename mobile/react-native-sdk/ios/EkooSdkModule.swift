import Foundation
import UIKit
import SwiftUI
import EkooSDK
import React

@objc(EkooSdkModule)
final class EkooSdkModule: NSObject {

	@objc
	static func requiresMainQueueSetup() -> Bool { false }

	@objc(configure:baseUrl:websiteId:apiKey:widgetVersion:)
	func configure(_ environment: String, baseUrl: String?, websiteId: String, apiKey: String?, widgetVersion: String?) {
		let resolved: EkooEnvironment
		if let baseUrl, !baseUrl.isEmpty {
			guard let url = URL(string: baseUrl) else { return }
			resolved = EkooEnvironment(baseUrl: url)
		} else {
			resolved = environment == "preproduction" ? .preproduction : .production
		}
		DispatchQueue.main.async {
			EkooSDK.configure(
				environment: resolved,
				websiteId: websiteId,
				apiKey: apiKey,
				widgetVersion: widgetVersion == "v5" ? .v5 : .v4
			)
		}
	}
}

@objc(EkooWidgetViewManager)
final class EkooWidgetViewManager: RCTViewManager {
	override static func requiresMainQueueSetup() -> Bool { true }
	override func view() -> UIView! { EkooWidgetContainerView(sticky: false) }
}

@objc(EkooStickyWidgetViewManager)
final class EkooStickyWidgetViewManager: RCTViewManager {
	override static func requiresMainQueueSetup() -> Bool { true }
	override func view() -> UIView! { EkooWidgetContainerView(sticky: true) }
}

/// Holds the SwiftUI widget. Its props come one by one: the widget is made once they have all come (on the next
/// turn of the main loop), and again only when one of them changes. Events read the handler of the moment.
final class EkooWidgetContainerView: UIView {
	@objc var productId: NSString = "" { didSet { scheduleUpdate() } }
	@objc var locale: NSString = "" { didSet { scheduleUpdate() } }
	@objc var variant: NSString = "default" { didSet { scheduleUpdate() } }
	@objc var options: NSString = "{}" { didSet { scheduleUpdate() } }
	@objc var onWidgetEvent: RCTDirectEventBlock?
	@objc var onContentSize: RCTDirectEventBlock?

	private let sticky: Bool
	private var host: UIHostingController<AnyView>?
	private var shown: Identity?
	private var updateScheduled = false
	private var reportedHeight: CGFloat = -1

	private struct Identity: Equatable {
		let productId: String
		let locale: String
		let variant: String
		let options: String
	}

	init(sticky: Bool) {
		self.sticky = sticky
		super.init(frame: .zero)
	}

	required init?(coder: NSCoder) {
		fatalError("init(coder:) has not been implemented")
	}

	private func scheduleUpdate() {
		guard !updateScheduled else { return }
		updateScheduled = true
		DispatchQueue.main.async { [weak self] in
			self?.updateScheduled = false
			self?.update()
		}
	}

	private func update() {
		let identity = Identity(productId: productId as String, locale: locale as String, variant: variant as String, options: options as String)
		guard identity != shown else { return }
		shown = identity
		// No product (or a reused row between two bindings): nothing drawn and no room taken, as on Android,
		// never the previous product's widget still on screen
		guard !identity.productId.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty, !identity.locale.isEmpty else {
			host?.view.removeFromSuperview()
			host = nil
			if !sticky { report(0) }
			return
		}
		let onEvent: EkooEventHandler = { [weak self] event in
			self?.onWidgetEvent?(EkooEventBody.make(event))
		}
		let root: AnyView
		if sticky {
			root = AnyView(EkooStickyWidget(productId: identity.productId, locale: identity.locale, variant: identity.variant, options: EkooOptionsParser.parse(identity.options), onEvent: onEvent))
		} else {
			root = AnyView(
				EkooMeasuredWidget(
					productId: identity.productId,
					locale: identity.locale,
					variant: identity.variant,
					options: EkooOptionsParser.parse(identity.options),
					onEvent: onEvent,
					onHeight: { [weak self] height in self?.report(height) }
				)
			)
		}
		if let host {
			host.rootView = root
		} else {
			let host = UIHostingController(rootView: root)
			host.view.backgroundColor = .clear
			host.view.frame = bounds
			host.view.autoresizingMask = [.flexibleWidth, .flexibleHeight]
			addSubview(host.view)
			self.host = host
		}
	}

	private func report(_ height: CGFloat) {
		guard abs(height - reportedHeight) >= 0.5 else { return }
		reportedHeight = height
		onContentSize?(["height": height])
	}
}

/// The in-page widget at its own height, from the top of the room it is given; it says its height on each change.
struct EkooMeasuredWidget: View {
	let productId: String
	let locale: String
	let variant: String
	let options: EkooWidgetOptions
	let onEvent: EkooEventHandler
	let onHeight: (CGFloat) -> Void

	var body: some View {
		EkooWidgetView(productId: productId, locale: locale, variant: variant, options: options, onEvent: onEvent)
			.fixedSize(horizontal: false, vertical: true)
			.background(
				GeometryReader { proxy in
					Color.clear.preference(key: EkooHeightKey.self, value: proxy.size.height)
				}
			)
			.onPreferenceChange(EkooHeightKey.self) { height in onHeight(height) }
			.frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
	}
}

struct EkooHeightKey: PreferenceKey {
	static var defaultValue: CGFloat { 0 }
	static func reduce(value: inout CGFloat, nextValue: () -> CGFloat) { value = max(value, nextValue()) }
}

enum EkooOptionsParser {
	static func parse(_ json: String) -> EkooWidgetOptions {
		guard let data = json.data(using: .utf8),
			  let map = (try? JSONSerialization.jsonObject(with: data)) as? [String: Any]
		else { return EkooWidgetOptions() }
		return EkooWidgetOptions(
			reviewId: map["reviewId"] as? String,
			autoplay: map["autoplay"] as? Bool ?? false,
			showTranscript: map["showTranscript"] as? Bool ?? false,
			alwaysOpen: map["alwaysOpen"] as? Bool ?? false,
			listPage: map["listPage"] as? Bool ?? false
		)
	}
}

enum EkooEventBody {
	static func make(_ event: EkooWidgetEvent) -> [String: Any] {
		var body: [String: Any] = [
			"type": event.type.rawValue,
			"widgetId": event.widgetId,
			"productId": event.productId,
		]
		if let v = event.productInternalId { body["productInternalId"] = v }
		if let v = event.reviewId { body["reviewId"] = v }
		if let v = event.reason { body["reason"] = v }
		if let v = event.milestone { body["milestone"] = v.statType }
		if let v = event.error { body["error"] = v.message }
		if let review = event.review {
			body["review"] = [
				"id": review.id,
				"name": review.name,
				"type": review.type,
				"locale": review.locale,
				"audioUrl": review.audioUrl,
				"reviewer": [
					"id": review.reviewer.id,
					"firstName": review.reviewer.firstName,
					"lastName": review.reviewer.lastName,
					"fullName": review.reviewer.fullName,
					"imageUrl": review.reviewer.imageUrl,
					"description": review.reviewer.description,
				],
			]
		}
		return body
	}
}
