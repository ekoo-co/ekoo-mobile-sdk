import Foundation
import Testing
@testable import EkooSDK

// Several widgets on one screen, counted like one web page (widget 4.0.0).

private struct PageProductService: EkooProductServing {
	var behavior: WidgetBehaviorConfigDTO?

	func fetchProduct(
		baseUrl: URL,
		websiteId: String,
		productId: String,
		locale: String,
		variant: String,
		apiKey: String?
	) async throws -> ProductResponseDTO? {
		ProductResponseDTO(
			id: "prod_\(productId)",
			reviews: [
				ReviewDTO(
					id: "rev_\(productId)",
					audioUrl: "/media/\(productId).mp3",
					type: "review",
					isActive: true,
					isDefault: true,
					durationMs: 12_000
				)
			],
			config: behavior.map { ProductConfigByTypeDTO(standalone: WidgetRemoteConfigDTO(behavior: $0)) }
		)
	}
}

private struct SentStat {
	let type: String
	let productRef: String
	let sessionId: String
	let isList: Bool
	let listeningMilestone: Int?
	let timeOnPage: Int?

	var label: String { "\(type):\(productRef)" }
}

@MainActor
private final class PageStatsService: EkooStatsServing {
	private(set) var sent: [SentStat] = []
	var labels: [String] { sent.map(\.label) }

	func sendStats<Payload>(
		baseUrl: URL,
		envelope: WidgetStatsEnvelope<Payload>,
		apiKey: String?
	) async throws where Payload: WidgetStatsPayload {
		sent.append(
			SentStat(
				type: envelope.stats.type,
				productRef: envelope.productRef,
				sessionId: envelope.sessionId,
				isList: envelope.isList,
				listeningMilestone: (envelope.stats as? ExitStatsPayload)?.listeningMilestone,
				timeOnPage: (envelope.stats as? ExitStatsPayload)?.timeOnPage
			)
		)
	}
}

@MainActor
private final class PagePlayer: EkooAudioPlayer {
	weak var listener: EkooAudioPlayerListener?
	var readyOnLoad = true
	private var prepared = false
	private var playWhenReady = false
	private(set) var isPlaying = false
	private(set) var isReleased = false
	private(set) var seeks: [Double] = []

	func load(url: String) {
		if readyOnLoad { ready() }
	}

	/// The file is read: a play asked meanwhile starts, like AVPlayer once ready.
	func ready() {
		prepared = true
		listener?.onReady(durationMs: 12_000)
		if playWhenReady { play() }
	}

	func play() {
		guard prepared else {
			playWhenReady = true
			return
		}
		playWhenReady = false
		isPlaying = true
		listener?.onPlaying()
	}

	func pause() {
		guard isPlaying else { return }
		isPlaying = false
		listener?.onPaused()
	}

	func stop() {}

	func seek(toRatio: Double) {
		seeks.append(toRatio)
	}

	func release() {
		playWhenReady = false
		isPlaying = false
		isReleased = true
	}

	func progress(_ positionMs: Int64) {
		listener?.onProgress(positionMs: positionMs, durationMs: 12_000)
	}
}

@MainActor
private final class PagePlayers: EkooAudioPlayerFactory {
	private(set) var created: [(productId: String, player: PagePlayer)] = []
	var productId = ""
	var readyOnLoad = true

	func create() -> EkooAudioPlayer {
		let player = PagePlayer()
		player.readyOnLoad = readyOnLoad
		created.append((productId, player))
		return player
	}

	func last(_ productId: String) -> PagePlayer? {
		created.last { $0.productId == productId }?.player
	}
}

@Suite("Widgets sharing a page")
@MainActor
struct WidgetPageTests {
	private let stats = PageStatsService()
	private let players = PagePlayers()
	private let playback = WidgetPlayback()
	private static var sessions = 0

	private func makeModel(
		_ productId: String,
		page: WidgetPage?,
		options: EkooWidgetOptions = .init(),
		behavior: WidgetBehaviorConfigDTO? = nil,
		sticky: Bool = false
	) throws -> WidgetViewModel {
		EkooSDK.resetForTesting()
		EkooSDK.configure(
			baseUrl: URL(string: "https://app.ekoo.co")!,
			websiteId: "website_123",
			sessionIdProvider: {
				Self.sessions += 1
				return "session_\(Self.sessions)"
			}
		)
		return try WidgetViewModel(
			productId: productId,
			locale: "fr",
			options: options,
			productService: PageProductService(behavior: behavior),
			statsService: stats,
			audioPlayerFactory: PlayerFor(productId: productId, players: players),
			randomPercentageProvider: { 0 },
			page: page,
			playback: playback,
			isSticky: sticky
		)
	}

