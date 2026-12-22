package co.ekoo.sdk.ui

import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.TextStyle
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.border
import coil.compose.AsyncImage
import androidx.compose.foundation.background
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.BiasAlignment
import co.ekoo.sdk.EkooSdk
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.StartOffsetType
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import co.ekoo.sdk.model.EkooWidgetState
import co.ekoo.sdk.model.EkooV5Config
import co.ekoo.sdk.model.ResolvedWidgetData
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/** The icons of widget 5.0.0 (`view/tokens.js`), as their SVG path data. */
internal object V5Icons {
	val headset = WidgetIconDefinition(
		Size(24f, 24f),
		listOf("M11.433 3.048C6.92 3.34 3.5 7.298 3.5 11.822v6.318c0 1.568 1.266 2.833 2.833 2.833h.945c1.039 0 1.889-.85 1.889-1.889v-3.777c0-1.04-.85-1.89-1.89-1.89h-.273c-.892 0-1.615-.722-1.615-1.614 0-3.627 2.795-6.781 6.413-6.885.884-.027 1.765.124 2.59.445.826.32 1.578.803 2.213 1.42s1.14 1.354 1.485 2.17.521 1.69.521 2.576c0 1.043-.846 1.889-1.889 1.889-1.039 0-1.889.85-1.889 1.889v3.777c0 1.04.85 1.89 1.89 1.89h.944c1.567 0 2.833-1.266 2.833-2.834v-6.611c0-4.883-4.118-8.802-9.067-8.481")
	)

	/** Five rounded bars (`rect`s with `rx` 1.15) */
	val waves = WidgetIconDefinition(
		Size(24f, 24f),
		listOf(Triple(2.85, 9.0, 6.0), Triple(6.8, 6.5, 11.0), Triple(10.85, 4.0, 16.0), Triple(14.9, 6.5, 11.0), Triple(18.85, 9.0, 6.0))
			.map { (x, y, h) ->
				val r = 1.15
				"M${x + r} ${y}a$r $r 0 0 1 $r ${r}v${h - 2 * r}a$r $r 0 0 1 -$r ${r}a$r $r 0 0 1 -$r -${r}v-${h - 2 * r}a$r $r 0 0 1 $r -${r}z"
			}
	)

	val play = WidgetIconDefinition(
		Size(24f, 24f),
		listOf("M19.102 11.098c.694.4.694 1.403 0 1.804l-10.204 5.89c-.694.401-1.562-.1-1.562-.902V6.11c0-.802.868-1.303 1.562-.902z")
	)

	val pause = WidgetIconDefinition(
		Size(24f, 24f),
		listOf("M7.92 19.144c1.122 0 2.04-.919 2.04-2.041V6.898c0-1.122-.918-2.04-2.04-2.04s-2.041.918-2.041 2.04v10.205c0 1.122.918 2.04 2.04 2.04m6.122-12.246v10.205c0 1.122.919 2.04 2.041 2.04s2.041-.918 2.041-2.04V6.898c0-1.122-.918-2.04-2.04-2.04s-2.042.918-2.042 2.04")
	)

	/** Stroked (1.5) */
	val book = WidgetIconDefinition(
		Size(18f, 16f),
		listOf("M428 54.7992C428.755 53.792 429.6 53.1992 431.2 53.1992H432.32C434.054 53.1992 434.922 53.1992 435.461 53.7384 436 54.2768 436 55.1432 436 56.8792V61.1192C436 62.8536 436 63.7216 435.461 64.26 434.922 64.7992 434.054 64.7992 432.32 64.7992H430.44C429.865 64.7991 429.307 64.9984 428.862 65.363 428.418 65.7277 428.113 66.2352 428 66.7992 427.887 66.2352 427.582 65.7277 427.138 65.363 426.693 64.9984 426.135 64.7991 425.56 64.7992H423.68C421.944 64.7992 421.078 64.7992 420.539 64.26 420 63.7216 420 62.8536 420 61.1192V56.8792C420 55.1432 420 54.2768 420.539 53.7384 421.078 53.1992 421.946 53.1992 423.68 53.1992H424.8C426.4 53.1992 427.245 53.792 428 54.7992ZM428 66.7992V54.7992M430.943 60.8969H433.343M430.8 57.3695H433.2M422.943 60.8969H425.343M422.8 57.3695H425.2"),
		Offset(419f, 52f)
	)

	/** Stroked (2) */
	val chevron = WidgetIconDefinition(Size(14f, 8f), listOf("M308 49 314 55 320 49"), Offset(307f, 48f))

	val star = WidgetIconDefinition(
		Size(14f, 14f),
		listOf("M2.69 13.86c.14.12.31.16.49.13.19-.03.39-.13.59-.29L7 11.22l3.22 2.47c.21.16.41.26.59.29.19.03.36-.01.5-.13.15-.11.24-.27.27-.46s.01-.41-.08-.67l-1.28-3.96 3.26-2.44c.21-.16.36-.33.44-.5s.09-.35.03-.54c-.06-.18-.17-.32-.34-.41-.16-.09-.37-.13-.64-.13L9 4.78 7.79.8C7.71.54 7.6.34 7.47.21 7.34.07 7.18 0 7 0s-.34.07-.47.21c-.13.13-.24.33-.32.59L4.99 4.78l-4-.03c-.26 0-.47.04-.64.13-.16.09-.27.23-.33.41-.06.19-.05.37.03.54s.23.34.44.5l3.26 2.44-1.28 3.96c-.08.26-.11.48-.08.67s.12.35.27.46z")
	)

	/** Widget 5.0.0's `V5_WAVE_BARS`: the wave's bar heights, in % of the track */
	val waveBars = doubleArrayOf(
		24.0, 38.0, 62.0, 46.0, 78.0, 92.0, 56.0, 36.0, 68.0, 96.0, 74.0, 44.0, 30.0, 58.0, 86.0, 72.0, 42.0, 28.0,
		52.0, 82.0, 94.0, 66.0, 38.0, 58.0, 80.0, 62.0, 40.0, 74.0, 88.0, 54.0, 34.0, 56.0, 70.0, 44.0, 28.0, 48.0,
		76.0, 64.0, 38.0, 60.0, 84.0, 52.0, 32.0, 54.0, 72.0, 46.0, 30.0, 42.0, 64.0, 82.0, 48.0, 30.0
	)
}

internal fun V5Rgba.toColor() = Color(r.toFloat(), g.toFloat(), b.toFloat(), a.toFloat())

/** The brush of a CSS background in a box of [size], its gradient line laid out like the browser's */
internal fun V5Paint.brush(size: Size): Brush = when (this) {
	is V5Paint.Solid -> androidx.compose.ui.graphics.SolidColor(color.toColor())
	// One stop left (the others not colors read here, `color-mix()`): its color, as Compose needs two
	is V5Paint.Linear -> if (stops.size < 2) {
		androidx.compose.ui.graphics.SolidColor((stops.lastOrNull()?.color ?: V5Rgba.CLEAR).toColor())
	} else {
		val (start, end) = v5GradientLine(angle, size)
		Brush.linearGradient(*stops.map { it.location.toFloat() to it.color.toColor() }.toTypedArray(), start = start, end = end)
	}
	is V5Paint.Radial -> if (stops.size < 2) {
		androidx.compose.ui.graphics.SolidColor((stops.lastOrNull()?.color ?: V5Rgba.CLEAR).toColor())
	} else {
		val colors = stops.map { it.color.toColor().toArgb() }.toIntArray()
		val positions = stops.map { it.location.toFloat() }.toFloatArray()
		val shape = shape
		object : ShaderBrush() {
			// An ellipse: a circle of the vertical radius, stretched to the horizontal one
			override fun createShader(size: Size): Shader {
				val (rx, ry) = shape.radii(size.width.toDouble(), size.height.toDouble())
				val cx = (shape.centerX * size.width).toFloat()
				val cy = (shape.centerY * size.height).toFloat()
				val radius = max(0.01f, ry.toFloat())
				return android.graphics.RadialGradient(cx, cy, radius, colors, positions, android.graphics.Shader.TileMode.CLAMP).apply {
					setLocalMatrix(android.graphics.Matrix().apply { setScale(max(0.01f, rx.toFloat()) / radius, 1f, cx, cy) })
				}
			}
		}
	}
}

/** The CSS gradient line: through the center at the angle, as long as the box seen along it */
internal fun v5GradientLine(angle: Double, size: Size): Pair<Offset, Offset> {
	val radians = Math.toRadians(angle)
	val dx = sin(radians).toFloat()
	val dy = -cos(radians).toFloat()
	val length = abs(size.width * dx) + abs(size.height * dy)
	val center = Offset(size.width / 2, size.height / 2)
	return Offset(center.x - dx * length / 2, center.y - dy * length / 2) to
		Offset(center.x + dx * length / 2, center.y + dy * length / 2)
}

/** A rounded box: round ends (radius null), or the radius less how far it is inside the button. */
private fun DrawScope.roundBox(rect: Rect, radius: Dp?, inside: Float): Path {
	val r = min(radius?.toPx()?.minus(inside) ?: (rect.height / 2), min(rect.height, rect.width) / 2)
	return Path().apply { addRoundRect(RoundRect(rect, CornerRadius(max(0f, r)))) }
}

/** A paint blurred as a CSS shadow of [blur]: a Gaussian of σ blur/2 */
private fun v5BlurPaint(color: V5Rgba, blur: Float) = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
	this.color = color.toColor().toArgb()
	if (blur > 0f) {
		maskFilter = android.graphics.BlurMaskFilter(max(0.5f, (blur / 2 - 0.5f) / 0.57735f), android.graphics.BlurMaskFilter.Blur.NORMAL)
	}
}

