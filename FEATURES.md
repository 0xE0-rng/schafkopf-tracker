# Schafkopf Tracker — Feature Specification

## Game Overview

Bavarian Schafkopf is a trick-taking card game played with 4 players (3-player variants exist) using a 32-card Bavarian deck. The deck has card point values: Ace/Sau=11, Ten=10, King=4, Ober=3, Unter=2, Nine/Eight/Seven=0 (total: 120 points).

One player (or team) declares a game and must reach 61+ card points to win. Special thresholds:
- **Schneider**: winning side takes 91+ points (or opponents take fewer than 30)
- **Schwarz**: winning side takes all 8 tricks

---

## Game Types

All game types are config files — values, enabled/disabled, and names are fully customizable. New custom types can be added.

### Standard Bavarian Game Types (default config)

| Type | Category | Base Value | Min Laufende | Description |
|------|----------|------------|--------------|-------------|
| Sauspiel | SAUSPIEL | 10 ct | 3 | 2v2 partner game; declarer calls an Ace |
| Wenz | WENZ | 50 ct | 2 | Solo; only 4 Unters are trump |
| Geier | GEIER | 50 ct | 2 | Solo; only 4 Obers are trump |
| Farbsolo | SOLO | 50 ct | 3 | Solo; declarer picks a trump suit (14 trumps) |
| Wenz Tout | WENZ | 100 ct | 2 | Wenz; must win all 8 tricks |
| Geier Tout | GEIER | 100 ct | 2 | Geier; must win all 8 tricks |
| Solo Tout | SOLO | 100 ct | 3 | Solo; must win all 8 tricks |
| Sie | SOLO | 200 ct | — | Automatic: player holds all 4 Obers + 4 Unters |
| Ramsch | RAMSCH | 10 ct | — | Optional; player with fewest points pays all others |

### Custom Game Types
Users can create any number of custom game types by defining:
- Name
- Base value (cents)
- Player role structure (solo or 2v2)
- Minimum Laufende threshold
- Whether Laufende apply
- Whether Schneider/Schwarz bonuses apply
- Whether it is a Tout game

---

## Scoring System

### Base Value Calculation

```
round_value = base_value + (laufende × laufende_unit) + schneider_bonus + schwarz_bonus
```

Kontra/Re double the final value multiplicatively:
```
round_value × (2 if kontra) × (2 if re)
```

All values are configured per `GameConfig`.

### Laufende (Matadors / Runners)
Consecutive top trumps held by the winning side, counted from the highest trump down:
- Pays +`laufende_unit` per runner (default: 10 ct)
- Only counted if `count ≥ min_laufende` for the game type
- Sauspiel/Solo: min 3 Laufende
- Wenz/Geier: min 2 Laufende

### Schneider & Schwarz
- **Schneider**: winning team takes ≥ 91 points → +`schneider_bonus` (default: 10 ct)
- **Schwarz**: winning team takes all tricks → +`schwarz_bonus` (default: 10 ct, cumulative with Schneider)

### Kontra & Re
- **Kontra**: defenders challenge; doubles final value
- **Re**: declarer counters Kontra; doubles again (requires Kontra)
- Enabled/disabled per GameConfig

### Payment Distribution
- **Sauspiel**: each defending player pays each declaring player the round value (or vice versa on loss)
- **Solo/Wenz/Geier/Tout/Sie**: solo player receives/pays each of the 3 opponents the round value

### Tout
- If declarer wins all 8 tricks → win at Tout value
- If declarer loses any trick → loses at Tout value

### Sie
- Automatic win; played face-up; no tricks needed
- Fixed high value (e.g., 4× base Solo)

---

## Default Game Config

The default config ships pre-installed and can be cloned and modified:

| Setting | Default |
|---------|---------|
| Laufende unit | 10 ct |
| Schneider bonus | 10 ct |
| Schwarz bonus | 10 ct |
| Kontra/Re | enabled |
| Sauspiel base | 10 ct |
| Wenz base | 50 ct |
| Geier base | 50 ct |
| Solo base | 50 ct |
| Tout multiplier | ×2 base |
| Sie value | 200 ct |
| Ramsch base | 10 ct |

---

## Game Config Management

- Multiple named GameConfigs can be saved (e.g., "Standard", "High Stakes", "Tournament")
- Each field is individually adjustable
- Individual game types within a config can be toggled on/off
- A session picks exactly one GameConfig at creation time
- Config used for a session is frozen at session creation (changes don't retroactively affect past rounds)

---

## Players

### Player Profile
- Name (required)
- Created date
- Global balance (sum across all sessions, in cents)
- Session count, round count, win rate (derived statistics)

### Player Management
- Create / rename / delete players
- A player can participate in multiple sessions simultaneously (rare but supported)
- Deletion requires confirmation; past rounds referencing deleted players are retained with player name snapshot

---

## Sessions

### What is a Session?
A session represents a single playing evening or sitting. It has one active game config and a set of players. Sessions produce rounds.

### Session Lifecycle
1. **Create** — name the session, select a GameConfig, add initial players
2. **Active** — rounds are played; players can join or leave mid-session
3. **Finished** — manually closed; no further rounds can be added; balances are frozen

### Player Membership
- Players can be added to a running session at any time
- Players can be marked as "left" (they stop appearing as round participants but their balance is preserved)
- Rejoining a session after leaving is supported
- Mid-session balance snapshots are stored per join/leave event

### Session Score View
Shows each player's current balance within the session (running total of round payments). Settlement amounts are shown at the end: who owes whom and how much.

---

## Rounds

### Recording a Round
For each round, the user enters:
1. **Game type** (from the session's GameConfig)
2. **Declarer** (and partner, if Sauspiel)
3. **Result** — WIN / WIN_SCHNEIDER / WIN_SCHWARZ / LOSS / LOSS_SCHNEIDER / LOSS_SCHWARZ
4. **Laufende count** (0 if none, or below minimum)
5. **Kontra** (yes/no)
6. **Re** (yes/no, only available if Kontra)
7. Optional **note**

The app calculates the round value and individual payments automatically.

### Editing & Deleting Rounds
- Any round in an active session can be edited or deleted
- Editing a round recalculates all affected balances
- Rounds in finished sessions are read-only

---

## Statistics & History

### Per Player (global)
- Total balance (all time)
- Sessions played, rounds played
- Win rate (overall and per game type)
- Favorite game type
- Best / worst session

### Per Session
- Round-by-round ledger
- Score graph over rounds (per player)
- Settlement table (end-of-session who pays whom)
- Game type breakdown (how many Sauspiel, Solo, etc.)

### Per Round
- Full payment breakdown

---

## Data Model (summary)

```
Player           — global player record
Session          — one playing evening; linked to a GameConfig
SessionPlayer    — player membership per session, with per-session balance
GameConfig       — named set of rules and values
GameType         — individual game type within a config
Round            — one hand played; linked to session + game type
RoundPayment     — per-player payment/receipt for a round
```

---

## Open Questions (to clarify with user)

1. **Scoring unit** — Cents (money) or abstract points? Default design uses cents.
2. **Ramsch** — Include by default, or disabled by default?
3. **Kontra/Re** — Should these be enabled in the default config?
4. **3-player support** — Is a 3-player Schafkopf variant needed?
5. **Geier** — Is Geier (Ober-only solo) commonly played in your group?
6. **Export** — Should sessions be exportable (CSV, share sheet)?
7. **Backup** — Cloud backup or local only?
8. **Currency symbol** — Euro cent (ct) display, or configurable?
