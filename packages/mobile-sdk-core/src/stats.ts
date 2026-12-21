import type {
	ExitStats,
	PageContext,
	PlayedStats,
	PrintedStats,
	SeenStats,
	WidgetAudioType,
	WidgetDeviceType,
	WidgetStatsEnvelope
} from '@ekoo/mobile-sdk-contracts'

export interface BaseEnvelopeInput {
	isList: boolean
	sessionId: string
	source: string
	href: string
	path: string
	websiteId: string
	productRef: string
	productId: string
	audioId: string
	locale: string
	configVariant: string
	device: WidgetDeviceType
	audioType: WidgetAudioType
	ts: number
	experimentId?: string
	variationId?: string
}

const buildBaseEnvelope = (
	input: BaseEnvelopeInput
): Omit<WidgetStatsEnvelope, 'stats'> => {
	return {
		isList: input.isList,
		sessionId: input.sessionId,
		source: input.source,
		href: input.href,
		path: input.path,
		websiteId: input.websiteId,
		productRef: input.productRef,
		productId: input.productId,
		audioId: input.audioId,
		locale: input.locale,
		configVariant: input.configVariant,
		device: input.device,
		audioType: input.audioType,
		ts: input.ts,
		...(input.experimentId ? { experimentId: input.experimentId } : {}),
		...(input.variationId ? { variationId: input.variationId } : {})
	}
}

export const buildPrintedStatsEnvelope = (
	input: BaseEnvelopeInput & { reviews: string[] }
): WidgetStatsEnvelope => {
	const stats: PrintedStats = {
		display: 'widget',
		type: 'printed',
		locale: input.locale,
		reviews: input.reviews,
		source: input.source,
		widget: 'standalone'
	}

	return {
		...buildBaseEnvelope(input),
		stats
	}
}

export const buildSeenStatsEnvelope = (
	input: BaseEnvelopeInput & { reviews: string[] }
): WidgetStatsEnvelope => {
	const stats: SeenStats = {
		display: 'widget',
		type: 'seen',
		locale: input.locale,
		reviews: input.reviews,
		source: input.source,
		widget: 'standalone'
	}

	return {
		...buildBaseEnvelope(input),
		stats
	}
}

export const buildPlayedStatsEnvelope = (
	input: BaseEnvelopeInput & {
		review: string
		reviews: string[]
		type: PlayedStats['type']
		reached: number
	}
): WidgetStatsEnvelope => {
	const stats: PlayedStats = {
		type: input.type,
		reached: input.reached,
		display: 'widget',
		widget: 'standalone',
		locale: input.locale,
		reviews: input.reviews,
		review: input.review,
		source: input.source
	}

	return {
		...buildBaseEnvelope(input),
		stats
	}
}

export const buildExitStatsEnvelope = (
	input: BaseEnvelopeInput & {
		reviews: string[]
		timeOnPage: number
		maxScrollPercentage: number
		listeningMilestone: number
		pageContext: PageContext
		navigationContext?: ExitStats['navigationContext']
	}
): WidgetStatsEnvelope => {
	const stats: ExitStats = {
		type: 'exit',
		display: 'widget',
		widget: 'standalone',
		locale: input.locale,
		reviews: input.reviews,
		source: input.source,
		timeOnPage: input.timeOnPage,
		maxScrollPercentage: input.maxScrollPercentage,
		listeningMilestone: input.listeningMilestone,
		pageContext: input.pageContext,
		...(input.navigationContext ? { navigationContext: input.navigationContext } : {})
	}

	return {
		...buildBaseEnvelope(input),
		stats
	}
}
