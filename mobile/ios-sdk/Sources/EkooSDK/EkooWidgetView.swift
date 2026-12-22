import Foundation

#if canImport(SwiftUI)
import SwiftUI
#if canImport(UIKit)
import UIKit
#endif

public struct EkooWidgetView: View {
	private let productId: String
	private let locale: String
	private let variant: String
	private let options: EkooWidgetOptions
	private let onEvent: EkooEventHandler?

	public init(
		productId: String,
		locale: String,
		variant: String = "default",
		options: EkooWidgetOptions = .init(),
		onEvent: EkooEventHandler? = nil
	) {
		self.productId = productId
		self.locale = locale
		self.variant = variant
		self.options = options
		self.onEvent = onEvent
	}

	public var body: some View {
		if EkooMissingProductView.isMissing(productId) {
			EkooMissingProductView(productId: productId, onEvent: onEvent)
		} else {
			// Another product, language, variant or options is another widget, with its own model, like Android's key
			WidgetContentView(productId: productId, locale: locale, variant: variant, options: options, onEvent: onEvent)
				.id(WidgetIdentity(productId: productId, locale: locale, variant: variant, options: options))
		}
	}

	private struct WidgetIdentity: Hashable {
		let productId: String
		let locale: String
		let variant: String
		let options: EkooWidgetOptions
	}
}

/// The widget for one product: its model is made once, when SwiftUI first needs it, not on every parent update.
private struct WidgetContentView: View {
	@StateObject private var viewModel: WidgetViewModel
	private let onEvent: EkooEventHandler?

	init(productId: String, locale: String, variant: String, options: EkooWidgetOptions, onEvent: EkooEventHandler?) {
		self.onEvent = onEvent
		// An autoclosure: evaluated once for the view's lifetime. `EkooWidgetView` only makes it with a product id,
		// it cannot throw.
		_viewModel = StateObject(
			wrappedValue: try! WidgetViewModel(
				productId: productId,
				locale: locale,
				variant: variant,
				options: options,
				eventHandler: onEvent
			)
		)
	}

	var body: some View {
		// The host's latest callback, like Android's
		let _ = (viewModel.eventHandler = onEvent)
		Group {
			Group {
				// Nothing is drawn until a widget resolves, nor once it is hidden (unknown product, no audio,
				// load error), like the web widget and Android. The zero-height base keeps the view in the
				// hierarchy so that loading and disappearance still run.
				ZStack(alignment: .topLeading) {
					// Finds its screen as soon as it is shown, before its stats: they belong to the screen's page.
					Color.clear.frame(height: 0)
					#if canImport(UIKit)
						.background(PageFollower(viewModel: viewModel))
					#endif

					if EkooWidgetView.rendersWidget(in: viewModel.state) {
						VStack(alignment: .leading, spacing: 8) {
							if viewModel.widgetVersion == .v5 {
								V5InPageView(viewModel: viewModel)
									.environment(\.v5AnimationsPaused, !viewModel.isOnScreen)
							} else {
								StandaloneWidgetView(viewModel: viewModel)
							}

							// The v4 card, under the widget; widget 5.0.0 floats its transcript over the page (`V5InPageView`)
							if viewModel.isTranscriptPresented, viewModel.widgetVersion != .v5,
							   let transcript = viewModel.resolvedWidget?.review.transcript, !transcript.isEmpty {
								StandaloneTranscriptOverlayView(
									transcript: transcript,
									theme: viewModel.styleContext.theme,
									onClose: { viewModel.closeTranscript() }
								)
								.transition(.opacity.combined(with: .move(edge: .top)))
							}
						}
						.animation(.easeOut(duration: 0.25), value: viewModel.isTranscriptPresented)
						.background(
							WidgetVisibilityReader { frame in
								viewModel.updateFrame(frame)
							}
						)
					}
				}
				.task {
					await viewModel.onAppear()
				}
				.onDisappear {
					viewModel.onDisappear()
				}
				.environment(
					\.widgetLabels,
					WidgetLabels.of(
						locale: viewModel.locale,
						context: WidgetLabels.context(
							resolved: viewModel.resolvedWidget,
							// The hook as drawn: widget 5.0.0's comes from its own config
							mainText: viewModel.widgetVersion == .v5
								? viewModel.resolvedWidget?.v5Config.closedStateMainText ?? ""
								: viewModel.styleContext.appearances.closedStateMainText,
							secondaryText: viewModel.widgetVersion == .v5
								? viewModel.resolvedWidget?.v5Config.closedStateSecondaryText ?? ""
								: viewModel.styleContext.appearances.closedStateSecondaryText,
							productId: viewModel.productId
						)
					)
				)
			}
		}
	}
}

extension EkooWidgetView {
	static func rendersWidget(in state: EkooWidgetState) -> Bool {
		switch state {
		case .idle, .loading, .hidden: return false
		case .visible, .playing, .paused, .stopped: return true
		}
	}
}

/// No product id (empty or blank): nothing is drawn, like the web widget, and the app hears it once as `hidden`
/// (`invalidProductId`). Nothing is loaded nor sent.
struct EkooMissingProductView: View {
	let productId: String
	let onEvent: EkooEventHandler?

	nonisolated static func isMissing(_ productId: String) -> Bool {
		productId.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
	}

	var body: some View {
		Color.clear
			.frame(width: 0, height: 0)
			.accessibilityHidden(true)
			.onAppear {
				onEvent?(EkooWidgetEvent(
					type: .hidden,
					widgetId: "",
					productId: productId,
					reason: "invalidProductId",
					error: .invalidProductId
				))
			}
	}
}

// MARK: - Web widget 4.0.0 metrics
// Measured on the web standalone widget (computed styles, 402pt-wide viewport). Mobile reuses them as
// points so both render at the same size.

