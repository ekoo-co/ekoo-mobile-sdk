# Quickstart React Native

Le paquet [mobile/react-native-sdk](../../mobile/react-native-sdk) affiche les widgets natifs iOS (SwiftUI) et Android (Compose) dans une app React Native. Il tourne avec la nouvelle architecture (testé sur React Native 0.84).

Démo : [mobile/demo-react-native](../../mobile/demo-react-native).

## Installation

```sh
npm install ../chemin/vers/mobile/react-native-sdk
```

- iOS (16+) : le pod `ekoo-react-native-sdk` dépend du pod `EkooSDK`. Le `Podfile` de l'app le prend dans le dépôt Git : `pod 'EkooSDK', :git => 'https://github.com/ekoo-co/ekoo-mobile-sdk.git', :tag => 'v0.4.1'` (la même version que le paquet), puis `pod install`. Depuis un clone du dépôt : `pod 'EkooSDK', :path => '../chemin/vers/ekoo-mobile-sdk'`.
- Android (8+, `minSdkVersion = 26`) : le module dépend de `co.ekoo:sdk` sur Maven. Il faut le plugin Compose dans le `build.gradle` racine (`classpath("org.jetbrains.kotlin:compose-compiler-gradle-plugin:$kotlinVersion")`) et le dépôt Maven où le SDK est publié (Maven Central à partir de la 0.4.1 ; `mavenLocal()` après `./gradlew :sdk:publishToMavenLocal` dans `mobile/android-sdk` pour un SDK local). La version se règle avec `ekooSdkVersion` dans `gradle.properties`. Un module `:ekoo-sdk` inclus dans les settings de l'app est pris à la place.

## Utilisation

```tsx
import { EkooSdk, EkooWidget, EkooStickyWidget } from '@ekoo/react-native-sdk';

EkooSdk.configure({
  environment: __DEV__ ? 'preproduction' : 'production',
  websiteId: 'website_123',
  widgetVersion: 'v5',
});

// Dans la fiche produit : sa hauteur suit celle du widget (rien sans avis)
<EkooWidget productId="123456" locale="fr" options={{ autoplay: false }} onEvent={e => console.log(e.type)} />

// La bulle flottante (v5) : ne prend pas de place, flotte sur l'écran où elle est posée, hors d'une liste
<EkooStickyWidget productId="123456" locale="fr" />
```

- `environment` : `'production'` (par défaut, `https://app.ekoo.co`) ou `'preproduction'` (`https://app.ekoo.dev`, pour essayer une config avant sa mise en ligne). `baseUrl` vise un autre serveur (un serveur local) et prend le pas sur `environment`.
- Rappeler `configure` change d'environnement pour les widgets chargés ensuite : pour tout basculer, réafficher les widgets de l'écran (une nouvelle `key`).
- `widgetVersion` : `'v4'` (par défaut) ou `'v5'`, pour tous les widgets de l'app. L'ancien appel `configure(baseUrl, websiteId, apiKey)` dessine la v4.
- `options` : `reviewId`, `autoplay`, `showTranscript`, `alwaysOpen`, `listPage`.
- `onEvent` : `visible` (avec `review`), `hidden`, `playStarted`, `playMilestone`, `playPaused`, `playStopped`, `transcriptOpened`, `transcriptClosed`, `error`.
- L'apparence vient de la config du backoffice, comme sur le web.
