package co.ekoo.flutter

import co.ekoo.sdk.EkooEnvironment
import co.ekoo.sdk.EkooSdk
import co.ekoo.sdk.EkooWidgetVersion
import io.flutter.embedding.engine.plugins.FlutterPlugin
import io.flutter.embedding.engine.plugins.activity.ActivityAware
import io.flutter.embedding.engine.plugins.activity.ActivityPluginBinding
import io.flutter.plugin.common.MethodCall
import io.flutter.plugin.common.MethodChannel

class EkooSdkPlugin : FlutterPlugin, ActivityAware, MethodChannel.MethodCallHandler {
	private lateinit var channel: MethodChannel
	/** The activity the widgets are shown in: they follow its lifecycle */
	private val host = EkooActivityHolder()

	override fun onAttachedToEngine(binding: FlutterPlugin.FlutterPluginBinding) {
		channel = MethodChannel(binding.binaryMessenger, "co.ekoo.sdk/main")
		channel.setMethodCallHandler(this)
		binding.platformViewRegistry.registerViewFactory(
			"co.ekoo.sdk/widget", EkooWidgetFactory(binding.binaryMessenger, host, sticky = false)
		)
		binding.platformViewRegistry.registerViewFactory(
			"co.ekoo.sdk/sticky", EkooWidgetFactory(binding.binaryMessenger, host, sticky = true)
		)
	}

	override fun onDetachedFromEngine(binding: FlutterPlugin.FlutterPluginBinding) {
		channel.setMethodCallHandler(null)
	}

	override fun onAttachedToActivity(binding: ActivityPluginBinding) { host.activity = binding.activity }
	override fun onDetachedFromActivityForConfigChanges() { host.activity = null }
	override fun onReattachedToActivityForConfigChanges(binding: ActivityPluginBinding) { host.activity = binding.activity }
	override fun onDetachedFromActivity() { host.activity = null }

	override fun onMethodCall(call: MethodCall, result: MethodChannel.Result) {
		when (call.method) {
			"configure" -> {
				val baseUrl = call.argument<String>("baseUrl")
				val websiteId = call.argument<String>("websiteId")
				if (websiteId == null) {
					result.error("INVALID_ARGUMENTS", "websiteId is required", null)
					return
				}
				EkooSdk.configure(
					environment = when {
						!baseUrl.isNullOrEmpty() -> EkooEnvironment.of(baseUrl)
						call.argument<String>("environment") == "preproduction" -> EkooEnvironment.Preproduction
						else -> EkooEnvironment.Production
					},
					websiteId = websiteId,
					apiKey = call.argument<String>("apiKey"),
					widgetVersion = if (call.argument<String>("widgetVersion") == "v5") EkooWidgetVersion.V5 else EkooWidgetVersion.V4
				)
				result.success(null)
			}
			else -> result.notImplemented()
		}
	}
}

class EkooActivityHolder {
	var activity: android.app.Activity? = null
}
