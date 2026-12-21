import Foundation

/// What VoiceOver reads, in the widget's language like the web widget's `ariaLabels`: French for a `fr` locale,
/// English otherwise.
struct WidgetLabels: Equatable, Sendable {
	var play: String
	var pause: String
	var showTranscript: String
	var closeTranscript: String
	var audioProgress: String
	/// Widget 5.0.0's speed button and options chevron
	var speed: String = "Vitesse de lecture"
	var moreOptions: String = "Plus d'options"
	var expanded: String = "développé"
	var collapsed: String = "réduit"
	/// The transcript's dialog (`audioTranscript`)
	var transcript: String = "Transcription audio"
	/// The bubble (`openPlayer` and the player context) and the title of its transcript (`transcriptTitle`)
	var openPlayer: String = "Lecteur audio"
	var transcriptTitle: String = "Transcription"

	static func of(locale: String, context: String = "") -> WidgetLabels {
		let french = locale.lowercased().hasPrefix("fr")
		// The web's player context: which audio, among the widgets of a list
		let trimmed = context.trimmingCharacters(in: .whitespacesAndNewlines)
		let suffix = trimmed.isEmpty ? "" : " \(trimmed)"
		if french {
			return WidgetLabels(
				play: "Lecture\(suffix)",
				pause: "Pause\(suffix)",
				showTranscript: "Afficher la transcription",
				closeTranscript: "Fermer la transcription",
				audioProgress: "Progression de l'audio",
				openPlayer: "Lecteur audio\(suffix)"
			)
		}
		return WidgetLabels(
			play: "Play\(suffix)",
			pause: "Pause\(suffix)",
			showTranscript: "Show transcript",
			closeTranscript: "Close transcript",
			audioProgress: "Audio progress",
			speed: "Playback speed",
			moreOptions: "More options",
			expanded: "expanded",
			collapsed: "collapsed",
			transcript: "Audio transcript",
			openPlayer: "Audio player\(suffix)",
			transcriptTitle: "Transcript"
		)
	}

	/// The web's `getPlayerContextLabel()`: the hook's texts, else the review's name, its author, the product.
	static func context(resolved: ResolvedWidgetData?, appearances: EkooStandaloneAppearances, productId: String) -> String {
		context(
			resolved: resolved,
			mainText: appearances.closedStateMainText,
			secondaryText: appearances.closedStateSecondaryText,
			productId: productId
		)
	}

	/// The same, from the hook's texts as drawn (widget 5.0.0 reads its own config)
	static func context(resolved: ResolvedWidgetData?, mainText: String, secondaryText: String, productId: String) -> String {
		let review = resolved?.review
		let fullName = [review?.user?.firstname, review?.user?.lastname]
			.compactMap { $0 }
			.joined(separator: " ")
		return [
			secondaryText,
			review?.name ?? "",
			review?.user?.description ?? "",
			fullName,
			mainText,
			productId
		]
		.map { $0.trimmingCharacters(in: .whitespacesAndNewlines) }
		.first { !$0.isEmpty } ?? ""
	}
}

#if canImport(SwiftUI)
import SwiftUI

private struct WidgetLabelsKey: EnvironmentKey {
	static let defaultValue = WidgetLabels.of(locale: "fr")
}

extension EnvironmentValues {
	var widgetLabels: WidgetLabels {
		get { self[WidgetLabelsKey.self] }
		set { self[WidgetLabelsKey.self] = newValue }
	}
}
#endif
