# Quick Launcher (OxygenOS Edition)

Native Android app built with **Kotlin** and **Jetpack Compose** that displays an upward-facing 5-app semicircular arc emerging smoothly from the fingerprint scanner zone right after unlock (`ACTION_USER_PRESENT`).

## Features
- **Smooth Fingerprint-Center Emergence**: Icons blossom outward from the scanner anchor with center-out stagger and retract cleanly on dismiss.
- **Unlock on Release**: Releasing without selecting an app dismisses the overlay directly to your unlocked home screen.
- **Recent Notification Apps from Top**: Optional toggle that lets recent notified apps occupy your 5-app arc one by one from the top-center outward alongside your custom apps (marked with a subtle red dot; privacy-first—only package names and timestamps are stored).
- **Cloud APK Build**: Includes `.github/workflows/build-apk.yml` so you can build `app-debug.apk` directly on GitHub Actions without installing Android Studio.