enum StandaloneMetrics {
	static let circleSize: CGFloat = 80
	/// The player panel starts at the circle's center (`margin-left: -40px; padding-left: 40px`).
	static let panelOverlap: CGFloat = 40
	/// `.ekoo-widget-container-player` width: 280px, 350px with a picture.
	static let panelWidth: CGFloat = 280
	static let panelWidthWithImage: CGFloat = 350
	/// `.ekoo-widget-container-player-container { margin-inline: 15px }`
	static let contentInset: CGFloat = 15
	/// `.container-information-and-slider { gap: 6px }`
	static let blockSpacing: CGFloat = 6
	/// `.ekoo-informations { gap: 4px }`
	static let metadataSpacing: CGFloat = 4
	/// `.ekoo-slidecontainer { gap: 6px }`, duration `width: 40px`, book icon 14x14.
	static let rowSpacing: CGFloat = 6
	static let durationWidth: CGFloat = 40
	static let transcriptIconSize: CGFloat = 14
	/// The track's `flex: 1 1 129px` (Chrome's default range width): the row sizes to its content.
	static let trackWidth: CGFloat = 129
	/// `.ekoo-widget-container-hook { padding-inline: 15px }`, chevron 21x37 then 8px.
	static let hookInset: CGFloat = 15
	static let chevronSize = CGSize(width: 21, height: 37)
	static let chevronSpacing: CGFloat = 8
	static let hookMainSpacing: CGFloat = 2

	static func totalWidth(hasImage: Bool) -> CGFloat {
		circleSize - panelOverlap + (hasImage ? panelWidthWithImage : panelWidth)
	}

	/// Icon boxes of `.ekoo-player-img.*`.
	static func iconSize(for icon: String, playing: Bool) -> CGSize {
		if playing { return CGSize(width: 20, height: 24) }
		switch icon {
		case "icon-speaker": return CGSize(width: 30, height: 33)
		case "icon-headphones-one", "icon-headphones-two": return CGSize(width: 33, height: 34)
		default: return CGSize(width: 20, height: 24)
		}
	}
}

// MARK: - Main widget layout
//
// Mirrors the web CSS structure:
//   .ekoo-standalone-container { position: relative; display: flex; }
//     .ekoo-widget-container-player { position: absolute; margin-left: 40px; width: 0→280px }
//     .ekoo-widget-picture (circle, in flow at x=0)
//     .ekoo-widget-container-hook (text, fades out)
//
// Swift equivalent: ZStack where the circle is always on top,
// and the panel background starts at x=0 (circle left edge) so the
// circle appears embedded in the panel. Inner leading padding=80 keeps
// content (text, slider) to the right of the circle.

private struct StandaloneWidgetView: View {
	@ObservedObject var viewModel: WidgetViewModel

	var body: some View {
		let behavior = viewModel.styleContext.behavior
		let isReverse = behavior.direction == "reverse"
		let scale = viewModel.styleContext.position.scale

		ZStack(alignment: isReverse ? .trailing : .leading) {
			// Layer 1 – background: hook text OR player panel (crossfade)
			if panelVisible {
				StandalonePlayerPanelView(viewModel: viewModel)
					.transition(.opacity)
			} else if !behavior.alwaysOpen {
				StandaloneHookView(viewModel: viewModel)
					.transition(.opacity)
			}

			// Layer 2 – circle always on top
			StandaloneCircleView(viewModel: viewModel)
		}
		.animation(.easeOut(duration: 0.3), value: panelVisible)
		.frame(maxWidth: .infinity, alignment: isReverse ? .trailing : .leading)
		.scaleEffect(scale, anchor: isReverse ? .topTrailing : .topLeading)
		// Unlike the web's `transform: scale` (drawn bigger, same room in the page), the widget takes the
		// room it is drawn in: nothing overlaps the views around it, and it lays out within the width.
		.modifier(ScaledLayoutModifier(scale: scale, alignTrailing: isReverse))
	}

	private var panelVisible: Bool {
		let behavior = viewModel.styleContext.behavior
		if behavior.alwaysOpen { return true }
		switch viewModel.state {
		case .playing, .paused: return true
		default: return false
		}
	}
}

// MARK: - Scale (`position.scale`)

private struct ScaledLayoutModifier: ViewModifier {
	let scale: Double
	let alignTrailing: Bool

	func body(content: Content) -> some View {
		if scale > 0, scale != 1 {
			ScaledLayout(scale: scale, alignTrailing: alignTrailing) { content }
		} else {
			content
		}
	}
}

/// Lays its child out at 1/scale of the room it gets and reports the child's size times scale, so a
/// child drawn with `scaleEffect(scale)` from the matching top corner fills exactly its frame.
struct ScaledLayout: Layout {
	let scale: Double
	let alignTrailing: Bool

	func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
		guard let child = subviews.first else { return .zero }
		let size = child.sizeThatFits(Self.unscaled(proposal, scale))
		return CGSize(width: size.width * scale, height: size.height * scale)
	}

	func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
		guard let child = subviews.first else { return }
		let inner = Self.unscaled(ProposedViewSize(bounds.size), scale)
		child.place(
			at: CGPoint(x: alignTrailing ? bounds.maxX : bounds.minX, y: bounds.minY),
			anchor: alignTrailing ? .topTrailing : .topLeading,
			proposal: inner
		)
	}

	static func unscaled(_ proposal: ProposedViewSize, _ scale: Double) -> ProposedViewSize {
		ProposedViewSize(width: proposal.width.map { $0 / scale }, height: proposal.height.map { $0 / scale })
	}
}

// MARK: - Circle button (z-index top layer)

private struct StandaloneCircleView: View {
	@Environment(\.widgetLabels) private var labels

	@ObservedObject var viewModel: WidgetViewModel

