package co.ekoo.sdk.network

import co.ekoo.sdk.EkooSdkError
import co.ekoo.sdk.EkooWidgetVersion
import co.ekoo.sdk.model.AudioSelection
import co.ekoo.sdk.model.ExperimentAudioDto
import co.ekoo.sdk.model.ExperimentDto
import co.ekoo.sdk.model.ExperimentReviewerDto
import co.ekoo.sdk.model.ExperimentVariationDto
import co.ekoo.sdk.model.ProductConfigByTypeDto
import co.ekoo.sdk.model.ProductResponseDto
import co.ekoo.sdk.model.ReviewDto
import co.ekoo.sdk.model.ReviewUserDto
import co.ekoo.sdk.model.WidgetAppearancesConfigDto
import co.ekoo.sdk.model.WidgetBehaviorConfigDto
import co.ekoo.sdk.model.WidgetPositionConfigDto
import co.ekoo.sdk.model.WidgetRemoteConfigDto
import co.ekoo.sdk.model.WidgetThemeConfigDto
import java.io.BufferedReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

internal interface EkooProductService {
	suspend fun fetchProduct(
		baseUrl: String,
		websiteId: String,
		productId: String,
		locale: String,
		variant: String,
		apiKey: String? = null
	): ProductResponseDto?

	/**
	 * The read of [version]'s route: v4 `/ws/websites/…` (the standalone config), v5 `/ws/v5/websites/…` (one
	 * config per v5 type). A service that knows one route only serves it for both versions (test doubles).
	 */
	suspend fun fetchProduct(
		baseUrl: String,
		websiteId: String,
		productId: String,
		locale: String,
		variant: String,
		apiKey: String?,
		version: EkooWidgetVersion
	): ProductResponseDto? = fetchProduct(baseUrl, websiteId, productId, locale, variant, apiKey)
}

internal class HttpUrlConnectionProductService : EkooProductService {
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
	): ProductResponseDto? = withContext(Dispatchers.IO) {
		val url = productUrl(baseUrl, websiteId, productId, locale, variant, version)

		val maxRetries = 3
		var lastException: Exception? = null
		for (attempt in 0 until maxRetries) {
			if (attempt > 0) delay(attempt * 1000L)
			try {
				return@withContext attemptFetch(url, apiKey)
			} catch (e: EkooSdkError) {
				throw e // SDK errors (client errors, unreadable answers): no retry
			} catch (e: Exception) {
				lastException = e
			}
		}
		throw lastException ?: EkooSdkError.Network("Max retries exceeded")
	}

	private fun attemptFetch(url: URL, apiKey: String?): ProductResponseDto? {
		val connection = (url.openConnection() as? HttpURLConnection)
			?: throw EkooSdkError.Network("Invalid HTTP connection.")

		connection.requestMethod = "GET"
		connection.connectTimeout = 10_000
		connection.readTimeout = 10_000
		connection.setRequestProperty("Accept", "application/json")
		apiKey?.let { connection.setRequestProperty("Authorization", "Bearer $it") }

		try {
			val statusCode = connection.responseCode
			val stream = if (statusCode in 200..299) connection.inputStream else connection.errorStream
			val body = stream?.bufferedReader()?.use(BufferedReader::readText).orEmpty()
			return ProductResponseParser.parse(body, statusCode)
		} finally {
			connection.disconnect()
		}
	}

	internal companion object {
		/** The web widget's product address: v4 names the standalone type, v5 none (its answer has every type). */
		fun productUrl(
			baseUrl: String,
			websiteId: String,
			productId: String,
			locale: String,
			variant: String,
			version: EkooWidgetVersion
		): URL {
			val normalizedBaseUrl = baseUrl.trimEnd('/')
			if (normalizedBaseUrl.isBlank()) throw EkooSdkError.InvalidBaseUrl
			val params = if (version == EkooWidgetVersion.V5) {
				listOf("locale" to locale, "variant" to variant)
			} else {
				listOf("locale" to locale, "type" to "standalone", "variant" to variant)
			}
			val query = params.joinToString("&") { (key, value) -> "${encode(key)}=${encode(value)}" }
			val route = if (version == EkooWidgetVersion.V5) "/ws/v5/websites/" else "/ws/websites/"
			return try {
				URL("$normalizedBaseUrl$route${encodePath(websiteId)}/products/${encodePath(productId)}?$query")
			} catch (_: java.net.MalformedURLException) {
				throw EkooSdkError.InvalidBaseUrl
			} catch (_: IllegalArgumentException) {
				throw EkooSdkError.InvalidBaseUrl
			}
		}

		private fun encode(value: String): String = URLEncoder.encode(value, Charsets.UTF_8.name())

		/** One path segment: `/`, `?`, `#`, `%` and spaces are encoded, so an id never changes the address's shape. */
		private fun encodePath(value: String): String =
			java.net.URLEncoder.encode(value, "UTF-8").replace("+", "%20")
	}
}

