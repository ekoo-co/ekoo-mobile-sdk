import Combine
import Foundation
#if canImport(UIKit)
import UIKit
#endif

@MainActor
final class WidgetViewModel: ObservableObject {
	@Published private(set) var state: EkooWidgetState = .idle
	@Published private(set) var resolvedWidget: ResolvedWidgetData?
	@Published private(set) var styleContext: EkooStandaloneStyleContext = .default
	/// The web widget drawn, from the SDK configuration once the widget is loaded
	@Published private(set) var widgetVersion: EkooWidgetVersion = .v4
	/// The playback position, published apart: at each tick, only the views that show it are drawn again
	let progress = PlaybackProgress()
	/// Widget 5.0.0: the position shown, in ms
	var positionMs: Int64 { progress.positionMs }
	var progressRatio: Double { progress.progressRatio }
	var durationLabel: String { progress.durationLabel }
	/// Some of it inside the window, as last reported: the endless animations stop when it is not (scrolled
	/// away in a page). Until a first report, on screen
	@Published private(set) var isOnScreen = true
	/// The duration shown (the player's, else the stored one), in ms
	@Published private(set) var totalDurationMs: Int64 = 0
	/// Widget 5.0.0: a listen started once (its options can then be shown)
	@Published private(set) var hasListened = false
	/// Widget 5.0.0 on a touch screen: the options (speed, transcript) open on the first listen, the chevron toggles them
	@Published private(set) var isMoreOpen = false
	/// Widget 5.0.0: the options closed by hand during a listen; a listen no longer brings them back
	private var moreDismissed = false
	/// Widget 5.0.0: the index in `EkooV5Config.speeds`
	@Published private(set) var speedIndex = 0
	@Published private(set) var isTranscriptPresented = false
	@Published private(set) var hiddenReason: String?
	/// Another screen is over the widget's: the bubble, which floats above every screen, hides
	@Published private(set) var isPageCovered = false

	let widgetId: String
	let productId: String
	/// The bubble (`data-ekoo-type="sticky"`): its config and its stats are the sticky ones
	let isSticky: Bool
	let locale: String
	let variant: String
	let options: EkooWidgetOptions

	var eventHandler: EkooEventHandler?
	private let productService: EkooProductServing
	private let statsService: EkooStatsServing
	private let audioPlayerFactory: EkooAudioPlayerFactory
	private let randomPercentageProvider: () -> Double
	private let clock: () -> Int64
	private let deviceTypeProvider: () -> String
	private let playback: WidgetPlayback

	private(set) var productInternalId: String?
	private(set) var reviewId: String?
	/// Kept apart so that `deinit`, which is not on the main actor, can still stop them.
	private let teardown = Teardown()
	private var statsTracker: WidgetStatsTracker? {
		get { teardown.tracker }
		set { teardown.tracker = newValue }
	}
	/// Created once the widget is on screen (or for autoplay), like the web's audio with `preload="metadata"`,
	/// and given back when it leaves the screen idle, or is off screen when another widget plays: a list of
	/// widgets holds the players of the widgets shown and of the one playing.
	private var audioPlayer: EkooAudioPlayer? {
		get { teardown.player }
		set { teardown.player = newValue }
	}
	private var audioURL: String?
	/// Where a paused audio resumes once its player is created again.
	private var pendingSeekRatio: Double?
	/// The current player is ready: a seek goes to it, else waits for it.
	private var isPlayerReady = false
	/// A player gave its duration once: shown since, and not reset by a player created again.
	private var hasPlayerDuration = false
	/// Asked to play, its player still preparing.
	private var pendingStart = false
	/// A play asked for, its player not started yet (`pendingAudioStart`)
	var isStartPending: Bool { pendingStart }
	private var hasAutoplayed = false
	/// The screen's page, shared with the other widgets shown there once the view finds its screen.
	private(set) var page: WidgetPage {
		get { teardown.page }
		set { teardown.page = newValue }
	}
	private var hasSentThreeSeconds = false
	private var sentPercentageMilestones: Set<Int> = []
	/// Duration stored with the audio (`duration_ms`), shown until the player reads the file's own.
	private var storedDurationMs: Int64 = 0
	/// Share of the widget inside the window, last reported by the view.
	private var visibleFraction: Double = 0
	private var hasRequestedSeen = false
	private var appStateObservers: Set<AnyCancellable> = []

