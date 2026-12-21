# Mobile SDK Public API

## Design Goals

1. Keep the public API small and stable.
2. Hide networking, experiment resolution, and stats transport inside the SDK.
3. Expose only the controls an integrator actually needs.
4. Make iOS and Android APIs conceptually identical.

## Public Surface

### Global configuration

The SDK must be configured once at app startup.

Required inputs:
- `websiteId`

Optional inputs:
- `environment`: where widgets are read and stats are sent
  - `production` (default): `https://app.ekoo.co`
  - `preproduction`: `https://app.ekoo.dev`, to try a config before it goes live
  - `custom(url)`: another server, such as a local mock (`configure(baseUrl:)` is the same)
- `widgetVersion`: `v4` (default) or `v5`, for every widget of the app
- `apiKey`
- `sessionIdProvider`
- `logger`

Behavior:
- stores the environment used for product fetch and stats transport (`configuration().environment` reads it back)
- does not render UI
- call it once at startup; called again (an in-app switch between production and preproduction), it applies to the widgets loaded next, so show the screen's widgets again to switch them all

### Widget configuration

The widget component accepts:
- `productId`
- `locale`
- `variant`

Optional options:
- `reviewId`
- `autoplay`
- `showTranscript`
- `alwaysOpen`
- `listPage`

The SDK does not expose raw experiment configuration to the client app.

### Widget events

The widget exposes one event callback entry point with typed payloads.

Supported callback families:
- `visible`
- `hidden`
- `playStarted`
- `playMilestone`
- `playPaused`
- `playStopped`
- `transcriptOpened`
- `transcriptClosed`
- `error`

## Canonical Usage

### iOS

```swift
import EkooSDK

EkooSDK.configure(
	environment: isPreproduction ? .preproduction : .production,
	websiteId: "website_123",
	widgetVersion: .v5
)

EkooWidgetView(
	productId: "sku-123",
	locale: "fr",
	variant: "default",
	options: .init(showTranscript: true)
) { event in
	print(event)
}
```

### Android

```kotlin
EkooSdk.configure(
	environment = if (isPreproduction) EkooEnvironment.Preproduction else EkooEnvironment.Production,
	websiteId = "website_123",
	widgetVersion = EkooWidgetVersion.V5
)

EkooWidget(
	productId = "sku-123",
	locale = "fr",
	variant = "default",
	options = EkooWidgetOptions(showTranscript = true),
	onEvent = { event -> println(event) },
	// Optional, last: applies to the drawn widget (width, padding); nothing is left when it is hidden
	modifier = Modifier.padding(horizontal = 16.dp)
)
```

Only this facade is public (Kotlin explicit API mode): `EkooSdk` (`configure`, `requireConfiguration`), `EkooEnvironment`, `EkooSdkConfiguration`, `EkooWidgetVersion`, `EkooLog*`, `EkooWidget`, `EkooStickyWidget`, `EkooWidgetOptions`, `EkooWidgetEvent*`, `EkooPlayedMilestone`, `EkooPublicReview*` and `EkooSdkError`. Everything else is internal and can change in any release. iOS exposes the same facade (`EkooSDK.configuration()` for `requireConfiguration`, `EkooWidgetView` for `EkooWidget`).

## Public Types

### SDK configuration

```text
SdkConfiguration
- baseUrl: String
- websiteId: String
- apiKey?: String
- sessionIdProvider?: () -> String
- logger?: (LogEvent) -> Void
```

### Widget options

```text
WidgetOptions
- reviewId?: String
- autoplay?: Boolean
- showTranscript?: Boolean
- alwaysOpen?: Boolean
- listPage?: Boolean
```

### Event envelope

```text
WidgetEvent
- type: WidgetEventType
- widgetId: String
- productId: String
- productInternalId?: String
- reviewId?: String
- reason?: String
- milestone?: PlayedMilestone
- error?: SdkError
```

## Explicit Non-Goals

The public API must not expose:
- raw fetch clients
- raw stats payload builders
- experiment allocation controls
- internal player implementation details
- direct mutable state access

## Stability Rule

Any change to this file is a public API review event.

Before adding any new public option:
1. prove that the client cannot already solve it via configuration or event callbacks
2. document the use case
3. classify it as additive or breaking
