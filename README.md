# Wheel of Selections

A native Android spin randomizer built with Kotlin and Jetpack Compose.

## Features
- **Customizable Wheel**: Add entries with customizable repeating counts (up to 20 per entry) and selectable colors.
- **Interleaved Wedges**: Repeated entries are evenly interleaved around the wheel to ensure uniform distribution.
- **Saved Wheels**: Create, switch, duplicate, rename, and save multiple wheels for different uses.
- **Spin Animation & Sound**: Smooth decelerating spin animation with customizable tick sonification and winner notifications.
- **AMOLED Dark & Light Themes**: Toggle between a classic light theme and a true-black AMOLED dark theme.

## Screenshots & Visual Design
- Vivid palette with white slice dividers and radial label alignment.
- Dark center hub with pin indicator.

## Download APK
You can download the pre-built ready-to-install APK directly from the [Releases](https://github.com/DoYouKnowMyNamePlz/Wheel-of-Selections/releases) page.

## Building and Running
Requires Android SDK 35 and JDK 17+.

```bash
./gradlew assembleDebug
```

To install on a connected device or emulator:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## System Requirements
- Android 7.0 (API 24) or higher.

## Attribution
- App icon by [Nikita Golubev](https://www.flaticon.com/authors/nikita-golubev) on Flaticon.
