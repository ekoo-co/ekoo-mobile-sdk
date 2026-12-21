package co.ekoo.sdk.ui

import co.ekoo.sdk.EkooSdkError
import co.ekoo.sdk.model.EkooV5Config
import co.ekoo.sdk.model.AudioSelection
import co.ekoo.sdk.model.ExperimentAudioDto
import co.ekoo.sdk.model.ExperimentDto
import co.ekoo.sdk.model.ExperimentReviewerDto
import co.ekoo.sdk.model.ReviewUserDto
import co.ekoo.sdk.model.WidgetAppearancesConfigDto
import co.ekoo.sdk.model.WidgetBehaviorConfigDto
import co.ekoo.sdk.model.WidgetPositionConfigDto
import co.ekoo.sdk.model.WidgetRemoteConfigDto
import co.ekoo.sdk.model.WidgetThemeConfigDto
import co.ekoo.sdk.model.ExperimentVariationDto
import co.ekoo.sdk.model.ProductResponseDto
import co.ekoo.sdk.model.ResolvedWidgetData
import co.ekoo.sdk.model.ReviewDto

internal object WidgetResolver {
	fun resolve(
		product: ProductResponseDto,
		requestedReviewId: String?,
		locale: String,
		randomPercentage: Double,
		sticky: Boolean = false
	): Result<ResolvedWidgetData> {
		if (product.error != null) {
			return Result.failure(EkooSdkError.Hidden("noMatchingProduct"))
		}

		val allReviews = validReviews(product)
		// Like the web widget, the assigned variation is kept (stats, widget config) even when it does
		// not pick the audio, which is the case of the default selection "all".
		val assignedVariation = product.experiment?.let { assignVariation(it, randomPercentage) }
		val remoteConfig = mergedRemoteConfig(product.config?.standalone, variationConfig(assignedVariation))
		val v5Config = EkooV5Config.resolve(product.rawConfig, assignedVariation, sticky)

		product.experiment?.let { experiment ->
			val variationResult = applyVariation(assignedVariation, allReviews, locale)
			variationResult.exceptionOrNull()?.let { error ->
				return Result.failure(error)
			}

			val review = variationResult.getOrNull()
			if (review != null) {
				val reviews = if (allReviews.isEmpty()) listOf(review) else allReviews
				return Result.success(
					ResolvedWidgetData(
						productInternalId = product.id,
						productName = product.name,
						review = review,
						allReviews = reviews,
						audioType = audioType(reviews),
						remoteConfig = remoteConfig,
						v5Config = v5Config,
						experimentId = experiment.id,
						variationId = assignedVariation?.id
					)
				)
			}
		}

		val review = selectDefaultReview(allReviews, requestedReviewId)
			?: return Result.failure(EkooSdkError.Hidden("noAudios"))

		return Result.success(
			ResolvedWidgetData(
				productInternalId = product.id,
				productName = product.name,
				review = review,
				allReviews = allReviews,
				audioType = audioType(allReviews),
				remoteConfig = remoteConfig,
						v5Config = v5Config,
				experimentId = product.experiment?.id,
				variationId = assignedVariation?.id
			)
		)
	}

	/** The web widget merges a variation's config only when the variation names a widget config. */
	private fun variationConfig(variation: ExperimentVariationDto?): WidgetRemoteConfigDto? =
		variation?.takeIf { it.widgetConfigId != null }?.config

	/** The variation's values over the base ones, key by key, like the web widget's `mergeRemoteConfig`. */
	private fun mergedRemoteConfig(
		base: WidgetRemoteConfigDto?,
		variation: WidgetRemoteConfigDto?
	): WidgetRemoteConfigDto? {
		if (variation == null) return base
		if (base == null) return variation
		return WidgetRemoteConfigDto(
			theme = merge(base.theme, variation.theme) { b, v ->
				WidgetThemeConfigDto(
					fontFamily = v.fontFamily ?: b.fontFamily,
					backgroundOutside = v.backgroundOutside ?: b.backgroundOutside,
					backgroundInside = v.backgroundInside ?: b.backgroundInside,
					iconColor = v.iconColor ?: b.iconColor,
					openStateTextColor = v.openStateTextColor ?: b.openStateTextColor,
					closedStateTextColor = v.closedStateTextColor ?: b.closedStateTextColor,
					borderColor = v.borderColor ?: b.borderColor,
					borderWidth = v.borderWidth ?: b.borderWidth,
					closedStateMainTextSize = v.closedStateMainTextSize ?: b.closedStateMainTextSize,
					closedStateMainTextWeight = v.closedStateMainTextWeight ?: b.closedStateMainTextWeight,
					closedStateSecondaryTextSize = v.closedStateSecondaryTextSize ?: b.closedStateSecondaryTextSize,
					closedStateSecondaryTextWeight = v.closedStateSecondaryTextWeight ?: b.closedStateSecondaryTextWeight,
					playerShadow = v.playerShadow ?: b.playerShadow,
					starsColor = v.starsColor ?: b.starsColor
				)
			},
			behavior = merge(base.behavior, variation.behavior) { b, v ->
				WidgetBehaviorConfigDto(
					icon = v.icon ?: b.icon,
					chevron = v.chevron ?: b.chevron,
					animation = v.animation ?: b.animation,
					direction = v.direction ?: b.direction,
					showImage = v.showImage ?: b.showImage,
					alwaysOpen = v.alwaysOpen ?: b.alwaysOpen,
					iconListen = v.iconListen ?: b.iconListen,
					showTranscript = v.showTranscript ?: b.showTranscript,
					animationDuration = v.animationDuration ?: b.animationDuration,
					closedStateDisplayChevron = v.closedStateDisplayChevron ?: b.closedStateDisplayChevron,
					autoplay = v.autoplay ?: b.autoplay,
					notFullyClickable = v.notFullyClickable ?: b.notFullyClickable,
					preloadAudio = v.preloadAudio ?: b.preloadAudio
				)
			},
			appearances = merge(base.appearances, variation.appearances) { b, v ->
				WidgetAppearancesConfigDto(
					backgroundImage = v.backgroundImage ?: b.backgroundImage,
					closedStateMainText = v.closedStateMainText ?: b.closedStateMainText,
					closedStateSecondaryText = v.closedStateSecondaryText ?: b.closedStateSecondaryText,
					progressBackground = v.progressBackground ?: b.progressBackground
				)
			},
			position = merge(base.position, variation.position) { b, v ->
				WidgetPositionConfigDto(scale = v.scale ?: b.scale)
			},
			css = variation.css ?: base.css
		)
	}

