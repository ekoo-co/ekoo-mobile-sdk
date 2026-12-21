package co.ekoo.reactnative

import com.facebook.react.ReactPackage
import com.facebook.react.bridge.NativeModule
import com.facebook.react.bridge.ReactApplicationContext
import com.facebook.react.uimanager.ViewManager

class EkooSdkPackage : ReactPackage {

	override fun createNativeModules(reactContext: ReactApplicationContext): List<NativeModule> =
		listOf(EkooSdkModule(reactContext))

	override fun createViewManagers(reactContext: ReactApplicationContext): List<ViewManager<*, *>> =
		listOf(EkooWidgetViewManager(sticky = false), EkooWidgetViewManager(sticky = true))
}
