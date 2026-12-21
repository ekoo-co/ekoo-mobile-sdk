package co.ekoo.sdk.ui

import co.ekoo.sdk.model.EkooV5Config
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** A CSS color, components 0..1. */
internal data class V5Rgba(val r: Double, val g: Double, val b: Double, val a: Double = 1.0) {
	/** `color-mix(in srgb, this k%, transparent)` */
	fun opacity(k: Double) = copy(a = a * k)

	companion object {
		val CLEAR = V5Rgba(0.0, 0.0, 0.0, 0.0)
		val WHITE = V5Rgba(1.0, 1.0, 1.0)
		val BLACK = V5Rgba(0.0, 0.0, 0.0)

		fun hex(value: Long) = V5Rgba(
			((value shr 16) and 0xFF) / 255.0,
			((value shr 8) and 0xFF) / 255.0,
			(value and 0xFF) / 255.0
		)
	}
}

internal data class V5GradientStop(val color: V5Rgba, val location: Double)

/** A CSS background: a color or a gradient. */
internal sealed interface V5Paint {
	data class Solid(val color: V5Rgba) : V5Paint

	/** `linear-gradient`, its angle in CSS degrees (0 to the top, 90 to the right) */
	data class Linear(val angle: Double, val stops: List<V5GradientStop>) : V5Paint

	/** `radial-gradient`: its center, its size and its stops */
	data class Radial(val shape: V5Radial, val stops: List<V5GradientStop>) : V5Paint

	/** The color a solid use takes (`--ekoo-cutout`: the first solid color of the surface) */
	val firstColor: V5Rgba
		get() = when (this) {
			is Solid -> color
			is Linear -> stops.firstOrNull()?.color ?: V5Rgba.CLEAR
			is Radial -> stops.firstOrNull()?.color ?: V5Rgba.CLEAR
		}

	companion object {
		fun linear(angle: Double, vararg stops: Pair<V5Rgba, Double>) =
			Linear(angle, stops.map { V5GradientStop(it.first, it.second) })
	}
}

/** A radial gradient's ending shape: its center and its radii, as fractions of the box, or a size keyword. */
internal data class V5Radial(
	val centerX: Double = 0.5,
	val centerY: Double = 0.5,
	val circle: Boolean = false,
	/** The radii as fractions of the width and the height (a circle: of the width); null: [keyword] */
	val radiusX: Double? = null,
	val radiusY: Double? = null,
	/** `farthest-corner` (the default), `closest-side`, `farthest-side`, `closest-corner` */
	val keyword: String = "farthest-corner",
	/** A circle's radius in points (`circle 20px`) */
	val points: Double? = null
) {
	/** The radii in a box of this size */
	fun radii(width: Double, height: Double): Pair<Double, Double> {
		points?.let { return it to it }
		if (radiusX != null && radiusY != null) {
			return if (circle) (radiusX * width) to (radiusX * width) else (radiusX * width) to (radiusY * height)
		}
		val left = centerX * width
		val right = (1 - centerX) * width
		val top = centerY * height
		val bottom = (1 - centerY) * height
		val nearX = min(left, right)
		val nearY = min(top, bottom)
		val farX = max(left, right)
		val farY = max(top, bottom)
		val root2 = Math.sqrt(2.0)
		return when (keyword) {
			"closest-side" -> if (circle) min(nearX, nearY).let { it to it } else nearX to nearY
			"farthest-side" -> if (circle) max(farX, farY).let { it to it } else farX to farY
			"closest-corner" -> if (circle) Math.hypot(nearX, nearY).let { it to it } else (nearX * root2) to (nearY * root2)
			else -> if (circle) Math.hypot(farX, farY).let { it to it } else (farX * root2) to (farY * root2)
		}
	}

	companion object {
		/** `ellipse 75% 30% at 50% 101%`, `circle at top`, `95% 80% at 50% 105%` */
		fun parse(css: String): V5Radial {
			val tokens = css.lowercase().split(" ").filter { it.isNotBlank() }
			val at = tokens.indexOf("at")
			val size = if (at >= 0) tokens.subList(0, at) else tokens
			val circle = "circle" in size
			val sizes = size.filter { it != "circle" && it != "ellipse" }
			val keyword = sizes.firstOrNull { it.contains('-') } ?: "farthest-corner"
			val fractions = sizes.mapNotNull { V5Css.fraction(it) }
			val points = if (fractions.size < 2 && circle) sizes.firstNotNullOfOrNull { V5Css.length(it) } else null
			var centerX = 0.5
			var centerY = 0.5
			if (at >= 0) {
				val position = tokens.subList(at + 1, tokens.size)
				fun place(token: String): Pair<Double?, Double?> = when (token) {
					"left" -> 0.0 to null
					"right" -> 1.0 to null
					"top" -> null to 0.0
					"bottom" -> null to 1.0
					"center" -> null to null
					else -> V5Css.fraction(token) to null
				}
				if (position.size == 1) {
					val (x, y) = place(position[0])
					centerX = x ?: 0.5
					centerY = y ?: 0.5
				} else if (position.size >= 2) {
					val first = place(position[0])
					val second = place(position[1])
					centerX = first.first ?: second.first ?: 0.5
					centerY = V5Css.fraction(position[1]) ?: second.second ?: first.second ?: 0.5
				}
			}
			return V5Radial(
				centerX = centerX,
				centerY = centerY,
				circle = circle,
				radiusX = fractions.getOrNull(0)?.takeIf { fractions.size >= 2 },
				radiusY = fractions.getOrNull(1),
				keyword = keyword,
				points = points
			)
		}
	}
}

