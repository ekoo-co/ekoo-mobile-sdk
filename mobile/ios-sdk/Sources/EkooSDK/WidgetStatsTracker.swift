import Foundation

/// A class, shared by the sends in flight: each sets its flag before it awaits, so overlapping sends
/// (seen and played-0 at once, exit then back on the page) never undo each other.
@MainActor
final class WidgetStatsTracker {
	private let configuration: EkooSdkConfiguration
	private let statsService: EkooStatsServing
	private let widgetId: String
	/// `widget` of the stats: standalone, or sticky for the bubble
	private let widgetType: String
	private let productRef: String
	private let locale: String
	private let variant: String
	private let clock: () -> Int64
	private let deviceTypeProvider: () -> String
	/// The screen it is shown on, shared with the other widgets there: its session, list flag and page stats.
	var page: WidgetPage

	private var resolved: ResolvedWidgetData?
	private var hasSentPrinted = false
	private var hasSentSeen = false
	private var sentPlayedTypes: Set<String> = []
	/// -1 until it plays, like the web: an exit tells a page where it was never listened to.
	private(set) var listeningMilestone = -1

	private var sessionId: String { page.sessionId(configuration.sessionIdProvider) }
	var isResolved: Bool { resolved != nil }
	var productInternalId: String? { resolved?.productInternalId }

	/// The app's bundle id, sent as the stats' source
	private let appIdentifier: String?

	init(
		configuration: EkooSdkConfiguration,
		statsService: EkooStatsServing,
		widgetId: String,
		productRef: String,
		locale: String,
		variant: String,
		clock: @escaping () -> Int64 = { Int64(Date().timeIntervalSince1970 * 1000) },
		deviceTypeProvider: @escaping () -> String = { "mobile" },
		page: WidgetPage? = nil,
		widgetType: String = "standalone",
		appIdentifier: String? = Bundle.main.bundleIdentifier
	) {
		self.widgetType = widgetType
		self.appIdentifier = appIdentifier
		self.configuration = configuration
		self.statsService = statsService
		self.widgetId = widgetId
		self.productRef = productRef
		self.locale = locale
		self.variant = variant
		self.clock = clock
		self.deviceTypeProvider = deviceTypeProvider
		self.page = page ?? WidgetPage(clock: clock)
	}

	/// The printed send: seen and played wait for it, so they never reach the server before it.
	private var printedSend: Task<Void, Error>?

	func onResolved(_ resolvedWidgetData: ResolvedWidgetData) async throws {
		resolved = resolvedWidgetData
		let send = Task { try await self.sendPrintedIfNeeded() }
		printedSend = send
		try await send.value
	}

	private func afterPrinted() async {
		_ = await printedSend?.result
	}

	func onVisible() async throws {
		await afterPrinted()
		try await sendSeenIfNeeded()
	}

	func onPlayStarted() async throws {
		listeningMilestone = max(listeningMilestone, 0)
		if let resolved { page.recordListening(productInternalId: resolved.productInternalId, milestone: 0) }
		try await sendPlayedIfNeeded(type: "played-0", reached: 0)
	}

	func onMilestone(_ milestone: EkooPlayedMilestone) async throws {
		let mapping: (String, Double, Int) = switch milestone {
		case .played3Seconds:
			(milestone.statType, 3.0, 3)
		case .played25:
			(milestone.statType, 0.25, 25)
		case .played50:
			(milestone.statType, 0.5, 50)
		case .played75:
			(milestone.statType, 0.75, 75)
		case .played100:
			(milestone.statType, 1.0, 100)
		}

		// Only up: on a short audio, 3 seconds can come after 25%
		listeningMilestone = max(listeningMilestone, mapping.2)
		if let resolved { page.recordListening(productInternalId: resolved.productInternalId, milestone: mapping.2) }
		try await sendPlayedIfNeeded(type: mapping.0, reached: mapping.1)
	}

	/// The page is shown again after an exit (back from another screen, app in the foreground): a later exit is
	/// sent again, and the time away does not count as time on page.
	func onPageShown() {
		page.shown()
	}

	/// Leaves its page, sending the page's exit once.
	func onExit() async throws {
		try await prepareExit()?()
	}

	/// Marks the page as left and builds its exit at once, when it happens, and returns the send, or nil when
	/// there is nothing to send: so a page shown again before the send has started still allows a later exit.
	func prepareExit() -> WidgetPage.Send? {
		page.left(fallback: self)
	}

