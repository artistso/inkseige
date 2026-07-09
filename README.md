# Ink Siege

[![Build Android APK](https://github.com/inksiege/inkseige/actions/workflows/build.yml/badge.svg)](https://github.com/inksiege/inkseige/actions/workflows/build.yml)

**Ink Siege** is a fast-paced tower defense game built for Android tablets with S Pen support. Draw ink barriers to defend your base from waves of enemies. Master the explosive ink mechanic by holding the S Pen button for devastating area-of-effect attacks!

## Features

- 🎨 **Dual Ink System**: Draw defensive barriers with normal cyan ink or create explosive magenta traps
- ✏️ **S Pen Integration**: Pressure-sensitive drawing with button-triggered explosive mode
- 🌊 **Wave-Based Gameplay**: Progress through increasingly difficult enemy waves
- 👾 **Multiple Enemy Types**: 
  - **Scout**: Fast, weak enemies
  - **Brute**: Slow, heavily armored tanks
  - **Splitter**: Divides into two scouts when defeated
- 💥 **Visual Effects**: Screen shake, particles, shockwaves, and glowing enemies
- ⚡ **Power-Up System**: Collect powerful bonuses to turn the tide of battle:
  - ❄️ **Time Freeze**: Stops all enemies for 5 seconds
  - ⚡ **Ink Boost**: Triple ink regeneration for 8 seconds + instant refill
  - ❤️ **Full Heal**: Restore 3 lives (up to max 10)
- 🔊 **Procedural Sound System**: Synthesized sound effects generated in real-time:
  - Shoot sounds when drawing barriers
  - Explosion sounds for magenta barriers
  - Hit sounds for enemy damage and base hits
  - Power-up collection jingles
- 📱 **Optimized for Tablets**: Designed for Samsung Galaxy Tab S10+ with stunning AMOLED display

## Gameplay Mechanics

### Ink System
- **Ink Meter**: Your drawing ability is limited by an ink meter that regenerates over time
- **Pressure Sensitivity**: Drawing speed affects ink consumption
- **Explosive Mode**: Hold the S Pen button to draw explosive barriers (consumes same ink)

### Combat
- Draw barriers to block enemies from reaching your base (left side of screen)
- Normal barriers absorb damage but break over time
- Explosive barriers detonate on contact, dealing AoE damage in a 200px radius
- Manage your ink wisely - running dry leaves you defenseless!

## Requirements

- **Platform**: Android Tablet
- **Minimum SDK**: Android 12 (API 31)
- **Recommended Device**: Samsung Galaxy Tab S10+ (for optimal S Pen experience)
- **Orientation**: Landscape only

## Project Structure

```
inkseige/
├── app/
│   ├── src/main/
│   │   ├── java/com/inksiege/game/
│   │   │   ├── MainActivity.kt      # App entry point, handles activity lifecycle
│   │   │   └── GameView.kt          # Core game logic, rendering, and input
│   │   ├── res/
│   │   │   └── values/
│   │   │       └── themes.xml       # App theme configuration
│   │   └── AndroidManifest.xml      # App permissions and configuration
│   └── build.gradle.kts             # App-level build configuration
├── .github/
│   └── workflows/
│       └── build.yml                # CI/CD pipeline for automated APK builds
├── build.gradle.kts                 # Project-level build configuration
├── settings.gradle.kts              # Gradle settings and dependencies
├── .gitignore                       # Git ignore rules
└── README.md                        # This file
```

## Building the Project

### Prerequisites
- Android Studio Hedgehog (2023.1.1) or newer
- JDK 17
- Android SDK 35

### Build Steps
1. Clone this repository
2. Open the project in Android Studio
3. Sync Gradle files
4. Run on a connected device or emulator

### Command Line Build
```bash
./gradlew assembleDebug
```

The APK will be available at `app/build/outputs/apk/debug/app-debug.apk`

## CI/CD

This project uses GitHub Actions for continuous integration. Every push to `main` or pull request automatically builds a debug APK that can be downloaded from the Actions tab.

## Controls

| Input | Action |
|-------|--------|
| S Pen Draw | Create ink barrier |
| S Pen Button + Draw | Create explosive barrier |
| Tap (Menu/Game Over) | Start/Restart game |

## Tech Stack

- **Language**: Kotlin
- **UI Framework**: Android SurfaceView (custom game loop)
- **Graphics**: Canvas API with Paint objects
- **Architecture**: Single Activity with custom GameView
- **Build System**: Gradle (Kotlin DSL)

## Roadmap

- [ ] Add power-ups and special abilities
- [ ] Implement leaderboards and achievements
- [ ] Add more enemy types and boss battles
- [ ] Include customizable ink colors
- [ ] Support for multiplayer co-op mode

## License

This project is open source and available under the MIT License.

---

*Built with ❤️ for the Samsung Galaxy Tab S10+*