	/// Like the web's IntersectionObserver threshold: `seen` once a tenth of the widget is on screen.
	static let seenVisibleFraction = 0.1

	private enum StatsAction {
		case resolved(ResolvedWidgetData)
		case visible
		case playStarted
		case send(@MainActor () async throws -> Void)
	}

	convenience init(
		productId: String,
		locale: String,
		variant: String = "default",
		options: EkooWidgetOptions = .init(),
		eventHandler: EkooEventHandler? = nil
	) throws {
		try self.init(
			productId: productId,
			locale: locale,
			variant: variant,
			options: options,
			eventHandler: eventHandler,
			productService: CachingProductService(inner: URLSessionProductService()),
			statsService: OutboxStatsService(),
			audioPlayerFactory: AVFoundationAudioPlayerFactory(),
			randomPercentageProvider: { Double.random(in: 0..<100) },
			clock: { Int64(Date().timeIntervalSince1970 * 1000) }
		)
	}

	init(
		productId: String,
		locale: String,
		variant: String = "default",
		options: EkooWidgetOptions = .init(),
		eventHandler: EkooEventHandler? = nil,
		productService: EkooProductServing = CachingProductService(inner: URLSessionProductService()),
		statsService: EkooStatsServing = OutboxStatsService(),
		audioPlayerFactory: EkooAudioPlayerFactory = AVFoundationAudioPlayerFactory(),
		randomPercentageProvider: @escaping () -> Double = { Double.random(in: 0..<100) },
		clock: @escaping () -> Int64 = { Int64(Date().timeIntervalSince1970 * 1000) },
		deviceTypeProvider: @escaping () -> String = {
			#if canImport(UIKit)
			return UIDevice.current.userInterfaceIdiom == .pad ? "tablet" : "mobile"
			#else
			return "mobile"
			#endif
		},
		page: WidgetPage? = nil,
		playback: WidgetPlayback = .shared,
		isSticky: Bool = false
	) throws {
		guard !productId.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty else {
			throw EkooSdkError.invalidProductId
		}

		self.widgetId = UUID().uuidString
		self.isSticky = isSticky
		self.productId = productId
		self.locale = locale
		self.variant = variant
		self.options = options
		self.eventHandler = eventHandler
		self.productService = productService
		self.statsService = statsService
		self.audioPlayerFactory = audioPlayerFactory
		self.randomPercentageProvider = randomPercentageProvider
		self.clock = clock
		self.deviceTypeProvider = deviceTypeProvider
		self.playback = playback
		teardown.page = page ?? WidgetPage(clock: clock)
		teardown.memberId = ObjectIdentifier(self)
		if options.listPage { self.page.isListPage = true }
		self.page.join(self)
		playback.register(self)
		observeAppState()
	}

	/// The widget's view is gone for good (its screen closed, or replaced by other content): like a web widget
	/// removed from its page, the audio stops and it leaves the page; the last one gone ends the page, which
	/// sends its exit.
	deinit {
		let teardown = teardown
		Task { @MainActor in
			teardown.player?.release()
			#if canImport(UIKit)
			teardown.probe?.detach()
			#endif
			if let memberId = teardown.memberId,
				let sendExit = teardown.page?.leave(memberId, tracker: teardown.tracker) {
				try? await sendExit()
			}
		}
	}

	/// Joins the page of the screen it is shown on, shared by the widgets there (see `followPage(of:)`).
	func adoptPage(_ shared: WidgetPage) {
		let current = page
		guard shared !== current else { return }
		shared.adopt(self, from: current)
		page = shared
		statsTracker?.page = shared
	}

