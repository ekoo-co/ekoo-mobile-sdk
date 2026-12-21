import SwiftUI
import EkooSDK

/// Launch overrides for development (simulator: `SIMCTL_CHILD_EKOO_BASE_URL=... xcrun simctl launch ...`):
/// EKOO_BASE_URL, EKOO_WEBSITE_ID, EKOO_PRODUCT_ID, EKOO_AUTO_RENDER=1 to render at launch (widget
/// first, configuration hidden), EKOO_ALWAYS_OPEN=1 to show the player open, EKOO_AUTOPLAY=1 to play,
/// EKOO_WIDGET_VERSION=v5 to draw widget 5.0.0, EKOO_STICKY=1 to show its floating bubble instead.
private let launchEnvironment = ProcessInfo.processInfo.environment
private let widgetVersion: EkooWidgetVersion = launchEnvironment["EKOO_WIDGET_VERSION"] == "v5" ? .v5 : .v4
private let autoRender = launchEnvironment["EKOO_AUTO_RENDER"] == "1"
private let alwaysOpen = launchEnvironment["EKOO_ALWAYS_OPEN"] == "1"
private let autoplay = launchEnvironment["EKOO_AUTOPLAY"] == "1"
private let sticky = launchEnvironment["EKOO_STICKY"] == "1"

struct ContentView: View {
	@State private var baseUrl = launchEnvironment["EKOO_BASE_URL"] ?? "https://app.ekoo.co"
	@State private var websiteId = launchEnvironment["EKOO_WEBSITE_ID"] ?? "393788c2-e083-470d-8bcd-79c08653e687"
	@State private var productId = launchEnvironment["EKOO_PRODUCT_ID"] ?? "homepage_ekoo_johann"
	@State private var locale = "fr"
	@State private var variant = "default"
	@State private var renderNonce = 0
	@State private var isConfigured = false
	@State private var events: [String] = []

	var body: some View {
		ZStack {
			Color(red: 0.94, green: 0.95, blue: 0.98)
				.ignoresSafeArea()

			ScrollView {
				VStack(alignment: .leading, spacing: 24) {
					VStack(alignment: .leading, spacing: 8) {
						Text("Ekoo Demo iOS")
							.font(.system(size: 34, weight: .bold))
							.foregroundStyle(Color.black)
						Text("Shell demo visible")
							.font(.headline)
							.foregroundStyle(Color.blue)
					}

					if !autoRender {
					// Ekoo's environments; another server is typed in
					Picker("Environnement", selection: Binding(
						get: { EkooEnvironment(baseUrl: URL(string: baseUrl) ?? EkooEnvironment.production.baseUrl) },
						set: { baseUrl = $0.baseUrl.absoluteString }
					)) {
						Text("Production").tag(EkooEnvironment.production)
						Text("Préproduction").tag(EkooEnvironment.preproduction)
						if case .custom = EkooEnvironment(baseUrl: URL(string: baseUrl) ?? EkooEnvironment.production.baseUrl) {
							Text("Autre").tag(EkooEnvironment(baseUrl: URL(string: baseUrl) ?? EkooEnvironment.production.baseUrl))
						}
					}
					.pickerStyle(.segmented)

					configCard(
						title: "Configuration SDK",
						fields: [
							field("Serveur", text: $baseUrl),
							field("Website ID", text: $websiteId)
						]
					)

					configCard(
						title: "Widget",
						fields: [
							field("Product ID", text: $productId),
							field("Locale", text: $locale),
							field("Variant", text: $variant)
						]
					)

					Button(action: configureAndRender) {
						Text("Configurer et rendre le widget")
							.frame(maxWidth: .infinity)
							.padding(.vertical, 14)
					}
					.buttonStyle(.borderedProminent)

					Text("Cette app consomme le Swift Package local EkooSDK comme le ferait un client iOS.")
						.font(.footnote)
						.foregroundStyle(.secondary)
					}

					if isConfigured {
						VStack(alignment: .leading, spacing: 12) {
							Text("Widget rendu")
								.font(.title2.bold())

							if sticky {
								// Takes no room here: the bubble floats in its corner of the screen
								Text("Bulle sticky : en coin d'écran")
									.foregroundStyle(.secondary)
								EkooStickyWidget(
									productId: productId,
									locale: locale,
									variant: variant,
									options: .init(autoplay: autoplay, alwaysOpen: alwaysOpen),
									onEvent: handleEvent
								)
								.id(renderNonce)
							} else {
								EkooWidgetView(
									productId: productId,
									locale: locale,
									variant: variant,
									options: .init(autoplay: autoplay, alwaysOpen: alwaysOpen),
									onEvent: handleEvent
								)
								.id(renderNonce)
							}
						}
					}

					VStack(alignment: .leading, spacing: 12) {
						Text("Evenements SDK")
							.font(.title2.bold())

						if events.isEmpty {
							Text("Aucun evenement pour l'instant.")
								.foregroundStyle(.secondary)
						} else {
							VStack(alignment: .leading, spacing: 8) {
								ForEach(Array(events.enumerated()), id: \.offset) { _, entry in
									Text(entry)
										.font(.footnote.monospaced())
										.frame(maxWidth: .infinity, alignment: .leading)
										.padding(.vertical, 2)
								}
							}
							.padding(16)
							.background(Color.white.opacity(0.96), in: RoundedRectangle(cornerRadius: 20, style: .continuous))
						}
					}
				}
				.padding(24)
			}
		}
		.onAppear {
			if autoRender, !isConfigured {
				configureAndRender()
			}
		}
	}

