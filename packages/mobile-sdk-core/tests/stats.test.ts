import { describe, expect, it } from 'vitest'

import {
	buildExitStatsEnvelope,
	buildPlayedStatsEnvelope,
	buildPrintedStatsEnvelope,
	buildSeenStatsEnvelope
} from '../src/stats.js'

const baseEnvelope = {
	isList: false,
	sessionId: 'session_1',
	source: 'ios:fr.example.app',
	href: 'https://demo.ekoo.co/products/widget-1',
	path: '/products/widget-1',
	websiteId: 'website_1',
	productRef: 'product_ref_1',
	productId: 'product_internal_1',
	audioId: 'review_1',
	locale: 'fr',
	configVariant: 'default',
	device: 'mobile' as const,
	audioType: 'review' as const,
	ts: 1741600000000,
	experimentId: 'exp_1',
	variationId: 'var_a'
}

describe('stats builders', () => {
	it('builds printed and seen envelopes', () => {
		expect(buildPrintedStatsEnvelope({ ...baseEnvelope, reviews: ['review_1'] }).stats.type).toBe(
			'printed'
		)
		expect(buildSeenStatsEnvelope({ ...baseEnvelope, reviews: ['review_1'] }).stats.type).toBe(
			'seen'
		)
	})

	it('builds played and exit envelopes', () => {
		const playedEnvelope = buildPlayedStatsEnvelope({
			...baseEnvelope,
			review: 'review_1',
			reviews: ['review_1'],
			type: 'played-25',
			reached: 0.25
		})
		expect(playedEnvelope.stats.type).toBe('played-25')

		const exitEnvelope = buildExitStatsEnvelope({
			...baseEnvelope,
			reviews: ['review_1'],
			timeOnPage: 42,
			maxScrollPercentage: 88,
			listeningMilestone: 50,
			pageContext: {
				url: 'https://demo.ekoo.co/products/widget-1',
				title: 'Widget produit',
				referrer: 'https://demo.ekoo.co/',
				deviceType: 'mobile'
			}
		})
		expect(exitEnvelope.stats.type).toBe('exit')
	})
})
