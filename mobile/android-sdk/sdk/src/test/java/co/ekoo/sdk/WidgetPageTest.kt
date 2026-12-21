package co.ekoo.sdk

import co.ekoo.sdk.model.WidgetRemoteConfigDto
import co.ekoo.sdk.model.ProductConfigByTypeDto
import co.ekoo.sdk.model.WidgetBehaviorConfigDto
import co.ekoo.sdk.audio.EkooAudioPlayer
import co.ekoo.sdk.audio.EkooAudioPlayerFactory
import co.ekoo.sdk.model.EkooPlayedMilestone
import co.ekoo.sdk.model.EkooWidgetEventType
import co.ekoo.sdk.model.EkooWidgetOptions
import co.ekoo.sdk.model.EkooWidgetState
import co.ekoo.sdk.model.ProductResponseDto
import co.ekoo.sdk.model.ReviewDto
import co.ekoo.sdk.network.EkooProductService
import co.ekoo.sdk.stats.EkooStatsService
import co.ekoo.sdk.stats.ExitStatsPayload
import co.ekoo.sdk.stats.WidgetPage
import co.ekoo.sdk.stats.WidgetStatsEnvelope
import co.ekoo.sdk.ui.WidgetViewModel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// Several widgets on one screen, counted like one web page (widget 4.0.0).

private class Probe : androidx.lifecycle.ViewModel() {
	var cleared = 0
	override fun onCleared() { cleared++ }
}

private class PageStatsService : EkooStatsService {
	val envelopes = mutableListOf<WidgetStatsEnvelope>()
	val types get() = envelopes.map { "${it.stats.type}:${it.productRef}" }

	override suspend fun sendStats(baseUrl: String, envelope: WidgetStatsEnvelope, apiKey: String?) {
		envelopes += envelope
	}
}

private class PageProductService(private val behavior: WidgetBehaviorConfigDto? = null) : EkooProductService {
	override suspend fun fetchProduct(
		baseUrl: String,
		websiteId: String,
		productId: String,
		locale: String,
		variant: String,
		apiKey: String?
	) = ProductResponseDto(
		id = "prod_$productId",
		reviews = listOf(
			ReviewDto(
				id = "rev_$productId",
				audioUrl = "/media/$productId.mp3",
				type = "review",
				isActive = true,
				isDefault = true,
				durationMs = 12_000.0
			)
		),
		config = behavior?.let { ProductConfigByTypeDto(standalone = WidgetRemoteConfigDto(behavior = it)) }
	)
}

private class PagePlayer(private val readyOnLoad: Boolean = true) : EkooAudioPlayer {
	private var listener: EkooAudioPlayer.Listener? = null
	private var prepared = false
	private var playWhenReady = false
	var isPlaying = false
	var isReleased = false
	val seeks = mutableListOf<Float>()

	override fun setListener(listener: EkooAudioPlayer.Listener?) {
		this.listener = listener
	}

	override fun load(url: String) {
		if (readyOnLoad) ready()
	}

	/** The file is read: a play asked meanwhile starts, like MediaPlayer's prepareAsync. */
	fun ready() {
		prepared = true
		listener?.onReady(12_000L)
		if (playWhenReady) play()
	}

	override fun play() {
		if (!prepared) {
			playWhenReady = true
			return
		}
		playWhenReady = false
		isPlaying = true
		listener?.onPlaying()
	}

	override fun pause() {
		if (!isPlaying) return
		isPlaying = false
		listener?.onPaused()
	}

	override fun stop() = Unit

	override fun seek(toRatio: Float) {
		seeks += toRatio
	}

	override fun release() {
		playWhenReady = false
		isPlaying = false
		isReleased = true
	}

	fun progress(positionMs: Long) {
		listener?.onProgress(positionMs, 12_000L)
	}
}

class WidgetPageTest {
	private val stats = PageStatsService()
	private val players = mutableListOf<Pair<String, PagePlayer>>()
	private var playersReadyOnLoad = true
	private var sessions = 0