	private func settle() async {
		for _ in 0..<10 { await Task.yield() }
	}

	@Test("widgets of one screen share its session, make a list and send one exit")
	func sharedPage() async throws {
		let page = WidgetPage()
		let first = try makeModel("sku-1", page: page)
		let second = try makeModel("sku-2", page: page)
		await first.onAppear()
		await second.onAppear()
		first.updateVisibility(visibleFraction: 1)
		second.updateVisibility(visibleFraction: 1)
		await settle()

		first.pageLeft(.covered)
		second.pageLeft(.covered)
		await settle()

		// The first widget's printed first; the others in any order, each from its own task
		#expect(stats.labels.first == "printed:sku-1")
		#expect(stats.labels.sorted() == ["exit:sku-1", "printed:sku-1", "printed:sku-2", "seen:sku-1", "seen:sku-2"])
		#expect(Set(stats.sent.map(\.sessionId)).count == 1)
		// The first widget is printed before the second loads: only `listPage` flags it a list that early
		#expect(stats.sent.map(\.isList) == [false, true, true, true, true])
	}

	@Test("a sticky bubble and an in-page widget of one product each send their own printed and seen")
	func stickyAndInPage() async throws {
		let page = WidgetPage()
		let inPage = try makeModel("sku-1", page: page)
		let bubble = try makeModel("sku-1", page: page, sticky: true)
		await inPage.onAppear()
		await bubble.onAppear()
		inPage.updateVisibility(visibleFraction: 1)
		bubble.updateVisibility(visibleFraction: 1)
		await settle()

		#expect(stats.labels.sorted() == ["printed:sku-1", "printed:sku-1", "seen:sku-1", "seen:sku-1"])
		// One widget of each mode: not a list, like the web
		#expect(stats.sent.allSatisfy { !$0.isList })
	}

	@Test("a product shown twice on a page is printed and seen once")
	func sameProductTwice() async throws {
		let page = WidgetPage()
		let first = try makeModel("sku-1", page: page)
		let again = try makeModel("sku-1", page: page)
		await first.onAppear()
		await again.onAppear()
		first.updateVisibility(visibleFraction: 1)
		again.updateVisibility(visibleFraction: 1)
		await settle()

		#expect(stats.labels == ["printed:sku-1", "seen:sku-1"])
	}

	@Test("one widget alone is not a list, unless flagged as one")
	func listFlag() async throws {
		let alone = try makeModel("sku-1", page: WidgetPage())
		await alone.onAppear()
		let flagged = try makeModel("sku-2", page: WidgetPage(), options: .init(listPage: true))
		await flagged.onAppear()
		await settle()

		#expect(stats.sent.map(\.isList) == [false, true])
	}

	@Test("playing a widget pauses the one playing, which gives back its player and resumes where it was")
	func onePlaysAtATime() async throws {
		let page = WidgetPage()
		let first = try makeModel("sku-1", page: page)
		let second = try makeModel("sku-2", page: page)
		await first.onAppear()
		await second.onAppear()
		#expect(players.created.isEmpty, "no player before a play")

		first.play()
		players.last("sku-1")?.progress(6_000)
		second.play()

		#expect(first.state == .paused)
		#expect(second.state == .playing)
		#expect(players.last("sku-1")?.isReleased == true)

		first.play()
		#expect(players.last("sku-1")?.seeks == [0.5])
		#expect(first.state == .playing)
		#expect(second.state == .paused)
	}

	@Test("scrolled away idle, a widget gives back its player, playing keeps it")
	func idlePlayerReleased() async throws {
		let idle = try makeModel("sku-1", page: WidgetPage())
		await idle.onAppear()
		idle.play()
		idle.pause()
		idle.stop()
		let playing = try makeModel("sku-2", page: WidgetPage())
		await playing.onAppear()
		playing.play()

		idle.onDisappear()
		playing.onDisappear()

		#expect(players.last("sku-1")?.isReleased == true)
		#expect(players.last("sku-2")?.isReleased == false)
		#expect(playing.state == .playing)
	}

