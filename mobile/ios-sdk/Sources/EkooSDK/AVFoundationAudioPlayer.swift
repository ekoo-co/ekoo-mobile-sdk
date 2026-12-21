import Foundation

#if canImport(AVFoundation)
import AVFoundation

@MainActor
struct AVFoundationAudioPlayerFactory: EkooAudioPlayerFactory {
	func create() -> EkooAudioPlayer {
		AVFoundationAudioPlayer()
	}
}

@MainActor
private final class AVFoundationAudioPlayer: EkooAudioPlayer {
	weak var listener: EkooAudioPlayerListener?

	private var player: AVPlayer?
	private var playerItem: AVPlayerItem?
	private var timeObserver: Any?
	private var statusObservation: NSKeyValueObservation?
	private var timeControlObservation: NSKeyValueObservation?
	private var endObservation: NSObjectProtocol?
	private var failureObservation: NSObjectProtocol?
	/// Started by the widget and not paused, stopped or ended since: a pause from elsewhere is then reported
	private var isStarted = false
	private var playWhenReady = false
	private var preparedDurationMs: Int64 = 0
	private var rate: Float = 1
	/// Its duration read: from then on it plays and seeks (ready to play, AVPlayer can still be reading it).
	private var isPrepared = false

	func load(url: String) {
		release()

		guard let resolvedURL = URL(string: url) else {
			listener?.onError(message: "Invalid audio URL.")
			return
		}

		let item = AVPlayerItem(url: resolvedURL)
		// Speech sped up keeps its pitch
		item.audioTimePitchAlgorithm = .timeDomain
		let player = AVPlayer(playerItem: item)
		player.defaultRate = rate
		self.player = player
		self.playerItem = item

		statusObservation = item.observe(\.status, options: [.initial, .new]) { [weak self] item, _ in
			Task { @MainActor [weak self] in
				guard let self else { return }
				switch item.status {
				case .readyToPlay:
					guard !self.isPrepared else { return }
					let durationMs = await self.loadPreparedDuration(for: item)
					// Released or loading another file meanwhile: this one is no longer its
					guard item === self.playerItem, !self.isPrepared else { return }
					self.preparedDurationMs = durationMs
					self.isPrepared = true
					self.listener?.onReady(durationMs: durationMs)
					if self.playWhenReady {
						self.startPlayback()
					}
				case .failed:
					self.listener?.onError(message: item.error?.localizedDescription ?? "AVPlayer failed to load.")
				default:
					break
				}
			}
		}

		// Paused from outside the widget (a call, Siri, headphones taken out, another app's audio): the widget shows
		// it paused, not playing with its progress stuck
		timeControlObservation = player.observe(\.timeControlStatus, options: [.new]) { [weak self] observed, _ in
			Task { @MainActor [weak self] in
				guard let self, observed === self.player, self.isStarted, observed.timeControlStatus == .paused, !self.isAtEnd else { return }
				self.isStarted = false
				self.stopProgressUpdates()
				self.listener?.onPaused()
			}
		}

		// The stream broken off before its end: an error, not a listen that never moves again
		failureObservation = NotificationCenter.default.addObserver(
			forName: .AVPlayerItemFailedToPlayToEndTime,
			object: item,
			queue: .main
		) { [weak self] notification in
			let message = (notification.userInfo?[AVPlayerItemFailedToPlayToEndTimeErrorKey] as? Error)?.localizedDescription
			Task { @MainActor [weak self] in
				guard let self else { return }
				self.isStarted = false
				self.stopProgressUpdates()
				self.listener?.onError(message: message ?? "AVPlayer failed to play to the end.")
			}
		}

		endObservation = NotificationCenter.default.addObserver(
			forName: .AVPlayerItemDidPlayToEndTime,
			object: item,
			queue: .main
		) { [weak self] _ in
			Task { @MainActor [weak self] in
				guard let self else { return }
				self.isStarted = false
				let durationMs = self.preparedDurationMs
				self.listener?.onProgress(positionMs: durationMs, durationMs: durationMs)
				self.stopProgressUpdates()
				self.listener?.onCompleted()
			}
		}
	}

