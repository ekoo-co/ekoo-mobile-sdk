package co.ekoo.sdk

import co.ekoo.sdk.model.WidgetAppearancesConfigDto
import co.ekoo.sdk.model.WidgetBehaviorConfigDto
import co.ekoo.sdk.model.WidgetPositionConfigDto
import co.ekoo.sdk.model.WidgetRemoteConfigDto
import co.ekoo.sdk.model.WidgetThemeConfigDto
import co.ekoo.sdk.ui.EkooStandaloneStyleContext
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class StandaloneStyleTest {

	// 1. resolve(null, null) → retourne les valeurs par défaut
	@Test
	fun `resolve with null base and null variation returns defaults`() {
		val ctx = EkooStandaloneStyleContext.resolve(null, null)
		assertEquals(EkooStandaloneStyleContext.default.theme, ctx.theme)
		assertEquals(EkooStandaloneStyleContext.default.behavior, ctx.behavior)
		assertEquals(EkooStandaloneStyleContext.default.position, ctx.position)
		assertEquals(EkooStandaloneStyleContext.default.appearances, ctx.appearances)
		assertEquals(EkooStandaloneStyleContext.default.cssOverrides, ctx.cssOverrides)
	}

	// 2. resolve(base, null) → applique les valeurs de base
	@Test
	fun `resolve with base config applies base values`() {
		val base = WidgetRemoteConfigDto(
			theme = WidgetThemeConfigDto(backgroundOutside = "#ff0000"),
			behavior = WidgetBehaviorConfigDto(direction = "reverse")
		)
		val ctx = EkooStandaloneStyleContext.resolve(base, null)
		assertEquals("#ff0000", ctx.theme.backgroundOutside)
		assertEquals("reverse", ctx.behavior.direction)
		// Un-set fields remain default
		assertEquals(EkooStandaloneStyleContext.default.theme.fontFamily, ctx.theme.fontFamily)
	}

	// 3. resolve(null, variation) → applique les valeurs de variation
	@Test
	fun `resolve with variation config applies variation values`() {
		val variation = WidgetRemoteConfigDto(
			theme = WidgetThemeConfigDto(iconColor = "#00ff00"),
			behavior = WidgetBehaviorConfigDto(alwaysOpen = true)
		)
		val ctx = EkooStandaloneStyleContext.resolve(null, variation)
		assertEquals("#00ff00", ctx.theme.iconColor)
		assertEquals(true, ctx.behavior.alwaysOpen)
	}

	// 4. resolve(base, variation) → variation override base
	@Test
	fun `resolve with base and variation lets variation override base`() {
		val base = WidgetRemoteConfigDto(
			theme = WidgetThemeConfigDto(backgroundOutside = "#ff0000", iconColor = "#000000")
		)
		val variation = WidgetRemoteConfigDto(
			theme = WidgetThemeConfigDto(backgroundOutside = "#0000ff")
		)
		val ctx = EkooStandaloneStyleContext.resolve(base, variation)
		// variation overrides the background
		assertEquals("#0000ff", ctx.theme.backgroundOutside)
		// base value for iconColor remains since variation doesn't set it
		assertEquals("#000000", ctx.theme.iconColor)
	}

	// 5. parsePixels via closedStateMainTextSize = "16px" → 16.0
	@Test
	fun `resolve parses closedStateMainTextSize pixels correctly`() {
		val base = WidgetRemoteConfigDto(
			theme = WidgetThemeConfigDto(closedStateMainTextSize = "16px")
		)
		val ctx = EkooStandaloneStyleContext.resolve(base, null)
		assertEquals(16.0, ctx.theme.closedStateMainTextSize)
	}

	// 6. parseProgressWidth via css
	@Test
	fun `resolve parses progress width from css`() {
		val css = ".ekoo-slidecontainer-range { width: 125px !important; }"
		val base = WidgetRemoteConfigDto(css = css)
		val ctx = EkooStandaloneStyleContext.resolve(base, null)
		assertEquals(125.0, ctx.cssOverrides.progressWidth)
	}

	// 7. resolve avec borderWidth = "0px" → 0.0 (pas null)
	@Test
	fun `resolve parses borderWidth of 0px as 0_0 not null`() {
		val base = WidgetRemoteConfigDto(
			theme = WidgetThemeConfigDto(borderWidth = "0px")
		)
		val ctx = EkooStandaloneStyleContext.resolve(base, null)
		assertEquals(0.0, ctx.theme.borderWidth)
	}

	// Bonus: position scale is correctly resolved
	@Test
	fun `resolve applies position scale from config`() {
		val base = WidgetRemoteConfigDto(
			position = WidgetPositionConfigDto(scale = 0.8)
		)
		val ctx = EkooStandaloneStyleContext.resolve(base, null)
		assertEquals(0.8, ctx.position.scale)
	}

	// Bonus: appearances are correctly resolved
	@Test
	fun `resolve applies appearances from config`() {
		val base = WidgetRemoteConfigDto(
			appearances = WidgetAppearancesConfigDto(
				closedStateMainText = "Expert advice",
				closedStateSecondaryText = "Key info"
			)
		)
		val ctx = EkooStandaloneStyleContext.resolve(base, null)
		assertEquals("Expert advice", ctx.appearances.closedStateMainText)
		assertEquals("Key info", ctx.appearances.closedStateSecondaryText)
	}

	// No progress width when css doesn't contain the pattern
	@Test
	fun `resolve returns null progressWidth when css has no matching pattern`() {
		val base = WidgetRemoteConfigDto(css = ".some-other-class { color: red; }")
		val ctx = EkooStandaloneStyleContext.resolve(base, null)
		assertNull(ctx.cssOverrides.progressWidth)
	}
}
