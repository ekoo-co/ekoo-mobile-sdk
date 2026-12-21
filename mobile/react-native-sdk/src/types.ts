export type EkooWidgetVersion = 'v4' | 'v5';

/**
 * Where the SDK reads the widgets and sends their stats: Ekoo's production (https://app.ekoo.co) or its
 * preproduction (https://app.ekoo.dev), to try a config before it goes live.
 */
export type EkooEnvironment = 'production' | 'preproduction';

export interface EkooConfiguration {
  /** Production by default */
  environment?: EkooEnvironment;
  /** Another server (a local one): it takes over `environment` */
  baseUrl?: string;
  websiteId: string;
  apiKey?: string;
  /** The widget drawn: v4 (the default) or 5.0.0, for every widget of the app */
  widgetVersion?: EkooWidgetVersion;
}

export type EkooWidgetEventType =
  | 'visible'
  | 'hidden'
  | 'playStarted'
  | 'playMilestone'
  | 'playPaused'
  | 'playStopped'
  | 'transcriptOpened'
  | 'transcriptClosed'
  | 'error';

/** The listening milestones: the web widget's statistics, with the same names. */
export type EkooPlayedMilestone =
  | 'played-3-seconds'
  | 'played-25'
  | 'played-50'
  | 'played-75'
  | 'played-100';

export interface EkooPublicReviewer {
  id: string;
  firstName: string;
  lastName: string;
  fullName: string;
  imageUrl: string;
  description: string;
}

/** The review a widget shows, like the web widget's `ekoovisible` detail */
export interface EkooPublicReview {
  id: string;
  name: string;
  type: string;
  locale: string;
  audioUrl: string;
  reviewer: EkooPublicReviewer;
}

export interface EkooWidgetEvent {
  type: EkooWidgetEventType;
  widgetId: string;
  productId: string;
  productInternalId?: string;
  reviewId?: string;
  reason?: string;
  milestone?: EkooPlayedMilestone;
  error?: string;
  /** Set on `visible` */
  review?: EkooPublicReview;
}

export interface EkooWidgetOptions {
  reviewId?: string;
  autoplay?: boolean;
  showTranscript?: boolean;
  alwaysOpen?: boolean;
  /** Shown on a list page among other products (the web's `is-a-list-page`) */
  listPage?: boolean;
}

export interface EkooWidgetProps {
  productId: string;
  locale: string;
  variant?: string;
  options?: EkooWidgetOptions;
  onEvent?: (event: EkooWidgetEvent) => void;
  /** Its height follows the widget's; a height given here takes over */
  style?: object;
}

/** Widget 5.0.0's floating bubble: it takes no room where it is placed and floats over the screen */
export type EkooStickyWidgetProps = Omit<EkooWidgetProps, 'style'>;
