# Ekoo Mobile SDK

Native widgets that play Ekoo's audio product reviews in your app: SwiftUI on iOS, Jetpack Compose on Android, with React Native and Flutter packages on top.

The SDK uses the same products, audios and widget designs as your website. The designs come from the Ekoo backoffice, and the statistics go to the same dashboards.

**[Documentation](https://app.ekoo.co/documentation/mobile-sdk)** · [API reference](https://app.ekoo.co/documentation/mobile-sdk/reference) · [Changelog](CHANGELOG.md)

## Requirements

| Platform | Minimum | Package |
| --- | --- | --- |
| iOS | iOS 16, Xcode 16 | `EkooSDK`, with Swift Package Manager or CocoaPods |
| Android | Android 8.0 (API 26), Kotlin 2.0, `compileSdk` 35 | `co.ekoo:sdk`, on Maven Central |
| React Native | React Native 0.72 | [`mobile/react-native-sdk`](mobile/react-native-sdk) |
| Flutter | Flutter 3.19 | [`mobile/flutter-sdk`](mobile/flutter-sdk) |

The iOS SDK has no third-party dependency.

## iOS

In Xcode, **File › Add Package Dependencies…**, then `https://github.com/ekoo-co/ekoo-mobile-sdk.git`, **Up to Next Minor Version** from `0.5.0`.

```swift
import SwiftUI
import EkooSDK

@main
struct ShopApp: App {
    init() {
        EkooSDK.configure(websiteId: "YOUR_WEBSITE_ID", widgetVersion: .v5)
    }

    var body: some Scene {
        WindowGroup { ProductScreen(sku: "YOUR_PRODUCT_ID") }
    }
}

struct ProductScreen: View {
    let sku: String

    var body: some View {
        ScrollView {
            EkooWidgetView(productId: sku, locale: "fr") { event in
                print(event.type.rawValue)
            }
        }
    }
}
```

## Android

```kotlin
// app/build.gradle.kts
dependencies {
    implementation("co.ekoo:sdk:0.5.0")
}
```

```kotlin
import android.app.Application
import android.util.Log
import androidx.compose.runtime.Composable
import co.ekoo.sdk.EkooSdk
import co.ekoo.sdk.EkooWidgetVersion
import co.ekoo.sdk.ui.EkooWidget

class ShopApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        EkooSdk.configure(websiteId = "YOUR_WEBSITE_ID", widgetVersion = EkooWidgetVersion.V5)
    }
}

@Composable
fun ProductScreen(sku: String) {
    EkooWidget(
        productId = sku,
        locale = "fr",
        onEvent = { event -> Log.d("Ekoo", event.type.name) }
    )
}
```

The widget takes no room until it is ready, nor when the product has no audio review: `onEvent` tells why. The documentation covers the floating bubble, product lists, UIKit and XML screens, events, statistics and the App Store and Google Play privacy forms.

## Sample apps

Each one shows Ekoo's demo product, in the page and in the floating bubble. The two native ones also have a product list and a UIKit or XML screen.

- [`mobile/demo-ios`](mobile/demo-ios) (SwiftUI and UIKit)
- [`mobile/demo-android`](mobile/demo-android) (Jetpack Compose and XML views)
- [`mobile/demo-react-native`](mobile/demo-react-native)
- [`mobile/demo-flutter`](mobile/demo-flutter)

## Building the SDK

```bash
swift test                                      # iOS
cd mobile/android-sdk && ./gradlew test         # Android, with JDK 17
```

## Support and license

Questions and bug reports: [support@ekoo.co](mailto:support@ekoo.co).

[Apache License 2.0](LICENSE). Include the content of [NOTICE](NOTICE) in your app's legal notices.
