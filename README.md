# Minesweeper Home Screen Widget (Samsung Galaxy / Android)

Playable 6×6 Minesweeper (6 mines) built as a native Android AppWidget (`RemoteViews`).

## Features
- Play directly inside your home screen widget (no app launch required)
- First tap is always safe
- Header controls: mine counter, status (`READY` / `PLAY` / `WIN!` / `BOOM`), `DIG` / `FLAG` mode toggle, and `↻` restart
- Tap a revealed number to chord when matching flags are placed around it
- State persists per widget instance across screen locks and reboots
- Zero permissions, zero ads, zero external dependencies, zero background battery drain

## Build Options
1. **GitHub Actions (No PC / No Android Studio needed):** Upload these files to a GitHub repo, open the **Actions** tab, run **Build Minesweeper Widget APK**, and download `app-debug.apk`.
2. **Android Studio:** Open this folder in Android Studio (JDK 17, AGP 9.1.1 / Gradle 9.3.1, Android SDK 36), wait for Gradle sync, and press **Run** or **Build > Build Bundle(s) / APK(s) > Build APK(s)**.

## Install on Samsung Galaxy S24 Ultra
1. Download `app-debug.apk` onto your phone.
2. Temporarily allow sideloading: **Settings > Security and privacy > Auto Blocker > Off** (turn it back on after installing).
3. Tap `app-debug.apk` in My Files and approve installation.
4. Open **Minesweeper Widget** and tap **Add Widget to Home Screen** (or pinch/long-press your home screen > **Widgets** > **Minesweeper Widget**).
