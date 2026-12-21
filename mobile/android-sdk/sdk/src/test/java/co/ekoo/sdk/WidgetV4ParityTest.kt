package co.ekoo.sdk

import co.ekoo.sdk.audio.EkooAudioPlayer
import co.ekoo.sdk.audio.EkooAudioPlayerFactory
import co.ekoo.sdk.model.AudioSelection
import co.ekoo.sdk.model.EkooWidgetEvent
import co.ekoo.sdk.model.EkooWidgetEventType
import co.ekoo.sdk.model.EkooWidgetOptions
import co.ekoo.sdk.model.ExperimentAudioDto
import co.ekoo.sdk.model.ExperimentDto
import co.ekoo.sdk.model.ExperimentReviewerDto
import co.ekoo.sdk.model.ExperimentVariationDto
import co.ekoo.sdk.model.ProductConfigByTypeDto
import co.ekoo.sdk.model.ProductResponseDto
import co.ekoo.sdk.model.WidgetThemeConfigDto
import co.ekoo.sdk.model.ReviewDto
import co.ekoo.sdk.model.ReviewUserDto
import co.ekoo.sdk.model.WidgetAppearancesConfigDto
import co.ekoo.sdk.model.WidgetRemoteConfigDto
import co.ekoo.sdk.network.EkooProductService
import co.ekoo.sdk.network.ProductReadTransientException
import co.ekoo.sdk.network.ProductResponseParser
import co.ekoo.sdk.stats.EkooStatsService
import co.ekoo.sdk.stats.WidgetStatsEnvelope
import co.ekoo.sdk.ui.EkooStandaloneStyleContext
import co.ekoo.sdk.ui.WidgetResolver
import co.ekoo.sdk.ui.WidgetViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import co.ekoo.sdk.model.EkooWidgetState
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.test.assertFailsWith

// Widget 4.0.0 parity: error answers, stored duration, public review, waveform.

private class ParityProductService(private val result: ProductResponseDto?) : EkooProductService {
	override suspend fun fetchProduct(
		baseUrl: String,
		websiteId: String,
		productId: String,
		locale: String,
		variant: String,
		apiKey: String?
	): ProductResponseDto? = result
}

private class ParityStatsService : EkooStatsService {
	val types = mutableListOf<String>()

	override suspend fun sendStats(baseUrl: String, envelope: WidgetStatsEnvelope, apiKey: String?) {
		types += envelope.stats.type
	}
}

/** A player that reports [readyDurationMs] once loaded, or nothing while the file is not read yet. */
private class ParityAudioPlayer(private val readyDurationMs: Long?) : EkooAudioPlayer {
	private var listener: EkooAudioPlayer.Listener? = null

	override fun setListener(listener: EkooAudioPlayer.Listener?) {
		this.listener = listener
	}

	override fun load(url: String) {
		readyDurationMs?.let { listener?.onReady(it) }
	}

	override fun play() {
		listener?.onPlaying()
	}

	override fun pause() {
		listener?.onPaused()
	}

	override fun stop() = Unit
	override fun seek(toRatio: Float) = Unit
	override fun release() = Unit

	fun emitProgress(positionMs: Long, durationMs: Long) {
		listener?.onProgress(positionMs, durationMs)
	}
}

class ProductResponseParserTest {
	@Test
	fun `a missing product answered 200 with ERR_DB_MISSING is no product`() {
		assertNull(ProductResponseParser.parse("""{"type":"ERR_DB_MISSING","message":"error-message-not-found"}""", 200))
	}

	@Test
	fun `a legacy error body is no product`() {
		assertNull(ProductResponseParser.parse("""{"error":"not found"}""", 200))
		assertNull(ProductResponseParser.parse("""{"error":"not found"}""", 404))
	}

	@Test
	fun `a refused request with a legacy error body is a failure, not a missing product`() {
		assertFailsWith<EkooSdkError.Network> {
			ProductResponseParser.parse("""{"error":"unauthorized"}""", 401)
		}
	}

