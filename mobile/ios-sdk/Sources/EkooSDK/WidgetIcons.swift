import Foundation
import CoreGraphics

#if canImport(SwiftUI)
import SwiftUI
#endif

/// The web widget 4.0.0 icons, as SVG path data copied from `widget-4.0.0-standalone.js`
/// (`.ekoo-player-img.*` masks and `.ekoo-icon-book-open`), so mobile draws the same shapes.
enum WidgetIcon {
	struct Definition {
		let viewBox: CGSize
		let paths: [String]
		/// The viewBox's top-left corner, when it is not 0 0
		var origin: CGPoint = .zero
	}

	static let speaker = Definition(
		viewBox: CGSize(width: 30, height: 33),
		paths: ["M20.406 31.64V1.39A1.406 1.406 0 0 0 18.985.015c-.322 0-.634.115-.88.326L8.846 8.265H3.34C1.49 8.272-.007 9.795 0 11.667v9.661c-.027 1.872 1.453 3.41 3.305 3.437h5.54l9.276 7.925a1.384 1.384 0 0 0 1.964-.185c.2-.244.312-.548.32-.864zm2.221-10.457a1.38 1.38 0 0 1-.608-1.845 7.080 7.080 0 0 0 0-5.646 1.38 1.38 0 0 1 .608-1.844 1.353 1.353 0 0 1 1.825.614 9.860 9.860 0 0 1 0 8.106 1.356 1.356 0 0 1-1.825.615m5.615 3.510a1.353 1.353 0 0 1-1.825.615 1.38 1.38 0 0 1-.608-1.845 17.160 17.160 0 0 0 0-13.896 1.38 1.38 0 0 1 .608-1.844 1.353 1.353 0 0 1 1.825.615 19.900 19.900 0 0 1 0 16.355"]
	)

	static let headphonesOne = Definition(
		viewBox: CGSize(width: 33, height: 34),
		paths: ["M32.454 16.77c0-9.244-7.13-16.77-15.9-16.77h-.593C7.19 0 .059 7.526.059 16.77v3.704a5 5 0 0 0-.059.682v8.098a4.675 4.675 0 0 0 4.74 4.603c2.53-.04 4.574-2.074 4.603-4.603v-8.098a4.666 4.666 0 0 0-4.662-4.672c-1.214 0-2.39.474-3.259 1.313V16.77c.01-8.493 6.529-15.397 14.529-15.397h.592c8.01 0 14.529 6.904 14.529 15.397v1.107a4.677 4.677 0 0 0-6.608-.06 4.62 4.62 0 0 0-1.392 3.339v8.098a4.675 4.675 0 0 0 4.602 4.741 4.675 4.675 0 0 0 4.74-4.602v-.534h.02V16.77zM4.672 17.857a3.305 3.305 0 0 1 3.298 3.299v8.098a3.298 3.298 0 1 1-6.597 0v-.395h.06v-8.247a3.3 3.3 0 0 1 3.248-2.755m26.38 11.397a3.298 3.298 0 1 1-6.597 0v-8.098a3.298 3.298 0 1 1 6.598 0z"]
	)

	static let headphonesTwo = Definition(
		viewBox: CGSize(width: 30, height: 32),
		paths: ["M24.303 3.275A14.88 14.88 0 0 0 13.456.097a14.96 14.96 0 0 0-9.967 5.376A15.33 15.33 0 0 0 .043 16.36l.232 3.095v.157l.774 10.226c.043.208.122.407.232.587q.039 0 .039.04c.206.32.55.524.928.548h3.676a4.23 4.23 0 0 0 3.01-1.262 4.34 4.34 0 0 0 1.246-3.048V22.63c0-1.144-.448-2.240-1.246-3.048a4.23 4.23 0 0 0-3.01-1.262H2.52l-.155-2.116a12.96 12.96 0 0 1 2.902-9.217 12.65 12.65 0 0 1 8.428-4.556c3.288-.35 6.581.614 9.178 2.686a12.7 12.7 0 0 1 3.774 4.912 12.9 12.9 0 0 1 1.024 6.137l-.155 2.154H24.11a4.23 4.23 0 0 0-3.01 1.263 4.34 4.34 0 0 0-1.246 3.047v4.075c.01 1.14.462 2.23 1.258 3.036a4.27 4.27 0 0 0 2.999 1.274h3.675c.255 0 .503-.084.705-.24.203-.156.349-.375.417-.622v-.079c0-.078.04-.117.04-.196l1.005-13.516A15.3 15.3 0 0 0 28.75 9.1a15.1 15.1 0 0 0-4.446-5.825z"]
	)

