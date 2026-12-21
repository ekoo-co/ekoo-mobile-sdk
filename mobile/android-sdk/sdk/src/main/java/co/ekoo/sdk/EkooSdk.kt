package co.ekoo.sdk

/**
 * The web widget a site uses, and so the widget the SDK draws and the configs it reads: the site that loads
 * `widget-4.0.0-standalone.js` uses [V4], the one that loads `widget-5.0.0.js` uses [V5]. Each reads its own
 * configs, edited apart in the backoffice.
 */
public enum class EkooWidgetVersion { V4, V5 }

/**
 * Where the SDK reads the widgets and sends their stats: Ekoo's production, its preproduction (to try a config
 * before it goes live), or another server.
 */
public sealed class EkooEnvironment(public val baseUrl: String) {
	/** `https://app.ekoo.co` */
	public data object Production : EkooEnvironment("https://app.ekoo.co")

	/** `https://app.ekoo.dev` */
	public data object Preproduction : EkooEnvironment("https://app.ekoo.dev")

	/** Another server, such as a local one */
	public data class Custom(val url: String) : EkooEnvironment(url)

	public companion object {
		/** The environment of [baseUrl]: production or preproduction when it is theirs, else custom */
		public fun of(baseUrl: String): EkooEnvironment = when (baseUrl.trimEnd('/')) {
			Production.baseUrl -> Production
			Preproduction.baseUrl -> Preproduction
			else -> Custom(baseUrl)
		}
	}
}

/** What [EkooSdk.configure] was given, read by the widgets and the stats. */
internal data class EkooSdkConfiguration(
	val baseUrl: String,
	val websiteId: String,
	val apiKey: String? = null,
	val sessionIdProvider: () -> String = { java.util.UUID.randomUUID().toString() },
	val logger: ((EkooLogEvent) -> Unit)? = null,
	val widgetVersion: EkooWidgetVersion = EkooWidgetVersion.V4
) {
	/** The environment of [baseUrl] */
	val environment: EkooEnvironment get() = EkooEnvironment.of(baseUrl)
}

public data class EkooLogEvent(
	val level: EkooLogLevel,
	val message: String
)

public enum class EkooLogLevel {
	DEBUG,
	INFO,
	WARNING,
	ERROR
}

public object EkooSdk {
	// Set from the React Native bridge's thread, read by the widgets on the main one
	@Volatile
	private var configuration: EkooSdkConfiguration? = null

	/**
	 * Configures the SDK, once before the first widget, on [environment] (production by default). Called again, it
	 * applies to the widgets loaded next: to switch every widget, show the screen's widgets again.
	 */
	public fun configure(
		environment: EkooEnvironment = EkooEnvironment.Production,
		websiteId: String,
		apiKey: String? = null,
		sessionIdProvider: () -> String = { java.util.UUID.randomUUID().toString() },
		widgetVersion: EkooWidgetVersion = EkooWidgetVersion.V4,
		logger: ((EkooLogEvent) -> Unit)? = null
	): Unit = configure(environment.baseUrl, websiteId, apiKey, sessionIdProvider, widgetVersion, logger)

	/** Configures the SDK on the server at [baseUrl]: `configure(EkooEnvironment.Custom(baseUrl), ...)` */
	public fun configure(
		baseUrl: String,
		websiteId: String,
		apiKey: String? = null,
		sessionIdProvider: () -> String = { java.util.UUID.randomUUID().toString() },
		widgetVersion: EkooWidgetVersion = EkooWidgetVersion.V4,
		// Last: a logger can still be given as a trailing lambda
		logger: ((EkooLogEvent) -> Unit)? = null
	) {
		configuration = EkooSdkConfiguration(
			baseUrl = baseUrl,
			websiteId = websiteId,
			apiKey = apiKey,
			sessionIdProvider = sessionIdProvider,
			logger = logger,
			widgetVersion = widgetVersion
		)
	}

	/** The environment given to [configure]; null before it is called. */
	public val environment: EkooEnvironment?
		get() = configuration?.environment

	/** The configuration given to [configure] */
	internal fun requireConfiguration(): EkooSdkConfiguration {
		return configuration ?: throw EkooSdkError.NotConfigured
	}

	internal fun resetForTesting() {
		configuration = null
	}
}
