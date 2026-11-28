# Finance Tracker (LKR)

> **GitHub Repository Description:**  
> `Offline-first personal & business finance manager for Android (Kotlin, Jetpack Compose, Material 3, Room) featuring LKR budgeting, transaction ledger with bulk actions, analytics, savings goals, biometric app lock, and CSV/Excel/JSON backup & restore.`

**Version:** `2.0` (`versionCode = 4`)  
**Package / Application ID:** `com.aistudio.oshanfinance.xkpzqm`  
**Platform:** Android (`minSdk 24` / Android 7.0+ • `targetSdk 36` / `compileSdk 36`)

---

## Overview

**Finance Tracker** is an offline-first Material Design 3 Android application built with Kotlin and Jetpack Compose for managing Sri Lankan Rupee (LKR) personal and small-business finances. It tracks **Income**, **Expenses**, **Savings**, and **Investments** locally with zero cloud or network dependencies, backed by Room SQLite persistence and Jetpack DataStore preferences.

---

## Key Features

- **Executive Dashboard:**
  - Total Net Worth summary card, Income/Expense KPIs, Net Savings, and Savings Rate (%).
  - Interactive category spending donut chart with ranked category breakdown.
  - Month-over-Month (MoM) variance tracking and Year/Month period filtering.
- **Transactions Ledger:**
  - Full CRUD support (create, view, edit, and delete transactions with snackbar Undo).
  - Search by description/notes and filter by year, month, and transaction type (`Income`, `Expense`, `Savings`, `Investment`).
  - Multi-select bulk actions for bulk category updates and bulk deletion.
- **Monthly Budget Tracker:**
  - Per-category monthly spending limits with progress tracking and warning indicators.
  - One-tap copy of budgets from the previous month, plus inline category management.
- **Analytics & Trends:**
  - Annual and category-level spending breakdowns and cash-flow trend views.
- **Savings Goals:**
  - Create savings targets, record goal deposits, track completion percentages, and undo deletions.
- **Categories & Branding Customization:**
  - Create, edit, archive (soft-delete), restore, or permanently delete categories with custom colors and icons.
  - Customize the in-app header title and subtitle directly in Settings.
- **Export, Backup & Restore:**
  - Export transactions and summaries to **CSV** or **Excel Spreadsheet XML** (`Storage Access Framework`).
  - Full **JSON Backup & Restore** with atomic Room database transactions, plus direct sharing to **Google Drive** via scoped `FileProvider`.
  - Optional sample workbook loader and full data reset controls.

---

## Security & Privacy Highlights

- **100% Offline-First:** Zero `INTERNET` or broad storage permissions; `android:usesCleartextTraffic="false"`.
- **Device Credential App Lock:** Optional PIN / Pattern / Biometric gate (`KeyguardManager`) that automatically re-locks when backgrounded and blocks composition of financial UI until DataStore resolves lock state.
- **Privacy Screen (`FLAG_SECURE`):** Opt-in toggle under **Settings > Security & Privacy** to block screenshots and mask Recent Apps previews.
- **Backup & Extraction Hardening:** `android:allowBackup="false"` and strict `data_extraction_rules.xml` exclusions for `root`, `database`, `sharedpref`, and `file` domains in both `<cloud-backup>` and `<device-transfer>`.
- **Input & Export Safety:** Spreadsheet formula-injection sanitization on CSV/Excel exports, 20 MB import size limit to prevent OOM, strict JSON schema/bound validation before transactional restore, and parameterized Room SQL queries.
- **Release Hardening:** R8 code minification (`isMinifyEnabled = true`), resource shrinking (`isShrinkResources = true`), and ProGuard rules configured for release builds.

---

## Tech Stack

| Layer | Technology |
|---|---|
| **Language** | Kotlin (`2.2.10`) |
| **UI & Design** | Jetpack Compose (`Compose BOM 2024.09.00`), Material Design 3, Edge-to-Edge |
| **Navigation** | Navigation Compose (`2.8.9`) with adaptive `NavigationBar` / `NavigationRail` |
| **Architecture** | MVVM (`ViewModel`, `StateFlow`, `collectAsStateWithLifecycle`, Coroutines `1.10.2`) |
| **Local Database** | Room (`2.7.0`) with KSP (`2.3.5`) & exported schema JSON (`app/schemas/`) |
| **Preferences** | Jetpack DataStore Preferences (`1.1.7`) |
| **Testing** | JUnit 4 (`4.13.2`), Coroutines Test, Compose UI Test, Robolectric (`4.16.1`) |
| **Build System** | Android Gradle Plugin (`9.1.1`), Gradle Kotlin DSL |

---

## Project Structure

```text
app/
├── schemas/                         # Exported Room database schemas (v1+)
├── proguard-rules.pro               # R8 keep rules for Room, FileProvider, ViewModels
└── src/
    ├── main/
    │   ├── AndroidManifest.xml      # Offline permissions, allowBackup=false, FileProvider
    │   ├── res/xml/                 # data_extraction_rules.xml, backup_rules.xml, file_paths.xml
    │   └── java/com/example/
    │       ├── MainActivity.kt      # Edge-to-edge host, App Lock gate, FLAG_SECURE toggle
    │       ├── OshanFinanceApplication.kt
    │       ├── data/
    │       │   ├── local/           # AppDatabase, AppPreferences, DAOs, Entities, TypeConverters
    │       │   └── repository/      # FinanceRepository, BackupExportManager (Dispatchers.Default)
    │       ├── domain/model/        # TransactionType, FinanceModels, FinanceFormatter (LKR)
    │       └── ui/
    │           ├── components/      # TransactionEditorSheet, CategoryEditorDialog, Charts, Bars
    │           ├── navigation/      # AppDestination, OshanFinanceApp scaffold
    │           ├── screens/         # Dashboard, Transactions, Budget, Analytics, Goals, Settings
    │           ├── theme/           # Material 3 Light/Dark color schemes, typography, shapes
    │           └── viewmodel/       # FinanceViewModel, SettingsViewModel
    └── test/java/com/example/       # Unit & Robolectric simulation test suites
```

---

## Building & Running

### Prerequisites
- Android Studio (Ladybug or newer) / JDK 11+
- Android SDK Platform 36

### Build & Test Commands
Run Gradle tasks from the project root:

```bash
# Run pure JVM unit tests (export sanitization, backup validation, formatter)
gradle :app:testDebugUnitTest --tests "com.example.ExampleUnitTest"

# Run full unit & Robolectric test suite (requires Maven Central access for Robolectric SDK)
gradle :app:testDebugUnitTest

# Build debug APK
gradle :app:assembleDebug

# Verify R8 minification on release build
gradle :app:minifyReleaseWithR8
```

### Signed Release Builds
Release signing in `app/build.gradle.kts` reads upload keystore credentials from environment variables (or falls back to `my-upload-key.jks` at the project root):

```bash
export KEYSTORE_PATH=/path/to/upload-keystore.jks
export STORE_PASSWORD=your_store_password
export KEY_PASSWORD=your_key_password

gradle :app:bundleRelease
```

---

## Suggested GitHub Topics

`android` `kotlin` `jetpack-compose` `material-design-3` `room-database` `personal-finance` `budget-tracker` `offline-first` `mvvm`
