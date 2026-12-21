import Foundation

/// The config of a widget 5.0.0, merged as its engine does (`mergeRemoteConfig`): the theme key by key,
/// `behavior`, `appearances` and `position` flattened into one set of values, `vars` and `css` replaced
/// whole. Every value is read leniently with the engine's own default (`parseConfiguration`), never the
/// editor's: an unknown key is ignored and an unknown value draws the default.
struct EkooV5Config: Equatable, Sendable {
	/// The behavior, appearances and position values, flattened
	var values: [String: JSONValue] = [:]
	var theme: [String: JSONValue] = [:]
	var vars: [String: JSONValue] = [:]
	var css: String?
	/// The bubble's config (`data-ekoo-type="sticky"`): its own defaults where they differ
	var isSticky = false

	static let `default` = EkooV5Config()

	/// The v5 config types an in-page widget reads, first that has a config: in page with its bubble (the
	/// pair holds the in-page player too), then in page alone. The web's untyped tag order without the
	/// bubble alone, which this SDK does not draw yet.
	/// Widget 5.0.0's `V5_SPEEDS`
	static let speeds: [Double] = [1, 1.25, 1.5, 1.75, 2]

	static let inPageConfigTypes = ["standalone-sticky", "standalone"]

	/// The config type of the answer an in-page widget reads.
	static func configType(in configs: [String: JSONValue]?) -> String {
		inPageConfigTypes.first { configs?[$0]?.filledObject != nil } ?? "standalone"
	}

	static func resolve(configs: [String: JSONValue]?, variation: ExperimentVariationDTO?, sticky: Bool = false) -> EkooV5Config {
		// The bubble reads its own type (`pickRemoteConfig`: `sticky`), in page the first that has a config
		let configType = sticky ? "sticky" : configType(in: configs)
		var config = EkooV5Config()
		config.isSticky = sticky
		if let base = configs?[configType]?.filledObject {
			config.merge(base)
		}
		// A variation replaces the config of the type it names only (any type when it names none)
		if let variation, variation.widgetConfigId != nil, let override = variation.rawConfig?.object,
		   variation.configType == nil || variation.configType == configType {
			config.merge(override)
		}
		config.normalizeIsland()
		return config
	}

	/// A config saved with the `island` layout, since dropped: drawn as `compact`, its accent the open accent (else
	/// its hook color), without a whole-width pill, its button 26 by default, as the engine does
	mutating func normalizeIsland() {
		guard values["playerLayout"]?.string == "island" else { return }
		values["playerLayout"] = .string("compact")
		if let openAccent = vars["openAccent"]?.string, !openAccent.isEmpty {
			vars["accent"] = .string(openAccent)
			vars["openAccent"] = nil
		} else if let hookColor = vars["hookColor"]?.string, !hookColor.isEmpty {
			vars["accent"] = .string(hookColor)
		}
		if vars["width"]?.string == "100%" { vars["width"] = nil }
		if vars["mobileWidth"]?.string == "100%" { vars["mobileWidth"] = nil }
		if (vars["buttonSize"]?.string ?? "").isEmpty { vars["buttonSize"] = .string("26px") }
	}

	mutating func merge(_ remote: [String: JSONValue]) {
		if let theme = remote["theme"]?.object {
			self.theme.merge(theme) { _, new in new }
		}
		for section in ["behavior", "appearances", "position"] {
			if let object = remote[section]?.object {
				values.merge(object) { _, new in new }
			}
		}
		if let vars = remote["vars"]?.object {
			self.vars = vars
		}
		if let css = remote["css"] {
			self.css = css.string
		}
	}

	// MARK: Values, with the engine's defaults

	private func text(_ key: String, _ fallback: String) -> String {
		values[key]?.string ?? fallback
	}

	private func flag(_ key: String, _ fallback: Bool) -> Bool {
		values[key]?.bool ?? fallback
	}

	private func oneOf(_ key: String, _ allowed: [String], _ fallback: String) -> String {
		let value = values[key]?.string ?? ""
		return allowed.contains(value) ? value : fallback
	}

