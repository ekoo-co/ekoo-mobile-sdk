package co.ekoo.sdk.ui

import androidx.compose.runtime.saveable.Saver
import androidx.compose.ui.layout.LocalPinnableContainer
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import co.ekoo.sdk.stats.WidgetPage
import co.ekoo.sdk.EkooSdk
import co.ekoo.sdk.EkooWidgetVersion
import kotlinx.coroutines.launch
import android.os.Looper
import android.os.Handler
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.SideEffect
import android.content.ContextWrapper
import android.content.Context
import android.app.Activity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.scaleOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.expandVertically
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import kotlin.math.roundToInt
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.setProgress
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import co.ekoo.sdk.model.EkooWidgetEvent
import co.ekoo.sdk.model.EkooWidgetEventType
import co.ekoo.sdk.model.EkooWidgetOptions
import co.ekoo.sdk.model.EkooWidgetState
import co.ekoo.sdk.model.ResolvedWidgetData

// ─── Entry point ─────────────────────────────────────────────────────────────

/**
 * No product id (empty or blank): nothing is drawn, like the web widget, and the app hears it once as `HIDDEN`
 * (`invalidProductId`). Nothing is loaded nor sent, and the app never crashes for it.
 */
@Composable
internal fun EkooMissingProduct(productId: String, onEvent: ((EkooWidgetEvent) -> Unit)?) {
	val handler by rememberUpdatedState(onEvent)
	LaunchedEffect(productId) {
		handler?.invoke(
			EkooWidgetEvent(
				type = EkooWidgetEventType.HIDDEN,
				widgetId = "",
				productId = productId,
				reason = "invalidProductId",
				error = co.ekoo.sdk.EkooSdkError.InvalidProductId
			)
		)
	}
}

/**
 * The Ekoo widget of [productId] in [locale], as the site shows it. It takes no room until it is ready, and none if
 * the product has no review: [onEvent] tells why. [modifier] applies to the drawn widget (its width, its padding):
 * a padding given there is not left empty when the widget is hidden. Last, so calls without names keep working.
 */
@Composable
public fun EkooWidget(
	productId: String,
	locale: String,
	variant: String = "default",
	options: EkooWidgetOptions = EkooWidgetOptions(),
	onEvent: ((EkooWidgetEvent) -> Unit)? = null,
	modifier: Modifier = Modifier
) {
	if (productId.isBlank()) {
		EkooMissingProduct(productId, onEvent)
		return
	}
	val context = androidx.compose.ui.platform.LocalContext.current
	val deviceType = remember {
		val config = context.resources.configuration
		if (config.smallestScreenWidthDp >= 600) "tablet" else "mobile"
	}
	// Kept by the screen (its ViewModelStoreOwner), not by the composition: scrolled out of a lazy list and
	// back, the widget is the same one, still playing, and is not loaded nor counted again. The saved id
	// keeps two widgets of one screen apart; it changes with the product, locale, variant or options.
	val instanceId = rememberSaveable(productId, locale, variant, options) { java.util.UUID.randomUUID().toString() }
	// Without a ViewModelStoreOwner (a host view that provides none, like a Flutter platform view), the widget
	// lives with its composition and stops for good when it leaves it, on a page of its own.
	val storeOwner = LocalViewModelStoreOwner.current
	// The screen's page, shared by its widgets: one session, one exit, printed and seen once per product.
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
			sharedPage = holder?.page
		)
	}
	val viewModel: WidgetViewModel = if (holder != null) {
		// A lazy list restores a saved id without its inputs (a slot reused for another product after a filter):
		// the key carries them, so another product never gets this model
		val identity = listOf(productId, locale, variant, options).hashCode()
		val key = "widget:$instanceId:$identity"
		val owner = remember(holder, key) { holder.owner(key) }
		viewModel(viewModelStoreOwner = owner) { createModel() }.also { it.onRetired = { holder.forget(key) } }
	} else {
		remember(instanceId) { createModel() }
	}
	SideEffect { viewModel.eventHandler = onEvent }

	// Left the composition with its state saved, it may come back: a lazy list scrolled it away, a navigation
	// stacked another screen over it, or the activity is recreated. Left unsaved, it is gone for good: content
	// replaced in place (`if`/`when`), another product, or a closed screen.
	val saved = remember(viewModel) { SavedOnLeaving() }
	rememberSaveable(viewModel, saver = saved.saver) { Unit }

	val state by viewModel.state.collectAsState()

	// In a lazy list, the widget is pinned while on screen or listened to: a list only drops an item scrolled
	// out of view, and a listen going on stays composed when scrolled away, like on a web page. Leaving the
	// composition while pinned then means its list is gone (replaced in place).
	val pinnableContainer = LocalPinnableContainer.current
	var isOnScreen by remember(viewModel) { mutableStateOf(false) }
	val isPinned = isOnScreen || state == EkooWidgetState.Playing || state == EkooWidgetState.Paused
	DisposableEffect(pinnableContainer, isPinned) {
		val pin = if (isPinned) pinnableContainer?.pin() else null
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
				// A navigation (its screens are capped below RESUMED while they change), the background, a rotation
				// or a fragment's view destroyed for its back stack: kept, a closed screen clears it anyway
				!lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) -> viewModel.onDisappear()
				!saved.isSaved -> viewModel.retire()
				pinnableContainer != null && (isOnScreen || viewModel.isListening) -> viewModel.retire()
				// Scrolled out of a lazy list
				else -> viewModel.onDisappear()
			}
		}
	}

	when (state) {
		EkooWidgetState.Idle, EkooWidgetState.Loading, is EkooWidgetState.Hidden -> Unit
		else -> Box(
			modifier = modifier.onGloballyPositioned { coordinates ->
				val visibleFraction = coordinates.visibleFraction()
				viewModel.updateVisibility(visibleFraction)
				isOnScreen = visibleFraction > 0f
			}
		) {
			StandaloneWidgetContent(viewModel = viewModel)
		}
	}
}

