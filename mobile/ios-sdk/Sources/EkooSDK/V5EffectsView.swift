#if canImport(SwiftUI)
import SwiftUI

/// Outer `box-shadow`s of a pill: spread, hard when their blur is 0, outside the pill only.
struct V5BoxShadows: View {
	let shadows: [V5Shadow]
	/// nil: round ends
	let radius: Double?

	private static let room: CGFloat = 48

	var body: some View {
		let room = Self.room
		Canvas { context, size in
			let box = CGRect(x: room, y: room, width: size.width - 2 * room, height: size.height - 2 * room)
			var outside = Path(CGRect(origin: .zero, size: size))
			outside.addPath(V5PillShape(radius: radius).path(in: box))
			for shadow in shadows {
				var layer = context
				layer.clip(to: outside, style: FillStyle(eoFill: true))
				if shadow.blur > 0 { layer.addFilter(.blur(radius: shadow.blur / 2)) }
				let spread = box.insetBy(dx: -shadow.spread, dy: -shadow.spread)
				let shape = V5PillShape(radius: radius.map { max(0, $0 + shadow.spread) })
				layer.fill(shape.path(in: spread).offsetBy(dx: 0, dy: shadow.y), with: .color(Color(shadow.color)))
			}
		}
		.padding(-room)
		.allowsHitTesting(false)
		.accessibilityHidden(true)
	}
}

/// The pill's shadow: the free CSS's when it sets one, else the widget's own
struct V5PillShadow: ViewModifier {
	let custom: [V5Shadow]?
	let radius: Double?
	let enabled: Bool

	func body(content: Content) -> some View {
		if let custom {
			content.background(V5BoxShadows(shadows: custom, radius: radius))
		} else {
			content.shadow(color: enabled ? Color(red: 37 / 255, green: 45 / 255, blue: 69 / 255).opacity(0.08) : .clear, radius: 10, y: 4)
		}
	}
}

/// A surface wider than its pill (`background-size`), slid along it (`background-position`)
struct V5SlidingFill: View {
	let paint: V5Paint
	let shape: V5PillShape
	/// The surface's width, as a fraction of the pill's; nil: the pill's
	let size: Double?
	let position: Double

	var body: some View {
		if let size, size > 1 {
			GeometryReader { proxy in
				V5PaintFill(paint: paint, shape: Rectangle())
					.frame(width: proxy.size.width * size, height: proxy.size.height)
					.offset(x: -(size - 1) * proxy.size.width * position)
			}
			.clipShape(shape)
		} else {
			V5PaintFill(paint: paint, shape: shape)
		}
	}
}

extension V5CSSEffects {
	/// The pill's look at rest, or open: the open rules over the rest ones
	func pill(open: Bool) -> V5BoxEffect { open ? pillOpen.over(pill) : pill }
	func surface(open: Bool) -> V5BoxEffect { open ? surfaceOpen.over(surface) : surface }
	func button(open: Bool) -> V5BoxEffect { open ? buttonOpen.over(button) : button }
}

extension V5TextEffect {
	/// The font of a text, its effect over its style
	func font(family: String, size: Double, weight: Int) -> Font {
		widgetFont(name: fontFamily ?? family, size: self.size ?? size, weight: self.weight ?? weight)
	}
}

extension Text {
	/// A text drawn with its free-CSS look over its style
	static func v5(_ value: String, style: V5TextStyle, effect: V5TextEffect, family: String) -> Text {
		let size = effect.size ?? style.size
		return Text(effect.text(value))
			.font(effect.font(family: family, size: style.size, weight: style.weight))
			.tracking(effect.tracking(size: size))
	}
}
#endif
