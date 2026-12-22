#if canImport(SwiftUI)
import SwiftUI

/// The in-page widget 5.0.0 with `playerLayout: compact`: a capsule with the button and its hook, and no player.
/// Played, it fills with its progress and a ring goes round the button; the hook stays, its time counting up.
/// Without a hook (no text, no duration) it is the button alone. As the web's `.player-compact` rules draw it.
struct V5CompactContent: View {
	@Environment(\.widgetLabels) private var labels
	@ObservedObject var viewModel: WidgetViewModel
	let resolved: ResolvedWidgetData
	let config: EkooV5Config
	let tokens: V5Tokens
	/// `animationDuration: short`: the pulses and the bars stop after 5 seconds
	@State private var animationsStopped = false

	private var isPlaying: Bool { if case .playing = viewModel.state { return true } else { return false } }
	private var isPaused: Bool { if case .paused = viewModel.state { return true } else { return false } }
	/// Open while it plays or is paused (no options here), or `alwaysOpen`
	private var isOpen: Bool {
		viewModel.styleContext.behavior.alwaysOpen || isPlaying || isPaused || viewModel.isTranscriptPresented
	}

	/// A text, or the duration: a compact widget shows its duration as its hook
	private var hasHook: Bool {
		!config.closedStateMainText.isEmpty || !config.closedStateSecondaryText.isEmpty || config.showDuration
	}

	private var avatarURL: URL? { V5InPageViewSupport.avatarURL(config: config, resolved: resolved) }
	private var avatarLayout: String { config.avatarLayout }
	private var b: Double { tokens.buttonSize }
	/// `--pill-pad`: 4 around the button, none for the button alone
	private var pad: Double { hasHook ? 4 : 0 }

	var body: some View {
		Group {
			if hasHook {
				capsule
			} else {
				media(open: isOpen)
					.frame(height: b)
			}
		}
		.frame(maxWidth: .infinity, alignment: .leading)
		.task(id: config.shortAnimation) {
			guard config.shortAnimation else { return }
			try? await Task.sleep(nanoseconds: 5_000_000_000)
			animationsStopped = true
		}
	}

	// MARK: Capsule

	/// On a phone its mobile width (`100%` the whole width); 320 when it only has a desktop width; else its content's
	private enum Width { case fit, full, fixed(Double) }

	private var width: Width {
		if let mobile = config.variable("mobileWidth") {
			return mobile == "100%" ? .full : V5CSS.length(mobile).map { .fixed($0) } ?? .fit
		}
		return config.variable("width") == nil ? .fit : .fixed(320)
	}

	private var fitsContent: Bool { if case .fit = width { return true } else { return false } }

	@ViewBuilder
	private var capsule: some View {
		let open = isOpen
		let shape = V5PillShape(radius: tokens.radius)
		let effect = tokens.effects.pill(open: open)
		let height = b + pad * 2 + tokens.borderWidth * 2
		let row = HStack(spacing: 0) {
			media(open: open)
			if config.showBars {
				V5HookBars(
					color: open ? tokens.openAccent : tokens.accent,
					// Open and paused: still
					stopped: animationsStopped || (open && !isPlaying),
					count: 3,
					barWidth: 2,
					barHeight: 11,
					spacing: 2,
					period: isPlaying ? 1.1 : 2.2,
					restOpacity: 1
				)
				.frame(height: 12)
				.padding(.leading, 8)
			}
			hook
				.padding(.leading, 8)
				.padding(.trailing, 12)
		}
		.padding(.leading, pad)
		.padding(tokens.borderWidth)
		.frame(height: height)

		Group {
			switch width {
			case .fit: row
			case .full: row.frame(maxWidth: .infinity, alignment: .leading)
			case .fixed(let value): row.frame(maxWidth: value, alignment: .leading)
			}
		}
		.background(
			ZStack(alignment: .leading) {
				V5SlidingFill(paint: tokens.surface, shape: shape, size: effect.backgroundSize, position: effect.backgroundPosition ?? 0)
					.animation(.timingCurve(0.22, 1, 0.36, 1, duration: 0.65), value: open)
				openSurface(open: open, shape: shape)
				// Its progress (`::after`): the open accent at 14 %, under its content
				GeometryReader { proxy in
					PlaybackProgressReader(progress: viewModel.progress) { progress in
						Rectangle()
							.fill(Color(tokens.openAccent.opacity(0.14)))
							.frame(width: proxy.size.width * min(max(progress.progressRatio, 0), 1))
							.animation(.linear(duration: 0.12), value: progress.progressRatio)
					}
				}
				.clipShape(shape)
			}
		)
		.overlay(
			shape.strokeBorder(Color(effect.border ?? (open ? tokens.openAccent : tokens.border)), lineWidth: effect.borderWidth ?? tokens.borderWidth)
		)
		.compositingGroup()
		.modifier(V5PillShadow(custom: effect.shadows, radius: tokens.radius, enabled: config.playerShadow))
		.offset(y: effect.translateY ?? 0)
		.contentShape(shape)
		// Like the web's container click: anywhere plays or pauses
		.onTapGesture { toggle() }
	}

