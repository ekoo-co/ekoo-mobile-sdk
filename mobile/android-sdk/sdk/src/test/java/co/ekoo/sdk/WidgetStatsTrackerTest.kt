package co.ekoo.sdk

import co.ekoo.sdk.model.EkooPlayedMilestone
import co.ekoo.sdk.model.ResolvedWidgetData
import co.ekoo.sdk.model.ReviewDto
import co.ekoo.sdk.stats.EkooStatsService
import co.ekoo.sdk.stats.ExitStatsPayload
import co.ekoo.sdk.stats.PrintedStatsPayload
import co.ekoo.sdk.stats.WidgetStatsEnvelope
import co.ekoo.sdk.stats.toJson
import co.ekoo.sdk.stats.WidgetStatsTracker
import kotlinx.coroutines.test.runTest
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private class FakeStatsService : EkooStatsService {
	val received = mutableListOf<WidgetStatsEnvelope>()

	override suspend fun sendStats(baseUrl: String, envelope: WidgetStatsEnvelope, apiKey: String?) {
		received += envelope
	}
}

class WidgetStatsTrackerTest {

	private val testConfiguration = EkooSdkConfiguration(
		baseUrl = "https://app.ekoo.co",
		websiteId = "website_test",
		apiKey = "test-api-key",
		sessionIdProvider = { "session_fixed" }
	)

	private fun makeReview(id: String = "rev_1") = ReviewDto(
		id = id,
		audioUrl = "https://example.com/$id.mp3",
		name = "Test Review",
		type = "review",
		locale = "fr",
		isActive = true,
		isDefault = true
	)

	private fun makeResolvedData(
		reviewId: String = "rev_1",
		allReviewIds: List<String> = listOf("rev_1")
	) = ResolvedWidgetData(
		productInternalId = "prod_internal_1",
		productName = "Test Product",
		review = makeReview(reviewId),
		allReviews = allReviewIds.map { makeReview(it) },
		audioType = "review"
	)

	private fun makeTracker(
		statsService: FakeStatsService,
		deviceType: String = "mobile",
		clock: () -> Long = { 1_000_000L },
		widgetType: String = "standalone",
		page: co.ekoo.sdk.stats.WidgetPage = co.ekoo.sdk.stats.WidgetPage(clock),
		appIdentifier: String = ""
	) = WidgetStatsTracker(
		configuration = testConfiguration,
		statsService = statsService,
		widgetId = "widget_test",
		productRef = "sku-123",
		locale = "fr",
		variant = "default",
		deviceType = deviceType,
		clock = clock,
		page = page,
		widgetType = widgetType,
		appIdentifier = appIdentifier
	)

	@Test
	fun `a sticky bubble and an in-page widget of one product on a page each send their own printed and seen`() = runTest {
		val statsService = FakeStatsService()
		val page = co.ekoo.sdk.stats.WidgetPage { 1_000_000L }
		val inPage = makeTracker(statsService, page = page)
		val bubble = makeTracker(statsService, widgetType = "sticky", page = page)
		inPage.onResolved(makeResolvedData())
		bubble.onResolved(makeResolvedData())
		inPage.onVisible()
		bubble.onVisible()
		val sent = statsService.received.map { "${it.stats.type}:${it.stats.widget}" }.sorted()
		assertEquals(listOf("printed:standalone", "printed:sticky", "seen:standalone", "seen:sticky"), sent)
		// Twice the same widget type: once
		val again = makeTracker(statsService, page = page)
		again.onResolved(makeResolvedData())
		assertEquals(4, statsService.received.size)
	}

	@Test
	fun `the stats name the app as their source, android and its package name`() = runTest {
		val statsService = FakeStatsService()
		val tracker = makeTracker(statsService, appIdentifier = "fr.example.app")
		tracker.onResolved(makeResolvedData())
		tracker.onVisible()
		assertEquals(listOf("android:fr.example.app", "android:fr.example.app"), statsService.received.map { it.source })
		assertEquals(listOf("android:fr.example.app", "android:fr.example.app"), statsService.received.map { it.stats.source })
		assertEquals("android", co.ekoo.sdk.stats.source("android", ""))
	}

	@Test
	fun `the sticky bubble's stats name the sticky widget`() = runTest {
		val statsService = FakeStatsService()
		val tracker = makeTracker(statsService, widgetType = "sticky")
		tracker.onResolved(makeResolvedData())
		tracker.onVisible()
		assertEquals(listOf("sticky", "sticky"), statsService.received.map { it.stats.widget })
		val plain = FakeStatsService()
		makeTracker(plain).onResolved(makeResolvedData())
		assertEquals("standalone", plain.received.single().stats.widget)
	}

	// 1. onResolved puis onVisible → envoie printed puis seen
	@Test
	fun `onResolved then onVisible sends printed then seen`() = runTest {
		val statsService = FakeStatsService()
		val tracker = makeTracker(statsService)
		val resolved = makeResolvedData()

		tracker.onResolved(resolved)
		tracker.onVisible()

		assertEquals(2, statsService.received.size)
		assertEquals("printed", statsService.received[0].stats.type)
		assertEquals("seen", statsService.received[1].stats.type)
	}

