# Quickstart Flutter

Le plugin [mobile/flutter-sdk](../../mobile/flutter-sdk) (`ekoo_sdk`) affiche les widgets natifs iOS (SwiftUI) et Android (Compose) dans une app Flutter, en vues de plateforme (hybrid composition sur Android).

Démo : [mobile/demo-flutter](../../mobile/demo-flutter).

## Installation

```yaml
dependencies:
  ekoo_sdk:
    path: ../chemin/vers/mobile/flutter-sdk
```

- iOS (16+) : le pod `ekoo_sdk` dépend du pod `EkooSDK`. Le `Podfile` de l'app le prend dans le dépôt Git : `pod 'EkooSDK', :git => 'https://github.com/ekoo-co/ekoo-mobile-sdk.git', :tag => 'v0.4.0'` (la même version que le paquet), puis `pod install`. Depuis un clone du dépôt : `pod 'EkooSDK', :path => '../chemin/vers/ekoo-mobile-sdk'`.
- Android (8+, `minSdk = 26`) : le plugin dépend de `co.ekoo:sdk` sur Maven. Ajouter le dépôt où le SDK est publié (Maven Central à partir de la 0.4.0 ; `mavenLocal()` après `./gradlew :sdk:publishToMavenLocal` dans `mobile/android-sdk` pour un SDK local). La version se règle avec `ekooSdkVersion` dans `gradle.properties`. Un module `:ekoo-sdk` inclus dans les settings de l'app est pris à la place.

## Utilisation

```dart
import 'package:ekoo_sdk/ekoo_sdk.dart';

await EkooSdk.configure(
  environment: kReleaseMode ? EkooEnvironment.production : EkooEnvironment.preproduction,
  websiteId: 'website_123',
  widgetVersion: EkooWidgetVersion.v5,
);

// Dans la fiche produit : sa hauteur suit celle du widget (rien sans avis), sa largeur est celle du parent
EkooWidget(productId: '123456', locale: 'fr', onEvent: (e) => debugPrint(e.type.name));

// La bulle flottante (v5) : ne prend pas de place, flotte sur l'écran où elle est posée (dans un Stack, hors d'une liste)
const EkooStickyWidget(productId: '123456', locale: 'fr');
```

- `environment` : `production` (par défaut, `https://app.ekoo.co`) ou `preproduction` (`https://app.ekoo.dev`, pour essayer une config avant sa mise en ligne). `baseUrl` vise un autre serveur (un serveur local) et prend le pas sur `environment`.
- Rappeler `configure` change d'environnement pour les widgets chargés ensuite : pour tout basculer, réafficher les widgets de l'écran (une nouvelle `key`).
- `widgetVersion` : `v4` (par défaut) ou `v5`, pour tous les widgets de l'app.
- `options` : `EkooWidgetOptions(reviewId, autoplay, showTranscript, alwaysOpen, listPage)`.
- `onEvent` : `visible` (avec `review`), `hidden`, `playStarted`, `playMilestone`, `playPaused`, `playStopped`, `transcriptOpened`, `transcriptClosed`, `error`.
- L'apparence vient de la config du backoffice, comme sur le web.
- Une vue de plateforme coupe ce qui dépasse de son cadre : l'ombre du bas de la carte de transcription est rognée. La barre d'options et la bulle, elles, sont dessinées au-dessus de l'écran.
