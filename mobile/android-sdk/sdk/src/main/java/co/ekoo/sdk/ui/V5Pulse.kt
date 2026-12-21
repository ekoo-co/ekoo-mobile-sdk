package co.ekoo.sdk.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.dp
import kotlin.math.max
import kotlin.math.min

/** The pulses of the play button at rest (`.pulse-<position>.pulse-d-<density>`), as their keyframes compute them. */
internal data class V5PulseSpec(
	/** outside, inside, halo or heartbeat */
	val position: String,
	/** light, normal or strong */
	val density: String,
	/** `--pulse`: the outside pulses */
	val color: V5Rgba,
	/** `--pulse-in`: the inside pulse */
	val inColor: V5Rgba,
	/** `--pulse-to`, `--pulse-halo-to`, `--pulse-spread`: 1.28, 1.22 and 8 in page on a phone; the bubble's are bigger */
	val scaleTo: Double = 1.28,
	val haloTo: Double = 1.22,
	val spread: Double = 8.0
) {
	/** The bubble's pulses (`.ekoo-sticky`: 1.65, 1.38, 22) */
	fun sticky() = copy(scaleTo = 1.65, haloTo = 1.38, spread = 22.0)

	/** `--pulse-dur` */
	val duration: Double get() = when (density) {
		"light" -> 2.8
		"strong" -> 1.6
		else -> 2.2
	}

	/** `--pulse-op` */
	val opacity: Double get() = when (density) {
		"light" -> 0.45
		"strong" -> 0.9
		else -> 0.68
	}

	/** A ring: its scale about the button's center and its opacity; for the heartbeat, the width of its ring */
	data class Ring(val scale: Double, val opacity: Double, val width: Double = 0.0)

	/** The rings to draw at [time] seconds */
	fun rings(time: Double): List<Ring> {
		fun phase(shift: Double, length: Double): Double {
			var p = (time / length + shift) % 1.0
			if (p < 0) p += 1.0
			return p
		}
		return when (position) {
			"outside" -> {
				// `ekoo-pulse-out`, the rings spread over the period (`animation-delay: dur * -k/n`)
				val count = when (density) {
					"light" -> 1
					"strong" -> 3
					else -> 2
				}
				(0 until count).map { k ->
					val p = phase(k.toDouble() / count, duration)
					val scale = 0.98 + (scaleTo - 0.98) * V5Ease.outQuint(p)
					val alpha = if (p < 0.18) opacity * V5Ease.outQuint(p / 0.18)
					else opacity * (1 - V5Ease.outQuint((p - 0.18) / 0.82))
					Ring(scale, alpha)
				}
			}
			"halo" -> {
				// `ekoo-pulse-halo`, dur × 1.2, ease-in-out to the middle and back
				val p = phase(0.0, duration * 1.2)
				val x = if (p < 0.5) V5Ease.inOut(p * 2) else 1 - V5Ease.inOut((p - 0.5) * 2)
				val peak = min(1.0, opacity * 1.15)
				listOf(Ring(1.02 + (haloTo - 1.02) * x, 0.36 + (peak - 0.36) * x))
			}
			"heartbeat" -> listOf(0.0, -0.25).map { shift ->
				// `ekoo-pulse-v4`: a box-shadow ring growing to 8 while it fades, the second a quarter later
				val p = phase(shift, duration)
				if (p >= 0.7) Ring(1.0, 0.0) else {
					val x = V5Ease.out(p / 0.7)
					Ring(1.0, opacity * 0.65 * (1 - x), spread * x)
				}
			}
			"inside" -> {
				// `ekoo-pulse-in`, ease-in-out: grows from 0.58, shows at 35 %
				val p = phase(0.0, duration)
				val alpha = if (p < 0.35) opacity * V5Ease.inOut(p / 0.35)
				else opacity * (1 - V5Ease.inOut((p - 0.35) / 0.65))
				listOf(Ring(0.58 + 0.42 * V5Ease.inOut(p), alpha))
			}
			else -> emptyList()
		}
	}

	companion object {
	}
}

/** CSS timing functions */
internal object V5Ease {
	/** `cubic-bezier(0.22, 1, 0.36, 1)` */
	fun outQuint(x: Double) = bezier(0.22, 1.0, 0.36, 1.0, x)

	/** `ease-in-out` */
	fun inOut(x: Double) = bezier(0.42, 0.0, 0.58, 1.0, x)

	/** `ease-out` */
	fun out(x: Double) = bezier(0.0, 0.0, 0.58, 1.0, x)

	/** The y of a CSS cubic-bezier at [x], solved by bisection */
	fun bezier(x1: Double, y1: Double, x2: Double, y2: Double, x: Double): Double {
		if (x <= 0) return 0.0
		if (x >= 1) return 1.0
		val target = x
		fun curve(t: Double, a: Double, b: Double) = 3 * a * t * (1 - t) * (1 - t) + 3 * b * t * t * (1 - t) + t * t * t
		var low = 0.0
		var high = 1.0
		repeat(40) {
			val mid = (low + high) / 2
			if (curve(mid, x1, x2) < target) low = mid else high = mid
		}
		return curve((low + high) / 2, y1, y2)
	}
}

