# PalmScan Android App

A native Android application (Java + Kotlin) that mirrors all functionality of the WebPalmDetectionApplication.

## Architecture

```
PalmScanApp/
├── app/src/main/
│   ├── java/com/palmscan/app/
│   │   ├── ui/
│   │   │   ├── MainActivity.kt          ← Launcher, permissions, device ID
│   │   │   ├── PalmCaptureActivity.kt   ← CameraX + palm detection + capture
│   │   │   ├── FingerCaptureActivity.kt ← Finger loop (×5), validation
│   │   │   ├── ResultsActivity.kt       ← Session summary screen
│   │   │   └── view/
│   │   │       ├── PalmOverlayView.kt   ← Corner L-bracket guide box
│   │   │       ├── FingerOvalView.kt    ← Ellipse target overlay
│   │   │       └── MetricChip.kt        ← HUD brightness/blur/focus chip
│   │   └── service/
│   │       ├── BlurDetectionService.java    ← Laplacian variance (port)
│   │       ├── BrightnessService.java       ← ITU-R BT.601 luma (port)
│   │       ├── ImageAnalysisService.java    ← Orchestrator
│   │       ├── StorageService.java          ← Save to "Finger Data/"
│   │       ├── SessionManager.java          ← In-memory session singleton
│   │       ├── MinutiaeExtractor.java       ← Scale-invariant descriptors
│   │       └── HandDetectionHelper.java     ← MediaPipe Tasks wrapper
│   ├── res/
│   │   ├── layout/
│   │   │   ├── activity_main.xml
│   │   │   ├── activity_palm_capture.xml
│   │   │   ├── activity_finger_capture.xml
│   │   │   └── activity_results.xml
│   │   └── values/{strings, colors, themes}.xml
│   └── AndroidManifest.xml
```

## Prerequisites

| Tool | Version |
|------|---------|
| Android Studio | Hedgehog 2023.1+ |
| Android SDK | API 26–34 |
| Java JDK | 17 |

## ⚠️ Required: MediaPipe Model File

Before building, download the MediaPipe Hands model:

```bash
cd PalmScanApp/app/src/main/assets/
curl -L -o hand_landmarker.task \
  https://storage.googleapis.com/mediapipe-models/hand_landmarker/hand_landmarker/float16/1/hand_landmarker.task
```

## Build & Run

### In Android Studio
1. Open `PalmScanApp/` as an Android Studio project
2. Wait for Gradle sync
3. Connect a physical device (camera required) or use AVD with camera
4. Run ▶ `app`

### Command Line
```bash
cd PalmScanApp
./gradlew assembleDebug
adb install app/build/outputs/apk/debug/app-debug.apk
```

## Features

| Feature | Implementation |
|---------|----------------|
| Runtime camera permission | `MainActivity.kt` |
| CameraX live preview | `PalmCaptureActivity`, `FingerCaptureActivity` |
| Palm guide box overlay | `PalmOverlayView.kt` |
| Finger oval overlay | `FingerOvalView.kt` |
| Live brightness/blur HUD | `MetricChip.kt` |
| Blur detection (Laplacian) | `BlurDetectionService.java` |
| Brightness classification | `BrightnessService.java` |
| Blur warning dialog | Both capture activities |
| Hand detection + handedness | `HandDetectionHelper.java` (MediaPipe) |
| Finger count display (X/5) | Progress dots + `tvFingerPrompt` |
| Scale-invariant minutiae | `MinutiaeExtractor.java` |
| Left/Right hand detection | `HandDetectionHelper.java` |
| Dorsal side detection | `MinutiaeExtractor.isDorsalSide()` |
| Cross-hand validation | `SessionManager.validateFinger()` |
| Finger progress tracking | `FingerCaptureActivity` loop |
| Image file storage | `StorageService.java` → `~/Finger Data/` |
| Spec filename format | `Left_Hand_Index_Finger_yyyyMMdd_HHmmss.jpg` |
| Session results screen | `ResultsActivity.kt` |
| Device ID persistence | SharedPreferences UUID |

## File Storage

Images are saved to `Android/data/com.palmscan.app/files/Pictures/Finger Data/`:
```
Left_Hand_20260224_165000.png        ← palm
Left_Hand_Thumb_Finger_20260224_165100.jpg
Left_Hand_Index_Finger_20260224_165200.jpg
Left_Hand_Middle_Finger_20260224_165300.jpg
Left_Hand_Ring_Finger_20260224_165400.jpg
Left_Hand_Little_Finger_20260224_165500.jpg
```
