# Security Summary

**Reviewed Files**: 26
**Issues Resolved**: 4

### Issues Resolved
| Area | File | Line | What Was Happening | Impact | Status | How It Was Fixed |
|---|---|---|---|---|---|---|
| Lock Screen Cold-Start Race | `app/src/main/java/com/example/MainActivity.kt` | 105 | `appLockEnabled` initialized to `false` while DataStore loaded asynchronously, briefly composing financial screens behind the overlay. | Medium | Fixed | Exposed a tri-state `Boolean?` lock preference (`null` while loading) and rendered a neutral surface until loaded, composing `OshanFinanceApp` only after unlock. |
| Over-Broad FileProvider URI Grants & Stale Cache Backups | `app/src/main/java/com/example/ui/screens/SettingsScreen.kt` | 1149 | Every installed share handler for `application/json` received explicit `grantUriPermission`, and cached JSON backups persisted indefinitely. | Medium | Fixed | Scoped explicit URI grant strictly to Google Drive (`com.google.android.apps.docs`), relied on `clipData` temporary chooser grants otherwise, and pruned stale cached backups older than 1 hour. |
| CSV & Excel Formula Injection | `app/src/main/java/com/example/data/repository/BackupExportManager.kt` | 306 | User-entered descriptions, notes, category names, and goal titles starting with `=`, `+`, `-`, `@`, `\t`, or `\r` were written verbatim into CSV and Excel XML string cells. | Medium | Fixed | Added `sanitizeSpreadsheetCell` to prefix dangerous leading characters with `'` across CSV cells and Excel XML string cells while leaving numeric cells typed as `Number`. |
| Unbounded Backup Read & Loose Restore Validation | `app/src/main/java/com/example/ui/screens/SettingsScreen.kt` | 939 | Selecting a very large file via `*/*` loaded the entire stream into memory without size limits, and backup JSON parsing did not reject duplicate category IDs or invalid dates/bounds. | Medium | Fixed | Enforced a 20 MB stream/descriptor cap in `readTextFromUri` and validated positive IDs, unique category IDs, finite bounded amounts, valid months/years, and hex colors in `parseBackupJson`. |

### Safeguards Verified
| Area | File | How It's Protected |
|---|---|---|
| Secrets & Network Exposure | `app/src/main/AndroidManifest.xml` | Zero hardcoded API keys, zero network permissions, and `android:usesCleartextTraffic="false"`. |
| Android Auto Backup | `app/src/main/AndroidManifest.xml` | `android:allowBackup="false"` prevents unencrypted cloud ADB/backup extraction of private Room and DataStore files. |
| Database Queries | `app/src/main/java/com/example/data/local/dao/TransactionDao.kt` | All Room SQL queries use compile-time parameterized bindings (`:year`, `:month`, `:categoryId`, `:ids`) with no raw SQL string concatenation. |
| FileProvider Path Confinement | `app/src/main/res/xml/file_paths.xml` | `FileProvider` is non-exported (`exported="false"`) and strictly restricted to `cacheDir/backups/`. |
| Privacy Screen Protection | `app/src/main/java/com/example/MainActivity.kt` | Toggles `WindowManager.LayoutParams.FLAG_SECURE` to block screenshots and blank Recent Apps previews when enabled. |
| Transactional Restore Safety | `app/src/main/java/com/example/data/repository/FinanceRepository.kt` | Validates foreign keys, ID uniqueness, and finite numeric bounds before executing `database.withTransaction` delete/insert operations. |

## PoC Verification

### Lock Screen Cold-Start Bypass & Background Composition

#### Summary
| Field | Value |
|---|---|
| Issue Type | Race Condition / Sensitive Screen Exposure Before Lock Gate |
| Impact | Medium |
| Affected File | `app/src/main/java/com/example/MainActivity.kt:105` |
| Test Scenario | Cold-launch app with `app_lock_enabled = true` persisted in DataStore while preferences load asynchronously. |

#### How It Was Fixed
`SettingsViewModel.appLockEnabled` now emits `null` until DataStore delivers the persisted setting, and `MainActivity` holds a blank neutral `Surface` while `null` and composes only `AppLockOverlay` when locked.

#### Step-by-Step Trace
| Step | What Happens in the Code | Outcome |
|---|---|---|
| 1 | App starts and `SettingsViewModel.appLockEnabled` starts at `initialValue = null` (`SettingsViewModel.kt:30-35`). | Lock state is loading |
| 2 | `MainActivity` evaluates `when { appLockEnabledState == null -> Surface(...) }` (`MainActivity.kt:105-114`). | No balances or ledger composables enter the tree |
| 3 | DataStore emits `true`; `when` switches to `AppLockOverlay` (`MainActivity.kt:115-120`) without composing `OshanFinanceApp` until `isUnlocked == true`. | **Handled Safely** |

#### Conclusion
**Fix Verified** - Sensitive financial screens are never composed or flashed before DataStore resolves the lock preference or while the app is locked.

