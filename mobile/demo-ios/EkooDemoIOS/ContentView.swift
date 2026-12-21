import SwiftUI
import EkooSDK

/// Ekoo's demo website and product: replace them with yours.
enum DemoProduct {
	static let websiteId = "393788c2-e083-470d-8bcd-79c08653e687"
	static let productId = "homepage_ekoo_johann"
	static let locale = "fr"
}

struct ContentView: View {
	var body: some View {
		TabView {
			ProductPageView()
				.tabItem { Label("Fiche produit", systemImage: "bag") }
			StickyPageView()
				.tabItem { Label("Bulle", systemImage: "bubble.left") }
		}
	}
}

/// The widget inside the page, between the product's details.
struct ProductPageView: View {
	var body: some View {
		ProductDetails {
			EkooWidgetView(productId: DemoProduct.productId, locale: DemoProduct.locale, onEvent: logEvent)
		}
	}
}

/// The floating bubble, over the page: it takes no room in the page.
struct StickyPageView: View {
	var body: some View {
		ZStack {
			ProductDetails { EmptyView() }
			EkooStickyWidget(productId: DemoProduct.productId, locale: DemoProduct.locale, onEvent: logEvent)
		}
	}
}

private struct ProductDetails<Widget: View>: View {
	@ViewBuilder let widget: () -> Widget

	var body: some View {
		ScrollView {
			VStack(alignment: .leading, spacing: 16) {
				RoundedRectangle(cornerRadius: 12)
					.fill(Color(white: 0.91))
					.frame(height: 280)
					.overlay(Text("Photo produit").foregroundStyle(.secondary))
				Text("Nom du produit")
					.font(.title2.bold())
				widget()
				ForEach(1...8, id: \.self) { index in
					Text("Caractéristique \(index) du produit.")
				}
			}
			.padding(16)
		}
	}
}

private func logEvent(_ event: EkooWidgetEvent) {
	print("[Ekoo]", [event.type.rawValue, event.reason, event.milestone?.rawValue].compactMap { $0 }.joined(separator: " "))
}