/** A server failure of the product read (5xx or `ERR_DB_READ`): the fetch retries it. */
internal class ProductReadTransientException(message: String) : Exception(message)

/**
 * Reads an answer of the product read, apart from the network so it can be tested.
 *
 * - null for a product the API does not know: it answers 200 with `{ "type": "ERR_DB_MISSING" }`
 *   (or a legacy `{ "error": ... }`), like the web widget's `isProductErrorResponse`.
 * - [ProductReadTransientException] (retried) for a server failure: 5xx or `ERR_DB_READ`.
 * - [EkooSdkError] (not retried) for any other client error or unreadable answer.
 */
internal object ProductResponseParser {
	private const val MISSING_TYPE = "ERR_DB_MISSING"
	private const val READ_FAILED_TYPE = "ERR_DB_READ"

	fun parse(body: String, statusCode: Int): ProductResponseDto? {
		if (statusCode >= 500) throw ProductReadTransientException("HTTP $statusCode")

		val json = runCatching { JSONObject(body) }.getOrNull()
		val errorType = json?.optStringOrNull("type")
		val legacyError = json?.optStringOrNull("error")

		if (errorType == READ_FAILED_TYPE) {
			throw ProductReadTransientException(json?.optStringOrNull("message") ?: "Product read failed")
		}
		// A legacy `{ error }` means no product only when answered as found or not found: a 401 or 403 is a failure
		if (errorType == MISSING_TYPE || (legacyError != null && (statusCode in 200..299 || statusCode == 404))) return null
		if (statusCode !in 200..299) {
			throw EkooSdkError.Network(json?.optStringOrNull("message") ?: errorType ?: "HTTP $statusCode")
		}
		if (body.isBlank()) return null
		if (json == null) throw EkooSdkError.Network("Unreadable product response.")

		return try {
			parseProductResponse(json)
		} catch (e: JSONException) {
			// Another Core error type ({ type, message }) is not a product either
			if (errorType != null) null else throw EkooSdkError.Network("Unreadable product response.")
		}
	}

	fun parseProductResponse(json: JSONObject): ProductResponseDto =
		ProductResponseDto(
			id = json.getString("id"),
			name = json.optStringOrNull("name"),
			reviews = json.optJSONArray("reviews").toReviewList(),
			config = json.optJSONObject("config")?.toProductConfigByType(),
			experiment = json.optJSONObject("experiment")?.toExperiment(),
			error = json.optStringOrNull("error"),
			rawConfig = json.optJSONObject("config")?.toPlainMap()
		)

	/** A JSON object as plain values (String, Double, Boolean, Map, List, null), read leniently later. */
	internal fun JSONObject.toPlainMap(): Map<String, Any?> =
		keys().asSequence().associateWith { key -> plain(opt(key)) }

	private fun plain(value: Any?): Any? = when (value) {
		null, JSONObject.NULL -> null
		is JSONObject -> value.toPlainMap()
		is JSONArray -> (0 until value.length()).map { plain(value.opt(it)) }
		is Number -> value.toDouble()
		else -> value
	}

