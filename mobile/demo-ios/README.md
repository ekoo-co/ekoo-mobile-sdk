# Ekoo Demo iOS

App SwiftUI qui integre le SDK iOS : le package de ce depot, produit `EkooSDK`.

## Ouvrir

- ouvrir [EkooDemoIOS.xcodeproj](EkooDemoIOS.xcodeproj) dans Xcode

## Ce Que Fait La Demo

- configure `EkooSDK` au lancement, avec le site et le produit de demonstration d'Ekoo (a remplacer par les votres, dans `ContentView.swift`)
- onglet `Fiche produit` : `EkooWidgetView` dans la page
- onglet `Bulle` : `EkooStickyWidget`, la bulle flottante
- affiche les evenements du SDK dans la console Xcode

## Build CLI

```bash
xcodebuild -project mobile/demo-ios/EkooDemoIOS.xcodeproj -scheme EkooDemoIOS -configuration Debug -destination 'generic/platform=iOS Simulator' CODE_SIGNING_ALLOWED=NO CODE_SIGNING_REQUIRED=NO build
```