	private fun TestScope.makeModel(
		productId: String,
		page: WidgetPage?,
		options: EkooWidgetOptions = EkooWidgetOptions(),
		behavior: WidgetBehaviorConfigDto? = null,
		sticky: Boolean = false
	): WidgetViewModel {
		EkooSdk.resetForTesting()
		EkooSdk.configure(
			baseUrl = "https://app.ekoo.co",
			websiteId = "website_123",
			sessionIdProvider = { "session_${++sessions}" }
		)
		return WidgetViewModel(
			productId = productId,
			locale = "fr",
			variant = "default",
			options = options,
			productService = PageProductService(behavior),
			statsService = stats,
			audioPlayerFactory = object : EkooAudioPlayerFactory {
				override fun create(): EkooAudioPlayer = PagePlayer(playersReadyOnLoad).also { players += productId to it }
			},
			randomPercentageProvider = { 0.0 },
			launchAsyncOverride = { block -> launch { block() } },
			sharedPage = page,
			isSticky = sticky
		)
	}

	private fun player(productId: String) = players.last { it.first == productId }.second

	@Test
	fun `widgets of one screen share its session, make a list and send one exit`() = runTest {
		val page = WidgetPage()
		val first = makeModel("sku-1", page)
		val second = makeModel("sku-2", page)
		first.onAppear()
		second.onAppear()
		first.updateVisibility(1f)
		second.updateVisibility(1f)
		testScheduler.advanceUntilIdle()

		first.pageLeft()
		second.pageLeft()
		testScheduler.advanceUntilIdle()

		assertEquals(
			listOf("printed:sku-1", "printed:sku-2", "seen:sku-1", "seen:sku-2", "exit:sku-1"),
			stats.types
		)
		assertEquals(setOf("session_1"), stats.envelopes.map { it.sessionId }.toSet())
		// The first widget is printed before the second loads: only `listPage` flags it a list that early
		assertEquals(listOf(false, true, true, true, true), stats.envelopes.map { it.isList })
	}

	@Test
	fun `a product shown twice on a page is printed and seen once`() = runTest {
		val page = WidgetPage()
		val first = makeModel("sku-1", page)
		val again = makeModel("sku-1", page)
		first.onAppear()
		again.onAppear()
		first.updateVisibility(1f)
		again.updateVisibility(1f)
		testScheduler.advanceUntilIdle()

		assertEquals(listOf("printed:sku-1", "seen:sku-1"), stats.types)
	}

	@Test
	fun `a sticky bubble and an in-page widget of one product are not a list`() = runTest {
		val page = WidgetPage()
		val inPage = makeModel("sku-1", page)
		val bubble = makeModel("sku-1", page, sticky = true)
		inPage.onAppear()
		bubble.onAppear()
		inPage.updateVisibility(1f)
		bubble.updateVisibility(1f)
		testScheduler.advanceUntilIdle()

		assertEquals(listOf("printed:sku-1", "printed:sku-1", "seen:sku-1", "seen:sku-1"), stats.types.sorted())
		// One widget of each mode, like the web's
		assertTrue(stats.envelopes.none { it.isList })
	}

	@Test
	fun `one widget alone is not a list, unless flagged as one`() = runTest {
		val alone = makeModel("sku-1", WidgetPage())
		alone.onAppear()
		val flagged = makeModel("sku-2", WidgetPage(), EkooWidgetOptions(listPage = true))
		flagged.onAppear()
		testScheduler.advanceUntilIdle()

		assertEquals(listOf(false, true), stats.envelopes.map { it.isList })
	}

	@Test
	fun `playing a widget pauses the one playing, which gives back its player and resumes where it was`() = runTest {
		val page = WidgetPage()
		val first = makeModel("sku-1", page)
		val second = makeModel("sku-2", page)
		first.onAppear()
		second.onAppear()
		testScheduler.advanceUntilIdle()
		assertTrue("no player before a play", players.isEmpty())

		first.play()
		player("sku-1").progress(6_000L)
		second.play()
		testScheduler.advanceUntilIdle()

		assertEquals(EkooWidgetState.Paused, first.state.value)
		assertEquals(EkooWidgetState.Playing, second.state.value)
		assertTrue(player("sku-1").isReleased)

		first.play()
		assertEquals(listOf(0.5f), player("sku-1").seeks)
		assertEquals(EkooWidgetState.Playing, first.state.value)
		assertEquals(EkooWidgetState.Paused, second.state.value)
	}

