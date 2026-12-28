# Finance Tracker: Architecture and Development

Technical documentation covering architecture, build setup, testing, and security.

---

## Table of Contents

1. [Architecture & Codebase Layout](#architecture--codebase-layout)
2. [Prerequisites & Toolchain](#prerequisites--toolchain)
3. [Building From Source](#building-from-source)
4. [Testing & Quality Verification](#testing--quality-verification)
5. [Data Integrity & Security Safeguards](#data-integrity--security-safeguards)
6. [Backup & Schema Format](#backup--schema-format)
7. [License](#license)

---

## Architecture & Codebase Layout

Finance Tracker follows a single-activity architecture built with Android Jetpack libraries:

- Presentation: Jetpack Compose (Material 3, Compose BOM `2026.09.00`) with unidirectional data flow (UDF), bundled `Manrope`/`Inter` fonts, and live theme/palette switching (`Forest Olive` default, `Nordic Cobalt`; `SYSTEM`/`LIGHT`/`DARK`) stored via `SharedPreferences` + `StateFlow<ThemeConfig>` in `ThemePreferences.kt`.
- Persistence: Room `2.8.5` SQLite database (`version = 3`, `exportSchema = true`, committed baseline `app/schemas/com.financetracker.app.data.AppDatabase/3.json`) with Flow-based DAOs and transactional operations.
- Navigation: Navigation Compose `2.10.2` with a 5-slot bottom bar: four Indonesian tabs (`Beranda`, `Riwayat`, `Kategori`, `Alat`) plus a center `+` Add button. Reminders, export, and backup are accessed via `Alat`.
- Charts: Vico `3.4.0` for `Arus kas 5 bulan` grouped bars and `Tren pengeluaran` trend lines; `Pengeluaran bulan ini` uses custom Compose horizontal progress bars.
- Serialization: Kotlinx Serialization `1.13.0` for JSON backup files.
- Reminders: `AlarmManager` with `BroadcastReceiver` to post notifications on scheduled due dates across device reboots.

```
Finance-Track/
├── app/
│   ├── schemas/com.financetracker.app.data.AppDatabase/
│   │   └── 3.json                                # Exported Room schema baseline (version 3)
│   ├── src/
│   │   ├── main/
│   │   │   ├── AndroidManifest.xml
│   │   │   ├── java/com/financetracker/app/
│   │   │   │   ├── MainActivity.kt               # Single activity host
│   │   │   │   ├── backup/                       # JSON backup codec, validator, and restorer
│   │   │   │   │   ├── BackupCodec.kt
│   │   │   │   │   ├── BackupModels.kt
│   │   │   │   │   ├── BackupRestorer.kt
│   │   │   │   │   └── BackupValidator.kt
│   │   │   │   ├── data/                         # Room database, DAOs, and entities
│   │   │   │   │   ├── AppDatabase.kt
│   │   │   │   │   ├── dao/
│   │   │   │   │   │   ├── BackupDao.kt
│   │   │   │   │   │   ├── CategoryDao.kt
│   │   │   │   │   │   ├── DebtDao.kt
│   │   │   │   │   │   ├── RecurringItemDao.kt
│   │   │   │   │   │   └── TransactionDao.kt
│   │   │   │   │   └── entity/
│   │   │   │   │       ├── Category.kt
│   │   │   │   │       ├── DebtItem.kt
│   │   │   │   │       ├── DebtStatus.kt
│   │   │   │   │       ├── DebtType.kt
│   │   │   │   │       ├── RecurringFrequency.kt
│   │   │   │   │       ├── RecurringItem.kt
│   │   │   │   │       ├── Transaction.kt
│   │   │   │   │       └── TransactionType.kt
│   │   │   │   ├── export/                       # CSV and JSON export formatting
│   │   │   │   │   └── Exporter.kt
│   │   │   │   ├── reminder/                     # AlarmManager scheduler and notification receiver
│   │   │   │   │   ├── ReminderReceiver.kt
│   │   │   │   │   └── ReminderScheduler.kt
│   │   │   │   └── ui/                           # Jetpack Compose UI and ViewModels
│   │   │   │       ├── backup/                   # Backup and restore screen
│   │   │   │       ├── categories/               # Category management screen
│   │   │   │       ├── components/               # Shared UI components, formatters, and icons
│   │   │   │       │   ├── CategoryIcons.kt
│   │   │   │       │   ├── Charts.kt
│   │   │   │       │   ├── EmptyState.kt
│   │   │   │       │   ├── Format.kt
│   │   │   │       │   ├── ObligationsCard.kt
│   │   │   │       │   ├── Selectors.kt
│   │   │   │       │   └── TransactionRow.kt
│   │   │   │       ├── dashboard/                # Main dashboard screen
│   │   │   │       ├── entry/                    # Add/edit transaction screen
│   │   │   │       ├── export/                   # Export screen
│   │   │   │       ├── history/                  # Transaction history list screen
│   │   │   │       ├── recurring/                # Recurring bill reminders screen
│   │   │   │       ├── tools/
│   │   │   │       │   └── ToolsScreen.kt        # Theme/palette controls and links to reminders, export, backup
│   │   │   │       └── theme/                    # Material 3 theme, palettes, typography, and ThemePreferences.kt
│   │   │   │           ├── Color.kt
│   │   │   │           ├── Theme.kt
│   │   │   │           ├── ThemePreferences.kt
│   │   │   │           └── Type.kt
│   │   │   └── res/                              # Drawables, fonts, mipmaps, and app resources
│   │   │       └── font/                         # inter_{regular,medium,semibold}.ttf, manrope_{semibold,bold,extrabold}.ttf
│   │   ├── test/                                 # Unit test suites covering ViewModels, DAOs, and utilities
│   │   └── androidTest/                          # Compose UI and Room instrumentation tests
│   └── build.gradle.kts                          # Module build script and dependency declarations
├── gradle/
│   ├── libs.versions.toml                        # Version catalog (dependencies and plugins)
│   └── wrapper/                                  # Gradle wrapper 9.9.4
└── settings.gradle.kts
```

---

## Prerequisites & Toolchain

- **JDK**: Java Development Kit 21 for compilation and CI (`jvmToolchain(21)`, CI uses Temurin 21). Any `gradle/gradle-daemon-jvm.properties` pinning a different daemon JVM (such as 25) is a local, gitignored file (not tracked in the repository).
- **Android SDK**:
  - `minSdk`: 26 (Android 8.0 Oreo)
  - `targetSdk`: 36 (Android 16)
  - `compileSdk`: 37
- **Toolchain pins**: AGP `9.5.3`, Gradle `9.9.4` (`gradlew` / `gradlew.bat`), Kotlin `2.4.21`, KSP `2.3.16`, Compose BOM `2026.09.00`, Navigation Compose `2.10.2`, Lifecycle `2.11.1`, Room `2.8.5`, Vico `3.4.0`, Coroutines `1.11.0`, Serialization `1.13.0`, Robolectric `4.18.1`.

---

## Building From Source

### Using Android Studio

1. Open Android Studio (supporting AGP 9.5+ and JDK 21+).
2. Select **Open** and choose the `Finance-Track` folder.
3. Allow Gradle to complete the project sync.
4. Select the `app` configuration in the toolbar and click **Run** (or `Shift + F10`).

### Using the Command Line

To assemble the debug APK:

```bash
# macOS / Linux
./gradlew :app:assembleDebug

# Windows (PowerShell)
.\gradlew.bat :app:assembleDebug
```

Gradle outputs the APK to `app/build/outputs/apk/debug/app-debug.apk`.

To install directly onto an active device or running emulator:

```bash
# macOS / Linux
./gradlew :app:installDebug

# Windows (PowerShell)
.\gradlew.bat :app:installDebug
```

---

## Testing & Quality Verification

### Unit Test Suite

Run the unit test suite covering ViewModels, Room DAOs, backup encoding, reminders, and formatters (see the CI badge above for latest status):

```bash
# macOS / Linux
./gradlew :app:testDebugUnitTest

# Windows (PowerShell)
.\gradlew.bat :app:testDebugUnitTest
```

### Static Analysis (Android Lint)

Android Lint checks are configured to catch potential API and resource issues. The codebase maintains a clean 0-error status:

```bash
# macOS / Linux
./gradlew :app:lintDebug

# Windows (PowerShell)
.\gradlew.bat :app:lintDebug
```

### Instrumented Compose UI Tests

Instrumented tests cover UI interactions, process death restoration, and database queries on an emulator or device (API 26+):

```bash
# macOS / Linux
./gradlew :app:connectedDebugAndroidTest

# Windows (PowerShell)
.\gradlew.bat :app:connectedDebugAndroidTest
```

---

## Data Integrity & Security Safeguards

- Zero network permissions: The manifest omits `android.permission.INTERNET`. The app cannot open network sockets.
- Atomic settlement bridge idempotency: Inside `DebtDao.settleDebt()`, an atomic Room transaction verifies `status == UNPAID` before recording cashflow transactions with the default prefix `"[Pelunasan] "` (clamped to `MAX_NOTE_LENGTH = 100`). Repeated invocations return the existing settlement transaction ID without generating duplicate cash deductions on rapid taps. `BackupValidator` keeps compatibility with legacy `"[Settlement] "` transaction notes (`<= 215` chars).
- Foreign key RESTRICT protection: SQLite foreign keys enforce `ON DELETE RESTRICT` from child records (`transactions`, `recurring_items`, `debt_items`) referencing `categories.id`. Category deletion requires reassignment in the UI, and backup restoration performs child-first deletion to prevent constraint violations.
- Backup validation: `BackupValidator` checks all JSON payloads before database insertion, enforcing schema versions (`1..2`), `currency == "IDR"`, positive amounts capped at `MAX_INPUT_AMOUNT = 999_999_999_999L`, `VALID_EPOCH_DAYS = 0L..730_500L`, valid category associations, non-empty names/providers, field length limits (`MAX_NOTE_LENGTH = 100`, `MAX_CATEGORY_NAME_LENGTH = 36`, `provider <= 100`), and `debtItems` status/date/category invariants (`UNPAID` rows must have null `settledDate`/`settlementTxId`; `SETTLED` rows require `settledDate`; `BORROWED` maps to `EXPENSE` and `LENT` maps to `INCOME`).
- CSV formula injection protection: In `Exporter.kt`, `csvEscape()` checks text cells for leading `\t`, `\r`, or (after `trimStart()`) `=`, `+`, `-`, `@` and prefixes them unconditionally with a single quote (`'`), while numeric `Long` columns (`Amount`, `Total Income`, `Total Expenses`, `Net Balance`) bypass `csvEscape()` and serialize directly as unquoted integers.
- User-facing error handling: Error dialogs show sanitized messages rather than raw database paths or stack traces.
- Coroutine lifecycle safety: ViewModel coroutines rethrow `CancellationException` to preserve structured concurrency and reset in-flight state flags on failures.

---

## Backup & Schema Format

Backups are exported as UTF-8 encoded JSON with schema version `2`:

```json
{
  "schemaVersion": 2,
  "appVersion": "1.1.0",
  "currency": "IDR",
  "createdAt": "2026-10-01T10:00:00Z",
  "categories": [
    { "id": 1, "name": "Makan & Minum", "type": "EXPENSE", "color": 4294198070, "icon": "restaurant", "isDefault": true },
    { "id": 2, "name": "Gaji & Pendapatan", "type": "INCOME", "color": 4279981379, "icon": "payments", "isDefault": true }
  ],
  "transactions": [
    { "id": 1, "amount": 25000, "type": "EXPENSE", "categoryId": 1, "date": 20728, "note": "Makan siang" }
  ],
  "recurringItems": [
    { "id": 1, "amount": 150000, "categoryId": 1, "frequency": "MONTHLY", "nextDueDate": 20758 }
  ],
  "debtItems": [
    { "id": 1, "amount": 120000, "type": "BORROWED", "status": "UNPAID", "categoryId": 1, "provider": "SPaylater", "note": "Dinner bill", "dueDate": 20760, "settledDate": null, "settlementTxId": null },
    { "id": 2, "amount": 50000, "type": "LENT", "status": "UNPAID", "categoryId": 2, "provider": "Budi", "note": "Lunch talangan", "dueDate": 20759, "settledDate": null, "settlementTxId": null }
  ]
}
```

Dates are represented as integer epoch days (`LocalDate.toEpochDay()`), and amounts are stored as whole-number 64-bit integers (`Long`). English category names and notes from earlier exports remain valid.

Legacy version 1 backups still restore with default empty debt items.

---

## License

This project is licensed under the [MIT License](LICENSE).
