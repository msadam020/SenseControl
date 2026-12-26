# SenseControl — Eye, Hand & Voice Android Controller

A native Kotlin + Jetpack Compose Android app that lets you control your phone hands-free using **Eye Gestures**, **Hand Gestures**, and **Voice Commands** (English + Roman Urdu + Urdu script), powered by on-device **MediaPipe Tasks Vision** and Android **`AccessibilityService`**.

## Features

- **👁 Eye & Head Tracking** (`face_landmarker.task` bundled offline)
  - Smooth head + iris gaze cursor
  - Double blink → Tap at cursor (default, customizable)
  - Left wink → Back
  - Right wink → Scroll Down
  - Look Up / Look Down → Scroll Up / Down
  - Long eyes closed → Pause / Resume
  - Optional Dwell-to-Click ring (auto-tap when cursor stays still)
- **✋ Hand Gesture Tracking** (`hand_landmarker.task` bundled offline)
  - Index finger pointing → Floating cursor (takes smooth priority when hand is raised)
  - Pinch (thumb + index) → Tap at cursor
  - Peace sign (✌️) move up/down → Scroll Up / Down
  - Quick horizontal swipe left/right → Back / Recent Apps
  - Thumbs Up / Down → Volume Up / Down
  - Closed fist hold → Home
  - Open palm hold → Pause / Resume
- **🎙 Voice Commands** (`SpeechRecognizer`, continuous background loop)
  - Supports **English**, **Roman Urdu**, and **Urdu script**
  - Commands: `tap / dabao`, `scroll down / neeche`, `scroll up / upar`, `back / wapis`, `home / ghar`, `volume up / awaz barhao`, `volume down / awaz kam`, `screenshot`, `recent apps`, `notifications`, `lock screen`, `pause / ruko`, `resume / chalu`
  - App launcher: `"open YouTube"`, `"WhatsApp kholo"`, `"Chrome kholo"`, etc.
- **Floating Overlay & Controls**
  - Non-touchable floating cursor dot with dwell progress ring and tap flash
  - Draggable top status pill (tap to instantly Pause / Resume)
  - Persistent notification with Pause/Resume & Stop buttons

## Project Structure

- `app/src/main/assets/` — Bundled `face_landmarker.task` and `hand_landmarker.task` models
- `app/src/main/java/com/sensecontrol/app/vision/` — `EyeGestureEngine`, `HandGestureEngine`, `DwellClickTracker`, `ImageProxyUtils`
- `app/src/main/java/com/sensecontrol/app/voice/` — `VoiceCommandParser`, `VoiceCommandEngine`
- `app/src/main/java/com/sensecontrol/app/accessibility/` — `SenseAccessibilityService`
- `app/src/main/java/com/sensecontrol/app/overlay/` — `FloatingOverlayManager`
- `app/src/main/java/com/sensecontrol/app/service/` — `SenseForegroundService`
- `app/src/main/java/com/sensecontrol/app/ui/` — Compose Dashboard, Gesture Map, and Settings screens

## Build & Install

```bash
# Build debug APK and run unit tests
gradle testDebugUnitTest assembleDebug

# Install onto a connected Android device via ADB
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## First-Time Phone Setup

1. Open **SenseControl**.
2. Tap **Quick Setup → Camera & Microphone** and grant permissions.
3. Tap **Quick Setup → Accessibility Service**, find **SenseControl Gesture & Voice Control**, and turn it ON.
4. Return to the app and tap **Start Control**.
5. Use the **Gestures** tab to remap any eye or hand gesture, and **Settings** to tune sensitivity, smoothing, dwell delay, and voice language (`en-US` for English/Roman Urdu or `ur-PK` for Urdu script).
