import Foundation

@MainActor
protocol EkooProductServing {
	func fetchProduct(
		baseUrl: URL,
		websiteId: String,
		productId: String,
		locale: String,
		variant: String,
		apiKey: String?
	) async throws -> ProductResponseDTO?

	/// The read of `version`'s route: v4 `/ws/websites/…` (the standalone config), v5 `/ws/v5/websites/…`
	/// (one config per v5 type).
	func fetchProduct(
		baseUrl: URL,
		websiteId: String,
		productId: String,
		locale: String,
		variant: String,
		apiKey: String?,
		version: EkooWidgetVersion
	) async throws -> ProductResponseDTO?
}

extension EkooProductServing {
	/// A service that knows one route only serves it for both versions (test doubles).
	func fetchProduct(
		baseUrl: URL,
		websiteId: String,
		productId: String,
		locale: String,
		variant: String,
		apiKey: String?,
		version: EkooWidgetVersion
	) async throws -> ProductResponseDTO? {
		try await fetchProduct(
			baseUrl: baseUrl, websiteId: websiteId, productId: productId, locale: locale, variant: variant, apiKey: apiKey
		)
	}
}

/// The SDK's own network session: no cookie sent or kept, and nothing on disk, whatever the app's shared session holds.
enum EkooURLSession {
	static func configuration() -> URLSessionConfiguration {
		let configuration = URLSessionConfiguration.ephemeral
		configuration.httpCookieStorage = nil
		configuration.httpShouldSetCookies = false
		configuration.httpCookieAcceptPolicy = .never
		return configuration
	}

	static let shared = URLSession(configuration: configuration())
}

@MainActor
struct URLSessionProductService: EkooProductServing {
	init() {}

	func fetchProduct(
		baseUrl: URL,
		websiteId: String,
		productId: String,
		locale: String,
		variant: String,
		apiKey: String?
	) async throws -> ProductResponseDTO? {
		try await fetchProduct(
			baseUrl: baseUrl, websiteId: websiteId, productId: productId, locale: locale, variant: variant, apiKey: apiKey,
			version: .v4
		)
	}

	func fetchProduct(
		baseUrl: URL,
		websiteId: String,
		productId: String,
		locale: String,
		variant: String,
		apiKey: String?,
		version: EkooWidgetVersion
	) async throws -> ProductResponseDTO? {
		guard let url = Self.productURL(
			baseUrl: baseUrl, websiteId: websiteId, productId: productId, locale: locale, variant: variant, version: version
		) else {
			throw EkooSdkError.invalidBaseUrl
		}
		return try await read(url: url, apiKey: apiKey)
	}

	/// The web widget's product address: v4 names the standalone type, v5 none (its answer has every type).
	static func productURL(
		baseUrl: URL,
		websiteId: String,
		productId: String,
		locale: String,
		variant: String,
		version: EkooWidgetVersion
	) -> URL? {
		guard var components = URLComponents(url: baseUrl, resolvingAgainstBaseURL: false) else {
			return nil
		}
		// Each id is one path segment: `/`, `?`, `#`, `%` and spaces are encoded, so it never changes the address
		var segmentAllowed = CharacterSet.urlPathAllowed
		segmentAllowed.remove(charactersIn: "/")
		func segment(_ value: String) -> String {
			value.addingPercentEncoding(withAllowedCharacters: segmentAllowed) ?? value
		}
		let basePath = components.percentEncodedPath.hasSuffix("/")
			? String(components.percentEncodedPath.dropLast())
			: components.percentEncodedPath
		let route = version == .v5 ? "/ws/v5/websites/" : "/ws/websites/"
		components.percentEncodedPath = "\(basePath)\(route)\(segment(websiteId))/products/\(segment(productId))"

		components.queryItems = version == .v5
			? [URLQueryItem(name: "locale", value: locale), URLQueryItem(name: "variant", value: variant)]
			: [
				URLQueryItem(name: "locale", value: locale),
				URLQueryItem(name: "type", value: "standalone"),
				URLQueryItem(name: "variant", value: variant)
			]
		return components.url
	}

	/// Off the main actor: the request, its retries and the JSON decoding never hold the UI.
	private nonisolated func read(url: URL, apiKey: String?) async throws -> ProductResponseDTO? {
		let maxRetries = 3
		var lastError: Error?

		for attempt in 0..<maxRetries {
			if attempt > 0 {
				try await Task.sleep(nanoseconds: UInt64(attempt) * 1_000_000_000)
			}
			do {
				var request = URLRequest(url: url)
				// As on Android, rather than the system's 60 s
				request.timeoutInterval = 10
				request.setValue("application/json", forHTTPHeaderField: "Accept")
				if let apiKey {
					request.setValue("Bearer \(apiKey)", forHTTPHeaderField: "Authorization")
				}
				let (data, response) = try await EkooURLSession.shared.data(for: request)
				guard let httpResponse = response as? HTTPURLResponse else {
					throw EkooSdkError.network(message: "Invalid HTTP response.")
				}
				return try ProductResponseParser.parse(data: data, statusCode: httpResponse.statusCode)
			} catch let error as EkooSdkError {
				throw error  // SDK errors: no retry
			} catch {
				lastError = error
			}
		}
		throw lastError ?? EkooSdkError.network(message: "Max retries exceeded")
	}
}

/// Reads an answer of the product read, apart from the network so it can be tested.
///
/// - Returns nil for a product the API does not know: it answers 200 with `{ "type": "ERR_DB_MISSING" }`
///   (or a legacy `{ "error": ... }`), like the web widget's `isProductErrorResponse`.
/// - Throws a `ProductReadTransientError` (retried) for a server failure: 5xx or `ERR_DB_READ`.
/// - Throws an `EkooSdkError` (not retried) for any other client error or unreadable answer.
enum ProductResponseParser {
	static func parse(data: Data, statusCode: Int) throws -> ProductResponseDTO? {
		if statusCode >= 500 {
			throw ProductReadTransientError(message: "HTTP \(statusCode)")
		}

		let decoder = JSONDecoder()
		let probe = try? decoder.decode(ProductErrorProbeDTO.self, from: data)

		if probe?.type == ProductErrorProbeDTO.readFailedType {
			throw ProductReadTransientError(message: probe?.message ?? "Product read failed")
		}
		// A legacy `{ error }` means no product only when answered as found or not found: a 401 or 403 is a failure
		if probe?.type == ProductErrorProbeDTO.missingType
			|| (probe?.error != nil && ((200...299).contains(statusCode) || statusCode == 404)) {
			return nil
		}
		if !(200...299).contains(statusCode) {
			throw EkooSdkError.network(message: probe?.message ?? probe?.type ?? "HTTP \(statusCode)")
		}
		if data.isEmpty {
			return nil
		}

		do {
			return try decoder.decode(ProductResponseDTO.self, from: data)
		} catch {
			// Another Core error type ({ type, message }) is not a product either
			if probe?.type != nil {
				return nil
			}
			throw EkooSdkError.network(message: "Unreadable product response.")
		}
	}
}

struct ProductReadTransientError: Error, Equatable {
	let message: String
}
