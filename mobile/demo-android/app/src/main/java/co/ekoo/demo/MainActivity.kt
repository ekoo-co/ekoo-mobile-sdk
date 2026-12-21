package co.ekoo.demo

import androidx.compose.ui.text.font.FontFamily
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import android.content.Intent
import kotlinx.coroutines.delay
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Alignment
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.ui.text.font.FontWeight
import android.util.Log
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import co.ekoo.sdk.EkooEnvironment
import co.ekoo.sdk.EkooSdk
import co.ekoo.sdk.EkooWidgetVersion
import co.ekoo.sdk.model.EkooWidgetEvent
import co.ekoo.sdk.model.EkooWidgetOptions
import co.ekoo.sdk.ui.EkooStickyWidget
import co.ekoo.sdk.ui.EkooWidget

class MainActivity : ComponentActivity() {
	override fun onCreate(savedInstanceState: Bundle?) {
		super.onCreate(savedInstanceState)
		setContent {
			MaterialTheme {
				Surface(modifier = Modifier.fillMaxSize()) {
					val launch = DemoLaunch.from(intent)
					when {
						launch.gallery -> PresetGallery(launch)
						launch.listScenario -> ProductListScenario(launch)
						launch.scenario -> ProductPageScenario(launch)
						else -> DemoScreen(launch)
					}
				}
			}
		}
	}
}

/**
 * Launch overrides for development (`adb shell am start -n co.ekoo.demo/.MainActivity --es EKOO_BASE_URL ...`):
 * EKOO_BASE_URL, EKOO_WEBSITE_ID, EKOO_PRODUCT_ID, and the booleans (`--ez`) EKOO_AUTO_RENDER to render at
 * launch (widget first, configuration hidden), EKOO_ALWAYS_OPEN and EKOO_AUTOPLAY; EKOO_WIDGET_VERSION v5 to draw
 * widget 5.0.0, EKOO_STICKY to show its floating bubble instead.
 */
private data class DemoLaunch(
	val baseUrl: String?,
	val websiteId: String?,
	val productId: String?,
	val autoRender: Boolean,
	val alwaysOpen: Boolean,
	val autoplay: Boolean,
	val scenario: Boolean,
	val eagerScenario: Boolean,
	val swapScenario: Boolean,
	val listScenario: Boolean,
	val tapScenario: Boolean,
	val widgetVersion: EkooWidgetVersion,
	val sticky: Boolean = false,
	val gallery: Boolean = false,
	val presets: List<String>? = null,
	val gallerySticky: String? = null,
	val galleryFlags: String? = null,
	val galleryAutoplay: String? = null,
	val galleryVersion: EkooWidgetVersion = EkooWidgetVersion.V5
) {
	companion object {
		fun from(intent: android.content.Intent?) = DemoLaunch(
			baseUrl = intent?.getStringExtra("EKOO_BASE_URL"),
			websiteId = intent?.getStringExtra("EKOO_WEBSITE_ID"),
			productId = intent?.getStringExtra("EKOO_PRODUCT_ID"),
			autoRender = intent?.getBooleanExtra("EKOO_AUTO_RENDER", false) ?: false,
			alwaysOpen = intent?.getBooleanExtra("EKOO_ALWAYS_OPEN", false) ?: false,
			autoplay = intent?.getBooleanExtra("EKOO_AUTOPLAY", false) ?: false,
			scenario = intent?.getBooleanExtra("EKOO_SCENARIO", false) ?: false,
			eagerScenario = intent?.getBooleanExtra("EKOO_SCENARIO_EAGER", false) ?: false,
			swapScenario = intent?.getBooleanExtra("EKOO_SCENARIO_SWAP", false) ?: false,
			listScenario = intent?.getBooleanExtra("EKOO_SCENARIO_LIST", false) ?: false,
			tapScenario = intent?.getBooleanExtra("EKOO_SCENARIO_TAP", false) ?: false,
			widgetVersion = if (intent?.getStringExtra("EKOO_WIDGET_VERSION") == "v5") EkooWidgetVersion.V5 else EkooWidgetVersion.V4,
			sticky = intent?.getBooleanExtra("EKOO_STICKY", false) ?: false,
			gallery = intent?.getBooleanExtra("EKOO_GALLERY", false) ?: false,
			presets = intent?.getStringExtra("EKOO_PRESETS")?.split(","),
			gallerySticky = intent?.getStringExtra("EKOO_GALLERY_STICKY"),
			galleryFlags = intent?.getStringExtra("EKOO_GALLERY_FLAGS"),
			galleryAutoplay = intent?.getStringExtra("EKOO_GALLERY_AUTOPLAY"),
			galleryVersion = if (intent?.getStringExtra("EKOO_GALLERY_VERSION") == "v4") EkooWidgetVersion.V4 else EkooWidgetVersion.V5
		)
	}
}

