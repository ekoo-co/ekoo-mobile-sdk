import EkooSDK
import SwiftUI

/// The widget on the cards of a product list. A product without a review only shows its picture.
struct ProductListScreen: View {
	let products: [Product]

	var body: some View {
		ScrollView {
			LazyVStack(spacing: 16) {
				ForEach(products) { product in
					ProductCard(product: product)
				}
			}
			.padding()
		}
		.background(Color(.systemGroupedBackground))
	}
}

private struct ProductCard: View {
	let product: Product

	var body: some View {
		VStack(alignment: .leading, spacing: 0) {
			Text(product.picture)
				.font(.system(size: 96))
				.accessibilityHidden(true)
				.padding(.bottom, 48)
				.frame(maxWidth: .infinity, minHeight: 220)
				.background(product.background)
				.overlay(alignment: .bottom) {
					EkooWidgetView(
						productId: product.ekooReference,
						locale: Shop.locale,
						variant: Shop.listStyle,
						options: EkooWidgetOptions(listPage: true),
						onEvent: logEvent
					)
					.padding(12)
				}
			HStack(alignment: .firstTextBaseline) {
				Text(product.name)
				Spacer()
				Text(product.price).bold()
			}
			.padding()
		}
		.background(Color(.secondarySystemGroupedBackground))
		.clipShape(RoundedRectangle(cornerRadius: 16))
	}
}
