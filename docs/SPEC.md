# Sparky IPTV — Product specification

Version described: **3.2** (December 2026). 3.1 adds the Windows and Mac app (§21); 3.1.1 tunes startup, channel switch timing and the log; 3.1.2 fixes Home tile previews on Android 11 and explains a provider address that no longer works; 3.2 adds saved providers with backup server addresses, copying favorites between providers, audio output (passthrough, software decoding, audio delay) and picture-in-picture / the mini player (§22). This file says **what the app does**. How it looks is in [DESIGN.md](DESIGN.md), how it's built in [ARCHITECTURE.md](ARCHITECTURE.md), and how to prove it works in [ACCEPTANCE.md](ACCEPTANCE.md).

Words used: in quoted on-screen text, `␣` marks a space that must be kept (hint lines use three spaces around each `·`; meta lines join with `   ·   `). **must** = required; **should** = strong default. "OK" = the remote's centre button. ◀ ▶ ▲ ▼ = D-pad. "Hold OK" = press longer than 600 ms.

---

## 1. Purpose and users

- A calm, minimal IPTV player for **Android TV / Google TV**, in the spirit of TiviMate.
- Used by one household on a **Google TV 4K dongle (TCL TV)** and an **NVIDIA Shield TV**, controlled only with a TV remote.
- Content comes from the user's provider (Primestelly) through an **Xtream Codes login** (server URL, username, password). Plain **M3U links** also work for live TV.
- App name on the TV: **Sparky IPTV**. Package `com.sparky.iptv`. Project/repo name: Couch Lab (`ashwin-mathias/couch-lab`).

## 2. Principles

1. **Remote first.** Every screen works with D-pad, OK and Back. Something is always focused. Focus is never lost or trapped.
2. **Fast.** After the first load, Home appears within a few seconds, even with hundreds of thousands of titles.
3. **Never crash on big catalogs.** Large lists stream from disk; memory stays low.
4. **Quiet design.** Dark, warm neutrals, one accent colour, no clutter. Focus is shown by a light fill with dark text.
5. **Private.** The login is stored only on the TV and sent only to the provider. Passwords never appear in logs.
6. **Plain language.** All text in the app is short and friendly ("Couldn't reach your provider"), never technical.

## 3. App flow

```
First launch ──► Setup (QR) ──► Loading ──► [Regions prompt, once] ──► Home
Later launches ──────────────► Loading (saved copy, seconds) ──────────► Home
```

- Navigation is a **stack** of screens: Setup, Loading, Home, About, Diagnostics, Regions, Movie detail, Series detail, Player. Back pops the stack.
- **Home** holds a left **nav rail** and a content area that switches between sections: Home, Live TV, TV Guide, Favorites, Recently watched, Movies, Series, Search, and Settings (pinned at the bottom).
- On Home with a section other than Home selected, Back returns to the Home section. On the Home section, Back shows the toast "Press back again to exit"; a second Back within 2 s closes the app.

## 4. Setup from the phone

- The Setup screen shows a **QR code** for `http://<TV-IP>:<port>/?k=<key>`, with the hint "Scan with your phone's camera while on this Wi-Fi". The port is the first free one from 8080–8090. The key is 128 random bits, new each time the screen opens.
- Any request without the right `k` gets HTTP **401** "Scan the QR code on your TV to open this page." (403 before 2.8). The form posts to `/save?k=<key>`. (2.5.2)
- **The key expires after 10 minutes without use (2.8)**; the Setup screen then shows a new QR code by itself (checked every 20 s, never while a login is being checked). The old link answers 403 "This page has expired…".
- Scanning opens a phone web page (served by the TV) titled **"Connect your TV"**, with two tabs:
  - **Login**: Playlist name (default "Home"), Server URL, Username, Password (with a Show/Hide toggle).
  - **M3U link**: Playlist name, playlist link.
- **Send to TV** checks the login on the TV:
  - Xtream: calls `player_api.php`; requires `user_info.auth == 1` and status Active. It picks the live format: `m3u8` if allowed (or if no list is given), otherwise `ts`, otherwise the first one listed.
  - M3U: the first 4 KB must contain `#EXTM3U` or `#EXTINF`.
  - On failure, the page shows the form again with the error and the values kept.
  - On success, the phone shows "You're connected". The TV saves the login, clears saved data, and starts Loading. The server stops 3 s later.
- The URL is normalised: `http://` is added if missing, the trailing `/` is removed, and anything from `/player_api.php`, `/get.php` or `/panel_api.php` onward is cut off.
- The TV footer shows "Waiting for your phone…" (green dot), or "Checking your login…" (accent dot) while checking.
  - If a login already exists: "Press Back to keep your current login", and Back returns.
  - Otherwise: "Your login stays on your home network".
- With no Wi-Fi, the QR box shows "No Wi-Fi" and the text "Connect this TV to Wi-Fi to continue".
- **Settings → Change login** opens the same screen.
- **Restore from a backup file (2.7)**: a link under the form opens `/restore?k=<key>` (§14.3). With a login in the backup, the TV logs in with it, applies everything and starts Loading. Without one, the phone returns to the form with the note "Backup ready: 43 favorites and your settings. Enter your login to finish."; after Send to TV the backup is applied before Loading.

## 5. Loading

### 5.1 First load (no saved copy)
- Steps shown, each with a status (pending, active, done, failed) and a detail:
  1. Connecting to your provider → "Signing in…" → the account status.
  2. Live TV → "Downloading · 12.3 MB" → "Reading 12.3 MB…" → "4,321 channels".
  3. Movies → … → "N movies".
  4. Series → … → "N series".
  5. Preparing your library → "Organizing…" → "N items".
- For M3U there are two steps: "Connecting to your playlist", then "Channels".
- Each section downloads on its own. **A failed section keeps last time's copy** and the others continue. Only if every section fails does loading stop with an error.
- The progress percentage counts finished steps fully and the active step as half, animated over 600 ms. An "m:ss elapsed" timer runs. The bar has a moving sheen while running.
- The left side shows the logo, "Loading your channels", the line "The first load can take a minute for large playlists. Next time the app opens instantly.", and an internet status line ("Connected to the internet · <IP>" or "No internet connection").
- **On error**: the title becomes "Couldn't load your playlist" and the message is shown. The percentage reads "Stopped" and the bar turns accent. Buttons: **Try again** (focused), **Change login**, **Diagnostics**.
  - Not online → "This TV isn't connected to the internet. Check Wi-Fi and try again."
  - Out of memory → "Your provider's catalog was too large to load on this device."
- If the app crashed last time, a red box appears: "The app closed unexpectedly last time" with a 2-line summary. It shows once per crash.

### 5.2 Later loads (saved copy)
- One step, "Opening your saved channels", with a percentage read from the saved file.
- **Live channels load first and Home opens immediately.** Movies and series load in the background. While they load, Movies, Series and Home's "Recently added" row show "Loading movies… Movies 40%".
  - (2.9) The saved files are read with a faster reader (same file format). 2.9 also read movies and series at the same time as the channels; (3.1.1) they are read **after the channels again**, because reading both at once kept Home above 5 s on most first starts of the day on the Chromecast.
  - The log records "Startup: Home in 3.2 s" and "Startup: movies and series in 4.1 s", timed from the start of loading.
- If a fresh download finished meanwhile, the background load must not overwrite it.
- After opening, the app checks for an app update, shows the Regions prompt if it's due, and runs the daily refresh if due.

### 5.3 Daily refresh
- If the last refresh was more than 24 h ago, the playlist re-downloads silently in the background when Home opens or the app returns to the foreground.
- The Home header and preview panes show "Updating playlist…" / "Updating…" while it runs.
- **Settings → Update playlist now** does the same, with a toast "Playlist updated" or "Couldn't update: <reason>".
- One-off: if catch-up info has never been read (`catchupScanned` is false) and the login is Xtream, a refresh runs once.

## 6. Regions

- Providers prefix names with regions: `US| ABC NEWS`, `UK: …`, `IN | …`. The region code is 1–6 letters, digits, `+` or `-`, optionally followed by a second word, then `|`, `│` or `┃`. Codes map to friendly labels (US → United States, IN → India, EX-YU → Ex-Yugoslavia, 4K → 4K / UHD, and so on; see `Names.kt`). Unknown codes show as-is. No prefix → **Other channels**.
- The channel and group name shown is the name **without** the prefix. Event prefixes (`Live |`, `Next |`, `Soon |`, `Now |`) are not regions; they become badges (§7.4).
- **Regions screen**:
  - Title "Which regions do you watch?" (first run) or "My regions".
  - Text: "Only these regions appear in Live TV, the guide, search and movies. Favorites always show. You can change this anytime in Settings."
  - The top right shows "N selected" (or "Showing all regions") and the channel count.
  - Buttons: **Done** (focused) and **Show all regions** (clears the choice).
  - A 4-column grid of region cards: a checkbox, the label, and "US · 1,234 channels". OK toggles.
