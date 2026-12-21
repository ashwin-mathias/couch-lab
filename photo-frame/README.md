# Sparky Photo Frame

A private Android TV app that shows slideshows of photos picked from your Google Photos library.
See `/mnt/project-files/PHOTO_FRAME_BRIEF.md` in the project for the full brief.

**Status: Milestone 0 (sign-in and Picker spike).** The code here is a throwaway test app.

## Install on the TV (first time)

1. On the Shield, install **Downloader** (by AFTVnews) from the Play Store.
2. Open Downloader and type this address:
   `https://github.com/ashwin-mathias/couch-lab/releases/download/photo-frame-latest/sparky-photo-frame.apk`
3. Press **Go**, then **Install** when Android asks. Allow Downloader to install apps if asked.
4. After that, update from inside the app with **Check for update**.

## How it's built

- A separate Gradle build in `photo-frame/` (the Sparky IPTV build is untouched).
- GitHub Actions workflow `.github/workflows/photo-frame.yml` builds and signs it with the `PF_*`
  secrets, and publishes a pre-release tagged `photo-frame-latest`. That release is never marked
  "latest", so the Sparky IPTV app and its download link never see it.
- Local build (needs the Android SDK): `./gradlew -p photo-frame assembleRelease`

## Network rule

The app only talks to Google (`*.googleapis.com`, `accounts.google.com`, `*.googleusercontent.com`).
The one approved exception is **Check for update**, which talks to GitHub only. Both lists are in
`src/main/java/com/ashwin/sparkyphotoframe/Net.kt` and are unit-tested.
