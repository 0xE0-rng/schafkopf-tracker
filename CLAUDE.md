# Schafkopf Tracker — Project Rules

## Development Workflow
- When fixing a bug or building a new feature: **write a failing test first**, then fix the code, then confirm the test passes (TDD).

## Tech Stack
- Kotlin Multiplatform (KMP) + Compose Multiplatform 1.7.3 — Android primary target, iOS and wasmJs stubs
- SQLDelight 2.0.2 with `generateAsync = true` — SQLite 3.18 dialect
- DB migrations via numbered `.sqm` files (`1.sqm`, `2.sqm`, …) — always add a new migration for existing installs and update the main `Schafkopf.sq` schema
- Koin 4.0.0 — `viewModel { params -> ... }` factory pattern, `single { ... }` for repositories

## Database
- Schema: `composeApp/src/commonMain/sqldelight/eu/neondrift/schafkopf/db/Schafkopf.sq`
- Migrations: same directory, files `1.sqm` … `N.sqm`
- Android driver: `AndroidSqliteDriver` with `PRAGMA foreign_keys = ON` set in `onOpen` callback — needed for `ON DELETE CASCADE` to work
- `executeAsOneOrNull()` throws when multiple rows returned — use `executeAsList().isNotEmpty()` for existence checks
- Aggregate queries (`MAX`, `MIN`) return SQLDelight-generated wrapper types — use `.fieldName` to access the value

## Terminology (German UI)
- Games / rounds = **Spiele** (not "Runden")
- Game details = **Spieldetails** (not "Rundendetails")
- Stats label: **Spiele gespielt** (not "Runden gespielt")
- FAB / actions: **Spiel aufzeichnen** (not "Runde aufzeichnen")

## Schafkopf Domain Rules
- **Sauspiel** scoring: flat per-player (each pays/receives exactly `value`), NOT a cross-product across all pairs
- **Schneider** bonus = flat addition before modifier multiplication; **Schwarz** bonus stacks on top of Schneider
- **Klopfen** is a multiply-2 modifier and should be **enabled by default** in new rulesets
- **Kontra / Re** are multiply-2 modifiers; Re requires Kontra (linked via `requiresModifierId`)
- Modifier behavior on the record page is classified by `Modifier.kind` (domain): `LAUFENDE` (no chip, applies from laufende count), `RESULT_TRIGGERED` (Schneider/Schwarz result chips), `TOGGLE` (user chips). `RecordRoundState` holds one `allModifiers` list; every grouping is derived — never add parallel modifier lists
- `TOGGLE` modifiers with `displayLocation = OVERFLOW` sit behind the "···" chip on the record page; `ALWAYS` chips are inline
- The Schneider/Schwarz chips are rendered from the configured result-triggered modifiers (icon + name) and disappear when no enabled modifier triggers on that level
- Schneider/Schwarz have configurable icons (`schneiderIcon`, `schwarzIcon` on `GameConfig`)
- Scoring values live on the **modifiers** (`effectValue`); `laufendeUnitPts` / `schneiderBonusPts` / `schwarzBonusPts` on `GameConfig` are only seeds used when creating the default ruleset
- `currentDealerSeat` advances for sessions with ≥ 5 active players — only those sessions show the "sitting out" indicator
- Seat numbers are max+1 on join and never reused → gaps after players leave. All dealer rotation must go through `domain/DealerRotation.kt` (`resolveDealerSeat` / `nextDealerSeat`), never modulo arithmetic
- In `RecordRoundState`, `ramschLoserId` doubles as the Durchmarsch winner; `withRamschLoser` / `withDurchmarschToggled` must never clear each other's selection

## Platform Abstractions
- `rememberShareLauncher()` — Android: `Intent.ACTION_SEND`; iOS/wasmJs: no-op
- `rememberCsvPickerLauncher()` — Android: `ActivityResultContracts.GetContent` with `text/*`; iOS/wasmJs: no-op
- `rememberDeviceSyncFactory()` — Android: WebRTC via `stream-webrtc-android`; iOS/wasmJs: returns null (SyncScreen shows "nicht verfügbar")
- Clipboard: use `LocalClipboardManager.current` from Compose (works cross-platform, no expect/actual needed)
- ADB from WSL2: `adb -H 127.0.0.1 -P 5037` (or set `$ADB` to your local `platform-tools/adb`)

## Score Calculation
- All scoring in `domain/ScoreCalculator.kt`
- Order: base value → laufende bonus → schneider/schwarz bonus → modifier effects (multiply, then add-flat)
- Settlement uses a greedy creditor/debtor matching algorithm (`calculateSettlement`)

## Session Player Lifecycle
- Active: `left_at IS NULL`; Inactive: `left_at` set
- `observeAllPlayers` includes both; `observeActivePlayers` / `getActivePlayers` excludes inactive
- FAB for recording a game is hidden when fewer than 4 active players
- `RoundRepository.insert` applies payment deltas to session + global balances **inside the same transaction** — callers must not update balances again
- `RoundRepository.delete` reverses balances (via `updateSessionPlayerBalanceAny`, works for inactive players) and rolls back the dealer seat if the deleted round was the newest — all in one transaction
- On session deletion: reverse global player balances first, then `DELETE FROM session` (CASCADE cleans children) — transactional in `SessionRepository.delete`
- Player deletion is only allowed when `countPlayerRoundReferences` is 0 (covers payments AND declarer/partner/sitting-out references — a player who only sat out has no payments but still blocks the FK)

## CSV Export/Import
- Export format: `Spiel,Datum,Spieltyp,Ansager,Partner,Ergebnis,Wert,Player1,...` — rounds in chronological order (oldest = row 1)
- Result column: `RoundResult.name` enum string (e.g. `WIN_SCHNEIDER`)
- Import (`SessionImportService`): parses player names from header, creates session with default config, matches players by name (creates if missing), inserts rounds with payments, finishes session
- The `Datum` column (`d.M.yyyy`) is preserved on import; an index-millisecond offset keeps same-day rounds in order

## Device Sync (WebRTC)
- Manual signaling, no server: host creates an offer code (`SKS1:` + base64-deflated SDP incl. ICE candidates), guest pastes it and returns an answer code
- Codes are also shown as QR (`qrose` in commonMain) and scannable on Android via `rememberQrScanner()` (Play Services code scanner, no camera permission); iOS/wasmJs fall back to copy/paste
- Payload: `SyncProtocol` (domain, tested) — sessions travel as their CSV export + name/startedAt/endedAt metadata
- Bidirectional one-shot: on connect both sides send all sessions and import unknown ones (duplicate = same name + exact startedAt millis); sessions without rounds are skipped (CSV parser rejects them)
- Imported sessions always arrive FINISHED with the default ruleset; laufende/modifier/sitting-out details are not in the CSV and are lost (payments and balances are exact)

## Build
- `APP_VERSION` is generated into `build/generated/buildInfo` by the `generateBuildInfo` Gradle task from `appVersionName` in `composeApp/build.gradle.kts` — change the version only there