- **First-run prompt**: shown once after the first successful load, only if there are 4 or more regions.
- **Effect**: with regions chosen, Live TV, the Guide, Search, and Movies/Series categories and "All" lists show only those regions. Favorites always show. Movies and series whose category has no region prefix always show.
- At the bottom of the group list, **Show all regions / Show only my regions** temporarily overrides the filter. It isn't saved.
- If the selected live group's region is turned off, the group falls back to All channels.

## 7. Live TV

### 7.1 Layout
Three columns: **Groups** (270) | **Channels** (470) | **Preview pane** (the rest).

### 7.2 Group list
- Order: **Favorites**, then your **favorites folders** (indented, with counts, 2.7), **Recently watched**, **All channels** (labelled "All my channels" when regions are filtered), then each visible region as a heading (label + channel count) followed by its groups (cleaned names + counts). Your chosen regions come first, then the rest by size. Groups with 0 channels are hidden.
- **Focus stays in the Groups pane (2.7).** Moving onto a group shows its channels once the remote settles (**300 ms** without a key), but focus does not move. Before 2.7 the channel list pulled focus 150 ms after each group change, so pausing on a group jumped focus to the channel pane.
- **▶ or OK on a group** enters the channel list on the last-watched channel in that group, otherwise the first (or the first one on screen).
- ▲ / ▼ move row by row through headings, groups and the "Show all regions" action. The list scrolls first, then focus moves. ◀ goes to the nav rail.
- **Collapsible region headings (2.7)**: `▾ UNITED STATES   8,666` when open, `▸` when closed.
  - **OK** opens or closes the heading. **▶** opens a closed heading; on an open heading it moves to its first group.
  - A closed region is one row; ▲ / ▼ skip its groups.
  - Open / closed is remembered (`regions_closed`), also after a restart, and is shared with the Guide's group picker. All regions start open.
  - If the selected group is inside a closed region, its heading shows as selected.
  - Favorites, its folders, Recently watched and All channels don't fold.
- On first launch, the selected group is Favorites if any live favorites exist, otherwise All channels.

### 7.3 Channel list
- Each row (64 high): number, logo (or monogram), name, a ♥ if it's a favourite, "42m left", the current programme title, and a progress bar.
- **Divider rows** from the provider (e.g. `##### NEWS #####`, made of 2+ `# = * ~ • ★` at both ends) show as small headings with lines. They are never playable and are skipped when changing channel in full screen.
- Opening Live TV, or Back from full screen, focuses the **last watched channel** if it's in the list, otherwise the first channel. Changing group never moves focus here by itself (§7.2).
- **◀** on a channel (or on a tile in the first column) returns to the selected group in the Groups pane (its heading if the region is closed).
- ▲ / ▼ move to the next / previous **channel**, skipping divider headings, and never jump elsewhere (2.6). The list scrolls first so about 2 rows stay visible beyond the focused one, then focus moves. ▼ on the last channel does nothing; ▲ on the first goes up to the header.
- **OK** plays full screen. **Hold OK** on a channel that isn't a favourite adds it ("Added to Favorites · hold OK again for folders"). Hold OK on a favourite opens the **favourite menu** (§18.1). In Favorites and in a folder the menu offers **Move**.
- In Favorites and folders the channels are in **your order** (§18.1); full-screen ▲ / ▼ follow it.
- For Favorites, folders and Recently watched, a **Tiles / List** toggle appears in the header (default: list for Favorites, tiles for Recently watched; remembered per group). Other groups show the hint "Hold OK to ♥".
- Empty texts:
  - Favorites: "No favorites yet. Hold OK on any channel to add it here."
  - A folder: "No channels in this folder yet. Hold OK on a favorite channel and choose Folders…"
  - Recently watched: "Channels you watch will appear here."
  - Other groups: "No channels in this group."

### 7.4 Event badges
- Names like `Live | Lakers vs Suns` show a small badge (**LIVE** in accent; NEXT, SOON and NOW in grey) followed by the event title.

### 7.5 Preview pane
- Shows the clock, then a 16:9 video box with a "● LIVE" pill.
  - When a channel is focused, it **plays that channel with sound** after the focus has rested **700 ms**.
  - With nothing focused, it shows the label "LIVE PREVIEW".
