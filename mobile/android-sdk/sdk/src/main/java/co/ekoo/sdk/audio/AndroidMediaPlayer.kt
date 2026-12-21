package co.ekoo.sdk.audio

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat

/**
 * The players of the widgets. With the app's context they behave as a phone's audio should: they ask the other
 * apps to pause (a song, a podcast, which resume after), pause when a call or another app takes the audio, and
 * pause when the headphones are unplugged rather than going on through the loudspeaker.
 */
internal class AndroidMediaPlayerFactory(context: Context? = null) : EkooAudioPlayerFactory {
	private val appContext = context?.applicationContext

	override fun create(): EkooAudioPlayer = AndroidMediaPlayer(appContext)
}

/** A spoken review played as media: what the system's volume keys, focus and routing expect */
private val SPEECH = AudioAttributes.Builder()
	.setUsage(AudioAttributes.USAGE_MEDIA)
	.setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
	.build()

/**
 * The audio focus and the headphones while a widget plays. The focus is transient: a review is short, the app
 * that was playing pauses and resumes after it. A speech is paused rather than lowered under a notification.
 */
private class AudioOutput(private val context: Context, private val onLost: () -> Unit) {
	private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
	private val focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
		.setAudioAttributes(SPEECH)
		.setWillPauseWhenDucked(true)
		.setOnAudioFocusChangeListener({ change ->
			// A call, another app playing, or a notification over a speech: paused, not resumed on its own
			if (change == AudioManager.AUDIOFOCUS_LOSS ||
				change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT ||
				change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK
			) {
				onLost()
			}
		}, Handler(Looper.getMainLooper()))
		.build()
	private val noisyReceiver = object : BroadcastReceiver() {
		override fun onReceive(context: Context, intent: Intent) {
			if (intent.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) onLost()
		}
	}
	private var held = false

	/** False when the system refuses it (a call going on): the widget does not play */
	fun acquire(): Boolean {
		if (held) return true
		val manager = audioManager ?: return true
		if (manager.requestAudioFocus(focusRequest) == AudioManager.AUDIOFOCUS_REQUEST_FAILED) return false
		held = true
		// A system broadcast, received however the receiver is exported
		runCatching {
			ContextCompat.registerReceiver(
				context,
				noisyReceiver,
				IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
				ContextCompat.RECEIVER_NOT_EXPORTED
			)
		}
		return true
	}

	fun release() {
		if (!held) return
		held = false
		runCatching { context.unregisterReceiver(noisyReceiver) }
		audioManager?.abandonAudioFocusRequest(focusRequest)
	}
}

private class AndroidMediaPlayer(context: Context?) : EkooAudioPlayer {
	private val output = context?.let { AudioOutput(it) { pause() } }
	private val handler = Handler(Looper.getMainLooper())
	private val progressRunnable = object : Runnable {
		override fun run() {
			val player = mediaPlayer
			// While started, not while `isPlaying`: that is false for a moment as the stream buffers, and the
			// progress would then stop for good while the audio goes on
			if (player != null && prepared && started) {
				listener?.onProgress(player.currentPosition.toLong(), player.duration.toLong())
				handler.postDelayed(this, 250L)
			}
		}
	}

	private var mediaPlayer: MediaPlayer? = null
	private var listener: EkooAudioPlayer.Listener? = null
	private var prepared = false
	private var playWhenReady = false
	/** Started by the widget and not paused, stopped or ended since */
	private var started = false
	private var rate = 1f

	override fun setListener(listener: EkooAudioPlayer.Listener?) {
		this.listener = listener
	}

	override fun load(url: String) {
		release()

		mediaPlayer = MediaPlayer().apply {
			setAudioAttributes(SPEECH)
			setOnPreparedListener { player ->
				prepared = true
				listener?.onReady(player.duration.toLong())
				if (playWhenReady) {
					startPlayback()
				}
			}
			setOnCompletionListener { player ->
				started = false
				output?.release()
				stopProgressUpdates()
				listener?.onProgress(player.duration.toLong(), player.duration.toLong())
				listener?.onCompleted()
			}
			setOnErrorListener { _, what, extra ->
				started = false
				output?.release()
				stopProgressUpdates()
				prepared = false
				playWhenReady = false
				listener?.onError("MediaPlayer error $what/$extra")
				true
			}
		}
		// A malformed or unreachable address is a load error, not a crash
		try {
			mediaPlayer?.setDataSource(url)
			mediaPlayer?.prepareAsync()
		} catch (error: Exception) {
			mediaPlayer?.release()
			mediaPlayer = null
			listener?.onError(error.message ?: "MediaPlayer error")
		}
	}

	override fun play() {
		if (prepared) {
			startPlayback()
		} else {
			playWhenReady = true
		}
	}

	override fun pause() {
		// Paused while preparing: it does not start once ready
		playWhenReady = false
		val player = mediaPlayer ?: return
		// Started, even buffering (`isPlaying` false): the pause is not lost
		if (prepared && (started || player.isPlaying)) {
			started = false
			player.pause()
			output?.release()
			stopProgressUpdates()
			listener?.onPaused()
		}
	}

	override fun seek(toRatio: Float) {
		val player = mediaPlayer ?: return
		if (!prepared) return
		val targetMs = (player.duration * toRatio.coerceIn(0f, 1f)).toInt()
		player.seekTo(targetMs)
	}

	override fun stop() {
		playWhenReady = false
		val player = mediaPlayer ?: return
		if (!prepared) return

		if (started || player.isPlaying) {
			player.pause()
		}
		started = false
		playWhenReady = false
		output?.release()
		player.seekTo(0)
		stopProgressUpdates()
		listener?.onStopped()
	}

	override fun release() {
		stopProgressUpdates()
		output?.release()
		started = false
		prepared = false
		playWhenReady = false
		mediaPlayer?.release()
		mediaPlayer = null
	}

	private fun startPlayback() {
		val player = mediaPlayer ?: return
		if (!prepared) return
		playWhenReady = false
		// Refused (a call going on): it stays paused, as if paused at once
		if (output?.acquire() == false) {
			listener?.onPaused()
			return
		}
		started = true
		player.start()
		// Set while it plays: a speed set on a paused MediaPlayer starts it. Every time, 1x too: a speed changed
		// while paused is applied only now
		applyRate(player)
		listener?.onPlaying()
		startProgressUpdates()
	}

	override fun setRate(rate: Float) {
		this.rate = rate
		val player = mediaPlayer ?: return
		if (prepared && started) applyRate(player)
	}

	private fun applyRate(player: MediaPlayer) {
		runCatching { player.playbackParams = player.playbackParams.setSpeed(rate) }
	}

	private fun startProgressUpdates() {
		stopProgressUpdates()
		handler.post(progressRunnable)
	}

	private fun stopProgressUpdates() {
		handler.removeCallbacks(progressRunnable)
	}
}
