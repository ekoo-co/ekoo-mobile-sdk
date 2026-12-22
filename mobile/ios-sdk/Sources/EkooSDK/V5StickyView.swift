import Foundation

// MARK: - Values

/// What the bubble and its card draw, from the config, as the web's stylesheet computes it on a phone.
struct V5StickyTokens: Equatable {
	/// bottom-right, bottom-left, top-right or top-left
	var position: String
	var top: Bool { position.hasPrefix("top") }
	var leading: Bool { position.hasSuffix("left") }
	/// `--ekoo-sticky-mobile-x/y`: from the screen's edges
	var offsetX: Double
	var offsetY: Double
	/// `zoom: var(--ekoo-scale)` on the dock
	var scale: Double

	/// The bubble: 72 wide, its design's look
	var bubbleLook: V5ButtonLook
	var bubbleIconSize: Double
	/// nil: a circle
	var bubbleRadius: Double?
	var pulse: V5PulseSpec?
	/// The progress ring: `--ring` (the accent at 32 %) and the accent
	var ringTrack: V5RGBA
	var ringArc: V5RGBA
	/// nil: a circle; else the corner radius of the 84-wide square
	var ringRadius: Double?

	/// The card
	var cardSurface: V5Paint
	/// Glass shows its surface at 0.8 on a phone
	var cardSurfaceOpacity: Double
	var cardBorder: V5RGBA
	var cardBorderWidth: Double
	var cardRadius: Double
	/// The avatar's corners (`--ekoo-button-radius`, 10)
	var avatarRadius: Double
	/// The role under the name: 12 and 500 by default
	var role: V5TextStyle
	/// The play button of the card: always the flat button
	var playTokens: V5Tokens

	static let bubbleSize = 72.0
	/// `.ekoo-dock { margin: 14px }`
	static let dockMargin = 14.0

	init(config: EkooV5Config, tokens: V5Tokens) {
		func v(_ key: String) -> String? { config.variable(key) }
		position = config.position
		offsetX = V5CSS.length(v("stickyMobileOffsetX")) ?? 16
		offsetY = V5CSS.length(v("stickyMobileOffsetY")) ?? 16
		scale = tokens.scale

		let look = V5ButtonLook.bubble(design: tokens.design, config: config, accent: tokens.accent)
		bubbleLook = look
		bubbleIconSize = look.iconFraction * Self.bubbleSize
		bubbleRadius = tokens.buttonRadius
		pulse = tokens.pulse?.sticky()
		ringTrack = tokens.accent.opacity(0.32)
		ringArc = tokens.accent
		ringRadius = Self.ringRadius(buttonRadius: v("buttonBorderRadius"))

		cardSurface = V5CSS.paint(v("openSurface")) ?? V5CSS.paint(v("surface"))
			?? .radial(V5Radial(css: "50% 50% at 50% 50%"), stops: [
				V5GradientStop(color: V5RGBA(r: 250 / 255, g: 250 / 255, b: 250 / 255, a: 0.94), location: 0.668),
				V5GradientStop(color: V5RGBA(r: 1, g: 1, b: 1, a: 0.82), location: 1),
			])
		cardSurfaceOpacity = tokens.design == "glass" ? 0.8 : 1
		cardBorder = V5CSS.color(v("border")) ?? V5RGBA(r: 217 / 255, g: 217 / 255, b: 217 / 255, a: 0.9)
		cardBorderWidth = V5CSS.length(v("borderWidth")) ?? 1
		// Its surface's corners stop at 36: a pill-shaped config keeps a card
		cardRadius = min(V5CSS.length(v("borderRadius")) ?? 24, 36)
		avatarRadius = tokens.buttonRadius ?? 10
		role = V5TextStyle(
			color: tokens.openMuted,
			size: V5CSS.length(v("openSubSize")) ?? 12,
			weight: V5CSS.weight(v("openSubWeight")) ?? 500
		)

		var play = tokens
		let size = V5CSS.length(v("buttonSize")) ?? 48
		play.buttonSize = size
		play.look = V5ButtonLook.of(design: "flat", config: config, accent: tokens.accent, buttonSize: size)
		play.iconSize = V5CSS.length(v("buttonIconSize")) ?? (V5CSS.fraction(v("buttonIconSize")) ?? 0.5) * size
		play.openButton = nil
		play.openIcon = nil
		playTokens = play
	}

