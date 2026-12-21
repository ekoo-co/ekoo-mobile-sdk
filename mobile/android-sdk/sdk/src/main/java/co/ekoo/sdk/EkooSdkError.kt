package co.ekoo.sdk

public sealed class EkooSdkError(message: String) : Exception(message) {
	public data object NotConfigured : EkooSdkError("EkooSdk must be configured before using a widget.")
	public data object InvalidProductId : EkooSdkError("The widget productId cannot be empty.")
	public data object InvalidBaseUrl : EkooSdkError("The SDK baseUrl is invalid.")
	public data class Network(val detail: String) : EkooSdkError(detail)
	public data class Hidden(val reason: String) : EkooSdkError(reason)
	public data class UnsupportedPlatform(val detail: String) : EkooSdkError(detail)
}
