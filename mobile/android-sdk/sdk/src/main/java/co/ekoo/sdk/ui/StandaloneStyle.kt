package co.ekoo.sdk.ui

import co.ekoo.sdk.model.WidgetRemoteConfigDto

internal data class EkooStandaloneTheme(
	val fontFamily: String,
	val backgroundOutside: String,
	val backgroundInside: String,
	val iconColor: String,
	val openStateTextColor: String,
	val closedStateTextColor: String,
	val borderColor: String,
	val borderWidth: Double,
	val closedStateMainTextSize: Double,
	val closedStateMainTextWeight: Int,
	val closedStateSecondaryTextSize: Double,
	val closedStateSecondaryTextWeight: Int,
	val playerShadow: Boolean,
	val starsColor: String
) {
	companion object {
		val default = EkooStandaloneTheme(
			fontFamily = "Arial",
			backgroundOutside = "#ffa300",
			backgroundInside = "#fcb818e4",
			iconColor = "#000000",
			openStateTextColor = "#262626",
			closedStateTextColor = "#262626",
			borderColor = "#000000",
			borderWidth = 0.0,
			closedStateMainTextSize = 14.0,
			closedStateMainTextWeight = 600,
			closedStateSecondaryTextSize = 12.0,
			closedStateSecondaryTextWeight = 400,
			playerShadow = true,
			starsColor = "#FFCD4D"
		)
	}
}

internal data class EkooStandaloneBehavior(
	val icon: String,
	val chevron: String?,
	val animation: String,
	val direction: String,
	val showImage: Boolean,
	val alwaysOpen: Boolean,
	val iconListen: Boolean,
	val showTranscript: Boolean,
	val animationDuration: String,
	val closedStateDisplayChevron: Boolean,
	val autoplay: Boolean,
	val notFullyClickable: Boolean,
	/** The audio is prepared before a play (its duration read), like the web's `preload="metadata"`; off, only on play. */
	val preloadAudio: Boolean = true
) {
	companion object {
		val default = EkooStandaloneBehavior(
			icon = "icon-headphones-one",
			chevron = null,
			animation = "pulse",
			direction = "normal",
			showImage = true,
			alwaysOpen = false,
			iconListen = false,
			showTranscript = false,
			animationDuration = "continuous",
			closedStateDisplayChevron = true,
			autoplay = false,
			notFullyClickable = false
		)
	}
}

internal data class EkooStandalonePosition(val scale: Double) {
	companion object {
		val default = EkooStandalonePosition(scale = 1.0)
	}
}

internal data class EkooStandaloneAppearances(
	val backgroundImage: String?,
	val closedStateMainText: String,
	val closedStateSecondaryText: String,
	val progressBackground: String? = null
) {
	/** Widget 4.0.0: any non-empty `progressBackground` draws the built-in waveform. */
	val showsWaveform: Boolean get() = !progressBackground.isNullOrBlank()

	companion object {
		val default = EkooStandaloneAppearances(
			backgroundImage = null,
			closedStateMainText = "",
			closedStateSecondaryText = ""
		)
	}
}

/** Values of the custom CSS: `--ekoo-progress-active`, `--ekoo-progress-inactive`, `--ekoo-waveform-height`. */
internal data class EkooStandaloneCssOverrides(
	val progressWidth: Double?,
	val progressActive: String? = null,
	val progressInactive: String? = null,
	val waveformHeight: Double? = null
) {
	companion object {
		val empty = EkooStandaloneCssOverrides(progressWidth = null)
	}
}

