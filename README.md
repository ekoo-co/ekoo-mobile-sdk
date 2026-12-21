# Ekoo Mobile SDK

Repository dedicated to the Ekoo Mobile SDK.

Prerequisites:
- Node.js 20+
- pnpm 8.15.9
- Recent Xcode for iOS
- JDK 17 + Android SDK for Android

Contents:
- `packages/mobile-sdk-contracts`: reference contracts and fixtures
- `packages/mobile-sdk-core`: reference business logic
- `Package.swift`: root Swift Package entrypoint for iOS
- `mobile/ios-sdk`: iOS SDK implementation
- `mobile/android-sdk`: Android SDK + Maven publication
- `mobile/demo-ios`: iOS demo app
- `mobile/demo-android`: Android demo app
- `mobile/react-native-sdk`, `mobile/demo-react-native`: React Native wrapper and its demo
- `mobile/flutter-sdk`, `mobile/demo-flutter`: Flutter plugin and its demo
- `docs/mobile-sdk`: architecture docs, quickstarts, and distribution

Distribution:
- iOS: the repository root exposes [Package.swift](Package.swift) and ships `EkooSDK` through Git tags
- Android: [mobile/android-sdk/sdk](mobile/android-sdk/sdk) publishes to Maven
