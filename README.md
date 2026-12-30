# Scratchify — Minimalist 3D Record Shelf & Vinyl Turntable for Android Tablets

**Scratchify** is a native **Kotlin + Jetpack Compose** Android application crafted for tablets and large screens. It pairs an oversized **3D Cover-Flow Record Shelf** with an always-awake **Immersive Desk Turntable**—powered by **Spotify Connect (Library, Global Catalog Search, Recently Played, Liked Songs, Live Queue & Device Switching)** and a zero-setup offline **Demo Vinyl Scratch Engine**.

---

## What's New in v3.1.0

* **Time-Synced Lyrics Sleeve Flip & Tap-to-Cue:** Tap the **"Now Spinning" mini vinyl sleeve stand** on the turntable to flip it 180° in 3D into live **time-synced LRC lyrics** (with a glowing `♪ LYRICS` badge whenever lyrics are available). Active lines auto-scroll in your album's accent color, and **tapping any lyric line drops the needle right onto that timestamp**.
* **Vinyl & Tonearm Lock + Clear Acrylic Dust-Cover:** Tap the **Lock icon** next to the Back arrow (or enable **Auto-Lock Vinyl on Play** in Settings) to protect the spinning platter and tonearm from accidental touches while keeping Play/Pause, Skip, Scrub, Lyrics, and the Drawer active—complete with a subtle clear **Acrylic Dust-Cover** glass sheen over the deck.
* **Floating "Now Spinning" Mini-Bar on the 3D Shelf:** Browse for your next record while music keeps playing and tap the floating spinning-disc pill in the bottom-right corner to jump straight back to the turntable.
* **Night-Desk Idle Dimmer:** Optional late-night setting that gently dims screen brightness after 5 seconds idle and wakes instantly on touch.
* **Spotify Shuffle Track-Title Sync Fix:** Eliminates shuffle title mismatches by syncing live track metadata (including market-relinked IDs and large 50+ song playlists) directly from Spotify's active player & queue instead of guessing local random indices.

### Highlights from v3.0.0
* **Full Album Cover Theme:** Real dominant & secondary colors dynamically extracted from every Spotify cover tint the ambient glow, sliders, active pills, VU meters, and tonearm rings.
* **180° 3D Back-Cover Sleeve Flip on Shelf**, **Global Song/Album/Playlist Search**, **Recent & Liked Tabs**, **Random Spin Roulette**, **Needle-Drop SFX**, **Sleep Timer**, **Live Up Next Queue**, and **Matte / Dark Walnut / Brushed Silver Plinth Surfaces**.

---

## Experience & Features

### 1. 3D Record Shelf Browser
* **Perspective Shelf Geometry:** Oversized front-facing square cover in the center, adjacent covers tilted inward (`±54°`), and outer records stacked edge-on (`±82°`) like real vinyl sleeves on a shelf.
* **Top Search Bar, Filter Bar & Roulette Spin:** Filter across **All / Albums / Playlists / Recent / Liked / Demo**, search global Spotify songs/albums/playlists, or hit the dice icon for a roulette spin.
* **Tap to Flip Sleeve / Hold to Slide Vinyl Out & Spin:** Tap the centered cover to flip the 3D jacket to its back-cover tracklist; **tap & hold** to watch the vinyl disc slide smoothly out of the sleeve before dropping onto the turntable.

### 2. Immersive Desk Turntable
* **Keep Screen Awake + Full-Screen Immersive Desk Display:** Configurable screen wake lock, auto-hidden system bars, 5-second idle chrome fade, optional **Night-Desk Idle Dimmer**, and `12h / 24h` desk clock whisper.
* **Vinyl Lock & Clear Acrylic Dust-Cover:** Prevents accidental platter scratches while handling your tablet.
* **Two Vinyl Styles & Three Plinth Finishes:** Pair **Full-Bleed Picture Disc** or **Classic Grooved Vinyl** with **Minimal Matte**, **Dark Walnut**, or **Brushed Silver** plinth backdrops.
* **Blocky Architectural Tonearm + Analog Needle-Drop SFX:** Sculptural brushed-metal bottom-right tonearm with album-tinted counterweight & gimbal accents—tap to lift/drop or drag across groove rings to cue tracks.
* **Swipe-Up Tracklist, Live Queue & Deck Drawer (`^`):** Swipe up from the bottom-right tab for the **Tracklist** & **Live Up Next Queue**, **Spotify Connect Device Picker** (with `+ Wake This Tablet`), **Sleep Timer**, **Shuffle & Repeat**, **Master Volume**, **33⅓ / 45 RPM**, **±16% Quartz-Lock Pitch**, **Vinyl Warmth**, and stereo **VU meters**.

---

## Installing the Pre-Built APK

1. Download **`Scratchify-v3.1.0.apk`** from the [Releases](../../releases) page (or build locally with `./gradlew assembleRelease`).
2. Install on your Android tablet or phone (**Android 8.0+ / API 26+**).
3. Launch **Scratchify**—curated Demo pressings work immediately offline, or connect your Spotify account in Settings!

---

## Connecting Your Spotify Account (Optional)

Enter your own Spotify Client ID directly inside the app (no recompiling required):

1. Open the [Spotify Developer Dashboard](https://developer.spotify.com/dashboard) and create an app.
2. Under **Redirect URIs**, add:
   ```text
   scratchify://callback
   ```
   *(Note: `groovedeck://callback` is also accepted for backwards compatibility.)*
3. Copy your **Client ID**.
4. Tap the **Settings (gear)** icon in Scratchify, paste your Client ID, and tap **Sign In with Spotify** (or **Reconnect** if upgrading from v2.x to grant Recently Played & Library Save permissions).
5. Pick your tablet, PC, TV, or speaker in the **Spotify Connect Device Picker**, browse or search any record on the 3D shelf, and tap & hold to spin!

---

## Building & Testing Locally

```bash
# Run JVM unit tests (TurntablePhysics, ShelfGeometry, AlbumColorExtractor, RFC 7636 PKCE)
./gradlew testDebugUnitTest

# Build compact R8-shrunk release APK (~1.6 MB)
./gradlew assembleRelease
```