/** Share of this layout inside the window, once clipped by its parents (a scrolled list clips it). */
internal fun LayoutCoordinates.visibleFraction(): Float {
	val area = size.width.toFloat() * size.height
	if (!isAttached || area <= 0f) return 0f
	val visible = boundsInWindow()
	return (visible.width * visible.height / area).coerceIn(0f, 1f)
}

/**
 * Whether the composition saved this widget's state as it left: a lazy list or a navigation saves an item's
 * state right before disposing it, in the same frame. A save for another reason (app going to the background)
 * is forgotten on the next main-thread message.
 */
internal class SavedOnLeaving {
	var isSaved = false
		private set

	val saver: Saver<Unit, Boolean> = Saver(
		save = {
			isSaved = true
			mainHandler.post { isSaved = false }
			true
		},
		restore = { }
	)

	private companion object {
		val mainHandler = Handler(Looper.getMainLooper())
	}
}

/**
 * Holds the page of a screen's widgets, and their models, in its ViewModelStoreOwner: closed with the screen. A
 * store of its own for each, which a widget gone for good leaves: in the screen's, which forgets nothing until it
 * closes, a catalog searched and filtered for long would keep every product it ever showed.
 */
internal class WidgetPageHolder : ViewModel() {
	val page = WidgetPage()
	private val owners = mutableMapOf<String, ViewModelStoreOwner>()

	fun owner(key: String): ViewModelStoreOwner = owners.getOrPut(key) {
		object : ViewModelStoreOwner {
			override val viewModelStore = ViewModelStore()
		}
	}

	fun forget(key: String) {
		owners.remove(key)
	}

	public override fun onCleared() {
		val closing = owners.values.toList()
		owners.clear()
		closing.forEach { it.viewModelStore.clear() }
		page.close()?.let { send ->
			WidgetViewModel.detachedScope.launch { runCatching { send() } }
		}
	}

	companion object {
		const val KEY = "co.ekoo.sdk.page"
	}
}

internal tailrec fun Context.findActivity(): Activity? = when (this) {
	is Activity -> this
	is ContextWrapper -> baseContext.findActivity()
	else -> null
}

// ─── Web widget 4.0.0 metrics ────────────────────────────────────────────────
// Measured on the web standalone widget (computed styles, 402px-wide viewport); mobile reuses them as dp.

internal object StandaloneMetrics {
	val circleSize = 80.dp
	/** The player panel starts at the circle's center (`margin-left: -40px; padding-left: 40px`). */
	val panelOverlap = 40.dp
	/** `.ekoo-widget-container-player` width: 280px, 350px with a picture. */
	val panelWidth = 280.dp
	val panelWidthWithImage = 350.dp
	/** `.ekoo-widget-container-player-container { margin-inline: 15px }` */
	val contentInset = 15.dp
	/** `.container-information-and-slider { gap: 6px }`, `.ekoo-informations { gap: 4px }`, row gap 6px. */
	val blockSpacing = 6.dp
	val metadataSpacing = 4.dp
	val rowSpacing = 6.dp
	/** Duration `width: 40px`; book icon 14x14 with a 16px glyph; track `flex: 1 1 129px`. */
	val durationWidth = 40.dp
	val transcriptIconSize = 14.dp
	val transcriptGlyphSize = 16.dp
	val trackWidth = 129.dp
	/** `.ekoo-widget-container-hook { padding-inline: 15px }`, chevron 21x37 then 8px. */
	val hookInset = 15.dp
	val chevronWidth = 21.dp
	val chevronHeight = 37.dp
	val chevronSpacing = 8.dp

	fun totalWidth(hasImage: Boolean) = circleSize - panelOverlap + if (hasImage) panelWidthWithImage else panelWidth

	/** Icon boxes of `.ekoo-player-img.*`. */
	fun iconSize(icon: String, playing: Boolean): Pair<androidx.compose.ui.unit.Dp, androidx.compose.ui.unit.Dp> = when {
		playing -> 20.dp to 24.dp
		icon == "icon-speaker" -> 30.dp to 33.dp
		icon == "icon-headphones-one" || icon == "icon-headphones-two" -> 33.dp to 34.dp
		else -> 20.dp to 24.dp
	}
}

// ─── Main layout ─────────────────────────────────────────────────────────────
//
// Full-width widget, circle at the leading edge, vertically centered.
// The circle is drawn last in the Box so it renders on top of the hook/panel.