	/// `buildRingHTML(…, 88.6, 2.3, 84, 42, 36, 42 / 36, 10)`: a square ring for a button radius under 36
	static func ringRadius(buttonRadius: String?) -> Double? {
		guard let raw = buttonRadius?.trimmingCharacters(in: .whitespacesAndNewlines).lowercased(),
			raw.hasSuffix("px"), let value = Double(raw.dropLast(2)), value < 36
		else { return nil }
		return max(0, min(42, (value * 42 / 36 * 10).rounded() / 10))
	}
}

#if canImport(SwiftUI) && canImport(UIKit)
import SwiftUI
import UIKit

/// Widget 5.0.0's sticky bubble (`data-ekoo-type="sticky"`): a round button that floats in a corner of the
/// screen, over the app's content, and opens a card with the player. It takes no room where it is placed: put
/// it anywhere in the screen it belongs to (for example in a `.background` or an `.overlay`). It floats while
/// that screen is shown and leaves with it. Keep it out of a lazy container (`List`, `LazyVStack`): scrolled
/// away, it would leave with its row. Like the web's bubble it reads the `sticky` config, and its statistics are
/// sent as `sticky`.
public struct EkooStickyWidget: View {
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
			V5StickyHost(productId: productId, locale: locale, variant: variant, options: options, onEvent: onEvent)
				.id(Identity(productId: productId, locale: locale, variant: variant, options: options))
		}
	}

	private struct Identity: Hashable {
		let productId: String
		let locale: String
		let variant: String
		let options: EkooWidgetOptions
	}
}

/// Where the app placed the bubble: nothing is drawn here. It loads the widget, follows its screen, and puts
/// the floating layer in that screen's window.
private struct V5StickyHost: View {
	@StateObject private var viewModel: WidgetViewModel
	@StateObject private var overlay = V5StickyOverlay()
	private let onEvent: EkooEventHandler?

	/// Only made with a product id (`EkooStickyWidget`): the model cannot throw
	init(productId: String, locale: String, variant: String, options: EkooWidgetOptions, onEvent: EkooEventHandler?) {
		self.onEvent = onEvent
		_viewModel = StateObject(
			wrappedValue: try! WidgetViewModel(
				productId: productId,
				locale: locale,
				variant: variant,
				options: options,
				eventHandler: onEvent,
				isSticky: true
			)
		)
	}

	var body: some View {
		let _ = (viewModel.eventHandler = onEvent)
		Color.clear
			.frame(width: 0, height: 0)
			.background(PageFollower(viewModel: viewModel))
			.background(
				V5StickyAnchor { [weak overlay, weak viewModel] anchor, window in
					guard let overlay, let viewModel else { return }
					overlay.anchor = anchor
					if let window {
						overlay.attach(to: window, viewModel: viewModel)
					} else {
						overlay.detach()
						viewModel.updateVisibility(visibleFraction: 0)
					}
				}
			)
			.task {
				await viewModel.onAppear()
			}
			// Shown again without leaving its window (a page of a paged `TabView`): its layer comes back
			.onAppear {
				if let window = overlay.anchor?.window { overlay.attach(to: window, viewModel: viewModel) }
			}
			.onDisappear {
				overlay.detach()
				viewModel.onDisappear()
			}
			.accessibilityHidden(true)
	}
}

/// Reports the window of the place the app put the bubble in, and when it leaves it (its screen popped, another
/// tab shown).
private struct V5StickyAnchor: UIViewRepresentable {
	let onWindow: (UIView, UIWindow?) -> Void

