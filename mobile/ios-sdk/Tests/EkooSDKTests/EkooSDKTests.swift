import CoreGraphics
import Foundation
import Testing
@testable import EkooSDK

private struct MockProductService: EkooProductServing {
	let result: ProductResponseDTO?

	func fetchProduct(
		baseUrl: URL,
		websiteId: String,
		productId: String,
		locale: String,
		variant: String,
		apiKey: String?
	) async throws -> ProductResponseDTO? {
		result
	}
}

private final class MockStatsService: EkooStatsServing {
	/// Time each send takes, so that sends overlap like on a real network.
	var latencyNanoseconds: UInt64 = 0
	private(set) var payloadTypes: [String] = []
	private(set) var baseUrls: [String] = []
	private(set) var experimentIds: [String?] = []
	private(set) var variationIds: [String?] = []

	func sendStats<Payload>(
		baseUrl: URL,
		envelope: WidgetStatsEnvelope<Payload>,
		apiKey: String?
	) async throws where Payload : WidgetStatsPayload {
		if latencyNanoseconds > 0 {
			try await Task.sleep(nanoseconds: latencyNanoseconds)
		}
		payloadTypes.append(envelope.stats.type)
		baseUrls.append(baseUrl.absoluteString)
		experimentIds.append(envelope.experimentId)
		variationIds.append(envelope.variationId)
	}
}

/// A product read that takes some time, as on a slow network.
private struct SlowProductService: EkooProductServing {
	let result: ProductResponseDTO?

	func fetchProduct(
		baseUrl: URL,
		websiteId: String,
		productId: String,
		locale: String,
		variant: String,
		apiKey: String?
	) async throws -> ProductResponseDTO? {
		try await Task.sleep(nanoseconds: 30_000_000)
		return result
	}
}

/// A product read that fails a number of times before it answers.
@MainActor
private final class FailingProductService: EkooProductServing {
	let result: ProductResponseDTO?
	let error: Error
	var failures: Int
	private(set) var calls = 0

	init(result: ProductResponseDTO?, failures: Int, error: Error) {
		self.result = result
		self.failures = failures
		self.error = error
	}

	func fetchProduct(
		baseUrl: URL,
		websiteId: String,
		productId: String,
		locale: String,
		variant: String,
		apiKey: String?
	) async throws -> ProductResponseDTO? {
		calls += 1
		failures -= 1
		if failures >= 0 { throw error }
		return result
	}
}

@MainActor
private final class MockAudioPlayerFactory: EkooAudioPlayerFactory {
	let player = MockAudioPlayer()

	func create() -> EkooAudioPlayer {
		player
	}
}

@MainActor
private final class MockAudioPlayer: EkooAudioPlayer {
	weak var listener: EkooAudioPlayerListener?
	private(set) var loadedURL: String?

	/// Duration the player reports once loaded; nil while the file is not read yet.
	var readyDurationMs: Int64? = 12_000

	func load(url: String) {
		loadedURL = url
		if let readyDurationMs {
			listener?.onReady(durationMs: readyDurationMs)
		}
	}

	func play() {
		listener?.onPlaying()
	}

	func pause() {
		listener?.onPaused()
	}

	func stop() {
		listener?.onStopped()
	}

	func seek(toRatio: Double) {}

	private(set) var isReleased = false

	func release() {
		isReleased = true
	}

	func emitProgress(positionMs: Int64, durationMs: Int64 = 12_000) {
		listener?.onProgress(positionMs: positionMs, durationMs: durationMs)
	}

	func complete() {
		listener?.onCompleted()
	}
}

@Suite("EkooSDK")
struct EkooSDKTests {
	@Test("stores configuration")
	@MainActor
	func configureSdk() throws {
		EkooSDK.resetForTesting()
		EkooSDK.configure(
			baseUrl: URL(string: "https://app.ekoo.co")!,
			websiteId: "website_123"
		)

		let configuration = try EkooSDK.configuration()
		#expect(configuration.websiteId == "website_123")
		#expect(configuration.baseUrl.absoluteString == "https://app.ekoo.co")
	}

	@Test("environments: production, preproduction, a server of one's own")
	func environments() {
		#expect(EkooEnvironment.production.baseUrl.absoluteString == "https://app.ekoo.co")
		#expect(EkooEnvironment.preproduction.baseUrl.absoluteString == "https://app.ekoo.dev")
		let local = URL(string: "http://localhost:8789")!
		#expect(EkooEnvironment.custom(local).baseUrl == local)
		#expect(EkooEnvironment(baseUrl: URL(string: "https://app.ekoo.dev/")!) == .preproduction)
		#expect(EkooEnvironment(baseUrl: URL(string: "https://app.ekoo.co")!) == .production)
		#expect(EkooEnvironment(baseUrl: local) == .custom(local))
		let configuration = EkooSdkConfiguration(baseUrl: EkooEnvironment.preproduction.baseUrl, websiteId: "w", sessionIdProvider: { "s" })
		#expect(configuration.environment == .preproduction)
	}

	@Test("the environment given to configure is read back, none before")
	@MainActor
	func environmentReadBack() {
		EkooSDK.resetForTesting()
		#expect(EkooSDK.environment == nil)
		EkooSDK.configure(environment: .preproduction, websiteId: "w")
		#expect(EkooSDK.environment == .preproduction)
		EkooSDK.configure(websiteId: "w")
		#expect(EkooSDK.environment == .production)
		EkooSDK.resetForTesting()
	}

