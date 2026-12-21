# Sparky Photo Gallery

Shown on the TV as **Sparky Photo Gallery**; the code, package (`com.ashwin.sparkyphotoframe`) and folder keep the photo-frame name.

A private Android TV app that shows slideshows of photos picked from your Google Photos library.
Auth findings: [docs/auth-decision.md](docs/auth-decision.md).

**Status: Release 2 in progress (screensaver, clock and photo-date overlays).** Release 1 (M1 to M5) is done and tested on the Google TV dongle and the Shield.

## Set up on a new TV

You need: the TV (Google TV or Shield) and an iPhone on the same Wi-Fi, and your Google account.

1. **Install Downloader.** On the TV, open the Play Store and install **Downloader** (by AFTVnews).
2. **Install the app.** In Downloader, type this address (or the short code **5426430**), press **Go**,
   then **Install**. Allow Downloader to install apps if Android asks.
   `https://github.com/ashwin-mathias/couch-lab/releases/download/photo-frame-latest/sparky-photo-frame.apk`
3. **Open Sparky Photo Gallery** from the apps row and choose **Sign in with Google**.
4. **Scan the QR code with the iPhone camera,** sign in to Google and allow access to the photos you pick.
   The TV moves on by itself. (The phone must be on the same Wi-Fi.)
5. **Make a slideshow:** on Home choose **New slideshow**, scan the new QR code, pick photos in Google Photos
   (for a whole album: Albums, open it, Select all), and tap **Done**. The TV downloads them in the background.
6. **Play it:** open the slideshow and choose **Play** or **Shuffle play**.
7. You can delete Downloader afterwards. Updates come from **Settings (gear) → Check for update**.

## Using it

| On the remote | In a slideshow |
| --- | --- |
| OK / Play-Pause | Pause or resume |
| Left / Right (Previous / Next) | Previous or next photo |
| Up / Down (Info) | Show the info bar (name, photo number, date) |
| Back | Leave the slideshow |

**Settings (gear on Home):** time per photo (5 s to 1 min, default 10 s), photo size (fit or fill),
transition (crossfade, slow crossfade, none), always shuffle, storage limit (1, 2, 4 or 8 GB; the TV
asks which slideshows to delete when it's full and never deletes on its own), delete all slideshows,
check for update, diagnostics, sign out.

**Your photos stay private:** they are copied only to this TV's app storage, and the app only talks
to Google (plus GitHub for updates).

## Use it as the TV screensaver

The app includes a screensaver. In **Settings (gear)** choose what it plays (**Screensaver plays**:
all slideshows shuffled, or one slideshow) and whether to **Show clock** / **Show photo date**.
Any button on the remote ends the screensaver.

**Shield:** Settings (gear) → **Turn on the screensaver** opens the Shield's menu (or go to
Settings → Device Preferences → Screen saver), choose **Sparky Photo Gallery**.

**Google TV (dongle, Chromecast with Google TV, Google TV Streamer):** Google hides the
screensaver menu, so it takes one command from a computer, once:

1. On the TV: Settings → System → About → press **Android TV OS build** 7 times ("You are a developer").
   Then Settings → System → Developer options → turn on **USB debugging** (and **Network debugging** if listed).
   Note the TV's IP address (Settings → Network & Internet → your Wi-Fi).
2. On the Mac: install the tools once with `brew install android-platform-tools`, then run
   (replace the address with the TV's):
   ```
   adb connect 192.168.1.50
   adb shell settings put secure screensaver_components com.ashwin.sparkyphotoframe/.ui.FrameDream
   ```
   The TV asks to **Allow USB debugging** the first time: choose Allow.
3. Optional, start after 10 minutes idle: `adb shell settings put system screen_off_timeout 600000`
4. To go back to Google's screensaver:
   `adb shell settings put secure screensaver_components com.google.android.apps.tv.dreamx/.service.Backdrop`

The setting survives app updates. You can turn USB debugging off again afterwards.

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
- `domain/`: the library of saved sets and their files (`Library`) and the resumable downloader (`DownloadWorker`).
- `ui/`: the screens (Welcome, Sign in, Home, Pick, Make room, Set detail, Rename, Player, Settings, Diagnostics), navigation and the
  shared view model. Theme and building blocks are in `ui/components/`.
- `art/`: Ashwin's icon pack at full size (`frame.png`, `play.png` 512 px store icon, `banner.png`, `portrait.png`).

## Network rule

The app only talks to Google (`*.googleapis.com`, `accounts.google.com`, `*.googleusercontent.com`).
The one approved exception is **Check for update**, which talks to GitHub only. Both lists are in
`src/main/java/com/ashwin/sparkyphotoframe/data/Net.kt` and are unit-tested.
