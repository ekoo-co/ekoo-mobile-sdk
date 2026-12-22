package co.ekoo.demo

import androidx.compose.ui.graphics.Color

/** Ekoo's demo website: replace its identifier, and the products' references, with yours. */
object Shop {
	const val WEBSITE_ID = "393788c2-e083-470d-8bcd-79c08653e687"
	const val LOCALE = "fr"

	/** The widget's styles, by their reference in the backoffice: one for a product page, one for a list */
	const val PAGE_STYLE = "app-fiche"
	const val LIST_STYLE = "app-liste"

	/** The reference of a product with an audio review, and of one without: its widget takes no room */
	private const val WITH_REVIEW = "homepage_ekoo_johann"
	private const val WITHOUT_REVIEW = "demo-sans-avis"

	val coffee = Product(1, WITH_REVIEW, "Café en grains bio, 1 kg", "14,90 €", "☕", Color(0xFFF0E4D8))

	val products = listOf(
		coffee,
		Product(2, WITH_REVIEW, "Miel de lavande, 250 g", "7,50 €", "🍯", Color(0xFFFCE9BD)),
		Product(3, WITHOUT_REVIEW, "Pain de campagne, 500 g", "2,40 €", "🍞", Color(0xFFF8EBCF)),
		Product(4, WITHOUT_REVIEW, "Tomates grappe, 1 kg", "3,20 €", "🍅", Color(0xFFFBDDD8)),
		Product(5, WITHOUT_REVIEW, "Comté 12 mois, 300 g", "6,90 €", "🧀", Color(0xFFFDF1C4)),
		Product(6, WITHOUT_REVIEW, "Citrons, lot de 4", "1,95 €", "🍋", Color(0xFFEEF4C8))
	)

	const val PRODUCT_DETAILS = "Une torréfaction lente pour un café rond, aux notes de cacao et de fruits rouges. " +
		"Convient aux machines à grains, au filtre et à la cafetière italienne."
}

/** [ekooReference] is the product's reference in the Ekoo catalog. */
data class Product(
	val id: Int,
	val ekooReference: String,
	val name: String,
	val price: String,
	val picture: String,
	val background: Color
)