	@ViewBuilder
	private func configCard(title: String, fields: [AnyView]) -> some View {
		VStack(alignment: .leading, spacing: 12) {
			Text(title)
				.font(.headline)
				.foregroundStyle(.secondary)

			VStack(spacing: 0) {
				ForEach(Array(fields.enumerated()), id: \.offset) { index, field in
					field
					if index < fields.count - 1 {
						Divider()
							.padding(.horizontal, 12)
					}
				}
			}
			.padding(.vertical, 6)
			.background(Color.white.opacity(0.9), in: RoundedRectangle(cornerRadius: 22, style: .continuous))
		}
	}

	private func field(_ title: String, text: Binding<String>) -> AnyView {
		AnyView(
			VStack(alignment: .leading, spacing: 6) {
				Text(title)
					.font(.caption)
					.foregroundStyle(.secondary)

				TextField(title, text: text)
					.textInputAutocapitalization(.never)
					.autocorrectionDisabled()
			}
			.padding(.horizontal, 16)
			.padding(.vertical, 12)
		)
	}

	private func configureAndRender() {
		guard let url = URL(string: baseUrl) else {
			events.insert("INVALID_BASE_URL | \(baseUrl)", at: 0)
			return
		}

		EkooSDK.configure(
			baseUrl: url,
			websiteId: websiteId,
			sessionIdProvider: { "session-demo-ios-001" },
			logger: { log in
				print("[EkooSDK] \(log.level.rawValue): \(log.message)")
			},
			widgetVersion: widgetVersion
		)

		events.removeAll()
		renderNonce += 1
		isConfigured = true
	}

	private func handleEvent(_ event: EkooWidgetEvent) {
		let parts = [
			event.type.rawValue,
			event.productInternalId,
			event.reviewId,
			event.reason,
			event.milestone?.rawValue,
			event.review.map { "review: \($0.reviewer.fullName)" }
		].compactMap { $0 }
		events.insert(parts.joined(separator: " | "), at: 0)
		if events.count > 25 {
			events = Array(events.prefix(25))
		}
	}
}

/// EKOO_SCENARIO=1: a product page whose widget starts below the fold, in a lazy `List` like a real app
/// screen; EKOO_SCENARIO=eager: the same page in a `ScrollView` + `VStack`, whose views all appear at once;
/// EKOO_SCENARIO=swap: the lazy page, whose second screen replaces it in place (`if`) instead of a push. A script scrolls to the widget, far away, back, opens a second screen and comes back, and
/// prints each step and SDK event (`xcrun simctl launch --console-pty ...`), to check the `seen` stat,
/// playback and the widget's survival against the stats log.
struct ProductPageScenarioView: View {
	let lazyList: Bool
	var swapInPlace = false
	@State private var path: [String] = []
	@State private var swapped = false
	@State private var started = false
	private let productId = launchEnvironment["EKOO_PRODUCT_ID"] ?? "homepage_ekoo_johann"

