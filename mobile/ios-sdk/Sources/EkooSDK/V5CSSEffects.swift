import Foundation

/// A text's free-CSS look: `text-transform`, `letter-spacing`, `font-weight`, `font-family`, `font-size`.
struct V5TextEffect: Equatable, Sendable {
	var uppercase: Bool?
	/// In em
	var letterSpacing: Double?
	/// In points
	var letterSpacingPx: Double?
	var weight: Int?
	/// A CSS family list (`ui-monospace, Menlo, monospace`)
	var fontFamily: String?
	var size: Double?

	/// The tracking at a font size, in points
	func tracking(size: Double) -> Double {
		(letterSpacing ?? 0) * size + (letterSpacingPx ?? 0)
	}

	func text(_ value: String) -> String {
		uppercase == true ? value.uppercased() : value
	}

	mutating func merge(_ other: V5TextEffect) {
		if let value = other.uppercase { uppercase = value }
		if other.letterSpacing != nil || other.letterSpacingPx != nil {
			letterSpacing = other.letterSpacing
			letterSpacingPx = other.letterSpacingPx
		}
		if let value = other.weight { weight = value }
		if let value = other.fontFamily { fontFamily = value }
		if let value = other.size { size = value }
	}
}

/// A box's free-CSS look: its shadows, background, border, the icon's color, a lift or a scale, and the
/// background's size and position (a gradient wider than the box, slid along it).
struct V5BoxEffect: Equatable, Sendable {
	/// The outer shadows (`box-shadow`, its inset ones left out); empty: `none`
	var shadows: [V5Shadow]?
	var background: V5Paint?
	var border: V5RGBA?
	var borderWidth: Double?
	/// `color`: the button's icon
	var color: V5RGBA?
	var translateY: Double?
	var scale: Double?
	/// `background-size`'s width, as a fraction of the box
	var backgroundSize: Double?
	/// `background-position`'s x, 0 to 1
	var backgroundPosition: Double?

	mutating func merge(_ other: V5BoxEffect) {
		if let value = other.shadows { shadows = value }
		if let value = other.background { background = value }
		if let value = other.border { border = value }
		if let value = other.borderWidth { borderWidth = value }
		if let value = other.color { color = value }
		if let value = other.translateY { translateY = value }
		if let value = other.scale { scale = value }
		if let value = other.backgroundSize { backgroundSize = value }
		if let value = other.backgroundPosition { backgroundPosition = value }
	}

	/// This, the open state's look over it while open
	func over(_ base: V5BoxEffect) -> V5BoxEffect {
		var merged = base
		merged.merge(self)
		return merged
	}
}

/// The free CSS of a v5 config (`css`), read for what a phone can draw of it: the hook's texts, the times, the pill
/// and the button, at rest and open (`.is-open`). Hover, focus and press rules are left out (a phone does not
/// hover), and anything else it does not know. Later rules win, as in a style sheet.
struct V5CSSEffects: Equatable, Sendable {
	var hookMain = V5TextEffect()
	var hookSub = V5TextEffect()
	/// `.ekoo-hook-time` and `.ekoo-time`
	var time = V5TextEffect()
	var pill = V5BoxEffect()
	var pillOpen = V5BoxEffect()
	/// `.ekoo-pill::before`: the open surface
	var surface = V5BoxEffect()
	var surfaceOpen = V5BoxEffect()
	var button = V5BoxEffect()
	var buttonOpen = V5BoxEffect()

	static let none = V5CSSEffects()

	/// The engine's CSS variables (`V5_VARS`), by name
	static let variables: [String: String] = [
		"--ekoo-accent-color": "accent", "--ekoo-open-accent": "openAccent", "--ekoo-pulse-color": "pulseColor",
		"--ekoo-surface": "surface", "--ekoo-open-surface": "openSurface", "--ekoo-border": "border",
		"--ekoo-border-width": "borderWidth", "--ekoo-radius": "borderRadius", "--ekoo-button": "button",
		"--ekoo-open-button": "openButton", "--ekoo-button-border": "buttonBorder",
		"--ekoo-button-border-width": "buttonBorderWidth", "--ekoo-button-radius": "buttonBorderRadius",
		"--ekoo-icon": "icon", "--ekoo-open-icon": "openIcon", "--ekoo-hook-color": "hookColor",
		"--ekoo-sub-color": "subColor", "--ekoo-open-main-color": "openMainColor", "--ekoo-open-sub-color": "openSubColor",
	]

	static func parse(_ css: String?, config: EkooV5Config) -> V5CSSEffects {
		var effects = V5CSSEffects()
		guard let css, !css.isEmpty else { return effects }
		let resolve: (String) -> String? = { name in Self.variables[name].flatMap { config.variable($0) } }
		let source = css.replacingOccurrences(of: "/\\*[\\s\\S]*?\\*/", with: "", options: .regularExpression)
		guard let rule = try? NSRegularExpression(pattern: "([^{}]+)\\{([^{}]*)\\}") else { return effects }
		let range = NSRange(source.startIndex..<source.endIndex, in: source)
		for match in rule.matches(in: source, range: range) {
			guard let selectorRange = Range(match.range(at: 1), in: source),
				let bodyRange = Range(match.range(at: 2), in: source)
			else { continue }
			let declarations = Self.declarations(String(source[bodyRange]), resolve: resolve)
			for selector in Self.expand(String(source[selectorRange])) {
				effects.apply(selector: selector, declarations: declarations)
			}
		}
		return effects
	}

