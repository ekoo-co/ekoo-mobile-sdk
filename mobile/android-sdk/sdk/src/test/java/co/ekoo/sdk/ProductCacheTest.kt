package co.ekoo.sdk

import co.ekoo.sdk.model.ProductResponseDto
import co.ekoo.sdk.network.ProductCache
import co.ekoo.sdk.ui.EkooStandaloneStyleContext
import co.ekoo.sdk.ui.WidgetLabels
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test
import kotlin.test.assertFailsWith

class ProductCacheTest {
	private var now = 0L
	private val cache = ProductCache { now }
	private val product = ProductResponseDto(id = "p1", reviews = emptyList())

	@Test
	fun `widgets asking the same product at once read it once`() = runTest {
		val gate = CompletableDeferred<Unit>()
		var reads = 0
		val first = async { cache.product("k") { reads++; gate.await(); product } }
		val second = async { cache.product("k") { reads++; product } }
		gate.complete(Unit)

		assertSame(product, first.await())
		assertSame(product, second.await())
		assertEquals(1, reads)
	}

	@Test
	fun `a failed read is not kept, and an answer is read again once expired`() = runTest {
		var reads = 0
		assertFailsWith<IllegalStateException> { cache.product("k") { reads++; error("offline") } }
		cache.product("k") { reads++; product }
		cache.product("k") { reads++; product }
		assertEquals(2, reads)

		now += ProductCache.LIFETIME_MS
		cache.product("k") { reads++; product }
		assertEquals(3, reads)
	}

	@Test
	fun `a read failing after its only caller left is not kept`() = runTest {
		val gate = CompletableDeferred<Unit>()
		val waiter = async { cache.product("k") { gate.await(); error("offline") } }
		testScheduler.runCurrent()
		waiter.cancel()
		gate.complete(Unit)
		// The shared read ends on its own scope: give it a moment
		repeat(50) { if (runCatching { cache.product("k") { product } }.getOrNull() === product) return@runTest; Thread.sleep(10) }
		error("the failed read was kept")
	}

	@Test
	fun `labels follow the web, French for fr and English otherwise, with the hook text as context`() {
		val appearances = EkooStandaloneStyleContext.resolve(null, null).appearances
			.copy(closedStateSecondaryText = "Les secrets du produit !")
		val context = WidgetLabels.context(null, appearances, "cd-123456")

		assertEquals("Lecture Les secrets du produit !", WidgetLabels.of("fr-FR", context).play)
		assertEquals("Play Les secrets du produit !", WidgetLabels.of("de", context).play)
		assertEquals("Fermer la transcription", WidgetLabels.of("fr").closeTranscript)
		assertEquals("cd-123456", WidgetLabels.context(null, appearances.copy(closedStateSecondaryText = ""), "cd-123456"))
	}
}
