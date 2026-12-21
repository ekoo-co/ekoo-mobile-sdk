import Foundation

/// Why a page is not shown.
enum PageLeftReason: Hashable {
	case covered
	case background
}

/// How a page sees one of its widgets.
@MainActor
protocol WidgetPageMember: AnyObject {
	var pageTracker: WidgetStatsTracker? { get }
	/// A sticky bubble: counted apart from the in-page widgets, like the web's widgets of one mode
	var isSticky: Bool { get }
	/// The page is left (another screen over it, app in the background): a playing widget pauses.
	func onPageLeft()
}

/// A screen showing widgets, counted like a web page by the web widget 4.0.0: one session for all its widgets,
/// `printed` and `seen` sent once per product, and one `exit` for the page, sent with the first resolved
/// widget, or the last one gone, when the page is left.
@MainActor
final class WidgetPage {
	typealias Send = @MainActor () async throws -> Void

	private let clock: () -> Int64
	private var sessionId: String?
	private var members: [ObjectIdentifier: WeakMember] = [:]
	/// Join order, the first resolved one sends the page's exit, like the web's elected tracker.
	private var order: [ObjectIdentifier] = []
	private var sentStatKeys: Set<String> = []
	private var listeningMilestones: [String: Int] = [:]
	private var startedAtMs: Int64
	private var leftAtMs: Int64?
	private var hasSentExit = false
	/// Sent the page's exit before it left the page: it still does, like the web's tracker removed by an SPA.
	private var departedTracker: WidgetStatsTracker?
	private var hadSeveralWidgets = false
	private var restartsOnJoin = false

	/// Set by a widget flagged as shown on a list page, like the web's `is-a-list-page`.
	var isListPage = false
	private(set) var isLeft = false
	/// Why the page is not shown (its screen covered, app in the background); empty while it is.
	private var leftReasons: Set<PageLeftReason> = []

	init(clock: @escaping () -> Int64 = { Int64(Date().timeIntervalSince1970 * 1000) }) {
		self.clock = clock
		self.startedAtMs = clock()
	}

	/// Several widgets of one mode shown together on the page (even if some left since), or flagged as a list. A
	/// widget hidden (unknown product, no audio) does not count, nor a sticky bubble with an in-page widget.
	var isList: Bool {
		if !hadSeveralWidgets {
			let shown = liveMembers().filter { $0.pageTracker?.isResolved == true }
			if shown.filter(\.isSticky).count > 1 || shown.filter({ !$0.isSticky }).count > 1 { hadSeveralWidgets = true }
		}
		return isListPage || hadSeveralWidgets
	}

	func sessionId(_ provider: () -> String) -> String {
		if let sessionId { return sessionId }
		let next = provider()
		sessionId = next
		return next
	}

	func join(_ member: WidgetPageMember) {
		let id = ObjectIdentifier(member)
		guard members[id] == nil else { return }
		// A page started again counts from its first widget, as a web page from its own load
		if order.isEmpty, restartsOnJoin { startedAtMs = clock() }
		restartsOnJoin = false
		members[id] = WeakMember(member)
		order.append(id)
	}

	/// `member` moves here from the page it had before its screen was known: what it sent there counts here.
	func adopt(_ member: WidgetPageMember, from previous: WidgetPage) {
		previous.members.removeValue(forKey: ObjectIdentifier(member))
		previous.order.removeAll { $0 == ObjectIdentifier(member) }
		// What it sent there keeps its session, when this page has none yet
		if sessionId == nil { sessionId = previous.sessionId }
		sentStatKeys.formUnion(previous.sentStatKeys)
		listeningMilestones.merge(previous.listeningMilestones) { max($0, $1) }
		isListPage = isListPage || previous.isListPage
		join(member)
	}

	func contains(_ member: WidgetPageMember) -> Bool {
		members[ObjectIdentifier(member)]?.value != nil
	}

	/// Whether this stat is still to send for the product on this page: the web sends it once per page.
	func claim(_ type: String, productRef: String, locale: String, variant: String) -> Bool {
		sentStatKeys.insert([type, productRef, locale, variant].joined(separator: "\u{0}")).inserted
	}

	func recordListening(productInternalId: String, milestone: Int) {
		listeningMilestones[productInternalId] = max(listeningMilestones[productInternalId] ?? -1, milestone)
	}

