# Sparky IPTV — Acceptance tests

A build is "done" only when every check below passes on a real **Google TV (TCL, 4K dongle)** and an **NVIDIA Shield**, using a large Xtream account (tens of thousands of channels, 100k+ movies and series). Section R lists bugs we have already shipped and fixed; each one is a regression test.

Tick each box. Note the build number at the top of the run.

---

## A. Install and update
- [ ] A1. Downloader code 6976634 installs the latest release. The app appears as **Sparky IPTV** with the banner on the Google TV home screen.
- [ ] A2. A newer build installs **over** the old one. Login, favourites and history are kept.
- [ ] A3. With a newer GitHub release: the toast "Update available — open Settings to install" appears, Settings shows the highlighted row, and the rail Settings icon shows the accent dot.
- [ ] A4. The first install attempt opens the "install unknown apps" screen. After allowing it and pressing Back, install downloads (showing MB) and opens Android's installer.
- [ ] A6. (2.5.2) An update installs only when the release has `sparky-iptv.apk.sha256`. Remove that file from a test release: no update toast. Edit the file's contents: Install shows "Update failed: The update failed its integrity check…" and nothing installs.
- [ ] A5. Check for updates on the latest build shows "You have the latest version".
- [ ] A7. (2.7.1) After the update, the Google TV home screen (banner and app icon), the nav rail logo, Setup and Loading all show the **black squirrel** on the TV. (The launcher may keep the old picture until the TV home screen refreshes; a restart of the TV clears it.)

## B. Setup
- [ ] B1. A fresh install opens Setup with a QR code and an address. The phone camera opens the form.
- [ ] B2. A wrong password shows an error on the phone with the fields kept. The TV stays on Setup.
- [ ] B3. A URL pasted with `/player_api.php?…` or without `http://` still works.
- [ ] B4. A correct login shows "You're connected" on the phone. The TV starts Loading by itself.
- [ ] B5. The M3U tab works with a valid M3U link (live channels only).
- [ ] B6. Settings → Change login → Back keeps the current login.

## C. Loading and performance
- [ ] C1. The first load shows five steps with MB downloaded and counts. The percentage never sits at 100% while work continues ("Preparing your library").
- [ ] C2. If one section fails (for example, series), the others still load. The step shows failed and the app opens.
- [ ] C3. With Wi-Fi off: "This TV isn't connected to the internet…", with Try again / Change login / Diagnostics.
- [ ] C4. **A second launch reaches Home in under 5 s** on the dongle with a large catalog. Movies and series fill in afterwards ("Loading movies… N%").
- [ ] C5. No crash or app exit at any point during first load or later loads with the largest catalog.
- [ ] C6. With the last refresh more than 24 h ago, opening the app refreshes in the background ("Updating playlist…"). Settings then shows "Updated just now".

## D. Navigation and focus (on every screen)
- [ ] D1. Something is always visibly focused. No key press leaves focus invisible or stuck.
- [ ] D2. The nav rail expands on focus. Every section opens. Back from any section goes to Home; Back twice on Home exits.
- [ ] D3. Nothing is clipped at the screen edges on the TCL TV (safe area).
- [ ] D4. Returning from full screen lands on the channel just watched.

## E. Regions
- [ ] E1. The first successful load with 4+ regions shows "Which regions do you watch?" once only.
- [ ] E2. Choosing US + IN limits Live groups, the Guide, Search and Movies/Series categories. Favourites still show everything.
- [ ] E3. "Show all regions" at the bottom of the group list toggles temporarily. Settings → My regions → Show all regions clears the choice.
- [ ] E4. Channel and group names show without the "US|" prefix. `##### NEWS #####` rows show as headings and are never playable.

## F. Live TV
- [ ] F1. Moving onto a group shows its channels after a short pause, without OK; focus stays on the group (2.7). The counts are right.
- [ ] F2. Each channel row shows the now programme, time left and progress (when the provider has EPG).
- [ ] F3. **The preview plays with sound** about 0.7 s after resting on a channel. It stops when leaving Live TV.
- [ ] F4. OK goes to full screen **without the stream restarting** (handoff).
- [ ] F5. Hold OK on a channel adds it ("Added to Favorites · hold OK again for folders"); hold OK on a favourite opens the menu (2.7). A short OK in full screen pauses (2.5).
- [ ] F6. In full screen: ▲/▼ change channel, skipping dividers and wrapping; CH+/CH− do the same; the info bar shows for 5 s.
- [ ] F7. In full screen, ◀ and Back both return to the previous page, and the preview keeps playing there.
- [ ] F8. ▶ opens Audio & subtitles. Choosing a subtitle language works. Leaving and coming back to that channel restores it.
- [ ] F9. A broken channel tries the other format once, then shows "This channel isn't playing right now."
- [ ] F10. Tiles/List toggle on the Favorites and Recently watched groups. The choice is remembered.