	var body: some View {
		let theme = viewModel.styleContext.theme
		let behavior = viewModel.styleContext.behavior

		ZStack {
			if behavior.animation == "pulse" {
				StandalonePulseRingsView(
					pulseColor: color(theme.backgroundOutside),
					animationDuration: behavior.animationDuration
				)
				// Force view recreation when theme resolves so the
				// repeatForever animation restarts with the correct color.
				.id(theme.backgroundOutside)
			}

			Circle()
				.fill(
					RadialGradient(
						colors: [color(theme.backgroundInside), color(theme.backgroundOutside)],
						center: .center,
						startRadius: 0,
						// `radial-gradient(92.5% 92.5% at 50% 50%, ...)` on the 80pt circle
						endRadius: 80 * 0.925
					)
				)
				.frame(width: 80, height: 80)
				.overlay {
					// CSS `border` with `border-radius: 50%`: drawn inside the 80pt circle.
					Circle()
						.strokeBorder(color(theme.borderColor), lineWidth: max(theme.borderWidth, 0))
				}
				// `.ekoo-widget-picture { filter: drop-shadow(0px 2px 4px rgba(45, 55, 72, 0.3)) }`
				.shadow(color: Color(red: 45 / 255, green: 55 / 255, blue: 72 / 255).opacity(0.3), radius: 2, y: 2)

			if behavior.iconListen {
				StandaloneListenTextView(
					text: viewModel.locale == "en" ? "LISTEN" : "ÉCOUTER",
					color: color(theme.iconColor)
				)
				.frame(width: 80, height: 80)
				.allowsHitTesting(false)
			}

			Button {
				if case .playing = viewModel.state {
					viewModel.pause()
				} else {
					viewModel.play()
				}
			} label: {
				let isPlaying: Bool = { if case .playing = viewModel.state { return true } else { return false } }()
				let iconSize = StandaloneMetrics.iconSize(for: behavior.icon, playing: isPlaying)
				WidgetIconShape(definition: WidgetIcon.circleIcon(behavior.icon, playing: isPlaying))
					.fill(style: FillStyle(eoFill: false))
					.frame(width: iconSize.width, height: iconSize.height)
					.foregroundStyle(color(theme.iconColor))
					.frame(width: 80, height: 80)
				.contentShape(Circle())
			}
			.buttonStyle(.plain)
			// The icon is a drawn shape: VoiceOver needs the control's name
			.accessibilityLabel({ if case .playing = viewModel.state { return labels.pause } else { return labels.play } }())
		}
		.frame(width: 80, height: 80)
	}
}

// MARK: - Hook (closed state)
// The circle placeholder (Color.clear) aligns with the actual circle above in the ZStack.

private struct StandaloneHookView: View {
	@ObservedObject var viewModel: WidgetViewModel

	var body: some View {
		let theme = viewModel.styleContext.theme
		let behavior = viewModel.styleContext.behavior
		let appearances = viewModel.styleContext.appearances
		let isReverse = behavior.direction == "reverse"

		// Web: no background behind the hook, chevron then texts, all in the closed-state text color;
		// nothing at all when both texts are empty.
		let hasText = !appearances.closedStateMainText.isEmpty || !appearances.closedStateSecondaryText.isEmpty
		let chevron = StandaloneChevronShape(pointsLeft: !isReverse)
			.fill(color(theme.closedStateTextColor))
			.frame(width: StandaloneMetrics.chevronSize.width, height: StandaloneMetrics.chevronSize.height)
			.padding(isReverse ? .leading : .trailing, StandaloneMetrics.chevronSpacing)

		HStack(spacing: 0) {
			if isReverse {
				if hasText {
					hookText(theme: theme, appearances: appearances, isReverse: true)
					if behavior.closedStateDisplayChevron { chevron }
					Color.clear.frame(width: StandaloneMetrics.hookInset)
				}
				Color.clear.frame(width: 80, height: 80)
			} else {
				Color.clear.frame(width: 80, height: 80)
				if hasText {
					Color.clear.frame(width: StandaloneMetrics.hookInset)
					if behavior.closedStateDisplayChevron { chevron }
					hookText(theme: theme, appearances: appearances, isReverse: false)
				}
			}
		}
		.frame(height: StandaloneMetrics.circleSize)
		.contentShape(Rectangle())
		.onTapGesture {
			viewModel.play()
		}
	}

	private func hookText(
		theme: EkooStandaloneTheme,
		appearances: EkooStandaloneAppearances,
		isReverse: Bool
	) -> some View {
		VStack(alignment: isReverse ? .trailing : .leading, spacing: StandaloneMetrics.hookMainSpacing) {
			if !appearances.closedStateMainText.isEmpty {
				Text(appearances.closedStateMainText)
					.font(widgetFont(name: theme.fontFamily, size: theme.closedStateMainTextSize, weight: theme.closedStateMainTextWeight))
					.foregroundStyle(color(theme.closedStateTextColor))
					.lineLimit(2)
			}
			if !appearances.closedStateSecondaryText.isEmpty {
				Text(appearances.closedStateSecondaryText)
					.font(widgetFont(name: theme.fontFamily, size: theme.closedStateSecondaryTextSize, weight: theme.closedStateSecondaryTextWeight))
					.foregroundStyle(color(theme.closedStateTextColor))
					.lineLimit(2)
			}
		}
		.fixedSize(horizontal: false, vertical: true)
	}
}

// MARK: - Player panel (open state)
// Web: .ekoo-widget-container-player { margin-left: 40px; padding-left: 40px; }
// Swift: outer padding(.leading, 40) places panel at x=40, inner padding(.leading, 40)
// ensures content starts at x=80 (circle's right edge).

private struct StandalonePlayerPanelView: View {
	@ObservedObject var viewModel: WidgetViewModel

	@ViewBuilder
	var body: some View {
		if let resolved = viewModel.resolvedWidget {
			let theme = viewModel.styleContext.theme
			let behavior = viewModel.styleContext.behavior
			let appearances = viewModel.styleContext.appearances
			let isReverse = behavior.direction == "reverse"

			let effectiveArtworkUrl: String? = {
				if let bg = appearances.backgroundImage, !bg.isEmpty { return bg }
				if let img = resolved.review.user?.imageUrl, !img.isEmpty { return img }
				return nil
			}()
			let showsImage = behavior.showImage && effectiveArtworkUrl != nil

			// Reversed, the picture goes to the far side, like the web's row-reverse
			HStack(spacing: StandaloneMetrics.contentInset) {
				if showsImage, isReverse {
					StandaloneArtworkView(resolved: resolved, theme: theme, backgroundImage: appearances.backgroundImage)
				}

				VStack(alignment: isReverse ? .trailing : .leading, spacing: StandaloneMetrics.blockSpacing) {
					StandaloneMetadataView(resolved: resolved, theme: theme, direction: behavior.direction)
					StandaloneProgressRowView(viewModel: viewModel, resolved: resolved)
				}
				.frame(maxWidth: .infinity, alignment: isReverse ? .trailing : .leading)

				if showsImage, !isReverse {
					StandaloneArtworkView(resolved: resolved, theme: theme, backgroundImage: appearances.backgroundImage)
				}
			}
			.padding(isReverse ? .trailing : .leading, StandaloneMetrics.circleSize + StandaloneMetrics.contentInset)
			.padding(isReverse ? .leading : .trailing, StandaloneMetrics.contentInset)
			.frame(height: StandaloneMetrics.circleSize)
			.frame(maxWidth: StandaloneMetrics.totalWidth(hasImage: showsImage))
			.background(alignment: isReverse ? .trailing : .leading) {
				// `linear-gradient(90deg, #fff, #ebebeb)` from the circle's center, round on the far side.
				UnevenRoundedRectangle(
					topLeadingRadius: isReverse ? 40 : 0,
					bottomLeadingRadius: isReverse ? 40 : 0,
					bottomTrailingRadius: isReverse ? 0 : 40,
					topTrailingRadius: isReverse ? 0 : 40,
					style: .continuous
				)
				.fill(
					LinearGradient(
						colors: [Color.white, Color(red: 235 / 255, green: 235 / 255, blue: 235 / 255)],
						startPoint: isReverse ? .trailing : .leading,
						endPoint: isReverse ? .leading : .trailing
					)
				)
				.padding(isReverse ? .trailing : .leading, StandaloneMetrics.panelOverlap)
				.overlayShadow(enabled: theme.playerShadow)
			}
		}
	}
}