	@Test
	fun `a failed read is retried`() {
		assertFailsWith<ProductReadTransientException> {
			ProductResponseParser.parse("""{"type":"ERR_DB_READ","message":"error-message-read-error"}""", 200)
		}
		assertFailsWith<ProductReadTransientException> { ProductResponseParser.parse("oops", 502) }
	}

	@Test
	fun `another client error is not retried`() {
		assertFailsWith<EkooSdkError.Network> { ProductResponseParser.parse("<html>", 403) }
	}

	@Test
	fun `a review without audio is skipped, not the product, and a float duration is read`() {
		val product = ProductResponseParser.parse(
			"""
			{"id":"p1","reviews":[
				{"id":"r0","audio_url":null,"type":"review","is_active":true},
				{"id":"r1","audio_url":"/a.mp3","type":"review","is_active":true,"duration_ms":42500.5},
				{"audio_url":"/b.mp3"}
			]}
			""".trimIndent(),
			200
		)
		assertNotNull(product)
		assertEquals(listOf("r0", "r1"), product!!.reviews.map { it.id })
		assertEquals("", product.reviews[0].audioUrl)
		assertEquals(42500.5, product.reviews[1].durationMs!!, 0.0)
	}

	@Test
	fun `an experiment with the default audio selection all, or an unknown one, keeps the product readable`() {
		val product = ProductResponseParser.parse(
			"""
			{"id":"p1","reviews":[{"id":"r1","audio_url":"/a.mp3","type":"review","is_active":true}],
			 "experiment":{"id":"e1","variations":[
				{"id":"v1","position":1,"allocation":50,"widgetEnabled":true,"audioSelection":"all"},
				{"id":"v2","position":2,"allocation":50,"widgetEnabled":true,"audioSelection":"something-new"}]}}
			""".trimIndent(),
			200
		)!!
		assertEquals(listOf(null, null), product.experiment!!.variations.map { it.audioSelection })
		val resolved = WidgetResolver.resolve(product, null, "fr", 0.0).getOrThrow()
		assertEquals("r1", resolved.review.id)
		assertEquals("v1", resolved.variationId)
	}

	@Test
	fun `a null entry in a per-language map keeps the product readable`() {
		val product = ProductResponseParser.parse(
			"""
			{"id":"p1","reviews":[{"id":"r1","audio_url":"/a.mp3","type":"review","is_active":true}],
			 "experiment":{"id":"e1","variations":[{"id":"v1","position":1,"allocation":100,"widgetEnabled":true,
				"audioIdsByLocale":{"fr":"r1","en":null},"experimentAudiosByLocale":{"de":null}}]}}
			""".trimIndent(),
			200
		)!!
		assertEquals(mapOf("fr" to "r1"), product.experiment!!.variations.first().audioIdsByLocale)
		assertEquals(emptyMap<String, Any>(), product.experiment!!.variations.first().experimentAudiosByLocale)
	}

	@Test
	fun `reads progressBackground and experiment audio reviewer and duration`() {
		val product = ProductResponseParser.parse(
			"""
			{"id":"p1","reviews":[],
			 "config":{"standalone":{"appearances":{"progressBackground":"waveform"}}},
			 "experiment":{"id":"e1","variations":[{"id":"v1","position":1,"allocation":100,"widgetEnabled":true,
				"audioSelection":"specific","audioId":"x1",
				"experimentAudio":{"id":"x1","audioUrl":"/x.mp3","type":"review","durationMs":30000,
					"reviewer":{"id":"u1","fullName":"Jean Paul Martin","pictureUrl":"/p.png","description":"Chef"}}}]}}
			""".trimIndent(),
			200
		)!!
		assertEquals("waveform", product.config?.standalone?.appearances?.progressBackground)
		val audio = product.experiment!!.variations.first().experimentAudio!!
		assertEquals(30000.0, audio.durationMs!!, 0.0)
		assertEquals("Jean Paul Martin", audio.reviewer?.fullName)
	}
}

