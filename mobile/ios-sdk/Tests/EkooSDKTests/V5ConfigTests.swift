import Foundation
import Testing
@testable import EkooSDK

@MainActor
@Suite("Widget 5.0.0 config")
struct V5ConfigTests {
	@Test("the playing wave swells gently near the playhead only, never below 80 %, without a jump")
	func waveSwell() {
		// Away from the playhead the bars stay still
		#expect(V5Track.swell(index: 10, position: 30, phase: 0.3) == 1)
		var last: Double?
		for step in 0...140 {
			let phase = Double(step) / 140
			let factor = V5Track.swell(index: 30, position: 30.2, phase: phase)
			#expect(factor >= 0.8 && factor <= 1)
			// From one frame to the next (1/100 of a period) a bar barely moves
			if let last { #expect(abs(factor - last) < 0.01) }
			last = factor
		}
	}

	private func decode(_ json: String) throws -> ProductResponseDTO {
		try JSONDecoder().decode(ProductResponseDTO.self, from: Data(json.utf8))
	}

	private let review = """
	{ "id": "r1", "audio_url": "https://cdn/a.mp3", "type": "testimony", "is_active": true }
	"""

	@Test("each version reads its own route, v5 without the type")
	func routes() throws {
		let base = URL(string: "https://app.ekoo.co")!
		let v4 = URLSessionProductService.productURL(
			baseUrl: base, websiteId: "w 1", productId: "p/1", locale: "fr", variant: "", version: .v4
		)
		let v5 = URLSessionProductService.productURL(
			baseUrl: base, websiteId: "w 1", productId: "p/1", locale: "fr", variant: "", version: .v5
		)
		#expect(v4?.absoluteString == "https://app.ekoo.co/ws/websites/w%201/products/p%2F1?locale=fr&type=standalone&variant=")
		#expect(v5?.absoluteString == "https://app.ekoo.co/ws/v5/websites/w%201/products/p%2F1?locale=fr&variant=")
	}

	@Test("an empty config draws every default of the engine")
	func defaults() {
		let config = EkooV5Config.resolve(configs: nil, variation: nil)
		#expect(!config.alwaysOpen && config.showTranscript && config.showImage && config.preloadAudio && !config.autoplay)
		#expect(config.showBars && !config.showDuration && config.showSpeed && config.toolbarShadow && config.playerShadow)
		#expect(!config.isReverse && !config.shortAnimation)
		#expect(config.closedStateMainText.isEmpty && config.closedStateSecondaryText.isEmpty && config.backgroundImage.isEmpty)
		#expect(config.design == "glass" && config.track == "wave" && config.buttonIcon == "headset")
		#expect(config.pulsePosition == "none" && config.pulseDensity == "normal" && config.surfaceTransition == "fade")
		#expect(config.avatarLayout == "overlap" && config.avatarVisibility == "open" && config.playerLayout == "stacked")
		// The speed and the transcript in the pill, not behind the web's chevron
		#expect(config.actionsLayout == "stacked")
		#expect(config.fontFamily.isEmpty && config.starsColor == "#FFCD4D")
		#expect(config.vars.isEmpty && config.css == nil)
		#expect(EkooV5Config.configType(in: nil) == "standalone")
	}

	@Test("a v5 answer is read whole, its values leniently, with the engine's defaults")
	func lenientValues() throws {
		let product = try decode("""
		{ "id": "p", "reviews": [\(review)], "config": { "standalone": {
			"behavior": { "alwaysOpen": true },
			"theme": { "playerShadow": false, "zIndex": "high" },
			"appearances": { "design": "holographic", "track": "", "pulsePosition": "inside", "playerLayout": "carousel" },
			"vars": { "accent": "#e11d48", "hookWeight": 700, "scale": 1, "width": "" }
		} } }
		""")
		let config = EkooV5Config.resolve(configs: product.rawConfig, variation: nil)
		#expect(config.alwaysOpen)
		#expect(!config.playerShadow)
		#expect(config.design == "glass")  // a design this SDK does not know yet
		#expect(config.track == "wave")
		#expect(config.pulsePosition == "inside")
		#expect(config.playerLayout == "stacked")
		#expect(config.variable("accent") == "#e11d48")
		#expect(config.variable("hookWeight") == "700")
		#expect(config.variable("width") == nil)
		#expect(config.showTranscript)  // the engine's default
	}

	@Test("an island config is drawn compact: its accent, its width and its button as the engine sets them")
	func islandIsCompact() throws {
		let product = try decode("""
		{ "id": "p", "reviews": [\(review)], "config": { "standalone": {
			"appearances": { "playerLayout": "island", "direction": "reverse", "avatarLayout": "end" },
			"vars": { "openAccent": "#ffffff", "hookColor": "#111111", "width": "100%", "mobileWidth": "100%", "buttonSize": "" }
		} } }
		""")
		let config = EkooV5Config.resolve(configs: product.rawConfig, variation: nil)
		#expect(config.playerLayout == "compact" && config.isCompact)
		#expect(config.variable("accent") == "#ffffff" && config.variable("openAccent") == nil)
		#expect(config.variable("width") == nil && config.variable("mobileWidth") == nil)
		#expect(config.variable("buttonSize") == "26px")
		// Never reversed, and no end photo, in a compact widget
		#expect(!config.isReverse)
		#expect(config.avatarLayout == "overlap")

		let hookOnly = try decode("""
		{ "id": "p", "reviews": [\(review)], "config": { "standalone": {
			"appearances": { "playerLayout": "island" }, "vars": { "hookColor": "#111111", "buttonSize": "40px" }
		} } }
		""")
		let second = EkooV5Config.resolve(configs: hookOnly.rawConfig, variation: nil)
		#expect(second.variable("accent") == "#111111" && second.variable("buttonSize") == "40px")
	}

	@Test("compact and the end photo are read; the bubble is never compact")
	func compactAndEnd() throws {
		var config = EkooV5Config()
		config.values = ["playerLayout": .string("compact"), "avatarLayout": .string("end"), "direction": .string("reverse")]
		#expect(config.isCompact && !config.isReverse && config.avatarLayout == "overlap")
		config.values["playerLayout"] = .string("stacked")
		#expect(!config.isCompact && config.isReverse && config.avatarLayout == "end")
		#expect(V5Tokens(config: config).avatarSize == V5Tokens(config: config).buttonSize)
		config.values["playerLayout"] = .string("compact")
		config.isSticky = true
		#expect(!config.isCompact)
	}

	@Test("the compact button's ring: a square under a 24 radius, its corner scaled to the 56 box")
	func compactRing() {
		#expect(V5ButtonRing.cornerRadius(nil) == nil)
		#expect(V5ButtonRing.cornerRadius("50%") == nil)
		#expect(V5ButtonRing.cornerRadius("24px") == nil)
		#expect(V5ButtonRing.cornerRadius("12px") == 13)
		#expect(V5ButtonRing.cornerRadius("0px") == 0)
	}

	@Test("the free CSS: what a phone draws of it, hover and press left out, vars and :is() read")
	func cssEffects() {
		var config = EkooV5Config()
		config.vars = ["accent": .string("#ff0000")]
		let css = """
		.ekoo-inpage .ekoo-hook-main { text-transform: uppercase; letter-spacing: 0.04em; }
		.ekoo-inpage .ekoo-pill { background-size: 135% 100%; background-position: 0% 50%; box-shadow: 0 10px 28px -8px rgba(0, 0, 0, 0.35); }
		.ekoo-inpage .ekoo-widget-container-picture-button { border-width: 0; box-shadow: 0 4px 12px rgba(0, 0, 0, 0.35); }
		:is(.ekoo-inpage.is-open .ekoo-pill, .ekoo-inpage[data-ekoo-hovered='true'] .ekoo-pill, .ekoo-inpage .ekoo-pill:hover) { background-position: 100% 50%; border-color: color-mix(in srgb, var(--ekoo-accent-color, #e11d48) 55%, transparent); transform: translateY(-1px); }
		:is(.ekoo-inpage.is-open .ekoo-pill, .ekoo-inpage .ekoo-pill:hover) .ekoo-widget-container-picture-button { color: var(--ekoo-accent-color, #e11d48); transform: scale(1.06); }
		/* studio */ .ekoo-inpage .ekoo-hook-time, .ekoo-inpage .ekoo-time { font-family: ui-monospace, Menlo, monospace; font-size: 11px; }
		.ekoo-inpage.is-open .ekoo-pill::before { background: #fff7ed; }
		.ekoo-inpage:not(.is-open) .ekoo-pill:active { transform: translateY(2px); box-shadow: 0 1px 0 #09090b; }
		.ekoo-inpage .ekoo-hook-sub { text-transform: uppercase; letter-spacing: 0.08em; font-weight: 500 !important; }
		"""
		let effects = V5CSSEffects.parse(css, config: config)
		#expect(effects.hookMain.uppercase == true && effects.hookMain.letterSpacing == 0.04)
		#expect(effects.hookMain.tracking(size: 14) == 0.56)
		#expect(effects.hookSub.weight == 500 && effects.hookSub.text("abc") == "ABC")
		#expect(effects.time.fontFamily == "ui-monospace, Menlo, monospace" && effects.time.size == 11)
		#expect(effects.pill.backgroundSize == 1.35 && effects.pill.backgroundPosition == 0)
		#expect(effects.pill.shadows == [V5Shadow(color: V5RGBA(r: 0, g: 0, b: 0, a: 0.35), blur: 28, y: 10, spread: -8)])
		// The open rule, its hover twins left out; the press rule never drawn
		#expect(effects.pillOpen.backgroundPosition == 1 && effects.pillOpen.translateY == -1)
		#expect(effects.pillOpen.border == V5RGBA(r: 1, g: 0, b: 0, a: 0.55))
		#expect(effects.pillOpen.shadows == nil)
		#expect(effects.pill(open: true).backgroundSize == 1.35)
		#expect(effects.button.borderWidth == 0 && effects.button.shadows?.first?.blur == 12)
		#expect(effects.buttonOpen.color == V5RGBA(r: 1, g: 0, b: 0) && effects.buttonOpen.scale == 1.06)
		#expect(effects.surfaceOpen.background == .solid(.hex(0xFFF7ED)))
		#expect(V5CSSEffects.parse(nil, config: config) == .none)
		#expect(V5CSSEffects.shadows("none") == [])
		#expect(V5CSSEffects.shadows("0 3px 0 #09090b")?.first?.blur == 0)
		#expect(V5CSSEffects.color("color-mix(in srgb, #000000 10%, transparent)") == V5RGBA(r: 0, g: 0, b: 0, a: 0.1))

		// In the tokens: the button's shadows and border, its open icon, the open surface
		config.css = css
		let tokens = V5Tokens(config: config)
		#expect(tokens.look.border == nil && tokens.look.shadows.first?.blur == 12)
		#expect(tokens.openIcon == V5RGBA(r: 1, g: 0, b: 0))
		#expect(tokens.openSurface == .solid(.hex(0xFFF7ED)))
	}

	@Test("the in-page widget reads the pair's config first, and a variation of its type only")
	func configTypeAndVariation() throws {
		let product = try decode("""
		{ "id": "p", "reviews": [\(review)], "config": {
			"standalone": { "appearances": { "design": "flat" } },
			"standalone-sticky": { "appearances": { "design": "reflet" }, "vars": { "accent": "#111111", "surface": "#fff" } },
			"sticky": {}
		}, "experiment": { "id": "e", "variations": [
			{ "id": "a", "position": 1, "allocation": 50, "widgetEnabled": true, "widgetConfigId": "c1",
			  "configType": "sticky", "config": { "appearances": { "design": "matte" } } },
			{ "id": "b", "position": 2, "allocation": 50, "widgetEnabled": true, "widgetConfigId": "c2",
			  "configType": "standalone-sticky", "config": { "appearances": { "design": "satin" }, "vars": { "accent": "#222222" } } }
		] } }
		""")
		let variations = try #require(product.experiment?.variations)
		#expect(EkooV5Config.resolve(configs: product.rawConfig, variation: nil).design == "reflet")
		#expect(EkooV5Config.resolve(configs: product.rawConfig, variation: variations[0]).design == "reflet")
		let b = EkooV5Config.resolve(configs: product.rawConfig, variation: variations[1])
		#expect(b.design == "satin")
		// vars are replaced whole, like the engine's
		#expect(b.variable("accent") == "#222222")
		#expect(b.variable("surface") == nil)
	}

	@Test("a v4 config the SDK cannot read draws the defaults instead of losing the product")
	func unreadableV4Config() throws {
		let product = try decode("""
		{ "id": "p", "reviews": [\(review)], "config": { "standalone": { "theme": { "closedStateMainTextWeight": "bold" } } } }
		""")
		#expect(product.reviews.count == 1)
		#expect(product.config == nil)
	}

	@Test("the v4 and v5 reads of a product are cached apart, the v5 one 60 seconds")
	func cacheByVersion() async throws {
		final class Counter: @unchecked Sendable { var reads: [EkooWidgetVersion] = [] }
		struct Service: EkooProductServing {
			let counter: Counter
			func fetchProduct(
				baseUrl: URL, websiteId: String, productId: String, locale: String, variant: String, apiKey: String?
			) async throws -> ProductResponseDTO? { nil }
			func fetchProduct(
				baseUrl: URL, websiteId: String, productId: String, locale: String, variant: String, apiKey: String?,
				version: EkooWidgetVersion
			) async throws -> ProductResponseDTO? {
				counter.reads.append(version)
				return ProductResponseDTO(id: version.rawValue, reviews: [])
			}
		}
		var date = Date(timeIntervalSince1970: 0)
		let counter = Counter()
		let service = CachingProductService(inner: Service(counter: counter), cache: ProductCache(now: { date }))
		func read(_ version: EkooWidgetVersion) async throws -> String? {
			try await service.fetchProduct(
				baseUrl: URL(string: "https://a")!, websiteId: "w", productId: "p", locale: "fr", variant: "", apiKey: nil,
				version: version
			)?.id
		}
		#expect(try await read(.v4) == "v4")
		#expect(try await read(.v5) == "v5")
		#expect(try await read(.v5) == "v5")
		#expect(counter.reads == [.v4, .v5])

		date = date.addingTimeInterval(ProductCache.v5Lifetime)
		_ = try await read(.v5)
		_ = try await read(.v4)
		#expect(counter.reads == [.v4, .v5, .v5])
	}
}

@Suite("Widget 5.0.0 CSS values")
struct V5CSSTests {
	@Test("colors: hex, rgb(a), hsl, names")
	func colors() {
		#expect(V5CSS.color("#fcc32b") == .hex(0xFCC32B))
		#expect(V5CSS.color("#FFF") == .white)
		#expect(V5CSS.color("#00000080")?.a == 128.0 / 255)
		#expect(V5CSS.color("rgba(220, 220, 220, 0.85)") == V5RGBA(r: 220 / 255, g: 220 / 255, b: 220 / 255, a: 0.85))
		#expect(V5CSS.color("rgb(0 0 0 / 50%)")?.a == 0.5)
		#expect(V5CSS.color("hsl(0, 100%, 50%)") == V5RGBA(r: 1, g: 0, b: 0))
		#expect(V5CSS.color("transparent") == .clear)
		#expect(V5CSS.color("var(--x)") == nil)
	}

