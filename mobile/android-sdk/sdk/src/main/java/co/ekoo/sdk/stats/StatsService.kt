package co.ekoo.sdk.stats

import co.ekoo.sdk.EkooSdk
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

internal interface EkooStatsService {
	suspend fun sendStats(baseUrl: String, envelope: WidgetStatsEnvelope, apiKey: String? = null)
}

/** Posts a stat to `/ws/stats`. */
internal class HttpStatsPost {
	/** The HTTP status answered; throws when there is none (no network, a timeout). */
	suspend fun post(baseUrl: String, body: String): Int = withContext(Dispatchers.IO) {
		val connection = URL("${baseUrl.trimEnd('/')}/ws/stats").openConnection() as HttpURLConnection
		try {
			connection.requestMethod = "POST"
			connection.connectTimeout = 10_000
			connection.readTimeout = 10_000
			connection.doOutput = true
			// Followed, a redirection would turn the POST into a GET, whose 200 is not the stat received
			connection.instanceFollowRedirects = false
			connection.setRequestProperty("Accept", "application/json")
			connection.setRequestProperty("Content-Type", "application/json")
			// Not kept on disk with the stat: read from the app's configuration
			runCatching { EkooSdk.requireConfiguration() }.getOrNull()
				?.takeIf { it.baseUrl == baseUrl }?.apiKey
				?.let { connection.setRequestProperty("Authorization", "Bearer $it") }
			connection.outputStream.use { it.write(body.toByteArray()) }
			val status = connection.responseCode
			// Read to its end: the connection serves the next one
			(if (status < 400) connection.inputStream else connection.errorStream)?.use { it.readBytes() }
			status
		} catch (error: Exception) {
			connection.disconnect()
			throw error
		}
	}
}

internal fun WidgetStatsEnvelope.toJson(): JSONObject =
	JSONObject().apply {
		put("isList", isList)
		put("sessionId", sessionId)
		put("source", source)
		put("href", href)
		put("path", path)
		put("websiteId", websiteId)
		put("productRef", productRef)
		put("productId", productId)
		put("audioId", audioId)
		put("locale", locale)
		put("configVariant", configVariant)
		put("device", device)
		put("audioType", audioType)
		put("ts", ts)
		experimentId?.let { put("experimentId", it) }
		variationId?.let { put("variationId", it) }
		put("stats", stats.toJson())
	}

private fun WidgetStatsPayload.toJson(): JSONObject =
	when (this) {
		is PrintedStatsPayload -> baseJson()
		is SeenStatsPayload -> baseJson()
		is PlayedStatsPayload -> baseJson().apply {
			put("reached", reached)
			put("review", review)
		}
		is ExitStatsPayload -> baseJson().apply {
			put("timeOnPage", timeOnPage)
			put("maxScrollPercentage", maxScrollPercentage)
			put("listeningMilestone", listeningMilestone)
			put("pageContext", pageContext.toJson())
			navigationContext?.let { put("navigationContext", it.toJson()) }
		}
	}

private fun WidgetStatsPayload.baseJson(): JSONObject =
	JSONObject().apply {
		put("type", type)
		put("display", display)
		put("widget", widget)
		put("locale", locale)
		// An array, never the List itself: Android writes a List as text, and the server refuses the event
		put("reviews", JSONArray(reviews))
		put("source", source)
	}

private fun WidgetPageContext.toJson(): JSONObject =
	JSONObject().apply {
		put("url", url)
		put("title", title)
		put("referrer", referrer)
		put("deviceType", deviceType)
	}

private fun WidgetNavigationContext.toJson(): JSONObject =
	JSONObject().apply {
		put("type", type)
		put("timestamp", timestamp)
		href?.let { put("href", it) }
		label?.let { put("label", it) }
		dataAttributes?.let { put("dataAttributes", JSONObject(it)) }
		classes?.let { put("classes", it) }
		id?.let { put("id", it) }
		target?.let { put("target", it) }
		action?.let { put("action", it) }
		method?.let { put("method", it) }
		put("pageUrl", pageUrl)
		put("pageTitle", pageTitle)
		put("referrer", referrer)
	}
