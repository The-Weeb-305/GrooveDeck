# Scratchify — Minimalist 3D Record Shelf & Vinyl Turntable for Android Tablets

**Scratchify** is a native **Kotlin + Jetpack Compose** Android application crafted for tablets and large screens. It pairs an oversized **3D Cover-Flow Record Shelf** with an always-awake **Immersive Desk Turntable**—powered by **Spotify Connect (Albums + Playlists + Device Switching)** and a zero-setup offline **Demo Vinyl Scratch Engine**.

---

## Experience & Features

### 1. 3D Record Shelf Browser
* **Perspective Shelf Geometry:** Oversized front-facing square cover in the center, adjacent covers tilted inward (`±54°`), and outer records stacked edge-on (`±82°`) like real vinyl sleeves on a shelf.
* **Top Search Bar & Filter Pill:** Filter live by album, playlist, artist, genre, or track title across **All / Albums / Playlists / Demo**.
* **Roulette Fast-Swipe Physics:** Drag slowly to browse one record at a time, or **flick fast** to send the shelf spinning with decelerating momentum & haptic ticks onto an almost-random pick.
* **Tap for Info / Hold to Slide Vinyl Out & Spin:** Tap the centered cover to reveal clean album/playlist metadata; **tap & hold** to watch the vinyl disc slide smoothly out of the right edge of the sleeve before dropping straight onto the turntable.

### 2. Immersive Desk Turntable
* **Keep Screen Awake + Full-Screen Immersive Mode:** Keeps your tablet display awake (`FLAG_KEEP_SCREEN_ON`), hides Android system bars, auto-fades corner chrome after 5 seconds idle, and whispers a clean **Desk Clock & Date** in the top-right corner.
* **Two Vinyl Styles (in Settings):** Switch anytime between **Full-Bleed Picture Disc** and **Classic Grooved Vinyl** with a spinning center album label.
* **Blocky Architectural Tonearm:** Sculptural brushed-metal bottom-right tonearm with machined gimbal pedestal, knurled counterweight, and chunky cartridge headshell landing directly on the grooves—tap to lift/drop or drag to cue.
* **Upper-Right Now Playing & Transport:** Clean Track Name, Album Name, scrubbable `0:00 —— 3:40` timeline, and **Previous / Play-Pause / Next** buttons.
* **Direct Vinyl Touch Physics:** Touch & hold the vinyl to brake, spin forward or backward to scrub or **live DJ scratch**, or tap any groove ring to drop the needle straight onto that track.
* **Swipe-Up Tracklist & Deck Drawer (`^`):** Swipe up from the bottom-right tab for the Tracklist, **Spotify Connect Device Picker**, **Shuffle & Repeat (`Off / Album / Track`)**, **Master Volume Slider**, **33⅓ / 45 RPM**, **±16% Quartz-Lock Pitch Tempo**, **Analog Vinyl Warmth**, and live stereo **VU meters**.
* **Light & Dark Mode + Dynamic Album Ambient Glow:** Switch between Dark Studio and Light Gallery themes in Settings.

---

## Installing the Pre-Built APK

1. Download **`Scratchify-v2.0.0.apk`** from the [Releases](../../releases) page (or build locally with `./gradlew assembleRelease`).
2. Install on your Android tablet or phone (**Android 8.0+ / API 26+**).
3. Launch **Scratchify**—the 7 curated Demo Albums & Playlists work immediately offline with real-time vinyl audio & scratching!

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
4. Tap the **Settings (gear)** icon in Scratchify, paste your Client ID, and tap **Sign In with Spotify**.
5. Pick your tablet, PC, TV, or speaker in the **Spotify Connect Device Picker**, browse your **Albums** and **Playlists** on the 3D shelf, and tap & hold to spin!

---

## Building & Testing Locally

```bash
# Run JVM unit tests (TurntablePhysics, ShelfGeometry, RFC 7636 PKCE)
./gradlew testDebugUnitTest

# Build compact R8-shrunk release APK (~1.5 MB)
./gradlew assembleRelease
```