	@Test("gradients: angle, directions, stop positions spread like CSS")
	func gradients() {
		guard case .linear(let angle, let stops)? = V5CSS.paint("linear-gradient(95deg, #000 0%, rgba(120, 0, 30, 0.9), #fff)") else {
			Issue.record("not a linear gradient")
			return
		}
		#expect(angle == 95)
		#expect(stops.map(\.location) == [0, 0.5, 1])
		#expect(stops[1].color.a == 0.9)
		if case .linear(let angle, _)? = V5CSS.paint("linear-gradient(to right, red, blue)") {
			#expect(angle == 90)
		} else {
			Issue.record("not a linear gradient")
		}
		if case .radial(let shape, let stops)? = V5CSS.paint("radial-gradient(50% 50% at 50% 50%, rgba(245,245,245,.8) 66.83%, rgba(245,245,245,.68) 100%)") {
			#expect(stops.count == 2)
			#expect(abs(stops[0].location - 0.6683) < 1e-9)
			#expect(shape.radii(width: 100, height: 40) == (50, 20))
		} else {
			Issue.record("not a radial gradient")
		}
		#expect(V5CSS.paint("#fafafa") == .solid(.hex(0xFAFAFA)))
		let liquid = V5Radial(css: "ellipse 75% 30% at 50% 101%")
		#expect(liquid.centerY == 1.01 && liquid.radii(width: 56, height: 56) == (42, 16.8))
		let corner = V5Radial(css: "circle at top")
		#expect(corner.centerY == 0 && abs(corner.radii(width: 30, height: 40).0 - hypot(15, 40)) < 1e-9)
	}