	@Test("fails when productId is empty")
	@MainActor
	func rejectEmptyProductId() throws {
		#expect(throws: EkooSdkError.invalidProductId) {
			try WidgetViewModel(productId: "   ", locale: "fr", playback: WidgetPlayback())
		}
	}

	@Test("loads product and emits play and transcript events")
	@MainActor
	func emitsEvents() async throws {
		EkooSDK.resetForTesting()
		EkooSDK.configure(
			baseUrl: URL(string: "https://app.ekoo.co")!,
			websiteId: "website_123"
		)

		var events: [EkooWidgetEventType] = []
		let audioPlayerFactory = MockAudioPlayerFactory()

		let model = try WidgetViewModel(
			productId: "sku-123",
			locale: "fr",
			eventHandler: { event in
				events.append(event.type)
			},
			productService: MockProductService(
				result: ProductResponseDTO(
					id: "prod_internal_123",
					reviews: [
						ReviewDTO(
							id: "rev_default_fr",
							audioUrl: "/media/reviews/rev_default_fr.mp3",
							name: "Avis FR principal",
							type: "review",
							locale: "fr",
							isActive: true,
							isDefault: true,
							transcript: "Transcript"
						)
					],
					config: nil,
					experiment: nil,
					error: nil
				)
			),
			statsService: MockStatsService(),
			audioPlayerFactory: audioPlayerFactory,
			randomPercentageProvider: { 0 },
			playback: WidgetPlayback()
		)

		await model.onAppear()
		model.play()
		model.openTranscript()
		model.pause()
		model.stop()

		#expect(events == [.visible, .playStarted, .transcriptOpened, .playPaused, .playStopped])
	}

	@Test("widget 5.0.0: a listen opens the options, a pause or the end closes them; closed by hand, a listen keeps them shut")
	@MainActor
	func optionsFollowTheListen() async throws {
		EkooSDK.resetForTesting()
		EkooSDK.configure(baseUrl: URL(string: "https://app.ekoo.co")!, websiteId: "website_123", widgetVersion: .v5)
		let factory = MockAudioPlayerFactory()
		let model = try WidgetViewModel(
			productId: "sku-123",
			locale: "fr",
			productService: MockProductService(
				result: ProductResponseDTO(
					id: "prod_internal_123",
					reviews: [ReviewDTO(id: "rev", audioUrl: "/a.mp3", name: "Avis", type: "review", locale: "fr", isActive: true, isDefault: true)],
					config: nil,
					experiment: nil,
					error: nil
				)
			),
			statsService: MockStatsService(),
			audioPlayerFactory: factory,
			randomPercentageProvider: { 0 },
			playback: WidgetPlayback(),
			// Widget 5.0.0 whatever the shared configuration, which the suites running beside this one change
			isSticky: true
		)
		await model.onAppear()
		#expect(model.widgetVersion == .v5)
		#expect(!model.isMoreOpen)
		model.play()
		#expect(model.isMoreOpen)
		model.pause()
		#expect(!model.isMoreOpen)
		model.play()
		#expect(model.isMoreOpen)
		model.stop()
		#expect(!model.isMoreOpen)
		model.play()
		model.toggleMore()
		#expect(!model.isMoreOpen)
		model.pause()
		model.play()
		#expect(!model.isMoreOpen)
		// A touch elsewhere closes them as by hand
		model.toggleMore()
		#expect(model.isMoreOpen)
		model.closeMore()
		#expect(!model.isMoreOpen)
		model.pause()
		model.play()
		#expect(!model.isMoreOpen)
	}

	@Test("sends printed seen played and exit stats with experiment metadata")
	@MainActor
	func sendsStats() async throws {
		EkooSDK.resetForTesting()
		EkooSDK.configure(
			baseUrl: URL(string: "https://app.ekoo.co")!,
			websiteId: "website_123"
		)

		let statsService = MockStatsService()
		let audioPlayerFactory = MockAudioPlayerFactory()
		var now: Int64 = 1_000
		let model = try WidgetViewModel(
			productId: "sku-123",
			locale: "fr",
			productService: MockProductService(
				result: ProductResponseDTO(
					id: "prod_internal_123",
					reviews: [
						ReviewDTO(
							id: "rev_default_fr",
							audioUrl: "/media/reviews/rev_default_fr.mp3",
							name: "Avis FR principal",
							type: "review",
							locale: "fr",
							isActive: true,
							isDefault: true,
							transcript: "Transcript"
						)
					],
					config: nil,
					experiment: ExperimentDTO(
						id: "exp_123",
						variations: [
							ExperimentVariationDTO(
								id: "var_a",
								position: 1,
								allocation: 100,
								widgetEnabled: true,
								widgetConfigId: nil,
								config: nil,
								audioSelection: .specific,
								audioId: "rev_default_fr",
								audioIdsByLocale: nil,
								audioPosition: nil,
								experimentAudio: nil,
								experimentAudiosByLocale: nil
							)
						]
					),
					error: nil
				)
			),
			statsService: statsService,
			audioPlayerFactory: audioPlayerFactory,
			randomPercentageProvider: { 0 },
			clock: {
				now += 1_000
				return now
			},
			playback: WidgetPlayback()
		)

		await model.onAppear()
		model.updateVisibility(visibleFraction: 1)
		model.play()
		await Task.yield()
		model.pageLeft(.covered)
		await Task.yield()

		// Printed first, the others in any order: each goes from its own task, as the web's fetches do
		#expect(statsService.payloadTypes.first == "printed")
		#expect(statsService.payloadTypes.sorted() == ["exit", "played-0", "printed", "seen"])
		#expect(statsService.experimentIds == ["exp_123", "exp_123", "exp_123", "exp_123"])
		#expect(statsService.variationIds == ["var_a", "var_a", "var_a", "var_a"])
	}

	@Test("emits automatic playback milestones and stats")
	@MainActor
	func emitsAutomaticMilestones() async throws {
		EkooSDK.resetForTesting()
		EkooSDK.configure(
			baseUrl: URL(string: "https://app.ekoo.co")!,
			websiteId: "website_123"
		)

		let statsService = MockStatsService()
		let audioPlayerFactory = MockAudioPlayerFactory()
		var events: [EkooWidgetEvent] = []
		let model = try WidgetViewModel(
			productId: "sku-123",
			locale: "fr",
			eventHandler: { event in
				events.append(event)
			},
			productService: MockProductService(
				result: ProductResponseDTO(
					id: "prod_internal_123",
					reviews: [
						ReviewDTO(
							id: "rev_default_fr",
							audioUrl: "/media/reviews/rev_default_fr.mp3",
							name: "Avis FR principal",
							type: "review",
							locale: "fr",
							isActive: true,
							isDefault: true,
							transcript: "Transcript"
						)
					],
					config: nil,
					experiment: nil,
					error: nil
				)
			),
			statsService: statsService,
			audioPlayerFactory: audioPlayerFactory,
			randomPercentageProvider: { 0 },
			playback: WidgetPlayback()
		)

		await model.onAppear()
		model.updateVisibility(visibleFraction: 1)
		await Task.yield()
		model.play()
		audioPlayerFactory.player.emitProgress(positionMs: 3_000)
		audioPlayerFactory.player.emitProgress(positionMs: 3_100)
		audioPlayerFactory.player.emitProgress(positionMs: 4_000)
		// A jump from 33% to 75%: played-50 and played-75 both sent, in order
		audioPlayerFactory.player.emitProgress(positionMs: 9_000)
		audioPlayerFactory.player.complete()
		// Each played stat waits for printed: a few turns until they are all sent
		for _ in 0..<20 { await Task.yield() }

		let milestoneEvents = events
			.filter { $0.type == .playMilestone }
			.compactMap(\.milestone)
		#expect(milestoneEvents == [.played3Seconds, .played25, .played50, .played75, .played100])
		// Printed first, the others in any order: each goes from its own task, as the web's fetches do
		#expect(statsService.payloadTypes.first == "printed")
		#expect(
			statsService.payloadTypes.sorted() == [
				"played-0",
				"played-100",
				"played-25",
				"played-3-seconds",
				"played-50",
				"played-75",
				"printed",
				"seen"
			]
		)
		#expect(audioPlayerFactory.player.loadedURL == "https://app.ekoo.co/media/reviews/rev_default_fr.mp3")
	}

	@Test("emits manual milestone via emitMilestone()")
	@MainActor
	func emitsManualMilestone() async throws {
		EkooSDK.resetForTesting()
		EkooSDK.configure(
			baseUrl: URL(string: "https://app.ekoo.co")!,
			websiteId: "website_123"
		)

		var events: [EkooWidgetEvent] = []
		let audioPlayerFactory = MockAudioPlayerFactory()

		let model = try WidgetViewModel(
			productId: "sku-123",
			locale: "fr",
			eventHandler: { event in
				events.append(event)
			},
			productService: MockProductService(
				result: ProductResponseDTO(
					id: "prod_internal_123",
					reviews: [
						ReviewDTO(
							id: "rev_default_fr",
							audioUrl: "/media/reviews/rev_default_fr.mp3",
							name: "Avis FR principal",
							type: "review",
							locale: "fr",
							isActive: true,
							isDefault: true,
							transcript: "Transcript"
						)
					],
					config: nil,
					experiment: nil,
					error: nil
				)
			),
			statsService: MockStatsService(),
			audioPlayerFactory: audioPlayerFactory,
			randomPercentageProvider: { 0 },
			playback: WidgetPlayback()
		)

		await model.onAppear()
		model.emitMilestone(.played3Seconds)
		await Task.yield()

		let milestoneEvents = events
			.filter { $0.type == .playMilestone }
			.compactMap(\.milestone)
		#expect(milestoneEvents == [.played3Seconds])
	}

	@Test("resolves standalone style context from payload")
	func resolvesStandaloneStyleContext() {
		let style = EkooStandaloneStyleContext.resolve(
			base: WidgetRemoteConfigDTO(
				theme: WidgetThemeConfigDTO(
					fontFamily: "Montserrat",
					backgroundOutside: "#005045",
					backgroundInside: "#005045",
					iconColor: "#ffffff",
					openStateTextColor: "#00312D",
					closedStateTextColor: "#00312D",
					borderColor: "#000000",
					borderWidth: "0px",
					closedStateMainTextSize: "16px",
					closedStateMainTextWeight: 600,
					closedStateSecondaryTextSize: "14px",
					closedStateSecondaryTextWeight: 500,
					playerShadow: true,
					starsColor: "#FECC4B"
				),
				behavior: WidgetBehaviorConfigDTO(
					icon: "icon-speaker",
					animation: "pulse",
					direction: "normal",
					showTranscript: true,
					showImage: true,
					alwaysOpen: false,
					iconListen: false,
					animationDuration: "continuous",
					closedStateDisplayChevron: false
				),
				appearances: WidgetAppearancesConfigDTO(
					closedStateMainText: "Parole d'expert",
					closedStateSecondaryText: "Les infos cles pour bien choisir"
				),
				position: WidgetPositionConfigDTO(scale: 1),
				css: ".ekoo-slidecontainer-range { width: 125px !important; }"
			),
			variation: nil
		)

		#expect(style.theme.fontFamily == "Montserrat")
		#expect(style.theme.iconColor == "#ffffff")
		#expect(style.behavior.icon == "icon-speaker")
		#expect(style.behavior.showTranscript)
		#expect(style.appearances.closedStateMainText == "Parole d'expert")
		#expect(style.cssOverrides.progressWidth == 125)
	}
}

