# Plate (Android, Kotlin + Jetpack Compose)

Food and nutrition tracker. Native version of the Plate web prototype.

## Open and run
1. Install Android Studio (Koala or newer).
2. File > Open, choose this folder, and let Gradle sync (it creates the wrapper).
3. Run on a phone or emulator (Android 8.0 / API 26 or newer).

## What is in it
- `assets/foods.json`: 70 common and Kenyan foods with calories, macros, fibre, iron,
  calcium, vitamin A, vitamin C, potassium, sodium and sugars per serving (approximate).
- `Nutrition.kt`: BMI, energy need, RDA/AI and WHO targets, condition-based flags and targets.
- `Data.kt`: models, local storage, and Open Food Facts online search (per 100 g).
- `MainActivity.kt`: the Compose screen.

## Not done yet
- Not compiled or tested here. Expect to fix small build errors on first sync.
- USDA FoodData Central search needs a free API key; Open Food Facts needs none.
- Barcode scanning, a proper app icon, a Room database, history across days, and tests.
- Sodium and sugar values for local foods are estimates; Open Food Facts values vary by product.

## Build an APK without Android Studio
1. Create a GitHub repository and upload the contents of this folder (including the hidden `.github` folder) to the `main` branch.
2. Open the repository's Actions tab. The "Build APK" workflow runs on each push (or press Run workflow).
3. When it finishes, open the run and download the `plate-debug-apk` artifact, unzip it, and install `app-debug.apk` on your phone (allow installs from unknown apps).
