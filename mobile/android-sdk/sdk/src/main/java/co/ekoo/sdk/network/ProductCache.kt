package co.ekoo.sdk.network

import co.ekoo.sdk.EkooWidgetVersion
import co.ekoo.sdk.model.ProductResponseDto
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async

/**
 * Product answers shared by the app's widgets, like the web widget's request cache: a product shown by several
 * widgets, or on a screen opened again, is read once. A read in flight is shared; a failed one is not kept. An
 * answer is kept [LIFETIME_MS], so a change made in the backoffice shows in an app left open.
 */
internal class ProductCache(private val clock: () -> Long = { System.currentTimeMillis() }) {
	private class Entry(val request: Deferred<ProductResponseDto?>, val createdAt: Long, val lifetimeMs: Long) {
		fun isFresh(now: Long) = now - createdAt < lifetimeMs
	}

	private val entries = HashMap<String, Entry>()
	// Not the caller's: a widget gone while it reads does not cancel the read the others wait for
	private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

	suspend fun product(
		key: String,
		lifetimeMs: Long = LIFETIME_MS,
		fetch: suspend () -> ProductResponseDto?
	): ProductResponseDto? {
		val entry = synchronized(entries) {
			val now = clock()
			entries[key]?.takeIf { it.isFresh(now) } ?: run {
				if (entries.size >= MAX_ENTRIES) entries.values.removeAll { !it.isFresh(now) }
				if (entries.size >= MAX_ENTRIES) entries.clear()
				Entry(scope.async { fetch() }, now, lifetimeMs).also { created ->
					entries[key] = created
					// The read failed: the next widget reads again, even when every caller left before the failure
					created.request.invokeOnCompletion { cause ->
						if (cause != null) synchronized(entries) { if (entries[key] === created) entries.remove(key) }
					}
				}
			}
		}
		// Only the caller cancelled: the read goes on for the others
		return entry.request.await()
	}

	fun clear() = synchronized(entries) { entries.clear() }

	companion object {
		const val LIFETIME_MS = 5 * 60 * 1000L
		/** Widget 5.0.0's `PRODUCT_CACHE_MS` */
		const val V5_LIFETIME_MS = 60 * 1000L
		const val MAX_ENTRIES = 200
		val shared = ProductCache()
	}
}

/** [inner], its answers shared through [cache]. */
internal class CachingProductService(
	private val inner: EkooProductService,
	private val cache: ProductCache = ProductCache.shared
) : EkooProductService {
	override suspend fun fetchProduct(
		baseUrl: String,
		websiteId: String,
		productId: String,
		locale: String,
		variant: String,
		apiKey: String?
	): ProductResponseDto? = fetchProduct(baseUrl, websiteId, productId, locale, variant, apiKey, EkooWidgetVersion.V4)

	override suspend fun fetchProduct(
		baseUrl: String,
		websiteId: String,
		productId: String,
		locale: String,
		variant: String,
		apiKey: String?,
		version: EkooWidgetVersion
	): ProductResponseDto? {
		// The v4 and v5 reads of a product are two answers (their configs differ)
		val key = listOf(version.name, baseUrl, websiteId, productId, locale, variant, apiKey.orEmpty())
			.joinToString("\u0000")
		val lifetime = if (version == EkooWidgetVersion.V5) ProductCache.V5_LIFETIME_MS else ProductCache.LIFETIME_MS
		return cache.product(key, lifetime) {
			inner.fetchProduct(baseUrl, websiteId, productId, locale, variant, apiKey, version)
		}
	}
}