class WidgetV4ParityTest {
	private val review = ReviewDto(
		id = "rev_1",
		audioUrl = "/media/rev_1.mp3",
		name = "Avis",
		type = "review",
		locale = "fr",
		isActive = true,
		isDefault = true,
		user = ReviewUserDto(id = "u1", firstname = "Kevin", lastname = "Durand", imageUrl = "/k.png", description = "Chef de produit"),
		durationMs = 95_000.0
	)

	private fun makeModel(
		player: ParityAudioPlayer,
		onEvent: (EkooWidgetEvent) -> Unit = {},
		launch: (suspend () -> Unit) -> Unit
	): WidgetViewModel {
		EkooSdk.resetForTesting()
		EkooSdk.configure(baseUrl = "https://app.ekoo.co", websiteId = "website_123")
		return WidgetViewModel(
			productId = "sku-1",
			locale = "fr",
			variant = "default",
			options = EkooWidgetOptions(),
			onEvent = onEvent,
			productService = ParityProductService(ProductResponseDto(id = "prod_1", reviews = listOf(review))),
			statsService = ParityStatsService(),
			audioPlayerFactory = object : EkooAudioPlayerFactory {
				override fun create(): EkooAudioPlayer = player
			},
			randomPercentageProvider = { 0.0 },
			launchAsyncOverride = launch
		)
	}

	@Test
	fun `visible carries the public review, once even when shown again`() = runTest {
		val events = mutableListOf<EkooWidgetEvent>()
		val model = makeModel(ParityAudioPlayer(12_000L), onEvent = { events += it }, launch = { block -> launch { block() } })
		model.onAppear()
		model.onAppear()

		val visible = events.filter { it.type == EkooWidgetEventType.VISIBLE }
		assertEquals(1, visible.size)
		visible.forEach { event ->
			val publicReview = event.review!!
			assertEquals("rev_1", publicReview.id)
			assertEquals("/media/rev_1.mp3", publicReview.audioUrl)
			assertEquals("Kevin Durand", publicReview.reviewer.fullName)
			assertEquals("Chef de produit", publicReview.reviewer.description)
		}
	}

	@Test
	fun `shows the stored duration until the player has its own`() = runTest {
		val player = ParityAudioPlayer(readyDurationMs = null)
		val model = makeModel(player, launch = { block -> launch { block() } })
		model.onAppear()
		assertEquals("- 1:35", model.durationLabel.value)

		// The player is created on the first play
		model.play()
		player.emitProgress(positionMs = 5_000L, durationMs = 0L)
		assertEquals("- 1:30", model.durationLabel.value)

		player.emitProgress(positionMs = 5_000L, durationMs = 12_000L)
		assertEquals("- 0:07", model.durationLabel.value)
	}

	@Test
	fun `an experiment audio keeps its reviewer and duration`() {
		val variation = ExperimentVariationDto(
			id = "v1",
			position = 1,
			allocation = 100.0,
			widgetEnabled = true,
			audioSelection = AudioSelection.SPECIFIC,
			audioId = "x1",
			experimentAudio = ExperimentAudioDto(
				id = "x1",
				audioUrl = "/x.mp3",
				type = "review",
				durationMs = 30_000.0,
				reviewer = ExperimentReviewerDto(id = "u9", fullName = "Jean Paul Martin", pictureUrl = "/p.png", description = "Chef")
			)
		)
		val resolved = WidgetResolver.resolve(
			product = ProductResponseDto(
				id = "prod_1",
				reviews = listOf(review),
				experiment = ExperimentDto(id = "e1", variations = listOf(variation))
			),
			requestedReviewId = null,
			locale = "fr",
			randomPercentage = 0.0
		).getOrThrow()

		assertEquals("x1", resolved.review.id)
		assertEquals(30_000.0, resolved.review.durationMs!!, 0.0)
		assertEquals("Jean", resolved.review.user?.firstname)
		assertEquals("Paul Martin", resolved.review.user?.lastname)
		assertEquals("/p.png", resolved.review.user?.imageUrl)
	}

