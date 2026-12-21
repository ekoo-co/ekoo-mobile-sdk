package co.ekoo.reactnative

import com.facebook.react.uimanager.SimpleViewManager
import com.facebook.react.uimanager.ThemedReactContext
import com.facebook.react.uimanager.annotations.ReactProp

/** `EkooWidgetView`, the widget in the page, or `EkooStickyWidgetView`, widget 5.0.0's floating bubble */
class EkooWidgetViewManager(private val sticky: Boolean) : SimpleViewManager<EkooComposeView>() {

	override fun getName(): String = if (sticky) "EkooStickyWidgetView" else "EkooWidgetView"

	override fun createViewInstance(reactContext: ThemedReactContext): EkooComposeView =
		EkooComposeView(reactContext, sticky)

	override fun onDropViewInstance(view: EkooComposeView) {
		view.release()
		super.onDropViewInstance(view)
	}

	@ReactProp(name = "productId")
	fun setProductId(view: EkooComposeView, value: String?) = view.setProductId(value.orEmpty())

	@ReactProp(name = "locale")
	fun setLocale(view: EkooComposeView, value: String?) = view.setLocale(value.orEmpty())

	@ReactProp(name = "variant")
	fun setVariant(view: EkooComposeView, value: String?) = view.setVariant(value ?: "default")

	@ReactProp(name = "options")
	fun setOptions(view: EkooComposeView, value: String?) = view.setOptions(value ?: "{}")

	override fun getExportedCustomDirectEventTypeConstants(): Map<String, Any> = mapOf(
		EkooComposeView.EVENT to mapOf("registrationName" to "onWidgetEvent"),
		EkooComposeView.SIZE to mapOf("registrationName" to "onContentSize")
	)
}
