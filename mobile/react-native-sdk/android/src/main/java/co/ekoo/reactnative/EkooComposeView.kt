package co.ekoo.reactnative

import android.content.Context
import android.widget.FrameLayout
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import co.ekoo.sdk.model.EkooWidgetEvent
import co.ekoo.sdk.model.EkooWidgetOptions
import co.ekoo.sdk.ui.EkooStickyWidget
import co.ekoo.sdk.ui.EkooWidget
import com.facebook.react.bridge.Arguments
import com.facebook.react.bridge.ReactContext
import com.facebook.react.bridge.WritableMap
import com.facebook.react.uimanager.UIManagerHelper
import com.facebook.react.uimanager.events.Event
import org.json.JSONObject

/**
 * Holds the Compose widget. React Native lays out its own views only: this one measures the widget at its width
 * and its own height, places it, and tells JS its height (in dp) for the room to follow it. The bubble takes no
 * room: it floats in a layer over the activity.
 *
 * Its own page, as in Flutter and on iOS: React Native runs the whole app in one activity, whose page would
 * last as long as the app, so a product seen again later would no longer count, and `exit` would only leave
 * with the app. The page closes (its `exit`) when React Native drops the view ([release]).
 */
class EkooComposeView(context: Context, private val sticky: Boolean) : FrameLayout(context), ViewModelStoreOwner {

	override val viewModelStore = ViewModelStore()

	private val composeView = ComposeView(context)
	private val productId = mutableStateOf("")
	private val locale = mutableStateOf("")
	private val variant = mutableStateOf("default")
	private val options = mutableStateOf(EkooWidgetOptions())
	private var reportedHeight = -1
	/** Dropped by React Native: never composed again, even by a measure still to come. */
	private val released = mutableStateOf(false)

	init {
		// The shadows of the pill and the transcript go past the widget's edges
		clipChildren = false
		clipToPadding = false
		composeView.setViewTreeViewModelStoreOwner(this)
		addView(composeView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
		composeView.setContent {
			val id = productId.value
			val lang = locale.value
			if (!released.value && id.isNotEmpty() && lang.isNotEmpty()) {
				if (sticky) {
					EkooStickyWidget(id, lang, variant.value, options.value, onEvent = ::sendEvent)
				} else {
					EkooWidget(id, lang, variant.value, options.value, onEvent = ::sendEvent)
				}
			}
		}
	}

	/** The view is gone for good: its widgets and their page end (stats `exit`, player released). */
	fun release() {
		// A measure still posted would compose it again, off screen: a widget of its own, counted and loaded
		released.value = true
		removeCallbacks(measureAndLayout)
		composeView.disposeComposition()
		viewModelStore.clear()
	}

	fun setProductId(value: String) { productId.value = value }
	fun setLocale(value: String) { locale.value = value }
	fun setVariant(value: String) { variant.value = value }

	fun setOptions(json: String) {
		options.value = try {
			val obj = JSONObject(json)
			EkooWidgetOptions(
				reviewId = if (obj.has("reviewId") && !obj.isNull("reviewId")) obj.getString("reviewId") else null,
				autoplay = obj.optBoolean("autoplay", false),
				showTranscript = obj.optBoolean("showTranscript", false),
				alwaysOpen = obj.optBoolean("alwaysOpen", false),
				listPage = obj.optBoolean("listPage", false)
			)
		} catch (_: Exception) {
			EkooWidgetOptions()
		}
	}

	override fun requestLayout() {
		super.requestLayout()
		// React Native does not lay out the views inside a native one: the widget is measured and placed here
		post(measureAndLayout)
	}

	private val measureAndLayout = Runnable {
		if (released.value || (width == 0 && !sticky)) return@Runnable
		composeView.measure(
			MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
			MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
		)
		composeView.layout(0, 0, composeView.measuredWidth, composeView.measuredHeight)
		// Its own pass, at the frame React Native gave it: done, so that the widget's next change (its transcript
		// opening) asks again for a layout through it
		layout(left, top, right, bottom)
		if (!sticky) report(composeView.measuredHeight)
	}

	override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
		// Its first width: the widget can be measured
		if (changed) post(measureAndLayout)
	}

	private fun report(height: Int) {
		if (height == reportedHeight) return
		reportedHeight = height
		dispatch(SIZE, Arguments.createMap().apply {
			putDouble("height", height / resources.displayMetrics.density.toDouble())
		})
	}

	private fun sendEvent(event: EkooWidgetEvent) {
		dispatch(EVENT, Arguments.createMap().apply {
			putString("type", event.type.toJsName())
			putString("widgetId", event.widgetId)
			putString("productId", event.productId)
			event.productInternalId?.let { putString("productInternalId", it) }
			event.reviewId?.let { putString("reviewId", it) }
			event.reason?.let { putString("reason", it) }
			// The web's stat name (`played-25`), as on iOS
			event.milestone?.let { putString("milestone", it.statType) }
			event.error?.let { putString("error", it.message) }
			event.review?.let { review ->
				putMap("review", Arguments.createMap().apply {
					putString("id", review.id)
					putString("name", review.name)
					putString("type", review.type)
					putString("locale", review.locale)
					putString("audioUrl", review.audioUrl)
					putMap("reviewer", Arguments.createMap().apply {
						putString("id", review.reviewer.id)
						putString("firstName", review.reviewer.firstName)
						putString("lastName", review.reviewer.lastName)
						putString("fullName", review.reviewer.fullName)
						putString("imageUrl", review.reviewer.imageUrl)
						putString("description", review.reviewer.description)
					})
				})
			}
		})
	}

	private fun dispatch(name: String, data: WritableMap) {
		val reactContext = context as? ReactContext ?: return
		val dispatcher = UIManagerHelper.getEventDispatcherForReactTag(reactContext, id) ?: return
		dispatcher.dispatchEvent(WidgetEvent(UIManagerHelper.getSurfaceId(this), id, name, data))
	}

	private class WidgetEvent(surfaceId: Int, viewTag: Int, private val name: String, private val data: WritableMap) :
		Event<WidgetEvent>(surfaceId, viewTag) {
		override fun getEventName(): String = name
		// Each one counts: the events are not merged
		override fun canCoalesce(): Boolean = false
		override fun getEventData(): WritableMap = data
	}

	/** PLAY_STARTED -> playStarted, as on iOS */
	private fun Enum<*>.toJsName(): String =
		name.lowercase().replace(Regex("_([a-z])")) { it.groupValues[1].uppercase() }

	companion object {
		const val EVENT = "topWidgetEvent"
		const val SIZE = "topContentSize"
	}
}
