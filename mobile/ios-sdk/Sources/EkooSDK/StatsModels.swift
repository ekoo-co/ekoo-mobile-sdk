import Foundation

struct WidgetPageContext: Encodable, Equatable, Sendable {
	let url: String
	let title: String
	let referrer: String
	let deviceType: String
}

struct WidgetNavigationContext: Encodable, Equatable, Sendable {
	let type: String
	let timestamp: Int64
	let href: String?
	let label: String?
	let dataAttributes: [String: String]?
	let classes: String?
	let id: String?
	let target: String?
	let action: String?
	let method: String?
	let pageUrl: String
	let pageTitle: String
	let referrer: String
}

protocol WidgetStatsPayload: Encodable, Equatable, Sendable {
	var type: String { get }
	var display: String { get }
	var widget: String { get }
	var locale: String { get }
	var reviews: [String] { get }
	var source: String { get }
}

struct PrintedStatsPayload: WidgetStatsPayload {
	let locale: String
	let reviews: [String]
	let source: String
	let type = "printed"
	let display = "widget"
	/// standalone, or sticky for the bubble
	var widget = "standalone"
}

struct SeenStatsPayload: WidgetStatsPayload {
	let locale: String
	let reviews: [String]
	let source: String
	let type = "seen"
	let display = "widget"
	/// standalone, or sticky for the bubble
	var widget = "standalone"
}

struct PlayedStatsPayload: WidgetStatsPayload {
	let type: String
	let reached: Double
	let locale: String
	let reviews: [String]
	let review: String
	let source: String
	let display = "widget"
	/// standalone, or sticky for the bubble
	var widget = "standalone"
}

struct ExitStatsPayload: WidgetStatsPayload {
	let locale: String
	let reviews: [String]
	let source: String
	let timeOnPage: Int
	let maxScrollPercentage: Int
	let listeningMilestone: Int
	let pageContext: WidgetPageContext
	let navigationContext: WidgetNavigationContext?
	let type = "exit"
	let display = "widget"
	/// standalone, or sticky for the bubble
	var widget = "standalone"
}

struct WidgetStatsEnvelope<Payload: WidgetStatsPayload>: Encodable, Equatable, Sendable {
	let isList: Bool
	let sessionId: String
	let source: String
	let href: String
	let path: String
	let websiteId: String
	let productRef: String
	let productId: String
	let audioId: String
	let locale: String
	let configVariant: String
	let device: String
	let audioType: String
	let ts: Int64
	let experimentId: String?
	let variationId: String?
	let stats: Payload
}