	/// The open surface over the closed one (`.ekoo-pill::before`), revealed as `surfaceTransition` says
	@ViewBuilder
	private func openSurface(open: Bool, shape: V5PillShape) -> some View {
		let transition = config.surfaceTransition
		let effect = tokens.effects.surface(open: open)
		let fill = V5SlidingFill(paint: tokens.openSurface, shape: shape, size: effect.backgroundSize, position: effect.backgroundPosition ?? 0)
		switch transition {
		case "fade", "none":
			fill
				.opacity(open ? 1 : 0)
				.animation(transition == "none" ? nil : .timingCurve(0.22, 1, 0.36, 1, duration: 0.5), value: open)
		default:
			let irisX = tokens.borderWidth + pad + b / 2
			fill
				.clipShape(V5RevealShape(kind: transition, progress: open ? 1 : 0, irisX: irisX, reverse: false))
				.animation(
					.timingCurve(0.22, 1, 0.36, 1, duration: transition == "iris" || transition == "radial" ? 0.55 : 0.5),
					value: open
				)
		}
	}

	// MARK: Hook

	/// The main text over the secondary one and the time; with no secondary text, the time at the end of the main
	/// one's line
	@ViewBuilder
	private var hook: some View {
		let main = config.closedStateMainText
		let secondary = config.closedStateSecondaryText
		if secondary.isEmpty {
			HStack(spacing: fitsContent ? 10 : 0) {
				if !main.isEmpty {
					text(main, tokens.hook, tokens.effects.hookMain)
					// With a set width, the time at the end of the line; else right after the text
					if !fitsContent, config.showDuration { Spacer(minLength: 10) }
				}
				time
			}
			.accessibilityHidden(true)
		} else {
			VStack(alignment: .leading, spacing: 0) {
				if !main.isEmpty {
					text(main, tokens.hook, tokens.effects.hookMain)
						.frame(height: tokens.hook.size * 1.25)
				}
				HStack(spacing: 0) {
					text(secondary, tokens.sub, tokens.effects.hookSub)
					if config.showDuration, viewModel.totalDurationMs > 0 {
						Text("·")
							.font(font(tokens.sub.size, 400))
							.foregroundColor(Color(tokens.sub.color).opacity(0.55))
							.padding(.horizontal, 6)
						time
					}
				}
				.frame(height: tokens.sub.size * 1.25)
			}
			.accessibilityHidden(true)
		}
	}

	/// The whole duration, then the elapsed time once a listen started; the open accent while it plays
	@ViewBuilder
	private var time: some View {
		if config.showDuration, viewModel.totalDurationMs > 0 {
			let color = isPlaying
				? tokens.openAccent
				: config.variable("hookColor") != nil ? tokens.ink : tokens.ink.opacity(0.78)
			PlaybackProgressReader(progress: viewModel.progress) { progress in
				let started = progress.positionMs > 0 || isPlaying
				Text.v5(
					V5InPageViewSupport.clock(started ? progress.positionMs : viewModel.totalDurationMs),
					style: V5TextStyle(color: color, size: 11, weight: 600),
					effect: tokens.effects.time,
					family: tokens.fontFamily
				)
			}
				.monospacedDigit()
				.foregroundColor(Color(color))
				.lineLimit(1)
				.fixedSize()
		}
	}