	private mutating func apply(selector: String, declarations: [(String, String)]) {
		let lower = selector.lowercased()
		// A phone does not hover; a press, a focus or a closed-only rule is not drawn
		for skipped in [":hover", "data-ekoo-hovered", ":active", ":focus", ":not(.is-open)", "sticky"] where lower.contains(skipped) {
			return
		}
		let open = lower.contains(".is-open")
		if lower.hasSuffix(".ekoo-pill::before") {
			let effect = Self.box(declarations)
			open ? surfaceOpen.merge(effect) : surface.merge(effect)
		} else if lower.hasSuffix(".ekoo-pill") {
			let effect = Self.box(declarations)
			open ? pillOpen.merge(effect) : pill.merge(effect)
		} else if lower.hasSuffix(".ekoo-widget-container-picture-button") {
			let effect = Self.box(declarations)
			open ? buttonOpen.merge(effect) : button.merge(effect)
		} else if !open, lower.hasSuffix(".ekoo-hook-main") {
			hookMain.merge(Self.text(declarations))
		} else if !open, lower.hasSuffix(".ekoo-hook-sub") {
			hookSub.merge(Self.text(declarations))
		} else if !open, lower.hasSuffix(".ekoo-hook-time") || lower.hasSuffix(".ekoo-time") {
			time.merge(Self.text(declarations))
		}
	}

	// MARK: Selectors

	/// A selector list as its selectors, each `:is(a, b)` spread: `:is(.a, .b) .c` is `.a .c` and `.b .c`
	static func expand(_ list: String) -> [String] {
		V5CSS.splitTopLevel(list).flatMap { part -> [String] in
			let selector = part.trimmingCharacters(in: .whitespacesAndNewlines)
			guard let start = selector.range(of: ":is("), let end = closingParenthesis(in: selector, from: start.upperBound) else {
				return selector.isEmpty ? [] : [selector]
			}
			let prefix = String(selector[..<start.lowerBound])
			let inner = String(selector[start.upperBound..<end])
			let suffix = String(selector[selector.index(after: end)...])
			return V5CSS.splitTopLevel(inner).flatMap { expand(prefix + $0.trimmingCharacters(in: .whitespaces) + suffix) }
		}
	}

	private static func closingParenthesis(in value: String, from start: String.Index) -> String.Index? {
		var depth = 1
		var index = start
		while index < value.endIndex {
			switch value[index] {
			case "(": depth += 1
			case ")":
				depth -= 1
				if depth == 0 { return index }
			default: break
			}
			index = value.index(after: index)
		}
		return nil
	}

	// MARK: Declarations

	/// `property: value` pairs, lower-cased properties, `!important` dropped, `var()` resolved
	static func declarations(_ body: String, resolve: (String) -> String?) -> [(String, String)] {
		V5CSS.splitTopLevel(body, separator: ";").compactMap { declaration in
			guard let colon = declaration.firstIndex(of: ":") else { return nil }
			let property = declaration[..<colon].trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
			var value = declaration[declaration.index(after: colon)...].trimmingCharacters(in: .whitespacesAndNewlines)
			value = value.replacingOccurrences(of: "!important", with: "").trimmingCharacters(in: .whitespaces)
			return property.isEmpty ? nil : (property, resolveVariables(value, resolve: resolve))
		}
	}

	/// `var(--name, fallback)` as the var's value, else its fallback
	static func resolveVariables(_ value: String, resolve: (String) -> String?) -> String {
		var result = value
		var guardCount = 0
		while let start = result.range(of: "var("), let end = closingParenthesis(in: result, from: start.upperBound), guardCount < 16 {
			guardCount += 1
			let parts = V5CSS.splitTopLevel(String(result[start.upperBound..<end]))
			let name = parts.first?.trimmingCharacters(in: .whitespaces) ?? ""
			let fallback = parts.dropFirst().joined(separator: ",").trimmingCharacters(in: .whitespaces)
			result.replaceSubrange(start.lowerBound...end, with: resolve(name) ?? fallback)
		}
		return result
	}

	private static func text(_ declarations: [(String, String)]) -> V5TextEffect {
		var effect = V5TextEffect()
		for (property, value) in declarations {
			let lower = value.lowercased()
			switch property {
			case "text-transform": effect.uppercase = lower == "uppercase"
			case "letter-spacing":
				if lower.hasSuffix("em"), !lower.hasSuffix("rem"), let em = Double(lower.dropLast(2)), em.isFinite {
					effect.letterSpacing = em
					effect.letterSpacingPx = nil
				} else if lower == "normal" {
					effect.letterSpacing = 0
					effect.letterSpacingPx = nil
				} else if let px = V5CSS.length(lower) {
					effect.letterSpacingPx = px
					effect.letterSpacing = nil
				}
			case "font-weight": effect.weight = V5CSS.weight(lower) ?? effect.weight
			case "font-family": effect.fontFamily = value
			case "font-size": effect.size = V5CSS.length(lower) ?? effect.size
			default: break
			}
		}
		return effect
	}