/**
 * Reads the CSS values a v5 config holds (its `vars`): colors, gradients, lengths. A value it cannot read is null,
 * and the widget draws the design's own.
 */
internal object V5Css {
	fun color(raw: String?): V5Rgba? {
		val value = raw?.trim()?.lowercase() ?: return null
		return when {
			value.startsWith("#") -> hexColor(value.drop(1))
			value.startsWith("rgb") -> rgbColor(value)
			value.startsWith("hsl") -> hslColor(value)
			else -> NAMED[value]
		}
	}

	fun paint(raw: String?): V5Paint? {
		val value = raw?.trim() ?: return null
		val lower = value.lowercase()
		return when {
			lower.startsWith("linear-gradient(") || lower.startsWith("repeating-linear-gradient(") ->
				linearGradient(inner(value))
			lower.startsWith("radial-gradient(") || lower.startsWith("repeating-radial-gradient(") ->
				radialGradient(inner(value))
			else -> color(value)?.let { V5Paint.Solid(it) }
		}
	}

	/** A length in dp: `12px`, `12`, `1rem` (16) */
	fun length(raw: String?): Double? {
		val value = raw?.trim()?.lowercase() ?: return null
		for ((unit, factor) in listOf("px" to 1.0, "rem" to 16.0, "em" to 16.0)) {
			if (value.endsWith(unit)) return value.dropLast(unit.length).trim().toDoubleOrNull()?.times(factor)?.takeIf { it.isFinite() }
		}
		// Finite only: `NaN` or `Infinity` cannot be laid out
		return value.toDoubleOrNull()?.takeIf { it.isFinite() }
	}

	/** The first `#hex` or `rgb()` color of a value (`pickSolidColor`) */
	fun firstSolid(raw: String?): V5Rgba? {
		val match = Regex("#[0-9a-fA-F]{3,8}|rgba?\\([^)]+\\)").find(raw ?: return null) ?: return null
		return color(match.value)
	}

	/** A percentage as a fraction: `50%` is 0.5 */
	fun fraction(raw: String?): Double? {
		val value = raw?.trim() ?: return null
		if (!value.endsWith("%")) return null
		return value.dropLast(1).toDoubleOrNull()?.div(100)
	}

	/** A font weight: a number, `bold`, `normal` */
	fun weight(raw: String?): Int? = when (val value = raw?.trim()?.lowercase()) {
		null -> null
		"normal" -> 400
		"bold" -> 700
		else -> value.toDoubleOrNull()?.takeIf { it.isFinite() && it in 1.0..1000.0 }?.toInt()
	}

