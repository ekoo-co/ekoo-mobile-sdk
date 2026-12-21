package co.ekoo.sdk.ui

import androidx.compose.ui.draw.drawWithCache
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.mutableFloatStateOf
import kotlinx.coroutines.launch
import android.annotation.SuppressLint
import android.content.Context
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionContext
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCompositionContext
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LocalPinnableContainer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.findViewTreeLifecycleOwner
import androidx.lifecycle.findViewTreeViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.findViewTreeSavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import co.ekoo.sdk.model.EkooV5Config
import co.ekoo.sdk.model.EkooWidgetEvent
import co.ekoo.sdk.model.EkooWidgetOptions
import co.ekoo.sdk.model.EkooWidgetState
import co.ekoo.sdk.model.ResolvedWidgetData
import coil.compose.AsyncImage
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

// ─── Entry point ─────────────────────────────────────────────────────────────

/**
 * Widget 5.0.0's sticky bubble (`data-ekoo-type="sticky"`): a round button that floats in a corner of the screen,
 * over the app's content, and opens a card with the player. It takes no room where it is placed: put it anywhere in
 * the screen it belongs to. It floats while that screen is composed and leaves with it. Like the web's bubble it reads
 * the `sticky` config, and its statistics are sent as `sticky`.
 */
@Composable
public fun EkooStickyWidget(
	productId: String,
	locale: String,
	variant: String = "default",
	options: EkooWidgetOptions = EkooWidgetOptions(),
	onEvent: ((EkooWidgetEvent) -> Unit)? = null
) {
	if (productId.isBlank()) {
		EkooMissingProduct(productId, onEvent)
		return
	}
	val context = LocalContext.current
	val deviceType = remember {
		if (context.resources.configuration.smallestScreenWidthDp >= 600) "tablet" else "mobile"
	}
	val instanceId = rememberSaveable(productId, locale, variant, options) { java.util.UUID.randomUUID().toString() }
	val storeOwner = LocalViewModelStoreOwner.current
	val holder = storeOwner?.let { owner ->
		viewModel(viewModelStoreOwner = owner, key = WidgetPageHolder.KEY) { WidgetPageHolder() }
	}
	val createModel = {
		WidgetViewModel(
			productId = productId,
			locale = locale,
			variant = variant,
			options = options,
			deviceType = deviceType,
			appIdentifier = context.packageName,
			onEvent = onEvent,
			// With the app's context: the audio focus and the headphones
			audioPlayerFactory = co.ekoo.sdk.audio.AndroidMediaPlayerFactory(context),
			// Kept on disk until the server has them
			statsService = co.ekoo.sdk.stats.OutboxStatsService(context),
			sharedPage = holder?.page,
			isSticky = true
		)
	}
	val viewModel: WidgetViewModel = if (holder != null) {
		val identity = listOf(productId, locale, variant, options).hashCode()
		val key = "sticky:$instanceId:$identity"
		val owner = remember(holder, key) { holder.owner(key) }
		viewModel(viewModelStoreOwner = owner) { createModel() }.also { it.onRetired = { holder.forget(key) } }
	} else {
		remember(instanceId) { createModel() }
	}
	SideEffect { viewModel.eventHandler = onEvent }

	// Left with its state saved, it may come back (a navigation stacked another screen over it, a recreation);
	// left unsaved, it is gone for good
	val saved = remember(viewModel) { SavedOnLeaving() }
	rememberSaveable(viewModel, saver = saved.saver) { Unit }

	// In a lazy list it stays composed while the list scrolls it away: the bubble floats on, like the web's
	val pinnableContainer = LocalPinnableContainer.current
	DisposableEffect(pinnableContainer) {
		val pin = pinnableContainer?.pin()
		onDispose { pin?.release() }
	}

	val lifecycle = LocalLifecycleOwner.current.lifecycle
	val activity = remember(context) { context.findActivity() }
	LaunchedEffect(viewModel) { viewModel.onAppear() }
	DisposableEffect(viewModel, lifecycle) {
		viewModel.occupy(instanceId)
		viewModel.followLifecycle(lifecycle) { activity?.isChangingConfigurations == true }
		onDispose {
			when {
				storeOwner == null -> viewModel.retire()
				!lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) -> viewModel.onDisappear()
				!saved.isSaved -> viewModel.retire()
				// Pinned, it leaves a lazy list only when removed from it, never scrolled out: gone for good
				pinnableContainer != null -> viewModel.retire()
				else -> viewModel.onDisappear()
			}
		}
	}

	// The floating layer, over the screen's content: there while this place is composed
	val hostView = LocalView.current
	val parent = rememberCompositionContext()
	DisposableEffect(viewModel, hostView, lifecycle) {
		val overlay = V5StickyOverlay.attach(hostView, parent) { hitAreas ->
			V5StickyRoot(viewModel, hitAreas, lifecycle)
		}
		onDispose {
			overlay?.detach()
			viewModel.updateVisibility(0f)
		}
	}
}