	func makeUIView(context: Context) -> AnchorView {
		let view = AnchorView()
		view.onWindow = onWindow
		return view
	}

	func updateUIView(_ uiView: AnchorView, context: Context) {
		uiView.onWindow = onWindow
	}

	final class AnchorView: UIView {
		var onWindow: ((UIView, UIWindow?) -> Void)?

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
			onWindow?(self, window)
		}
	}
}

/// The floating layer: a view over the app's screen, in its window, just above the screen the bubble is in (the
/// root view, or a sheet presented over it). A sheet or an alert presented later comes above it. A touch outside
/// the bubble and the open card goes through to the app.
@MainActor
final class V5StickyOverlay: ObservableObject {
	private var container: V5StickyContainerView?
	private var host: UIHostingController<V5StickyRoot>?
	/// The layer in its window, for `deinit`, which cannot read the rest
	private nonisolated(unsafe) var attached: V5UnsafeView?
	/// Where the app placed the bubble
	weak var anchor: UIView?
	let hitAreas = V5StickyHitAreas()

	deinit {
		// Gone without `onDisappear`: its layer, holding the widget and its player, does not stay in the window
		guard let attached else { return }
		Task { @MainActor in attached.view.removeFromSuperview() }
	}

	func attach(to window: UIWindow, viewModel: WidgetViewModel) {
		if let container, container.window === window, container.superview != nil { return }
		detach()
		let host = UIHostingController(rootView: V5StickyRoot(viewModel: viewModel, hitAreas: hitAreas))
		host.view.backgroundColor = .clear
		let container = V5StickyContainerView(frame: window.bounds)
		container.hitAreas = hitAreas
		container.anchor = anchor
		viewModel.onPageInsetsChange = { [weak container] in container?.syncSafeArea() }
		container.autoresizingMask = [.flexibleWidth, .flexibleHeight]
		host.view.frame = container.bounds
		host.view.autoresizingMask = [.flexibleWidth, .flexibleHeight]
		container.addSubview(host.view)
		// Above the window's view that holds the bubble's screen: the root view, or a presented sheet's
		var screen: UIView? = anchor
		while let view = screen, view.superview !== window { screen = view.superview }
		if let screen = screen ?? window.rootViewController?.view, screen.superview === window {
			window.insertSubview(container, aboveSubview: screen)
		} else {
			window.addSubview(container)
		}
		self.container = container
		self.host = host
		attached = V5UnsafeView(view: container)
	}

	func detach() {
		container?.removeFromSuperview()
		container = nil
		host = nil
		attached = nil
		hitAreas.reset()
	}
}

/// A view handed to the main actor from `deinit`
private final class V5UnsafeView: @unchecked Sendable {
	let view: UIView
	init(view: UIView) { self.view = view }
}

/// Where the floating layer takes touches, in its window's coordinates.
@MainActor
final class V5StickyHitAreas: ObservableObject {
	/// The window's safe area, and the tab bar or toolbar of the bubble's screen: the layer, out of any view
	/// controller, does not get them from SwiftUI
	@Published var safeArea = EdgeInsets()
	var bubble: CGRect = .null
	/// The open card; `.null` once closed
	var card: CGRect = .null
	/// A touch outside the bubble and the card, while the card can close on it
	var onOutsideTouch: (() -> Void)?

	func contains(_ point: CGPoint) -> Bool {
		bubble.contains(point) || card.contains(point)
	}

	func reset() {
		bubble = .null
		card = .null
		onOutsideTouch = nil
	}
}

/// Takes only the touches on the bubble and the open card. Another touch closes the open card, like the web's
/// `pointerdown` outside it, and still reaches the app under it.
final class V5StickyContainerView: UIView {
	var hitAreas: V5StickyHitAreas?
	/// Where the app placed the bubble: its screen's bars are kept clear
	weak var anchor: UIView?

	override func layoutSubviews() {
		super.layoutSubviews()
		syncSafeArea()
	}

	override func safeAreaInsetsDidChange() {
		super.safeAreaInsetsDidChange()
		syncSafeArea()
	}

