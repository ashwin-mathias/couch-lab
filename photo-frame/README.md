# Sparky Photo Frame

A private Android TV app that shows slideshows of photos picked from your Google Photos library.
Auth findings: [docs/auth-decision.md](docs/auth-decision.md).

**Status: Milestone 1 (app skeleton).** Sign-in, Home, Settings and sign-out work. Picking photos into slideshows comes in M2, the player in M3.

## Install on the TV (first time)

1. On the Shield, install **Downloader** (by AFTVnews) from the Play Store.
2. Open Downloader and type this address:
   `https://github.com/ashwin-mathias/couch-lab/releases/download/photo-frame-latest/sparky-photo-frame.apk`
3. Press **Go**, then **Install** when Android asks. Allow Downloader to install apps if asked.
4. After that, update from inside the app: **Settings → Check for update**.

Test builds from work-in-progress branches use a separate link, so they never reach the main install by accident:
`https://github.com/ashwin-mathias/couch-lab/releases/download/photo-frame-test/sparky-photo-frame.apk`
A test build updates itself from the test link; reinstall from the main link to go back.

## How it's built

- A separate Gradle build in `photo-frame/` (the Sparky IPTV build is untouched).
- GitHub Actions workflow `.github/workflows/photo-frame.yml` builds and signs it with the `PF_*`
  secrets, and publishes a pre-release: `photo-frame-latest` from `main`, `photo-frame-test` from
  any other branch. Neither is ever marked "latest", so the Sparky IPTV app and its download link
  never see them.
- Local build (needs the Android SDK): `./gradlew -p photo-frame assembleRelease`

## Code layout

- `data/`: Google sign-in on the phone (`PhoneSignIn`), the encrypted token store, the Picker API,
  the Room database of sets and photos, settings (DataStore), the network allowlist, self-update.
- `domain/`: the library of saved sets and their files (`Library`).
- `ui/`: the screens (Welcome, Sign in, Home, Set detail, Settings, Diagnostics), navigation and the
  shared view model. Theme and building blocks are in `ui/components/`.
- `art/`: the icon's source drawing (`icon.svg`) and the full-size banner.

## Network rule

The app only talks to Google (`*.googleapis.com`, `accounts.google.com`, `*.googleusercontent.com`).
The one approved exception is **Check for update**, which talks to GitHub only. Both lists are in
`src/main/java/com/ashwin/sparkyphotoframe/Net.kt` and are unit-tested.
