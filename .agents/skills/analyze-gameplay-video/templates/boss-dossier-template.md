# <Boss Name> — Video Evidence Dossier

| Field | Value |
|---|---|
| Boss | <Boss Name> |
| Variants Covered | <e.g., Quest / Post-Quest / Awakened / Invocations> |
| Plugin Package | `net.runelite.client.plugins.microbot.<pkg>` |
| Key Plugin Files | `<Plugin>.java`, `<Solver>.java`, overlays |
| Static Entity Ref | [`entities/<file>.md`](file:///c:/DEV/Microbot/.agents/skills/create-helper-plugin/references/entities/<file>.md) §<N> |
| Local Folder | Unset |
| Drive Folder ID | Unset |
| Videos Analyzed | 0 |
| Last Updated | YYYY-MM-DD |

> Keep verified `gameval` ID tables inside `create-helper-plugin/references/entities/`. This dossier stores compounding gameplay observations, active failure patterns, upgrade history, and watchlists across recorded fights. Never record RSNs, private messages, or clan chat.

## 1. Video Run Log

| Run # | Date | Drive ID / File | Variant | Outcome | Sidecar | Key Takeaway |
|---|---|---|---|---|---|---|

> Once `Videos Analyzed > 8`, keep full rows for the latest 6–8 runs and collapse older resolved runs into `### Archived Runs` below, retaining every Drive ID and filename stem for deduplication.

## 2. Observed Player Setup & Preferences (Current Baseline + Deltas)

- **Baseline Gear & Switches**: Not yet recorded (mark visually unclear worn armor as `AMBIGUOUS` when no `.telemetry.jsonl` sidecar exists).
- **Consumables & Notable Run Deltas**: Not yet recorded (store only current baseline plus meaningful differences per run).
- **Manual vs Micro-Assist Preferences**: Not yet recorded.

## 3. Live-Observed Mechanics, Timings & Visual/Telemetry Quirks

- No runs analyzed yet. Tag every future observation with `[Run #N]` or `[Runs #1, #3]`.

## 4. Active & Pending Failure / Damage Patterns

Keep only currently `OPEN` or `IMPLEMENTED (Pending Verification)` patterns here. Move resolved patterns immediately to `### Resolved History` under Section 5.

| Pattern | Frequency | Key Timestamps | Correlated Java `Class:line` | Root Cause Summary |
|---|---|---|---|---|

## 5. Prioritized Plugin Upgrade & Bugfix Backlog

Status tags: `OPEN (P0/P1/P2)`, `IMPLEMENTED (Pending Verification)`, `VERIFIED FIXED (Run #N)`, `DECLINED (Manual Preferred)`.

| ID | Priority | Status | Upgrade / Bugfix | Evidence & Target File |
|---|---|---|---|---|

### Resolved History

- None yet.

## 6. Watchlist for Next Video

- Record a baseline run with `.telemetry.jsonl` sidecar enabled to capture exact gear IDs, switches, micro-assist toggles, phase transitions, projectiles/sounds, and camera orientation.
