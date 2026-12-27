# Currency Camera

**Point your camera at a price tag and see it in your own currency.**

Currency Camera is an Android app for travelers and shoppers. Take a photo of a menu, shelf
label, or receipt, and every price in it is converted in place, drawn right over the original
tag. When there's nothing to photograph, a built-in calculator does the same conversion by hand.

![Android](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF?logo=kotlin&logoColor=white)
![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)

<!--
Screenshots: save them to docs/screenshots/ with these names, then remove this comment's
opening and closing lines so the table shows.

| Camera | Converted prices | Calculator | Settings |
|:---:|:---:|:---:|:---:|
| <img src="docs/screenshots/camera.png" width="200"> | <img src="docs/screenshots/overlay.png" width="200"> | <img src="docs/screenshots/calculator.png" width="200"> | <img src="docs/screenshots/settings.png" width="200"> |
-->

## Features

### Convert prices straight from the camera
- **Every price, in place.** Each price found in the photo gets its own label, drawn over the
  original tag and sized to match it, so a whole menu converts in one shot.
- **Compare at a glance.** Toggle between the original and converted prices without retaking
  the photo.
- **Handles real-world labels.** Copes with tilted photos, thousands separators in either
  style, currency symbols and words before or after the number, and skips things that only
  look like prices, such as percentages, quantities and item numbers.
- **Flags doubtful readings.** Prices that may have been misread are outlined in red, so you
  know which ones to double-check.
- **Hide what you don't need.** Tap a label to hide it, with undo.
- **Works with existing photos.** Convert a picture from your gallery instead of using the
  camera.
- **Flash toggle** for dim shops and restaurants.

### Manual calculator
- Type an amount and see it converted as you go.
- Add several rows and get a running total in both currencies. Handy for splitting a bill or
  adding up a basket.

### Currencies and rates
- Pick the from and to currencies from a searchable list, with your recent choices at the top.
- Swap the pair with one tap.
- **Works offline.** Rates are stored on the device and refreshed in the background once a
  day, so conversions keep working without a connection. You can also refresh them by hand.

### Private by design
- Text recognition runs **entirely on your device** with ML Kit. Photos are never uploaded.
- The app only goes online to download exchange rates. See the
  [privacy policy](https://currency-camera-backend.web.app/privacy).

## How it works

```
Camera / gallery photo
        │
        ▼
 Leveling + contrast passes ──► ML Kit text recognition (on device)
        │
        ▼
 Price parser (separators, symbols, misread checks)
        │
        ▼
 Converted with cached rates ──► labels drawn over the original prices
```

Exchange rates come from [Open Exchange Rates](https://openexchangerates.org) through a small
Firebase backend ([`backend/`](backend)), which caches them so the app never needs an API key
of its own.

## Tech stack

| Area | Libraries |
|---|---|
| UI | Jetpack Compose, Material 3, Navigation Compose |
| Camera and OCR | CameraX, ML Kit Text Recognition v2 (Latin, Japanese, Chinese, Korean) |
| Data | Room, DataStore, OkHttp, kotlinx.serialization |
| Background work | WorkManager, Kotlin coroutines and Flow |
| Dependency injection | Koin |
| Backend | Firebase Cloud Functions, Firestore, Firebase Hosting |
| Licenses | AboutLibraries |

## Building

Requirements: a recent Android Studio. The Gradle daemon runs on JDK 21, which Gradle downloads
automatically if it isn't installed. The app runs on Android 8.0 (API 26) and up.

```bash
git clone https://github.com/MendozaProject/converter-camera.git
cd converter-camera
./gradlew :app:assembleDebug
```

Run the unit tests with:

```bash
./gradlew :app:testDebugUnitTest
```

## License

Currency Camera is released under the [MIT License](LICENSE). Exchange rate data is provided
by [Open Exchange Rates](https://openexchangerates.org).