@Composable
private fun DemoScreen(launch: DemoLaunch) {
	var baseUrl by rememberSaveable { mutableStateOf(launch.baseUrl ?: "https://app.ekoo.co") }
	var websiteId by rememberSaveable { mutableStateOf(launch.websiteId ?: "393788c2-e083-470d-8bcd-79c08653e687") }
	var productId by rememberSaveable { mutableStateOf(launch.productId ?: "homepage_ekoo_johann") }
	var locale by rememberSaveable { mutableStateOf("fr") }
	var variant by rememberSaveable { mutableStateOf("default") }
	var renderNonce by rememberSaveable { mutableIntStateOf(0) }
	var isConfigured by rememberSaveable { mutableStateOf(false) }
	val events = remember { mutableStateListOf<String>() }

	if (launch.autoRender) {
		LaunchedEffect(Unit) {
			if (!isConfigured) {
				EkooSdk.configure(baseUrl = baseUrl, websiteId = websiteId, widgetVersion = launch.widgetVersion)
				renderNonce += 1
				isConfigured = true
			}
		}
	}

	Column(
		modifier = Modifier
			.fillMaxSize()
			.safeDrawingPadding()
			.padding(16.dp),
		verticalArrangement = Arrangement.spacedBy(12.dp)
	) {
		Text("Ekoo Android SDK Demo", style = MaterialTheme.typography.headlineSmall)
		if (!launch.autoRender) {
		Text(
			"Cette app intègre le module local :sdk comme le ferait un client Android.",
			style = MaterialTheme.typography.bodyMedium
		)

		// Ekoo's environments; another server is typed in
		Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
			listOf("Production" to EkooEnvironment.Production, "Préproduction" to EkooEnvironment.Preproduction).forEach { (label, environment) ->
				FilterChip(
					selected = EkooEnvironment.of(baseUrl) == environment,
					onClick = { baseUrl = environment.baseUrl },
					label = { Text(label) }
				)
			}
		}
		OutlinedTextField(
			value = baseUrl,
			onValueChange = { baseUrl = it },
			label = { Text("Serveur") },
			modifier = Modifier.fillMaxWidth(),
			singleLine = true
		)
		OutlinedTextField(
			value = websiteId,
			onValueChange = { websiteId = it },
			label = { Text("Website ID") },
			modifier = Modifier.fillMaxWidth(),
			singleLine = true
		)
		Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
			OutlinedTextField(
				value = productId,
				onValueChange = { productId = it },
				label = { Text("Product ID") },
				modifier = Modifier.weight(1f),
				singleLine = true
			)
			OutlinedTextField(
				value = locale,
				onValueChange = { locale = it },
				label = { Text("Locale") },
				modifier = Modifier.weight(1f),
				singleLine = true
			)
		}
		OutlinedTextField(
			value = variant,
			onValueChange = { variant = it },
			label = { Text("Variant") },
			modifier = Modifier.fillMaxWidth(),
			singleLine = true
		)

		Button(
			onClick = {
				EkooSdk.configure(baseUrl = baseUrl, websiteId = websiteId, widgetVersion = launch.widgetVersion)
				events.clear()
				renderNonce += 1
				isConfigured = true
			},
			modifier = Modifier.fillMaxWidth()
		) {
			Text("Configurer et rendre le widget")
		}
		}

		if (isConfigured) {
			HorizontalDivider()
			EkooWidgetHost(
				key = renderNonce,
				sticky = launch.sticky,
				productId = productId,
				locale = locale,
				variant = variant,
				options = EkooWidgetOptions(
					alwaysOpen = launch.alwaysOpen,
					autoplay = launch.autoplay
				),
				onEvent = { event ->
					events.add(0, formatEvent(event))
					if (events.size > 25) {
						events.removeLast()
					}
				}
			)
		}

		HorizontalDivider()
		Text("Evenements SDK", style = MaterialTheme.typography.titleMedium)
		LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
			items(events) { entry ->
				Text(entry, style = MaterialTheme.typography.bodySmall)
			}
		}
	}
}