	@Test("a widget gone stops; the last one gone ends the page with its exit, and the next ones start a new page")
	func lastGoneEndsPage() async throws {
		let page = WidgetPage()
		var first: WidgetViewModel? = try makeModel("sku-1", page: page)
		var second: WidgetViewModel? = try makeModel("sku-2", page: page)
		await first?.onAppear()
		await second?.onAppear()
		first?.play()
		await settle()

		first = nil
		await settle()
		#expect(players.last("sku-1")?.isReleased == true)
		#expect(stats.labels == ["printed:sku-1", "printed:sku-2", "played-0:sku-1"])

		second = nil
		await settle()
		#expect(stats.labels.last == "exit:sku-2")
		let exits = stats.labels.filter { $0.hasPrefix("exit") }
		#expect(exits.count == 1)
		#expect(stats.sent.last?.isList == true)

		let next = try makeModel("sku-1", page: page)
		await next.onAppear()
		await settle()
		#expect(stats.labels.last == "printed:sku-1")
		#expect(stats.sent.last?.sessionId != stats.sent.first?.sessionId)
	}

	@Test("gone before the page is left, the widget that would send its exit still does, with its listen")
	func departedTracker() async throws {
		let page = WidgetPage()
		var first: WidgetViewModel? = try makeModel("sku-1", page: page)
		let loading = try makeModel("sku-2", page: page)
		await first?.onAppear()
		first?.emitMilestone(.played50)
		await settle()

		first = nil
		await settle()
		let anyExit = stats.labels.contains { $0.hasPrefix("exit") }
		#expect(!anyExit)

		loading.pageLeft(.background)
		await settle()
		let exit = try #require(stats.sent.last)
		#expect(exit.label == "exit:sku-1")
		#expect(exit.listeningMilestone == 50)
	}

	@Test("on screen a widget prepares its audio, and keeps it when another one plays")
	func preparedOnScreen() async throws {
		let page = WidgetPage()
		let shown = try makeModel("sku-1", page: page)
		let other = try makeModel("sku-2", page: page)
		await shown.onAppear()
		await other.onAppear()
		#expect(players.created.isEmpty)

		shown.updateVisibility(visibleFraction: 1)
		#expect(players.created.map(\.productId) == ["sku-1"])

		shown.play()
		other.play()
		#expect(shown.state == .paused)
		#expect(players.last("sku-1")?.isReleased == false)
	}

	@Test("a page started again counts its time from its first widget")
	func pageTimeRestarts() async throws {
		var now: Int64 = 0
		let page = WidgetPage(clock: { now })
		var first: WidgetViewModel? = try makeModel("sku-1", page: page)
		await first?.onAppear()
		now = 10_000
		first = nil
		await settle()

		now = 14_000
		let next = try makeModel("sku-2", page: page)
		await next.onAppear()
		now = 20_000
		next.pageLeft(.covered)
		await settle()

		#expect(stats.sent.filter { $0.type == "exit" }.map(\.timeOnPage) == [10, 6])
	}

	@Test("a start still preparing is called off when another widget plays")
	func pendingStartCalledOff() async throws {
		players.readyOnLoad = false
		let page = WidgetPage()
		let first = try makeModel("sku-1", page: page)
		let second = try makeModel("sku-2", page: page)
		await first.onAppear()
		await second.onAppear()

		first.play()
		let firstPlayer = try #require(players.last("sku-1"))
		second.play()
		players.last("sku-2")?.ready()
		firstPlayer.ready()

		#expect(!firstPlayer.isPlaying)
		#expect(firstPlayer.isReleased)
		#expect(second.state == .playing)
	}

	@Test("autoplay does not start on a page left while the audio was preparing")
	func autoplayAfterPageLeft() async throws {
		players.readyOnLoad = false
		let widget = try makeModel("sku-1", page: WidgetPage(), options: .init(autoplay: true))
		await widget.onAppear()
		widget.pageLeft(.background)
		players.last("sku-1")?.ready()

		#expect(players.last("sku-1")?.isPlaying == false)
	}

	@Test("the last widget gone from a page already left ends it all the same")
	func lastGoneAfterExit() async throws {
		let page = WidgetPage()
		var widget: WidgetViewModel? = try makeModel("sku-1", page: page)
		await widget?.onAppear()
		widget?.pageLeft(.covered)
		await settle()
		widget = nil
		await settle()

		let next = try makeModel("sku-2", page: page)
		page.shown()
		await next.onAppear()
		await settle()
		#expect(stats.labels == ["printed:sku-1", "exit:sku-1", "printed:sku-2"])
		#expect(stats.sent.last?.sessionId != stats.sent.first?.sessionId)
	}

