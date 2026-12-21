import Foundation

@MainActor
public enum EkooSDK {
	private static var currentConfiguration: EkooSdkConfiguration?

	/// Configures the SDK, once before the first widget, on `environment` (production by default). Called again,
	/// it applies to the widgets loaded next: to switch every widget, show the screen's widgets again.
	public static func configure(
		environment: EkooEnvironment = .production,
		websiteId: String,
		apiKey: String? = nil,
		sessionIdProvider: @escaping () -> String = { UUID().uuidString },
		logger: EkooLogger? = nil,
		widgetVersion: EkooWidgetVersion = .v4
	) {
		configure(
			baseUrl: environment.baseUrl,
			websiteId: websiteId,
			apiKey: apiKey,
			sessionIdProvider: sessionIdProvider,
			logger: logger,
			widgetVersion: widgetVersion
		)
	}

	/// Configures the SDK on the server at `baseUrl`: `configure(environment: .custom(baseUrl), ...)`.
	public static func configure(
		baseUrl: URL,
		websiteId: String,
		apiKey: String? = nil,
		sessionIdProvider: @escaping () -> String = { UUID().uuidString },
		logger: EkooLogger? = nil,
		widgetVersion: EkooWidgetVersion = .v4
	) {
		currentConfiguration = EkooSdkConfiguration(
			baseUrl: baseUrl,
			websiteId: websiteId,
			apiKey: apiKey,
			sessionIdProvider: sessionIdProvider,
			logger: logger,
			widgetVersion: widgetVersion
		)
		// The stats its last run could not send leave now, before any widget is shown
		StatsOutbox.shared.flush(baseUrl: baseUrl, apiKey: apiKey)
	}

	/// The environment given to `configure`; nil before it is called.
	public static var environment: EkooEnvironment? { currentConfiguration?.environment }

	static func configuration() throws -> EkooSdkConfiguration {
		guard let configuration = currentConfiguration else {
			throw EkooSdkError.notConfigured
		}

		return configuration
	}

	static func resetForTesting() {
		currentConfiguration = nil
	}
}
