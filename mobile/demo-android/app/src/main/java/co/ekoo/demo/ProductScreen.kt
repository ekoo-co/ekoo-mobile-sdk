package co.ekoo.demo

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.ekoo.sdk.ui.EkooStickyWidget
import co.ekoo.sdk.ui.EkooWidget

/** The widget in a product page. */
@Composable
fun ProductScreen(product: Product) {
	Column(
		modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
		verticalArrangement = Arrangement.spacedBy(16.dp)
	) {
		ProductHeader(product)
		EkooWidget(
			productId = product.ekooReference,
			locale = Shop.LOCALE,
			variant = Shop.PAGE_STYLE,
			onEvent = ::logEvent
		)
		Text(Shop.PRODUCT_DETAILS)
	}
}

/** The floating bubble, over a product page. */
@Composable
fun StickyScreen(product: Product) {
	Box(modifier = Modifier.fillMaxSize()) {
		Column(
			modifier = Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
			verticalArrangement = Arrangement.spacedBy(16.dp)
		) {
			ProductHeader(product)
			Text(Shop.PRODUCT_DETAILS)
		}
		// Takes no room here: the bubble floats in its corner of the screen
		EkooStickyWidget(productId = product.ekooReference, locale = Shop.LOCALE, onEvent = ::logEvent)
	}
}

@Composable
private fun ProductHeader(product: Product) {
	Box(
		modifier = Modifier
			.fillMaxWidth()
			.height(260.dp)
			.background(product.background, RoundedCornerShape(12.dp))
			.clearAndSetSemantics {},
		contentAlignment = Alignment.Center
	) { Text(product.picture, fontSize = 110.sp) }
	Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
		Text(product.name, style = MaterialTheme.typography.headlineSmall)
		Text(product.price, style = MaterialTheme.typography.titleLarge)
	}
}