	func play() {
		guard player != nil else { return }
		if isReadyToPlay {
			startPlayback()
		} else {
			playWhenReady = true
		}
	}

	func pause() {
		playWhenReady = false
		isStarted = false
		guard let player else { return }
		player.pause()
		// Paused, its progress is not reported: a seek then sends no listening milestone, like the web
		stopProgressUpdates()
		listener?.onPaused()
	}

	func stop() {
		playWhenReady = false
		isStarted = false
		guard let player else { return }
		player.pause()
		stopProgressUpdates()
		player.seek(to: .zero)
		listener?.onStopped()
	}

	func seek(toRatio: Double) {
		guard let player, preparedDurationMs > 0 else { return }
		let targetSeconds = Double(preparedDurationMs) / 1000.0 * max(0, min(1, toRatio))
		player.seek(to: CMTime(seconds: targetSeconds, preferredTimescale: 600))
	}

	func setRate(_ rate: Double) {
		self.rate = Float(rate)
		guard let player else { return }
		player.defaultRate = self.rate
		if player.rate != 0 { player.rate = self.rate }
	}

	func release() {
		stopProgressUpdates()
		playWhenReady = false
		isStarted = false
		statusObservation?.invalidate()
		statusObservation = nil
		timeControlObservation?.invalidate()
		timeControlObservation = nil
		for observation in [endObservation, failureObservation].compactMap({ $0 }) {
			NotificationCenter.default.removeObserver(observation)
		}
		endObservation = nil
		failureObservation = nil
		player?.pause()
		player = nil
		playerItem = nil
		preparedDurationMs = 0
		isPrepared = false
	}

	private var isReadyToPlay: Bool {
		isPrepared
	}

	/// At its end: the pause AVPlayer makes there is the end, reported by its own notification
	private var isAtEnd: Bool {
		guard let player, preparedDurationMs > 0 else { return false }
		return player.currentTime().seconds * 1000 >= Double(preparedDurationMs) - 300
	}

	private func startPlayback() {
		guard let player else { return }
		playWhenReady = false
		isStarted = true
		player.play()
		// Every play reports its progress, a replay after the end too
		startProgressUpdates()
		listener?.onPlaying()
	}

	private func startProgressUpdates() {
		guard timeObserver == nil, let player else { return }
		timeObserver = player.addPeriodicTimeObserver(
			forInterval: CMTime(seconds: 0.25, preferredTimescale: 600),
			queue: .main
		) { [weak self] time in
			Task { @MainActor [weak self] in
				guard let self else { return }
				let durationMs = self.preparedDurationMs
				let positionMs = Int64(time.seconds * 1000)
				self.listener?.onProgress(positionMs: max(0, positionMs), durationMs: durationMs)
			}
		}
	}

	private func stopProgressUpdates() {
		if let timeObserver, let player {
			player.removeTimeObserver(timeObserver)
		}
		timeObserver = nil
	}

	private func loadPreparedDuration(for item: AVPlayerItem) async -> Int64 {
		do {
			let duration = try await item.asset.load(.duration)
			let durationSeconds = duration.seconds
			guard durationSeconds.isFinite, !durationSeconds.isNaN else {
				return 0
			}

			return Int64(durationSeconds * 1000)
		} catch {
			return 0
		}
	}
}

#else

@MainActor
struct AVFoundationAudioPlayerFactory: EkooAudioPlayerFactory {
	func create() -> EkooAudioPlayer {
		UnsupportedAudioPlayer()
	}
}

@MainActor
private final class UnsupportedAudioPlayer: EkooAudioPlayer {
	weak var listener: EkooAudioPlayerListener?

	func load(url: String) {
		listener?.onError(message: "Audio playback is not supported on this platform.")
	}

	func play() {}
	func pause() {}
	func stop() {}
	func seek(toRatio: Double) {}
	func release() {}
}
#endif
