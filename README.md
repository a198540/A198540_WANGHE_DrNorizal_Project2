# FitPulse - Smart Hydration & Wellness Tracker (Project 2)

- **Student Name:** Wang He
- **Matric Number:** A198540
- **Instructor:** Dr. Norizal
- **SDG Theme:** SDG 3: Good Health and Well-being

## Project Description
FitPulse is an upgraded Jetpack Compose Android application designed to promote healthy daily hydration habits. Building upon Project 1's multi-screen navigation, Project 2 integrates real-time weather data, hardware motion sensors, offline local persistence, and cloud community sharing.

## Key Features (4 Technical Pillars)
1. **Web API (`Retrofit` + Open-Meteo API):** Fetches live local temperature to dynamically adjust daily recommended water intake (`3.0L` when temperature >= 30°C, `2.5L` otherwise).
2. **Hardware Sensor (`SensorManager` - Accelerometer):** Real-time X/Y/Z telemetry with "Shake-to-Hydrate" detection that automatically logs `+0.25L` of water intake.
3. **Local Persistence (`Room Database`):** Stores personal hydration logs locally in SQLite for offline access.
4. **Cloud Integration (`Firebase Firestore`):** Syncs user milestones to a real-time public `community_checkins` wall.
5. **7-Screen Navigation Flow:** Home Dashboard, Manual Input, Preview & Persist, Smart Advice, Accelerometer Sensor, Local Room History, and Cloud Community Wall.

## Setup Instructions
1. Clone this repository: `git clone https://github.com/a198540/A198540_WANGHE_DrNorizal_Project2.git`
2. Open the project in **Android Studio** (Ladybug or newer).
3. Add your own `google-services.json` from Firebase Console into the `app/` directory with Firestore enabled in Test Mode.
4. Sync Gradle and run on an Android Emulator or physical device (API 24+).
