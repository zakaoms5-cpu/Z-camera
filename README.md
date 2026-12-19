# Z Camera — Native Android Hybrid Camera

Z Camera is a native Kotlin + Jetpack Compose camera application combining an everyday Galaxy Camera-inspired shooting flow with a dedicated Expert RAW-inspired Pro workspace.

## Architecture
- **UI**: Jetpack Compose, Material 3 foundations, custom adaptive Dark/Light/System design tokens (`Inter`, `JetBrains Mono`, `IBM Plex Sans Arabic`).
- **Camera Engine**: CameraX `1.5.0` (`core`, `camera2`, `lifecycle`, `view`, `video`, `extensions`) + `Camera2Interop` for live sensor telemetry (`TotalCaptureResult`) and manual controls.
- **Image Processing**: Real Y-plane luminance histogram, real Sobel edge focus peaking overlay, real horizontal feathered panorama stitching, contrast/crop document enhancement, and ColorMatrix filters.
- **Video Pipeline**: CameraX `Recorder` with pause/resume, audio permission gating, and segmented front/rear switching merged via `MediaExtractor` + `MediaMuxer`. Timelapse frames are encoded to H.264/AVC MP4 with `MediaCodec` + `MediaMuxer`.
- **Scanning**: Native ML Kit Barcode Scanning (`17.3.0`) for QR codes, links, Wi-Fi payloads, and barcodes.
- **Gallery & Media**: Zero-permission `MediaStore` persistence (`DCIM/ZCamera`, `Movies/ZCamera`, `Pictures/ZCamera Documents`), `ExifInterface` metadata viewer, Coil image/video thumbnails, and Media3 ExoPlayer video playback.
- **Preferences**: DataStore Preferences for theme, language (English / Arabic RTL), capture quality, timer, grid, horizon level, mirror selfie, video FPS/resolution, stabilization, audio, Pro overlays, and gallery favorites.

## Build & Installation
1. Open the project in Android Studio or build from CLI:
   ```bash
   ./gradlew assembleDebug
   ```
2. Install on a physical Android device (e.g., Xiaomi Redmi 14C, Android 16 / HyperOS 3):
   ```bash
   adb install -r app/build/outputs/apk/debug/app-debug.apk
   ```
3. For a release build, configure a signing keystore in your CI/environment (`KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD`) and run:
   ```bash
   ./gradlew assembleRelease
   ```
4. Export/Download APK: In Google AI Studio, use the Settings menu to export the ZIP or build the APK/AAB directly.

## Physical Device Test Checklist (Xiaomi Redmi 14C — Android 16 / HyperOS 3)
- [ ] Cold start preview speed and orientation handling (portrait & landscape)
- [ ] Camera permission grant/deny/re-open flow
- [ ] Tap-to-focus reticle & pinch-to-zoom range
- [ ] Rear & front JPEG capture saved to `DCIM/ZCamera` with correct EXIF & mirroring
- [ ] Flash modes (Off / Auto / On / Torch)
- [ ] Video recording with audio, pause/resume, and timer
- [ ] **Front/rear camera switch during active video recording** (verify segment merge gap & audio sync)
- [ ] Pro mode capability detection (open *Settings → Camera Capabilities & Diagnostics*)
- [ ] Manual ISO / Shutter / Focus / White Balance availability on Redmi 14C Camera2 HAL
- [ ] RAW/DNG support status on Redmi 14C
- [ ] Live histogram & focus peaking responsiveness
- [ ] Panorama multi-frame capture & stitch result
- [ ] Timelapse H.264 MP4 encoding
- [ ] Document scanner detection & enhanced save
- [ ] QR/Barcode scanning & copy/open link actions
- [ ] Gallery tabs (All, Photos, Videos, Albums, Favorites), EXIF sheet, share, delete
- [ ] Media3 ExoPlayer video playback
- [ ] Adaptive theme switching (System / Light / Dark)
- [ ] Arabic RTL layout mirroring & typography clipping check