	var isPlaying: Bool { state == .playing }

	/// Another widget plays: this one pauses, and off screen gives back its player, resuming where it was. A
	/// start still waiting for its player is called off.
	func yieldPlayback() {
		if isPlaying { audioPlayer?.pause() }
		if pendingStart || visibleFraction < Self.seenVisibleFraction { releasePlayer() }
	}

	/// Playing, about to, or still to autoplay or read its duration: its player is not given back.
	private var keepsPlayer: Bool {
		isPlaying || pendingStart || (autoplays && !hasAutoplayed) || (preloads && storedDurationMs <= 0 && !hasPlayerDuration)
	}

	/// Autoplay asked by the host or by the widget's configuration, like the web's merged behavior.
	private var autoplays: Bool {
		(options.autoplay || styleContext.behavior.autoplay) && preloads
	}

	/// The audio is prepared before a play; off (`preloadAudio: false`), only on play, and no autoplay, like the web.
	private var preloads: Bool {
		styleContext.behavior.preloadAudio
	}

	/// The view is shown: loads the widget the first time; shown again (scrolled back), nothing changes.
	func onAppear() async {
		await loadOnce().value
	}

	/// The load, started at the first call with the configuration of that moment. It runs apart from the view's
	/// task: the view leaving (a list row scrolled away) does not cancel it, and shown again the view waits for it
	func loadOnce() -> Task<Void, Never> {
		let running = load ?? startLoad()
		load = running
		return running
	}

	private var load: Task<Void, Never>?
	private var hasSentLoadError = false

	/// Waits before the loads tried again after a network failure, in seconds
	var loadRetryDelays: [TimeInterval] = [15, 60]

	/// The widget's last place in the window, to see it again when only what clips it changes.
	private var lastFrame: CGRect?

	/// The view reports where the widget is in the window.
	func updateFrame(_ frame: CGRect) {
		lastFrame = frame
		updateVisibility(visibleFraction: WidgetVisibility.fraction(of: frame, region: visibleRegion()))
	}

	/// What clips the widget changed (a scroll view resized): its visible part is measured again.
	func clippingChanged() {
		guard let lastFrame else { return }
		updateFrame(lastFrame)
	}

	/// The view left the screen, scrolled away in a list or with its page: the widget is kept as it is, and
	/// like on the web the audio goes on. Leaving the page (another screen over it, app in the background)
	/// is reported apart, see `pageLeft`, and pauses the audio and sends `exit`.
	func onDisappear() {
		updateVisibility(visibleFraction: 0)
	}

	/// Share of the widget inside the window (0...1), reported by the view as it moves. `seen` is sent once,
	/// when a tenth of the resolved widget is on screen, like the web.
	func updateVisibility(visibleFraction: Double) {
		self.visibleFraction = visibleFraction
		if isOnScreen != (visibleFraction > 0) { isOnScreen = visibleFraction > 0 }
		if visibleFraction <= 0, !keepsPlayer { releasePlayer() }
		guard visibleFraction >= Self.seenVisibleFraction, resolvedWidget != nil else {
			return
		}
		if preloads { ensurePlayer() }
		guard !hasRequestedSeen else {
			return
		}

		hasRequestedSeen = true
		Task {
			await performStats(.visible)
		}
	}

	#if canImport(UIKit)
	private var pageProbe: PageAppearanceProbe? {
		get { teardown.probe }
		set { teardown.probe = newValue }
	}
	/// A view at the widget's place in the UIKit hierarchy, to find the views that clip it.
	private weak var markerView: UIView?

	/// Where the widget can be seen: its window, cut by the views that clip it (a scroll view shorter than the
	/// screen). Nil until the view is in a window.
	func visibleRegion() -> CGRect? {
		guard let view = markerView else { return nil }
		// Out of any window (its screen covered, another tab): nothing of it is seen
		guard let window = view.window else { return .zero }
		// The bubble floats above its screen: only the window clips it
		if isSticky { return window.bounds }
		var region = window.bounds
		var current = view.superview
		while let ancestor = current, ancestor !== window {
			if ancestor.clipsToBounds {
				region = region.intersection(ancestor.convert(ancestor.bounds, to: window))
			}
			current = ancestor.superview
		}
		return region
	}

