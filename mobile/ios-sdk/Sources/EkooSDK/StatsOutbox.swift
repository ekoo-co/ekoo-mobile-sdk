import Foundation
import Network
#if canImport(UIKit)
import UIKit
#endif

/// The statistics to send, kept on disk until the server has them: each is written to its own file first, sent in
/// order, and removed only on a 2xx. No network, a timeout or a server failure keeps them all, tried again after a
/// while, when the network or the app is back, or at its next launch.
///
/// One the server refuses (4xx) does not hold up the others: it is logged as an error and tried again at the app's
/// next launches, for `refusedMaxAgeMs`.
///
/// Each carries an `eventId`, the same each time it is tried: a send whose answer was lost is sent twice.
///
/// Everything it holds is read and written on `queue` only.
final class StatsOutbox: @unchecked Sendable {
	/// Posts a body to a server and gives the HTTP status, or the error when there is no answer.
	typealias Post = (_ baseUrl: URL, _ body: Data, _ apiKey: String?, _ done: @escaping @Sendable (Result<Int, Error>) -> Void) -> Void

	static let retryDelays: [TimeInterval] = [5, 15, 30, 60]
	static let refusedMaxAgeMs: Int64 = 30 * 24 * 3600 * 1000
	/// About 1 kB each: weeks offline, not the phone's storage
	static let maxWaiting = 5_000

	private struct Entry: Codable {
		let baseUrl: URL
		let body: Data
	}

	private let queue = DispatchQueue(label: "co.ekoo.sdk.stats", qos: .utility)
	private let directory: URL
	private let retryDelays: [TimeInterval]
	private let clock: @Sendable () -> Int64
	private let log: @Sendable (EkooLogLevel, String) -> Void
	private let post: Post

	private var sequence = 0
	private var failures = 0
	private var isDraining = false
	private var retry: DispatchWorkItem?
	/// Refused since the app started: not tried again before its next launch
	private var refused: Set<String> = []
	/// Not written (disk full): still sent, from memory
	private var unwritten: [String: Data] = [:]
	/// Not kept on disk with the stats
	private var apiKeys: [URL: String] = [:]
	private var whenDone: [@Sendable () -> Void] = []
	/// The names to send, in order: read from the disk once per drain, then kept up to date, rather than listed again
	/// for each stat sent
	private var queued: [String] = []
	private let encoder = JSONEncoder()
	private let decoder = JSONDecoder()
	private let activity = StatsBackgroundActivity()

	init(
		directory: URL,
		retryDelays: [TimeInterval] = StatsOutbox.retryDelays,
		clock: @escaping @Sendable () -> Int64 = { Int64(Date().timeIntervalSince1970 * 1000) },
		log: @escaping @Sendable (EkooLogLevel, String) -> Void = { _, _ in },
		post: @escaping Post
	) {
		self.directory = directory
		self.retryDelays = retryDelays
		self.clock = clock
		self.log = log
		self.post = post
	}

	/// Kept then sent, whatever becomes of the caller.
	func add(baseUrl: URL, body: Data, apiKey: String? = nil) {
		let at = clock()
		queue.async { [self] in
			if let apiKey { apiKeys[baseUrl] = apiKey }
			// Sorted by name, they are sent in the order they happened
			let name = String(format: "%015lld-%06d-", at, sequence % 1_000_000) + UUID().uuidString + ".json"
			sequence += 1
			do {
				let content = try encoder.encode(Entry(baseUrl: baseUrl, body: body))
				do {
					try write(content, name: name)
				} catch {
					unwritten[name] = content
					log(.warning, "A widget stat could not be kept on disk: \(error.localizedDescription)")
				}
				// Sent by the drain under way
				if isDraining { enqueue(name) }
			} catch {
				log(.error, "A widget stat could not be encoded: \(error.localizedDescription)")
			}
			// Waiting after a failure: sent with the others when the wait ends
			if retry == nil { drain() }
		}
	}