	@Test
	fun `scrolled away idle, a widget gives back its player, playing keeps it`() = runTest {
		val idle = makeModel("sku-1", WidgetPage())
		idle.onAppear()
		idle.play()
		player("sku-1").pause()
		idle.stop()
		val playing = makeModel("sku-2", WidgetPage())
		playing.onAppear()
		playing.play()

		idle.onDisappear()
		playing.onDisappear()

		assertTrue(player("sku-1").isReleased)
		assertFalse(player("sku-2").isReleased)
		assertEquals(EkooWidgetState.Playing, playing.state.value)
	}

	@Test
	fun `a widget removed stops, and the last one removed ends the page with its exit`() = runTest {
		val page = WidgetPage()
		val first = makeModel("sku-1", page)
		val second = makeModel("sku-2", page)
		first.onAppear()
		second.onAppear()
		first.play()
		testScheduler.advanceUntilIdle()

		first.retire()
		testScheduler.advanceUntilIdle()
		assertEquals(EkooWidgetState.Paused, first.state.value)
		assertTrue(player("sku-1").isReleased)
		assertEquals(listOf("printed:sku-1", "printed:sku-2", "played-0:sku-1"), stats.types)

		second.retire()
		testScheduler.advanceUntilIdle()
		assertEquals("exit:sku-2", stats.types.last())
		assertEquals(1, stats.types.count { it.startsWith("exit") })

		// The widgets shown next start a new page
		val next = makeModel("sku-1", page)
		next.onAppear()
		testScheduler.advanceUntilIdle()
		assertEquals("printed:sku-1", stats.types.last())
		assertEquals("session_2", stats.envelopes.last().sessionId)
	}

	@Test
	fun `the first widget resolved sends the page's exit, still a list once the others left`() = runTest {
		val page = WidgetPage()
		val first = makeModel("sku-1", page)
		val second = makeModel("sku-2", page)
		second.onAppear()
		first.onAppear()
		first.retire()
		testScheduler.advanceUntilIdle()

		second.pageLeft()
		testScheduler.advanceUntilIdle()
		val exit = stats.envelopes.last()
		assertEquals("exit:sku-2", stats.types.last())
		assertTrue(exit.isList)
	}

	@Test
	fun `removed before the page is left, the widget that would send its exit still does it, with its listen`() = runTest {
		val page = WidgetPage()
		val first = makeModel("sku-1", page)
		val loading = makeModel("sku-2", page)
		first.onAppear()
		first.emitMilestone(EkooPlayedMilestone.PLAYED_50)
		testScheduler.advanceUntilIdle()

		first.retire()
		testScheduler.advanceUntilIdle()
		assertFalse(stats.types.any { it.startsWith("exit") })

		loading.pageLeft()
		testScheduler.advanceUntilIdle()
		val exit = stats.envelopes.single { it.stats.type == "exit" }
		assertEquals("sku-1", exit.productRef)
		assertEquals(50, (exit.stats as ExitStatsPayload).listeningMilestone)
	}

	@Test
	fun `on screen a widget prepares its audio, and keeps it when another one plays`() = runTest {
		val page = WidgetPage()
		val shown = makeModel("sku-1", page)
		val other = makeModel("sku-2", page)
		shown.onAppear()
		other.onAppear()
		assertTrue(players.isEmpty())

		shown.updateVisibility(1f)
		assertEquals(listOf("sku-1"), players.map { it.first })

		shown.play()
		other.play()
		assertEquals(EkooWidgetState.Paused, shown.state.value)
		assertFalse(player("sku-1").isReleased)
	}

