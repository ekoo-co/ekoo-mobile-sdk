import type { WidgetRemoteConfig, WidgetStandaloneConfig } from '@ekoo/mobile-sdk-contracts'

export const mergeRemoteConfig = (
	baseConfig: WidgetStandaloneConfig,
	remoteConfig: WidgetRemoteConfig | null | undefined
): WidgetStandaloneConfig => {
	if (!remoteConfig) {
		return baseConfig
	}

	return {
		...baseConfig,
		...(remoteConfig.behavior || {}),
		...(remoteConfig.appearances || {}),
		...(remoteConfig.position || {}),
		theme: {
			...baseConfig.theme,
			...(remoteConfig.theme || {})
		},
		...(remoteConfig.css || baseConfig.css ? { css: remoteConfig.css || baseConfig.css } : {})
	}
}
