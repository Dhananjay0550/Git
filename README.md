# Floating Rough Pad (Android Studio project)

## Features
- Always-on-top draggable floating bubble
- Tap bubble to open a floating drawing window
- Drag title bar to move the window
- Drag the blue handle at bottom-right to resize
- Smooth anti-aliased freehand drawing with quadratic curves and historical touch samples
- Pen colour cycling, pen size, eraser, undo, clear
- Minimize to bubble

## Build
1. Install Android Studio (recent stable version).
2. Open this folder (`FloatingRoughPad`) in Android Studio.
3. Allow Gradle sync to finish.
4. Connect an Android phone with USB debugging enabled, or use an emulator.
5. Press Run.

The project compiles with Android Gradle Plugin 8.7.3, Kotlin 2.0.21, compile SDK 35.
The app requests Android's "Display over other apps" permission before showing the floating bubble.
The service displays a persistent notification while the bubble is active.

## Notes
- This is Android source code, not a prebuilt APK.
- The demo uses Android overlay permission (`SYSTEM_ALERT_WINDOW`).
- Drawing is kept while the floating pad remains open; minimizing currently recreates the pad, so save/export is not included in this first version.
- Android manufacturers may restrict background services; if needed, allow auto-start/background activity for the app.