	/// A sticky bubble's: the bars of its screen may have changed
	var onPageInsetsChange: (() -> Void)?

	/// Follows the screen the widget is on, from one of its views: a scroll does not leave the page, another
	/// screen pushed or presented over it does.
	func followPage(of view: UIView) {
		markerView = view
		(view as? WindowMarkerView)?.onClippingChange = { [weak self] in self?.clippingChanged() }
		guard let pageController = PageAppearanceProbe.page(containing: view), pageProbe?.parent !== pageController else {
			return
		}

		// Its page first: a probe attached to a shown screen reports it at once, to that page
		pageProbe?.detach()
		adoptPage(PageAppearanceProbe.sharedPage(of: pageController, clock: clock))
		pageProbe = PageAppearanceProbe.attach(to: pageController, model: self)
	}
	#else
	func visibleRegion() -> CGRect? { nil }
	#endif

	/// Kept by the page, not the widget: a widget that came while its screen was covered learns it there.
	func pageLeft(_ reason: PageLeftReason) {
		if reason == .covered { isPageCovered = true }
		// The page's playing widget pauses; its exit is built now, sent later: back on the page before the send
		// starts, a later exit is still sent. Once for the page, whichever of its widgets reports it.
		if let sendExit = page.left(reason) {
			Task {
				await performStats(.send(sendExit))
			}
		}
	}

	func pageShown(_ reason: PageLeftReason) {
		if reason == .covered { isPageCovered = false }
		page.shown(reason)
	}

	/// Going to the background leaves the page, like a hidden web page; coming back shows it again.
	private func observeAppState() {
		#if canImport(UIKit)
		NotificationCenter.default.publisher(for: UIApplication.didEnterBackgroundNotification)
			.sink { [weak self] _ in
				MainActor.assumeIsolated { self?.pageLeft(.background) }
			}
			.store(in: &appStateObservers)
		NotificationCenter.default.publisher(for: UIApplication.willEnterForegroundNotification)
			.sink { [weak self] _ in
				MainActor.assumeIsolated { self?.pageShown(.background) }
			}
			.store(in: &appStateObservers)
		#endif
	}

	func play() {
		playback.claim(self)
		// Set before the player is created: one ready at once must not be given back as idle
		pendingStart = true
		guard let player = ensurePlayer() else {
			pendingStart = false
			return
		}
		player.play()
	}

	func pause() {
		// Paused before its player was ready: the start is called off
		pendingStart = false
		audioPlayer?.pause()
	}

	func stop() {
		pendingStart = false
		audioPlayer?.stop()
	}

	func seek(toRatio ratio: Double) {
		let ratio = max(0, min(1, ratio))
		// Kept here too: paused, the player reports no progress, and a player given back resumes from here
		progress.update(positionMs: Int64(Double(totalDurationMs) * ratio), ratio: ratio)
		if let audioPlayer, isPlayerReady {
			audioPlayer.seek(toRatio: ratio)
		} else {
			pendingSeekRatio = ratio
			ensurePlayer()
		}
	}

	/// Widget 5.0.0: the chevron shows or hides the options
	func toggleMore() {
		isMoreOpen.toggle()
		if isPlaying { moreDismissed = !isMoreOpen }
	}

	/// Widget 5.0.0: a touch elsewhere on the screen closes the options, as closing them by hand
	func closeMore() {
		guard isMoreOpen else { return }
		isMoreOpen = false
		if isPlaying { moreDismissed = true }
	}

	/// Widget 5.0.0: the next speed, for this play and the next ones
	func cycleSpeed() {
		speedIndex = (speedIndex + 1) % EkooV5Config.speeds.count
		audioPlayer?.setRate(EkooV5Config.speeds[speedIndex])
	}

