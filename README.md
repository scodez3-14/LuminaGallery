# Lumina Gallery

[![Latest Release](https://img.shields.io/github/v/release/scodez3-14/LuminaGallery?style=flat-square&color=8B7CFF)](https://github.com/scodez3-14/LuminaGallery/releases/latest)
[![Build Release](https://github.com/scodez3-14/LuminaGallery/actions/workflows/release.yml/badge.svg)](https://github.com/scodez3-14/LuminaGallery/actions/workflows/release.yml)

A modern, privacy-first Android gallery app built with Jetpack Compose, **iOS-inspired Liquid Glass** UI, ultra-smooth scrolling, deep visual customization, and **100% on-device AI** for People grouping, Scenes, Places, and Memories.

> **Download APK:** Grab the latest signed APK from [GitHub Releases](https://github.com/scodez3-14/LuminaGallery/releases/latest) (Android 11+ / `minSdk 30`).

---

## Highlights

### Liquid Glass UI & Deep Customization
- **Real-time Frosted Glass** powered by [Haze](https://github.com/chrisbanes/haze) with top-lit specular rims, subtle inner sheen, and soft edge fade scrims.
- **4 Glass Finishes**: `Clear`, `Frosted`, `Tinted`, and `Solid` — plus live sliders for **Blur Strength** (`0–48dp`), **Glass Opacity**, and **Corner Roundness**.
- **Themes & Accents**: `System`, `Light`, `Dark`, and `AMOLED Black` modes, **10 curated gradient accents**, plus Material You dynamic wallpaper color support.
- **iOS 26–Style Floating Navigation**: Compact floating Liquid Glass capsule (`Photos · Albums · For You`) with a spring-gliding active lens and detached circular `Search` orb (with an optional **Compact icon-only dock** mode).
- **Unified Editorial Top Bars**: Clean unboxed typography paired with grouped Liquid Glass action pills across every screen.

### Ultra-Smooth Browsing & Grid Controls
- **Hardware Thumbnail Pipeline**: Custom Coil 3 `MediaThumbFetcher` backed by Android's `MediaStore` thumbnail cache and a 30% in-memory bitmap cache for smooth 120Hz scrolling.
- **Pinch-to-Zoom Grid**: Two-finger pinch seamlessly resizes between 2 and 6 columns.
- **Fast Date Scroller**: Draggable thumb with a floating frosted-glass month/year pill.
- **Customizable Layout**: Square / Rounded / Soft tile shapes, configurable grid spacing, Day / Month / Year / None timeline grouping, album sorting (`Recent`, `Name`, `Count`), album pinning & hiding, and multi-select contextual glass dock.

### 100% On-Device AI & Memories
Zero cloud uploads — every model runs locally on your phone:
- **People Grouping**: ML Kit Face Detection + LiteRT **MobileFaceNet** (`192-d` normalized embeddings) with incremental clustering, face-centered circular avatars, naming, hiding, and adjustable matching strictness + one-tap re-clustering.
- **Scenes & Objects**: On-device ML Kit Image Labeling for searchable *Things & Scenes*.
- **Places**: Local EXIF GPS clustering with on-device reverse geocoding.
- **Memories & Story Player**: Auto-curated *On This Day*, *Trips*, *Weekends*, *Recent Highlights*, *People Spotlights*, *Rediscover*, and *Seasons* — playable in a full-screen Ken Burns story viewer with segmented progress bars, tap-to-skip, hold-to-pause, and Shuffle.
- **Instant Search**: Search across filenames, albums, detected scenes, named people, years, months, and quick filters (`videos`, `favorites`, `people`, `screenshots`, `gif`).

### Cinematic Photo & Video Viewer
- **Photos**: Pinch-to-zoom (up to `5×`), customizable double-tap zoom, swipe-down-to-dismiss, ambient blurred backdrop, Slideshow mode, and set-as-wallpaper.
- **Videos**: Media3 ExoPlayer rendered via `TextureView` (enabling live frosted blur over playing video), custom expanding scrub bar with floating timestamp pill, center frosted Play/Pause orb, double-tap `−10s` / `+10s` seek HUD, playback speed (`0.5×–2×`), Fit/Fill aspect ratio toggle, mute/loop, and auto-hiding controls.
- **EXIF & Smart Details Sheet**: Resolution, file size, storage path, camera/exposure metadata (aperture, shutter speed, ISO, focal length, GPS), and clickable People & Scene chips.

### Privacy & System Integration
- **Biometric App Lock** (fingerprint / face / device credential).
- **Screenshot Blocking** (`FLAG_SECURE` toggle).
- **30-Day Trash** via Android `MediaStore.createTrashRequest` (with restore support).
- Supports `ACTION_VIEW`, `ACTION_PICK`, and `ACTION_GET_CONTENT` intents.

---

## Tech Stack

| Layer | Technology |
|---|---|
| UI & Animations | Kotlin, Jetpack Compose, Material 3, Haze (`1.6.10`) |
| Image & Video Loading | Coil 3 (`coil-compose`, `coil-video`), Custom `MediaThumbFetcher` |
| Video Playback | AndroidX Media3 ExoPlayer (`TextureView`) |
| On-Device ML | ML Kit Face Detection, ML Kit Image Labeling, LiteRT (`MobileFaceNet`) |
| Persistence & Jobs | SQLite WAL (`IndexDb`), DataStore Preferences, WorkManager |
| Security & Metadata | AndroidX Biometric, ExifInterface, MediaStore APIs |

---

## Project Structure

```text
app/src/main/
├── assets/
│   └── mobilefacenet.tflite        # On-device face embedding model (112x112 -> 192-d)
├── java/com/lumina/gallery/
│   ├── LuminaApp.kt                # Application, Coil 3 MediaThumbFetcher, DI graph
│   ├── MainActivity.kt             # Edge-to-edge, permissions, FLAG_SECURE, BiometricPrompt
│   ├── data/
│   │   ├── Models.kt               # MediaItem, Album, Person, Memory, FaceBox
│   │   ├── MediaRepository.kt      # Fast MediaStore queries + ContentObserver
│   │   ├── Settings.kt             # DataStore Preferences for all customization options
│   │   └── IndexDb.kt              # Local SQLite database for faces, labels & locations
│   ├── ml/
│   │   ├── FaceEmbedder.kt         # LiteRT MobileFaceNet inference
│   │   ├── FaceClusterer.kt        # Cosine-similarity centroid clustering & re-clustering
│   │   ├── IndexWorker.kt          # Background WorkManager on-device indexing pipeline
│   │   ├── SmartIndex.kt           # State facade for People, Labels & indexing progress
│   │   └── MemoriesEngine.kt       # Date, event, trip, season & person memory curation
│   └── ui/
│       ├── MainViewModel.kt        # Timeline grouping, search, places & memories flows
│       ├── LuminaRoot.kt           # Navigation shell, MediaStore IntentSender actions
│       ├── MediaActions.kt         # Share, Trash/Delete, Favorite, Wallpaper, EXIF reader
│       ├── theme/Theme.kt          # Themes, 10 gradient accents & Liquid Glass color tokens
│       ├── components/             # Glass, TopBars, FloatingNav, MediaGrid, FaceAvatar
│       └── screens/                # Photos, Albums, Explore, Search, Collection, Settings, Viewer, MemoryPlayer
└── res/
    └── layout/view_video_player.xml # TextureView-backed Media3 PlayerView
```

---

## Building from Source

### Requirements
- **Android Studio** (or CLI with **JDK 17+**)
- **Android SDK 36** (`minSdk = 30`, `compileSdk = 36`, `targetSdk = 36`)

### Build & Install
```bash
# Clone the repository
git clone https://github.com/scodez3-14/LuminaGallery.git
cd LuminaGallery

# Build debug APK
./gradlew :app:assembleDebug

# Build minified release APK (signed with local debug keystore by default)
./gradlew :app:assembleRelease

# Install onto a connected device via ADB
adb install -r -g app/build/outputs/apk/release/app-release.apk
```

---

## License

MIT License — feel free to use, customize, and extend.