	func syncSafeArea() {
		let insets = window?.safeAreaInsets ?? safeAreaInsets
		let bottom = window.map { PageAppearanceProbe.bottomInset(of: anchor, in: $0) } ?? insets.bottom
		let edges = EdgeInsets(top: insets.top, leading: insets.left, bottom: bottom, trailing: insets.right)
		if hitAreas?.safeArea != edges { hitAreas?.safeArea = edges }
	}

	override func hitTest(_ point: CGPoint, with event: UIEvent?) -> UIView? {
		guard let hitAreas else { return nil }
		if hitAreas.contains(point) {
			return super.hitTest(point, with: event)
		}
		if event?.type == .touches, let close = hitAreas.onOutsideTouch {
			DispatchQueue.main.async { close() }
		}
		return nil
	}
}

/// The floating layer's content: the bubble in its corner once the widget resolved, hidden while another screen
/// covers the app's.
struct V5StickyRoot: View {
	@ObservedObject var viewModel: WidgetViewModel
	@ObservedObject var hitAreas: V5StickyHitAreas

	var body: some View {
		ZStack {
			if EkooWidgetView.rendersWidget(in: viewModel.state), !viewModel.isPageCovered, let resolved = viewModel.resolvedWidget {
				let config = resolved.v5Config
				V5StickyContent(
					viewModel: viewModel,
					resolved: resolved,
					config: config,
					tokens: V5Tokens(config: config),
					hitAreas: hitAreas
				)
				.environment(
					\.widgetLabels,
					WidgetLabels.of(
						locale: viewModel.locale,
						context: WidgetLabels.context(
							resolved: resolved,
							mainText: config.closedStateMainText,
							secondaryText: config.closedStateSecondaryText,
							productId: viewModel.productId
						)
					)
				)
			}
		}
		.padding(hitAreas.safeArea)
		.frame(maxWidth: .infinity, maxHeight: .infinity)
		.ignoresSafeArea()
	}
}

// MARK: - Bubble and card

private struct V5StickyContent: View {
	@Environment(\.widgetLabels) private var labels
	@Environment(\.accessibilityReduceMotion) private var reduceMotion
	@ObservedObject var viewModel: WidgetViewModel
	let resolved: ResolvedWidgetData
	let config: EkooV5Config
	let tokens: V5Tokens
	let hitAreas: V5StickyHitAreas

	@State private var cardOpen = false
	/// The first opening starts the audio; a later one resumes it (`cardOpenedOnce`)
	@State private var cardOpenedOnce = false
	@State private var cardSize: CGSize = .zero
	@State private var cardFrame: CGRect = .null
	@State private var bounce = 1.0
	/// The ring's progress, kept while it leaves: a listen that ends does not empty it
	@State private var ringRatio = 0.0
	/// `animationDuration: short`: the pulses stop after 5 seconds
	@State private var animationsStopped = false

	private var isPlaying: Bool { if case .playing = viewModel.state { return true } else { return false } }
	private var alwaysOpen: Bool { viewModel.styleContext.behavior.alwaysOpen }
	private var transcript: String? { resolved.review.transcript.flatMap { $0.isEmpty ? nil : $0 } }
	private var showsTranscript: Bool { transcript != nil && viewModel.styleContext.behavior.showTranscript }

