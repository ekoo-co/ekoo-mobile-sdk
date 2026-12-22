import SwiftUI

/// Ekoo's demo website: replace its identifier, and the products' references, with yours.
enum Shop {
	static let websiteId = "393788c2-e083-470d-8bcd-79c08653e687"
	static let locale = "fr"

	/// The widget's styles, by their reference in the backoffice: one for a product page, one for a list
	static let pageStyle = "app-fiche"
	static let listStyle = "app-liste"

	/// The reference of a product with an audio review, and of one without: its widget takes no room
	private static let withReview = "homepage_ekoo_johann"
	private static let withoutReview = "demo-sans-avis"

	static let coffee = Product(id: 1, ekooReference: withReview, name: "Café en grains bio, 1 kg", price: "14,90 €", picture: "☕️", tint: 0xF0E4D8)

	static let products = [
		coffee,
		Product(id: 2, ekooReference: withReview, name: "Miel de lavande, 250 g", price: "7,50 €", picture: "🍯", tint: 0xFCE9BD),
		Product(id: 3, ekooReference: withoutReview, name: "Pain de campagne, 500 g", price: "2,40 €", picture: "🍞", tint: 0xF8EBCF),
		Product(id: 4, ekooReference: withoutReview, name: "Tomates grappe, 1 kg", price: "3,20 €", picture: "🍅", tint: 0xFBDDD8),
		Product(id: 5, ekooReference: withoutReview, name: "Comté 12 mois, 300 g", price: "6,90 €", picture: "🧀", tint: 0xFDF1C4),
		Product(id: 6, ekooReference: withoutReview, name: "Citrons, lot de 4", price: "1,95 €", picture: "🍋", tint: 0xEEF4C8),
	]

	static let productDetails = "Une torréfaction lente pour un café rond, aux notes de cacao et de fruits rouges. Convient aux machines à grains, au filtre et à la cafetière italienne."
}

struct Product: Identifiable {
	let id: Int
	/// The product's reference in the Ekoo catalog
	let ekooReference: String
	let name: String
	let price: String
	let picture: String
	/// The picture's background, as 0xRRGGBB
	let tint: UInt32

	var background: Color {
		Color(
			red: Double(tint >> 16 & 0xFF) / 255,
			green: Double(tint >> 8 & 0xFF) / 255,
			blue: Double(tint & 0xFF) / 255
		)
	}
}
