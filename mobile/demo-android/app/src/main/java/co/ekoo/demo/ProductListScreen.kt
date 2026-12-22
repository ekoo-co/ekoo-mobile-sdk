package co.ekoo.demo

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.ekoo.sdk.model.EkooWidgetOptions
import co.ekoo.sdk.ui.EkooWidget

/** The widget on the cards of a product list. A product without a review only shows its picture. */
@Composable
fun ProductListScreen(products: List<Product>) {
	LazyColumn(
		modifier = Modifier.fillMaxSize().background(Color(0xFFF2F2F7)),
		contentPadding = PaddingValues(16.dp),
		verticalArrangement = Arrangement.spacedBy(16.dp)
	) {
		items(products, key = { it.id }) { product -> ProductCard(product) }
	}
}

@Composable
private fun ProductCard(product: Product) {
	Column(modifier = Modifier.clip(RoundedCornerShape(16.dp)).background(Color.White)) {
		Box(modifier = Modifier.fillMaxWidth().height(220.dp).background(product.background)) {
			Text(
				product.picture,
				fontSize = 88.sp,
				modifier = Modifier.align(Alignment.Center).padding(bottom = 48.dp).clearAndSetSemantics {}
			)
			EkooWidget(
				productId = product.ekooReference,
				locale = Shop.LOCALE,
				variant = Shop.LIST_STYLE,
				options = EkooWidgetOptions(listPage = true),
				onEvent = ::logEvent,
				modifier = Modifier.align(Alignment.BottomStart).padding(12.dp)
			)
		}
		Row(
			modifier = Modifier.fillMaxWidth().padding(16.dp),
			horizontalArrangement = Arrangement.SpaceBetween
		) {
			Text(product.name)
			Text(product.price, fontWeight = FontWeight.Bold)
		}
	}
}