## G. Guide
- [ ] G1. The grid starts at the current half hour and covers 2.5 h. The accent now line is at the right time.
- [ ] G2. Focusing a cell updates the header (title, times, time left, description).
- [ ] G3. The Favorites pill toggles. The Group picker opens on the current group, and choosing one changes the Live TV group too.
- [ ] G4. Rows without EPG are compact and read "no guide information".
- [ ] G5 (2.6). In a region with divider rows (News, Sports, Movies…), hold ▼ from the first row to the last: focus visits every playable row in order, never jumps, and stays at the same time. ▼ on the last row does nothing.
- [ ] G6 (2.6). Hold ▲ back to the top: same, then ▲ on the top row goes to the header pills.
- [ ] G7 (2.6). Group picker: hold ▼ through all groups across several region headings, no jumps; "Show all regions" can be reached and pressed.
- [ ] G8 (2.6). Open a group whose rows still say "Loading…" and leave focus on one: when its guide data arrives, focus stays on that row.
- [ ] G9 (2.6). Move ▶ to a later show, then ▼ several times: focus stays at that later time in each row.
- [ ] G10 (2.6). Diagnostics has no "Guide focus: expected row" warnings after G5–G9.

## F2. Live TV lists (2.6)
- [ ] F2a. In a group with divider rows, hold ▼ through the channel list: every channel in order, headings skipped, no jumps.
- [ ] F2b. Hold ▼ through the Groups column across region headings: no jumps; the channel list follows each group.

## F3. Live TV navigation (2.7)
- [ ] F3a. Hold ▼ through all groups, and pause 2 s on several: **focus never leaves the Groups pane**; the channel pane follows each group.
- [ ] F3b. ▶ and OK on a group enter the channel list at the last-watched channel in that group, otherwise the first. In a group you scrolled earlier, focus lands on a channel on screen.
- [ ] F3c. ◀ from any channel (list) or a first-column tile returns to the selected group.
- [ ] F3d. Back from full screen returns focus to the channel just watched.
- [ ] F3e. OK on a region heading closes it (▸); ▲/▼ then skip its groups; OK opens it again (▾). ▶ opens a closed heading; on an open one ▶ goes to its first group.
- [ ] F3f. Open/closed headings survive leaving Live TV and a restart, and match in the Guide's group picker.
- [ ] F3g. Close the region of the selected group: focus stays on the heading, the heading shows as selected, and the channel pane doesn't change. ◀ from a channel then lands on that heading.

## F4. Favorites order and folders (2.7)
- [ ] F4a. Upgrade from 2.6: favorites appear in the same order as before, nothing lost (Live TV, Home, Favorites page).
- [ ] F4b. Live TV → Favorites: hold OK on the 8th channel → Move → ▲ six times → OK: "Moved … to position 2". The order holds after leaving, after a restart, on Home, on the Favorites page and in the Guide.
- [ ] F4c. Back during Move puts the item back ("Move cancelled"). While moving, no other key does anything.
- [ ] F4d. The menu opens only after OK is released; the release doesn't press a menu row. Remove from favorites removes it (two presses in total).
- [ ] F4e. Favorites page: Move in the list (▲▼), in tiles (◀▶ by one, ▲▼ by a row), and a movie in the poster row (◀▶). Home Favorites row: ◀▶.
- [ ] F4f. Hold OK on a favorite channel → Folders… → New folder… "US News" → Create: it shows under Favorites in Live TV (count 1), in the Guide picker, and as a Home row. Add 2 more channels via Folders…: count 3.
- [ ] F4g. A channel in two folders shows in both; removing it from Favorites removes it from both.
- [ ] F4h. Full screen from a folder: ▲/▼ stay inside the folder, in its order.
- [ ] F4i. Settings → Favorite folders: create, rename ("There's already a folder called …" for a duplicate), Move, and Delete (two presses; channels stay in Favorites). Home rows follow the folder order.
- [ ] F4j. An empty folder has no Home row but shows in Live TV with count 0 and its empty text.
- [ ] F4k. Phone page (Favorite folders QR): create "India News", add channels with the search box, reorder with ↑ ↓, reorder All favorite channels, Save: the TV shows "Favorites updated from your phone" and updates without a restart. A blank or duplicate name shows an error on the phone and changes nothing.

