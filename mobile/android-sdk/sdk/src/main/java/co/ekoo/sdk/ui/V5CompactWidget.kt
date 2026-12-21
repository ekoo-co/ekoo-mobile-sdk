package co.ekoo.sdk.ui

import kotlinx.coroutines.flow.collectLatest
import androidx.compose.runtime.snapshotFlow
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import co.ekoo.sdk.model.EkooV5Config
import co.ekoo.sdk.model.EkooWidgetState
import co.ekoo.sdk.model.ResolvedWidgetData
import kotlin.math.max
import kotlin.math.min

/**
 * The in-page widget 5.0.0 with `playerLayout: compact`: a capsule with the button and its hook, and no player.
 * Played, it fills with its progress and a ring goes round the button; the hook stays, its time counting up. Without
 * a hook (no text, no duration) it is the button alone. As the web's `.player-compact` rules draw it.
 */
@Composable
internal fun V5CompactContent(viewModel: WidgetViewModel, resolved: ResolvedWidgetData, config: EkooV5Config, tokens: V5Tokens) {
	val state by viewModel.state.collectAsState()
	val styleCtx by viewModel.styleContext.collectAsState()
	val isTranscriptPresented by viewModel.isTranscriptPresented.collectAsState()
	// Read by the drawing only: a tick of the player draws the ring and the fill again, without recomposing the widget
	val progressRatio = viewModel.progressRatio.collectAsState()
	val labels = LocalWidgetLabels.current

	val playing = state == EkooWidgetState.Playing
	val paused = state == EkooWidgetState.Paused
	// Open while it plays or is paused (no options here), or `alwaysOpen`
	val open = styleCtx.behavior.alwaysOpen || playing || paused || isTranscriptPresented
	// A text, or the duration: a compact widget shows its duration as its hook
	val hasHook = config.closedStateMainText.isNotEmpty() || config.closedStateSecondaryText.isNotEmpty() || config.showDuration
	val avatarUrl = remember(config, resolved) { v5AvatarUrl(config, resolved) }
	val avatarShown = avatarUrl != null && (config.avatarVisibility == "always" || open)
	val overlay = config.avatarLayout == "overlay" && avatarUrl != null
	val toggle = { if (playing) viewModel.pause() else viewModel.play() }
	// `animationDuration: short`: the pulses and the bars stop after 5 seconds
	var animationsStopped by remember { mutableStateOf(false) }
	LaunchedEffect(config.shortAnimation) {
		if (config.shortAnimation) {
			kotlinx.coroutines.delay(5_000)
			animationsStopped = true
		}
	}

	val b = tokens.buttonSize
	// Playing with no bars beside it, or a photo in it: three bars in the button
	val barsInButton = playing && ((hasHook && !config.showBars) || (!hasHook && overlay))

	// The progress ring round the button (`.ekoo-btn-ring`): beside a hook only with a photo, alone always round a
	// photo in the button
	val active = open || playing
	val ringDrawn = if (hasHook) avatarUrl != null else true
	val ringAlpha by animateFloatAsState(
		if (ringDrawn && (active || (!hasHook && overlay))) 1f else 0f,
		tween(200),
		label = "v5_compact_ring"
	)
	val idlePhoto = !hasHook && overlay && !active
	val ringOut = if (hasHook) 3.0 else 4.0
	val ringRadius = v5CompactRingRadius(config.variable("buttonBorderRadius"))

	val media: @Composable () -> Unit = {
		V5Media(tokens, config, avatarUrl, avatarShown, open, reverse = false) {
			Box(
				modifier = Modifier
					.size(b.dp)
					.drawBehind {
						if (ringAlpha > 0f) {
							drawV5CompactRing(
								ratio = progressRatio.value,
								out = ringOut.dp.toPx(),
								track = if (idlePhoto) tokens.accent.mix(V5Rgba.WHITE, 0.15).toColor() else tokens.accent.opacity(0.32).toColor(),
								arc = (if (hasHook) tokens.openAccent else tokens.accent).toColor(),
								showsArc = !idlePhoto,
								cornerRadius = ringRadius,
								alpha = ringAlpha
							)
						}
					},
				contentAlignment = Alignment.Center
			) {
				V5PlayButton(
					tokens = tokens,
					icon = if (barsInButton) "bars" else if (playing) "pause" else if (open) "play" else config.buttonIcon,
					open = open,
					pulse = if (open || animationsStopped) null else tokens.pulse,
					description = if (playing) labels.pause else labels.play,
					overlayAvatar = avatarUrl.takeIf { overlay },
					overlayShown = avatarShown,
					playing = playing,
					onClick = toggle
				)
			}
		}
	}

	if (!hasHook) {
		Box(Modifier.height(b.dp)) { media() }
		return
	}

	// On a phone its mobile width (`100%` the whole width); 320 when it only has a desktop width; else its content's
	val mobileWidth = config.variable("mobileWidth")
	val width: Dp? = when {
		mobileWidth == "100%" -> Dp.Infinity
		mobileWidth != null -> V5Css.length(mobileWidth)?.dp
		config.variable("width") != null -> 320.dp
		else -> null
	}
	val stretch = width != null
	val radius = tokens.radius?.dp
	val pad = 4.0
	val height = (b + pad * 2 + tokens.borderWidth * 2).dp
	val surfaceTransition = config.surfaceTransition
	val openProgress by animateFloatAsState(
		targetValue = if (open) 1f else 0f,
		animationSpec = if (surfaceTransition == "none") tween(0) else tween(
			if (surfaceTransition == "iris" || surfaceTransition == "radial") 550 else 500,
			easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
		),
		label = "v5_compact_surface"
	)
	val fill = remember { Animatable(0f) }
	LaunchedEffect(Unit) {
		snapshotFlow { progressRatio.value.coerceIn(0f, 1f) }.collectLatest { fill.animateTo(it, tween(120)) }
	}
	// The free CSS's pill and open surface, at rest or open
	val pillEffect = tokens.effects.pill(open)
	val surfaceEffect = tokens.effects.surface(open)
	val ease = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
	val pillSlide by animateFloatAsState((pillEffect.backgroundPosition ?: 0.0).toFloat(), tween(650, easing = ease), label = "v5_compact_slide")
	val surfaceSlide by animateFloatAsState((surfaceEffect.backgroundPosition ?: 0.0).toFloat(), tween(650, easing = ease), label = "v5_compact_surface_slide")

	Box(
		modifier = Modifier
			.then(
				when {
					width == Dp.Infinity -> Modifier.fillMaxWidth()
					width != null -> Modifier.widthIn(max = width).fillMaxWidth()
					else -> Modifier
				}
			)
			.height(height)
			.graphicsLayer { translationY = (pillEffect.translateY ?: 0.0).dp.toPx() }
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
								(tokens.borderWidth + pad + b / 2).dp.toPx(),
								false
							)
						) { drawPath(path, tokens.openSurface.brush(size)) }
					}
				}
				// Its progress (`::after`): the open accent at 14 %, under its content
				if (fill.value > 0f) {
					clipPath(path) {
						drawRect(tokens.openAccent.opacity(0.14).toColor(), size = Size(size.width * fill.value, size.height))
					}
				}
				val bw = (pillEffect.borderWidth ?: tokens.borderWidth).dp.toPx()
				if (bw > 0f) {
					drawPath(pillPath(radius, bw / 2), (pillEffect.border ?: if (open) tokens.openAccent else tokens.border).toColor(), style = Stroke(bw))
				}
			}
			// Like the web's container click: anywhere plays or pauses
			.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = toggle)
	) {
		Row(
			modifier = Modifier
				.then(if (stretch) Modifier.fillMaxWidth() else Modifier)
				.height(height)
				.padding(tokens.borderWidth.dp)
				.padding(start = pad.dp),
			verticalAlignment = Alignment.CenterVertically
		) {
			media()
			if (config.showBars) {
				Box(Modifier.padding(start = 8.dp)) {
					V5HookBars(
						(if (open) tokens.openAccent else tokens.accent).toColor(),
						// Open and paused: still
						stopped = animationsStopped || (open && !playing),
						count = 3,
						barWidth = 2f,
						barHeight = 11f,
						spacing = 2f,
						period = if (playing) 1.1f else 2.2f,
						restOpacity = 1f
					)
				}
			}
			Box(Modifier.weight(1f, fill = stretch).padding(start = 8.dp, end = 12.dp)) {
				V5CompactHook(viewModel, config, tokens, playing, stretch)
			}
		}
	}
}

