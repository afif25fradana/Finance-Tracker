# Finance Tracker

[![Tests](https://github.com/afif25fradana/Finance-Tracker/actions/workflows/tests.yml/badge.svg)](https://github.com/afif25fradana/Finance-Tracker/actions/workflows/tests.yml)
[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)

Finance Tracker is an offline-first personal finance app for Android built with Jetpack Compose and Room. It tracks daily income, expenses, and recurring bills in whole Indonesian Rupiah without requiring account registration, internet permissions, or cloud data synchronization.

## Why It Exists

Most personal finance apps require account sign-ups, sync sensitive financial transactions to third-party clouds, bundle telemetry, or mishandle Indonesian Rupiah by imposing irrelevant fractional decimal cents.

Finance Tracker was built for personal daily bookkeeping to solve three specific needs:
- **Strict Data Privacy**: All financial records stay on-device in a local SQLite database. The Android manifest deliberately omits `android.permission.INTERNET`, ensuring no remote network sockets can be opened by the app.
- **Rupiah Precision**: Ledger calculations use 64-bit integers (`Long`) to eliminate floating-point rounding errors on large monetary sums.
- **Quick Manual Entry**: Fast transaction capture with Rupiah preset chips (+Rp10.000 to +Rp500.000) and customizable categories, without automated bank scraping or background sync overhead.

It is an indie tool built for individual daily use, not an enterprise accounting system or multi-currency platform.

## Features

- **Offline-Only Storage**: Local Room SQLite database with zero ads, analytics trackers, or network permissions.
- **Rupiah Ledger Math**: Stored and calculated as 64-bit whole integers (`Long`) without decimal division.
- **Fast Entry**: Pre-configured quick-add chips (+Rp10.000, +Rp25.000, +Rp50.000, +Rp100.000, +Rp500.000) with custom notes.
- **Credit & Receivables Tracking**: Track Paylater liabilities and talangan receivables without premature cash distortion; obligations bridge to cashflow only upon physical settlement.
- **Obligations & Receivables Card**: Dedicated dashboard card with a 1-tap settlement workflow to resolve obligations and record settled cashflow directly.
- **Cashflow Insights**: 5-month cashflow bars, monthly totals, and category spending distributions powered by Vico.
- **Bill Reminders**: Scheduled notifications at 09:00 local time via `AlarmManager` prompting manual entry on due dates. The app never auto-logs transactions.
- **Data Portability**: Date-filtered CSV and JSON exports with formula sanitization, alongside validated single-file JSON backup and restore.

## Screenshots

<table>
  <tr>
    <td align="center" width="33%">
      <img src="Asset/screenshots/dashboard.png" width="200" alt="Dashboard"><br>
      <b>Dashboard</b><br>Balance, cashflow & category breakdown
    </td>
    <td align="center" width="33%">
      <img src="Asset/screenshots/add.png" width="200" alt="Add transaction"><br>
      <b>Add Transaction</b><br>Quick income / expense entry
    </td>
    <td align="center" width="33%">
      <img src="Asset/screenshots/history.png" width="200" alt="History"><br>
      <b>History</b><br>Month-grouped list with monthly totals
    </td>
  </tr>
  <tr>
    <td align="center" width="33%">
      <img src="Asset/screenshots/categories.png" width="200" alt="Categories"><br>
      <b>Categories</b><br>Custom colors and icon glyphs
    </td>
    <td align="center" width="33%">
      <img src="Asset/screenshots/edit-transaction.png" width="200" alt="Edit transaction"><br>
      <b>Edit Transaction</b><br>Transaction details and amount presets
    </td>
    <td align="center" width="33%">
      <img src="Asset/screenshots/reminders.png" width="200" alt="Recurring reminders"><br>
      <b>Reminders</b><br>Bill reminders with due date tracking
    </td>
  </tr>
  <tr>
    <td align="center" width="33%">
      <img src="Asset/screenshots/export.png" width="200" alt="Export"><br>
      <b>Export</b><br>Date-range CSV and JSON exports
    </td>
    <td align="center" width="33%">
      <img src="Asset/screenshots/backup.png" width="200" alt="Backup & Restore"><br>
      <b>Backup & Restore</b><br>Versioned JSON backup and restore
    </td>
    <td align="center" width="33%">
    </td>
  </tr>
</table>

## Installation

### Download Pre-Built APK

Download the latest release directly to your Android device:
[FinanceTracker-v1.1.0.apk](https://github.com/afif25fradana/Finance-Tracker/releases/download/v1.1.0/FinanceTracker-v1.1.0.apk)

Because this is a direct self-signed APK outside Google Play, Android may ask you to allow **Install unknown apps** for your browser or file manager when opening the file.
If Google Play Protect prompts on an unrecognized publisher, tap **More details** -> **Install anyway** to install the app.

#### Checksum Verification

| File | SHA-256 Hash |
| :--- | :--- |
| `FinanceTracker-v1.1.0.apk` | `e9d26deef831b48afde0727a86fed7ad5077ef69d90b00194db34944fcbe9655` |

To verify on Windows (PowerShell):
```powershell
Get-FileHash FinanceTracker-v1.1.0.apk -Algorithm SHA256
```

To verify on macOS or Linux:
```bash
sha256sum FinanceTracker-v1.1.0.apk
```

## Quick Start (Developers)

### Prerequisites

- **JDK**: Java Development Kit 21 or higher (bundled Android Studio JBR supported).
- **Android SDK**: `compileSdk 36`, `minSdk 26`, `targetSdk 36`.

### Building and Testing

```bash
# Clone the repository
git clone https://github.com/afif25fradana/Finance-Tracker.git
cd Finance-Tracker

# Run unit test suite
./gradlew :app:testDebugUnitTest       # macOS / Linux
.\gradlew.bat :app:testDebugUnitTest   # Windows (PowerShell)

# Assemble debug APK
./gradlew :app:assembleDebug           # macOS / Linux
.\gradlew.bat :app:assembleDebug       # Windows (PowerShell)
```

## Verified Commands

| Task | Windows (PowerShell) | macOS / Linux | Description |
| :--- | :--- | :--- | :--- |
| **Unit Tests** | `.\gradlew.bat :app:testDebugUnitTest` | `./gradlew :app:testDebugUnitTest` | Runs unit test suite (Robolectric + Coroutines Test) |
| **Debug Build** | `.\gradlew.bat :app:assembleDebug` | `./gradlew :app:assembleDebug` | Outputs debug APK to `app/build/outputs/apk/debug/app-debug.apk` |
| **Static Analysis** | `.\gradlew.bat :app:lintDebug` | `./gradlew :app:lintDebug` | Runs Android Lint checks against code and resources |
| **Connected Tests** | `.\gradlew.bat :app:connectedDebugAndroidTest` | `./gradlew :app:connectedDebugAndroidTest` | Runs on-device Compose UI instrumentation tests |
| **Install Debug** | `.\gradlew.bat :app:installDebug` | `./gradlew :app:installDebug` | Deploys debug build to connected device or emulator |

## Scope & Architecture

### What Is Included

- **Presentation**: Single-activity architecture with Jetpack Compose (Material 3), unidirectional data flow (UDF), and type-safe Navigation Compose routes (`@Serializable`).
- **Persistence**: Jetpack Room SQLite database with Kotlin Coroutines `Flow` queries and atomic foreign-key constraints.
- **Reminders**: Inexact `AlarmManager` scheduling with a `BroadcastReceiver` that reschedules alarms on `BOOT_COMPLETED` and `MY_PACKAGE_REPLACED`.
- **Defensive Safeguards**:
  - Manifest omits `android.permission.INTERNET`, ensuring Android OS prevents socket creation.
  - CSV exports sanitize text cells starting with `\t`, `\r`, or (after `trimStart()`) `=`, `+`, `-`, `@` with a single-quote prefix to mitigate spreadsheet injection, while numeric `Long` columns serialize directly as unquoted integers.
  - Backup importer validates schema version, ID uniqueness, positive amounts, valid epoch dates, and string length caps (`MAX_NOTE_LENGTH = 100`, `MAX_CATEGORY_NAME_LENGTH = 36`) prior to database insertion.

### What Is Intentionally Omitted

- **Zero Cloud Infrastructure**: No remote servers, user auth, cloud synchronization, or telemetry collection.
- **Single Currency (IDR)**: Monetary amounts are whole Indonesian Rupiah only; multi-currency conversions and decimal subdivisions are out of scope.
- **Manual Bookkeeping**: No automated bank account scraping or background transaction parsing.
- **Single-User Scope**: Local device storage without multi-tenant or multi-account user partitioning.

For detailed architecture diagrams, Room entity relationships, and JSON backup schema specifications, see [TECHNICAL.md](TECHNICAL.md).

## Usage Notes

- All transactions are tracked in whole Indonesian Rupiah (`Rp`) without decimal subdivisions.
- Reminders notify you at 09:00 on scheduled due dates without auto-logging charges.
- Restoring a backup replaces the current database completely rather than merging records.
- All data remains strictly on your device; export a backup before wiping or switching devices.

## License

This project is licensed under the [MIT License](LICENSE).
