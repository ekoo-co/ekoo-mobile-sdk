import Foundation

/// A CSS color, components 0...1.
struct V5RGBA: Equatable, Sendable {
	var r: Double
	var g: Double
	var b: Double
	var a: Double = 1

	static let clear = V5RGBA(r: 0, g: 0, b: 0, a: 0)
	static let white = V5RGBA(r: 1, g: 1, b: 1)
	static let black = V5RGBA(r: 0, g: 0, b: 0)

	/// `color-mix(in srgb, self k%, transparent)`
	func opacity(_ k: Double) -> V5RGBA { V5RGBA(r: r, g: g, b: b, a: a * k) }

	/// `color-mix(in srgb, self, other amount)`
	func mixed(with other: V5RGBA, amount: Double) -> V5RGBA {
		V5RGBA(
			r: r * (1 - amount) + other.r * amount,
			g: g * (1 - amount) + other.g * amount,
			b: b * (1 - amount) + other.b * amount,
			a: a * (1 - amount) + other.a * amount
		)
	}

	static func hex(_ value: UInt32) -> V5RGBA {
		V5RGBA(
			r: Double((value >> 16) & 0xFF) / 255,
			g: Double((value >> 8) & 0xFF) / 255,
			b: Double(value & 0xFF) / 255
		)
	}
}

struct V5GradientStop: Equatable, Sendable {
	var color: V5RGBA
	var location: Double
}

/// A CSS background: a color or a gradient.
enum V5Paint: Equatable, Sendable {
	case solid(V5RGBA)
	/// `linear-gradient`, its angle in CSS degrees (0 to the top, 90 to the right)
	case linear(angle: Double, stops: [V5GradientStop])
	/// `radial-gradient`: its center, its size and its stops
	case radial(V5Radial, stops: [V5GradientStop])

	/// The color a solid use takes (`--ekoo-cutout`: the first solid color of the surface)
	var firstColor: V5RGBA {
		switch self {
		case .solid(let color): return color
		case .linear(_, let stops), .radial(_, let stops): return stops.first?.color ?? .clear
		}
	}

	static func color(_ color: V5RGBA) -> V5Paint { .solid(color) }

	static func linear(_ angle: Double, _ colors: (V5RGBA, Double)...) -> V5Paint {
		.linear(angle: angle, stops: colors.map { V5GradientStop(color: $0.0, location: $0.1) })
	}
}

/// A radial gradient's ending shape: its center and its radii, as fractions of the box, or a size keyword.
struct V5Radial: Equatable, Sendable {
	var centerX = 0.5
	var centerY = 0.5
	var circle = false
	/// The radii as fractions of the width and the height (a circle: of the width); nil: `keyword`
	var radii: (x: Double, y: Double)?
	/// `farthest-corner` (the default), `closest-side`, `farthest-side`, `closest-corner`
	var keyword = "farthest-corner"
	/// A circle's radius in points (`circle 20px`)
	var points: Double?

	init() {}

	/// `ellipse 75% 30% at 50% 101%`, `circle at top`, `95% 80% at 50% 105%`
	init(css: String) {
		let tokens = css.lowercased().split(separator: " ").map(String.init)
		let at = tokens.firstIndex(of: "at")
		let size = Array(tokens[..<(at ?? tokens.endIndex)])
		circle = size.contains("circle")
		let sizes = size.filter { $0 != "circle" && $0 != "ellipse" }
		if let keyword = sizes.first(where: { $0.contains("-") }) { self.keyword = keyword }
		let fractions = sizes.compactMap { V5CSS.fraction($0) }
		if fractions.count >= 2 { radii = (fractions[0], fractions[1]) }
		else if circle, let length = sizes.compactMap({ V5CSS.length($0) }).first { points = length }
		if let at {
			let position = Array(tokens[tokens.index(after: at)...])
			func place(_ token: String) -> (Double?, Double?) {
				switch token {
				case "left": return (0, nil)
				case "right": return (1, nil)
				case "top": return (nil, 0)
				case "bottom": return (nil, 1)
				case "center": return (nil, nil)
				default: return (V5CSS.fraction(token), nil)
				}
			}
			if position.count == 1 {
				let (x, y) = place(position[0])
				centerX = x ?? 0.5
				centerY = y ?? 0.5
			} else if position.count >= 2 {
				let first = place(position[0])
				let second = place(position[1])
				// `50% 101%`: x then y; `top left`: by keyword
				centerX = first.0 ?? second.0 ?? 0.5
				centerY = (V5CSS.fraction(position[1]) ?? second.1) ?? first.1 ?? 0.5
			}
		}
	}