	/** The parts of a list split at its separators, not the ones inside parentheses */
	fun splitTopLevel(value: String, onSpaces: Boolean = false): List<String> {
		val parts = mutableListOf<String>()
		var depth = 0
		val current = StringBuilder()
		for (character in value) {
			if (character == '(') depth++
			if (character == ')') depth = max(0, depth - 1)
			val split = depth == 0 && if (onSpaces) character.isWhitespace() else character == ','
			if (split) {
				if (current.isNotBlank()) parts += current.toString().trim()
				current.clear()
			} else {
				current.append(character)
			}
		}
		if (current.isNotBlank()) parts += current.toString().trim()
		return parts
	}

	private fun inner(value: String): String {
		val open = value.indexOf('(')
		val close = value.lastIndexOf(')')
		return if (open in 0 until close) value.substring(open + 1, close) else ""
	}

	private fun linearGradient(inner: String): V5Paint? {
		val parts = splitTopLevel(inner).toMutableList()
		if (parts.isEmpty()) return null
		var angle = 180.0
		direction(parts.first())?.let {
			angle = it
			parts.removeAt(0)
		}
		val stops = gradientStops(parts)
		return if (stops.isEmpty()) null else V5Paint.Linear(angle, stops)
	}

	private fun radialGradient(inner: String): V5Paint? {
		val parts = splitTopLevel(inner).toMutableList()
		var shape = V5Radial()
		// The shape and position (`circle`, `50% 50% at 50% 50%`): not a color
		if (parts.isNotEmpty() && color(splitTopLevel(parts.first(), onSpaces = true).firstOrNull()) == null) {
			shape = V5Radial.parse(parts.removeAt(0))
		}
		val stops = gradientStops(parts)
		return if (stops.isEmpty()) null else V5Paint.Radial(shape, stops)
	}

	private fun direction(part: String): Double? {
		val value = part.trim().lowercase()
		if (value.endsWith("deg")) return value.dropLast(3).toDoubleOrNull()
		if (value.endsWith("turn")) return value.dropLast(4).toDoubleOrNull()?.times(360)
		if (value.endsWith("rad")) return value.dropLast(3).toDoubleOrNull()?.times(180 / Math.PI)
		if (!value.startsWith("to ")) return null
		return when (value.drop(3).split(" ").filter { it.isNotEmpty() }.toSet()) {
			setOf("top") -> 0.0
			setOf("right") -> 90.0
			setOf("bottom") -> 180.0
			setOf("left") -> 270.0
			setOf("top", "right") -> 45.0
			setOf("bottom", "right") -> 135.0
			setOf("bottom", "left") -> 225.0
			setOf("top", "left") -> 315.0
			else -> 180.0
		}
	}

	/** The stops, their missing positions spread like CSS: first at 0, last at 1, the others evenly between */
	private fun gradientStops(parts: List<String>): List<V5GradientStop> {
		val colors = mutableListOf<V5Rgba>()
		val locations = mutableListOf<Double?>()
		for (part in parts) {
			val tokens = splitTopLevel(part, onSpaces = true)
			val color = color(tokens.firstOrNull()) ?: continue
			val positions = tokens.drop(1).mapNotNull { fraction(it) }
			if (positions.isEmpty()) {
				colors += color
				locations += null
			} else {
				positions.take(2).forEach {
					colors += color
					locations += it
				}
			}
		}
		if (colors.isEmpty()) return emptyList()
		if (locations[0] == null) locations[0] = 0.0
		if (locations[locations.lastIndex] == null) locations[locations.lastIndex] = 1.0
		var index = 0
		while (index < locations.size) {
			if (locations[index] == null) {
				val start = index - 1
				var end = index
				while (locations[end] == null) end++
				val from = locations[start] ?: 0.0
				val to = locations[end] ?: 1.0
				for (k in index until end) locations[k] = from + (to - from) * (k - start) / (end - start)
				index = end
			}
			index++
		}
		var previous = 0.0
		return colors.indices.map { i ->
			previous = max(previous, locations[i] ?: previous)
			V5GradientStop(colors[i], previous)
		}
	}

