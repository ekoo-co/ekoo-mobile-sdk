# Ekoo SDK for React Native

Shows Ekoo's native audio review widgets (SwiftUI on iOS, Jetpack Compose on Android) in a React Native app.

Requires React Native 0.72, iOS 16, Android 8.0 and Kotlin 2.0. [Installation](https://app.ekoo.co/documentation/mobile-sdk/installation#react-native) covers the `Podfile` and Gradle settings.

```tsx
import { EkooSdk, EkooWidget } from '@ekoo/react-native-sdk';

// Once, before the first widget
EkooSdk.configure({ websiteId: 'YOUR_WEBSITE_ID', widgetVersion: 'v5' });

export function ProductReview({ sku }: { sku: string }) {
  return <EkooWidget productId={sku} locale="fr" onEvent={(event) => console.log(event.type)} />;
}
```

[Documentation](https://app.ekoo.co/documentation/mobile-sdk) · [API reference](https://app.ekoo.co/documentation/mobile-sdk/reference#react-native) · [Sample app](../demo-react-native)