@Composable
private fun EkooWidgetHost(
	key: Int,
	sticky: Boolean,
	productId: String,
	locale: String,
	variant: String,
	options: EkooWidgetOptions,
	onEvent: (EkooWidgetEvent) -> Unit
) {
	key(key) {
		if (sticky) {
			// Takes no room here: the bubble floats in its corner of the screen
			Text("Bulle sticky : en coin d'écran")
			EkooStickyWidget(
				productId = productId,
				locale = locale,
				variant = variant,
				options = options,
				onEvent = onEvent
			)
		} else {
			EkooWidget(
				productId = productId,
				locale = locale,
				variant = variant,
				options = options,
				onEvent = onEvent
			)
		}
	}
}

private fun formatEvent(event: EkooWidgetEvent): String {
	val parts = listOfNotNull(
		event.type.name,
		event.productInternalId,
		event.reviewId,
		event.reason,
		event.milestone?.name,
		event.review?.let { "review: ${it.reviewer.fullName}" }
	)
	return parts.joinToString(" | ")
}

/**
 * EKOO_SCENARIO: a product page whose widget starts below the fold, in a LazyColumn like a real app screen
 * (with EKOO_SCENARIO_EAGER, in a scrolling Column whose items are all composed at once; with
 * EKOO_SCENARIO_SWAP, the second screen replaces the page in place, `if`-style, instead of an activity).
 * A script scrolls to the widget, far away, back, opens a second screen and comes back, and logs each step
 * and SDK event (`adb logcat -s EKOO_SCENARIO`), to check the `seen` stat, playback and the widget's
 * survival against the stats log.
 */
@Composable
private fun ProductPageScenario(launch: DemoLaunch) {
	val listState = rememberLazyListState()
	val scrollState = rememberScrollState()
	var widgetTop by remember { mutableIntStateOf(0) }
	var swapped by remember { mutableStateOf(false) }
	val context = LocalContext.current
	val options = remember { EkooWidgetOptions(autoplay = launch.autoplay) }
	remember {
		EkooSdk.configure(
			baseUrl = launch.baseUrl ?: "https://app.ekoo.co",
			websiteId = launch.websiteId ?: "393788c2-e083-470d-8bcd-79c08653e687",
			widgetVersion = launch.widgetVersion
		)
	}
	LaunchedEffect(Unit) {
		suspend fun step(name: String, afterMs: Long) {
			delay(afterMs)
			Log.i("EKOO_SCENARIO", "step $name")
		}
		step("start (widget below the fold)", 0)
		step("scroll to widget", 4000)
		if (launch.eagerScenario) scrollState.animateScrollTo(widgetTop - 400) else listState.animateScrollToItem(WIDGET_INDEX, -400)
		step("scroll far away", 6000)
		if (launch.eagerScenario) scrollState.animateScrollTo(scrollState.maxValue) else listState.animateScrollToItem(WIDGET_INDEX + 40)
		step("scroll back to widget", 6000)
		if (launch.eagerScenario) scrollState.animateScrollTo(widgetTop - 400) else listState.animateScrollToItem(WIDGET_INDEX, -400)
		step("open second screen", 4000)
		if (launch.swapScenario) swapped = true else context.startActivity(Intent(context, CartActivity::class.java))
		step("back to product page", 4000)
		swapped = false
		step("done", 4000)
	}
	Column(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
		Text("Fiche produit", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(16.dp))
		val widget: @Composable () -> Unit = {
			EkooWidget(
				productId = launch.productId ?: "homepage_ekoo_johann",
				locale = "fr",
				options = options,
				onEvent = { event ->
					Log.i("EKOO_SCENARIO", "event ${event.type.name} ${event.reason ?: ""} ${event.milestone?.name ?: ""}")
				}
			)
		}
		if (swapped) {
			Text("Panier", style = MaterialTheme.typography.headlineLarge, modifier = Modifier.padding(16.dp))
		} else if (launch.eagerScenario) {
			Column(modifier = Modifier.fillMaxSize().verticalScroll(scrollState)) {
				ProductPhoto()
				repeat(12) { index -> ProductRow("Caractéristique ${index + 1} : texte de fiche produit") }
				Box(modifier = Modifier.onGloballyPositioned { widgetTop = it.positionInParent().y.toInt() }) { widget() }
				repeat(40) { index -> ProductRow("Avis client ${index + 1}") }
			}
		} else {
			LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
				item { ProductPhoto() }
				items(12) { index -> ProductRow("Caractéristique ${index + 1} : texte de fiche produit") }
				item(key = "widget") { widget() }
				items(40) { index -> ProductRow("Avis client ${index + 1}") }
			}
		}
	}
}

