import type { Experiment, ExperimentVariation, Review, WidgetRemoteConfig } from '@ekoo/mobile-sdk-contracts'

import { mapExperimentAudioToReview } from './reviews.js'

export interface VariationResolution {
	shouldRender: boolean
	widgetDisabledByExperiment: boolean
	currentReview: Review | null
	reviewId: string
	configOverride?: WidgetRemoteConfig
}

export const sortVariationsByPosition = (
	variations: ExperimentVariation[]
): ExperimentVariation[] => {
	return [...variations].sort((left, right) => left.position - right.position)
}

export const assignVariation = (
	experiment: Experiment | null | undefined,
	randomPercentage: number
): ExperimentVariation | null => {
	if (!experiment?.variations.length) {
		return null
	}

	const variations = sortVariationsByPosition(experiment.variations)
	let cumulative = 0

	for (const variation of variations) {
		cumulative += variation.allocation
		if (randomPercentage < cumulative) {
			return variation
		}
	}

	return variations[0] || null
}

export interface ApplyVariationInput {
	variation: ExperimentVariation | null
	allReviews: Review[]
	configLocale: string
}

export const applyVariationToSelection = ({
	variation,
	allReviews,
	configLocale
}: ApplyVariationInput): VariationResolution => {
	if (!variation) {
		return {
			shouldRender: true,
			widgetDisabledByExperiment: false,
			currentReview: null,
			reviewId: ''
		}
	}

	if (!variation.widgetEnabled) {
		return {
			shouldRender: false,
			widgetDisabledByExperiment: true,
			currentReview: null,
			reviewId: '',
			...(variation.widgetConfigId && variation.config
				? { configOverride: variation.config }
				: {})
		}
	}

	let currentReview: Review | null = null

	if (variation.audioSelection === 'specific') {
		const localeAudioId = variation.audioIdsByLocale?.[configLocale]

		if (localeAudioId) {
			currentReview =
				allReviews.find((review) => review.id === localeAudioId) ||
				mapExperimentAudioToReview(variation.experimentAudiosByLocale?.[configLocale])
		}

		if (!currentReview && variation.audioId) {
			currentReview =
				allReviews.find((review) => review.id === variation.audioId) ||
				mapExperimentAudioToReview(variation.experimentAudio)
		}
	}

	if (variation.audioSelection === 'position' && variation.audioPosition) {
		currentReview = allReviews[variation.audioPosition - 1] || allReviews[0] || null
	}

	return {
		shouldRender: true,
		widgetDisabledByExperiment: false,
		currentReview,
		reviewId: currentReview?.id || '',
		...(variation.widgetConfigId && variation.config
			? { configOverride: variation.config }
			: {})
	}
}
