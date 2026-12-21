package co.ekoo.sdk

import co.ekoo.sdk.model.EkooV5Config
import co.ekoo.sdk.ui.V5Css
import co.ekoo.sdk.ui.V5Paint
import co.ekoo.sdk.ui.V5Radial
import co.ekoo.sdk.ui.V5Rgba
import co.ekoo.sdk.ui.V5Tokens
import co.ekoo.sdk.ui.v5Clock
import co.ekoo.sdk.ui.v5SpeedChip
import co.ekoo.sdk.ui.v5SpeedLabel
import co.ekoo.sdk.ui.v5WaveSwell
import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class V5StyleTest {

	@Test
	fun `the playing wave swells gently near the playhead only, never below 80 percent, without a jump`() {
		assertEquals(1f, v5WaveSwell(10, 30f, 0.3f))
		var last: Float? = null
		for (step in 0..140) {
			val factor = v5WaveSwell(30, 30.2f, step / 140f)
			assertTrue(factor in 0.8f..1f)
			last?.let { assertTrue(kotlin.math.abs(factor - it) < 0.01f) }
			last = factor
		}
	}
	@Test
	fun `colors - hex, rgb(a), hsl, names`() {
		assertEquals(V5Rgba.hex(0xFCC32B), V5Css.color("#fcc32b"))
		assertEquals(V5Rgba.WHITE, V5Css.color("#FFF"))
		assertEquals(128.0 / 255, V5Css.color("#00000080")!!.a, 1e-9)
		assertEquals(V5Rgba(220 / 255.0, 220 / 255.0, 220 / 255.0, 0.85), V5Css.color("rgba(220, 220, 220, 0.85)"))
		assertEquals(0.5, V5Css.color("rgb(0 0 0 / 50%)")!!.a, 1e-9)
		assertEquals(V5Rgba(1.0, 0.0, 0.0), V5Css.color("hsl(0, 100%, 50%)"))
		assertEquals(V5Rgba.CLEAR, V5Css.color("transparent"))
		assertNull(V5Css.color("var(--x)"))
	}

	@Test
	fun `gradients - angle, directions, stop positions spread like CSS`() {
		val linear = V5Css.paint("linear-gradient(95deg, #000 0%, rgba(120, 0, 30, 0.9), #fff)") as V5Paint.Linear
		assertEquals(95.0, linear.angle, 0.0)
		assertEquals(listOf(0.0, 0.5, 1.0), linear.stops.map { it.location })
		assertEquals(0.9, linear.stops[1].color.a, 1e-9)
		assertEquals(90.0, (V5Css.paint("linear-gradient(to right, red, blue)") as V5Paint.Linear).angle, 0.0)
		val radial = V5Css.paint("radial-gradient(50% 50% at 50% 50%, rgba(245,245,245,.8) 66.83%, rgba(245,245,245,.68) 100%)") as V5Paint.Radial
		assertEquals(2, radial.stops.size)
		assertEquals(0.6683, radial.stops[0].location, 1e-9)
		assertEquals(50.0 to 20.0, radial.shape.radii(100.0, 40.0))
		val liquid = V5Radial.parse("ellipse 75% 30% at 50% 101%")
		assertEquals(1.01, liquid.centerY, 1e-9)
		assertEquals(42.0, liquid.radii(56.0, 56.0).first, 1e-9)
		assertEquals(16.8, liquid.radii(56.0, 56.0).second, 1e-9)
		val top = V5Radial.parse("circle at top")
		assertEquals(0.0, top.centerY, 0.0)
		assertEquals(Math.hypot(15.0, 40.0), top.radii(30.0, 40.0).first, 1e-9)
		assertEquals(V5Paint.Solid(V5Rgba.hex(0xFAFAFA)), V5Css.paint("#fafafa"))
	}

	@Test
	fun `lengths, fractions, weights`() {
		assertEquals(12.0, V5Css.length("12px")!!, 0.0)
		assertEquals(24.0, V5Css.length("1.5rem")!!, 0.0)
		assertNull(V5Css.length(""))
		assertEquals(0.5, V5Css.fraction("50%")!!, 0.0)
		assertEquals(700, V5Css.weight("bold"))
		assertEquals(600, V5Css.weight("600"))
		// A remote value that cannot be drawn falls back to the design's
		assertNull(V5Css.weight("NaN"))
		assertNull(V5Css.weight("1e300"))
		assertNull(V5Css.length("NaN"))
		assertNull(V5Css.length("Infinitypx"))
	}

	@Test
	fun `the default tokens are the phone's - 72 high, a 56 button, the whole width`() {
		val tokens = V5Tokens.of(EkooV5Config())
		assertEquals(72.0, tokens.height, 0.0)
		assertEquals(56.0, tokens.buttonSize, 0.0)
		assertEquals(7.0, tokens.pillPadding, 0.0)
		assertNull(tokens.width)
		assertEquals(Color.White, v5SpeedChip(V5Rgba.hex(0x0F172A)))
		assertNotEquals(Color.White, v5SpeedChip(V5Rgba(1.0, 1.0, 1.0)))
		assertEquals(V5Rgba.hex(0xFCC32B), tokens.accent)
		assertEquals(28.0, tokens.iconSize, 0.0)
		assertEquals("1,25x", v5SpeedLabel(1.25f, "fr"))
		assertEquals("2x", v5SpeedLabel(2f, "en"))
		assertTrue(v5Clock(83_400) == "01:23")
	}
}