/**
 * EKOO_SCENARIO_LIST: a list page with three widgets in a LazyColumn, the first and last with autoplay. A script
 * scrolls to the last (which starts and pauses the first), far away (it keeps playing), back to the second, then
 * replaces the list in place: the widget playing stops, and the page sends its exit. Logs like [ProductPageScenario].
 */
@Composable
private fun ProductListScenario(launch: DemoLaunch) {
	val listState = rememberLazyListState()
	var swapped by remember { mutableStateOf(false) }
	remember {
		EkooSdk.configure(
			baseUrl = launch.baseUrl ?: "https://app.ekoo.co",
			websiteId = launch.websiteId ?: "393788c2-e083-470d-8bcd-79c08653e687",
			widgetVersion = launch.widgetVersion
		)
	}
	// With EKOO_SCENARIO_TAP: no autoplay nor script, the widgets close together, to be played by taps
	val products = listOf("p-avatar" to true, "p-glass+open" to false, "p-studio" to true)
		.map { (id, autoplay) -> id to (autoplay && !launch.tapScenario) }
	val rowsBetween = if (launch.tapScenario) 1 else 15
	LaunchedEffect(Unit) {
		if (launch.tapScenario) return@LaunchedEffect
		suspend fun step(name: String, afterMs: Long) {
			delay(afterMs)
			Log.i("EKOO_SCENARIO", "step $name")
		}
		step("start (first widget autoplays)", 0)
		step("scroll to the last widget (autoplays)", 6000)
		listState.animateScrollToItem(2 * 15 + 2, -300)
		step("scroll far away", 6000)
		listState.animateScrollToItem(2 * 15 + 30)
		step("scroll back to the second widget (idle)", 5000)
		listState.animateScrollToItem(16, -300)
		step("replace the list in place", 4000)
		swapped = true
		step("done", 4000)
	}
	Column(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
		Text("Liste produits", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(16.dp))
		if (swapped) {
			Text("Panier", style = MaterialTheme.typography.headlineLarge, modifier = Modifier.padding(16.dp))
		} else {
			LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
				products.forEachIndexed { index, (productId, autoplay) ->
					item(key = productId) {
						Column {
							Text("Produit ${index + 1}", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(16.dp))
							EkooWidget(
								productId = productId,
								locale = "fr",
								options = remember { EkooWidgetOptions(autoplay = autoplay) },
								onEvent = { event ->
									Log.i("EKOO_SCENARIO", "event $productId ${event.type.name} ${event.milestone?.name ?: ""}")
								}
							)
						}
					}
					items(rowsBetween) { row -> ProductRow("Produit ${index + 1}, ligne ${row + 1}") }
				}
				items(40) { row -> ProductRow("Bas de page ${row + 1}") }
			}
		}
	}
}

@Composable
private fun ProductPhoto() {
	Box(
		modifier = Modifier.fillMaxWidth().height(320.dp).padding(16.dp)
			.background(Color(0xFFE0E0E0), RoundedCornerShape(12.dp)),
		contentAlignment = Alignment.Center
	) { Text("Photo produit") }
}

@Composable
private fun ProductRow(text: String) {
	Text(text, modifier = Modifier.padding(16.dp))
}