/**
 * The button drawn as its design: outer shadows (outside it only), background layers, inner shadows, border, ring.
 * Android 9 and later blur the shadows.
 */
internal fun DrawScope.drawV5Button(look: V5ButtonLook, radius: Dp?, openButton: V5Paint?, idle: Boolean) {
	val canvas = drawContext.canvas.nativeCanvas
	val box = Rect(Offset.Zero, size)
	val outline = roundBox(box, radius, 0f)
	for (shadow in (if (idle) look.idleShadows ?: look.shadows else look.shadows)) {
		val spread = shadow.spread.dp.toPx()
		val shape = roundBox(box.inflate(spread).translate(0f, shadow.y.dp.toPx()), radius?.let { it + shadow.spread.dp }, 0f)
		clipPath(outline, ClipOp.Difference) {
			canvas.drawPath(shape.asAndroidPath(), v5BlurPaint(shadow.color, shadow.blur.dp.toPx()))
		}
	}

	// The background inside the border (`background-clip: padding-box`)
	val borderWidth = (look.border?.width ?: 0.0).dp.toPx()
	val padding = box.deflate(borderWidth)
	val inner = roundBox(padding, radius, borderWidth)
	val layers = openButton?.let { listOf(V5Layer(it)) + look.layers.filter { layer -> layer.frame != null } } ?: look.layers
	clipPath(inner) {
		for (layer in layers) {
			val frame = layer.frame
			val rect = if (frame == null) padding else Rect(
				Offset((frame.x * box.width).toFloat(), (frame.y * box.height).toFloat() + frame.yPoints.dp.toPx()),
				Size((frame.width * box.width).toFloat(), (frame.height * box.height).toFloat())
			)
			// `border-radius: inherit` on a circle is an ellipse
			val clip = when {
				frame == null -> null
				layer.ellipse || radius == null -> Path().apply { addOval(rect) }
				else -> roundBox(rect, radius, 0f)
			}
			val draw: DrawScope.() -> Unit = {
				translate(rect.left, rect.top) { drawRect(layer.paint.brush(rect.size), size = rect.size) }
			}
			if (clip != null) clipPath(clip) { draw() } else draw()
		}
		// Inner shadows (`inset`)
		for (shadow in look.insets) {
			val hole = Path().apply {
				fillType = PathFillType.EvenOdd
				addRect(box.inflate(64f))
				addPath(inner, Offset(0f, shadow.y.dp.toPx()))
			}
			canvas.drawPath(hole.asAndroidPath(), v5BlurPaint(shadow.color, shadow.blur.dp.toPx()))
		}
	}

	look.border?.let { border ->
		val width = border.width.dp.toPx()
		if (width > 0f) drawPath(roundBox(box.deflate(width / 2), radius, width / 2), border.color.toColor(), style = Stroke(width))
	}
	look.ring?.let { ring ->
		val width = ring.width.dp.toPx()
		val inset = ring.inset.dp.toPx() + width / 2
		drawPath(roundBox(box.deflate(inset), radius, inset), ring.paint.brush(size), style = Stroke(width))
	}
}

/**
 * The `clip-path` that reveals the open surface: a circle from the button (`iris`) or from the bottom's middle
 * (`radial`), a rectangle from the start (`sweep`) or from the bottom (`wipe-up`).
 */
internal fun DrawScope.v5RevealPath(kind: String, progress: Float, irisX: Float, reverse: Boolean): Path {
	val w = size.width
	val h = size.height
	// A circle's percentage is of the box's diagonal over √2
	val reference = kotlin.math.sqrt(w * w + h * h) / kotlin.math.sqrt(2f)
	return Path().apply {
		when (kind) {
			"iris" -> {
				val r = reference * 1.42f * progress
				val x = if (reverse) w - irisX else irisX
				addOval(Rect(Offset(x, h / 2), r))
			}
			"radial" -> addOval(Rect(Offset(w / 2, h), reference * 1.15f * progress))
			"sweep" -> addRect(if (reverse) Rect(w - w * progress, 0f, w, h) else Rect(0f, 0f, w * progress, h))
			"wipe-up" -> addRect(Rect(0f, h - h * progress, w, h))
			else -> addRect(Rect(0f, 0f, w, h))
		}
	}
}

/** The pill's outline: round ends, or the config's radius. */
internal fun DrawScope.pillPath(radius: Dp?, inset: Float = 0f): Path {
	val r = min(radius?.toPx()?.minus(inset) ?: (size.height / 2), min(size.height, size.width) / 2 - inset)
	return Path().apply {
		addRoundRect(
			RoundRect(inset, inset, size.width - inset, size.height - inset, CornerRadius(max(0f, r)))
		)
	}
}

/**
 * A CSS `box-shadow` (offset, blur, color) outside a pill: drawn with a shadow layer, the pill itself cut out so a
 * see-through surface does not show it. Android 9 and later draw it.
 */
internal fun Modifier.v5Shadow(radius: Dp?, color: Color, blur: Dp, offsetY: Dp, enabled: Boolean = true): Modifier =
	if (!enabled) this else drawBehind {
		val path = pillPath(radius)
		val blurPx = blur.toPx()
		val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
			this.color = android.graphics.Color.WHITE
			// A CSS blur of B is a Gaussian of σ B/2; Android's radius r is σ = 0.57735 r + 0.5
			setShadowLayer(max(0.5f, (blurPx / 2 - 0.5f) / 0.57735f), 0f, offsetY.toPx(), color.toArgb())
		}
		clipPath(path, ClipOp.Difference) {
			drawContext.canvas.nativeCanvas.drawPath(path.asAndroidPath(), paint)
		}
	}


/** The pill's shadows: the free CSS's when it sets some (spread, hard when their blur is 0), else the widget's own */
internal fun Modifier.v5PillShadows(radius: Dp?, custom: List<V5Shadow>?, enabled: Boolean): Modifier =
	if (custom == null) {
		v5Shadow(radius, Color(37, 45, 69).copy(alpha = 0.08f), blur = 20.dp, offsetY = 4.dp, enabled = enabled)
	} else drawBehind {
		val box = Rect(Offset.Zero, size)
		val outline = roundBox(box, radius, 0f)
		for (shadow in custom) {
			val spread = shadow.spread.dp.toPx()
			val shape = roundBox(box.inflate(spread).translate(0f, shadow.y.dp.toPx()), radius?.let { it + shadow.spread.dp }, 0f)
			clipPath(outline, ClipOp.Difference) {
				drawContext.canvas.nativeCanvas.drawPath(shape.asAndroidPath(), v5BlurPaint(shadow.color, shadow.blur.dp.toPx()))
			}
		}
	}

/** A surface wider than its pill (`background-size`), slid along it (`background-position`), in the pill */
internal fun DrawScope.drawSlidingPaint(paint: V5Paint, path: Path, widthFraction: Double?, position: Float, alpha: Float = 1f) {
	val fraction = widthFraction?.toFloat() ?: 1f
	if (fraction <= 1f) {
		drawPath(path, paint.brush(size), alpha = alpha)
		return
	}
	val wide = Size(size.width * fraction, size.height)
	val left = -(fraction - 1f) * size.width * position
	clipPath(path) {
		translate(left = left) { drawRect(paint.brush(wide), size = wide, alpha = alpha) }
	}
}

// ─── In page ─────────────────────────────────────────────────────────────────

/**
 * The in-page widget 5.0.0, as a phone shows it: a pill with the play button and the hook, that opens to the
 * player (speaker, wave, time) and its options (speed, transcript) above it.
 */
@Composable
internal fun V5InPageWidget(viewModel: WidgetViewModel) {
	val resolved by viewModel.resolvedWidget.collectAsState()
	val res = resolved ?: return
	val config = res.v5Config
	val tokens = remember(config) { V5Tokens.of(config) }
	// The widget's block at the start of the page, its width (`width: var(--w)`); reversed, the pill at its end
	// (`margin-left: auto`), not the block at the page's end
	Box(
		modifier = Modifier
			.fillMaxWidth()
			.scaledLayout(tokens.scale.toFloat(), alignEnd = false),
		contentAlignment = Alignment.TopStart
	) {
		if (config.isCompact) {
			V5CompactContent(viewModel, res, config, tokens)
		} else Box(
			modifier = Modifier
				.then(if (tokens.width == null) Modifier else Modifier.widthIn(max = tokens.width.dp))
				.fillMaxWidth(),
			contentAlignment = if (config.isReverse) Alignment.TopEnd else Alignment.TopStart
		) {
			V5InPageContent(viewModel, res, config, tokens)
		}
	}
}

