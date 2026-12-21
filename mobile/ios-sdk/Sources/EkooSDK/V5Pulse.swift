import SwiftUI

/// The pulses of the play button at rest (`.pulse-<position>.pulse-d-<density>`), as their keyframes compute them.
struct V5PulseSpec: Equatable, Sendable {
	/// outside, inside, halo or heartbeat
	var position: String
	/// light, normal or strong
	var density: String
	/// `--pulse`: the outside pulses
	var color: V5RGBA
	/// `--pulse-in`: the inside pulse
	var inColor: V5RGBA

	/// `--pulse-dur`
	var duration: Double {
		switch density {
		case "light": return 2.8
		case "strong": return 1.6
		default: return 2.2
		}
	}

	/// `--pulse-op`
	var opacity: Double {
		switch density {
		case "light": return 0.45
		case "strong": return 0.9
		default: return 0.68
		}
	}

	/// `--pulse-to`, `--pulse-halo-to`, `--pulse-spread`: 1.28, 1.22 and 8 in page on a phone; the bubble's
	/// are bigger (`.ekoo-sticky`: 1.65, 1.38, 22)
	var scaleTo = 1.28
	var haloTo = 1.22
	var spread = 8.0

	/// The bubble's pulses
	func sticky() -> V5PulseSpec {
		var spec = self
		spec.scaleTo = 1.65
		spec.haloTo = 1.38
		spec.spread = 22
		return spec
	}

	/// One ring at a time: its scale about the button's center and its opacity; for the heartbeat, the width of
	/// its ring and the alpha of its color
	struct Ring: Equatable {
		var scale: Double
		var opacity: Double
		var width: Double = 0
	}

	/// The rings to draw at [time] seconds
	func rings(at time: Double) -> [Ring] {
		let duration = duration
		let opacity = opacity
		func phase(_ shift: Double, of length: Double) -> Double {
			var p = (time / length + shift).truncatingRemainder(dividingBy: 1)
			if p < 0 { p += 1 }
			return p
		}
		switch position {
		case "outside":
			// `ekoo-pulse-out`, the rings spread over the period (`animation-delay: dur * -k/n`)
			let count = density == "light" ? 1 : density == "strong" ? 3 : 2
			return (0..<count).map { k in
				let p = phase(Double(k) / Double(count), of: duration)
				let ease = V5Ease.outQuint
				let scale = 0.98 + (scaleTo - 0.98) * ease(p)
				let alpha = p < 0.18 ? opacity * ease(p / 0.18) : opacity * (1 - ease((p - 0.18) / 0.82))
				return Ring(scale: scale, opacity: alpha)
			}
		case "halo":
			// `ekoo-pulse-halo`, dur × 1.2, ease-in-out to the middle and back
			let p = phase(0, of: duration * 1.2)
			let x = p < 0.5 ? V5Ease.inOut(p * 2) : 1 - V5Ease.inOut((p - 0.5) * 2)
			let peak = min(1, opacity * 1.15)
			return [Ring(scale: 1.02 + (haloTo - 1.02) * x, opacity: 0.36 + (peak - 0.36) * x)]
		case "heartbeat":
			// `ekoo-pulse-v4`: a box-shadow ring growing to 8 while it fades, the second a quarter later
			return [0.0, -0.25].map { shift in
				let p = phase(shift, of: duration)
				guard p < 0.7 else { return Ring(scale: 1, opacity: 0, width: 0) }
				let x = V5Ease.out(p / 0.7)
				return Ring(scale: 1, opacity: opacity * 0.65 * (1 - x), width: spread * x)
			}
		case "inside":
			// `ekoo-pulse-in`, ease-in-out: grows from 0.58, shows at 35 %
			let p = phase(0, of: duration)
			let scale = 0.58 + 0.42 * V5Ease.inOut(p)
			let alpha = p < 0.35 ? opacity * V5Ease.inOut(p / 0.35) : opacity * (1 - V5Ease.inOut((p - 0.35) / 0.65))
			return [Ring(scale: scale, opacity: alpha)]
		default:
			return []
		}
	}
}

/// CSS timing functions
enum V5Ease {
	/// `cubic-bezier(0.22, 1, 0.36, 1)`
	static func outQuint(_ x: Double) -> Double { bezier(0.22, 1, 0.36, 1, x) }
	/// `ease-in-out`
	static func inOut(_ x: Double) -> Double { bezier(0.42, 0, 0.58, 1, x) }
	/// `ease-out`
	static func out(_ x: Double) -> Double { bezier(0, 0, 0.58, 1, x) }

	/// The y of a CSS cubic-bezier at [x], solved by bisection
	static func bezier(_ x1: Double, _ y1: Double, _ x2: Double, _ y2: Double, _ x: Double) -> Double {
		if x <= 0 { return 0 }
		if x >= 1 { return 1 }
		func curve(_ t: Double, _ a: Double, _ b: Double) -> Double {
			3 * a * t * (1 - t) * (1 - t) + 3 * b * t * t * (1 - t) + t * t * t
		}
		var low = 0.0
		var high = 1.0
		for _ in 0..<40 {
			let mid = (low + high) / 2
			if curve(mid, x1, x2) < x { low = mid } else { high = mid }
		}
		return curve((low + high) / 2, y1, y2)
	}
}