/** The scenario's second screen: a separate activity, so the product page is stopped, then back after 4 s. */
class CartActivity : ComponentActivity() {
	override fun onCreate(savedInstanceState: Bundle?) {
		super.onCreate(savedInstanceState)
		setContent {
			MaterialTheme {
				Surface(modifier = Modifier.fillMaxSize()) {
					Box(contentAlignment = Alignment.Center) {
						Text("Panier", style = MaterialTheme.typography.headlineLarge)
					}
				}
			}
		}
		window.decorView.postDelayed({ finish() }, 4000)
	}
}

private const val WIDGET_INDEX = 13

// ─── Preset gallery ──────────────────────────────────────────────────────────

/** The backoffice's widget 5.0.0 presets (`WIDGET_V5_STARTERS`), in page and as sticky bubbles */
private val GALLERY_IN_PAGE = listOf(
	"avatar", "portrait", "eclipse", "glass", "liquid", "chrono", "borderless", "impulsion", "atelier",
	"studio", "editorial", "end-avatar", "island", "story", "ring", "pill", "duet", "chip"
)
/** A green look on a few presets (`da-vert*`, served by the gallery server), shown first */
private val GALLERY_VERT = listOf(
	"avatar+da-vert", "avatar+da-vert2+thomas",
	// The options with the photo at the end, four ways (a trial: `actionsLayout`)
	"avatar+da-vert-bout+thomas", "avatar+da-vert-bout+thomas+act-before", "avatar+da-vert-bout+thomas+act-after",
	// The photo at the start, set into the button: the options in the pill (the default), or the chevron
	"avatar+da-vert-gauche+thomas", "avatar+da-vert-gauche+thomas+act-before",
	"avatar+da-vert3", "avatar+da-vert-ligne",
	"avatar+da-vert-doux+thomas", "avatar+da-vert-nuit", "avatar+da-vert-inverse+thomas", "avatar+da-vert-epure"
)

/** Widget 4.0.0: the demo product's config and a few changes of it (`v4-*`, served by the gallery server) */
private val GALLERY_V4 = listOf("reel", "grand", "ouvert", "blanc", "inverse", "photo", "court")

private val GALLERY_STICKY = listOf("glass", "liquid", "flat", "atelier", "editorial", "satin", "matte", "reflet")

/**
 * EKOO_GALLERY (`--ez`): every widget 5.0.0 preset, one under the other, and a bar to show the sticky bubble of
 * each sticky preset. Products `p-<preset>` (in page) and `s-<preset>` (bubble) are served by a local gallery
 * server (EKOO_BASE_URL). EKOO_PRESETS=a,b+mw-280 keeps some, in that order, with their own flags; EKOO_GALLERY_STICKY=<preset> shows that bubble at launch;
 * EKOO_GALLERY_FLAGS=nophoto+hook is added to each product; EKOO_GALLERY_AUTOPLAY=<preset> plays that one at launch.
 * EKOO_GALLERY_VERSION=v4 opens it on the widget 4.0.0 variants; a bar switches between both.
 */
