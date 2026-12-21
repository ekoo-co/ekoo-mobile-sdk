package co.ekoo.sdk

import co.ekoo.sdk.model.EkooV5Config
import co.ekoo.sdk.ui.V5ButtonLook
import co.ekoo.sdk.ui.V5Ease
import co.ekoo.sdk.ui.V5Paint
import co.ekoo.sdk.ui.V5PulseSpec
import co.ekoo.sdk.ui.V5Rgba
import co.ekoo.sdk.ui.V5Tokens
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class V5DesignTest {
	private fun config(appearances: Map<String, Any?>, vars: Map<String, Any?> = emptyMap()) =
		EkooV5Config.resolve(mapOf("standalone" to mapOf("appearances" to appearances, "vars" to vars)), null)

	@Test
	fun `each design draws its own button`() {
		val accent = V5Rgba.hex(0xBE123C)
		val base = EkooV5Config()
		val satin = V5ButtonLook.of("satin", base, accent, 56.0)
		assertEquals(accent, satin.icon)
		assertEquals(0.42, satin.iconFraction, 0.0)
		assertEquals(34.0 / 42, satin.playPauseFactor, 0.0)
		val flat = V5ButtonLook.of("flat", base, accent, 56.0)
		assertEquals(1.0, flat.border!!.width, 0.0)
		assertEquals(V5Rgba.hex(0xF5F5F5), flat.border!!.color)
		assertTrue(flat.shadows.isEmpty())
		val glass = V5ButtonLook.of("glass", base, accent, 56.0)
		assertNotNull(glass.ring)
		assertEquals(1, glass.idleShadows!!.size)
		assertTrue(glass.glassIcon)
		val glossy = V5ButtonLook.of("glossy", base, accent, 56.0).layers[0].paint as V5Paint.Radial
		assertEquals(1.05, glossy.shape.centerY, 1e-9)
		assertEquals(accent, glossy.stops[1].color)
		// The vars win: a button color, an icon size
		val matte = V5Tokens.of(config(mapOf("design" to "matte"), mapOf("button" to "#ff0000", "buttonIconSize" to "60%")))
		assertEquals(V5Paint.Solid(V5Rgba.hex(0xFF0000)), matte.look.layers[0].paint)
		assertEquals(33.6, matte.iconSize, 1e-9)
	}

	@Test
	fun `pulses - none by default, their colors and densities`() {
		assertNull(V5Tokens.of(EkooV5Config()).pulse)
		val pulse = V5Tokens.of(config(mapOf("design" to "flat", "pulsePosition" to "outside", "pulseDensity" to "strong"))).pulse!!
		assertEquals(V5Rgba.WHITE, pulse.inColor)
		assertEquals(1.6, pulse.duration, 0.0)
		assertEquals(0.9, pulse.opacity, 0.0)
		assertEquals(3, pulse.rings(0.3).size)
		val ring = pulse.rings(0.0)[0]
		assertEquals(0.98, ring.scale, 0.0)
		assertEquals(0.0, ring.opacity, 0.0)
		// A light outside pulse: one ring, at its peak opacity at 18 %
		val light = V5PulseSpec("outside", "light", V5Rgba.WHITE, V5Rgba.WHITE)
		assertEquals(1, light.rings(0.0).size)
		assertEquals(0.45, light.rings(2.8 * 0.18)[0].opacity, 1e-6)
		// The halo breathes from 1.02 to 1.22; the heartbeat ring grows to 8
		val halo = V5PulseSpec("halo", "normal", V5Rgba.WHITE, V5Rgba.WHITE)
		assertEquals(1.22, halo.rings(2.2 * 1.2 / 2)[0].scale, 1e-6)
		val heart = V5PulseSpec("heartbeat", "normal", V5Rgba.WHITE, V5Rgba.WHITE)
		assertTrue(heart.rings(2.2 * 0.69)[0].width > 7.9)
		assertEquals(0.0, heart.rings(2.2 * 0.8)[0].opacity, 0.0)
		assertEquals(0.0, V5Ease.outQuint(0.0), 0.0)
		assertEquals(1.0, V5Ease.outQuint(1.0), 0.0)
		assertEquals(0.5, V5Ease.inOut(0.5), 1e-6)
	}

	@Test
	fun `avatar ring - the first solid color of each surface, a font's family`() {
		val tokens = V5Tokens.of(
			config(
				mapOf("design" to "flat"),
				mapOf("surface" to "transparent", "openSurface" to "linear-gradient(90deg, #1e299b, #000)", "avatarCutoutWidth" to "2px")
			)
		)
		assertEquals(2.0, tokens.cutoutWidth, 0.0)
		assertEquals(V5Rgba.hex(0xFAFAFA), tokens.cutout)
		assertEquals(V5Rgba.hex(0x1E299B), tokens.openCutout)
		assertEquals(0.5, co.ekoo.sdk.ui.V5Css.firstSolid("rgba(1, 2, 3, 0.5) 50%")!!.a, 1e-9)
		assertEquals(androidx.compose.ui.text.font.FontFamily.Serif, co.ekoo.sdk.ui.cssFontFamily("Georgia, serif"))
		assertEquals(androidx.compose.ui.text.font.FontFamily.Monospace, co.ekoo.sdk.ui.cssFontFamily("ui-monospace, Menlo, monospace"))
		assertEquals(androidx.compose.ui.text.font.FontFamily.SansSerif, co.ekoo.sdk.ui.cssFontFamily("Arial"))
	}
}