	var body: some View {
		let sticky = V5StickyTokens(config: config, tokens: tokens)
		GeometryReader { proxy in
			let width = min(360, max(0, proxy.size.width - sticky.offsetX - 16))
			VStack(alignment: sticky.leading ? .leading : .trailing, spacing: 8) {
				if sticky.top { dock(sticky) }
				card(sticky, width: width)
				if !sticky.top { dock(sticky) }
			}
			.padding(sticky.top ? .top : .bottom, sticky.offsetY)
			.padding(sticky.leading ? .leading : .trailing, sticky.offsetX)
			.frame(
				width: proxy.size.width,
				height: proxy.size.height,
				alignment: Alignment(horizontal: sticky.leading ? .leading : .trailing, vertical: sticky.top ? .top : .bottom)
			)
		}
		.onAppear {
			hitAreas.onOutsideTouch = nil
			// `alwaysOpen`: the card starts open, the audio waiting for a tap
			if alwaysOpen, !cardOpen {
				cardOpen = true
				hitAreas.card = cardFrame
			}
		}
		.onDisappear {
			hitAreas.bubble = .null
			hitAreas.card = .null
			hitAreas.onOutsideTouch = nil
		}
		.onReceive(viewModel.progress.$progressRatio) { ratio in
			if isPlaying { ringRatio = ratio }
		}
		.onChange(of: isPlaying) { playing in
			// `is-pausing` / `is-ended`: the bubble bounces as the listen stops
			if !playing { bounceBubble() }
		}
		.task(id: config.shortAnimation) {
			guard config.shortAnimation else { return }
			try? await Task.sleep(nanoseconds: 5_000_000_000)
			animationsStopped = true
		}
	}

	// MARK: Bubble

	private func dock(_ sticky: V5StickyTokens) -> some View {
		let size = V5StickyTokens.bubbleSize
		let room = size + V5StickyTokens.dockMargin * 2
		let showsPulse = !cardOpen && !isPlaying && !animationsStopped
		return ZStack {
			if let pulse = sticky.pulse, pulse.position != "inside", showsPulse {
				V5PulseView(spec: pulse, size: size, radius: sticky.bubbleRadius)
					.transition(.opacity)
			}
			Button(action: bubbleTapped) {
				ZStack {
					V5ButtonFace(look: sticky.bubbleLook, radius: sticky.bubbleRadius, openButton: nil, idle: false)
						.frame(width: size, height: size)
					if let pulse = sticky.pulse, pulse.position == "inside", showsPulse {
						V5PulseInView(spec: pulse, size: size, radius: sticky.bubbleRadius)
							.transition(.opacity)
					}
					if isPlaying {
						V5HookBars(color: sticky.bubbleLook.icon)
							.transition(.opacity)
					} else {
						bubbleIcon(sticky)
							.transition(.opacity)
					}
				}
				.frame(width: size, height: size)
				.contentShape(V5PillShape(radius: sticky.bubbleRadius))
			}
			.buttonStyle(V5PressStyle())
			.scaleEffect(bounce)
			.background(
				WidgetVisibilityReader { frame in
					hitAreas.bubble = frame
					viewModel.updateFrame(frame)
				}
			)
			.accessibilityLabel(labels.openPlayer)
			.accessibilityValue(cardOpen ? labels.expanded : labels.collapsed)

			if isPlaying, !cardOpen {
				V5BubbleRing(
					ratio: ringRatio,
					track: sticky.ringTrack,
					arc: sticky.ringArc,
					cornerRadius: sticky.ringRadius
				)
				.frame(width: size + 16.6, height: size + 16.6)
				.transition(.asymmetric(
					insertion: .opacity.combined(with: .scale(scale: 0.82))
						.animation(.timingCurve(0.22, 1, 0.36, 1, duration: 0.34)),
					removal: .opacity.combined(with: .scale(scale: 0.82))
						.animation(.timingCurve(0.4, 0, 0.2, 1, duration: 0.38))
				))
			}
		}
		.animation(.easeOut(duration: 0.2), value: showsPulse)
		.animation(.easeOut(duration: 0.2), value: isPlaying)
		.frame(width: room, height: room)
		.scaleEffect(sticky.scale)
		.frame(width: room * sticky.scale, height: room * sticky.scale)
	}