@Composable
private fun StandaloneWidgetContent(viewModel: WidgetViewModel) {
	val state by viewModel.state.collectAsState()
	val styleCtx by viewModel.styleContext.collectAsState()
	val resolved by viewModel.resolvedWidget.collectAsState()
	val isTranscriptPresented by viewModel.isTranscriptPresented.collectAsState()
	val widgetVersion by viewModel.widgetVersion.collectAsState()
	val behavior = styleCtx.behavior
	val isReverse = behavior.direction == "reverse"
	val scale = styleCtx.position.scale.toFloat()

	val labels = remember(viewModel.locale, resolved, styleCtx.appearances, widgetVersion) {
		// The hook as drawn: widget 5.0.0's comes from its own config
		val v5 = resolved?.v5Config?.takeIf { widgetVersion == EkooWidgetVersion.V5 }
		WidgetLabels.of(
			viewModel.locale,
			WidgetLabels.context(
				resolved,
				v5?.closedStateMainText ?: styleCtx.appearances.closedStateMainText,
				v5?.closedStateSecondaryText ?: styleCtx.appearances.closedStateSecondaryText,
				viewModel.productId
			)
		)
	}

	val panelVisible = when {
		behavior.alwaysOpen -> true
		state == EkooWidgetState.Playing || state == EkooWidgetState.Paused -> true
		else -> false
	}

	CompositionLocalProvider(LocalWidgetLabels provides labels) {
	Column(modifier = Modifier.fillMaxWidth()) {
		if (widgetVersion == EkooWidgetVersion.V5) {
			V5InPageWidget(viewModel)
		} else Box(
			modifier = Modifier
				.fillMaxWidth()
				// Unlike the web's `transform: scale` (drawn bigger, same room in the page), the widget takes
				// the room it is drawn in: nothing overlaps the views around it, and it lays out within the width.
				.scaledLayout(scale, alignEnd = isReverse)
		) {
			// Layer 1 — back: hook or player panel
			Crossfade(targetState = panelVisible, label = "widget_panel") { showPanel ->
				if (showPanel) {
					resolved?.let { res ->
						StandalonePlayerPanel(
							viewModel = viewModel,
							resolved = res,
							styleCtx = styleCtx,
							isReverse = isReverse
						)
					}
				} else if (!behavior.alwaysOpen) {
					StandaloneHookView(viewModel = viewModel, styleCtx = styleCtx, isReverse = isReverse)
				}
			}

			// Layer 2 — front: circle at leading edge, vertically centered (drawn last = on top)
			Box(modifier = Modifier.align(if (isReverse) Alignment.CenterEnd else Alignment.CenterStart)) {
				StandaloneCircleView(viewModel = viewModel, styleCtx = styleCtx)
			}
		}

		// Transcript card below the widget
		val transcript = resolved?.review?.transcript
		// The v4 card, under the widget; widget 5.0.0 floats its transcript over the page (`V5InPageWidget`)
		AnimatedVisibility(
			visible = isTranscriptPresented && !transcript.isNullOrEmpty() && widgetVersion != EkooWidgetVersion.V5,
			enter = fadeIn() + expandVertically(),
			exit = fadeOut() + shrinkVertically()
		) {
			if (!transcript.isNullOrEmpty()) {
				StandaloneTranscriptCard(
					transcript = transcript,
					theme = styleCtx.theme,
					onClose = { viewModel.closeTranscript() }
				)
			}
		}
	}
	}
}

// ─── Scale (`position.scale`) ─────────────────────────────────────────────────

/**
 * Measures the content at 1/scale of the room it gets, reports its size times scale and draws it scaled
 * from the matching top corner, so it fills exactly the room it takes.
 */
internal fun Modifier.scaledLayout(scale: Float, alignEnd: Boolean): Modifier {
	if (!scale.isFinite() || scale <= 0f || scale == 1f) return this
	return this.layout { measurable, constraints ->
		fun down(value: Int) = if (value == Constraints.Infinity) value else (value / scale).roundToInt()
		val placeable = measurable.measure(
			Constraints(
				minWidth = down(constraints.minWidth),
				maxWidth = down(constraints.maxWidth),
				minHeight = down(constraints.minHeight),
				maxHeight = down(constraints.maxHeight)
			)
		)
		val width = (placeable.width * scale).roundToInt().coerceIn(constraints.minWidth, constraints.maxWidth)
		val height = (placeable.height * scale).roundToInt().coerceIn(constraints.minHeight, constraints.maxHeight)
		layout(width, height) {
			placeable.placeWithLayer(if (alignEnd) width - placeable.width else 0, 0) {
				scaleX = scale
				scaleY = scale
				transformOrigin = TransformOrigin(if (alignEnd) 1f else 0f, 0f)
			}
		}
	}
}

// ─── Circle button ────────────────────────────────────────────────────────────

@Composable
private fun StandaloneCircleView(
	viewModel: WidgetViewModel,
	styleCtx: EkooStandaloneStyleContext
) {
	val locale = viewModel.locale
	val labels = LocalWidgetLabels.current
	val state by viewModel.state.collectAsState()
	val theme = styleCtx.theme
	val behavior = styleCtx.behavior

	Box(modifier = Modifier.size(80.dp), contentAlignment = Alignment.Center) {
		if (behavior.animation == "pulse") {
			StandalonePulseRings(
				pulseColor = parseHexColor(theme.backgroundOutside),
				shortDuration = behavior.animationDuration == "short"
			)
		}

		Box(
			modifier = Modifier
				.size(80.dp)
				// `.ekoo-widget-picture { filter: drop-shadow(0px 2px 4px rgba(45, 55, 72, 0.3)) }`
				.graphicsLayer {
					shadowElevation = 4.dp.toPx()
					shape = CircleShape
					clip = false
					ambientShadowColor = Color(0x4D2D3748)
					spotShadowColor = Color(0x4D2D3748)
				}
				.clip(CircleShape)
				.background(
					// `radial-gradient(92.5% 92.5% at 50% 50%, inside, outside)`
					Brush.radialGradient(
						colors = listOf(
							parseHexColor(theme.backgroundInside),
							parseHexColor(theme.backgroundOutside)
						),
						radius = with(androidx.compose.ui.platform.LocalDensity.current) { (StandaloneMetrics.circleSize * 0.925f).toPx() }
					)
				)
				.then(if (theme.borderWidth > 0) Modifier.border(theme.borderWidth.dp, parseHexColor(theme.borderColor), CircleShape) else Modifier)
				.clickable(role = Role.Button) {
					if (state == EkooWidgetState.Playing) viewModel.pause() else viewModel.play()
				}
				.semantics {
					contentDescription = if (state == EkooWidgetState.Playing) labels.pause else labels.play
				},
			contentAlignment = Alignment.Center
		) {
			val playing = state == EkooWidgetState.Playing
			val (iconWidth, iconHeight) = StandaloneMetrics.iconSize(behavior.icon, playing)
			WidgetIconView(
				definition = WidgetIcons.circleIcon(behavior.icon, playing),
				color = parseHexColor(theme.iconColor),
				modifier = Modifier.size(iconWidth, iconHeight)
			)
		}

		if (behavior.iconListen) {
			StandaloneListenText(
				text = if (locale == "en") "LISTEN" else "ÉCOUTER",
				color = parseHexColor(theme.iconColor),
				modifier = Modifier.size(80.dp)
			)
		}
	}
}

