# StreamFlix — Android & Fire TV IPTV Player

A Netflix-inspired IPTV player for **Android**, **Android TV**, and **Amazon Fire TV** built with **Kotlin**, **Jetpack Compose (Material 3)**, **Media3 ExoPlayer**, and **Room**.

Stream **Live TV**, **Movies**, and **Series** from **M3U / M3U8 playlists** and **Stalker / Ministra (MAG) Portals**, complete with smooth D-pad remote animations, Continue Watching resume support, personalized My List watchlists, Parental Controls, and seamless External Player handoff.

---

## Screenshots

### Home & Live TV (Fire TV / Android TV)
![StreamFlix Home Screen](docs/screenshots/home_tv.jpg)

### Built-in Media3 Player & Remote HUD
![StreamFlix Video Player](docs/screenshots/player_tv.jpg)

### M3U & Stalker Portal (MAG) Sources
![StreamFlix Sources and Stalker Portal](docs/screenshots/sources_stalker.jpg)

---

## Key Features

- **Netflix-Style Adaptive UI** — Smoothly expanding left Navigation Rail on Fire TV / Android TV / tablets and bottom navigation bar on phones, with spring-physics D-pad focus scaling.
- **Direct Live TV Playback** — Tap or press Select on any Live TV channel card to launch playback immediately, with `CH+/CH-`, `DPAD Up/Down`, and `0–9` numeric channel zapping.
- **Movies & Series Resume ("Continue Watching")** — Automatically saves playback progress on pause, scrub, periodic playback, and exit. Includes dedicated **Continue Watching** rows, red progress bars, remaining-time badges, and a **Start From Beginning** option.
- **M3U / M3U8 & Stalker Portal (MAG) Support** — Load playlists from HTTP(S) URLs, local files, or pasted M3U text, or connect Stalker/Ministra portals using Portal URL, MAC Address, Serial Number (`SN`), and `Device ID 1 & 2` with full MAG250 handshake, session cookies, and automatic HTTP 403 header-profile fallback.
- **Personalized Watchlist & Search** — Save Live TV channels, Movies, and Series to **My List** and filter across all loaded sources.
- **Parental Controls** — 4-digit SHA-256 PIN lock, Kids Safe Mode, and per-category locks.
- **External Player Integration** — Launch streams directly in VLC, MX Player, Nova Video Player, Kodi, Just Player, or the Android System Chooser.

---

## Prerequisites

- **JDK 21** (recommended) or JDK 17+
- **Android Studio** (Meerkat / Ladybug or newer) with **Android SDK 36** (`minSdk 24`, `targetSdk 36`)
- An **Android device**, **Android TV**, **Amazon Fire TV**, or **Android Emulator**

---

## How to Run the App

### 1. Clone the Repository

```bash
git clone <your-repository-url>
cd <your-repository-folder>
```

### 2. Run in Android Studio

1. Open **Android Studio** and select **File → Open**, then choose the project root directory.
2. Wait for Gradle Sync to finish automatically.
3. Select a connected Android phone, Android TV, Fire TV (via ADB), or emulator in the device dropdown.
4. Click **Run** (`Shift + F10` on Windows/Linux or `Ctrl + R` on macOS).

### 3. Build & Install via Command Line (Gradle)

#### Build Debug APK
```bash
./gradlew :app:assembleDebug
```
Output APK:
```
app/build/outputs/apk/debug/app-debug.apk
```

#### Build Release APK
```bash
./gradlew :app:assembleRelease
```
Output APK:
```
app/build/outputs/apk/release/app-release.apk
```

#### Install directly onto a connected Android / Fire TV device (ADB)
```bash
# Connect to Fire TV over Wi-Fi (enable ADB Debugging in Fire TV Settings → My Fire TV → Developer Options)
adb connect <FIRE_TV_IP>:5555

# Install the debug APK
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

### 4. Automated Versioned APK Releases via GitHub Actions

This repository includes `.github/workflows/build-release-apk.yml`, which stamps the Android `versionName` and monotonically increasing `versionCode` into every APK and publishes a **new versioned GitHub Release** automatically:
1. **On every push to `main` / `master`:** Automatically creates a new versioned release (`v1.1.<run_number>`) with `StreamFlix-v1.1.<run_number>.apk` attached and auto-generated release notes.
2. **On pushing a version tag** (for example `v1.2.0`):
   ```bash
   git tag v1.2.0
   git push origin v1.2.0
   ```
3. **On publishing a GitHub Release** or running **Build & Release StreamFlix APK** manually from the **Actions** tab with a custom version input.

---

## Connecting Your IPTV Sources

1. Open the app and go to **Sources**.
2. **M3U Playlist:** Enter your M3U/M3U8 URL, import a local `.m3u` file, or paste M3U content directly.
3. **Stalker Portal (MAG):** Switch to the **Stalker Portal (MAG)** tab and enter:
   - **Portal URL** (e.g., `http://your-portal.example/stalker_portal/server/load.php`)
   - **MAC Address** (e.g., `00:1A:79:XX:XX:XX`)
   - **Serial Number (SN)** *(optional — auto-derived from MAC if left blank)*
   - **Device ID 1 & Device ID 2** *(optional — auto-derived if left blank)*
4. Tap **Connect Stalker Portal** to sync Live TV, Movies, and Series.

---

## Fire TV / Android TV Remote Controls

| Remote Key | Action in Player |
| :--- | :--- |
| **OK / Select / Play-Pause** | Toggle Play/Pause & HUD |
| **DPAD Left / Right** (HUD hidden) | Seek `-10s` / `+10s` (Movies & Series) |
| **CH+ / CH-** or **DPAD Up / Down** | Zap to Next / Previous Live TV Channel |
| **0 – 9 Number Keys** | Direct Live TV Channel Dial |
| **Back** | Save resume progress & exit player |

---

## Running Unit Tests

```bash
./gradlew :app:testDebugUnitTest --tests com.example.ExampleUnitTest
```

---

## Tech Stack

- **UI:** Jetpack Compose, Material Design 3, Adaptive Navigation Rail / Bottom Bar
- **Video Engine:** AndroidX Media3 ExoPlayer (`media3-exoplayer`, `media3-exoplayer-hls`, `media3-datasource-okhttp`, `media3-ui`)
- **Networking & Images:** OkHttp 4, Coil 2
- **Local Storage:** Room Database (playlists, catalog, watchlist, playback resume progress) + Jetpack DataStore Preferences (parental PIN & settings)
- **Concurrency:** Kotlin Coroutines & StateFlow
