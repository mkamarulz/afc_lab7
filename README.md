# PY Gate

**PY Gate** is a native Android teaching demo (Kotlin, Jetpack Compose, Material 3, Room) illustrating how entry and exit fare gates operate on the MRT Putrajaya Line.

> **Disclaimer:** Independent teaching demo using mock cards and mock data only. No real payments, no transit card emulation, no official transit logos, and fares are labelled **"demo fare, not official"**.

## Features

- **Gate Terminal (`Gate` tab)**
  - Toggle between **Entry** and **Exit** mode and pick any of the 36 operating stations from a searchable picker.
  - Tap an on-screen mock card, tap an **Unknown card** test button, or tap a registered blank **NTAG / MIFARE** test tag using Android NFC Reader Mode (`enableReaderMode`). Displays a clear status banner if NFC is missing or disabled (with a shortcut to NFC settings).
  - High-contrast green **OPEN** and red **CLOSED** result screen showing icon, status text, station, route (on exit), demo fare, updated balance, and clear reason.
  - Ignores duplicate reads of the same card within **3 seconds** (with an inline cooldown notice).
- **Mock Cards (`Cards` tab)**
  - Stored locally in **Room** (`mock_cards` table) with card number, label, balance in **integer sen**, state (`Outside` / `Inside`), entry station code, and optional linked NFC test tag UID.
  - Register new mock cards, top up (`+RM5`, `+RM10`, `+RM20`, or custom amount), link/clear a blank NFC tag UID, and delete cards.
  - Seeds three ready-to-test demo cards on first run (`PY-DEMO-1001` with RM 20.00 Outside, `PY-DEMO-1002` with RM 3.50 Outside for insufficient-balance testing, and `PY-DEMO-1003` with RM 12.00 Inside at `PY01`).
- **Journey Log (`Logs` tab)**
  - Records every accepted and rejected gate event in Room (`journey_logs` table).
  - Filterable by station (searchable picker) and outcome (`All`, `Open`, `Closed`), with live summary counts and a clear-log confirmation dialog.
- **Station List (`Stations` tab)**
  - Searchable list of all **36 operating stations** loaded from `app/src/main/assets/stations.json` in exact operating order, displaying live Entry and Exit counts from Room logs.
  - Tapping a station sets it as the active gate station.

## Station Dataset (`assets/stations.json`)

Contains exactly **36 operating stations** from `PY01 Kwasa Damansara` to `PY41 Putrajaya Sentral`. The code gaps are intentional and excluded:
- `PY02`, `PY25`, `PY26`, `PY30`, `PY35` are **not** present.

## Teaching Rules & Demo Fare Formula

All gate logic lives in `com.example.gate.GateEngine` (pure Kotlin, zero Android dependencies):

- **Entry minimum balance:** `RM 5.00` (500 sen) — explicitly a teaching assumption.
- **Double tap-in:** Blocked if the card state is already `Inside`.
- **Exit without entry:** Blocked if the card state is `Outside` or has no valid entry station.
- **Unknown card:** Blocked when the card number or NFC UID is not registered.
- **Demo fare (not official):**
  - Base fare: `RM 1.20` (120 sen)
  - Distance fare: `RM 0.15` (15 sen) per station travelled, counted by **list position** in `stations.json` (so code gaps do not add phantom stops — e.g. `PY01` to `PY03` is 1 stop = `RM 1.35`).
  - Maximum cap: `RM 6.00` (600 sen).
  - Same-station exit charges `RM 1.20` (0 stops).
  - Fare is deducted once on a successful exit.
- **Duplicate read cooldown:** A second read of the same card within `3,000 ms` is ignored without extending the cooldown window.

## Project Structure

- `app/src/main/assets/stations.json` — 36 operating stations in order.
- `app/src/main/java/com/example/gate/GateEngine.kt` — Pure-Kotlin gate validation, fare calculation, and cooldown engine.
- `app/src/main/java/com/example/model/Models.kt` — Station, Room entities, and state enums.
- `app/src/main/java/com/example/data/` — `StationParser`, Room DAOs, `PyGateDatabase`, `GateSettingsStore`, and `PyGateRepository`.
- `app/src/main/java/com/example/nfc/NfcReaderController.kt` — Android `NfcAdapter` reader mode helper for NTAG/MIFARE tags.
- `app/src/main/java/com/example/ui/` — `PyGateViewModel`, shared components, and `Gate`, `Cards`, `Logs`, and `Stations` Compose screens.
- `app/src/test/java/com/example/GateEngineTest.kt` — Unit tests for all gate rules, cooldown edge cases, demo fare calculation, and the 36-station dataset.

## Running Tests

```bash
./gradlew :app:testDebugUnitTest
```

## Release APK & GitHub Actions

- A prebuilt debug APK is included at `release/py-gate-debug.apk`.
- The workflow in `.github/workflows/android-ci.yml` runs on pushes/PRs to `main`/`master` and tags matching `v*`:
  - Decodes `debug.keystore.base64` (or generates a debug keystore if absent).
  - Runs `./gradlew :app:testDebugUnitTest` and `./gradlew :app:assembleDebug`.
  - Copies the built APK to `release/py-gate-debug.apk` and uploads both the APK and unit test report as workflow artifacts.
  - On `v*` tags, publishes `release/*.apk` to a GitHub Release (and builds a signed `release/py-gate-release.apk` automatically when `RELEASE_KEYSTORE_BASE64`, `STORE_PASSWORD`, and `KEY_PASSWORD` repository secrets are configured).