@Suite("WidgetResolver")
struct WidgetResolverTests {
	private func makeReview(
		id: String,
		isActive: Bool = true,
		isDefault: Bool = false,
		audioUrl: String = "/media/review.mp3",
		locale: String = "fr"
	) -> ReviewDTO {
		ReviewDTO(
			id: id,
			audioUrl: audioUrl,
			name: nil,
			type: "review",
			locale: locale,
			isActive: isActive,
			isDefault: isDefault
		)
	}

	private func makeProduct(
		reviews: [ReviewDTO],
		experiment: ExperimentDTO? = nil,
		error: String? = nil
	) -> ProductResponseDTO {
		ProductResponseDTO(
			id: "prod_internal_123",
			reviews: reviews,
			config: nil,
			experiment: experiment,
			error: error
		)
	}

	@Test("resolves default review")
	func resolvesDefaultReview() {
		let reviews = [
			makeReview(id: "rev_a", isDefault: false),
			makeReview(id: "rev_b", isDefault: true)
		]
		let product = makeProduct(reviews: reviews)

		let result = WidgetResolver.resolve(
			product: product,
			requestedReviewId: nil,
			locale: "fr",
			randomPercentage: 50
		)

		guard case .success(let resolved) = result else {
			Issue.record("Expected success")
			return
		}
		#expect(resolved.review.id == "rev_b")
	}

