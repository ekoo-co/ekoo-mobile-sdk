# Ekoo sample app: Android

A Jetpack Compose app with two tabs: the widget in a `LazyColumn` product page (`EkooWidget`) and the floating bubble (`EkooStickyWidget`).

Open this folder in Android Studio and run it, or:

```bash
./gradlew :app:installDebug
```

Everything is in [`MainActivity.kt`](app/src/main/java/co/ekoo/demo/MainActivity.kt). Replace `WEBSITE_ID` and `PRODUCT_ID` with yours. The SDK comes from Maven Central, in the version set by `EKOO_SDK_VERSION` in [`gradle.properties`](gradle.properties).

The SDK's events are in Logcat, with the tag `Ekoo`.

To try a change made to the SDK, publish it on your computer first; the app looks there before Maven Central:

```bash
cd ../android-sdk && ./gradlew :sdk:publishToMavenLocal
```