@Composable
private fun V5InPageContent(viewModel: WidgetViewModel, resolved: ResolvedWidgetData, config: EkooV5Config, tokens: V5Tokens) {
	val state by viewModel.state.collectAsState()
	val styleCtx by viewModel.styleContext.collectAsState()
	val isMoreOpen by viewModel.isMoreOpen.collectAsState()
	val hasListened by viewModel.hasListened.collectAsState()
	val isTranscriptPresented by viewModel.isTranscriptPresented.collectAsState()
	val labels = LocalWidgetLabels.current

	val playing = state == EkooWidgetState.Playing
	val paused = state == EkooWidgetState.Paused
	val transcript = resolved.review.transcript?.takeIf { it.isNotEmpty() }
	val showsTranscript = transcript != null && styleCtx.behavior.showTranscript
	val actions = config.actionsLayout
	// Stacked in the pill, the options need no toolbar
	val hasToolbar = (config.showSpeed || showsTranscript) && actions != "stacked"
	// `isPlayerExpandedForAccessibility()`: open while it plays or is paused, its options or transcript shown. Options
	// only when there are some: without a chevron to close them, the pill would stay open
	val open = styleCtx.behavior.alwaysOpen || playing || paused || (isMoreOpen && hasToolbar) || isTranscriptPresented
	val hasHook = config.closedStateMainText.isNotEmpty() || config.closedStateSecondaryText.isNotEmpty()
	val reverse = config.isReverse
	val narrow = !open && !hasHook
	val radius = tokens.radius?.dp
	val shape = if (radius == null) RoundedCornerShape(50) else RoundedCornerShape(radius)
	// `avatarLayout: end`: the photo at the pill's end, as big as the button
	val endLayout = config.avatarLayout == "end" && v5AvatarUrl(config, resolved) != null
	val endAlways = endLayout && config.avatarVisibility == "always"

	val height = tokens.height.dp
	// The button alone, and the photo at its end when it always shows
	val narrowWidth = if (endAlways) {
		(tokens.pillPadding * 2 + tokens.buttonSize + tokens.avatarSize + 8 + tokens.borderWidth * 2).dp
	} else height
	val pillWidth by animateDpAsState(
		targetValue = if (narrow) narrowWidth else (tokens.width?.dp ?: height),
		animationSpec = tween(600, easing = CubicBezierEasing(0f, 0f, 0.58f, 1f)),
		label = "v5_pill_width"
	)
	// The open surface over the closed one (`.ekoo-pill::before`), revealed as `surfaceTransition` says
	val surfaceTransition = config.surfaceTransition
	val openProgress by animateFloatAsState(
		targetValue = if (open) 1f else 0f,
		animationSpec = if (surfaceTransition == "none") snap() else tween(
			if (surfaceTransition == "iris" || surfaceTransition == "radial") 550 else 500,
			easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
		),
		label = "v5_open_surface"
	)
	val toggle = { if (playing) viewModel.pause() else viewModel.play() }
	// The reviewer's photo (`getImageLink()`); on a phone it shows open (`open`, `hover`), or always
	val avatarUrl = remember(config, resolved) { v5AvatarUrl(config, resolved) }
	val avatarShown = avatarUrl != null && (config.avatarVisibility == "always" || open)
	// How far the media has widened past its width at rest (the photo coming in): the hook is held back by it
	val mediaWidth by animateDpAsState(v5MediaWidth(tokens, config, avatarUrl, avatarShown), V5_MEDIA_TWEEN, label = "v5_media_hook")
	val hookShift = mediaWidth - v5MediaWidth(tokens, config, avatarUrl, avatarUrl != null && config.avatarVisibility == "always")
	// `animationDuration: short`: the pulses and the bars stop after 5 seconds
	var animationsStopped by remember { mutableStateOf(false) }
	LaunchedEffect(config.shortAnimation) {
		if (config.shortAnimation) {
			kotlinx.coroutines.delay(5_000)
			animationsStopped = true
		}
	}

	// The pill cut by its scroll container (under a top bar): the options, in a window of their own, would float
	// over that bar, where the web's are cut with the page
	var pillWhole by remember { mutableStateOf(true) }
	// The free CSS's pill and open surface, at rest or open
	val pillEffect = tokens.effects.pill(open)
	val surfaceEffect = tokens.effects.surface(open)
	val pillSlide by animateFloatAsState((pillEffect.backgroundPosition ?: 0.0).toFloat(), tween(650, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)), label = "v5_pill_slide")
	val surfaceSlide by animateFloatAsState((surfaceEffect.backgroundPosition ?: 0.0).toFloat(), tween(650, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)), label = "v5_surface_slide")
	val pillLift by animateFloatAsState((pillEffect.translateY ?: 0.0).toFloat(), tween(400), label = "v5_pill_lift")

	Box(
		modifier = Modifier
			.v5OwnTouches(viewModel)
			.onGloballyPositioned { pillWhole = it.visibleFraction() >= 0.99f }
			.then(if (tokens.width == null && !narrow) Modifier.fillMaxWidth() else Modifier.width(pillWidth))
			.widthIn(max = if (tokens.width == null) Dp.Unspecified else tokens.width.dp)
			.height(height)
			.graphicsLayer { translationY = pillLift.dp.toPx() }
			.v5PillShadows(radius, pillEffect.shadows, config.playerShadow)
			.drawBehind {
				val path = pillPath(radius)
				drawSlidingPaint(tokens.surface, path, pillEffect.backgroundSize, pillSlide)
				if (openProgress > 0f) {
					when (surfaceTransition) {
						"fade", "none" -> drawSlidingPaint(tokens.openSurface, path, surfaceEffect.backgroundSize, surfaceSlide, alpha = openProgress)
						else -> clipPath(
							v5RevealPath(
								surfaceTransition,
								openProgress,
								(tokens.borderWidth + tokens.pillPadding + tokens.buttonSize / 2).dp.toPx(),
								reverse
							)
						) { drawSlidingPaint(tokens.openSurface, path, surfaceEffect.backgroundSize, surfaceSlide) }
					}
				}
				val bw = (pillEffect.borderWidth ?: tokens.borderWidth).dp.toPx()
				if (bw > 0f) drawPath(pillPath(radius, bw / 2), (pillEffect.border ?: tokens.border).toColor(), style = Stroke(bw))
			}
			// Like the web's container click: anywhere but its controls plays or pauses
			.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = toggle)
	) {
		Row(
			modifier = Modifier
				.fillMaxSize()
				.padding(tokens.borderWidth.dp)
				.padding(start = if (reverse) 0.dp else tokens.pillPadding.dp, end = if (reverse) tokens.pillPadding.dp else 0.dp),
			verticalAlignment = Alignment.CenterVertically
		) {
			val button: @Composable () -> Unit = {
				V5Media(tokens, config, avatarUrl, avatarShown, open, reverse) {
					V5PlayButton(
						tokens = tokens,
						icon = if (playing) "pause" else if (open) "play" else config.buttonIcon,
						open = open,
						pulse = if (open || animationsStopped) null else tokens.pulse,
						description = if (playing) labels.pause else labels.play,
						overlayAvatar = avatarUrl.takeIf { config.avatarLayout == "overlay" },
						overlayShown = avatarShown,
						playing = playing,
						onClick = toggle
					)
				}
			}
			if (!reverse) button()
			Box(modifier = Modifier.weight(1f).fillMaxHeight(), contentAlignment = if (reverse) Alignment.CenterEnd else Alignment.CenterStart) {
				androidx.compose.animation.AnimatedVisibility(
					visible = !open && hasHook,
					// Where it was at rest while the photo comes in beside the button: pushed by it as it faded, it
					// jumped aside
					modifier = Modifier.offset { IntOffset(((if (reverse) 1 else -1) * hookShift.toPx()).roundToInt(), 0) },
					enter = fadeIn(tween(260, 80, CubicBezierEasing(0.22f, 1f, 0.36f, 1f))) +
						slideInVertically(tween(260, 80, CubicBezierEasing(0.22f, 1f, 0.36f, 1f))) { -it / 6 },
					// Gone before the player shows (110 ms in): both texts no longer blend in a frame
					exit = fadeOut(tween(100, easing = CubicBezierEasing(0.4f, 0f, 1f, 1f))) +
						slideOutVertically(tween(100, easing = CubicBezierEasing(0.4f, 0f, 1f, 1f))) { -it / 6 }
				) {
					V5Hook(
						viewModel, config, tokens, reverse,
						gap = if (config.avatarLayout != "overlay" && !endLayout && avatarUrl != null && config.avatarVisibility == "always") 10 else 16,
						// Up to the end photo (`--hook-end: 8px`)
						end = if (endAlways) 8 else null
					)
				}
				androidx.compose.animation.AnimatedVisibility(
					visible = open,
					enter = fadeIn(tween(250, 110, CubicBezierEasing(0.22f, 1f, 0.36f, 1f))) +
						slideInVertically(tween(250, 110, CubicBezierEasing(0.22f, 1f, 0.36f, 1f))) { it / 6 },
					exit = fadeOut(tween(120, easing = CubicBezierEasing(0.4f, 0f, 1f, 1f))) +
						slideOutVertically(tween(120, easing = CubicBezierEasing(0.4f, 0f, 1f, 1f))) { it / 6 }
				) {
					V5Player(
						viewModel, resolved, config, tokens, reverse,
						showMore = hasListened && hasToolbar,
						isMoreOpen = isMoreOpen,
						endAvatar = endLayout && avatarShown,
						chevronAfter = actions == "after" && endLayout && !reverse,
						stacked = actions == "stacked" && (config.showSpeed || showsTranscript),
						showsTranscript = showsTranscript,
						transcriptOpen = isTranscriptPresented
					)
				}
			}
			if (endLayout && avatarUrl != null) {
				V5EndAvatar(tokens, avatarUrl, avatarShown, reverse)
			}
			// The chevron at the very end, after the photo: the actions to the right, as phones place them. The photo
			// slides aside for it as the widget opens
			if (endLayout && !reverse && actions == "after") {
				val ease = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
				AnimatedVisibility(
					visible = open && hasListened && hasToolbar,
					enter = fadeIn(tween(250, 110)) + expandHorizontally(tween(260, easing = ease), expandFrom = Alignment.Start),
					exit = fadeOut(tween(100)) + shrinkHorizontally(tween(200, easing = ease), shrinkTowards = Alignment.Start)
				) {
					Box(Modifier.padding(end = 4.dp)) { V5MoreChevron(viewModel, tokens, isMoreOpen) }
				}
			}
			if (reverse) button()
		}

		// An end photo always shown takes the bars' place
		AnimatedVisibility(
			visible = !open && hasHook && config.showBars && !endAlways,
			modifier = Modifier
				.align(if (reverse) Alignment.CenterStart else Alignment.CenterEnd)
				.padding(start = if (reverse) (22 + tokens.borderWidth).dp else 0.dp, end = if (reverse) 0.dp else (22 + tokens.borderWidth).dp),
			enter = fadeIn(tween(260, 80)) + scaleIn(tween(260, 80), initialScale = 0.88f),
			exit = fadeOut(tween(120)) + scaleOut(tween(120), targetScale = 0.88f)
		) {
			V5HookBars(tokens.accent.toColor(), stopped = animationsStopped)
		}

		// Fades in from 6 lower, and out again (`opacity 0.2s, transform: translateY(6px)`): the popup stays while it goes
		val toolbarState = remember { MutableTransitionState(false) }
		toolbarState.targetState = open && hasListened && isMoreOpen && hasToolbar && pillWhole
		if (toolbarState.targetState || toolbarState.currentState || !toolbarState.isIdle) {
			// In its own window, so scaled apart from the pill (`vars.scale`)
			val scale = tokens.scale.toFloat()
			val lift = with(LocalDensity.current) { (6.dp * scale).roundToPx() }
			val ease = tween<Float>(200, easing = CubicBezierEasing(0f, 0f, 0.58f, 1f))
			val move = tween<IntOffset>(200, easing = CubicBezierEasing(0f, 0f, 0.58f, 1f))
			V5ToolbarPopup(reverse, scale, onOutsideTouch = { viewModel.outsideTouch { viewModel.closeMore() } }) {
				AnimatedVisibility(
					visibleState = toolbarState,
					enter = fadeIn(ease) + slideInVertically(move) { lift },
					exit = fadeOut(ease) + slideOutVertically(move) { lift }
				) {
					Box(Modifier.v5OwnTouches(viewModel).scaledLayout(scale, alignEnd = !reverse)) {
						V5Toolbar(viewModel, config, tokens, showsTranscript, isTranscriptPresented)
					}
				}
			}
		}

		// The transcript floats under the pill, over the page (the web's `position: absolute` popup): the content
		// under the widget does not move
		val transcriptState = remember { MutableTransitionState(false) }
		transcriptState.targetState = isTranscriptPresented && showsTranscript && pillWhole
		if (transcript != null && (transcriptState.targetState || transcriptState.currentState || !transcriptState.isIdle)) {
			val lift = with(LocalDensity.current) { 6.dp.roundToPx() }
			val ease = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
			V5TranscriptPopup(reverse, onOutsideTouch = { viewModel.outsideTouch { viewModel.closeTranscript() } }) {
				AnimatedVisibility(
					visibleState = transcriptState,
					enter = fadeIn(tween(200, easing = ease)) +
						scaleIn(tween(260, easing = ease), initialScale = 0.97f, transformOrigin = TransformOrigin(0.5f, 0f)) +
						slideInVertically(tween(260, easing = ease)) { -lift },
					exit = fadeOut(tween(110)) + scaleOut(tween(110), targetScale = 0.98f, transformOrigin = TransformOrigin(0.5f, 0f))
				) {
					Box(Modifier.v5OwnTouches(viewModel)) {
						V5TranscriptCard(transcript, config, onClose = { viewModel.closeTranscript() })
					}
				}
			}
		}
	}
}

