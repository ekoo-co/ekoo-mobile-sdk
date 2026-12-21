import Foundation
import Testing
@testable import EkooSDK

@MainActor
private final class Counter {
	var value = 0
}

@MainActor
@Suite("Product cache and labels")
struct ProductCacheTests {
	private let product = ProductResponseDTO(id: "p1", reviews: [])

	@Test("widgets asking the same product at once read it once")
	func sharedRead() async throws {
		let cache = ProductCache()
		let reads = Counter()
		let product = product
		let first = Task {
			try await cache.product(key: "k") {
				reads.value += 1
				try await Task.sleep(nanoseconds: 10_000_000)
				return product
			}
		}
		let second = Task {
			try await cache.product(key: "k") {
				reads.value += 1
				return product
			}
		}
		let answers = [try await first.value, try await second.value]
		#expect(answers.map { $0?.id } == ["p1", "p1"])
		#expect(reads.value == 1)
	}

	@Test("a failed read is not kept, and an answer is read again once expired")
	func failureAndExpiry() async throws {
		var date = Date(timeIntervalSince1970: 0)
		let cache = ProductCache(now: { date })
		var reads = 0
		let product = product
		struct Offline: Error {}
		await #expect(throws: Offline.self) {
			try await cache.product(key: "k") {
				reads += 1
				throw Offline()
			}
		}
		_ = try await cache.product(key: "k") { reads += 1; return product }
		_ = try await cache.product(key: "k") { reads += 1; return product }
		#expect(reads == 2)

		date = date.addingTimeInterval(ProductCache.lifetime)
		_ = try await cache.product(key: "k") { reads += 1; return product }
		#expect(reads == 3)
	}

	@Test("labels follow the web, French for fr and English otherwise, with the hook text as context")
	func labels() {
		var appearances = EkooStandaloneStyleContext.default.appearances
		appearances.closedStateSecondaryText = "Les secrets du produit !"
		let context = WidgetLabels.context(resolved: nil, appearances: appearances, productId: "cd-123456")

		#expect(WidgetLabels.of(locale: "fr-FR", context: context).play == "Lecture Les secrets du produit !")
		#expect(WidgetLabels.of(locale: "de", context: context).play == "Play Les secrets du produit !")
		#expect(WidgetLabels.of(locale: "fr").closeTranscript == "Fermer la transcription")
		appearances.closedStateSecondaryText = ""
		#expect(WidgetLabels.context(resolved: nil, appearances: appearances, productId: "cd-123456") == "cd-123456")
	}
}