// ─── Floating layer ──────────────────────────────────────────────────────────

/** Where the floating layer takes touches, in its own pixels, and the system bars over it. */
internal class V5StickyHitAreas {
	var bubble: Rect = Rect.Zero
	/** The open card; empty once closed */
	var card: Rect = Rect.Zero
	/** A touch outside the bubble and the card, while the card can close on it */
	var onOutsideTouch: (() -> Unit)? = null
	/** The system bars and cutout over the layer, in pixels: start, top, end, bottom */
	var safeArea by mutableStateOf(listOf(0, 0, 0, 0))

	fun contains(x: Float, y: Float): Boolean {
		val point = Offset(x, y)
		return (!bubble.isEmpty && bubble.contains(point)) || (!card.isEmpty && card.contains(point))
	}
}

/**
 * The layer over the activity's content (`android.R.id.content`), on top of its views. A dialog or another window
 * comes above it. A touch outside the bubble and the open card is not taken: the views under it get it, and it
 * closes the open card, like the web's `pointerdown` outside it.
 */
@SuppressLint("ViewConstructor")
internal class V5StickyOverlay private constructor(context: Context, val hitAreas: V5StickyHitAreas) : FrameLayout(context) {
	var composeView: ComposeView? = null
		private set

	init {
		clipChildren = false
		clipToPadding = false
		addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> syncSafeArea() }
	}

	override fun dispatchTouchEvent(event: MotionEvent): Boolean {
		if (event.actionMasked == MotionEvent.ACTION_DOWN && !hitAreas.contains(event.x, event.y)) {
			hitAreas.onOutsideTouch?.let { close -> post { close() } }
			return false
		}
		// Inside the bubble or the card, the touch is the layer's even where nothing in it takes it (the card's
		// padding, its header): it would reach the app's views behind
		super.dispatchTouchEvent(event)
		return true
	}

	/** The bars of the window over this layer: none where the app's own layout already keeps clear of them */
	private fun syncSafeArea() {
		val insets = ViewCompat.getRootWindowInsets(this)
			?.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()) ?: return
		val location = IntArray(2)
		getLocationInWindow(location)
		val root = rootView
		val area = listOf(
			max(0, insets.left - location[0]),
			max(0, insets.top - location[1]),
			max(0, insets.right - (root.width - location[0] - width)),
			max(0, insets.bottom - (root.height - location[1] - height))
		)
		if (hitAreas.safeArea != area) hitAreas.safeArea = area
	}

	fun detach() {
		(parent as? ViewGroup)?.removeView(this)
		composeView?.disposeComposition()
		composeView = null
		hitAreas.bubble = Rect.Zero
		hitAreas.card = Rect.Zero
		hitAreas.onOutsideTouch = null
	}

	companion object {
		fun attach(host: View, parent: CompositionContext, content: @Composable (V5StickyHitAreas) -> Unit): V5StickyOverlay? {
			val container = host.rootView.findViewById<ViewGroup>(android.R.id.content) ?: host.rootView as? ViewGroup ?: return null
			val hitAreas = V5StickyHitAreas()
			val overlay = V5StickyOverlay(host.context, hitAreas)
			val compose = ComposeView(host.context).apply {
				// Before it is attached: its composition is a child of the host's
				setParentCompositionContext(parent)
				setContent { content(hitAreas) }
			}
			overlay.composeView = compose
			// The host's owners, as a Compose popup takes them: an activity's content may give none (a Flutter or
			// React Native host gives its own to the view the widget is in)
			overlay.setViewTreeLifecycleOwner(host.findViewTreeLifecycleOwner())
			overlay.setViewTreeViewModelStoreOwner(host.findViewTreeViewModelStoreOwner())
			overlay.setViewTreeSavedStateRegistryOwner(host.findViewTreeSavedStateRegistryOwner())
			overlay.addView(compose, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
			container.addView(overlay, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
			ViewCompat.setOnApplyWindowInsetsListener(overlay) { view, insets ->
				(view as V5StickyOverlay).syncSafeArea()
				insets
			}
			return overlay
		}
	}
}

// ─── Values ──────────────────────────────────────────────────────────────────

/** What the bubble and its card draw, from the config, as the web's stylesheet computes it on a phone. */
internal data class V5StickyTokens(
	/** bottom-right, bottom-left, top-right or top-left */
	val position: String,
	/** `--ekoo-sticky-mobile-x/y`: from the screen's edges */
	val offsetX: Double,
	val offsetY: Double,
	/** `zoom: var(--ekoo-scale)` on the dock */
	val scale: Double,
	val bubbleLook: V5ButtonLook,
	val bubbleIconSize: Double,
	/** null: a circle */
	val bubbleRadius: Double?,
	val pulse: V5PulseSpec?,
	/** The progress ring: `--ring` (the accent at 32 %) and the accent */
	val ringTrack: V5Rgba,
	val ringArc: V5Rgba,
	/** null: a circle; else the corner radius of the 84-wide square */
	val ringRadius: Double?,
	val cardSurface: V5Paint,
	/** Glass shows its surface at 0.8 on a phone */
	val cardSurfaceOpacity: Double,
	val cardBorder: V5Rgba,
	val cardBorderWidth: Double,
	val cardRadius: Double,
	/** The avatar's corners (`--ekoo-button-radius`, 10) */
	val avatarRadius: Double,
	/** The role under the name: 12 and 500 by default */
	val role: V5TextStyle,
	/** The play button of the card: always the flat button */
	val playTokens: V5Tokens
) {
	val top: Boolean get() = position.startsWith("top")
	val leading: Boolean get() = position.endsWith("left")

	companion object {
		const val BUBBLE_SIZE = 72.0
		/** `.ekoo-dock { margin: 14px }` */
		const val DOCK_MARGIN = 14.0

		fun of(config: EkooV5Config, tokens: V5Tokens): V5StickyTokens {
			fun v(key: String) = config.variable(key)
			val look = V5ButtonLook.bubble(tokens.design, config, tokens.accent)
			val size = V5Css.length(v("buttonSize")) ?: 48.0
			return V5StickyTokens(
				position = config.position,
				offsetX = V5Css.length(v("stickyMobileOffsetX")) ?: 16.0,
				offsetY = V5Css.length(v("stickyMobileOffsetY")) ?: 16.0,
				scale = tokens.scale,
				bubbleLook = look,
				bubbleIconSize = look.iconFraction * BUBBLE_SIZE,
				bubbleRadius = tokens.buttonRadius,
				pulse = tokens.pulse?.sticky(),
				ringTrack = tokens.accent.opacity(0.32),
				ringArc = tokens.accent,
				ringRadius = ringRadius(v("buttonBorderRadius")),
				cardSurface = V5Css.paint(v("openSurface")) ?: V5Css.paint(v("surface")) ?: V5Paint.Radial(
					V5Radial.parse("50% 50% at 50% 50%"),
					listOf(
						V5GradientStop(V5Rgba(250 / 255.0, 250 / 255.0, 250 / 255.0, 0.94), 0.668),
						V5GradientStop(V5Rgba(1.0, 1.0, 1.0, 0.82), 1.0)
					)
				),
				cardSurfaceOpacity = if (tokens.design == "glass") 0.8 else 1.0,
				cardBorder = V5Css.color(v("border")) ?: V5Rgba(217 / 255.0, 217 / 255.0, 217 / 255.0, 0.9),
				cardBorderWidth = V5Css.length(v("borderWidth")) ?: 1.0,
				// Its surface's corners stop at 36: a pill-shaped config keeps a card
				cardRadius = min(V5Css.length(v("borderRadius")) ?: 24.0, 36.0),
				avatarRadius = tokens.buttonRadius ?: 10.0,
				role = V5TextStyle(tokens.openMuted, V5Css.length(v("openSubSize")) ?: 12.0, V5Css.weight(v("openSubWeight")) ?: 500),
				playTokens = tokens.copy(
					buttonSize = size,
					look = V5ButtonLook.of("flat", config, tokens.accent, size),
					iconSize = V5Css.length(v("buttonIconSize")) ?: ((V5Css.fraction(v("buttonIconSize")) ?: 0.5) * size),
					openButton = null,
					openIcon = null
				)
			)
		}

		/** `buildRingHTML(…, 88.6, 2.3, 84, 42, 36, 42 / 36, 10)`: a square ring for a button radius under 36 */
		fun ringRadius(buttonRadius: String?): Double? {
			val raw = buttonRadius?.trim()?.lowercase() ?: return null
			if (!raw.endsWith("px")) return null
			val value = raw.dropLast(2).toDoubleOrNull() ?: return null
			if (value >= 36) return null
			return max(0.0, min(42.0, Math.round(value * 42 / 36 * 10) / 10.0))
		}
	}
}

// ─── Bubble and card ─────────────────────────────────────────────────────────

/** The floating layer's content: the bubble in its corner once the widget resolved */
@Composable
private fun V5StickyRoot(viewModel: WidgetViewModel, hitAreas: V5StickyHitAreas, lifecycle: Lifecycle) {
	val state by viewModel.state.collectAsState()
	val resolved by viewModel.resolvedWidget.collectAsState()
	val styleCtx by viewModel.styleContext.collectAsState()
	// The lifecycle of the place the bubble is in, not the layer's (the activity's): a fragment hidden, a page of
	// a pager away, another screen over it, and the bubble goes with its screen
	val screen by lifecycle.currentStateFlow.collectAsState()
	val shown = when (state) {
		EkooWidgetState.Idle, EkooWidgetState.Loading, is EkooWidgetState.Hidden -> false
		else -> screen.isAtLeast(Lifecycle.State.STARTED)
	}
	val current = resolved
	if (!shown || current == null) {
		SideEffect {
			hitAreas.bubble = Rect.Zero
			hitAreas.card = Rect.Zero
		}
		return
	}
	val labels = remember(viewModel.locale, current, styleCtx.appearances) {
		WidgetLabels.of(
			viewModel.locale,
			WidgetLabels.context(current, current.v5Config.closedStateMainText, current.v5Config.closedStateSecondaryText, viewModel.productId)
		)
	}
	val config = current.v5Config
	val tokens = remember(config) { V5Tokens.of(config) }
	CompositionLocalProvider(LocalWidgetLabels provides labels) {
		V5StickyContent(viewModel, current, config, tokens, hitAreas)
	}
}

private val EASE_ENTER = CubicBezierEasing(0.2f, 0f, 0.2f, 1f)

@Composable
private fun V5StickyContent(
	viewModel: WidgetViewModel,
	resolved: ResolvedWidgetData,
	config: EkooV5Config,
	tokens: V5Tokens,
	hitAreas: V5StickyHitAreas
) {
	val sticky = remember(config, tokens) { V5StickyTokens.of(config, tokens) }
	val state by viewModel.state.collectAsState()
	val styleCtx by viewModel.styleContext.collectAsState()
	val isPlaying = state == EkooWidgetState.Playing
	val alwaysOpen = styleCtx.behavior.alwaysOpen
	// `alwaysOpen`: the card starts open, the audio waiting for a tap
	var cardOpen by remember { mutableStateOf(alwaysOpen) }
	// The first opening starts the audio; a later one resumes it (`cardOpenedOnce`)
	var cardOpenedOnce by remember { mutableStateOf(false) }
	var cardFrame by remember { mutableStateOf(Rect.Zero) }
	// `animationDuration: short`: the pulses stop after 5 seconds
	var animationsStopped by remember { mutableStateOf(false) }
	LaunchedEffect(config.shortAnimation) {
		if (config.shortAnimation) {
			kotlinx.coroutines.delay(5000)
			animationsStopped = true
		}
	}

	fun togglePlayback() {
		if (isPlaying || viewModel.isStartPending) viewModel.pause() else viewModel.play()
	}

	fun setCardOpen(open: Boolean) {
		cardOpen = open
		if (open && !cardOpenedOnce) {
			cardOpenedOnce = true
			if (!isPlaying) viewModel.play()
		}
		hitAreas.card = if (open) cardFrame else Rect.Zero
		// A touch outside closes it, unless it stays open (`alwaysOpen`)
		hitAreas.onOutsideTouch = if (open && !alwaysOpen) ({ if (cardOpen) setCardOpen(false) }) else null
	}

	// The web's bubble `onClick`: an open card, a listen or a start under way toggles the audio; else the card opens,
	// and the audio starts the first time, resumes the next times
	fun bubbleTapped() {
		if (cardOpen || isPlaying || viewModel.isStartPending) {
			togglePlayback()
			return
		}
		val resumes = cardOpenedOnce
		setCardOpen(true)
		if (resumes) viewModel.play()
	}

	DisposableEffect(hitAreas) {
		onDispose {
			hitAreas.bubble = Rect.Zero
			hitAreas.card = Rect.Zero
			hitAreas.onOutsideTouch = null
		}
	}

	val density = LocalDensity.current
	val safe = hitAreas.safeArea
	BoxWithConstraints(
		modifier = Modifier
			.fillMaxSize()
			.padding(
				start = with(density) { safe[0].toDp() },
				top = with(density) { safe[1].toDp() },
				end = with(density) { safe[2].toDp() },
				bottom = with(density) { safe[3].toDp() }
			)
	) {
		val cardWidth = min(360.0, max(0.0, maxWidth.value - sticky.offsetX - 16)).dp
		val corner = when {
			sticky.top && sticky.leading -> Alignment.TopStart
			sticky.top -> Alignment.TopEnd
			sticky.leading -> Alignment.BottomStart
			else -> Alignment.BottomEnd
		}
		Column(
			modifier = Modifier
				.align(corner)
				// An offset, not a padding: a config may set a negative one, like the web's `right: -4px`
				.offset(
					x = (if (sticky.leading) sticky.offsetX else -sticky.offsetX).dp,
					y = (if (sticky.top) sticky.offsetY else -sticky.offsetY).dp
				),
			horizontalAlignment = if (sticky.leading) Alignment.Start else Alignment.End,
			verticalArrangement = Arrangement.spacedBy(8.dp)
		) {
			val dock = @Composable {
				V5StickyDock(
					viewModel = viewModel,
					config = config,
					sticky = sticky,
					cardOpen = cardOpen,
					isPlaying = isPlaying,
					animationsStopped = animationsStopped,
					hitAreas = hitAreas,
					onClick = ::bubbleTapped
				)
			}
			if (sticky.top) dock()
			V5StickyCard(
				viewModel = viewModel,
				resolved = resolved,
				config = config,
				tokens = tokens,
				sticky = sticky,
				open = cardOpen,
				isPlaying = isPlaying,
				width = cardWidth,
				onToggle = ::togglePlayback,
				onFrame = { frame ->
					cardFrame = frame
					hitAreas.card = if (cardOpen) frame else Rect.Zero
				}
			)
			if (!sticky.top) dock()
		}
	}
}

@Composable
private fun V5StickyDock(
	viewModel: WidgetViewModel,
	config: EkooV5Config,
	sticky: V5StickyTokens,
	cardOpen: Boolean,
	isPlaying: Boolean,
	animationsStopped: Boolean,
	hitAreas: V5StickyHitAreas,
	onClick: () -> Unit
) {
	val labels = LocalWidgetLabels.current
	val size = V5StickyTokens.BUBBLE_SIZE
	val room = size + V5StickyTokens.DOCK_MARGIN * 2
	val scale = sticky.scale.toFloat()
	val radius = sticky.bubbleRadius?.dp
	val interaction = remember { MutableInteractionSource() }
	val pressed by interaction.collectIsPressedAsState()
	val pressScale by animateFloatAsState(if (pressed) 0.95f else 1f, tween(200), label = "v5_bubble_press")
	// `ekoo-end-bounce`: 1.045 at 40 %, 0.99 at 75 %, over 0.38 s, as the listen stops
	val bounce = remember { Animatable(1f) }
	var wasPlaying by remember { mutableStateOf(isPlaying) }
	LaunchedEffect(isPlaying) {
		if (wasPlaying && !isPlaying) {
			bounce.animateTo(1f, keyframes {
				durationMillis = 380
				1f at 0
				1.045f at 152
				0.99f at 285
			})
		}
		wasPlaying = isPlaying
	}
	val showsPulse = !cardOpen && !isPlaying && !animationsStopped
	val pulseAlpha by animateFloatAsState(if (showsPulse) 1f else 0f, tween(200), label = "v5_bubble_pulse")
	// The progress ring, while it plays with the card closed: in 0.34 s, out 0.38 s
	val ringShown = isPlaying && !cardOpen
	val ring by animateFloatAsState(
		if (ringShown) 1f else 0f,
		if (ringShown) tween(340, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)) else tween(380, easing = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)),
		label = "v5_bubble_ring"
	)
	// Ended, the ring leaves full (`is-ended`): it follows the progress only while shown. Read by the ring's drawing
	// only, so a tick of the player draws the ring again without recomposing the bubble
	val progress = viewModel.progressRatio.collectAsState()
	var ringRatio by remember { mutableFloatStateOf(0f) }
	LaunchedEffect(ringShown) {
		if (ringShown) snapshotFlow { progress.value }.collect { ringRatio = it }
	}

	Box(
		modifier = Modifier.size((room * scale).dp),
		contentAlignment = Alignment.Center
	) {
		Box(
			modifier = Modifier
				.requiredSize(room.dp)
				.graphicsLayer { scaleX = scale; scaleY = scale },
			contentAlignment = Alignment.Center
		) {
			val pulse = sticky.pulse
			if (pulse != null && pulse.position != "inside" && pulseAlpha > 0f) {
				Box(Modifier.graphicsLayer { alpha = pulseAlpha }, contentAlignment = Alignment.Center) {
					V5PulseView(pulse, size, sticky.bubbleRadius)
				}
			}
			Box(
				modifier = Modifier
					.size(size.dp)
					.graphicsLayer {
						val s = pressScale * bounce.value
						scaleX = s
						scaleY = s
					}
					.onGloballyPositioned { coordinates ->
						hitAreas.bubble = coordinates.boundsInRoot()
						viewModel.updateVisibility(coordinates.visibleFraction())
					}
					.clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
					.semantics {
						contentDescription = labels.openPlayer
						stateDescription = if (cardOpen) labels.expanded else labels.collapsed
					}
					.drawBehind { drawV5Button(sticky.bubbleLook, radius, null, false) },
				contentAlignment = Alignment.Center
			) {
				if (pulse != null && pulse.position == "inside" && pulseAlpha > 0f) {
					Box(Modifier.graphicsLayer { alpha = pulseAlpha }, contentAlignment = Alignment.Center) {
						V5PulseInView(pulse, size, sticky.bubbleRadius)
					}
				}
				val iconColor = sticky.bubbleLook.icon.toColor()
				if (isPlaying) {
					V5HookBars(iconColor)
				} else {
					val definition = when (config.buttonIcon) {
						"play" -> V5Icons.play
						"waves" -> V5Icons.waves
						else -> V5Icons.headset
					}
					Box(modifier = Modifier.size(sticky.bubbleIconSize.dp)) {
						if (config.buttonIcon != "play" && sticky.bubbleLook.glassIcon) {
							WidgetIconView(
								definition,
								iconColor.copy(alpha = iconColor.alpha * 0.4f),
								Modifier.fillMaxSize().blur(2.dp, BlurredEdgeTreatment.Unbounded)
							)
						}
						WidgetIconView(definition, iconColor, Modifier.fillMaxSize())
					}
				}
			}
			if (ring > 0f) {
				V5BubbleRing(
					ratio = { ringRatio },
					track = sticky.ringTrack.toColor(),
					arc = sticky.ringArc.toColor(),
					cornerRadius = sticky.ringRadius,
					modifier = Modifier
						.requiredSize((size + 16.6).dp)
						.graphicsLayer {
							alpha = ring
							val s = 0.82f + 0.18f * ring
							scaleX = s
							scaleY = s
						}
				)
			}
		}
	}
}