	@Test
	fun `a page started again counts its time from its first widget`() = runTest {
		var now = 0L
		val page = WidgetPage { now }
		val first = makeModel("sku-1", page)
		first.onAppear()
		now = 10_000L
		first.retire()
		testScheduler.advanceUntilIdle()

		now = 14_000L
		val next = makeModel("sku-2", page)
		next.onAppear()
		now = 20_000L
		next.pageLeft()
		testScheduler.advanceUntilIdle()

		val times = stats.envelopes.filter { it.stats.type == "exit" }.map { (it.stats as ExitStatsPayload).timeOnPage }
		assertEquals(listOf(10, 6), times)
	}

	@Test
	fun `a start still preparing is called off when another widget plays`() = runTest {
		playersReadyOnLoad = false
		val page = WidgetPage()
		val first = makeModel("sku-1", page)
		val second = makeModel("sku-2", page)
		first.onAppear()
		second.onAppear()

		first.play()
		val firstPlayer = player("sku-1")
		second.play()
		player("sku-2").ready()
		firstPlayer.ready()

		assertFalse(firstPlayer.isPlaying)
		assertTrue(firstPlayer.isReleased)
		assertEquals(EkooWidgetState.Playing, second.state.value)
	}

	@Test
	fun `autoplay does not start on a page left while the audio was preparing`() = runTest {
		playersReadyOnLoad = false
		val widget = makeModel("sku-1", WidgetPage(), EkooWidgetOptions(autoplay = true))
		widget.onAppear()
		widget.pageLeft()
		player("sku-1").ready()

		assertFalse(player("sku-1").isPlaying)
	}

	@Test
	fun `a view leaving does not cancel its load, and shown again it waits for the same load`() = runTest {
		val gate = kotlinx.coroutines.CompletableDeferred<Unit>()
		var calls = 0
		EkooSdk.resetForTesting()
		EkooSdk.configure(baseUrl = "https://app.ekoo.co", websiteId = "website_123")
		val widget = WidgetViewModel(
			productId = "sku-1",
			locale = "fr",
			variant = "default",
			options = EkooWidgetOptions(),
			productService = object : EkooProductService {
				override suspend fun fetchProduct(
					baseUrl: String, websiteId: String, productId: String, locale: String, variant: String, apiKey: String?
				): ProductResponseDto? {
					calls++
					gate.await()
					return PageProductService().fetchProduct(baseUrl, websiteId, productId, locale, variant, apiKey)
				}
			},
			statsService = stats,
			launchAsyncOverride = { block -> launch { block() } },
			sharedPage = null
		)

		val firstView = launch { widget.onAppear() }
		testScheduler.advanceUntilIdle()
		firstView.cancel()
		val secondView = launch { widget.onAppear() }
		testScheduler.advanceUntilIdle()
		gate.complete(Unit)
		secondView.join()

		assertTrue(widget.state.value is EkooWidgetState.Visible)
		assertEquals(1, calls)
	}

	@Test
	fun `a screen forgets a widget gone for good, and closes those it still has`() {
		val factory = object : androidx.lifecycle.ViewModelProvider.Factory {
			@Suppress("UNCHECKED_CAST")
			override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T = Probe() as T
		}
		val holder = co.ekoo.sdk.ui.WidgetPageHolder()
		fun model(key: String) = androidx.lifecycle.ViewModelProvider(holder.owner(key), factory)[Probe::class.java]
		val kept = model("a")
		val gone = model("b")
		assertTrue(model("a") === kept)
		holder.forget("b")
		assertFalse(model("b") === gone)
		holder.onCleared()
		assertEquals(1, kept.cleared)
		assertEquals(0, gone.cleared)
	}

	@Test
	fun `a widget gone for good tells its screen, one scrolled away does not`() = runTest {
		val widget = makeModel("sku-1", WidgetPage())
		var told = 0
		widget.onRetired = { told++ }
		widget.onAppear()
		widget.onDisappear()
		assertEquals(0, told)
		widget.retire()
		widget.retire()
		assertEquals(1, told)
	}

	/** A product read that fails [failures] times, with [error], before it answers. */
	private class FailingProductService(var failures: Int, private val error: () -> Exception) : EkooProductService {
		var calls = 0