	/// The radii in a box of this size
	func radii(width: Double, height: Double) -> (Double, Double) {
		if let points { return (points, points) }
		if let radii { return circle ? (radii.x * width, radii.x * width) : (radii.x * width, radii.y * height) }
		let left = centerX * width, right = (1 - centerX) * width
		let top = centerY * height, bottom = (1 - centerY) * height
		let near = (min(left, right), min(top, bottom))
		let far = (max(left, right), max(top, bottom))
		switch keyword {
		case "closest-side": return circle ? (min(near.0, near.1), min(near.0, near.1)) : near
		case "farthest-side": return circle ? (max(far.0, far.1), max(far.0, far.1)) : far
		case "closest-corner":
			if circle { let r = hypot(near.0, near.1); return (r, r) }
			return (near.0 * 2.0.squareRoot(), near.1 * 2.0.squareRoot())
		default:
			if circle { let r = hypot(far.0, far.1); return (r, r) }
			return (far.0 * 2.0.squareRoot(), far.1 * 2.0.squareRoot())
		}
	}

	static func == (a: V5Radial, b: V5Radial) -> Bool {
		a.centerX == b.centerX && a.centerY == b.centerY && a.circle == b.circle && a.keyword == b.keyword
			&& a.points == b.points && a.radii?.x == b.radii?.x && a.radii?.y == b.radii?.y
	}
}

/// Reads the CSS values a v5 config holds (its `vars`): colors, gradients, lengths. A value it cannot read is nil,
/// and the widget draws the design's own.
enum V5CSS {
	static func color(_ raw: String?) -> V5RGBA? {
		guard let raw else { return nil }
		let value = raw.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
		if value.hasPrefix("#") { return hexColor(String(value.dropFirst())) }
		if value.hasPrefix("rgb") { return rgbColor(value) }
		if value.hasPrefix("hsl") { return hslColor(value) }
		return named[value]
	}

	static func paint(_ raw: String?) -> V5Paint? {
		guard let raw else { return nil }
		let value = raw.trimmingCharacters(in: .whitespacesAndNewlines)
		let lower = value.lowercased()
		if lower.hasPrefix("linear-gradient(") || lower.hasPrefix("repeating-linear-gradient(") {
			return linearGradient(inner(of: value))
		}
		if lower.hasPrefix("radial-gradient(") || lower.hasPrefix("repeating-radial-gradient(") {
			return radialGradient(inner(of: value))
		}
		return color(value).map { .solid($0) }
	}

	/// A length in points: `12px`, `12`, `1rem` (16)
	static func length(_ raw: String?) -> Double? {
		guard let raw else { return nil }
		let value = raw.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
		// Finite only: `NaN` or `inf` would make a frame SwiftUI cannot lay out
		for (unit, factor) in [("px", 1.0), ("rem", 16.0), ("em", 16.0)] where value.hasSuffix(unit) {
			return Double(value.dropLast(unit.count).trimmingCharacters(in: .whitespaces)).map { $0 * factor }.flatMap { $0.isFinite ? $0 : nil }
		}
		return Double(value).flatMap { $0.isFinite ? $0 : nil }
	}

	/// The first `#hex` or `rgb()` color of a value (`pickSolidColor`)
	static func firstSolid(_ raw: String?) -> V5RGBA? {
		guard let raw,
			let range = raw.range(of: "#[0-9a-fA-F]{3,8}|rgba?\\([^)]+\\)", options: .regularExpression)
		else { return nil }
		return color(String(raw[range]))
	}

	/// A percentage as a fraction: `50%` is 0.5
	static func fraction(_ raw: String?) -> Double? {
		guard let raw else { return nil }
		let value = raw.trimmingCharacters(in: .whitespacesAndNewlines)
		guard value.hasSuffix("%"), let number = Double(value.dropLast()) else { return nil }
		return number / 100
	}

