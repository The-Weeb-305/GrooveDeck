# Scratchify — Minimalist 3D Record Shelf & Vinyl Turntable for Android Tablets

**Scratchify** is a native **Kotlin + Jetpack Compose** Android application crafted for tablets and large screens. It pairs an oversized **3D Cover-Flow Record Shelf** with an always-awake **Immersive Desk Turntable**—powered by **Spotify Connect (Library, Global Catalog Search, Recently Played, Liked Songs, Live Queue & Device Switching)** and a zero-setup offline **Demo Vinyl Scratch Engine**.

---

## What's New in v3.2.0

* **Android `MediaSession` & Lock-Screen / Bluetooth Controls:** Native Android `MediaSession` and `MediaStyle` playback card integration for Bluetooth headphone Play/Pause/Next/Previous buttons, hardware keyboard media keys, and lock-screen / Quick Settings controls.
* **Swipe Track Title to Skip:** Swipe left or right across the upper Now Playing track title block for eyes-free **Next / Previous** track skipping with spring-back feedback and optional haptics.
* **Left / Right Turntable Layout Flip:** Swap whether the turntable sits on the **Left (`Deck Left`)** or **Right (`Deck Right`)** side of the tablet screen in Settings to match your charging cable or desk stand setup.
* **Minimal Spin Log:** Compact card in Settings tracking **Records Spun**, total **Needle Time**, and your top 3 **Most-Spun Records**.
* **Zero-Overlap Responsive Tablet & Portrait Layout:** Strict separated Deck and Companion zones on the turntable, dynamic remaining-height sleeve sizing, collapsible drawer **Deck Tuning**, and a 3-band non-overlapping Record Shelf layout across landscape, split-screen, and portrait orientations.

### Highlights from v3.0 & v3.1
* **Time-Synced Lyrics Sleeve Flip & Tap-to-Cue**, **Vinyl Lock + Clear Acrylic Dust-Cover**, **Floating "Now Spinning" Shelf Mini-Bar**, **Night-Desk Idle Dimmer**, and **Spotify Shuffle Track-Title Sync**.
* **Full Album Cover Theme**, **180° 3D Back-Cover Sleeve Flip**, **Global Song/Album/Playlist Search**, **Recent & Liked Tabs**, **Random Spin Roulette**, **Needle-Drop SFX**, **Sleep Timer**, **Live Up Next Queue**, and **Matte / Dark Walnut / Brushed Silver Plinth Surfaces**.

---

## Experience & Features

### 1. 3D Record Shelf Browser
* **Perspective Shelf Geometry:** Oversized front-facing square cover in the center, adjacent covers tilted inward (`±54°`), and outer records stacked edge-on (`±82°`) like real vinyl sleeves on a shelf.
* **Top Search Bar, Filter Bar & Roulette Spin:** Filter across **All / Albums / Playlists / Recent / Liked / Demo**, search global Spotify songs/albums/playlists, or hit the dice icon for a roulette spin.
* **Tap to Flip Sleeve / Hold to Slide Vinyl Out & Spin:** Tap the centered cover to flip the 3D jacket to its back-cover tracklist; **tap & hold** to watch the vinyl disc slide smoothly out of the sleeve before dropping onto the turntable.

### 2. Immersive Desk Turntable
* **Keep Screen Awake + Full-Screen Immersive Desk Display:** Configurable screen wake lock, auto-hidden system bars, 5-second idle chrome fade, optional **Night-Desk Idle Dimmer**, and `12h / 24h` desk clock whisper.
* **Vinyl Lock, Clear Acrylic Dust-Cover & Left/Right Layout Flip:** Prevents accidental platter scratches and adapts to left- or right-handed desk setups.
* **Two Vinyl Styles & Three Plinth Finishes:** Pair **Full-Bleed Picture Disc** or **Classic Grooved Vinyl** with **Minimal Matte**, **Dark Walnut**, or **Brushed Silver** plinth backdrops.
* **Blocky Architectural Tonearm + Analog Needle-Drop SFX:** Sculptural brushed-metal tonearm with album-tinted counterweight & gimbal accents—tap to lift/drop or drag across groove rings to cue tracks.
* **Swipe-Up Tracklist, Live Queue & Deck Drawer (`^`):** Swipe up for the **Tracklist** & **Live Up Next Queue**, **Spotify Connect Device Picker** (with `+ Wake This Tablet`), **Shuffle & Repeat**, **Master Volume**, **33⅓ / 45 RPM**, and collapsible **Deck Tuning** (**Sleep Timer**, **±16% Quartz-Lock Pitch**, **Vinyl Warmth**).

---

## Installing the Pre-Built APK

1. Download **`Scratchify-v3.2.0.apk`** from the [Releases](../../releases) page (or build locally with `./gradlew assembleRelease`).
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