// ─── Pulse rings ─────────────────────────────────────────────────────────────

@Composable
private fun StandalonePulseRings(pulseColor: Color, shortDuration: Boolean) {
	// A short animation stops after 5 seconds, like the web and iOS
	var active by remember(shortDuration) { mutableStateOf(true) }
	LaunchedEffect(shortDuration) {
		if (shortDuration) {
			delay(5_000L)
			active = false
		}
	}
	if (!active) return
	val infiniteTransition = rememberInfiniteTransition(label = "pulse")

	val r1Scale by infiniteTransition.animateFloat(
		initialValue = 1f, targetValue = 1.45f,
		animationSpec = infiniteRepeatable(tween(2000, easing = LinearEasing), RepeatMode.Restart),
		label = "r1scale"
	)
	val r1Alpha by infiniteTransition.animateFloat(
		initialValue = 0.7f, targetValue = 0f,
		animationSpec = infiniteRepeatable(tween(2000, easing = LinearEasing), RepeatMode.Restart),
		label = "r1alpha"
	)
	val r2Scale by infiniteTransition.animateFloat(
		initialValue = 1f, targetValue = 1.45f,
		animationSpec = infiniteRepeatable(tween(2000, delayMillis = 500, easing = LinearEasing), RepeatMode.Restart),
		label = "r2scale"
	)
	val r2Alpha by infiniteTransition.animateFloat(
		initialValue = 0.7f, targetValue = 0f,
		animationSpec = infiniteRepeatable(tween(2000, delayMillis = 500, easing = LinearEasing), RepeatMode.Restart),
		label = "r2alpha"
	)

	Box(modifier = Modifier.size(80.dp), contentAlignment = Alignment.Center) {
		Box(
			modifier = Modifier
				.size(80.dp)
				.graphicsLayer { scaleX = r1Scale; scaleY = r1Scale; alpha = r1Alpha }
				.clip(CircleShape)
				.background(pulseColor)
		)
		Box(
			modifier = Modifier
				.size(80.dp)
				.graphicsLayer { scaleX = r2Scale; scaleY = r2Scale; alpha = r2Alpha }
				.clip(CircleShape)
				.background(pulseColor)
		)
	}
}

// ─── Hook (closed state) ─────────────────────────────────────────────────────
//
// Full-width capsule. An 80dp spacer at the leading edge reserves space for the
// circle overlay. The text fills the remaining width.

@Composable
private fun StandaloneHookView(
	viewModel: WidgetViewModel,
	styleCtx: EkooStandaloneStyleContext,
	isReverse: Boolean
) {
	val theme = styleCtx.theme
	val behavior = styleCtx.behavior
	val appearances = styleCtx.appearances
	val mainText = appearances.closedStateMainText
	val secondaryText = appearances.closedStateSecondaryText
	// Web: no background behind the hook, chevron then texts in the closed-state text color; nothing
	// at all when both texts are empty.
	val hasText = mainText.isNotEmpty() || secondaryText.isNotEmpty()
	val textColor = parseHexColor(theme.closedStateTextColor)

	Row(
		modifier = Modifier
			.fillMaxWidth()
			.height(StandaloneMetrics.circleSize)
			.clickable(interactionSource = null, indication = null) { viewModel.play() },
		verticalAlignment = Alignment.CenterVertically,
		horizontalArrangement = if (isReverse) Arrangement.End else Arrangement.Start
	) {
		if (isReverse) {
			if (hasText) {
				HookTextColumn(mainText, secondaryText, theme, Alignment.End, Modifier.weight(1f, fill = false))
				if (behavior.closedStateDisplayChevron) {
					WidgetIconView(
						definition = WidgetIcons.chevronLeft,
						color = textColor,
						mirrored = true,
						modifier = Modifier
							.padding(start = StandaloneMetrics.chevronSpacing)
							.size(StandaloneMetrics.chevronWidth, StandaloneMetrics.chevronHeight)
					)
				}
				Spacer(modifier = Modifier.width(StandaloneMetrics.hookInset))
			}
			Spacer(modifier = Modifier.size(StandaloneMetrics.circleSize)) // circle placeholder
		} else {
			Spacer(modifier = Modifier.size(StandaloneMetrics.circleSize)) // circle placeholder
			if (hasText) {
				Spacer(modifier = Modifier.width(StandaloneMetrics.hookInset))
				if (behavior.closedStateDisplayChevron) {
					WidgetIconView(
						definition = WidgetIcons.chevronLeft,
						color = textColor,
						modifier = Modifier
							.padding(end = StandaloneMetrics.chevronSpacing)
							.size(StandaloneMetrics.chevronWidth, StandaloneMetrics.chevronHeight)
					)
				}
				HookTextColumn(mainText, secondaryText, theme, Alignment.Start, Modifier.weight(1f, fill = false))
			}
		}
	}
}

@Composable
private fun HookTextColumn(
	mainText: String,
	secondaryText: String,
	theme: EkooStandaloneTheme,
	alignment: Alignment.Horizontal,
	modifier: Modifier = Modifier
) {
	Column(modifier = modifier, horizontalAlignment = alignment, verticalArrangement = Arrangement.spacedBy(2.dp)) {
		if (mainText.isNotEmpty()) {
			WidgetText(
				text = mainText,
				style = widgetTextStyle(theme.fontFamily, theme.closedStateMainTextSize, theme.closedStateMainTextWeight),
				color = parseHexColor(theme.closedStateTextColor),
				maxLines = 2
			)
		}
		if (secondaryText.isNotEmpty()) {
			WidgetText(
				text = secondaryText,
				style = widgetTextStyle(theme.fontFamily, theme.closedStateSecondaryTextSize, theme.closedStateSecondaryTextWeight),
				color = parseHexColor(theme.closedStateTextColor),
				maxLines = 2
			)
		}
	}
}