	@Test("lengths, fractions, weights")
	func lengths() {
		#expect(V5CSS.length("12px") == 12)
		#expect(V5CSS.length("1.5rem") == 24)
		#expect(V5CSS.length("") == nil)
		#expect(V5CSS.fraction("50%") == 0.5)
		#expect(V5CSS.weight("bold") == 700)
		#expect(V5CSS.weight("600") == 600)
		// A remote value that cannot be drawn falls back to the design's, rather than trap
		#expect(V5CSS.weight("NaN") == nil)
		#expect(V5CSS.weight("1e300") == nil)
		#expect(V5CSS.length("NaN") == nil)
		#expect(V5CSS.length("infpx") == nil)
	}

	@Test("the default tokens are the phone's: 72 high, a 56 button, the whole width; a mobile width is kept")
	func tokens() {
		let tokens = V5Tokens(config: .default)
		#expect(tokens.height == 72)
		#expect(tokens.buttonSize == 56)
		#expect(tokens.pillPadding == 7)
		#expect(tokens.width == nil)
		#expect(V5InPageViewSupport.speedChip(under: .white) != .white)
		#expect(V5InPageViewSupport.speedChip(under: .hex(0x0F172A)) == .white)
		#expect(tokens.accent == .hex(0xFCC32B))
		#expect(tokens.iconSize == 28)
		#expect(V5InPageViewSupport.speedLabel(1.25, locale: "fr") == "1,25x")
		#expect(V5InPageViewSupport.speedLabel(2, locale: "en") == "2x")
		#expect(V5InPageViewSupport.clock(83_400) == "01:23")
	}
}

@Suite("Widget 5.0.0 designs and pulses")
struct V5DesignTests {
	private func config(_ appearances: [String: String], vars: [String: String] = [:]) -> EkooV5Config {
		EkooV5Config.resolve(
			configs: ["standalone": .object([
				"appearances": .object(appearances.mapValues { .string($0) }),
				"vars": .object(vars.mapValues { .string($0) }),
			])],
			variation: nil
		)
	}

