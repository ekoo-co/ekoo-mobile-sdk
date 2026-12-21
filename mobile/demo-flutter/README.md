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

## What the demo shows

- A product page with Ekoo's demo product: the widget under the product's photo.
- Settings: the environment, the widget version, autoplay, always open, and the
  floating bubble; tap **Afficher** to show the widget again with them.
- The widget events are listed below the settings.