	static let play = Definition(
		viewBox: CGSize(width: 23, height: 30),
		paths: ["M21.967 13.034 3.671.454C2.111-.623 0 .547 0 2.475v25.13c0 1.96 2.111 3.099 3.671 2.024l18.296-12.581c1.377-.917 1.377-3.066 0-4.015"]
	)

	static let pause = Definition(
		viewBox: CGSize(width: 23, height: 29),
		paths: [
			"M19.089 4.64915V22.6738C19.089 24.2936 17.7754 25.6072 16.1556 25.6072C14.5359 25.6072 13.2223 24.2936 13.2223 22.6738V4.64915C13.2223 3.0294 14.5359 1.71582 16.1556 1.71582C17.7754 1.71582 19.089 3.0294 19.089 4.64915Z",
			"M7.47397 4.64915V22.6738C7.47397 24.2936 6.16039 25.6072 4.54063 25.6072C2.92088 25.6072 1.6073 24.2936 1.6073 22.6738V4.64915C1.61718 3.0294 2.93076 1.71582 4.55051 1.71582C6.17026 1.71582 7.48384 3.0294 7.48384 4.64915H7.47397Z"
		]
	)

	/// Lucide "book-open-text", drawn as a 2-unit stroke in a 24x24 box.
	static let bookOpenText = Definition(
		viewBox: CGSize(width: 24, height: 24),
		paths: [
			"M12 7v14", "M16 12h2", "M16 8h2", "M6 12h2", "M6 8h2",
			"M3 18a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1h5a4 4 0 0 1 4 4 4 4 0 0 1 4-4h5a1 1 0 0 1 1 1v13a1 1 0 0 1-1 1h-6a3 3 0 0 0-3 3 3 3 0 0 0-3-3z"
		]
	)

	/// The circle icon for the configured `behavior.icon`, or pause while playing.
	static func circleIcon(_ icon: String, playing: Bool) -> Definition {
		if playing { return pause }
		switch icon {
		case "icon-speaker": return speaker
		case "icon-headphones-one": return headphonesOne
		case "icon-headphones-two": return headphonesTwo
		default: return play
		}
	}

	/// The definition's paths in its own viewBox coordinates.
	static func cgPath(_ definition: Definition) -> CGPath {
		let path = CGMutablePath()
		for data in definition.paths {
			SVGPathParser.append(data, to: path)
		}
		return path
	}
}

