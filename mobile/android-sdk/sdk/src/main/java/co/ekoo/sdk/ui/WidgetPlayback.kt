package co.ekoo.sdk.ui

import java.lang.ref.WeakReference

/** One widget plays at a time, like the web: starting one pauses the others, wherever they are. Main thread only. */
internal object WidgetPlayback {
	private val widgets = mutableListOf<WeakReference<WidgetViewModel>>()

	fun register(widget: WidgetViewModel) {
		widgets.removeAll { it.get() == null || it.get() === widget }
		widgets += WeakReference(widget)
	}

	fun unregister(widget: WidgetViewModel) {
		widgets.removeAll { it.get() == null || it.get() === widget }
	}

	/** [widget] is about to play: the others stop playing and give back their player. */
	fun claim(widget: WidgetViewModel) {
		widgets.removeAll { it.get() == null }
		widgets.mapNotNull { it.get() }.filter { it !== widget }.forEach { it.yieldPlayback() }
	}
}
