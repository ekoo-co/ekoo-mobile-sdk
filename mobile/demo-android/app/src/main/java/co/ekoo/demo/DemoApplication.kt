package co.ekoo.demo

import android.app.Application
import android.util.Log
import co.ekoo.sdk.EkooEnvironment
import co.ekoo.sdk.EkooSdk
import co.ekoo.sdk.EkooWidgetVersion
import co.ekoo.sdk.model.EkooWidgetEvent

class DemoApplication : Application() {
	override fun onCreate() {
		super.onCreate()
		// Once, before the first widget
		EkooSdk.configure(
			environment = EkooEnvironment.Production,
			websiteId = Shop.WEBSITE_ID,
			widgetVersion = EkooWidgetVersion.V5,
			logger = { event -> Log.d(TAG, "${event.level}: ${event.message}") }
		)
	}
}

/** Your app can react to these events or send them to its analytics tool. Ekoo's statistics do not need them. */
fun logEvent(event: EkooWidgetEvent) {
	Log.d(TAG, listOfNotNull(event.type.name, event.milestone?.statType, event.reason).joinToString(" "))
}

private const val TAG = "Ekoo"