	// 2. onResolved appelé 2 fois → printed envoyé une seule fois
	@Test
	fun `onResolved called twice sends printed only once`() = runTest {
		val statsService = FakeStatsService()
		val tracker = makeTracker(statsService)
		val resolved = makeResolvedData()

		tracker.onResolved(resolved)
		tracker.onResolved(resolved)

		assertEquals(1, statsService.received.size)
		assertEquals("printed", statsService.received[0].stats.type)
	}

	// 3. onVisible appelé 2 fois → seen envoyé une seule fois
	@Test
	fun `onVisible called twice sends seen only once`() = runTest {
		val statsService = FakeStatsService()
		val tracker = makeTracker(statsService)
		val resolved = makeResolvedData()

		tracker.onResolved(resolved)
		tracker.onVisible()
		tracker.onVisible()

		val seenCount = statsService.received.count { it.stats.type == "seen" }
		assertEquals(1, seenCount)
	}

	// 4. onPlayStarted → envoie played-0
	@Test
	fun `onPlayStarted sends played-0`() = runTest {
		val statsService = FakeStatsService()
		val tracker = makeTracker(statsService)
		val resolved = makeResolvedData()

		tracker.onResolved(resolved)
		tracker.onPlayStarted()

		val playedType = statsService.received.last().stats.type
		assertEquals("played-0", playedType)
	}

	// 5. onMilestone(PLAYED_3_SECONDS) → envoie played-3-seconds
	@Test
	fun `onMilestone PLAYED_3_SECONDS sends played-3-seconds`() = runTest {
		val statsService = FakeStatsService()
		val tracker = makeTracker(statsService)
		val resolved = makeResolvedData()

		tracker.onResolved(resolved)
		tracker.onMilestone(EkooPlayedMilestone.PLAYED_3_SECONDS)

		val types = statsService.received.map { it.stats.type }
		assertTrue("played-3-seconds" in types)
	}

	// 6. onMilestone(PLAYED_50) → envoie played-50, listeningMilestone devient 50 (vérifié via onExit)
	@Test
	fun `onMilestone PLAYED_50 sends played-50 and sets listeningMilestone to 50`() = runTest {
		val statsService = FakeStatsService()
		val tracker = makeTracker(statsService)
		val resolved = makeResolvedData()

		tracker.onResolved(resolved)
		tracker.onMilestone(EkooPlayedMilestone.PLAYED_50)
		tracker.onExit()

		val types = statsService.received.map { it.stats.type }
		assertTrue("played-50" in types)

		val exitEnvelope = statsService.received.first { it.stats.type == "exit" }
		val exitStats = exitEnvelope.stats as ExitStatsPayload
		assertEquals(50, exitStats.listeningMilestone)
	}

	// 7. onExit → envoie exit, appels ultérieurs ignorés
	@Test
	fun `onExit sends exit and subsequent calls are ignored`() = runTest {
		val statsService = FakeStatsService()
		val tracker = makeTracker(statsService)
		val resolved = makeResolvedData()

		tracker.onResolved(resolved)
		tracker.onExit()
		tracker.onExit()
		tracker.onExit()

		val exitCount = statsService.received.count { it.stats.type == "exit" }
		assertEquals(1, exitCount)
	}

	// 8. deviceType dans pageContext.deviceType reflète le paramètre injecté
	@Test
	fun `deviceType is reflected in exit pageContext deviceType`() = runTest {
		val statsService = FakeStatsService()
		val tracker = makeTracker(statsService, deviceType = "tablet")
		val resolved = makeResolvedData()

		tracker.onResolved(resolved)
		tracker.onExit()

		val exitEnvelope = statsService.received.first { it.stats.type == "exit" }
		val exitStats = exitEnvelope.stats as ExitStatsPayload
		assertEquals("tablet", exitStats.pageContext.deviceType)
		assertEquals("tablet", exitEnvelope.device)
	}

	// Bonus: deviceType "mobile" (default) is used in envelope device field
	@Test
	fun `deviceType mobile is default in envelope device field`() = runTest {
		val statsService = FakeStatsService()
		val tracker = makeTracker(statsService, deviceType = "mobile")
		val resolved = makeResolvedData()

		tracker.onResolved(resolved)

		val printedEnvelope = statsService.received.first { it.stats.type == "printed" }
		assertEquals("mobile", printedEnvelope.device)
	}

	/**
	 * Read by type, not by text: Android's own org.json writes a List as the text "[a, b]", which the server
	 * refuses (the whole event with it), where the org.json of these tests writes an array.
	 */
	@Test
	fun `the reviews are sent as a JSON array`() {
		val json = WidgetStatsEnvelope(
			isList = false, sessionId = "s", source = "s", href = "h", path = "p", websiteId = "w", productRef = "r",
			productId = "p", audioId = "a", locale = "fr", configVariant = "default", device = "mobile",
			audioType = "review", ts = 1L,
			stats = PrintedStatsPayload(locale = "fr", reviews = listOf("r1", "r2"), source = "s")
		).toJson()
		val reviews = json.getJSONObject("stats").get("reviews")
		org.junit.Assert.assertTrue(reviews.javaClass.name, reviews is org.json.JSONArray)
	}
}
