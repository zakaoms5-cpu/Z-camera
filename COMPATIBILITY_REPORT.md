# Z Camera — Feature Compatibility & Limitations Report

> **Important Honesty Note**: Build verification runs in a cloud container with no physical Xiaomi Redmi 14C or live camera HAL attached. Every feature below is marked `IMPLEMENTED`, `FALLBACK`, or `UNSUPPORTED` — **none** are marked `VERIFIED` until confirmed on physical hardware by the user.

| Feature | Status | Implementation / Notes |
|---|---|---|
| Real Camera Preview | IMPLEMENTED | CameraX `Preview` + `PreviewView` (`COMPATIBLE` mode) |
| Tap-to-Focus & Pinch Zoom | IMPLEMENTED | `FocusMeteringAction` + real `zoomState` range |
| JPEG Photo Capture + EXIF | IMPLEMENTED | CameraX `ImageCapture` saved via `MediaStore` |
| Front Camera Mirroring | IMPLEMENTED | Optional horizontal flip controlled in Settings |
| Flash / Torch | IMPLEMENTED | Off / Auto / On / Torch using real flash unit check |
| Self-Timer (3s / 5s / 10s) | IMPLEMENTED | Coroutine countdown overlay |
| Grid Overlay & Horizon Level | IMPLEMENTED | 3×3 / Golden / Square + hardware gravity sensor |
| Video Recording + Audio | IMPLEMENTED | CameraX `VideoCapture<Recorder>` + pause/resume |
| **Camera Switch During Video** | FALLBACK | Segmented recording + `MediaExtractor`/`MediaMuxer` MP4 merge (short transition gap between segments; zero-gap dual-stream hardware switching is not claimed without device verification) |
| Pro Live Telemetry (ISO/SS/F) | IMPLEMENTED | Read from Camera2 `TotalCaptureResult` |
| Pro Manual ISO & Shutter | IMPLEMENTED (HW-gated) | Uses `Camera2Interop` `AE_MODE_OFF` only when `MANUAL_SENSOR` is reported; otherwise clearly marks unavailable |
| Pro Manual Focus Distance | IMPLEMENTED (HW-gated) | Uses `LENS_FOCUS_DISTANCE` when lens exposes `minFocusDistance > 0` |
| Pro White Balance & EV | IMPLEMENTED | `CONTROL_AWB_MODE` presets & `setExposureCompensationIndex` |
| RAW / DNG Capture | IMPLEMENTED (HW-gated) | `RawCaptureHelper` with `DngCreator` when `RAW` capability exists; disabled when lens does not advertise RAW |
| Live Luminance Histogram | IMPLEMENTED | Real 64-bin Y-plane computation via `ImageAnalysis` |
| Focus Peaking Overlay | IMPLEMENTED | Real Sobel gradient edge overlay on preview |
| Night Mode | FALLBACK / HW-gated | Uses CameraX `ExtensionMode.NIGHT` when supported, else brightness/contrast boost fallback |
| Portrait Mode | FALLBACK / HW-gated | Uses CameraX `ExtensionMode.BOKEH` when supported, else soft radial vignette fallback |
| HDR Mode | IMPLEMENTED (HW-gated) | Uses CameraX `ExtensionMode.HDR` when reported by hardware |
| Panorama Stitching | IMPLEMENTED | Multi-frame horizontal feathered stitcher (up to 6 frames) |
| Slow Motion Video | FALLBACK / HW-gated | Requests 60fps AE range / inspects `highSpeedVideoFpsRanges`; clearly labels software fallback if high-speed stream is unavailable |
| Timelapse (MP4) | IMPLEMENTED | Interval frame capture encoded to H.264 MP4 via `MediaCodec` + `MediaMuxer` |
| Macro Mode | FALLBACK / HW-gated | Inspects minimum focus distance; uses close-up framing boost if no dedicated macro lens |
| Document Scanner | IMPLEMENTED | Real Y-plane contrast quad detector + crop & monochrome contrast enhance |
| QR & Barcode Scanner | IMPLEMENTED | Native ML Kit Barcode Scanning (`17.3.0`) |
| Integrated Gallery & Albums | IMPLEMENTED | Zero-permission `MediaStore` query for Z Camera folders + DataStore Favorites |
| Media Viewer & Video Player | IMPLEMENTED | Pinch-zoom photo viewer + Media3 `ExoPlayer` + `ExifInterface` sheet |
| Adaptive Light / Dark / System | IMPLEMENTED | DataStore persisted with instant theme update |
| Arabic (RTL) & English | IMPLEMENTED | Instant `LayoutDirection.Rtl` mirroring + bundled `IBM Plex Sans Arabic` |
| Diagnostics Report Screen | IMPLEMENTED | Live Camera2 hardware inspector + copyable report |
| Physical Redmi 14C Verification | UNVERIFIED | Requires user installation & checklist testing on physical device |

## Known Limitations
1. **Budget HAL constraints (Redmi 14C)**: Third-party Camera2 apps only see capabilities the vendor HAL exposes. Manual ISO/shutter, RAW/DNG, hardware HDR/Night/Bokeh extensions, and 120/240fps slow-motion may be marked `UNSUPPORTED` or `FALLBACK` automatically on device.
2. **Continuous video camera switch**: Uses segmented stop → rebind → record → `MediaMuxer` stitch. A brief frame/audio cut can occur during camera rebind.
3. **RAW/DNG pipeline**: `RawCaptureHelper` with `DngCreator` is implemented; full simultaneous RAW+JPEG Camera2 session capture depends on device `RAW_SENSOR` stream support and should be validated on hardware.
4. **Gallery scope**: To remain strictly compliant with Google Play Photo Picker policies without requesting broad `READ_MEDIA_*` permissions, the built-in Gallery displays media saved by Z Camera (`DCIM/ZCamera`, `Movies/ZCamera`, `Pictures/ZCamera Documents`).
