#if canImport(SwiftUI)
import SwiftUI

/// The icons of widget 5.0.0 (`view/tokens.js`), as their SVG path data.
enum V5Icon {
	static let headset = WidgetIcon.Definition(
		viewBox: CGSize(width: 24, height: 24),
		paths: ["M11.433 3.048C6.92 3.34 3.5 7.298 3.5 11.822v6.318c0 1.568 1.266 2.833 2.833 2.833h.945c1.039 0 1.889-.85 1.889-1.889v-3.777c0-1.04-.85-1.89-1.89-1.89h-.273c-.892 0-1.615-.722-1.615-1.614 0-3.627 2.795-6.781 6.413-6.885.884-.027 1.765.124 2.59.445.826.32 1.578.803 2.213 1.42s1.14 1.354 1.485 2.17.521 1.69.521 2.576c0 1.043-.846 1.889-1.889 1.889-1.039 0-1.889.85-1.889 1.889v3.777c0 1.04.85 1.89 1.89 1.89h.944c1.567 0 2.833-1.266 2.833-2.834v-6.611c0-4.883-4.118-8.802-9.067-8.481"]
	)
	/// Five rounded bars (`rect`s with `rx` 1.15)
	static let waves = WidgetIcon.Definition(
		viewBox: CGSize(width: 24, height: 24),
		paths: [(2.85, 9.0, 6.0), (6.8, 6.5, 11.0), (10.85, 4.0, 16.0), (14.9, 6.5, 11.0), (18.85, 9.0, 6.0)].map { x, y, h in
			let r = 1.15
			return "M\(x + r) \(y)h0a\(r) \(r) 0 0 1 \(r) \(r)v\(h - 2 * r)a\(r) \(r) 0 0 1 -\(r) \(r)h0a\(r) \(r) 0 0 1 -\(r) -\(r)v-\(h - 2 * r)a\(r) \(r) 0 0 1 \(r) -\(r)z"
		}
	)
	static let play = WidgetIcon.Definition(
		viewBox: CGSize(width: 24, height: 24),
		paths: ["M19.102 11.098c.694.4.694 1.403 0 1.804l-10.204 5.89c-.694.401-1.562-.1-1.562-.902V6.11c0-.802.868-1.303 1.562-.902z"]
	)
	static let pause = WidgetIcon.Definition(
		viewBox: CGSize(width: 24, height: 24),
		paths: ["M7.92 19.144c1.122 0 2.04-.919 2.04-2.041V6.898c0-1.122-.918-2.04-2.04-2.04s-2.041.918-2.041 2.04v10.205c0 1.122.918 2.04 2.04 2.04m6.122-12.246v10.205c0 1.122.919 2.04 2.041 2.04s2.041-.918 2.041-2.04V6.898c0-1.122-.918-2.04-2.04-2.04s-2.042.918-2.042 2.04"]
	)
	/// Stroked (1.5)
	static let book = WidgetIcon.Definition(
		viewBox: CGSize(width: 18, height: 16),
		paths: ["M428 54.7992C428.755 53.792 429.6 53.1992 431.2 53.1992H432.32C434.054 53.1992 434.922 53.1992 435.461 53.7384 436 54.2768 436 55.1432 436 56.8792V61.1192C436 62.8536 436 63.7216 435.461 64.26 434.922 64.7992 434.054 64.7992 432.32 64.7992H430.44C429.865 64.7991 429.307 64.9984 428.862 65.363 428.418 65.7277 428.113 66.2352 428 66.7992 427.887 66.2352 427.582 65.7277 427.138 65.363 426.693 64.9984 426.135 64.7991 425.56 64.7992H423.68C421.944 64.7992 421.078 64.7992 420.539 64.26 420 63.7216 420 62.8536 420 61.1192V56.8792C420 55.1432 420 54.2768 420.539 53.7384 421.078 53.1992 421.946 53.1992 423.68 53.1992H424.8C426.4 53.1992 427.245 53.792 428 54.7992ZM428 66.7992V54.7992M430.943 60.8969H433.343M430.8 57.3695H433.2M422.943 60.8969H425.343M422.8 57.3695H425.2"],
		origin: CGPoint(x: 419, y: 52)
	)
	/// Stroked (2)
	static let chevron = WidgetIcon.Definition(
		viewBox: CGSize(width: 14, height: 8),
		paths: ["M308 49 314 55 320 49"],
		origin: CGPoint(x: 307, y: 48)
	)
	/// Widget 5.0.0's `V5_WAVE_BARS`: the wave's bar heights, in % of the track
	static let waveBars: [Double] = [
		24, 38, 62, 46, 78, 92, 56, 36, 68, 96, 74, 44, 30, 58, 86, 72, 42, 28, 52, 82, 94, 66, 38, 58,
		80, 62, 40, 74, 88, 54, 34, 56, 70, 44, 28, 48, 76, 64, 38, 60, 84, 52, 32, 54, 72, 46, 30, 42,
		64, 82, 48, 30,
	]
}

extension Color {
	init(_ rgba: V5RGBA) {
		self.init(.sRGB, red: rgba.r, green: rgba.g, blue: rgba.b, opacity: rgba.a)
	}
}

/// A shape filled with a CSS background: a color or a gradient laid out like the browser's.
struct V5PaintFill<S: Shape>: View {
	let paint: V5Paint
	let shape: S

	var body: some View {
		Canvas { context, size in
			let rect = CGRect(origin: .zero, size: size)
			var layer = context
			layer.clip(to: shape.path(in: rect))
			V5Draw.paint(paint, in: rect, context: layer)
		}
	}
}

enum V5Draw {
	/// Fills [rect] with the paint, as the browser lays a background out in its box
	static func paint(_ paint: V5Paint, in rect: CGRect, context: GraphicsContext) {
		var context = context
		switch paint {
		case .solid(let color):
			context.fill(Path(rect), with: .color(Color(color)))
		case .linear(let angle, let stops):
			let (start, end) = points(angle: angle, size: rect.size)
			context.fill(
				Path(rect),
				with: .linearGradient(
					gradient(stops),
					startPoint: CGPoint(x: rect.minX + start.x * rect.width, y: rect.minY + start.y * rect.height),
					endPoint: CGPoint(x: rect.minX + end.x * rect.width, y: rect.minY + end.y * rect.height)
				)
			)
		case .radial(let shape, let stops):
			let (rx, ry) = shape.radii(width: rect.width, height: rect.height)
			guard rx > 0, ry > 0 else {
				if let last = stops.last { context.fill(Path(rect), with: .color(Color(last.color))) }
				return
			}
			let cover = rect
			context.translateBy(x: rect.minX + shape.centerX * rect.width, y: rect.minY + shape.centerY * rect.height)
			context.scaleBy(x: rx / ry, y: 1)
			let reach = (max(cover.width, cover.height) * 2 + rx + ry) * max(1, ry / rx)
			context.fill(
				Path(CGRect(x: -reach, y: -reach, width: reach * 2, height: reach * 2)),
				with: .radialGradient(gradient(stops), center: .zero, startRadius: 0, endRadius: ry)
			)
		}
	}

	static func gradient(_ stops: [V5GradientStop]) -> Gradient {
		Gradient(stops: stops.map { Gradient.Stop(color: Color($0.color), location: $0.location) })
	}

	/// The CSS gradient line, as unit points of the box: through the center at the angle, as long as the box
	/// seen along it
	static func points(angle: Double, size: CGSize) -> (UnitPoint, UnitPoint) {
		let w = max(size.width, 1)
		let h = max(size.height, 1)
		let radians = angle * .pi / 180
		let dx = sin(radians)
		let dy = -cos(radians)
		let length = abs(w * dx) + abs(h * dy)
		let start = UnitPoint(x: (w / 2 - dx * length / 2) / w, y: (h / 2 - dy * length / 2) / h)
		let end = UnitPoint(x: (w / 2 + dx * length / 2) / w, y: (h / 2 + dy * length / 2) / h)
		return (start, end)
	}
}

/// The pill's outline: round ends, or the config's radius.
struct V5PillShape: InsettableShape {
	var radius: Double?
	var inset: CGFloat = 0

	func path(in rect: CGRect) -> Path {
		let rect = rect.insetBy(dx: inset, dy: inset)
		let r = min(radius.map { CGFloat($0) - inset } ?? rect.height / 2, rect.height / 2, rect.width / 2)
		return Path(roundedRect: rect, cornerRadius: max(0, r), style: .continuous)
	}

	func inset(by amount: CGFloat) -> V5PillShape {
		V5PillShape(radius: radius, inset: inset + amount)
	}
}

/// The in-page widget's texts that do not depend on SwiftUI.
enum V5InPageViewSupport {
	/// The speed's pill: white under a dark label; under a light one (a dark toolbar), a veil of that label
	static func speedChip(under label: V5RGBA) -> Color {
		let light = 0.299 * label.r + 0.587 * label.g + 0.114 * label.b > 0.6
		return light ? Color(label.opacity(0.18)) : .white
	}