## F5. Backup and restore (2.7) — TCL dongle, iPhone Safari, an Android phone
- [ ] F5a. Settings → Back up settings, scan, all boxes ticked, passphrase twice → Download backup: the file `sparky-backup-YYYY-MM-DD.json` saves (Files on iPhone, Downloads on Android); the TV shows "Backup saved to your phone".
- [ ] F5b. Opened in a text editor, the encrypted file shows no readable password, username or server.
- [ ] F5c. Passphrase checks: under 10 characters (2.8), and two different passphrases, show their errors. Unticking Login hides the passphrase fields, and the file is plain JSON without a login.
- [ ] F5d. Fresh install (uninstall, reinstall) → setup page → **Restore from a backup file** → file + passphrase → Restore: the TV logs in, loads, and opens Home with "Restored · N favorites · settings from …". Favorites (order and folders), regions (and open/closed headings), subtitle style, sleep timer default and track choices are back, with no typing on the TV.
- [ ] F5e. Fresh install with a backup **without** the login: the phone returns to the login form with "Backup ready: …"; after Send to TV everything else is restored.
- [ ] F5f. Wrong passphrase: "Wrong passphrase · 2 tries left", then 1; the third locks the page ("… scan the new QR code").
- [ ] F5g. Existing install, **Add**: favorites merged with no duplicates, folders with the same name merged. **Replace**: favorites and folders match the file exactly.
- [ ] F5h. A backup with a different login asks "This backup uses a different login (…)" and only replaces it after **Restore anyway**.
- [ ] F5i. A favorite whose ID changed but whose name exists is restored by name; a gone one is reported: "41 of 43 favorites restored · 2 not found: …".
- [ ] F5j. A damaged file, a non-Sparky JSON, and a file with `"version": 2` are refused with their messages; nothing changes.
- [ ] F5k. The page stops working after leaving the TV screen, and after 10 minutes. Another device on the Wi-Fi without the key gets 401.

## H. Home, Favorites, Recent
- [ ] H1. Home rows appear in the order Favorites, your folders (2.7), Recently watched, Recently added. Empty rows are hidden. The empty state appears with no data.
- [ ] H2. Home channel tiles play live with sound after 1 s.
- [ ] H3. The Favorites page shows channels (tiles or list) plus movie/series posters, with a live preview pane on the right.
- [ ] H4. The Recently watched page shows the last 12 items newest first. A channel appears after 10 s of watching.

## I. Movies and Series
- [ ] I1. The chips work. Continue watching shows on Recently added after a movie is part-watched.
- [ ] I2. Movie detail shows Resume and Start over when in progress, and favourites toggle.
- [ ] I3. Series detail resumes the last episode. The seasons switch on focus. The episode progress bars are right.
- [ ] I4. Hold OK on any poster toggles the favourite.

## J. Movie and episode player (2.3)
- [ ] J1. The bar shows on start and hides after 5 s. It stays while paused.
- [ ] J2. **With the bar hidden: OK pauses/plays, ◀/▶ jump 10 s, ▲/▼ bring the bar back.** (This was the 2.2 defect.)
- [ ] J3. Holding ▶ accelerates (10 s, then 30 s, then 60 s steps). Rapid presses add up. Seeking never passes the end.
- [ ] J4. ▼ moves to the buttons; ◀/▶ move between them; OK presses; ▲ returns to the timeline.
- [ ] J5. Audio & subtitles opens from its button and from MENU/CC. Back closes the panel, then the bar, then leaves.
- [ ] J6. Picking a subtitle language applies to the **next** movie automatically (the general setting).
- [ ] J7. The Next episode button only appears for series with a next episode. At the end of an episode, the next one starts automatically.
- [ ] J8. Leaving at 20 min and reopening offers Resume at about 20 min. Finishing clears the resume point.
- [ ] J9. Remote media keys (play/pause, rewind, fast forward, next) work.

## J2. Subtitle style (2.4)
- [ ] J2-1. Settings → Subtitle style shows five options and a preview. ◀/▶ change the value; the preview updates at once.
- [ ] J2-2. The default is Medium · White · Drop shadow · Semi-transparent box, and it already applies to existing users after the update.
- [ ] J2-3. Each size, colour, background and edge shows correctly on a playing movie with subtitles on. Raised clearly lifts the text.
- [ ] J2-4. While watching: Audio & subtitles → Subtitle style… changes the live subtitles. Back returns to the track list, then closes the panel.
- [ ] J2-5. Subtitles with their own colours (styled SSA/WebVTT) still use our style.
- [ ] J2-6. The style survives an app restart and Clear watch history. Reset to default restores the defaults.
- [ ] J2-7. Live TV subtitles use the same style.

