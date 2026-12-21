package co.ekoo.sdk

import co.ekoo.sdk.model.AudioSelection
import co.ekoo.sdk.model.ExperimentAudioDto
import co.ekoo.sdk.model.ExperimentDto
import co.ekoo.sdk.model.ExperimentVariationDto
import co.ekoo.sdk.model.ProductResponseDto
import co.ekoo.sdk.model.ReviewDto
import co.ekoo.sdk.ui.WidgetResolver
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class WidgetResolverTest {

	private fun makeReview(
		id: String,
		isActive: Boolean = true,
		isDefault: Boolean? = null,
		audioUrl: String = "https://example.com/$id.mp3",
		type: String = "review"
	) = ReviewDto(
		id = id,
		audioUrl = audioUrl,
		name = id,
		type = type,
		locale = "fr",
		isActive = isActive,
		isDefault = isDefault
	)

	// 1. Produit avec error != null → failure "noMatchingProduct"
	@Test
	fun `resolve returns failure when product has error`() {
		val product = ProductResponseDto(
			id = "prod_1",
			reviews = listOf(makeReview("rev_1")),
			error = "some_error"
		)
		val result = WidgetResolver.resolve(
			product = product,
			requestedReviewId = null,
			locale = "fr",
			randomPercentage = 50.0
		)
		assertFalse(result.isSuccess)
		val error = result.exceptionOrNull()
		assertNotNull(error)
		assertTrue(error is EkooSdkError.Hidden)
		assertEquals("noMatchingProduct", (error as EkooSdkError.Hidden).reason)
	}

	// 2. Produit sans reviews actives → failure "noAudios"
	@Test
	fun `resolve returns failure when no active reviews`() {
		val product = ProductResponseDto(
			id = "prod_1",
			reviews = listOf(makeReview("rev_1", isActive = false))
		)
		val result = WidgetResolver.resolve(
			product = product,
			requestedReviewId = null,
			locale = "fr",
			randomPercentage = 50.0
		)
		assertFalse(result.isSuccess)
		val error = result.exceptionOrNull()
		assertTrue(error is EkooSdkError.Hidden)
		assertEquals("noAudios", (error as EkooSdkError.Hidden).reason)
	}

	// 3. Sélection par requestedReviewId spécifique → retourne la bonne review
	@Test
	fun `resolve selects review by requestedReviewId`() {
		val product = ProductResponseDto(
			id = "prod_1",
			reviews = listOf(
				makeReview("rev_1", isDefault = true),
				makeReview("rev_2"),
				makeReview("rev_3")
			)
		)
		val result = WidgetResolver.resolve(
			product = product,
			requestedReviewId = "rev_2",
			locale = "fr",
			randomPercentage = 50.0
		)
		assertTrue(result.isSuccess)
		assertEquals("rev_2", result.getOrNull()?.review?.id)
	}

	// 4. Sélection par défaut (isDefault = true) → retourne la review default
	@Test
	fun `resolve selects default review when no requestedReviewId`() {
		val product = ProductResponseDto(
			id = "prod_1",
			reviews = listOf(
				makeReview("rev_1"),
				makeReview("rev_2", isDefault = true),
				makeReview("rev_3")
			)
		)
		val result = WidgetResolver.resolve(
			product = product,
			requestedReviewId = null,
			locale = "fr",
			randomPercentage = 50.0
		)
		assertTrue(result.isSuccess)
		assertEquals("rev_2", result.getOrNull()?.review?.id)
	}

	// 5. Expériment avec widgetEnabled = false → failure "experimentDisabled"
	@Test
	fun `resolve returns failure when experiment variation has widgetEnabled false`() {
		val variation = ExperimentVariationDto(
			id = "var_1",
			position = 0,
			allocation = 100.0,
			widgetEnabled = false
		)
		val product = ProductResponseDto(
			id = "prod_1",
			reviews = listOf(makeReview("rev_1")),
			experiment = ExperimentDto(id = "exp_1", variations = listOf(variation))
		)
		val result = WidgetResolver.resolve(
			product = product,
			requestedReviewId = null,
			locale = "fr",
			randomPercentage = 50.0
		)
		assertFalse(result.isSuccess)
		val error = result.exceptionOrNull()
		assertTrue(error is EkooSdkError.Hidden)
		assertEquals("experimentDisabled", (error as EkooSdkError.Hidden).reason)
	}

	// 6. Expériment avec AudioSelection.SPECIFIC et audioId → retourne la bonne review
	@Test
	fun `resolve returns correct review for experiment with SPECIFIC audio selection`() {
		val variation = ExperimentVariationDto(
			id = "var_1",
			position = 0,
			allocation = 100.0,
			widgetEnabled = true,
			audioSelection = AudioSelection.SPECIFIC,
			audioId = "rev_2"
		)
		val product = ProductResponseDto(
			id = "prod_1",
			reviews = listOf(
				makeReview("rev_1"),
				makeReview("rev_2"),
				makeReview("rev_3")
			),
			experiment = ExperimentDto(id = "exp_1", variations = listOf(variation))
		)
		val result = WidgetResolver.resolve(
			product = product,
			requestedReviewId = null,
			locale = "fr",
			randomPercentage = 50.0
		)
		assertTrue(result.isSuccess)
		assertEquals("rev_2", result.getOrNull()?.review?.id)
		assertEquals("exp_1", result.getOrNull()?.experimentId)
		assertEquals("var_1", result.getOrNull()?.variationId)
	}

	// 6b. Expériment SPECIFIC avec experimentAudio externe (pas dans reviews)
	@Test
	fun `resolve returns experiment audio when audioId not in reviews`() {
		val experimentAudio = ExperimentAudioDto(
			id = "ext_audio_1",
			audioUrl = "https://example.com/ext_audio_1.mp3",
			name = "External",
			type = "review"
		)
		val variation = ExperimentVariationDto(
			id = "var_1",
			position = 0,
			allocation = 100.0,
			widgetEnabled = true,
			audioSelection = AudioSelection.SPECIFIC,
			audioId = "ext_audio_1",
			experimentAudio = experimentAudio
		)
		val product = ProductResponseDto(
			id = "prod_1",
			reviews = listOf(makeReview("rev_1")),
			experiment = ExperimentDto(id = "exp_1", variations = listOf(variation))
		)
		val result = WidgetResolver.resolve(
			product = product,
			requestedReviewId = null,
			locale = "fr",
			randomPercentage = 50.0
		)
		assertTrue(result.isSuccess)
		assertEquals("ext_audio_1", result.getOrNull()?.review?.id)
	}

	// 7. Expériment avec AudioSelection.POSITION → retourne review à la bonne position
	@Test
	fun `resolve returns review at specified position for POSITION audio selection`() {
		val variation = ExperimentVariationDto(
			id = "var_1",
			position = 0,
			allocation = 100.0,
			widgetEnabled = true,
			audioSelection = AudioSelection.POSITION,
			audioPosition = 2
		)
		val product = ProductResponseDto(
			id = "prod_1",
			reviews = listOf(
				makeReview("rev_1"),
				makeReview("rev_2"),
				makeReview("rev_3")
			),
			experiment = ExperimentDto(id = "exp_1", variations = listOf(variation))
		)
		val result = WidgetResolver.resolve(
			product = product,
			requestedReviewId = null,
			locale = "fr",
			randomPercentage = 50.0
		)
		assertTrue(result.isSuccess)
		// audioPosition = 2 means index 1 (1-based)
		assertEquals("rev_2", result.getOrNull()?.review?.id)
	}
}