	/// Like leaving a web page: its playing widget pauses, and the page's exit is prepared now. Returns the send,
	/// or nil when there is nothing to send. Left already, nothing happens.
	func left(fallback: WidgetStatsTracker? = nil) -> Send? {
		guard !isLeft else { return nil }
		isLeft = true
		leftAtMs = clock()
		for member in liveMembers() { member.onPageLeft() }
		return prepareExit(fallback: fallback)
	}

	/// Left for `reason`: the first reason leaves it, see `left(fallback:)`.
	func left(_ reason: PageLeftReason, fallback: WidgetStatsTracker? = nil) -> Send? {
		let wasShown = leftReasons.isEmpty
		leftReasons.insert(reason)
		return wasShown ? left(fallback: fallback) : nil
	}

	/// `reason` is over: with no other left, the page is shown again (app back while its screen is still
	/// covered: it is not).
	func shown(_ reason: PageLeftReason) {
		leftReasons.remove(reason)
		if leftReasons.isEmpty { shown() }
	}

	/// Shown again, like the web's `pageshow`: a later exit is sent again, the time away does not count.
	func shown() {
		guard isLeft else { return }
		isLeft = false
		if let leftAtMs { startedAtMs += max(0, clock() - leftAtMs) }
		leftAtMs = nil
		hasSentExit = false
	}

	/// The widget is gone for good. The last one gone with the page still shown ends it, like a page change on
	/// the web: its exit is prepared now, and the widgets shown next start a new page.
	func leave(_ member: WidgetPageMember) -> Send? {
		leave(ObjectIdentifier(member), tracker: member.pageTracker)
	}

	/// As `leave(_:)`, for a widget already deallocated: its identity and tracker.
	func leave(_ id: ObjectIdentifier, tracker memberTracker: WidgetStatsTracker?) -> Send? {
		let tracker = currentTracker()
		guard members.removeValue(forKey: id) != nil else { return nil }
		order.removeAll { $0 == id }
		// A deallocated member is no longer seen by currentTracker: its tracker was the one when none before it resolved
		if let memberTracker, memberTracker.isResolved, tracker == nil || tracker === memberTracker {
			departedTracker = memberTracker
		}
		guard order.isEmpty else { return nil }
		// Left with its exit sent, nothing more; left before a widget resolved, that one's exit now
		let exit = prepareExit(fallback: nil)
		reset()
		return exit
	}

	private func liveMembers() -> [WidgetPageMember] {
		order.compactMap { members[$0]?.value }
	}

	private func currentTracker() -> WidgetStatsTracker? {
		liveMembers().lazy.compactMap { $0.pageTracker }.first { $0.isResolved } ?? departedTracker
	}

	private func prepareExit(fallback: WidgetStatsTracker?) -> Send? {
		guard !hasSentExit,
			let tracker = currentTracker() ?? fallback.flatMap({ $0.isResolved ? $0 : nil }),
			let productInternalId = tracker.productInternalId else {
			return nil
		}
		let endMs = leftAtMs ?? clock()
		guard let send = tracker.exitSend(
			timeOnPageSeconds: max(0, Int((endMs - startedAtMs) / 1000)),
			listeningMilestone: max(tracker.listeningMilestone, listeningMilestones[productInternalId] ?? -1)
		) else {
			return nil
		}
		hasSentExit = true
		return send
	}

	private func reset() {
		sessionId = nil
		sentStatKeys = []
		listeningMilestones = [:]
		startedAtMs = clock()
		leftAtMs = nil
		hasSentExit = false
		departedTracker = nil
		hadSeveralWidgets = false
		isListPage = false
		restartsOnJoin = true
	}

	private struct WeakMember {
		weak var value: WidgetPageMember?
		init(_ value: WidgetPageMember) { self.value = value }
	}
}

/// One widget plays at a time, like the web: starting one pauses the others, wherever they are.
@MainActor
final class WidgetPlayback {
	/// The app's; tests use their own.
	static let shared = WidgetPlayback()
	private var widgets: [WeakWidget] = []

	func register(_ widget: WidgetViewModel) {
		widgets.removeAll { $0.value == nil || $0.value === widget }
		widgets.append(WeakWidget(value: widget))
	}

	func unregister(_ widget: WidgetViewModel) {
		widgets.removeAll { $0.value == nil || $0.value === widget }
	}

	/// `widget` is about to play: the others stop playing and give back their player.
	func claim(_ widget: WidgetViewModel) {
		widgets.removeAll { $0.value == nil }
		for other in widgets.compactMap(\.value) where other !== widget {
			other.yieldPlayback()
		}
	}

	private struct WeakWidget {
		weak var value: WidgetViewModel?
	}
}
