import Foundation

public enum EkooSdkError: Error, Sendable, Equatable {
	case notConfigured
	case invalidProductId
	case invalidBaseUrl
	case network(message: String)
	case hidden(reason: String)
	case unsupportedPlatform(String)

	public var message: String {
		switch self {
		case .notConfigured:
			return "EkooSDK must be configured before using a widget."
		case .invalidProductId:
			return "The widget productId cannot be empty."
		case .invalidBaseUrl:
			return "The SDK baseUrl is invalid."
		case .network(let message):
			return message
		case .hidden(let reason):
			return reason
		case .unsupportedPlatform(let detail):
			return detail
		}
	}
}