	@Test("each design draws its own button")
	func designs() {
		let accent = V5RGBA.hex(0xBE123C)
		let satin = V5ButtonLook.of(design: "satin", config: .default, accent: accent, buttonSize: 56)
		#expect(satin.icon == accent && satin.iconFraction == 0.42 && satin.playPauseFactor == 34.0 / 42)
		let flat = V5ButtonLook.of(design: "flat", config: .default, accent: accent, buttonSize: 56)
		#expect(flat.border?.width == 1 && flat.border?.color == .hex(0xF5F5F5) && flat.shadows.isEmpty)
		let glass = V5ButtonLook.of(design: "glass", config: .default, accent: accent, buttonSize: 56)
		#expect(glass.ring != nil && glass.idleShadows?.count == 1 && glass.glassIcon)
		let glossy = V5ButtonLook.of(design: "glossy", config: .default, accent: accent, buttonSize: 56)
		if case .radial(let shape, let stops) = glossy.layers[0].paint {
			#expect(shape.centerY == 1.05 && stops[1].color == accent)
		} else {
			Issue.record("glossy is a radial dome")
		}
		// The vars win: a button color, an icon size
		let custom = config(["design": "matte"], vars: ["button": "#ff0000", "buttonIconSize": "60%"])
		let matte = V5Tokens(config: custom)
		#expect(matte.look.layers[0].paint == V5Paint.solid(.hex(0xFF0000)))
		#expect(abs(matte.iconSize - 33.6) < 1e-9)
	}