// MARK: - Transcript overlay

private struct StandaloneTranscriptOverlayView: View {
	let transcript: String
	let theme: EkooStandaloneTheme
	let onClose: () -> Void
	@Environment(\.widgetLabels) private var labels

	var body: some View {
		VStack(alignment: .leading, spacing: 0) {
			HStack {
				Spacer()
				Button(action: onClose) {
					Image(systemName: "xmark")
						.font(.system(size: 12, weight: .bold))
						.foregroundStyle(color(theme.openStateTextColor).opacity(0.6))
						// A 44pt touch, Apple's minimum, without moving the card's text
						.padding(15)
						.contentShape(Rectangle())
						.padding(-15)
				}
				.buttonStyle(.plain)
				.accessibilityLabel(labels.closeTranscript)
			}
			.padding(.bottom, 6)

			ScrollView {
				Text(transcript)
					.font(widgetFont(name: theme.fontFamily, size: 12, weight: 400))
					.foregroundStyle(color(theme.openStateTextColor).opacity(0.9))
					.frame(maxWidth: .infinity, alignment: .leading)
			}
			.frame(maxHeight: 200)
		}
		.padding(.horizontal, 16)
		.padding(.vertical, 14)
		.background(Color.white, in: RoundedRectangle(cornerRadius: 16, style: .continuous))
		.shadow(color: Color.black.opacity(0.10), radius: 8, y: 2)
	}
}

// MARK: - Pulse rings animation

private struct StandalonePulseRingsView: View {
	let pulseColor: Color
	let animationDuration: String

	@State private var ring1Scale: CGFloat = 1.0
	@State private var ring1Opacity: Double = 0.7
	@State private var ring2Scale: CGFloat = 1.0
	@State private var ring2Opacity: Double = 0.7
	@State private var isVisible = true
	@Environment(\.accessibilityReduceMotion) private var reduceMotion

	var body: some View {
		ZStack {
			// Reduce Motion: no endless pulse, as in widget 5.0.0
			if isVisible, !reduceMotion {
				Circle()
					.fill(pulseColor.opacity(ring1Opacity))
					.scaleEffect(ring1Scale)
					.frame(width: 80, height: 80)
				Circle()
					.fill(pulseColor.opacity(ring2Opacity))
					.scaleEffect(ring2Scale)
					.frame(width: 80, height: 80)
			}
		}
		.onAppear {
			guard !reduceMotion else { return }
			startPulse()
			if animationDuration == "short" {
				DispatchQueue.main.asyncAfter(deadline: .now() + 5) {
					withAnimation(.easeOut(duration: 0.5)) { isVisible = false }
				}
			}
		}
	}

	private func startPulse() {
		withAnimation(.easeOut(duration: 2).repeatForever(autoreverses: false)) {
			ring1Scale = 1.45
			ring1Opacity = 0
		}
		DispatchQueue.main.asyncAfter(deadline: .now() + 0.5) {
			withAnimation(.easeOut(duration: 2).repeatForever(autoreverses: false)) {
				ring2Scale = 1.45
				ring2Opacity = 0
			}
		}
	}
}

// MARK: - Artwork

private struct StandaloneArtworkView: View {
	let resolved: ResolvedWidgetData
	let theme: EkooStandaloneTheme
	var backgroundImage: String? = nil

	var body: some View {
		ZStack {
			Circle()
				.fill(color(theme.backgroundOutside).opacity(0.12))
				.frame(width: 56, height: 56)

			if let urlString = imageURL, let url = URL(string: urlString) {
				AsyncImage(url: url) { phase in
					switch phase {
					case .success(let image):
						image
							.resizable()
							.scaledToFill()
							.frame(width: 56, height: 56)
							.clipShape(Circle())
					default:
						initialsView
					}
				}
			} else {
				initialsView
			}
		}
		.frame(width: 56, height: 56)
	}

	@ViewBuilder
	private var initialsView: some View {
		if let initials = userInitials, !initials.isEmpty {
			Text(initials)
				.font(widgetFont(name: theme.fontFamily, size: 14, weight: 700))
				.foregroundStyle(color(theme.openStateTextColor))
		} else {
			Image(systemName: "person.fill")
				.font(.system(size: 20))
				.foregroundStyle(color(theme.openStateTextColor).opacity(0.6))
		}
	}

	private var imageURL: String? {
		if let bg = backgroundImage, !bg.isEmpty { return bg }
		guard let url = resolved.review.user?.imageUrl, !url.isEmpty else { return nil }
		// A reviewer's photo can be a path on the Ekoo server, like on the web
		if url.hasPrefix("http") { return url }
		guard let base = try? EkooSDK.configuration().baseUrl.absoluteString else { return url }
		return (base.hasSuffix("/") ? String(base.dropLast()) : base) + (url.hasPrefix("/") ? url : "/" + url)
	}

	private var userInitials: String? {
		let first = resolved.review.user?.firstname?.first.map(String.init) ?? ""
		let last = resolved.review.user?.lastname?.first.map(String.init) ?? ""
		let joined = first + last
		return joined.isEmpty ? nil : joined
	}
}

// MARK: - Metadata