	func openTranscript() {
		isTranscriptPresented = true
		dispatch(type: .transcriptOpened)
	}

	func closeTranscript() {
		isTranscriptPresented = false
		dispatch(type: .transcriptClosed)
	}

	func emitMilestone(_ milestone: EkooPlayedMilestone) {
		dispatch(type: .playMilestone, milestone: milestone)
		Task {
			await performStatsMilestone(milestone)
		}
	}

	private func dispatch(
		type: EkooWidgetEventType,
		productInternalId: String? = nil,
		reviewId: String? = nil,
		reason: String? = nil,
		milestone: EkooPlayedMilestone? = nil,
		error: EkooSdkError? = nil,
		review: EkooPublicReview? = nil
	) {
		eventHandler?(
			EkooWidgetEvent(
				type: type,
				widgetId: widgetId,
				productId: productId,
				// Those of the widget once resolved, on every event as on Android
				productInternalId: productInternalId ?? self.productInternalId,
				reviewId: reviewId ?? self.reviewId,
				reason: reason,
				milestone: milestone,
				error: error,
				review: review
			)
		)
	}

	/// Fetches the product without holding the model: a widget gone meanwhile (its view removed) is released at
	/// once, and sends nothing for it, like the web's widget no longer connected.
	private func startLoad() -> Task<Void, Never> {
		state = .loading
		let request: Task<ProductResponseDTO?, Error>
		// The answer is read, and its stats and audio sent, with the configuration it was asked with: an
		// environment switched meanwhile never gets another one's product
		var asked: EkooSdkConfiguration?
		do {
			let configuration = try EkooSDK.configuration()
			asked = configuration
			let service = productService
			let productId = productId, locale = locale, variant = variant
			// The bubble exists in widget 5.0.0 only: its route, whatever the SDK draws in page
			let version: EkooWidgetVersion = isSticky ? .v5 : configuration.widgetVersion
			request = Task {
				try await service.fetchProduct(
					baseUrl: configuration.baseUrl,
					websiteId: configuration.websiteId,
					productId: productId,
					locale: locale,
					variant: variant,
					apiKey: configuration.apiKey,
					version: version
				)
			}
		} catch {
			request = Task { throw error }
		}
		return Task { [weak self, asked] in
			let result = await request.result
			await self?.finishLoad(result, configuration: asked)
		}
	}

