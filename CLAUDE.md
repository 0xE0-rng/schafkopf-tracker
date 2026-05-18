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
- Modifiers are either `ALWAYS` (shown inline) or `OVERFLOW` (in a sub-menu)
- Schneider/Schwarz have configurable icons (`schneiderIcon`, `schwarzIcon` on `GameConfig`)
- `currentDealerSeat` advances for sessions with ≥ 5 active players — only those sessions show the "sitting out" indicator

## Platform Abstractions
- `rememberShareLauncher()` — Android: `Intent.ACTION_SEND`; iOS/wasmJs: no-op
- `rememberCsvPickerLauncher()` — Android: `ActivityResultContracts.GetContent` with `text/*`; iOS/wasmJs: no-op
- Clipboard: use `LocalClipboardManager.current` from Compose (works cross-platform, no expect/actual needed)
- ADB from WSL2: `adb -H 127.0.0.1 -P 5037`

## Score Calculation
- All scoring in `domain/ScoreCalculator.kt`
- Order: base value → laufende bonus → schneider/schwarz bonus → modifier effects (multiply, then add-flat)
- Settlement uses a greedy creditor/debtor matching algorithm (`calculateSettlement`)

## Session Player Lifecycle
- Active: `left_at IS NULL`; Inactive: `left_at` set
- `observeAllPlayers` includes both; `observeActivePlayers` / `getActivePlayers` excludes inactive
- FAB for recording a game is hidden when fewer than 4 active players
- Round deletion must reverse session player balances via `updateSessionPlayerBalanceAny` (works for inactive players too)
- On session deletion: reverse global player balances first, then `DELETE FROM session` (CASCADE cleans children)

## CSV Export/Import
- Export format: `Runde,Datum,Spieltyp,Ansager,Partner,Ergebnis,Wert,Player1,...` — rounds in chronological order (oldest = row 1)
- Result column: `RoundResult.name` enum string (e.g. `WIN_SCHNEIDER`)
- Import: parses player names from header, creates session with default config, matches players by name (creates if missing), inserts rounds with payments, finishes session
