package co.ekoo.sdk.model

/**
 * The config of a widget 5.0.0, merged as its engine does (`mergeRemoteConfig`): the theme key by key,
 * `behavior`, `appearances` and `position` flattened into one set of values, `vars` and `css` replaced whole.
 * Every value is read leniently with the engine's own default (`parseConfiguration`), never the editor's: an
 * unknown key is ignored and an unknown value draws the default.
 */
internal data class EkooV5Config(
	/** The behavior, appearances and position values, flattened */
	val values: Map<String, Any?> = emptyMap(),
	val theme: Map<String, Any?> = emptyMap(),
	val vars: Map<String, Any?> = emptyMap(),
	val css: String? = null,
	/** The bubble's config (`data-ekoo-type="sticky"`): its own defaults where they differ */
	val isSticky: Boolean = false
) {
	fun merge(remote: Map<String, Any?>): EkooV5Config {
		var merged = this
		remote.objectAt("theme")?.let { merged = merged.copy(theme = merged.theme + it) }
		for (section in listOf("behavior", "appearances", "position")) {
			remote.objectAt(section)?.let { merged = merged.copy(values = merged.values + it) }
		}
		remote.objectAt("vars")?.let { merged = merged.copy(vars = it) }
		if (remote.containsKey("css")) merged = merged.copy(css = textOf(remote["css"]))
		return merged
	}

	private fun text(key: String, fallback: String) = textOf(values[key]) ?: fallback
	private fun flag(key: String, fallback: Boolean) = values[key] as? Boolean ?: fallback
	private fun oneOf(key: String, allowed: List<String>, fallback: String) =
		textOf(values[key]).takeIf { it in allowed } ?: fallback

	val alwaysOpen get() = flag("alwaysOpen", false)
	val showTranscript get() = flag("showTranscript", true)
	val showImage get() = flag("showImage", true)
	val preloadAudio get() = flag("preloadAudio", true)
	val autoplay get() = flag("autoplay", false)
	val showBars get() = flag("showBars", true)
	val showDuration get() = flag("showDuration", false)
	val showSpeed get() = flag("showSpeed", true)
	val toolbarShadow get() = flag("toolbarShadow", true) && (theme["toolbarShadow"] as? Boolean ?: true)
	val playerShadow get() = theme["playerShadow"] as? Boolean ?: true
	/** Reversed, except a compact widget */
	val isReverse get() = text("direction", "normal") == "reverse" && !isCompact
	val shortAnimation get() = text("animationDuration", "continuous") == "short"
	val closedStateMainText get() = text("closedStateMainText", "")
	val closedStateSecondaryText get() = text("closedStateSecondaryText", "")
	val backgroundImage get() = text("backgroundImage", "")

	/** `get design()`: lower-cased, glass for anything else */
	val design: String
		get() = textOf(values["design"]).orEmpty().lowercase().takeIf { it in DESIGNS } ?: "glass"

	/** `get track()`: line or wave, else the wave in page and the line in the bubble */
	val track: String
		get() = textOf(values["track"]).orEmpty().lowercase().takeIf { it == "line" || it == "wave" }
			?: if (isSticky) "line" else "wave"

	/** The bubble's corner */
	val position get() = oneOf("position", listOf("bottom-right", "bottom-left", "top-right", "top-left"), "bottom-right")

	val buttonIcon get() = oneOf("buttonIcon", listOf("headset", "play", "waves"), "headset")
	val pulsePosition get() = oneOf("pulsePosition", listOf("outside", "inside", "halo", "heartbeat", "none"), "none")
	val pulseDensity get() = oneOf("pulseDensity", listOf("light", "normal", "strong"), "normal")
	val surfaceTransition
		get() = oneOf("surfaceTransition", listOf("fade", "iris", "sweep", "wipe-up", "radial", "none"), "fade")
	/** `end`: the photo at the pill's end, not in a compact widget */
	val avatarLayout: String
		get() = oneOf("avatarLayout", listOf("overlap", "inline", "overlay", "end"), "overlap")
			.let { if (it == "end" && isCompact) "overlap" else it }
	val avatarVisibility get() = oneOf("avatarVisibility", listOf("open", "hover", "always"), "open")
	/**
	 * Not in the backoffice: where the options go on a phone. `stacked` (the default, chosen over the web's chevron in
	 * a test with sales): no toolbar, the speed and the transcript one above the other in the pill, always at hand.
	 * `before`: the web's chevron before the end photo, opening the toolbar; `after`: that chevron after the photo, at
	 * the pill's very end (reversed or without an end photo, as `before`).
	 */
	val actionsLayout get() = oneOf("actionsLayout", listOf("stacked", "before", "after"), "stacked")
	val playerLayout get() = oneOf("playerLayout", listOf("stacked", "inline", "compact"), "stacked")
	/** The in-page widget as a button and its hook only: no player, no options */
	val isCompact get() = !isSticky && playerLayout == "compact"

	/**
	 * A config saved with the `island` layout, since dropped: drawn as `compact`, its accent the open accent (else its
	 * hook color), without a whole-width pill, its button 26 by default, as the engine does
	 */
	fun normalizedIsland(): EkooV5Config {
		if (textOf(values["playerLayout"]) != "island") return this
		val vars = vars.toMutableMap()
		val openAccent = textOf(vars["openAccent"])
		val hookColor = textOf(vars["hookColor"])
		if (!openAccent.isNullOrEmpty()) {
			vars["accent"] = openAccent
			vars.remove("openAccent")
		} else if (!hookColor.isNullOrEmpty()) {
			vars["accent"] = hookColor
		}
		if (textOf(vars["width"]) == "100%") vars.remove("width")
		if (textOf(vars["mobileWidth"]) == "100%") vars.remove("mobileWidth")
		if (textOf(vars["buttonSize"]).isNullOrEmpty()) vars["buttonSize"] = "26px"
		return copy(values = values + ("playerLayout" to "compact"), vars = vars)
	}

	val fontFamily get() = textOf(theme["fontFamily"]).orEmpty()
	val starsColor get() = textOf(theme["starsColor"]) ?: "#FFCD4D"

	/** A var as the engine sets it: skipped when empty */
	fun variable(key: String): String? = textOf(vars[key])?.takeIf { it.isNotEmpty() }

	companion object {
		/** Widget 5.0.0's `V5_SPEEDS` */
		val SPEEDS = listOf(1f, 1.25f, 1.5f, 1.75f, 2f)

		val DESIGNS = listOf("glass", "reflet", "flat", "liquid", "glossy", "satin", "matte", "glassmorphism")

		/**
		 * The v5 config types an in-page widget reads, first that has a config: in page with its bubble (the pair
		 * holds the in-page player too), then in page alone. The web's untyped tag order without the bubble alone,
		 * which this SDK does not draw yet.
		 */
		val IN_PAGE_CONFIG_TYPES = listOf("standalone-sticky", "standalone")

		fun configType(configs: Map<String, Any?>?): String =
			IN_PAGE_CONFIG_TYPES.firstOrNull { !configs?.objectAt(it).isNullOrEmpty() } ?: "standalone"

		fun resolve(configs: Map<String, Any?>?, variation: ExperimentVariationDto?, sticky: Boolean = false): EkooV5Config {
			// The bubble reads its own type (`pickRemoteConfig`: `sticky`), in page the first that has a config
			val configType = if (sticky) "sticky" else configType(configs)
			var config = EkooV5Config(isSticky = sticky)
			configs?.objectAt(configType)?.takeIf { it.isNotEmpty() }?.let { config = config.merge(it) }
			// A variation replaces the config of the type it names only (any type when it names none)
			val override = variation?.rawConfig
			if (variation?.widgetConfigId != null && override != null &&
				(variation.configType == null || variation.configType == configType)
			) {
				config = config.merge(override)
			}
			return config.normalizedIsland()
		}

		/** The value as the web reads it in a template: a number or a boolean becomes its text. */
		fun textOf(value: Any?): String? = when (value) {
			is String -> value
			is Double -> if (value % 1.0 == 0.0 && kotlin.math.abs(value) < 1e15) value.toLong().toString() else value.toString()
			is Number -> value.toString()
			is Boolean -> value.toString()
			else -> null
		}

		@Suppress("UNCHECKED_CAST")
		private fun Map<String, Any?>.objectAt(key: String): Map<String, Any?>? = this[key] as? Map<String, Any?>
	}
}
