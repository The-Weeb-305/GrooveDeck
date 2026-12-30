# Scratchify — Minimalist 3D Record Shelf & Vinyl Turntable for Android Tablets

**Scratchify** is a native **Kotlin + Jetpack Compose** Android application crafted for tablets and large screens. It pairs an oversized **3D Cover-Flow Record Shelf** with an always-awake **Immersive Desk Turntable**—powered by **Spotify Connect (Library, Global Catalog Search, Recently Played, Liked Songs, Live Queue & Device Switching)** and a zero-setup offline **Demo Vinyl Scratch Engine**.

---

## What's New in v3.0.0

* **Full Album Cover Theme:** Real dominant & secondary colors are dynamically extracted from every Spotify album/playlist cover and smoothly tint the ambient glow, sliders, active filter pills, stereo VU meters, and tonearm counterweight/gimbal rings.
* **180° 3D Back-Cover Sleeve Flip:** Tap the centered record jacket on the shelf to flip it 180° in 3D and read its numbered back-cover tracklist, save/remove it from your Spotify Library (`♥`), or tap **SPIN**.
* **Global Song, Album & Playlist Search:** Search across your library and the entire Spotify catalog—including individual **Songs** (which load their parent LP directly on that track).
* **Recently Played, Liked Songs & Random Spin Roulette:** Browse **Recent** and **Liked** tabs when connected to Spotify, tap the **Random Spin (dice)** button for a roulette fling, or hide Demo records completely in Settings.
* **"Now Spinning" Mini Vinyl Sleeve Stand:** Displays the square LP cover leaning on a minimalist stand in the right-side deck space alongside a subtle **Up Next** track whisper.
* **Tactile Deck Upgrades & Expanded Settings:** Synthesized analog **Needle-Drop SFX**, **Sleep Timer** (`15m / 30m / 60m / End LP`), **Live Up Next Queue** tab, selectable **Plinth Surfaces** (`Matte / Dark Walnut / Brushed Silver`), **Platter Spin Feel** (`Realistic / Slow Drift`), configurable **Idle Desk Clock** (`Off / 12h / 24h`), **Auto-Play on Load**, **Haptics**, **Keep Screen Awake**, and **Immersive Full-Screen** toggles.

---

## Experience & Features

### 1. 3D Record Shelf Browser
* **Perspective Shelf Geometry:** Oversized front-facing square cover in the center, adjacent covers tilted inward (`±54°`), and outer records stacked edge-on (`±82°`) like real vinyl sleeves on a shelf.
* **Top Search Bar, Filter Bar & Roulette Spin:** Filter across **All / Albums / Playlists / Recent / Liked / Demo**, search global Spotify songs/albums/playlists, or hit the dice icon for a roulette spin.
* **Tap to Flip Sleeve / Hold to Slide Vinyl Out & Spin:** Tap the centered cover to flip the 3D jacket to its back-cover tracklist; **tap & hold** to watch the vinyl disc slide smoothly out of the sleeve before dropping onto the turntable.

### 2. Immersive Desk Turntable
* **Keep Screen Awake + Full-Screen Immersive Desk Display:** Configurable screen wake lock, auto-hidden system bars, 5-second idle chrome fade, and `12h / 24h` desk clock whisper.
* **Two Vinyl Styles & Three Plinth Finishes:** Pair **Full-Bleed Picture Disc** or **Classic Grooved Vinyl** with **Minimal Matte**, **Dark Walnut**, or **Brushed Silver** plinth backdrops.
* **Blocky Architectural Tonearm + Analog Needle-Drop SFX:** Sculptural brushed-metal bottom-right tonearm with album-tinted counterweight & gimbal accents—tap to lift/drop or drag across groove rings to cue tracks.
* **Swipe-Up Tracklist, Live Queue & Deck Drawer (`^`):** Swipe up from the bottom-right tab for the **Tracklist** & **Live Up Next Queue**, **Spotify Connect Device Picker** (with `+ Wake This Tablet`), **Sleep Timer**, **Shuffle & Repeat**, **Master Volume**, **33⅓ / 45 RPM**, **±16% Quartz-Lock Pitch**, **Vinyl Warmth**, and stereo **VU meters**.

---

## Installing the Pre-Built APK

1. Download **`Scratchify-v3.0.0.apk`** from the [Releases](../../releases) page (or build locally with `./gradlew assembleRelease`).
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
