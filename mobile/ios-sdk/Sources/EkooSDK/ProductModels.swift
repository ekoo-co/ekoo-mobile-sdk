import Foundation

struct ProductResponseDTO: Decodable, Equatable, Sendable {
	let id: String
	let name: String?
	let reviews: [ReviewDTO]
	let config: ProductConfigByTypeDTO?
	/// The same configs read as they are, for the v5 widget: one per v5 type (`standalone`, `sticky`,
	/// `standalone-sticky`)
	let rawConfig: [String: JSONValue]?
	let experiment: ExperimentDTO?
	let error: String?

	init(
		id: String,
		name: String? = nil,
		reviews: [ReviewDTO],
		config: ProductConfigByTypeDTO? = nil,
		rawConfig: [String: JSONValue]? = nil,
		experiment: ExperimentDTO? = nil,
		error: String? = nil
	) {
		self.id = id
		self.name = name
		self.reviews = reviews
		self.config = config
		self.rawConfig = rawConfig
		self.experiment = experiment
		self.error = error
	}

	enum CodingKeys: String, CodingKey {
		case id, name, reviews, config, experiment, error
	}

	init(from decoder: Decoder) throws {
		let container = try decoder.container(keyedBy: CodingKeys.self)
		id = try container.decode(String.self, forKey: .id)
		name = try container.decodeIfPresent(String.self, forKey: .name)
		// Like the web widget, a review that cannot be read (no id, no audio) is skipped instead of
		// failing the whole product.
		reviews = (try container.decodeIfPresent([LossyDecodable<ReviewDTO>].self, forKey: .reviews) ?? [])
			.compactMap(\.value)
		// A config the SDK cannot read draws the defaults, like the web widget, instead of losing the product
		config = try? container.decodeIfPresent(ProductConfigByTypeDTO.self, forKey: .config)
		rawConfig = (try? container.decodeIfPresent(JSONValue.self, forKey: .config))?.object
		experiment = try container.decodeIfPresent(ExperimentDTO.self, forKey: .experiment)
		error = try container.decodeIfPresent(String.self, forKey: .error)
	}
}

/// Decodes an element of an array, or nil when that element is malformed.
struct LossyDecodable<Value: Decodable>: Decodable {
	let value: Value?

	init(from decoder: Decoder) throws {
		value = try? Value(from: decoder)
	}
}

/// The error answer of the product read. The API answers 200 with `{ type, message }` (or a legacy
/// `{ error }`) when the product is missing or the read failed.
struct ProductErrorProbeDTO: Decodable, Sendable {
	let type: String?
	let error: String?
	let message: String?

	static let missingType = "ERR_DB_MISSING"
	static let readFailedType = "ERR_DB_READ"
}

struct ProductConfigByTypeDTO: Decodable, Equatable, Sendable {
	let standalone: WidgetRemoteConfigDTO?
}

struct WidgetRemoteConfigDTO: Decodable, Equatable, Sendable {
	let theme: WidgetThemeConfigDTO?
	let behavior: WidgetBehaviorConfigDTO?
	let appearances: WidgetAppearancesConfigDTO?
	let position: WidgetPositionConfigDTO?
	let css: String?

	init(
		theme: WidgetThemeConfigDTO? = nil,
		behavior: WidgetBehaviorConfigDTO? = nil,
		appearances: WidgetAppearancesConfigDTO? = nil,
		position: WidgetPositionConfigDTO? = nil,
		css: String? = nil
	) {
		self.theme = theme
		self.behavior = behavior
		self.appearances = appearances
		self.position = position
		self.css = css
	}
}

struct WidgetThemeConfigDTO: Decodable, Equatable, Sendable {
	let zIndex: Int?
	let fontFamily: String?
	let backgroundOutside: String?
	let backgroundInside: String?
	let iconColor: String?
	let openStateTextColor: String?
	let closedStateTextColor: String?
	let borderColor: String?
	let borderWidth: String?
	let closedStateMainTextSize: String?
	let closedStateMainTextWeight: Int?
	let closedStateSecondaryTextSize: String?
	let closedStateSecondaryTextWeight: Int?
	let playerShadow: Bool?
	let starsColor: String?