	/// `getImageLink()`: the config's image, else the reviewer's photo; none when `showImage` is off
	@MainActor
	static func avatarURL(config: EkooV5Config, resolved: ResolvedWidgetData) -> URL? {
		guard config.showImage else { return nil }
		if !config.backgroundImage.isEmpty { return URL(string: config.backgroundImage) }
		guard let url = resolved.review.user?.imageUrl, !url.isEmpty else { return nil }
		if url.hasPrefix("http") || url.hasPrefix("data:") { return URL(string: url) }
		guard let base = try? EkooSDK.configuration().baseUrl.absoluteString else { return URL(string: url) }
		return URL(string: (base.hasSuffix("/") ? String(base.dropLast()) : base) + (url.hasPrefix("/") ? url : "/" + url))
	}

	/// `1x`, `1,25x` in French
	static func speedLabel(_ rate: Double, locale: String) -> String {
		var text = rate == rate.rounded() ? String(Int(rate)) : String(rate)
		if locale.lowercased().hasPrefix("fr") { text = text.replacingOccurrences(of: ".", with: ",") }
		return "\(text)x"
	}

	/// `00:22`
	static func clock(_ ms: Int64) -> String {
		let seconds = max(0, Int(ms / 1000))
		return String(format: "%02d:%02d", seconds / 60, seconds % 60)
	}
}

// MARK: - In page

/// The in-page widget 5.0.0, as a phone shows it: a pill with the play button and the hook, that opens to the
/// player (speaker, wave, time) and its options (speed, transcript) above it.
struct V5InPageView: View {
	@ObservedObject var viewModel: WidgetViewModel

	var body: some View {
		if let resolved = viewModel.resolvedWidget {
			let tokens = V5Tokens(config: resolved.v5Config)
			Group {
				if resolved.v5Config.isCompact {
					V5CompactContent(viewModel: viewModel, resolved: resolved, config: resolved.v5Config, tokens: tokens)
				} else {
					V5InPageContent(viewModel: viewModel, resolved: resolved, config: resolved.v5Config, tokens: tokens)
				}
			}
				// Its block stays at the page's start, reversed or not
				.scaleEffect(tokens.scale, anchor: .topLeading)
				.modifier(V5ScaleModifier(scale: tokens.scale, alignTrailing: false))
		}
	}
}

/// `vars.scale`: like `position.scale` of v4, the widget takes the room it is drawn in.
private struct V5ScaleModifier: ViewModifier {
	let scale: Double
	let alignTrailing: Bool

	func body(content: Content) -> some View {
		if scale != 1 {
			ScaledLayout(scale: scale, alignTrailing: alignTrailing) { content }
		} else {
			content
		}
	}
}

private struct V5InPageContent: View {
	@Environment(\.widgetLabels) private var labels
	@ObservedObject var viewModel: WidgetViewModel
	let resolved: ResolvedWidgetData
	let config: EkooV5Config
	let tokens: V5Tokens
	/// `animationDuration: short`: the pulses and the bars stop after 5 seconds
	@State private var animationsStopped = false

	private var isPlaying: Bool { if case .playing = viewModel.state { return true } else { return false } }
	private var isPaused: Bool { if case .paused = viewModel.state { return true } else { return false } }
	private var alwaysOpen: Bool { viewModel.styleContext.behavior.alwaysOpen }
	private var transcript: String? {
		resolved.review.transcript.flatMap { $0.isEmpty ? nil : $0 }
	}
	private var showsTranscript: Bool { transcript != nil && viewModel.styleContext.behavior.showTranscript }
	/// The speed and the transcript one above the other in the pill (`actionsLayout: stacked`), with no chevron
	private var stacked: Bool { config.actionsLayout == "stacked" && (config.showSpeed || showsTranscript) }
	/// The options behind the web's chevron, in a toolbar above the pill
	private var hasToolbar: Bool { (config.showSpeed || showsTranscript) && config.actionsLayout != "stacked" }
	/// `actionsLayout: after`: the chevron after the end photo, at the pill's very end; reversed or without an end
	/// photo, before it as `before`
	private var chevronAfter: Bool { config.actionsLayout == "after" && avatarLayout == "end" && avatarURL != nil && !reverse }

	/// `isPlayerExpandedForAccessibility()`: open while it plays or is paused, its options or transcript shown
	private var isOpen: Bool {
		// Options only when there are some: without a chevron to close them, the pill would stay open
		alwaysOpen || isPlaying || isPaused || (viewModel.isMoreOpen && hasToolbar) || viewModel.isTranscriptPresented
	}

	private var hasHook: Bool { !config.closedStateMainText.isEmpty || !config.closedStateSecondaryText.isEmpty }
	private var reverse: Bool { config.isReverse }

	var body: some View {
		let open = isOpen
		let height = tokens.height
		let narrow = !open && !hasHook
		// The button alone, and the photo at its end when it always shows
		let narrowWidth = endAvatarShown(open: false)
			? tokens.pillPadding * 2 + tokens.buttonSize + tokens.avatarSize + 8 + tokens.borderWidth * 2
			: height

		// Its width, never more than its container's (`width: var(--w); max-width: 100%`)
		pill(open: open)
			.frame(maxWidth: narrow ? nil : .infinity)
			.frame(width: narrow ? narrowWidth : nil, height: height)
			// The widget's block, its width (`width: var(--w)`): reversed, the pill at its end (`margin-left: auto`)
			.frame(maxWidth: tokens.width.map { CGFloat($0) } ?? .infinity, alignment: reverse ? .trailing : .leading)
			#if canImport(UIKit)
			// Above the pill, 8 apart (`bottom: calc(100% + 8px)`), in a layer over the window like Android's popup:
			// out of the widget's frame, a scroll view, a list's row or a React Native or Flutter host would cut it
			// off or keep its touches. A touch elsewhere on the screen closes it; one on the widget or on it does not.
			.background {
				if open, viewModel.hasListened, viewModel.isMoreOpen, hasToolbar {
					V5FloatingLayer(reverse: reverse, gap: 8, onOutsideTouch: { viewModel.closeMore() }) { _ in toolbar }
				}
			}
			// The transcript, under the pill, over the page like the web's `position: absolute` popup: the content
			// under the widget does not move
			.background {
				if viewModel.isTranscriptPresented, showsTranscript, let transcript {
					V5FloatingLayer(
						edge: .bottom,
						reverse: reverse,
						gap: 8,
						aboveRoom: 48 + 8,
						leaveDuration: 0.11,
						onOutsideTouch: { viewModel.closeTranscript() }
					) { windowWidth in
						V5TranscriptCard(transcript: transcript, config: config, width: min(360, windowWidth - 32), onClose: { viewModel.closeTranscript() })
							.environment(\.widgetLabels, labels)
					}
				}
			}
			#else
			.overlay(alignment: reverse ? .topLeading : .topTrailing) {
				if open, viewModel.hasListened, viewModel.isMoreOpen, hasToolbar {
					toolbar
						.offset(y: -(48 + 8))
						.transition(.opacity.combined(with: .offset(y: 6)))
				}
			}
			.overlay(alignment: reverse ? .bottomTrailing : .bottomLeading) {
				if viewModel.isTranscriptPresented, showsTranscript, let transcript {
					V5TranscriptCard(transcript: transcript, config: config, width: 360, onClose: { viewModel.closeTranscript() })
						.alignmentGuide(.bottom) { $0[.top] - 8 }
						.transition(.opacity)
				}
			}
			#endif
			.animation(.easeOut(duration: 0.2), value: viewModel.isMoreOpen)
			.animation(.easeOut(duration: 0.2), value: viewModel.hasListened)
			.animation(.timingCurve(0, 0, 0.58, 1, duration: 0.6), value: narrow)
			.frame(maxWidth: .infinity, alignment: .leading)
			.task(id: config.shortAnimation) {
				guard config.shortAnimation else { return }
				try? await Task.sleep(nanoseconds: 5_000_000_000)
				animationsStopped = true
			}
	}

	// MARK: Pill

	@ViewBuilder
	private func pill(open: Bool) -> some View {
		let shape = V5PillShape(radius: tokens.radius)
		let effect = tokens.effects.pill(open: open)
		ZStack(alignment: reverse ? .trailing : .leading) {
			V5SlidingFill(paint: tokens.surface, shape: shape, size: effect.backgroundSize, position: effect.backgroundPosition ?? 0)
				.animation(.timingCurve(0.22, 1, 0.36, 1, duration: 0.65), value: open)
			openSurface(open: open, shape: shape)

			HStack(spacing: 0) {
				if reverse {
					endAvatar(open: open)
					middle(open: open)
					media(open: open)
				} else {
					media(open: open)
					middle(open: open)
					endAvatar(open: open)
					// The photo slides aside for it as it comes in
					if chevronAfter, open, viewModel.hasListened, hasToolbar {
						moreButton
							.padding(.trailing, 4)
							.transition(.opacity.animation(.easeOut(duration: 0.25).delay(0.11)))
					}
				}
			}
			.padding(reverse ? .trailing : .leading, tokens.pillPadding)
			.padding(tokens.borderWidth)

			// An end photo always shown takes the bars' place
			if !open, hasHook, config.showBars, !(avatarLayout == "end" && config.avatarVisibility == "always" && avatarURL != nil) {
				V5HookBars(color: tokens.accent, stopped: animationsStopped)
					.padding(reverse ? .leading : .trailing, 22 + tokens.borderWidth)
					.frame(maxWidth: .infinity, alignment: reverse ? .leading : .trailing)
					.transition(.opacity.combined(with: .scale(scale: 0.88)))
			}
		}
		.overlay(shape.strokeBorder(Color(effect.border ?? tokens.border), lineWidth: effect.borderWidth ?? tokens.borderWidth))
		.compositingGroup()
		.modifier(V5PillShadow(custom: effect.shadows, radius: tokens.radius, enabled: config.playerShadow))
		.offset(y: effect.translateY ?? 0)
		.animation(.easeOut(duration: 0.4), value: open)
		.contentShape(shape)
		// Like the web's container click: anywhere but its controls plays or pauses
		.onTapGesture { toggle() }
	}