	@Test
	fun `a variation that keeps every audio still counts and merges its widget config over the base`() {
		fun variation(id: String, widgetConfigId: String?) = ExperimentVariationDto(
			id = id,
			position = 1,
			allocation = 100.0,
			widgetEnabled = true,
			widgetConfigId = widgetConfigId,
			config = WidgetRemoteConfigDto(theme = WidgetThemeConfigDto(backgroundOutside = "#222222"))
		)
		fun resolve(variation: ExperimentVariationDto) = WidgetResolver.resolve(
			product = ProductResponseDto(
				id = "prod_1",
				reviews = listOf(review),
				config = ProductConfigByTypeDto(
					standalone = WidgetRemoteConfigDto(
						theme = WidgetThemeConfigDto(backgroundOutside = "#111111", backgroundInside = "#333333"),
						appearances = WidgetAppearancesConfigDto(progressBackground = "on")
					)
				),
				experiment = ExperimentDto(id = "e1", variations = listOf(variation))
			),
			requestedReviewId = null,
			locale = "fr",
			randomPercentage = 0.0
		).getOrThrow()

		val merged = resolve(variation("v1", widgetConfigId = "cfg_2"))
		assertEquals("rev_1", merged.review.id)
		assertEquals("e1", merged.experimentId)
		assertEquals("v1", merged.variationId)
		assertEquals("#222222", merged.remoteConfig?.theme?.backgroundOutside)
		assertEquals("#333333", merged.remoteConfig?.theme?.backgroundInside)
		assertEquals("on", merged.remoteConfig?.appearances?.progressBackground)

		// No widget config named: the variation's config is not applied, like the web widget
		val unnamed = resolve(variation("v2", widgetConfigId = null))
		assertEquals("v2", unnamed.variationId)
		assertEquals("#111111", unnamed.remoteConfig?.theme?.backgroundOutside)
	}

	@Test
	fun `progressBackground turns the waveform on and CSS variables set its colors and height`() {
		val style = EkooStandaloneStyleContext.resolve(
			null,
			WidgetRemoteConfigDto(
				appearances = WidgetAppearancesConfigDto(progressBackground = "on"),
				css = ":host { --ekoo-progress-active: #112233; --ekoo-progress-inactive: #ffffff40; --ekoo-waveform-height: 16px; }"
			)
		)
		assertTrue(style.appearances.showsWaveform)
		assertEquals("#112233", style.cssOverrides.progressActive)
		assertEquals("#ffffff40", style.cssOverrides.progressInactive)
		assertEquals(16.0, style.cssOverrides.waveformHeight!!, 0.0)

		assertFalse(EkooStandaloneStyleContext.resolve(null, null).appearances.showsWaveform)
		assertFalse(
			EkooStandaloneStyleContext.resolve(
				null,
				WidgetRemoteConfigDto(appearances = WidgetAppearancesConfigDto(progressBackground = "  "))
			).appearances.showsWaveform
		)
	}
}

/** The widget's life in a real screen: on and off screen, in a lazy list, under another screen. */
class WidgetLifecycleTest {
	/** Held here: a registry keeps its owner weakly, and refuses a change once it is collected */
	private val lifecycleOwner = object : LifecycleOwner {
		override val lifecycle: Lifecycle get() = throw UnsupportedOperationException()
	}

	private val review = ReviewDto(
		id = "rev_1",
		audioUrl = "/media/rev_1.mp3",
		type = "review",
		isActive = true,
		isDefault = true,
		durationMs = 12_000.0
	)
	private val stats = ParityStatsService()
	private val events = mutableListOf<EkooWidgetEventType>()

