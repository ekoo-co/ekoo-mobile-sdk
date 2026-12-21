import SwiftUI
import EkooSDK

@main
struct EkooDemoIOSApp: App {
	init() {
		// Once, before the first widget. EKOO_BASE_URL (a launch environment variable) points the demo at
		// another server.
		let baseUrl = ProcessInfo.processInfo.environment["EKOO_BASE_URL"].flatMap(URL.init(string:))
		EkooSDK.configure(
			environment: baseUrl.map { .custom($0) } ?? .production,
			websiteId: DemoProduct.websiteId,
			logger: { event in print("[Ekoo] \(event.level.rawValue): \(event.message)") },
			widgetVersion: .v5
		)
	}

	var body: some Scene {
		WindowGroup {
			ContentView()
		}
	}
}
