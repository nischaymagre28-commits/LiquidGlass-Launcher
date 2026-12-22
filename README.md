# LiquidGlass Launcher

An ultra-lightweight (~2.7 MB), hardware-accelerated **Liquid Glass Transparent UI Android Launcher** built natively in Kotlin for **all Android 8.0+ devices** — specially tuned for both **Google Pixel 10a (120Hz OLED)** and **Realme C83 5G (144Hz LCD / 4–6GB RAM)**.

## Download APK
**[Download LiquidGlass-Launcher-v1.0.0.apk (2.7 MB)](https://github.com/nischaymagre28-commits/LiquidGlass-Launcher/raw/main/LiquidGlass-Launcher-v1.0.0.apk)**

(Direct installable APK signed with APK Signature Scheme v2 — works on Google Pixel 10a, Realme C83, and all Android 8.0+ phones.)

## Key Features
- **True Transparent Liquid Glass UI** — Your real static or live wallpaper shines through frosted glass cards with specular highlights and tilt-reactive prismatic rim glint.
- **4 Glass Themes** — Dark Frosted, Light Crystal, Aurora Prism, Obsidian AMOLED + live opacity & corner roundness sliders.
- **5 Built-in Animated Wallpapers** — Transparent System Wallpaper, Liquid Aurora, Crystal Ocean, Sunset Prism, Midnight AMOLED, Pearl Mist.
- **9 Smooth Page Transition Animations** — Liquid Wave, Cube 3D, Depth Stack, Accordion Fold, Zoom Glass, Parallax Glide, Carousel Arc, Flip Card, Simple Turbo.
- **Interactive Effects** — Touch Ripples (`Liquid Drop`, `Neon Glow`, `Aurora Ring`, `Prism Pulse`), Ambient Effects (`Glass Bubbles`, `Starlight Dust`, `Aurora Glow`), Gyro/Tilt 3D Parallax, App Launch Spring Bounce.
- **Lag-Fix & Performance Engine** — Auto-detects device specs on first launch:
  - **Ultra Liquid** (Google Pixel 10a / Flagships — full blur, effects, 120Hz)
  - **Balanced Glass** (Mid-range — smooth cached frost + light effects)
  - **Lag-Fix Turbo 144Hz** (Realme C83 / 4GB RAM — zero live blur overhead, max FPS & battery)
- **Full Daily-Driver Launcher** — Liquid Clock & RAM widget, Quick Toggle Bar, Swipe-Up App Drawer (categories + live search), Swipe-Down Control Panel (real Flashlight toggle, Volume slider, Trim Cache), Instant Math Calculator Search, Folders, 5 Icon Shapes, Hidden Apps, Live FPS Counter.

## Privacy & Permissions
- **Zero ads, zero tracking, zero Internet permission.**
- Uses only `QUERY_ALL_PACKAGES` (required for launchers to list apps), `REQUEST_DELETE_PACKAGES`, `EXPAND_STATUS_BAR`, `VIBRATE`, and `SET_WALLPAPER`.

## Compatibility
- **Minimum:** Android 8.0 Oreo (`minSdk 26`)
- **Target:** Android 15 / 16 compatible (`targetSdk 35`)
- **Tested build:** `gradle assembleRelease` + `apksigner` v2 verified

## Build From Source
```bash
gradle assembleRelease
```
Output APK: `app/build/outputs/apk/release/app-release.apk`
