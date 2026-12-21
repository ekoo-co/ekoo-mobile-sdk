package co.ekoo.sdk

import co.ekoo.sdk.model.EkooV5Config
import co.ekoo.sdk.ui.V5ButtonLook
import co.ekoo.sdk.ui.V5Paint
import co.ekoo.sdk.ui.V5Rgba
import co.ekoo.sdk.ui.V5Shadow
import co.ekoo.sdk.ui.V5StickyTokens
import co.ekoo.sdk.ui.V5Tokens
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class V5StickyTest {
	private fun sticky(appearances: Map<String, Any?> = emptyMap(), vars: Map<String, Any?> = emptyMap()) =
		EkooV5Config.resolve(mapOf("sticky" to mapOf("appearances" to appearances, "vars" to vars)), null, sticky = true)

	private fun tokens(config: EkooV5Config) = V5StickyTokens.of(config, V5Tokens.of(config))

	@Test
	fun `the bubble reads the sticky config, the in-page widget its own`() {
		val configs = mapOf(
			"standalone" to mapOf("appearances" to mapOf("design" to "flat")),
			"standalone-sticky" to mapOf("appearances" to mapOf("design" to "reflet")),
			"sticky" to mapOf("appearances" to mapOf("design" to "matte"))
		)
		assertEquals("matte", EkooV5Config.resolve(configs, null, sticky = true).design)
		assertEquals("reflet", EkooV5Config.resolve(configs, null).design)
		// No sticky config: the engine's defaults
		assertEquals("glass", EkooV5Config.resolve(mapOf("standalone" to configs["standalone"]), null, sticky = true).design)
	}

	@Test
	fun `its defaults - the line track, the bottom-right corner, 16 from the edges`() {
		val config = sticky()
		assertEquals("line", config.track)
		assertEquals("wave", sticky(mapOf("track" to "wave")).track)
		assertEquals("wave", EkooV5Config().track)
		assertEquals("bottom-right", config.position)
		assertEquals("top-left", sticky(mapOf("position" to "top-left")).position)
		assertEquals("bottom-right", sticky(mapOf("position" to "middle")).position)
		val t = tokens(config)
		assertEquals(16.0, t.offsetX, 0.0)
		assertEquals(16.0, t.offsetY, 0.0)
		assertFalse(t.top || t.leading)
		assertEquals(24.0, t.cardRadius, 0.0)
		assertEquals(10.0, t.avatarRadius, 0.0)
		assertEquals(12.0, t.role.size, 0.0)
		assertEquals(500, t.role.weight)
		// The card's play button is the flat one, 48 wide
		assertEquals(48.0, t.playTokens.buttonSize, 0.0)
		assertEquals(24.0, t.playTokens.iconSize, 0.0)
		assertEquals(V5Paint.Solid(V5Rgba.hex(0x1E1E1E)), t.playTokens.look.layers[0].paint)
		val moved = tokens(sticky(mapOf("position" to "top-left"), mapOf("stickyMobileOffsetX" to "24px", "stickyMobileOffsetY" to "40px", "borderRadius" to "999px")))
		assertEquals(24.0, moved.offsetX, 0.0)
		assertEquals(40.0, moved.offsetY, 0.0)
		assertTrue(moved.top && moved.leading)
		assertEquals(36.0, moved.cardRadius, 0.0)
	}

	@Test
	fun `the bubble - its design without the base shadow, glass's own shadows, a grey icon on the dark designs`() {
		val accent = V5Rgba.hex(0xFCC32B)
		val base = EkooV5Config()
		val glass = V5ButtonLook.bubble("glass", base, accent)
		assertEquals(listOf(V5Shadow(V5Rgba.BLACK.opacity(0.07), 11.65, 12.7)), glass.shadows)
		assertEquals(2, glass.insets.size)
		assertNull(glass.idleShadows)
		assertEquals(accent, glass.icon)
		assertEquals(36.7, glass.iconFraction * 72, 1e-9)
		assertEquals(1.5, glass.ring!!.width, 0.0)
		val reflet = V5ButtonLook.bubble("reflet", base, accent)
		assertTrue(reflet.shadows.isEmpty())
		assertEquals(V5Rgba.hex(0xDCDCDC), reflet.icon)
		assertNotNull(reflet.ring)
		val flat = V5ButtonLook.bubble("flat", base, accent)
		assertNull(flat.border)
		assertTrue(flat.shadows.isEmpty())
		assertEquals(V5Rgba.hex(0xDCDCDC), flat.icon)
		val matte = V5ButtonLook.bubble("matte", base, accent)
		assertEquals(V5Rgba.WHITE, matte.icon)
		assertFalse(matte.shadows.isEmpty())
		val satin = V5ButtonLook.bubble("satin", sticky(mapOf("design" to "satin"), mapOf("icon" to "#ff0000", "buttonIconSize" to "30px")), accent)
		assertEquals(V5Rgba.hex(0xFF0000), satin.icon)
		assertEquals(30.0, satin.iconFraction * 72, 1e-9)
		// Its pulses go further than in page
		val pulsing = sticky(mapOf("pulsePosition" to "outside"))
		val pulse = tokens(pulsing).pulse!!
		assertEquals(1.65, pulse.scaleTo, 0.0)
		assertEquals(1.38, pulse.haloTo, 0.0)
		assertEquals(22.0, pulse.spread, 0.0)
		assertEquals(1.28, V5Tokens.of(pulsing).pulse!!.scaleTo, 0.0)
	}

	@Test
	fun `the progress ring - round, square under a 36 radius`() {
		assertNull(V5StickyTokens.ringRadius(null))
		assertNull(V5StickyTokens.ringRadius("50%"))
		assertNull(V5StickyTokens.ringRadius("40px"))
		assertEquals(18.7, V5StickyTokens.ringRadius("16px")!!, 1e-9)
		assertEquals(0.0, V5StickyTokens.ringRadius("0px")!!, 0.0)
	}
}