	/// A font weight: a number, `bold`, `normal`
	static func weight(_ raw: String?) -> Int? {
		guard let raw else { return nil }
		let value = raw.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
		switch value {
		case "normal": return 400
		case "bold": return 700
		// A weight CSS accepts, 1 to 1000: `NaN` or a huge number would trap in `Int(_:)`
		default: return Double(value).flatMap { $0.isFinite && $0 >= 1 && $0 <= 1000 ? Int($0) : nil }
		}
	}

	/// The parts of a list split at its commas, not the ones inside parentheses
	static func splitTopLevel(_ value: String, separator: Character = ",") -> [String] {
		var parts: [String] = []
		var depth = 0
		var current = ""
		for character in value {
			if character == "(" { depth += 1 }
			if character == ")" { depth = max(0, depth - 1) }
			if depth == 0, separator == " " ? character.isWhitespace : character == separator {
				if !current.trimmingCharacters(in: .whitespaces).isEmpty {
					parts.append(current.trimmingCharacters(in: .whitespaces))
				}
				current = ""
			} else {
				current.append(character)
			}
		}
		if !current.trimmingCharacters(in: .whitespaces).isEmpty {
			parts.append(current.trimmingCharacters(in: .whitespaces))
		}
		return parts
	}

	// MARK: - Private

	private static func inner(of value: String) -> String {
		guard let open = value.firstIndex(of: "("), let close = value.lastIndex(of: ")"), open < close else { return "" }
		return String(value[value.index(after: open)..<close])
	}

	private static func linearGradient(_ inner: String) -> V5Paint? {
		var parts = splitTopLevel(inner)
		guard let first = parts.first else { return nil }
		var angle = 180.0
		if let direction = direction(first) {
			angle = direction
			parts.removeFirst()
		}
		let stops = gradientStops(parts)
		guard !stops.isEmpty else { return nil }
		return .linear(angle: angle, stops: stops)
	}

	private static func radialGradient(_ inner: String) -> V5Paint? {
		var parts = splitTopLevel(inner)
		var shape = V5Radial()
		// The shape and position (`circle`, `50% 50% at 50% 50%`): not a color
		if let first = parts.first, color(splitTopLevel(first, separator: " ").first) == nil {
			shape = V5Radial(css: first)
			parts.removeFirst()
		}
		let stops = gradientStops(parts)
		guard !stops.isEmpty else { return nil }
		return .radial(shape, stops: stops)
	}

	private static func direction(_ part: String) -> Double? {
		let value = part.trimmingCharacters(in: .whitespaces).lowercased()
		if value.hasSuffix("deg") { return Double(value.dropLast(3)) }
		if value.hasSuffix("turn") { return Double(value.dropLast(4)).map { $0 * 360 } }
		if value.hasSuffix("rad") { return Double(value.dropLast(3)).map { $0 * 180 / .pi } }
		guard value.hasPrefix("to ") else { return nil }
		let sides = Set(value.dropFirst(3).split(separator: " ").map(String.init))
		switch sides {
		case ["top"]: return 0
		case ["right"]: return 90
		case ["bottom"]: return 180
		case ["left"]: return 270
		case ["top", "right"]: return 45
		case ["bottom", "right"]: return 135
		case ["bottom", "left"]: return 225
		case ["top", "left"]: return 315
		default: return 180
		}
	}

	/// The stops, their missing positions spread like CSS: first at 0, last at 1, the others evenly between
	private static func gradientStops(_ parts: [String]) -> [V5GradientStop] {
		var colors: [V5RGBA] = []
		var locations: [Double?] = []
		for part in parts {
			let tokens = splitTopLevel(part, separator: " ")
			guard let first = tokens.first, let color = color(first) else { continue }
			let positions = tokens.dropFirst().compactMap { fraction($0) }
			if positions.isEmpty {
				colors.append(color)
				locations.append(nil)
			} else {
				for position in positions.prefix(2) {
					colors.append(color)
					locations.append(position)
				}
			}
		}
		guard !colors.isEmpty else { return [] }
		if locations[0] == nil { locations[0] = 0 }
		if locations[locations.count - 1] == nil { locations[locations.count - 1] = 1 }
		var index = 0
		while index < locations.count {
			if locations[index] == nil {
				let start = index - 1
				var end = index
				while locations[end] == nil { end += 1 }
				let from = locations[start] ?? 0
				let to = locations[end] ?? 1
				for k in index..<end {
					locations[k] = from + (to - from) * Double(k - start) / Double(end - start)
				}
				index = end
			}
			index += 1
		}
		var previous = 0.0
		return zip(colors, locations).map { color, location in
			previous = max(previous, location ?? previous)
			return V5GradientStop(color: color, location: previous)
		}
	}

