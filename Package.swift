// swift-tools-version: 6.0
import PackageDescription

let package = Package(
	name: "ekoo-mobile-sdk",
	platforms: [
		.iOS(.v16),
		.macOS(.v14)
	],
	products: [
		.library(
			name: "EkooSDK",
			targets: ["EkooSDK"]
		)
	],
	targets: [
		.target(
			name: "EkooSDK",
			path: "mobile/ios-sdk/Sources/EkooSDK",
			// What the SDK collects, for the app's privacy report
			resources: [.copy("PrivacyInfo.xcprivacy")]
		),
		.testTarget(
			name: "EkooSDKTests",
			dependencies: ["EkooSDK"],
			path: "mobile/ios-sdk/Tests/EkooSDKTests"
		)
	]
)
