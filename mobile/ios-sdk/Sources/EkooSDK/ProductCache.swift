import Foundation

/// Product answers shared by the app's widgets, like the web widget's request cache: a product shown by several
/// widgets, or on a screen opened again, is read once. A read in flight is shared; a failed one is not kept. An
/// answer is kept `lifetime` seconds, so a change made in the backoffice shows in an app left open.
@MainActor
final class ProductCache {
	static let shared = ProductCache()
	static let lifetime: TimeInterval = 5 * 60
	/// Widget 5.0.0's `PRODUCT_CACHE_MS`
	static let v5Lifetime: TimeInterval = 60
	static let maxEntries = 200

	private struct Entry {
		let request: Task<ProductResponseDTO?, Error>
		let createdAt: Date
		let lifetime: TimeInterval

		func isFresh(at date: Date) -> Bool { date.timeIntervalSince(createdAt) < lifetime }
	}

	private var entries: [String: Entry] = [:]
	private let now: () -> Date

	init(now: @escaping () -> Date = Date.init) {
		self.now = now
	}

	func product(
		key: String,
		lifetime: TimeInterval = ProductCache.lifetime,
		fetch: @escaping @MainActor () async throws -> ProductResponseDTO?
	) async throws -> ProductResponseDTO? {
		let date = now()
		let entry: Entry
		if let cached = entries[key], cached.isFresh(at: date) {
			entry = cached
		} else {
			if entries.count >= Self.maxEntries {
				entries = entries.filter { $0.value.isFresh(at: date) }
			}
			if entries.count >= Self.maxEntries { entries = [:] }
			// Not the caller's task: a widget gone while it reads does not cancel the read the others wait for
			entry = Entry(request: Task { try await fetch() }, createdAt: date, lifetime: lifetime)
			entries[key] = entry
		}
		do {
			return try await entry.request.value
		} catch {
			// The read failed: the next widget reads again
			if entries[key]?.request == entry.request { entries[key] = nil }
			throw error
		}
	}

	func removeAll() {
		entries = [:]
	}
}

/// `inner`, its answers shared through `cache`.
@MainActor
struct CachingProductService: EkooProductServing {
	let inner: EkooProductServing
	var cache: ProductCache = .shared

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
		// The v4 and v5 reads of a product are two answers (their configs differ)
		let key = [version.rawValue, baseUrl.absoluteString, websiteId, productId, locale, variant, apiKey ?? ""]
			.joined(separator: "\u{0}")
		let inner = inner
		return try await cache.product(key: key, lifetime: version == .v5 ? ProductCache.v5Lifetime : ProductCache.lifetime) {
			try await inner.fetchProduct(
				baseUrl: baseUrl,
				websiteId: websiteId,
				productId: productId,
				locale: locale,
				variant: variant,
				apiKey: apiKey,
				version: version
			)
		}
	}
}
