# iOS Quickstart

Ce guide decrit l'integration du SDK iOS dans une app SwiftUI.

## Presentation

- Le repo expose un `Swift Package` a la racine via [Package.swift](../../Package.swift).
- L'implementation Swift du SDK vit dans [mobile/ios-sdk](../../mobile/ios-sdk).
- Une app de demonstration existe dans [mobile/demo-ios](../../mobile/demo-ios).
- Le SDK charge le produit et son avis audio, affiche le widget, lit l'audio nativement et envoie les statistiques.

## Prerequis

- Xcode recent
- Swift 6 toolchain
- iOS 16 minimum

Reference package:
- [Package.swift](../../Package.swift)

## 1. Ajouter Le Package

Depuis Xcode : `File` > `Add Package Dependencies...`, puis l'URL `https://github.com/ekoo-co/ekoo-mobile-sdk.git`, a partir de la version `0.4.1`.

Pour developper sur le SDK lui-meme : `Add Local...` et le dossier du depot clone.

Le produit a importer est `EkooSDK`.

## 2. App De Demo

L'app de demonstration montre une integration complete :
- [EkooDemoIOS.xcodeproj](../../mobile/demo-ios/EkooDemoIOS.xcodeproj)

Sources principales:
- [EkooDemoIOSApp.swift](../../mobile/demo-ios/EkooDemoIOS/EkooDemoIOSApp.swift)
- [ContentView.swift](../../mobile/demo-ios/EkooDemoIOS/ContentView.swift)

Cette app:
- configure `EkooSDK` au lancement, avec le site et le produit de demonstration d'Ekoo (a remplacer par les votres)
- onglet `Fiche produit` : `EkooWidgetView` dans la page, entre les informations du produit
- onglet `Bulle` : `EkooStickyWidget`, la bulle flottante au-dessus de la page
- affiche les evenements du SDK dans la console Xcode

## 3. Configurer Le SDK

Reference:
- [EkooSDK.swift](../../mobile/ios-sdk/Sources/EkooSDK/EkooSDK.swift)
- [Models.swift](../../mobile/ios-sdk/Sources/EkooSDK/Models.swift)

```swift
import EkooSDK

@MainActor
func configureEkoo() {
	EkooSDK.configure(
		environment: isPreproduction ? .preproduction : .production,
		websiteId: "website_123",
		apiKey: nil,
		sessionIdProvider: { "session-demo-001" },
		logger: { event in
			print("\(event.level.rawValue): \(event.message)")
		}
	)
}
```

Champs requis:
- `websiteId`

Champs optionnels:
- `environment` : où le SDK lit les widgets et envoie ses statistiques. `.production` par défaut (`https://app.ekoo.co`), `.preproduction` (`https://app.ekoo.dev`) pour essayer une config avant sa mise en ligne, ou un autre serveur (`.custom(url)`, ou `baseUrl` comme avant)
- `widgetVersion` : `.v4` par défaut, ou `.v5`
- `apiKey`
- `sessionIdProvider`
- `logger`

Rappeler `configure` change d'environnement pour les widgets chargés ensuite : pour tout basculer (un choix Production / Préproduction dans l'app), réafficher les widgets de l'écran.

## 4. Rendre Le Widget En SwiftUI

Reference:
- [EkooWidgetView.swift](../../mobile/ios-sdk/Sources/EkooSDK/EkooWidgetView.swift)
- [Models.swift](../../mobile/ios-sdk/Sources/EkooSDK/Models.swift)

```swift
import SwiftUI
import EkooSDK

struct ProductView: View {
	var body: some View {
		EkooWidgetView(
			productId: "sku-123",
			locale: "fr",
			variant: "default",
			options: .init(
				reviewId: nil,
				autoplay: false,
				showTranscript: true,
				alwaysOpen: false
			),
			onEvent: { event in
				print(event)
			}
		)
	}
}
```

Options :
- `reviewId`
- `autoplay`
- `showTranscript`
- `alwaysOpen`
- `listPage` : l'ecran est une liste de produits (comme `is-a-list-page` sur le web). Plusieurs widgets sur un meme ecran en font une liste de toute facon, mais seulement une fois le deuxieme charge : avec `listPage`, les stats du premier widget sont deja marquees `isList`

Plusieurs widgets sur un ecran comptent comme une seule page: une session, `printed` et `seen` une fois par produit, un seul `exit`. Un seul widget joue a la fois dans l'app.

## 5. Evenements Publics

Types exposes:
- `visible`
- `hidden`
- `playStarted`
- `playMilestone`
- `playPaused`
- `playStopped`
- `transcriptOpened`
- `transcriptClosed`
- `error`

Milestones, named after the web statistics (`statType` / `rawValue` is the web name):
- `played3Seconds` (`played-3-seconds`)
- `played25` (`played-25`)
- `played50` (`played-50`)
- `played75` (`played-75`)
- `played100` (`played-100`)

Reference:
- [Models.swift](../../mobile/ios-sdk/Sources/EkooSDK/Models.swift)

## 6. Erreurs Publiques

Erreurs notables:
- `notConfigured`
- `invalidProductId`
- `invalidBaseUrl`
- `network(message:)`
- `hidden(reason:)`
- `unsupportedPlatform(_:)`

Reference:
- [Errors.swift](../../mobile/ios-sdk/Sources/EkooSDK/Errors.swift)

## 7. Verification

Commande utile:

```bash
cd ekoo-mobile-sdk
swift test
```

```bash
xcodebuild -project mobile/demo-ios/EkooDemoIOS.xcodeproj -scheme EkooDemoIOS -configuration Debug -destination 'generic/platform=iOS Simulator' CODE_SIGNING_ALLOWED=NO CODE_SIGNING_REQUIRED=NO build
```