	private func bubbleIcon(_ sticky: V5StickyTokens) -> some View {
		let definition: WidgetIcon.Definition = {
			switch config.buttonIcon {
			case "play": return V5Icon.play
			case "waves": return V5Icon.waves
			default: return V5Icon.headset
			}
		}()
		let color = Color(sticky.bubbleLook.icon)
		let glowing = config.buttonIcon != "play" && sticky.bubbleLook.glassIcon
		return WidgetIconShape(definition: definition)
			.fill(color)
			.frame(width: sticky.bubbleIconSize, height: sticky.bubbleIconSize)
			.shadow(color: glowing ? color.opacity(0.4) : .clear, radius: 4)
	}

	private func bounceBubble() {
		guard !reduceMotion else { return }
		// `ekoo-end-bounce`: 1.045 at 40 %, 0.99 at 75 %, over 0.38 s
		withAnimation(.timingCurve(0.22, 1, 0.36, 1, duration: 0.152)) { bounce = 1.045 }
		DispatchQueue.main.asyncAfter(deadline: .now() + 0.152) {
			withAnimation(.easeInOut(duration: 0.133)) { bounce = 0.99 }
		}
		DispatchQueue.main.asyncAfter(deadline: .now() + 0.285) {
			withAnimation(.easeOut(duration: 0.095)) { bounce = 1 }
		}
	}

	/// The web's bubble `onClick`: an open card, a listen or a start under way toggles the audio; else the
	/// card opens, and the audio starts the first time, resumes the next times
	private func bubbleTapped() {
		if cardOpen || isPlaying || viewModel.isStartPending {
			togglePlayback()
			return
		}
		let resumes = cardOpenedOnce
		setCardOpen(true)
		if resumes { viewModel.play() }
	}

	private func togglePlayback() {
		if isPlaying || viewModel.isStartPending {
			viewModel.pause()
		} else {
			viewModel.play()
		}
	}

	private func setCardOpen(_ open: Bool) {
		cardOpen = open
		if open, !cardOpenedOnce {
			cardOpenedOnce = true
			if !isPlaying { viewModel.play() }
		}
		hitAreas.card = open ? cardFrame : .null
		// A touch outside closes it, unless it stays open (`alwaysOpen`)
		hitAreas.onOutsideTouch = open && !alwaysOpen ? { closeCard() } : nil
	}

	private func closeCard() {
		guard cardOpen else { return }
		setCardOpen(false)
	}

	// MARK: Card

	private func card(_ sticky: V5StickyTokens, width: Double) -> some View {
		let open = cardOpen
		let top = sticky.top
		let shape = RoundedRectangle(cornerRadius: sticky.cardRadius, style: .continuous)
		let inner = RoundedRectangle(cornerRadius: max(0, sticky.cardRadius - sticky.cardBorderWidth), style: .continuous)
		// `transform-origin`: 50 from the bubble's side, 26 past the card's edge on the bubble's side
		let anchor: UnitPoint = {
			guard cardSize.width > 0, cardSize.height > 0 else { return top ? .top : .bottom }
			let x = sticky.leading ? 50 / cardSize.width : (cardSize.width - 50) / cardSize.width
			let y = top ? -26 / cardSize.height : (cardSize.height + 26) / cardSize.height
			return UnitPoint(x: x, y: y)
		}()
		return VStack(alignment: .leading, spacing: 8) {
			cardRow(delay: top ? 0.05 : 0.13, top: top) { subject(sticky) }
			cardRow(delay: 0.09, top: top) { timeRow }
			cardRow(delay: top ? 0.13 : 0.05, top: top) { optionsRow(sticky) }
			if showsTranscript, viewModel.isTranscriptPresented, let transcript {
				panel(transcript)
			}
		}
		.padding(20)
		.frame(width: width, alignment: .leading)
		.background(
			V5PaintFill(paint: sticky.cardSurface, shape: inner)
				.opacity(sticky.cardSurfaceOpacity)
				.padding(sticky.cardBorderWidth)
		)
		.background(.ultraThinMaterial, in: shape)
		.overlay(shape.strokeBorder(Color(sticky.cardBorder), lineWidth: sticky.cardBorderWidth))
		.compositingGroup()
		.shadow(color: .black.opacity(0.16), radius: 20, x: -4, y: 6)
		.background(
			GeometryReader { proxy in
				let frame = proxy.frame(in: .global)
				Color.clear
					.onAppear { cardMoved(frame, size: proxy.size) }
					.onChange(of: frame) { frame in cardMoved(frame, size: proxy.size) }
			}
		)
		.opacity(open ? 1 : 0)
		.animation(
			open ? .timingCurve(0.2, 0, 0.2, 1, duration: 0.2) : .timingCurve(0.4, 0, 0.9, 0.5, duration: 0.22).delay(0.03),
			value: open
		)
		.scaleEffect(x: open ? 1 : 0.32, y: open ? 1 : 0.2, anchor: anchor)
		.offset(y: open ? 0 : (top ? -20 : 20))
		.animation(
			reduceMotion ? nil : open ? .timingCurve(0.22, 1.12, 0.36, 1, duration: 0.46) : .timingCurve(0.45, 0, 0.78, 0.25, duration: 0.28),
			value: open
		)
		.allowsHitTesting(open)
		.accessibilityHidden(!open)
		.accessibilityElement(children: .contain)
		.environment(\.colorScheme, .light)
	}