	/// The open surface over the closed one (`.ekoo-pill::before`), revealed as `surfaceTransition` says
	@ViewBuilder
	private func openSurface(open: Bool, shape: V5PillShape) -> some View {
		let transition = config.surfaceTransition
		let effect = tokens.effects.surface(open: open)
		let fill = V5SlidingFill(paint: tokens.openSurface, shape: shape, size: effect.backgroundSize, position: effect.backgroundPosition ?? 0)
			.animation(.timingCurve(0.22, 1, 0.36, 1, duration: 0.65), value: open)
		switch transition {
		case "fade", "none":
			fill
				.opacity(open ? 1 : 0)
				.animation(transition == "none" ? nil : .timingCurve(0.22, 1, 0.36, 1, duration: 0.5), value: open)
		default:
			// The iris starts from the button's center
			let irisX = tokens.borderWidth + tokens.pillPadding + tokens.buttonSize / 2
			fill
				.clipShape(V5RevealShape(kind: transition, progress: open ? 1 : 0, irisX: irisX, reverse: reverse))
				.animation(
					.timingCurve(0.22, 1, 0.36, 1, duration: transition == "iris" || transition == "radial" ? 0.55 : 0.5),
					value: open
				)
		}
	}

	@ViewBuilder
	private func middle(open: Bool) -> some View {
		ZStack(alignment: reverse ? .trailing : .leading) {
			if open {
				player
					.padding(reverse ? .trailing : .leading, 8)
					.transition(swap(shift: 7))
			} else if hasHook {
				let besideShown = avatarLayout != "overlay" && avatarLayout != "end" && avatarShown(open: false)
				hook
					.padding(reverse ? .trailing : .leading, besideShown ? 10 : 16)
					// Up to the end photo (`--hook-end: 8px`), else clear of the bars
					.padding(reverse ? .leading : .trailing, endAvatarShown(open: false) ? 8 : config.showBars ? 61 : 24)
					// Removed, it stays where it was while the photo pushes the row (unlike Compose's, held back there)
					.transition(swap(shift: -7))
			}
		}
		.frame(maxWidth: .infinity, alignment: reverse ? .trailing : .leading)
		.animation(.easeOut(duration: 0.26), value: open)
	}

	/// The hook and the player swap: the leaving one fades out fast, the coming one in once it is gone (the web's
	/// 0.12 s out and 0.08 s delay blend both texts in a frame on a phone)
	private func swap(shift: CGFloat) -> AnyTransition {
		.asymmetric(
			insertion: AnyTransition.opacity.combined(with: .offset(y: shift))
				.animation(.timingCurve(0.22, 1, 0.36, 1, duration: 0.25).delay(0.11)),
			removal: AnyTransition.opacity.combined(with: .offset(y: shift))
				.animation(.timingCurve(0.4, 0, 1, 1, duration: 0.1))
		)
	}

	/// `.ekoo-media`'s width: the button, and the photo beside it when it shows
	private func mediaWidth(shown: Bool) -> CGFloat {
		let beside = avatarLayout != "overlay" && avatarLayout != "end" && avatarURL != nil
		return beside && shown ? tokens.buttonSize + tokens.avatarSize + (avatarLayout == "inline" ? 8 : -10) : tokens.buttonSize
	}

	// MARK: Hook

	private var hook: some View {
		VStack(alignment: reverse ? .trailing : .leading, spacing: 0) {
			if !config.closedStateMainText.isEmpty {
				text(config.closedStateMainText, tokens.hook, tokens.effects.hookMain)
					.frame(height: tokens.hook.size * 1.5)
			}
			if !config.closedStateSecondaryText.isEmpty || config.showDuration {
				HStack(spacing: 0) {
					if !config.closedStateSecondaryText.isEmpty {
						text(config.closedStateSecondaryText, tokens.sub, tokens.effects.hookSub)
					}
					if config.showDuration, viewModel.totalDurationMs > 0 {
						if !config.closedStateSecondaryText.isEmpty {
							Text("·")
								.font(font(tokens.sub.size, 400))
								.foregroundColor(Color(tokens.sub.color).opacity(0.55))
								.padding(.leading, 6)
								.padding(.trailing, 6)
						}
						Text.v5(Self.clock(viewModel.totalDurationMs), style: V5TextStyle(color: tokens.ink, size: tokens.sub.size, weight: 600), effect: hookTimeEffect, family: tokens.fontFamily)
							.monospacedDigit()
							.foregroundColor(Color(tokens.ink.opacity(0.78)))
							.fixedSize()
					}
				}
				.frame(height: tokens.sub.size * 1.5)
			}
		}
		.multilineTextAlignment(reverse ? .trailing : .leading)
		.accessibilityHidden(true)
	}

	// MARK: Player

	private var player: some View {
		VStack(alignment: .leading, spacing: 4) {
			V5Speaker(resolved: resolved, config: config, tokens: tokens, font: font, scrolls: isOpen)
				.frame(minHeight: 20)
			HStack(spacing: 8) {
				V5Track(viewModel: viewModel, config: config, tokens: tokens)
					.frame(height: 16)
				PlaybackProgressReader(progress: viewModel.progress) { progress in
					Text.v5(timeLabel(progress), style: V5TextStyle(color: tokens.openInk, size: 12, weight: 600), effect: tokens.effects.time, family: tokens.fontFamily)
				}
					.monospacedDigit()
					.foregroundColor(Color(tokens.openInk.opacity(0.78)))
					.fixedSize()
					.accessibilityHidden(true)
			}
			.frame(height: 20)
		}
		.padding(reverse ? .leading : .trailing, endWidth)
		.overlay(alignment: reverse ? .leading : .trailing) {
			if viewModel.hasListened, hasToolbar, !chevronAfter {
				moreButton
					.padding(reverse ? .leading : .trailing, endAvatarShown(open: true) ? 6 : 10)
					.transition(.opacity.combined(with: .scale(scale: 0.88)))
			}
			if stacked {
				// Its touch zone 5 wider on each side than the chips: they are 6 from an end photo, else 18 from the
				// pill's end, clear of its curve
				stackedActions
					.padding(reverse ? .leading : .trailing, endAvatarShown(open: true) ? 1 : 13)
			}
		}
	}

	/// The stacked actions' touch width: their 34 pt chips and 5 on each side
	private static let stackedZone: CGFloat = 44

	/// `actionsLayout: stacked`: the speed over the transcript, small. Each answers a touch over its half of the pill's
	/// height and 44 wide, the line between them in the gap: two 44 pt targets would not fit one over the other, and
	/// a touch near them never plays or pauses
	private var stackedActions: some View {
		let both = config.showSpeed && showsTranscript
		let zone = (tokens.height - tokens.borderWidth * 2) / (both ? 2 : 1)
		let ink = tokens.openMuted
		return VStack(spacing: 0) {
			if config.showSpeed {
				let label = Self.speedLabel(EkooV5Config.speeds[viewModel.speedIndex], locale: viewModel.locale)
				Button {
					viewModel.cycleSpeed()
				} label: {
					// A font scaled up with the text size (an installed family) shrinks back into the chip, never cut
					Text.v5(label, style: V5TextStyle(color: tokens.openInk, size: 11, weight: 600), effect: V5TextEffect(), family: tokens.fontFamily)
						.foregroundColor(Color(tokens.openInk))
						.lineLimit(1)
						.minimumScaleFactor(0.6)
						.padding(.horizontal, 7)
						.frame(minWidth: 34, minHeight: 22, maxHeight: 22)
						.background(Capsule().fill(Color(ink.opacity(0.12))))
						.frame(maxWidth: Self.stackedZone)
				}
				.buttonStyle(V5StackedZoneStyle(width: Self.stackedZone, height: zone, alignment: both ? .bottom : .center))
				.accessibilityLabel("\(labels.speed) \(label)")
			}
			if showsTranscript {
				Button {
					if viewModel.isTranscriptPresented {
						viewModel.closeTranscript()
					} else {
						viewModel.openTranscript()
					}
				} label: {
					WidgetIconShape(definition: V5Icon.book)
						.stroke(style: StrokeStyle(lineWidth: 1.5 * 16 / 18, lineCap: .round, lineJoin: .round))
						.foregroundColor(Color(viewModel.isTranscriptPresented ? tokens.openAccent : ink))
						.frame(width: 16, height: 16)
						.frame(width: 34, height: 22)
				}
				.buttonStyle(V5StackedZoneStyle(width: Self.stackedZone, height: zone, alignment: both ? .top : .center))
				.accessibilityLabel(labels.showTranscript)
			}
		}
	}

