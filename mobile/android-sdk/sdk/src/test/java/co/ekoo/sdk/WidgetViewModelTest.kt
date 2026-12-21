package co.ekoo.sdk

import co.ekoo.sdk.EkooWidgetVersion
import co.ekoo.sdk.audio.EkooAudioPlayer
import co.ekoo.sdk.audio.EkooAudioPlayerFactory
import co.ekoo.sdk.model.EkooWidgetEventType
import co.ekoo.sdk.model.EkooWidgetOptions
import co.ekoo.sdk.model.EkooWidgetState
import co.ekoo.sdk.model.ProductResponseDto
import co.ekoo.sdk.model.ReviewDto
import co.ekoo.sdk.network.EkooProductService
import co.ekoo.sdk.stats.EkooStatsService
import co.ekoo.sdk.stats.WidgetStatsEnvelope
import co.ekoo.sdk.ui.WidgetViewModel
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlinx.coroutines.launch
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private class MockProductService(
	private val result: ProductResponseDto?
) : EkooProductService {
	override suspend fun fetchProduct(
		baseUrl: String,
		websiteId: String,
		productId: String,
		locale: String,
		variant: String,
		apiKey: String?
	): ProductResponseDto? = result
}

private class MockStatsService : EkooStatsService {
	val envelopes = mutableListOf<WidgetStatsEnvelope>()

	override suspend fun sendStats(baseUrl: String, envelope: WidgetStatsEnvelope, apiKey: String?) {
		envelopes += envelope
	}
}

private class FakeAudioPlayer : EkooAudioPlayer {
	private var listener: EkooAudioPlayer.Listener? = null
	var loadedUrl: String? = null

	override fun setListener(listener: EkooAudioPlayer.Listener?) {
		this.listener = listener
	}

	override fun load(url: String) {
		loadedUrl = url
		listener?.onReady(12_000L)
	}

	override fun play() {
		listener?.onPlaying()
	}

	override fun pause() {
		listener?.onPaused()
	}

	override fun stop() {
		listener?.onStopped()
	}

	override fun seek(toRatio: Float) = Unit

	override fun release() = Unit

	fun emitProgress(positionMs: Long, durationMs: Long) {
		listener?.onProgress(positionMs, durationMs)
	}

	fun emitCompleted() {
		listener?.onCompleted()
	}
}

private class FakeAudioPlayerFactory(
	val player: FakeAudioPlayer = FakeAudioPlayer()
) : EkooAudioPlayerFactory {
	override fun create(): EkooAudioPlayer = player
}

class WidgetViewModelTest {
	@Test
	fun `configure stores sdk configuration`() {
		EkooSdk.resetForTesting()
		EkooSdk.configure(
			baseUrl = "https://app.ekoo.co",
			websiteId = "website_123"
		)

		assertEquals("website_123", EkooSdk.requireConfiguration().websiteId)
		assertEquals(EkooEnvironment.Production, EkooSdk.requireConfiguration().environment)
	}

	@Test
	fun `configure on an environment - production by default, preproduction, a server of one's own`() {
		EkooSdk.resetForTesting()
		assertEquals(null, EkooSdk.environment)
		EkooSdk.configure(websiteId = "website_123")
		assertEquals(EkooEnvironment.Production, EkooSdk.environment)
		assertEquals("https://app.ekoo.co", EkooSdk.requireConfiguration().baseUrl)
		EkooSdk.configure(EkooEnvironment.Preproduction, websiteId = "website_123")
		assertEquals("https://app.ekoo.dev", EkooSdk.requireConfiguration().baseUrl)
		assertEquals(EkooEnvironment.Preproduction, EkooSdk.requireConfiguration().environment)
		assertEquals(EkooEnvironment.Preproduction, EkooSdk.environment)
		EkooSdk.configure(EkooEnvironment.Custom("http://localhost:8789"), websiteId = "website_123")
		assertEquals("http://localhost:8789", EkooSdk.requireConfiguration().baseUrl)
		assertEquals(EkooEnvironment.Custom("http://localhost:8789"), EkooSdk.requireConfiguration().environment)
		assertEquals(EkooEnvironment.Preproduction, EkooEnvironment.of("https://app.ekoo.dev/"))
	}

	@Test
	fun `view model rejects blank product id`() {
		assertFailsWith<EkooSdkError.InvalidProductId> {
			WidgetViewModel(
				productId = "  ",
				locale = "fr",
				variant = "default",
				options = EkooWidgetOptions(),
				statsService = MockStatsService()
			)
		}
	}

