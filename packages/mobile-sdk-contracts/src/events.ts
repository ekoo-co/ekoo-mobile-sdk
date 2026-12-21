export type WidgetDeviceType = 'desktop' | 'mobile' | 'tablet'

export type WidgetAudioType = 'story' | 'review' | 'multi' | (string & {})

export interface NavigationContext {
	type: 'link_click' | 'form_submit'
	timestamp: number
	href?: string
	label?: string
	dataAttributes?: Record<string, string>
	classes?: string
	id?: string
	target?: string
	action?: string
	method?: string
	pageUrl: string
	pageTitle: string
	referrer: string
}

export interface PageContext {
	url: string
	title: string
	referrer: string
	deviceType: WidgetDeviceType
}

export interface PrintedStats {
	display: 'widget'
	type: 'printed'
	locale: string
	reviews: string[]
	source: string
	widget: 'standalone'
}

export interface SeenStats {
	display: 'widget'
	type: 'seen'
	locale: string
	reviews: string[]
	source: string
	widget: 'standalone'
}

export interface PlayedStats {
	type: 'played-0' | 'played-3-seconds' | 'played-25' | 'played-50' | 'played-75' | 'played-100'
	reached: number
	display: 'widget'
	widget: 'standalone'
	locale: string
	reviews: string[]
	review: string
	source: string
}

export interface ExitStats {
	type: 'exit'
	display: 'widget'
	widget: 'standalone'
	locale: string
	reviews: string[]
	source: string
	timeOnPage: number
	maxScrollPercentage: number
	listeningMilestone: number
	navigationContext?: NavigationContext
	pageContext: PageContext
}

export type WidgetStats = PrintedStats | SeenStats | PlayedStats | ExitStats

export interface WidgetStatsEnvelope {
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
	stats: WidgetStats
}