/**
 * The progress around the bubble: a ring 4.6 wide, 8.3 out of the bubble, from the top clockwise; a square ring for
 * a square bubble.
 */
@Composable
private fun V5BubbleRing(ratio: () -> Float, track: Color, arc: Color, cornerRadius: Double?, modifier: Modifier) {
	// The ring's path is built once per size; each frame only cuts the arc
	Spacer(modifier = modifier.clearAndSetSemantics { }.drawWithCache {
		val unit = size.width / 88.6f
		val rect = Rect(Offset(2.3f * unit, 2.3f * unit), Size(84f * unit, 84f * unit))
		val path = bubbleRingPath(rect, cornerRadius?.let { (it * unit).toFloat() })
		val measure = PathMeasure().apply { setPath(path, false) }
		val segment = Path()
		val trackStroke = Stroke(4.6f * unit)
		val arcStroke = Stroke(4.6f * unit, cap = StrokeCap.Round)
		onDrawBehind {
			drawPath(path, track, style = trackStroke)
			val r = ratio().coerceIn(0f, 1f)
			if (r > 0f) {
				segment.reset()
				measure.getSegment(0f, measure.length * r, segment, true)
				drawPath(segment, arc.copy(alpha = arc.alpha * min(1f, r * 100)), style = arcStroke)
			}
		}
	})
}