	private static func hexColor(_ digits: String) -> V5RGBA? {
		let expanded: String
		switch digits.count {
		case 3, 4: expanded = digits.map { "\($0)\($0)" }.joined()
		case 6, 8: expanded = digits
		default: return nil
		}
		guard let value = UInt64(expanded, radix: 16) else { return nil }
		if expanded.count == 8 {
			return V5RGBA(
				r: Double((value >> 24) & 0xFF) / 255,
				g: Double((value >> 16) & 0xFF) / 255,
				b: Double((value >> 8) & 0xFF) / 255,
				a: Double(value & 0xFF) / 255
			)
		}
		return .hex(UInt32(value))
	}

	/// The numbers of `rgb(…)` / `hsl(…)`, commas, spaces or a slash between them
	private static func components(_ value: String) -> [String] {
		inner(of: value)
			.replacingOccurrences(of: ",", with: " ")
			.replacingOccurrences(of: "/", with: " ")
			.split(separator: " ")
			.map(String.init)
	}

	private static func channel(_ token: String, scale: Double) -> Double? {
		if let fraction = fraction(token) { return fraction }
		return Double(token).map { $0 / scale }
	}

	private static func rgbColor(_ value: String) -> V5RGBA? {
		let parts = components(value)
		guard parts.count >= 3,
			let r = channel(parts[0], scale: 255),
			let g = channel(parts[1], scale: 255),
			let b = channel(parts[2], scale: 255)
		else { return nil }
		let a = parts.count > 3 ? (channel(parts[3], scale: 1) ?? 1) : 1
		return V5RGBA(r: clamp(r), g: clamp(g), b: clamp(b), a: clamp(a))
	}

	private static func hslColor(_ value: String) -> V5RGBA? {
		let parts = components(value)
		guard parts.count >= 3,
			let hue = Double(parts[0].replacingOccurrences(of: "deg", with: "")),
			let s = fraction(parts[1]) ?? Double(parts[1]).map({ $0 / 100 }),
			let l = fraction(parts[2]) ?? Double(parts[2]).map({ $0 / 100 })
		else { return nil }
		let a = parts.count > 3 ? (channel(parts[3], scale: 1) ?? 1) : 1
		let c = (1 - abs(2 * l - 1)) * s
		let h = (hue.truncatingRemainder(dividingBy: 360) + 360).truncatingRemainder(dividingBy: 360) / 60
		let x = c * (1 - abs(h.truncatingRemainder(dividingBy: 2) - 1))
		let (r, g, b): (Double, Double, Double)
		switch h {
		case ..<1: (r, g, b) = (c, x, 0)
		case ..<2: (r, g, b) = (x, c, 0)
		case ..<3: (r, g, b) = (0, c, x)
		case ..<4: (r, g, b) = (0, x, c)
		case ..<5: (r, g, b) = (x, 0, c)
		default: (r, g, b) = (c, 0, x)
		}
		let m = l - c / 2
		return V5RGBA(r: clamp(r + m), g: clamp(g + m), b: clamp(b + m), a: clamp(a))
	}

	private static func clamp(_ value: Double) -> Double { min(max(value, 0), 1) }

	private static let named: [String: V5RGBA] = [
		"transparent": .clear,
		"white": .white,
		"black": .black,
		"red": .hex(0xFF0000),
		"green": .hex(0x008000),
		"blue": .hex(0x0000FF),
		"yellow": .hex(0xFFFF00),
		"orange": .hex(0xFFA500),
		"gray": .hex(0x808080),
		"grey": .hex(0x808080),
		"silver": .hex(0xC0C0C0),
		"gold": .hex(0xFFD700),
		"navy": .hex(0x000080),
		"purple": .hex(0x800080),
		"pink": .hex(0xFFC0CB),
		"whitesmoke": .hex(0xF5F5F5),
	]
}

