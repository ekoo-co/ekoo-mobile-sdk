import Foundation

struct EkooStandaloneTheme: Equatable, Sendable {
	var fontFamily: String
	var backgroundOutside: String
	var backgroundInside: String
	var iconColor: String
	var openStateTextColor: String
	var closedStateTextColor: String
	var borderColor: String
	var borderWidth: Double
	var closedStateMainTextSize: Double
	var closedStateMainTextWeight: Int
	var closedStateSecondaryTextSize: Double
	var closedStateSecondaryTextWeight: Int
	var playerShadow: Bool
	var starsColor: String

	static let `default` = EkooStandaloneTheme(
		fontFamily: "Arial",
		backgroundOutside: "#ffa300",
		backgroundInside: "#fcb818e4",
		iconColor: "#000000",
		openStateTextColor: "#262626",
		closedStateTextColor: "#262626",
		borderColor: "#000000",
		borderWidth: 0,
		closedStateMainTextSize: 14,
		closedStateMainTextWeight: 600,
		closedStateSecondaryTextSize: 12,
		closedStateSecondaryTextWeight: 400,
		playerShadow: true,
		starsColor: "#FFCD4D"
	)
}

struct EkooStandaloneBehavior: Equatable, Sendable {
	var icon: String
	var chevron: String?
	var animation: String
	var direction: String
	var showImage: Bool
	var alwaysOpen: Bool
	var iconListen: Bool
	var showTranscript: Bool
	var animationDuration: String
	var closedStateDisplayChevron: Bool
	var autoplay: Bool
	var notFullyClickable: Bool
	/// The audio is prepared before a play (its duration read), like the web's `preload="metadata"`; off, only on play.
	var preloadAudio: Bool = true

	static let `default` = EkooStandaloneBehavior(
		icon: "icon-headphones-one",
		chevron: nil,
		animation: "pulse",
		direction: "normal",
		showImage: true,
		alwaysOpen: false,
		iconListen: false,
		showTranscript: false,
		animationDuration: "continuous",
		closedStateDisplayChevron: true,
		autoplay: false,
		notFullyClickable: false
	)
}

struct EkooStandalonePosition: Equatable, Sendable {
	var scale: Double

	static let `default` = EkooStandalonePosition(scale: 1)
}

struct EkooStandaloneAppearances: Equatable, Sendable {
	var backgroundImage: String?
	var closedStateMainText: String
	var closedStateSecondaryText: String
	var progressBackground: String?

	/// Widget 4.0.0: any non-empty `progressBackground` draws the built-in waveform.
	var showsWaveform: Bool {
		!(progressBackground ?? "").trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
	}

	static let `default` = EkooStandaloneAppearances(
		backgroundImage: nil,
		closedStateMainText: "",
		closedStateSecondaryText: "",
		progressBackground: nil
	)
}

struct EkooStandaloneCssOverrides: Equatable, Sendable {
	var progressWidth: Double?
	/// `--ekoo-progress-active` / `--ekoo-progress-inactive` / `--ekoo-waveform-height` of the custom CSS.
	var progressActive: String?
	var progressInactive: String?
	var waveformHeight: Double?

	static let empty = EkooStandaloneCssOverrides(
		progressWidth: nil,
		progressActive: nil,
		progressInactive: nil,
		waveformHeight: nil
	)
}

struct EkooStandaloneStyleContext: Equatable, Sendable {
	var theme: EkooStandaloneTheme
	var behavior: EkooStandaloneBehavior
	var position: EkooStandalonePosition
	var appearances: EkooStandaloneAppearances
	var cssOverrides: EkooStandaloneCssOverrides

	static let `default` = EkooStandaloneStyleContext(
		theme: .default,
		behavior: .default,
		position: .default,
		appearances: .default,
		cssOverrides: .empty
	)