	@Test("pulses: none by default, their colors and densities")
	func pulses() throws {
		#expect(V5Tokens(config: .default).pulse == nil)
		let pulse = try #require(V5Tokens(config: config(["design": "flat", "pulsePosition": "outside", "pulseDensity": "strong"])).pulse)
		#expect(pulse.inColor == .white && pulse.duration == 1.6 && pulse.opacity == 0.9)
		#expect(pulse.rings(at: 0.3).count == 3)
		let ring = pulse.rings(at: 0)[0]
		#expect(ring.scale == 0.98 && ring.opacity == 0)
		// A light outside pulse: one ring, at its peak opacity at 18 %
		let light = V5PulseSpec(position: "outside", density: "light", color: .white, inColor: .white)
		#expect(light.rings(at: 0).count == 1)
		#expect(abs(light.rings(at: 2.8 * 0.18)[0].opacity - 0.45) < 1e-6)
		// The halo breathes from 1.02 to 1.22; the heartbeat ring grows to 8
		let halo = V5PulseSpec(position: "halo", density: "normal", color: .white, inColor: .white)
		#expect(abs(halo.rings(at: 2.2 * 1.2 / 2)[0].scale - 1.22) < 1e-6)
		let heart = V5PulseSpec(position: "heartbeat", density: "normal", color: .white, inColor: .white)
		#expect(heart.rings(at: 2.2 * 0.69)[0].width > 7.9)
		#expect(heart.rings(at: 2.2 * 0.8)[0].opacity == 0)
		#expect(V5Ease.outQuint(0) == 0 && abs(V5Ease.outQuint(1) - 1) < 1e-9 && abs(V5Ease.inOut(0.5) - 0.5) < 1e-6)
	}

