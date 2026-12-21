# Auth decision (Milestone 0)

Status: **Option A chosen on paper; waiting for the Shield test to confirm.**
Last updated: 2026-12-21.

## The question

How does the TV app get a token for the Google Photos Picker API
(`https://www.googleapis.com/auth/photospicker.mediaitems.readonly`) without the user ever typing a
password into the app?

## What the official docs say (checked 2026-12-21)

| Fact | Source | Result |
|---|---|---|
| Device flow ("TVs and Limited Input devices") only allows a fixed list of scopes | [OAuth 2.0 for TV and Limited-Input Device Applications, "Allowed scopes"](https://developers.google.com/identity/protocols/oauth2/limited-input-device) | The list is `openid`, `email`, `profile`, `drive.appdata`, `drive.file`, `youtube`, `youtube.readonly`. **The Picker scope is not on it.** |
| Android apps get Google API access tokens through `AuthorizationClient` | [Authorize access to Google user data](https://developer.android.com/identity/authorization) | Call `authorize()` with the scopes. If the user hasn't agreed yet, the result carries a `PendingIntent` for Google's consent screen. Later calls return a fresh one-hour access token with no screen, as long as access isn't revoked. The app stores no refresh token. |
| The Android OAuth client is matched by package name + signing-key SHA-1 | Same page, "Set up your Google Cloud Console project" | No client ID is needed in code. The CI key must never change. |
| Picker API endpoints | [Picker REST reference](https://developers.google.com/photos/picker/reference/rest) | Base `https://photospicker.googleapis.com`: `POST /v1/sessions`, `GET /v1/sessions/{id}`, `DELETE /v1/sessions/{id}`, `GET /v1/mediaItems?sessionId=…` |
| Picking on another device | [Photo picking: what users see](https://developers.google.com/photos/picker/guides/picking-experience) | Show `pickerUri` as a QR code and a URL. Don't append `/autoclose` when the user scans a QR code. |
| Downloading picked photos | [List and retrieve media items](https://developers.google.com/photos/picker/guides/media-items) | `baseUrl=w{W}-h{H}` (or `=d`), with an `Authorization: Bearer` header. Base URLs last 60 minutes. |

## Options

**A. Google Identity Services `AuthorizationClient` (Play services)** — preferred by the brief.
- Uses the Google account already on the Shield; Google's own consent screen; Play services refreshes the token.
- Unknown until tested: whether the consent screen renders and works with a D-pad on Android TV, and whether Google allows an unverified app to get this scope this way.

**B. OAuth device flow** — fallback in the brief.
- Ruled out by the docs: the Picker scope isn't in the device flow's allowed list.
- The spike still has a button for it, to confirm on the real device (expected result: Google answers `invalid_scope`).

## Spike (this PR)

The throwaway app has four steps on one screen: sign in with A, sign in with B, pick photos on the
phone, and show the downloaded photos. It shows a log on the right with each result (no tokens or links).

## Result on the Shield

_To fill in after Ashwin's test:_

- Option A consent screen shown and usable with the remote: ☐ yes ☐ no
- Option A token received with the Picker scope: ☐ yes ☐ no
- Option A remembered after the app was closed and reopened: ☐ yes ☐ no
- Option B: Google's answer:
- Picked 3 photos on the iPhone, downloaded and shown on the TV: ☐ yes ☐ no

## Decision

_Pending the Shield result._ If A works, the app uses A only: no refresh token on the device, no
client secret in the APK, and the Tink dependency isn't needed. The TV OAuth client and its two
secrets can then be deleted.
