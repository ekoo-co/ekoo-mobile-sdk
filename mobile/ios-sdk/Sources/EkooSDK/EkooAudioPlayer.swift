import Foundation

@MainActor
protocol EkooAudioPlayer: AnyObject {
	var listener: EkooAudioPlayerListener? { get set }
	func load(url: String)
	func play()
	func pause()
	func stop()
	func seek(toRatio: Double)
	/// The playback speed (widget 5.0.0's speed button), kept for the next plays
	func setRate(_ rate: Double)
	func release()
}

extension EkooAudioPlayer {
	func setRate(_ rate: Double) {}
}

@MainActor
protocol EkooAudioPlayerListener: AnyObject {
	func onReady(durationMs: Int64)
	func onPlaying()
	func onPaused()
	func onStopped()
	func onCompleted()
	func onProgress(positionMs: Int64, durationMs: Int64)
	func onError(message: String)
}

@MainActor
protocol EkooAudioPlayerFactory {
	func create() -> EkooAudioPlayer
}