private struct StandaloneMetadataView: View {
	let resolved: ResolvedWidgetData
	let theme: EkooStandaloneTheme
	let direction: String

	var body: some View {
		VStack(alignment: direction == "reverse" ? .trailing : .leading, spacing: StandaloneMetrics.metadataSpacing) {
			Text(title)
				.font(widgetFont(name: theme.fontFamily, size: 14, weight: 600))
				.foregroundStyle(color(theme.openStateTextColor))
				.lineLimit(1)

			if let description = userDescription {
				Text(description)
					.font(widgetFont(name: theme.fontFamily, size: 12, weight: 400))
					.foregroundStyle(color(theme.openStateTextColor))
					.lineLimit(1)
			}

			if let rating = resolved.review.rating, rating > 0 {
				HStack(spacing: 2) {
					ForEach(0..<5, id: \.self) { index in
						// The web's 14px stars, an empty one the same star at 30 %
						Image(systemName: "star.fill")
							.resizable()
							.scaledToFit()
							.frame(width: 14, height: 14)
							.foregroundStyle(color(theme.starsColor).opacity(index < rating ? 1.0 : 0.3))
					}
				}
			}
		}
		.frame(maxWidth: .infinity, alignment: direction == "reverse" ? .trailing : .leading)
	}

	private var title: String {
		let first = resolved.review.user?.firstname ?? ""
		let last = resolved.review.user?.lastname ?? ""
		let parts = [first, last].filter { !$0.isEmpty }
		let fullName = parts.joined(separator: " ")
		return fullName.isEmpty ? (resolved.review.name ?? resolved.productName ?? resolved.review.id) : fullName
	}

	private var userDescription: String? {
		resolved.review.user?.description
	}
}

// MARK: - Progress row
// Web order: [- 0:21] [────●────] [📖]; with the waveform the track comes last (`order: 1`); the row
// reversed with the widget (`flex-direction: row-reverse`)

private struct StandaloneProgressRowView: View {
	@Environment(\.widgetLabels) private var labels
	@ObservedObject var viewModel: WidgetViewModel
	let resolved: ResolvedWidgetData

	var body: some View {
		let behavior = viewModel.styleContext.behavior
		let waveform = viewModel.styleContext.appearances.showsWaveform
		let reverse = behavior.direction == "reverse"

		HStack(spacing: StandaloneMetrics.rowSpacing) {
			if reverse {
				if waveform { track; book } else { book; track }
				duration
			} else {
				duration
				if waveform { book; track } else { track; book }
			}
		}
		.frame(maxWidth: .infinity, alignment: reverse ? .trailing : .leading)
	}

	private var duration: some View {
		let theme = viewModel.styleContext.theme
		return PlaybackProgressReader(progress: viewModel.progress) { Text($0.durationLabel) }
			.font(widgetFont(name: theme.fontFamily, size: 12, weight: 600))
			.foregroundStyle(color(theme.openStateTextColor))
			.monospacedDigit()
			.lineLimit(1)
			.fixedSize()
			.frame(minWidth: StandaloneMetrics.durationWidth, alignment: .leading)
	}

	@ViewBuilder
	private var book: some View {
		let theme = viewModel.styleContext.theme
		let behavior = viewModel.styleContext.behavior
		let hasTranscript = !(resolved.review.transcript ?? "").isEmpty
		if behavior.showTranscript && hasTranscript {
			Button {
				if viewModel.isTranscriptPresented {
					viewModel.closeTranscript()
				} else {
					viewModel.openTranscript()
				}
			} label: {
				// `background-size: 16px 16px` in a 14x14 box: the 24-unit icon at 16pt, 2-unit stroke.
				WidgetIconShape(definition: WidgetIcon.bookOpenText)
					.stroke(color(theme.openStateTextColor), style: StrokeStyle(lineWidth: 2 * 16 / 24, lineCap: .round, lineJoin: .round))
					.frame(width: 16, height: 16)
					.frame(width: StandaloneMetrics.transcriptIconSize, height: StandaloneMetrics.transcriptIconSize)
					// A 44pt touch, Apple's minimum, without moving the row
					.contentShape(Rectangle().inset(by: -15))
			}
			.buttonStyle(.plain)
			.accessibilityLabel(labels.showTranscript)
		}
	}

	@ViewBuilder
	private var track: some View {
		let theme = viewModel.styleContext.theme
		let css = viewModel.styleContext.cssOverrides
		if viewModel.styleContext.appearances.showsWaveform {
			PlaybackProgressReader(progress: viewModel.progress) { progress in
				StandaloneWaveformProgressView(
					style: .waveform,
					ratio: progress.progressRatio,
					activeColor: color(css.progressActive ?? theme.backgroundInside, fallback: .white),
					inactiveColor: color(css.progressInactive ?? "#00000026", fallback: Color.black.opacity(0.15)),
					height: css.waveformHeight ?? 12,
					onSeek: { viewModel.seek(toRatio: $0) }
				)
			}
			.frame(minWidth: 0, maxWidth: StandaloneMetrics.trackWidth)
		} else {
			// The web range input: a 4pt #e0e0e0 track (filled only when the CSS sets
			// --ekoo-progress-active / -inactive) and an 8pt thumb in the theme gradient.
			let filled = css.progressActive != nil || css.progressInactive != nil
			PlaybackProgressReader(progress: viewModel.progress) { progress in
				StandaloneWaveformProgressView(
					style: .line(
						thumbInside: color(theme.backgroundInside),
						thumbOutside: color(theme.backgroundOutside),
						filled: filled
					),
					ratio: progress.progressRatio,
					activeColor: color(css.progressActive ?? "#fff", fallback: .white),
					inactiveColor: filled
						? color(css.progressInactive ?? "#00000026", fallback: Color.black.opacity(0.15))
						: Color(red: 224 / 255, green: 224 / 255, blue: 224 / 255),
					height: 8,
					onSeek: { viewModel.seek(toRatio: $0) }
				)
			}
			.frame(minWidth: 0, maxWidth: StandaloneMetrics.trackWidth)
		}
	}
}

// MARK: - Waveform progress
// Widget 4.0.0 `progressBackground`: the built-in 60x24 pattern of 12 bars, repeated along the
// track at the waveform height, the played part in the active color.

