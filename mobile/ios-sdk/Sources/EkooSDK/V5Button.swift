import Foundation

/// A CSS `box-shadow`: outside the shape, or inside it (`inset`).
struct V5Shadow: Equatable, Sendable {
	var color: V5RGBA
	var blur: Double
	var y: Double
	var spread: Double = 0
}

/// A background layer of the button, over its whole box or a part of it (a `::before` / `::after`).
struct V5Layer: Equatable, Sendable {
	var paint: V5Paint
	/// The part of the box, as fractions (x, y, width, height); nil: the whole box
	var frame: V5Frame?
	/// An ellipse in its frame, else the button's own shape
	var ellipse = false
}

struct V5Frame: Equatable, Sendable {
	var x: Double
	var y: Double
	var width: Double
	var height: Double
	/// Added to y, in points (`top: 1.5px`)
	var yPoints: Double = 0
}

/// A ring drawn inside the button: a gradient stroke (glass) or a white stroke fading out (reflet).
struct V5Ring: Equatable, Sendable {
	var paint: V5Paint
	/// Its width and its distance from the edge, in points
	var width: Double
	var inset: Double
}

/// How a design draws the play button (`.d-<design> .ekoo-widget-container-picture-button`).
struct V5ButtonLook: Equatable, Sendable {
	/// Bottom first (a CSS background list reversed)
	var layers: [V5Layer]
	var border: (color: V5RGBA, width: Double)?
	var ring: V5Ring?
	var shadows: [V5Shadow]
	/// Shadows at rest with the headset or the waves (glass), else `shadows`
	var idleShadows: [V5Shadow]?
	var insets: [V5Shadow]
	var icon: V5RGBA
	/// The icon at rest, as a fraction of the button (`--ic`)
	var iconFraction: Double
	/// Play and pause, as a fraction of the icon at rest
	var playPauseFactor: Double = 1
	/// The play triangle moved right by the ring's width; the headset glows
	var glassIcon = false

	static func == (a: V5ButtonLook, b: V5ButtonLook) -> Bool {
		a.layers == b.layers && a.border?.color == b.border?.color && a.border?.width == b.border?.width
			&& a.ring == b.ring && a.shadows == b.shadows && a.idleShadows == b.idleShadows && a.insets == b.insets
			&& a.icon == b.icon && a.iconFraction == b.iconFraction && a.playPauseFactor == b.playPauseFactor
			&& a.glassIcon == b.glassIcon
	}

