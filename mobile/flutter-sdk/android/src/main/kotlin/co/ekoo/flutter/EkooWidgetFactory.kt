package co.ekoo.flutter

import android.content.Context
import android.view.View
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.Recomposer
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.AndroidUiDispatcher
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import co.ekoo.sdk.model.EkooWidgetEvent
import co.ekoo.sdk.model.EkooWidgetOptions
import co.ekoo.sdk.ui.EkooStickyWidget
import co.ekoo.sdk.ui.EkooWidget
import io.flutter.plugin.common.BinaryMessenger
import io.flutter.plugin.common.MethodChannel
import io.flutter.plugin.common.StandardMessageCodec
import io.flutter.plugin.platform.PlatformView
import io.flutter.plugin.platform.PlatformViewFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/** `co.ekoo.sdk/widget`, the widget in the page, or `co.ekoo.sdk/sticky`, widget 5.0.0's floating bubble */
class EkooWidgetFactory(
	private val messenger: BinaryMessenger,
	private val host: EkooActivityHolder,
	private val sticky: Boolean
) : PlatformViewFactory(StandardMessageCodec.INSTANCE) {

	override fun create(context: Context, viewId: Int, args: Any?): PlatformView =
		EkooPlatformView(context, viewId, args as? Map<*, *> ?: emptyMap<String, Any>(), messenger, host, sticky)
}

/**
 * A FlutterActivity gives its views no lifecycle, view model store nor saved state, and its window no recomposer:
 * the view has its own. Its lifecycle follows the activity's (the widget stops when the app leaves), until
 * Flutter drops the view.
 */
private class EkooPlatformView(
	context: Context,
	viewId: Int,
	params: Map<*, *>,
	messenger: BinaryMessenger,
	host: EkooActivityHolder,
	sticky: Boolean
) : PlatformView, LifecycleOwner, ViewModelStoreOwner, SavedStateRegistryOwner {

	private val lifecycleRegistry = LifecycleRegistry(this)
	private val savedStateController = SavedStateRegistryController.create(this)
	private val store = ViewModelStore()
	private val activityLifecycle = (host.activity as? LifecycleOwner)?.lifecycle
	private val follower = LifecycleEventObserver { _, event ->
		if (event != Lifecycle.Event.ON_DESTROY) lifecycleRegistry.handleLifecycleEvent(event)
	}
	private val channel = MethodChannel(messenger, "co.ekoo.sdk/widget_events_$viewId")
	private val scope = CoroutineScope(AndroidUiDispatcher.Main)
	private val recomposer = Recomposer(AndroidUiDispatcher.Main)
	private var reportedHeight = -1

	override val lifecycle: Lifecycle get() = lifecycleRegistry
	override val viewModelStore: ViewModelStore get() = store
	override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry

	private val composeView: ComposeView

	init {
		savedStateController.performRestore(null)
		scope.launch { recomposer.runRecomposeAndApplyChanges() }
		if (activityLifecycle != null) {
			activityLifecycle.addObserver(follower)
		} else {
			lifecycleRegistry.currentState = Lifecycle.State.RESUMED
		}

		val productId = params["productId"] as? String ?: ""
		val locale = params["locale"] as? String ?: "fr"
		val variant = params["variant"] as? String ?: "default"
		val options = parseOptions(params["options"] as? Map<*, *>)
		val density = context.resources.displayMetrics.density

		composeView = ComposeView(context).apply {
			setViewTreeLifecycleOwner(this@EkooPlatformView)
			setViewTreeViewModelStoreOwner(this@EkooPlatformView)
			setViewTreeSavedStateRegistryOwner(this@EkooPlatformView)
			setParentCompositionContext(recomposer)
			setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnLifecycleDestroyed(this@EkooPlatformView))
			// The shadows go past the widget's edges
			clipChildren = false
			setContent {
				if (sticky) {
					EkooStickyWidget(productId, locale, variant, options, onEvent = ::sendEvent)
				} else {
					// Its own height, from the top of the room Flutter gives it; Flutter is told of each change
					Box(Modifier.fillMaxWidth().wrapContentHeight(Alignment.Top, unbounded = true)) {
						Box(Modifier.onSizeChanged { report(it.height / density) }) {
							EkooWidget(productId, locale, variant, options, onEvent = ::sendEvent)
						}
					}
				}
			}
		}
	}

	private fun report(height: Float) {
		val rounded = Math.round(height)
		if (rounded == reportedHeight) return
		reportedHeight = rounded
		channel.invokeMethod("onHeight", height.toDouble())
	}

	private fun parseOptions(map: Map<*, *>?): EkooWidgetOptions {
		if (map == null) return EkooWidgetOptions()
		return EkooWidgetOptions(
			reviewId = map["reviewId"] as? String,
			autoplay = map["autoplay"] as? Boolean ?: false,
			showTranscript = map["showTranscript"] as? Boolean ?: false,
			alwaysOpen = map["alwaysOpen"] as? Boolean ?: false,
			listPage = map["listPage"] as? Boolean ?: false
		)
	}

	private fun sendEvent(event: EkooWidgetEvent) {
		val map = mutableMapOf<String, Any?>(
			"type" to event.type.name,
			"widgetId" to event.widgetId,
			"productId" to event.productId,
		)
		event.productInternalId?.let { map["productInternalId"] = it }
		event.reviewId?.let { map["reviewId"] = it }
		event.reason?.let { map["reason"] = it }
		event.milestone?.let { map["milestone"] = it.statType }
		event.error?.let { map["error"] = it.message }
		event.review?.let { review ->
			map["review"] = mapOf(
				"id" to review.id,
				"name" to review.name,
				"type" to review.type,
				"locale" to review.locale,
				"audioUrl" to review.audioUrl,
				"reviewer" to mapOf(
					"id" to review.reviewer.id,
					"firstName" to review.reviewer.firstName,
					"lastName" to review.reviewer.lastName,
					"fullName" to review.reviewer.fullName,
					"imageUrl" to review.reviewer.imageUrl,
					"description" to review.reviewer.description
				)
			)
		}
		channel.invokeMethod("onEvent", map)
	}

	override fun getView(): View = composeView

	override fun dispose() {
		activityLifecycle?.removeObserver(follower)
		lifecycleRegistry.currentState = Lifecycle.State.DESTROYED
		store.clear()
		recomposer.cancel()
		scope.cancel()
	}
}
