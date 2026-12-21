package co.ekoo.sdk.ui

import co.ekoo.sdk.model.EkooV5Config
import kotlin.math.max

/** A text's free-CSS look: `text-transform`, `letter-spacing`, `font-weight`, `font-family`, `font-size`. */
internal data class V5TextEffect(
	val uppercase: Boolean? = null,
	/** In em */
	val letterSpacing: Double? = null,
	/** In dp */
	val letterSpacingPx: Double? = null,
	val weight: Int? = null,
	/** A CSS family list (`ui-monospace, Menlo, monospace`) */
	val fontFamily: String? = null,
	val size: Double? = null
) {
	/** The tracking at a font size, in dp */
	fun tracking(size: Double) = (letterSpacing ?: 0.0) * size + (letterSpacingPx ?: 0.0)

	fun text(value: String) = if (uppercase == true) value.uppercase() else value

	fun merge(other: V5TextEffect) = V5TextEffect(
		uppercase = other.uppercase ?: uppercase,
		letterSpacing = if (other.letterSpacing != null || other.letterSpacingPx != null) other.letterSpacing else letterSpacing,
		letterSpacingPx = if (other.letterSpacing != null || other.letterSpacingPx != null) other.letterSpacingPx else letterSpacingPx,
		weight = other.weight ?: weight,
		fontFamily = other.fontFamily ?: fontFamily,
		size = other.size ?: size
	)
}

/**
 * A box's free-CSS look: its shadows, background, border, the icon's color, a lift or a scale, and the background's
 * size and position (a gradient wider than the box, slid along it).
 */
internal data class V5BoxEffect(
	/** The outer shadows (`box-shadow`, its inset ones left out); empty: `none` */
	val shadows: List<V5Shadow>? = null,
	val background: V5Paint? = null,
	val border: V5Rgba? = null,
	val borderWidth: Double? = null,
	/** `color`: the button's icon */
	val color: V5Rgba? = null,
	val translateY: Double? = null,
	val scale: Double? = null,
	/** `background-size`'s width, as a fraction of the box */
	val backgroundSize: Double? = null,
	/** `background-position`'s x, 0 to 1 */
	val backgroundPosition: Double? = null
) {
	fun merge(other: V5BoxEffect) = V5BoxEffect(
		shadows = other.shadows ?: shadows,
		background = other.background ?: background,
		border = other.border ?: border,
		borderWidth = other.borderWidth ?: borderWidth,
		color = other.color ?: color,
		translateY = other.translateY ?: translateY,
		scale = other.scale ?: scale,
		backgroundSize = other.backgroundSize ?: backgroundSize,
		backgroundPosition = other.backgroundPosition ?: backgroundPosition
	)
}

/**
 * The free CSS of a v5 config (`css`), read for what a phone can draw of it: the hook's texts, the times, the pill and
 * the button, at rest and open (`.is-open`). Hover, focus and press rules are left out (a phone does not hover), and
 * anything else it does not know. Later rules win, as in a style sheet.
 */
