# CutePics Walls

A native Android **Wallpaper Studio, Offline Vault, and Ambient Screensaver** built with **Kotlin**, **Jetpack Compose (Material 3)**, **Retrofit**, **Glide**, **Room**, and **DataStore**. Designed for instant image-first browsing from [`https://cutepics.24x7.hk/`](https://cutepics.24x7.hk/), Play Protect compliance, and automated signed release builds via GitHub Actions.

---

## Features

### 1. Direct Image-First Explore Gallery
- **Zero-Distraction Feed**: Wallpapers render immediately below the slim sticky header and dynamic category filter bar—no bulky hero banners.
- **Full-Post Multi-Strategy Image Fetching (Retrofit + OkHttp + Moshi)**: Automatically extracts all images from posts across WordPress REST API (`_embed=1`), Blogger JSON feeds, WordPress Media endpoints, generic JSON APIs, and concurrent HTML post crawling on `https://cutepics.24x7.hk/`.
- **Pull-to-Refresh & Search**: Swipe down to refresh the feed or filter by dynamic categories and search queries.
- **Floating Go-To-Top Button**: Smoothly appears after scrolling down in Explore and Offline Vault grids to jump back to the top.
- **Responsive Adaptive Layout**: Dynamically switches from a 2-column masonry grid with Bottom Navigation on phones to 3–4 columns with a Navigation Rail on tablets and foldables.

### 2. Android Wallpaper Studio & Live Phone Simulator
- **True Mobile Screen Simulator**: Realistic hardware bezel previewing wallpapers behind the Android status bar, punch-hole camera cutout, lock-screen clock, themed Google Search pill, app icon grid, and gesture navigation bar.
- **Home vs. Lock Screen Switcher**: Toggle live between Home Screen and Lock Screen previews, with tappable stacked/compact lock clocks and interactive themed notification chips.
- **Safe-Zone Overlays**: Dashed visual guides highlighting the **Camera Zone**, **Clock / Widget Safe Zone**, and **Bottom Dock Safe Margin** so key artwork details are never obscured.
- **Target Device Presets**:
  - **Google Pixel** (`20:9`, `1080×2400`)
  - **Samsung Galaxy Ultra** (`19.5:9`, `1440×3120`)
  - **Standard Mobile** (`16:9`, `1080×1920`)
  - **Tablet / Foldable** (`1:1`, `2000×2000`)
- **Full-Screen Pinch-to-Zoom Mode**: Switch between Phone Studio and full-bleed pinch/double-tap zoom preview anytime.

### 3. Material You Dynamic Theming
- **Real-Time Pixel Color Quantization**: Samples wallpaper pixels on-device to extract a harmonious 5-color Material You palette (**Primary**, **Secondary**, **Accent**, **Surface**, **Text**).
- **Live Recolored Simulator UI**: Clock widget, Google Search pill, app icons, and notification chips automatically recolor to match the active wallpaper.
- **Tap-to-Copy Hex Codes**: Tap any extracted color swatch to copy its exact `#RRGGBB` Hex value to the clipboard.

### 4. Aesthetic Photo Filters & Dual-Screen Icon Blur
- **5 Built-In Filter Presets** (live previewed and baked into applied wallpapers):
  - **Normal** — Original untouched colors
  - **AMOLED True Black** — Deep contrast and zero-backlight black levels
  - **Retro Film Grain** — Warm vintage tones with subtle procedural film grain
  - **Soft Glow Bloom** — Ethereal pastel luminance lift
  - **Cyber Vivid** — High-saturation neon contrast pop
- **Dual-Screen Icon Blur**: Optional Gaussian-style blur applied exclusively to the **Home Screen** (`FLAG_SYSTEM`) so launcher icons stay effortlessly legible, while keeping the **Lock Screen** (`FLAG_LOCK`) crystal sharp.
- **Flexible Apply Targets**: Set to Home Screen, Lock Screen, Home & Lock Screens, or launch Android's native System Crop & Set flow.

### 5. Ambient Fullscreen Slideshow & Android System Screensaver (`DreamService`)
- **Ambient Fullscreen Slideshow**: Smooth Ken Burns pan/zoom motion with crossfade transitions and a real-time Clock & Date HUD.
- **Interactive Slideshow Controls**: Switch speed (`3s`, `5s`, `10s`), pause/play, toggle random shuffle, skip slides, or tap **"Set This Wallpaper Now"** directly from the slideshow.
- **Native Android `DreamService`**: Register `CutePicsDreamService` in Android System Display → Screen Saver settings to run offline wallpapers while charging or docked.

### 6. Native Share Sheet & Social Sharing
- **Direct Image File Sharing**: Shares high-resolution image files via Android's native share sheet (`Intent.ACTION_SEND` + scoped `FileProvider`) for WhatsApp, Telegram, Instagram, Discord, and more.
- **Instant Link Copy & Quick Social Share**: Copy the direct HTTPS image link to the clipboard or launch quick-share intents for WhatsApp, Telegram, X / Twitter, and Reddit.

### 7. Dual-Layer Offline Storage & Data Optimization
- **Advanced Glide Memory + Disk Cache + Room Index**: 3-screen LRU memory cache, OkHttp3 network integration, persistent Room `cached_gallery` metadata index, and a dedicated local Offline Vault (`saved_wallpapers`) for instant offline gallery loading.
- **One-Tap Album Pre-Caching**: Pre-cache the current Explore album offline for zero-cellular-data browsing.
- **Configurable Storage Quota Cap**: Choose `50 MB`, `100 MB`, `250 MB`, or `500 MB` disk cache limits with automatic **LRU (Least Recently Used)** pruning.
- **Resolution Quality Switcher**: Pick between **Ultra HD (Original)**, **FHD 1080p**, and **Data Saver (720p)**.
- **Backup & Restore Favorites (`.json`)**: Export or import bookmarked wallpapers as portable `.json` files via Android's zero-permission Storage Access Framework (`CreateDocument` / `OpenDocument`).
- **Zero-Permission MediaStore Download & Photo Picker Import**: Export wallpapers to `Pictures/CutePics Walls` via Scoped MediaStore and import device photos via Android Photo Picker.

### 8. True AMOLED Dark & Crisp Light Modes
- **Header Theme Toggle + System Auto Mode**: Instantly toggle Day/Night mode from any top header bar or pick Day / Night / Auto in Settings, persisted via Jetpack DataStore Preferences.
- **True Black OLED Palette**: Pure `#000000` AMOLED canvas with high-contrast elevated cards in Dark Mode and airy warm ivory surfaces in Light Mode.

### 9. Branded Header, Footer & Sandboxed Ad Slot
- Consistent branded top header and scrollable gallery footer featuring a sandboxed `468×60` HTTPS-only WebView ad slot (no JS bridges, no local file/content access, gesture-gated external HTTPS links).

---

## Tech Stack & Architecture

- **Architecture**: MVVM + Unidirectional Data Flow (`StateFlow` / `SharedFlow` + Repository pattern)
- **UI**: Jetpack Compose + Material Design 3 + Edge-to-Edge (`enableEdgeToEdge()`) + Bundled Google Fonts (`Plus Jakarta Sans` & `DM Sans`)
- **Networking**: Retrofit 2 + OkHttp 3 + Moshi (HTTPS-only via `network_security_config.xml`)
- **Image Loading & Caching**: Glide 4 + `glide-compose` + `okhttp3-integration` + custom LRU quota manager
- **Persistence**: Room Database (v2 with `MIGRATION_1_2`) + Jetpack DataStore Preferences + Scoped MediaStore + SAF
- **System Integration**: `WallpaperManager`, `DreamService`, `FileProvider`, `ActivityResultContracts.PickVisualMedia`

---

## Google Play Protect & Security Compliance

- **HTTPS-Only Traffic**: `android:usesCleartextTraffic="false"` and strict `res/xml/network_security_config.xml`.
- **Least-Privilege Permissions**: Only `INTERNET`, `ACCESS_NETWORK_STATE`, `SET_WALLPAPER`, `SET_WALLPAPER_HINTS`, and legacy `WRITE_EXTERNAL_STORAGE` capped at `maxSdkVersion="28"`. No broad media permissions (`READ_MEDIA_IMAGES` / `READ_EXTERNAL_STORAGE`) and no `QUERY_ALL_PACKAGES`.
- **Non-Exported `FileProvider`**: Restricted strictly to scoped wallpaper sharing and system cropping via `res/xml/file_paths.xml`.
- **Zero Dynamic Code Loading**: Pure compiled Kotlin & Jetpack Compose with ProGuard rules configured in `app/proguard-rules.pro`.

---

## Local Build & Testing

Requires **JDK 21** and **Gradle 9.3.1** (or Android Studio Meerkat / Narwhal+).

```bash
# Decode debug keystore once after cloning (gitignored binary file)
base64 --decode debug.keystore.base64 > debug.keystore

# Build Debug APK
gradle :app:assembleDebug

# Run Unit Tests
gradle :app:testDebugUnitTest

# Run Android Lint (security & Play Policy checks)
gradle :app:lintDebug
```

---

## Automated CI/CD (GitHub Actions Auto Signed APK Release)

The workflow at `.github/workflows/android-release.yml` automatically runs on every push to `main`/`master`, every `v*` version tag, and manual `workflow_dispatch` runs:

1. **Unit Tests & Lint Job** (JDK 21 + latest Gradle): Runs `:app:testDebugUnitTest` and `:app:lintDebug` and uploads test & lint HTML reports.
2. **Build & Auto-Publish Signed Release Job**: Signs and builds `CutePicsWalls-<tag>-signed.apk` and `CutePicsWalls-<tag>-play-store.aab`, verifies the APK signature with `apksigner`, generates `SHA256SUMS.txt`, deletes the temporary keystore, uploads workflow artifacts, and **automatically publishes a GitHub Release** (using your `v*` tag or auto-versioned `v1.0.<run_number>`).

### Production Google Play Signing Secrets (Recommended)
Add these secrets under **Repository Settings → Secrets and variables → Actions** (see `PLAY_STORE_AND_CI_GUIDE.md` for keystore generation steps):

| Secret Name | Description |
| --- | --- |
| `KEYSTORE_BASE64` | Base64-encoded `.jks` upload keystore (`base64 -w 0 my-upload-key.jks`) |
| `STORE_PASSWORD` | Keystore password |
| `KEY_PASSWORD` | Upload key (`upload` alias) password |

*(Before production secrets are added, the workflow signs releases using the repository's consistent CI keystore so auto-published GitHub Releases still deliver installable signed APKs immediately.)*
