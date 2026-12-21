# Changelog

All notable changes to the Ekoo Mobile SDK will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.0.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

## [0.4.1] - 2026-12-21

### Changed
- **Stats source (iOS and Android):** `source` names the app, as a web page's names its site: `ios:<bundle id>` or `android:<package name>` (`ios:fr.example.app`), instead of the Ekoo server's host. In the dashboard, each app and each platform is apart from the websites and from each other

### Fixed
- **Builds with Xcode 16:** the iOS SDK and its tests no longer need Xcode 26 (explicit `self` in the player, UIKit's background time and the display link on the main actor)

## [0.4.0] - 2026-12-21

### Added
- **Statistics kept until received (iOS and Android):** each is written to disk before it is sent, and removed only once the server has it. No network, a timeout or a server failure: tried again after 5 s, then up to every minute, when the network or the app is back, and at the next launch. On Android a system job sends what is left even if the app is never opened again (`ACCESS_NETWORK_STATE` permission). Each carries an `eventId`, the same at every try
- **License:** Apache 2.0 for every package (`LICENSE`, `NOTICE`), instead of MIT or Proprietary depending on the package
- **CocoaPods from Git:** `EkooSDK.podspec` is at the root of the repository, so that an app takes the pod from the release tag (`pod 'EkooSDK', :git => ..., :tag => 'v0.4.0'`); the React Native and Flutter pods require the `EkooSDK` of their own version
- **CI:** the React Native and Flutter packages are built on Android and iOS, and the Android demo shrunk as a client ships it
- **Maven Central (Android):** the build and the release workflow upload `co.ekoo:sdk` there (sources, documentation, signatures) instead of GitHub Packages, see `docs/mobile-sdk/distribution.md`
- **Privacy (iOS):** a privacy manifest (`PrivacyInfo.xcprivacy`) in the Swift package and the pod: anonymous product-interaction data for analytics, not linked to the user, no tracking, no required-reason API
- **Android:** `EkooWidget` takes a `modifier` (last parameter, so existing calls keep working): it applies to the drawn widget, and nothing is left on the screen when the widget is hidden
- **Audio (Android):** the widgets play as speech media and take the audio focus while they play: the app that was playing (music, a podcast) pauses and resumes after; a call or another app playing pauses the widget, and so do headphones being unplugged, rather than going on through the loudspeaker

### Fixed
- **Listening milestones (iOS and Android):** every milestone passed is sent, in order: a jump from 20% to 55% sends `played-25` then `played-50`, and the end of the audio sends the ones skipped before `played-100`. Before, only the highest was sent
- **Android release:** the tag must match the version of every package, the signing secrets must be set, and the unit tests run before the upload to Maven Central
- **Android statistics were all refused by the server:** `reviews` was sent as a text (`"[id]"`) instead of an array, so every event of the Android SDK (and of React Native and Flutter on Android) was answered 400 and lost, since the first version
- **A refused statistic is logged as an error (iOS and Android)**, so that the app's logger shows it
- **Events (iOS and Android):** `visible` is told before anything else of the widget, and no longer waits for the statistics to be sent
- **React Native (iOS):** its pod pointed to another GitHub repository, and to a tag without its `v`
- **Touch targets (iOS, widget 4.0.0):** the transcript button and the transcript's close button take a 44 pt touch, without moving anything
- **Listening milestones named after the web statistics (iOS, Android, React Native, Flutter):** `threeSeconds`, `quarter`, `half`, `threeQuarters`, `complete` become `played3Seconds`, `played25`, `played50`, `played75`, `played100` (`PLAYED_3_SECONDS`... on Android), each with `statType`, the web stat (`played-25`); React Native receives the web name itself (`'played-25'`). Breaking: rename the cases you match
- **React Native (Android): a widget shown again was counted on a widget nobody saw.** A view React Native had dropped composed itself again off screen, with its own widget: loaded, playing nothing, and counted. It no longer does. Each widget is now its own page, as in Flutter and on iOS: the whole app was one page, so a product seen again later was not counted, and `exit` only left with the app
- **Events (iOS):** `productInternalId` and `reviewId` are on every event once the widget is resolved, as on Android, not only on `visible`
- **No cookies (iOS):** the product load used the app's shared session, so its cookies for the Ekoo domain; the SDK's requests now send and keep none
- **Memory (Android):** a screen forgets the widgets gone for good (a list searched or filtered) instead of keeping them until it closes
- **No product id (iOS and Android):** an empty or blank `productId` draws nothing, as the web widget, and the app hears it once as `hidden` (`invalidProductId`); Android no longer crashes the app, iOS no longer shows a "Widget indisponible" card. The floating bubble does the same
- **React Native (iOS):** a widget whose `productId` becomes empty (a reused row between two bindings) is removed, as on Android, instead of still showing the previous product
- **Network failure (iOS and Android):** a widget whose screen was opened offline (or during a server failure) loads again by itself, after 15 s then 60 s, and each time it is shown again, instead of staying hidden until the screen is left; the app hears `error` once. On iOS a request now gives up after 10 s, as on Android, instead of 60
- **iOS:** a load answered after the environment was switched (preproduction to production) keeps the one it was asked with: its stats and its audio no longer go to the other server
- **iOS:** the widget 4.0.0 pulse stops under Reduce Motion, as widget 5.0.0's
- **Android:** the library declares the `INTERNET` permission it needs
- **Android:** a widget's model no longer keeps the app's first event callback (and the screen it captures) after a rotation
- **Performance (iOS and Android):** the pulses and the playing wave only redraw at each frame instead of recomposing the button (Android); on iOS the pulses and the hook's bars stop while the widget is out of the window

### Changed
- **Android:** only the SDK's facade is public (Kotlin explicit API mode): `EkooSdk`, the widgets, their options, events and errors. The models, the services and the audio players are internal: an app no longer depends on them by mistake, and they can change without breaking its build
- **iOS:** the widget's model (`WidgetViewModel`, `EkooWidgetState`, `ResolvedWidgetData`) and `EkooSDK.resetForTesting()` are internal: only the facade is public, the same as on Android
- **Widget 5.0.0 options (iOS and Android):** the speed and the transcript sit one above the other in the pill, in the chevron's place, always at hand while the player shows, instead of behind the web's chevron in a toolbar above the pill (chosen in a test with sales). Each answers a touch over its half of the pill's height and 44 wide, the line between them in the gap, and shrinks under the finger; a touch there never plays or pauses. Reversed, they sit at the pill's start; a larger font widens the speed chip (Android) or fits its label in it (iOS), never cut. `actionsLayout: before` brings back the chevron and its toolbar before an end photo, `after` puts that chevron after the photo, at the pill's very end (the same values as the web widget's)
- **Widget 5.0.0 playing wave (iOS and Android):** the bars around the playhead swell gently and continuously (down to 80 %, a 1.4 s ripple fading out 4 bars away) instead of stepping between 100 % and 72 % every 0.23 s as the web's `ekoo-wave-live`, too restless on a phone; the bar under the playhead fills as it is played, so the progress glides instead of ticking bar by bar
- **Widget 5.0.0 transcript (iOS and Android):** it floats over the page, like the web's `position: absolute` popup, instead of taking its place under the widget: the content under the widget no longer moves down and up (it also flashed over that content as it closed). 8 under the pill, at its start (its end, reversed), `min(360, screen − 32)` wide and kept 16 in from the screen's sides, as the web's; above the pill when the screen has no room under it. It follows the widget as the page scrolls, and a touch outside the widget closes it, as the web's click outside; a touch on the pill (a pause), on the options or in the transcript does not, and a touch in the transcript no longer closes the options. React Native and Flutter hosts no longer grow with it
- **Widget 5.0.0 options (Android):** a touch on the pill no longer closes them (like iOS)
- **Widget 5.0.0 opening (iOS and Android):** the hook is gone before the player comes in (0.1 s out, the player from 0.11 s): with the web's 0.12 s and 0.08 s, both texts blended in a frame on a phone. Android: the hook fades out where it was, no longer pushed aside by the photo coming in beside the button (SwiftUI already left it in place)

