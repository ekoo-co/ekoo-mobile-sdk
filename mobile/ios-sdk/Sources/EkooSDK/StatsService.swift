import Foundation

@MainActor
protocol EkooStatsServing {
	func sendStats<Payload: WidgetStatsPayload>(
		baseUrl: URL,
		envelope: WidgetStatsEnvelope<Payload>,
		apiKey: String?
	) async throws
}

/// Keeps the stats in the app's outbox, which sends them.
@MainActor
struct OutboxStatsService: EkooStatsServing {
	var outbox: StatsOutbox = .shared

	func sendStats<Payload: WidgetStatsPayload>(
		baseUrl: URL,
		envelope: WidgetStatsEnvelope<Payload>,
		apiKey: String?
	) async throws {
		let body = try JSONEncoder().encode(IdentifiedStats(envelope: envelope))
		outbox.add(baseUrl: baseUrl, body: body, apiKey: apiKey)
	}
}

/// The stat with its `eventId`, the same each time it is tried.
private struct IdentifiedStats<Payload: WidgetStatsPayload>: Encodable {
	let envelope: WidgetStatsEnvelope<Payload>

	private enum Key: CodingKey { case eventId }

	func encode(to encoder: Encoder) throws {
		try envelope.encode(to: encoder)
		var container = encoder.container(keyedBy: Key.self)
		try container.encode(UUID().uuidString.lowercased(), forKey: .eventId)
	}
}