/** Marks the widget's own touches (its pill, its options, its transcript), which do not close what floats over the page */
private fun Modifier.v5OwnTouches(viewModel: WidgetViewModel): Modifier = pointerInput(viewModel) {
	awaitEachGesture {
		awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
		viewModel.markOwnTouch()
	}
}

// ─── Hook ────────────────────────────────────────────────────────────────────

@Composable
private fun V5Hook(viewModel: WidgetViewModel, config: EkooV5Config, tokens: V5Tokens, reverse: Boolean, gap: Int = 16, end: Int? = null) {
	val totalDurationMs by viewModel.totalDurationMs.collectAsState()
	// Clear of the bars, or up to the end photo
	val hookEnd = end ?: if (config.showBars) 61 else 24
	Column(
		modifier = Modifier
			.fillMaxWidth()
			.padding(
				start = if (reverse) hookEnd.dp else gap.dp,
				end = if (reverse) gap.dp else hookEnd.dp
			)
			.clearAndSetSemantics { },
		horizontalAlignment = if (reverse) Alignment.End else Alignment.Start
	) {
		if (config.closedStateMainText.isNotEmpty()) {
			Box(Modifier.height((tokens.hook.size * 1.5).dp), contentAlignment = if (reverse) Alignment.CenterEnd else Alignment.CenterStart) {
				V5Text(config.closedStateMainText, tokens.hook, tokens.fontFamily, effect = tokens.effects.hookMain)
			}
		}
		if (config.closedStateSecondaryText.isNotEmpty() || config.showDuration) {
			Row(modifier = Modifier.height((tokens.sub.size * 1.5).dp), verticalAlignment = Alignment.CenterVertically) {
				if (config.closedStateSecondaryText.isNotEmpty()) {
					V5Text(config.closedStateSecondaryText, tokens.sub, tokens.fontFamily, Modifier.weight(1f, fill = false), effect = tokens.effects.hookSub)
				}
				if (config.showDuration && totalDurationMs > 0) {
					if (config.closedStateSecondaryText.isNotEmpty()) {
						V5Text("·", tokens.sub.copy(color = tokens.sub.color.opacity(0.55), weight = 400), tokens.fontFamily, Modifier.padding(horizontal = 6.dp))
					}
					V5Text(v5Clock(totalDurationMs), V5TextStyle(tokens.ink.opacity(0.78), tokens.sub.size, 600), tokens.fontFamily, tabular = true, effect = tokens.effects.hookTime)
				}
			}
		}
	}
}

@Composable
internal fun V5Text(
	text: String,
	style: V5TextStyle,
	fontFamily: String,
	modifier: Modifier = Modifier,
	tabular: Boolean = false,
	/** Its free-CSS look over its style */
	effect: V5TextEffect? = null
) {
	val size = effect?.size ?: style.size
	val base = widgetTextStyle(effect?.fontFamily ?: fontFamily, size, effect?.weight ?: style.weight)
	BasicText(
		text = effect?.text(text) ?: text,
		modifier = modifier,
		style = base.copy(
			color = style.color.toColor(),
			fontFeatureSettings = if (tabular) "tnum" else null,
			letterSpacing = effect?.tracking(size)?.takeIf { it != 0.0 }?.sp ?: base.letterSpacing
		),
		maxLines = 1,
		softWrap = false,
		overflow = TextOverflow.Ellipsis
	)
}

/** `00:22` */
internal fun v5Clock(ms: Long): String {
	val seconds = max(0L, ms / 1000)
	return "%02d:%02d".format(seconds / 60, seconds % 60)
}

/** `1x`, `1,25x` in French */
internal fun v5SpeedLabel(rate: Float, locale: String): String {
	var text = if (rate == floor(rate)) rate.toInt().toString() else rate.toString()
	if (locale.lowercase().startsWith("fr")) text = text.replace('.', ',')
	return "${text}x"
}

/** The five bars beside the hook, each breathing between two heights (`ekoo-bar`, 2.2 s). */
/** (rest, peak, delay) of each bar of the hook's equalizer */
private val V5_HOOK_BARS = listOf(
	Triple(0.4f, 0.75f, 0f), Triple(0.7f, 0.45f, 0.2f), Triple(1f, 0.55f, 0.45f), Triple(0.7f, 0.95f, 0.15f), Triple(0.4f, 0.75f, 0.35f)
)

@Composable
internal fun V5HookBars(
	color: Color,
	stopped: Boolean = false,
	/** The hook's 5 bars 3 by 20, 3 apart; the compact widget's 3, 2 by 11, 2 apart */
	count: Int = 5,
	barWidth: Float = 3f,
	barHeight: Float = 20f,
	spacing: Float = 3f,
	/** One beat in seconds; 1.1 while a compact widget plays */
	period: Float = 2.2f,
	/** The opacity at rest (0.72, 1 in a compact pill) */
	restOpacity: Float = 0.72f
) {
	// Stopped: no clock, so nothing is drawn again at every frame
	val clock: State<Float>? = if (stopped) null else rememberInfiniteTransition(label = "v5_bars").animateFloat(
		initialValue = 0f,
		targetValue = 2.2f,
		animationSpec = infiniteRepeatable(tween((period * 1000).toInt(), easing = LinearEasing)),
		label = "v5_bars_time"
	)
	Canvas(modifier = Modifier.size(width = (count * barWidth + (count - 1) * spacing).dp, height = barHeight.dp)) {
		val w = barWidth.dp.toPx()
		val gap = spacing.dp.toPx()
		val time = clock?.value ?: 0f
		for (index in 0 until minOf(count, V5_HOOK_BARS.size)) {
			val (rest, peak, delay) = V5_HOOK_BARS[index]
			var phase = ((time - delay) % 2.2f) / 2.2f
			if (phase < 0) phase += 1f
			val half = if (phase < 0.5f) phase * 2 else (1 - phase) * 2
			// At rest when stopped: the rest height at 0.72
			val eased = if (stopped) 0f else half * half * (3 - 2 * half)
			val scale = rest + (peak - rest) * eased
			val h = size.height * scale
			drawRoundRect(
				color = color.copy(alpha = color.alpha * (if (stopped) restOpacity else 0.7f + 0.3f * eased)),
				topLeft = Offset(index * (w + gap), (size.height - h) / 2),
				size = Size(w, h),
				cornerRadius = CornerRadius(w / 2)
			)
		}
	}
}