## [0.3.0] - 2026-12-18

### Added
- **Widget 5.0.0 `compact` layout (iOS and Android):** `playerLayout: compact` (the `island`, `story`, `ring`, `pill`, `duet` and `chip` presets) draws a capsule with the button and its hook and no player, as the web's `.player-compact` rules do. Played, it fills with its progress, a ring goes round the button and the hook's time counts up in the open accent; three bars beside the hook (or in the button), and the open accent border. Without a hook it is the button alone, with its ring round a photo in it. A config saved with the old `island` layout is read as the engine reads it (its accent from `openAccent` or `hookColor`, no whole-width pill, a 26 button by default). A compact widget is never reversed and has no end photo
- **Widget 5.0.0 `avatarLayout: end` (iOS and Android):** the reviewer's photo at the pill's end, as big as the button, taking the bars' place when it always shows
- **Widget 5.0.0 free `css` (iOS and Android):** the rules a phone can draw are read from the config's `css`: the hook's texts and the times (`text-transform`, `letter-spacing`, `font-weight`, `font-family`, `font-size`), the pill (`box-shadow` with spread, hard when its blur is 0, `background`, `border-color`, `translateY`, a gradient wider than the pill slid by `background-position`) and the button (`box-shadow`, `border-width: 0`, `background`, `color`, `translateY`, `scale`), at rest and open (`.is-open`). `var(--ekoo-…)`, `color-mix(…, transparent)` and `:is(…)` are read; hover, focus and press rules are left out, and any other rule is not drawn. This draws the `chrono`, `studio`, `editorial` and `borderless` presets as the web does
- **Environments (iOS, Android, React Native, Flutter):** `configure(environment:)` picks Ekoo's production (`https://app.ekoo.co`, the default) or its preproduction (`https://app.ekoo.dev`), where a config can be tried before it goes live; `custom(url)` (or `baseUrl`, as before) is another server. The configuration gives its environment back. The demos switch between production, preproduction and the local mock, and show a badge off production
- **React Native and Flutter wrappers:** the widget version is chosen at `configure` (`widgetVersion`, v4 by default), widget 5.0.0's floating bubble is shown with `EkooStickyWidget`, the `listPage` option and the `visible` event's `review` are passed on, and the widget's height follows the native widget's (closed, open, with its transcript; nothing without a review) instead of a fixed 100. On iOS both need iOS 16, as the SDK. The Android wrappers take the SDK from Maven (`co.ekoo:sdk`, `ekooSdkVersion`) or from an included `:ekoo-sdk` module. Their demos show a product page on the local mock, with launch overrides
- **Widget 5.0.0 animations (iOS and Android):** the open player's speaker line scrolls to its end and back when it is wider than its column (`ekoo-marquee`, 8 s), and the play button bounces as a listen pauses or ends (`ekoo-end-bounce`), as the web does