internal data class V5CssEffects(
	val hookMain: V5TextEffect = V5TextEffect(),
	val hookSub: V5TextEffect = V5TextEffect(),
	/** `.ekoo-hook-time` and `.ekoo-time` */
	val time: V5TextEffect = V5TextEffect(),
	val pill: V5BoxEffect = V5BoxEffect(),
	val pillOpen: V5BoxEffect = V5BoxEffect(),
	/** `.ekoo-pill::before`: the open surface */
	val surface: V5BoxEffect = V5BoxEffect(),
	val surfaceOpen: V5BoxEffect = V5BoxEffect(),
	val button: V5BoxEffect = V5BoxEffect(),
	val buttonOpen: V5BoxEffect = V5BoxEffect()
) {
	/** The pill's look at rest, or open: the open rules over the rest ones */
	fun pill(open: Boolean) = if (open) pill.merge(pillOpen) else pill
	fun surface(open: Boolean) = if (open) surface.merge(surfaceOpen) else surface
	fun button(open: Boolean) = if (open) button.merge(buttonOpen) else button

	/** The hook's time: in the secondary line (`.ekoo-hook-sub`), its own rule over that line's */
	val hookTime: V5TextEffect get() = hookSub.copy(weight = null).merge(time)

	companion object {
		val NONE = V5CssEffects()

		/** The engine's CSS variables (`V5_VARS`), by name */
		private val VARIABLES = mapOf(
			"--ekoo-accent-color" to "accent", "--ekoo-open-accent" to "openAccent", "--ekoo-pulse-color" to "pulseColor",
			"--ekoo-surface" to "surface", "--ekoo-open-surface" to "openSurface", "--ekoo-border" to "border",
			"--ekoo-border-width" to "borderWidth", "--ekoo-radius" to "borderRadius", "--ekoo-button" to "button",
			"--ekoo-open-button" to "openButton", "--ekoo-button-border" to "buttonBorder",
			"--ekoo-button-border-width" to "buttonBorderWidth", "--ekoo-button-radius" to "buttonBorderRadius",
			"--ekoo-icon" to "icon", "--ekoo-open-icon" to "openIcon", "--ekoo-hook-color" to "hookColor",
			"--ekoo-sub-color" to "subColor", "--ekoo-open-main-color" to "openMainColor", "--ekoo-open-sub-color" to "openSubColor"
		)

		private val RULE = Regex("([^{}]+)\\{([^{}]*)\\}")
		private val COMMENT = Regex("/\\*[\\s\\S]*?\\*/")
		private val SKIPPED = listOf(":hover", "data-ekoo-hovered", ":active", ":focus", ":not(.is-open)", "sticky")

		fun parse(css: String?, config: EkooV5Config): V5CssEffects {
			if (css.isNullOrEmpty()) return NONE
			val resolve = { name: String -> VARIABLES[name]?.let { config.variable(it) } }
			var effects = V5CssEffects()
			for (match in RULE.findAll(css.replace(COMMENT, ""))) {
				val declarations = declarations(match.groupValues[2], resolve)
				for (selector in expand(match.groupValues[1])) {
					effects = effects.apply(selector, declarations)
				}
			}
			return effects
		}

		private fun V5CssEffects.apply(selector: String, declarations: List<Pair<String, String>>): V5CssEffects {
			val lower = selector.lowercase()
			// A phone does not hover; a press, a focus or a closed-only rule is not drawn
			if (SKIPPED.any { lower.contains(it) }) return this
			val open = lower.contains(".is-open")
			return when {
				lower.endsWith(".ekoo-pill::before") -> box(declarations).let { if (open) copy(surfaceOpen = surfaceOpen.merge(it)) else copy(surface = surface.merge(it)) }
				lower.endsWith(".ekoo-pill") -> box(declarations).let { if (open) copy(pillOpen = pillOpen.merge(it)) else copy(pill = pill.merge(it)) }
				lower.endsWith(".ekoo-widget-container-picture-button") ->
					box(declarations).let { if (open) copy(buttonOpen = buttonOpen.merge(it)) else copy(button = button.merge(it)) }
				open -> this
				lower.endsWith(".ekoo-hook-main") -> copy(hookMain = hookMain.merge(text(declarations)))
				lower.endsWith(".ekoo-hook-sub") -> copy(hookSub = hookSub.merge(text(declarations)))
				lower.endsWith(".ekoo-hook-time") || lower.endsWith(".ekoo-time") -> copy(time = time.merge(text(declarations)))
				else -> this
			}
		}

		/** A selector list as its selectors, each `:is(a, b)` spread: `:is(.a, .b) .c` is `.a .c` and `.b .c` */
		fun expand(list: String): List<String> = V5Css.splitTopLevel(list).flatMap { part ->
			val selector = part.trim()
			val start = selector.indexOf(":is(")
			val end = if (start >= 0) closingParenthesis(selector, start + 4) else -1
			if (start < 0 || end < 0) {
				if (selector.isEmpty()) emptyList() else listOf(selector)
			} else {
				val prefix = selector.substring(0, start)
				val suffix = selector.substring(end + 1)
				V5Css.splitTopLevel(selector.substring(start + 4, end)).flatMap { expand(prefix + it.trim() + suffix) }
			}
		}

		private fun closingParenthesis(value: String, from: Int): Int {
			var depth = 1
			for (index in from until value.length) {
				when (value[index]) {
					'(' -> depth++
					')' -> {
						depth--
						if (depth == 0) return index
					}
				}
			}
			return -1
		}

		/** `property: value` pairs, lower-cased properties, `!important` dropped, `var()` resolved */
		fun declarations(body: String, resolve: (String) -> String?): List<Pair<String, String>> {
			val parts = mutableListOf<String>()
			var depth = 0
			val current = StringBuilder()
			for (character in body) {
				if (character == '(') depth++
				if (character == ')') depth = max(0, depth - 1)
				if (character == ';' && depth == 0) {
					parts += current.toString()
					current.clear()
				} else {
					current.append(character)
				}
			}
			parts += current.toString()
			return parts.mapNotNull { declaration ->
				val colon = declaration.indexOf(':')
				if (colon < 0) return@mapNotNull null
				val property = declaration.substring(0, colon).trim().lowercase()
				val value = declaration.substring(colon + 1).replace("!important", "").trim()
				if (property.isEmpty()) null else property to resolveVariables(value, resolve)
			}
		}

		/** `var(--name, fallback)` as the var's value, else its fallback */
		fun resolveVariables(value: String, resolve: (String) -> String?): String {
			var result = value
			repeat(16) {
				val start = result.indexOf("var(")
				if (start < 0) return result
				val end = closingParenthesis(result, start + 4)
				if (end < 0) return result
				val parts = V5Css.splitTopLevel(result.substring(start + 4, end))
				val name = parts.firstOrNull()?.trim().orEmpty()
				val fallback = parts.drop(1).joinToString(",").trim()
				result = result.substring(0, start) + (resolve(name) ?: fallback) + result.substring(end + 1)
			}
			return result
		}

		private fun text(declarations: List<Pair<String, String>>): V5TextEffect {
			var effect = V5TextEffect()
			for ((property, value) in declarations) {
				val lower = value.lowercase()
				effect = when (property) {
					"text-transform" -> effect.copy(uppercase = lower == "uppercase")
					"letter-spacing" -> when {
						lower.endsWith("em") && !lower.endsWith("rem") ->
							lower.dropLast(2).trim().toDoubleOrNull()?.takeIf { it.isFinite() }
								?.let { effect.copy(letterSpacing = it, letterSpacingPx = null) } ?: effect
						lower == "normal" -> effect.copy(letterSpacing = 0.0, letterSpacingPx = null)
						else -> V5Css.length(lower)?.let { effect.copy(letterSpacingPx = it, letterSpacing = null) } ?: effect
					}
					"font-weight" -> effect.copy(weight = V5Css.weight(lower) ?: effect.weight)
					"font-family" -> effect.copy(fontFamily = value)
					"font-size" -> effect.copy(size = V5Css.length(lower) ?: effect.size)
					else -> effect
				}
			}
			return effect
		}

		private fun box(declarations: List<Pair<String, String>>): V5BoxEffect {
			var effect = V5BoxEffect()
			for ((property, value) in declarations) {
				val lower = value.lowercase()
				effect = when (property) {
					"box-shadow" -> effect.copy(shadows = shadows(value))
					"background", "background-color", "background-image" -> paint(value)?.let { effect.copy(background = it) } ?: effect
					"border-color" -> effect.copy(border = color(value) ?: effect.border)
					"border-width" -> effect.copy(borderWidth = V5Css.length(lower) ?: effect.borderWidth)
					"border" -> if (lower == "none" || lower == "0") effect.copy(borderWidth = 0.0) else effect
					"color" -> effect.copy(color = color(value) ?: effect.color)
					"transform" -> transform(lower, effect)
					"background-size" -> lower.split(' ').firstOrNull()?.let { V5Css.fraction(it) }?.let { effect.copy(backgroundSize = it) } ?: effect
					"background-position" -> lower.split(' ').firstOrNull()?.let { word ->
						(mapOf("left" to 0.0, "center" to 0.5, "right" to 1.0)[word] ?: V5Css.fraction(word))?.let { effect.copy(backgroundPosition = it) }
					} ?: effect
					else -> effect
				}
			}
			return effect
		}

		private fun transform(value: String, effect: V5BoxEffect): V5BoxEffect {
			if (value == "none") return effect.copy(translateY = 0.0, scale = 1.0)
			var result = effect
			Regex("translatey\\(([^)]*)\\)").find(value)?.let { match ->
				V5Css.length(match.groupValues[1])?.let { result = result.copy(translateY = it) }
			}
			Regex("scale\\(([^)]*)\\)").find(value)?.let { match ->
				match.groupValues[1].trim().toDoubleOrNull()?.takeIf { it.isFinite() && it > 0 }?.let { result = result.copy(scale = it) }
			}
			return result
		}

		/** A color, or `color-mix(in srgb, <color> <k>%, <color>)` */
		fun color(raw: String): V5Rgba? {
			val value = raw.trim()
			if (!value.lowercase().startsWith("color-mix(")) return V5Css.color(value)
			val open = value.indexOf('(')
			if (!value.endsWith(")")) return null
			val parts = V5Css.splitTopLevel(value.substring(open + 1, value.length - 1))
			if (parts.size != 3) return null
			fun side(part: String): Pair<V5Rgba, Double?>? {
				val words = V5Css.splitTopLevel(part.trim(), onSpaces = true)
				val color = words.firstOrNull()?.let { color(it) } ?: return null
				return color to words.getOrNull(1)?.let { V5Css.fraction(it) }
			}
			val a = side(parts[1]) ?: return null
			val b = side(parts[2]) ?: return null
			val k = a.second ?: b.second?.let { 1 - it } ?: 0.5
			// Mixed with transparent: the color at k, as CSS premultiplies it
			if (b.first.a == 0.0) return a.first.opacity(k)
			if (a.first.a == 0.0) return b.first.opacity(1 - k)
			return a.first.mix(b.first, 1 - k)
		}

		private fun paint(raw: String): V5Paint? = color(raw)?.let { V5Paint.Solid(it) } ?: V5Css.paint(raw)

		/** The outer shadows of a `box-shadow` list: `none` is none; inset ones are not drawn here */
		fun shadows(raw: String): List<V5Shadow>? {
			val value = raw.trim()
			if (value.lowercase() == "none") return emptyList()
			val result = mutableListOf<V5Shadow>()
			for (part in V5Css.splitTopLevel(value)) {
				val words = V5Css.splitTopLevel(part.trim(), onSpaces = true)
				if (words.any { it.lowercase() == "inset" }) continue
				val lengths = mutableListOf<Double>()
				var shadowColor: V5Rgba? = null
				for (word in words) {
					val length = V5Css.length(word)
					if (length != null) lengths += length else color(word)?.let { shadowColor = it }
				}
				if (lengths.size < 2) return null
				result += V5Shadow(
					color = shadowColor ?: V5Rgba(0.0, 0.0, 0.0),
					blur = if (lengths.size > 2) max(0.0, lengths[2]) else 0.0,
					y = lengths[1],
					spread = if (lengths.size > 3) lengths[3] else 0.0
				)
			}
			return result
		}
	}
}

/** The look with the free CSS's shadows, border, icon color and background over it */
internal fun V5ButtonLook.withEffect(effect: V5BoxEffect): V5ButtonLook = copy(
	shadows = effect.shadows ?: shadows,
	idleShadows = if (effect.shadows != null) null else idleShadows,
	border = if (effect.borderWidth == 0.0) null else border,
	icon = effect.color ?: icon,
	layers = effect.background?.let { listOf(V5Layer(it)) } ?: layers
)