### Over-Broad FileProvider URI Permission Grant

#### Summary
| Field | Value |
|---|---|
| Issue Type | Excess IPC URI Permission Delegation |
| Impact | Medium |
| Affected File | `app/src/main/java/com/example/ui/screens/SettingsScreen.kt:1188` |
| Test Scenario | Trigger "Backup to Your Google Drive" on a device with multiple third-party apps registered for `ACTION_SEND` `application/json`. |

#### How It Was Fixed
Removed the `queryIntentActivities` loop that granted `FLAG_GRANT_READ_URI_PERMISSION` to every installed JSON share target, scoping explicit grants solely to `com.google.android.apps.docs` when installed and relying on system chooser `clipData` grants otherwise.

#### Step-by-Step Trace
| Step | What Happens in the Code | Outcome |
|---|---|---|
| 1 | User taps Backup to Drive; stale backups older than 1 hour are pruned (`SettingsScreen.kt:1150-1155`). | Cache stays clean |
| 2 | `driveIntent` resolves `com.google.android.apps.docs` (`SettingsScreen.kt:1190-1193`). | Only Drive is targeted |
| 3 | `grantUriPermission` is called solely for `"com.google.android.apps.docs"` (`SettingsScreen.kt:1195-1199`); non-Drive fallback delegates single-target selection to Android's chooser (`SettingsScreen.kt:1204-1210`). | **Handled Safely** |

#### Conclusion
**Fix Verified** - Unrelated third-party apps no longer receive persistent read grants to cached financial backup files.

### CSV & Excel Spreadsheet Formula Injection

#### Summary
| Field | Value |
|---|---|
| Issue Type | Exported Spreadsheet Formula Injection |
| Impact | Medium |
| Affected File | `app/src/main/java/com/example/data/repository/BackupExportManager.kt:306` |
| Test Scenario | Export CSV and Excel XML containing transaction description `+1+1`, category `=HYPERLINK("http://evil.example")`, notes `@SUM(A1:A2)`, and goal `-2+3`. |

#### How It Was Fixed
Added `sanitizeSpreadsheetCell` to prefix any exported string cell starting with `=`, `+`, `-`, `@`, `\t`, or `\r` (after optional leading spaces) with a single quote `'`, applied in both `escapeCsv` and `xmlRow` string cells.

#### Step-by-Step Trace
| Step | What Happens in the Code | Outcome |
|---|---|---|
| 1 | Malicious description `+1+1` and category `=HYPERLINK(...)` pass into `generateCsv` / `generateExcelSpreadsheetXml`. | Enters export formatter |
| 2 | `escapeCsv` (`BackupExportManager.kt:316`) and `xmlRow` (`BackupExportManager.kt:326`) pass string cells through `sanitizeSpreadsheetCell` (`BackupExportManager.kt:306-313`). | Leading formula character is detected and prefixed with `'` |
| 3 | Output contains `'+1+1` in CSV and `&apos;+1+1` in Excel XML while numeric amounts remain `Number` cells (`ExampleUnitTest.kt:20-62`). | **Handled Safely** |

#### Conclusion
**Fix Verified** - Spreadsheet applications treat exported user text strictly as literal strings rather than executable formulas.

### Unbounded Backup Import & Malformed Schema Restore

#### Summary
| Field | Value |
|---|---|
| Issue Type | Resource Exhaustion & Backup Schema Bypass |
| Impact | Medium |
| Affected File | `app/src/main/java/com/example/ui/screens/SettingsScreen.kt:939` & `app/src/main/java/com/example/data/repository/BackupExportManager.kt:178` |
| Test Scenario | Import a >20 MB arbitrary file or a crafted JSON backup containing `-1200` amount, duplicate category IDs, or invalid month `"Septembruary"`. |

#### How It Was Fixed
Added a 20 MB descriptor and streaming byte cap in `readTextFromUri`, plus strict ID uniqueness, month/year domain, finite bounded amount, and hex color checks in `parseBackupJson` and `restoreFromSnapshot`.

#### Step-by-Step Trace
| Step | What Happens in the Code | Outcome |
|---|---|---|
| 1 | User selects a file via `OpenDocument`; `readTextFromUri` checks `AssetFileDescriptor.length` and counts streamed bytes up to 20 MB (`SettingsScreen.kt:944-970`). | Oversized files throw before OOM |
| 2 | Parsed JSON enters `parseBackupJson` (`BackupExportManager.kt:178-304`) where negative/infinite amounts, invalid months, and duplicate category IDs trigger `require(...)` failures. | Rejected before DB transaction |
| 3 | `restoreFromSnapshot` re-verifies uniqueness and foreign keys inside `database.withTransaction` (`FinanceRepository.kt:260-289`). | **Handled Safely** |

#### Conclusion
**Fix Verified** - Oversized files cannot exhaust memory and malformed backup payloads are rejected before altering existing database records.