	private func cardMoved(_ frame: CGRect, size: CGSize) {
		cardFrame = frame
		if cardSize != size { cardSize = size }
		hitAreas.card = cardOpen ? frame : .null
	}

	/// Its parts come in one after the other as it opens, and leave together
	private func cardRow<Content: View>(delay: Double, top: Bool, @ViewBuilder content: () -> Content) -> some View {
		let open = cardOpen
		return content()
			.opacity(open ? 1 : 0)
			.animation(open ? .timingCurve(0.2, 0, 0.2, 1, duration: 0.28).delay(delay) : .easeOut(duration: 0.14), value: open)
			.scaleEffect(open ? 1 : 0.96)
			.offset(y: open ? 0 : (top ? -12 : 12))
			.animation(
				reduceMotion ? nil : open ? .timingCurve(0.22, 1.08, 0.36, 1, duration: 0.42).delay(delay) : .easeOut(duration: 0.2),
				value: open
			)
	}

	@ViewBuilder
	private func subject(_ sticky: V5StickyTokens) -> some View {
		let user = resolved.review.user
		let name = [user?.firstname, user?.lastname].compactMap { $0 }.joined(separator: " ")
			.trimmingCharacters(in: .whitespaces)
		HStack(spacing: 16) {
			if let url = V5InPageViewSupport.avatarURL(config: config, resolved: resolved) {
				V5Avatar(url: url, radius: sticky.avatarRadius)
					.frame(width: 56, height: 56)
			}
			VStack(alignment: .leading, spacing: 0) {
				if user?.firstname?.isEmpty == false {
					Text(name)
						.font(font(tokens.name.size, tokens.name.weight))
						.foregroundColor(Color(tokens.name.color))
				}
				if let role = user?.description, !role.isEmpty {
					Text(role)
						.font(font(sticky.role.size, sticky.role.weight))
						.foregroundColor(Color(sticky.role.color))
						.padding(.top, 2)
				}
				if let rating = resolved.review.rating, rating > 0 {
					V5Stars(rating: rating, color: V5CSS.color(config.starsColor) ?? .hex(0xFFCD4D))
						.padding(.top, 4)
				}
			}
			.lineLimit(2)
		}
	}

	private var timeRow: some View {
		HStack(spacing: 8) {
			V5Track(viewModel: viewModel, config: config, tokens: tokens)
				.frame(height: 16)
				.frame(maxWidth: .infinity)
			PlaybackProgressReader(progress: viewModel.progress) { progress in
				let started = progress.positionMs > 0 || isPlaying
				Text(V5InPageViewSupport.clock(started ? progress.positionMs : viewModel.totalDurationMs))
			}
				.font(font(12, 600).monospacedDigit())
				.foregroundColor(Color(tokens.openInk.opacity(0.78)))
		}
		.padding(.vertical, 8)
	}

