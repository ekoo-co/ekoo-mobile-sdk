import SwiftUI

@main
struct EkooDemoIOSApp: App {
	var body: some Scene {
		WindowGroup {
			if ProcessInfo.processInfo.environment["EKOO_GALLERY"] == "1" {
				PresetGalleryView()
			} else if ProcessInfo.processInfo.environment["EKOO_SCENARIO"] == "list" {
				ProductListScenarioView()
			} else if let scenario = ProcessInfo.processInfo.environment["EKOO_SCENARIO"] {
				ProductPageScenarioView(lazyList: scenario != "eager", swapInPlace: scenario == "swap")
			} else {
				ContentView()
			}
		}
	}
}