/**
 * A long linear clock: the phases are computed from it. Read only where the pulses are drawn: a frame then only
 * redraws them, where reading it here recomposed the button at every frame, for every widget on the screen
 */
@Composable
private fun v5PulseTime(): State<Float> =
	rememberInfiniteTransition(label = "v5_pulse").animateFloat(
		initialValue = 0f,
		targetValue = 3600f,
		animationSpec = infiniteRepeatable(tween(3_600_000, easing = LinearEasing)),
		label = "v5_pulse_time"
	)

private fun DrawScope.pulseBox(center: Offset, side: Float, radius: Float?): Path {
	val rect = Rect(Offset(center.x - side / 2, center.y - side / 2), Size(side, side))
	val r = min(radius ?: (side / 2), side / 2)
	return Path().apply { addRoundRect(RoundRect(rect, CornerRadius(max(0f, r)))) }
}

private fun DrawScope.fillRadial(path: Path, side: Float, center: Offset, stops: List<V5GradientStop>, alpha: Float) {
	val rect = Rect(Offset(center.x - side / 2, center.y - side / 2), Size(side, side))
	clipPath(path) {
		translate(rect.left, rect.top) {
			drawRect(V5Paint.Radial(V5Radial(circle = true), stops).brush(rect.size), size = rect.size, alpha = alpha)
		}
	}
}

/** The outside pulses (outside, halo, heartbeat), drawn behind the button. */
@Composable
internal fun V5PulseView(spec: V5PulseSpec, size: Double, radius: Double?) {
	val time = v5PulseTime()
	val room = size * 0.6
	val halo = spec.position == "halo"
	Canvas(
		modifier = Modifier
			.requiredSize((size + room * 2).dp)
			.then(if (halo) Modifier.blur(6.dp, BlurredEdgeTreatment.Unbounded) else Modifier)
	) {
		val center = Offset(this.size.width / 2, this.size.height / 2)
		val b = size.dp.toPx()
		val r = radius?.dp?.toPx()
		for (ring in spec.rings(time.value.toDouble())) {
			if (ring.opacity <= 0.001) continue
			when (spec.position) {
				"heartbeat" -> {
					if (ring.width <= 0) continue
					val w = ring.width.dp.toPx()
					drawPath(
						pulseBox(center, b + w, r?.plus(w / 2)),
						spec.color.opacity(ring.opacity).toColor(),
						style = Stroke(w)
					)
				}
				"halo" -> {
					// `inset: -4px`
					val side = ((size + 8) * ring.scale).dp.toPx()
					fillRadial(
						pulseBox(center, side, r?.let { (it + 4.dp.toPx()) * ring.scale.toFloat() }),
						side,
						center,
						listOf(
							V5GradientStop(spec.color.opacity(0.64), 0.38),
							V5GradientStop(spec.color.opacity(0.36), 0.64),
							V5GradientStop(V5Rgba.CLEAR, 0.92)
						),
						ring.opacity.toFloat()
					)
				}
				else -> {
					val side = b * ring.scale.toFloat()
					fillRadial(
						pulseBox(center, side, r?.times(ring.scale.toFloat())),
						side,
						center,
						listOf(
							V5GradientStop(V5Rgba.CLEAR, 0.46),
							V5GradientStop(spec.color.opacity(0.38), 0.72),
							V5GradientStop(spec.color.opacity(0.18), 0.84),
							V5GradientStop(V5Rgba.CLEAR, 1.0)
						),
						ring.opacity.toFloat()
					)
				}
			}
		}
	}
}

/** The inside pulse, over the button's background and under its icon (`inset: 2px`, blurred 2). */
@Composable
internal fun V5PulseInView(spec: V5PulseSpec, size: Double, radius: Double?) {
	val time = v5PulseTime()
	Canvas(modifier = Modifier.size(size.dp).blur(2.dp, BlurredEdgeTreatment.Unbounded)) {
		val ring = spec.rings(time.value.toDouble()).firstOrNull() ?: return@Canvas
		if (ring.opacity <= 0.001) return@Canvas
		val center = Offset(this.size.width / 2, this.size.height / 2)
		val side = ((size - 4) * ring.scale).dp.toPx()
		val color = spec.inColor
		fillRadial(
			pulseBox(center, side, radius?.let { (max(0.0, it - 2) * ring.scale).dp.toPx() }),
			side,
			center,
			listOf(
				V5GradientStop(color.opacity(0.08), 0.0),
				V5GradientStop(color.opacity(0.34), 0.36),
				V5GradientStop(color.opacity(0.84), 0.65),
				V5GradientStop(color.opacity(0.36), 0.82),
				V5GradientStop(color.opacity(0.09), 1.0)
			),
			ring.opacity.toFloat()
		)
	}
}