	/// The options chevron's column (`.ekoo-end`): its margins, and the chevron once listened. With an end photo,
	/// 8 before the column, the chevron 6 before the photo
	private var endWidth: CGFloat {
		let more = viewModel.hasListened && hasToolbar && !chevronAfter
		// Stacked: 3 before the touch zone, 1 after it with an end photo; 1 and 13 without
		if stacked { return endAvatarShown(open: true) ? 3 + Self.stackedZone + 1 : 1 + Self.stackedZone + 13 }
		if endAvatarShown(open: true) { return 8 + (more ? 36 + 6 : 0) }
		return 6 + 10 + (more ? 36 : 0)
	}

	/// The elapsed time once a listen started, the whole duration before
	private func timeLabel(_ progress: PlaybackProgress) -> String {
		let started = progress.positionMs > 0 || isPlaying
		return Self.clock(started ? progress.positionMs : viewModel.totalDurationMs)
	}

	static func clock(_ ms: Int64) -> String { V5InPageViewSupport.clock(ms) }

	private var moreButton: some View {
		Button {
			viewModel.toggleMore()
		} label: {
			WidgetIconShape(definition: V5Icon.chevron)
				.stroke(style: StrokeStyle(lineWidth: 2 * 16 / 14, lineCap: .round))
				.frame(width: 16, height: 16)
				.rotationEffect(.degrees(viewModel.isMoreOpen ? 180 : 0))
				.animation(.timingCurve(0, 0, 0.58, 1, duration: 0.2), value: viewModel.isMoreOpen)
				.foregroundColor(Color(tokens.openMuted))
				.frame(width: 36, height: 36)
				.contentShape(Circle())
		}
		.buttonStyle(.plain)
		.accessibilityLabel(labels.moreOptions)
		.accessibilityValue(viewModel.isMoreOpen ? labels.expanded : labels.collapsed)
	}

	// MARK: Button and avatar

	/// The reviewer's photo, if shown (`getImageLink()`): the config's image, else the reviewer's
	private var avatarURL: URL? { V5InPageViewSupport.avatarURL(config: config, resolved: resolved) }

	private var avatarLayout: String { config.avatarLayout }

	/// On a phone the photo shows open (`open`, and `hover` with no hover), or all the time (`always`)
	private func avatarShown(open: Bool) -> Bool {
		avatarURL != nil && (config.avatarVisibility == "always" || open)
	}

	/// The button and the photo beside it (`.ekoo-media`): it widens as the photo comes in
	private func media(open: Bool) -> some View {
		let shown = avatarShown(open: open)
		let b = tokens.buttonSize
		let avatar = tokens.avatarSize
		let beside = avatarLayout != "overlay" && avatarLayout != "end" && avatarURL != nil
		let width = mediaWidth(shown: shown)
		let alignment: Alignment = reverse ? .trailing : .leading
		return ZStack(alignment: alignment) {
			if beside, let url = avatarURL {
				// Overlap: under the button, 10 into it; inline: 8 after it
				let start = avatarLayout == "inline" ? b + 8 : b - 10
				V5Avatar(url: url, radius: tokens.buttonRadius)
					.frame(width: avatar, height: avatar)
					.scaleEffect(shown ? 1 : 0.85)
					.offset(x: (reverse ? -1 : 1) * (start + (shown ? 0 : -28)))
					.opacity(shown ? 1 : 0)
					.accessibilityHidden(true)
			}
			if beside, shown, avatarLayout == "overlap", tokens.cutoutWidth > 0 {
				// The button's outline in the surface's color, over the photo
				let ring = b + tokens.cutoutWidth * 2
				V5PillShape(radius: tokens.buttonRadius.map { $0 + tokens.cutoutWidth })
					.fill(Color(open ? tokens.openCutout : tokens.cutout))
					.frame(width: ring, height: ring)
					.offset(x: (reverse ? 1 : -1) * tokens.cutoutWidth)
			}
			V5PlayButton(
				tokens: tokens,
				icon: isPlaying ? "pause" : open ? "play" : config.buttonIcon,
				open: open,
				pulse: open || animationsStopped ? nil : tokens.pulse,
				overlayAvatar: avatarLayout == "overlay" ? avatarURL : nil,
				overlayShown: shown,
				action: toggle
			)
			.modifier(V5EndBounce(playing: isPlaying))
			.accessibilityLabel(isPlaying ? labels.pause : labels.play)
		}
		.frame(width: width, height: tokens.height - tokens.borderWidth * 2, alignment: alignment)
		.animation(.timingCurve(0, 0, 0.58, 1, duration: 0.2), value: shown)
	}

	/// `avatarLayout: end`: the photo, as big as the button, at the pill's end (`.ekoo-end .ekoo-avatar`)
	private func endAvatarShown(open: Bool) -> Bool {
		avatarLayout == "end" && avatarShown(open: open)
	}

	@ViewBuilder
	private func endAvatar(open: Bool) -> some View {
		if avatarLayout == "end", let url = avatarURL {
			let shown = avatarShown(open: open)
			V5Avatar(url: url, radius: tokens.buttonRadius)
				.frame(width: tokens.avatarSize, height: tokens.avatarSize)
				.scaleEffect(shown ? 1 : 0.82)
				.opacity(shown ? 1 : 0)
				.frame(width: shown ? tokens.avatarSize : 0)
				.padding(reverse ? .leading : .trailing, shown ? tokens.pillPadding : 0)
				.animation(.timingCurve(0, 0, 0.58, 1, duration: 0.2), value: shown)
				.accessibilityHidden(true)
		}
	}

	private func toggle() {
		if isPlaying {
			viewModel.pause()
		} else {
			viewModel.play()
		}
	}

	// MARK: Toolbar

	private var toolbar: some View {
		// The design's toolbar: 48 high and round, the speed in a snug white pill 32 high, 8 in from its edge,
		// the icons on 32 wide buttons (the web's phone toolbar, 64 high with an 18 corner, is older than it)
		let shape = V5PillShape(radius: min(tokens.radius ?? 999, 24))
		return HStack(spacing: 0) {
			if config.showSpeed {
				let rate = EkooV5Config.speeds[viewModel.speedIndex]
				let label = Self.speedLabel(rate, locale: viewModel.locale)
				Button {
					viewModel.cycleSpeed()
				} label: {
					Text(label)
						.font(font(12, 600))
						.foregroundColor(Color(tokens.toolbarIcon ?? tokens.ink))
						.padding(.horizontal, 10)
						.frame(minWidth: 40, minHeight: 32)
						// White under a dark label; under a light one (a dark toolbar), a veil of it
						.background(Capsule().fill(V5InPageViewSupport.speedChip(under: tokens.toolbarIcon ?? tokens.ink)))
				}
				.buttonStyle(.plain)
				.accessibilityLabel("\(labels.speed) \(label)")
			}
			if showsTranscript {
				Button {
					if viewModel.isTranscriptPresented {
						viewModel.closeTranscript()
					} else {
						viewModel.openTranscript()
					}
				} label: {
					WidgetIconShape(definition: V5Icon.book)
						.stroke(style: StrokeStyle(lineWidth: 1.5 * 14 / 18, lineCap: .round, lineJoin: .round))
						.foregroundColor(Color(tokens.toolbarIcon ?? .hex(0x414141)))
						.frame(width: 16, height: 16)
						.frame(width: 32, height: 32)
						.contentShape(Rectangle())
				}
				.buttonStyle(.plain)
				.accessibilityLabel(labels.showTranscript)
			}
		}
		.padding(8)
		.frame(height: 48)
		.background(V5PaintFill(paint: tokens.toolbarSurface, shape: shape))
		.background(.ultraThinMaterial, in: shape)
		.overlay(shape.strokeBorder(Color(tokens.toolbarBorder), lineWidth: tokens.toolbarBorderWidth))
		.compositingGroup()
		.shadow(color: config.toolbarShadow ? .black.opacity(0.1) : .clear, radius: 10, y: 6)
	}

	static func speedLabel(_ rate: Double, locale: String) -> String { V5InPageViewSupport.speedLabel(rate, locale: locale) }

	// MARK: Text

	private func font(_ size: Double, _ weight: Int) -> Font {
		widgetFont(name: tokens.fontFamily, size: size, weight: weight)
	}

	private func text(_ value: String, _ style: V5TextStyle, _ effect: V5TextEffect = V5TextEffect()) -> some View {
		Text.v5(value, style: style, effect: effect, family: tokens.fontFamily)
			.foregroundColor(Color(style.color))
			.lineLimit(1)
			.truncationMode(.tail)
	}

	/// The hook's time: in the secondary line (`.ekoo-hook-sub`), its own rule over that line's
	private var hookTimeEffect: V5TextEffect {
		var effect = tokens.effects.hookSub
		effect.weight = nil
		effect.merge(tokens.effects.time)
		return effect
	}
}

// MARK: - Play button

struct V5PlayButton: View {
	let tokens: V5Tokens
	/// headset, waves, play or pause
	let icon: String
	let open: Bool
	/// The pulses at rest
	let pulse: V5PulseSpec?
	/// `avatarLayout: overlay`: the photo in the button, shown or not
	var overlayAvatar: URL? = nil
	var overlayShown = false
	let action: () -> Void

