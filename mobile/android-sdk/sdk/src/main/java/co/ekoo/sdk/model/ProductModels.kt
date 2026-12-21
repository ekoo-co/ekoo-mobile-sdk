package co.ekoo.sdk.model

internal data class ProductResponseDto(
	val id: String,
	val name: String? = null,
	val reviews: List<ReviewDto>,
	val config: ProductConfigByTypeDto? = null,
	val experiment: ExperimentDto? = null,
	val error: String? = null,
	/** The same configs read as they are, for the v5 widget: one per v5 type (`standalone`, `sticky`, `standalone-sticky`) */
	val rawConfig: Map<String, Any?>? = null
)

internal data class ProductConfigByTypeDto(
	val standalone: WidgetRemoteConfigDto? = null
)

internal data class WidgetRemoteConfigDto(
	val theme: WidgetThemeConfigDto? = null,
	val behavior: WidgetBehaviorConfigDto? = null,
	val appearances: WidgetAppearancesConfigDto? = null,
	val position: WidgetPositionConfigDto? = null,
	val css: String? = null
)

internal data class WidgetThemeConfigDto(
	val fontFamily: String? = null,
	val backgroundOutside: String? = null,
	val backgroundInside: String? = null,
	val iconColor: String? = null,
	val openStateTextColor: String? = null,
	val closedStateTextColor: String? = null,
	val borderColor: String? = null,
	val borderWidth: String? = null,
	val closedStateMainTextSize: String? = null,
	val closedStateMainTextWeight: Int? = null,
	val closedStateSecondaryTextSize: String? = null,
	val closedStateSecondaryTextWeight: Int? = null,
	val playerShadow: Boolean? = null,
	val starsColor: String? = null
)

internal data class WidgetBehaviorConfigDto(
	val icon: String? = null,
	val chevron: String? = null,
	val animation: String? = null,
	val direction: String? = null,
	val showImage: Boolean? = null,
	val alwaysOpen: Boolean? = null,
	val iconListen: Boolean? = null,
	val showTranscript: Boolean? = null,
	val animationDuration: String? = null,
	val closedStateDisplayChevron: Boolean? = null,
	val autoplay: Boolean? = null,
	val notFullyClickable: Boolean? = null,
	val preloadAudio: Boolean? = null
)

internal data class WidgetAppearancesConfigDto(
	val backgroundImage: String? = null,
	val closedStateMainText: String? = null,
	val closedStateSecondaryText: String? = null,
	/** Any non-empty value turns the progress bar into the built-in waveform (widget 4.0.0). */
	val progressBackground: String? = null
)

internal data class WidgetPositionConfigDto(
	val scale: Double? = null
)

internal data class ReviewUserDto(
	val id: String? = null,
	val firstname: String? = null,
	val lastname: String? = null,
	val imageUrl: String? = null,
	val description: String? = null
)

internal data class ReviewDto(
	val id: String,
	val audioUrl: String,
	val name: String? = null,
	val type: String,
	val locale: String? = null,
	val isActive: Boolean,
	val isDefault: Boolean? = null,
	val transcript: String? = null,
	val rating: Int? = null,
	val user: ReviewUserDto? = null,
	/** Duration stored with the audio, shown before the player reads the file. */
	val durationMs: Double? = null
)

internal data class ExperimentDto(
	val id: String,
	val variations: List<ExperimentVariationDto>
)

internal enum class AudioSelection {
	SPECIFIC,
	POSITION
}

internal data class ExperimentVariationDto(
	val id: String,
	val position: Int,
	val allocation: Double,
	val widgetEnabled: Boolean,
	val widgetConfigId: String? = null,
	val config: WidgetRemoteConfigDto? = null,
	val audioSelection: AudioSelection? = null,
	val audioId: String? = null,
	val audioIdsByLocale: Map<String, String>? = null,
	val audioPosition: Int? = null,
	val experimentAudio: ExperimentAudioDto? = null,
	val experimentAudiosByLocale: Map<String, ExperimentAudioDto>? = null,
	/** The variation's config as it is, for the v5 widget */
	val rawConfig: Map<String, Any?>? = null,
	/** The v5 type whose config the variation replaces (a v5 answer carries every type) */
	val configType: String? = null
)

internal data class ExperimentAudioDto(
	val id: String,
	val audioUrl: String,
	val name: String? = null,
	val type: String,
	val locale: String? = null,
	val durationMs: Double? = null,
	val reviewer: ExperimentReviewerDto? = null
)

internal data class ExperimentReviewerDto(
	val id: String? = null,
	val fullName: String? = null,
	val pictureUrl: String? = null,
	val description: String? = null
)

internal data class ResolvedWidgetData(
	val productInternalId: String,
	val productName: String?,
	val review: ReviewDto,
	val allReviews: List<ReviewDto>,
	val audioType: String,
	val remoteConfig: WidgetRemoteConfigDto? = null,
	val experimentId: String? = null,
	val variationId: String? = null,
	/** The v5 config, for an SDK configured with `EkooWidgetVersion.V5` */
	val v5Config: EkooV5Config = EkooV5Config()
)