- Below the video: "Now · 7:00 – 8:00 PM", the title (24 Bold, 2 lines), a progress bar, and a description (3 lines). Without guide data: "No guide information for this channel."
- At the bottom: "Next · 8:00 PM" with the next title, and the hint "OK to watch".
- Leaving the page stops the preview, **unless** full screen is taking over the same stream (handoff, so playback doesn't restart).

### 7.6 Full-screen live player
| Key | Action |
|---|---|
At live (the normal case):

| Key | Action |
|---|---|
| ▲ / CH+ | Next channel (wraps) |
| ▼ / CH− | Previous channel (wraps) |
| LAST_CHANNEL | Jump to the previous channel |
| ◀ or Back | Return to the page you came from (Live, Favorites or Recent keep the preview playing) |
| ▶, MENU, CAPTIONS | Open the Audio & subtitles panel |
| OK (short), PLAY_PAUSE, PAUSE | **Pause** (2.5; before 2.5 a short OK did nothing) |
| REWIND | Rewind into the recording (catch-up channels) |
| Hold OK | Toggle favourite |

Paused or behind live (§7.7):

| Key | Action |
|---|---|
| OK (short), PLAY_PAUSE | Play / pause (on the buttons row: press the button) |
| ◀ / ▶ | Rewind / forward 10 s on catch-up channels; holding speeds up (30 s after 6 repeats, 60 s after 20). Moving forward to within 30 s of now goes live. On the buttons row: move between buttons |
| ▼ / ▲ | Show the bar; move between the timeline and the buttons rows (they do **not** change channel here) |
| CH+ / CH− / LAST_CHANNEL | Change channel (drops the recording; the new channel starts live) |
| MENU, CAPTIONS | Audio & subtitles |
| Back | **Always leaves** (after closing the panel) |
| Hold OK | Toggle favourite |

- Buttons row: **Play/Pause, Start of show** (catch-up channels with guide data), **Go live, Audio & subtitles, Sleep** (2.6, §12.4).
- The info bar appears for 5 s on start and on channel change:
  - Logo, number, name, ♥, "N of M".
  - The programme title (24 Bold) with start and end times and a progress bar.
  - On catch-up channels, a small "CATCH-UP 7D" tag after the name.
  - "Next · time title" and the hint "▲▼ Channel␣␣␣·␣␣␣OK Pause␣␣␣·␣␣␣◀ Back␣␣␣·␣␣␣▶ Audio & subtitles␣␣␣·␣␣␣Hold OK ♥".
  - The clock, top right.
- A channel counts as **recently watched after 10 s**. The last channel is remembered.
- **Channel switching (2.5)**: one stream at a time, always. The account allows **1 connection**, so neighbouring channels are never preloaded.
  - The info bar updates the moment ▲/▼ is pressed. The stream starts only once no channel key has been pressed for **300 ms**, so scrolling past channels opens no streams.
  - The player starts after about **0.5 s** of buffered video (2.9; was 1 s), and 2 s after a stall.
  - (2.9) **The old stream is closed fully before the next one opens**: the player stops, and idle kept-open connections to the provider are closed, so the provider doesn't count the old channel as still watching.
  - Each switch's time, from key press to first picture, is logged, and Diagnostics shows the average of the last 10. The target is under 2 s.
  - (2.9) **Honest timing**: a return to the channel already playing isn't timed (no stream opened). The time after the 300 ms settle wait is shown separately as "stream". A switch that needed a retry or the other format is kept out of the average.
  - (3.1.1) Only the **new** stream's first picture ends the timing (a frame from the old stream during the settle wait used to log 0.1 s switches). A return to the channel already playing logs "Channel switch: already playing".
  - (3.1.1) The log line splits the stream part where the player can tell (Google TV): "Channel switch: 4.6 s (stream 4.3 s · connect 0.2 · first byte 3.6 · first frame 0.5 · retries 1)". *connect* = opening the link to a connection being ready; *first byte* = to the provider's first answer; *first frame* = to the first picture. "retries N" appears only when there were retries. The desktop logs the stream part without the split.
  - (3.1.2) **Previews are logged too**, kept out of the switch average: "Preview in a tile: 1.9 s (connect 0.0 · first byte 0.6 · first frame 1.3)" or "Preview in the preview pane: …", timed from when the preview starts playing (after the 0.7 s / 1 s focus wait) to its first picture.
  - The switch average and "Slow switches" live in memory: they start empty after every app start, so Diagnostics shows them only once a channel has been switched in full screen since then.
- **Decoder didn't start** (3.1.1): on `DECODER_INIT_FAILED` the player is stopped (which frees the video decoder) and the channel is opened once more after 300 ms; the log shows "Channel N: decoder didn't start (…); retrying in 0.3 s". A second failure shows the usual error.
- **Live format** (2.9): links use the format from Settings → Playback → Live format (§14). Automatic uses what the provider reports at login.
- **Too many connections** (2.9, HTTP 429/458/509): see §7.9.
- **Playback fallback**: if a stream fails, try once with the other extension (`.m3u8` ↔ `.ts`). Skip this for login or connection-limit errors (HTTP 401, 403, 429, 458, 509), where it can't help. If it still fails, show the clear error message (§7.8) in the info bar.
- **Audio & subtitles panel** (right side, 380 wide):
  - Audio tracks are listed if there is more than one. With one track: "English · Stereo (only track)".
  - Subtitles: "Off", then the tracks. With none: "This channel has no subtitles."
  - The note reads "Remembered for this channel.␣␣Back to close." (two spaces)
  - The choice is saved **per channel** by language and re-applied whenever that channel's tracks load.
  - Only the **200 most recently changed channels** are kept.
  - The last row is **Subtitle style…** with the current style summary below it. It opens the style options inside the same panel (§14.1); Back returns to the track list.
  - Below it, **Sleep timer…** (2.6) with "Off" or "Sleep in 42 min" below it. It opens the sleep timer panel (§12.4), so the timer can be set at live without pausing first.

### 7.7 Pause, rewind and catch-up (2.5)
- The provider keeps recordings of **2,347 channels for up to 7 days** (Diagnostics, Oct 2026). A channel offers catch-up when its `tv_archive` is 1; `archiveDays` is `tv_archive_duration`. M3U channels never do.
- **Pause** (OK): the picture freezes, a "PAUSED 0:42" chip shows at top left, and the **control bar** appears (§12.2 style).
  - The bar's heading is "number␣␣channel␣␣␣·␣␣␣programme".
  - The timeline shows the clock time on screen (left), the progress through the current programme, and "−12:34 behind live" (right).
  - Buttons: **Play/Pause**, **Start of show** (catch-up channels, when the programme is known), **Go live**, **Audio & subtitles**.
  - The bar stays while paused and hides after 5 s while playing. The chip changes to "BEHIND LIVE 12:34" and stays visible.
- **Resume**:
  - On a catch-up channel paused for more than 15 s, playback continues from the recording at the moment of the pause.
  - Otherwise playback simply continues. On a channel without catch-up, if the stream has moved on: go live with the toast "This channel can't pause that long — back to live".
  - (2.9) On a channel without catch-up, the resume gets **4 s** to start playing (recordings keep 10 s). The provider drops paused connections after a few seconds, so waiting longer doesn't help. The toast shows the moment it goes live.
  - (2.9) Each such resume is logged with the pause length: "Pause on 49383: 10 s, resume failed" / "… resume worked". The longest pause that worked is kept (`pause_nocatchup_max`) and shown in Diagnostics.
  - Going live automatically just before the provider's limit is **not** done yet (decided 2.9: collect the log data first).
- **Rewind / forward** (catch-up channels): a quick run of presses adds up and becomes one jump 0.6 s after the last press. It seeks inside the recording if possible, otherwise it re-opens the recording at the target minute. It can't go back past the channel's catch-up days. Moving to within 30 s of now goes live.
- **Start of show** plays the recording from the current programme's start time. **Go live** returns to the live stream.
- Channels without catch-up show the hint "Pause · a few seconds only␣␣␣·␣␣␣OK Play / pause␣␣␣·␣␣␣▼ Buttons" (2.9; was "Pause only · no rewind") and ◀/▶ do nothing.
- **Recording link formats** (2.5.1), tried in order with the remembered working one first:
  1. `.ts` path.
  2. `.m3u8` path (`hls`).
  3. `timeshift.php`.
  - If a recording errors, try the next format. After the last one, retry once more from the same moment, then go live with the clear error as a toast.
  - The format that reaches "ready" is remembered.
- **Never just sit there** (2.5.1): if a recording isn't playing 10 s after starting (a resumed live pause: 4 s, 2.9), log "stalled" with the player state and try the next format.
  - After the last format, go live with the toast "Couldn't play the recording (still buffering) — back to live", or "Couldn't resume (…) — back to live".
- Pauses and resumes are logged ("Paused live on channel 4130 (catch-up)", "Resumed live … after 64 s", "Catch-up: timeshift .ts from 2 min ago …").
  - (3.1.1) **Every** pause ends with a log line: "Resumed live on channel N after 64 s (from the recording)" when resume plays the recording, "Paused catch-up on channel N" / "Resumed catch-up on channel N after 12 s" while watching a recording, and "Pause ended on channel N after 9 s (changed channel)" or "(went live)" when the pause ends without Resume.
- When a recording reaches its end, request the next part (or go live).
- Changing channel or leaving drops the recording. Recordings don't create resume points or history entries.
- **Recording link**: `{server}/timeshift/{user}/{pass}/{minutes}/{YYYY-MM-DD:HH-MM}/{stream_id}.ts`, or `{server}/streaming/timeshift.php?username=…&password=…&stream=…&start=…&duration=…` if Diagnostics' test found that format works.
  - The start time is in the **server's local time**: the offset is measured at login from `server_info.time_now` vs `timestamp_now` (rounded to 15 min), then from `server_info.timezone`, then this TV's zone.
  - Minutes = from the start to now + 60, clamped to 30–1440.

### 7.8 Clear error messages (2.5)
Errors show the provider's actual code and what to do. The same wording is used for live, movies and recordings (`<thing>` = channel, title or recording).

| Cause | Message |
|---|---|
| HTTP 509, 429, 458 | "Your plan allows one stream. Another device may be watching." (2.9: no code on screen; after the retries in §7.9) |
| HTTP 401, 403 | "Provider refused access (403): check your subscription is active" |
| HTTP 404, 410 | "Provider says this <thing> isn't available (404)" |
| HTTP 5xx | "Provider's server had a problem (502): try again in a minute" |
| Other HTTP | "Provider returned an error (418)" |
| Connection timeout | "Provider didn't respond in time: check your internet connection" |
| Connection failed | "Couldn't connect to your provider: check your internet connection" |
| Server name not found (3.1.2, Google TV) | "Can't find your provider's server (vpn.example.cc). Its address may have changed: check it in Settings → Change login, or ask your provider." No format fallback is tried. |
| Damaged stream | "The stream from your provider is damaged (ERROR_CODE_…)" |
| Anything else | "This <thing> isn't playing right now (ERROR_CODE_…)" |

- The log line carries the details, e.g. "Live playback failed on channel 101 CNN: HTTP 509 · ERROR_CODE_IO_BAD_HTTP_STATUS".
- (3.1.2) The same server-not-found, timeout and connection wording is used outside the player: the loading screen error, the "Couldn't update: …" toast, the sign-in step, "Couldn't load episodes: …" and the movie page, which shows "Couldn't load details: …" instead of "Loading details…" when the details can't be fetched.

### 7.9 Too many connections (2.9)
The plan allows **one stream**. HTTP 429, 458 or 509 means the provider is still counting another stream: either the previous channel (it holds the slot for a few seconds), or another device.
- **Retry three times, waiting 3 s, 6 s, then 10 s.** Each retry first closes idle provider connections. While waiting, the info bar (live) or the centre box (movies) shows "Waiting for the provider · try 2 of 3".
- Changing channel or leaving cancels the retries. Movies and episodes retry from the same position.
- **After the last try**: "Your plan allows one stream. Another device may be watching. Press OK to try again." **OK** tries again; **Back** leaves. The raw HTTP code is never on screen; it stays in the log.
- Log lines: "Channel 4146: too many connections (HTTP 458 · ERROR_CODE_IO_BAD_HTTP_STATUS), try 2 of 3 in 6 s", then "Channel 4146: played after 3 tries" on success, so the log shows how long the provider holds the slot.
- Diagnostics: "Connection limit: 2 hits today (last 12:53)".

## 8. TV Guide

- Header (150 high):
  - "GUIDE" and the day ("Wednesday, Oct 28").
  - The focused programme's title (30 Bold); "number · channel", times, and "42m left"; the description (2 lines).
  - Right side: the clock, a **Favorites** pill toggle (filled heart when on; switches between Favorites and All channels), and a **Group: <name> ▾** pill that opens the group picker.
- **Group picker**: a 420-wide panel on the left over a dimmed screen, titled "Choose a group", with "N groups · OK on a region opens or closes it · Back to close". It lists the same rows as Live TV, including favorites folders and the **collapsible region headings** with the same open/closed state (2.7). Focus starts on the current group (or its heading if that region is closed). Choosing a group also changes the Live TV group. ▲ / ▼ move row by row; "Show all regions" stays reachable.
- **Grid**:
  - The window runs 150 minutes from the current half hour. The ruler shows times every 30 min. The channel column is 224 wide.
  - Programme cells are sized by duration. The cell on air now is lighter (Raised) than the others (Panel).
  - Rows without guide data are compact (38 instead of 52) and read "<channel> · no guide information". While loading: "Loading…".
  - A vertical **accent "now" line** has a time tag at the top.
- OK on a current or future cell plays that channel live, full screen. Divider rows show as small headings.
- **▲ / ▼ in the grid (2.6)** always move to the next / previous **playable channel row**, skipping divider rows, and never to anything else.
  - Focus goes to the cell showing the **same time**: the start of the focused cell (clamped to the window), or the nearest cell if none covers it. Holding ▼ keeps that time across rows, so it doesn't drift.
  - The grid scrolls first (keeping about 2 rows visible below the focused row when moving down), then focus moves. Holding ▼/▲ walks row by row without skipping.
  - ▲ on the top row goes to the header pills; ▼ on the last row does nothing.
  - When a row's guide data arrives ("Loading…" becomes shows, or the row turns compact), focus stays on that row.
  - If focus ever lands somewhere other than the requested row, the log records "Guide focus: expected row 212 CNN, got …".
- **Past shows (2.5)**, on catch-up channels:
  - ◀ on a row's first cell moves the whole window **90 min back**, within that channel's catch-up days. On channels without catch-up, ◀ goes to the nav rail as before. ▶ on a row's last cell moves 90 min forward, back up to now. A **Now** pill appears in the header when the window is in the past.
  - Past shows come from `get_simple_data_table` (fetched for visible catch-up rows once the window is in the past; cached for 30 min).
  - Past cells that can be replayed start with "↺". Past cells outside the catch-up days, or on channels without catch-up, are dimmed; OK on them shows the toast "This show can't be replayed".
  - The header shows "Aired 7:00 – 8:00 PM" with "Replay available · OK to watch" or "Not available to replay". The day label follows the window.
  - OK on a replayable cell plays the show from its start in the **movie player** (§12): seek, pause, and Audio & subtitles. The title is the channel; the subtitle is "<show> · aired <day>, <time>". No resume point is saved. On error: "Provider says this recording isn't available (404)" and the like.
  - The "now" line is only drawn when now is inside the window.
- Empty texts:
  - Favorites: "No favorite channels yet. Hold OK on a channel to add it, or choose another group."
  - Other groups: "No channels in this group. Choose another group above."

## 9. Home

- Header: a greeting by hour ("Good morning" 5–11, "Good afternoon" 12–16, "Good evening" otherwise), "Updating playlist…" while refreshing, and the clock.
- Rows, in this order. Rows with nothing in them are hidden.
  1. **Favorites**: channel tiles (220 wide), then movie and series posters (132 wide), each in your order.
  1b. **One row per favorites folder** (2.7), titled with the folder name, in folder order, with its channels as live tiles in the folder's order. Empty folders have no row.
  2. **Recently watched**: the last 12 items (channels, movies, series), newest first. Movie posters show resume progress.
  3. **Recently added**: the 20 newest movies (by `added`), filtered by region.
- **Channel tiles play live with sound after 1 s of focus.**
- **Hold OK** on a favourite opens the favourite menu (§18.1). In the Favorites row and folder rows it offers **Move** (◀ ▶). Elsewhere (Recently watched, Recently added) it adds the item, or opens the menu without Move.
- If there's nothing to show yet: "Your channels will appear here" with "Watch something, or hold OK on any channel, movie or series to add it to Favorites." and buttons **Browse Live TV** and **Movies**.
- Initial focus is on the first item of the first row on screen.

## 10. Favorites and Recently watched pages

- Two-pane layout: the content on the left, and a **400-wide live preview pane** on the right (same as Live TV).
- Header: the title (30 Bold), a subtitle, and a **Tile view / List view** toggle (remembered per page; both pages start in list view).
  - **Favorites** subtitle: "N channels · N movies · N series · Hold OK to move, sort into folders or remove". It shows Channels (3-column tiles or list rows) in your order, then "Movies & series" as a poster row (movies, then series, each in your order). Hold OK opens the favourite menu with **Move**: ▲ ▼ in the list; ◀ ▶ ▲ ▼ in tiles (▲ ▼ move by a row of 3); ◀ ▶ in the poster row.
  - **Recently watched** subtitle: "Your last N channels, movies and series". It lists all recent items. Movies and series appear as posters (tiles) or rows labelled "Movie" or "Series" (list).
- Focus starts on the last watched channel if it's present.
- Empty texts:
  - Favorites: "Nothing here yet. Hold OK on any channel, movie or series to add it to Favorites."
  - Recently watched: "Things you watch will appear here."

## 11. Movies and Series

- Header: "Movies" or "Series" (30 Bold), "N titles", and the clock.
- **Category chips** (pills):
  - Movies: Recently added, Favorites, All, then each visible provider category.
  - Series: the same chips. The default for Series is "All"; for Movies it's "Recently added".
  - Recently added = up to 300, newest first (Movies use `added`, Series use `last_modified`).
- **Grid**: 6 columns of 2:3 posters with titles. A heart badge marks favourites. **Hold OK** toggles the favourite.
- **Continue watching** (Movies, only on the Recently added chip): the 20 most recently watched in-progress movies, as 16:9 cards with a progress bar. OK resumes playback; hold OK opens the detail page.
- Empty texts: "Loading movies… <progress>" while loading; "No favorite movies yet. Hold OK on a poster to add one."; otherwise "Nothing here yet."

### 11.1 Movie detail
- Shows:
  - "MOVIE" and the title (40 Bold, 2 lines).
  - Meta: year · genre · "1h 52m" · "★ 7.1".
  - The plot (6 lines; "Loading details…" while loading, "Couldn't load details: <reason>" if that fails (3.1.2)), the director, and the cast.
  - If in progress: a progress bar and "N min left".
- Buttons: **Play** / **Resume** (focused), **Start over** (only if in progress), and **Add to favorites** / **In favorites**.
- A 2:3 poster (300 wide) sits on the right.

### 11.2 Series detail
- Shows "SERIES", the title, and meta (year · "N seasons" · genre · rating), then the plot (4 lines). While loading: "Loading episodes…". On error: "Couldn't load episodes: <reason>".
- Buttons:
  - **Resume S2 · E5** if an episode was last watched, otherwise **Play S1 · E1**.
  - **Add to favorites**.
- The backdrop (16:9, 400 wide) sits on the right.
- **Season chips**: focusing a chip selects that season. It starts on the last-watched episode's season.
- **Episode cards** (266 wide, 16:9) show the image (or "E5" text), a progress bar, "E5 · 42 min", and the title. OK plays the episode.
- Playing an episode queues **all episodes of all seasons in order**, so the player can move to the next one automatically.

## 12. Movie and episode player (2.3)

The player screen always holds focus and handles every key itself. The stock ExoPlayer controller **must not** be used: it loses focus when it hides, and the remote stops responding.

### 12.1 Keys
| State | Key | Action |
|---|---|---|
| Bar hidden | OK | Play/pause, and show the bar |
| Bar hidden | ◀ / ▶ | Back / forward 10 s and show the bar (timeline row) |
| Bar hidden | ▲ / ▼ | Show the bar |
| Bar shown, timeline row | ◀ / ▶ | Seek ∓10 s |
| Bar shown, timeline row | ▼ | Move to the buttons row |
| Bar shown, buttons row | ◀ / ▶ | Move between buttons (no wrap) |
| Bar shown, buttons row | OK | Press the button |
| Bar shown, buttons row | ▲ | Back to the timeline |
| Any | Holding ◀ / ▶ | Faster: 10 s steps, then 30 s after 6 repeats, then 60 s after 20 repeats |
| Any | PLAY_PAUSE / PLAY / PAUSE | As named |
| Any | REWIND / FAST_FORWARD | ∓10 s (accelerating) |
| Any | MEDIA_NEXT | Next episode |
| Any | MENU / CAPTIONS | Open Audio & subtitles |
| Any | Back | Close the panel, else hide the bar, else leave (saving progress) |

- Seeks in a quick run add up from the target, not the current position. The run resets after 1.2 s. Seeks never go past `duration − 1 s`.

### 12.2 Bar
- Bottom card:
  - **Timeline row**: elapsed "1:02:05", a progress bar (6 high and white when that row is active; 4 high and muted otherwise), and remaining time "−48:10".
  - **Buttons row**: Pause/Play, Back 10s, Forward 10s, Audio & subtitles, **Sleep** (2.6), Next episode (only if there's a next one), Start over. The current button is filled light with dark text; the others are dark pills.
  - A hint on the right: "◀ ▶ 10 s (hold = faster)␣␣␣·␣␣␣OK Play / pause␣␣␣·␣␣␣▼ Buttons", or "◀ ▶ Choose␣␣␣·␣␣␣OK Select␣␣␣·␣␣␣▲ Timeline" on the buttons row.
- The title and episode line sit top left, and the clock top right, whenever the bar or panel is showing. While a sleep timer runs, "Sleep in 42 min" sits next to the clock (live TV too).
- The bar shows on start and hides after **5 s** without a key. It **stays while paused**.

### 12.3 Behaviour
- Resume from the saved position, or start from 0 for Start over.
- Progress saves every 10 s and on exit.
  - Under 30 s it isn't saved.
  - Past 95%, or with under 60 s left, the resume point is cleared (counted as finished).
- When a title ends: mark it finished, then play the next item in the queue, or leave if there is none.
- On a playback error, show the clear message (§7.8) and "Press Back to return." Too many connections retries first (§7.9).
- Opening a movie adds it to Recently watched. Opening an episode records it as the series' last episode and adds the series to Recently watched.
- **Audio & subtitles panel**: as in live, but the note reads "Used for all movies & series.␣␣Back to close." (two spaces) and the empty text is "This title has no subtitles."
  - Choices are saved as **one general setting for all movies and series** (`vod_audio_lang`, `vod_text_lang`), applied **once per title** when its tracks first load.
  - Changes made during a title stay in effect for that title.

### 12.4 Sleep timer (2.6)
- **Where**: a **Sleep** button in both players' buttons rows, after Audio & subtitles, and a **Sleep timer…** row at the bottom of the Audio & subtitles panel (the live buttons row only shows when paused or behind live).
- **Panel** (right side, 380 wide), titled "Sleep timer", with "Stops playback after the time you choose.␣␣Back to close." (or "Stops playback in 42 min.␣␣Back to close." while running) and the rows **Off · 30 min · 60 min · 90 min** (✓ on the current state).
  - Focus starts on the **default** (Settings → Sleep timer default, 90 min unless changed) when no timer runs, or on the running choice.
  - OK starts the timer and closes the panel with the toast "Sleep timer: 90 min". Off cancels it: "Sleep timer off". Back closes without changes.
- **Off unless chosen.** The timer lives in the app (ViewModel), so it keeps running across channel changes and between live TV and movies. It's **not restored** after the app closes.
- While it runs, the player shows "Sleep in 42 min" next to the clock (minutes rounded up).
- **Last minute**: the toast "Sleeping in 1 minute · press any key to keep watching" (shown for most of the minute). **Any key** in that minute restarts the timer at the same length with "Sleep timer: 90 min"; that key does nothing else.
- **At the end**: playback stops and the player is released, so the stream connection closes. The player closes back to the page it was opened from, with the toast "Sleep timer stopped playback", and the log records "Sleep timer: stopped playback after 90 min". Previews don't start again until a key is pressed.

## 13. Search

- A field: "Channels, movies or series", with a search icon. Focusing it and pressing OK opens the keyboard. Results update as you type, from 2 characters.
- Three rows: **Channels** (cards 260 wide with logo and name), **Movies**, **Series** (posters 140 wide). Each row shows up to 40 results.
- Matching is a case-insensitive substring of the raw name. Results respect regions; favourite channels are always included.
- Hints: "Press OK to type. Results appear as you type." and "No matches for "xyz"."
- **Search runs in the background (2.8)**, 250 ms after the last key, so typing doesn't lag on large catalogs. "No matches" shows only once that search has finished.

## 14. Settings

- Left column (520 wide): four groups of **single-line rows** (2.6). Each row has the title on the left and its current value on the right.
  - (Pinned on top, only when an update exists) **Update available — install now** · the release name. Highlighted and focused first. While downloading, the title becomes "Downloading · 12.3 MB".
  - **PLAYBACK**
    - **Subtitle style** · the current style, e.g. "Medium · White · Drop shadow · Semi-transparent box". Opens §14.1.
    - **Sleep timer default** · "90 min". ◀ ▶ change it (30 / 60 / 90); OK steps 30 → 60 → 90 → 30. Stored as `sleep_default`.
    - **Live format** (2.9) · "Automatic (m3u8)", "ts" or "m3u8". ◀ ▶ change it; OK steps Automatic → ts → m3u8 → Automatic. Stored as `live_format_choice`. Takes effect on the next channel, without restarting. Automatic uses the provider's format (`live_format`).
    - **Audio output** (3.2, Android only) · "Automatic (passthrough)" or "Always decode (stereo / PCM)". ◀ Automatic, ▶ Always decode, OK toggles. See §22.3.
    - **Audio delay** (3.2) · "0 ms", "+150 ms · sound later", "−200 ms · sound earlier". ◀ ▶ in 50 ms steps (−500…+500); OK sets 0. Applies at once.
    - **Picture-in-picture on Home** (3.2, Android with PiP) · "On" (default) / "Off". OK toggles. See §22.4.
  - **LIBRARY**
    - **My regions** · the chosen region labels, or "All regions".
    - **Copy favorites from…** · "Another provider" (3.2; only with more than one provider). Opens §22.2.
    - **Update playlist now** · "Updated 3 h ago" ("Updating…" while running). The playlist still updates automatically once a day.
    - **Favorite folders** · "None yet", "1 folder" or "3 folders" (2.7). Opens §14.2.
    - **Clear watch history** (no value). Needs a second press: the first OK changes the title to "Press OK again to clear" for 3 s; a second OK within 3 s clears resume points and saved audio/subtitle choices, with the toast "Watch history cleared".
  - **ACCOUNT**
    - **Providers** · the current provider's name, plus "· 2 saved" when there are more (3.2). Opens §22.1.
    - **Change login** · the playlist name. Scan a QR code and enter a new login on the phone. Keeps the current provider's favorites and history (it changes this provider's login).
  - **APP**
    - **Version** · "2.9 (build N)". OK checks for updates ("Checking for updates…", then "You have the latest version" or "Update available — open Settings to install").
    - **Back up settings** · "To your phone" (2.7). Opens §14.3.
    - **Restore settings** · "From a backup file" (2.7). Opens §14.3.
    - **Diagnostics**.
    - **About Sparky IPTV**.
- Focus starts on the update row if there is one, otherwise **Subtitle style**. ▲ / ▼ go through the rows in order.
- The column scrolls when the rows don't fit (3.2: the audio rows made it longer than one screen at 1080p).
- Right column: **PLAYLIST** (Name, Type, Server, Username, Status, Expires, Connections, and Library counts). The version is the Version row (2.6; before it was an APP block here).
- The nav rail's Settings icon shows a small accent dot when an update is available.

### 14.2 Favorite folders (2.7)
- Full screen. Left: title "Favorite folders", the text "Folders show under Favorites in Live TV and the TV Guide, and as rows on Home. Hold OK on a favorite channel to put it in a folder.", then a list:
  - **New folder** (+). OK shows a name field (Android TV keyboard) and **Create folder**. Errors: "Enter a name", "Use at most 30 characters", "There's already a folder called US News" (names are unique, ignoring case).
  - One row per folder: name · "3 channels". OK opens **Rename · Move · Delete**.
    - **Rename**: name field and **Save**; toast "Renamed to India News".
    - **Move**: lifts the row; ▲ ▼ move it, OK drops ("Moved US News to position 2"), Back cancels.
    - **Delete**: needs a second press within 3 s ("Press OK again to delete"); toast "Folder US News deleted · its channels stay in Favorites".
- Right: **EDIT ON YOUR PHONE** with a QR code (a phone page, §14.4) and "Name folders, add channels and put them in order on your phone. Tap Save and the TV updates."
- Back returns to Settings and stops the phone page.

### 14.3 Back up and restore settings (2.7)
- **Back up settings** and **Restore settings** open a screen with a QR code, three steps, and "Press Back when you're done. The page stops working when you leave this screen."
- **Backup page (phone)** "Back up your settings": checkboxes **Login** (encrypted; disabled if the TV has no login) · **Favorites and regions** (favorites, their order and folders, My regions, open/closed regions) · **Playback settings** (subtitle style, sleep timer default, movie audio/subtitle languages, live and catch-up formats, per-channel audio/subtitle choices, tile/list views) · **Watch history** (resume points, last episode per series, recently watched). All ticked.
  - With Login ticked: **Passphrase** and **Repeat passphrase** (**at least 10 characters**, 2.8; 6 in 2.7), "At least 10 characters; a short sentence is easy to remember. You'll need it to restore, and it can't be recovered." Errors: "Use at least 10 characters for the passphrase. A short sentence works well.", "The passphrases don't match.", "Tick at least one thing to back up."
  - **Download backup** returns the file `sparky-backup-2026-11-02.json` (Save to Files on iPhone; Downloads on Android). The TV shows "Backup saved to your phone" and logs what was included (never the contents).
- **Restore page (phone)** "Restore from a backup": file picker, passphrase (with Show), and on an existing install **Add to what's here** (default; favorites, folders and history merged, settings replaced) or **Replace everything**. **Restore**.
  - A login different from the TV's: "This backup uses a different login (http://server…). Restoring it replaces your current login." with **Restore anyway**. The new login is checked first ("The login in this backup didn't work: …"); then the TV clears its saved data and loads.
  - Wrong passphrase: "Wrong passphrase · 2 tries left". After three, "Wrong passphrase three times. Open the screen on your TV again and scan the new QR code." and the page stops working.
  - Not a backup: "This isn't a Sparky backup file." Damaged: "This backup file is damaged." Newer: "This backup is from a newer Sparky. Update the app first." Nothing changes in these cases.
  - Success: "Restored · 43 favorites · settings from Nov 2." on the phone and as a TV toast. Everything is written in one go after the file is fully checked.
  - **Renumbered channels**: favorites are matched by ID; any the provider no longer has are matched by their exact name once the whole library is loaded. If some are still missing: "41 of 43 favorites restored · 2 not found: CNN HD, …". Missing ones stay hidden in Favorites in case they come back.
- The QR key works for **10 minutes**, and stops when the TV screen closes.

### 14.4 Phone pages (2.7 additions)
- Backup, restore and favorites folders use a separate small server on the first free port from **8100–8110**, with the same kind of one-time key in the QR. Without the key: HTTP **401** "Scan the QR code on your TV to open this page." After 10 minutes, or after three wrong passphrases: 403 "This page has expired…". Requests larger than **2 MB** get 413 (2.8).
- **Restore limits (2.8)**: at most 5,000 favorites, 100 folders, 2,000 resume points, 2,000 last episodes, the 200 most recent audio/subtitle choices (as on the TV) and 50 tile/list settings are taken from a file; anything beyond is ignored. Backups made on a TV never reach these limits.
- **Favorites folders page**: folders (name field, ↑ ↓, ✕ delete with a confirm), each with its channels (↑ ↓ ✕) and **Add a channel…** (a search box and a list of your favorite channels not yet in it); **New folder name** + Add; **All favorite channels** with ↑ ↓. **Save to TV** sends everything; the TV checks names (1–30 characters, unique) and shows "Favorites updated from your phone". Errors appear on the page ("Every folder needs a name."). Reordering uses ↑ ↓ buttons rather than dragging, which is unreliable in phone browsers.

### 14.1 Subtitle style (2.4)
- One style for **all** subtitles: movies, series and live TV. It's saved on the TV and not cleared by Clear watch history.
- Five options. ◀ / ▶ change the value (no wrap); OK steps to the next value (wraps):

  | Option | Values | Default |
  |---|---|---|
  | Size | Small (0.8×) · Medium (1×) · Large (1.25×) · Extra large (1.5×) of the player's standard size | Medium |
  | Text colour | White `#FFFFFF` · Yellow `#FFE14D` · Cyan `#7FE3F0` | White |
  | Background | None · Semi-transparent box (black at 50%) · Solid black box | Semi-transparent box |
  | Edge | Drop shadow · Outline · None (black edge colour) | Drop shadow |
  | Position | Normal (standard bottom gap) · Raised (bottom gap 20% of the picture height) | Normal |

- **Reset to default** restores the defaults with the toast "Subtitle style reset".
- The style overrides any colours, fonts or sizes embedded in the subtitle stream.
- **Settings screen**:
  - Title "Subtitle style" with "Used for movies, series and live TV. ◀ ▶ to change, OK to step through."
  - The options on the left.
  - On the right, "PREVIEW": a sample subtitle ("This is how subtitles will look, / on bright and dark scenes alike.") drawn by the player's own subtitle view over a bright sky-like gradient, with "Shown over a bright scene, the hardest case for reading subtitles."
- **In the player**: Audio & subtitles → Subtitle style… shows the same options, titled "Subtitle style" with the note "◀ ▶ to change, shown live on the video.␣␣Back to return." Changes apply to the playing video at once.

## 15. App updates

- On each open, the app checks `api.github.com/repos/ashwin-mathias/couch-lab/releases/latest`. The tag `build-N` is compared with the installed `versionCode`; the asset used is the first one ending in `.apk`.
  - (2.5.2) Only assets whose link starts with `https://github.com/ashwin-mathias/couch-lab/releases/download/` count. A release is offered only if it also has `sparky-iptv.apk.sha256` (the SHA-256 as 64 hex characters).
  - The download must stay on https through redirects, and its SHA-256 must match. If not, the file is deleted and the toast says "Update failed: The update failed its integrity check, so it was not installed".
- If newer: the toast "Update available — open Settings to install" (once per session).
- **Install**:
  - If "install unknown apps" isn't allowed, open that system screen with the toast "Allow Sparky IPTV to install updates, then press Back".
  - Otherwise, download to `cache/updates/sparky-iptv.apk` and launch Android's installer through a FileProvider.
  - Extra presses are ignored while downloading and for **10 s** after the installer opens (2.5; fixes a second download).
  - (2.9) If `cache/updates/sparky-iptv.apk` is already the offered build (its SHA-256 matches), it isn't downloaded again: the installer opens at once and the log says "Update build 22 already downloaded; opening the installer".
- A manual check shows "Checking for updates…", then "You have the latest version" or the update toast.

## 16. Diagnostics

- Left side: the title; "Scan to open the full log on your phone, then copy it and send it to Claude."; a QR code (the log server on ports 8091–8099, only while the page is open; the key expires after 10 minutes without use and a new QR code appears, 2.8); the URL; and a header:
  - The version ("Sparky IPTV 2.5 (build 15)"; the build appears once, fixed in 2.5), the device, memory used/max, and library counts.
  - **Catch-up**: "N channels · up to N days", or "not offered by your provider", or "checking at the next playlist update".
  - "Channel switch: average 2.4 s (last 10) · stream 2.1 s", once channels have been switched (2.9 adds the stream part).
  - "Slow switches (over 4 s): 2 of last 20" (3.1.1), counting every timed switch including retried ones.
  - The live format test result, once run (2.9).
  - "Connection limit: no hits today", or "2 hits today (last 12:53)" (2.9).
  - "Pause without catch-up: longest that worked 3 s", or "no resumes yet" (2.9).
  - The catch-up test result, once run.
  - Playlist type and live format, with "(automatic)" or "(chosen)" (2.9).
  - "Log file: 84 KB · 1,120 lines" (2.9).
  - "Stream: none", or "open (playing / paused / buffering)" (2.6), so you can check that no stream is open after the sleep timer.
  - "Sleep timer: off", or "Sleep timer: 90 min · 42 min left" (2.6).
- Buttons: **Test catch-up** (2.5) and **Test live formats** (2.9), then Refresh and Clear crash (only if there is one).
  - Test live formats plays one channel (the last watched, else the first favourite channel, else the first channel) once as m3u8 as an **uncounted warm-up** (3.1.1; the pill reads "Testing… warm-up", the log "Live format test: warm-up 2.8 s (not counted)"), then **3 times as m3u8 and 3 times as ts**, alternating, one stream at a time, and times each from opening the link to the player being ready. It reports "Live formats: m3u8 average 2.7 s · ts average 1.9 s".
  - If ts is **clearly faster** (at least 0.2 s on average, from at least 2 working tries), Live format is set to **ts** and the result adds "Live format set to ts" (Ashwin's choice, 2.9). Otherwise the setting is left alone.
  - The button shows "Testing… 3 of 6" while it runs.
  - Test catch-up asks the provider for a recording from about an hour ago on up to 3 catch-up channels (favourites first), trying **all three link formats** on each (2.5.1).
  - "Video" means any of: MPEG-TS packets (sync byte 0x47 every 188 or 192 bytes, starting anywhere in the first 2,000 bytes), `#EXTM3U` (HLS), or `ftyp` at byte 4 (MP4).
  - For each format, the log records the HTTP code, content type, size and first 16 bytes in hex.
  - The result reads like "Catch-up works on channel 4120 · using timeshift .m3u8 · server time UTC+0:00 · timeshift .ts: MPEG-TS · timeshift .m3u8: HLS · timeshift.php: HTTP 404", or "Catch-up didn't work · … · channel X: <per-format reasons>". An empty answer reads "no recording for that time (empty)".
  - The preferred format is HLS, then .ts, then php.
- Right side: "Last crash" (if any, in red) and the **last 200 log lines, newest first**. Errors are accent, warnings amber. The lines are focusable so the remote can scroll them.
- The phone page has a **Copy everything** button. On plain http it falls back to a hidden text box and the copy command; if that fails it selects all the text ("Text selected: tap Copy"). There is also a **Select all** button (2.5.1; before that Copy did nothing on phones).
- The log is kept in memory and in a file. Memory keeps the newest 400 lines. The file is checked at start **and every 100 lines while running** (2.9); past 256 KB it keeps the newest 200 lines. Diagnostics and the phone page read **only the last 64 KB** of the file (2.9).
  - (2.9) A date line is written when the day changes: "— Sun 1 Nov 2026 —". Times stay HH:mm:ss. (3.1.1) A start on a day that already has entries in the file adds no second date line.
  - (3.1.1) Every start logs "App started · <device>"; when Android had kept the app in memory, it reads "App started · <device> · restored" (before 3.1.1 that case logged nothing).
  - (3.1.1) Sign-in logs what the server offers and what the links use: "Signed in · status Active · server offers m3u8 · live format ts".
  - (2.9) A message repeated more than 20 times in a minute is written 20 times; the next line after that minute adds "(repeated 57 more times in the last minute) <message>". Crashes are written to `last_crash.txt` by an uncaught-exception handler. **The password and username are replaced with •••** in every log line.
- **Cancelled loads are not logged as errors** (2.5): coroutine cancellations and cancelled network calls (for example, a detail page closed before its data arrived) are dropped from the log.
- The first daily refresh logs "Daily refresh: first update" (before 2.5 it printed the hours since 1970).

## 17. About

- Left side:
  - "ABOUT", then the author row: the avatar (64, circle), **Ashwin Mathias** (22 Bold) and "Creator of Sparky IPTV" (from `assets/about.json`).
  - **Sparky card** (2.5; replaces LinkedIn, which was removed):
    - Sparky's photo (96, circle; a yellow Labrador against a blue sky).
    - "Designed with love for **Sparky**, who sits on the couch while we watch TV."
    - "Buy Sparky a treat", then two QR codes side by side: **Venmo** "@AshwinMathias" and **Zelle** "Scan with your bank app".
    - The codes are generated in the app from links in `about.json` (`venmo`, `zelle`), not screenshots. That leaves out the bank-app chrome, the account digits and the face photo. Ashwin accepted that they're public (Oct 2026).
  - Version, Device and Network.
  - "Your login is stored only on this TV and is only sent to your provider."
- Right side: **Release history** from `assets/changelog.json`, newest first. Each version is a focusable card: "Version 2.3", the date, a **LATEST** tag on the first, the title, and bullet notes. Below that, **Open-source credits**.
- **Every release must add a changelog entry and bump `appVersion`.**

## 18. Favourites, recents and history (rules)

- Favourite keys: `live:<stream_id>`, `movie:<id>`, `series:<id>`, stored as one set, plus **your order** (`fav_order`, 2.7) and **folders** (`fav_folders`, 2.7).
- New favourites go to the end. Removing a favourite also removes it from every folder.
- First start of 2.7: the order is set from the provider's order, so nothing visibly changes until you move something.
- Recents: the last **12** items `{type, id, ts}`, deduplicated, newest first. Channels are added after 10 s of watching; movies and series when played.
- Resume points: `pos:movie:<id>` and `pos:episode:<id>` = "pos,dur,timestamp".
- Clear watch history removes resume points, the last episode per series, and all saved audio/subtitle choices. **It does not remove** favourites or recents.

### 18.1 Favourite menu, Move and folders (2.7)
- **Hold OK** on an item that isn't a favourite adds it: "Added to Favorites · hold OK again for folders" (channels) or "Added Movie name to Favorites".
- **Hold OK** on a favourite opens a small menu **once OK is released** (so the release doesn't press a menu row). Rows: **Move** (only in a list that can be reordered) · **Folders…** (channels only; value "Not in a folder" / "In 2 folders") · **Remove from favorites**. Back closes it. Removing now takes two presses.
- **Move**: the item gets an accent outline and a hint shows at the top: "Moving CNN · ▲ ▼ to move · OK to drop · Back to cancel". The arrows move it one place (◀ ▶ in rows; a row of 3 for ▲ ▼ in tile grids); holding repeats. OK saves: "Moved CNN to position 3". Back puts it back: "Move cancelled". While moving, no other key does anything.
- Lists you can reorder: Favorites in Live TV, the Favorites page, Home's Favorites row (channels, movies and series each among themselves), each folder (in Live TV and its Home row), and the folders themselves (§14.2). The TV Guide and Search follow the order but have no Move.
- **Folders… (channels only)**: a checklist of your folders ("✓  In folder"); OK ticks or unticks. **New folder…** shows a name field and **Create folder**; the channel goes into the new folder. Back closes with "CNN is in 2 folders".
- A channel can be in **several folders**. Folders hold only favourite channels.
- In the full-screen live player, hold OK adds a channel, or opens the menu without Move.

## 19. Lifecycle

- When the app goes to the background, the player pauses. When it returns, playback resumes if a player or Home was showing, and the daily refresh check runs on Home.
- (3.2) Except: Home pressed during full-screen playback with **Picture-in-picture on Home** on → picture-in-picture (§22.4).
- The activity is landscape and `singleTask`. Config changes don't restart it.

## 20. Out of scope (decided, not built)

- **Failover** (retry, then the other format, then a backup copy of the same channel): planned for 3.3. 3.2 adds backup *server addresses* only (§22.1).
- **Folders for movies and series**: decided no (2.7); they get reordering only.
- **Automatic or cloud backup**: later, with Firebase sync.
- **Preloading neighbouring channels**: never. The account allows 1 connection.
- Google TV home-screen "Continue watching" integration (discussed and deferred).
- Profiles, parental controls, recording, external EPG (XMLTV), and multi-view. (Several providers: 3.2, §22. M3U providers stay supported but get no new features.)
- An iOS version (discussed; open questions remain).

## 21. Windows and Mac (3.1)
The desktop app is the same app as on the TV: the same screens, texts, rules and storage keys. This section lists only what differs.

### 21.1 Platforms and delivery
- **Windows 11 x64**: the Microsoft Store (identity `AshwinMathias.SparkyIPTV`, Store ID `9P01WT4DC59W`), which updates it. Each build also publishes a portable ZIP for testing.
- **Mac (Apple silicon)**: a DMG, ad-hoc signed, not notarized yet. The first open needs System Settings → Privacy & Security → Open Anyway. Updates are manual (download the newest DMG).
- No in-app updater: Settings → Version shows the version; OK on it shows the toast "Updates come from the store".

### 21.2 Window
- A resizable window, 1280 × 760 at first, titled "Sparky IPTV". The TV layout (960 × 540 design units) is scaled to fill it, letterboxed to 16:9 on black.
- **F11** toggles full screen; **Esc** in full screen with nothing to go back to returns to the window.
- Closing the window stops playback and closes the stream.

### 21.3 Keyboard and mouse
| Key | Remote key |
|---|---|
| Arrows | D-pad |
| Enter, keypad Enter | OK (held over 600 ms = hold OK) |
| Esc | Back (on release) |
| Space | Play / pause |
| Page Up / Page Down | CH+ / CH− |
| M | Menu (audio & subtitles) |
| L | Last channel |
| P | Mini player on / off (3.2) |
| Media keys | Play/pause, rewind, fast-forward, next |
- Held keys repeat like a held remote key (the repeat count drives faster seeking and list scrolling).
- **Mouse**: hovering an item focuses it; a click is OK; pressing and holding is hold OK. The scroll wheel scrolls lists.

### 21.4 Playback
- Video plays through **libVLC 3.0.21**, bundled with the app (our own binding; the app stays MIT).
- Start buffering: about 1 s for network streams (VLC's `network-caching` and `live-caching`).
- **Connection limit**: libVLC doesn't report HTTP codes, so a refused stream shows as a general error ("This channel isn't playing right now (VLC_ERROR)"), without the §7.9 retries. The TV keeps the full behaviour.
- **Subtitles** are drawn by VLC in its own style; the Subtitle style setting applies to the TV. The style screen's preview shows the chosen colours.
- Audio and subtitle tracks are named from VLC's description ("English", or "Track 2"); choices are remembered by that name. (3.2: no format or passthrough label on the desktop.)
- (3.2) Sound always goes to the PC's default output (speakers or Bluetooth headphones), decoded by libVLC: no Audio output row. **Audio delay** applies (Bluetooth headphones are often 150–250 ms late: try −150 to −250 ms).
- (3.2) **Mini player**: player menu (M) → **Mini player**, or **P** during playback. The window shrinks to 480 × 300 in the bottom-right corner of the screen and stays on top of other windows; only the picture shows. It can be moved and resized like any window. **P**, **Enter** or a double-click returns to the previous size; **Esc** stops playback and returns. Leaving the player ends it. Minimising the window only minimises (decided, 3.2).

### 21.5 Storage and login
- Settings: `settings.json` in `%LOCALAPPDATA%\Sparky IPTV` (Windows) or `~/Library/Application Support/Sparky IPTV` (Mac), with the same keys as the TV.
- The login is encrypted with **Windows DPAPI** (only this Windows user can read it) or an AES-256-GCM key in the **macOS Keychain**.
- Setup uses the same phone page and QR code as the TV. The computer must be on the same network as the phone.
- Backups made on the TV restore on a computer and the other way round.


## 22. Providers, audio and picture-in-picture (3.2)

### 22.1 Saved providers
- Up to **5 providers**, one active at a time. Each keeps its own login, **server addresses**, favorites (order and folders), recently watched, resume points, last episodes, regions, closed region headings, Home tile choices, remembered audio/subtitle choice per channel, live and catch-up format, and its saved channel list. Shared by all: subtitle style, movie/series audio and subtitle language, sleep timer default, audio output, audio delay, picture-in-picture.
- **Upgrade**: the login and everything saved with it become provider 1, named after the login's name, or its server's host name when the name is the old default "Home". Nothing is lost or moved. Log: "Providers: your login and its data are now provider 1 (name)".
- **Settings → Account → Providers** (full screen, 112/64 padding): title "Providers"; text "Each provider keeps its own favorites, folders, watch history and channel list. OK switches; hold OK for more."; one row per provider (name, host below, right: "Watching now" in green or "Switch"); then **Add provider** ("With your phone", or "5 saved (most)"), **Copy favorites from another provider** (with more than one), **Server addresses** ("1 backup"). Right column "HOW IT WORKS" with three short paragraphs.
  - OK on another provider **switches** (no confirmation). OK on the active one, or hold OK on any, opens its menu: **Switch to …** (others), **Rename**, **Server addresses** and **Change login** (active), **Copy its favorites here** (others), **Remove** (others; "Press OK again to remove" within 3 s), **Close**.
  - The active provider can't be removed: "Switch to another provider before removing this one".
  - **Rename**: a name field and Save / Cancel. Errors: "Enter a name", "Use 30 characters or fewer", "Another provider already has that name".
- **Switching**: playback stops and its connection closes, the toast "Switching to Name…", then Loading as at start (the saved list if there is one, otherwise a first load). Live TV opens on Favorites if there are favorite channels, else All channels. Log: "Providers: switched from A to B".
- **Add provider**: the Setup screen titled "Add a provider", text "Scan the code and enter the new provider's login on your phone. Give it a name you'll recognise. Your current provider stays saved.", footer "Press Back to cancel". The phone form's first field is **Provider name** (optional; empty = the server's host name; a clash adds " 2"). After the login check, the current provider is saved away, the new one starts empty and loads. If the provider you came from had favorites, **Copy favorites** (§22.2) opens once the new library has loaded. With 5 saved: toast "You have 5 providers saved. Remove one first."
- **Server addresses** (Xtream): a phone page (QR screen "Server addresses") with **Main address**, **Backup address 1** and **2** (optional). The TV screen lists them by host name. Saving updates the links at once (no reload unless the library hadn't loaded); "Saved. The TV uses the new addresses now."
- **Automatic switch to a backup address**: when the main address can't be found or refuses the connection — while loading, during the background update, or when a live channel fails with "server not found" — each backup is checked with a login; the first that answers becomes the main address and the old main moves to the end of the backups. Toast "Using your backup server address"; log "Server: main address not found; using backup 1 (host)". At most once a minute, and once per loading attempt. In the live player the info bar shows "Can't find the server · trying your backup address…" meanwhile, then the channel plays again.
- **Loading error** with the server not found or refusing: the buttons are **Try again · Edit server · Diagnostics** (Edit server opens Server addresses), plus **Providers** when there are others. The server-not-found message now ends "…add the new one in Settings → Providers → Server addresses, or ask your provider."

### 22.2 Copy favorites from another provider
- Opens after adding a provider (once its movies and series are loaded), from Providers, or from Settings → Library → Copy favorites from…. With several other providers, a row "From ◀ Name ▶" picks the source (◀ ▶ or OK).
- Matching, strongest first: (1) the same **guide id** (`epg_channel_id`), (2) the same **cleaned-up name** — lower case, without country/provider prefixes (`US:`, `|US|`, `UK -`, `[CA]`), quality tags (HD, FHD, UHD, 4K, HEVC, H.265, SD, 1080p, 60fps, backup, raw…) and punctuation; ties go to the same region, then the best quality (4K > FHD > HD > other; backup/raw last); (3) a **close name** (word similarity ≥ 0.8): only suggested. Movies match by cleaned-up title, series by title and year. A channel already matched isn't used twice.
- Screen: "Copy favorites from Name"; "Matched 142 of 160 favorites · 11 suggestions · 7 not found"; "N will be copied, with your order and folders. Skipped ones stay with Name; nothing is deleted there."; buttons **Copy · add to favorites** (focused), **Copy · replace favorites**, **Not now**; then "CHECK THESE · OK CHANGES THE CHOICE" and one row per suggestion and not-found item: type, the old name, →, the choice. OK steps through up to 5 close names, then "Skip", then round again. Suggestions start on the best close name; not-found items start on Skip.
- **Add** merges into the current favorites (your order first, then the copied ones in the source's order); **Replace** clears the current favorites and folders first. Folders are matched by name (case-insensitive) and created if missing. Movie resume points move with their favorites when the movie has none yet; episodes and last-episode marks don't move.
- While movies and series still load: "Waiting for this provider's movies and series to finish loading…". Toast "Copied N favorites from Name"; log "Copy favorites from Name: X matched, Y suggestions, Z not found (of N)" and "Copied N of M favorites from Name (add|replace), K resume points".
- A favorite's name and guide id are saved with a provider when it's switched away from, so matching works without that provider's channel list.

### 22.3 Audio (Android TV)
- **Automatic (passthrough)** (default): Dolby Digital, Dolby Digital Plus (with Atmos), DTS, DTS-HD and TrueHD go to the receiver or soundbar untouched when the HDMI output accepts them; otherwise the TV decodes them; formats the TV can't decode either (for example DTS on the Google TV dongle) are decoded by the app's **FFmpeg** decoder.
- **Always decode (stereo / PCM)**: nothing is passed through (for TV speakers, Bluetooth headphones, or a receiver that mishandles a format). Changing it releases the player; the next stream uses it.
- **Audio delay**: shifts the picture against the sound (positive = sound later) from the next video frame on.
- **Audio & subtitles** panel: audio tracks show the format and channels, e.g. "English · Dolby Digital Plus · Atmos · 5.1 · passthrough"; the playing track adds "passthrough", "decoded" or "decoded (FFmpeg)" once known.
- Log: "Audio: Dolby Digital Plus 5.1 · passthrough" whenever the format or the way it plays changes; "Audio output: …", "Audio delay: N ms" on change.
- Diagnostics: "Audio · HDMI accepts: Dolby Digital, Dolby Digital Plus, DTS · up to 8 channels" (or "stereo / PCM only"), "Audio · Audio output: … · delay N ms", "Audio · Software decoder (FFmpeg): included | not in this build", "Audio · Playing now: …", and on a SHIELD reporting no surround formats a tip to set Audio passthrough to Auto in its settings.

### 22.4 Picture-in-picture (Android TV)
- With **Picture-in-picture on Home** on, pressing Home while a live channel, recording, movie or episode plays full screen moves it to a small window (16:9) in a corner. Same stream, still one connection. Previews never go into picture-in-picture.
- In the window only the picture shows (no info bar, panels or toasts). The window's own controls (long-press Home) can play/pause or close it.
- Opening Sparky again returns to full screen without restarting the stream. Closing the window stops playback, closes the connection and leaves the player.
- The player's **Audio & subtitles** panel has **Picture-in-picture** at the bottom (where supported).
- The sleep timer keeps running in the window. Log: "PiP: entered", "PiP: back to full screen", "PiP: closed".
- Devices without picture-in-picture don't show the setting or the menu row.