// ─── Play button ─────────────────────────────────────────────────────────────

@Composable
internal fun V5PlayButton(
	tokens: V5Tokens,
	icon: String,
	open: Boolean,
	pulse: V5PulseSpec?,
	description: String,
	/** `avatarLayout: overlay`: the photo in the button, shown or not */
	overlayAvatar: String? = null,
	overlayShown: Boolean = false,
	/** Playing: as it stops, the button bounces */
	playing: Boolean = false,
	onClick: () -> Unit
) {
	val interaction = remember { MutableInteractionSource() }
	val pressed by interaction.collectIsPressedAsState()
	val pressScale by animateFloatAsState(if (pressed) 0.95f else 1f, tween(200), label = "v5_press")
	// `ekoo-end-bounce` as a listen stops (`.is-pausing`, `.is-ended`): 1.045 at 40 %, 0.99 at 75 %, over 0.38 s
	val bounce = remember { Animatable(1f) }
	var wasPlaying by remember { mutableStateOf(playing) }
	LaunchedEffect(playing) {
		if (wasPlaying && !playing) {
			bounce.animateTo(1f, keyframes {
				durationMillis = 380
				1f at 0
				1.045f at 152
				0.99f at 285
			})
		}
		wasPlaying = playing
	}
	val size = tokens.buttonSize.dp
	val radius = tokens.buttonRadius?.dp
	val look = if (open) tokens.openLook else tokens.look
	// The free CSS's lift and scale
	val effect = tokens.effects.button(open)
	val ease = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
	val lift by animateFloatAsState((effect.translateY ?: 0.0).toFloat(), tween(300, easing = ease), label = "v5_button_lift")
	val grow by animateFloatAsState((effect.scale ?: 1.0).toFloat(), tween(300, easing = ease), label = "v5_button_scale")
	val idleIcon = icon == "headset" || icon == "waves"
	val onPhoto = overlayAvatar != null && overlayShown
	val iconColor = if (onPhoto) Color.White else (if (open) tokens.openIcon ?: tokens.icon else tokens.icon).toColor()
	Box(
		modifier = Modifier
			.size(size)
			.graphicsLayer {
				translationY = lift.dp.toPx()
				scaleX = grow * bounce.value
				scaleY = grow * bounce.value
			}
			.scale(pressScale)
			.clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
			.semantics { contentDescription = description },
		contentAlignment = Alignment.Center
	) {
		// The pulses at rest: outside behind the button, inside over its background
		if (pulse != null && pulse.position != "inside") V5PulseView(pulse, tokens.buttonSize, tokens.buttonRadius)
		Box(
			modifier = Modifier
				.fillMaxSize()
				.drawBehind { drawV5Button(look, radius, if (open) tokens.openButton else null, idleIcon) }
		)
		if (overlayAvatar != null) {
			val overlayAlpha by animateFloatAsState(if (overlayShown) 1f else 0f, tween(240, easing = CubicBezierEasing(0f, 0f, 0.58f, 1f)), label = "v5_overlay")
			V5OverlayAvatar(overlayAvatar, tokens.buttonRadius, Modifier.fillMaxSize().graphicsLayer { alpha = overlayAlpha })
		}
		if (pulse != null && pulse.position == "inside") V5PulseInView(pulse, tokens.buttonSize, tokens.buttonRadius)
		val definition = when (icon) {
			"pause" -> V5Icons.pause
			"play" -> V5Icons.play
			"waves" -> V5Icons.waves
			else -> V5Icons.headset
		}
		val glows = idleIcon && look.glassIcon && !onPhoto
		val playPause = icon == "play" || icon == "pause"
		val iconSize = (tokens.iconSize * (if (playPause) look.playPauseFactor else 1.0) * (if (onPhoto) 0.72 else 1.0)).dp
		val shift = if (icon == "play" && look.glassIcon) tokens.strokeWidth.dp else 0.dp
		// A compact widget playing (`.ekoo-btn-bars`): three bars in place of the icon
		if (icon == "bars") {
			V5HookBars(iconColor, count = 3, barWidth = 2f, barHeight = 11f, spacing = 2f, period = 1.1f, restOpacity = 1f)
		} else Box(modifier = Modifier.size(iconSize).offset(x = shift)) {
			if (glows) {
				// `drop-shadow(0 0 4px color-mix(currentColor 40%))`: Android 12 and later blur it
				WidgetIconView(
					definition,
					iconColor.copy(alpha = iconColor.alpha * 0.4f),
					Modifier.fillMaxSize().blur(2.dp, BlurredEdgeTreatment.Unbounded)
				)
			}
			if (onPhoto) {
				// `drop-shadow(0 1px 2px rgba(0, 0, 0, 0.45))`
				WidgetIconView(
					definition,
					Color.Black.copy(alpha = 0.45f),
					Modifier.fillMaxSize().offset(y = 1.dp).blur(1.dp, BlurredEdgeTreatment.Unbounded)
				)
			}
			WidgetIconView(definition, iconColor, Modifier.fillMaxSize())
		}
	}
}

// ─── Transcript ──────────────────────────────────────────────────────────────

/**
 * The transcript under the widget, drawn as the web's dialog (`.ekoo-transcript-popup-global`): 360 wide at most,
 * 240 high at most and scrolled, a close button at its top end, 8 under the widget. It takes its place in the
 * screen, like the v4 card.
 */
@Composable
internal fun V5TranscriptCard(transcript: String, config: EkooV5Config, onClose: () -> Unit) {
	val labels = LocalWidgetLabels.current
	val shape = RoundedCornerShape(24.dp)
	// `width: min(360px, calc(100vw - 32px))`, with its room for the shadow around it
	val width = min(360, LocalConfiguration.current.screenWidthDp - 32).dp
	Box(modifier = Modifier.padding(V5_TRANSCRIPT_SHADOW_ROOM)) {
		Box(
			modifier = Modifier
				.width(width)
				.v5CardShadow()
				.background(Color(0xFFFAFAFA), shape)
				.border(1.dp, Color(217, 217, 217).copy(alpha = 0.9f), shape)
				.clip(shape)
				.semantics { contentDescription = labels.transcript }
		) {
			Box(modifier = Modifier.heightIn(max = 240.dp).verticalScroll(rememberScrollState())) {
				BasicText(
					text = transcript,
					style = widgetTextStyle(config.variable("font") ?: config.fontFamily, 13.0, 400).copy(lineHeight = (13 * 1.55).sp, color = Color(0xFF202020)),
					modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 28.dp, bottom = 20.dp)
				)
			}
			Box(
				modifier = Modifier
					.align(Alignment.TopEnd)
					.padding(top = 0.dp, end = 0.dp)
					.size(44.dp)
					.clickable(onClick = onClose, role = Role.Button)
					.semantics { contentDescription = labels.closeTranscript },
				contentAlignment = Alignment.Center
			) {
				BasicText("×", style = TextStyle(fontSize = 24.sp, color = Color(0xFF727272)))
			}
		}
	}
}

/** `box-shadow: -4px 6px 40px rgba(0, 0, 0, 0.16)` around the card */
private fun Modifier.v5CardShadow(): Modifier = drawBehind {
	val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
		color = android.graphics.Color.TRANSPARENT
		setShadowLayer((20f.dp.toPx() - 0.5f) / 0.57735f, -4.dp.toPx(), 6.dp.toPx(), Color.Black.copy(alpha = 0.16f).toArgb())
	}
	val r = 24.dp.toPx()
	drawContext.canvas.nativeCanvas.drawRoundRect(0f, 0f, size.width, size.height, r, r, paint)
}

// ─── Avatar ──────────────────────────────────────────────────────────────────

/** The reviewer's photo, if shown (`getImageLink()`): the config's image, else the reviewer's */
internal fun v5AvatarUrl(config: EkooV5Config, resolved: ResolvedWidgetData): String? {
	if (!config.showImage) return null
	if (config.backgroundImage.isNotEmpty()) return config.backgroundImage
	val url = resolved.review.user?.imageUrl?.takeIf { it.isNotEmpty() } ?: return null
	if (url.startsWith("http") || url.startsWith("data:")) return url
	return runCatching { "${EkooSdk.requireConfiguration().baseUrl.trimEnd('/')}/${url.trimStart('/')}" }.getOrDefault(url)
}

/** `.ekoo-media`'s width: the button, and the photo beside it when it shows */
internal fun v5MediaWidth(tokens: V5Tokens, config: EkooV5Config, avatarUrl: String?, shown: Boolean): Dp {
	val beside = config.avatarLayout != "overlay" && config.avatarLayout != "end" && avatarUrl != null
	val b = tokens.buttonSize
	return (if (beside && shown) b + tokens.avatarSize + (if (config.avatarLayout == "inline") 8.0 else -10.0) else b).dp
}

internal val V5_MEDIA_TWEEN = tween<Dp>(200, easing = CubicBezierEasing(0f, 0f, 0.58f, 1f))

/**
 * The button and the photo beside it (`.ekoo-media`): it widens as the photo comes in. Overlap: under the button,
 * 10 into it, the button outlined in the surface's color; inline: 8 after it.
 */
