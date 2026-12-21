package co.ekoo.sdk.ui

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.ekoo.sdk.audio.AndroidMediaPlayerFactory
import co.ekoo.sdk.audio.EkooAudioPlayer
import co.ekoo.sdk.audio.EkooAudioPlayerFactory
import co.ekoo.sdk.EkooLogEvent
import co.ekoo.sdk.EkooLogLevel
import co.ekoo.sdk.EkooSdkError
import co.ekoo.sdk.EkooSdk
import co.ekoo.sdk.EkooWidgetVersion
import co.ekoo.sdk.model.EkooV5Config
import co.ekoo.sdk.model.EkooPlayedMilestone
import co.ekoo.sdk.model.EkooPublicReview
import co.ekoo.sdk.model.EkooWidgetEvent
import co.ekoo.sdk.model.EkooWidgetEventType
import co.ekoo.sdk.model.EkooWidgetOptions
import co.ekoo.sdk.model.EkooWidgetState
import co.ekoo.sdk.model.ResolvedWidgetData
import co.ekoo.sdk.model.ReviewDto
import co.ekoo.sdk.network.EkooProductService
import co.ekoo.sdk.network.CachingProductService
import co.ekoo.sdk.network.HttpUrlConnectionProductService
import co.ekoo.sdk.stats.EkooStatsService
import co.ekoo.sdk.stats.WidgetPage
import co.ekoo.sdk.stats.WidgetStatsTracker
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal class WidgetViewModel internal constructor(
	internal val productId: String,
	internal val locale: String,
	private val variant: String,
	private val options: EkooWidgetOptions,
	private val deviceType: String = "mobile",
	/** Only seeds [eventHandler]: kept as a field, the host's first callback (and the screen it captures) would
	 * outlive a rotation */
	onEvent: ((EkooWidgetEvent) -> Unit)? = null,
	private val productService: EkooProductService = CachingProductService(HttpUrlConnectionProductService()),
	private val statsService: EkooStatsService,
	private val audioPlayerFactory: EkooAudioPlayerFactory = AndroidMediaPlayerFactory(),
	private val randomPercentageProvider: () -> Double = { kotlin.random.Random.nextDouble(0.0, 100.0) },
	private val clock: () -> Long = { System.currentTimeMillis() },
	private val launchAsyncOverride: ((suspend () -> Unit) -> Unit)? = null,
	/** The screen's page, shared with the other widgets shown there; its own page when null. */
	sharedPage: WidgetPage?,
	/** The bubble (`data-ekoo-type="sticky"`): its config and its stats are the sticky ones */
	internal val isSticky: Boolean = false,
	/** The app's package name, sent as the stats' source */
	private val appIdentifier: String = ""
) : ViewModel() {

	constructor(
		productId: String,
		locale: String,
		variant: String,
		options: EkooWidgetOptions,
		deviceType: String = "mobile",
		onEvent: ((EkooWidgetEvent) -> Unit)? = null,
		productService: EkooProductService = CachingProductService(HttpUrlConnectionProductService()),
		statsService: EkooStatsService,
		audioPlayerFactory: EkooAudioPlayerFactory = AndroidMediaPlayerFactory(),
		randomPercentageProvider: () -> Double = { kotlin.random.Random.nextDouble(0.0, 100.0) },
		clock: () -> Long = { System.currentTimeMillis() },
		launchAsyncOverride: ((suspend () -> Unit) -> Unit)? = null
	) : this(
		productId, locale, variant, options, deviceType, onEvent, productService, statsService, audioPlayerFactory,
		randomPercentageProvider, clock, launchAsyncOverride, sharedPage = null
	)

	internal val page: WidgetPage = sharedPage ?: WidgetPage(clock)

	/** How the page sees this widget. */
	private val pageMember = object : WidgetPage.Member {
		override val pageTracker: WidgetStatsTracker? get() = statsTracker
		override val isSticky: Boolean get() = this@WidgetViewModel.isSticky
		override fun onReplaced() {
			retire()
		}

		override fun onPageLeft() {
			if (isPlaying) audioPlayer?.pause()
			// A start still waiting for its player must not play on a page left
			if (pendingStart) releasePlayer()
		}
	}

	private val _state = MutableStateFlow<EkooWidgetState>(EkooWidgetState.Idle)
	val state: StateFlow<EkooWidgetState> = _state.asStateFlow()

	private val _progressRatio = MutableStateFlow(0f)
	val progressRatio: StateFlow<Float> = _progressRatio.asStateFlow()

	private val _durationLabel = MutableStateFlow("- 0:00")
	/** Duration stored with the audio (`duration_ms`), shown until the player reads the file's own. */
	private var storedDurationMs: Long = 0L
	val durationLabel: StateFlow<String> = _durationLabel.asStateFlow()

	private val _isTranscriptPresented = MutableStateFlow(false)
	val isTranscriptPresented: StateFlow<Boolean> = _isTranscriptPresented.asStateFlow()

	private val _styleContext = MutableStateFlow(EkooStandaloneStyleContext.default)
	internal val styleContext: StateFlow<EkooStandaloneStyleContext> = _styleContext.asStateFlow()
	private val _widgetVersion = MutableStateFlow(EkooWidgetVersion.V4)
	/** The web widget drawn, from the SDK configuration once the widget is loaded */
	internal val widgetVersion: StateFlow<EkooWidgetVersion> = _widgetVersion.asStateFlow()

	// Widget 5.0.0: the position and the duration shown (the player's, else the stored one), in ms
	private val _positionMs = MutableStateFlow(0L)
	internal val positionMs: StateFlow<Long> = _positionMs.asStateFlow()
	private val _totalDurationMs = MutableStateFlow(0L)
	internal val totalDurationMs: StateFlow<Long> = _totalDurationMs.asStateFlow()
	/** Widget 5.0.0: a listen started once (its options can then be shown) */
	private val _hasListened = MutableStateFlow(false)
	internal val hasListened: StateFlow<Boolean> = _hasListened.asStateFlow()
	/** Widget 5.0.0 on a touch screen: the options (speed, transcript) open on the first listen, the chevron toggles them */
	private val _isMoreOpen = MutableStateFlow(false)
	internal val isMoreOpen: StateFlow<Boolean> = _isMoreOpen.asStateFlow()
	/** Widget 5.0.0: the options closed by hand during a listen; a listen no longer brings them back */
	private var moreDismissed = false
	/** Widget 5.0.0: the index in [EkooV5Config.SPEEDS] */
	private val _speedIndex = MutableStateFlow(0)
	internal val speedIndex: StateFlow<Int> = _speedIndex.asStateFlow()

	private val _resolvedWidget = MutableStateFlow<ResolvedWidgetData?>(null)
	val resolvedWidget: StateFlow<ResolvedWidgetData?> = _resolvedWidget.asStateFlow()

	val widgetId: String = UUID.randomUUID().toString()
	var productInternalId: String? = null
		private set
	var reviewId: String? = null
		private set

	private var hasLoaded = false
	private var statsTracker: WidgetStatsTracker? = null
	/**
	 * Created once the widget is on screen (or for autoplay), like the web's audio with `preload="metadata"`, and
	 * given back when it leaves the screen idle, or is off screen when another widget plays: a list of widgets
	 * holds the players of the widgets shown and of the one playing.
	 */
	private var audioPlayer: EkooAudioPlayer? = null
	private var audioUrl: String? = null
	/** Where a paused audio resumes once its player is created again. */
	private var pendingSeekRatio: Float? = null
	/** The current player is ready: a seek goes to it, else waits for it. */
	private var isPlayerReady = false
	/** A player gave its duration once: shown since, and not reset by a player created again. */
	private var hasPlayerDuration = false
	private var hasAutoplayed = false
	/** Asked to play, its player still preparing. */
	private var pendingStart = false
	/** A play asked for, its player not started yet (`pendingAudioStart`) */
	internal val isStartPending: Boolean get() = pendingStart
	private var hasSentThreeSeconds = false
	private val sentPercentageMilestones = mutableSetOf<Int>()
	/** Share of the widget inside the window, last reported by the view. */
	private var visibleFraction = 0f
	private var hasRequestedSeen = false
	/** Gone for good from its page; shown again (a navigation taken for a removal), it joins it back. */
	private var retired = false
	private var followedLifecycle: Pair<Lifecycle, LifecycleEventObserver>? = null
	/** Set again by the composable on each composition, so the host's latest callback gets the events. */
	internal var eventHandler: ((EkooWidgetEvent) -> Unit)? = onEvent

	init {
		if (productId.isBlank()) {
			throw EkooSdkError.InvalidProductId
		}
		if (options.listPage) page.isListPage = true
		page.join(pageMember)
		WidgetPlayback.register(this)
	}

	internal val isPlaying: Boolean get() = _state.value == EkooWidgetState.Playing

	/** Played or paused: a listen is going on, which a lazy list must not drop when scrolled away. */
	internal val isListening: Boolean
		get() = _state.value == EkooWidgetState.Playing || _state.value == EkooWidgetState.Paused

	/** The view is shown: loads the widget the first time; shown again (scrolled back), nothing changes. */
	suspend fun onAppear() {
		if (retired) {
			retired = false
			if (options.listPage) page.isListPage = true
			page.join(pageMember)
			WidgetPlayback.register(this)
			// Its page started again meanwhile: a new page for it, whose stats it sends again, like the web
			statsTracker?.let { tracker ->
				if (tracker.startOnNewPageIfNeeded()) {
					hasRequestedSeen = false
					hasSentThreeSeconds = false
					sentPercentageMilestones.clear()
					sendStatsSafely { onResolved(_resolvedWidget.value ?: return@sendStatsSafely) }
					if (visibleFraction >= SEEN_VISIBLE_FRACTION) {
						hasRequestedSeen = true
						sendStatsSafely { onVisible() }
					}
				}
			}
		}
		// The load runs in the model's scope: its view leaving (a lazy row scrolled away) does not cancel it, and
		// shown again the view waits for the same load
		val running = load ?: CompletableDeferred<Unit>().also { done ->
			load = done
			launchAsync {
				try {
					loadIfNeeded()
				} finally {
					done.complete(Unit)
				}
			}
		}
		running.await()
	}

	private var load: CompletableDeferred<Unit>? = null
	private var hasSentLoadError = false
	private var loadRetries = 0

	/** The view at [slot] (its saved id) now shows this model: one shown there before, for another product, is gone. */
	internal fun occupy(slot: String) {
		page.occupy(slot, pageMember)
	}

	/**
	 * The view left the composition, scrolled out of a lazy list or with its screen: the widget is kept as it
	 * is, and like on the web the audio goes on. Leaving the screen (another one over it, app in the
	 * background) is followed apart, see [followLifecycle], and pauses the audio and sends `exit`. Idle, it
	 * gives back its player.
	 */
	fun onDisappear() {
		updateVisibility(0f)
	}

	/**
	 * Share of the widget inside the window (0..1), reported by the view as it moves. `seen` is sent once,
	 * when a tenth of the resolved widget is on screen, like the web.
	 */
	fun updateVisibility(visibleFraction: Float) {
		this.visibleFraction = visibleFraction
		if (visibleFraction <= 0f && !keepsPlayer) releasePlayer()
		if (visibleFraction < SEEN_VISIBLE_FRACTION || _resolvedWidget.value == null) return
		if (preloads) ensurePlayer()
		if (hasRequestedSeen) return
		hasRequestedSeen = true
		launchAsync { sendStatsSafely { onVisible() } }
	}

	/**
	 * Follows the widget's screen: stopped (another screen over it, app in the background) it leaves the page,
	 * started again it shows it. A configuration change (rotation) is not a page change.
	 */
	internal fun followLifecycle(lifecycle: Lifecycle, isChangingConfigurations: () -> Boolean = { false }) {
		if (followedLifecycle?.first === lifecycle) return
		followedLifecycle?.let { (previous, observer) -> previous.removeObserver(observer) }
		val observer = LifecycleEventObserver { _, event ->
			when (event) {
				Lifecycle.Event.ON_STOP -> if (!isChangingConfigurations()) pageLeft()
				Lifecycle.Event.ON_START -> pageShown()
				Lifecycle.Event.ON_DESTROY -> unfollowLifecycle()
				else -> Unit
			}
		}
		followedLifecycle = lifecycle to observer
		lifecycle.addObserver(observer)
	}

	private fun unfollowLifecycle() {
		followedLifecycle?.let { (lifecycle, observer) -> lifecycle.removeObserver(observer) }
		followedLifecycle = null
	}

	/** Like leaving a web page: the page's playing widget pauses and its `exit` is sent, once for the page. */
	internal fun pageLeft() {
		page.left()?.let { send -> launchAsync { sendSafely(send) } }
	}

	internal fun pageShown() {
		page.shown()
	}

	/**
	 * Its view is gone for good (replaced in place, another product): like a web widget removed from its page,
	 * it stops and leaves the page. The last one gone ends the page, which sends its exit.
	 */
	internal fun retire() {
		if (retired) return
		retired = true
		if (isPlaying) audioPlayer?.pause()
		releasePlayer()
		WidgetPlayback.unregister(this)
		// Holds nothing of the host any more
		unfollowLifecycle()
		eventHandler = null
		page.leave(pageMember)?.let { send -> launchAsync { sendSafely(send) } }
		onRetired?.invoke()
	}

	/** Its screen forgets it once it is gone for good */
	internal var onRetired: (() -> Unit)? = null

	/**
	 * Another widget plays: this one pauses, and off screen gives back its player, resuming where it was. A
	 * start still waiting for its player is called off.
	 */
	internal fun yieldPlayback() {
		if (isPlaying) audioPlayer?.pause()
		if (pendingStart || visibleFraction < SEEN_VISIBLE_FRACTION) releasePlayer()
	}

	/** Autoplay asked by the host or by the widget's configuration, like the web's merged behavior. */
	private val autoplays: Boolean get() = (options.autoplay || _styleContext.value.behavior.autoplay) && preloads

	/** The audio is prepared before a play; off (`preloadAudio: false`), only on play, and no autoplay, like the web. */
	private val preloads: Boolean get() = _styleContext.value.behavior.preloadAudio

	/** Playing, about to, or still to autoplay or read its duration: its player is not given back. */
	private val keepsPlayer: Boolean
		get() = isPlaying || pendingStart || (autoplays && !hasAutoplayed) ||
			(preloads && storedDurationMs <= 0L && !hasPlayerDuration)

	fun play() {
		WidgetPlayback.claim(this)
		// Set before the player is created: one ready at once must not be given back as idle
		pendingStart = true
		val player = ensurePlayer() ?: run {
			pendingStart = false
			return
		}
		player.play()
	}

	fun pause() {
		// Paused before its player was ready: the start is called off
		pendingStart = false
		audioPlayer?.pause()
	}

	fun stop() {
		pendingStart = false
		audioPlayer?.stop()
	}

	fun seek(toRatio: Float) {
		val ratio = toRatio.coerceIn(0f, 1f)
		val player = audioPlayer
		// Kept here too: paused, the player reports no progress, and a player given back resumes from here
		_progressRatio.value = ratio
		_positionMs.value = (_totalDurationMs.value * ratio).toLong()
		if (player != null && isPlayerReady) {
			player.seek(ratio)
		} else {
			pendingSeekRatio = ratio
			ensurePlayer()
		}
	}

	/** Widget 5.0.0: the chevron shows or hides the options */
	internal fun toggleMore() {
		// The touch on the chevron that just closed them from outside their popup: it is not to open them again
		if (!_isMoreOpen.value && System.nanoTime() - moreClosedAt < 400_000_000L) return
		_isMoreOpen.value = !_isMoreOpen.value
		if (_state.value == EkooWidgetState.Playing) moreDismissed = !_isMoreOpen.value
	}

	private var moreClosedAt = Long.MIN_VALUE / 2

	/** Widget 5.0.0: a touch elsewhere on the screen closes the options, as closing them by hand */
	internal fun closeMore() {
		if (!_isMoreOpen.value) return
		_isMoreOpen.value = false
		moreClosedAt = System.nanoTime()
		if (_state.value == EkooWidgetState.Playing) moreDismissed = true
	}

	private var ownTouchAt = Long.MIN_VALUE / 2

	/** Widget 5.0.0: a touch on the widget's pill, options or transcript */
	internal fun markOwnTouch() {
		ownTouchAt = System.nanoTime()
	}

	/**
	 * Widget 5.0.0: a touch outside a popup of the widget (its options, its transcript). A popup sees only that the
	 * touch is outside it: one on the widget's pill or its other popup, seen a moment later, is not outside the widget
	 * and closes nothing.
	 */
	internal fun outsideTouch(close: () -> Unit) {
		launchAsync {
			kotlinx.coroutines.delay(OUTSIDE_TOUCH_SETTLE_MS)
			if (System.nanoTime() - ownTouchAt > OUTSIDE_TOUCH_SETTLE_MS * 4 * 1_000_000L) close()
		}
	}

	/** Widget 5.0.0: the next speed, for this play and the next ones */
	internal fun cycleSpeed() {
		_speedIndex.value = (_speedIndex.value + 1) % EkooV5Config.SPEEDS.size
		audioPlayer?.setRate(EkooV5Config.SPEEDS[_speedIndex.value])
	}

	fun openTranscript() {
		_isTranscriptPresented.value = true
		dispatch(EkooWidgetEventType.TRANSCRIPT_OPENED)
	}

	fun closeTranscript() {
		_isTranscriptPresented.value = false
		dispatch(EkooWidgetEventType.TRANSCRIPT_CLOSED)
	}

	fun emitMilestone(milestone: EkooPlayedMilestone) {
		dispatch(EkooWidgetEventType.PLAY_MILESTONE, milestone = milestone)
		launchAsync {
			sendStatsSafely { onMilestone(milestone) }
		}
	}

	private fun dispatch(
		type: EkooWidgetEventType,
		productInternalId: String? = this.productInternalId,
		reviewId: String? = this.reviewId,
		reason: String? = null,
		milestone: EkooPlayedMilestone? = null,
		error: EkooSdkError? = null,
		review: EkooPublicReview? = null
	) {
		eventHandler?.invoke(
			EkooWidgetEvent(
				type = type,
				widgetId = widgetId,
				productId = productId,
				productInternalId = productInternalId,
				reviewId = reviewId,
				reason = reason,
				milestone = milestone,
				error = error,
				review = review
			)
		)
	}

	private suspend fun loadIfNeeded() {
		if (hasLoaded) return

		hasLoaded = true
		_state.value = EkooWidgetState.Loading

		try {
			val configuration = EkooSdk.requireConfiguration()
			val product = productService.fetchProduct(
				baseUrl = configuration.baseUrl,
				websiteId = configuration.websiteId,
				productId = productId,
				locale = locale,
				variant = variant,
				apiKey = configuration.apiKey,
				// The bubble exists in widget 5.0.0 only: its route, whatever the SDK draws in page
				version = if (isSticky) EkooWidgetVersion.V5 else configuration.widgetVersion
			)

			// Gone meanwhile (removed from its screen): nothing shown nor sent, like the web's widget no longer
			// connected. Shown again, it loads again.
			if (retired) {
				_state.value = EkooWidgetState.Idle
				hasLoaded = false
				load = null
				return
			}

			if (product == null) {
				_state.value = EkooWidgetState.Hidden("noMatchingProduct")
				dispatch(EkooWidgetEventType.HIDDEN, reason = "noMatchingProduct")
				return
			}

			WidgetResolver.resolve(
				product = product,
				requestedReviewId = options.reviewId,
				locale = locale,
				randomPercentage = randomPercentageProvider(),
				sticky = isSticky
			).fold(
				onSuccess = { resolved ->
					productInternalId = resolved.productInternalId
					reviewId = resolved.review.id
					_resolvedWidget.value = resolved

					// The bubble exists in widget 5.0.0 only
					val version = if (isSticky) EkooWidgetVersion.V5 else configuration.widgetVersion
					_widgetVersion.value = version
					val isV5 = version == EkooWidgetVersion.V5
					// A v5 answer read as v4 would bring values of the same name, and variations of any type: v5 starts
					// from the defaults and takes the behavior both widgets share (opening, transcript, audio) from its own
					var styleCtx = EkooStandaloneStyleContext.resolve(null, if (isV5) null else resolved.remoteConfig)
					if (isV5) {
						val v5 = resolved.v5Config
						styleCtx = styleCtx.copy(
							behavior = styleCtx.behavior.copy(
								direction = if (v5.isReverse) "reverse" else "normal",
								showImage = v5.showImage,
								alwaysOpen = v5.alwaysOpen,
								showTranscript = v5.showTranscript,
								autoplay = v5.autoplay,
								preloadAudio = v5.preloadAudio
							)
						)
					}
					if (options.alwaysOpen) styleCtx = styleCtx.copy(behavior = styleCtx.behavior.copy(alwaysOpen = true))
					if (options.showTranscript) styleCtx = styleCtx.copy(behavior = styleCtx.behavior.copy(showTranscript = true))
					_styleContext.value = styleCtx

					statsTracker = WidgetStatsTracker(
						configuration = configuration,
						statsService = statsService,
						widgetId = widgetId,
						productRef = productId,
						locale = locale,
						variant = variant,
						deviceType = deviceType,
						clock = clock,
						page = page,
						widgetType = if (isSticky) "sticky" else "standalone",
						appIdentifier = appIdentifier
					)
					storedDurationMs = storedDuration(resolved.review)
					_totalDurationMs.value = storedDurationMs
					audioUrl = resolveAudioUrl(configuration.baseUrl, resolved.review.audioUrl)
					resetMilestones()
					// On screen it prepares its audio, like the web; without a stored duration, the player reads it
					// Shown before its player can report (an autoplay starting, an error): this never undoes them
					_state.value = EkooWidgetState.Visible(resolved)
					// Told before anything its player or its stats do: the app never hears `playStarted` first
					dispatch(
						EkooWidgetEventType.VISIBLE,
						productInternalId = resolved.productInternalId,
						reviewId = resolved.review.id,
						review = EkooPublicReview.from(resolved.review)
					)
					if (preloads && (autoplays || storedDurationMs <= 0L || visibleFraction >= SEEN_VISIBLE_FRACTION)) {
						ensurePlayer()
					}
					sendStatsSafely { onResolved(resolved) }
					if (visibleFraction >= SEEN_VISIBLE_FRACTION && !hasRequestedSeen) {
						hasRequestedSeen = true
						sendStatsSafely { onVisible() }
					}
				},
				onFailure = { error ->
					val sdkError = error as? EkooSdkError ?: EkooSdkError.Network(error.message ?: "loadError")
					when (sdkError) {
						is EkooSdkError.Hidden -> {
							_state.value = EkooWidgetState.Hidden(sdkError.reason)
							dispatch(EkooWidgetEventType.HIDDEN, reason = sdkError.reason, error = sdkError)
						}
						else -> {
							_state.value = EkooWidgetState.Hidden(sdkError.message ?: "loadError")
							dispatch(EkooWidgetEventType.ERROR, reason = sdkError.message, error = sdkError)
						}
					}
				}
			)
		} catch (error: EkooSdkError) {
			when (error) {
				is EkooSdkError.Hidden -> {
					_state.value = EkooWidgetState.Hidden(error.reason)
					dispatch(EkooWidgetEventType.HIDDEN, reason = error.reason, error = error)
				}
				else -> {
					_state.value = EkooWidgetState.Hidden(error.message ?: "loadError")
					dispatch(EkooWidgetEventType.ERROR, reason = error.message, error = error)
				}
			}
		} catch (cancelled: CancellationException) {
			// The model's scope ended (screen closed): nothing to show any more
			throw cancelled
		} catch (error: Exception) {
			val sdkError = EkooSdkError.Network(error.message ?: "loadError")
			_state.value = EkooWidgetState.Hidden("loadError")
			// Told once: the retries that fail too are silent, one that succeeds tells `visible`
			if (!hasSentLoadError) {
				hasSentLoadError = true
				dispatch(EkooWidgetEventType.ERROR, reason = "loadError", error = sdkError)
			}
			retryLoad()
		}
	}

	/**
	 * No network, or a server failure: loaded again when the view is shown again, and by itself a few times, for
	 * a screen opened offline and kept open. A definitive answer (no review, a wrong site) is not asked again.
	 */
	private fun retryLoad() {
		hasLoaded = false
		load = null
		val wait = LOAD_RETRY_DELAYS_MS.getOrNull(loadRetries) ?: return
		loadRetries++
		launchAsync {
			delay(wait)
			if (!retired) onAppear()
		}
	}

	private fun ensurePlayer(): EkooAudioPlayer? {
		if (retired) return null
		audioPlayer?.let { return it }
		val url = audioUrl ?: return null
		return audioPlayerFactory.create().also { player ->
			audioPlayer = player
			isPlayerReady = false
			if (_speedIndex.value > 0) player.setRate(EkooV5Config.SPEEDS[_speedIndex.value])
			player.setListener(object : EkooAudioPlayer.Listener {
				override fun onReady(durationMs: Long) {
					if (durationMs > 0L) lastDurationMs = durationMs
					if (durationMs > 0L) _totalDurationMs.value = durationMs
					val resumeAt = pendingSeekRatio
					pendingSeekRatio = null
					if (resumeAt != null && resumeAt > 0f) {
						player.seek(resumeAt)
						_durationLabel.value = formatDuration((durationMs * resumeAt).toLong(), durationMs)
					} else if (!hasPlayerDuration) {
						_durationLabel.value = formatDuration(0L, durationMs)
					}
					isPlayerReady = true
					hasPlayerDuration = true
					if (autoplays && !hasAutoplayed) {
						hasAutoplayed = true
						// Not on a page left meanwhile (another screen, background)
						if (!page.isLeft) play()
					}
					// Prepared for its duration or an autoplay while it left the screen: not needed any more
					if (visibleFraction <= 0f && !keepsPlayer) releasePlayer()
				}

				override fun onPlaying() {
					pendingStart = false
					_state.value = EkooWidgetState.Playing
					// Widget 5.0.0 on a touch screen: a listen shows its options (unless closed by hand), its pause or
					// end hides them
					if (_widgetVersion.value == EkooWidgetVersion.V5 && !moreDismissed) _isMoreOpen.value = true
					_hasListened.value = true
					dispatch(EkooWidgetEventType.PLAY_STARTED)
					launchAsync { sendStatsSafely { onPlayStarted() } }
				}

				override fun onPaused() {
					pendingStart = false
					_state.value = EkooWidgetState.Paused
					_isMoreOpen.value = false
					dispatch(EkooWidgetEventType.PLAY_PAUSED)
				}

				override fun onStopped() {
					_state.value = EkooWidgetState.Stopped
					_isMoreOpen.value = false
					_progressRatio.value = 0f
					_positionMs.value = 0L
					dispatch(EkooWidgetEventType.PLAY_STOPPED)
				}

				override fun onCompleted() {
					// The milestones its progress did not already reach, each once; back to the start, like the web and iOS
					PERCENTAGE_MILESTONES.forEach { (_, percentage, milestone) -> handlePercentageMilestone(percentage, milestone) }
					audioPlayer?.seek(0f)
					_state.value = EkooWidgetState.Stopped
					_isMoreOpen.value = false
					_progressRatio.value = 0f
					_positionMs.value = 0L
					_durationLabel.value = formatDuration(0L, lastDurationMs)
					dispatch(EkooWidgetEventType.PLAY_STOPPED)
				}

				override fun onProgress(positionMs: Long, durationMs: Long) {
					handleProgress(positionMs, durationMs)
				}

				override fun onError(message: String) {
					// Hidden, the widget no longer reports leaving the screen: its player is given back now
					releasePlayer()
					_state.value = EkooWidgetState.Hidden("loadError")
					dispatch(EkooWidgetEventType.ERROR, reason = "loadError", error = EkooSdkError.Network(message))
				}
			})
			player.load(url)
		}
	}

	/** Gives back the player; a paused audio resumes where it was once played again. */
	private fun releasePlayer() {
		val player = audioPlayer ?: return
		if (_state.value == EkooWidgetState.Paused && pendingSeekRatio == null) pendingSeekRatio = _progressRatio.value
		player.setListener(null)
		player.release()
		audioPlayer = null
		isPlayerReady = false
		pendingStart = false
	}

	private fun resolveAudioUrl(baseUrl: String, audioUrl: String): String {
		if (audioUrl.startsWith("http://") || audioUrl.startsWith("https://")) return audioUrl
		return "${baseUrl.trimEnd('/')}/${audioUrl.trimStart('/')}"
	}

	private fun handleProgress(positionMs: Long, durationMs: Long) {
		val displayedDurationMs = if (durationMs > 0) durationMs else storedDurationMs
		_progressRatio.value =
			if (displayedDurationMs > 0) (positionMs.toFloat() / displayedDurationMs).coerceIn(0f, 1f) else 0f
		_durationLabel.value = formatDuration(positionMs, durationMs)
		if (durationMs > 0L) lastDurationMs = durationMs
		_positionMs.value = positionMs
		_totalDurationMs.value = displayedDurationMs

		if (positionMs >= 3_000L && !hasSentThreeSeconds) {
			hasSentThreeSeconds = true
			handleAutomaticMilestone(EkooPlayedMilestone.PLAYED_3_SECONDS)
		}

		if (durationMs <= 0L) return
		val ratio = positionMs.toDouble() / durationMs.toDouble()
		// Every milestone passed, in order: a jump from 20% to 55% sends played-25 then played-50.
		// Like the web: listened to the end from 90%
		PERCENTAGE_MILESTONES.forEach { (reached, percentage, milestone) ->
			if (ratio >= reached) handlePercentageMilestone(percentage, milestone)
		}
	}

	/** The player's duration, last reported. */
	private var lastDurationMs = 0L

	private fun handlePercentageMilestone(percentage: Int, milestone: EkooPlayedMilestone) {
		if (sentPercentageMilestones.add(percentage)) handleAutomaticMilestone(milestone)
	}

	private fun handleAutomaticMilestone(milestone: EkooPlayedMilestone) {
		dispatch(EkooWidgetEventType.PLAY_MILESTONE, milestone = milestone)
		launchAsync { sendStatsSafely { onMilestone(milestone) } }
	}

	private fun resetMilestones() {
		hasSentThreeSeconds = false
		sentPercentageMilestones.clear()
		_progressRatio.value = 0f
		_durationLabel.value = formatDuration(0L, 0L)
		_positionMs.value = 0L
	}

	private fun storedDuration(review: ReviewDto): Long {
		val durationMs = review.durationMs ?: return 0L
		return if (durationMs.isFinite() && durationMs > 0) Math.round(durationMs) else 0L
	}

	/** Remaining time; the player's duration when it has one, else the stored one. */
	private fun formatDuration(positionMs: Long, durationMs: Long): String {
		val displayedDurationMs = if (durationMs > 0L) durationMs else storedDurationMs
		if (displayedDurationMs <= 0L) return "- 0:00"
		val totalSeconds = maxOf(0L, (displayedDurationMs - positionMs) / 1_000L)
		val minutes = totalSeconds / 60
		val seconds = totalSeconds % 60
		return "- $minutes:${seconds.toString().padStart(2, '0')}"
	}

	private suspend fun sendStatsSafely(block: suspend WidgetStatsTracker.() -> Unit) {
		val tracker = statsTracker ?: return
		sendSafely { tracker.block() }
	}

	private suspend fun sendSafely(send: suspend () -> Unit) {
		try {
			send()
		} catch (error: Exception) {
			runCatching {
				EkooSdk.requireConfiguration().logger?.invoke(
					EkooLogEvent(
						level = EkooLogLevel.WARNING,
						message = "Failed to send widget stats for $widgetId: ${error.message ?: "unknown"}"
					)
				)
			}
		}
	}

	private fun launchAsync(block: suspend () -> Unit) {
		launchAsyncOverride?.invoke(block) ?: viewModelScope.launch { block() }
	}

	override fun onCleared() {
		unfollowLifecycle()
		releasePlayer()
		WidgetPlayback.unregister(this)
		// The screen is closed: the last widget leaving its page sends its exit. viewModelScope is cancelled by now.
		if (!retired) {
			retired = true
			page.leave(pageMember)?.let { send -> launchDetached { sendSafely(send) } }
		}
		super.onCleared()
	}

	private fun launchDetached(block: suspend () -> Unit) {
		launchAsyncOverride?.invoke(block) ?: detachedScope.launch { block() }
	}

	internal companion object {
		/** The share listened to for each milestone, in order */
		private val PERCENTAGE_MILESTONES = listOf(
			Triple(0.25, 25, EkooPlayedMilestone.PLAYED_25),
			Triple(0.5, 50, EkooPlayedMilestone.PLAYED_50),
			Triple(0.75, 75, EkooPlayedMilestone.PLAYED_75),
			Triple(0.9, 100, EkooPlayedMilestone.PLAYED_100)
		)

		/** Like the web's IntersectionObserver threshold: `seen` once a tenth of the widget is on screen. */
		const val SEEN_VISIBLE_FRACTION = 0.1f

		/** Waits before the loads tried again after a network failure */
		val LOAD_RETRY_DELAYS_MS = listOf(15_000L, 60_000L)

		/** How long a touch outside a popup waits for the widget's own view to see it, if it was on the widget */
		const val OUTSIDE_TOUCH_SETTLE_MS = 60L

		/** For the exit sent once the model is cleared, when its own scope is already cancelled. */
		val detachedScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
	}
}