	/// The look of [design], the config's vars over it
	static func of(design: String, config: EkooV5Config, accent: V5RGBA, buttonSize b: Double) -> V5ButtonLook {
		func v(_ key: String) -> String? { config.variable(key) }
		let button = V5CSS.paint(v("button"))
		let icon = V5CSS.color(v("icon"))
		let iconFraction = V5CSS.fraction(v("buttonIconSize"))
		let white = V5RGBA.white
		let black = V5RGBA.black
		// The base rule: the vars' border, 0 by default
		let varBorder: (color: V5RGBA, width: Double)? = {
			let width = V5CSS.length(v("buttonBorderWidth")) ?? 0
			guard width > 0 else { return nil }
			return (V5CSS.color(v("buttonBorder")) ?? .clear, width)
		}()
		let baseShadow = [V5Shadow(color: black.opacity(0.19), blur: 6, y: 4.6)]
		let compact = iconFraction ?? 0.42

		switch design {
		case "glass":
			return V5ButtonLook(
				layers: [V5Layer(paint: button ?? .linear(180, (V5RGBA(r: 234 / 255, g: 234 / 255, b: 234 / 255, a: 0.4), 0), (.hex(0xE8E6E8), 1)))],
				border: varBorder,
				ring: V5Ring(
					paint: .linear(angle: 64.8, stops: [
						V5GradientStop(color: .hex(0xAFB0B0), location: 0.096),
						V5GradientStop(color: white, location: 0.308),
						V5GradientStop(color: white, location: 0.555),
						V5GradientStop(color: .hex(0xDEDEDF), location: 0.802),
					]),
					width: b / 48,
					inset: 0
				),
				shadows: [V5Shadow(color: black.opacity(0.19), blur: 6, y: 4.6), V5Shadow(color: black.opacity(0.07), blur: 7.8, y: 8.4)],
				idleShadows: [V5Shadow(color: black.opacity(0.08), blur: 8, y: 8)],
				insets: [V5Shadow(color: white.opacity(0.93), blur: 0.68, y: -1), V5Shadow(color: white.opacity(0.47), blur: 1, y: 0.7)],
				icon: icon ?? accent,
				iconFraction: iconFraction ?? 0.5,
				glassIcon: true
			)
		case "reflet":
			return V5ButtonLook(
				layers: [V5Layer(paint: button ?? .solid(.hex(0x1E1E1E)))],
				border: varBorder,
				ring: V5Ring(
					paint: .linear(angle: 140.4, stops: [
						V5GradientStop(color: white.opacity(0.82), location: 0.127),
						V5GradientStop(color: .clear, location: 0.425),
						V5GradientStop(color: .clear, location: 0.724),
						V5GradientStop(color: white.opacity(0.82), location: 0.873),
					]),
					width: b / 70,
					inset: b / 48
				),
				shadows: baseShadow,
				insets: [],
				icon: icon ?? white,
				iconFraction: iconFraction ?? 0.5
			)
		case "liquid":
			let fill = button ?? .solid(accent)
			return V5ButtonLook(
				layers: [
					V5Layer(paint: fill),
					V5Layer(paint: .linear(180, (white.opacity(0.07), 0), (.clear, 0.45), (black.opacity(0.1), 1))),
					V5Layer(paint: .radial(V5Radial(css: "ellipse 75% 30% at 50% 101%"), stops: [
						V5GradientStop(color: white.opacity(0.24), location: 0), V5GradientStop(color: .clear, location: 0.8),
					])),
					V5Layer(
						paint: .linear(180, (white.opacity(0.06), 0), (.clear, 0.45), (white.opacity(0.05), 1)),
						frame: V5Frame(x: 0, y: 0, width: 1, height: 0.75)
					),
					V5Layer(
						paint: .radial(V5Radial(css: "ellipse 100% 90% at 50% 25%"), stops: [
							V5GradientStop(color: white.opacity(0.36), location: 0),
							V5GradientStop(color: white.opacity(0.08), location: 0.62),
							V5GradientStop(color: .clear, location: 1),
						]),
						frame: V5Frame(x: 0.18, y: 0.07, width: 0.64, height: 0.28),
						ellipse: true
					),
				],
				border: (white.opacity(0.66), 1),
				shadows: [
					V5Shadow(color: (fill.firstColor).opacity(0.2), blur: 18, y: 6, spread: -2),
					V5Shadow(color: black.opacity(0.14), blur: 6, y: 2),
				],
				insets: [V5Shadow(color: white.opacity(0.25), blur: 5, y: 1), V5Shadow(color: white.opacity(0.16), blur: 5, y: -2)],
				icon: icon ?? white,
				iconFraction: compact,
				playPauseFactor: 34.0 / 42,
				glassIcon: true
			)
		case "glossy":
			let glossy = (button ?? .solid(accent)).firstColor
			return V5ButtonLook(
				layers: [
					V5Layer(paint: .radial(V5Radial(css: "95% 80% at 50% 105%"), stops: [
						V5GradientStop(color: mix(glossy, white, 0.75), location: 0),
						V5GradientStop(color: glossy, location: 0.52),
						V5GradientStop(color: mix(glossy, black, 0.62), location: 1),
					])),
					V5Layer(
						paint: .linear(180, (white.opacity(0.44), 0), (white.opacity(0.06), 0.8), (.clear, 1)),
						frame: V5Frame(x: 0.1, y: 0, width: 0.8, height: 0.46, yPoints: 1.5),
						ellipse: true
					),
				],
				border: (white.opacity(0.22), 1),
				shadows: [V5Shadow(color: black.opacity(0.28), blur: 16, y: 6, spread: -2)],
				insets: [V5Shadow(color: white.opacity(0.55), blur: 1, y: 1), V5Shadow(color: black.opacity(0.38), blur: 6, y: -3)],
				icon: icon ?? white,
				iconFraction: compact,
				playPauseFactor: 34.0 / 42
			)
		case "satin":
			return V5ButtonLook(
				layers: [V5Layer(paint: .linear(145, (white, 0), (.hex(0xE7ECF2), 0.48), (.hex(0xCFD7E2), 1)))],
				border: (white.opacity(0.9), 1),
				shadows: [V5Shadow(color: V5RGBA(r: 15 / 255, g: 23 / 255, b: 42 / 255, a: 0.12), blur: 12, y: 4)],
				insets: [
					V5Shadow(color: white.opacity(0.95), blur: 2, y: 1.5),
					V5Shadow(color: V5RGBA(r: 15 / 255, g: 23 / 255, b: 42 / 255, a: 0.14), blur: 4, y: -2),
				],
				icon: icon ?? accent,
				iconFraction: compact,
				playPauseFactor: 34.0 / 42
			)
		case "matte":
			return V5ButtonLook(
				layers: [
					V5Layer(paint: button ?? .solid(accent)),
					V5Layer(paint: .linear(180, (white.opacity(0.14), 0), (white.opacity(0), 1))),
				],
				border: varBorder,
				shadows: [V5Shadow(color: black.opacity(0.14), blur: 8, y: 2)],
				insets: [V5Shadow(color: white.opacity(0.22), blur: 0, y: 1)],
				icon: icon ?? white,
				iconFraction: compact,
				playPauseFactor: 34.0 / 42
			)
		case "glassmorphism":
			return V5ButtonLook(
				layers: [V5Layer(paint: .linear(145, (white.opacity(0.72), 0), (white.opacity(0.28), 1)))],
				border: varBorder,
				shadows: [V5Shadow(color: V5RGBA(r: 15 / 255, g: 23 / 255, b: 42 / 255, a: 0.12), blur: 12, y: 4)],
				insets: [V5Shadow(color: white.opacity(0.9), blur: 1, y: 1)],
				icon: icon ?? accent,
				iconFraction: iconFraction ?? 0.5
			)
		case "flat":
			let width = V5CSS.length(v("buttonBorderWidth")) ?? 1
			return V5ButtonLook(
				layers: [V5Layer(paint: button ?? .solid(.hex(0x1E1E1E)))],
				border: width > 0 ? (V5CSS.color(v("buttonBorder")) ?? .hex(0xF5F5F5), width) : nil,
				shadows: [],
				insets: [],
				icon: icon ?? white,
				iconFraction: iconFraction ?? 0.5
			)
		default:
			return V5ButtonLook(
				layers: [V5Layer(paint: button ?? .solid(.hex(0x1E1E1E)))],
				border: varBorder,
				shadows: baseShadow,
				insets: [],
				icon: icon ?? white,
				iconFraction: iconFraction ?? 0.5
			)
		}
	}