	var body: some View {
		let size = tokens.buttonSize
		let look = open ? tokens.openLook : tokens.look
		let effect = tokens.effects.button(open: open)
		Button(action: action) {
			ZStack {
				if let pulse, pulse.position != "inside" {
					V5PulseView(spec: pulse, size: size, radius: tokens.buttonRadius)
						.transition(.opacity)
				}
				V5ButtonFace(
					look: look,
					radius: tokens.buttonRadius,
					openButton: open ? tokens.openButton : nil,
					idle: icon == "headset" || icon == "waves"
				)
				.frame(width: size, height: size)
				if let overlayAvatar {
					V5OverlayAvatar(url: overlayAvatar, radius: tokens.buttonRadius)
						.frame(width: size, height: size)
						.opacity(overlayShown ? 1 : 0)
						.animation(.timingCurve(0, 0, 0.58, 1, duration: 0.24), value: overlayShown)
				}
				if let pulse, pulse.position == "inside" {
					V5PulseInView(spec: pulse, size: size, radius: tokens.buttonRadius)
						.transition(.opacity)
				}
				iconView
			}
			.frame(width: size, height: size)
			.animation(.easeOut(duration: 0.2), value: pulse == nil)
			// The free CSS's lift and scale
			.offset(y: effect.translateY ?? 0)
			.scaleEffect(effect.scale ?? 1)
			.animation(.timingCurve(0.22, 1, 0.36, 1, duration: 0.3), value: open)
		}
		.buttonStyle(V5PressStyle())
	}

	@ViewBuilder
	private var iconView: some View {
		let look = tokens.look
		let onPhoto = overlayAvatar != nil && overlayShown
		let color = onPhoto ? Color.white : Color(open ? (tokens.openIcon ?? tokens.icon) : tokens.icon)
		let definition: WidgetIcon.Definition = {
			switch icon {
			case "pause": return V5Icon.pause
			case "play": return V5Icon.play
			case "waves": return V5Icon.waves
			default: return V5Icon.headset
			}
		}()
		let playPause = icon == "play" || icon == "pause"
		let side = tokens.iconSize * (playPause ? look.playPauseFactor : 1) * (onPhoto ? 0.72 : 1)
		let glowing = !playPause && look.glassIcon && !onPhoto
		if icon == "bars" {
			// A compact widget playing (`.ekoo-btn-bars`): three bars in place of the icon
			V5HookBars(color: onPhoto ? .white : (open ? (tokens.openIcon ?? tokens.icon) : tokens.icon), count: 3, barWidth: 2, barHeight: 11, spacing: 2)
				.frame(height: 12)
				.transition(.opacity)
		} else {
		WidgetIconShape(definition: definition)
			.fill(color)
			.frame(width: side, height: side)
			.offset(x: icon == "play" && look.glassIcon ? tokens.strokeWidth : 0)
			.shadow(color: glowing ? color.opacity(0.4) : .clear, radius: 3)
			.shadow(color: onPhoto ? .black.opacity(0.45) : .clear, radius: 1, y: 1)
			.id(icon)
			.transition(.opacity.combined(with: .scale(scale: 0.75)).animation(.timingCurve(0, 0, 0.58, 1, duration: 0.2)))
		}
	}
}

/// The button drawn as its design: outer shadows, background layers, inner shadows, border and ring.
struct V5ButtonFace: View {
	let look: V5ButtonLook
	/// nil: a circle
	let radius: Double?
	/// `vars.openButton` while open: the whole background
	let openButton: V5Paint?
	/// At rest with the headset or the waves
	let idle: Bool

	/// Room around the button for its shadows
	private static let room: CGFloat = 32

	var body: some View {
		let room = Self.room
		Canvas { context, size in
			let box = CGRect(x: room, y: room, width: size.width - 2 * room, height: size.height - 2 * room)
			let shape = V5PillShape(radius: radius)
			let outline = shape.path(in: box)
			let everything = Path(CGRect(origin: .zero, size: size).insetBy(dx: -room, dy: -room))

			// Outer shadows: outside the button only, so a see-through button does not show them
			for shadow in (idle ? look.idleShadows ?? look.shadows : look.shadows) {
				var layer = context
				var outside = everything
				outside.addPath(outline)
				layer.clip(to: outside, style: FillStyle(eoFill: true))
				if shadow.blur > 0 { layer.addFilter(.blur(radius: shadow.blur / 2)) }
				let spread = box.insetBy(dx: -shadow.spread, dy: -shadow.spread)
				layer.fill(shape.path(in: spread).offsetBy(dx: 0, dy: shadow.y), with: .color(Color(shadow.color)))
			}

			// The background inside the border (`background-clip: padding-box`)
			let borderWidth = look.border?.width ?? 0
			let padding = box.insetBy(dx: borderWidth, dy: borderWidth)
			let inner = V5PillShape(radius: radius.map { max(0, $0 - borderWidth) }).path(in: padding)
			let layers = openButton.map { paint in [V5Layer(paint: paint)] + look.layers.filter { $0.frame != nil } } ?? look.layers
			for item in layers {
				var layer = context
				layer.clip(to: inner)
				var rect = padding
				if let frame = item.frame {
					rect = CGRect(
						x: box.minX + frame.x * box.width,
						y: box.minY + frame.y * box.height + frame.yPoints,
						width: frame.width * box.width,
						height: frame.height * box.height
					)
					// `border-radius: inherit` on a circle is an ellipse
					if item.ellipse || radius == nil {
						layer.clip(to: Path(ellipseIn: rect))
					} else {
						layer.clip(to: Path(roundedRect: rect, cornerRadius: radius ?? 0, style: .continuous))
					}
				}
				V5Draw.paint(item.paint, in: rect, context: layer)
			}

			// Inner shadows (`inset`)
			for shadow in look.insets {
				var layer = context
				layer.clip(to: inner)
				if shadow.blur > 0 { layer.addFilter(.blur(radius: shadow.blur / 2)) }
				var hole = everything
				hole.addPath(inner.offsetBy(dx: 0, dy: shadow.y))
				layer.fill(hole, with: .color(Color(shadow.color)), style: FillStyle(eoFill: true))
			}

			if let border = look.border, border.width > 0 {
				let half = border.width / 2
				context.stroke(
					V5PillShape(radius: radius.map { max(0, $0 - half) }).path(in: box.insetBy(dx: half, dy: half)),
					with: .color(Color(border.color)),
					lineWidth: border.width
				)
			}

			if let ring = look.ring {
				let inset = ring.inset + ring.width / 2
				let path = V5PillShape(radius: radius.map { max(0, $0 - inset) }).path(in: box.insetBy(dx: inset, dy: inset))
				var layer = context
				layer.clip(to: path.strokedPath(StrokeStyle(lineWidth: ring.width)))
				V5Draw.paint(ring.paint, in: box, context: layer)
			}
		}
		.padding(-room)
		.allowsHitTesting(false)
	}
}

/// `:active { transform: scale(0.95) }`
struct V5PressStyle: ButtonStyle {
	func makeBody(configuration: Configuration) -> some View {
		configuration.label
			.scaleEffect(configuration.isPressed ? 0.95 : 1)
			.animation(.timingCurve(0, 0, 0.58, 1, duration: 0.2), value: configuration.isPressed)
	}
}

// MARK: - Transcript

/// The transcript, drawn as the web's dialog (`.ekoo-transcript-popup-global`): `width` wide (360 at most, 32 less
/// than the window), 240 high at most and scrolled, a close button at its top end.
struct V5TranscriptCard: View {
	@Environment(\.widgetLabels) private var labels
	let transcript: String
	let config: EkooV5Config
	let width: CGFloat
	let onClose: () -> Void

	var body: some View {
		let shape = RoundedRectangle(cornerRadius: 24, style: .continuous)
		V5CappedScroll(limit: 240) {
			Text(transcript)
				.font(widgetFont(name: config.variable("font") ?? config.fontFamily, size: 13, weight: 400))
				.lineSpacing(13 * 0.55 - 3)
				.foregroundStyle(Color(red: 32 / 255, green: 32 / 255, blue: 32 / 255))
				.frame(maxWidth: .infinity, alignment: .leading)
				.padding(.horizontal, 20)
				.padding(.top, 28)
				.padding(.bottom, 20)
		}
		.frame(width: width)
		.background(Color(red: 250 / 255, green: 250 / 255, blue: 250 / 255), in: shape)
		.overlay(shape.strokeBorder(Color(red: 217 / 255, green: 217 / 255, blue: 217 / 255).opacity(0.9), lineWidth: 1))
		.overlay(alignment: .topTrailing) {
			Button(action: onClose) {
				Text("×")
					.font(.system(size: 24))
					.foregroundStyle(Color(red: 114 / 255, green: 114 / 255, blue: 114 / 255))
					.frame(width: 44, height: 44)
					.contentShape(Rectangle())
			}
			.buttonStyle(.plain)
			.padding(.top, -6)
			.padding(.trailing, 0)
			.accessibilityLabel(labels.closeTranscript)
		}
		.compositingGroup()
		.shadow(color: .black.opacity(0.16), radius: 20, x: -4, y: 6)
		.accessibilityElement(children: .contain)
		.accessibilityLabel(labels.transcript)
	}
}

// MARK: - Surface

