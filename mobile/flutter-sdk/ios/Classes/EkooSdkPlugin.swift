import Flutter
import UIKit
import EkooSDK

public class EkooSdkPlugin: NSObject, FlutterPlugin {
	public static func register(with registrar: FlutterPluginRegistrar) {
		let channel = FlutterMethodChannel(name: "co.ekoo.sdk/main", binaryMessenger: registrar.messenger())
		registrar.addMethodCallDelegate(EkooSdkPlugin(), channel: channel)
		registrar.register(EkooWidgetFactory(messenger: registrar.messenger(), sticky: false), withId: "co.ekoo.sdk/widget")
		registrar.register(EkooWidgetFactory(messenger: registrar.messenger(), sticky: true), withId: "co.ekoo.sdk/sticky")
	}

	public func handle(_ call: FlutterMethodCall, result: @escaping FlutterResult) {
		switch call.method {
		case "configure":
			guard let args = call.arguments as? [String: Any], let websiteId = args["websiteId"] as? String else {
				result(FlutterError(code: "INVALID_ARGUMENTS", message: "websiteId is required", details: nil))
				return
			}
			let environment: EkooEnvironment
			if let baseUrlString = args["baseUrl"] as? String {
				guard let baseUrl = URL(string: baseUrlString) else {
					result(FlutterError(code: "INVALID_ARGUMENTS", message: "baseUrl is not a URL", details: nil))
					return
				}
				environment = EkooEnvironment(baseUrl: baseUrl)
			} else {
				environment = args["environment"] as? String == "preproduction" ? .preproduction : .production
			}
			let apiKey = args["apiKey"] as? String
			let version: EkooWidgetVersion = args["widgetVersion"] as? String == "v5" ? .v5 : .v4
			DispatchQueue.main.async {
				EkooSDK.configure(environment: environment, websiteId: websiteId, apiKey: apiKey, widgetVersion: version)
				result(nil)
			}
		default:
			result(FlutterMethodNotImplemented)
		}
	}
}