private struct StandaloneWaveformProgressView: View {
	@Environment(\.widgetLabels) private var labels
	enum Style {
		case waveform
		/// The plain web range input: thin track and a small round thumb.
		case line(thumbInside: Color, thumbOutside: Color, filled: Bool)
	}

	let style: Style
	let ratio: Double
	let activeColor: Color
	let inactiveColor: Color
	let height: Double
	let onSeek: (Double) -> Void

	/// (x, y, height) of each bar in the 60x24 pattern; every bar is 3 wide with rounded ends.
	private static let bars: [(x: Double, y: Double, height: Double)] = [
		(0, 7, 10), (5, 3, 18), (10, 5, 14), (15, 0, 24), (20, 6, 12), (25, 4, 16),
		(30, 8, 8), (35, 2, 20), (40, 5, 14), (45, 7, 10), (50, 1, 22), (55, 4, 16)
	]

	/// Touch area, taller than the bars so the track stays easy to hit.
	private static let touchHeight: Double = 32

	var body: some View {
		GeometryReader { proxy in
			let width = proxy.size.width
			Canvas { context, size in
				let clamped = min(max(ratio, 0), 1)
				switch style {
				case .waveform:
					let bars = Self.path(width: size.width, height: size.height)
					context.fill(bars, with: .color(inactiveColor))
					let played = CGRect(x: 0, y: 0, width: size.width * CGFloat(clamped), height: size.height)
					context.clip(to: Path(played))
					context.fill(bars, with: .color(activeColor))
				case let .line(thumbInside, thumbOutside, filled):
					let trackHeight: CGFloat = 4
					let track = CGRect(x: 0, y: (size.height - trackHeight) / 2, width: size.width, height: trackHeight)
					let trackPath = Path(roundedRect: track, cornerRadius: trackHeight / 2)
					context.fill(trackPath, with: .color(inactiveColor))
					if filled {
						var played = context
						played.clip(to: Path(CGRect(x: 0, y: 0, width: size.width * CGFloat(clamped), height: size.height)))
						played.fill(trackPath, with: .color(activeColor))
					}
					// A range thumb stays inside the track: its center runs from 4 to width - 4.
					let thumb: CGFloat = 8
					let centerX = thumb / 2 + (size.width - thumb) * CGFloat(clamped)
					let thumbRect = CGRect(x: centerX - thumb / 2, y: (size.height - thumb) / 2, width: thumb, height: thumb)
					context.fill(
						Path(ellipseIn: thumbRect),
						with: .radialGradient(
							Gradient(colors: [thumbInside, thumbOutside]),
							center: CGPoint(x: thumbRect.midX, y: thumbRect.midY),
							startRadius: 0,
							endRadius: thumb * 0.925
						)
					)
				}
			}
			.frame(width: width, height: max(height, 4))
			.frame(maxHeight: .infinity)
			.contentShape(Rectangle())
			.onTapGesture(coordinateSpace: .local) { location in
				guard width > 0 else { return }
				onSeek(min(max(location.x / width, 0), 1))
			}
			// Simultaneous, so a page scroll that starts on the track still scrolls; only a mostly
			// horizontal drag seeks.
			.simultaneousGesture(
				DragGesture(minimumDistance: 6)
					.onChanged { value in
						guard width > 0, abs(value.translation.width) > abs(value.translation.height) else { return }
						onSeek(min(max(value.location.x / width, 0), 1))
					}
			)
		}
		.frame(height: max(height, Self.touchHeight))
		.frame(height: height)
		.accessibilityElement()
		.accessibilityLabel(labels.audioProgress)
		.accessibilityValue("\(Int((min(max(ratio, 0), 1) * 100).rounded())) %")
		.accessibilityAdjustableAction { direction in
			switch direction {
			case .increment: onSeek(min(ratio + 0.1, 1))
			case .decrement: onSeek(max(ratio - 0.1, 0))
			@unknown default: break
			}
		}
	}

	private static func path(width: Double, height: Double) -> Path {
		let scale = height / 24
		let tileWidth = 60 * scale
		var path = Path()
		guard tileWidth > 0 else { return path }
		var origin = 0.0
		while origin < width {
			for bar in bars {
				let x = origin + bar.x * scale
				guard x < width else { break }
				let rect = CGRect(x: x, y: bar.y * scale, width: min(3 * scale, width - x), height: bar.height * scale)
				path.addRoundedRect(in: rect, cornerSize: CGSize(width: 1.5 * scale, height: 1.5 * scale))
			}
			origin += tileWidth
		}
		return path
	}
}

// MARK: - Closed-state chevron
// The web hook's 21x37 SVG chevron (direction "normal" points left).

private struct StandaloneChevronShape: Shape {
	let pointsLeft: Bool

	func path(in rect: CGRect) -> Path {
		let sx = rect.width / 21
		let sy = rect.height / 37
		func p(_ x: CGFloat, _ y: CGFloat) -> CGPoint {
			CGPoint(x: rect.minX + (pointsLeft ? x : 21 - x) * sx, y: rect.minY + y * sy)
		}
		// Outline of the web path: a 1.4-wide stroke from (20,1.3) to (1.4,18.5) to (20,35.7), round ends.
		var path = Path()
		path.move(to: p(18.62, 0.38))
		path.addLine(to: p(0.42, 17.28))
		path.addQuadCurve(to: p(0.40, 19.15), control: p(-0.25, 18.2))
		path.addLine(to: p(18.60, 36.60))
		path.addQuadCurve(to: p(20.58, 34.74), control: p(21.6, 37.6))
		path.addLine(to: p(3.39, 18.24))
		path.addLine(to: p(20.58, 2.27))
		path.addQuadCurve(to: p(18.62, 0.38), control: p(21.6, -0.6))
		path.closeSubpath()
		return path
	}
}

// MARK: - Curved "ÉCOUTER" label
// Web `getListenText()`: the word on an arc along the bottom of the circle, Arial 600, letter-spacing
// 0.1rem, in a 75x22 SVG scaled into the 40x20 `.ekoo-player-listen-text` box (factor 40/75).

private struct StandaloneListenTextView: View {
	let text: String
	let color: Color

