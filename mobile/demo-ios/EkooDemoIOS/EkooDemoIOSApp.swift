import AVFoundation
import EkooSDK
import SwiftUI

@main
struct EkooDemoIOSApp: App {
	init() {
		// Once, before the first widget
		EkooSDK.configure(
			environment: .production,
			websiteId: Shop.websiteId,
			logger: { event in print("[Ekoo] \(event.level.rawValue): \(event.message)") },
			widgetVersion: .v5
		)
		// The audio session stays your app's choice: with this one, reviews are heard in silent mode too
		try? AVAudioSession.sharedInstance().setCategory(.playback, mode: .spokenAudio)
	}

	var body: some Scene {
		WindowGroup {
			ContentView()
		}
	}
}