/** From the top's middle for a circle, from the top-left corner's end for a square, clockwise */
internal fun bubbleRingPath(rect: Rect, radius: Float?): Path = Path().apply {
	if (radius == null) {
		arcTo(rect, -90f, 359.99f, true)
		return@apply
	}
	val r = min(radius, rect.width / 2)
	moveTo(rect.left + r, rect.top)
	lineTo(rect.right - r, rect.top)
	arcTo(Rect(rect.right - 2 * r, rect.top, rect.right, rect.top + 2 * r), -90f, 90f, false)
	lineTo(rect.right, rect.bottom - r)
	arcTo(Rect(rect.right - 2 * r, rect.bottom - 2 * r, rect.right, rect.bottom), 0f, 90f, false)
	lineTo(rect.left + r, rect.bottom)
	arcTo(Rect(rect.left, rect.bottom - 2 * r, rect.left + 2 * r, rect.bottom), 90f, 90f, false)
	lineTo(rect.left, rect.top + r)
	arcTo(Rect(rect.left, rect.top, rect.left + 2 * r, rect.top + 2 * r), 180f, 90f, false)
	close()
}

@Composable
private fun V5StickyCard(
	viewModel: WidgetViewModel,
	resolved: ResolvedWidgetData,
	config: EkooV5Config,
	tokens: V5Tokens,
	sticky: V5StickyTokens,
	open: Boolean,
	isPlaying: Boolean,
	width: androidx.compose.ui.unit.Dp,
	onToggle: () -> Unit,
	onFrame: (Rect) -> Unit
) {
	val labels = LocalWidgetLabels.current
	val top = sticky.top
	val alpha by animateFloatAsState(
		if (open) 1f else 0f,
		if (open) tween(200, easing = EASE_ENTER) else tween(220, delayMillis = 30, easing = CubicBezierEasing(0.4f, 0f, 0.9f, 0.5f)),
		label = "v5_card_alpha"
	)
	val shape = RoundedCornerShape(sticky.cardRadius.dp)
	val transcriptOpen by viewModel.isTranscriptPresented.collectAsState()
	val transcript = resolved.review.transcript?.takeIf { it.isNotEmpty() }
	val showsTranscript = transcript != null && viewModel.styleContext.collectAsState().value.behavior.showTranscript
	// Before the card leaves the composition, so that it starts closed when it opens again
	val transform by animateFloatAsState(
		if (open) 1f else 0f,
		if (open) tween(460, easing = CubicBezierEasing(0.22f, 1.12f, 0.36f, 1f)) else tween(280, easing = CubicBezierEasing(0.45f, 0f, 0.78f, 0.25f)),
		label = "v5_card_transform"
	)
	// Gone once closed: nothing of it is read or touched
	if (!open && alpha == 0f) {
		SideEffect { onFrame(Rect.Zero) }
		return
	}
	Column(
		modifier = Modifier
			// Its frame as laid out, not as scaled while it opens: the whole card takes touches
			.onGloballyPositioned { onFrame(it.boundsInRoot()) }
			.graphicsLayer {
				this.alpha = alpha
				scaleX = 0.32f + 0.68f * transform
				scaleY = 0.2f + 0.8f * transform
				translationY = (1 - transform) * 20.dp.toPx() * (if (top) -1 else 1)
				// `transform-origin`: 50 from the bubble's side, 26 past the card's edge on the bubble's side
				val w = size.width.coerceAtLeast(1f)
				val h = size.height.coerceAtLeast(1f)
				val x = if (sticky.leading) 50.dp.toPx() / w else (w - 50.dp.toPx()) / w
				val y = if (top) -26.dp.toPx() / h else (h + 26.dp.toPx()) / h
				transformOrigin = TransformOrigin(x, y)
			}
			.width(width)
			.stickyCardShadow(sticky.cardRadius)
			.clip(shape)
			// Whole: the web's glass card is see-through over a blur (`backdrop-filter`) a view cannot draw of the
			// views under it, and the app's text would show through it
			.drawBehind { drawRect(sticky.cardSurface.brush(size)) }
			.border(sticky.cardBorderWidth.dp, sticky.cardBorder.toColor(), shape)
			.padding(20.dp),
		verticalArrangement = Arrangement.spacedBy(8.dp)
	) {
		StickyCardRow(open, if (top) 50 else 130, top) { StickySubject(resolved, config, tokens, sticky) }
		StickyCardRow(open, 90, top) { StickyTimeRow(viewModel, config, tokens, isPlaying) }
		StickyCardRow(open, if (top) 130 else 50, top) {
			Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
				V5PlayButton(
					tokens = sticky.playTokens,
					icon = if (isPlaying) "pause" else "play",
					open = false,
					pulse = null,
					description = if (isPlaying) labels.pause else labels.play,
					onClick = onToggle
				)
				Spacer(Modifier.weight(1f))
				Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
					if (config.showSpeed) {
						val speedIndex by viewModel.speedIndex.collectAsState()
						val label = v5SpeedLabel(EkooV5Config.SPEEDS[speedIndex], viewModel.locale)
						Box(
							modifier = Modifier
								.padding(end = 6.dp)
								.height(48.dp)
								.widthIn(min = 72.dp)
								.background(Color(0xFFF5F5F5), RoundedCornerShape(50))
								.border(1.dp, Color(0xFFE6E6E6), RoundedCornerShape(50))
								.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, role = Role.Button) {
									viewModel.cycleSpeed()
								}
								.semantics { contentDescription = "${labels.speed} $label" }
								.padding(horizontal = 12.dp),
							contentAlignment = Alignment.Center
						) {
							V5Text(label, V5TextStyle(V5Rgba.hex(0x1A1A1A), 14.0, 600), tokens.fontFamily)
						}
					}
					if (showsTranscript) {
						Box(
							modifier = Modifier
								.size(48.dp)
								.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, role = Role.Button) {
									if (transcriptOpen) viewModel.closeTranscript() else viewModel.openTranscript()
								}
								.semantics { contentDescription = if (transcriptOpen) labels.closeTranscript else labels.showTranscript },
							contentAlignment = Alignment.Center
						) {
							WidgetIconView(V5Icons.book, tokens.openMuted.toColor(), Modifier.size(16.dp), strokeWidth = 1.5f)
						}
					}
				}
			}
		}
		if (showsTranscript && transcriptOpen && transcript != null) {
			StickyPanel(transcript, tokens)
		}
	}
}