@Composable
internal fun V5Media(
	tokens: V5Tokens,
	config: EkooV5Config,
	avatarUrl: String?,
	shown: Boolean,
	open: Boolean,
	reverse: Boolean,
	button: @Composable () -> Unit
) {
	val b = tokens.buttonSize
	val inline = config.avatarLayout == "inline"
	val beside = config.avatarLayout != "overlay" && config.avatarLayout != "end" && avatarUrl != null
	val ease = CubicBezierEasing(0f, 0f, 0.58f, 1f)
	val width by animateDpAsState(v5MediaWidth(tokens, config, avatarUrl, shown), V5_MEDIA_TWEEN, label = "v5_media")
	val progress by animateFloatAsState(if (shown) 1f else 0f, tween(200, easing = ease), label = "v5_avatar")
	val alignment = if (reverse) Alignment.CenterEnd else Alignment.CenterStart
	val sign = if (reverse) -1f else 1f
	Box(modifier = Modifier.width(width).fillMaxHeight(), contentAlignment = alignment) {
		if (beside && avatarUrl != null) {
			val start = if (inline) b + 8 else b - 10
			AsyncImage(
				model = avatarUrl,
				contentDescription = null,
				contentScale = ContentScale.Crop,
				modifier = Modifier
					.requiredSize(tokens.avatarSize.dp)
					.offset(x = (sign * (start - 28 * (1 - progress))).dp)
					.graphicsLayer {
						alpha = progress
						scaleX = 0.85f + 0.15f * progress
						scaleY = 0.85f + 0.15f * progress
					}
					.clip(if (tokens.buttonRadius == null) CircleShape else RoundedCornerShape(tokens.buttonRadius.dp))
			)
		}
		if (beside && config.avatarLayout == "overlap" && tokens.cutoutWidth > 0 && progress > 0f) {
			val ring = (b + tokens.cutoutWidth * 2).dp
			Box(
				modifier = Modifier
					.requiredSize(ring)
					.offset(x = (-sign * tokens.cutoutWidth).dp)
					.graphicsLayer { alpha = progress }
					.background(
						(if (open) tokens.openCutout else tokens.cutout).toColor(),
						if (tokens.buttonRadius == null) CircleShape else RoundedCornerShape((tokens.buttonRadius + tokens.cutoutWidth).dp)
					)
			)
		}
		button()
	}
}

/**
 * `avatarLayout: overlay`: the photo fills the button (`object-position: center 20%`), darkened at its edge, a dark
 * disc under the icon.
 */
@Composable
private fun V5OverlayAvatar(url: String, radius: Double?, modifier: Modifier) {
	val shape = if (radius == null) CircleShape else RoundedCornerShape(radius.dp)
	Box(modifier = modifier.clip(shape), contentAlignment = Alignment.Center) {
		AsyncImage(
			model = url,
			contentDescription = null,
			contentScale = ContentScale.Crop,
			alignment = BiasAlignment(0f, -0.6f),
			modifier = Modifier.fillMaxSize()
		)
		// `.ekoo-btn-veil`
		Box(
			modifier = Modifier.fillMaxSize().drawBehind {
				drawRect(
					V5Paint.Radial(
						V5Radial(circle = true),
						listOf(V5GradientStop(V5Rgba.CLEAR, 0.48), V5GradientStop(V5Rgba(0.0, 0.0, 0.0, 0.2), 1.0))
					).brush(size)
				)
			}
		)
		// `.ekoo-btn-disc`: inset 24 %
		Box(
			modifier = Modifier
				.fillMaxSize(0.52f)
				.background(Color(15, 23, 42).copy(alpha = 0.32f), if (radius == null) CircleShape else RoundedCornerShape((radius * 0.52).dp))
		)
	}
}

/**
 * `actionsLayout: stacked`: the speed over the transcript, small, in the pill. Each answers a touch over its half of
 * the pill's height and [V5_STACKED_ZONE] wide, the line between them in the gap: two 48 dp targets would not fit
 * one over the other, and a touch near them never plays or pauses
 */
@Composable
private fun V5StackedActions(
	viewModel: WidgetViewModel,
	config: EkooV5Config,
	tokens: V5Tokens,
	showsTranscript: Boolean,
	transcriptOpen: Boolean,
	height: Dp
) {
	val speedIndex by viewModel.speedIndex.collectAsState()
	val labels = LocalWidgetLabels.current
	val ink = tokens.openMuted
	val both = config.showSpeed && showsTranscript
	// As wide as the widest chip with a larger font (`1,75x`), never less than the zone: the rate is never cut
	Column(Modifier.height(height).widthIn(min = V5_STACKED_ZONE).width(IntrinsicSize.Max)) {
		if (config.showSpeed) {
			val label = v5SpeedLabel(EkooV5Config.SPEEDS[speedIndex], viewModel.locale)
			V5StackedZone(
				align = if (both) Alignment.BottomCenter else Alignment.Center,
				description = "${labels.speed} $label",
				onClick = { viewModel.cycleSpeed() }
			) { pressed ->
				Box(
					modifier = Modifier
						.height(22.dp)
						.widthIn(min = 34.dp)
						.drawBehind { drawRoundRect(ink.opacity(if (pressed) 0.24 else 0.12).toColor(), cornerRadius = CornerRadius(size.height / 2)) }
						.padding(horizontal = 7.dp),
					contentAlignment = Alignment.Center
				) {
					V5Text(label, V5TextStyle(tokens.openInk, 11.0, 600), tokens.fontFamily)
				}
			}
		}
		if (showsTranscript) {
			V5StackedZone(
				align = if (both) Alignment.TopCenter else Alignment.Center,
				description = labels.showTranscript,
				onClick = { if (transcriptOpen) viewModel.closeTranscript() else viewModel.openTranscript() }
			) { pressed ->
				Box(
					modifier = Modifier
						.size(width = 34.dp, height = 22.dp)
						.drawBehind { if (pressed) drawRoundRect(ink.opacity(0.12).toColor(), cornerRadius = CornerRadius(size.height / 2)) },
					contentAlignment = Alignment.Center
				) {
					WidgetIconView(V5Icons.book, (if (transcriptOpen) tokens.openAccent else ink).toColor(), Modifier.size(16.dp), strokeWidth = 1.5f)
				}
			}
		}
	}
}

/** The touch zone around one of the stacked actions: its chip 1 dp from the gap, a touch shows on it */
@Composable
private fun ColumnScope.V5StackedZone(
	align: Alignment,
	description: String,
	onClick: () -> Unit,
	chip: @Composable (pressed: Boolean) -> Unit
) {
	val interaction = remember { MutableInteractionSource() }
	val pressed by interaction.collectIsPressedAsState()
	val scale by animateFloatAsState(if (pressed) 0.9f else 1f, tween(if (pressed) 80 else 160), label = "v5_stacked_press")
	Box(
		modifier = Modifier
			.weight(1f)
			.fillMaxWidth()
			.clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
			.semantics { contentDescription = description }
			.padding(vertical = 1.dp),
		contentAlignment = align
	) {
		Box(Modifier.graphicsLayer { scaleX = scale; scaleY = scale }) { chip(pressed) }
	}
}

/** The stacked actions' touch width: their 34 dp chips and 5 dp on each side */
private val V5_STACKED_ZONE = 44.dp

/** The options chevron (`.ekoo-more`), turned over while they are open */
@Composable
private fun V5MoreChevron(viewModel: WidgetViewModel, tokens: V5Tokens, isMoreOpen: Boolean) {
	val labels = LocalWidgetLabels.current
	val rotation by animateFloatAsState(if (isMoreOpen) 180f else 0f, tween(200), label = "v5_more")
	Box(
		modifier = Modifier
			.size(36.dp)
			.clickable(
				interactionSource = remember { MutableInteractionSource() },
				indication = null,
				role = Role.Button,
				onClick = { viewModel.toggleMore() }
			)
			.semantics { contentDescription = labels.moreOptions },
		contentAlignment = Alignment.Center
	) {
		WidgetIconView(V5Icons.chevron, tokens.openMuted.toColor(), Modifier.size(16.dp).rotate(rotation), strokeWidth = 2f)
	}
}

/** `avatarLayout: end`: the photo, as big as the button, at the pill's end (`.ekoo-end .ekoo-avatar`) */
@Composable
private fun V5EndAvatar(tokens: V5Tokens, url: String, shown: Boolean, reverse: Boolean) {
	val progress by animateFloatAsState(if (shown) 1f else 0f, tween(200, easing = CubicBezierEasing(0f, 0f, 0.58f, 1f)), label = "v5_end_avatar")
	val pad = (tokens.pillPadding * progress).dp
	Box(
		modifier = Modifier
			.padding(start = if (reverse) pad else 0.dp, end = if (reverse) 0.dp else pad)
			.width((tokens.avatarSize * progress).dp)
			.fillMaxHeight(),
		contentAlignment = Alignment.Center
	) {
		AsyncImage(
			model = url,
			contentDescription = null,
			contentScale = ContentScale.Crop,
			modifier = Modifier
				.requiredSize(tokens.avatarSize.dp)
				.graphicsLayer {
					alpha = progress
					scaleX = 0.82f + 0.18f * progress
					scaleY = 0.82f + 0.18f * progress
				}
				.clip(if (tokens.buttonRadius == null) CircleShape else RoundedCornerShape(tokens.buttonRadius.dp))
		)
	}
}

// ─── Player ──────────────────────────────────────────────────────────────────

/**
 * The elapsed time once a listen started, the whole duration before. The position is read here: a tick of the player
 * recomposes the time only, not the widget around it.
 */