	// MARK: Button and photo

	/// On a phone the photo shows open (`open`, and `hover` with no hover), or all the time (`always`)
	private func avatarShown(open: Bool) -> Bool {
		avatarURL != nil && (config.avatarVisibility == "always" || open)
	}

	/// The button, its ring, and the photo beside it, as big as the button (`--avatar: var(--b)`)
	private func media(open: Bool) -> some View {
		let shown = avatarShown(open: open)
		let beside = avatarLayout != "overlay" && avatarURL != nil
		let width = beside && shown ? b + b + (avatarLayout == "inline" ? 8 : -10) : b
		let overlay = avatarLayout == "overlay" && avatarURL != nil
		// Playing with no bars beside it, or a photo in it: three bars in the button
		let barsInButton = isPlaying && ((hasHook && !config.showBars) || (!hasHook && overlay))
		return ZStack(alignment: .leading) {
			if beside, let url = avatarURL {
				let start = avatarLayout == "inline" ? b + 8 : b - 10
				V5Avatar(url: url, radius: tokens.buttonRadius)
					.frame(width: b, height: b)
					.scaleEffect(shown ? 1 : 0.85)
					.offset(x: start + (shown ? 0 : -28))
					.opacity(shown ? 1 : 0)
					.accessibilityHidden(true)
			}
			if beside, shown, avatarLayout == "overlap", tokens.cutoutWidth > 0 {
				let ring = b + tokens.cutoutWidth * 2
				V5PillShape(radius: tokens.buttonRadius.map { $0 + tokens.cutoutWidth })
					.fill(Color(open ? tokens.openCutout : tokens.cutout))
					.frame(width: ring, height: ring)
					.offset(x: -tokens.cutoutWidth)
			}
			V5PlayButton(
				tokens: tokens,
				icon: barsInButton ? "bars" : isPlaying ? "pause" : open ? "play" : config.buttonIcon,
				open: open,
				pulse: open || animationsStopped ? nil : tokens.pulse,
				overlayAvatar: overlay ? avatarURL : nil,
				overlayShown: shown,
				action: toggle
			)
			.modifier(V5EndBounce(playing: isPlaying))
			.overlay { ring(open: open, overlay: overlay) }
			.accessibilityLabel(isPlaying ? labels.pause : labels.play)
		}
		.frame(width: width, height: b, alignment: .leading)
		.animation(.timingCurve(0, 0, 0.58, 1, duration: 0.2), value: shown)
	}

	/// The progress ring round the button (`.ekoo-btn-ring`), 4 out of it (3 with a photo beside a hook)
	@ViewBuilder
	private func ring(open: Bool, overlay: Bool) -> some View {
		let active = open || isPlaying
		// Beside a hook only with a photo; alone, always round a photo in the button
		let drawn = hasHook ? avatarURL != nil : true
		let shown = hasHook ? active : (active || overlay)
		if drawn {
			let idlePhoto = !hasHook && overlay && !active
			let out: Double = hasHook ? 3 : 4
			PlaybackProgressReader(progress: viewModel.progress) { progress in
				V5ButtonRing(
					ratio: progress.progressRatio,
					track: idlePhoto ? tokens.accent.mixed(with: .white, amount: 0.15) : tokens.accent.opacity(0.32),
					arc: hasHook ? tokens.openAccent : tokens.accent,
					showsArc: !idlePhoto,
					cornerRadius: V5ButtonRing.cornerRadius(config.variable("buttonBorderRadius"))
				)
			}
			.frame(width: b + out * 2, height: b + out * 2)
			.opacity(shown ? 1 : 0)
			.animation(.easeOut(duration: 0.2), value: shown)
		}
	}

