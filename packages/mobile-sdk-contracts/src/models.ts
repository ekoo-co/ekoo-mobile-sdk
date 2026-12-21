import type { WidgetRemoteConfig } from './config.js'

export interface ReviewerSummary {
	id: string
	firstname?: string
	lastname?: string
	image_url?: string
	description?: string
	email?: string
}

export interface Review {
	id: string
	audio_url: string
	name?: string
	type: string
	locale?: string
	is_active: boolean
	is_default?: boolean
	transcript?: string | null
	user?: ReviewerSummary
}

export interface ExperimentReviewer {
	id: string
	fullName?: string
	pictureUrl?: string
	description?: string
	email?: string
}

export interface ExperimentAudio {
	id: string
	audioUrl: string
	name?: string
	type: string
	locale?: string
	reviewer?: ExperimentReviewer
}

export interface ExperimentVariation {
	id: string
	position: number
	allocation: number
	widgetEnabled: boolean
	widgetConfigId?: string
	config?: WidgetRemoteConfig
	audioSelection?: 'specific' | 'position'
	audioId?: string
	audioIdsByLocale?: Record<string, string>
	audioPosition?: number
	experimentAudio?: ExperimentAudio
	experimentAudiosByLocale?: Record<string, ExperimentAudio>
}

export interface Experiment {
	id: string
	variations: ExperimentVariation[]
}

export interface ProductConfigByType {
	standalone?: WidgetRemoteConfig
	[key: string]: WidgetRemoteConfig | undefined
}

export interface ProductResponse {
	id: string
	reviews: Review[]
	config?: ProductConfigByType
	experiment?: Experiment | null
	error?: string
}