/** `box-shadow: -4px 6px 40px rgba(0, 0, 0, 0.16)` around the card */
private fun Modifier.stickyCardShadow(radius: Double): Modifier = drawBehind {
	val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
		color = android.graphics.Color.TRANSPARENT
		setShadowLayer((20f.dp.toPx() - 0.5f) / 0.57735f, -4.dp.toPx(), 6.dp.toPx(), Color.Black.copy(alpha = 0.16f).toArgb())
	}
	val r = radius.dp.toPx()
	drawContext.canvas.nativeCanvas.drawRoundRect(0f, 0f, size.width, size.height, r, r, paint)
}

/** Its parts come in one after the other as it opens, and leave together */
@Composable
private fun StickyCardRow(open: Boolean, delay: Int, top: Boolean, content: @Composable () -> Unit) {
	// From 0: a row comes with its card, already open, and staggers in
	val alpha = remember { Animatable(0f) }
	val move = remember { Animatable(0f) }
	LaunchedEffect(open) {
		launch { alpha.animateTo(if (open) 1f else 0f, if (open) tween(280, delayMillis = delay, easing = EASE_ENTER) else tween(140)) }
		launch { move.animateTo(if (open) 1f else 0f, if (open) tween(420, delayMillis = delay, easing = CubicBezierEasing(0.22f, 1.08f, 0.36f, 1f)) else tween(200)) }
	}
	Box(
		modifier = Modifier.graphicsLayer {
			this.alpha = alpha.value
			val s = 0.96f + 0.04f * move.value
			scaleX = s
			scaleY = s
			translationY = (1 - move.value) * 12.dp.toPx() * (if (top) -1 else 1)
		}
	) {
		content()
	}
}

