# Changelog

All notable changes to the Ekoo Mobile SDK are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.0.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

## [0.5.1] - 2026-12-22

### Changed
- **Floating bubble (iOS):** it stays above the tab bar or the toolbar of its screen, in SwiftUI and in UIKit.
- **Compact widget (iOS):** without a set width, it is as wide as its content, as on Android.
- **Widget 5.0.0 (iOS and Android):** more room between the speed and transcript buttons and the end of the widget.

## [0.5.0] - 2026-12-21

### Added
- **Maven Central (Android):** first version published as `co.ekoo:sdk`, with sources, documentation and signatures.

### Changed
- **Performance (iOS and Android):** during playback, only the progress bar, the time and the bubble's ring are drawn again, not the whole widget. The product is read and decoded off the main thread.
- **Statistics:** sending a backlog of waiting statistics reads the storage once, not once per statistic.
- **Configuration (iOS and Android), breaking:** `EkooSDK.environment` / `EkooSdk.environment` give the environment passed to `configure` (`nil` / `null` before). `EkooSDK.configuration()`, `EkooSdk.requireConfiguration()` and `EkooSdkConfiguration` are no longer public.

## [0.4.1] - 2026-12-21

### Changed
- **Statistics source (iOS and Android):** `source` names the app: `ios:<bundle id>` or `android:<package name>` (for example `ios:fr.example.app`). In the dashboard, each app and each platform is listed apart from the websites.

### Added
- **Xcode 16:** the iOS SDK builds with Xcode 16 and later.

## [0.4.0] - 2026-12-21

### Added
- **Reliable statistics (iOS and Android):** statistics are stored on the device and sent again until the server confirms them, including after the app is relaunched. Each carries a stable `eventId`.
- **CocoaPods from Git (iOS):** `pod 'EkooSDK', :git => 'https://github.com/ekoo-co/ekoo-mobile-sdk.git', :tag => 'v0.4.0'`.
- **Privacy manifest (iOS):** `PrivacyInfo.xcprivacy` in the Swift package and the pod.
- **Android:** `EkooWidget` takes a `modifier`.
- **Audio focus (Android):** the widget plays as speech and pauses for calls, other apps and unplugged headphones.
- **License:** Apache 2.0 for every package.

### Changed
- **Listening milestones (iOS, Android, React Native, Flutter):** named after the web statistics: `played3Seconds`, `played25`, `played50`, `played75`, `played100` (`PLAYED_3_SECONDS`… on Android), each with its `statType` (`played-25`). React Native uses the stat names directly.
- **Public API:** only the SDK's facade is public on iOS and Android: configuration, widgets, options, events and errors.
- **Widget 5.0.0:** the speed and the transcript sit in the pill, always at hand while listening; the transcript floats over the page.

## [0.3.0] - 2026-12-18

### Added
- **Environments (iOS, Android, React Native, Flutter):** `configure(environment:)` picks production (`https://app.ekoo.co`, the default) or preproduction (`https://app.ekoo.dev`), or a custom server.
- **Widget 5.0.0:** the `compact` layout, `avatarLayout: end`, the configuration's custom `css`, and the marquee and bounce animations.
- **React Native and Flutter:** widget 5.0.0, the floating bubble (`EkooStickyWidget`), the `listPage` option and the `review` of the `visible` event.

### Changed
- **Widget 5.0.0:** the options follow the listen, and the widget takes the full width on a phone unless the configuration sets `mobileWidth`.

## [0.2.0] - 2026-12-17

### Added
- **Widget 5.0.0 (iOS and Android):** `configure(..., widgetVersion: v5)` draws the in-page widget and the floating bubble (`EkooStickyWidget`) from the backoffice configuration: designs, pulses, photo, transitions, transcript.
- **Several widgets on one screen:** one widget plays at a time, and the screen counts as one page in the statistics. New option `listPage` for product lists.
- **Lists:** a widget scrolled out of a list and back is the same widget, still playing.
- **Product cache:** a product shown by several widgets is loaded once.
- **`behavior.preloadAudio`** and **`behavior.autoplay`** from the configuration.
- **Accessibility:** labels in the widget's language, and a play button that names its audio.
- **Public review:** the `visible` event carries `review` (`EkooPublicReview`).
- **Waveform** and **stored duration** of widget 4.0.0.
- **`apiKey`** sent as an `Authorization: Bearer` header.
- **Device type:** `tablet` on tablets, `mobile` otherwise.

### Changed
- **iOS 16 minimum** (was iOS 17), for every package.
- **Android:** no dependency on `material3` nor `material-icons-extended`.
- **Widget 4.0.0:** drawn to match the web widget's look.
- **Android (binary compatibility):** `EkooWidgetEvent` gains a trailing `review` parameter and `EkooWidgetOptions` a trailing `listPage`; code compiled against the previous constructors must be recompiled.

## [0.1.0] - 2025-03-13

### Added
- Initial release of the Ekoo Mobile SDK for Android (Kotlin, Jetpack Compose) and iOS (Swift, SwiftUI).
- Widget with its button, hook, player and transcript.
- Product loading with locale, variant and A/B experiments.
- Native audio playback with listening milestones.
- Statistics: printed, seen, played and exit.
- Styling from the backoffice configuration.
- Events through `onEvent`.
- Demo apps for Android and iOS.
