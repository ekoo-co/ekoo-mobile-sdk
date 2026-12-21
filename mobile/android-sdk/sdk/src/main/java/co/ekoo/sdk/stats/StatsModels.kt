package co.ekoo.sdk.stats

internal data class WidgetPageContext(
	val url: String,
	val title: String,
	val referrer: String,
	val deviceType: String
)

internal data class WidgetNavigationContext(
	val type: String,
	val timestamp: Long,
	val href: String? = null,
	val label: String? = null,
	val dataAttributes: Map<String, String>? = null,
	val classes: String? = null,
	val id: String? = null,
	val target: String? = null,
	val action: String? = null,
	val method: String? = null,
	val pageUrl: String,
	val pageTitle: String,
	val referrer: String
)

internal sealed interface WidgetStatsPayload {
	val type: String
	val display: String
	val widget: String
	val locale: String
	val reviews: List<String>
	val source: String
}

internal data class PrintedStatsPayload(
	override val locale: String,
	override val reviews: List<String>,
	override val source: String,
	override val type: String = "printed",
	override val display: String = "widget",
	/** standalone, or sticky for the bubble */
	override val widget: String = "standalone"
) : WidgetStatsPayload

internal data class SeenStatsPayload(
	override val locale: String,
	override val reviews: List<String>,
	override val source: String,
	override val type: String = "seen",
	override val display: String = "widget",
	/** standalone, or sticky for the bubble */
	override val widget: String = "standalone"
) : WidgetStatsPayload

internal data class PlayedStatsPayload(
	override val type: String,
	val reached: Double,
	override val locale: String,
	override val reviews: List<String>,
	val review: String,
	override val source: String,
	override val display: String = "widget",
	/** standalone, or sticky for the bubble */
	override val widget: String = "standalone"
) : WidgetStatsPayload

internal data class ExitStatsPayload(
	override val locale: String,
	override val reviews: List<String>,
	override val source: String,
	val timeOnPage: Int,
	val maxScrollPercentage: Int,
	val listeningMilestone: Int,
	val pageContext: WidgetPageContext,
	val navigationContext: WidgetNavigationContext? = null,
	override val type: String = "exit",
	override val display: String = "widget",
	/** standalone, or sticky for the bubble */
	override val widget: String = "standalone"
) : WidgetStatsPayload

internal data class WidgetStatsEnvelope(
	val isList: Boolean,
	val sessionId: String,
	val source: String,
	val href: String,
	val path: String,
	val websiteId: String,
	val productRef: String,
	val productId: String,
	val audioId: String,
	val locale: String,
	val configVariant: String,
	val device: String,
	val audioType: String,
	val ts: Long,
	val experimentId: String? = null,
	val variationId: String? = null,
	val stats: WidgetStatsPayload
)
