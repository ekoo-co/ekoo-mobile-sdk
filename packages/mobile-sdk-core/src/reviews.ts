import type { ExperimentAudio, ProductResponse, Review } from '@ekoo/mobile-sdk-contracts'

export const getAllValidReviews = (product: ProductResponse): Review[] => {
	return (product.reviews || []).filter((review) => Boolean(review.audio_url)).filter((review) => review.is_active)
}

export const selectDefaultReview = (
	reviews: Review[],
	requestedReviewId = ''
): Review | null => {
	if (!reviews.length) {
		return null
	}

	const firstReview = reviews[0]
	if (!firstReview) {
		return null
	}

	if (requestedReviewId) {
		return reviews.find((review) => review.id === requestedReviewId) || firstReview
	}

	return reviews.find((review) => review.is_default) || firstReview
}

export const getAudioType = (reviews: Array<Pick<Review, 'type'>>): string => {
	const types = new Set(reviews.map((review) => review.type))

	if (types.size === 1) {
		return [...types][0] || 'multi'
	}

	return 'multi'
}

export const mapExperimentAudioToReview = (audio: ExperimentAudio | null | undefined): Review | null => {
	if (!audio) {
		return null
	}

	const fullName = audio.reviewer?.fullName || ''
	const [firstname = '', ...lastnameParts] = fullName.split(' ')

	return {
		id: audio.id,
		audio_url: audio.audioUrl,
		type: audio.type,
		is_active: true,
		is_default: true,
		...(audio.name ? { name: audio.name } : {}),
		...(audio.locale ? { locale: audio.locale } : {}),
		...(audio.reviewer
			? {
					user: {
						id: audio.reviewer.id,
						firstname,
						lastname: lastnameParts.join(' '),
						image_url: audio.reviewer.pictureUrl || '',
						description: audio.reviewer.description || '',
						email: audio.reviewer.email || ''
					}
				}
			: {})
	}
}