// ─── Player panel (open state) ────────────────────────────────────────────────
//
// Full-width panel. 80dp leading spacer reserves space for the circle; content
// starts flush with the circle's right edge.

@Composable
private fun StandalonePlayerPanel(
	viewModel: WidgetViewModel,
	resolved: ResolvedWidgetData,
	styleCtx: EkooStandaloneStyleContext,
	isReverse: Boolean
) {
	val theme = styleCtx.theme
	val behavior = styleCtx.behavior
	val artworkUrl = styleCtx.appearances.backgroundImage?.takeIf { it.isNotEmpty() }
		?: resolved.review.user?.imageUrl?.takeIf { it.isNotEmpty() }
	val showsImage = behavior.showImage && artworkUrl != null
	// `linear-gradient(90deg, #fff, #ebebeb)` from the circle's center, round on the far side.
	val panelShape = if (isReverse) {
		RoundedCornerShape(topStart = 40.dp, bottomStart = 40.dp)
	} else {
		RoundedCornerShape(topEnd = 40.dp, bottomEnd = 40.dp)
	}

	Box(
		modifier = Modifier
			.fillMaxWidth()
			.wrapContentWidth(if (isReverse) Alignment.End else Alignment.Start)
			.widthIn(max = StandaloneMetrics.totalWidth(showsImage))
			.fillMaxWidth()
			.height(StandaloneMetrics.circleSize)
	) {
		Box(
			modifier = Modifier
				.matchParentSize()
				.padding(start = if (isReverse) 0.dp else StandaloneMetrics.panelOverlap, end = if (isReverse) StandaloneMetrics.panelOverlap else 0.dp)
				.graphicsLayer {
					if (theme.playerShadow) {
						// `box-shadow: 0 2px 8px rgba(0, 0, 0, 0.15)`
						shadowElevation = 4.dp.toPx()
						shape = panelShape
						clip = false
					}
				}
				.clip(panelShape)
				.background(
					Brush.horizontalGradient(
						colors = if (isReverse)
							listOf(Color(0xFFEBEBEB.toInt()), Color.White)
						else
							listOf(Color.White, Color(0xFFEBEBEB.toInt()))
					)
				)
		)
		Row(
			modifier = Modifier
				.fillMaxSize()
				.padding(
					start = if (isReverse) StandaloneMetrics.contentInset else StandaloneMetrics.circleSize + StandaloneMetrics.contentInset,
					end = if (isReverse) StandaloneMetrics.circleSize + StandaloneMetrics.contentInset else StandaloneMetrics.contentInset
				),
			horizontalArrangement = Arrangement.spacedBy(StandaloneMetrics.contentInset),
			verticalAlignment = Alignment.CenterVertically
		) {
			// Reversed, the picture goes to the far side, like the web's row-reverse
			if (showsImage && isReverse) {
				StandaloneArtwork(resolved = resolved, theme = theme, backgroundImage = styleCtx.appearances.backgroundImage)
			}

			Column(
				modifier = Modifier.weight(1f),
				verticalArrangement = Arrangement.spacedBy(StandaloneMetrics.blockSpacing),
				horizontalAlignment = if (isReverse) Alignment.End else Alignment.Start
			) {
				StandaloneMetadata(resolved = resolved, theme = theme, isReverse = isReverse)
				StandaloneProgressRow(viewModel = viewModel, resolved = resolved, styleCtx = styleCtx)
			}

			if (showsImage && !isReverse) {
				StandaloneArtwork(resolved = resolved, theme = theme, backgroundImage = styleCtx.appearances.backgroundImage)
			}
		}
	}
}

// ─── Metadata ─────────────────────────────────────────────────────────────────

@Composable
private fun StandaloneMetadata(
	resolved: ResolvedWidgetData,
	theme: EkooStandaloneTheme,
	isReverse: Boolean
) {
	val userFullName = listOfNotNull(
		resolved.review.user?.firstname?.takeIf { it.isNotEmpty() },
		resolved.review.user?.lastname?.takeIf { it.isNotEmpty() }
	).joinToString(" ")
	val title = userFullName.ifEmpty { resolved.review.name ?: resolved.productName ?: resolved.review.id }
	val description = resolved.review.user?.description
	val rating = resolved.review.rating ?: 0
	val textColor = parseHexColor(theme.openStateTextColor)

	Column(
		horizontalAlignment = if (isReverse) Alignment.End else Alignment.Start,
		verticalArrangement = Arrangement.spacedBy(StandaloneMetrics.metadataSpacing),
		modifier = Modifier.fillMaxWidth()
	) {
		WidgetText(
			text = title,
			style = widgetTextStyle(theme.fontFamily, 14.0, 600),
			color = textColor,
			maxLines = 1
		)
		if (!description.isNullOrEmpty()) {
			WidgetText(
				text = description,
				style = widgetTextStyle(theme.fontFamily, 12.0, 400),
				color = textColor,
				maxLines = 1
			)
		}
		if (rating > 0) {
			Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
				repeat(5) { index ->
					// The web's 14px stars, an empty one the same star at 30 %: the Material star spans 20 of
					// its 24 units, so it is drawn at 14 * 24 / 20 in a 14dp box
					Box(modifier = Modifier.size(14.dp), contentAlignment = Alignment.Center) {
						WidgetIconView(
							definition = WidgetIcons.star,
							color = parseHexColor(theme.starsColor).copy(alpha = if (index < rating) 1f else 0.3f),
							modifier = Modifier.requiredSize(16.8.dp)
						)
					}
				}
			}
		}
	}
}

// ─── Progress row ─────────────────────────────────────────────────────────────

