# Auth decision (Milestone 0)

Status: **Option C (sign in on the phone) works on the Google TV dongle. Options A, A2 and B are blocked by Google. Shield test deferred.**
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

## Results on the device

### Google TV 4K dongle, build 3 (2026-12-21)

- **Option A:** Google's sign-in screen opened on the TV, with the TV's account, and worked with the
  remote. Google then blocked it: *"Access blocked: Sparky Photo Frame's request is invalid. Error 400:
  invalid_request."* Error details: *"This OAuth client is not permitted to request the following
  scopes: [https://www.googleapis.com/auth/photospicker.mediaitems.readonly]. flowName=GeneralOAuthFlow"*.
  The app got `ApiException 16` (cancelled) when the screen closed.
  - So the **Android** OAuth client type is refused for the Picker scope. Google's Picker docs don't
    say which client types are allowed; this is the observed behaviour.
- **Option B:** `invalid_scope: Invalid device flow scope`, as the docs say. Ruled out.

### Option A2, Google TV dongle, build 5 (2026-12-21)

Same Play services sign-in, naming a **Web application** client with `requestOfflineAccess(webClientId)`.
Result: **the same error** ("This OAuth client is not permitted to request … photospicker.mediaitems.readonly",
flowName=GeneralOAuthFlow). So Google refuses the Picker scope in the on-device Play services flow
whichever client is named.

### Browser sign-in on the iPhone (manual, 2026-12-21)

Google's normal web sign-in URL (`accounts.google.com/o/oauth2/v2/auth`), Web client,
`redirect_uri=http://localhost`, Picker scope, opened in Safari: **consent screen shown and accepted
(pass).** The Picker scope is allowed for a Web client in a browser.

### Option C: sign in on the phone (build 6)

1. The TV opens a one-shot listener on the home network (port 8787) and shows a QR code for Google's
   web sign-in: Web client, `access_type=offline`, PKCE (S256), and `state = <tv-ip>:8787~<random>`.
2. Google sends the phone to `https://ashwin-mathias.github.io/couch-lab/signin.html` (source:
   `photo-frame/pages/signin.html`). The page forwards the phone to `http://<tv-ip>:8787/cb` with the
   code, only if the address is a private home-network address.
3. The TV checks the random value, swaps the code for tokens at `oauth2.googleapis.com` (with the PKCE
   verifier, which never leaves the TV), and stores the refresh token encrypted with an AES-GCM key in
   the Android Keystore. Sign out revokes the token at Google and deletes it and the photos.

Setup it needs: GitHub Pages serving the `gh-pages` branch, and the helper page's address saved as an
authorized redirect URI on the **Web** client. `PF_OAUTH_CLIENT_ID_WEB` must hold that Web client's ID
(build 6 got `redirect_uri_mismatch` until it did; the log's first line shows the ID's last 8 characters).

Trade-offs: the Web client secret ships in the APK (Google treats installed-app secrets as not secret;
PKCE means a stolen code alone is useless). The TV still talks only to Google; the helper page is only
visited by the phone.

### Option C, Google TV dongle, build 10 (2026-12-21)

- Sign-in on the iPhone: **works.** Refresh token stored (encrypted), Picker scope granted.
  (Builds 6–9 first hit `redirect_uri_mismatch` for about 25 minutes after the redirect address was
  saved; with nothing changed it then worked, most likely Google's delay in applying it. Build 6 also
  had a bug where Back kept the listener open, fixed in build 7.)
- Picked photos on the iPhone, downloaded and shown on the TV: **works.**
- Remembered after Force stop and reopen, and picking again with a refreshed token: **works.**

### Shield

_Skipped for now at Ashwin's request (2026-12-21); test before M5._

## Decision

**Option C**, confirmed on the Google TV dongle (Shield deferred). The app uses C only: Play services auth and the
TV OAuth client (and its two secrets) are no longer needed and can be deleted. Ashwin approved
building C on 2026-12-21.
