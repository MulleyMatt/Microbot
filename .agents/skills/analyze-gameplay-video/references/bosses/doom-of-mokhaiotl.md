# Doom of Mokhaiotl — Video Evidence Dossier

| Field | Value |
|---|---|
| Boss | Doom of Mokhaiotl (Delve / Osto-Ayak) |
| Variants Covered | Delve Levels 1+ (Delves 1-4 observed) |
| Plugin Package | `net.runelite.client.plugins.microbot.doom` |
| Key Plugin Files | `DoomPlugin.java`, `DoomArenaSolver.java`, `DoomGearSwitcher.java`, `DoomConsumablesHelper.java`, `DoomHumanizer.java`, `DoomHumanizedInput.java`, `DoomPhase.java`, `DoomHudOverlay.java`, overlays |
| Static Entity Ref | [`entities/raids-waves-and-delve.md`](file:///c:/DEV/Microbot/.agents/skills/create-helper-plugin/references/entities/raids-waves-and-delve.md) §19 |
| Local Folder | `G:\My Drive\OSRS Boss Recordings\Doom of Mokhaiotl` |
| Drive Folder ID | Unset |
| Videos Analyzed | 1 |
| Last Updated | 2026-12-30 |

> Keep verified `gameval` ID tables inside `create-helper-plugin/references/entities/`. This dossier stores compounding gameplay observations, failure frequencies, upgrade history, and watchlists across recorded fights. Never record RSNs, private messages, or clan chat.

## 1. Video Run Log

| Run # | Date | Drive ID / File | Variant | Outcome | Sidecar | Key Takeaway |
|---|---|---|---|---|---|---|
| 1 | 2026-12-30 | Local 6 clips (`2026-12-30_16-09-49` to `2026-12-30_16-14-18`, split across `Doom of Mokhaiotl` and `Doom of Mokhaiotl (Shielded)`) | Delves 1-4 | Cleared Delve 4 (5:19 total, 3271 boss dmg, 21 boss heal, 112 real player dmg, 0 deaths) | Yes (Schema 2 on all 6 clips) | 85 of 112 dmg (83.3% of non-self combat dmg) came from 3 dropped/650ms-locked-out overhead prayers in Delve 4; missing regions 5269/13668 broke both DoomArenaSolver safe tiles and BossRecorder continuity. |

## 2. Observed Player Setup & Preferences

- **Worn baseline** `[#1]`: Void ranger helm (or) (`26475`), Ava's assembler (`22109`), Necklace of anguish (`19547`), Scorching bow (`29591`), Elite void top (or) (`26469`), Elite void robe (or) (`26471`), Void knight gloves (or) (`26467`), Aranea boots (`29806`), Lightbearer (`25975`), Seeking amethyst arrow (`33589`).
- **Manual switches** `[#1]`: Crystal halberd (`23987`), Darklight (`6746`), Dragon knife (`22804` x89), Slayer's staff (e) (`21255`).
- **Inventory & Consumables** `[#1]` (27/28 start): 6 Anglerfish (`13441`), 4 Saradomin brew(4) (`6685`), 5 Super restore(4) (`3024`), Divine ranging potion(3) (`23736`), Extended anti-venom+(4) (`29824`), Rune pouch (`12791`) + Soul/Fire/Blood runes (Arceuus Death Charge), Book of the Dead (`25818`), 14 Teleport to house (`8013`).
- **Assists & Preferences** `[#1]`: Pray + Eat + Rest + Venom + DC ON; Humanizer Balanced (tab switching and mouse movement OFF); Auto Gear Switching OFF (manual style highlights ON); Prayer Helper strip OFF; InputArbiter yielding disabled.

## 3. Live-Observed Mechanics, Timings & Audio/Visual Quirks

- Live template region IDs are `5269` (Delve 1) and `13668` (Delves 2-4), not `14180` `[Run #1]`.
- Doom standard orb impact spotanims are `2490` (Ranged), `2491` (Melee), and `2492` (Magic) (Leviathan impact VFX reused), not `3381-3383` (0 occurrences) `[Run #1]`.
- Rock Throw shatter wipes overheads to `NONE` on shatter tick; plugin re-prayed cleanly next tick every time `[Run #1]`.
- Rapid prayer flips (105 across 6 clips) were 100% legitimate mechanics (shatter wipes, alternating 3-orb combos, melee/post-kill transitions); zero plugin oscillation bugs `[Run #1]`.
- Larvae reaching Doom deal 1-2 chip dmg (`spotanim 3426`) and heal boss +10/+11 (Clip 4 tk 1753, Clip 6 tk 1971) `[Run #1]`.
- Area slam waves spawn 491-600 gfx objects (`3405-3407`) in a single tick, overflowing `MAX_QUEUED_TELEMETRY=512` (110 dropped events in Clip 2 tk 1634) `[Run #1]`.

## 4. Active & Pending Failure / Damage Patterns

| Pattern | Frequency | Key Timestamps / Runs | Correlated Java `Class:line` | Root Cause Summary |
|---|---|---|---|---|
| Dropped overhead click + 650ms pre-execution debouncer lockout (`DM-01`) | 3x in 1/1 (`#1`: 85 dmg) | Clip 6 tk 1926 (34 Magic), tk 1947 (32 Melee), tk 1992 (19 Melee) | `DoomPlugin.java:2127,2735,2913`, `DoomHumanizedInput.java:551,620-835`, `HelperPrayerDebouncer.java:23` | Consumable/Death Charge immediate `doInvokeQuick` clicks race `prayerExecutor` on `Microbot.targetMenu`/VirtualMouse (visual proof in `crop_c6_777.png` shows stray `Activate` tooltip mid-arena at t=77.70s); 650ms pre-execution lockout blocks next-tick retry. |
| Hardcoded arena region `14180` missing `5269` & `13668` (`DM-02`, `DM-03`) | All 4 delves (1/1 runs) | Clips 1-6 (Delves 1-4) | `DoomArenaSolver.java:20,125,496`, `BossEncounterRegistry.java:71-72,247`, `BossFightStateMachine.java:217-235` | Zero dynamic green safe tiles rendered across Delves 1-4; BossRecorder split one session into 6 clips across 2 folders (`Doom of Mokhaiotl` + `Doom of Mokhaiotl (Shielded)`). |
| Uncapped gfx telemetry flood (`DM-04`) | 1x drop + 2 spikes in 1/1 (`#1`) | Clip 2 tk 1634 (110 dropped); Clip 6 tk 1968/1970 (600-gfx spikes) | `BossRecorderPlugin.java:694`, `BossRecorderSessionManager.java:35` | 491-600 area-slam gfx spawns in 1 tick exceed 512-item queue. |
| Lingering in melee range with active orbs (`DM-06`) | 1x in 1/1 (`#1`: 14 dmg) | Clip 2 tk 1546..1555 | `DoomPlugin.java:1891-1917` | Active orbs take priority over `inMeleeRange` when staying at distance 1 after Crystal halberd punish (`DOM_MELEE_ATTACK` anim 12416); green `STEP OUT OF MELEE` tiles were hidden by region bug. |
| Larva leak to boss | 2x in 1/1 (`#1`: 3 dmg, +21 heal) | Clip 4 tk 1753 (+10 heal, 1 dmg), Clip 6 tk 1971 (+11 heal, 2 dmg) | Manual target miss | Confirmed via `spotanim 3426`. |
| Divine ranging self-damage | 1x in 1/1 (`#1`: 10 dmg) | Clip 6 tk 1946 | Manual action | Expected self-damage (`spotanim 560`), not a prayer miss. |

## 5. Prioritized Plugin Upgrade & Bugfix Backlog

Status tags: `OPEN (P0/P1/P2)`, `IMPLEMENTED (Pending Verification)`, `VERIFIED FIXED (Run #N)`, `DECLINED (Manual Preferred)`.

> **Pending Local Batch (`DM-01`..`DM-07`, 2026-12-30)**: Implemented locally (not yet committed, pushed, or deployed to shaded jar). Passed all Doom, BossRecorder, and HelperPrayerDebouncer unit tests; passed `microbot-plugin-auditor` (`PASS WITH NOTES`, both P1 concurrency items resolved: dedicated `auxExecutor` yielding to pending overhead switches, `InputLoop`-guarded `Microbot.targetMenu` clear, `executedFlag` ordered before dropped-retry publish). Awaiting next recorded delve run for live verification.

| ID | Priority | Status | Upgrade / Bugfix | Evidence & Target File |
|---|---|---|---|---|
| `DM-01` | P0 | `IMPLEMENTED (Pending Verification)` | Route consumables/Death Charge via dedicated `auxExecutor` yielding to pending overhead switches; `InputLoop`-guarded `Microbot.targetMenu` clear, `executedFlag` ordered before dropped-retry publish, and overhead retry cooldown capped at <= 250ms / 1 tick instead of 650ms pre-execution lockout | `DoomPlugin.java:2127,2735,2913`, `DoomHumanizedInput.java:551,620-835`, `HelperPrayerDebouncer.java:23` |
| `DM-02` | P0 | `IMPLEMENTED (Pending Verification)` | Accept template regions `5269` and `13668` alongside `14180` in `DoomArenaSolver.isInDoomArenaRegion` (and adjust Rockblock marker region handling) so green safe tiles render on Delves 1-4 | `DoomArenaSolver.java:20,125,496` |
| `DM-03` | P0 | `IMPLEMENTED (Pending Verification)` | Register regions `5269` and `13668` plus `"Doom of Mokhaiotl (Shielded)"` and burrowed form (`14709`) under canonical continuous Doom encounter in BossRecorder so delve runs record as one continuous video | `BossEncounterRegistry.java:71-72,247`, `BossFightStateMachine.java:217-235` |
| `DM-04` | P1 | `IMPLEMENTED (Pending Verification)` | Cap/aggregate repeated same-ID/same-tick `onGraphicsObjectCreated` events (preserving key mechanic IDs) and raise `MAX_QUEUED_TELEMETRY` from 512 to 2048 | `BossRecorderPlugin.java:694`, `BossRecorderSessionManager.java:35` |
| `DM-05` | P1 | `IMPLEMENTED (Pending Verification)` | Add Leviathan orb impact spotanims `2490` (Ranged), `2491` (Melee), and `2492` (Magic) to `DoomPlugin.onGraphicChanged` so early front-orb pruning actually runs | `DoomPlugin.java:794-802` |
| `DM-06` | P1 | `IMPLEMENTED (Pending Verification)` | After restoring green `STEP OUT OF MELEE` tiles via `DM-02`, add melee-range flash/alert when standing at distance 1 for >= 2 ticks outside `MELEE_PUNISH` | `DoomPlugin.java:1891-1917` |
| `DM-07` | P2 | `IMPLEMENTED (Pending Verification)` | Minor HUD top-left margin adjustment to stop `"Walk here"` hover text clipping `DoomHudOverlay`, plus filter `splatType == 6` heals out of `player_dmg_taken` in `video_prep.py` intake | `DoomHudOverlay.java`, `.agents/skills/analyze-gameplay-video/scripts/video_prep.py` |

### Resolved History

- None yet.

## 6. Watchlist for Next Video

- Capture Delve 5+ with `.telemetry.jsonl` sidecar to confirm template region IDs for Delve 5-8+ (verify where `14180` starts, plus burrowed/car phase `14709` and giant larvae `14788/14789`).
- After `DM-01` fix, confirm 0 missed overhead switches when Death Charge or auto-eat fires on the same tick as an incoming orb.
- After `DM-02`/`DM-03`/`DM-04` fixes, verify single continuous Doom MP4 (no Shielded split, 0 dropped telemetry events during Shockwave/area slams) and visible green SAFE dodge tiles on Delves 1-4.
