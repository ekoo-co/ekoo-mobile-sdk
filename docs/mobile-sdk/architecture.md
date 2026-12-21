# Mobile SDK Architecture

## Goal

Build native mobile SDKs and cross-platform wrappers inside this monorepo, so widget behavior, contracts, and API evolution stay close to the existing web implementation.

## Decisions

1. Keep the SDK in this repository until the release process and public SDK API stabilize.
2. Use `packages/mobile-sdk-contracts` as the source of truth for DTOs, config shapes, stats envelopes, and golden fixtures.
3. Use `packages/mobile-sdk-core` for pure reference logic only. It documents and tests selection, experiment, and stats rules, but is not shipped to mobile clients.
4. Keep iOS and Android runtime concerns native from day one: lifecycle, UI, audio player, visibility tracking, and distribution.
5. Flutter and React Native wrappers embed the native SDK views via platform views — they do not reimplement business logic.

## Repository Layout

- `apps/widgets`
  - Current web widget implementation and parity reference
- `packages/mobile-sdk-contracts`
  - Shared schemas, fixtures, and compatibility tests
- `packages/mobile-sdk-core`
  - Pure rule implementations and deterministic tests
- `mobile/ios-sdk`
  - Native Swift package distributed through Swift Package Manager
- `mobile/android-sdk`
  - Native Android library distributed through a private Maven registry
- `mobile/flutter-sdk`
  - Flutter plugin wrapping native iOS and Android SDKs via platform views
- `mobile/react-native-sdk`
  - React Native wrapper embedding native iOS and Android SDK views
- `mobile/demo-ios`
  - Consumer-style iOS integration app
- `mobile/demo-android`
  - Consumer-style Android integration app
- `mobile/demo-flutter`
  - Flutter demo app exercising the Flutter plugin on iOS and Android
- `mobile/demo-react-native`
  - React Native demo app exercising the RN wrapper on iOS and Android

## Cross-Platform Wrapper Architecture

Both Flutter and React Native wrappers follow the same pattern:

1. **Method channel** (`co.ekoo.sdk/main`) for `configure(baseUrl, websiteId)`
2. **Platform view** (`co.ekoo.sdk/widget`) embedding the native `EkooWidgetView`
3. **Event channel** (`co.ekoo.sdk/widget_events_<viewId>`) streaming widget events back to Dart/JS

The native SDK owns all business logic: product fetching, audio playback, style resolution from backend remote config, stats tracking, and rendering.

## Next Step

Freeze the current widget contract from `apps/widgets/vanilla/src/widget-4.0.0-standalone.js`, then port pure logic into the two new workspace packages before any native UI work starts.
