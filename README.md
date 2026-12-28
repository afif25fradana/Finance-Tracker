# Finance Tracker

[![Tests](https://github.com/afif25fradana/Finance-Tracker/actions/workflows/tests.yml/badge.svg)](https://github.com/afif25fradana/Finance-Tracker/actions/workflows/tests.yml)
[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)

Finance Tracker is an offline-first Android app for personal bookkeeping in whole Indonesian Rupiah (`IDR`). Built with Jetpack Compose and a local Room SQLite database, it uses an Indonesian (`id-ID`) UI to track daily cashflow, recurring bill reminders, Paylater obligations, and receivables.

<table align="center">
  <tr>
    <td align="center"><img src="Asset/screenshots/dashboard-light.png" width="200" alt="Finance Tracker Beranda in Forest Olive light theme showing Pocket Deck and active obligations"><br><b>Beranda</b><br><sub>Forest Olive, Light · Pocket Deck &amp; <code>Kewajiban aktif</code></sub></td>
    <td align="center"><img src="Asset/screenshots/charts-light.png" width="200" alt="Finance Tracker charts showing 5-month cashflow bars, category spending share, and expense trend line"><br><b>Charts &amp; spending</b><br><sub>Forest Olive, Light · <code>Arus kas 5 bulan</code> &amp; <code>Tren pengeluaran</code></sub></td>
    <td align="center"><img src="Asset/screenshots/dashboard-dark.png" width="200" alt="Finance Tracker Beranda in Nordic Cobalt dark theme"><br><b>Beranda</b><br><sub>Nordic Cobalt, Dark · Same dashboard in dark mode</sub></td>
    <td align="center"><img src="Asset/screenshots/charts-dark.png" width="200" alt="Finance Tracker charts in Nordic Cobalt dark theme showing 5-month cashflow bars, category spending share, and expense trend line"><br><b>Charts &amp; spending</b><br><sub>Nordic Cobalt, Dark · <code>Arus kas 5 bulan</code> &amp; <code>Tren pengeluaran</code></sub></td>
  </tr>
</table>

## Why it exists

Most personal finance apps require an account, send transaction history to remote servers, or treat Indonesian Rupiah as a decimal currency. I built Finance Tracker for single-device daily bookkeeping under three constraints:

- On-device storage only: all records stay in a local SQLite database. `AndroidManifest.xml` requests only `RECEIVE_BOOT_COMPLETED` and `POST_NOTIFICATIONS`, with no `android.permission.INTERNET`.
- Whole-Rupiah math: amounts are stored and summed as 64-bit integers (`Long`) with no decimal fractions or floating-point rounding.
- Manual entry only: you enter amounts with a custom numeric keypad and preset chips rather than bank scraping or background parsing.

## Installation

> [!NOTE]
> Screenshots and features in this README reflect the current `main` branch. The published pre-built APK below is still `v1.1.0`, which predates the Warm Pocket UI overhaul.

### Download pre-built APK

Download the latest published release APK to your Android device:
[FinanceTracker-v1.1.0.apk](https://github.com/afif25fradana/Finance-Tracker/releases/download/v1.1.0/FinanceTracker-v1.1.0.apk)

Because this APK is self-signed outside Google Play, Android may prompt you to allow **Install unknown apps** for your browser or file manager. If Google Play Protect warns about an unrecognized publisher, tap **More details** and **Install anyway** after checking the file hash.

| File | SHA-256 |
| :--- | :--- |
| `FinanceTracker-v1.1.0.apk` | `e9d26deef831b48afde0727a86fed7ad5077ef69d90b00194db34944fcbe9655` |

Verify on Windows (PowerShell):

```powershell
Get-FileHash FinanceTracker-v1.1.0.apk -Algorithm SHA256
```

Verify on macOS or Linux:

```bash
sha256sum FinanceTracker-v1.1.0.apk
```

### Build from source

Requires JDK 21+ (`jvmToolchain(21)`), Android SDK (`compileSdk 37`, `minSdk 26`, `targetSdk 36`), and the included Gradle wrapper (`9.9.4`).

```bash
git clone https://github.com/afif25fradana/Finance-Tracker.git
cd Finance-Tracker
./gradlew :app:assembleDebug       # macOS / Linux
```

On Windows PowerShell, run `.\gradlew.bat :app:assembleDebug`. Gradle writes the APK to `app/build/outputs/apk/debug/app-debug.apk`.

## Features

- **Warm Pocket cardless UI (`id-ID`)**: Bundled `Manrope` and `Inter` fonts with tabular numerals (`tnum`), Indonesian UI labels, notifications, and default categories.
- **5-slot bottom navigation**: Four Indonesian tabs (`Beranda`, `Riwayat`, `Kategori`, `Alat`) plus a center `+` squircle button. Reminders, export, and backup live under `Alat`.
- **Balance privacy and trend badge**: An eye toggle hides or shows the liquid cash balance on `Beranda`, next to a `% bln lalu` month-over-month delta badge.
- **2-stage transaction entry**: Stage 1 has mode pills (`Pengeluaran`, `Pemasukan`, `Paylater`, `Piutang`), four add chips (`+10rb`, `+25rb`, `+50rb`, `+100rb`), and a custom keypad (`000`, `0`, backspace with long-press clear, `Lanjut`). Stage 2 sets the date or due date, provider (for Paylater and Piutang), note, and category from a 3-column grid. Cash entries save in one tap; Paylater and Piutang use an explicit `Simpan` button. Saving triggers a root undo snackbar (`"Tersimpan · Rp..."` with `"Urungkan"`).
- **Obligations and 2-step settlement**: A 3-page swipeable Pocket Deck (`Kas`, `Paylater`, `Piutang`) and the `Kewajiban aktif` list keep unpaid Paylater bills and receivables separate from cash balance until settled. Tapping `Lunasi` or `Terima` opens a confirmation dialog with a cash-impact preview before recording a settlement transaction prefixed with `"[Pelunasan] "` (capped to `MAX_NOTE_LENGTH = 100`).
- **Charts and spending breakdown**: Vico `3.4.0` renders `Arus kas 5 bulan` (grouped bars) and `Tren pengeluaran` (line chart). `Pengeluaran bulan ini` uses custom Compose horizontal progress bars.
- **Searchable history**: Month-grouped transaction list with search, type and category filters, and monthly totals.

<table align="center">
  <tr>
    <td align="center"><img src="Asset/screenshots/quick-entry-dark.png" width="240" alt="Finance Tracker stage 1 transaction entry in Nordic Cobalt dark theme"><br><b>Catat transaksi</b><br><sub>Nordic Cobalt, Dark · Mode pills, 4 chips, <code>000</code> keypad</sub></td>
    <td align="center"><img src="Asset/screenshots/history-light.png" width="240" alt="Finance Tracker Riwayat screen in Forest Olive light theme showing 68 transactions"><br><b>Riwayat</b><br><sub>Forest Olive, Light · <code>68 transaksi</code>, search &amp; filters</sub></td>
  </tr>
</table>

- **Live theme and palette switching**: Choose `Forest Olive` (default) or `Nordic Cobalt` and switch between `Sistem`, `Terang`, and `Gelap` in `Alat` without recreating the Activity.
- **Categories with reassignment guard**: Manage expense and income categories with custom colors, icons, and reference counts. Foreign key `RESTRICT` rules and reassignment dialogs protect referenced rows.
- **Local bill reminders**: `AlarmManager` schedules notifications at `09:00` local time and reschedules after `BOOT_COMPLETED` and `MY_PACKAGE_REPLACED`.
- **CSV and JSON exports**: Export date-filtered ranges to CSV or JSON. Text cells in CSV starting with `\t`, `\r`, or (after trimming leading whitespace) `=`, `+`, `-`, `@` are prefixed with `'` to block spreadsheet formula injection. Numeric `Long` columns are written as unquoted integers.
- **Validated JSON backup and restore**: Schema v2 archives (`currency = "IDR"`) include all four tables (`Kategori`, `Transaksi`, `Pengingat`, `Kewajiban`). Restore still accepts v1 backups and legacy `"[Settlement] "` notes (`<= 215` chars). Validation enforces `MAX_INPUT_AMOUNT = 999_999_999_999L`, `VALID_EPOCH_DAYS = 0L..730_500L`, `MAX_CATEGORY_NAME_LENGTH = 36`, `MAX_NOTE_LENGTH = 100`, a `provider` cap of `100`, and `debtItems` state, date, and category checks. Restore replaces the current database instead of merging.

<table align="center">
  <tr>
    <td align="center"><img src="Asset/screenshots/tools-dark.png" width="240" alt="Finance Tracker Alat screen with theme mode, palette choices, reminders, export, and backup links"><br><b>Alat &amp; tema</b><br><sub>Nordic Cobalt, Dark · Mode, palette &amp; utilities</sub></td>
    <td align="center"><img src="Asset/screenshots/categories-light.png" width="240" alt="Finance Tracker Kategori screen showing 8 expense and 1 income category with reference counts"><br><b>Kategori</b><br><sub>Forest Olive, Light · <code>Pengeluaran</code> 8 &amp; <code>Pemasukan</code> 1</sub></td>
    <td align="center"><img src="Asset/screenshots/backup-light.png" width="240" alt="Finance Tracker Backup and Restore screen showing JSON v2 archive and 4-table counts"><br><b>Cadangkan &amp; pulihkan</b><br><sub>Forest Olive, Light · Arsip JSON v2 (<code>9</code>/<code>68</code>/<code>5</code>/<code>6</code>)</sub></td>
  </tr>
</table>

## Scope limits

- **Local-only SQLite**: No cloud sync, user accounts, bank API connections, or telemetry. Export a backup before wiping or switching devices.
- **Single currency (`IDR`)**: Whole-Rupiah `Long` amounts only; fractional decimals and multi-currency conversion are out of scope.
- **Mixed export and parser strings**: The UI and default categories are Indonesian (`id-ID`), while CSV and JSON export headers and type values stay English (`Date`, `Amount`, `Total Income`, `income`, `expense`). Legacy `"[Settlement] "` backup notes are still supported, and malformed backup JSON can show raw English `SerializationException` messages.
- **Manual reminder logging**: `09:00` local notifications remind you on due dates and never auto-create transactions.
- **Single-user only**: No multi-user profiles or budgeting envelopes.

## Developer docs

See [TECHNICAL.md](TECHNICAL.md) for architecture, Room schema details, toolchain pins, data-integrity checks, and the JSON backup specification.

Commands run by CI (`.github/workflows/tests.yml`):

| Task | macOS / Linux | Windows (PowerShell) |
| :--- | :--- | :--- |
| CI suite (unit tests, lint, release build) | `./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleRelease` | `.\gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleRelease` |
| Connected UI tests (API 26+) | `./gradlew :app:connectedDebugAndroidTest` | `.\gradlew.bat :app:connectedDebugAndroidTest` |

## License

Licensed under the [MIT License](LICENSE).