	var body: some View {
		Canvas { context, size in
			let isEnglish = text == "LISTEN"
			let svgWidth: CGFloat = isEnglish ? 53 : 75
			let arcRadius: CGFloat = isEnglish ? 40 : 50
			let chord: CGFloat = svgWidth - 4
			let scale = min(40 / svgWidth, 20 / 22)
			let radius = arcRadius * scale
			let sagitta = (arcRadius - sqrt(arcRadius * arcRadius - chord * chord / 4)) * scale
			// The 20pt box sits at the bottom of the circle; the scaled SVG is centered in it.
			let boxTop = size.height - 20
			let chordY = boxTop + (20 - 22 * scale) / 2 + 11 * scale
			let center = CGPoint(x: size.width / 2, y: chordY + sagitta - radius)
			let fontSize = 13.333 * scale
			let tracking = 1.6 * scale

			let glyphs = text.map { character in
				context.resolve(
					Text(String(character))
						.font(.system(size: fontSize, weight: .semibold))
						.foregroundColor(color) // Text-returning variant, iOS 16
				)
			}
			let widths = glyphs.map { $0.measure(in: size).width }
			let total = widths.reduce(0, +) + tracking * CGFloat(max(widths.count - 1, 0))
			var offset = -total / 2
			for (glyph, width) in zip(glyphs, widths) {
				let arcPosition = offset + width / 2
				let angle = Double.pi / 2 - Double(arcPosition / radius)
				let point = CGPoint(
					x: center.x + radius * CGFloat(cos(angle)),
					y: center.y + radius * CGFloat(sin(angle))
				)
				var glyphContext = context
				glyphContext.translateBy(x: point.x, y: point.y)
				glyphContext.rotate(by: .radians(angle - Double.pi / 2))
				glyphContext.draw(glyph, at: .zero, anchor: .bottom)
				offset += width + tracking
			}
		}
	}
}

// MARK: - Shared helpers

private extension View {
	func overlayShadow(enabled: Bool) -> some View {
		// `box-shadow: 0 2px 8px rgba(0, 0, 0, 0.15)`
		shadow(color: enabled ? Color.black.opacity(0.15) : .clear, radius: 4, y: 2)
	}
}

func widgetFont(name: String, size: Double, weight: Int) -> Font {
	let resolvedWeight: Font.Weight
	switch weight {
	case 700...: resolvedWeight = .bold
	case 600...: resolvedWeight = .semibold
	case 500...: resolvedWeight = .medium
	default: resolvedWeight = .regular
	}
	if let family = installedFontFamily(name) {
		// Like a browser with a two-weight font (Arial, Helvetica): below 600 is regular, else bold.
		return .custom(family, size: size).weight(weight >= 600 ? .bold : .regular)
	}
	return .system(size: size, weight: resolvedWeight, design: genericFontDesign(name))
}

/// A CSS generic family the list falls back to (`Georgia, serif`): the system font of that design.
func genericFontDesign(_ cssFamily: String) -> Font.Design {
	for candidate in cssFamily.split(separator: ",") {
		switch candidate.trimmingCharacters(in: CharacterSet(charactersIn: " \"'")).lowercased() {
		case "serif", "ui-serif": return .serif
		case "monospace", "ui-monospace": return .monospaced
		case "ui-rounded": return .rounded
		case "sans-serif", "system-ui", "ui-sans-serif", "-apple-system": return .default
		default: continue
		}
	}
	return .default
}

/// The first family of a CSS `font-family` list that is installed on the device (iOS ships Arial,
/// Helvetica, Georgia...), so text renders with the web widget's font when it can.
private func installedFontFamily(_ cssFamily: String) -> String? {
	#if canImport(UIKit)
	let installed = UIFont.familyNames
	for candidate in cssFamily.split(separator: ",") {
		let name = candidate.trimmingCharacters(in: CharacterSet(charactersIn: " \"'"))
		if let match = installed.first(where: { $0.caseInsensitiveCompare(name) == .orderedSame }) {
			return match
		}
	}
	#endif
	return nil
}

private func color(_ hex: String, fallback: Color = .black) -> Color {
	let normalized = hex
		.trimmingCharacters(in: .whitespacesAndNewlines)
		.replacingOccurrences(of: "#", with: "")
	let expanded: String
	switch normalized.count {
	case 3, 4:
		// CSS short forms: #rgb, #rgba
		let doubled = normalized.map { "\($0)\($0)" }.joined()
		expanded = normalized.count == 3 ? doubled + "FF" : doubled
	case 6:
		expanded = normalized + "FF"
	case 8:
		expanded = normalized
	default:
		return fallback
	}
	guard let value = UInt64(expanded, radix: 16) else { return fallback }
	let red = Double((value >> 24) & 0xff) / 255
	let green = Double((value >> 16) & 0xff) / 255
	let blue = Double((value >> 8) & 0xff) / 255
	let alpha = Double(value & 0xff) / 255
	return Color(red: red, green: green, blue: blue, opacity: alpha)
}


#else
public struct EkooWidgetView {
	public init(
		productId: String,
		locale: String,
		variant: String = "default",
		options: EkooWidgetOptions = .init(),
		onEvent: EkooEventHandler? = nil
	) {}
}
#endif

/// Reports the share of the widget inside its window as it moves (scroll, layout), for `seen`. Works on iOS 16:
/// no `onScrollVisibilityChange` (iOS 18) nor two-parameter `onChange` (iOS 17).
struct WidgetVisibilityReader: View {
	let report: (CGRect) -> Void

	var body: some View {
		GeometryReader { proxy in
			let frame = proxy.frame(in: .global)
			Color.clear
				.onAppear { report(frame) }
				.onChange(of: frame) { frame in report(frame) }
		}
	}
}

enum WidgetVisibility {
	/// Share of `frame` inside `region` (where the widget can be seen), the key window when unknown.
	@MainActor
	static func fraction(of frame: CGRect, region: CGRect?) -> Double {
		if let region {
			return visibleFraction(of: frame, in: region)
		}
		#if canImport(UIKit)
		let window = UIApplication.shared.connectedScenes
			.compactMap { $0 as? UIWindowScene }
			.flatMap(\.windows)
			.first(where: \.isKeyWindow)
		guard let bounds = window?.bounds else {
			return 0
		}
		return visibleFraction(of: frame, in: bounds)
		#else
		return 1
		#endif
	}

	static func visibleFraction(of frame: CGRect, in bounds: CGRect) -> Double {
		let area = frame.width * frame.height
		guard area > 0 else {
			return 0
		}
		let visible = frame.intersection(bounds)
		return visible.isNull ? 0 : Double(visible.width * visible.height / area)
	}
}