/// The `clip-path` that reveals the open surface: a circle from the button (`iris`) or from the bottom's middle
/// (`radial`), a rectangle from the start (`sweep`) or from the bottom (`wipe-up`).
struct V5RevealShape: Shape {
	let kind: String
	var progress: Double
	/// The iris's center from the start edge
	let irisX: Double
	let reverse: Bool

	var animatableData: Double {
		get { progress }
		set { progress = newValue }
	}

	func path(in rect: CGRect) -> Path {
		// A circle's percentage is of the box's diagonal over √2
		let reference = (rect.width * rect.width + rect.height * rect.height).squareRoot() / 2.0.squareRoot()
		switch kind {
		case "iris":
			let x = reverse ? rect.maxX - irisX : rect.minX + irisX
			let r = reference * 1.42 * progress
			return Path(ellipseIn: CGRect(x: x - r, y: rect.midY - r, width: r * 2, height: r * 2))
		case "radial":
			let r = reference * 1.15 * progress
			return Path(ellipseIn: CGRect(x: rect.midX - r, y: rect.maxY - r, width: r * 2, height: r * 2))
		case "sweep":
			let width = rect.width * progress
			return Path(CGRect(x: reverse ? rect.maxX - width : rect.minX, y: rect.minY, width: width, height: rect.height))
		case "wipe-up":
			let height = rect.height * progress
			return Path(CGRect(x: rect.minX, y: rect.maxY - height, width: rect.width, height: height))
		default:
			return Path(rect)
		}
	}
}

// MARK: - Avatar

private extension VerticalAlignment {
	/// 20 % down: `object-position: center 20%` lines up this point of the photo and of its box
	enum Fifth: AlignmentID {
		static func defaultValue(in d: ViewDimensions) -> CGFloat { d.height * 0.2 }
	}

	static let v5Fifth = VerticalAlignment(Fifth.self)
}

/// The reviewer's photo, round or with the button's radius; nothing until it loads.
struct V5Avatar: View {
	let url: URL
	let radius: Double?

	var body: some View {
		AsyncImage(url: url) { phase in
			if case .success(let image) = phase {
				image.resizable().scaledToFill()
			} else {
				Color.clear
			}
		}
		.clipShape(V5PillShape(radius: radius))
	}
}

/// `avatarLayout: overlay`: the photo fills the button (`object-position: center 20%`), darkened at its edge, a
/// dark disc under the icon.
struct V5OverlayAvatar: View {
	let url: URL
	let radius: Double?

	var body: some View {
		GeometryReader { proxy in
			let size = proxy.size
			ZStack {
				AsyncImage(url: url) { phase in
					if case .success(let image) = phase {
						image.resizable().scaledToFill()
							.frame(width: size.width, height: size.height, alignment: Alignment(horizontal: .center, vertical: .v5Fifth))
					} else {
						Color.clear
					}
				}
				.frame(width: size.width, height: size.height)
				.clipped()
				// `.ekoo-btn-veil`
				V5PaintFill(paint: .radial(V5Radial(css: "circle"), stops: [
					V5GradientStop(color: .clear, location: 0.48),
					V5GradientStop(color: V5RGBA(r: 0, g: 0, b: 0, a: 0.2), location: 1),
				]), shape: Rectangle())
				// `.ekoo-btn-disc`: inset 24 %
				V5PillShape(radius: radius.map { $0 * 0.52 })
					.fill(Color(red: 15 / 255, green: 23 / 255, blue: 42 / 255).opacity(0.32))
					.frame(width: size.width * 0.52, height: size.height * 0.52)
			}
			.clipShape(V5PillShape(radius: radius))
		}
		.allowsHitTesting(false)
	}
}

// MARK: - Hook bars

/// The five bars beside the hook, each breathing between two heights (`ekoo-bar`, 2.2 s).
struct V5HookBars: View {
	@Environment(\.accessibilityReduceMotion) private var reduceMotion
	@Environment(\.v5AnimationsPaused) private var offScreen
	let color: V5RGBA
	/// `ekoo-animation-stopped`: at rest
	var stopped = false
	/// The hook's 5 bars 3 by 20, 3 apart; the compact widget's 3, 2 by 11, 2 apart
	var count = 5
	var barWidth: CGFloat = 3
	var barHeight: CGFloat = 20
	var spacing: CGFloat = 3
	/// One beat; 1.1 while a compact widget plays
	var period = 2.2
	/// The opacity at rest (0.72, 1 in a compact pill)
	var restOpacity = 0.72

	/// (rest, peak, delay) of each bar
	private static let bars: [(Double, Double, Double)] = [
		(0.4, 0.75, 0), (0.7, 0.45, 0.2), (1, 0.55, 0.45), (0.7, 0.95, 0.15), (0.4, 0.75, 0.35),
	]

	var body: some View {
		TimelineView(.animation(paused: reduceMotion || stopped || offScreen)) { timeline in
			let time = timeline.date.timeIntervalSinceReferenceDate
			HStack(spacing: spacing) {
				ForEach(0..<count, id: \.self) { index in
					let (rest, peak, delay) = Self.bars[index]
					let (scale, opacity) = reduceMotion || stopped
						? (rest, restOpacity)
						: Self.frame(time: (time - delay) * 2.2 / period, rest: rest, peak: peak)
					Capsule()
						.fill(Color(color))
						.frame(width: barWidth, height: barHeight)
						.scaleEffect(x: 1, y: scale)
						.opacity(opacity)
				}
			}
			.frame(height: barHeight)
		}
		.accessibilityHidden(true)
	}

	/// 0 % and 100 %: the rest height at 0.7; 50 %: the peak at 1, ease-in-out between
	static func frame(time: Double, rest: Double, peak: Double) -> (Double, Double) {
		let duration = 2.2
		var phase = time.truncatingRemainder(dividingBy: duration) / duration
		if phase < 0 { phase += 1 }
		let half = phase < 0.5 ? phase * 2 : (1 - phase) * 2
		let eased = half * half * (3 - 2 * half)
		return (rest + (peak - rest) * eased, 0.7 + 0.3 * eased)
	}
}

// MARK: - Speaker

struct V5Speaker: View {
	let resolved: ResolvedWidgetData
	let config: EkooV5Config
	let tokens: V5Tokens
	let font: (Double, Int) -> Font
	/// Open (`.is-open .ekoo-who > div`): a line wider than its column scrolls to its end and back
	var scrolls = false
	@Environment(\.accessibilityReduceMotion) private var reduceMotion
	@State private var lineWidth: CGFloat = 0
	@State private var columnWidth: CGFloat = 0
	@State private var scrollStart = Date()

	var body: some View {
		let overflow = max(0, lineWidth - columnWidth)
		let moving = scrolls && !reduceMotion && overflow > 0
		TimelineView(.animation(paused: !moving)) { timeline in
			line
				.offset(x: moving ? -overflow * Self.marquee(timeline.date.timeIntervalSince(scrollStart)) : 0)
		}
		// Never wider than its column: without a min, the frame would grow to the line
		.frame(minWidth: 0, maxWidth: .infinity, alignment: .leading)
		.background(GeometryReader { proxy in
			Color.clear
				.onAppear { columnWidth = proxy.size.width }
				.onChange(of: proxy.size.width) { columnWidth = $0 }
		})
		.clipped()
		// The name runs out under a 16 wide fade, like the web's mask
		.mask(
			HStack(spacing: 0) {
				Rectangle()
				LinearGradient(colors: [.black, .clear], startPoint: .leading, endPoint: .trailing)
					.frame(width: 16)
			}
		)
		.onChange(of: scrolls) { if $0 { scrollStart = Date() } }
		.onAppear { scrollStart = Date() }
		.accessibilityElement(children: .combine)
	}

	/// `ekoo-marquee 8s linear 0.3s infinite`: still to 12 %, at its end from 50 % to 65 %, back by 92 %;
	/// the share of the overflow it has moved, `elapsed` seconds after the widget opened
	static func marquee(_ elapsed: Double) -> Double {
		let time = elapsed - 0.3
		guard time > 0 else { return 0 }
		let p = time.truncatingRemainder(dividingBy: 8) / 8
		switch p {
		case ..<0.12: return 0
		case ..<0.5: return (p - 0.12) / 0.38
		case ..<0.65: return 1
		case ..<0.92: return 1 - (p - 0.65) / 0.27
		default: return 0
		}
	}

	@ViewBuilder private var line: some View {
		let user = resolved.review.user
		let name = [user?.firstname, user?.lastname].compactMap { $0 }.joined(separator: " ")
		let role = user?.description ?? ""
		let firstname = user?.firstname ?? ""
		HStack(spacing: 6) {
			if !firstname.isEmpty {
				Text(name.trimmingCharacters(in: .whitespaces))
					.font(font(tokens.name.size, tokens.name.weight))
					.foregroundColor(Color(tokens.name.color))
			}
			if !role.isEmpty {
				if !firstname.isEmpty {
					Circle()
						.fill(Color(tokens.openMuted.opacity(0.65)))
						.frame(width: 4, height: 4)
				}
				Text(role)
					.font(font(tokens.role.size, tokens.role.weight))
					.foregroundColor(Color(tokens.role.color))
			}
			if let rating = resolved.review.rating, rating > 0 {
				V5Stars(rating: rating, color: V5CSS.color(config.starsColor) ?? .hex(0xFFCD4D))
			}
		}
		.lineLimit(1)
		.fixedSize()
		.padding(.trailing, 16)
		.background(GeometryReader { proxy in
			Color.clear
				.onAppear { lineWidth = proxy.size.width }
				.onChange(of: proxy.size.width) { lineWidth = $0 }
		})
	}
}