	@Test("resolves review by requestedReviewId")
	func resolvesReviewByRequestedId() {
		let reviews = [
			makeReview(id: "rev_a", isDefault: true),
			makeReview(id: "rev_b")
		]
		let product = makeProduct(reviews: reviews)

		let result = WidgetResolver.resolve(
			product: product,
			requestedReviewId: "rev_b",
			locale: "fr",
			randomPercentage: 50
		)

		guard case .success(let resolved) = result else {
			Issue.record("Expected success")
			return
		}
		#expect(resolved.review.id == "rev_b")
	}

	@Test("hides when no active reviews")
	func hidesWhenNoActiveReviews() {
		let reviews = [
			makeReview(id: "rev_a", isActive: false),
			makeReview(id: "rev_b", isActive: false)
		]
		let product = makeProduct(reviews: reviews)

		let result = WidgetResolver.resolve(
			product: product,
			requestedReviewId: nil,
			locale: "fr",
			randomPercentage: 50
		)

		guard case .failure(let error) = result else {
			Issue.record("Expected failure")
			return
		}
		#expect(error.message == "noAudios")
	}

	@Test("hides when experiment disables widget")
	func hidesWhenExperimentDisablesWidget() {
		let reviews = [makeReview(id: "rev_a", isDefault: true)]
		let experiment = ExperimentDTO(
			id: "exp_123",
			variations: [
				ExperimentVariationDTO(
					id: "var_a",
					position: 1,
					allocation: 100,
					widgetEnabled: false,
					widgetConfigId: nil,
					config: nil,
					audioSelection: nil,
					audioId: nil,
					audioIdsByLocale: nil,
					audioPosition: nil,
					experimentAudio: nil,
					experimentAudiosByLocale: nil
				)
			]
		)
		let product = makeProduct(reviews: reviews, experiment: experiment)

		let result = WidgetResolver.resolve(
			product: product,
			requestedReviewId: nil,
			locale: "fr",
			randomPercentage: 0
		)

		guard case .failure(let error) = result else {
			Issue.record("Expected failure")
			return
		}
		#expect(error.message == "experimentDisabled")
	}

	@Test("applies experiment audio selection specific")
	func appliesExperimentAudioSelectionSpecific() {
		let reviews = [
			makeReview(id: "rev_a"),
			makeReview(id: "rev_b")
		]
		let experiment = ExperimentDTO(
			id: "exp_123",
			variations: [
				ExperimentVariationDTO(
					id: "var_a",
					position: 1,
					allocation: 100,
					widgetEnabled: true,
					widgetConfigId: nil,
					config: nil,
					audioSelection: .specific,
					audioId: "rev_b",
					audioIdsByLocale: nil,
					audioPosition: nil,
					experimentAudio: nil,
					experimentAudiosByLocale: nil
				)
			]
		)
		let product = makeProduct(reviews: reviews, experiment: experiment)

		let result = WidgetResolver.resolve(
			product: product,
			requestedReviewId: nil,
			locale: "fr",
			randomPercentage: 0
		)

		guard case .success(let resolved) = result else {
			Issue.record("Expected success")
			return
		}
		#expect(resolved.review.id == "rev_b")
	}

	@Test("applies experiment audio selection position")
	func appliesExperimentAudioSelectionPosition() {
		let reviews = [
			makeReview(id: "rev_a"),
			makeReview(id: "rev_b"),
			makeReview(id: "rev_c")
		]
		let experiment = ExperimentDTO(
			id: "exp_123",
			variations: [
				ExperimentVariationDTO(
					id: "var_a",
					position: 1,
					allocation: 100,
					widgetEnabled: true,
					widgetConfigId: nil,
					config: nil,
					audioSelection: .position,
					audioId: nil,
					audioIdsByLocale: nil,
					audioPosition: 2,
					experimentAudio: nil,
					experimentAudiosByLocale: nil
				)
			]
		)
		let product = makeProduct(reviews: reviews, experiment: experiment)

		let result = WidgetResolver.resolve(
			product: product,
			requestedReviewId: nil,
			locale: "fr",
			randomPercentage: 0
		)

		guard case .success(let resolved) = result else {
			Issue.record("Expected success")
			return
		}
		// audioPosition = 2 → index 1 → rev_b
		#expect(resolved.review.id == "rev_b")
	}

	@Test("falls back to first review when no default")
	func fallsBackToFirstReviewWhenNoDefault() {
		let reviews = [
			makeReview(id: "rev_a", isDefault: false),
			makeReview(id: "rev_b", isDefault: false)
		]
		let product = makeProduct(reviews: reviews)

		let result = WidgetResolver.resolve(
			product: product,
			requestedReviewId: nil,
			locale: "fr",
			randomPercentage: 50
		)

		guard case .success(let resolved) = result else {
			Issue.record("Expected success")
			return
		}
		#expect(resolved.review.id == "rev_a")
	}
}

// MARK: - Widget 4.0.0 parity (error answers, stored duration, public review, waveform)