@Composable
private fun StandaloneProgressRow(
	viewModel: WidgetViewModel,
	resolved: ResolvedWidgetData,
	styleCtx: EkooStandaloneStyleContext
) {
	val labels = LocalWidgetLabels.current
	val theme = styleCtx.theme
	val behavior = styleCtx.behavior
	val progressRatio by viewModel.progressRatio.collectAsState()
	val durationLabel by viewModel.durationLabel.collectAsState()
	val isTranscriptPresented by viewModel.isTranscriptPresented.collectAsState()
	val hasTranscript = !resolved.review.transcript.isNullOrEmpty()
	val textColor = parseHexColor(theme.openStateTextColor)
	val accentColor = parseHexColor(theme.backgroundOutside)

	// Web order: duration, track, book; with the waveform the track comes last (`order: 1`); the
	// row reversed with the widget (`flex-direction: row-reverse`), sized to its content.
	val durationPart: @Composable RowScope.() -> Unit = {
			WidgetText(
				text = durationLabel,
				style = widgetTextStyle(theme.fontFamily, 12.0, 600),
				color = textColor,
				maxLines = 1,
				softWrap = false,
				modifier = Modifier.widthIn(min = StandaloneMetrics.durationWidth)
			)
	}
	val bookPart: @Composable RowScope.() -> Unit = {
			if (behavior.showTranscript && hasTranscript) {
				Box(
					modifier = Modifier
						.size(StandaloneMetrics.transcriptIconSize)
						.clickable(interactionSource = null, indication = null) {
							if (isTranscriptPresented) viewModel.closeTranscript() else viewModel.openTranscript()
						}
						.semantics {
							contentDescription = labels.showTranscript
							role = Role.Button
						},
					contentAlignment = Alignment.Center
				) {
					// `background-size: 16px 16px` in a 14x14 box: the 24-unit icon at 16dp, 2-unit stroke.
					WidgetIconView(
						definition = WidgetIcons.bookOpenText,
						color = textColor,
						strokeWidth = 2f,
						modifier = Modifier.requiredSize(StandaloneMetrics.transcriptGlyphSize)
					)
				}
			}
	}
	val trackPart: @Composable RowScope.() -> Unit = {
			if (styleCtx.appearances.showsWaveform) {
				val css = styleCtx.cssOverrides
				StandaloneWaveformProgress(
					ratio = progressRatio,
					activeColor = parseHexColor(css.progressActive ?: theme.backgroundInside, fallback = Color.White),
					inactiveColor = parseHexColor(css.progressInactive ?: "#00000026", fallback = Color.Black.copy(alpha = 0.15f)),
					heightDp = (css.waveformHeight ?: 12.0).toFloat(),
					onSeek = { viewModel.seek(it) },
					modifier = Modifier.weight(1f, fill = false).width(StandaloneMetrics.trackWidth)
				)
			} else {
				// The web range input: a 4dp #e0e0e0 track (filled only when the CSS sets
				// --ekoo-progress-active / -inactive) and an 8dp thumb in the theme gradient.
				val css = styleCtx.cssOverrides
				val filled = css.progressActive != null || css.progressInactive != null
				StandaloneWaveformProgress(
					ratio = progressRatio,
					activeColor = parseHexColor(css.progressActive ?: "#fff", fallback = Color.White),
					inactiveColor = if (filled) {
						parseHexColor(css.progressInactive ?: "#00000026", fallback = Color.Black.copy(alpha = 0.15f))
					} else {
						Color(0xFFE0E0E0)
					},
					heightDp = 8f,
					onSeek = { viewModel.seek(it) },
					line = TrackLine(
						thumbInside = parseHexColor(theme.backgroundInside),
						thumbOutside = accentColor,
						filled = filled
					),
					modifier = Modifier.weight(1f, fill = false).width(StandaloneMetrics.trackWidth)
				)
			}
	}
	val parts = if (styleCtx.appearances.showsWaveform) {
		listOf(durationPart, bookPart, trackPart)
	} else {
		listOf(durationPart, trackPart, bookPart)
	}
	Row(
		verticalAlignment = Alignment.CenterVertically,
		horizontalArrangement = Arrangement.spacedBy(StandaloneMetrics.rowSpacing)
	) {
		(if (behavior.direction == "reverse") parts.asReversed() else parts).forEach { it() }
	}
}

// ─── Waveform progress ────────────────────────────────────────────────────────
// Widget 4.0.0 `progressBackground`: the built-in 60x24 pattern of 12 bars, repeated along the
// track at the waveform height, the played part in the active color.

/** (x, y, height) of each bar in the 60x24 pattern; every bar is 3 wide with rounded ends. */
private val WAVEFORM_BARS = listOf(
	Triple(0f, 7f, 10f), Triple(5f, 3f, 18f), Triple(10f, 5f, 14f), Triple(15f, 0f, 24f),
	Triple(20f, 6f, 12f), Triple(25f, 4f, 16f), Triple(30f, 8f, 8f), Triple(35f, 2f, 20f),
	Triple(40f, 5f, 14f), Triple(45f, 7f, 10f), Triple(50f, 1f, 22f), Triple(55f, 4f, 16f)
)

/** The plain web range input look: thin track and a small round thumb (no waveform). */
private data class TrackLine(val thumbInside: Color, val thumbOutside: Color, val filled: Boolean)

@Composable
private fun StandaloneWaveformProgress(
	ratio: Float,
	activeColor: Color,
	inactiveColor: Color,
	heightDp: Float,
	onSeek: (Float) -> Unit,
	modifier: Modifier = Modifier,
	line: TrackLine? = null
) {
	val labels = LocalWidgetLabels.current
	val clamped = ratio.coerceIn(0f, 1f)
	// Touch area taller than the bars so the track stays easy to hit; the bars stay centered.
	// The gestures stay installed: they call the latest seek, the current widget's after a change in place
	val currentOnSeek by rememberUpdatedState(onSeek)
	Box(
		modifier = modifier
			.height(heightDp.dp)
			.pointerInput(Unit) {
				detectTapGestures { offset ->
					if (size.width > 0) currentOnSeek((offset.x / size.width).coerceIn(0f, 1f))
				}
			}
			.pointerInput(Unit) {
				detectHorizontalDragGestures { change, _ ->
					if (size.width > 0) currentOnSeek((change.position.x / size.width).coerceIn(0f, 1f))
				}
			}
			.semantics {
				contentDescription = labels.audioProgress
				progressBarRangeInfo = ProgressBarRangeInfo(clamped, 0f..1f)
				setProgress { target ->
					onSeek(target.coerceIn(0f, 1f))
					true
				}
			},
		contentAlignment = Alignment.Center
	) {
		if (line == null) {
			WaveformBars(clamped, activeColor, inactiveColor, Modifier.fillMaxWidth().height(maxOf(heightDp, 4f).dp))
		} else {
			LineTrack(clamped, activeColor, inactiveColor, line, Modifier.fillMaxWidth().height(heightDp.dp))
		}
	}
}

