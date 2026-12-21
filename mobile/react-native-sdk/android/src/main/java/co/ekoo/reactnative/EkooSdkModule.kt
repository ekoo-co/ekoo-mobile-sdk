package co.ekoo.reactnative

import co.ekoo.sdk.EkooEnvironment
import co.ekoo.sdk.EkooSdk
import co.ekoo.sdk.EkooWidgetVersion
import com.facebook.react.bridge.ReactApplicationContext
import com.facebook.react.bridge.ReactContextBaseJavaModule
import com.facebook.react.bridge.ReactMethod

class EkooSdkModule(reactContext: ReactApplicationContext) : ReactContextBaseJavaModule(reactContext) {

	override fun getName(): String = "EkooSdkModule"

	@ReactMethod
	fun configure(environment: String, baseUrl: String?, websiteId: String, apiKey: String?, widgetVersion: String?) {
		EkooSdk.configure(
			environment = when {
				!baseUrl.isNullOrEmpty() -> EkooEnvironment.of(baseUrl)
				environment == "preproduction" -> EkooEnvironment.Preproduction
				else -> EkooEnvironment.Production
			},
			websiteId = websiteId,
			apiKey = apiKey,
			widgetVersion = if (widgetVersion == "v5") EkooWidgetVersion.V5 else EkooWidgetVersion.V4
		)
	}
}
