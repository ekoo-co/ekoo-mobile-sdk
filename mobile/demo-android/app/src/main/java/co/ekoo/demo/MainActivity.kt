package co.ekoo.demo

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import co.ekoo.sdk.EkooEnvironment
import co.ekoo.sdk.EkooSdk
import co.ekoo.sdk.EkooWidgetVersion
import co.ekoo.sdk.model.EkooWidgetEvent
import co.ekoo.sdk.ui.EkooStickyWidget
import co.ekoo.sdk.ui.EkooWidget

/** Ekoo's demo website and product: replace them with yours. */
private const val WEBSITE_ID = "393788c2-e083-470d-8bcd-79c08653e687"
private const val PRODUCT_ID = "homepage_ekoo_johann"
private const val LOCALE = "fr"

class MainActivity : ComponentActivity() {
	override fun onCreate(savedInstanceState: Bundle?) {
		super.onCreate(savedInstanceState)
		// Once, before the first widget. EKOO_BASE_URL (`adb shell am start ... --es EKOO_BASE_URL <url>`) points the
		// demo at another server.
		EkooSdk.configure(
			environment = intent.getStringExtra("EKOO_BASE_URL")?.let { EkooEnvironment.Custom(it) }
				?: EkooEnvironment.Production,
			websiteId = WEBSITE_ID,
			widgetVersion = EkooWidgetVersion.V5,
			logger = { event -> Log.d("Ekoo", "${event.level}: ${event.message}") }
		)
		setContent {
			MaterialTheme {
				Surface(modifier = Modifier.fillMaxSize()) {
					DemoScreen()
				}
			}
		}
	}
}

@Composable
private fun DemoScreen() {
	var tab by rememberSaveable { mutableIntStateOf(0) }
	Column(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
		TabRow(selectedTabIndex = tab) {
			Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Fiche produit") })
			Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Bulle") })
		}
		when (tab) {
			0 -> ProductPage()
			else -> StickyPage()
		}
	}
}

/** The widget inside the page, between the product's details. */
@Composable
private fun ProductPage() {
	ProductList {
		item {
			EkooWidget(productId = PRODUCT_ID, locale = LOCALE, onEvent = ::logEvent)
		}
	}
}

/** The floating bubble, over the page: it takes no room in the list. */
@Composable
private fun StickyPage() {
	Box(modifier = Modifier.fillMaxSize()) {
		ProductList()
		EkooStickyWidget(productId = PRODUCT_ID, locale = LOCALE, onEvent = ::logEvent)
	}
}

@Composable
private fun ProductList(widget: LazyListScope.() -> Unit = {}) {
	LazyColumn(
		modifier = Modifier.fillMaxSize(),
		contentPadding = PaddingValues(16.dp),
		verticalArrangement = Arrangement.spacedBy(16.dp)
	) {
		item {
			Box(
				modifier = Modifier
					.fillMaxWidth()
					.height(280.dp)
					.background(Color(0xFFE8E8EC), RoundedCornerShape(12.dp)),
				contentAlignment = Alignment.Center
			) { Text("Photo produit") }
		}
		item { Text("Nom du produit", style = MaterialTheme.typography.headlineSmall) }
		widget()
		items(8) { index ->
			Text("Caractéristique ${index + 1} du produit.", style = MaterialTheme.typography.bodyMedium)
		}
	}
}

private fun logEvent(event: EkooWidgetEvent) {
	Log.d("Ekoo", listOfNotNull(event.type.name, event.reason, event.milestone?.name).joinToString(" "))
}
