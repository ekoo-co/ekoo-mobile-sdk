package co.ekoo.sdk.model

import co.ekoo.sdk.EkooSdkError

public data class EkooWidgetOptions(
	val reviewId: String? = null,
	val autoplay: Boolean = false,
	val showTranscript: Boolean = false,
	val alwaysOpen: Boolean = false,
	/**
	 * Shown on a list page among other products, like the web's `is-a-list-page`. Several widgets on one screen
	 * make a list page anyway; this flags it from the first widget's stats on.
	 */
	val listPage: Boolean = false
)

public enum class EkooWidgetEventType {
	VISIBLE,
	HIDDEN,
	PLAY_STARTED,
	PLAY_MILESTONE,
	PLAY_PAUSED,
	PLAY_STOPPED,
	TRANSCRIPT_OPENED,
	TRANSCRIPT_CLOSED,
	ERROR
}

/** The listening milestones, named after the web widget's statistics: [statType] is the stat's `type`. */
public enum class EkooPlayedMilestone(
	/** The web widget's stat for this milestone (`played-25`...), as in the Ekoo dashboards */
	public val statType: String
) {
	/** Position 3 seconds or more */
	PLAYED_3_SECONDS("played-3-seconds"),
	/** Position 25 % of the audio or more */
	PLAYED_25("played-25"),
	/** Position 50 % or more */
	PLAYED_50("played-50"),
	/** Position 75 % or more */
	PLAYED_75("played-75"),
	/** Position 90 % or more, or the end of the audio, as on the web */
	PLAYED_100("played-100")
}

public data class EkooWidgetEvent(
	val type: EkooWidgetEventType,
	val widgetId: String,
	val productId: String,
	val productInternalId: String? = null,
	val reviewId: String? = null,
	val reason: String? = null,
	val milestone: EkooPlayedMilestone? = null,
	val error: EkooSdkError? = null,
	/** The review the widget shows. Set on VISIBLE, like the web widget's `ekoovisible` detail. */
	val review: EkooPublicReview? = null
)

/** Public view of a review, same shape as the web widget's `getPublicReview`. No reviewer email. */
public data class EkooPublicReview(
	val id: String,
	val name: String,
	val type: String,
	val locale: String,
	val audioUrl: String,
	val reviewer: EkooPublicReviewer
) {
	internal companion object {
		fun from(review: ReviewDto): EkooPublicReview {
			val firstName = review.user?.firstname.orEmpty()
			val lastName = review.user?.lastname.orEmpty()
			return EkooPublicReview(
				id = review.id,
				name = review.name.orEmpty(),
				type = review.type,
				locale = review.locale.orEmpty(),
				audioUrl = review.audioUrl,
				reviewer = EkooPublicReviewer(
					id = review.user?.id.orEmpty(),
					firstName = firstName,
					lastName = lastName,
					fullName = listOf(firstName, lastName).filter { it.isNotEmpty() }.joinToString(" "),
					imageUrl = review.user?.imageUrl.orEmpty(),
					description = review.user?.description.orEmpty()
				)
			)
		}
	}
}

public data class EkooPublicReviewer(
	val id: String,
	val firstName: String,
	val lastName: String,
	val fullName: String,
	val imageUrl: String,
	val description: String
)

internal sealed interface EkooWidgetState {
	data object Idle : EkooWidgetState
	data object Loading : EkooWidgetState
	data class Visible(val resolved: ResolvedWidgetData) : EkooWidgetState
	data class Hidden(val reason: String) : EkooWidgetState
	data object Playing : EkooWidgetState
	data object Paused : EkooWidgetState
	data object Stopped : EkooWidgetState
}