		override suspend fun fetchProduct(
			baseUrl: String, websiteId: String, productId: String, locale: String, variant: String, apiKey: String?
		): ProductResponseDto? {
			calls++
			if (failures-- > 0) throw error()
			return PageProductService().fetchProduct(baseUrl, websiteId, productId, locale, variant, apiKey)
		}
	}

	private fun TestScope.failingModel(service: EkooProductService, events: MutableList<EkooWidgetEventType>): WidgetViewModel {
		EkooSdk.resetForTesting()
		EkooSdk.configure(baseUrl = "https://app.ekoo.co", websiteId = "website_123")
		return WidgetViewModel(
			productId = "sku-1",
			locale = "fr",
			variant = "default",
			options = EkooWidgetOptions(),
			onEvent = { events += it.type },
			productService = service,
			statsService = stats,
			launchAsyncOverride = { block -> launch { block() } },
			sharedPage = null
		)
	}

	@Test
	fun `opened offline, the widget loads by itself once the network is back, its error told once`() = runTest {
		val service = FailingProductService(failures = 2) { java.io.IOException("offline") }
		val events = mutableListOf<EkooWidgetEventType>()
		val widget = failingModel(service, events)
		widget.onAppear()
		assertEquals(EkooWidgetState.Hidden("loadError"), widget.state.value)
		testScheduler.advanceUntilIdle()
		assertTrue(widget.state.value is EkooWidgetState.Visible)
		assertEquals(3, service.calls)
		assertEquals(listOf(EkooWidgetEventType.ERROR, EkooWidgetEventType.VISIBLE), events)
	}

	@Test
	fun `offline for good, the retries end, and the widget shown again loads once more`() = runTest {
		val service = FailingProductService(failures = 3) { java.io.IOException("offline") }
		val widget = failingModel(service, mutableListOf())
		widget.onAppear()
		testScheduler.advanceUntilIdle()
		assertEquals(3, service.calls)
		assertEquals(EkooWidgetState.Hidden("loadError"), widget.state.value)
		widget.onAppear()
		assertTrue(widget.state.value is EkooWidgetState.Visible)
	}

	@Test
	fun `a definitive error is not asked again, nor a widget gone meanwhile`() = runTest {
		val refused = FailingProductService(failures = 1) { EkooSdkError.Network("HTTP 403") }
		failingModel(refused, mutableListOf()).onAppear()
		testScheduler.advanceUntilIdle()
		assertEquals(1, refused.calls)

		val offline = FailingProductService(failures = 1) { java.io.IOException("offline") }
		val gone = failingModel(offline, mutableListOf())
		gone.onAppear()
		gone.retire()
		testScheduler.advanceUntilIdle()
		assertEquals(1, offline.calls)
	}

	@Test
	fun `a view slot reused for another product retires the widget it showed`() = runTest {
		val page = WidgetPage()
		val before = makeModel("sku-1", page)
		before.onAppear()
		before.occupy("slot-3")
		before.onDisappear()
		val after = makeModel("sku-2", page)
		after.occupy("slot-3")
		after.onAppear()
		testScheduler.advanceUntilIdle()

		after.pageLeft()
		testScheduler.advanceUntilIdle()
		val exit = stats.envelopes.last()
		assertEquals("exit:sku-2", stats.types.last())
		assertFalse("the removed product no longer makes a list", exit.isList)
	}

	@Test
	fun `a paused widget sought then given back resumes at the sought position`() = runTest {
		val widget = makeModel("sku-1", WidgetPage())
		widget.onAppear()
		widget.play()
		player("sku-1").progress(3_000L)
		widget.pause()
		widget.seek(0.75f)
		widget.onDisappear()
		assertTrue(player("sku-1").isReleased)

		widget.play()
		assertEquals(listOf(0.75f), player("sku-1").seeks)
	}

	@Test
	fun `a page left without a listen reports -1, like the web`() = runTest {
		val widget = makeModel("sku-1", WidgetPage())
		widget.onAppear()
		widget.pageLeft()
		testScheduler.advanceUntilIdle()

		assertEquals(-1, (stats.envelopes.last().stats as ExitStatsPayload).listeningMilestone)
	}