	var body: some View {
		NavigationStack(path: $path) {
			if swapped {
				Text("Panier").font(.largeTitle)
			} else {
			ScrollViewReader { proxy in
				scrollContainer {
					RoundedRectangle(cornerRadius: 12)
						.fill(Color.gray.opacity(0.2))
						.frame(height: 320)
						.overlay(Text("Photo produit"))
					Text("Produit de démonstration").font(.title2.bold())
					ForEach(0..<12, id: \.self) { index in
						Text("Caractéristique \(index + 1) : texte de fiche produit")
					}
					EkooWidgetView(
						productId: productId,
						locale: "fr",
						options: .init(autoplay: autoplay),
						onEvent: { event in
							scenarioLog("event \(event.type.rawValue) \(event.reason ?? "") \(event.milestone?.rawValue ?? "")")
						}
					)
					.id("widget")
					ForEach(0..<40, id: \.self) { index in
						Text("Avis client \(index + 1)").id("row-\(index)")
					}
				}
				.navigationTitle("Fiche produit")
				.navigationDestination(for: String.self) { screen in
					Text(screen).font(.largeTitle)
				}
				.onAppear {
					// Not `.task`: a pushed screen cancels it.
					guard !started else { return }
					started = true
					Task { await runScript(proxy) }
				}
			}
			}
		}
		.onAppear {
			EkooSDK.configure(
				baseUrl: URL(string: launchEnvironment["EKOO_BASE_URL"] ?? "https://app.ekoo.co")!,
				websiteId: launchEnvironment["EKOO_WEBSITE_ID"] ?? "393788c2-e083-470d-8bcd-79c08653e687",
				sessionIdProvider: { UUID().uuidString },
				widgetVersion: widgetVersion
			)
		}
	}

	@ViewBuilder
	private func scrollContainer<Content: View>(@ViewBuilder content: () -> Content) -> some View {
		if lazyList {
			List { content() }.listStyle(.plain)
		} else {
			ScrollView {
				VStack(alignment: .leading, spacing: 20) { content() }.padding()
			}
		}
	}

	private func runScript(_ proxy: ScrollViewProxy) async {
		func step(_ name: String, after seconds: UInt64) async {
			try? await Task.sleep(nanoseconds: seconds * 1_000_000_000)
			scenarioLog("step \(name)")
		}
		await step("start (widget below the fold)", after: 0)
		await step("scroll to widget", after: 4)
		withAnimation { proxy.scrollTo("widget", anchor: .center) }
		await step("scroll far away", after: 6)
		withAnimation { proxy.scrollTo("row-39", anchor: .bottom) }
		await step("scroll back to widget", after: 6)
		withAnimation { proxy.scrollTo("widget", anchor: .center) }
		await step("open second screen", after: 4)
		if swapInPlace { swapped = true } else { path.append("Panier") }
		await step("back to product page", after: 4)
		swapped = false
		path.removeAll()
		await step("done", after: 4)
	}
}

/// EKOO_SCENARIO=list: a list page with three widgets in a List, the first and last with autoplay. A script
/// scrolls to the last (which starts and pauses the first), far away (it keeps playing), back to the second,
/// then replaces the list in place: the widget playing stops, and the page sends its exit.
struct ProductListScenarioView: View {
	@State private var swapped = false
	@State private var started = false
	private let products = [("p-avatar", true), ("p-glass+open", false), ("p-studio", true)]

	var body: some View {
		NavigationStack {
			if swapped {
				Text("Panier").font(.largeTitle)
			} else {
				ScrollViewReader { proxy in
					List {
						ForEach(Array(products.enumerated()), id: \.offset) { index, product in
							Text("Produit \(index + 1)").font(.headline)
							EkooWidgetView(
								productId: product.0,
								locale: "fr",
								options: .init(autoplay: product.1),
								onEvent: { event in
									scenarioLog("event \(product.0) \(event.type.rawValue) \(event.milestone?.rawValue ?? "")")
								}
							)
							.id("widget-\(index)")
							ForEach(0..<15, id: \.self) { row in
								Text("Produit \(index + 1), ligne \(row + 1)")
							}
						}
						ForEach(0..<40, id: \.self) { row in
							Text("Bas de page \(row + 1)").id("bottom-\(row)")
						}
					}
					.listStyle(.plain)
					.navigationTitle("Liste produits")
					.onAppear {
						guard !started else { return }
						started = true
						Task { await runScript(proxy) }
					}
				}
			}
		}
		.onAppear {
			EkooSDK.configure(
				baseUrl: URL(string: launchEnvironment["EKOO_BASE_URL"] ?? "https://app.ekoo.co")!,
				websiteId: launchEnvironment["EKOO_WEBSITE_ID"] ?? "393788c2-e083-470d-8bcd-79c08653e687",
				sessionIdProvider: { UUID().uuidString },
				widgetVersion: widgetVersion
			)
		}
	}

	private func runScript(_ proxy: ScrollViewProxy) async {
		func step(_ name: String, after seconds: UInt64) async {
			try? await Task.sleep(nanoseconds: seconds * 1_000_000_000)
			scenarioLog("step \(name)")
		}
		await step("start (first widget autoplays)", after: 0)
		await step("scroll to the last widget (autoplays)", after: 6)
		withAnimation { proxy.scrollTo("widget-2", anchor: .center) }
		await step("scroll far away", after: 6)
		withAnimation { proxy.scrollTo("bottom-39", anchor: .bottom) }
		await step("scroll back to the second widget (idle)", after: 5)
		withAnimation { proxy.scrollTo("widget-1", anchor: .center) }
		await step("replace the list in place", after: 4)
		swapped = true
		await step("done", after: 4)
	}
}