### Changed
- **Widget 5.0.0 options (iOS and Android):** drawn as the design shows them: 48 high and round, the speed in a snug pill 32 high (white, or a veil of its label on a dark toolbar, where its label was lost), the icons on 32 wide buttons. On Android they now fade in and out as on iOS
- **Widget 5.0.0 options follow the listen (iOS and Android):** a listen opens them, its pause or end closes them (another widget starting pauses this one, so only one shows); closed by hand during a listen, a listen no longer brings them back. The chevron still opens them while paused, and a touch elsewhere on the screen (a scroll too) closes them, as closing them by hand; the touch still reaches what it touched. The widget goes back to its hook at the end of a listen
- **Widget 5.0.0 width (iOS and Android):** on a phone the widget takes the whole width there is, unless the config sets `mobileWidth` (the web's phone default of 320 is narrower than an app's screen)
- **Widget 5.0.0 transcript (iOS and Android):** the card comes forward in place (fade, 96 % to 100 %, 6 up) while its room opens, instead of sliding down from the top
- **Sticky transcript (iOS and Android):** shown as written; the part already heard is no longer bolded, the audio's words having no times to follow

### Fixed
- **Audio (iOS):** a listen paused from outside the widget (a call, Siri, headphones taken out, another app's audio) shows the widget paused instead of playing with its progress stuck; a stream broken off before its end is an error
- **Audio (Android):** the progress no longer stops for good when the stream buffers for a moment while the audio goes on, and a pause asked while it buffers is no longer lost
- **Widget 5.0.0 (iOS and Android):** a reversed widget puts its pill at the end of its block (`margin-left: auto`) instead of the block at the screen's end; the iOS speaker line no longer widens the open pill past its width
- **Widget 5.0.0 options (iOS):** drawn in a layer over the window, at the pill's top edge, as Android's popup: a scroll view, a list's row or a React Native or Flutter host no longer cuts them off
- **Sticky bubble (Android):** its layer takes the host's lifecycle, view model store and saved state, which an activity's content may not give (a Flutter app crashed)
- **Tests:** iOS stats tests no longer depend on the order of stats sent from separate tasks (printed still comes first); an Android lifecycle test holds its lifecycle owner, which the registry keeps weakly

## [0.2.0] - 2026-12-17

### Added
- **Widget 5.0.0 (iOS and Android, in progress):** `configure(..., widgetVersion:)` chooses the web widget the app follows, like a site chooses its script: `v4` (the default, unchanged) or `v5`. With `v5`:
  - the product is read from the v5 route (`/ws/v5/websites/{id}/products/{id}`), and kept 60 seconds (`PRODUCT_CACHE_MS`), apart from the v4 read
  - the config is read as the v5 engine reads it: the in-page type of the answer (`standalone-sticky`, else `standalone`, like a tag without `data-ekoo-type`), merged as `mergeRemoteConfig` does, an A/B variation applied only to its `configType`; an unknown key or value draws the engine's default, so a config edited for a newer widget still shows
  - the in-page widget is drawn as a phone shows it: the pill with the play button, the hook and its bars, that opens to the player (speaker, the 52-bar wave or the line, the time); after the first listen, the options above it (speed 1 to 2, transcript) and the chevron that shows or hides them. The `vars` are read as CSS (colors, `rgb()`, `hsl()`, linear and radial gradients, lengths)
  - the play button of each design (`glass`, `reflet`, `liquid`, `glossy`, `satin`, `matte`, `glassmorphism`, `flat`) drawn from its rules: backgrounds, domes and reflections, inner and outer shadows, rings; the vars win over them
  - the pulses at rest (`outside`, `inside`, `halo`, `heartbeat`, light to strong, `pulseColor`) as their keyframes run, and `animationDuration: short` that stops them and the bars after 5 seconds
  - the reviewer's photo (`avatarLayout`: `overlap` under the button with its `avatarCutoutWidth` ring, `inline` after it, `overlay` in it; `avatarVisibility`: `open`, `always`, `hover` read as `open` on a phone), from `backgroundImage` or the reviewer's picture
  - the open surface revealed as `surfaceTransition` says: `fade`, `iris` from the button, `sweep`, `wipe-up`, `radial`, `none`
  - the transcript drawn as the v5 dialog (360 wide at most, 240 high and scrolled, a close button), under the widget in the screen like the v4 card
  - sticky bubble: new `EkooStickyWidget` (iOS and Android), placed anywhere in a screen, floating in the config's corner over the app (mobile offsets, safe areas). It reads the `sticky` config, sends its stats as `sticky`, and draws the bubble in the design's look with its pulses, bars and progress ring. Its card shows the reviewer, track, play, speed and transcript, the transcript bolded as it is heard. Touches outside the bubble and card reach the app and close the card. With `alwaysOpen` the card starts open. A sticky and an in-page widget of one product each send their own `printed` and `seen`, like the web. On iOS, keep it out of a lazy `List`/`LazyVStack`; Android pins it in a lazy list
  - not done for the bubble: the pairing with an in-page widget (handoff), the `reveal` modes, closing on a page scroll, and the Android glass blur (its card is drawn opaque there)
  - also fixed: a sticky bubble reads the v5 route even when the SDK draws v4 in page; Android keeps `logger` last in `configure` (a trailing lambda still compiles); a negative sticky offset no longer crashes Android; a speed set back to 1x while paused applies on resume (Android); a font weight or length that cannot be drawn (`NaN`, huge) falls back instead of trapping (iOS); a failed product read is dropped even when every widget waiting for it left (Android); the iOS pill shrinks to a narrow container (`max-width: 100%`); the options do not hold the player open when there are none (`showSpeed: false`, no transcript); stopped bars no longer redraw at each frame (Android); the play button's spoken name uses the v5 hook; the Android toolbar goes below the pill when the window has no room above
  - also fixed: a one-stop `linear-gradient` no longer crashes Android; the iOS transcript (dialog and sticky panel) scrolls inside its card instead of spilling out of it; a touch on the sticky card's padding no longer reaches the app behind (Android); the sticky card and its rows animate in again on Android, and the whole card takes touches while it opens; a sticky removed from a lazy list stops and sends its exit (Android); the iOS bubble comes back when its page is shown again without leaving its window, goes above a sheet it is placed in, and leaves the window if its view goes without `onDisappear`; the Android bubble hides while its screen is not started (a fragment hidden, a pager page away); the v5 seek no longer takes a page scroll (iOS) nor stays stuck when cancelled, and goes to the widget drawn in place (Android); a sticky and an in-page widget of one product do not make a list (`isList`), like the web's widgets of one mode; the transcript dialog uses `vars.font`; the Android options follow `vars.scale` and hide while the pill is cut by its scroll container
  - not done: on iOS, in a `List` row, the options drawn above the pill are outside the row, so they may not take touches there
- **Fonts (iOS and Android):** a `font-family` list that ends with a generic family (`Georgia, serif`, `ui-monospace, Menlo, monospace`) is drawn with the system's serif or monospaced font when its first fonts are not on the device; Android also knows Georgia, Times, Menlo and Courier by name
- **Product cache (iOS and Android):** product answers are shared by the app's widgets, like the web widget's request cache: a product shown by several widgets, or on a screen opened again, is read once; a read in flight is shared, a failed one is not kept, and an answer is kept 5 minutes so that a backoffice change shows in an app left open
- **`behavior.preloadAudio` (iOS and Android):** with `false`, the audio is read only when played, and does not autoplay, like the web's `preload="none"`
- **Accessibility labels in the widget's language (iOS and Android):** French for a `fr` locale, English otherwise, like the web's `ariaLabels`; the play button also names its audio (the hook's text, the review, its author), so the widgets of a list can be told apart
- **Widget 4.0.0 parity — waveform:** `appearances.progressBackground` (any non-empty value) draws the built-in waveform instead of the plain progress bar, on iOS and Android. Colors and height follow `--ekoo-progress-active` (else `theme.backgroundInside`), `--ekoo-progress-inactive` (else `#00000026`) and `--ekoo-waveform-height` (else 12) from the config's custom CSS; tap or drag to seek
- **Widget 4.0.0 parity — stored duration:** the duration stored with the audio (`duration_ms`, `durationMs` for A/B audios) is shown at once, until the player reads the file's own
- **Widget 4.0.0 parity — public review:** the `visible` event carries `review` (`EkooPublicReview`: id, name, type, locale, audioUrl, reviewer with first/last/full name, image and description; no email), like the web `ekoovisible` detail. Sent once per widget
- **A/B audios:** an experiment audio keeps its reviewer (`reviewer.fullName` split into first and last name, `pictureUrl`, `description`), so its name and picture show in the player
- **Security:** `apiKey` is now sent as `Authorization: Bearer` header on all HTTP requests (product fetch and stats) — was accepted but silently ignored
- **Android:** Dynamic device type detection — sends `"tablet"` for screens ≥ 600dp, `"mobile"` otherwise (previously hardcoded `"mobile"`)
- **iOS:** `emitMilestone(_ milestone:)` public method on `WidgetViewModel` — parity with Android
- **iOS:** Dynamic device type detection via `UIDevice.current.userInterfaceIdiom` — sends `"tablet"` on iPad, `"mobile"` otherwise
- **Network:** Automatic retry with exponential backoff (3 attempts, 0/1/2s) on transient network failures; client errors (4xx) are not retried
- **Android tests:** `WidgetResolverTest` — 8 test cases covering all resolution paths (error, no reviews, requestedReviewId, default, experiment disabled, SPECIFIC by audioId, SPECIFIC external audio, POSITION)
- **Android tests:** `WidgetStatsTrackerTest` — 8 test cases covering stat deduplication, milestones, deviceType injection
- **Android tests:** `StandaloneStyleTest` — 9 test cases covering resolve, merge, pixel parsing, CSS progress width, scale
- **iOS tests:** `WidgetResolverTests` suite — mirrors Android resolver tests
- **iOS tests:** `emitMilestone` test case

### Changed
- **Deliberate differences from widget 4.0.0 (iOS and Android):**
  - `behavior.playOnTouchStart` is not read: a native tap plays on release and a scroll that starts on the widget cancels it, which is the web's `false` (tap only) without its touch tracking
  - an audio that fails to load hides the widget and sends `error` (`loadError`); the web keeps showing a player that does nothing
- **Android dependencies:** the SDK no longer depends on `material-icons-extended` (a 35 MB AAR, for 4 icons) nor `material3`: it draws its icons and text itself, on Compose `foundation`. Its texts no longer take the line height and letter spacing of the host's `MaterialTheme`
- **iOS 16 minimum** (was iOS 17), for devices still on iOS 16 (iPhone X, iPhone 8): `Package.swift` and `EkooSDK.podspec`. Built against the iOS 16 target; not yet run on an iOS 16 device or simulator. The Flutter and React Native podspecs still require iOS 17
- **Widget lifetime in a real screen (iOS and Android), like the web on a page:**
  - Scrolled out of a lazy list (`List`, `LazyColumn`) and back, the widget is the same one: still there, still playing, not loaded nor counted again. Android keeps it in the screen's `ViewModelStoreOwner` (falls back to the composition when there is none, e.g. a Flutter platform view)
  - `seen` is sent once at least a tenth of the widget is on screen (the web's IntersectionObserver threshold), no longer as soon as it loads, which counted widgets far below the fold of a `ScrollView` or scrolling `Column`
  - `exit` is sent when the widget's page is left — another screen pushed or presented over it, app in the background (Android: screen stopped, not on rotation; iOS: a hidden child view controller of the screen, and the app's background notifications) — and the audio pauses, like leaving a web page. Back on the screen, the time away is not counted and a later `exit` is sent again, like the web's pageshow. Android also sends it when the screen is closed
  - Scrolling away no longer sends `exit` nor stops the audio, and `onDisappear` no longer hides the widget for good (iOS showed an empty row once scrolled back)
  - A widget gone for good — its screen closed, its content replaced in place (`if`/`when`), another product — stops its audio and leaves its page, like a web widget removed from the page; the last one gone ends the page, which sends its `exit` (iOS: when its model is released; Android: when it leaves the composition without its state being saved, or its model is cleared)
  - Android, lazy list replaced in place (no Navigation Compose, activity or fragment): a widget on screen or being listened to is pinned in its `LazyColumn` (`LocalPinnableContainer`), so a list only drops it when it was scrolled out idle; dropped while pinned means its list is gone, and it stops. Remaining gap: widgets all scrolled out idle when their list is replaced stay on the page until the screen stops
- **Several widgets on one screen (iOS and Android), counted like one web page, as the web widget 4.0.0 does:**
  - One widget plays at a time: starting one pauses the one playing, anywhere in the app
  - The screen's widgets share one page: one session id, `printed` and `seen` sent once per product (website, product, locale, variant), one `exit` sent with the first resolved widget (or the last one gone, with its listen), and `isList` set once two resolved widgets were shown together (was always `false`). The page is the screen's `ViewModelStoreOwner` on Android, its view controller on iOS; without either, each widget has its own
  - New option `listPage` (`EkooWidgetOptions`), like the web's `is-a-list-page`: flags the page a list from the first widget's stats on, before the others have loaded
  - The audio player is prepared once the widget is on screen (or for autoplay, or to read a duration the audio does not store), like the web's `preload="metadata"`, and given back when the widget is scrolled away idle, or is off screen when another one plays; a paused audio resumes where it was. A list of widgets holds the players of the widgets shown and of the one playing
  - A page started again (its last widget gone, then new ones shown in place) counts its time on page from its first widget
  - Known limit, wrappers: the page is coarser there. React Native on Android and Flutter on iOS make the whole app one page (one session, one exit); Flutter on Android gives each widget its own page
  - The `visible` event is no longer sent again when the view reappears
  - iOS: overlapping stats sends (`seen` and `played-0` together, leaving and coming back before `exit` was sent) no longer undo each other, which could send `played-0` twice or lose an `exit`
- **Standalone widget look matches the web widget 4.0.0 (iOS and Android):** metrics taken from the web widget's computed styles
  - Player panel at the web size (circle 80 + panel 280, 350 with a picture, 80 high) instead of the full width, starting at the circle's center, right corners rounded, web gradient and shadow
  - Progress row in the web order — duration (40 wide), transcript icon, then the track (129 wide) — with the web's 6/4/15 spacing
  - Circle: the web's own icons (speaker, headphones, play, pause, drawn from the web SVG paths), its drop shadow and gradient radius, and the curved "ÉCOUTER" / "LISTEN" label when `iconListen` is on; the pulse keeps going while the player is open, like the web
  - Closed state: no capsule behind the hook, the web's thin chevron in the closed-state text color, the configured texts only (no built-in fallback; nothing when both are empty)
  - Transcript button uses the web's open-book icon
  - Without the waveform, the progress bar is the web's plain range look (4pt #e0e0e0 track, filled only when the CSS sets `--ekoo-progress-active`/`-inactive`, 8pt thumb in the theme gradient) instead of the native iOS / Material slider
  - iOS draws the circle border inside the circle, like the CSS border (it straddled the edge)
- **`position.scale` takes room (iOS and Android):** the widget was drawn scaled but kept its unscaled room, like the web's `transform: scale`, so at 1.3 it covered the views below and ran off the screen, and at 0.7 it left a gap. It now takes the room it is drawn in and lays out within the available width (a deliberate difference from the web, where the page absorbs the overflow)
  - iOS uses the configured font family when the device has it (Arial by default); for Arial and Helvetica, weights below 600 render regular and 600+ bold, as in a browser (same rule on Android, which renders in Roboto)
- **Android (binary compatibility):** `EkooWidgetEvent` gains a trailing `review` parameter (default `null`), and `EkooWidgetOptions` a trailing `listPage` (default `false`); source-compatible, but code compiled against the previous constructors must be recompiled

### Fixed
- **Player row like the web (iOS and Android), found by comparing 24 configs side by side with widget 4.0.0:**
  - the transcript button comes after the progress bar, and before it only with the waveform (its `order: 1`)
  - with `direction: reverse` the duration, bar and transcript button are reversed too (`flex-direction: row-reverse`)
  - stars are 14pt like the web's, an empty one the same star at 30 % instead of an outline
- **Missing products:** the product read answers 200 with `{ "type": "ERR_DB_MISSING" }` for an unknown product. The SDKs failed to decode it, retried three times and reported `loadError`; they now hide the widget at once with `noMatchingProduct`, like the web widget. `ERR_DB_READ` and 5xx are still retried; other client errors are not
- **Reviews without audio:** a review with a null `audio_url` (or any unreadable review) made the whole product unreadable; it is now skipped, like the web widget
- **A/B tests with the default audio selection:** a variation sends `audioSelection: "all"` unless it picks an audio (the database default). Both SDKs only knew `specific` and `position`: iOS could not decode the product, Android threw, so every product under such an experiment failed to load. `all` and unknown values now mean "no audio override"
- **A/B tests — variation kept:** iOS dropped the assigned variation when it did not pick the audio (stats sent without `experimentId`/`variationId`, variation config ignored); Android kept the ids but ignored the variation's config in that case, and replaced the base config instead of merging it when it did. Both now keep the variation and merge its config over the base one, key by key, when it names a widget config (`widgetConfigId`), like the web widget
- **iOS — hidden widget still drawn:** `EkooWidgetView` drew the closed widget with its default texts while loading and after it was hidden (unknown product, no audio, load error), on top of the `hidden` event. It now draws nothing in those states, like Android and the web widget
- **Also fixed (iOS and Android):**
  - A widget whose load was cancelled by its view leaving (a list row scrolled away) loads again when shown again, instead of staying hidden with `loadError`
  - A start still waiting for its audio is called off when another widget plays or the page is left, so two widgets never play together; autoplay no longer starts on a page left while its audio was preparing
  - A seek right after a player is created again waits for that player instead of being lost
  - Android: a lazy row reused for another product (index keys, after a filter) gets its own model instead of the previous product's; a retired widget no longer holds its screen's lifecycle nor the host's callback
  - iOS: `seen` counts the part of the widget a clipping view (a short `ScrollView`, a `List`) shows, not only the window; the play button has a VoiceOver label ("Écouter", "Play", "Pause"); a widget's hidden screen probe goes away with it; a page whose screen was left and whose last widget is gone is released; stats sent before the widget found its screen keep their session; a `duration_ms` out of range no longer crashes
  - A page that starts again no longer keeps the previous one's `listPage` flag
  - A `401`/`403` answered with a legacy `{ "error" }` body is reported as a load error, no longer as a missing product
  - Android: a long hook text in the reverse direction no longer runs under the circle
  - A widget's load is no longer cancelled by its view leaving: shown again before it ends, the view waits for the same load (it no longer stays blank)
  - A position sought while paused is kept when the widget gives back its player off screen
  - A player prepared only for its duration or an autoplay is given back once ready if the widget left the screen
  - Android: a lazy slot reused for another product retires the widget it showed (it no longer counts in the page nor sends its exit); a retired widget shown again restores `listPage`
  - iOS: a widget coming on a screen whose widgets all went while it was covered shows its page again (autoplay, exit); `seen` is measured again when only a clipping view resizes
- **Also fixed (iOS and Android):**
  - A widget is shown before its player can report: an autoplay starting while printed is sent is no longer undone (it was shown as stopped while playing, so another widget or leaving the screen did not pause it); seen and played wait for printed, so they never reach the server first
  - A widget removed while loading shows nothing, sends nothing and creates no player (Android); on iOS its load no longer keeps it alive
  - Pausing or stopping a widget whose audio is still preparing calls its start off; a player that fails is given back; Android: a malformed audio address is a load error, no longer a crash
  - `listeningMilestone` is -1 until the widget plays, like the web, and only goes up; `played-100` is sent from 90% listened, like the web, and once per completion
  - The configuration's `behavior.autoplay` (backoffice, A/B variation) is honored, like the web
  - Pages: a widget gone after its page was left, before the exit could be built, still sends it
  - Relative reviewer photos are read from the Ekoo server, like the web; product and website ids are encoded as one path segment; a `null` entry in a per-language experiment map, or a reviewer without id (iOS), no longer drops the product or the reviewer
  - In `direction = "reverse"`, the picture goes to the far side of the panel, like the web
  - iOS: the widget's model is made once per product, no longer on every update of the host view; another product, language, variant or options makes a new widget, and the latest `onEvent` is called
  - iOS: why a page is left (screen covered, app in the background) is kept by the page: the app coming back while the screen is still covered no longer shows it; a swipe back started then cancelled no longer sends a second exit; a widget's screen probe taken away is no longer taken for leaving the screen; a widget out of any window is not seen
  - iOS: the progress goes on when an audio is played again after its end; a play asked while the duration is read waits for it; a seek while paused sends no listening milestone
  - Android: a widget whose fragment view is destroyed for the back stack, or rotated after the background, is kept instead of retired; a retired widget shown again on a page started again sends its stats again; the seek gestures follow the current widget after a change in place; a non-numeric `position.scale` no longer crashes; a short `animationDuration` stops the pulse after 5 seconds; the end of an audio goes back to its start, like iOS
- **Colors:** CSS short hex colors (`#fff`, `#ffff`) are read instead of falling back to black
- **Android:** CSS `parseProgressWidth` regex — `\\.` in raw string incorrectly matched a literal backslash; fixed to `\.` (literal dot)

## [0.1.0] - 2025-03-13

### Added
- Initial release of Ekoo Mobile SDK for Android (Kotlin/Compose) and iOS (Swift/SwiftUI)
- Widget UI: circle button with pulse animation, hook view (closed state), player panel (open state), transcript overlay
- Product fetching with locale, variant, and A/B experiment support
- Audio playback with progress tracking (Android: MediaPlayer, iOS: AVPlayer)
- Playback milestones: 3s, 25%, 50%, 75%, 100%
- Stats pipeline: printed, seen, played, exit events
- Style context: theme, behavior, appearances, position from remote config
- Event dispatching via `onEvent` callback
- Demo apps for Android and iOS