	private func toggle() {
		if isPlaying {
			viewModel.pause()
		} else {
			viewModel.play()
		}
	}

	// MARK: Text

	private func font(_ size: Double, _ weight: Int) -> Font {
		widgetFont(name: tokens.fontFamily, size: size, weight: weight)
	}

	private func text(_ value: String, _ style: V5TextStyle, _ effect: V5TextEffect) -> some View {
		Text.v5(value, style: style, effect: effect, family: tokens.fontFamily)
			.foregroundColor(Color(style.color))
			.lineLimit(1)
			.truncationMode(.tail)
	}
}

/// The compact button's ring: a 56 box, its middle at 26 from the center, 3 wide; a rounded square when the
/// button's radius is under 24 (`_buildRingHTML('ekoo-btn-ring', 56, 2, 52, 26, 24, 52 / 48)`)
struct V5ButtonRing: View {
	let ratio: Double
	let track: V5RGBA
	let arc: V5RGBA
	var showsArc = true
	/// nil: a circle
	let cornerRadius: Double?

	/// The square's corner in the 56 box, from `buttonBorderRadius`; nil for a circle
	static func cornerRadius(_ raw: String?) -> Double? {
		guard let raw = raw?.trimmingCharacters(in: .whitespacesAndNewlines).lowercased(),
			raw.hasSuffix("px"), let value = Double(raw.dropLast(2)), value < 24
		else { return nil }
		return max(0, min(26, (value * 52 / 48 * 10).rounded() / 10))
	}

	var body: some View {
		GeometryReader { proxy in
			let unit = proxy.size.width / 56
			let path = Self.path(in: CGRect(x: 2 * unit, y: 2 * unit, width: 52 * unit, height: 52 * unit), radius: cornerRadius.map { $0 * unit })
			ZStack {
				path.stroke(Color(track), lineWidth: 3 * unit)
				if showsArc {
					path.trim(from: 0, to: min(max(ratio, 0), 1))
						.stroke(Color(arc), style: StrokeStyle(lineWidth: 3 * unit, lineCap: .round))
						.opacity(ratio > 0 ? 1 : 0)
						.animation(.linear(duration: 0.1), value: ratio)
				}
			}
		}
		.allowsHitTesting(false)
		.accessibilityHidden(true)
	}

	/// From the top's middle for a circle, from the top-left corner's end for a square, clockwise
	static func path(in rect: CGRect, radius: Double?) -> Path {
		var path = Path()
		guard let radius else {
			path.addArc(center: CGPoint(x: rect.midX, y: rect.midY), radius: rect.width / 2, startAngle: .degrees(-90), endAngle: .degrees(270), clockwise: false)
			return path
		}
		let r = min(radius, rect.width / 2)
		path.move(to: CGPoint(x: rect.minX + r, y: rect.minY))
		path.addLine(to: CGPoint(x: rect.maxX - r, y: rect.minY))
		path.addArc(center: CGPoint(x: rect.maxX - r, y: rect.minY + r), radius: r, startAngle: .degrees(-90), endAngle: .degrees(0), clockwise: false)
		path.addLine(to: CGPoint(x: rect.maxX, y: rect.maxY - r))
		path.addArc(center: CGPoint(x: rect.maxX - r, y: rect.maxY - r), radius: r, startAngle: .degrees(0), endAngle: .degrees(90), clockwise: false)
		path.addLine(to: CGPoint(x: rect.minX + r, y: rect.maxY))
		path.addArc(center: CGPoint(x: rect.minX + r, y: rect.maxY - r), radius: r, startAngle: .degrees(90), endAngle: .degrees(180), clockwise: false)
		path.addLine(to: CGPoint(x: rect.minX, y: rect.minY + r))
		path.addArc(center: CGPoint(x: rect.minX + r, y: rect.minY + r), radius: r, startAngle: .degrees(180), endAngle: .degrees(270), clockwise: false)
		path.closeSubpath()
		return path
	}
}

#endif
