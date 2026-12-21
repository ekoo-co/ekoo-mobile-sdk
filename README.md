# Ekoo Mobile SDK

Repository dedicated to the Ekoo Mobile SDK.

Prerequisites:
- Recent Xcode for iOS
- JDK 17 + Android SDK for Android

Contents:
- `Package.swift`: root Swift Package entrypoint for iOS
- `mobile/ios-sdk`: iOS SDK implementation
- `mobile/android-sdk`: Android SDK + Maven publication
- `mobile/demo-ios`: iOS demo app
- `mobile/demo-android`: Android demo app
- `mobile/react-native-sdk`, `mobile/demo-react-native`: React Native wrapper and its demo
- `mobile/flutter-sdk`, `mobile/demo-flutter`: Flutter plugin and its demo
- `docs/mobile-sdk`: public API, widget lifecycle and quickstarts

Distribution:
- iOS: Swift Package Manager or CocoaPods, from this repository's release tags
- Android: Maven Central, `co.ekoo:sdk`