/// `ekoo-end-bounce` as a listen stops (`.is-pausing`, `.is-ended`): 1.045 at 40 %, 0.99 at 75 %, over 0.38 s
struct V5EndBounce: ViewModifier {
	let playing: Bool
	@Environment(\.accessibilityReduceMotion) private var reduceMotion
	@State private var scale = 1.0

	func body(content: Content) -> some View {
		content
			.scaleEffect(scale)
			.onChange(of: playing) { playing in
				guard !playing, !reduceMotion else { return }
				withAnimation(.timingCurve(0.22, 1, 0.36, 1, duration: 0.152)) { scale = 1.045 }
				DispatchQueue.main.asyncAfter(deadline: .now() + 0.152) {
					withAnimation(.easeInOut(duration: 0.133)) { scale = 0.99 }
				}
				DispatchQueue.main.asyncAfter(deadline: .now() + 0.285) {
					withAnimation(.easeOut(duration: 0.095)) { scale = 1 }
				}
			}
	}
}

struct V5Stars: View {
	let rating: Int
	let color: V5RGBA

	var body: some View {
		let filled = min(5, max(0, rating))
		HStack(spacing: 1) {
			ForEach(0..<5, id: \.self) { index in
				WidgetIconShape(definition: V5Stars.star)
					.fill(Color(color).opacity(index < filled ? 1 : 0.3))
					.frame(width: 10, height: 10)
			}
		}
		.accessibilityLabel("\(filled) / 5")
	}

	static let star = WidgetIcon.Definition(
		viewBox: CGSize(width: 14, height: 14),
		paths: ["M2.69 13.86c.14.12.31.16.49.13.19-.03.39-.13.59-.29L7 11.22l3.22 2.47c.21.16.41.26.59.29.19.03.36-.01.5-.13.15-.11.24-.27.27-.46s.01-.41-.08-.67l-1.28-3.96 3.26-2.44c.21-.16.36-.33.44-.5s.09-.35.03-.54c-.06-.18-.17-.32-.34-.41-.16-.09-.37-.13-.64-.13L9 4.78 7.79.8C7.71.54 7.6.34 7.47.21 7.34.07 7.18 0 7 0s-.34.07-.47.21c-.13.13-.24.33-.32.59L4.99 4.78l-4-.03c-.26 0-.47.04-.64.13-.16.09-.27.23-.33.41-.06.19-.05.37.03.54s.23.34.44.5l3.26 2.44-1.28 3.96c-.08.26-.11.48-.08.67s.12.35.27.46z"]
	)
}

// MARK: - Track

/// The progress: the 52-bar wave (bars before the playhead filled) or a thin line with a thumb. A drag seeks.
struct V5Track: View {
	@Environment(\.widgetLabels) private var labels
	@Environment(\.accessibilityReduceMotion) private var reduceMotion
	@ObservedObject var viewModel: WidgetViewModel
	@ObservedObject private var progress: PlaybackProgress
	let config: EkooV5Config
	let tokens: V5Tokens
	// Reset by SwiftUI when the drag is cancelled (a scroll took it), so the playhead never stays stuck
	@GestureState private var dragRatio: Double?

	init(viewModel: WidgetViewModel, config: EkooV5Config, tokens: V5Tokens) {
		self.viewModel = viewModel
		progress = viewModel.progress
		self.config = config
		self.tokens = tokens
	}

	var body: some View {
		let ratio = dragRatio ?? progress.progressRatio
		let playing: Bool = { if case .playing = viewModel.state { return true } else { return false } }()
		GeometryReader { proxy in
			Group {
				if config.track == "line" {
					line(ratio: ratio, width: proxy.size.width)
				} else {
					TimelineView(.animation(paused: !playing || reduceMotion)) { timeline in
						Canvas { context, size in
							Self.drawWave(
								in: &context,
								size: size,
								ratio: ratio,
								time: playing && !reduceMotion ? timeline.date.timeIntervalSinceReferenceDate : nil,
								done: Color(tokens.openAccent),
								off: Color(tokens.openInk.opacity(0.22))
							)
						}
					}
				}
			}
			.contentShape(Rectangle())
			.onTapGesture(coordinateSpace: .local) { location in
				guard proxy.size.width > 0 else { return }
				viewModel.seek(toRatio: min(max(location.x / proxy.size.width, 0), 1))
			}
			// Simultaneous, so a page scroll that starts on the track still scrolls; only a mostly horizontal
			// drag seeks
			.simultaneousGesture(
				DragGesture(minimumDistance: 6)
					.updating($dragRatio) { value, state, _ in
						guard proxy.size.width > 0, abs(value.translation.width) > abs(value.translation.height) else { return }
						state = min(max(value.location.x / proxy.size.width, 0), 1)
					}
					.onEnded { value in
						guard proxy.size.width > 0, abs(value.translation.width) > abs(value.translation.height) else { return }
						viewModel.seek(toRatio: min(max(value.location.x / proxy.size.width, 0), 1))
					}
			)
		}
		.accessibilityElement()
		.accessibilityLabel(labels.audioProgress)
		.accessibilityValue("\(Int((progress.progressRatio * 100).rounded())) %")
		.accessibilityAdjustableAction { direction in
			let step = 0.1
			switch direction {
			case .increment: viewModel.seek(toRatio: progress.progressRatio + step)
			case .decrement: viewModel.seek(toRatio: progress.progressRatio - step)
			@unknown default: break
			}
		}
	}

	/// The range input: a 3-pt line, filled to the playhead, and a 14-pt thumb
	private func line(ratio: Double, width: CGFloat) -> some View {
		ZStack(alignment: .leading) {
			RoundedRectangle(cornerRadius: 4)
				.fill(Color(tokens.openInk.opacity(0.22)))
				.frame(height: 3)
			RoundedRectangle(cornerRadius: 4)
				.fill(Color(tokens.openAccent))
				.frame(width: width * ratio, height: 3)
			Circle()
				.fill(Color(tokens.openAccent))
				.overlay(Circle().strokeBorder(Color.white, lineWidth: 1))
				.frame(width: 14, height: 14)
				.shadow(color: .black.opacity(0.15), radius: 1, y: 1)
				.offset(x: (width - 14) * ratio)
		}
		.frame(maxHeight: .infinity)
	}

	/// One swell of the wave around the playhead, in seconds
	static let wavePeriod = 1.4

	/// The bars spread over the width, 1 to 2 pt wide. While it plays, the bars around the playhead swell gently, a
	/// soft ripple running through them, strongest at the playhead and fading out 4 bars away. The web's
	/// `ekoo-wave-live` steps them between 100 % and 72 % every 0.23 s: too restless on a phone. The bar under the
	/// playhead fills as it is played, so the progress glides instead of ticking bar by bar.
	static func drawWave(in context: inout GraphicsContext, size: CGSize, ratio: Double, time: Double?, done: Color, off: Color) {
		let bars = V5Icon.waveBars
		let count = bars.count
		let barWidth = min(2, max(1, (size.width - Double(count - 1)) / Double(count)))
		let spacing = count > 1 ? (size.width - barWidth * Double(count)) / Double(count - 1) : 0
		let position = min(max(ratio, 0), 1) * Double(count)
		let phase = time.map { ($0 / wavePeriod).truncatingRemainder(dividingBy: 1) }
		for index in 0..<count {
			let height = bars[index] / 100 * size.height * (phase.map { swell(index: index, position: position, phase: $0) } ?? 1)
			let rect = CGRect(
				x: Double(index) * (barWidth + spacing),
				y: (size.height - height) / 2,
				width: barWidth,
				height: height
			)
			let path = Path(roundedRect: rect, cornerRadius: barWidth / 2)
			// How much of this bar is played: 0 ahead of the playhead, 1 behind it, in between under it
			let played = min(max(position - Double(index), 0), 1)
			if played < 1 { context.fill(path, with: .color(off)) }
			if played > 0 { context.fill(path, with: .color(done.opacity(played))) }
		}
	}

	/// A bar's height factor in the wave: 1 away from the playhead, down to 0.8 at the trough of the swell
	static func swell(index: Int, position: Double, phase: Double) -> Double {
		let distance = Double(index) + 0.5 - position
		guard abs(distance) < 4 else { return 1 }
		// Smooth falloff: 1 at the playhead, 0 four bars away
		let weight = pow(cos(distance / 4 * .pi / 2), 2)
		let wave = 0.5 + 0.5 * sin(2 * .pi * phase - distance * 0.7)
		return 1 - 0.2 * weight * wave
	}
}

/// Its content at its own height up to [limit], scrolled beyond (`max-height` and `overflow: auto`)
struct V5CappedScroll<Content: View>: View {
	let limit: CGFloat
	@ViewBuilder let content: Content
	@State private var height: CGFloat = 0

	var body: some View {
		ScrollView {
			content
				.background(GeometryReader { proxy in
					Color.clear.preference(key: V5ContentHeightKey.self, value: proxy.size.height)
				})
		}
		.frame(height: height > 0 ? min(height, limit) : nil)
		.frame(maxHeight: limit)
		.onPreferenceChange(V5ContentHeightKey.self) { height = $0 }
	}
}

