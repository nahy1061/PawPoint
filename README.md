# PawPoint

An Android application built with Java and Gradle (Kotlin DSL).

## Overview

- **Package:** `com.example.pawpoint`
- **Language:** Java 11
- **Min SDK:** 24 (Android 7.0)
- **Target / Compile SDK:** 36 (minor API level 1)
- **Build System:** Gradle with Kotlin DSL & Version Catalog (`gradle/libs.versions.toml`)
- **Android Gradle Plugin:** 9.0.1

## Project Structure

```
PawPoint/
├── app/
│   ├── src/
│   │   ├── main/
│   │   │   ├── java/com/example/pawpoint/MainActivity.java
│   │   │   ├── res/
│   │   │   └── AndroidManifest.xml
│   │   ├── test/          # Local unit tests
│   │   └── androidTest/   # Instrumented tests
│   └── build.gradle.kts
├── gradle/
│   └── libs.versions.toml
├── build.gradle.kts
└── settings.gradle.kts
```

## Dependencies

- [AndroidX AppCompat](https://developer.android.com/jetpack/androidx/releases/appcompat) (`1.8.0`)
- [Material Components for Android](https://github.com/material-components/material-components-android) (`1.14.0`)
- [AndroidX Activity](https://developer.android.com/jetpack/androidx/releases/activity) (`1.13.0`)
- [AndroidX ConstraintLayout](https://developer.android.com/jetpack/androidx/releases/constraintlayout) (`2.2.2`)
- JUnit (`4.13.2`), AndroidX Test JUnit (`1.3.0`), Espresso (`3.7.0`)

## Getting Started

1. Clone the repository.
2. Open the project in **Android Studio**.
3. Let Gradle sync and download dependencies.
4. Select an emulator or connected Android device (API 24+).
5. Click **Run** or run from the command line:

### Build & Test Commands

```bash
# Build debug APK
./gradlew assembleDebug

# Run local unit tests
./gradlew test

# Run instrumented tests (requires emulator or device)
./gradlew connectedAndroidTest
```

On Windows PowerShell or Command Prompt, use `gradlew.bat` instead of `./gradlew`.

## License

Add your preferred license here.