	/// Sends what waits now, without waiting for the next try (the network or the app is back, the app starts).
	func flush(baseUrl: URL? = nil, apiKey: String? = nil, then done: (@Sendable () -> Void)? = nil) {
		queue.async { [self] in
			if let baseUrl, let apiKey { apiKeys[baseUrl] = apiKey }
			if let done { whenDone.append(done) }
			failures = 0
			drain()
		}
	}

	private func drain() {
		retry?.cancel()
		retry = nil
		guard !isDraining else { return }
		isDraining = true
		queued = waiting()
		// The app going to the background has the time to send its exit
		activity.begin()
		sendNext()
	}

	private func stopDraining() {
		isDraining = false
		activity.end()
		let done = whenDone
		whenDone = []
		done.forEach { $0() }
	}

	private func sendNext() {
		while let name = queued.first {
			let content: Data
			do {
				content = try unwritten[name] ?? Data(contentsOf: directory.appendingPathComponent(name))
			} catch {
				refuse(name)
				log(.error, "A widget stat could not be read: \(error.localizedDescription)")
				continue
			}
			guard let entry = try? decoder.decode(Entry.self, from: content) else {
				// Never written whole: nothing to send
				remove(name)
				continue
			}
			post(entry.baseUrl, entry.body, apiKeys[entry.baseUrl]) { [self] result in
				queue.async { [self] in received(result, for: name) }
			}
			return
		}
		failures = 0
		stopDraining()
	}

	private func received(_ result: Result<Int, Error>, for name: String) {
		switch result {
		case .success(200...299):
			remove(name)
			sendNext()
		case .success(let status) where [408, 425, 429].contains(status) || (300...399).contains(status) || status >= 500:
			log(.warning, "Widget stats wait for the server: HTTP \(status)")
			retryLater()
		case .success(let status):
			log(.error, "The server refused a widget stat: HTTP \(status)")
			let at = name.split(separator: "-").first.flatMap { Int64($0) } ?? 0
			if clock() - at > Self.refusedMaxAgeMs { remove(name) } else { refuse(name) }
			sendNext()
		case .failure(let error):
			log(.warning, "Widget stats wait for the network: \(error.localizedDescription)")
			retryLater()
		}
	}

	private func retryLater() {
		let delay = retryDelays[min(failures, retryDelays.count - 1)]
		failures += 1
		let next = DispatchWorkItem { [weak self] in self?.drain() }
		retry = next
		queue.asyncAfter(deadline: .now() + delay, execute: next)
		stopDraining()
	}

	private func write(_ content: Data, name: String) throws {
		if !FileManager.default.fileExists(atPath: directory.path) {
			try FileManager.default.createDirectory(at: directory, withIntermediateDirectories: true)
			var directory = directory
			var values = URLResourceValues()
			values.isExcludedFromBackup = true
			try? directory.setResourceValues(values)
		}
		// Whole or not at all, and while the phone is locked too
		try content.write(
			to: directory.appendingPathComponent(name),
			options: [.atomic, .completeFileProtectionUntilFirstUserAuthentication]
		)
		let names = files()
		if names.count > Self.maxWaiting {
			log(.error, "Too many widget stats wait: the oldest are dropped")
			names.prefix(names.count - Self.maxWaiting).forEach(remove)
		}
	}

	private func remove(_ name: String) {
		dequeue(name)
		if unwritten.removeValue(forKey: name) != nil { return }
		do {
			try FileManager.default.removeItem(at: directory.appendingPathComponent(name))
		} catch {
			// Not sent again by this run at least
			refused.insert(name)
		}
	}

	/// Not tried again before the app's next launch
	private func refuse(_ name: String) {
		refused.insert(name)
		dequeue(name)
	}

	private func enqueue(_ name: String) {
		// Usually the last: its name starts with the time it happened
		let index = queued.lastIndex { $0 < name }.map { $0 + 1 } ?? 0
		queued.insert(name, at: index)
	}

	private func dequeue(_ name: String) {
		if queued.first == name {
			queued.removeFirst()
		} else if let index = queued.firstIndex(of: name) {
			queued.remove(at: index)
		}
	}

