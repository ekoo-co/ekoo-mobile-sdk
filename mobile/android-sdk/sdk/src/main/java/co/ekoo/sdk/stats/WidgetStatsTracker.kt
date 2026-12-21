package co.ekoo.sdk.stats

import kotlinx.coroutines.CompletableDeferred
import co.ekoo.sdk.EkooSdkConfiguration
import co.ekoo.sdk.model.EkooPlayedMilestone
import co.ekoo.sdk.model.ResolvedWidgetData

internal class WidgetStatsTracker(
	private val configuration: EkooSdkConfiguration,
	private val statsService: EkooStatsService,
	private val widgetId: String,
	private val productRef: String,
	private val locale: String,
	private val variant: String,
	private val deviceType: String = "mobile",
	private val clock: () -> Long = { System.currentTimeMillis() },
	/** The screen it is shown on, shared with the other widgets there: its session, list flag and page stats. */
	private val page: WidgetPage = WidgetPage(clock),
	/** `widget` of the stats: standalone, or sticky for the bubble */
	private val widgetType: String = "standalone",
	/** The app's package name, sent as the stats' source */
	private val appIdentifier: String = ""
) {
	private val sessionId: String get() = page.sessionId(configuration.sessionIdProvider)
	private var resolved: ResolvedWidgetData? = null
	private var hasSentPrinted = false
	private var hasSentSeen = false
	private val sentPlayedTypes = mutableSetOf<String>()
	/** -1 until it plays, like the web: an exit tells a page where it was never listened to. */
	internal var listeningMilestone = -1
		private set

	internal val isResolved: Boolean get() = resolved != null
	/** The page's run its stats were sent on. */
	private var pageGeneration = page.generation

	/**
	 * Its page started again since its stats were sent (its widgets all gone, then this one back): it starts on
	 * the new page, sending printed, seen and played again. Returns whether it did.
	 */
	internal fun startOnNewPageIfNeeded(): Boolean {
		if (pageGeneration == page.generation) return false
		pageGeneration = page.generation
		hasSentPrinted = false
		hasSentSeen = false
		printedDone = CompletableDeferred()
		sentPlayedTypes.clear()
		listeningMilestone = -1
		return true
	}
	internal val productInternalId: String? get() = resolved?.productInternalId

	/** Done once printed is sent (or not to send): seen and played wait for it, never reaching the server first. */
	private var printedDone = CompletableDeferred<Unit>()

	suspend fun onResolved(resolvedWidgetData: ResolvedWidgetData) {
		resolved = resolvedWidgetData
		try {
			sendPrintedIfNeeded()
		} finally {
			printedDone.complete(Unit)
		}
	}

	private suspend fun afterPrinted() {
		if (resolved != null) printedDone.await()
	}

	suspend fun onVisible() {
		afterPrinted()
		sendSeenIfNeeded()
	}

	suspend fun onPlayStarted() {
		listeningMilestone = maxOf(listeningMilestone, 0)
		resolved?.let { page.recordListening(it.productInternalId, 0) }
		sendPlayedIfNeeded(type = "played-0", reached = 0.0)
	}

	suspend fun onMilestone(milestone: EkooPlayedMilestone) {
		val (type, reached, listeningValue) = when (milestone) {
			EkooPlayedMilestone.PLAYED_3_SECONDS -> Triple(milestone.statType, 3.0, 3)
			EkooPlayedMilestone.PLAYED_25 -> Triple(milestone.statType, 0.25, 25)
			EkooPlayedMilestone.PLAYED_50 -> Triple(milestone.statType, 0.5, 50)
			EkooPlayedMilestone.PLAYED_75 -> Triple(milestone.statType, 0.75, 75)
			EkooPlayedMilestone.PLAYED_100 -> Triple(milestone.statType, 1.0, 100)
		}

		// Only up: on a short audio, 3 seconds can come after 25%
		listeningMilestone = maxOf(listeningMilestone, listeningValue)
		resolved?.let { page.recordListening(it.productInternalId, listeningValue) }
		sendPlayedIfNeeded(type = type, reached = reached)
	}

	/**
	 * The page is shown again after an exit (back from another screen, app in the foreground): a later exit is
	 * sent again, and the time away does not count as time on page.
	 */
	fun onPageShown() {
		page.shown()
	}

	/** Leaves its page, sending the page's exit once. */
	suspend fun onExit() {
		page.left(fallback = this)?.invoke()
	}

	/** The page's exit, as this widget reports it: built now, sent later with [send]. */
	internal fun exitEnvelope(timeOnPageSeconds: Int, listeningMilestone: Int): WidgetStatsEnvelope? {
		val resolvedData = resolved ?: return null
		val context = defaultContext()
		return WidgetStatsEnvelope(
			isList = page.isList,
			sessionId = sessionId,
			source = context.source,
			href = context.href,
			path = context.path,
			websiteId = configuration.websiteId,
			productRef = productRef,
			productId = resolvedData.productInternalId,
			audioId = resolvedData.review.id,
			locale = locale,
			configVariant = variant,
			device = deviceType,
			audioType = resolvedData.audioType,
			ts = clock(),
			experimentId = resolvedData.experimentId,
			variationId = resolvedData.variationId,
			stats = ExitStatsPayload(
				locale = locale,
				reviews = resolvedData.allReviews.map { it.id },
				source = context.source,
				timeOnPage = timeOnPageSeconds,
				maxScrollPercentage = 0,
				listeningMilestone = listeningMilestone,
				pageContext = WidgetPageContext(
					url = context.href,
					title = "Android widget screen",
					referrer = "",
					deviceType = deviceType
				),
				widget = widgetType
			)
		)
	}

	internal suspend fun send(envelope: WidgetStatsEnvelope) {
		statsService.sendStats(baseUrl = configuration.baseUrl, apiKey = configuration.apiKey, envelope = envelope)
	}

	private suspend fun sendPrintedIfNeeded() {
		if (hasSentPrinted) return
		val resolvedData = resolved ?: return
		hasSentPrinted = true
		// Once per product on the page, like the web
		// A sticky and an in-page widget of the same product each send their own
		if (!page.claim("printed/$widgetType", productRef, locale, variant)) return
		val context = defaultContext()
		statsService.sendStats(
			baseUrl = configuration.baseUrl,
			apiKey = configuration.apiKey,
			envelope = baseEnvelope(
				context = context,
				resolvedData = resolvedData,
				stats = PrintedStatsPayload(
					locale = locale,
					reviews = resolvedData.allReviews.map { it.id },
					source = context.source,
					widget = widgetType
				)
			)
		)
	}

	private suspend fun sendSeenIfNeeded() {
		if (hasSentSeen) return
		val resolvedData = resolved ?: return
		hasSentSeen = true
		if (!page.claim("seen/$widgetType", productRef, locale, variant)) return
		val context = defaultContext()
		statsService.sendStats(
			baseUrl = configuration.baseUrl,
			apiKey = configuration.apiKey,
			envelope = baseEnvelope(
				context = context,
				resolvedData = resolvedData,
				stats = SeenStatsPayload(
					locale = locale,
					reviews = resolvedData.allReviews.map { it.id },
					source = context.source,
					widget = widgetType
				)
			)
		)
	}

	private suspend fun sendPlayedIfNeeded(type: String, reached: Double) {
		afterPrinted()
		val resolvedData = resolved ?: return
		if (!sentPlayedTypes.add(type)) return
		val context = defaultContext()
		statsService.sendStats(
			baseUrl = configuration.baseUrl,
			apiKey = configuration.apiKey,
			envelope = baseEnvelope(
				context = context,
				resolvedData = resolvedData,
				stats = PlayedStatsPayload(
					type = type,
					reached = reached,
					locale = locale,
					reviews = listOf(resolvedData.review.id),
					review = resolvedData.review.id,
					source = context.source,
					widget = widgetType
				)
			)
		)
	}

	private fun baseEnvelope(
		context: StatsUrlContext,
		resolvedData: ResolvedWidgetData,
		stats: WidgetStatsPayload
	): WidgetStatsEnvelope =
		WidgetStatsEnvelope(
			isList = page.isList,
			sessionId = sessionId,
			source = context.source,
			href = context.href,
			path = context.path,
			websiteId = configuration.websiteId,
			productRef = productRef,
			productId = resolvedData.productInternalId,
			audioId = resolvedData.review.id,
			locale = locale,
			configVariant = variant,
			device = deviceType,
			audioType = resolvedData.audioType,
			ts = clock(),
			experimentId = resolvedData.experimentId,
			variationId = resolvedData.variationId,
			stats = stats
		)

	private fun defaultContext(): StatsUrlContext {
		val normalizedBaseUrl = configuration.baseUrl.trimEnd('/')
		return StatsUrlContext(
			// The app, as a web page's source is its site: `android:<package name>`
			source = source("android", appIdentifier),
			href = "$normalizedBaseUrl/mobile/android/products/$productRef",
			path = "/mobile/android/products/$productRef"
		)
	}
}

/** `android:fr.example.app`, or `android` alone without a package name */
internal fun source(platform: String, appIdentifier: String): String =
	if (appIdentifier.isBlank()) platform else "$platform:$appIdentifier"

private data class StatsUrlContext(
	val source: String,
	val href: String,
	val path: String
)