	private fun hexColor(digits: String): V5Rgba? {
		val expanded = when (digits.length) {
			3, 4 -> digits.map { "$it$it" }.joinToString("")
			6, 8 -> digits
			else -> return null
		}
		val value = expanded.toLongOrNull(16) ?: return null
		return if (expanded.length == 8) {
			V5Rgba(
				((value shr 24) and 0xFF) / 255.0,
				((value shr 16) and 0xFF) / 255.0,
				((value shr 8) and 0xFF) / 255.0,
				(value and 0xFF) / 255.0
			)
		} else {
			V5Rgba.hex(value)
		}
	}

	/** The numbers of `rgb(…)` / `hsl(…)`, commas, spaces or a slash between them */
	private fun components(value: String): List<String> =
		inner(value).replace(",", " ").replace("/", " ").split(" ").filter { it.isNotEmpty() }

	private fun channel(token: String, scale: Double): Double? = fraction(token) ?: token.toDoubleOrNull()?.div(scale)

	private fun rgbColor(value: String): V5Rgba? {
		val parts = components(value)
		if (parts.size < 3) return null
		val r = channel(parts[0], 255.0) ?: return null
		val g = channel(parts[1], 255.0) ?: return null
		val b = channel(parts[2], 255.0) ?: return null
		val a = if (parts.size > 3) channel(parts[3], 1.0) ?: 1.0 else 1.0
		return V5Rgba(clamp(r), clamp(g), clamp(b), clamp(a))
	}

	private fun hslColor(value: String): V5Rgba? {
		val parts = components(value)
		if (parts.size < 3) return null
		val hue = parts[0].replace("deg", "").toDoubleOrNull() ?: return null
		val s = fraction(parts[1]) ?: parts[1].toDoubleOrNull()?.div(100) ?: return null
		val l = fraction(parts[2]) ?: parts[2].toDoubleOrNull()?.div(100) ?: return null
		val a = if (parts.size > 3) channel(parts[3], 1.0) ?: 1.0 else 1.0
		val c = (1 - abs(2 * l - 1)) * s
		val h = ((hue % 360) + 360) % 360 / 60
		val x = c * (1 - abs(h % 2 - 1))
		val (r, g, b) = when {
			h < 1 -> Triple(c, x, 0.0)
			h < 2 -> Triple(x, c, 0.0)
			h < 3 -> Triple(0.0, c, x)
			h < 4 -> Triple(0.0, x, c)
			h < 5 -> Triple(x, 0.0, c)
			else -> Triple(c, 0.0, x)
		}
		val m = l - c / 2
		return V5Rgba(clamp(r + m), clamp(g + m), clamp(b + m), clamp(a))
	}

	private fun clamp(value: Double) = min(max(value, 0.0), 1.0)

	private val NAMED = mapOf(
		"transparent" to V5Rgba.CLEAR,
		"white" to V5Rgba.WHITE,
		"black" to V5Rgba.BLACK,
		"red" to V5Rgba.hex(0xFF0000),
		"green" to V5Rgba.hex(0x008000),
		"blue" to V5Rgba.hex(0x0000FF),
		"yellow" to V5Rgba.hex(0xFFFF00),
		"orange" to V5Rgba.hex(0xFFA500),
		"gray" to V5Rgba.hex(0x808080),
		"grey" to V5Rgba.hex(0x808080),
		"silver" to V5Rgba.hex(0xC0C0C0),
		"gold" to V5Rgba.hex(0xFFD700),
		"navy" to V5Rgba.hex(0x000080),
		"purple" to V5Rgba.hex(0x800080),
		"pink" to V5Rgba.hex(0xFFC0CB),
		"whitesmoke" to V5Rgba.hex(0xF5F5F5)
	)
}

/** A text's look: its color, size and weight. */
internal data class V5TextStyle(val color: V5Rgba, val size: Double, val weight: Int)