	init(
		zIndex: Int? = nil,
		fontFamily: String? = nil,
		backgroundOutside: String? = nil,
		backgroundInside: String? = nil,
		iconColor: String? = nil,
		openStateTextColor: String? = nil,
		closedStateTextColor: String? = nil,
		borderColor: String? = nil,
		borderWidth: String? = nil,
		closedStateMainTextSize: String? = nil,
		closedStateMainTextWeight: Int? = nil,
		closedStateSecondaryTextSize: String? = nil,
		closedStateSecondaryTextWeight: Int? = nil,
		playerShadow: Bool? = nil,
		starsColor: String? = nil
	) {
		self.zIndex = zIndex
		self.fontFamily = fontFamily
		self.backgroundOutside = backgroundOutside
		self.backgroundInside = backgroundInside
		self.iconColor = iconColor
		self.openStateTextColor = openStateTextColor
		self.closedStateTextColor = closedStateTextColor
		self.borderColor = borderColor
		self.borderWidth = borderWidth
		self.closedStateMainTextSize = closedStateMainTextSize
		self.closedStateMainTextWeight = closedStateMainTextWeight
		self.closedStateSecondaryTextSize = closedStateSecondaryTextSize
		self.closedStateSecondaryTextWeight = closedStateSecondaryTextWeight
		self.playerShadow = playerShadow
		self.starsColor = starsColor
	}
}

struct WidgetBehaviorConfigDTO: Decodable, Equatable, Sendable {
	let icon: String?
	let device: String?
	let chevron: String?
	let animation: String?
	let direction: String?
	let showTranscript: Bool?
	let showImage: Bool?
	let autoplay: Bool?
	let alwaysOpen: Bool?
	let iconListen: Bool?
	let animationDuration: String?
	let closedStateDisplayChevron: Bool?
	let notFullyClickable: Bool?
	let preloadAudio: Bool?

	init(
		icon: String? = nil,
		device: String? = nil,
		chevron: String? = nil,
		animation: String? = nil,
		direction: String? = nil,
		showTranscript: Bool? = nil,
		showImage: Bool? = nil,
		autoplay: Bool? = nil,
		alwaysOpen: Bool? = nil,
		iconListen: Bool? = nil,
		animationDuration: String? = nil,
		closedStateDisplayChevron: Bool? = nil,
		notFullyClickable: Bool? = nil,
		preloadAudio: Bool? = nil
	) {
		self.icon = icon
		self.device = device
		self.chevron = chevron
		self.animation = animation
		self.direction = direction
		self.showTranscript = showTranscript
		self.showImage = showImage
		self.autoplay = autoplay
		self.alwaysOpen = alwaysOpen
		self.iconListen = iconListen
		self.animationDuration = animationDuration
		self.closedStateDisplayChevron = closedStateDisplayChevron
		self.notFullyClickable = notFullyClickable
		self.preloadAudio = preloadAudio
	}
}

struct WidgetPositionConfigDTO: Decodable, Equatable, Sendable {
	let scale: Double?

	init(scale: Double? = nil) {
		self.scale = scale
	}
}

struct WidgetAppearancesConfigDTO: Decodable, Equatable, Sendable {
	let backgroundImage: String?
	let closedStateMainText: String?
	let closedStateSecondaryText: String?
	/// Any non-empty value turns the progress bar into the built-in waveform (widget 4.0.0).
	let progressBackground: String?

	init(
		backgroundImage: String? = nil,
		closedStateMainText: String? = nil,
		closedStateSecondaryText: String? = nil,
		progressBackground: String? = nil
	) {
		self.backgroundImage = backgroundImage
		self.closedStateMainText = closedStateMainText
		self.closedStateSecondaryText = closedStateSecondaryText
		self.progressBackground = progressBackground
	}
}