## J3. Channel switching (2.5)
- [ ] J3-1. ▲▼ in full-screen live updates the info bar instantly. The picture follows in **under 2 s** on the TCL dongle and the Shield (see "Channel switch: average" in Diagnostics).
- [ ] J3-2. Pressing ▲ five times quickly loads only the last channel (the log shows one switch, not five).
- [ ] J3-3. Never more than one stream: with a second device playing on the same account, Sparky waits three times ("Waiting for the provider · try 1 of 3" … 3 of 3), then shows "Your plan allows one stream. Another device may be watching. Press OK to try again." (2.9). It doesn't try the other format.

## J4. Pause, rewind and catch-up (2.5)
- [ ] J4-0. Diagnostics → Test catch-up reports "Catch-up works (…)". If it fails, record the reason here.
- [ ] J4-1. OK on live pauses: the picture freezes, the PAUSED chip shows, and the bar shows with Play, Start of show, Go live, Audio & subtitles.
- [ ] J4-2. On a catch-up channel, resume after 2 minutes continues from the pause moment, not live. The chip shows "BEHIND LIVE 2:0x".
- [ ] J4-3. ◀ rewinds 10 s per press; holding goes faster; ▶ forward. Forward to within 30 s of now goes live.
- [ ] J4-4. Start of show plays from the programme's start. Go live returns to live.
- [ ] J4-5. On a channel without catch-up: pause works, with the hint "Pause · a few seconds only" (2.9). After a long pause, resume goes live with the toast.
- [ ] J4-6. Back always leaves, from any pause or behind-live state. CH± changes channel and starts it live.
- [ ] J4-7. Hold OK still toggles the favourite in every state.
- [ ] J4-8. Guide: ◀ on the first cell of a catch-up channel moves 90 min back, repeatedly, up to 7 days. Replayable cells show ↺; the Now pill returns.
- [ ] J4-9. OK on a ↺ show plays it from its start in the movie player, with seek, pause and Audio & subtitles. No resume point appears on Movies.
- [ ] J4-10. A past show outside catch-up shows the toast "This show can't be replayed".
- [ ] J4-11. The recording's start time is right (the show begins at its start, not hours off). This checks the server time-zone handling.

## J5. About (2.5)
- [ ] J5-1. LinkedIn is gone. The Sparky card shows her photo, the note with "Sparky" in bold, and the two QR codes, all inside the safe area.
- [ ] J5-2. Scanning the Venmo code opens Ashwin's Venmo; scanning the Zelle code opens Zelle for Ashwin's email.

## J6. Sleep timer (2.6)
- [ ] J6a. On live TV, pause (OK), ▼ to the buttons: Sleep is after Audio & subtitles. In a movie, Sleep is after Audio & subtitles too.
- [ ] J6b. Sleep opens "Sleep timer" with focus on 90 min (no timer running). Back closes with no change.
- [ ] J6c. Choose 30 min: toast "Sleep timer: 30 min"; the clock shows "Sleep in 30 min". Reopen: focus is on 30 min with ✓.
- [ ] J6d. At live, ▶ opens Audio & subtitles; its last row "Sleep timer…" shows "Sleep in 29 min" and opens the same panel.
- [ ] J6e. Change channels, and go from live TV to a movie: the timer keeps counting.
- [ ] J6f. With 1 minute left: toast "Sleeping in 1 minute · press any key to keep watching". Press any key: "Sleep timer: 30 min", and the key does nothing else (no pause, no channel change).
- [ ] J6g. Let it run out: playback stops, the player closes to the page it came from, toast "Sleep timer stopped playback". The Live TV preview doesn't restart until a key is pressed. Diagnostics shows "Stream: none" and the log line "Sleep timer: stopped playback after 30 min".
- [ ] J6h. Off cancels: toast "Sleep timer off"; the clock no longer shows "Sleep in".
- [ ] J6i. Set Settings → Sleep timer default to 60: the panel then opens on 60 min.
- [ ] J6j. Start a timer, close the app (Back twice from Home), reopen: no timer runs.

## K. Search and Settings
- [ ] K1. Typing 2+ letters shows channel, movie and series rows. Region filtering applies; favourites are always included.
- [ ] K2. Settings rows all work. Playlist info is correct (status, expiry, counts).
- [ ] K3. Clear watch history removes resume points **and** saved audio/subtitle choices. Favourites and recents stay.
- [ ] K4 (2.6). Settings shows PLAYBACK, LIBRARY, ACCOUNT and APP with single-line rows (value on the right) and fits on screen without scrolling (no update pending). All rows are reachable with ▲/▼ in order, starting on Subtitle style.
- [ ] K5 (2.6). Sleep timer default: ◀ ▶ change 30 / 60 / 90 (no wrap; focus stays on the row); OK steps 30 → 60 → 90 → 30. The value is kept after restarting the app.
- [ ] K6 (2.6). Clear watch history: the first OK shows "Press OK again to clear", which goes back after 3 s; two OKs within 3 s clear with "Watch history cleared".
- [ ] K7 (2.6). Version shows "2.9 (build N)"; OK checks for updates with the usual toasts. With an update pending, the update row is on top and focused first.