	private func finishLoad(_ result: Result<ProductResponseDTO?, Error>, configuration asked: EkooSdkConfiguration?) async {
		do {
			let product = try result.get()
			let configuration = try asked ?? EkooSDK.configuration()

			guard let product else {
				state = .hidden(reason: "noMatchingProduct")
				hiddenReason = "noMatchingProduct"
				dispatch(type: .hidden, reason: "noMatchingProduct")
				return
			}

			switch WidgetResolver.resolve(
				product: product,
				requestedReviewId: options.reviewId,
				locale: locale,
				randomPercentage: randomPercentageProvider(),
				sticky: isSticky
			) {
			case .success(let resolved):
				productInternalId = resolved.productInternalId
				reviewId = resolved.review.id
				resolvedWidget = resolved
				// The bubble exists in widget 5.0.0 only
				widgetVersion = isSticky ? .v5 : configuration.widgetVersion
				// A v5 answer read as v4 would bring values of the same name, and variations of any type: v5 starts
				// from the defaults and takes the behavior both widgets share (opening, transcript, audio) from its own
				styleContext = EkooStandaloneStyleContext.resolve(
					base: nil,
					variation: widgetVersion == .v5 ? nil : resolved.remoteConfig
				)
				if widgetVersion == .v5 {
					let v5 = resolved.v5Config
					styleContext.behavior.direction = v5.isReverse ? "reverse" : "normal"
					styleContext.behavior.showImage = v5.showImage
					styleContext.behavior.alwaysOpen = v5.alwaysOpen
					styleContext.behavior.showTranscript = v5.showTranscript
					styleContext.behavior.autoplay = v5.autoplay
					styleContext.behavior.preloadAudio = v5.preloadAudio
				}
				if options.alwaysOpen {
					styleContext.behavior.alwaysOpen = true
				}
				if options.showTranscript {
					styleContext.behavior.showTranscript = true
				}
				hiddenReason = nil
				statsTracker = WidgetStatsTracker(
					configuration: configuration,
					statsService: statsService,
					widgetId: widgetId,
					productRef: productId,
					locale: locale,
					variant: variant,
					clock: clock,
					deviceTypeProvider: deviceTypeProvider,
					page: page,
					widgetType: isSticky ? "sticky" : "standalone"
				)
				storedDurationMs = Self.storedDuration(of: resolved.review)
				totalDurationMs = storedDurationMs
				audioURL = resolveAudioURL(baseURL: configuration.baseUrl, audioURL: resolved.review.audioUrl)
				resetMilestones()
				// On screen it prepares its audio, like the web; without a stored duration, the player reads it
				// Shown before its player can report (an autoplay starting, an error): this never undoes them
				state = .visible(resolved)
				// Told before anything its player or its stats do: the app never hears `playStarted` first
				dispatch(
					type: .visible,
					productInternalId: resolved.productInternalId,
					reviewId: resolved.review.id,
					review: EkooPublicReview(review: resolved.review)
				)
				if preloads, autoplays || storedDurationMs <= 0 || visibleFraction >= Self.seenVisibleFraction {
					ensurePlayer()
				}
				await performStats(.resolved(resolved))
				if visibleFraction >= Self.seenVisibleFraction, !hasRequestedSeen {
					hasRequestedSeen = true
					await performStats(.visible)
				}
			case .failure(let error):
				let reason = error.message
				state = .hidden(reason: reason)
				hiddenReason = reason
				dispatch(type: .hidden, reason: reason, error: error)
			}
		} catch let error as EkooSdkError {
			state = .hidden(reason: error.message)
			hiddenReason = error.message
			dispatch(type: .error, reason: error.message, error: error)
		} catch {
			let sdkError = EkooSdkError.network(message: error.localizedDescription)
			state = .hidden(reason: "loadError")
			hiddenReason = "loadError"
			// Told once: the retries that fail too are silent, one that succeeds tells `visible`
			if !hasSentLoadError {
				hasSentLoadError = true
				dispatch(type: .error, reason: "loadError", error: sdkError)
			}
			retryLoad()
		}
	}

	/// No network, or a server failure: loaded again when the view is shown again, and by itself a few times, for
	/// a screen opened offline and kept open. A definitive answer (no review, a wrong site) is not asked again.
	private func retryLoad() {
		load = nil
		guard !loadRetryDelays.isEmpty else { return }
		let delay = loadRetryDelays.removeFirst()
		Task { [weak self] in
			try? await Task.sleep(nanoseconds: UInt64(delay * 1_000_000_000))
			_ = self?.loadOnce()
		}
	}

	@discardableResult
	private func ensurePlayer() -> EkooAudioPlayer? {
		if let audioPlayer { return audioPlayer }
		guard let audioURL else { return nil }
		let player = audioPlayerFactory.create()
		audioPlayer = player
		isPlayerReady = false
		player.listener = self
		if speedIndex > 0 { player.setRate(EkooV5Config.speeds[speedIndex]) }
		player.load(url: audioURL)
		return player
	}

	/// Gives back the player; a paused audio resumes where it was once played again.
	private func releasePlayer() {
		guard let player = audioPlayer else { return }
		if state == .paused, pendingSeekRatio == nil { pendingSeekRatio = progressRatio }
		player.listener = nil
		player.release()
		audioPlayer = nil
		isPlayerReady = false
		pendingStart = false
	}

	private func resolveAudioURL(baseURL: URL, audioURL: String) -> String {
		if audioURL.hasPrefix("http://") || audioURL.hasPrefix("https://") {
			return audioURL
		}

		return baseURL.appending(path: audioURL).absoluteString
	}

