# Z Camera — Project Status Checkpoint

- **App Name**: Z Camera (`com.aistudio.zcamera.qmrtxz` / namespace `com.example`)
- **UI**: Native Kotlin + Jetpack Compose + Material 3 foundations + Custom Z Camera Design System
- **Local Fonts**: `Inter`, `JetBrains Mono`, `IBM Plex Sans Arabic` (installed in `app/src/main/res/font/`)
- **Adaptive Icon**: Custom generated aperture lens emblem inside 66dp safe zone + density PNGs & circular round PNGs
- **Localization**: Full English (`res/values/strings.xml`) and Arabic RTL (`res/values-ar/strings.xml`)

## Completed Modules
- `data/model/`: `CameraModels.kt`, `CameraCapabilities.kt`, `MediaModels.kt`
- `data/repository/`: `SettingsRepository.kt`, `CapabilityRepository.kt`, `MediaRepository.kt`
- `camera/`: `ZCameraEngine.kt`, `ImageProcessingUtils.kt`, `VideoMergeHelper.kt`, `TimelapseEncoder.kt`, `HorizonSensorHelper.kt`, `RawCaptureHelper.kt`
- `ui/theme/`: `Color.kt`, `Type.kt`, `Shape.kt`, `Theme.kt`
- `ui/components/`: `CameraControls.kt`, `ViewfinderOverlays.kt`, `FilterStrip.kt`, `PermissionGate.kt`
- `ui/screens/`: `CameraScreen.kt`, `ProControlDeck.kt`, `GalleryScreen.kt`, `MediaViewerScreen.kt`, `SettingsScreen.kt`, `CapabilitiesScreen.kt`
- `ui/viewmodel/`: `CameraViewModel.kt`, `GalleryViewModel.kt`, `SettingsViewModel.kt`
- `MainActivity.kt` with edge-to-edge, live theme switching, instant Arabic RTL, and Navigation Compose.
