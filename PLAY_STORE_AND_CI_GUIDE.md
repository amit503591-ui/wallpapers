# CutePics Walls — GitHub Actions Signing & Google Play Protect Guide

## 1. Automated Signed Release Builds (GitHub Actions)

The workflow in `.github/workflows/android-release.yml` automatically runs unit tests, Android Lint, builds both a signed **Release APK** (`app-release.apk`) and a signed **Android App Bundle** (`app-release.aab` for Google Play), and verifies the APK signature using `apksigner`.

### Generate an Upload Keystore (once)
Ensure the key alias is `upload` (matching `app/build.gradle.kts`):
```bash
keytool -genkey -v \
  -keystore upload-keystore.jks \
  -keyalg RSA -keysize 2048 -validity 10000 \
  -alias upload
```

### Encode Keystore to Base64
```bash
base64 -w 0 upload-keystore.jks > keystore.b64
```

### Configure GitHub Repository Secrets
In GitHub → **Settings → Secrets and variables → Actions**, add:
- `KEYSTORE_BASE64`: Contents of `keystore.b64`
- `STORE_PASSWORD`: Your keystore password
- `KEY_PASSWORD`: Your `upload` key password

Push to `main` or create a tag (e.g., `git tag v1.0.0 && git push origin v1.0.0`) to trigger a signed release build.

---

## 2. Google Play Protect & Play Console Compliance Built-In

- **Least-Privilege Permissions**: Only `INTERNET`, `ACCESS_NETWORK_STATE`, `SET_WALLPAPER`, `SET_WALLPAPER_HINTS`, and legacy `WRITE_EXTERNAL_STORAGE` capped at `maxSdkVersion="28"`. Zero broad media permissions (`READ_MEDIA_IMAGES` / `READ_EXTERNAL_STORAGE`).
- **Scoped Storage & Zero-Permission Photo Picker**: Gallery exports use Android `MediaStore` on Android 10+; local image imports use `ActivityResultContracts.PickVisualMedia`.
- **HTTPS-Only Network Security**: Enforced via `android:usesCleartextTraffic="false"` and `res/xml/network_security_config.xml`.
- **No Dynamic Code Loading (DCL)**: Zero runtime `.dex`/`.jar`/`.so` downloads.
- **Scoped FileProvider & Bound DreamService**: `FileProvider` is non-exported and restricted to `offline_wallpapers/` and `shared_wallpapers/`; `CutePicsDreamService` requires `android.permission.BIND_DREAM_SERVICE`.
- **Clean Store Metadata**: App name `CutePics Walls` (14 characters, no buzzwords, emojis, or all-caps) with custom adaptive launcher icon.