	private func files() -> [String] {
		((try? FileManager.default.contentsOfDirectory(atPath: directory.path)) ?? []).filter { $0.hasSuffix(".json") }.sorted()
	}

	private func waiting() -> [String] {
		(files() + unwritten.keys).filter { !refused.contains($0) }.sorted()
	}
}

extension StatsOutbox {
	/// The app's, which sends what its last run left.
	static let shared: StatsOutbox = {
		let support = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask).first
			?? FileManager.default.temporaryDirectory
		let outbox = StatsOutbox(
			directory: support.appendingPathComponent("EkooSDK/stats", isDirectory: true),
			log: { level, message in
				Task { @MainActor in
					try? EkooSDK.configuration().logger?(EkooLogEvent(level: level, message: message))
				}
			},
			post: HTTPStatsPost().post
		)
		outbox.followNetworkAndApp()
		return outbox
	}()

	private static let network = NWPathMonitor()

	private func followNetworkAndApp() {
		Self.network.pathUpdateHandler = { [weak self] path in
			if path.status == .satisfied { self?.flush() }
		}
		Self.network.start(queue: queue)
		#if canImport(UIKit)
		NotificationCenter.default.addObserver(
			forName: UIApplication.willEnterForegroundNotification, object: nil, queue: nil
		) { [weak self] _ in self?.flush() }
		#endif
	}
}

/// Posts a stat to `/ws/stats`.
private final class HTTPStatsPost: NSObject, URLSessionTaskDelegate, @unchecked Sendable {
	private lazy var session = URLSession(configuration: EkooURLSession.configuration(), delegate: self, delegateQueue: nil)

	func post(baseUrl: URL, body: Data, apiKey: String?, done: @escaping @Sendable (Result<Int, Error>) -> Void) {
		var request = URLRequest(url: baseUrl.appending(path: "/ws/stats"))
		request.httpMethod = "POST"
		request.setValue("application/json", forHTTPHeaderField: "Accept")
		request.setValue("application/json", forHTTPHeaderField: "Content-Type")
		if let apiKey { request.setValue("Bearer \(apiKey)", forHTTPHeaderField: "Authorization") }
		request.timeoutInterval = 10
		request.httpBody = body
		session.dataTask(with: request) { _, response, error in
			if let status = (response as? HTTPURLResponse)?.statusCode {
				done(.success(status))
			} else {
				done(.failure(error ?? URLError(.badServerResponse)))
			}
		}.resume()
	}

	/// Followed, a redirection would turn the POST into a GET, whose 200 is not the stat received.
	func urlSession(
		_ session: URLSession, task: URLSessionTask, willPerformHTTPRedirection response: HTTPURLResponse,
		newRequest request: URLRequest, completionHandler: @escaping (URLRequest?) -> Void
	) {
		completionHandler(nil)
	}
}

/// Asks the system for some time to finish when the app goes to the background.
/// UIKit is used on the main thread: each call is queued there in order, so an end never runs before its begin.
private final class StatsBackgroundActivity: @unchecked Sendable {
	#if canImport(UIKit)
	/// Read and written on the main thread only
	private var id = UIBackgroundTaskIdentifier.invalid

	func begin() {
		DispatchQueue.main.async { [self] in
			MainActor.assumeIsolated {
				let next = UIApplication.shared.beginBackgroundTask(withName: "Ekoo stats") { [weak self] in
					MainActor.assumeIsolated { self?.endNow() }
				}
				let previous = id
				id = next
				if previous != .invalid { UIApplication.shared.endBackgroundTask(previous) }
			}
		}
	}

	func end() {
		DispatchQueue.main.async { [self] in
			MainActor.assumeIsolated { endNow() }
		}
	}

	@MainActor private func endNow() {
		let current = id
		id = .invalid
		if current != .invalid { UIApplication.shared.endBackgroundTask(current) }
	}
	#else
	func begin() {}
	func end() {}
	#endif
}