struct ReviewDTO: Decodable, Equatable, Sendable {
	let id: String
	let audioUrl: String
	let name: String?
	let type: String
	let label: String?
	let rating: Int?
	let locale: String?
	let isActive: Bool
	let isDefault: Bool?
	let transcript: String?
	let imageUrl: String?
	let user: ReviewUserDTO?
	/// Duration stored with the audio, shown before the player reads the file.
	let durationMs: Double?

	init(
		id: String,
		audioUrl: String,
		name: String? = nil,
		type: String,
		label: String? = nil,
		rating: Int? = nil,
		locale: String? = nil,
		isActive: Bool,
		isDefault: Bool? = nil,
		transcript: String? = nil,
		imageUrl: String? = nil,
		user: ReviewUserDTO? = nil,
		durationMs: Double? = nil
	) {
		self.id = id
		self.audioUrl = audioUrl
		self.name = name
		self.type = type
		self.label = label
		self.rating = rating
		self.locale = locale
		self.isActive = isActive
		self.isDefault = isDefault
		self.transcript = transcript
		self.imageUrl = imageUrl
		self.user = user
		self.durationMs = durationMs
	}

	enum CodingKeys: String, CodingKey {
		case id
		case audioUrl = "audio_url"
		case name
		case type
		case label
		case rating
		case locale
		case isActive = "is_active"
		case isDefault = "is_default"
		case transcript
		case imageUrl = "image_url"
		case user
		case durationMs = "duration_ms"
	}

	init(from decoder: Decoder) throws {
		let container = try decoder.container(keyedBy: CodingKeys.self)
		id = try container.decode(String.self, forKey: .id)
		// A review without audio stays readable; the resolver leaves it out, like the web widget.
		audioUrl = (try? container.decodeIfPresent(String.self, forKey: .audioUrl)) ?? ""
		name = try? container.decodeIfPresent(String.self, forKey: .name)
		type = (try? container.decodeIfPresent(String.self, forKey: .type)) ?? ""
		label = try? container.decodeIfPresent(String.self, forKey: .label)
		rating = try? container.decodeIfPresent(Int.self, forKey: .rating)
		locale = try? container.decodeIfPresent(String.self, forKey: .locale)
		isActive = (try? container.decodeIfPresent(Bool.self, forKey: .isActive)) ?? false
		isDefault = try? container.decodeIfPresent(Bool.self, forKey: .isDefault)
		transcript = try? container.decodeIfPresent(String.self, forKey: .transcript)
		imageUrl = try? container.decodeIfPresent(String.self, forKey: .imageUrl)
		user = try? container.decodeIfPresent(ReviewUserDTO.self, forKey: .user)
		durationMs = try? container.decodeIfPresent(Double.self, forKey: .durationMs)
	}
}

struct ReviewUserDTO: Decodable, Equatable, Sendable {
	/// Optional like on Android: a reviewer without one keeps its name and photo.
	let id: String?
	let firstname: String?
	let lastname: String?
	let imageUrl: String?
	let description: String?

	enum CodingKeys: String, CodingKey {
		case id
		case firstname
		case lastname
		case imageUrl = "image_url"
		case description
	}
}

struct ExperimentDTO: Decodable, Equatable, Sendable {
	let id: String
	let variations: [ExperimentVariationDTO]
}

struct ExperimentVariationDTO: Decodable, Equatable, Sendable {
	let id: String
	let position: Int
	let allocation: Double
	let widgetEnabled: Bool
	let widgetConfigId: String?
	let config: WidgetRemoteConfigDTO?
	/// The variation's config as it is, for the v5 widget
	var rawConfig: JSONValue? = nil
	/// The v5 type whose config the variation replaces (a v5 answer carries every type)
	var configType: String? = nil
	let audioSelection: AudioSelection?
	let audioId: String?
	let audioIdsByLocale: [String: String]?
	let audioPosition: Int?
	let experimentAudio: ExperimentAudioDTO?
	let experimentAudiosByLocale: [String: ExperimentAudioDTO]?
}