	private fun JSONObject.toProductConfigByType(): ProductConfigByTypeDto =
		ProductConfigByTypeDto(
			standalone = optJSONObject("standalone")?.toWidgetRemoteConfig()
		)

	private fun JSONObject.toWidgetRemoteConfig(): WidgetRemoteConfigDto =
		WidgetRemoteConfigDto(
			theme = optJSONObject("theme")?.toThemeConfig(),
			behavior = optJSONObject("behavior")?.toBehaviorConfig(),
			appearances = optJSONObject("appearances")?.toAppearancesConfig(),
			position = optJSONObject("position")?.toPositionConfig(),
			css = optStringOrNull("css")
		)

	private fun JSONObject.toThemeConfig(): WidgetThemeConfigDto =
		WidgetThemeConfigDto(
			fontFamily = optStringOrNull("fontFamily"),
			backgroundOutside = optStringOrNull("backgroundOutside"),
			backgroundInside = optStringOrNull("backgroundInside"),
			iconColor = optStringOrNull("iconColor"),
			openStateTextColor = optStringOrNull("openStateTextColor"),
			closedStateTextColor = optStringOrNull("closedStateTextColor"),
			borderColor = optStringOrNull("borderColor"),
			borderWidth = optStringOrNull("borderWidth"),
			closedStateMainTextSize = optStringOrNull("closedStateMainTextSize"),
			closedStateMainTextWeight = optIntOrNull("closedStateMainTextWeight"),
			closedStateSecondaryTextSize = optStringOrNull("closedStateSecondaryTextSize"),
			closedStateSecondaryTextWeight = optIntOrNull("closedStateSecondaryTextWeight"),
			playerShadow = optBooleanOrNull("playerShadow"),
			starsColor = optStringOrNull("starsColor")
		)

	private fun JSONObject.toBehaviorConfig(): WidgetBehaviorConfigDto =
		WidgetBehaviorConfigDto(
			icon = optStringOrNull("icon"),
			chevron = optStringOrNull("chevron"),
			animation = optStringOrNull("animation"),
			direction = optStringOrNull("direction"),
			showImage = optBooleanOrNull("showImage"),
			alwaysOpen = optBooleanOrNull("alwaysOpen"),
			iconListen = optBooleanOrNull("iconListen"),
			showTranscript = optBooleanOrNull("showTranscript"),
			animationDuration = optStringOrNull("animationDuration"),
			closedStateDisplayChevron = optBooleanOrNull("closedStateDisplayChevron"),
			autoplay = optBooleanOrNull("autoplay"),
			notFullyClickable = optBooleanOrNull("notFullyClickable"),
			preloadAudio = optBooleanOrNull("preloadAudio")
		)

	private fun JSONObject.toAppearancesConfig(): WidgetAppearancesConfigDto =
		WidgetAppearancesConfigDto(
			backgroundImage = optStringOrNull("backgroundImage"),
			closedStateMainText = optStringOrNull("closedStateMainText"),
			closedStateSecondaryText = optStringOrNull("closedStateSecondaryText"),
			progressBackground = optStringOrNull("progressBackground")
		)

	private fun JSONObject.toPositionConfig(): WidgetPositionConfigDto =
		WidgetPositionConfigDto(
			// Not a finite number (an empty string, a word): no scale
			scale = if (isNull("scale")) null else optDouble("scale").takeIf { it.isFinite() }
		)

	private fun JSONArray?.toReviewList(): List<ReviewDto> {
		if (this == null) return emptyList()
		return buildList(length()) {
			for (index in 0 until length()) {
				val review = optJSONObject(index) ?: continue
				// Like the web widget, a review that cannot be read is skipped, not the product; one
				// without audio stays readable and the resolver leaves it out.
				val id = review.optStringOrNull("id") ?: continue
				add(
					ReviewDto(
						id = id,
						audioUrl = review.optStringOrNull("audio_url").orEmpty(),
						name = review.optStringOrNull("name"),
						type = review.optStringOrNull("type").orEmpty(),
						locale = review.optStringOrNull("locale"),
						isActive = review.optBoolean("is_active", false),
						isDefault = review.optBooleanOrNull("is_default"),
						transcript = review.optStringOrNull("transcript"),
						rating = review.optIntOrNull("rating"),
						user = review.optJSONObject("user")?.toReviewUser(),
						durationMs = review.optDoubleOrNull("duration_ms")
					)
				)
			}
		}
	}

