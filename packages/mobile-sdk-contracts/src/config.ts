export type WidgetDirection = 'normal' | 'reverse'

export type WidgetAnimation = 'pulse' | 'none' | (string & {})

export type WidgetAnimationDuration = 'continuous' | 'short' | (string & {})

export type WidgetIcon =
	| 'icon-headphones-one'
	| 'icon-headphones-two'
	| 'icon-speaker'
	| 'icon-play'
	| (string & {})

export interface WidgetThemeConfig {
	fontFamily?: string
	backgroundOutside?: string
	backgroundInside?: string
	iconColor?: string
	openStateTextColor?: string
	closedStateTextColor?: string
	closedStateMainTextSize?: string
	closedStateMainTextWeight?: number
	closedStateSecondaryTextSize?: string
	closedStateSecondaryTextWeight?: number
	playerShadow?: boolean
	starsColor?: string
	borderWidth?: string
	borderColor?: string
}

export interface WidgetStandaloneConfig {
	type: 'standalone'
	websiteId: string
	productId: string
	reviewId: string
	configLocale: string
	configVariant: string
	direction: WidgetDirection
	scale: number | null
	animation: WidgetAnimation
	animationDuration: WidgetAnimationDuration
	notFullyClickable: boolean
	alwaysOpen: boolean
	showImage: boolean
	autoplay: boolean
	showTranscript: boolean
	theme: WidgetThemeConfig
	icon: WidgetIcon
	chevron: string | null
	iconListen: boolean
	closedStateDisplayChevron: boolean
	closedStateMainText: string
	closedStateSecondaryText: string
	css?: string
}

export interface WidgetRemoteConfig {
	theme?: WidgetThemeConfig
	behavior?: Partial<WidgetStandaloneConfig>
	appearances?: Partial<WidgetStandaloneConfig>
	position?: Partial<WidgetStandaloneConfig>
	css?: string
}