	private fun makeModel(launch: (suspend () -> Unit) -> Unit): WidgetViewModel {
		EkooSdk.resetForTesting()
		EkooSdk.configure(baseUrl = "https://app.ekoo.co", websiteId = "website_123")
		return WidgetViewModel(
			productId = "sku-1",
			locale = "fr",
			variant = "default",
			options = EkooWidgetOptions(),
			onEvent = { events += it.type },
			productService = ParityProductService(ProductResponseDto(id = "prod_1", reviews = listOf(review))),
			statsService = stats,
			audioPlayerFactory = object : EkooAudioPlayerFactory {
				override fun create(): EkooAudioPlayer = ParityAudioPlayer(12_000L)
			},
			randomPercentageProvider = { 0.0 },
			launchAsyncOverride = launch
		)
	}

	@Test
	fun `seen waits for a tenth of the widget on screen, and is sent once`() = runTest {
		val model = makeModel { block -> launch { block() } }
		model.onAppear()
		testScheduler.advanceUntilIdle()
		assertEquals(listOf("printed"), stats.types)

		model.updateVisibility(0.05f)
		testScheduler.advanceUntilIdle()
		assertEquals(listOf("printed"), stats.types)

		model.updateVisibility(0.5f)
		model.updateVisibility(1f)
		testScheduler.advanceUntilIdle()
		assertEquals(listOf("printed", "seen"), stats.types)
	}

	@Test
	fun `seen is sent at load when the widget is already on screen`() = runTest {
		val model = makeModel { block -> launch { block() } }
		model.updateVisibility(1f)
		model.onAppear()
		testScheduler.advanceUntilIdle()
		assertEquals(listOf("printed", "seen"), stats.types)
	}

	@Test
	fun `scrolled away and back, the widget stays, keeps playing and is not counted again`() = runTest {
		val model = makeModel { block -> launch { block() } }
		model.onAppear()
		model.updateVisibility(1f)
		model.play()
		testScheduler.advanceUntilIdle()

		model.onDisappear()
		model.onAppear()
		model.updateVisibility(1f)
		testScheduler.advanceUntilIdle()

		assertEquals(EkooWidgetState.Playing, model.state.value)
		assertEquals(listOf(EkooWidgetEventType.VISIBLE, EkooWidgetEventType.PLAY_STARTED), events)
		assertEquals(listOf("printed", "seen", "played-0"), stats.types)
	}

	@Test
	fun `a stopped screen pauses and sends exit, started again a later exit is sent again`() = runTest {
		val model = makeModel { block -> launch { block() } }
		val registry = LifecycleRegistry.createUnsafe(lifecycleOwner)
		registry.currentState = Lifecycle.State.RESUMED
		model.followLifecycle(registry)
		model.onAppear()
		model.updateVisibility(1f)
		model.play()
		testScheduler.advanceUntilIdle()

		registry.currentState = Lifecycle.State.CREATED
		testScheduler.advanceUntilIdle()
		assertEquals(EkooWidgetState.Paused, model.state.value)
		assertEquals(listOf("printed", "seen", "played-0", "exit"), stats.types)

		registry.currentState = Lifecycle.State.RESUMED
		registry.currentState = Lifecycle.State.CREATED
		testScheduler.advanceUntilIdle()
		assertEquals(listOf("printed", "seen", "played-0", "exit", "exit"), stats.types)
	}

	@Test
	fun `a rotation is not a page change`() = runTest {
		val model = makeModel { block -> launch { block() } }
		val registry = LifecycleRegistry.createUnsafe(lifecycleOwner)
		registry.currentState = Lifecycle.State.RESUMED
		model.followLifecycle(registry) { true }
		model.onAppear()
		model.updateVisibility(1f)
		model.play()
		registry.currentState = Lifecycle.State.DESTROYED
		testScheduler.advanceUntilIdle()

		assertEquals(EkooWidgetState.Playing, model.state.value)
		assertEquals(listOf("printed", "seen", "played-0"), stats.types)
	}
}