private func scenarioLog(_ message: String) {
	let time = Date().formatted(.dateTime.hour().minute().second())
	print("EKOO_SCENARIO \(time) \(message)")
}

// MARK: - Preset gallery

/// EKOO_GALLERY=1: every widget 5.0.0 preset of the backoffice (`WIDGET_V5_STARTERS`), one under the other, and a
/// bar to show the sticky bubble of each sticky preset. Products `p-<preset>` (in page) and `s-<preset>` (bubble)
/// are served by a local gallery server (EKOO_BASE_URL). EKOO_PRESETS=a,b+mw-280 keeps some, in that order, with their own flags; EKOO_GALLERY_STICKY=<preset>
/// shows that bubble at launch; EKOO_GALLERY_FLAGS=nophoto+hook is added to each product; EKOO_GALLERY_AUTOPLAY=<preset>
/// plays that one at launch.
struct PresetGalleryView: View {
	static let inPage = [
		"avatar", "portrait", "eclipse", "glass", "liquid", "chrono", "borderless", "impulsion", "atelier",
		"studio", "editorial", "end-avatar", "island", "story", "ring", "pill", "duet", "chip"
	]
	static let sticky = ["glass", "liquid", "flat", "atelier", "editorial", "satin", "matte", "reflet"]

	private let presets: [String]
	private let flags = launchEnvironment["EKOO_GALLERY_FLAGS"].map { "+" + $0 } ?? ""
	private let autoplayed = launchEnvironment["EKOO_GALLERY_AUTOPLAY"]
	@State private var stickyPreset = launchEnvironment["EKOO_GALLERY_STICKY"]

	init() {
		EkooSDK.configure(
			baseUrl: URL(string: launchEnvironment["EKOO_BASE_URL"] ?? "http://localhost:8789")!,
			websiteId: launchEnvironment["EKOO_WEBSITE_ID"] ?? "393788c2-e083-470d-8bcd-79c08653e687",
			widgetVersion: .v5
		)
		let only = launchEnvironment["EKOO_PRESETS"]?.split(separator: ",").map(String.init)
		// In the order given; a preset may carry its own server flags (`glass+mw-280`)
		presets = only.map { only in only.filter { Self.inPage.contains(String($0.split(separator: "+").first ?? "")) } } ?? Self.inPage
	}

	var body: some View {
		ZStack {
			Color(red: 0.96, green: 0.96, blue: 0.98).ignoresSafeArea()
			VStack(spacing: 0) {
				stickyBar
				ScrollView {
					VStack(alignment: .leading, spacing: 22) {
						Text("Presets widget 5.0.0")
							.font(.system(size: 22, weight: .bold))
						ForEach(presets, id: \.self) { preset in
							VStack(alignment: .leading, spacing: 6) {
								Text(preset.uppercased())
									.font(.system(size: 12, weight: .semibold, design: .monospaced))
									.foregroundStyle(Color(red: 0.39, green: 0.45, blue: 0.55))
								EkooWidgetView(productId: "p-\(preset)\(flags)", locale: "fr", options: .init(autoplay: preset == autoplayed))
							}
						}
					}
					.padding(16)
					.padding(.bottom, 120)
				}
			}
			if let stickyPreset {
				EkooStickyWidget(productId: "s-\(stickyPreset)\(flags)", locale: "fr")
					.id(stickyPreset)
			}
		}
	}

	/// The sticky presets: one bubble at a time, in its corner
	private var stickyBar: some View {
		ScrollView(.horizontal, showsIndicators: false) {
			HStack(spacing: 8) {
				chip("sans bulle", selected: stickyPreset == nil) { stickyPreset = nil }
				ForEach(Self.sticky, id: \.self) { preset in
					chip(preset, selected: stickyPreset == preset) { stickyPreset = preset }
				}
			}
			.padding(.horizontal, 16)
			.padding(.vertical, 10)
		}
		.background(Color.white)
	}

	private func chip(_ title: String, selected: Bool, action: @escaping () -> Void) -> some View {
		Button(action: action) {
			Text(title)
				.font(.system(size: 13, weight: .medium))
				.padding(.horizontal, 12)
				.padding(.vertical, 6)
				.foregroundStyle(selected ? Color.white : Color.black)
				.background(selected ? Color.black : Color(white: 0.92), in: Capsule())
		}
		.buttonStyle(.plain)
	}
}