@Composable
private fun PresetGallery(launch: DemoLaunch) {
	var version by rememberSaveable { mutableStateOf(launch.galleryVersion) }
	// Configured again on a switch, before the widgets below load
	remember(version) {
		EkooSdk.configure(
			baseUrl = launch.baseUrl ?: "http://localhost:8789",
			websiteId = launch.websiteId ?: "393788c2-e083-470d-8bcd-79c08653e687",
			widgetVersion = version
		)
	}
	// In the order given; a preset may carry its own server flags (`glass+mw-280`)
	val presets = when {
		version == EkooWidgetVersion.V4 -> GALLERY_V4.map { "avatar+v4-$it" }
		launch.presets != null -> launch.presets.filter { it.substringBefore("+") in GALLERY_IN_PAGE }
		else -> GALLERY_VERT + GALLERY_IN_PAGE
	}
	val flags = launch.galleryFlags?.let { "+$it" }.orEmpty()
	var stickyPreset by rememberSaveable { mutableStateOf(launch.gallerySticky) }
	Box(Modifier.fillMaxSize().background(Color(0xFFF5F5FA))) {
		Column(Modifier.fillMaxSize().safeDrawingPadding()) {
			Row(
				modifier = Modifier
					.fillMaxWidth()
					.background(Color.White)
					.horizontalScroll(rememberScrollState())
					.padding(horizontal = 16.dp, vertical = 10.dp),
				horizontalArrangement = Arrangement.spacedBy(8.dp)
			) {
				// Every widget back to its closed state: the screen again, with new widgets (their models go with it)
				val activity = LocalContext.current as? android.app.Activity
				GalleryChip("↻", false) {
					activity?.let {
						val again = Intent(it.intent)
							.putExtra("EKOO_GALLERY_VERSION", if (version == EkooWidgetVersion.V4) "v4" else "v5")
							.apply {
								removeExtra("EKOO_GALLERY_AUTOPLAY")
								stickyPreset?.let { preset -> putExtra("EKOO_GALLERY_STICKY", preset) } ?: removeExtra("EKOO_GALLERY_STICKY")
							}
						it.finish()
						it.overridePendingTransition(0, 0)
						it.startActivity(again)
						it.overridePendingTransition(0, 0)
					}
				}
				GalleryChip("v5", version == EkooWidgetVersion.V5) { version = EkooWidgetVersion.V5 }
				GalleryChip("v4", version == EkooWidgetVersion.V4) { version = EkooWidgetVersion.V4 }
				Spacer(Modifier.width(8.dp))
				GalleryChip("sans bulle", stickyPreset == null) { stickyPreset = null }
				for (preset in GALLERY_STICKY) GalleryChip(preset, stickyPreset == preset) { stickyPreset = preset }
			}
			Column(
				modifier = Modifier
					.fillMaxSize()
					.verticalScroll(rememberScrollState())
					.padding(16.dp)
					.padding(bottom = 120.dp),
				verticalArrangement = Arrangement.spacedBy(22.dp)
			) {
				Text(
					if (version == EkooWidgetVersion.V4) "Widget 4.0.0" else "Presets widget 5.0.0",
					style = MaterialTheme.typography.titleLarge
				)
				var section: String? = null
				for (preset in presets) {
					// A clear break between the groups of trial layouts (the photo at the end, at the start)
					val group = gallerySection(preset)
					if (group != null && group != section) {
						section = group
						key(group) {
							Column(Modifier.padding(top = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
								Box(Modifier.fillMaxWidth().height(2.dp).background(Color(0xFF1A1A1A)))
								Text(group, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
							}
						}
					}
					key(version, preset) {
						Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
							Text(
								galleryLabel(preset),
								style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
								color = Color(0xFF64748B)
							)
							EkooWidget(
								productId = "p-$preset$flags",
								locale = "fr",
								options = EkooWidgetOptions(autoplay = preset == launch.galleryAutoplay)
							)
						}
					}
				}
			}
		}
		stickyPreset?.let { preset ->
			key(preset) { EkooStickyWidget(productId = "s-$preset$flags", locale = "fr") }
		}
	}
}

/** The group a trial preset belongs to, shown as a header over it */
private fun gallerySection(preset: String): String? = when {
	preset.contains("da-vert-bout") -> "Photo à droite"
	preset.contains("da-vert-gauche") -> "Photo à gauche, dans le bouton"
	else -> null
}

/** A preset's name over its widget, the options' layout in words */
private fun galleryLabel(preset: String): String {
	val name = preset.removePrefix("avatar+").replace("+thomas", "").substringBefore("+act-").uppercase()
	val actions = when (preset.substringAfter("+act-", "")) {
		"after" -> " · chevron après la photo"
		"before" -> if (preset.contains("da-vert-bout")) " · chevron avant la photo" else " · chevron"
		"stacked" -> " · vitesse et transcription dans le widget"
		// The default: the speed and the transcript in the pill
		else -> if (preset.contains("da-vert-bout") || preset.contains("da-vert-gauche")) " · vitesse et transcription dans le widget (défaut)" else ""
	}
	return name + actions
}

@Composable
private fun GalleryChip(title: String, selected: Boolean, onClick: () -> Unit) {
	Text(
		title,
		modifier = Modifier
			.background(if (selected) Color.Black else Color(0xFFEBEBEB), RoundedCornerShape(50))
			.clickable(onClick = onClick)
			.padding(horizontal = 12.dp, vertical = 6.dp),
		color = if (selected) Color.White else Color.Black,
		style = MaterialTheme.typography.labelLarge
	)
}