	@Test
	@OptIn(ExperimentalCoroutinesApi::class)
	fun `widget 5 - a listen opens the options, a pause or the end closes them, closed by hand a listen keeps them shut`() = runTest {
		EkooSdk.resetForTesting()
		EkooSdk.configure(baseUrl = "https://app.ekoo.co", websiteId = "website_123", widgetVersion = EkooWidgetVersion.V5)
		val factory = FakeAudioPlayerFactory()
		val viewModel = WidgetViewModel(
			productId = "sku-123",
			locale = "fr",
			variant = "default",
			options = EkooWidgetOptions(),
			productService = MockProductService(
				result = ProductResponseDto(
					id = "prod_internal_123",
					reviews = listOf(
						ReviewDto(id = "rev", audioUrl = "/a.mp3", name = "Avis", type = "review", locale = "fr", isActive = true, isDefault = true)
					)
				)
			),
			statsService = MockStatsService(),
			audioPlayerFactory = factory,
			randomPercentageProvider = { 0.0 },
			clock = { 1_741_600_000_000L },
			launchAsyncOverride = { block -> launch { block() } }
		)
		viewModel.onAppear()
		viewModel.updateVisibility(1f)
		advanceUntilIdle()
		assertFalse(viewModel.isMoreOpen.value)
		viewModel.play()
		assertTrue(viewModel.isMoreOpen.value)
		viewModel.pause()
		assertFalse(viewModel.isMoreOpen.value)
		viewModel.play()
		assertTrue(viewModel.isMoreOpen.value)
		factory.player.emitCompleted()
		assertFalse(viewModel.isMoreOpen.value)
		viewModel.play()
		viewModel.toggleMore()
		assertFalse(viewModel.isMoreOpen.value)
		viewModel.pause()
		viewModel.play()
		assertFalse(viewModel.isMoreOpen.value)
		// A touch elsewhere closes them as by hand; the chevron touch that did it does not open them again
		viewModel.toggleMore()
		assertTrue(viewModel.isMoreOpen.value)
		viewModel.closeMore()
		viewModel.toggleMore()
		assertFalse(viewModel.isMoreOpen.value)
		viewModel.pause()
		viewModel.play()
		assertFalse(viewModel.isMoreOpen.value)
		viewModel.pageLeft()
		advanceUntilIdle()
	}

	@Test
	@OptIn(ExperimentalCoroutinesApi::class)
	fun `view model loads product and emits lifecycle events`() = runTest {
		EkooSdk.resetForTesting()
		EkooSdk.configure(
			baseUrl = "https://app.ekoo.co",
			websiteId = "website_123"
		)

		val emittedTypes = mutableListOf<EkooWidgetEventType>()
		val statsService = MockStatsService()
		val audioPlayerFactory = FakeAudioPlayerFactory()
		val viewModel = WidgetViewModel(
			productId = "sku-123",
			locale = "fr",
			variant = "default",
			options = EkooWidgetOptions(),
			onEvent = { emittedTypes += it.type },
			productService = MockProductService(
				result = ProductResponseDto(
					id = "prod_internal_123",
					reviews = listOf(
						ReviewDto(
							id = "rev_default_fr",
							audioUrl = "/media/reviews/rev_default_fr.mp3",
							name = "Avis FR principal",
							type = "review",
							locale = "fr",
							isActive = true,
							isDefault = true,
							transcript = "Transcript"
						)
					)
				)
			),
			statsService = statsService,
			audioPlayerFactory = audioPlayerFactory,
			randomPercentageProvider = { 0.0 },
			clock = { 1_741_600_000_000L },
			launchAsyncOverride = { block -> launch { block() } }
		)

		viewModel.onAppear()
		viewModel.updateVisibility(1f)
		assertEquals(
			"https://app.ekoo.co/media/reviews/rev_default_fr.mp3",
			audioPlayerFactory.player.loadedUrl
		)
		viewModel.play()
		audioPlayerFactory.player.emitProgress(positionMs = 3_000L, durationMs = 20_000L)
		audioPlayerFactory.player.emitProgress(positionMs = 3_500L, durationMs = 20_000L)
		viewModel.pause()
		viewModel.play()
		audioPlayerFactory.player.emitProgress(positionMs = 10_000L, durationMs = 20_000L)
		viewModel.openTranscript()
		audioPlayerFactory.player.emitCompleted()
		viewModel.pageLeft()
		advanceUntilIdle()

		assertEquals("prod_internal_123", viewModel.productInternalId)
		assertEquals("rev_default_fr", viewModel.reviewId)
		assertEquals(EkooWidgetState.Stopped, viewModel.state.value)
			assertEquals(
				listOf(
					EkooWidgetEventType.VISIBLE,
					EkooWidgetEventType.PLAY_STARTED,
					EkooWidgetEventType.PLAY_MILESTONE,
					EkooWidgetEventType.PLAY_PAUSED,
					EkooWidgetEventType.PLAY_STARTED,
					// From 17% to 50%: played-25 then played-50
					EkooWidgetEventType.PLAY_MILESTONE,
					EkooWidgetEventType.PLAY_MILESTONE,
					EkooWidgetEventType.TRANSCRIPT_OPENED,
					// At the end: played-75 then played-100
					EkooWidgetEventType.PLAY_MILESTONE,
					EkooWidgetEventType.PLAY_MILESTONE,
					EkooWidgetEventType.PLAY_STOPPED
				),
				emittedTypes
			)
		assertEquals(
			listOf("printed", "seen", "played-0", "played-3-seconds", "played-25", "played-50", "played-75", "played-100", "exit"),
			statsService.envelopes.map { it.stats.type }
		)
		assertEquals("prod_internal_123", statsService.envelopes.first().productId)
		assertEquals("rev_default_fr", statsService.envelopes.first().audioId)
	}
}