	/// The sticky bubble (`.ekoo-bubble`, 72 wide): the design's background and border like the button, but
	/// no base shadow, glass's own shadows, a light grey icon on the dark designs, 36.7 wide whatever the design
	static func bubble(design: String, config: EkooV5Config, accent: V5RGBA) -> V5ButtonLook {
		let size = 72.0
		var look = of(design: design, config: config, accent: accent, buttonSize: size)
		let icon = V5CSS.color(config.variable("icon"))
		let white = V5RGBA.white
		switch design {
		case "glass":
			look.shadows = [V5Shadow(color: V5RGBA.black.opacity(0.07), blur: 11.65, y: 12.7)]
			look.insets = [V5Shadow(color: white.opacity(0.93), blur: 1, y: -1.5), V5Shadow(color: white.opacity(0.47), blur: 1.5, y: 1)]
		case "reflet":
			look.shadows = []
		case "flat", "default":
			// `.d-flat` styles the in-page button only: the bubble keeps the base rule
			look = of(design: "default", config: config, accent: accent, buttonSize: size)
			look.shadows = []
		default:
			break
		}
		look.idleShadows = nil
		if ["reflet", "flat", "glossy", "satin"].contains(design) {
			look.icon = icon ?? .hex(0xDCDCDC)
		}
		let iconSize = V5CSS.length(config.variable("buttonIconSize")) ?? V5CSS.fraction(config.variable("buttonIconSize")).map { $0 * size } ?? 36.7
		look.iconFraction = iconSize / size
		look.playPauseFactor = 1
		return look
	}

	/// `color-mix(in srgb, a k, b)`
	static func mix(_ a: V5RGBA, _ b: V5RGBA, _ k: Double) -> V5RGBA {
		V5RGBA(r: a.r * k + b.r * (1 - k), g: a.g * k + b.g * (1 - k), b: a.b * k + b.b * (1 - k), a: a.a * k + b.a * (1 - k))
	}
}
