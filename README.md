# Plate

Plate is a native Android nutrition tracker built with Kotlin and Jetpack Compose.

## Features

- Search 70+ built-in common and Kenyan foods
- Search packaged foods through Open Food Facts
- Log foods for the current day
- Persist the profile, conditions and today's log on the device
- Estimate BMI, daily energy needs and nutrient targets
- Flag foods based on selected health conditions
- Compare today's intake with approximate nutrient guidelines

## Run with Android Studio

1. Install Android Studio and the Android 14 (API 34) SDK.
2. Open this repository folder.
3. Let Gradle sync.
4. Run the `app` configuration on an Android 8.0 (API 26+) phone or emulator.

No API key is required for Open Food Facts search. Internet access is required for online search.

## Build an APK with GitHub Actions

Push the repository to GitHub or run the **Build APK** workflow from the Actions tab. Download the
`plate-debug-apk` artifact and install `app-debug.apk` on an Android phone.

## Project structure

- `app/src/main/java/com/example/plate/` - Compose UI and Kotlin models
- `app/src/main/assets/foods.json` - built-in food database
- `app/src/main/res/` - app resources and launcher icon
- `.github/workflows/build-apk.yml` - debug APK build workflow

## Nutrition and privacy

Nutrition values are approximate. Targets are general screening information for adults and are not
medical advice. The app stores profile and food-log data locally with Android SharedPreferences.
Online food searches are sent to Open Food Facts.