@Composable
internal fun V5ElapsedTime(viewModel: WidgetViewModel, playing: Boolean, content: @Composable (String) -> Unit) {
	val positionMs by viewModel.positionMs.collectAsState()
	val totalDurationMs by viewModel.totalDurationMs.collectAsState()
	content(v5Clock(if (positionMs > 0 || playing) positionMs else totalDurationMs))
}

@Composable
private fun V5Player(
	viewModel: WidgetViewModel,
	resolved: ResolvedWidgetData,
	config: EkooV5Config,
	tokens: V5Tokens,
	reverse: Boolean,
	showMore: Boolean,
	isMoreOpen: Boolean,
	/** The photo at the pill's end: 8 before the column, the chevron 6 before the photo */
	endAvatar: Boolean = false,
	/** The chevron drawn by the pill, after the end photo */
	chevronAfter: Boolean = false,
	/** The speed and the transcript one above the other, in the chevron's place */
	stacked: Boolean = false,
	showsTranscript: Boolean = false,
	transcriptOpen: Boolean = false
) {
	val state by viewModel.state.collectAsState()
	val labels = LocalWidgetLabels.current
	val playing = state == EkooWidgetState.Playing
	Row(
		modifier = Modifier.fillMaxWidth(),
		verticalAlignment = Alignment.CenterVertically
	) {
		val end: @Composable () -> Unit = {
			// `.ekoo-end`: its margins, and the options chevron once listened
			// Stacked, the touch zone is 5 wider on each side than the chips. They are 6 from an end photo, else 18 from
			// the pill's end, clear of its curve
			val trim = if (stacked) 5 else 0
			val outer = when {
				endAvatar -> if ((showMore && !chevronAfter) || stacked) 6 else 0
				stacked -> 18
				else -> 10
			} - trim
			val inner = (if (endAvatar) 8 else 6) - trim
			Row(
				modifier = Modifier.padding(start = (if (reverse) outer else inner).dp, end = (if (reverse) inner else outer).dp),
				verticalAlignment = Alignment.CenterVertically
			) {
				AnimatedVisibility(visible = showMore && !chevronAfter, enter = fadeIn(tween(260, 80)) + scaleIn(initialScale = 0.88f), exit = fadeOut(tween(120))) {
					V5MoreChevron(viewModel, tokens, isMoreOpen)
				}
				if (stacked) {
					V5StackedActions(viewModel, config, tokens, showsTranscript, transcriptOpen, (tokens.height - tokens.borderWidth * 2).dp)
				}
			}
		}
		if (reverse) end()
		Column(
			modifier = Modifier
				.weight(1f)
				.padding(start = if (reverse) 0.dp else 8.dp, end = if (reverse) 8.dp else 0.dp),
			verticalArrangement = Arrangement.spacedBy(4.dp)
		) {
			V5Speaker(resolved, config, tokens)
			Row(modifier = Modifier.height(20.dp), verticalAlignment = Alignment.CenterVertically) {
				V5Track(viewModel, config, tokens, Modifier.weight(1f).height(16.dp))
				Spacer(Modifier.width(8.dp))
				V5ElapsedTime(viewModel, playing) { time ->
					V5Text(time, V5TextStyle(tokens.openInk.opacity(0.78), 12.0, 600), tokens.fontFamily, Modifier.clearAndSetSemantics { }, tabular = true, effect = tokens.effects.time)
				}
			}
		}
		if (!reverse) end()
	}
}

/**
 * `ekoo-marquee 8s linear 0.3s infinite`: still to 12 %, at its end from 50 % to 65 %, back by 92 %; the share of
 * the overflow moved, from when it is first composed
 */
@Composable
private fun v5MarqueeShare(): State<Float> =
	rememberInfiniteTransition(label = "v5_marquee").animateFloat(
		initialValue = 0f,
		targetValue = 0f,
		animationSpec = infiniteRepeatable(
			keyframes {
				durationMillis = 8000
				0f at 960 using LinearEasing
				1f at 4000 using LinearEasing
				1f at 5200 using LinearEasing
				0f at 7360 using LinearEasing
			},
			initialStartOffset = StartOffset(300, StartOffsetType.Delay)
		),
		label = "v5_marquee_share"
	)

@Composable
private fun V5Speaker(resolved: ResolvedWidgetData, config: EkooV5Config, tokens: V5Tokens) {
	val user = resolved.review.user
	val firstname = user?.firstname.orEmpty()
	val name = listOfNotNull(user?.firstname, user?.lastname).joinToString(" ").trim()
	val role = user?.description.orEmpty()
	val rating = resolved.review.rating ?: 0
	// Open (`.is-open .ekoo-who > div`, the player only shows open): a line wider than its column scrolls to its
	// end and back
	var columnWidth by remember { mutableIntStateOf(0) }
	var lineWidth by remember { mutableIntStateOf(0) }
	val overflow = (lineWidth - columnWidth).coerceAtLeast(0)
	val share = if (overflow > 0) v5MarqueeShare() else null
	Box(
		modifier = Modifier
			.fillMaxWidth()
			.heightIn(min = 20.dp)
			.onSizeChanged { columnWidth = it.width }
			.clipToBounds()
			// The name runs out under a fade, like the web's mask
			.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
			.drawWithContent {
				drawContent()
				val fade = 16.dp.toPx()
				drawRect(
					Brush.horizontalGradient(0f to Color.Black, 1f to Color.Transparent, startX = size.width - fade, endX = size.width),
					topLeft = Offset(size.width - fade, 0f),
					size = Size(fade, size.height),
					blendMode = BlendMode.DstIn
				)
			}
			.semantics(mergeDescendants = true) { },
		contentAlignment = Alignment.CenterStart
	) {
		Row(
			modifier = Modifier
				.wrapContentWidth(Alignment.Start, unbounded = true)
				.onSizeChanged { lineWidth = it.width }
				.graphicsLayer { translationX = -overflow * (share?.value ?: 0f) }
				.padding(end = 16.dp),
			verticalAlignment = Alignment.CenterVertically,
			horizontalArrangement = Arrangement.spacedBy(6.dp)
		) {
			if (firstname.isNotEmpty()) V5Text(name, tokens.name, tokens.fontFamily)
			if (role.isNotEmpty()) {
				if (firstname.isNotEmpty()) {
					Canvas(Modifier.size(4.dp)) { drawCircle(tokens.openMuted.opacity(0.65).toColor()) }
				}
				V5Text(role, tokens.role, tokens.fontFamily)
			}
			if (rating > 0) {
				val color = (V5Css.color(config.starsColor) ?: V5Rgba.hex(0xFFCD4D)).toColor()
				val filled = rating.coerceIn(0, 5)
				Row(horizontalArrangement = Arrangement.spacedBy(1.dp), modifier = Modifier.semantics { contentDescription = "$filled / 5" }) {
					repeat(5) { index ->
						WidgetIconView(V5Icons.star, color.copy(alpha = if (index < filled) 1f else 0.3f), Modifier.size(10.dp))
					}
				}
			}
		}
	}
}

// ─── Track ───────────────────────────────────────────────────────────────────

/** The progress: the 52-bar wave (bars before the playhead filled) or a thin line with a thumb. A drag seeks. */
@Composable
internal fun V5Track(viewModel: WidgetViewModel, config: EkooV5Config, tokens: V5Tokens, modifier: Modifier) {
	val state by viewModel.state.collectAsState()
	val progress by viewModel.progressRatio.collectAsState()
	val labels = LocalWidgetLabels.current
	var dragRatio by remember { mutableStateOf<Float?>(null) }
	val ratio = dragRatio ?: progress
	val playing = state == EkooWidgetState.Playing
	val done = tokens.openAccent.toColor()
	val off = tokens.openInk.opacity(0.22).toColor()
	// Read only in the drawing: a frame redraws the wave, it does not recompose the track
	val rippleTime = if (playing && config.track != "line") {
		val transition = rememberInfiniteTransition(label = "v5_wave")
		transition.animateFloat(0f, 1f, infiniteRepeatable(tween(V5_WAVE_PERIOD_MS, easing = LinearEasing)), label = "v5_wave_phase")
	} else {
		null
	}
	Canvas(
		modifier = modifier
			.pointerInputSeek(viewModel, onChange = { dragRatio = it }, onEnd = {
				viewModel.seek(it)
				dragRatio = null
			})
			.semantics {
				contentDescription = labels.audioProgress
				progressBarRangeInfo = ProgressBarRangeInfo(progress, 0f..1f)
				setProgress { target ->
					viewModel.seek(target)
					true
				}
			}
	) {
		if (config.track == "line") {
			val h = 3.dp.toPx()
			val top = (size.height - h) / 2
			drawRoundRect(off, Offset(0f, top), Size(size.width, h), CornerRadius(4.dp.toPx()))
			drawRoundRect(done, Offset(0f, top), Size(size.width * ratio, h), CornerRadius(4.dp.toPx()))
			val thumb = 14.dp.toPx()
			val cx = thumb / 2 + (size.width - thumb) * ratio
			drawCircle(Color.Black.copy(alpha = 0.15f), thumb / 2, Offset(cx, size.height / 2 + 1.dp.toPx()))
			drawCircle(done, thumb / 2, Offset(cx, size.height / 2))
			drawCircle(Color.White, thumb / 2 - 0.5.dp.toPx(), Offset(cx, size.height / 2), style = Stroke(1.dp.toPx()))
		} else {
			drawV5Wave(ratio, rippleTime?.value, done, off)
		}
	}
}

