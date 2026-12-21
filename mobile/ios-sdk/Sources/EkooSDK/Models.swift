import Foundation

public typealias EkooLogger = (EkooLogEvent) -> Void
public typealias EkooEventHandler = (EkooWidgetEvent) -> Void

/// The web widget a site uses, and so the widget the SDK draws and the configs it reads: the site that
/// loads `widget-4.0.0-standalone.js` uses `.v4`, the one that loads `widget-5.0.0.js` uses `.v5`. Each
/// reads its own configs, edited apart in the backoffice.
public enum EkooWidgetVersion: String, Sendable, Hashable {
	case v4
	case v5
}

/// Where the SDK reads the widgets and sends their stats: Ekoo's production, its preproduction (to try a
/// config before it goes live), or another server.
public enum EkooEnvironment: Sendable, Hashable {
	/// `https://app.ekoo.co`
	case production
	/// `https://app.ekoo.dev`
	case preproduction
	/// Another server, such as a local one
	case custom(URL)

	public var baseUrl: URL {
		switch self {
		case .production: URL(string: "https://app.ekoo.co")!
		case .preproduction: URL(string: "https://app.ekoo.dev")!
		case .custom(let url): url
		}
	}

	/// The environment of `baseUrl`: production or preproduction when it is theirs, else custom
	public init(baseUrl: URL) {
		let trimmed = baseUrl.absoluteString.trimmingCharacters(in: CharacterSet(charactersIn: "/"))
		switch trimmed {
		case Self.production.baseUrl.absoluteString: self = .production
		case Self.preproduction.baseUrl.absoluteString: self = .preproduction
		default: self = .custom(baseUrl)
		}
	}
}

/// What `EkooSDK.configure` was given, read by the widgets and the stats.
struct EkooSdkConfiguration {
	let baseUrl: URL
	let websiteId: String
	let apiKey: String?
	let sessionIdProvider: () -> String
	let logger: EkooLogger?
	let widgetVersion: EkooWidgetVersion

	/// The environment of `baseUrl`
	var environment: EkooEnvironment { EkooEnvironment(baseUrl: baseUrl) }

	init(
		baseUrl: URL,
		websiteId: String,
		apiKey: String? = nil,
		sessionIdProvider: @escaping () -> String,
		logger: EkooLogger? = nil,
		widgetVersion: EkooWidgetVersion = .v4
	) {
		self.baseUrl = baseUrl
		self.websiteId = websiteId
		self.apiKey = apiKey
		self.sessionIdProvider = sessionIdProvider
		self.logger = logger
		self.widgetVersion = widgetVersion
	}
}

public struct EkooWidgetOptions: Sendable, Hashable {
	public var reviewId: String?
	public var autoplay: Bool
	public var showTranscript: Bool
	public var alwaysOpen: Bool
	/// Shown on a list page among other products, like the web's `is-a-list-page`. Several widgets on one
	/// screen make a list page anyway; this flags it from the first widget's stats on.
	public var listPage: Bool

	public init(
		reviewId: String? = nil,
		autoplay: Bool = false,
		showTranscript: Bool = false,
		alwaysOpen: Bool = false,
		listPage: Bool = false
	) {
		self.reviewId = reviewId
		self.autoplay = autoplay
		self.showTranscript = showTranscript
		self.alwaysOpen = alwaysOpen
		self.listPage = listPage
	}
}

public enum EkooWidgetEventType: String, Sendable {
	case visible
	case hidden
	case playStarted
	case playMilestone
	case playPaused
	case playStopped
	case transcriptOpened
	case transcriptClosed
	case error
}

/// The listening milestones, named after the web widget's statistics: the raw value is the stat's `type`.
public enum EkooPlayedMilestone: String, Sendable, CaseIterable {
	/// Position 3 seconds or more
	case played3Seconds = "played-3-seconds"
	/// Position 25 % of the audio or more
	case played25 = "played-25"
	/// Position 50 % or more
	case played50 = "played-50"
	/// Position 75 % or more
	case played75 = "played-75"
	/// Position 90 % or more, or the end of the audio, as on the web
	case played100 = "played-100"

	/// The web widget's stat for this milestone (`played-25`...), as in the Ekoo dashboards
	public var statType: String { rawValue }
}

public struct EkooWidgetEvent: Sendable, Equatable {
	public let type: EkooWidgetEventType
	public let widgetId: String
	public let productId: String
	public let productInternalId: String?
	public let reviewId: String?
	public let reason: String?
	public let milestone: EkooPlayedMilestone?
	public let error: EkooSdkError?
	/// The review the widget shows. Set on `visible`, like the web widget's `ekoovisible` detail.
	public let review: EkooPublicReview?

	public init(
		type: EkooWidgetEventType,
		widgetId: String,
		productId: String,
		productInternalId: String? = nil,
		reviewId: String? = nil,
		reason: String? = nil,
		milestone: EkooPlayedMilestone? = nil,
		error: EkooSdkError? = nil,
		review: EkooPublicReview? = nil
	) {
		self.type = type
		self.widgetId = widgetId
		self.productId = productId
		self.productInternalId = productInternalId
		self.reviewId = reviewId
		self.reason = reason
		self.milestone = milestone
		self.error = error
		self.review = review
	}
}

/// Public view of a review, same shape as the web widget's `getPublicReview`. No reviewer email.
public struct EkooPublicReview: Sendable, Equatable {
	public let id: String
	public let name: String
	public let type: String
	public let locale: String
	public let audioUrl: String
	public let reviewer: EkooPublicReviewer

	public init(id: String, name: String, type: String, locale: String, audioUrl: String, reviewer: EkooPublicReviewer) {
		self.id = id
		self.name = name
		self.type = type
		self.locale = locale
		self.audioUrl = audioUrl
		self.reviewer = reviewer
	}

	init(review: ReviewDTO) {
		let firstName = review.user?.firstname ?? ""
		let lastName = review.user?.lastname ?? ""
		self.init(
			id: review.id,
			name: review.name ?? "",
			type: review.type,
			locale: review.locale ?? "",
			audioUrl: review.audioUrl,
			reviewer: EkooPublicReviewer(
				id: review.user?.id ?? "",
				firstName: firstName,
				lastName: lastName,
				fullName: [firstName, lastName].filter { !$0.isEmpty }.joined(separator: " "),
				imageUrl: review.user?.imageUrl ?? "",
				description: review.user?.description ?? ""
			)
		)
	}
}

public struct EkooPublicReviewer: Sendable, Equatable {
	public let id: String
	public let firstName: String
	public let lastName: String
	public let fullName: String
	public let imageUrl: String
	public let description: String

	public init(id: String, firstName: String, lastName: String, fullName: String, imageUrl: String, description: String) {
		self.id = id
		self.firstName = firstName
		self.lastName = lastName
		self.fullName = fullName
		self.imageUrl = imageUrl
		self.description = description
	}
}

public struct EkooLogEvent: Sendable, Equatable {
	public let level: EkooLogLevel
	public let message: String

	public init(level: EkooLogLevel, message: String) {
		self.level = level
		self.message = message
	}
}

public enum EkooLogLevel: String, Sendable {
	case debug
	case info
	case warning
	case error
}

enum EkooWidgetState: Sendable, Equatable {
	case idle
	case loading
	case visible(ResolvedWidgetData)
	case hidden(reason: String)
	case playing
	case paused
	case stopped
}
