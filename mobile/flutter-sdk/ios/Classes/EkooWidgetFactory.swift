import Flutter
import UIKit
import SwiftUI
import EkooSDK

/// `co.ekoo.sdk/widget`, the widget in the page, or `co.ekoo.sdk/sticky`, widget 5.0.0's floating bubble.
final class EkooWidgetFactory: NSObject, FlutterPlatformViewFactory {
	private let messenger: FlutterBinaryMessenger
	private let sticky: Bool

	init(messenger: FlutterBinaryMessenger, sticky: Bool) {
		self.messenger = messenger
		self.sticky = sticky
		super.init()
	}

	func create(withFrame frame: CGRect, viewIdentifier viewId: Int64, arguments args: Any?) -> FlutterPlatformView {
		EkooPlatformView(frame: frame, viewId: viewId, args: args as? [String: Any] ?? [:], messenger: messenger, sticky: sticky)
	}

	func createArgsCodec() -> FlutterMessageCodec & NSObjectProtocol {
		FlutterStandardMessageCodec.sharedInstance()
	}
}

private final class EkooPlatformView: NSObject, FlutterPlatformView {
	private let hostingController: UIHostingController<AnyView>
	private let channel: FlutterMethodChannel
	private var reportedHeight: CGFloat = -1

	init(frame: CGRect, viewId: Int64, args: [String: Any], messenger: FlutterBinaryMessenger, sticky: Bool) {
		let productId = args["productId"] as? String ?? ""
		let locale = args["locale"] as? String ?? "fr"
		let variant = args["variant"] as? String ?? "default"
		let options = Self.parseOptions(args["options"] as? [String: Any])
		channel = FlutterMethodChannel(name: "co.ekoo.sdk/widget_events_\(viewId)", binaryMessenger: messenger)
		hostingController = UIHostingController(rootView: AnyView(EmptyView()))
		super.init()

		let channel = channel
		let onEvent: EkooEventHandler = { event in
			channel.invokeMethod("onEvent", arguments: Self.body(of: event))
		}
		if sticky {
			hostingController.rootView = AnyView(
				EkooStickyWidget(productId: productId, locale: locale, variant: variant, options: options, onEvent: onEvent)
			)
		} else {
			hostingController.rootView = AnyView(
				EkooWidgetView(productId: productId, locale: locale, variant: variant, options: options, onEvent: onEvent)
					// Its own height, from the top of the room Flutter gives it; Flutter is told of each change
					.fixedSize(horizontal: false, vertical: true)
					.background(
						GeometryReader { proxy in
							Color.clear.preference(key: EkooHeightKey.self, value: proxy.size.height)
						}
					)
					.onPreferenceChange(EkooHeightKey.self) { [weak self] height in self?.report(height) }
					.frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
			)
		}
		hostingController.view.frame = frame
		hostingController.view.backgroundColor = .clear
	}

	func view() -> UIView {
		hostingController.view
	}

	private func report(_ height: CGFloat) {
		guard abs(height - reportedHeight) >= 0.5 else { return }
		reportedHeight = height
		channel.invokeMethod("onHeight", arguments: Double(height))
	}

	private static func parseOptions(_ map: [String: Any]?) -> EkooWidgetOptions {
		guard let map else { return EkooWidgetOptions() }
		return EkooWidgetOptions(
			reviewId: map["reviewId"] as? String,
			autoplay: map["autoplay"] as? Bool ?? false,
			showTranscript: map["showTranscript"] as? Bool ?? false,
			alwaysOpen: map["alwaysOpen"] as? Bool ?? false,
			listPage: map["listPage"] as? Bool ?? false
		)
	}

	private static func body(of event: EkooWidgetEvent) -> [String: Any] {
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

private struct EkooHeightKey: PreferenceKey {
	static var defaultValue: CGFloat { 0 }
	static func reduce(value: inout CGFloat, nextValue: () -> CGFloat) { value = max(value, nextValue()) }
}
