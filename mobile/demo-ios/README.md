# Ekoo sample app: iOS

A SwiftUI app with one screen per way to show the widget:

| Screen | Shows | File |
|---|---|---|
| Fiche produit | the widget in a product page | [`ProductScreen.swift`](EkooDemoIOS/ProductScreen.swift) |
| Liste de produits | the widget on the cards of a product list, where some products have no review | [`ProductListScreen.swift`](EkooDemoIOS/ProductListScreen.swift) |
| Bulle flottante | the floating bubble | [`ProductScreen.swift`](EkooDemoIOS/ProductScreen.swift) |
| Écran UIKit | the widget in a `UIViewController` | [`ProductViewController.swift`](EkooDemoIOS/ProductViewController.swift) |

Open [`EkooDemoIOS.xcodeproj`](EkooDemoIOS.xcodeproj) in Xcode 16 or later and run it. To run it on an iPhone, choose your team in **Signing & Capabilities**. The app uses the SDK of this repository.

[`EkooDemoIOSApp.swift`](EkooDemoIOS/EkooDemoIOSApp.swift) configures the SDK at launch. To see your own reviews, replace the website identifier, the products' references and the widget styles in [`Shop.swift`](EkooDemoIOS/Shop.swift).

The SDK's events are printed in the Xcode console.
