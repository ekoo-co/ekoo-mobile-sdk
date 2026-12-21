# Mobile Widget Lifecycle

## Purpose

Map the web widget behavior onto native mobile lifecycle events without leaking web implementation details into iOS or Android.

## Lifecycle States

1. `idle`
2. `loading`
3. `resolved`
4. `hidden`
5. `visible`
6. `playing`
7. `paused`
8. `stopped`
9. `disposed`

## Native Lifecycle Rules

### Initialization

When the widget view is created:
1. read SDK global configuration
2. resolve widget options
3. fetch product payload
4. merge remote config
5. resolve experiment variation
6. select review
7. prepare player state

### Hidden state

The widget enters `hidden` when:
1. the product fetch returns no matching product
2. the selected variation disables the widget
3. no playable audio can be resolved
4. the fetch fails

### Visible state

The widget enters `visible` when:
1. data is resolved
2. a playable review exists

`visible` is told then, before the player is prepared and before any stat. It does not wait for the view to be on screen: the `seen` stat does

### Playback state

The widget enters:
1. `playing` when the user starts audio or autoplay is allowed
2. `paused` when playback is paused
3. `stopped` when playback ends or is reset to time `0`

### Transcript state

Transcript state is orthogonal to playback:
1. opening the transcript must not restart playback
2. closing the transcript must not reset progress

### Disposal

The widget enters `disposed` when:
1. the native view is removed
2. the owning screen is closed
3. the app lifecycle requires player cleanup

## Platform Mapping

### iOS

Primary hooks:
- view creation
- `onAppear`
- `onDisappear`
- `scenePhase`
- player time observer callbacks

### Android

Primary hooks:
- composable first composition
- lifecycle owner `ON_START` and `ON_STOP`
- dispose effect
- player listener callbacks

## Required Guarantees

1. `printed` must be emitted once per product and page after data resolves and the widget model is renderable.
2. `seen` must be emitted once per product and page once a tenth of the widget is on screen.
3. `exit` must be emitted once per page when it is left (another screen over it, background), or when its last widget is gone for good; back on the page, a later `exit` is sent again.
4. duplicate lifecycle events must be suppressed inside a single widget instance.

## Pages

Like the web widget 4.0.0, the widgets of one screen form a page: one session id, `printed` and `seen` once per product, one `exit` sent with the first resolved widget (or the last one gone), and `isList` once two resolved widgets were shown together or `listPage` is set. One widget plays at a time across the app.

The page is the screen's `ViewModelStoreOwner` on Android (navigation entry, activity or fragment) and its view controller on iOS (the child of a navigation, tab or split controller). In the wrappers this is coarser: React Native on Android and Flutter on iOS make the whole app one page; Flutter on Android gives each widget its own page.

Scrolling never leaves the page: a widget scrolled away keeps playing. Android pins a widget on screen or listened to in its lazy list (`LocalPinnableContainer`), so leaving the composition while pinned means its list was replaced in place.
