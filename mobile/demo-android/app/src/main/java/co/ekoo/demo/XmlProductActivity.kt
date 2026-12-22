package co.ekoo.demo

import android.graphics.Color.TRANSPARENT
import android.os.Bundle
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.ui.platform.ComposeView
import co.ekoo.sdk.ui.EkooWidget

/** The widget in a screen built with an XML layout. */
class XmlProductActivity : ComponentActivity() {
	override fun onCreate(savedInstanceState: Bundle?) {
		super.onCreate(savedInstanceState)
		val lightBars = SystemBarStyle.light(TRANSPARENT, TRANSPARENT)
		enableEdgeToEdge(statusBarStyle = lightBars, navigationBarStyle = lightBars)
		setContentView(R.layout.activity_product)

		val product = Shop.coffee
		findViewById<TextView>(R.id.product_name).text = product.name
		findViewById<TextView>(R.id.product_price).text = product.price
		findViewById<TextView>(R.id.product_details).text = Shop.PRODUCT_DETAILS
		findViewById<ComposeView>(R.id.ekoo_widget).setContent {
			EkooWidget(
				productId = product.ekooReference,
				locale = Shop.LOCALE,
				variant = Shop.PAGE_STYLE,
				onEvent = ::logEvent
			)
		}
	}
}