	private func handleProgress(positionMs: Int64, durationMs: Int64) {
		let displayedDurationMs = durationMs > 0 ? durationMs : storedDurationMs
		progress.update(
			positionMs: positionMs,
			ratio: displayedDurationMs > 0 ? min(max(Double(positionMs) / Double(displayedDurationMs), 0), 1) : 0,
			durationLabel: formatDuration(positionMs: positionMs, durationMs: durationMs)
		)
		// Published only when it changes: a tick would otherwise draw the whole widget again
		if totalDurationMs != displayedDurationMs { totalDurationMs = displayedDurationMs }

		if positionMs >= 3_000, !hasSentThreeSeconds {
			hasSentThreeSeconds = true
			handleAutomaticMilestone(.played3Seconds)
		}

		guard durationMs > 0 else {
			return
		}

		let ratio = Double(positionMs) / Double(durationMs)
		// Every milestone passed, in order: a jump from 20% to 55% sends played-25 then played-50.
		// Like the web: listened to the end from 90%
		for step in Self.percentageMilestones where ratio >= step.reached {
			handlePercentageMilestone(step.percentage, milestone: step.milestone)
		}
	}

	/// The share listened to for each milestone, in order
	private static let percentageMilestones: [(reached: Double, percentage: Int, milestone: EkooPlayedMilestone)] = [
		(0.25, 25, .played25), (0.5, 50, .played50), (0.75, 75, .played75), (0.9, 100, .played100),
	]

	private func handlePercentageMilestone(_ percentage: Int, milestone: EkooPlayedMilestone) {
		guard sentPercentageMilestones.insert(percentage).inserted else {
			return
		}

		handleAutomaticMilestone(milestone)
	}

	private func handleAutomaticMilestone(_ milestone: EkooPlayedMilestone) {
		dispatch(type: .playMilestone, milestone: milestone)
		Task {
			await performStatsMilestone(milestone)
		}
	}

	private func performStatsMilestone(_ milestone: EkooPlayedMilestone) async {
		guard let tracker = statsTracker else {
			return
		}

		do {
			try await tracker.onMilestone(milestone)
		} catch {
			try? EkooSDK.configuration().logger?(
				EkooLogEvent(
					level: .warning,
					message: "Failed to send widget milestone stats for \(widgetId): \(error.localizedDescription)"
				)
			)
		}
	}

	private func resetMilestones() {
		hasSentThreeSeconds = false
		sentPercentageMilestones.removeAll()
		progress.update(positionMs: 0, ratio: 0, durationLabel: formatDuration(positionMs: 0, durationMs: 0))
	}

	/// Remaining time; the player's duration when it has one, else the stored one.
	private func formatDuration(positionMs: Int64, durationMs: Int64) -> String {
		let displayedDurationMs = durationMs > 0 ? durationMs : storedDurationMs
		guard displayedDurationMs > 0 else { return "- 0:00" }
		let totalSeconds = max(0, Int((displayedDurationMs - positionMs) / 1_000))
		return "- \(totalSeconds / 60):" + String(format: "%02d", totalSeconds % 60)
	}

	private static func storedDuration(of review: ReviewDTO) -> Int64 {
		guard let durationMs = review.durationMs, durationMs.isFinite, durationMs > 0 else { return 0 }
		// A value out of range is not a duration: the player's own is shown
		return Int64(exactly: durationMs.rounded()) ?? 0
	}

	private func performStats(_ action: StatsAction) async {
		do {
			switch action {
			case .resolved(let resolved):
				try await statsTracker?.onResolved(resolved)
			case .visible:
				try await statsTracker?.onVisible()
			case .playStarted:
				try await statsTracker?.onPlayStarted()
			case .send(let send):
				// The page's exit, maybe built by another of its widgets
				try await send()
			}
		} catch {
			try? EkooSDK.configuration().logger?(
				EkooLogEvent(
					level: .warning,
					message: "Failed to send widget stats for \(widgetId): \(error.localizedDescription)"
				)
			)
		}
	}
}

