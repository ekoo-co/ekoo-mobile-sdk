import { describe, expect, it } from 'vitest'

import type { ProductResponse } from '@ekoo/mobile-sdk-contracts'

import {
	getAllValidReviews,
	getAudioType,
	mapExperimentAudioToReview,
	selectDefaultReview
} from '../src/reviews.js'

describe('review helpers', () => {
	it('filters invalid reviews', () => {
		const product: ProductResponse = {
			id: 'prod_1',
			reviews: [
				{ id: 'valid_1', audio_url: '/audio/1.mp3', type: 'review', is_active: true },
				{ id: 'invalid_1', audio_url: '', type: 'review', is_active: true },
				{ id: 'invalid_2', audio_url: '/audio/2.mp3', type: 'story', is_active: false }
			]
		}

		expect(getAllValidReviews(product).map((review) => review.id)).toEqual(['valid_1'])
	})

	it('prefers requested review then default review', () => {
		const reviews = [
			{ id: 'review_1', audio_url: '/1.mp3', type: 'review', is_active: true },
			{ id: 'review_2', audio_url: '/2.mp3', type: 'review', is_active: true, is_default: true }
		]

		expect(selectDefaultReview(reviews, 'review_1')?.id).toBe('review_1')
		expect(selectDefaultReview(reviews)?.id).toBe('review_2')
	})

	it('computes audio type and maps experiment audio', () => {
		expect(
			getAudioType([
				{ type: 'review' },
				{ type: 'review' }
			])
		).toBe('review')
		expect(
			getAudioType([
				{ type: 'review' },
				{ type: 'story' }
			])
		).toBe('multi')

		expect(
			mapExperimentAudioToReview({
				id: 'exp_audio',
				audioUrl: 'https://cdn.ekoo.co/exp.mp3',
				type: 'review',
				reviewer: {
					id: 'reviewer_1',
					fullName: 'Ekoo Lab'
				}
			})
		).toMatchObject({
			id: 'exp_audio',
			audio_url: 'https://cdn.ekoo.co/exp.mp3',
			user: {
				firstname: 'Ekoo',
				lastname: 'Lab'
			}
		})
	})
})