@Composable
private fun StickySubject(resolved: ResolvedWidgetData, config: EkooV5Config, tokens: V5Tokens, sticky: V5StickyTokens) {
	val user = resolved.review.user
	val name = listOfNotNull(user?.firstname, user?.lastname).joinToString(" ").trim()
	val role = user?.description.orEmpty()
	val rating = resolved.review.rating ?: 0
	val avatar = v5AvatarUrl(config, resolved)
	Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
		if (avatar != null) {
			AsyncImage(
				model = avatar,
				contentDescription = null,
				contentScale = ContentScale.Crop,
				modifier = Modifier.size(56.dp).clip(RoundedCornerShape(sticky.avatarRadius.dp))
			)
		}
		Column(modifier = Modifier.semantics(mergeDescendants = true) { }) {
			if (!user?.firstname.isNullOrEmpty()) V5Text(name, tokens.name, tokens.fontFamily)
			if (role.isNotEmpty()) V5Text(role, sticky.role, tokens.fontFamily, Modifier.padding(top = 2.dp))
			if (rating > 0) {
				val color = (V5Css.color(config.starsColor) ?: V5Rgba.hex(0xFFCD4D)).toColor()
				val filled = rating.coerceIn(0, 5)
				Row(
					horizontalArrangement = Arrangement.spacedBy(1.dp),
					modifier = Modifier.padding(top = 4.dp).semantics { contentDescription = "$filled / 5" }
				) {
					repeat(5) { index ->
						WidgetIconView(V5Icons.star, color.copy(alpha = if (index < filled) 1f else 0.3f), Modifier.size(10.dp))
					}
				}
			}
		}
	}
}