internal data class EkooStandaloneStyleContext(
	val theme: EkooStandaloneTheme,
	val behavior: EkooStandaloneBehavior,
	val position: EkooStandalonePosition,
	val appearances: EkooStandaloneAppearances,
	val cssOverrides: EkooStandaloneCssOverrides
) {
	companion object {
		val default = EkooStandaloneStyleContext(
			theme = EkooStandaloneTheme.default,
			behavior = EkooStandaloneBehavior.default,
			position = EkooStandalonePosition.default,
			appearances = EkooStandaloneAppearances.default,
			cssOverrides = EkooStandaloneCssOverrides.empty
		)

		fun resolve(
			base: WidgetRemoteConfigDto?,
			variation: WidgetRemoteConfigDto?
		): EkooStandaloneStyleContext {
			var theme = EkooStandaloneTheme.default
			var behavior = EkooStandaloneBehavior.default
			var position = EkooStandalonePosition.default
			var appearances = EkooStandaloneAppearances.default
			var cssOverrides = EkooStandaloneCssOverrides.empty

			for (config in listOf(base, variation)) {
				config ?: continue

				config.theme?.let { src ->
					theme = theme.copy(
						fontFamily = src.fontFamily ?: theme.fontFamily,
						backgroundOutside = src.backgroundOutside ?: theme.backgroundOutside,
						backgroundInside = src.backgroundInside ?: theme.backgroundInside,
						iconColor = src.iconColor ?: theme.iconColor,
						openStateTextColor = src.openStateTextColor ?: theme.openStateTextColor,
						closedStateTextColor = src.closedStateTextColor ?: theme.closedStateTextColor,
						borderColor = src.borderColor ?: theme.borderColor,
						borderWidth = parsePixels(src.borderWidth) ?: theme.borderWidth,
						closedStateMainTextSize = parsePixels(src.closedStateMainTextSize) ?: theme.closedStateMainTextSize,
						closedStateMainTextWeight = src.closedStateMainTextWeight ?: theme.closedStateMainTextWeight,
						closedStateSecondaryTextSize = parsePixels(src.closedStateSecondaryTextSize) ?: theme.closedStateSecondaryTextSize,
						closedStateSecondaryTextWeight = src.closedStateSecondaryTextWeight ?: theme.closedStateSecondaryTextWeight,
						playerShadow = src.playerShadow ?: theme.playerShadow,
						starsColor = src.starsColor ?: theme.starsColor
					)
				}

				config.behavior?.let { src ->
					behavior = behavior.copy(
						icon = src.icon ?: behavior.icon,
						chevron = src.chevron ?: behavior.chevron,
						animation = src.animation ?: behavior.animation,
						direction = src.direction ?: behavior.direction,
						showImage = src.showImage ?: behavior.showImage,
						alwaysOpen = src.alwaysOpen ?: behavior.alwaysOpen,
						iconListen = src.iconListen ?: behavior.iconListen,
						showTranscript = src.showTranscript ?: behavior.showTranscript,
						animationDuration = src.animationDuration ?: behavior.animationDuration,
						closedStateDisplayChevron = src.closedStateDisplayChevron ?: behavior.closedStateDisplayChevron,
						autoplay = src.autoplay ?: behavior.autoplay,
						notFullyClickable = src.notFullyClickable ?: behavior.notFullyClickable,
						preloadAudio = src.preloadAudio ?: behavior.preloadAudio
					)
				}

				config.position?.let { src ->
					position = position.copy(scale = src.scale ?: position.scale)
				}

				config.appearances?.let { src ->
					appearances = appearances.copy(
						backgroundImage = src.backgroundImage ?: appearances.backgroundImage,
						closedStateMainText = src.closedStateMainText ?: appearances.closedStateMainText,
						closedStateSecondaryText = src.closedStateSecondaryText ?: appearances.closedStateSecondaryText,
						progressBackground = src.progressBackground ?: appearances.progressBackground
					)
				}

				config.css?.let { css ->
					cssOverrides = cssOverrides.copy(
						progressWidth = parseProgressWidth(css) ?: cssOverrides.progressWidth,
						progressActive = parseCssVariable("--ekoo-progress-active", css) ?: cssOverrides.progressActive,
						progressInactive = parseCssVariable("--ekoo-progress-inactive", css) ?: cssOverrides.progressInactive,
						waveformHeight = parsePixels(parseCssVariable("--ekoo-waveform-height", css))
							?: cssOverrides.waveformHeight
					)
				}
			}

			return EkooStandaloneStyleContext(theme, behavior, position, appearances, cssOverrides)
		}
	}
}

private fun parsePixels(value: String?): Double? {
	val v = value?.trim()?.removeSuffix("px") ?: return null
	return v.toDoubleOrNull()
}

private fun parseProgressWidth(css: String): Double? {
	val regex = Regex(
		"""\.ekoo-slidecontainer-range\s*\{[^}]*width:\s*([0-9]+)px""",
		setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
	)
	return regex.find(css)?.groupValues?.getOrNull(1)?.toDoubleOrNull()
}

/** Value of a CSS custom property declared in the custom CSS (`--name: value;`), last one wins. */
internal fun parseCssVariable(name: String, css: String): String? {
	val regex = Regex(Regex.escape(name) + """\s*:\s*([^;}!]+)""", RegexOption.IGNORE_CASE)
	return regex.findAll(css).lastOrNull()?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() }
}