private struct V5ContentHeightKey: PreferenceKey {
	static let defaultValue: CGFloat = 0
	static func reduce(value: inout CGFloat, nextValue: () -> CGFloat) { value = max(value, nextValue()) }
}

#if canImport(UIKit)
/// The views a widget floats over the window (its options, its transcript): a touch on one of them is not outside
/// the widget for the others
@MainActor
enum V5FloatingPanels {
	static let all = NSHashTable<UIView>.weakObjects()

	static func contain(_ point: CGPoint) -> Bool {
		all.allObjects.contains { $0.superview != nil && $0.frame.contains(point) }
	}
}

/// What floats over the window, out of the widget's frame like Android's popups: a scroll view, a list's row or a
/// React Native or Flutter host would cut it off, keep its touches or make room for it.
/// - `top`: the options, at the end of the anchor's top edge (its start, reversed), `gap` above it.
/// - `bottom`: the transcript, at the anchor's start (its end, reversed), `gap` under it, kept 16 in from the window's
///   sides; with no room under the anchor, above it, `aboveRoom` higher (over the options' place).
/// It follows the anchor at every frame while it is there (a scroll, a screen pushed), fades in from 6 nearer the
/// anchor's edge and leaves with its screen. While it is there, a touch that starts outside the widget (the anchor and
/// what it floats) runs `onOutsideTouch`; that touch still goes on to what it touched, a scroll or a button of the app.
struct V5FloatingLayer<Content: View>: UIViewRepresentable {
	var edge: VerticalEdge = .top
	let reverse: Bool
	let gap: CGFloat
	var aboveRoom: CGFloat = 0
	var leaveDuration: Double = 0.2
	let onOutsideTouch: () -> Void
	/// Built for the window's width
	@ViewBuilder let content: (CGFloat) -> Content

	func makeUIView(context: Context) -> Anchor {
		let view = Anchor()
		view.isUserInteractionEnabled = false
		return view
	}

	func updateUIView(_ view: Anchor, context: Context) {
		view.edge = edge
		view.reverse = reverse
		view.gap = gap
		view.aboveRoom = aboveRoom
		view.leaveDuration = leaveDuration
		view.onOutsideTouch = onOutsideTouch
		view.show { AnyView(content($0)) }
	}

	static func dismantleUIView(_ view: Anchor, coordinator: ()) {
		view.leave()
	}

	final class Anchor: UIView {
		var edge: VerticalEdge = .top
		var reverse = false
		var gap: CGFloat = 8
		var aboveRoom: CGFloat = 0
		var leaveDuration = 0.2
		var onOutsideTouch: (() -> Void)?
		private var make: ((CGFloat) -> AnyView)?
		private var host: Host?
		private var panel: UIView?
		private var size: CGSize = .zero
		private var link: CADisplayLink?
		private var recognizer: TouchDown?

		/// Fades in from 6 nearer the anchor
		private var lift: CGFloat { edge == .top ? 6 : -6 }

		func show(_ make: @escaping (CGFloat) -> AnyView) {
			self.make = make
			if let host, let window {
				host.rootView = make(window.bounds.width)
				measure()
				place()
			} else {
				attach()
			}
		}

		override func didMoveToWindow() {
			super.didMoveToWindow()
			if window == nil {
				tearDown(animated: false)
			} else {
				attach()
			}
		}

		override func layoutSubviews() {
			super.layoutSubviews()
			place()
		}

		/// Its SwiftUI parent dropped it (closed): it fades out
		func leave() {
			make = nil
			tearDown(animated: true)
		}

		private func attach() {
			guard host == nil, let make, let window else { return }
			let host = Host(rootView: make(window.bounds.width))
			host.view.backgroundColor = .clear
			// Its content grows after its first layout (a scroll capped at its text's height): measured again then
			host.sizingOptions = .preferredContentSize
			host.onResize = { [weak self] in
				self?.measure()
				self?.place()
			}
			let panel = UIView()
			panel.addSubview(host.view)
			// Above the window's view that holds the widget's screen (the root view, or a presented sheet's): a
			// sheet or an alert presented later comes over it
			var screen: UIView = self
			while let parent = screen.superview, parent !== window { screen = parent }
			if screen.superview === window {
				window.insertSubview(panel, aboveSubview: screen)
			} else {
				window.addSubview(panel)
			}
			V5FloatingPanels.all.add(panel)
			self.host = host
			self.panel = panel
			measure()
			place()
			panel.alpha = 0
			panel.transform = CGAffineTransform(translationX: 0, y: lift)
			UIView.animate(withDuration: 0.2, delay: 0, options: [.curveEaseOut, .allowUserInteraction]) {
				panel.alpha = 1
				panel.transform = .identity
			}
			let link = CADisplayLink(target: Ticker(self), selector: #selector(Ticker.tick))
			link.add(to: .main, forMode: .common)
			self.link = link
			let recognizer = TouchDown { [weak self] point in
				guard let self, let window = self.window else { return }
				let onAnchor = self.convert(self.bounds, to: window).contains(point)
				if !onAnchor, !V5FloatingPanels.contain(point) { self.onOutsideTouch?() }
			}
			window.addGestureRecognizer(recognizer)
			self.recognizer = recognizer
		}

		fileprivate func measure() {
			guard let host else { return }
			let fitting = host.sizeThatFits(in: CGSize(width: CGFloat.greatestFiniteMagnitude, height: CGFloat.greatestFiniteMagnitude))
			size = CGSize(width: ceil(fitting.width), height: ceil(fitting.height))
		}

		/// At the anchor's edge, wherever it went
		fileprivate func place() {
			guard let panel, let host, let window else { return }
			let rect = convert(bounds, to: window)
			let origin: CGPoint
			switch edge {
			case .top:
				origin = CGPoint(x: reverse ? rect.minX : rect.maxX - size.width, y: rect.minY - gap - size.height)
			case .bottom:
				let margin: CGFloat = 16
				let x = min(max(reverse ? rect.maxX - size.width : rect.minX, margin), window.bounds.width - margin - size.width)
				let below = rect.maxY + gap
				let above = rect.minY - gap - aboveRoom - size.height
				let room = window.bounds.height - window.safeAreaInsets.bottom - margin
				let y = below + size.height > room && above >= window.safeAreaInsets.top + margin ? above : below
				origin = CGPoint(x: x, y: y)
			}
			if panel.bounds.size != size {
				panel.bounds = CGRect(origin: .zero, size: size)
				host.view.frame = panel.bounds
			}
			let center = CGPoint(x: origin.x + size.width / 2, y: origin.y + size.height / 2)
			if panel.center != center { panel.center = center }
		}

		private func tearDown(animated: Bool) {
			link?.invalidate()
			link = nil
			recognizer?.view?.removeGestureRecognizer(recognizer!)
			recognizer = nil
			if let panel {
				V5FloatingPanels.all.remove(panel)
				if animated {
					let lift = self.lift
					UIView.animate(withDuration: leaveDuration, delay: 0, options: [.curveEaseOut]) {
						panel.alpha = 0
						panel.transform = CGAffineTransform(translationX: 0, y: lift)
					} completion: { _ in
						panel.removeFromSuperview()
					}
				} else {
					panel.removeFromSuperview()
				}
			}
			panel = nil
			host = nil
		}
	}

	/// Tells when its content's size changed
	final class Host: UIHostingController<AnyView> {
		var onResize: (() -> Void)?
		override var preferredContentSize: CGSize {
			didSet { if preferredContentSize != oldValue { onResize?() } }
		}
	}

	/// The display link's target, weak: the link keeps its target
	@MainActor private final class Ticker: NSObject {
		weak var anchor: Anchor?
		init(_ anchor: Anchor) { self.anchor = anchor }
		@objc func tick() { anchor?.place() }
	}

	/// Sees each touch begin and fails at once: it never takes a touch from the app's own gestures
	final class TouchDown: UIGestureRecognizer {
		private let began: (CGPoint) -> Void

		init(began: @escaping (CGPoint) -> Void) {
			self.began = began
			super.init(target: nil, action: nil)
			cancelsTouchesInView = false
			delaysTouchesBegan = false
			delaysTouchesEnded = false
		}

		override func touchesBegan(_ touches: Set<UITouch>, with event: UIEvent) {
			if let touch = touches.first, let window = view as? UIWindow {
				began(touch.location(in: window))
			}
			state = .failed
		}

		override func canPrevent(_ preventedGestureRecognizer: UIGestureRecognizer) -> Bool { false }
	}
}
#endif

#endif

/// The touch zone around one of the stacked actions: its chip 1 from the gap, shrunk under a touch
private struct V5StackedZoneStyle: ButtonStyle {
	let width: CGFloat
	let height: CGFloat
	let alignment: Alignment

	func makeBody(configuration: Configuration) -> some View {
		configuration.label
			.scaleEffect(configuration.isPressed ? 0.9 : 1)
			.opacity(configuration.isPressed ? 0.7 : 1)
			.animation(.easeOut(duration: configuration.isPressed ? 0.08 : 0.16), value: configuration.isPressed)
			.padding(.vertical, 1)
			.frame(width: width, height: height, alignment: alignment)
			.contentShape(Rectangle())
	}
}
