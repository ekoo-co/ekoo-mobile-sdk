package co.ekoo.sdk.stats

/**
 * A screen showing widgets, counted like a web page by the web widget 4.0.0: one session for all its widgets,
 * `printed` and `seen` sent once per product, and one `exit` for the page, sent with the first resolved
 * widget, or the last one gone, when the page is left. Main thread only.
 */
internal class WidgetPage(private val clock: () -> Long = { System.currentTimeMillis() }) {
	interface Member {
		val pageTracker: WidgetStatsTracker?

		/** A sticky bubble: counted apart from the in-page widgets, like the web's widgets of one mode */
		val isSticky: Boolean get() = false

		/** Another widget took its place in the view (a lazy slot reused for another product): it is gone. */
		fun onReplaced()

		/** The page is left (another screen over it, app in the background): a playing widget pauses. */
		fun onPageLeft()
	}

	private var sessionId: String? = null
	private val members = LinkedHashSet<Member>()
	/** The widget each view slot (its saved id) shows. */
	private val slots = HashMap<String, Member>()
	private val sentStatKeys = HashSet<String>()
	private val listeningMilestones = HashMap<String, Int>()
	private var startedAtMs = clock()
	private var leftAtMs: Long? = null
	private var hasSentExit = false
	/** Sent the page's exit before it left the page: it still does, like the web's tracker removed by an SPA. */
	private var departedTracker: WidgetStatsTracker? = null

	/** Set by a widget flagged as shown on a list page, like the web's `is-a-list-page`. */
	var isListPage = false

	var isLeft = false
		private set

	/**
	 * Several widgets of one mode shown together on the page (even if some left since), or flagged as a list. A
	 * widget hidden (unknown product, no audio) does not count, nor a sticky bubble with an in-page widget.
	 */
	val isList: Boolean
		get() {
			if (!hadSeveralWidgets) {
				val shown = members.filter { it.pageTracker?.isResolved == true }
				if (shown.count { it.isSticky } > 1 || shown.count { !it.isSticky } > 1) hadSeveralWidgets = true
			}
			return isListPage || hadSeveralWidgets
		}
	private var hadSeveralWidgets = false
	private var restartsOnJoin = false

	fun sessionId(provider: () -> String): String = sessionId ?: provider().also { sessionId = it }

	fun join(member: Member) {
		// A page started again counts from its first widget, as a web page from its own load
		if (members.isEmpty() && restartsOnJoin) startedAtMs = clock()
		restartsOnJoin = false
		members += member
	}

	/** [member] is now shown at [slot]: the one shown there before, if another, is gone for good. */
	fun occupy(slot: String, member: Member) {
		val previous = slots.put(slot, member)
		if (previous != null && previous !== member && previous in members) previous.onReplaced()
	}

	/** Whether this stat is still to send for the product on this page: the web sends it once per page. */
	fun claim(type: String, productRef: String, locale: String, variant: String): Boolean =
		sentStatKeys.add(listOf(type, productRef, locale, variant).joinToString("\u0000"))

	fun recordListening(productInternalId: String, milestone: Int) {
		listeningMilestones[productInternalId] = maxOf(listeningMilestones[productInternalId] ?: -1, milestone)
	}

	/**
	 * Like leaving a web page: its playing widget pauses, and the page's exit is prepared now. Returns the send
	 * to launch, or null when there is nothing to send. Left already, nothing happens.
	 */
	fun left(fallback: WidgetStatsTracker? = null): (suspend () -> Unit)? {
		if (isLeft) return null
		isLeft = true
		leftAtMs = clock()
		members.toList().forEach { it.onPageLeft() }
		return prepareExit(fallback)
	}

	/** Shown again, like the web's `pageshow`: a later exit is sent again, the time away does not count. */
	fun shown() {
		if (!isLeft) return
		isLeft = false
		leftAtMs?.let { leftAt -> startedAtMs += maxOf(0L, clock() - leftAt) }
		leftAtMs = null
		hasSentExit = false
	}

	/**
	 * The widget is gone for good. The last one gone with the page still shown ends it, like a page change on
	 * the web: its exit is prepared now, and the widgets shown next start a new page.
	 */
	fun leave(member: Member): (suspend () -> Unit)? {
		val tracker = currentTracker()
		if (!members.remove(member)) return null
		slots.values.removeAll { it === member }
		if (tracker != null && tracker === member.pageTracker) departedTracker = tracker
		if (members.isNotEmpty()) return null
		// Left with its exit sent, nothing more; left before a widget resolved, that one's exit now
		val exit = prepareExit(null)
		reset()
		return exit
	}

	/** The screen is closed: its exit, if not sent yet. */
	fun close(): (suspend () -> Unit)? {
		val exit = prepareExit(null)
		members.clear()
		slots.clear()
		reset()
		return exit
	}

	/** Like the web's elected tracker: the first widget on the page that has resolved, or the last one gone. */
	private fun currentTracker(): WidgetStatsTracker? =
		members.firstNotNullOfOrNull { member -> member.pageTracker?.takeIf { it.isResolved } } ?: departedTracker

	private fun prepareExit(fallback: WidgetStatsTracker?): (suspend () -> Unit)? {
		if (hasSentExit) return null
		val tracker = currentTracker() ?: fallback?.takeIf { it.isResolved } ?: return null
		val endMs = leftAtMs ?: clock()
		val productInternalId = tracker.productInternalId ?: return null
		val envelope = tracker.exitEnvelope(
			timeOnPageSeconds = ((endMs - startedAtMs) / 1000L).toInt().coerceAtLeast(0),
			listeningMilestone = maxOf(tracker.listeningMilestone, listeningMilestones[productInternalId] ?: -1)
		) ?: return null
		hasSentExit = true
		return { tracker.send(envelope) }
	}

	/** Counts the page's runs: a run ends when its last widget goes. */
	internal var generation = 0
		private set

	private fun reset() {
		generation++
		sessionId = null
		sentStatKeys.clear()
		listeningMilestones.clear()
		startedAtMs = clock()
		leftAtMs = null
		hasSentExit = false
		departedTracker = null
		hadSeveralWidgets = false
		isListPage = false
		restartsOnJoin = true
	}
}
