# GrooveDeck — Minimalist 3D Record Shelf & Picture-Disc Turntable for Android Tablets

**GrooveDeck** is a native **Kotlin + Jetpack Compose** Android application designed for tablets and large screens. It pairs a **3D Cover-Flow Record Shelf** with an ultra-clean **Full-Bleed Picture-Disc Turntable**—powered by **Spotify Connect (Albums + Playlists)** and a zero-setup offline **Demo Vinyl Scratch Engine**.

---

## Experience & Gestures

### 1. 3D Record Shelf Browser
* **Perspective Shelf Geometry:** One large front-facing square cover in the center, adjacent covers tilted inward (`±54°`), and outer records stacked edge-on (`±82°`) like real vinyl sleeves on a shelf.
* **Roulette Fast-Swipe Physics:** Drag slowly to browse one record at a time, or **flick fast** to send the shelf spinning with decelerating momentum & haptic clicks so it lands almost randomly.
* **Tap for Info / Hold to Spin:** Tap the centered cover to reveal clean album/playlist metadata; **tap & hold** to drop the record onto the turntable.
* **Dynamic Album Ambient Glow:** Matte obsidian backdrop softly tints to match the centered album's colors.
* **Unified Filter Pill:** Filter cleanly across **All / Albums / Playlists / Demo**.

### 2. Ultra-Clean Picture-Disc Turntable
* **Full-Bleed Picture Disc:** Album/playlist artwork fills the entire spinning vinyl surface with realistic pressed micro-grooves, per-track lead-in bands, sweeping studio light sheen, and a brushed steel center spindle.
* **Direct Vinyl Touch Physics:** Touch & hold the vinyl to brake, spin forward or backward to scrub or **live DJ scratch**, or tap any groove ring to drop the needle straight onto that track.
* **Bottom-Right Articulated Tonearm:** Tap to lift/drop the needle, or drag across the record grooves to cue.
* **Swipe-Up Tracklist & Deck Drawer (`^`):** Keeps the turntable screen completely uncluttered until you swipe up from the bottom-right tab to pick tracks or tweak **33⅓ / 45 RPM**, **±16% Quartz-Lock Pitch Tempo**, **Analog Vinyl Warmth**, and live stereo **VU meters**.

---

## Architecture

```mermaid
flowchart LR
    SHELF["RecordShelfScreen\n(3D Cover-Flow + Roulette Fling + Haptics)"]
    PLAYER["MinimalTurntableScreen\n(Picture-Disc Canvas + Bottom-Right Tonearm + Swipe-Up Drawer)"]
    VM["TurntableViewModel\n(60fps Physics Loop & StateFlow)"]
    PHYS["TurntablePhysics & ShelfGeometry\n(Angular Drag, Torque Inertia, 3D Transforms)"]
    AUDIO["VinylAudioEngine\n(AudioTrack Fractional Resampler + Synth + Crackle)"]
    SPOT["SpotifyAuthManager & SpotifyApiClient\n(OAuth 2.0 PKCE + Albums/Playlists/Connect API)"]

    SHELF <--> VM
    PLAYER <--> VM
    VM --> PHYS
    VM --> AUDIO
    VM --> SPOT
```

---

## Installing the Pre-Built APK

1. Download **`GrooveDeck-v1.1.0.apk`** from the [Releases](../../releases) page (or build locally with `./gradlew assembleRelease`).
2. Install on your Android tablet or phone (**Android 8.0+ / API 26+**).
3. Launch **GrooveDeck**—the 7 curated Demo Albums & Playlists work immediately offline with real-time vinyl audio & scratching!

---

## Connecting Your Spotify Account (Optional)

Enter your own Spotify Client ID directly inside the app (no recompiling required):

1. Open the [Spotify Developer Dashboard](https://developer.spotify.com/dashboard) and create an app.
2. Under **Redirect URIs**, add:
   ```text
   groovedeck://callback
   ```
3. Copy your **Client ID**.
4. Tap the **Settings (gear)** icon in the top-right corner of GrooveDeck, paste your Client ID, and tap **Sign In with Spotify**.
5. Open Spotify on your tablet (or any Spotify Connect speaker/device) so Spotify has an active playback device, then browse your **Albums** and **Playlists** on the 3D shelf and tap & hold to spin!

---

## Building & Testing Locally

```bash
# Run JVM unit tests (TurntablePhysics, ShelfGeometry, RFC 7636 PKCE)
./gradlew testDebugUnitTest

# Build compact R8-shrunk release APK (~1.5 MB)
./gradlew assembleRelease
```