	@Test
	fun `listened to 90 percent counts as listened to the end, like the web`() = runTest {
		val widget = makeModel("sku-1", WidgetPage())
		widget.onAppear()
		widget.play()
		player("sku-1").progress(10_800L)
		testScheduler.advanceUntilIdle()

		assertTrue("played-100:sku-1" in stats.types)
	}

	@Test
	fun `a widget removed while loading shows and sends nothing`() = runTest {
		val gate = kotlinx.coroutines.CompletableDeferred<Unit>()
		EkooSdk.resetForTesting()
		EkooSdk.configure(baseUrl = "https://app.ekoo.co", websiteId = "website_123")
		val widget = WidgetViewModel(
			productId = "sku-1",
			locale = "fr",
			variant = "default",
			options = EkooWidgetOptions(autoplay = true),
			productService = object : EkooProductService {
				override suspend fun fetchProduct(
					baseUrl: String, websiteId: String, productId: String, locale: String, variant: String, apiKey: String?
				): ProductResponseDto? {
					gate.await()
					return PageProductService().fetchProduct(baseUrl, websiteId, productId, locale, variant, apiKey)
				}
			},
			statsService = stats,
			audioPlayerFactory = object : EkooAudioPlayerFactory {
				override fun create(): EkooAudioPlayer = PagePlayer().also { players += "sku-1" to it }
			},
			launchAsyncOverride = { block -> launch { block() } },
			sharedPage = null
		)

		launch { widget.onAppear() }
		testScheduler.advanceUntilIdle()
		widget.retire()
		gate.complete(Unit)
		testScheduler.advanceUntilIdle()

		assertEquals(EkooWidgetState.Idle, widget.state.value)
		assertTrue(stats.types.isEmpty())
		assertTrue(players.isEmpty())
	}

	@Test
	fun `a widget resolved after its page was left sends the exit when it goes`() = runTest {
		val gate = kotlinx.coroutines.CompletableDeferred<Unit>()
		EkooSdk.resetForTesting()
		EkooSdk.configure(baseUrl = "https://app.ekoo.co", websiteId = "website_123")
		val widget = WidgetViewModel(
			productId = "sku-1",
			locale = "fr",
			variant = "default",
			options = EkooWidgetOptions(),
			productService = object : EkooProductService {
				override suspend fun fetchProduct(
					baseUrl: String, websiteId: String, productId: String, locale: String, variant: String, apiKey: String?
				): ProductResponseDto? {
					gate.await()
					return PageProductService().fetchProduct(baseUrl, websiteId, productId, locale, variant, apiKey)
				}
			},
			statsService = stats,
			audioPlayerFactory = object : EkooAudioPlayerFactory {
				override fun create(): EkooAudioPlayer = PagePlayer().also { players += "sku-1" to it }
			},
			launchAsyncOverride = { block -> launch { block() } },
			sharedPage = null
		)

		launch { widget.onAppear() }
		testScheduler.advanceUntilIdle()
		widget.pageLeft()
		gate.complete(Unit)
		testScheduler.advanceUntilIdle()
		widget.retire()
		testScheduler.advanceUntilIdle()

		assertEquals(1, stats.types.count { it == "exit:sku-1" })
	}

	@Test
	fun `without preloadAudio the audio is read only on play, and does not autoplay, like the web`() = runTest {
		val widget = makeModel(
			"sku-1",
			WidgetPage(),
			EkooWidgetOptions(autoplay = true),
			WidgetBehaviorConfigDto(preloadAudio = false)
		)
		widget.onAppear()
		widget.updateVisibility(1f)
		testScheduler.advanceUntilIdle()
		assertTrue(players.isEmpty())

		widget.play()
		assertEquals(1, players.size)
		assertEquals(EkooWidgetState.Playing, widget.state.value)
	}

	@Test
	fun `a closed screen sends its exit once`() = runTest {
		val page = WidgetPage()
		val widget = makeModel("sku-1", page)
		widget.onAppear()
		testScheduler.advanceUntilIdle()

		page.close()?.invoke()
		widget.retire()
		testScheduler.advanceUntilIdle()

		assertEquals(listOf("printed:sku-1", "exit:sku-1"), stats.types)
	}
}
