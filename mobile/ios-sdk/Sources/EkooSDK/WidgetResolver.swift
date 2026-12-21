import Foundation

enum WidgetResolver {
	static func resolve(
		product: ProductResponseDTO,
		requestedReviewId: String?,
		locale: String,
		randomPercentage: Double,
		sticky: Bool = false
	) -> Result<ResolvedWidgetData, EkooSdkError> {
		if product.error != nil {
			return .failure(.hidden(reason: "noMatchingProduct"))
		}

		let allReviews = validReviews(from: product)
		let baseRemoteConfig = product.config?.standalone
		// Like the web widget, the assigned variation is kept (stats, widget config) even when it does
		// not pick the audio, which is the case of the default selection "all".
		let assignedVariation = product.experiment.flatMap {
			assignVariation(experiment: $0, randomPercentage: randomPercentage)
		}
		let remoteConfig = mergedRemoteConfig(base: baseRemoteConfig, variation: variationConfig(assignedVariation))
		let v5Config = EkooV5Config.resolve(configs: product.rawConfig, variation: assignedVariation, sticky: sticky)

		if let experiment = product.experiment {
			let variation = assignedVariation
			let variationResult = applyVariation(
				variation: variation,
				allReviews: allReviews,
				locale: locale
			)

			if let error = variationResult.error {
				return .failure(error)
			}

			if let review = variationResult.review {
				let reviews = allReviews.isEmpty ? [review] : allReviews
				return .success(
					ResolvedWidgetData(
						productInternalId: product.id,
						productName: product.name,
						review: review,
						allReviews: reviews,
						audioType: audioType(for: reviews),
						experimentId: experiment.id,
						variationId: variation?.id,
						remoteConfig: remoteConfig,
						v5Config: v5Config
					)
				)
			}
		}

		guard let review = selectDefaultReview(reviews: allReviews, requestedReviewId: requestedReviewId) else {
			return .failure(.hidden(reason: "noAudios"))
		}

		return .success(
			ResolvedWidgetData(
				productInternalId: product.id,
				productName: product.name,
				review: review,
				allReviews: allReviews,
				audioType: audioType(for: allReviews),
				experimentId: product.experiment?.id,
				variationId: assignedVariation?.id,
				remoteConfig: remoteConfig,
				v5Config: v5Config
			)
		)
	}

	/// The web widget merges a variation's config only when the variation names a widget config.
	private static func variationConfig(_ variation: ExperimentVariationDTO?) -> WidgetRemoteConfigDTO? {
		guard let variation, variation.widgetConfigId != nil else { return nil }
		return variation.config
	}

	private static func validReviews(from product: ProductResponseDTO) -> [ReviewDTO] {
		product.reviews.filter { !$0.audioUrl.isEmpty && $0.isActive }
	}

	private static func selectDefaultReview(
		reviews: [ReviewDTO],
		requestedReviewId: String?
	) -> ReviewDTO? {
		guard let firstReview = reviews.first else {
			return nil
		}

		if let requestedReviewId, !requestedReviewId.isEmpty {
			return reviews.first(where: { $0.id == requestedReviewId }) ?? firstReview
		}

		return reviews.first(where: { $0.isDefault == true }) ?? firstReview
	}

	private static func assignVariation(
		experiment: ExperimentDTO,
		randomPercentage: Double
	) -> ExperimentVariationDTO? {
		let variations = experiment.variations.sorted { $0.position < $1.position }
		var cumulative = 0.0

		for variation in variations {
			cumulative += variation.allocation
			if randomPercentage < cumulative {
				return variation
			}
		}

		return variations.first
	}

	private static func applyVariation(
		variation: ExperimentVariationDTO?,
		allReviews: [ReviewDTO],
		locale: String
	) -> (review: ReviewDTO?, error: EkooSdkError?) {
		guard let variation else {
			return (nil, nil)
		}

		if !variation.widgetEnabled {
			return (nil, .hidden(reason: "experimentDisabled"))
		}

		if variation.audioSelection == .specific {
			if let localeAudioId = variation.audioIdsByLocale?[locale] {
				if let localeReview = allReviews.first(where: { $0.id == localeAudioId }) {
					return (localeReview, nil)
				}

				if let localeExperimentAudio = variation.experimentAudiosByLocale?[locale] {
					return (mapExperimentAudio(localeExperimentAudio), nil)
				}
			}

			if let audioId = variation.audioId {
				if let review = allReviews.first(where: { $0.id == audioId }) {
					return (review, nil)
				}

				if let experimentAudio = variation.experimentAudio {
					return (mapExperimentAudio(experimentAudio), nil)
				}
			}
		}

		if variation.audioSelection == .position, let audioPosition = variation.audioPosition {
			let index = max(0, audioPosition - 1)
			return (allReviews.indices.contains(index) ? allReviews[index] : allReviews.first, nil)
		}

		return (nil, nil)
	}

	private static func mapExperimentAudio(_ audio: ExperimentAudioDTO) -> ReviewDTO {
		ReviewDTO(
			id: audio.id,
			audioUrl: audio.audioUrl,
			name: audio.name,
			type: audio.type,
			label: nil,
			rating: nil,
			locale: audio.locale,
			isActive: true,
			isDefault: true,
			transcript: nil,
			imageUrl: nil,
			user: audio.reviewer.map(mapExperimentReviewer),
			durationMs: audio.durationMs
		)
	}