	private inline fun <T : Any> merge(base: T?, variation: T?, both: (T, T) -> T): T? = when {
		base == null -> variation
		variation == null -> base
		else -> both(base, variation)
	}

	private fun validReviews(product: ProductResponseDto): List<ReviewDto> =
		product.reviews.filter { it.audioUrl.isNotBlank() && it.isActive }

	private fun selectDefaultReview(
		reviews: List<ReviewDto>,
		requestedReviewId: String?
	): ReviewDto? {
		val firstReview = reviews.firstOrNull() ?: return null
		if (!requestedReviewId.isNullOrBlank()) {
			return reviews.firstOrNull { it.id == requestedReviewId } ?: firstReview
		}
		return reviews.firstOrNull { it.isDefault == true } ?: firstReview
	}

	private fun assignVariation(
		experiment: ExperimentDto,
		randomPercentage: Double
	): ExperimentVariationDto? {
		val variations = experiment.variations.sortedBy { it.position }
		var cumulative = 0.0

		for (variation in variations) {
			cumulative += variation.allocation
			if (randomPercentage < cumulative) {
				return variation
			}
		}

		return variations.firstOrNull()
	}

	private fun applyVariation(
		variation: ExperimentVariationDto?,
		allReviews: List<ReviewDto>,
		locale: String
	): Result<ReviewDto?> {
		if (variation == null) {
			return Result.success(null)
		}

		if (!variation.widgetEnabled) {
			return Result.failure(EkooSdkError.Hidden("experimentDisabled"))
		}

		if (variation.audioSelection == AudioSelection.SPECIFIC) {
			val localeAudioId = variation.audioIdsByLocale?.get(locale)
			if (localeAudioId != null) {
				allReviews.firstOrNull { it.id == localeAudioId }?.let { return Result.success(it) }
				variation.experimentAudiosByLocale?.get(locale)?.let {
					return Result.success(mapExperimentAudio(it))
				}
			}

			val audioId = variation.audioId
			if (audioId != null) {
				allReviews.firstOrNull { it.id == audioId }?.let { return Result.success(it) }
				variation.experimentAudio?.let { return Result.success(mapExperimentAudio(it)) }
			}
		}

		if (variation.audioSelection == AudioSelection.POSITION) {
			val index = (variation.audioPosition ?: 1) - 1
			return Result.success(allReviews.getOrElse(index.coerceAtLeast(0)) { allReviews.firstOrNull() })
		}

		return Result.success(null)
	}

	private fun mapExperimentAudio(audio: ExperimentAudioDto): ReviewDto =
		ReviewDto(
			id = audio.id,
			audioUrl = audio.audioUrl,
			name = audio.name,
			type = audio.type,
			locale = audio.locale,
			isActive = true,
			isDefault = true,
			transcript = null,
			user = audio.reviewer?.let(::mapExperimentReviewer),
			durationMs = audio.durationMs
		)

	/** Same split as the web widget: the first word is the first name, the rest the last name. */
	private fun mapExperimentReviewer(reviewer: ExperimentReviewerDto): ReviewUserDto {
		val words = reviewer.fullName.orEmpty().split(" ").filter { it.isNotEmpty() }
		return ReviewUserDto(
			id = reviewer.id.orEmpty(),
			firstname = words.firstOrNull().orEmpty(),
			lastname = words.drop(1).joinToString(" "),
			imageUrl = reviewer.pictureUrl.orEmpty(),
			description = reviewer.description.orEmpty()
		)
	}

	private fun audioType(reviews: List<ReviewDto>): String {
		val types = reviews.map { it.type }.toSet()
		return if (types.size == 1) types.firstOrNull() ?: "multi" else "multi"
	}
}