/** One swell of the wave around the playhead, in ms */
private const val V5_WAVE_PERIOD_MS = 1400

/**
 * The bars spread over the width, 1 to 2 dp wide. While it plays, the bars around the playhead swell gently, a
 * soft ripple running through them, strongest at the playhead and fading out 4 bars away (`phase`, 0 to 1 over a
 * period). The web's `ekoo-wave-live` steps them between 100 % and 72 % every 0.23 s: too restless on a phone.
 * The bar under the playhead fills as it is played, so the progress glides instead of ticking bar by bar.
 */
private fun DrawScope.drawV5Wave(ratio: Float, phase: Float?, done: Color, off: Color) {
	val bars = V5Icons.waveBars
	val count = bars.size
	val barWidth = min(2.dp.toPx(), max(1.dp.toPx(), (size.width - (count - 1) * 1.dp.toPx()) / count))
	val spacing = (size.width - barWidth * count) / (count - 1)
	val position = ratio.coerceIn(0f, 1f) * count
	for (index in 0 until count) {
		val h = (bars[index] / 100 * size.height).toFloat() * (if (phase == null) 1f else v5WaveSwell(index, position, phase))
		val offset = Offset(index * (barWidth + spacing), (size.height - h) / 2)
		val corner = CornerRadius(barWidth / 2)
		// How much of this bar is played: 0 ahead of the playhead, 1 behind it, in between under it
		val played = (position - index).coerceIn(0f, 1f)
		if (played < 1f) drawRoundRect(off, offset, Size(barWidth, h), corner)
		if (played > 0f) drawRoundRect(done.copy(alpha = done.alpha * played), offset, Size(barWidth, h), corner)
	}
}

/** A bar's height factor in the wave: 1 away from the playhead, down to 0.8 at the trough of the swell */
internal fun v5WaveSwell(index: Int, position: Float, phase: Float): Float {
	val distance = index + 0.5f - position
	if (abs(distance) >= 4f) return 1f
	// Smooth falloff: 1 at the playhead, 0 four bars away
	val weight = cos(distance / 4f * PI.toFloat() / 2f).let { it * it }
	val wave = 0.5f + 0.5f * sin(2f * PI.toFloat() * phase - distance * 0.7f)
	return 1f - 0.2f * weight * wave
}

/** Keyed by [key], the widget the seeks go to: another widget drawn in place gets its own. */
private fun Modifier.pointerInputSeek(key: Any, onChange: (Float) -> Unit, onEnd: (Float) -> Unit): Modifier = this
	.then(
		Modifier.pointerInput(key) {
			detectTapGestures(onTap = { if (size.width > 0) onEnd((it.x / size.width).coerceIn(0f, 1f)) })
		}
	)
	.then(
		Modifier.pointerInput(key) {
			var last = 0f
			// Not laid out yet: no seek (`x / 0` is not a ratio)
			fun ratio(x: Float) = if (size.width > 0) (x / size.width).coerceIn(0f, 1f) else last
			detectHorizontalDragGestures(
				onDragStart = {
					last = ratio(it.x)
					onChange(last)
				},
				onDragEnd = { onEnd(last) },
				onDragCancel = { onEnd(last) }
			) { change, _ ->
				last = ratio(change.position.x)
				onChange(last)
			}
		}
	)

// ─── Toolbar ─────────────────────────────────────────────────────────────────

/** The options above the pill, 8 apart (`bottom: calc(100% + 8px)`), at its end; a popup, so they take taps outside it. */
@Composable
private fun V5ToolbarPopup(reverse: Boolean, scale: Float, onOutsideTouch: () -> Unit, content: @Composable () -> Unit) {
	val gap = with(LocalDensity.current) { 8.dp.roundToPx() }
	// The toolbar's room for its shadow, around it in the popup
	val room = with(LocalDensity.current) { (V5_TOOLBAR_SHADOW_ROOM * scale.takeIf { it.isFinite() && it > 0f }.let { it ?: 1f }).roundToPx() }
	val provider = remember(reverse, gap, room) {
		object : PopupPositionProvider {
			override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
				val x = if (reverse) anchorBounds.left - room else anchorBounds.right - popupContentSize.width + room
				val above = anchorBounds.top - gap - popupContentSize.height + room
				// Above the pill like the web; below it when the window has no room above (a popup is not clipped by
				// the page, it would go under the status bar)
				val y = if (above + room >= 0) above else anchorBounds.bottom + gap - room
				return IntOffset(x, y)
			}
		}
	}
	// Not focusable, so a touch elsewhere still reaches the app; it closes the options as it starts
	Popup(
		popupPositionProvider = provider,
		onDismissRequest = onOutsideTouch,
		properties = PopupProperties(focusable = false, dismissOnClickOutside = true, clippingEnabled = false)
	) {
		content()
	}
}

private val V5_TOOLBAR_SHADOW_ROOM = 16.dp

/** The transcript card's shadow (`-4px 6px 40px`) needs this much room around it in its popup */
private val V5_TRANSCRIPT_SHADOW_ROOM = 32.dp

/**
 * The transcript, in a popup 8 under the pill, at its start (its end, reversed), kept 16 in from the window's sides like
 * the web's. Where the window has no room under the pill, it goes above it, over the options' place.
 */
@Composable
private fun V5TranscriptPopup(reverse: Boolean, onOutsideTouch: () -> Unit, content: @Composable () -> Unit) {
	val density = LocalDensity.current
	val gap = with(density) { 8.dp.roundToPx() }
	val margin = with(density) { 16.dp.roundToPx() }
	val room = with(density) { V5_TRANSCRIPT_SHADOW_ROOM.roundToPx() }
	// Above the pill: over the options (48 high, 8 above it)
	val toolbar = with(density) { 56.dp.roundToPx() }
	val provider = remember(reverse, gap, margin, room, toolbar) {
		object : PopupPositionProvider {
			override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
				val card = IntSize(popupContentSize.width - room * 2, popupContentSize.height - room * 2)
				val left = (if (reverse) anchorBounds.right - card.width else anchorBounds.left)
					.coerceAtMost(windowSize.width - margin - card.width)
					.coerceAtLeast(margin)
				val below = anchorBounds.bottom + gap
				val above = anchorBounds.top - gap - toolbar - card.height
				val top = if (below + card.height > windowSize.height - margin && above >= margin) above else below
				return IntOffset(left - room, top - room)
			}
		}
	}
	Popup(
		popupPositionProvider = provider,
		onDismissRequest = onOutsideTouch,
		properties = PopupProperties(focusable = false, dismissOnClickOutside = true, clippingEnabled = false)
	) {
		content()
	}
}

/** The speed's pill: white under a dark label; under a light one (a dark toolbar), a veil of that label */
internal fun v5SpeedChip(label: V5Rgba): Color {
	val light = 0.299 * label.r + 0.587 * label.g + 0.114 * label.b > 0.6
	return if (light) label.opacity(0.18).toColor() else Color.White
}

@Composable
private fun V5Toolbar(viewModel: WidgetViewModel, config: EkooV5Config, tokens: V5Tokens, showsTranscript: Boolean, transcriptOpen: Boolean) {
	val speedIndex by viewModel.speedIndex.collectAsState()
	val labels = LocalWidgetLabels.current
	// The design's toolbar: 48 high and round, the speed in a snug white pill 32 high, 8 in from its edge, the icons
	// on 32 wide buttons (the web's phone toolbar, 64 high with an 18 corner, is older than it)
	val radius = min(tokens.radius ?: 999.0, 24.0).dp
	Row(
		modifier = Modifier
			.padding(V5_TOOLBAR_SHADOW_ROOM)
			.v5Shadow(radius, Color.Black.copy(alpha = 0.1f), 20.dp, 6.dp, enabled = config.toolbarShadow)
			.height(48.dp)
			.drawBehind {
				drawPath(pillPath(radius), tokens.toolbarSurface.brush(size))
				val bw = tokens.toolbarBorderWidth.dp.toPx()
				if (bw > 0f) drawPath(pillPath(radius, bw / 2), tokens.toolbarBorder.toColor(), style = Stroke(bw))
			}
			.padding(8.dp),
		verticalAlignment = Alignment.CenterVertically
	) {
		if (config.showSpeed) {
			val label = v5SpeedLabel(EkooV5Config.SPEEDS[speedIndex], viewModel.locale)
			Box(
				modifier = Modifier
					.heightIn(min = 32.dp)
					.widthIn(min = 40.dp)
					.drawBehind { drawRoundRect(v5SpeedChip(tokens.toolbarIcon ?: tokens.ink), cornerRadius = CornerRadius(size.height / 2)) }
					.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, role = Role.Button) {
						viewModel.cycleSpeed()
					}
					.semantics { contentDescription = "${labels.speed} $label" }
					.padding(horizontal = 10.dp),
				contentAlignment = Alignment.Center
			) {
				V5Text(label, V5TextStyle(tokens.toolbarIcon ?: tokens.ink, 12.0, 600), tokens.fontFamily)
			}
		}
		if (showsTranscript) {
			Box(
				modifier = Modifier
					.size(32.dp)
					.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, role = Role.Button) {
						if (transcriptOpen) viewModel.closeTranscript() else viewModel.openTranscript()
					}
					.semantics { contentDescription = labels.showTranscript },
				contentAlignment = Alignment.Center
			) {
				WidgetIconView(V5Icons.book, (tokens.toolbarIcon ?: V5Rgba.hex(0x414141)).toColor(), Modifier.size(16.dp), strokeWidth = 1.5f)
			}
		}
	}
}