	@Test("avatar ring: the first solid color of each surface, a font's generic family")
	func cutoutAndFonts() {
		let tokens = V5Tokens(config: config(["design": "flat"], vars: ["surface": "transparent", "openSurface": "linear-gradient(90deg, #1e299b, #000)", "avatarCutoutWidth": "2px"]))
		#expect(tokens.cutoutWidth == 2)
		#expect(tokens.cutout == .hex(0xFAFAFA))
		#expect(tokens.openCutout == .hex(0x1E299B))
		#expect(V5CSS.firstSolid("rgba(1, 2, 3, 0.5) 50%")?.a == 0.5)
		#expect(genericFontDesign("Georgia, serif") == .serif)
		#expect(genericFontDesign("ui-monospace, Menlo, monospace") == .monospaced)
		#expect(genericFontDesign("Inter") == .default)
	}
}

@Suite("Widget 5.0.0 sticky bubble")
struct V5StickyTests {
	private func sticky(_ appearances: [String: String] = [:], vars: [String: String] = [:]) -> EkooV5Config {
		EkooV5Config.resolve(
			configs: ["sticky": .object([
				"appearances": .object(appearances.mapValues { .string($0) }),
				"vars": .object(vars.mapValues { .string($0) }),
			])],
			variation: nil,
			sticky: true
		)
	}

	@Test("the bubble reads the sticky config, and a variation of its type only")
	func configType() throws {
		let configs: [String: JSONValue] = [
			"standalone": .object(["appearances": .object(["design": .string("flat")])]),
			"standalone-sticky": .object(["appearances": .object(["design": .string("reflet")])]),
			"sticky": .object(["appearances": .object(["design": .string("matte")])]),
		]
		#expect(EkooV5Config.resolve(configs: configs, variation: nil, sticky: true).design == "matte")
		#expect(EkooV5Config.resolve(configs: configs, variation: nil).design == "reflet")
		// No sticky config: the engine's defaults
		#expect(EkooV5Config.resolve(configs: ["standalone": configs["standalone"]!], variation: nil, sticky: true).design == "glass")
	}