## L0. Phone pages and stored login (2.5.2)
- [ ] L0a. Scanning the Setup QR opens "Connect your TV". Typing the IP and port without `?k=…`, or with a wrong key, shows "Scan the QR code on your TV to open this page." (401 since 2.8). Same for the Diagnostics QR.
- [ ] L0b. Leaving Setup and returning gives a new QR; the old link no longer works.
- [ ] L0c. After upgrading from 2.5.1, the login still works with no re-entry. `adb shell run-as com.sparky.iptv cat shared_prefs/sparky.xml` shows `playlist_enc` and no `playlist`, and no readable password.
- [ ] L0d. `adb backup` of the app produces no data (backup disabled).

## W. Windows and Mac (3.1) — ASHWIN-PC (Windows 11) and an Apple-silicon Mac
- [ ] W1. Windows: unzip `sparky-iptv-windows-x64.zip`, run `Sparky IPTV.exe`: the setup screen appears in a 16:9 window. Allow network access if Windows asks.
- [ ] W2. Mac: open the DMG, drag to Applications, Open Anyway once (Privacy & Security): the setup screen appears.
- [ ] W3. Set up with the phone (same Wi-Fi): channels load, Home opens. Restoring a backup made on the TV brings the favorites, folders and settings.
- [ ] W4. Arrows, Enter, Esc, Space, Page Up/Down, M, L work as in SPEC §21.3. Holding Enter on a channel opens the favourite action. Holding an arrow scrolls smoothly.
- [ ] W5. Mouse: hover moves the focus, a click opens, the wheel scrolls.
- [ ] W6. Live TV plays with sound; ▲/▼ switch channels; pause and resume work; a catch-up show plays from the guide.
- [ ] W7. A movie plays, seeks with ◀ ▶, and resumes where you left it; audio and subtitle tracks can be chosen.
- [ ] W8. F11 toggles full screen; resizing the window keeps the layout in proportion.
- [ ] W9. Close and reopen: the login and settings are kept. The settings file is in %LOCALAPPDATA%\Sparky IPTV (Mac: ~/Library/Application Support/Sparky IPTV), and the login in it is not readable text.
- [ ] W10. Diagnostics shows the computer ("Windows 11 · amd64") and the log; the phone log page works.
- [ ] W11. Microsoft Store: `sparky-iptv-windows-x64.msix` uploads to Partner Center without package errors.
- [ ] W12. The GitHub build's desktop smoke test passes (the app starts and libVLC loads).