	private static func box(_ declarations: [(String, String)]) -> V5BoxEffect {
		var effect = V5BoxEffect()
		for (property, value) in declarations {
			let lower = value.lowercased()
			switch property {
			case "box-shadow": effect.shadows = shadows(value)
			case "background", "background-color", "background-image":
				if let paint = paint(value) { effect.background = paint }
			case "border-color": effect.border = color(value) ?? effect.border
			case "border-width": effect.borderWidth = V5CSS.length(lower) ?? effect.borderWidth
			case "border":
				if lower == "none" || lower == "0" { effect.borderWidth = 0 }
			case "color": effect.color = color(value) ?? effect.color
			case "transform": transform(lower, into: &effect)
			case "background-size":
				if let first = lower.split(separator: " ").first, let fraction = V5CSS.fraction(String(first)) {
					effect.backgroundSize = fraction
				}
			case "background-position":
				if let first = lower.split(separator: " ").first {
					let word = String(first)
					effect.backgroundPosition = ["left": 0, "center": 0.5, "right": 1][word] ?? V5CSS.fraction(word) ?? effect.backgroundPosition
				}
			default: break
			}
		}
		return effect
	}

	private static func transform(_ value: String, into effect: inout V5BoxEffect) {
		if value == "none" {
			effect.translateY = 0
			effect.scale = 1
			return
		}
		if let range = value.range(of: "translatey\\(([^)]*)\\)", options: .regularExpression) {
			let inner = value[range].dropFirst("translatey(".count).dropLast()
			effect.translateY = V5CSS.length(String(inner)) ?? effect.translateY
		}
		if let range = value.range(of: "scale\\(([^)]*)\\)", options: .regularExpression) {
			let inner = value[range].dropFirst("scale(".count).dropLast()
			effect.scale = Double(inner.trimmingCharacters(in: .whitespaces)).flatMap { $0.isFinite && $0 > 0 ? $0 : nil } ?? effect.scale
		}
	}

	/// A color, or `color-mix(in srgb, <color> <k>%, transparent)`
	static func color(_ raw: String) -> V5RGBA? {
		let value = raw.trimmingCharacters(in: .whitespacesAndNewlines)
		guard value.lowercased().hasPrefix("color-mix(") else { return V5CSS.color(value) }
		guard let open = value.firstIndex(of: "("), value.hasSuffix(")") else { return nil }
		let parts = V5CSS.splitTopLevel(String(value[value.index(after: open)..<value.index(before: value.endIndex)]))
		guard parts.count == 3 else { return nil }
		func side(_ part: String) -> (V5RGBA, Double?)? {
			let words = V5CSS.splitTopLevel(part.trimmingCharacters(in: .whitespaces), separator: " ").filter { !$0.isEmpty }
			guard let first = words.first, let color = color(first) else { return nil }
			return (color, words.count > 1 ? V5CSS.fraction(words[1]) : nil)
		}
		guard let a = side(parts[1]), let b = side(parts[2]) else { return nil }
		let k = a.1 ?? b.1.map { 1 - $0 } ?? 0.5
		// Mixed with transparent: the color at k, premultiplied as CSS does
		if b.0.a == 0 { return a.0.opacity(k) }
		if a.0.a == 0 { return b.0.opacity(1 - k) }
		return a.0.mixed(with: b.0, amount: 1 - k)
	}

	private static func paint(_ raw: String) -> V5Paint? {
		if let solid = color(raw) { return .solid(solid) }
		return V5CSS.paint(raw)
	}

	/// The outer shadows of a `box-shadow` list: `none` is none; inset ones are not drawn here
	static func shadows(_ raw: String) -> [V5Shadow]? {
		let value = raw.trimmingCharacters(in: .whitespacesAndNewlines)
		if value.lowercased() == "none" { return [] }
		var result: [V5Shadow] = []
		for part in V5CSS.splitTopLevel(value) {
			let words = V5CSS.splitTopLevel(part.trimmingCharacters(in: .whitespaces), separator: " ").filter { !$0.isEmpty }
			if words.contains(where: { $0.lowercased() == "inset" }) { continue }
			var lengths: [Double] = []
			var shadowColor: V5RGBA?
			for word in words {
				if let length = V5CSS.length(word) {
					lengths.append(length)
				} else if let parsed = color(word) {
					shadowColor = parsed
				}
			}
			guard lengths.count >= 2 else { return nil }
			result.append(
				V5Shadow(
					color: shadowColor ?? V5RGBA(r: 0, g: 0, b: 0, a: 1),
					blur: lengths.count > 2 ? max(0, lengths[2]) : 0,
					y: lengths[1],
					spread: lengths.count > 3 ? lengths[3] : 0
				)
			)
		}
		return result
	}
}