/** The main text over the secondary one and the time; with no secondary text, the time at the end of the main one's line */
@Composable
private fun V5CompactHook(viewModel: WidgetViewModel, config: EkooV5Config, tokens: V5Tokens, playing: Boolean, stretch: Boolean) {
	val positionMs by viewModel.positionMs.collectAsState()
	val totalDurationMs by viewModel.totalDurationMs.collectAsState()
	val main = config.closedStateMainText
	val secondary = config.closedStateSecondaryText
	val time: @Composable () -> Unit = {
		if (config.showDuration && totalDurationMs > 0) {
			// The whole duration, then the elapsed time once a listen started; the open accent while it plays
			val started = positionMs > 0 || playing
			val color = when {
				playing -> tokens.openAccent
				config.variable("hookColor") != null -> tokens.ink
				else -> tokens.ink.opacity(0.78)
			}
			V5Text(v5Clock(if (started) positionMs else totalDurationMs), V5TextStyle(color, 11.0, 600), tokens.fontFamily, tabular = true, effect = tokens.effects.time)
		}
	}
	if (secondary.isEmpty()) {
		Row(
			modifier = Modifier.then(if (stretch) Modifier.fillMaxWidth() else Modifier).clearAndSetSemantics { },
			verticalAlignment = Alignment.CenterVertically,
			horizontalArrangement = if (stretch) Arrangement.SpaceBetween else Arrangement.spacedBy(10.dp)
		) {
			if (main.isNotEmpty()) {
				V5Text(main, tokens.hook, tokens.fontFamily, Modifier.weight(1f, fill = stretch).padding(end = if (stretch) 10.dp else 0.dp), effect = tokens.effects.hookMain)
			}
			time()
		}
	} else {
		Column(modifier = Modifier.clearAndSetSemantics { }) {
			if (main.isNotEmpty()) {
				Box(Modifier.height((tokens.hook.size * 1.25).dp), contentAlignment = Alignment.CenterStart) {
					V5Text(main, tokens.hook, tokens.fontFamily, effect = tokens.effects.hookMain)
				}
			}
			Row(modifier = Modifier.height((tokens.sub.size * 1.25).dp), verticalAlignment = Alignment.CenterVertically) {
				V5Text(secondary, tokens.sub, tokens.fontFamily, Modifier.weight(1f, fill = false), effect = tokens.effects.hookSub)
				if (config.showDuration && totalDurationMs > 0) {
					V5Text("·", tokens.sub.copy(color = tokens.sub.color.opacity(0.55), weight = 400), tokens.fontFamily, Modifier.padding(horizontal = 6.dp))
					time()
				}
			}
		}
	}
}