@Composable
private fun LineTrack(ratio: Float, activeColor: Color, inactiveColor: Color, line: TrackLine, modifier: Modifier) {
	Canvas(modifier = modifier) {
		val trackHeight = 4.dp.toPx()
		val top = (size.height - trackHeight) / 2f
		val radius = CornerRadius(trackHeight / 2f)
		drawRoundRect(inactiveColor, topLeft = androidx.compose.ui.geometry.Offset(0f, top), size = androidx.compose.ui.geometry.Size(size.width, trackHeight), cornerRadius = radius)
		if (line.filled) {
			clipRect(right = size.width * ratio) {
				drawRoundRect(activeColor, topLeft = androidx.compose.ui.geometry.Offset(0f, top), size = androidx.compose.ui.geometry.Size(size.width, trackHeight), cornerRadius = radius)
			}
		}
		// A range thumb stays inside the track: its center runs from 4 to width - 4.
		val thumb = 8.dp.toPx()
		val center = androidx.compose.ui.geometry.Offset(thumb / 2f + (size.width - thumb) * ratio, size.height / 2f)
		drawCircle(
			brush = Brush.radialGradient(listOf(line.thumbInside, line.thumbOutside), center = center, radius = thumb * 0.925f),
			radius = thumb / 2f,
			center = center
		)
	}
}

@Composable
private fun WaveformBars(ratio: Float, activeColor: Color, inactiveColor: Color, modifier: Modifier) {
	Canvas(modifier = modifier) {
		val scale = size.height / 24f
		val tileWidth = 60f * scale
		if (tileWidth <= 0f) return@Canvas
		val bars = Path()
		var origin = 0f
		while (origin < size.width) {
			for ((x, y, barHeight) in WAVEFORM_BARS) {
				val left = origin + x * scale
				if (left >= size.width) break
				bars.addRoundRect(
					RoundRect(
						left = left,
						top = y * scale,
						right = minOf(left + 3f * scale, size.width),
						bottom = (y + barHeight) * scale,
						cornerRadius = CornerRadius(1.5f * scale)
					)
				)
			}
			origin += tileWidth
		}
		drawPath(bars, inactiveColor)
		clipRect(right = size.width * ratio) {
			drawPath(bars, activeColor)
		}
	}
}

// ─── Artwork ──────────────────────────────────────────────────────────────────

@Composable
private fun StandaloneArtwork(resolved: ResolvedWidgetData, theme: EkooStandaloneTheme, backgroundImage: String? = null) {
	val user = resolved.review.user
	val imageUrl = backgroundImage?.takeIf { it.isNotEmpty() }
		?: user?.imageUrl?.takeIf { it.isNotEmpty() }?.let { url ->
			// A reviewer's photo can be a path on the Ekoo server, like on the web
			if (url.startsWith("http")) url
			else runCatching { "${EkooSdk.requireConfiguration().baseUrl.trimEnd('/')}/${url.trimStart('/')}" }.getOrDefault(url)
		}
	val initials = buildString {
		user?.firstname?.firstOrNull()?.let { append(it) }
		user?.lastname?.firstOrNull()?.let { append(it) }
	}
	val textColor = parseHexColor(theme.openStateTextColor)

	Box(
		modifier = Modifier
			.size(56.dp)
			.clip(CircleShape)
			.background(parseHexColor(theme.backgroundOutside).copy(alpha = 0.12f)),
		contentAlignment = Alignment.Center
	) {
		// Fallback: initials or person icon (shown when image is absent/loading/failed)
		if (initials.isNotEmpty()) {
			WidgetText(
				text = initials,
				style = widgetTextStyle(theme.fontFamily, 14.0, 700),
				color = textColor
			)
		} else {
			WidgetIconView(WidgetIcons.person, color = textColor.copy(alpha = 0.6f), modifier = Modifier.size(20.dp))
		}

		// Image on top — covers fallback when loaded successfully
		if (imageUrl != null) {
			AsyncImage(
				model = imageUrl,
				contentDescription = null,
				contentScale = ContentScale.Crop,
				modifier = Modifier
					.size(56.dp)
					.clip(CircleShape)
			)
		}
	}
}

// ─── Transcript card ──────────────────────────────────────────────────────────

@Composable
private fun StandaloneTranscriptCard(
	transcript: String,
	theme: EkooStandaloneTheme,
	onClose: () -> Unit
) {
	val labels = LocalWidgetLabels.current
	val scrollState = rememberScrollState()
	Column(
		modifier = Modifier
			.fillMaxWidth()
			.padding(top = 8.dp)
			.clip(RoundedCornerShape(16.dp))
			.background(Color.White)
			.padding(horizontal = 16.dp, vertical = 14.dp)
	) {
		Row(
			modifier = Modifier.fillMaxWidth(),
			horizontalArrangement = Arrangement.End
		) {
			Box(
				modifier = Modifier
					.size(24.dp)
					.clickable(role = Role.Button, onClick = onClose)
					.semantics { contentDescription = labels.closeTranscript },
				contentAlignment = Alignment.Center
			) {
				WidgetIconView(
					WidgetIcons.close,
					color = parseHexColor(theme.openStateTextColor).copy(alpha = 0.6f),
					modifier = Modifier.size(12.dp)
				)
			}
		}
		WidgetText(
			text = transcript,
			style = widgetTextStyle(theme.fontFamily, 12.0, 400),
			color = parseHexColor(theme.openStateTextColor).copy(alpha = 0.9f),
			modifier = Modifier
				.heightIn(max = 200.dp)
				.verticalScroll(scrollState)
		)
	}
}

