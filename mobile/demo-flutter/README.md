# Ekoo SDK Flutter Demo

A minimal Flutter app demonstrating the `ekoo_sdk` plugin.

## Prerequisites

- Flutter >= 3.3.0 (Dart >= 3.3.0)
- Android: Android Studio / SDK with minSdk 26
- iOS: Xcode 15+, CocoaPods

## Setup

### 1. Install Flutter dependencies

```bash
cd mobile/demo-flutter
flutter pub get
```

### 2. Android

The Android build is wired up via `android/settings.gradle` to reference:
- `:ekoo_sdk` at `../flutter-sdk/android`
- `:sdk` at `../android-sdk/sdk`

Run on an Android device/emulator:

```bash
flutter run
```

### 3. iOS

Install CocoaPods dependencies:

```bash
cd ios
pod install
cd ..
```

Then run:

```bash
flutter run
```

> Note: The `ios/Runner/GeneratedPluginRegistrant.swift` placeholder is
> overwritten automatically by the Flutter build system on first build.

## What the demo shows

- Calls `EkooSdkPlatform.instance.configure(baseUrl:, websiteId:)` on startup.
- Renders an `EkooWidget` inside a 100 px tall container.
- Two text fields let you change `productId` (default `demo-product`) and
  `locale` (default `fr`) — tap **Apply** to reload the widget.
- The last 5 widget events are displayed below the widget.
