# Sparky Photo Gallery

Shown on the TV as **Sparky Photo Gallery**; the code, package (`com.ashwin.sparkyphotoframe`) and folder keep the photo-frame name.

A private Android TV app that shows slideshows of photos picked from your Google Photos library.
Auth findings: [docs/auth-decision.md](docs/auth-decision.md).

**Status: Milestone 3 (player).** Everything in M2, plus a full-screen slideshow: 10-second photos with a 1-second crossfade, OK to pause, Left/Right for previous/next, Up/Down for the info bar, screen kept on. Shuffle play shuffles once per round; new downloads join at the end of a round. Settings for timing, fit and transitions come in M4.

## Install on the TV (first time)

1. On the Shield, install **Downloader** (by AFTVnews) from the Play Store.
2. Open Downloader and type this address:
   `https://github.com/ashwin-mathias/couch-lab/releases/download/photo-frame-latest/sparky-photo-frame.apk`
3. Press **Go**, then **Install** when Android asks. Allow Downloader to install apps if asked.
4. After that, update from inside the app: **Settings → Check for update**.

## How it's built

- A separate Gradle build in `photo-frame/` (the Sparky IPTV build is untouched).
- GitHub Actions workflow `.github/workflows/photo-frame.yml` builds and signs it with the `PF_*`
  secrets, and publishes every build (from `main` and `photo-frame/**` branches) to the one rolling
  pre-release `photo-frame-latest`, so the app always updates itself. It is never marked "latest", so the Sparky IPTV app and its download link
  never see it.
- Local build (needs the Android SDK): `./gradlew -p photo-frame assembleRelease`

## Code layout

- `data/`: Google sign-in on the phone (`PhoneSignIn`), the encrypted token store, the Picker API,
  the Room database of sets and photos, settings (DataStore), the network allowlist, self-update.
- `domain/`: the library of saved sets and their files (`Library`).
- `ui/`: the screens (Welcome, Sign in, Home, Set detail, Settings, Diagnostics), navigation and the
  shared view model. Theme and building blocks are in `ui/components/`.
- `art/`: Ashwin's icon pack at full size (`frame.png`, `play.png` 512 px store icon, `banner.png`, `portrait.png`).

## Network rule

The app only talks to Google (`*.googleapis.com`, `accounts.google.com`, `*.googleusercontent.com`).
The one approved exception is **Check for update**, which talks to GitHub only. Both lists are in
`src/main/java/com/ashwin/sparkyphotoframe/Net.kt` and are unit-tested.
