import { describe, expect, it } from 'vitest'

import type { Experiment, Review } from '@ekoo/mobile-sdk-contracts'

import { applyVariationToSelection, assignVariation } from '../src/experiments.js'

const reviews: Review[] = [
	{ id: 'review_fr', audio_url: '/fr.mp3', type: 'review', locale: 'fr', is_active: true },
	{ id: 'review_en', audio_url: '/en.mp3', type: 'story', locale: 'en', is_active: true }
]

describe('experiment helpers', () => {
	it('assigns variation by cumulative allocation', () => {
		const experiment: Experiment = {
			id: 'exp_1',
			variations: [
				{ id: 'var_a', position: 1, allocation: 40, widgetEnabled: true },
				{ id: 'var_b', position: 2, allocation: 60, widgetEnabled: true }
			]
		}

		expect(assignVariation(experiment, 10)?.id).toBe('var_a')
		expect(assignVariation(experiment, 70)?.id).toBe('var_b')
	})

	it('resolves specific locale review selection and disabled variations', () => {
		expect(
			applyVariationToSelection({
				variation: {
					id: 'var_specific',
					position: 1,
					allocation: 100,
					widgetEnabled: true,
					audioSelection: 'specific',
					audioIdsByLocale: { fr: 'review_fr' }
				},
				allReviews: reviews,
				configLocale: 'fr'
			}).reviewId
		).toBe('review_fr')

		expect(
			applyVariationToSelection({
				variation: {
					id: 'var_disabled',
					position: 1,
					allocation: 100,
					widgetEnabled: false
				},
				allReviews: reviews,
				configLocale: 'fr'
			}).shouldRender
		).toBe(false)
	})

	it('resolves position selection and experiment audio fallback', () => {
		expect(
			applyVariationToSelection({
				variation: {
					id: 'var_position',
					position: 1,
					allocation: 100,
					widgetEnabled: true,
					audioSelection: 'position',
					audioPosition: 2
				},
				allReviews: reviews,
				configLocale: 'fr'
			}).reviewId
		).toBe('review_en')

		expect(
			applyVariationToSelection({
				variation: {
					id: 'var_exp_audio',
					position: 1,
					allocation: 100,
					widgetEnabled: true,
					audioSelection: 'specific',
					audioId: 'missing',
					experimentAudio: {
						id: 'exp_audio_fr',
						audioUrl: 'https://cdn.ekoo.co/exp.mp3',
						type: 'review',
						locale: 'fr',
						reviewer: {
							id: 'reviewer_1',
							fullName: 'Ekoo Lab'
						}
					}
				},
				allReviews: reviews,
				configLocale: 'fr'
			}).reviewId
		).toBe('exp_audio_fr')
	})
})