private struct V5AnimationsPausedKey: EnvironmentKey {
	static let defaultValue = false
}

extension EnvironmentValues {
	/// The widget out of the window (scrolled away): its endless animations (pulses, bars) stop, and resume
	/// where their clock is when it comes back
	var v5AnimationsPaused: Bool {
		get { self[V5AnimationsPausedKey.self] }
		set { self[V5AnimationsPausedKey.self] = newValue }
	}
}

/// The outside pulses (outside, halo, heartbeat), drawn behind the button.
struct V5PulseView: View {
	@Environment(\.accessibilityReduceMotion) private var reduceMotion
	@Environment(\.v5AnimationsPaused) private var paused
	let spec: V5PulseSpec
	let size: Double
	/// nil: a circle
	let radius: Double?

	var body: some View {
		let room = size * 0.6
		if !reduceMotion {
			TimelineView(.animation(paused: paused)) { timeline in
				let rings = spec.rings(at: timeline.date.timeIntervalSinceReferenceDate)
				Canvas { context, canvasSize in
					let center = CGPoint(x: canvasSize.width / 2, y: canvasSize.height / 2)
					for ring in rings where ring.opacity > 0.001 {
						draw(ring, center: center, context: context)
					}
				}
			}
			.frame(width: size + room * 2, height: size + room * 2)
			.allowsHitTesting(false)
			.accessibilityHidden(true)
		}
	}

	private func draw(_ ring: V5PulseSpec.Ring, center: CGPoint, context: GraphicsContext) {
		var context = context
		switch spec.position {
		case "heartbeat":
			guard ring.width > 0 else { return }
			let box = CGRect(x: center.x - size / 2, y: center.y - size / 2, width: size, height: size)
				.insetBy(dx: -ring.width / 2, dy: -ring.width / 2)
			let path = V5PillShape(radius: radius.map { $0 + ring.width / 2 }).path(in: box)
			context.stroke(path, with: .color(Color(spec.color.opacity(ring.opacity))), lineWidth: ring.width)
		case "halo":
			// `inset: -4px`, blurred 6
			let side = (size + 8) * ring.scale
			let box = CGRect(x: center.x - side / 2, y: center.y - side / 2, width: side, height: side)
			context.opacity = ring.opacity
			context.addFilter(.blur(radius: 6))
			context.clip(to: V5PillShape(radius: radius.map { ($0 + 4) * ring.scale }).path(in: box))
			V5Draw.paint(.radial(V5Radial(css: "circle"), stops: [
				V5GradientStop(color: spec.color.opacity(0.64), location: 0.38),
				V5GradientStop(color: spec.color.opacity(0.36), location: 0.64),
				V5GradientStop(color: .clear, location: 0.92),
			]), in: box, context: context)
		default:
			let side = size * ring.scale
			let box = CGRect(x: center.x - side / 2, y: center.y - side / 2, width: side, height: side)
			context.opacity = ring.opacity
			context.clip(to: V5PillShape(radius: radius.map { $0 * ring.scale }).path(in: box))
			V5Draw.paint(.radial(V5Radial(css: "circle"), stops: [
				V5GradientStop(color: .clear, location: 0.46),
				V5GradientStop(color: spec.color.opacity(0.38), location: 0.72),
				V5GradientStop(color: spec.color.opacity(0.18), location: 0.84),
				V5GradientStop(color: .clear, location: 1),
			]), in: box, context: context)
		}
	}
}

/// The inside pulse, over the button's background and under its icon (`inset: 2px`, blurred 2).
struct V5PulseInView: View {
	@Environment(\.accessibilityReduceMotion) private var reduceMotion
	@Environment(\.v5AnimationsPaused) private var paused
	let spec: V5PulseSpec
	let size: Double
	let radius: Double?

	var body: some View {
		if !reduceMotion {
			TimelineView(.animation(paused: paused)) { timeline in
				let ring = spec.rings(at: timeline.date.timeIntervalSinceReferenceDate).first
				Canvas { context, canvasSize in
					guard let ring, ring.opacity > 0.001 else { return }
					var context = context
					let side = (size - 4) * ring.scale
					let box = CGRect(x: (canvasSize.width - side) / 2, y: (canvasSize.height - side) / 2, width: side, height: side)
					context.opacity = ring.opacity
					context.addFilter(.blur(radius: 2))
					context.clip(to: V5PillShape(radius: radius.map { max(0, $0 - 2) * ring.scale }).path(in: box))
					let color = spec.inColor
					V5Draw.paint(.radial(V5Radial(css: "circle"), stops: [
						V5GradientStop(color: color.opacity(0.08), location: 0),
						V5GradientStop(color: color.opacity(0.34), location: 0.36),
						V5GradientStop(color: color.opacity(0.84), location: 0.65),
						V5GradientStop(color: color.opacity(0.36), location: 0.82),
						V5GradientStop(color: color.opacity(0.09), location: 1),
					]), in: box, context: context)
				}
			}
			.frame(width: size, height: size)
			.allowsHitTesting(false)
			.accessibilityHidden(true)
		}
	}
}