#if canImport(UIKit)
/// An empty view that, once in a window, lets the model follow the screen the widget is on.
struct PageFollower: UIViewRepresentable {
	let viewModel: WidgetViewModel

	func makeUIView(context: Context) -> WindowMarkerView {
		let view = WindowMarkerView()
		view.onWindow = { [weak viewModel] view in
			viewModel?.followPage(of: view)
		}
		return view
	}

	func updateUIView(_ uiView: WindowMarkerView, context: Context) {}
}

final class WindowMarkerView: UIView {
	var onWindow: ((UIView) -> Void)?
	/// A view clipping the widget changed size or place.
	var onClippingChange: (() -> Void)?
	private var clippingObservations: [NSKeyValueObservation] = []

	override init(frame: CGRect) {
		super.init(frame: frame)
		isUserInteractionEnabled = false
		isHidden = true
	}

	required init?(coder: NSCoder) {
		fatalError("init(coder:) has not been implemented")
	}

	override func didMoveToWindow() {
		super.didMoveToWindow()
		clippingObservations = []
		guard let window else { return }
		onWindow?(self)
		// A scroll view's scroll does not move its visible part in the window: only a resize or a move does
		var current = superview
		while let ancestor = current, ancestor !== window {
			if ancestor.clipsToBounds {
				clippingObservations.append(ancestor.observe(\UIView.frame, options: []) { [weak self] _, _ in
					MainActor.assumeIsolated { self?.onClippingChange?() }
				})
				clippingObservations.append(ancestor.observe(\UIView.center, options: []) { [weak self] _, _ in
					MainActor.assumeIsolated { self?.onClippingChange?() }
				})
				clippingObservations.append(ancestor.observe(\UIView.bounds, options: [.old, .new]) { [weak self] _, change in
					guard change.oldValue?.size != change.newValue?.size else { return }
					MainActor.assumeIsolated { self?.onClippingChange?() }
				})
			}
			current = ancestor.superview
		}
	}
}

/// An invisible child of the widget's screen: UIKit tells it when another screen covers that screen (push,
/// full screen presentation) and when it is back, which a scroll never does, unlike `onDisappear`.
final class PageAppearanceProbe: UIViewController {
	private weak var model: WidgetViewModel?

	/// The screen holding `view`: its first view controller, up to the one directly in a navigation, tab or
	/// split controller (or the root or presented one), so a list cell's own hosting is never taken for it.
	static func page(containing view: UIView) -> UIViewController? {
		var responder: UIResponder? = view
		while let current = responder, !(current is UIViewController) {
			responder = current.next
		}
		guard var page = responder as? UIViewController else {
			return nil
		}
		while let parent = page.parent,
			!(parent is UINavigationController),
			!(parent is UITabBarController),
			!(parent is UISplitViewController) {
			page = parent
		}
		return page
	}

	/// The widgets' page of each screen, kept while the screen lives.
	private static var pages: [ObjectIdentifier: (screen: WeakController, page: WidgetPage)] = [:]

	private struct WeakController {
		weak var value: UIViewController?
	}

	/// The page shared by the widgets shown on `screen`: one session, one exit, printed and seen once per product.
	static func sharedPage(of screen: UIViewController, clock: @escaping () -> Int64) -> WidgetPage {
		pages = pages.filter { $0.value.screen.value != nil }
		let id = ObjectIdentifier(screen)
		if let existing = pages[id], existing.screen.value === screen {
			return existing.page
		}
		let page = WidgetPage(clock: clock)
		pages[id] = (WeakController(value: screen), page)
		return page
	}

	static func attach(to page: UIViewController, model: WidgetViewModel) -> PageAppearanceProbe {
		let probe = PageAppearanceProbe()
		probe.model = model
		page.addChild(probe)
		// As big as the page for a bubble: UIKit then tells it when the page's bars change
		if model.isSticky {
			probe.view.frame = page.view.bounds
			probe.view.autoresizingMask = [.flexibleWidth, .flexibleHeight]
		}
		page.view.addSubview(probe.view)
		probe.didMove(toParent: page)
		return probe
	}

	/// What covers the bottom of `window` on the screen holding `view`: the home indicator, and that screen's tab bar
	/// or toolbar, even where the screen stops above them.
	static func bottomInset(of view: UIView?, in window: UIWindow) -> CGFloat {
		let bottom = window.safeAreaInsets.bottom
		// Only a screen of a tab or navigation controller has bars: a sheet's own height is not one
		guard let page = view.flatMap(page(containing:)), page.parent is UITabBarController || page.parent is UINavigationController,
			let pageView = page.viewIfLoaded, pageView.window === window else {
			return bottom
		}
		let pageBottom = pageView.convert(pageView.bounds, to: window).maxY - pageView.safeAreaInsets.bottom
		return max(bottom, window.bounds.maxY - pageBottom)
	}

	override func viewSafeAreaInsetsDidChange() {
		super.viewSafeAreaInsetsDidChange()
		model?.onPageInsetsChange?()
	}

	override func viewDidLayoutSubviews() {
		super.viewDidLayoutSubviews()
		model?.onPageInsetsChange?()
	}

	/// Taken away while its screen is shown: that is no leaving of the screen.
	func detach() {
		model = nil
		willMove(toParent: nil)
		view.removeFromSuperview()
		removeFromParent()
	}

	override func loadView() {
		let view = UIView(frame: .zero)
		view.isUserInteractionEnabled = false
		view.isHidden = true
		self.view = view
	}

	/// Once shown: a swipe back started then cancelled shows nothing, and sends no second exit.
	override func viewDidAppear(_ animated: Bool) {
		super.viewDidAppear(animated)
		model?.pageShown(.covered)
	}

	override func viewDidDisappear(_ animated: Bool) {
		super.viewDidDisappear(animated)
		model?.pageLeft(.covered)
	}
}
#endif

#if canImport(SwiftUI)
/// Draws its content again at each playback tick, without the rest of the widget.
struct PlaybackProgressReader<Content: View>: View {
	@ObservedObject var progress: PlaybackProgress
	@ViewBuilder let content: (PlaybackProgress) -> Content

	var body: some View { content(progress) }
}
#endif
