# Ekoo sample app: Android

A Jetpack Compose app with one tab per way to show the widget:

| Tab | Shows | File |
|---|---|---|
| Produit | the widget in a product page | [`ProductScreen.kt`](app/src/main/java/co/ekoo/demo/ProductScreen.kt) |
| Liste | the widget on the cards of a product list, where some products have no review | [`ProductListScreen.kt`](app/src/main/java/co/ekoo/demo/ProductListScreen.kt) |
| Bulle | the floating bubble | [`ProductScreen.kt`](app/src/main/java/co/ekoo/demo/ProductScreen.kt) |
| Vues XML | the widget in an activity built with an XML layout | [`XmlProductActivity.kt`](app/src/main/java/co/ekoo/demo/XmlProductActivity.kt), [`activity_product.xml`](app/src/main/res/layout/activity_product.xml) |

Open this folder in Android Studio and run it, or:

```bash
./gradlew :app:installDebug
```

[`DemoApplication.kt`](app/src/main/java/co/ekoo/demo/DemoApplication.kt) configures the SDK at launch. To see your own reviews, replace the website identifier, the products' references and the widget styles in [`Shop.kt`](app/src/main/java/co/ekoo/demo/Shop.kt).

The SDK comes from Maven Central, in the version set by `EKOO_SDK_VERSION` in [`gradle.properties`](gradle.properties).

The SDK's events are in Logcat, with the tag `Ekoo`.

To try a change made to the SDK, publish it on your computer first; the app looks there before Maven Central:

```bash
cd ../android-sdk && ./gradlew :sdk:publishToMavenLocal
```
