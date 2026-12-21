package co.ekoo.sdk.audio

internal interface EkooAudioPlayer {
	fun setListener(listener: Listener?)

	fun load(url: String)

	fun play()

	fun pause()

	fun stop()

	fun seek(toRatio: Float)

	/** The playback speed (widget 5.0.0's speed button), kept for the next plays */
	fun setRate(rate: Float) {}

	fun release()

	interface Listener {
		fun onReady(durationMs: Long)

		fun onPlaying()

		fun onPaused()

		fun onStopped()

		fun onCompleted()

		fun onProgress(positionMs: Long, durationMs: Long)

		fun onError(message: String)
	}
}

internal fun interface EkooAudioPlayerFactory {
	fun create(): EkooAudioPlayer
}
