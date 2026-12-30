# GrooveDeck — Tactile Hi-Fi Vinyl Turntable for Android Tablets

**GrooveDeck** is a native **Kotlin + Jetpack Compose** Android application designed for tablets and large screens. It turns your **Spotify Saved Albums** (or built-in offline **Demo Pressings**) into collectible vinyl records on a mid-century hi-fi direct-drive turntable that you can physically spin, hold, scrub, and scratch.

---

## Highlights

* **Tablet-First Studio Console:** Two-pane landscape layout (`>= 800dp`) pairing a full walnut-and-aluminum turntable plinth on the left with a tactile vinyl record crate & tracklist drawer on the right (cleanly adapts to portrait phones as well).
* **Interactive Spinning Vinyl & Tonearm (`Compose Canvas`):**
  * Machined platter with 72 rotating strobe dots, red Technics-style strobe lamp, micro-grooves, per-track lead-in separator rings, dynamic specular light reflections, and rotating center album artwork.
  * **Direct Rotational Touch Physics:** Place your finger on the record to hold it still, spin it forward/backward to scrub, or scratch in real time.
  * **Draggable Articulated S-Shaped Tonearm:** Tap or drag the headshell across the grooves to drop the needle onto any track, or lift it off to pause.
* **Built-In Demo Deck with Real-Time Vinyl Audio Engine (`AudioTrack`):**
  * Works out of the box with **zero account setup**—ideal for recruiters and quick demos.
  * Procedurally synthesizes 4 distinct multi-track vinyl pressings (*Midnight Velvet*, *Neon Expressway*, *Kyoto Rain*, *Solaris Dub*) into stereo PCM buffers and resamples them dynamically so **real-time reverse DJ scratching, motor spin-up/spin-down pitch glide, 33⅓ / 45 RPM speed shifts, ±16% pitch tempo fader, and analog vinyl crackle** all affect the live audio!
  * Live **Dual Analog VU Meters** driven by stereo RMS amplitude.
* **Spotify Connect & Saved Albums Integration (OAuth 2.0 PKCE + Web API):**
  * Authenticate securely via **RFC 7636 PKCE** using Android Custom Tabs (`groovedeck://callback`)—no client secret shipped in the APK.
  * Fetches your Spotify Saved Albums (`GET /v1/me/albums`) and renders each album sleeve with a colored vinyl pressing peeking out of the cardboard jacket.
  * Controls active Spotify Connect playback (`play`, `pause`, `seek`) directly from the platter and tonearm.

---

## Architecture

```mermaid
flowchart LR
    UI["Jetpack Compose Tablet UI\n(TurntablePlatterStage, AnalogControls, VinylCratePanel)"]
    VM["TurntableViewModel\n(60fps Physics Loop & StateFlow)"]
    PHYS["TurntablePhysics\n(Angular Drag, Torque Inertia, Groove Geometry)"]
    AUDIO["VinylAudioEngine\n(AudioTrack Fractional Resampler + Synth + Crackle)"]
    AUTH["SpotifyAuthManager\n(OAuth 2.0 PKCE + Custom Tabs)"]
    API["SpotifyApiClient\n(OkHttp + Web API /me/albums & /me/player)"]

    UI <--> VM
    VM --> PHYS
    VM --> AUDIO
    VM --> AUTH
    VM --> API
    AUTH --> API
```

---

## Installing the Pre-Built APK

1. Download **`GrooveDeck-v1.0.0.apk`** from the [Releases](../../releases) page (or build it locally with `./gradlew assembleRelease`).
2. Transfer the APK to your Android tablet or phone (Android 8.0 / API 26+).
3. Open the APK and allow installing from unknown sources when prompted.
4. Launch **GrooveDeck**—Demo Deck works immediately!

---

## Connecting Your Spotify Account (Optional)

Because Spotify’s Personal Developer tier caps apps at 5 allowlisted users and requires a Premium account for playback control, GrooveDeck lets you enter your own Spotify Client ID directly inside the app (no recompiling required):

1. Open the [Spotify Developer Dashboard](https://developer.spotify.com/dashboard) and create an app.
2. Under **Redirect URIs**, add:
   ```text
   groovedeck://callback
   ```
3. Copy your **Client ID**.
4. In GrooveDeck, tap the **Settings (gear)** icon, paste your Client ID, and tap **Sign In with Spotify**.
5. Open Spotify on your tablet (or any Spotify Connect speaker/device) so Spotify has an active playback device, then switch the top tab to **SPOTIFY** and drop the needle!

*(Alternatively, copy `local.properties.example` to `local.properties` and set `SPOTIFY_CLIENT_ID=...` before running `./gradlew assembleDebug`.)*

---

## Building & Testing Locally

```bash
# Run JVM unit tests (TurntablePhysics + RFC 7636 PKCE test vectors)
./gradlew testDebugUnitTest

# Build debug APK -> app/build/outputs/apk/debug/app-debug.apk
./gradlew assembleDebug
```

## Tech Stack

* **Kotlin 2.0** & **Jetpack Compose** (Material 3, Custom `Canvas`, gesture `pointerInput`, spring animations)
* **Android `AudioTrack`** (44.1 kHz stereo real-time PCM fractional-rate resampling & procedural vinyl DSP)
* **OkHttp 4** & **AndroidX Browser (Custom Tabs)** for Spotify OAuth 2.0 PKCE + Web API
* **Coil** for async album cover artwork loading
* **JUnit 4** & **GitHub Actions** CI for automated testing and APK builds