	/// The page's exit, as this widget reports it: built now, sent by the returned closure.
	func exitSend(timeOnPageSeconds: Int, listeningMilestone: Int) -> WidgetPage.Send? {
		guard let resolvedData = resolved else {
			return nil
		}

		let context = defaultContext()
		let statsService = statsService
		let baseUrl = configuration.baseUrl
		let apiKey = configuration.apiKey
		let envelope = WidgetStatsEnvelope(
				isList: page.isList,
				sessionId: sessionId,
				source: context.source,
				href: context.href,
				path: context.path,
				websiteId: configuration.websiteId,
				productRef: productRef,
				productId: resolvedData.productInternalId,
				audioId: resolvedData.review.id,
				locale: locale,
				configVariant: variant,
				device: deviceTypeProvider(),
				audioType: resolvedData.audioType,
				ts: clock(),
				experimentId: resolvedData.experimentId,
				variationId: resolvedData.variationId,
				stats: ExitStatsPayload(
					locale: locale,
					reviews: resolvedData.allReviews.map(\.id),
					source: context.source,
					timeOnPage: timeOnPageSeconds,
					maxScrollPercentage: 0,
					listeningMilestone: listeningMilestone,
					pageContext: WidgetPageContext(
						url: context.href,
						title: "iOS widget screen",
						referrer: "",
						deviceType: deviceTypeProvider()
					),
					navigationContext: nil,
					widget: widgetType
				)
			)
		return {
			try await statsService.sendStats(baseUrl: baseUrl, envelope: envelope, apiKey: apiKey)
		}
	}

	private func sendPrintedIfNeeded() async throws {
		guard !hasSentPrinted, let resolvedData = resolved else {
			return
		}

		hasSentPrinted = true
		// Once per product on the page, like the web
		// A sticky and an in-page widget of the same product each send their own
		guard page.claim("printed/\(widgetType)", productRef: productRef, locale: locale, variant: variant) else { return }
		let context = defaultContext()
		try await statsService.sendStats(
			baseUrl: configuration.baseUrl,
			envelope: baseEnvelope(
				context: context,
				resolvedData: resolvedData,
				stats: PrintedStatsPayload(
					locale: locale,
					reviews: resolvedData.allReviews.map(\.id),
					source: context.source,
					widget: widgetType
				)
			),
			apiKey: configuration.apiKey
		)
	}

	private func sendSeenIfNeeded() async throws {
		guard !hasSentSeen, let resolvedData = resolved else {
			return
		}

		hasSentSeen = true
		guard page.claim("seen/\(widgetType)", productRef: productRef, locale: locale, variant: variant) else { return }
		let context = defaultContext()
		try await statsService.sendStats(
			baseUrl: configuration.baseUrl,
			envelope: baseEnvelope(
				context: context,
				resolvedData: resolvedData,
				stats: SeenStatsPayload(
					locale: locale,
					reviews: resolvedData.allReviews.map(\.id),
					source: context.source,
					widget: widgetType
				)
			),
			apiKey: configuration.apiKey
		)
	}

	private func sendPlayedIfNeeded(type: String, reached: Double) async throws {
		await afterPrinted()
		guard let resolvedData = resolved, sentPlayedTypes.insert(type).inserted else {
			return
		}

		let context = defaultContext()
		try await statsService.sendStats(
			baseUrl: configuration.baseUrl,
			envelope: baseEnvelope(
				context: context,
				resolvedData: resolvedData,
				stats: PlayedStatsPayload(
					type: type,
					reached: reached,
					locale: locale,
					reviews: [resolvedData.review.id],
					review: resolvedData.review.id,
					source: context.source,
					widget: widgetType
				)
			),
			apiKey: configuration.apiKey
		)
	}

	private func baseEnvelope<Payload: WidgetStatsPayload>(
		context: StatsURLContext,
		resolvedData: ResolvedWidgetData,
		stats: Payload
	) -> WidgetStatsEnvelope<Payload> {
		WidgetStatsEnvelope(
			isList: page.isList,
			sessionId: sessionId,
			source: context.source,
			href: context.href,
			path: context.path,
			websiteId: configuration.websiteId,
			productRef: productRef,
			productId: resolvedData.productInternalId,
			audioId: resolvedData.review.id,
			locale: locale,
			configVariant: variant,
			device: deviceTypeProvider(),
			audioType: resolvedData.audioType,
			ts: clock(),
			experimentId: resolvedData.experimentId,
			variationId: resolvedData.variationId,
			stats: stats
		)
	}

	private func defaultContext() -> StatsURLContext {
		let normalizedBaseURL = configuration.baseUrl.absoluteString.trimmingCharacters(in: CharacterSet(charactersIn: "/"))
		return StatsURLContext(
			// The app, as a web page's source is its site: `ios:<bundle id>`
			source: Self.source(platform: "ios", appIdentifier: appIdentifier),
			href: "\(normalizedBaseURL)/mobile/ios/products/\(productRef)",
			path: "/mobile/ios/products/\(productRef)"
		)
	}
}

extension WidgetStatsTracker {
	/// `ios:fr.example.app`, or `ios` alone without a bundle id
	nonisolated static func source(platform: String, appIdentifier: String?) -> String {
		guard let appIdentifier, !appIdentifier.isEmpty else { return platform }
		return "\(platform):\(appIdentifier)"
	}
}

private struct StatsURLContext {
	let source: String
	let href: String
	let path: String
}