## P. Providers, copying favorites, audio and picture-in-picture (3.2) — SHIELD, Google TV dongle, ASHWIN-PC
- [ ] P1 Upgrade from 3.1.2: favorites, folders, resume points, regions, subtitle style all still there; Settings → Providers shows one provider ("Watching now"); log "Providers: your login and its data are now provider 1 (…)".
- [ ] P2 Add provider: Setup says "Add a provider"; phone form "Provider name"; after the login the new provider loads with no favorites; then "Copy favorites from …" opens once movies and series have loaded.
- [ ] P3 Copy favorites: the summary counts look right; OK on a suggestion steps through options then Skip; **Copy · add** keeps your order and folders; Replace clears first; toast "Copied N favorites from …"; nothing changes on the old provider.
- [ ] P4 Switch both ways from Providers: each keeps its own favorites, recents and regions; the second switch opens its saved list in a few seconds; playback stopped while switching (log "Providers: switched from A to B").
- [ ] P5 Rename a provider (name rules: empty, over 30, duplicate); Remove an inactive one needs two presses; the active one can't be removed.
- [ ] P6 Server addresses: QR page shows the main address; add a backup; "Saved. The TV uses the new addresses now."
- [ ] P7 Main address wrong, backup right (set the wrong one as main from the phone): Loading switches to the backup by itself (toast "Using your backup server address", log "using backup 1"); Settings shows the backup as the main address now.
- [ ] P8 All addresses wrong: Loading error shows **Edit server**; fixing it from the phone and Try again loads.
- [ ] P9 SHIELD + receiver: a Dolby Digital Plus movie shows "· passthrough" on its audio track and the receiver shows Dolby; a DTS title shows passthrough and DTS on the receiver. Diagnostics lists what HDMI accepts.
- [ ] P10 Google TV dongle: a DTS title plays with sound ("decoded (FFmpeg)"); Diagnostics says "Software decoder (FFmpeg): included".
- [ ] P11 Audio output → Always decode: the receiver shows PCM; back to Automatic restores passthrough on the next title.
- [ ] P12 Audio delay ±: lip sync moves at once and is remembered after a restart (TV and Windows with Bluetooth headphones).
- [ ] P13 Home during live TV → small window, channel keeps playing; open Sparky → full screen without restart; close the window → stream stops (log "PiP: closed"). Same for a movie.
- [ ] P14 Picture-in-picture on Home → Off: Home pauses as before. Audio & subtitles → Picture-in-picture works from the panel.
- [ ] P15 Sleep timer ends playback while in the small window.
- [ ] P16 Windows mini player: P (or the panel's Mini player) shrinks to the bottom right, stays on top, moves and resizes; Enter / P / double-click returns without restarting; Esc stops playback.
- [ ] P17 Startup and channel switch times no worse than 3.1.2 (log).

## L12. Startup, switch timing and log (3.1.1)
- [ ] L12a. Three first-of-the-day starts: "Startup: Home in X s" is 5 s or less each time; movies and series follow a few seconds later.
- [ ] L12b. Switch 20 channels: each line reads "Channel switch: X s (stream … · connect … · first byte … · first frame …)"; any over 4 s shows where the time went. Diagnostics shows "Slow switches (over 4 s): n of last 20".
- [ ] L12c. Live TV preview → full screen on the same channel logs "Channel switch: already playing" and isn't in the average. No switch under 0.3 s is logged.
- [ ] L12d. Two starts on one day: one date line; both starts log "App started" (the second may add "· restored").
- [ ] L12e. Catch-up channel: pause, resume after 5 s → "Resumed live … after 5 s"; pause 20 s, resume → "… (from the recording)"; pause, then ▲ → "Pause ended … (changed channel)".
- [ ] L12f. Diagnostics → Test live formats: the pill shows "Testing… warm-up" first; the log has one "warm-up … (not counted)" line and the averages use 3 tries each.
- [ ] L12g. Sign-in line reads "Signed in · status Active · server offers m3u8 · live format ts".

## L13. Tile previews and server errors (3.1.2)
- [ ] L13a. **SHIELD**: Home → rest on a channel tile in Favorites, then in Recently watched. After about 1 s the picture plays inside the tile (not black), with sound, and stays inside the rounded, enlarged tile.
- [ ] L13b. Same on the Google TV dongle: the tile preview still plays as before.
- [ ] L13c. From a playing tile, OK opens full screen on the same channel without the stream restarting ("Channel switch: already playing"); no long black flash on the way.
- [ ] L13d. Live TV preview pane and full screen on the SHIELD look as before (SurfaceView unchanged).
- [ ] L13e. The log has "Preview in a tile: X s (…)" and "Preview in the preview pane: X s (…)" lines; they don't change Diagnostics' channel switch average.
- [ ] L13f. With an unreachable server name (Change login → server `http://nosuchhost.invalid`, or provider address gone): the loading screen, a movie page ("Couldn't load details: Can't find your provider's server …") and a channel all say the server can't be found and point to Settings → Change login. The log line for a channel ends "· server name not found (host)".

## L11. Shared screens (3.1, no visible change on the TV)
- [ ] L11a. The update installs 3.1 over 3.0 in place; login, favorites, folders and settings kept.
- [ ] L11b. Quick pass of every screen, the player (live, pause, catch-up, a movie with subtitles), the subtitle style preview, and the setup / backup QR codes (they scan).

## L10. Restructure (3.0, no visible change)
- [ ] L10a. The in-app update installs 3.0 over 2.9 **in place** (no uninstall): same login, favorites, folders, resume points, subtitle style, Live format (ts) and regions.
- [ ] L10b. The saved login still opens (it's read through the Keystore exactly as before): Settings → ACCOUNT shows the playlist; channels play.
- [ ] L10c. Quick pass of every screen: Home, Live TV (preview and full screen, pause), Guide (including a past show), Movies, Series, Search, Favorites, Settings, Diagnostics (log on the phone), About (release history shows 3.0).
- [ ] L10d. Back up settings to the phone, then restore it (Add): favorites and folders unchanged. Old backups still restore.
- [ ] L10e. Diagnostics: "App started · Google Chromecast · Android 14" and a date line at start; Test live formats still works.
- [ ] L10f. The GitHub build runs the core tests (`:core:test`) and they pass.

## L9. Connection limit, switching, pauses, update, startup and log (2.9)
- [ ] L9a. Switch channels quickly 20 times (▲ ▲ ▲ …, letting each play): no "too many connections". Diagnostics shows "Connection limit: no hits today".
- [ ] L9b. Play on the Shield, then start a channel on the Chromecast: "Waiting for the provider · try 1 of 3", 2 of 3, 3 of 3 (about 19 s in all), then "Your plan allows one stream. Another device may be watching. Press OK to try again." Stop the Shield, press OK: the channel plays. The log shows each try and the code; the screen never shows "HTTP 458".
- [ ] L9c. Same in a movie: the retries resume at the same position; after the message, OK plays from there and Back leaves.
- [ ] L9d. Changing channel while "Waiting for the provider" cancels the retries (the log shows no further tries for the old channel).
- [ ] L9e. Diagnostics → Test live formats: the pill counts "Testing… 1 of 6" to 6 of 6, then the header shows "Live formats: m3u8 average X s · ts average Y s". If ts was clearly faster: "· Live format set to ts", and Settings → Live format shows "ts".
- [ ] L9f. Settings → Live format: ◀ ▶ and OK cycle Automatic (m3u8) → ts → m3u8. The next channel uses the new format without restarting (Diagnostics: "live format ts (chosen)"). Backup and restore keeps the choice.
- [ ] L9g. Switch 10 channels: Diagnostics "Channel switch: average … (last 10) · stream …" matches the log lines. Going from Live TV's preview to full screen on the same channel adds no 0.2 s entry. A switch that needed a retry is logged "(after a retry)" and isn't in the average.
- [ ] L9h. With the 0.5 s start buffer, watch 30 minutes of live TV and a movie: no more stalls (buffering spinner) than in 2.8.
- [ ] L9i. Channel without catch-up: pause 2 s → resumes where paused. Pause 15 s → back to live within about 4 s of pressing Resume, with the toast "This channel can't pause that long — back to live". The log shows "Pause on N: 15 s, resume failed"; Diagnostics shows the longest pause that worked.
- [ ] L9j. Update: press Install, back out of the installer, wait 15 s, press Install again: the installer opens at once; the log shows one "Downloaded update" line and one "already downloaded".
- [ ] L9k. Cold start with a saved library: Home appears as before (about 5 s or less). The log shows "Startup: Home in X s" and "Startup: movies and series in Y s", with Y only a little more than X (2.8: movies about 2.5 s after Home). Movies, Series and the Recently added row work.
- [ ] L9l. Test build with a debug shortcut writing 10,000 lines (not shipped): app_log.txt never goes above about 256 KB plus 100 lines; Diagnostics opens without a delay and shows "Log file: … KB · … lines".
- [ ] L9m. A message logged 100 times in a loop shows 20 lines, then one "(repeated 80 more times in the last minute)" line.
- [ ] L9n. After midnight, or at app start, the log shows a date line ("— Sun 1 Nov 2026 —") before the next entry.

## L1. Size, speed and phone-page limits (2.8)
- [ ] L1a. The APK on the release page is about 4 MB (11 MB in 2.7). It installs over 2.7.1 with the in-app update.
- [ ] L1b. Full pass of F, F3, F4, G, H, I, J, K and F5 on the TCL dongle and the Shield after the R8 build: every screen opens, video plays, guide, catch-up, search, backup and restore work (R8 must not have removed anything).
- [ ] L1c. Hold ▼ through All channels and through the Guide for 30 s: smooth, no stutter (the login is no longer decrypted per row).
- [ ] L1d. Search: type quickly; the letters keep up, results appear about a quarter second after you stop, and "No matches" doesn't flash while typing.
- [ ] L1e. Text looks the same as 2.7 everywhere, including accented names (Fútbol), superscripts (ᴴᴰ 60fps) and any Cyrillic or Greek names. The app icon, banner, logo and About avatar look the same.
- [ ] L1f. Leave Setup (or Diagnostics) open 11 minutes: a new QR code appears; the old link says the page has expired. Using the page keeps the same code.
- [ ] L1g. Uploading a file over 2 MB on the restore page is refused; nothing changes.
- [ ] L1h. Force a crash (debug build): Diagnostics shows the crash with readable `com.sparky…` lines.

## L. Diagnostics and About
- [ ] L1. The Diagnostics QR opens the log on the phone. Copy everything works. **No password or username appears anywhere in the log.**
- [ ] L2. Diagnostics shows the catch-up line.
- [ ] L3. After a forced crash, the next launch shows the red "closed unexpectedly" box once. Diagnostics shows the last crash.
- [ ] L4. About shows the avatar, name, LinkedIn placeholder, version and release history (LATEST on the first card). The cards scroll with the remote.

## M. Lifecycle
- [ ] M1. Pressing Home on the remote pauses playback; returning resumes it.
- [ ] M2. The app survives being left on full-screen live for 2+ hours without slowing down.

---

## R. Regression tests (bugs we have shipped and fixed)

| # | Version | Bug | Check |
|---|---|---|---|
| R1 | 1.0 | App closed while loading a huge catalog (out of memory from reading whole JSON into memory) | C5 with the largest account; memory in Diagnostics stays well under the maximum |
| R2 | 1.0 | Loading looked stuck at 100% while still parsing | C1 |
| R3 | 1.1 | "Problem parsing the package" when Downloader saved only part of the file (a retry worked) | A1/A4. The in-app installer must only open after the download completes |
| R4 | 2.0 | ~40 s startup from re-parsing JSON every launch | C4 |
| R5 | 2.1 dev | Crash on start: `init {}` ran before properties were initialised | Cold start after clearing data and with saved data |
| R6 | 2.1 | Nav rail overlapped tiles; edges cut off on TV | D3 |
| R7 | 2.1 | Back/◀ from full screen went to the wrong page; preview restarted | F4, F7 |
| R8 | 2.1 | Duplicate provider IDs crashed lazy lists ("key already used") | Lists use stable id keys with `#2` added to repeats (2.6; position-prefixed keys before); scroll every list fully |
| R9 | 2.2 | Build broke: Media3 `C` vs theme `C` ambiguity | Clean build passes; `MediaC` alias used |
| R10 | 2.2 | **VOD controls: after the overlay hid, no remote key brought it back; the gear UI was poor** | J1–J5 |
| R11 | 2.4 | Diagnostics showed "(build 14) (build 14)" | Diagnostics header shows the build once |
| R12 | 2.4 | First refresh logged "last update 498100h ago" | Clear data, set up, open Diagnostics: "Daily refresh: first update" |
| R13 | 2.4 | A second Install press downloaded the update twice | Press Install twice quickly: one "Downloaded update" log line |
| R14 | 2.4 | Cancelled loads (e.g. a detail page closed early) were logged as errors | Open and quickly close several movie details: no ERROR lines |
| R16 | 2.5 | Test catch-up said "not a video stream (65536 bytes)" for real recordings | Test catch-up reports "Catch-up works …" with per-format results |
| R17 | 2.5 | Resuming after a 1-minute pause sat there doing nothing | Pause 1 min on a catch-up channel, resume: it plays from the pause, or within 10 s goes live with a message; the log explains |
| R18 | 2.5 | Copy everything did nothing on the phone (http page) | Copy pastes the full log; Select all works |
| R19 | 2.5.2 | Setup and log pages open to anyone on the Wi-Fi; login in plain text; update not verified | See L0a–L0d and A6 |
| R20 | 2.5 | **TV Guide: scrolling down with ▼, focus sometimes jumped to an unexpected place** (across divider rows, or to rows not yet on screen) | G5–G8, F2a, F2b |
| R21 | 2.6 | **Live TV: scrolling down the Groups pane, focus sometimes jumped to the channel pane** (the channel list took focus 150 ms after each group change) | F3a, F3g |
| R22 | 2.7 | Scrolling could stutter because the saved login was decrypted through the Keystore for every channel row and guide cell | L1c |
| R23 | 2.8 | **FOX NEWS failed with "too many connections" (HTTP 458)** after one 3 s retry; the old channel's kept-alive connection could still count | L9a, L9b |
| R24 | 2.8 | Channel switch average flattered by a 0.2 s same-channel entry and inflated by a 4.9 s retry | L9g |
| R25 | 2.8 | A failed resume after a pause without catch-up waited 10 s before going live | L9i |
| R26 | 2.8 | The update downloaded twice when Install was pressed again 11 s later | L9j |
| R27 | 2.8 | The log file was trimmed only at app start, so it could grow without limit while the app stayed open for days | L9l |
| R28 | 3.1 | Channel switches of 0.1–0.3 s were logged (a frame from the old stream), and the real switch went unlogged | L12c |
| R29 | 3.1 | No "App started" when Android reopened the app in the same process; a date line on every start | L12d |
| R30 | 3.1 | Resumes after a catch-up pause were not always logged | L12e |
| R31 | 2.9 | Format test favoured ts: the first (m3u8) try paid one-off setup costs | L12f |
| R32 | 3.1 | "Decoder init failed" on NEWSMAX (4 Nov, once) ended playback with no retry | Hard to reproduce; the log shows "decoder didn't start … retrying" if it happens again |
| R33 | 2.1 | Home tile preview black with sound on the SHIELD (Android 11); fine on the Google TV dongle (6 Dec) | L13a, L13b |
| R34 | 2.5 | Provider address gone: "UnknownHostException" in the log and "Loading details…" for ever on the movie page (6 Dec) | L13f |
| R35 | 3.1.2 | A changed provider address left no way to recover but re-entering the whole login (6 Dec) | P7, P8 |
| R15 | 2.4 | Vague "This channel isn't playing right now." with no reason | Play on 2 devices: the message names the code (509) and the fix |
