package co.ekoo.sdk

import co.ekoo.sdk.model.EkooV5Config
import co.ekoo.sdk.model.ProductResponseDto
import co.ekoo.sdk.network.CachingProductService
import co.ekoo.sdk.network.EkooProductService
import co.ekoo.sdk.network.HttpUrlConnectionProductService
import co.ekoo.sdk.network.ProductCache
import co.ekoo.sdk.network.ProductResponseParser
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class V5ConfigTest {
	private val review = """{ "id": "r1", "audio_url": "https://cdn/a.mp3", "type": "testimony", "is_active": true }"""

	private fun parse(json: String) = ProductResponseParser.parse(json, 200)!!

	@Test
	fun `each version reads its own route, v5 without the type`() {
		val v4 = HttpUrlConnectionProductService.productUrl("https://app.ekoo.co/", "w 1", "p/1", "fr", "", EkooWidgetVersion.V4)
		val v5 = HttpUrlConnectionProductService.productUrl("https://app.ekoo.co/", "w 1", "p/1", "fr", "", EkooWidgetVersion.V5)
		assertEquals("https://app.ekoo.co/ws/websites/w%201/products/p%2F1?locale=fr&type=standalone&variant=", v4.toString())
		assertEquals("https://app.ekoo.co/ws/v5/websites/w%201/products/p%2F1?locale=fr&variant=", v5.toString())
	}

	@Test
	fun `an empty config draws every default of the engine`() {
		val c = EkooV5Config.resolve(null, null)
		assertTrue(!c.alwaysOpen && c.showTranscript && c.showImage && c.preloadAudio && !c.autoplay)
		assertTrue(c.showBars && !c.showDuration && c.showSpeed && c.toolbarShadow && c.playerShadow)
		assertTrue(!c.isReverse && !c.shortAnimation)
		assertTrue(c.closedStateMainText.isEmpty() && c.closedStateSecondaryText.isEmpty() && c.backgroundImage.isEmpty())
		assertEquals(listOf("glass", "wave", "headset"), listOf(c.design, c.track, c.buttonIcon))
		assertEquals(listOf("none", "normal", "fade"), listOf(c.pulsePosition, c.pulseDensity, c.surfaceTransition))
		assertEquals(listOf("overlap", "open", "stacked"), listOf(c.avatarLayout, c.avatarVisibility, c.playerLayout))
		// The speed and the transcript in the pill, not behind the web's chevron
		assertEquals("stacked", c.actionsLayout)
		assertEquals("", c.fontFamily)
		assertEquals("#FFCD4D", c.starsColor)
		assertTrue(c.vars.isEmpty() && c.css == null)
		assertEquals("standalone", EkooV5Config.configType(null))
	}

	@Test
	fun `a v5 answer is read whole, its values leniently, with the engine's defaults`() {
		val product = parse(
			"""{ "id": "p", "reviews": [$review], "config": { "standalone": {
				"behavior": { "alwaysOpen": true },
				"theme": { "playerShadow": false, "zIndex": "high" },
				"appearances": { "design": "holographic", "track": "", "pulsePosition": "inside", "playerLayout": "carousel" },
				"vars": { "accent": "#e11d48", "hookWeight": 700, "scale": 1, "width": "" }
			} } }"""
		)
		val config = EkooV5Config.resolve(product.rawConfig, null)
		assertTrue(config.alwaysOpen)
		assertFalse(config.playerShadow)
		assertEquals("glass", config.design) // a design this SDK does not know yet
		assertEquals("wave", config.track)
		assertEquals("inside", config.pulsePosition)
		assertEquals("stacked", config.playerLayout)
		assertEquals("#e11d48", config.variable("accent"))
		assertEquals("700", config.variable("hookWeight"))
		assertNull(config.variable("width"))
		assertTrue(config.showTranscript) // the engine's default
	}

	@Test
	fun `an island config is drawn compact, its accent, width and button as the engine sets them`() {
		val product = parse(
			"""{ "id": "p", "reviews": [$review], "config": { "standalone": {
				"appearances": { "playerLayout": "island", "direction": "reverse", "avatarLayout": "end" },
				"vars": { "openAccent": "#ffffff", "hookColor": "#111111", "width": "100%", "mobileWidth": "100%", "buttonSize": "" }
			} } }"""
		)
		val config = EkooV5Config.resolve(product.rawConfig, null)
		assertEquals("compact", config.playerLayout)
		assertTrue(config.isCompact)
		assertEquals("#ffffff", config.variable("accent"))
		assertNull(config.variable("openAccent"))
		assertNull(config.variable("width"))
		assertNull(config.variable("mobileWidth"))
		assertEquals("26px", config.variable("buttonSize"))
		// Never reversed, and no end photo, in a compact widget
		assertFalse(config.isReverse)
		assertEquals("overlap", config.avatarLayout)

		val hookOnly = parse(
			"""{ "id": "p", "reviews": [$review], "config": { "standalone": {
				"appearances": { "playerLayout": "island" }, "vars": { "hookColor": "#111111", "buttonSize": "40px" }
			} } }"""
		)
		val second = EkooV5Config.resolve(hookOnly.rawConfig, null)
		assertEquals("#111111", second.variable("accent"))
		assertEquals("40px", second.variable("buttonSize"))
	}

	@Test
	fun `compact and the end photo are read, the bubble is never compact`() {
		var config = EkooV5Config(values = mapOf("playerLayout" to "compact", "avatarLayout" to "end", "direction" to "reverse"))
		assertTrue(config.isCompact)
		assertFalse(config.isReverse)
		assertEquals("overlap", config.avatarLayout)
		config = config.copy(values = config.values + ("playerLayout" to "stacked"))
		assertFalse(config.isCompact)
		assertTrue(config.isReverse)
		assertEquals("end", config.avatarLayout)
		val tokens = co.ekoo.sdk.ui.V5Tokens.of(config)
		assertEquals(tokens.buttonSize, tokens.avatarSize, 0.0)
		assertFalse(config.copy(values = config.values + ("playerLayout" to "compact"), isSticky = true).isCompact)
	}

	@Test
	fun `the compact button's ring is a square under a 24 radius, its corner scaled to the 56 box`() {
		assertNull(co.ekoo.sdk.ui.v5CompactRingRadius(null))
		assertNull(co.ekoo.sdk.ui.v5CompactRingRadius("50%"))
		assertNull(co.ekoo.sdk.ui.v5CompactRingRadius("24px"))
		assertEquals(13.0, co.ekoo.sdk.ui.v5CompactRingRadius("12px")!!, 0.0)
		assertEquals(0.0, co.ekoo.sdk.ui.v5CompactRingRadius("0px")!!, 0.0)
	}

	@Test
	fun `the free CSS - what a phone draws of it, hover and press left out, vars and is() read`() {
		val css = """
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
		var config = EkooV5Config(vars = mapOf("accent" to "#ff0000"))
		val effects = co.ekoo.sdk.ui.V5CssEffects.parse(css, config)
		assertEquals(true, effects.hookMain.uppercase)
		assertEquals(0.04, effects.hookMain.letterSpacing!!, 1e-9)
		assertEquals(0.56, effects.hookMain.tracking(14.0), 1e-9)
		assertEquals(500, effects.hookSub.weight)
		assertEquals("ABC", effects.hookSub.text("abc"))
		assertEquals("ui-monospace, Menlo, monospace", effects.time.fontFamily)
		assertEquals(11.0, effects.time.size!!, 0.0)
		assertEquals(1.35, effects.pill.backgroundSize!!, 1e-9)
		assertEquals(0.0, effects.pill.backgroundPosition!!, 0.0)
		assertEquals(listOf(co.ekoo.sdk.ui.V5Shadow(co.ekoo.sdk.ui.V5Rgba(0.0, 0.0, 0.0, 0.35), 28.0, 10.0, -8.0)), effects.pill.shadows)
		// The open rule, its hover twins left out; the press rule never drawn
		assertEquals(1.0, effects.pillOpen.backgroundPosition!!, 0.0)
		assertEquals(-1.0, effects.pillOpen.translateY!!, 0.0)
		assertEquals(co.ekoo.sdk.ui.V5Rgba(1.0, 0.0, 0.0, 0.55), effects.pillOpen.border)
		assertNull(effects.pillOpen.shadows)
		assertEquals(1.35, effects.pill(true).backgroundSize!!, 1e-9)
		assertEquals(0.0, effects.button.borderWidth!!, 0.0)
		assertEquals(12.0, effects.button.shadows!!.first().blur, 0.0)
		assertEquals(co.ekoo.sdk.ui.V5Rgba(1.0, 0.0, 0.0), effects.buttonOpen.color)
		assertEquals(1.06, effects.buttonOpen.scale!!, 1e-9)
		assertEquals(co.ekoo.sdk.ui.V5Paint.Solid(co.ekoo.sdk.ui.V5Rgba.hex(0xFFF7ED)), effects.surfaceOpen.background)
		assertEquals(co.ekoo.sdk.ui.V5CssEffects.NONE, co.ekoo.sdk.ui.V5CssEffects.parse(null, config))
		assertEquals(emptyList<co.ekoo.sdk.ui.V5Shadow>(), co.ekoo.sdk.ui.V5CssEffects.shadows("none"))
		assertEquals(0.0, co.ekoo.sdk.ui.V5CssEffects.shadows("0 3px 0 #09090b")!!.first().blur, 0.0)
		assertEquals(co.ekoo.sdk.ui.V5Rgba(0.0, 0.0, 0.0, 0.1), co.ekoo.sdk.ui.V5CssEffects.color("color-mix(in srgb, #000000 10%, transparent)"))

		// In the tokens: the button's shadows and border, its open icon, the open surface
		config = config.copy(css = css)
		val tokens = co.ekoo.sdk.ui.V5Tokens.of(config)
		assertNull(tokens.look.border)
		assertEquals(12.0, tokens.look.shadows.first().blur, 0.0)
		assertEquals(co.ekoo.sdk.ui.V5Rgba(1.0, 0.0, 0.0), tokens.openIcon)
		assertEquals(co.ekoo.sdk.ui.V5Paint.Solid(co.ekoo.sdk.ui.V5Rgba.hex(0xFFF7ED)), tokens.openSurface)
	}

	@Test
	fun `the in-page widget reads the pair's config first, and a variation of its type only`() {
		val product = parse(
			"""{ "id": "p", "reviews": [$review], "config": {
				"standalone": { "appearances": { "design": "flat" } },
				"standalone-sticky": { "appearances": { "design": "reflet" }, "vars": { "accent": "#111111", "surface": "#fff" } },
				"sticky": {}
			}, "experiment": { "id": "e", "variations": [
				{ "id": "a", "position": 1, "allocation": 50, "widgetEnabled": true, "widgetConfigId": "c1",
				  "configType": "sticky", "config": { "appearances": { "design": "matte" } } },
				{ "id": "b", "position": 2, "allocation": 50, "widgetEnabled": true, "widgetConfigId": "c2",
				  "configType": "standalone-sticky", "config": { "appearances": { "design": "satin" }, "vars": { "accent": "#222222" } } }
			] } }"""
		)
		val variations = product.experiment!!.variations
		assertEquals("reflet", EkooV5Config.resolve(product.rawConfig, null).design)
		assertEquals("reflet", EkooV5Config.resolve(product.rawConfig, variations[0]).design)
		val b = EkooV5Config.resolve(product.rawConfig, variations[1])
		assertEquals("satin", b.design)
		// vars are replaced whole, like the engine's
		assertEquals("#222222", b.variable("accent"))
		assertNull(b.variable("surface"))
	}

	@Test
	fun `the v4 and v5 reads of a product are cached apart, the v5 one 60 seconds`() = runTest {
		var now = 0L
		val reads = mutableListOf<EkooWidgetVersion>()
		val inner = object : EkooProductService {
			override suspend fun fetchProduct(
				baseUrl: String, websiteId: String, productId: String, locale: String, variant: String, apiKey: String?
			): ProductResponseDto? = null

			override suspend fun fetchProduct(
				baseUrl: String, websiteId: String, productId: String, locale: String, variant: String, apiKey: String?,
				version: EkooWidgetVersion
			): ProductResponseDto {
				reads += version
				return ProductResponseDto(id = version.name, reviews = emptyList())
			}
		}
		val service = CachingProductService(inner, ProductCache { now })
		suspend fun read(version: EkooWidgetVersion) =
			service.fetchProduct("https://a", "w", "p", "fr", "", null, version)?.id

		assertEquals("V4", read(EkooWidgetVersion.V4))
		assertEquals("V5", read(EkooWidgetVersion.V5))
		assertEquals("V5", read(EkooWidgetVersion.V5))
		assertEquals(listOf(EkooWidgetVersion.V4, EkooWidgetVersion.V5), reads)

		now += ProductCache.V5_LIFETIME_MS
		read(EkooWidgetVersion.V5)
		read(EkooWidgetVersion.V4)
		assertEquals(listOf(EkooWidgetVersion.V4, EkooWidgetVersion.V5, EkooWidgetVersion.V5), reads)
	}
}