extension ExperimentVariationDTO {
	private enum CodingKeys: String, CodingKey {
		case id, position, allocation, widgetEnabled, widgetConfigId, config, configType, audioSelection, audioId
		case audioIdsByLocale, audioPosition, experimentAudio, experimentAudiosByLocale
	}

	/// A `null` entry of a per-language map is skipped, not a failure of the whole product.
	init(from decoder: Decoder) throws {
		let container = try decoder.container(keyedBy: CodingKeys.self)
		self.init(
			id: try container.decode(String.self, forKey: .id),
			position: try container.decode(Int.self, forKey: .position),
			allocation: try container.decode(Double.self, forKey: .allocation),
			widgetEnabled: try container.decode(Bool.self, forKey: .widgetEnabled),
			widgetConfigId: try container.decodeIfPresent(String.self, forKey: .widgetConfigId),
			config: try? container.decodeIfPresent(WidgetRemoteConfigDTO.self, forKey: .config),
			rawConfig: try? container.decodeIfPresent(JSONValue.self, forKey: .config),
			configType: try? container.decodeIfPresent(String.self, forKey: .configType),
			audioSelection: try container.decodeIfPresent(AudioSelection.self, forKey: .audioSelection),
			audioId: try container.decodeIfPresent(String.self, forKey: .audioId),
			audioIdsByLocale: try container.decodeIfPresent([String: String?].self, forKey: .audioIdsByLocale)?
				.compactMapValues { $0 },
			audioPosition: try container.decodeIfPresent(Int.self, forKey: .audioPosition),
			experimentAudio: try container.decodeIfPresent(ExperimentAudioDTO.self, forKey: .experimentAudio),
			experimentAudiosByLocale: try container
				.decodeIfPresent([String: ExperimentAudioDTO?].self, forKey: .experimentAudiosByLocale)?
				.compactMapValues { $0 }
		)
	}
}

enum AudioSelection: String, Decodable, Equatable, Sendable {
	/// The default of a variation: every audio of the product, no override.
	case all
	case specific
	case position

	/// A value this SDK does not know reads as `all` (no override) instead of failing the product.
	init(from decoder: Decoder) throws {
		let value = try decoder.singleValueContainer().decode(String.self)
		self = AudioSelection(rawValue: value) ?? .all
	}
}

struct ExperimentAudioDTO: Decodable, Equatable, Sendable {
	let id: String
	let audioUrl: String
	let name: String?
	let type: String
	let locale: String?
	let durationMs: Double?
	let reviewer: ExperimentReviewerDTO?

	init(
		id: String,
		audioUrl: String,
		name: String? = nil,
		type: String,
		locale: String? = nil,
		durationMs: Double? = nil,
		reviewer: ExperimentReviewerDTO? = nil
	) {
		self.id = id
		self.audioUrl = audioUrl
		self.name = name
		self.type = type
		self.locale = locale
		self.durationMs = durationMs
		self.reviewer = reviewer
	}
}

struct ExperimentReviewerDTO: Decodable, Equatable, Sendable {
	let id: String?
	let fullName: String?
	let pictureUrl: String?
	let description: String?

	init(id: String? = nil, fullName: String? = nil, pictureUrl: String? = nil, description: String? = nil) {
		self.id = id
		self.fullName = fullName
		self.pictureUrl = pictureUrl
		self.description = description
	}
}

struct ResolvedWidgetData: Equatable, Sendable {
	let productInternalId: String
	let productName: String?
	let review: ReviewDTO
	let allReviews: [ReviewDTO]
	let audioType: String
	let experimentId: String?
	let variationId: String?
	let remoteConfig: WidgetRemoteConfigDTO?
	/// The v5 config, for an SDK configured with `.v5`
	var v5Config: EkooV5Config = .default
}