/// A text's look: its color, size and weight.
struct V5TextStyle: Equatable, Sendable {
	var color: V5RGBA
	var size: Double
	var weight: Int
}

/// What an in-page widget 5.0.0 draws, from its config and its design, as the web's stylesheet computes it on a
/// phone (`max-width: 480px`, `hover: none`). A var the config sets wins over the design's value.
struct V5Tokens: Equatable, Sendable {
	var design: String
	var accent: V5RGBA
	/// The button's pulses at rest; nil: none
	var pulse: V5PulseSpec?
	var openAccent: V5RGBA
	var surface: V5Paint
	var openSurface: V5Paint
	var border: V5RGBA
	var borderWidth: Double
	/// nil: round ends (999px)
	var radius: Double?

	var buttonSize: Double
	/// The icon at rest (`--ic`), in points
	var iconSize: Double
	/// The design's button, the vars over it, the free CSS over them
	var look: V5ButtonLook
	/// The button open: its shadows from the free CSS
	var openLook: V5ButtonLook
	var openButton: V5Paint?
	/// nil: a circle
	var buttonRadius: Double?
	var icon: V5RGBA { look.icon }
	var openIcon: V5RGBA?

	var hook: V5TextStyle
	var sub: V5TextStyle
	var name: V5TextStyle
	var role: V5TextStyle
	/// The text color, closed and open (`--ink`)
	var ink: V5RGBA
	var openInk: V5RGBA
	var openMuted: V5RGBA

	/// nil: the whole width (`100%`)
	var width: Double?
	var scale: Double
	var fontFamily: String

	var toolbarSurface: V5Paint
	var toolbarBorder: V5RGBA
	var toolbarBorderWidth: Double
	var toolbarIcon: V5RGBA?
	/// The reviewer's photo next to the button (`--avatar`, 48 on a phone)
	var avatarSize = 48.0
	/// The ring of the surface's color between the button and the photo (`--ekoo-cutout-width`)
	var cutoutWidth: Double
	/// `--ekoo-cutout` and `--ekoo-open-cutout`: the first solid color of the surfaces
	var cutout: V5RGBA
	var openCutout: V5RGBA
	/// What a phone draws of the config's free CSS
	var effects = V5CSSEffects.none

	/// The pill's height, the button and its room (`--h`, `--b`, `--pill-pad`)
	var height: Double { max(72, buttonSize + borderWidth * 2) }
	var pillPadding: Double { max(0, (height - borderWidth * 2 - buttonSize) / 2) }
	/// The glass ring's width (`--sw`)
	var strokeWidth: Double { buttonSize / 48 }