// ─── Helpers ──────────────────────────────────────────────────────────────────

internal fun parseHexColor(hex: String, fallback: Color = Color.Black): Color {
	val normalized = hex.trim().removePrefix("#")
	val expanded = when (normalized.length) {
		// CSS short forms: #rgb, #rgba
		3 -> normalized.map { "$it$it" }.joinToString("") + "FF"
		4 -> normalized.map { "$it$it" }.joinToString("")
		6 -> normalized + "FF"
		8 -> normalized
		else -> return fallback
	}
	val value = expanded.toLongOrNull(16) ?: return fallback
	val r = ((value shr 24) and 0xff) / 255f
	val g = ((value shr 16) and 0xff) / 255f
	val b = ((value shr 8) and 0xff) / 255f
	val a = (value and 0xff) / 255f
	return Color(r, g, b, a)
}

/**
 * The widget's text, without Material: its style is the widget's alone, not merged with the host's theme
 * (a MaterialTheme's line height and letter spacing), like the web widget in its shadow DOM.
 */
@Composable
private fun WidgetText(
	text: String,
	style: TextStyle,
	color: Color,
	modifier: Modifier = Modifier,
	maxLines: Int = Int.MAX_VALUE,
	softWrap: Boolean = true
) {
	BasicText(
		text = text,
		modifier = modifier,
		style = style.copy(color = color),
		overflow = TextOverflow.Clip,
		softWrap = softWrap,
		maxLines = maxLines
	)
}

internal fun widgetTextStyle(fontFamily: String, size: Double, weight: Int): TextStyle {
	// Arial and Helvetica only have regular and bold: a browser draws 500 as regular and 600 as bold.
	val twoWeightFamily = fontFamily.contains("arial", ignoreCase = true) || fontFamily.contains("helvetica", ignoreCase = true)
	val fw = when {
		twoWeightFamily -> if (weight >= 600) FontWeight.Bold else FontWeight.Normal
		weight >= 700 -> FontWeight.Bold
		weight >= 600 -> FontWeight.SemiBold
		weight >= 500 -> FontWeight.Medium
		else -> FontWeight.Normal
	}
	val ff = cssFontFamily(fontFamily)
	return TextStyle(fontSize = size.sp, fontWeight = fw, fontFamily = ff)
}

/**
 * The family of a CSS `font-family` list Android can draw: the first it knows of, by name (Georgia, Menlo...) or by
 * generic family (`serif`, `monospace`); else sans-serif, like before.
 */
internal fun cssFontFamily(css: String): FontFamily {
	if (css.equals("Montserrat", ignoreCase = true)) return FontFamily.Default
	for (candidate in css.split(',')) {
		when (candidate.trim(' ', '"', '\'').lowercase()) {
			"serif", "ui-serif", "georgia", "times", "times new roman", "garamond", "palatino" -> return FontFamily.Serif
			"monospace", "ui-monospace", "menlo", "monaco", "courier", "courier new", "consolas", "sf mono" -> return FontFamily.Monospace
			"cursive" -> return FontFamily.Cursive
			"sans-serif", "system-ui", "ui-sans-serif", "arial", "helvetica", "roboto", "inter" -> return FontFamily.SansSerif
		}
	}
	return FontFamily.SansSerif
}

// ─── Curved "ÉCOUTER" label ──────────────────────────────────────────────────
// Web `getListenText()`: the word on an arc along the bottom of the circle, Arial 600, letter-spacing
// 0.1rem, in a 75x22 SVG scaled into the 40x20 `.ekoo-player-listen-text` box (factor 40/75).

@Composable
private fun StandaloneListenText(text: String, color: Color, modifier: Modifier) {
	Canvas(modifier = modifier) {
		val isEnglish = text == "LISTEN"
		val svgWidth = if (isEnglish) 53f else 75f
		val arcRadius = if (isEnglish) 40f else 50f
		val chord = svgWidth - 4f
		val scale = minOf(40f / svgWidth, 20f / 22f) * density
		val radius = arcRadius * scale
		val halfAngle = Math.toDegrees(kotlin.math.asin((chord / 2f / arcRadius).toDouble())).toFloat()
		val sagitta = (arcRadius - kotlin.math.sqrt(arcRadius * arcRadius - chord * chord / 4f)) * scale
		val boxTop = size.height - 20.dp.toPx()
		val chordY = boxTop + (20.dp.toPx() - 22f * scale) / 2f + 11f * scale
		val centerX = size.width / 2f
		val centerY = chordY + sagitta - radius

		val arc = android.graphics.Path().apply {
			arcTo(centerX - radius, centerY - radius, centerX + radius, centerY + radius, 90f + halfAngle, -2f * halfAngle, true)
		}
		val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
			this.color = android.graphics.Color.argb(
				(color.alpha * 255).toInt(), (color.red * 255).toInt(), (color.green * 255).toInt(), (color.blue * 255).toInt()
			)
			textSize = 13.333f * scale
			typeface = android.graphics.Typeface.create(android.graphics.Typeface.SANS_SERIF, android.graphics.Typeface.BOLD)
			letterSpacing = 1.6f / 13.333f
			textAlign = android.graphics.Paint.Align.LEFT
		}
		val arcLength = android.graphics.PathMeasure(arc, false).length
		// Centered on the arc, like `startOffset="50%" text-anchor="middle"`.
		val textWidth = paint.measureText(text)
		drawContext.canvas.nativeCanvas.drawTextOnPath(text, arc, (arcLength - textWidth) / 2f, 0f, paint)
	}
}
