import EkooSDK
import SwiftUI

struct ContentView: View {
	var body: some View {
		NavigationStack {
			List {
				NavigationLink("Fiche produit") { ProductScreen(product: Shop.coffee) }
				NavigationLink("Liste de produits") { ProductListScreen(products: Shop.products) }
				NavigationLink("Bulle flottante") { StickyScreen(product: Shop.coffee) }
				NavigationLink("Écran UIKit") { UIKitProductScreen(product: Shop.coffee).ignoresSafeArea() }
			}
			.navigationTitle("Ekoo")
		}
	}
}

/// Your app can react to these events or send them to its analytics tool. Ekoo's statistics do not need them.
func logEvent(_ event: EkooWidgetEvent) {
	let details = [event.type.rawValue, event.milestone?.statType, event.reason]
	print("[Ekoo]", details.compactMap { $0 }.joined(separator: " "))
}