	static func resolve(base: WidgetRemoteConfigDTO?, variation: WidgetRemoteConfigDTO?) -> EkooStandaloneStyleContext {
		var theme = EkooStandaloneTheme.default
		var behavior = EkooStandaloneBehavior.default
		var position = EkooStandalonePosition.default
		var appearances = EkooStandaloneAppearances.default
		var cssOverrides = EkooStandaloneCssOverrides.empty

		for config in [base, variation] {
			guard let config else { continue }

			if let source = config.theme {
				theme.fontFamily = source.fontFamily ?? theme.fontFamily
				theme.backgroundOutside = source.backgroundOutside ?? theme.backgroundOutside
				theme.backgroundInside = source.backgroundInside ?? theme.backgroundInside
				theme.iconColor = source.iconColor ?? theme.iconColor
				theme.openStateTextColor = source.openStateTextColor ?? theme.openStateTextColor
				theme.closedStateTextColor = source.closedStateTextColor ?? theme.closedStateTextColor
				theme.borderColor = source.borderColor ?? theme.borderColor
				theme.borderWidth = parsePixels(source.borderWidth) ?? theme.borderWidth
				theme.closedStateMainTextSize = parsePixels(source.closedStateMainTextSize) ?? theme.closedStateMainTextSize
				theme.closedStateMainTextWeight = source.closedStateMainTextWeight ?? theme.closedStateMainTextWeight
				theme.closedStateSecondaryTextSize = parsePixels(source.closedStateSecondaryTextSize) ?? theme.closedStateSecondaryTextSize
				theme.closedStateSecondaryTextWeight = source.closedStateSecondaryTextWeight ?? theme.closedStateSecondaryTextWeight
				theme.playerShadow = source.playerShadow ?? theme.playerShadow
				theme.starsColor = source.starsColor ?? theme.starsColor
			}

			if let source = config.behavior {
				behavior.icon = source.icon ?? behavior.icon
				behavior.chevron = source.chevron ?? behavior.chevron
				behavior.animation = source.animation ?? behavior.animation
				behavior.direction = source.direction ?? behavior.direction
				behavior.showImage = source.showImage ?? behavior.showImage
				behavior.alwaysOpen = source.alwaysOpen ?? behavior.alwaysOpen
				behavior.iconListen = source.iconListen ?? behavior.iconListen
				behavior.showTranscript = source.showTranscript ?? behavior.showTranscript
				behavior.animationDuration = source.animationDuration ?? behavior.animationDuration
				behavior.closedStateDisplayChevron = source.closedStateDisplayChevron ?? behavior.closedStateDisplayChevron
				behavior.autoplay = source.autoplay ?? behavior.autoplay
				behavior.notFullyClickable = source.notFullyClickable ?? behavior.notFullyClickable
				behavior.preloadAudio = source.preloadAudio ?? behavior.preloadAudio
			}

			if let source = config.position {
				position.scale = source.scale ?? position.scale
			}

			if let source = config.appearances {
				appearances.backgroundImage = source.backgroundImage ?? appearances.backgroundImage
				appearances.closedStateMainText = source.closedStateMainText ?? appearances.closedStateMainText
				appearances.closedStateSecondaryText = source.closedStateSecondaryText ?? appearances.closedStateSecondaryText
				appearances.progressBackground = source.progressBackground ?? appearances.progressBackground
			}

			if let css = config.css {
				cssOverrides.progressWidth = parseProgressWidth(from: css) ?? cssOverrides.progressWidth
				cssOverrides.progressActive = parseCssVariable("--ekoo-progress-active", from: css) ?? cssOverrides.progressActive
				cssOverrides.progressInactive = parseCssVariable("--ekoo-progress-inactive", from: css) ?? cssOverrides.progressInactive
				cssOverrides.waveformHeight = parsePixels(parseCssVariable("--ekoo-waveform-height", from: css)) ?? cssOverrides.waveformHeight
			}
		}

		return EkooStandaloneStyleContext(
			theme: theme,
			behavior: behavior,
			position: position,
			appearances: appearances,
			cssOverrides: cssOverrides
		)
	}
}

private func parsePixels(_ value: String?) -> Double? {
	guard let value else { return nil }
	let normalized = value
		.trimmingCharacters(in: .whitespacesAndNewlines)
		.replacingOccurrences(of: "px", with: "")
	return Double(normalized)
}

private func parseProgressWidth(from css: String) -> Double? {
	let pattern = #"\.ekoo-slidecontainer-range\s*\{[^}]*width:\s*([0-9]+)px"#
	guard let regex = try? NSRegularExpression(pattern: pattern, options: [.caseInsensitive, .dotMatchesLineSeparators]) else {
		return nil
	}

	let range = NSRange(css.startIndex..<css.endIndex, in: css)
	guard
		let match = regex.firstMatch(in: css, options: [], range: range),
		let valueRange = Range(match.range(at: 1), in: css)
	else {
		return nil
	}

	return Double(css[valueRange])
}

/// Value of a CSS custom property declared in the custom CSS (`--name: value;`), last one wins.
func parseCssVariable(_ name: String, from css: String) -> String? {
	let pattern = NSRegularExpression.escapedPattern(for: name) + #"\s*:\s*([^;}!]+)"#
	guard let regex = try? NSRegularExpression(pattern: pattern, options: [.caseInsensitive]) else {
		return nil
	}
	let range = NSRange(css.startIndex..<css.endIndex, in: css)
	guard
		let match = regex.matches(in: css, options: [], range: range).last,
		let valueRange = Range(match.range(at: 1), in: css)
	else {
		return nil
	}
	let value = css[valueRange].trimmingCharacters(in: .whitespacesAndNewlines)
	return value.isEmpty ? nil : value
}