	@Test("a view leaving does not cancel its load, and shown again it waits for the same load")
	func loadOutlivesView() async throws {
		let widget = try makeModel("sku-1", page: WidgetPage())
		let firstView = Task { await widget.onAppear() }
		firstView.cancel()
		await widget.onAppear()

		guard case .visible = widget.state else {
			Issue.record("expected visible, got \(widget.state)")
			return
		}
	}

	@Test("a paused widget sought then given back resumes at the sought position")
	func pausedSeekKept() async throws {
		let widget = try makeModel("sku-1", page: WidgetPage())
		await widget.onAppear()
		widget.play()
		players.last("sku-1")?.progress(3_000)
		widget.pause()
		widget.seek(toRatio: 0.75)
		widget.onDisappear()
		#expect(players.last("sku-1")?.isReleased == true)

		widget.play()
		#expect(players.last("sku-1")?.seeks == [0.75])
	}

	@Test("a widget coming on a covered screen whose widgets all went shows its page again")
	func replacementShowsPage() async throws {
		let page = WidgetPage()
		var before: WidgetViewModel? = try makeModel("sku-1", page: page)
		await before?.onAppear()
		before?.pageLeft(.covered)
		await settle()
		before = nil
		await settle()

		let after = try makeModel("sku-2", page: page)
		await after.onAppear()
		after.pageShown(.covered)
		#expect(!page.isLeft)
		after.pageLeft(.covered)
		await settle()
		#expect(stats.labels == ["printed:sku-1", "exit:sku-1", "printed:sku-2", "exit:sku-2"])
	}

	@Test("a page left without a listen reports -1, like the web")
	func exitWithoutListen() async throws {
		let widget = try makeModel("sku-1", page: WidgetPage())
		await widget.onAppear()
		widget.pageLeft(.covered)
		await settle()

		#expect(stats.sent.last?.listeningMilestone == -1)
	}

	@Test("listened to 90 percent counts as listened to the end, like the web")
	func ninetyPercentIsComplete() async throws {
		let widget = try makeModel("sku-1", page: WidgetPage())
		await widget.onAppear()
		widget.play()
		players.last("sku-1")?.progress(10_800)
		await settle()

		#expect(stats.labels.contains("played-100:sku-1"))
	}

	@Test("the app back while its screen is still covered leaves the page left")
	func foregroundWhileCovered() async throws {
		let page = WidgetPage()
		let first = try makeModel("sku-1", page: page)
		await first.onAppear()
		first.pageLeft(.covered)
		let second = try makeModel("sku-2", page: page)
		await second.onAppear()
		second.pageLeft(.background)
		second.pageShown(.background)
		#expect(page.isLeft)

		first.pageShown(.covered)
		#expect(!page.isLeft)
	}

	@Test("without preloadAudio the audio is read only on play, and does not autoplay, like the web")
	func noPreload() async throws {
		let widget = try makeModel(
			"sku-1",
			page: WidgetPage(),
			options: .init(autoplay: true),
			behavior: WidgetBehaviorConfigDTO(preloadAudio: false)
		)
		await widget.onAppear()
		widget.updateVisibility(visibleFraction: 1)
		#expect(players.last("sku-1") == nil)

		widget.play()
		#expect(players.last("sku-1") != nil)
		#expect(widget.state == .playing)
	}

	@Test("a widget joining its screen's page late keeps the session of what it sent")
	func adoptKeepsSession() async throws {
		let early = try makeModel("sku-1", page: nil)
		await early.onAppear()
		await settle()
		let shared = WidgetPage()
		early.adoptPage(shared)
		early.updateVisibility(visibleFraction: 1)
		await settle()

		#expect(stats.labels == ["printed:sku-1", "seen:sku-1"])
		#expect(Set(stats.sent.map(\.sessionId)).count == 1)
	}

	@Test("a widget joining its screen's page late brings what it sent")
	func adoptPage() async throws {
		let early = try makeModel("sku-1", page: nil)
		await early.onAppear()
		await settle()
		let shared = WidgetPage()
		let other = try makeModel("sku-1", page: shared)
		early.adoptPage(shared)
		await other.onAppear()
		await settle()

		#expect(stats.labels == ["printed:sku-1"])
	}
}

/// Creates the players of one product, recorded under its id.
@MainActor
private struct PlayerFor: EkooAudioPlayerFactory {
	let productId: String
	let players: PagePlayers

	func create() -> EkooAudioPlayer {
		players.productId = productId
		return players.create()
	}
}