@Suite("ProductResponseParser")
struct ProductResponseParserTests {
	private func data(_ json: String) -> Data { Data(json.utf8) }

	@Test("a missing product answered 200 with ERR_DB_MISSING is no product")
	func missingProduct() throws {
		let body = #"{"type":"ERR_DB_MISSING","message":"error-message-not-found"}"#
		#expect(try ProductResponseParser.parse(data: data(body), statusCode: 200) == nil)
	}

	@Test("a legacy error body is no product")
	func legacyError() throws {
		#expect(try ProductResponseParser.parse(data: data(#"{"error":"not found"}"#), statusCode: 200) == nil)
		#expect(try ProductResponseParser.parse(data: data(#"{"error":"not found"}"#), statusCode: 404) == nil)
	}

	@Test("a refused request with a legacy error body is a failure, not a missing product")
	func legacyErrorRefused() {
		#expect(throws: EkooSdkError.self) {
			try ProductResponseParser.parse(data: data(#"{"error":"unauthorized"}"#), statusCode: 401)
		}
	}

	@Test("a failed read is retried")
	func failedRead() {
		let body = #"{"type":"ERR_DB_READ","message":"error-message-read-error"}"#
		#expect(throws: ProductReadTransientError.self) {
			try ProductResponseParser.parse(data: data(body), statusCode: 200)
		}
		#expect(throws: ProductReadTransientError.self) {
			try ProductResponseParser.parse(data: data("oops"), statusCode: 502)
		}
	}

	@Test("another client error is not retried")
	func clientError() {
		#expect(throws: EkooSdkError.self) {
			try ProductResponseParser.parse(data: data("<html>"), statusCode: 403)
		}
	}

	@Test("a review without audio is skipped, not the product; a float duration is read")
	func lossyReviews() throws {
		let body = #"""
		{"id":"p1","reviews":[
			{"id":"r0","audio_url":null,"type":"review","is_active":true},
			{"id":"r1","audio_url":"/a.mp3","type":"review","is_active":true,"duration_ms":42500.5},
			{"audio_url":"/b.mp3"}
		]}
		"""#
		let product = try #require(try ProductResponseParser.parse(data: data(body), statusCode: 200))
		#expect(product.reviews.map(\.id) == ["r0", "r1"])
		#expect(product.reviews[0].audioUrl == "")
		#expect(product.reviews[1].durationMs == 42500.5)
	}

	@Test("an experiment with the default audio selection 'all' (or an unknown one) keeps the product readable")
	func audioSelectionAll() throws {
		let body = #"""
		{"id":"p1","reviews":[{"id":"r1","audio_url":"/a.mp3","type":"review","is_active":true}],
		 "experiment":{"id":"e1","variations":[
			{"id":"v1","position":1,"allocation":50,"widgetEnabled":true,"audioSelection":"all"},
			{"id":"v2","position":2,"allocation":50,"widgetEnabled":true,"audioSelection":"something-new"}]}}
		"""#
		let product = try #require(try ProductResponseParser.parse(data: data(body), statusCode: 200))
		#expect(product.experiment?.variations.map(\.audioSelection) == [.all, .all])
		let resolved = try WidgetResolver.resolve(product: product, requestedReviewId: nil, locale: "fr", randomPercentage: 0).get()
		#expect(resolved.review.id == "r1")
		#expect(resolved.variationId == "v1")
	}

	@Test("a null entry in a per-language map or a reviewer without id keeps the product readable")
	func nullEntries() throws {
		let body = #"""
		{"id":"p1","reviews":[{"id":"r1","audio_url":"/a.mp3","type":"review","is_active":true,
			"user":{"firstname":"Kevin","image_url":"/k.png"}}],
		 "experiment":{"id":"e1","variations":[{"id":"v1","position":1,"allocation":100,"widgetEnabled":true,
			"audioIdsByLocale":{"fr":"r1","en":null},"experimentAudiosByLocale":{"de":null}}]}}
		"""#
		let product = try #require(try ProductResponseParser.parse(data: data(body), statusCode: 200))
		#expect(product.reviews.first?.user?.firstname == "Kevin")
		#expect(product.experiment?.variations.first?.audioIdsByLocale == ["fr": "r1"])
		#expect(product.experiment?.variations.first?.experimentAudiosByLocale == [:])
	}

	@Test("reads progressBackground and experiment audio reviewer and duration")
	func newFields() throws {
		let body = #"""
		{"id":"p1","reviews":[],
		 "config":{"standalone":{"appearances":{"progressBackground":"waveform"}}},
		 "experiment":{"id":"e1","variations":[{"id":"v1","position":1,"allocation":100,"widgetEnabled":true,
			"audioSelection":"specific","audioId":"x1",
			"experimentAudio":{"id":"x1","audioUrl":"/x.mp3","type":"review","durationMs":30000,
				"reviewer":{"id":"u1","fullName":"Jean Paul Martin","pictureUrl":"/p.png","description":"Chef"}}}]}}
		"""#
		let product = try #require(try ProductResponseParser.parse(data: data(body), statusCode: 200))
		#expect(product.config?.standalone?.appearances?.progressBackground == "waveform")
		let audio = try #require(product.experiment?.variations.first?.experimentAudio)
		#expect(audio.durationMs == 30000)
		#expect(audio.reviewer?.fullName == "Jean Paul Martin")
	}
}

@Suite("Widget 4.0.0 parity")
struct WidgetV4ParityTests {
	private static let review = ReviewDTO(
		id: "rev_1",
		audioUrl: "/media/rev_1.mp3",
		name: "Avis",
		type: "review",
		locale: "fr",
		isActive: true,
		isDefault: true,
		user: ReviewUserDTO(id: "u1", firstname: "Kevin", lastname: "Durand", imageUrl: "/k.png", description: "Chef de produit"),
		durationMs: 95_000
	)

	@MainActor
	private func makeModel(
		reviews: [ReviewDTO] = [review],
		experiment: ExperimentDTO? = nil,
		player: MockAudioPlayerFactory = MockAudioPlayerFactory(),
		stats: MockStatsService = MockStatsService(),
		onEvent: @escaping EkooEventHandler = { _ in }
	) throws -> WidgetViewModel {
		EkooSDK.resetForTesting()
		EkooSDK.configure(baseUrl: URL(string: "https://app.ekoo.co")!, websiteId: "website_123")
		return try WidgetViewModel(
			productId: "sku-1",
			locale: "fr",
			eventHandler: onEvent,
			productService: MockProductService(
				result: ProductResponseDTO(id: "prod_1", reviews: reviews, experiment: experiment)
			),
			statsService: stats,
			audioPlayerFactory: player,
			randomPercentageProvider: { 0 },
			playback: WidgetPlayback()
		)
	}

	@Test("visible carries the public review, once even when shown again")
	@MainActor
	func visibleReview() async throws {
		var events: [EkooWidgetEvent] = []
		let model = try makeModel(onEvent: { events.append($0) })
		await model.onAppear()
		await model.onAppear()

		let visible = events.filter { $0.type == .visible }
		#expect(visible.count == 1)
		for event in visible {
			let review = try #require(event.review)
			#expect(review.id == "rev_1")
			#expect(review.audioUrl == "/media/rev_1.mp3")
			#expect(review.reviewer.fullName == "Kevin Durand")
			#expect(review.reviewer.description == "Chef de produit")
		}
	}

	/// Lets the stats tasks the model starts run.
	@MainActor
	private func settle() async {
		for _ in 0..<5 {
			await Task.yield()
		}
	}

	@Test("seen waits for a tenth of the widget on screen, and is sent once")
	@MainActor
	func seenOnScreen() async throws {
		let stats = MockStatsService()
		let model = try makeModel(stats: stats)
		await model.onAppear()
		await settle()
		#expect(stats.payloadTypes == ["printed"])

		model.updateVisibility(visibleFraction: 0.05)
		await settle()
		#expect(stats.payloadTypes == ["printed"])

		model.updateVisibility(visibleFraction: 0.5)
		model.updateVisibility(visibleFraction: 1)
		await settle()
		#expect(stats.payloadTypes == ["printed", "seen"])
	}

	@Test("a load answered after the environment changed keeps the one it was asked with (its stats, its audio)")
	@MainActor
	func loadKeepsItsEnvironment() async throws {
		EkooSDK.resetForTesting()
		EkooSDK.configure(baseUrl: URL(string: "https://app.ekoo.dev")!, websiteId: "website_123")
		let stats = MockStatsService()
		let model = try WidgetViewModel(
			productId: "sku-1",
			locale: "fr",
			eventHandler: { _ in },
			productService: SlowProductService(result: ProductResponseDTO(id: "prod_1", reviews: [Self.review], experiment: nil)),
			statsService: stats,
			audioPlayerFactory: MockAudioPlayerFactory(),
			randomPercentageProvider: { 0 },
			playback: WidgetPlayback()
		)
		// Asked and switched with no suspension between: the other tests share the SDK's configuration
		let loading = model.loadOnce()
		EkooSDK.configure(baseUrl: URL(string: "https://app.ekoo.co")!, websiteId: "website_123")
		await loading.value
		await settle()
		#expect(stats.payloadTypes == ["printed"])
		#expect(stats.baseUrls == ["https://app.ekoo.dev"])
	}

	@MainActor
	private func failingModel(_ service: FailingProductService, onEvent: @escaping EkooEventHandler = { _ in }) throws -> WidgetViewModel {
		EkooSDK.resetForTesting()
		EkooSDK.configure(baseUrl: URL(string: "https://app.ekoo.co")!, websiteId: "website_123")
		let model = try WidgetViewModel(
			productId: "sku-1",
			locale: "fr",
			eventHandler: onEvent,
			productService: service,
			statsService: MockStatsService(),
			audioPlayerFactory: MockAudioPlayerFactory(),
			randomPercentageProvider: { 0 },
			playback: WidgetPlayback()
		)
		model.loadRetryDelays = [0.01, 0.01]
		return model
	}

	private static var product: ProductResponseDTO { ProductResponseDTO(id: "prod_1", reviews: [review], experiment: nil) }

	@Test("opened offline, the widget loads by itself once the network is back, its error told once")
	@MainActor
	func loadRetried() async throws {
		let service = FailingProductService(result: Self.product, failures: 2, error: URLError(.notConnectedToInternet))
		var events: [EkooWidgetEventType] = []
		let model = try failingModel(service) { events.append($0.type) }
		await model.onAppear()
		#expect(model.state == .hidden(reason: "loadError"))
		for _ in 0..<200 where !events.contains(.visible) { try await Task.sleep(nanoseconds: 10_000_000) }
		#expect(service.calls == 3)
		#expect(events == [.error, .visible])
	}

	@Test("offline for good, the retries end, and the widget shown again loads once more")
	@MainActor
	func loadRetriesEnd() async throws {
		let service = FailingProductService(result: Self.product, failures: 3, error: URLError(.notConnectedToInternet))
		let model = try failingModel(service)
		await model.onAppear()
		try await Task.sleep(nanoseconds: 300_000_000)
		#expect(service.calls == 3)
		#expect(model.state == .hidden(reason: "loadError"))
		await model.onAppear()
		#expect(model.resolvedWidget != nil)
	}

	@Test("a definitive error is not asked again")
	@MainActor
	func loadRefused() async throws {
		let service = FailingProductService(result: Self.product, failures: 1, error: EkooSdkError.network(message: "HTTP 403"))
		let model = try failingModel(service)
		await model.onAppear()
		try await Task.sleep(nanoseconds: 100_000_000)
		#expect(service.calls == 1)
	}

	@Test("the endless animations stop while the widget is out of the window, and start again")
	@MainActor
	func animationsFollowScreen() async throws {
		let model = try makeModel(stats: MockStatsService())
		#expect(model.isOnScreen)
		model.updateVisibility(visibleFraction: 0)
		#expect(!model.isOnScreen)
		model.updateVisibility(visibleFraction: 0.02)
		#expect(model.isOnScreen)
	}

	@Test("the stats name the app as their source: ios and its bundle id")
	func statsSource() {
		#expect(WidgetStatsTracker.source(platform: "ios", appIdentifier: "fr.example.app") == "ios:fr.example.app")
		#expect(WidgetStatsTracker.source(platform: "ios", appIdentifier: nil) == "ios")
		#expect(WidgetStatsTracker.source(platform: "ios", appIdentifier: "") == "ios")
	}

	@Test("no product id (empty or blank) draws nothing, the web's way")
	func missingProductId() {
		#if canImport(SwiftUI)
		#expect(EkooMissingProductView.isMissing(""))
		#expect(EkooMissingProductView.isMissing("  \n"))
		#expect(!EkooMissingProductView.isMissing("123456"))
		#endif
	}

	@Test("seen is sent at load when the widget is already on screen")
	@MainActor
	func seenAlreadyOnScreen() async throws {
		let stats = MockStatsService()
		let model = try makeModel(stats: stats)
		model.updateVisibility(visibleFraction: 1)
		await model.onAppear()
		await settle()
		#expect(stats.payloadTypes == ["printed", "seen"])
	}

	@Test("scrolled away and back, the widget stays, keeps playing and is not counted again")
	@MainActor
	func scrolledAwayAndBack() async throws {
		let stats = MockStatsService()
		var events: [EkooWidgetEventType] = []
		let model = try makeModel(stats: stats, onEvent: { events.append($0.type) })
		await model.onAppear()
		model.updateVisibility(visibleFraction: 1)
		model.play()
		await settle()

		model.updateVisibility(visibleFraction: 0)
		model.onDisappear()
		await model.onAppear()
		model.updateVisibility(visibleFraction: 1)
		await settle()

		#expect(model.state == .playing)
		#expect(events == [.visible, .playStarted])
		// Each once: seen and played-0 leave from two tasks, in either order
		#expect(stats.payloadTypes.first == "printed")
		#expect(stats.payloadTypes.sorted() == ["played-0", "printed", "seen"])
	}

	@Test("another screen over the page pauses and sends exit; back, a later exit is sent again")
	@MainActor
	func coveredAndBack() async throws {
		let stats = MockStatsService()
		let model = try makeModel(stats: stats)
		await model.onAppear()
		model.updateVisibility(visibleFraction: 1)
		model.play()
		await settle()

		model.pageLeft(.covered)
		model.onDisappear()
		await settle()
		#expect(model.state == .paused)
		#expect(stats.payloadTypes == ["printed", "seen", "played-0", "exit"])

		model.pageShown(.covered)
		await model.onAppear()
		model.updateVisibility(visibleFraction: 1)
		model.pageLeft(.background)
		await settle()
		#expect(stats.payloadTypes == ["printed", "seen", "played-0", "exit", "exit"])
		#expect(model.state != .hidden(reason: "view_disappeared"))
	}

	@Test("overlapping sends do not undo each other: back before an exit is sent, a later exit is sent again")
	@MainActor
	func overlappingSends() async throws {
		let stats = MockStatsService()
		stats.latencyNanoseconds = 50_000_000
		let model = try makeModel(stats: stats)
		await model.onAppear()
		model.updateVisibility(visibleFraction: 1)
		model.play()
		model.pageLeft(.covered)
		model.pageShown(.covered)
		try await Task.sleep(nanoseconds: 200_000_000)
		model.pageLeft(.covered)
		try await Task.sleep(nanoseconds: 200_000_000)
		model.play()
		try await Task.sleep(nanoseconds: 200_000_000)

		#expect(stats.payloadTypes.filter { $0 == "exit" }.count == 2)
		#expect(stats.payloadTypes.filter { $0 == "played-0" }.count == 1)
		#expect(stats.payloadTypes.filter { $0 == "seen" }.count == 1)
	}

	@Test("a widget gone for good stops its audio and sends exit")
	@MainActor
	func goneForGood() async throws {
		let stats = MockStatsService()
		let factory = MockAudioPlayerFactory()
		var model: WidgetViewModel? = try makeModel(player: factory, stats: stats)
		await model?.onAppear()
		model?.updateVisibility(visibleFraction: 1)
		model?.play()
		await settle()

		model = nil
		await settle()

		#expect(factory.player.isReleased)
		#expect(stats.payloadTypes == ["printed", "seen", "played-0", "exit"])
	}

	@Test("shows the stored duration until the player has its own")
	@MainActor
	func storedDuration() async throws {
		let factory = MockAudioPlayerFactory()
		factory.player.readyDurationMs = nil
		let model = try makeModel(player: factory)
		await model.onAppear()
		#expect(model.durationLabel == "- 1:35")

		// The player is created on the first play
		model.play()
		factory.player.emitProgress(positionMs: 5_000, durationMs: 0)
		#expect(model.durationLabel == "- 1:30")

		factory.player.emitProgress(positionMs: 5_000, durationMs: 12_000)
		#expect(model.durationLabel == "- 0:07")
	}

	@Test("an experiment audio keeps its reviewer and duration")
	func experimentAudioMapping() throws {
		let variation = ExperimentVariationDTO(
			id: "v1", position: 1, allocation: 100, widgetEnabled: true, widgetConfigId: nil, config: nil,
			audioSelection: .specific, audioId: "x1", audioIdsByLocale: nil, audioPosition: nil,
			experimentAudio: ExperimentAudioDTO(
				id: "x1", audioUrl: "/x.mp3", type: "review", durationMs: 30_000,
				reviewer: ExperimentReviewerDTO(id: "u9", fullName: "Jean Paul Martin", pictureUrl: "/p.png", description: "Chef")
			),
			experimentAudiosByLocale: nil
		)
		let product = ProductResponseDTO(
			id: "prod_1",
			reviews: [Self.review],
			experiment: ExperimentDTO(id: "e1", variations: [variation])
		)
		let resolved = try WidgetResolver.resolve(
			product: product, requestedReviewId: nil, locale: "fr", randomPercentage: 0
		).get()
		#expect(resolved.review.id == "x1")
		#expect(resolved.review.durationMs == 30_000)
		#expect(resolved.review.user?.firstname == "Jean")
		#expect(resolved.review.user?.lastname == "Paul Martin")
		#expect(resolved.review.user?.imageUrl == "/p.png")
	}

	@Test("a variation that keeps every audio still counts and merges its widget config over the base")
	func variationConfigMerge() throws {
		func variation(id: String, widgetConfigId: String?) -> ExperimentVariationDTO {
			ExperimentVariationDTO(
				id: id, position: 1, allocation: 100, widgetEnabled: true, widgetConfigId: widgetConfigId,
				config: WidgetRemoteConfigDTO(theme: WidgetThemeConfigDTO(backgroundOutside: "#222222")),
				audioSelection: .all, audioId: nil, audioIdsByLocale: nil, audioPosition: nil,
				experimentAudio: nil, experimentAudiosByLocale: nil
			)
		}
		func resolve(_ variation: ExperimentVariationDTO) throws -> ResolvedWidgetData {
			let product = ProductResponseDTO(
				id: "prod_1",
				reviews: [Self.review],
				config: ProductConfigByTypeDTO(standalone: WidgetRemoteConfigDTO(
					theme: WidgetThemeConfigDTO(backgroundOutside: "#111111", backgroundInside: "#333333"),
					appearances: WidgetAppearancesConfigDTO(progressBackground: "on")
				)),
				experiment: ExperimentDTO(id: "e1", variations: [variation])
			)
			return try WidgetResolver.resolve(product: product, requestedReviewId: nil, locale: "fr", randomPercentage: 0).get()
		}

		let merged = try resolve(variation(id: "v1", widgetConfigId: "cfg_2"))
		#expect(merged.review.id == "rev_1")
		#expect(merged.experimentId == "e1")
		#expect(merged.variationId == "v1")
		#expect(merged.remoteConfig?.theme?.backgroundOutside == "#222222")
		#expect(merged.remoteConfig?.theme?.backgroundInside == "#333333")
		#expect(merged.remoteConfig?.appearances?.progressBackground == "on")

		// No widget config named: the variation's config is not applied, like the web widget
		let unnamed = try resolve(variation(id: "v2", widgetConfigId: nil))
		#expect(unnamed.variationId == "v2")
		#expect(unnamed.remoteConfig?.theme?.backgroundOutside == "#111111")
	}

	@Test("progressBackground turns the waveform on; CSS variables set its colors and height")
	func waveformStyle() {
		let style = EkooStandaloneStyleContext.resolve(
			base: nil,
			variation: WidgetRemoteConfigDTO(
				appearances: WidgetAppearancesConfigDTO(progressBackground: "on"),
				css: ":host { --ekoo-progress-active: #112233; --ekoo-progress-inactive: #ffffff40; --ekoo-waveform-height: 16px; }"
			)
		)
		#expect(style.appearances.showsWaveform)
		#expect(style.cssOverrides.progressActive == "#112233")
		#expect(style.cssOverrides.progressInactive == "#ffffff40")
		#expect(style.cssOverrides.waveformHeight == 16)

		#expect(!EkooStandaloneStyleContext.resolve(base: nil, variation: nil).appearances.showsWaveform)
		#expect(!EkooStandaloneStyleContext.resolve(
			base: nil,
			variation: WidgetRemoteConfigDTO(appearances: WidgetAppearancesConfigDTO(progressBackground: "  "))
		).appearances.showsWaveform)
	}
}

@Suite("Widget icons")
struct WidgetIconTests {
	/// Each icon's path, read by the SVG parser, should fill its web viewBox (arcs, relative and
	/// implicit commands included): a parsing slip shows up as a box far off.
	@Test("the web icons parse to shapes that fill their viewBox", arguments: [
		("speaker", WidgetIcon.speaker),
		("headphones-one", WidgetIcon.headphonesOne),
		("headphones-two", WidgetIcon.headphonesTwo),
		("play", WidgetIcon.play),
		("pause", WidgetIcon.pause),
		("book", WidgetIcon.bookOpenText)
	])
	func iconBounds(name: String, icon: WidgetIcon.Definition) {
		let box = WidgetIcon.cgPath(icon).boundingBoxOfPath
		#expect(!box.isEmpty, "\(name)")
		#expect(box.minX > -0.5 && box.minY > -0.5, "\(name): \(box)")
		#expect(box.maxX < icon.viewBox.width + 0.5 && box.maxY < icon.viewBox.height + 0.5, "\(name): \(box)")
		#expect(box.width > icon.viewBox.width * 0.6 && box.height > icon.viewBox.height * 0.6, "\(name): \(box)")
	}

	@Test("arcs follow the SVG endpoint parameterization")
	func arcEndpoints() {
		let path = CGMutablePath()
		// A half circle of radius 5 from (0,5) to (10,5) through (5,10) (sweep 0 goes below in y-down).
		SVGPathParser.append("M0 5a5 5 0 0 0 10 0", to: path)
		let box = path.boundingBoxOfPath
		#expect(abs(box.minX - 0) < 0.01 && abs(box.maxX - 10) < 0.01)
		#expect(abs(box.minY - 5) < 0.01 && abs(box.maxY - 10) < 0.05)
	}
}
