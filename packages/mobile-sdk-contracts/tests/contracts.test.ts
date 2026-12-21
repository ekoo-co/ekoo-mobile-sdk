import { describe, expect, it } from 'vitest'

import exitStats from '../fixtures/stats/exit.json'
import playedStats from '../fixtures/stats/played-25.json'
import printedStats from '../fixtures/stats/printed.json'
import seenStats from '../fixtures/stats/seen.json'
import productResponse from '../fixtures/product-response.json'
import type { ProductResponse } from '../src/models.js'
import type { WidgetStatsEnvelope } from '../src/events.js'

const expectString = (value: unknown): void => {
	expect(typeof value).toBe('string')
}

const expectBoolean = (value: unknown): void => {
	expect(typeof value).toBe('boolean')
}

const expectNumber = (value: unknown): void => {
	expect(typeof value).toBe('number')
}

describe('mobile sdk contracts', () => {
	it('keeps a compatible product response fixture', () => {
		const fixture = productResponse satisfies ProductResponse

		expectString(fixture.id)
		expect(Array.isArray(fixture.reviews)).toBe(true)
		expect(fixture.reviews.length).toBeGreaterThan(0)

		for (const review of fixture.reviews) {
			expectString(review.id)
			expectString(review.audio_url)
			expectString(review.type)
			expectBoolean(review.is_active)
		}

		expect(fixture.config?.standalone?.behavior?.showTranscript).toBe(true)
		expectString(fixture.experiment?.id)
		expect(fixture.experiment?.variations.length).toBe(2)
	})

	it('keeps printed and seen stats compatible', () => {
		const printedEnvelope = printedStats satisfies WidgetStatsEnvelope
		const seenEnvelope = seenStats satisfies WidgetStatsEnvelope

		expect(printedEnvelope.stats.type).toBe('printed')
		expect(seenEnvelope.stats.type).toBe('seen')
		expect(printedEnvelope.stats.widget).toBe('standalone')
		expect(seenEnvelope.stats.widget).toBe('standalone')
		expect(printedEnvelope.stats.reviews.length).toBeGreaterThan(0)
		expect(seenEnvelope.stats.reviews.length).toBeGreaterThan(0)
	})

	it('keeps played stats compatible', () => {
		const envelope = playedStats satisfies WidgetStatsEnvelope

		expect(envelope.stats.type).toBe('played-25')
		if (envelope.stats.type === 'played-25') {
			expect(envelope.stats.reached).toBe(0.25)
			expect(envelope.stats.review).toBe('rev_default_fr')
			expect(envelope.stats.reviews).toEqual(['rev_default_fr'])
		}
	})

	it('keeps exit stats compatible', () => {
		const envelope = exitStats satisfies WidgetStatsEnvelope

		expect(envelope.stats.type).toBe('exit')
		if (envelope.stats.type === 'exit') {
			expectNumber(envelope.stats.timeOnPage)
			expectNumber(envelope.stats.maxScrollPercentage)
			expectNumber(envelope.stats.listeningMilestone)
			expectString(envelope.stats.pageContext.url)
			expectString(envelope.stats.pageContext.title)
			expect(envelope.stats.navigationContext?.type).toBe('link_click')
		}
	})
})
