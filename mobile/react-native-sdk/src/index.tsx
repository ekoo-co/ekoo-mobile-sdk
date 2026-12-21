import { NativeModules } from 'react-native';
import type { EkooConfiguration, EkooEnvironment, EkooWidgetVersion } from './types';

const { EkooSdkModule } = NativeModules;

export const EkooSdk = {
  /**
   * Call once, before the first widget: `configure({ environment: 'preproduction', websiteId, widgetVersion: 'v5' })`.
   * Called again, it applies to the widgets loaded next: to switch every widget, show the screen's widgets again.
   * The former `configure(baseUrl, websiteId, apiKey)` still works and draws v4.
   */
  configure(
    config: EkooConfiguration | string,
    websiteId?: string,
    apiKey?: string,
  ): void {
    const resolved: EkooConfiguration =
      typeof config === 'string'
        ? { baseUrl: config, websiteId: websiteId ?? '', apiKey }
        : config;
    const version: EkooWidgetVersion = resolved.widgetVersion ?? 'v4';
    const environment: EkooEnvironment = resolved.environment ?? 'production';
    EkooSdkModule.configure(
      environment,
      resolved.baseUrl ?? null,
      resolved.websiteId,
      resolved.apiKey ?? null,
      version,
    );
  },
};

export { EkooWidget, EkooStickyWidget } from './EkooWidget';

export type {
  EkooConfiguration,
  EkooEnvironment,
  EkooWidgetVersion,
  EkooWidgetProps,
  EkooStickyWidgetProps,
  EkooWidgetEvent,
  EkooWidgetEventType,
  EkooWidgetOptions,
  EkooPlayedMilestone,
  EkooPublicReview,
  EkooPublicReviewer,
} from './types';
