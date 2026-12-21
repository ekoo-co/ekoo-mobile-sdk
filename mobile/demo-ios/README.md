# Ekoo Demo iOS

App SwiftUI minimale qui integre le package local du repo [ekoo-mobile-sdk](../..) et importe le produit `EkooSDK`.

## Ouvrir

- ouvrir [EkooDemoIOS.xcodeproj](EkooDemoIOS.xcodeproj) dans Xcode

## Ce Que Fait La Demo

- configure `EkooSDK`
- rend `EkooWidgetView`
- permet de modifier `baseUrl`, `websiteId`, `productId`, `locale`, `variant`
- affiche les evenements remontes par le SDK

## Build CLI

```bash
xcodebuild -project mobile/demo-ios/EkooDemoIOS.xcodeproj -scheme EkooDemoIOS -configuration Debug -destination 'generic/platform=iOS Simulator' CODE_SIGNING_ALLOWED=NO CODE_SIGNING_REQUIRED=NO build
```
