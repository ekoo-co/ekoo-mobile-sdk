package co.ekoo.sdk.ui

import androidx.compose.runtime.staticCompositionLocalOf
import co.ekoo.sdk.model.ResolvedWidgetData

/**
 * What TalkBack reads, in the widget's language like the web widget's `ariaLabels`: French for a `fr` locale,
 * English otherwise.
 */
internal data class WidgetLabels(
	val play: String,
	val pause: String,
	val showTranscript: String,
	val closeTranscript: String,
	val audioProgress: String,
	/** Widget 5.0.0's speed button and options chevron */
	val speed: String = "Vitesse de lecture",
	val moreOptions: String = "Plus d'options",
	/** The transcript's dialog (`audioTranscript`) */
	val transcript: String = "Transcription audio",
	/** The bubble (`openPlayer` and the player context), its states, and the title of its transcript */
	val openPlayer: String = "Lecteur audio",
	val expanded: String = "développé",
	val collapsed: String = "réduit",
	val transcriptTitle: String = "Transcription"
) {
	companion object {
		fun of(locale: String, context: String = ""): WidgetLabels {
			val french = locale.lowercase().startsWith("fr")
			// The web's player context: which audio, among the widgets of a list
			val suffix = context.trim().takeIf { it.isNotEmpty() }?.let { " $it" }.orEmpty()
			return if (french) {
				WidgetLabels(
					play = "Lecture$suffix",
					pause = "Pause$suffix",
					showTranscript = "Afficher la transcription",
					closeTranscript = "Fermer la transcription",
					audioProgress = "Progression de l'audio",
					openPlayer = "Lecteur audio$suffix"
				)
			} else {
				WidgetLabels(
					play = "Play$suffix",
					pause = "Pause$suffix",
					showTranscript = "Show transcript",
					closeTranscript = "Close transcript",
					audioProgress = "Audio progress",
					speed = "Playback speed",
					moreOptions = "More options",
					transcript = "Audio transcript",
					openPlayer = "Audio player$suffix",
					expanded = "expanded",
					collapsed = "collapsed",
					transcriptTitle = "Transcript"
				)
			}
		}

		/** The web's `getPlayerContextLabel()`: the hook's texts, else the review's name, its author, the product. */
		fun context(resolved: ResolvedWidgetData?, appearances: EkooStandaloneAppearances, productId: String): String =
			context(resolved, appearances.closedStateMainText, appearances.closedStateSecondaryText, productId)

		/** The same, from the hook's texts as drawn (widget 5.0.0 reads its own config) */
		fun context(resolved: ResolvedWidgetData?, mainText: String, secondaryText: String, productId: String): String {
			val review = resolved?.review
			val fullName = listOfNotNull(review?.user?.firstname, review?.user?.lastname).joinToString(" ").trim()
			return listOf(
				secondaryText,
				review?.name.orEmpty(),
				review?.user?.description.orEmpty(),
				fullName,
				mainText,
				productId
			).map { it.trim() }.firstOrNull { it.isNotEmpty() }.orEmpty()
		}
	}
}

internal val LocalWidgetLabels = staticCompositionLocalOf { WidgetLabels.of("fr") }