	init(config: EkooV5Config) {
		func v(_ key: String) -> String? { config.variable(key) }
		let design = config.design
		self.design = design
		let lightDesign = ["glass", "liquid", "glassmorphism"].contains(design)
		accent = V5CSS.color(v("accent")) ?? (lightDesign ? .hex(0xFCC32B) : .hex(0x1E1E1E))
		let pulseColor = V5CSS.color(v("pulseColor"))
		let position = config.pulsePosition
		pulse = position == "none" ? nil : V5PulseSpec(
			position: position,
			density: config.pulseDensity,
			color: pulseColor ?? accent,
			inColor: pulseColor ?? (lightDesign ? accent : .white)
		)
		openAccent = V5CSS.color(v("openAccent")) ?? accent
		surface = V5CSS.paint(v("surface")) ?? .linear(180, (.hex(0xFAFAFA), 0), (.hex(0xEFEFEF), 1))
		openSurface = V5CSS.paint(v("openSurface")) ?? surface
		border = V5CSS.color(v("border")) ?? .hex(0xDCDCDC)
		borderWidth = V5CSS.length(v("borderWidth")) ?? 1
		radius = V5CSS.length(v("borderRadius")).flatMap { $0 >= 999 ? nil : $0 }

		let buttonSize = V5CSS.length(v("buttonSize")) ?? 56
		self.buttonSize = buttonSize
		let look = V5ButtonLook.of(design: design, config: config, accent: accent, buttonSize: buttonSize)
		self.look = look
		openLook = look
		iconSize = V5CSS.length(v("buttonIconSize")) ?? look.iconFraction * buttonSize
		openButton = V5CSS.paint(v("openButton"))
		buttonRadius = V5CSS.length(v("buttonBorderRadius"))
		openIcon = V5CSS.color(v("openIcon"))

		let hookColor = V5CSS.color(v("hookColor"))
		let subColor = V5CSS.color(v("subColor"))
		ink = hookColor ?? .hex(0x0B0B0B)
		let muted = subColor ?? .hex(0x535353)
		openInk = V5CSS.color(v("openMainColor")) ?? ink
		openMuted = V5CSS.color(v("openSubColor")) ?? muted
		hook = V5TextStyle(
			color: ink,
			size: V5CSS.length(v("hookSize")) ?? 14,
			weight: V5CSS.weight(v("hookWeight")) ?? 500
		)
		sub = V5TextStyle(
			color: muted,
			size: V5CSS.length(v("subSize")) ?? 12,
			weight: V5CSS.weight(v("subWeight")) ?? 400
		)
		name = V5TextStyle(
			color: openInk,
			size: V5CSS.length(v("openMainSize")) ?? 13,
			weight: V5CSS.weight(v("openMainWeight")) ?? 600
		)
		role = V5TextStyle(
			color: openMuted,
			size: V5CSS.length(v("openSubSize")) ?? 13,
			weight: V5CSS.weight(v("openSubWeight")) ?? 400
		)

		// On a phone the mobile width when one is set; else the whole width there is (the web's phone default is
		// 320, narrower than an app's screen)
		width = V5CSS.length(v("mobileWidth"))
		scale = V5CSS.length(v("scale")).flatMap { $0 > 0 ? $0 : nil } ?? 1
		fontFamily = v("font") ?? config.fontFamily

		toolbarSurface = V5CSS.paint(v("toolbarSurface"))
			?? .radial(V5Radial(css: "50% 50% at 50% 50%"), stops: [
				V5GradientStop(color: V5RGBA(r: 245 / 255, g: 245 / 255, b: 245 / 255, a: 0.8), location: 0.6683),
				V5GradientStop(color: V5RGBA(r: 245 / 255, g: 245 / 255, b: 245 / 255, a: 0.68), location: 1),
			])
		toolbarBorder = V5CSS.color(v("toolbarBorder")) ?? V5RGBA(r: 220 / 255, g: 220 / 255, b: 220 / 255, a: 0.85)
		toolbarBorderWidth = V5CSS.length(v("toolbarBorderWidth")) ?? 1
		toolbarIcon = V5CSS.color(v("toolbarIcon"))
		cutoutWidth = V5CSS.length(v("avatarCutoutWidth")) ?? 0
		// At the pill's end, the photo is as big as the button
		if config.avatarLayout == "end" || config.isCompact { avatarSize = buttonSize }
		let closedCutout = V5CSS.firstSolid(v("surface"))
		cutout = closedCutout ?? .hex(0xFAFAFA)
		openCutout = V5CSS.firstSolid(v("openSurface")) ?? closedCutout ?? .hex(0xFAFAFA)

		// The free CSS a phone draws: the button's shadows, border, background and icon, the open surface
		let effects = config.isSticky ? V5CSSEffects.none : V5CSSEffects.parse(config.css, config: config)
		self.effects = effects
		var restLook = self.look
		if let shadows = effects.button.shadows {
			restLook.shadows = shadows
			restLook.idleShadows = nil
		}
		if effects.button.borderWidth == 0 { restLook.border = nil }
		if let color = effects.button.color { restLook.icon = color }
		if let paint = effects.button.background { restLook.layers = [V5Layer(paint: paint)] }
		self.look = restLook
		var open = restLook
		if let shadows = effects.buttonOpen.shadows {
			open.shadows = shadows
			open.idleShadows = nil
		}
		if effects.buttonOpen.borderWidth == 0 { open.border = nil }
		openLook = open
		openButton = effects.buttonOpen.background ?? openButton
		openIcon = effects.buttonOpen.color ?? openIcon
		surface = effects.pill.background ?? surface
		openSurface = effects.surfaceOpen.background ?? effects.pillOpen.background ?? openSurface
	}
}
