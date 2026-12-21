import Foundation
import Testing
@testable import EkooSDK

/// A server: what it answers to each stat, received on a 2xx.
private final class FakeServer: @unchecked Sendable {
	private let lock = NSLock()
	private var _answer: (String) -> Result<Int, Error> = { _ in .success(204) }
	private var _received: [[String: String]] = []
	private var _calls = 0
	private var _logs: [EkooLogLevel] = []

	private func locked<T>(_ body: () -> T) -> T {
		lock.lock()
		defer { lock.unlock() }
		return body()
	}

	var types: [String] { locked { _received.compactMap { $0["type"] } } }
	var ids: [String] { locked { _received.compactMap { $0["eventId"] } } }
	var calls: Int { locked { _calls } }
	var logs: [EkooLogLevel] { locked { _logs } }
	func answers(_ answer: @escaping (String) -> Result<Int, Error>) { locked { _answer = answer } }
	func log(_ level: EkooLogLevel) { locked { _logs.append(level) } }

	func post(_: URL, body: Data, _: String?, done: @escaping @Sendable (Result<Int, Error>) -> Void) {
		let stat = (try? JSONDecoder().decode([String: String].self, from: body)) ?? [:]
		let result = locked { () -> Result<Int, Error> in
			_calls += 1
			let result = _answer(stat["type"] ?? "")
			if case .success(200...299) = result { _received.append(stat) }
			return result
		}
		done(result)
	}
}

@Suite("Stats outbox")
struct StatsOutboxTests {
	private static let offline: @Sendable (String) -> Result<Int, Error> = { _ in .failure(URLError(.notConnectedToInternet)) }
	private let server = FakeServer()
	private let directory = FileManager.default.temporaryDirectory.appendingPathComponent("ekoo-\(UUID().uuidString)/stats")

	/// An app's run on the same disk.
	private func run(
		retryDelays: [TimeInterval] = [1000],
		clock: @escaping @Sendable () -> Int64 = { Int64(Date().timeIntervalSince1970 * 1000) }
	) -> StatsOutbox {
		let server = server
		return StatsOutbox(directory: directory, retryDelays: retryDelays, clock: clock, log: { level, _ in server.log(level) }, post: server.post)
	}

	private func add(_ types: String..., to outbox: StatsOutbox) {
		for type in types {
			outbox.add(baseUrl: URL(string: "https://app.ekoo.co")!, body: try! JSONEncoder().encode(["type": type, "eventId": "id-\(type)"]))
		}
	}

	private func flush(_ outbox: StatsOutbox) async {
		await withCheckedContinuation { done in outbox.flush { done.resume() } }
	}

	private var files: [String] { (try? FileManager.default.contentsOfDirectory(atPath: directory.path)) ?? [] }

	@Test("stats are sent in order, and leave the disk once received")
	func sent() async {
		let outbox = run()
		add("printed", "seen", "played-0", to: outbox)
		await flush(outbox)
		#expect(server.types == ["printed", "seen", "played-0"])
		#expect(files.isEmpty)
	}

	@Test("offline, they are kept, and sent once each when the network is back")
	func offlineThenBack() async {
		server.answers(Self.offline)
		let outbox = run()
		add("printed", "seen", to: outbox)
		await flush(outbox)
		#expect(files.count == 2)
		server.answers { _ in .success(204) }
		await flush(outbox)
		#expect(server.ids == ["id-printed", "id-seen"])
		#expect(files.isEmpty)
	}

	@Test("a failing server is tried again by itself until it answers")
	func retried() async throws {
		server.answers { _ in .success(503) }
		let outbox = run(retryDelays: [0.005])
		add("exit", to: outbox)
		for _ in 0..<400 where server.calls < 10 { try await Task.sleep(nanoseconds: 5_000_000) }
		#expect(server.calls >= 10)
		server.answers { _ in .success(204) }
		for _ in 0..<400 where server.types.isEmpty { try await Task.sleep(nanoseconds: 5_000_000) }
		#expect(server.types == ["exit"])
	}

	@Test("an app killed before the send sends at its next launch")
	func nextLaunch() async {
		server.answers(Self.offline)
		let first = run()
		add("played-100", "exit", to: first)
		await flush(first)
		server.answers { _ in .success(204) }
		await flush(run())
		#expect(server.types == ["played-100", "exit"])
		#expect(files.isEmpty)
	}

	@Test("a refused stat is logged, does not hold up the others, and is tried again at the next launch")
	func refused() async {
		server.answers { .success($0 == "printed" ? 400 : 204) }
		let first = run()
		add("printed", "seen", to: first)
		await flush(first)
		await flush(first)
		#expect(server.types == ["seen"])
		#expect(server.logs == [.error])
		#expect(server.calls == 2)
		#expect(files.count == 1)

		// Refused for too long: given up
		await flush(run(clock: { Int64(Date().timeIntervalSince1970 * 1000) + StatsOutbox.refusedMaxAgeMs + 1000 }))
		#expect(files.isEmpty)
	}

	@Test("a disk that cannot be written does not stop the send")
	func diskFull() async throws {
		try FileManager.default.createDirectory(at: directory.deletingLastPathComponent(), withIntermediateDirectories: true)
		try Data("a file where the directory should be".utf8).write(to: directory)
		let outbox = run()
		add("printed", "seen", to: outbox)
		await flush(outbox)
		#expect(server.types == ["printed", "seen"])
	}

	@Test("a stat half written is passed over")
	func halfWritten() async throws {
		try FileManager.default.createDirectory(at: directory, withIntermediateDirectories: true)
		try Data("{\"baseUrl\":".utf8).write(to: directory.appendingPathComponent("000000000000001-000000-x.json"))
		let outbox = run()
		add("seen", to: outbox)
		await flush(outbox)
		#expect(server.types == ["seen"])
		#expect(files.isEmpty)
	}

	@Test("a widget's stat carries its event id next to its own fields")
	@MainActor
	func eventId() async throws {
		final class Bodies: @unchecked Sendable { var last = Data() }
		let bodies = Bodies()
		let outbox = StatsOutbox(directory: directory, post: { _, body, _, done in
			bodies.last = body
			done(.success(204))
		})
		try await OutboxStatsService(outbox: outbox).sendStats(
			baseUrl: URL(string: "https://app.ekoo.co")!,
			envelope: WidgetStatsEnvelope(
				isList: false, sessionId: "s", source: "s", href: "h", path: "p", websiteId: "w", productRef: "r",
				productId: "p", audioId: "a", locale: "fr", configVariant: "default", device: "mobile", audioType: "review",
				ts: 1, experimentId: nil, variationId: nil,
				stats: PrintedStatsPayload(locale: "fr", reviews: ["r1"], source: "s")
			),
			apiKey: nil
		)
		await flush(outbox)
		let json = try #require(JSONSerialization.jsonObject(with: bodies.last) as? [String: Any])
		#expect(UUID(uuidString: json["eventId"] as? String ?? "") != nil)
		#expect(json["productRef"] as? String == "r")
		#expect((json["stats"] as? [String: Any])?["reviews"] as? [String] == ["r1"])
	}
}
