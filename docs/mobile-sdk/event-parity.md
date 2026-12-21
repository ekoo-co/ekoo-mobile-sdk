# Mobile Event Parity

## Goal

Keep the native SDK event model aligned with the web widget behavior defined in [README.md](../../README.md).

## Current Status

- Android and iOS both emit visibility, playback, transcript, and error callbacks.
- Android and iOS both send automatic playback milestones for `played-3-seconds`, `played-25`, `played-50`, `played-75`, and `played-100`.
- Remaining parity work is mostly UI and integration hardening, not callback coverage.

## Web To Native Mapping

### Visibility

- Web `visible` JS event
  - Native callback: `visible`
  - Trigger: the widget is resolved (a playable review exists), before any other event of the widget and before the player is ready. Not proof that it is on screen: the `seen` stat is

- Web `hidden` JS event
  - Native callback: `hidden`
  - Reasons:
    - `noMatchingProduct`
    - `experimentDisabled`
    - `noAudios`
    - `invalidProductId` (empty product id: nothing is drawn)
  - A failed load is not `hidden`: it is an `error` event with reason `loadError`, retried after 15 s, then 60 s, then at each reappearance; `visible` follows if a retry succeeds

### Playback

Milestones carry the web stat name: as is in React Native (`'played-25'`), in `statType` on iOS, Android and Flutter (no hyphen in a native name).

- Web stats `played-0`
  - Native callback: `playStarted`

- Web stats `played-3-seconds`
  - Native callback: `playMilestone`
  - Milestone: `played3Seconds`

- Web stats `played-25`
  - Native callback: `playMilestone`
  - Milestone: `played25`

- Web stats `played-50`
  - Native callback: `playMilestone`
  - Milestone: `played50`

- Web stats `played-75`
  - Native callback: `playMilestone`
  - Milestone: `played75`

- Web stats `played-100`
  - Native callback: `playMilestone`
  - Milestone: `played100`

- Native only callbacks:
  - `playPaused`
  - `playStopped`

### Transcript

- Web transcript open interaction
  - Native callback: `transcriptOpened`

- Web transcript close interaction
  - Native callback: `transcriptClosed`

### Errors

- Web console error + hidden reason
  - Native callback: `error`
  - Carries `error` (`EkooSdkError`): `notConfigured`, `invalidProductId`, `invalidBaseUrl`, `network(message)`, `hidden(reason)`, `unsupportedPlatform`, each with its `message`

## Stats Parity Rules

Native SDKs must preserve:
1. the `/ws/stats` envelope shape from `@ekoo/mobile-sdk-contracts`
2. experiment identifiers when present
3. locale and variant attribution
4. review arrays and selected review identifiers

Native SDKs may adapt:
1. device detection source
2. lifecycle trigger source
3. navigation context collection strategy for `exit`

## Review Rule

If a native callback is added without a corresponding stats or web behavior reason, it must be documented here first.