	@Test("its defaults: the line track, the bottom-right corner, 16 from the edges")
	func defaults() {
		let config = sticky()
		#expect(config.track == "line")
		#expect(sticky(["track": "wave"]).track == "wave")
		#expect(EkooV5Config.default.track == "wave")
		#expect(config.position == "bottom-right")
		#expect(sticky(["position": "top-left"]).position == "top-left")
		#expect(sticky(["position": "middle"]).position == "bottom-right")
		let tokens = V5StickyTokens(config: config, tokens: V5Tokens(config: config))
		#expect(tokens.offsetX == 16 && tokens.offsetY == 16 && !tokens.top && !tokens.leading)
		#expect(tokens.cardRadius == 24 && tokens.cardBorderWidth == 1 && tokens.avatarRadius == 10)
		#expect(tokens.role.size == 12 && tokens.role.weight == 500)
		// The card's play button is the flat one, 48 wide
		#expect(tokens.playTokens.buttonSize == 48 && tokens.playTokens.iconSize == 24)
		#expect(tokens.playTokens.look.layers[0].paint == V5Paint.solid(.hex(0x1E1E1E)))
		#expect(tokens.cardSurfaceOpacity == 0.8)
		let moved = sticky(["position": "top-left"], vars: ["stickyMobileOffsetX": "24px", "stickyMobileOffsetY": "40px", "borderRadius": "999px"])
		let movedTokens = V5StickyTokens(config: moved, tokens: V5Tokens(config: moved))
		#expect(movedTokens.offsetX == 24 && movedTokens.offsetY == 40 && movedTokens.top && movedTokens.leading)
		#expect(movedTokens.cardRadius == 36)
	}

	@Test("the bubble: its design without the base shadow, glass's own shadows, a grey icon on the dark designs")
	func bubble() {
		let accent = V5RGBA.hex(0xFCC32B)
		let glass = V5ButtonLook.bubble(design: "glass", config: .default, accent: accent)
		#expect(glass.shadows == [V5Shadow(color: V5RGBA.black.opacity(0.07), blur: 11.65, y: 12.7)])
		#expect(glass.insets.count == 2 && glass.idleShadows == nil && glass.icon == accent)
		#expect(abs(glass.iconFraction * 72 - 36.7) < 1e-9)
		#expect(glass.ring?.width == 1.5)
		let reflet = V5ButtonLook.bubble(design: "reflet", config: .default, accent: accent)
		#expect(reflet.shadows.isEmpty && reflet.icon == .hex(0xDCDCDC) && reflet.ring != nil)
		let flat = V5ButtonLook.bubble(design: "flat", config: .default, accent: accent)
		#expect(flat.border == nil && flat.shadows.isEmpty && flat.icon == .hex(0xDCDCDC))
		let matte = V5ButtonLook.bubble(design: "matte", config: .default, accent: accent)
		#expect(matte.icon == .white && !matte.shadows.isEmpty)
		let custom = sticky(["design": "satin"], vars: ["icon": "#ff0000", "buttonIconSize": "30px"])
		let satin = V5ButtonLook.bubble(design: "satin", config: custom, accent: accent)
		#expect(satin.icon == .hex(0xFF0000) && abs(satin.iconFraction * 72 - 30) < 1e-9)
		// Its pulses go further than in page
		let pulsing = sticky(["pulsePosition": "outside"])
		let pulse = V5StickyTokens(config: pulsing, tokens: V5Tokens(config: pulsing)).pulse
		#expect(pulse?.scaleTo == 1.65 && pulse?.haloTo == 1.38 && pulse?.spread == 22)
		#expect(V5Tokens(config: pulsing).pulse?.scaleTo == 1.28)
	}

	@Test("the progress ring: round, square under a 36 radius")
	func ring() {
		#expect(V5StickyTokens.ringRadius(buttonRadius: nil) == nil)
		#expect(V5StickyTokens.ringRadius(buttonRadius: "50%") == nil)
		#expect(V5StickyTokens.ringRadius(buttonRadius: "40px") == nil)
		#expect(V5StickyTokens.ringRadius(buttonRadius: "16px") == 18.7)
		#expect(V5StickyTokens.ringRadius(buttonRadius: "0px") == 0)
	}


	@Test("its statistics name the sticky widget")
	func statsType() throws {
		let seen = SeenStatsPayload(locale: "fr", reviews: ["r"], source: "s", widget: "sticky")
		let json = String(decoding: try JSONEncoder().encode(seen), as: UTF8.self)
		#expect(json.contains("\"widget\":\"sticky\""))
		let plain = String(decoding: try JSONEncoder().encode(SeenStatsPayload(locale: "fr", reviews: [], source: "s")), as: UTF8.self)
		#expect(plain.contains("\"widget\":\"standalone\""))
	}
}