/// A minimal SVG path-data reader (all commands, absolute and relative, elliptical arcs as cubic
/// Béziers), enough for the widget's icon set.
enum SVGPathParser {
	static func append(_ data: String, to path: CGMutablePath) {
		var scanner = Tokens(data)
		var current = CGPoint.zero
		var subpathStart = CGPoint.zero
		var lastControl: CGPoint?
		var lastCommand: Character = " "
		var command: Character = " "

		while let next = scanner.nextCommandOrNumber() {
			switch next {
			case .command(let c):
				command = c
				if c == "Z" || c == "z" {
					path.closeSubpath()
					current = subpathStart
					lastControl = nil
					lastCommand = c
					continue
				}
			case .number:
				scanner.rewind()
				// Implicit repetition: after a moveto, extra pairs are linetos.
				if command == "M" { command = "L" } else if command == "m" { command = "l" }
			}

			let relative = command.isLowercase
			func point(_ x: CGFloat, _ y: CGFloat) -> CGPoint {
				relative ? CGPoint(x: current.x + x, y: current.y + y) : CGPoint(x: x, y: y)
			}

			switch command.uppercased().first! {
			case "M":
				guard let x = scanner.number(), let y = scanner.number() else { return }
				current = point(x, y)
				subpathStart = current
				path.move(to: current)
				lastControl = nil
			case "L":
				guard let x = scanner.number(), let y = scanner.number() else { return }
				current = point(x, y)
				path.addLine(to: current)
				lastControl = nil
			case "H":
				guard let x = scanner.number() else { return }
				current = CGPoint(x: relative ? current.x + x : x, y: current.y)
				path.addLine(to: current)
				lastControl = nil
			case "V":
				guard let y = scanner.number() else { return }
				current = CGPoint(x: current.x, y: relative ? current.y + y : y)
				path.addLine(to: current)
				lastControl = nil
			case "C":
				guard let x1 = scanner.number(), let y1 = scanner.number(),
					  let x2 = scanner.number(), let y2 = scanner.number(),
					  let x = scanner.number(), let y = scanner.number() else { return }
				let c1 = point(x1, y1), c2 = point(x2, y2), end = point(x, y)
				path.addCurve(to: end, control1: c1, control2: c2)
				lastControl = c2
				current = end
			case "S":
				guard let x2 = scanner.number(), let y2 = scanner.number(),
					  let x = scanner.number(), let y = scanner.number() else { return }
				let reflected = "CcSs".contains(lastCommand) ? lastControl.map { reflect($0, around: current) } : nil
				let c1 = reflected ?? current
				let c2 = point(x2, y2), end = point(x, y)
				path.addCurve(to: end, control1: c1, control2: c2)
				lastControl = c2
				current = end
			case "Q":
				guard let x1 = scanner.number(), let y1 = scanner.number(),
					  let x = scanner.number(), let y = scanner.number() else { return }
				let c = point(x1, y1), end = point(x, y)
				path.addQuadCurve(to: end, control: c)
				lastControl = c
				current = end
			case "T":
				guard let x = scanner.number(), let y = scanner.number() else { return }
				let c = ("QqTt".contains(lastCommand) ? lastControl.map { reflect($0, around: current) } : nil) ?? current
				let end = point(x, y)
				path.addQuadCurve(to: end, control: c)
				lastControl = c
				current = end
			case "A":
				guard let rx = scanner.number(), let ry = scanner.number(), let rotation = scanner.number(),
					  let largeArc = scanner.flag(), let sweep = scanner.flag(),
					  let x = scanner.number(), let y = scanner.number() else { return }
				let end = point(x, y)
				addArc(to: path, from: current, to: end, rx: rx, ry: ry, rotation: rotation, largeArc: largeArc, sweep: sweep)
				current = end
				lastControl = nil
			default:
				return
			}
			lastCommand = command
		}
	}

	private static func reflect(_ point: CGPoint, around center: CGPoint) -> CGPoint {
		CGPoint(x: 2 * center.x - point.x, y: 2 * center.y - point.y)
	}

	/// SVG endpoint arc → center parameterization (SVG spec F.6.5), then cubic segments of ≤ 90°.
	private static func addArc(
		to path: CGMutablePath, from start: CGPoint, to end: CGPoint,
		rx rxIn: CGFloat, ry ryIn: CGFloat, rotation: CGFloat, largeArc: Bool, sweep: Bool
	) {
		if start == end { return }
		var rx = abs(rxIn), ry = abs(ryIn)
		if rx == 0 || ry == 0 { path.addLine(to: end); return }
		let phi = rotation * .pi / 180
		let cosPhi = cos(phi), sinPhi = sin(phi)
		let dx = (start.x - end.x) / 2, dy = (start.y - end.y) / 2
		let x1p = cosPhi * dx + sinPhi * dy
		let y1p = -sinPhi * dx + cosPhi * dy
		let lambda = (x1p * x1p) / (rx * rx) + (y1p * y1p) / (ry * ry)
		if lambda > 1 { rx *= sqrt(lambda); ry *= sqrt(lambda) }
		let numerator = rx * rx * ry * ry - rx * rx * y1p * y1p - ry * ry * x1p * x1p
		let denominator = rx * rx * y1p * y1p + ry * ry * x1p * x1p
		var coefficient = sqrt(max(numerator / denominator, 0))
		if largeArc == sweep { coefficient = -coefficient }
		let cxp = coefficient * rx * y1p / ry
		let cyp = -coefficient * ry * x1p / rx
		let cx = cosPhi * cxp - sinPhi * cyp + (start.x + end.x) / 2
		let cy = sinPhi * cxp + cosPhi * cyp + (start.y + end.y) / 2

		func angle(_ ux: CGFloat, _ uy: CGFloat, _ vx: CGFloat, _ vy: CGFloat) -> CGFloat {
			let value = atan2(ux * vy - uy * vx, ux * vx + uy * vy)
			return value
		}
		let theta1 = angle(1, 0, (x1p - cxp) / rx, (y1p - cyp) / ry)
		var delta = angle((x1p - cxp) / rx, (y1p - cyp) / ry, (-x1p - cxp) / rx, (-y1p - cyp) / ry)
		if !sweep && delta > 0 { delta -= 2 * .pi } else if sweep && delta < 0 { delta += 2 * .pi }

		let segments = max(Int(ceil(abs(delta) / (.pi / 2))), 1)
		let step = delta / CGFloat(segments)
		let k = 4 / 3 * tan(step / 4)
		func pointOnEllipse(_ t: CGFloat) -> CGPoint {
			CGPoint(
				x: cx + rx * cos(t) * cosPhi - ry * sin(t) * sinPhi,
				y: cy + rx * cos(t) * sinPhi + ry * sin(t) * cosPhi
			)
		}
		func derivative(_ t: CGFloat) -> CGPoint {
			CGPoint(
				x: -rx * sin(t) * cosPhi - ry * cos(t) * sinPhi,
				y: -rx * sin(t) * sinPhi + ry * cos(t) * cosPhi
			)
		}
		var t = theta1
		for index in 0..<segments {
			let t2 = t + step
			let p1 = pointOnEllipse(t), p2 = index == segments - 1 ? end : pointOnEllipse(t2)
			let d1 = derivative(t), d2 = derivative(t2)
			path.addCurve(
				to: p2,
				control1: CGPoint(x: p1.x + k * d1.x, y: p1.y + k * d1.y),
				control2: CGPoint(x: p2.x - k * d2.x, y: p2.y - k * d2.y)
			)
			t = t2
		}
	}

