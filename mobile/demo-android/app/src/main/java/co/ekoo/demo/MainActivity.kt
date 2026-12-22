package co.ekoo.demo

import android.content.Intent
import android.graphics.Color.TRANSPARENT
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

class MainActivity : ComponentActivity() {
	override fun onCreate(savedInstanceState: Bundle?) {
		super.onCreate(savedInstanceState)
		val lightBars = SystemBarStyle.light(TRANSPARENT, TRANSPARENT)
		enableEdgeToEdge(statusBarStyle = lightBars, navigationBarStyle = lightBars)
		setContent {
			MaterialTheme(colorScheme = lightColorScheme(primary = Color.Black, surface = Color.White)) {
				Surface(modifier = Modifier.fillMaxSize()) {
					DemoScreen(onOpenXmlScreen = { startActivity(Intent(this, XmlProductActivity::class.java)) })
				}
			}
		}
	}
}

@Composable
private fun DemoScreen(onOpenXmlScreen: () -> Unit) {
	var tab by rememberSaveable { mutableIntStateOf(0) }
	Column(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
		TabRow(selectedTabIndex = tab) {
			Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Produit") })
			Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Liste") })
			Tab(selected = tab == 2, onClick = { tab = 2 }, text = { Text("Bulle") })
			// Its own activity, as in an app that still has XML screens
			Tab(selected = false, onClick = onOpenXmlScreen, text = { Text("Vues XML") })
		}
		when (tab) {
			0 -> ProductScreen(Shop.coffee)
			1 -> ProductListScreen(Shop.products)
			else -> StickyScreen(Shop.coffee)
		}
	}
}