/**
 * What an in-page widget 5.0.0 draws, from its config and its design, as the web's stylesheet computes it on a
 * phone (`max-width: 480px`, `hover: none`). A var the config sets wins over the design's value.
 */
internal data class V5Tokens(
	val design: String,
	val accent: V5Rgba,
	/** The button's pulses at rest; null: none */
	val pulse: V5PulseSpec?,
	val openAccent: V5Rgba,
	val surface: V5Paint,
	val openSurface: V5Paint,
	val border: V5Rgba,
	val borderWidth: Double,
	/** null: round ends (999px) */
	val radius: Double?,
	val buttonSize: Double,
	/** The icon at rest (`--ic`) */
	val iconSize: Double,
	/** The design's button, the vars over it */
	val look: V5ButtonLook,
	val openButton: V5Paint?,
	/** null: a circle */
	val buttonRadius: Double?,
	val openIcon: V5Rgba?,
	val hook: V5TextStyle,
	val sub: V5TextStyle,
	val name: V5TextStyle,
	val role: V5TextStyle,
	/** The text color, closed and open (`--ink`) */
	val ink: V5Rgba,
	val openInk: V5Rgba,
	val openMuted: V5Rgba,
	/** null: the whole width (`100%`) */
	val width: Double?,
	val scale: Double,
	val fontFamily: String,
	val toolbarSurface: V5Paint,
	val toolbarBorder: V5Rgba,
	val toolbarBorderWidth: Double,
	val toolbarIcon: V5Rgba?,
	/** The ring of the surface's color between the button and the photo (`--ekoo-cutout-width`) */
	val cutoutWidth: Double = 0.0,
	/** `--ekoo-cutout` and `--ekoo-open-cutout`: the first solid color of the surfaces */
	val cutout: V5Rgba = V5Rgba.hex(0xFAFAFA),
	val openCutout: V5Rgba = V5Rgba.hex(0xFAFAFA),
	/** The reviewer's photo next to the button (`--avatar`, 48 on a phone; at the pill's end, the button's size) */
	val avatarSize: Double = 48.0,
	/** What a phone draws of the config's free CSS */
	val effects: V5CssEffects = V5CssEffects.NONE,
	/** The button open: its shadows from the free CSS */
	val openLook: V5ButtonLook = look
) {
	/** The pill's height, the button and its room (`--h`, `--b`, `--pill-pad`) */
	val height: Double get() = max(72.0, buttonSize + borderWidth * 2)
	val pillPadding: Double get() = max(0.0, (height - borderWidth * 2 - buttonSize) / 2)
	/** The glass ring's width (`--sw`) */
	val strokeWidth: Double get() = buttonSize / 48
	val icon: V5Rgba get() = look.icon

	companion object {
		fun of(config: EkooV5Config): V5Tokens {
			fun v(key: String) = config.variable(key)
			val design = config.design
			val lightDesign = design in listOf("glass", "liquid", "glassmorphism")
			val accent = V5Css.color(v("accent")) ?: if (lightDesign) V5Rgba.hex(0xFCC32B) else V5Rgba.hex(0x1E1E1E)
			// The free CSS a phone draws: the button's shadows, border, background and icon, the surfaces
			val effects = if (config.isSticky) V5CssEffects.NONE else V5CssEffects.parse(config.css, config)
			val baseSurface = V5Css.paint(v("surface"))
				?: V5Paint.linear(180.0, V5Rgba.hex(0xFAFAFA) to 0.0, V5Rgba.hex(0xEFEFEF) to 1.0)
			val surface = effects.pill.background ?: baseSurface
			val buttonSize = V5Css.length(v("buttonSize")) ?: 56.0
			val look = V5ButtonLook.of(design, config, accent, buttonSize).withEffect(effects.button)
			val openLook = look.withEffect(V5BoxEffect(shadows = effects.buttonOpen.shadows, borderWidth = effects.buttonOpen.borderWidth))
			val iconSize = V5Css.length(v("buttonIconSize")) ?: (look.iconFraction * buttonSize)
			val ink = V5Css.color(v("hookColor")) ?: V5Rgba.hex(0x0B0B0B)
			val muted = V5Css.color(v("subColor")) ?: V5Rgba.hex(0x535353)
			val openInk = V5Css.color(v("openMainColor")) ?: ink
			val openMuted = V5Css.color(v("openSubColor")) ?: muted
			// On a phone the mobile width; 320 by default, `100%` the whole width
			val mobileWidth = v("mobileWidth")
			return V5Tokens(
				design = design,
				accent = accent,
				pulse = config.pulsePosition.takeIf { it != "none" }?.let { position ->
					val pulseColor = V5Css.color(v("pulseColor"))
					V5PulseSpec(position, config.pulseDensity, pulseColor ?: accent, pulseColor ?: if (lightDesign) accent else V5Rgba.WHITE)
				},
				openAccent = V5Css.color(v("openAccent")) ?: accent,
				surface = surface,
				openSurface = effects.surfaceOpen.background ?: effects.pillOpen.background ?: V5Css.paint(v("openSurface")) ?: baseSurface,
				border = V5Css.color(v("border")) ?: V5Rgba.hex(0xDCDCDC),
				borderWidth = V5Css.length(v("borderWidth")) ?: 1.0,
				radius = V5Css.length(v("borderRadius"))?.takeIf { it < 999 },
				buttonSize = buttonSize,
				iconSize = iconSize,
				look = look,
				openButton = effects.buttonOpen.background ?: V5Css.paint(v("openButton")),
				buttonRadius = V5Css.length(v("buttonBorderRadius")),
				openIcon = effects.buttonOpen.color ?: V5Css.color(v("openIcon")),
				hook = V5TextStyle(ink, V5Css.length(v("hookSize")) ?: 14.0, V5Css.weight(v("hookWeight")) ?: 500),
				sub = V5TextStyle(muted, V5Css.length(v("subSize")) ?: 12.0, V5Css.weight(v("subWeight")) ?: 400),
				name = V5TextStyle(openInk, V5Css.length(v("openMainSize")) ?: 13.0, V5Css.weight(v("openMainWeight")) ?: 600),
				role = V5TextStyle(openMuted, V5Css.length(v("openSubSize")) ?: 13.0, V5Css.weight(v("openSubWeight")) ?: 400),
				ink = ink,
				openInk = openInk,
				openMuted = openMuted,
				// On a phone the mobile width when one is set; else the whole width there is (the web's phone
				// default is 320, narrower than an app's screen)
				width = V5Css.length(mobileWidth),
				scale = V5Css.length(v("scale"))?.takeIf { it > 0 } ?: 1.0,
				fontFamily = v("font") ?: config.fontFamily,
				toolbarSurface = V5Css.paint(v("toolbarSurface")) ?: V5Paint.Radial(
					V5Radial.parse("50% 50% at 50% 50%"),
					listOf(
						V5GradientStop(V5Rgba(245 / 255.0, 245 / 255.0, 245 / 255.0, 0.8), 0.6683),
						V5GradientStop(V5Rgba(245 / 255.0, 245 / 255.0, 245 / 255.0, 0.68), 1.0)
					)
				),
				toolbarBorder = V5Css.color(v("toolbarBorder")) ?: V5Rgba(220 / 255.0, 220 / 255.0, 220 / 255.0, 0.85),
				toolbarBorderWidth = V5Css.length(v("toolbarBorderWidth")) ?: 1.0,
				toolbarIcon = V5Css.color(v("toolbarIcon")),
				cutoutWidth = V5Css.length(v("avatarCutoutWidth")) ?: 0.0,
				cutout = V5Css.firstSolid(v("surface")) ?: V5Rgba.hex(0xFAFAFA),
				openCutout = V5Css.firstSolid(v("openSurface")) ?: V5Css.firstSolid(v("surface")) ?: V5Rgba.hex(0xFAFAFA),
				// At the pill's end and in a compact widget, the photo is as big as the button
				avatarSize = if (config.avatarLayout == "end" || config.isCompact) buttonSize else 48.0,
				effects = effects,
				openLook = openLook
			)
		}
	}
}