	var alwaysOpen: Bool { flag("alwaysOpen", false) }
	var showTranscript: Bool { flag("showTranscript", true) }
	var showImage: Bool { flag("showImage", true) }
	var preloadAudio: Bool { flag("preloadAudio", true) }
	var autoplay: Bool { flag("autoplay", false) }
	var showBars: Bool { flag("showBars", true) }
	var showDuration: Bool { flag("showDuration", false) }
	var showSpeed: Bool { flag("showSpeed", true) }
	var toolbarShadow: Bool { flag("toolbarShadow", true) && (theme["toolbarShadow"]?.bool ?? true) }
	var playerShadow: Bool { theme["playerShadow"]?.bool ?? true }
	/// Reversed, except a compact widget
	var isReverse: Bool { text("direction", "normal") == "reverse" && !isCompact }
	var shortAnimation: Bool { text("animationDuration", "continuous") == "short" }
	var closedStateMainText: String { text("closedStateMainText", "") }
	var closedStateSecondaryText: String { text("closedStateSecondaryText", "") }
	var backgroundImage: String { text("backgroundImage", "") }

	/// `get design()`: lower-cased, glass for anything else
	var design: String {
		let value = (values["design"]?.string ?? "").lowercased()
		return Self.designs.contains(value) ? value : "glass"
	}

	/// `get track()`: line or wave, else the wave in page and the line in the bubble
	var track: String {
		let value = (values["track"]?.string ?? "").lowercased()
		if value == "line" || value == "wave" { return value }
		return isSticky ? "line" : "wave"
	}

	/// The bubble's corner
	var position: String { oneOf("position", ["bottom-right", "bottom-left", "top-right", "top-left"], "bottom-right") }
	/// The bubble's tooltip: on a phone it shows only with `always`
	var popover: String { text("popover", "hover") }

	var buttonIcon: String { oneOf("buttonIcon", ["headset", "play", "waves"], "headset") }
	var pulsePosition: String { oneOf("pulsePosition", ["outside", "inside", "halo", "heartbeat", "none"], "none") }
	var pulseDensity: String { oneOf("pulseDensity", ["light", "normal", "strong"], "normal") }
	var surfaceTransition: String {
		oneOf("surfaceTransition", ["fade", "iris", "sweep", "wipe-up", "radial", "none"], "fade")
	}
	/// `end`: the photo at the pill's end, not in a compact widget
	var avatarLayout: String {
		let layout = oneOf("avatarLayout", ["overlap", "inline", "overlay", "end"], "overlap")
		return layout == "end" && isCompact ? "overlap" : layout
	}
	var avatarVisibility: String { oneOf("avatarVisibility", ["open", "hover", "always"], "open") }
	/// Not in the backoffice: where the options go on a phone. `stacked` (the default, chosen over the web's chevron in
	/// a test with sales): no toolbar, the speed and the transcript one above the other in the pill, always at hand.
	/// `before`: the web's chevron before the end photo, opening the toolbar; `after`: that chevron after the photo,
	/// at the pill's very end (reversed or without an end photo, as `before`).
	var actionsLayout: String { oneOf("actionsLayout", ["stacked", "before", "after"], "stacked") }
	var playerLayout: String { oneOf("playerLayout", ["stacked", "inline", "compact"], "stacked") }
	/// The in-page widget as a button and its hook only: no player, no options
	var isCompact: Bool { !isSticky && playerLayout == "compact" }

	var fontFamily: String { theme["fontFamily"]?.string ?? "" }
	var starsColor: String { theme["starsColor"]?.string ?? "#FFCD4D" }

	/// A var as the engine sets it: skipped when empty
	func variable(_ key: String) -> String? {
		guard let value = vars[key]?.string, !value.isEmpty else { return nil }
		return value
	}

	static let designs = ["glass", "reflet", "flat", "liquid", "glossy", "satin", "matte", "glassmorphism"]
}