extension WidgetViewModel: EkooAudioPlayerListener {
	func onReady(durationMs: Int64) {
		let resumeAt = pendingSeekRatio
		pendingSeekRatio = nil
		if let resumeAt, resumeAt > 0 {
			audioPlayer?.seek(toRatio: resumeAt)
			progress.update(durationLabel: formatDuration(positionMs: Int64(Double(durationMs) * resumeAt), durationMs: durationMs))
		} else if !hasPlayerDuration {
			progress.update(durationLabel: formatDuration(positionMs: 0, durationMs: durationMs))
		}
		if durationMs > 0, totalDurationMs != durationMs { totalDurationMs = durationMs }
		isPlayerReady = true
		hasPlayerDuration = true
		if autoplays, !hasAutoplayed {
			hasAutoplayed = true
			// Not on a page left meanwhile (another screen, background)
			if !page.isLeft { play() }
		}
		// Prepared for its duration or an autoplay while it left the screen: not needed any more
		if visibleFraction <= 0, !keepsPlayer { releasePlayer() }
	}

	func onPlaying() {
		pendingStart = false
		state = .playing
		// Widget 5.0.0 on a touch screen: a listen shows its options (unless closed by hand), its pause or end hides them
		if widgetVersion == .v5, !moreDismissed { isMoreOpen = true }
		hasListened = true
		hiddenReason = nil
		Task {
			await performStats(.playStarted)
		}
		dispatch(type: .playStarted)
	}

	func onPaused() {
		pendingStart = false
		state = .paused
		isMoreOpen = false
		dispatch(type: .playPaused)
	}

	func onStopped() {
		state = .stopped
		isMoreOpen = false
		progress.update(positionMs: 0, ratio: 0)
		dispatch(type: .playStopped)
	}

	func onCompleted() {
		// The milestones its progress did not already reach, each once
		for step in Self.percentageMilestones {
			handlePercentageMilestone(step.percentage, milestone: step.milestone)
		}
		audioPlayer?.seek(toRatio: 0)
		state = .stopped
		isMoreOpen = false
		progress.update(positionMs: 0, ratio: 0)
		dispatch(type: .playStopped)
	}

	func onProgress(positionMs: Int64, durationMs: Int64) {
		handleProgress(positionMs: positionMs, durationMs: durationMs)
	}

	func onError(message: String) {
		// A failed player is given back: hidden, the widget no longer reports leaving the screen
		releasePlayer()
		state = .hidden(reason: "loadError")
		hiddenReason = message
		dispatch(type: .error, reason: "loadError", error: .network(message: message))
	}
}

extension WidgetViewModel: WidgetPageMember {
	var pageTracker: WidgetStatsTracker? { statsTracker }

	func onPageLeft() {
		if isPlaying { audioPlayer?.pause() }
		// A start still waiting for its player must not play on a page left
		if pendingStart { releasePlayer() }
	}
}

/// The player, stats and page of a widget, reachable from its model's `deinit`.
private final class Teardown: @unchecked Sendable {
	var player: EkooAudioPlayer?
	var tracker: WidgetStatsTracker?
	var page: WidgetPage!
	var memberId: ObjectIdentifier?
	#if canImport(UIKit)
	weak var probe: PageAppearanceProbe?
	#endif
}

/// The playback position and the remaining time, apart from the widget's state: they change at each tick (4 times a
/// second), and only the views that show them observe it. Each value is published only when it changes.
@MainActor
final class PlaybackProgress: ObservableObject {
	@Published private(set) var positionMs: Int64 = 0
	@Published private(set) var progressRatio: Double = 0
	@Published private(set) var durationLabel = "- 0:00"

	fileprivate func update(positionMs: Int64? = nil, ratio: Double? = nil, durationLabel: String? = nil) {
		if let positionMs, positionMs != self.positionMs { self.positionMs = positionMs }
		if let ratio, ratio != progressRatio { progressRatio = ratio }
		if let durationLabel, durationLabel != self.durationLabel { self.durationLabel = durationLabel }
	}
}