	/// Same split as the web widget: the first word is the first name, the rest the last name.
	private static func mapExperimentReviewer(_ reviewer: ExperimentReviewerDTO) -> ReviewUserDTO {
		let words = (reviewer.fullName ?? "").split(separator: " ").map(String.init)
		return ReviewUserDTO(
			id: reviewer.id ?? "",
			firstname: words.first ?? "",
			lastname: words.dropFirst().joined(separator: " "),
			imageUrl: reviewer.pictureUrl ?? "",
			description: reviewer.description ?? ""
		)
	}

	private static func audioType(for reviews: [ReviewDTO]) -> String {
		let types = Set(reviews.map(\.type))
		return types.count == 1 ? (types.first ?? "multi") : "multi"
	}

	private static func mergedRemoteConfig(
		base: WidgetRemoteConfigDTO?,
		variation: WidgetRemoteConfigDTO?
	) -> WidgetRemoteConfigDTO? {
		guard base != nil || variation != nil else {
			return nil
		}

		return WidgetRemoteConfigDTO(
			theme: mergedTheme(base: base?.theme, variation: variation?.theme),
			behavior: mergedBehavior(base: base?.behavior, variation: variation?.behavior),
			appearances: mergedAppearances(base: base?.appearances, variation: variation?.appearances),
			position: mergedPosition(base: base?.position, variation: variation?.position),
			css: variation?.css ?? base?.css
		)
	}

	private static func mergedTheme(
		base: WidgetThemeConfigDTO?,
		variation: WidgetThemeConfigDTO?
	) -> WidgetThemeConfigDTO? {
		guard base != nil || variation != nil else { return nil }
		return WidgetThemeConfigDTO(
			zIndex: variation?.zIndex ?? base?.zIndex,
			fontFamily: variation?.fontFamily ?? base?.fontFamily,
			backgroundOutside: variation?.backgroundOutside ?? base?.backgroundOutside,
			backgroundInside: variation?.backgroundInside ?? base?.backgroundInside,
			iconColor: variation?.iconColor ?? base?.iconColor,
			openStateTextColor: variation?.openStateTextColor ?? base?.openStateTextColor,
			closedStateTextColor: variation?.closedStateTextColor ?? base?.closedStateTextColor,
			borderColor: variation?.borderColor ?? base?.borderColor,
			borderWidth: variation?.borderWidth ?? base?.borderWidth,
			closedStateMainTextSize: variation?.closedStateMainTextSize ?? base?.closedStateMainTextSize,
			closedStateMainTextWeight: variation?.closedStateMainTextWeight ?? base?.closedStateMainTextWeight,
			closedStateSecondaryTextSize: variation?.closedStateSecondaryTextSize ?? base?.closedStateSecondaryTextSize,
			closedStateSecondaryTextWeight: variation?.closedStateSecondaryTextWeight ?? base?.closedStateSecondaryTextWeight,
			playerShadow: variation?.playerShadow ?? base?.playerShadow,
			starsColor: variation?.starsColor ?? base?.starsColor
		)
	}

	private static func mergedBehavior(
		base: WidgetBehaviorConfigDTO?,
		variation: WidgetBehaviorConfigDTO?
	) -> WidgetBehaviorConfigDTO? {
		guard base != nil || variation != nil else { return nil }
		return WidgetBehaviorConfigDTO(
			icon: variation?.icon ?? base?.icon,
			device: variation?.device ?? base?.device,
			chevron: variation?.chevron ?? base?.chevron,
			animation: variation?.animation ?? base?.animation,
			direction: variation?.direction ?? base?.direction,
			showTranscript: variation?.showTranscript ?? base?.showTranscript,
			showImage: variation?.showImage ?? base?.showImage,
			autoplay: variation?.autoplay ?? base?.autoplay,
			alwaysOpen: variation?.alwaysOpen ?? base?.alwaysOpen,
			iconListen: variation?.iconListen ?? base?.iconListen,
			animationDuration: variation?.animationDuration ?? base?.animationDuration,
			closedStateDisplayChevron: variation?.closedStateDisplayChevron ?? base?.closedStateDisplayChevron,
			notFullyClickable: variation?.notFullyClickable ?? base?.notFullyClickable,
			preloadAudio: variation?.preloadAudio ?? base?.preloadAudio
		)
	}

	private static func mergedAppearances(
		base: WidgetAppearancesConfigDTO?,
		variation: WidgetAppearancesConfigDTO?
	) -> WidgetAppearancesConfigDTO? {
		guard base != nil || variation != nil else { return nil }
		return WidgetAppearancesConfigDTO(
			backgroundImage: variation?.backgroundImage ?? base?.backgroundImage,
			closedStateMainText: variation?.closedStateMainText ?? base?.closedStateMainText,
			closedStateSecondaryText: variation?.closedStateSecondaryText ?? base?.closedStateSecondaryText,
			progressBackground: variation?.progressBackground ?? base?.progressBackground
		)
	}

	private static func mergedPosition(
		base: WidgetPositionConfigDTO?,
		variation: WidgetPositionConfigDTO?
	) -> WidgetPositionConfigDTO? {
		guard base != nil || variation != nil else { return nil }
		return WidgetPositionConfigDTO(scale: variation?.scale ?? base?.scale)
	}
}