	private fun JSONObject.toReviewUser(): ReviewUserDto =
		ReviewUserDto(
			id = optStringOrNull("id"),
			firstname = optStringOrNull("firstname"),
			lastname = optStringOrNull("lastname"),
			imageUrl = optStringOrNull("image_url"),
			description = optStringOrNull("description")
		)

	private fun JSONObject.toExperiment(): ExperimentDto =
		ExperimentDto(
			id = getString("id"),
			variations = optJSONArray("variations").toVariationList()
		)

	private fun JSONArray?.toVariationList(): List<ExperimentVariationDto> {
		if (this == null) return emptyList()
		return buildList(length()) {
			for (index in 0 until length()) {
				val variation = optJSONObject(index) ?: continue
				add(
					ExperimentVariationDto(
						id = variation.getString("id"),
						position = variation.optInt("position", 0),
						allocation = variation.optDouble("allocation", 0.0),
						widgetEnabled = variation.optBoolean("widgetEnabled", true),
						widgetConfigId = variation.optStringOrNull("widgetConfigId"),
						config = variation.optJSONObject("config")?.toWidgetRemoteConfig(),
						// "all" (the default) or a value this SDK does not know: no override
						audioSelection = variation.optStringOrNull("audioSelection")
							?.uppercase()
							?.let { value -> AudioSelection.entries.firstOrNull { it.name == value } },
						audioId = variation.optStringOrNull("audioId"),
						audioIdsByLocale = variation.optJSONObject("audioIdsByLocale")?.toStringMap(),
						audioPosition = variation.optIntOrNull("audioPosition"),
						experimentAudio = variation.optJSONObject("experimentAudio")?.toExperimentAudio(),
						experimentAudiosByLocale = variation.optJSONObject("experimentAudiosByLocale")
							?.toExperimentAudioMap(),
						rawConfig = variation.optJSONObject("config")?.toPlainMap(),
						configType = variation.optStringOrNull("configType")
					)
				)
			}
		}
	}

	private fun JSONObject.toExperimentAudio(): ExperimentAudioDto =
		ExperimentAudioDto(
			id = getString("id"),
			audioUrl = getString("audioUrl"),
			name = optStringOrNull("name"),
			type = getString("type"),
			locale = optStringOrNull("locale"),
			durationMs = optDoubleOrNull("durationMs"),
			reviewer = optJSONObject("reviewer")?.let { reviewer ->
				ExperimentReviewerDto(
					id = reviewer.optStringOrNull("id"),
					fullName = reviewer.optStringOrNull("fullName"),
					pictureUrl = reviewer.optStringOrNull("pictureUrl"),
					description = reviewer.optStringOrNull("description")
				)
			}
		)

	// A `null` entry of a per-language map is skipped, not a failure of the whole product
	private fun JSONObject.toExperimentAudioMap(): Map<String, ExperimentAudioDto> =
		keys().asSequence().mapNotNull { key -> optJSONObject(key)?.let { key to it.toExperimentAudio() } }.toMap()

	private fun JSONObject.toStringMap(): Map<String, String> =
		keys().asSequence().mapNotNull { key -> optStringOrNull(key)?.let { key to it } }.toMap()

	private fun JSONObject.optStringOrNull(name: String): String? =
		if (isNull(name)) null else optString(name).takeIf { it.isNotBlank() }

	private fun JSONObject.optIntOrNull(name: String): Int? =
		if (isNull(name)) null else optInt(name)

	private fun JSONObject.optBooleanOrNull(name: String): Boolean? =
		if (isNull(name)) null else optBoolean(name)

	private fun JSONObject.optDoubleOrNull(name: String): Double? =
		if (!has(name) || isNull(name)) null else optDouble(name).takeIf { it.isFinite() }
}