	private func optionsRow(_ sticky: V5StickyTokens) -> some View {
		HStack(spacing: 8) {
			V5PlayButton(tokens: sticky.playTokens, icon: isPlaying ? "pause" : "play", open: false, pulse: nil, action: togglePlayback)
				.accessibilityLabel(isPlaying ? labels.pause : labels.play)
			Spacer(minLength: 0)
			HStack(spacing: 2) {
				if config.showSpeed {
					let label = V5InPageViewSupport.speedLabel(EkooV5Config.speeds[viewModel.speedIndex], locale: viewModel.locale)
					Button {
						viewModel.cycleSpeed()
					} label: {
						Text(label)
							.font(font(14, 600))
							.foregroundColor(Color(.hex(0x1A1A1A)))
							.padding(.horizontal, 12)
							.frame(minWidth: 72, minHeight: 48)
							.background(Capsule().fill(Color(.hex(0xF5F5F5))))
							.overlay(Capsule().strokeBorder(Color(.hex(0xE6E6E6)), lineWidth: 1))
					}
					.buttonStyle(.plain)
					.padding(.trailing, 6)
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
							.foregroundColor(Color(tokens.openMuted))
							.frame(width: 16, height: 16)
							.frame(width: 48, height: 48)
							.contentShape(Circle())
					}
					.buttonStyle(.plain)
					.accessibilityLabel(viewModel.isTranscriptPresented ? labels.closeTranscript : labels.showTranscript)
				}
			}
		}
	}

	/// `.ekoo-panel`: the transcript under the options, as written (no read-along: the audio's words have no times)
	private func panel(_ transcript: String) -> some View {
		VStack(alignment: .leading, spacing: 4) {
			Text(labels.transcriptTitle.uppercased())
				.font(self.font(11, 600))
				.tracking(11 * 0.04)
				.foregroundColor(Color(tokens.openMuted))
			V5CappedScroll(limit: 160) {
				Text(transcript).font(font(13, 400))
					.lineSpacing(13 * 0.55 - 3)
					.foregroundColor(Color(tokens.openInk))
					.frame(maxWidth: .infinity, alignment: .leading)
			}
		}
		.padding(.vertical, 8)
		.transition(.opacity)
	}

	private func font(_ size: Double, _ weight: Int) -> Font {
		widgetFont(name: tokens.fontFamily, size: size, weight: weight)
	}
}

/// The progress around the bubble while it plays, its card closed: a ring 4.6 wide, 8.3 out of the bubble,
/// from the top clockwise; a square ring for a square bubble.
private struct V5BubbleRing: View {
	let ratio: Double
	let track: V5RGBA
	let arc: V5RGBA
	/// nil: a circle
	let cornerRadius: Double?

	var body: some View {
		GeometryReader { proxy in
			// The 88.6 box drawn at its size: the ring's middle at 42 from its center
			let unit = proxy.size.width / 88.6
			let path = Self.path(in: CGRect(x: 2.3 * unit, y: 2.3 * unit, width: 84 * unit, height: 84 * unit), radius: cornerRadius.map { $0 * unit })
			ZStack {
				path.stroke(Color(track), lineWidth: 4.6 * unit)
				path.trim(from: 0, to: min(max(ratio, 0), 1))
					.stroke(Color(arc), style: StrokeStyle(lineWidth: 4.6 * unit, lineCap: .round))
					.opacity(min(max(ratio * 100, 0), 1))
					.animation(.linear(duration: 0.1), value: ratio)
			}
		}
		.allowsHitTesting(false)
		.accessibilityHidden(true)
	}

	/// From the top's middle for a circle, from the top-left corner's end for a square, clockwise
	static func path(in rect: CGRect, radius: Double?) -> Path {
		var path = Path()
		guard let radius else {
			let center = CGPoint(x: rect.midX, y: rect.midY)
			path.addArc(center: center, radius: rect.width / 2 - 0.0, startAngle: .degrees(-90), endAngle: .degrees(270), clockwise: false)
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