/**
 * The compact button's ring: a 56 box, its middle at 26 from the center, 3 wide; a rounded square when the button's
 * radius is under 24 (`_buildRingHTML('ekoo-btn-ring', 56, 2, 52, 26, 24, 52 / 48)`). Drawn [out] outside the button.
 */
internal fun DrawScope.drawV5CompactRing(
	ratio: Float,
	out: Float,
	track: Color,
	arc: Color,
	showsArc: Boolean,
	cornerRadius: Double?,
	alpha: Float
) {
	val box = size.width + out * 2
	val unit = box / 56f
	val rect = Rect(Offset(-out + 2 * unit, -out + 2 * unit), Size(52 * unit, 52 * unit))
	val stroke = 3 * unit
	val path = bubbleRingPath(rect, cornerRadius?.let { (it * unit).toFloat() })
	drawPath(path, track.copy(alpha = track.alpha * alpha), style = Stroke(stroke))
	val r = ratio.coerceIn(0f, 1f)
	if (showsArc && r > 0f) {
		val measure = PathMeasure().apply { setPath(path, false) }
		val segment = Path()
		measure.getSegment(0f, measure.length * r, segment, true)
		drawPath(segment, arc.copy(alpha = arc.alpha * alpha), style = Stroke(stroke, cap = StrokeCap.Round))
	}
}

/** The square ring's corner in the 56 box, from `buttonBorderRadius`; null for a circle */
internal fun v5CompactRingRadius(raw: String?): Double? {
	val value = raw?.trim()?.lowercase()?.takeIf { it.endsWith("px") }?.dropLast(2)?.toDoubleOrNull() ?: return null
	if (value >= 24) return null
	return max(0.0, min(26.0, Math.round(value * 52 / 48 * 10) / 10.0))
}

/** `color-mix(in srgb, this, other amount)` */
internal fun V5Rgba.mix(other: V5Rgba, amount: Double) = V5Rgba(
	r * (1 - amount) + other.r * amount,
	g * (1 - amount) + other.g * amount,
	b * (1 - amount) + other.b * amount,
	a * (1 - amount) + other.a * amount
)