@Composable
private fun StickyTimeRow(viewModel: WidgetViewModel, config: EkooV5Config, tokens: V5Tokens, isPlaying: Boolean) {
	Row(
		modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
		verticalAlignment = Alignment.CenterVertically,
		horizontalArrangement = Arrangement.spacedBy(8.dp)
	) {
		V5Track(viewModel, config, tokens, Modifier.weight(1f).height(16.dp))
		V5ElapsedTime(viewModel, isPlaying) { time ->
			V5Text(time, V5TextStyle(tokens.openInk.opacity(0.78), 12.0, 600), tokens.fontFamily, tabular = true)
		}
	}
}

/** `.ekoo-panel`: the transcript under the options, as written (no read-along: the audio's words have no times) */
@Composable
private fun StickyPanel(transcript: String, tokens: V5Tokens) {
	val labels = LocalWidgetLabels.current
	val base = widgetTextStyle(tokens.fontFamily, 13.0, 400).copy(lineHeight = (13 * 1.55).sp, color = tokens.openInk.toColor())
	Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
		BasicText(
			labels.transcriptTitle.uppercase(),
			style = widgetTextStyle(tokens.fontFamily, 11.0, 600).copy(letterSpacing = (11 * 0.04).sp, color = tokens.openMuted.toColor())
		)
		Box(modifier = Modifier.heightIn(max = 160.dp).verticalScroll(rememberScrollState())) {
			BasicText(transcript, style = base, modifier = Modifier.fillMaxWidth())
		}
	}
}
