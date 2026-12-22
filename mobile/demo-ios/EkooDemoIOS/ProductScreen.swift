import EkooSDK
import SwiftUI

/// The widget in a product page.
struct ProductScreen: View {
	let product: Product

	var body: some View {
		ScrollView {
			VStack(alignment: .leading, spacing: 16) {
				ProductHeader(product: product)
				EkooWidgetView(
					productId: product.ekooReference,
					locale: Shop.locale,
					variant: Shop.pageStyle,
					onEvent: logEvent
				)
				Text(Shop.productDetails)
			}
			.padding()
		}
	}
}

/// The floating bubble, over a product page.
struct StickyScreen: View {
	let product: Product

	var body: some View {
		ScrollView {
			VStack(alignment: .leading, spacing: 16) {
				ProductHeader(product: product)
				Text(Shop.productDetails)
			}
			.padding()
		}
		// Takes no room: the bubble floats in its corner of the screen
		.background {
			EkooStickyWidget(productId: product.ekooReference, locale: Shop.locale, onEvent: logEvent)
		}
	}
}

private struct ProductHeader: View {
	let product: Product

	var body: some View {
		Text(product.picture)
			.font(.system(size: 120))
			.frame(maxWidth: .infinity, minHeight: 260)
			.background(product.background, in: RoundedRectangle(cornerRadius: 12))
			.accessibilityHidden(true)
		VStack(alignment: .leading, spacing: 4) {
			Text(product.name).font(.title2.bold())
			Text(product.price).font(.title3)
		}
	}
}
