/// The widget drawn, for every widget of the app.
enum EkooWidgetVersion { v4, v5 }

/// Where the SDK reads the widgets and sends their stats: Ekoo's production (https://app.ekoo.co) or its
/// preproduction (https://app.ekoo.dev), to try a config before it goes live.
enum EkooEnvironment { production, preproduction }

/// Options to customize the Ekoo widget behavior.
class EkooWidgetOptions {
  final String? reviewId;
  final bool autoplay;
  final bool showTranscript;
  final bool alwaysOpen;

  /// Shown on a list page among other products (the web's `is-a-list-page`).
  final bool listPage;

  const EkooWidgetOptions({
    this.reviewId,
    this.autoplay = false,
    this.showTranscript = false,
    this.alwaysOpen = false,
    this.listPage = false,
  });

  Map<String, dynamic> toMap() => {
        if (reviewId != null) 'reviewId': reviewId,
        'autoplay': autoplay,
        'showTranscript': showTranscript,
        'alwaysOpen': alwaysOpen,
        'listPage': listPage,
      };

  @override
  bool operator ==(Object other) =>
      other is EkooWidgetOptions &&
      other.reviewId == reviewId &&
      other.autoplay == autoplay &&
      other.showTranscript == showTranscript &&
      other.alwaysOpen == alwaysOpen &&
      other.listPage == listPage;

  @override
  int get hashCode =>
      Object.hash(reviewId, autoplay, showTranscript, alwaysOpen, listPage);
}

/// The reviewer of an [EkooPublicReview].
class EkooPublicReviewer {
  final String id;
  final String firstName;
  final String lastName;
  final String fullName;
  final String imageUrl;
  final String description;

  const EkooPublicReviewer({
    required this.id,
    required this.firstName,
    required this.lastName,
    required this.fullName,
    required this.imageUrl,
    required this.description,
  });

  factory EkooPublicReviewer.fromMap(Map<dynamic, dynamic> map) =>
      EkooPublicReviewer(
        id: map['id'] as String? ?? '',
        firstName: map['firstName'] as String? ?? '',
        lastName: map['lastName'] as String? ?? '',
        fullName: map['fullName'] as String? ?? '',
        imageUrl: map['imageUrl'] as String? ?? '',
        description: map['description'] as String? ?? '',
      );
}

/// The review a widget shows, like the web widget's `ekoovisible` detail.
class EkooPublicReview {
  final String id;
  final String name;
  final String type;
  final String locale;
  final String audioUrl;
  final EkooPublicReviewer reviewer;

  const EkooPublicReview({
    required this.id,
    required this.name,
    required this.type,
    required this.locale,
    required this.audioUrl,
    required this.reviewer,
  });

  factory EkooPublicReview.fromMap(Map<dynamic, dynamic> map) =>
      EkooPublicReview(
        id: map['id'] as String? ?? '',
        name: map['name'] as String? ?? '',
        type: map['type'] as String? ?? '',
        locale: map['locale'] as String? ?? '',
        audioUrl: map['audioUrl'] as String? ?? '',
        reviewer: EkooPublicReviewer.fromMap(
            map['reviewer'] as Map<dynamic, dynamic>? ?? const {}),
      );
}

/// Event types emitted by the Ekoo widget.
enum EkooWidgetEventType {
  visible,
  hidden,
  playStarted,
  playMilestone,
  playPaused,
  playStopped,
  transcriptOpened,
  transcriptClosed,
  error;

  static EkooWidgetEventType fromString(String value) {
    switch (value) {
      case 'VISIBLE':
      case 'visible':
        return EkooWidgetEventType.visible;
      case 'HIDDEN':
      case 'hidden':
        return EkooWidgetEventType.hidden;
      case 'PLAY_STARTED':
      case 'playStarted':
        return EkooWidgetEventType.playStarted;
      case 'PLAY_MILESTONE':
      case 'playMilestone':
        return EkooWidgetEventType.playMilestone;
      case 'PLAY_PAUSED':
      case 'playPaused':
        return EkooWidgetEventType.playPaused;
      case 'PLAY_STOPPED':
      case 'playStopped':
        return EkooWidgetEventType.playStopped;
      case 'TRANSCRIPT_OPENED':
      case 'transcriptOpened':
        return EkooWidgetEventType.transcriptOpened;
      case 'TRANSCRIPT_CLOSED':
      case 'transcriptClosed':
        return EkooWidgetEventType.transcriptClosed;
      case 'ERROR':
      case 'error':
        return EkooWidgetEventType.error;
      default:
        return EkooWidgetEventType.error;
    }
  }
}

/// The listening milestones, named after the web widget's statistics: [statType] is the stat's `type`.
enum EkooPlayedMilestone {
  /// Position 3 seconds or more
  played3Seconds('played-3-seconds'),

  /// Position 25 % of the audio or more
  played25('played-25'),

  /// Position 50 % or more
  played50('played-50'),

  /// Position 75 % or more
  played75('played-75'),

  /// Position 90 % or more, or the end of the audio, as on the web
  played100('played-100');

  const EkooPlayedMilestone(this.statType);

  /// The web widget's stat for this milestone (`played-25`...), as in the Ekoo dashboards
  final String statType;

  /// From the native side, which sends [statType]
  static EkooPlayedMilestone? fromString(String? value) {
    for (final milestone in values) {
      if (milestone.statType == value) return milestone;
    }
    return null;
  }
}

/// An event emitted by the native Ekoo widget.
class EkooWidgetEvent {
  final EkooWidgetEventType type;
  final String widgetId;
  final String productId;
  final String? productInternalId;
  final String? reviewId;
  final String? reason;
  final EkooPlayedMilestone? milestone;
  final String? error;

  /// The review the widget shows. Set on [EkooWidgetEventType.visible].
  final EkooPublicReview? review;

  const EkooWidgetEvent({
    required this.type,
    required this.widgetId,
    required this.productId,
    this.productInternalId,
    this.reviewId,
    this.reason,
    this.milestone,
    this.error,
    this.review,
  });

  factory EkooWidgetEvent.fromMap(Map<dynamic, dynamic> map) {
    return EkooWidgetEvent(
      type: EkooWidgetEventType.fromString(map['type'] as String? ?? 'error'),
      widgetId: map['widgetId'] as String? ?? '',
      productId: map['productId'] as String? ?? '',
      productInternalId: map['productInternalId'] as String?,
      reviewId: map['reviewId'] as String?,
      reason: map['reason'] as String?,
      milestone: EkooPlayedMilestone.fromString(map['milestone'] as String?),
      error: map['error'] as String?,
      review: map['review'] is Map
          ? EkooPublicReview.fromMap(map['review'] as Map<dynamic, dynamic>)
          : null,
    );
  }

  @override
  String toString() =>
      'EkooWidgetEvent(type: $type, widgetId: $widgetId, productId: $productId)';
}