	private struct Tokens {
		enum Token { case command(Character), number }

		private let chars: [Character]
		private var index = 0
		private var lastTokenStart = 0

		init(_ data: String) { chars = Array(data) }

		private mutating func skipSeparators() {
			while index < chars.count, chars[index] == " " || chars[index] == "," || chars[index].isNewline || chars[index] == "\t" {
				index += 1
			}
		}

		mutating func nextCommandOrNumber() -> Token? {
			skipSeparators()
			guard index < chars.count else { return nil }
			lastTokenStart = index
			let c = chars[index]
			if c.isLetter && c != "e" && c != "E" {
				index += 1
				return .command(c)
			}
			return .number
		}

		mutating func rewind() { index = lastTokenStart }

		/// Arc flags may be written without separators ("a1 1 0 0110 10").
		mutating func flag() -> Bool? {
			skipSeparators()
			guard index < chars.count, chars[index] == "0" || chars[index] == "1" else { return nil }
			defer { index += 1 }
			return chars[index] == "1"
		}

		mutating func number() -> CGFloat? {
			skipSeparators()
			let start = index
			if index < chars.count, chars[index] == "-" || chars[index] == "+" { index += 1 }
			var seenDot = false
			var seenDigit = false
			while index < chars.count {
				let c = chars[index]
				if c.isNumber {
					seenDigit = true
					index += 1
				} else if c == "." && !seenDot {
					seenDot = true
					index += 1
				} else if (c == "e" || c == "E") && seenDigit {
					index += 1
					if index < chars.count, chars[index] == "-" || chars[index] == "+" { index += 1 }
				} else {
					break
				}
			}
			guard seenDigit, let value = Double(String(chars[start..<index])) else {
				index = start
				return nil
			}
			return CGFloat(value)
		}
	}
}

#if canImport(SwiftUI)
/// An icon from `WidgetIcon`, scaled to fit its frame like a CSS `mask-size: contain`.
struct WidgetIconShape: Shape {
	let definition: WidgetIcon.Definition

	func path(in rect: CGRect) -> Path {
		let scale = min(rect.width / definition.viewBox.width, rect.height / definition.viewBox.height)
		let width = definition.viewBox.width * scale
		let height = definition.viewBox.height * scale
		var transform = CGAffineTransform(
			translationX: rect.minX + (rect.width - width) / 2,
			y: rect.minY + (rect.height - height) / 2
		)
		.scaledBy(x: scale, y: scale)
		.translatedBy(x: -definition.origin.x, y: -definition.origin.y)
		guard let scaled = WidgetIcon.cgPath(definition).copy(using: &transform) else { return Path() }
		return Path(scaled)
	}
}
#endif
