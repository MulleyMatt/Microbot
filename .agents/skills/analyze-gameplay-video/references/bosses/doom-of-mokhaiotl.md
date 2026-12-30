# Doom of Mokhaiotl — Video Evidence Dossier

| Field | Value |
|---|---|
| Boss | Doom of Mokhaiotl (Delve / Osto-Ayak) |
| Variants Covered | Delve Levels 1+ (Delves 1-6 observed) |
| Plugin Package | `net.runelite.client.plugins.microbot.doom` |
| Key Plugin Files | `DoomPlugin.java`, `DoomArenaSolver.java`, `DoomGearSwitcher.java`, `DoomConsumablesHelper.java`, `DoomHumanizer.java`, `DoomHumanizedInput.java`, `DoomPhase.java`, `DoomHudOverlay.java`, `DoomFlashOverlay.java`, overlays |
| Static Entity Ref | [`entities/raids-waves-and-delve.md`](file:///c:/DEV/Microbot/.agents/skills/create-helper-plugin/references/entities/raids-waves-and-delve.md) §19 |
| Local Folder | `G:\My Drive\OSRS Boss Recordings\Doom of Mokhaiotl` |
| Drive Folder ID | Unset |
| Videos Analyzed | 2 |
| Last Updated | 2026-12-30 |

> Keep verified `gameval` ID tables inside `create-helper-plugin/references/entities/`. This dossier stores compounding gameplay observations, failure frequencies, upgrade history, and watchlists across recorded fights. Never record RSNs, private messages, or clan chat.

## 1. Video Run Log

| Run # | Date | Drive ID / File | Variant | Outcome | Sidecar | Key Takeaway |
|---|---|---|---|---|---|---|
| 1 | 2026-12-30 | Local 6 clips (`2026-12-30_16-09-49_Doom_of_Mokhaiotl_escape.mp4`, `2026-12-30_16-10-53_Doom_of_Mokhaiotl_escape.mp4`, `2026-12-30_16-12-17_Doom_of_Mokhaiotl_escape.mp4`, `2026-12-30_16-12-34_Doom_of_Mokhaiotl_(Shielded)_kill.mp4`, `2026-12-30_16-13-50_Doom_of_Mokhaiotl_escape.mp4`, `2026-12-30_16-14-18_Doom_of_Mokhaiotl_(Shielded)_kill.mp4`) | Delves 1-4 | Cleared Delve 4 (5:19 total, 3271 boss dmg, 21 boss heal, 112 real player dmg, 0 deaths) | Yes (Schema 2 on all 6 clips) | 85 of 112 dmg (83.3% of non-self combat dmg) came from 3 dropped/650ms-locked-out overhead prayers in Delve 4; missing regions 5269/13668 broke both DoomArenaSolver safe tiles and BossRecorder continuity. |
| 2 | 2026-12-30 | Local 2 clips (`2026-12-30_16-45-58_Doom_of_Mokhaiotl_death.mp4`, `2026-12-30_16-57-59_Doom_of_Mokhaiotl_escape.mp4`) | Delves 1-6 | Died Delve 6 (12:00 main, 5931 boss dmg, 60 boss heal, 400 player dmg, 8 player heal, 0 missed orb prayers) | Yes (Schema 2, 0 dropped) | DM-01/02/04/06/07 verified fixed (0/121 orb misses, 0 dropped events, 1 continuous MP4 across 5269/13668/14180 + Rockblock); 44.8% dmg (179, incl. lethal 99) from un-cancelled 13t Beams and 23.0% (92) from Delve 6 Car Slams (12419); overworld lobby sharing region 5269 caused 15.9s start idle + 20.6s post-death escape clip. |

## 2. Observed Player Setup & Preferences

- **Worn baseline** `[#1, #2]`: Void ranger helm (or) (`26475`), Ava's assembler (`22109`), Necklace of anguish (`19547`), Scorching bow (`29591`), Elite void top (or) (`26469`), Elite void robe (or) (`26471`), Void knight gloves (or) (`26467`), Aranea boots (`29806`), Lightbearer (`25975`), Seeking amethyst arrow (`33589`).
- **Manual switches** `[#1, #2]`: Crystal halberd (`23987`), Darklight (`6746`), Dragon knife (`22804` x89), Slayer's staff (e) (`21255`).
- **Inventory & Consumables**:
  - `[#1]` (27/28 start): 6 Anglerfish (`13441`), 4 Saradomin brew(4) (`6685`), 5 Super restore(4) (`3024`), Divine ranging potion(3) (`23736`), Extended anti-venom+(4) (`29824`), Rune pouch (`12791`) + Soul/Fire/Blood runes (Arceuus Death Charge), Book of the Dead (`25818`), 14 Teleport to house (`8013`).
  - `[#2]` delta: 7 Anglerfish, 3 Saradomin brew(4) + 1 brew(3), 4 Super restore(4), Divine ranging potion(2), 13 Teleport to house; rest same as `[#1]`.
- **Assists & Preferences** `[#1, #2]`: Pray + Eat + Rest + Venom + DC ON; Humanizer Balanced (tab switching and mouse movement OFF); Auto Gear Switching OFF (manual style highlights ON); Prayer Helper strip OFF; InputArbiter yielding disabled.

## 3. Live-Observed Mechanics, Timings & Audio/Visual Quirks

- Live template regions confirmed through Delve 6: `5269` (Delve 1 + non-instanced overworld lobby/gravestone `[1311..1313, 9540..9555, 0]`, `Grave` `9856`), `13668` (Delves 2-5), and `14180` (Delve 6; all 37 Wiki Rockblock markers aligned) `[Runs #1, #2]`.
- Standard orb impact spotanims: `2490` (Ranged, fired 35x/50 orbs `[#2]`) and `2492` (Magic, fired 40x/55 orbs `[#2]`) use reused Leviathan impact VFX; `2491` (Melee) fired 0x/16 orbs `[#2]` (harmless fallback); `3381-3383` had 0 occurrences `[Runs #1, #2]`.
- Rock Throw shatter wipes overheads to `NONE` on shatter tick; plugin re-prayed cleanly next tick every time `[Run #1]`. Rapid prayer flips (105 in `[#1]`) were 100% legitimate mechanics with zero plugin oscillation bugs `[Run #1]`.
- Special Beam (`DOM_BEAM_CHARGE = 12408 -> DOM_BEAM_FIRE = 12411`, `spotanim 3413`) fires after 13 ticks (tk 674->687 = 80 dmg, tk 1250->1263 = 99 lethal dmg) `[Run #2]`.
- Delve 6 Car Slam (`DOM_BURROWED_EXPLOSION = 12419`) has a 6-tick windup before explosion (`gfx 3405-3407`: tk 1176->1182, 1192->1198, 1210->1216) `[Run #2]`.
- `splatType 5` covers both venom infliction (`pois=1000000` at tk 867, auto-cured next tick to `-59`) and ongoing acid-pool floor ticks (`6, 3, 5, 6` dmg while anti-venom+ active) `[Run #2]`.
- Larvae reaching Doom (`spotanim 3426`) escalated monotonically across 5 leaks in `#2` (`1, 2, 3, 4, 5 dmg` and `+10, +11, +12, +13, +14 = +60` boss heal; `#1` had 2 leaks: 1–2 dmg, +10/+11 heal) `[Runs #1, #2]`.
- Area slam waves spawn 491-600 gfx objects (`3405-3407`) in a single tick; `DM-04` aggregation + 2048 queue size eliminated all drops in `#2` (vs 110 dropped in `#1` Clip 2 tk 1634) `[Runs #1, #2]`.

## 4. Active & Pending Failure / Damage Patterns

| Pattern | Frequency | Key Timestamps / Runs | Correlated Java `Class:line` | Root Cause Summary |
|---|---|---|---|---|
| Un-cancelled Special Beam (`12408 -> 12411`) (`DM-09`) | 2x in 1/2 (`#2`: 179 dmg incl. lethal 99) | `#2` tk 688 (80), tk 1264 (99 death) | `DoomPlugin.java:748-765,2606-2676`, `DoomGearSwitcher.java:358`, `DoomArenaSolver.java:460-480` | No `Beam: 13t..1t` countdown, `Gear Role: Melee Punish` gated behind `autoSwitchMeleePunish`, and distant range tiles shown instead of melee-punish tiles. |
| Delve 6 Car Slam (`12419`) boulder-cover ray misalignment + false `SAFE` (`DM-08`) | 3x in 1/2 (`#2`: 92 dmg) | `#2` tk 1182 (37), tk 1198 (28), tk 1216 (27) | `DoomArenaSolver.java:320-360,410-436` | `getCarSlamBoulderCoverTiles` ray-projection shadow behind `DOM_ROCK` misaligns and falls back to false `SAFE` tiles during active `12419` charge. |
| Shockwave late Earthen Shield / rock-shadow priority (`DM-11`) | 2x in 1/2 (`#2`: 49 dmg) | `#2` tk 765 (14), tk 1243 (35) | `DoomArenaSolver.java:392-409` | Rock shadows override `STAND IN EARTHEN SHIELD` safe tiles when `earthenShieldNpc != null` and `shockwaveTicksRemaining <= 3`. |
| Overworld lobby sharing non-instanced region `5269` (`DM-10`) | 1x in 1/2 (`#2`: 15.9s start idle + 20.6s post-death escape clip) | `#2` pre-Delve 1 & post-death lobby | `BossEncounterRegistry.java:71-72`, `BossRecorderPlugin.java:1607-1624`, `DoomPlugin.java:1299`, `DoomArenaSolver.java:137-142` | Region `5269` is shared with the non-instanced surface lobby / gravestone area, causing premature/post-death recording and lobby `SAFE` tiles. |
| Acid floor / venom + Delve 5 Car trample (`12417`) | 45 dmg in 1/2 (`#2`) | `#2` (25 acid/venom + 20 trample) | Manual positioning | Ongoing acid-pool floor ticks (`splatType 5`) and Delve 5 burrowed trample. |
| Larva leak to boss | 7x in 2/2 (`#1`: 3 dmg/+21 heal; `#2`: 15 dmg/+60 heal) | `#1` Clip 4/6; `#2` 5 leaks | Manual target miss | Confirmed via `spotanim 3426`. |
| Divine ranging self-damage | 3x in 2/2 (`#1`: 10 dmg; `#2`: 20 dmg) | `#1` Clip 6 tk 1946; `#2` tk 383, tk 951 | Manual action | Expected self-damage (`spotanim 560`), not a prayer miss. |
| `DoomFlashOverlay` banner collides with boss HP bar (`DM-12`) | `#2` Delve 5-6 | `#2` Delve 5-6 | `DoomFlashOverlay.java:144` | `bounds.y + 52` overlaps RuneLite boss HP bar. |

## 5. Prioritized Plugin Upgrade & Bugfix Backlog

Status tags: `OPEN (P0/P1/P2)`, `IMPLEMENTED (Pending Verification)`, `VERIFIED FIXED (Run #N)`, `DECLINED (Manual Preferred)`.

> **Pending Local Batch (`DM-08`..`DM-13`, 2026-12-30)**: Implemented locally (not yet committed, pushed, or deployed). Passed all 89 Doom, BossRecorder, and HelperPrayerDebouncer unit tests; passed `microbot-plugin-auditor` (`PASS WITH NOTES`, both P1 issues fixed: per-slam latch with form guards preventing lingering Car Slam countdown re-trigger, and `clearMeleePunishBeam()` + `clearCarSlamCountdown()` on `GameState.LOADING` and transitions). Awaiting follow-up recorded delve run.

| ID | Priority | Status | Upgrade / Bugfix | Evidence & Target File |
|---|---|---|---|---|
| `DM-08` | P0 | `IMPLEMENTED (Pending Verification)` | Fix `getCarSlamBoulderCoverTiles` ray-projection shadow behind `DOM_ROCK`, remove false `SAFE` fallback during active `12419` charge, and add `Car Slam: 6t..1t` countdown with per-slam latch, form guards, and transition clears | `DoomArenaSolver.java:320-360,410-436`, `DoomPlugin.java:1530-1565` |
| `DM-09` | P0 | `IMPLEMENTED (Pending Verification)` | Add `Beam: 13t..1t` countdown (`12408 -> 12411`) with `clearMeleePunishBeam()` on `GameState.LOADING`/transitions, decouple HUD `Gear Role: Melee Punish` from `autoSwitchMeleePunish`, and highlight adjacent melee-punish tiles instead of distant range tiles during `MELEE_PUNISH` | `DoomPlugin.java:748-765,2606-2676`, `DoomGearSwitcher.java:358`, `DoomArenaSolver.java:460-480` |
| `DM-10` | P1 | `IMPLEMENTED (Pending Verification)` | Gate region `5269` on `worldView.isInstance()` (or live Doom boss NPC) in `BossRecorderPlugin` and `DoomPlugin` so the non-instanced surface lobby / gravestone area never triggers fake recordings or renders lobby `SAFE` tiles | `BossEncounterRegistry.java:71-72`, `BossRecorderPlugin.java:1607-1624`, `DoomPlugin.java:1299`, `DoomArenaSolver.java:137-142` |
| `DM-11` | P1 | `IMPLEMENTED (Pending Verification)` | Unconditionally prioritize `STAND IN EARTHEN SHIELD` banner and safe tiles over rock shadows when `earthenShieldNpc != null` and `shockwaveTicksRemaining <= 3` | `DoomArenaSolver.java:392-409` |
| `DM-12` | P2 | `IMPLEMENTED (Pending Verification)` | Shift `DoomFlashOverlay` banner down from `bounds.y + 52` (e.g. `bounds.y + 84` or below `HpbarHud` bounds) so it clears the RuneLite boss HP bar | `DoomFlashOverlay.java:144` |
| `DM-13` | P2 | `IMPLEMENTED (Pending Verification)` | Reset or relabel `consecutiveMeleeRangeTicks` during `SHIELD` and `BURROW_CAR` phases so `STEP OUT OF MELEE! (13t)` does not accumulate during non-melee-swipe phases | `DoomPlugin.java:2800-2815` |

### Resolved History

- `DM-01` (P0, `VERIFIED FIXED (Run #2)`, commit `d4ecc02951`): Routed consumables/Death Charge via `auxExecutor` yielding to pending overheads + capped retry lockout <= 250ms; 0/121 orb prayer misses across Delves 1-6.
- `DM-02` (P0, `VERIFIED FIXED (Run #2)`, commit `d4ecc02951`): Added regions `5269`/`13668` to `DoomArenaSolver` + Rockblock handling; green safe tiles and all 37 Rockblock markers aligned across Delves 1-6.
- `DM-03` (P0, `VERIFIED FIXED (Run #2)`, commit `d4ecc02951`): Registered `5269`/`13668`, Shielded, and Burrowed forms in `BossRecorder`; continuous 12:00 MP4 across Delves 1-6 (remaining lobby `5269` `isInstance()` guard tracked under `DM-10`).
- `DM-04` (P1, `VERIFIED FIXED (Run #2)`, commit `d4ecc02951`): Aggregated same-ID/same-tick gfx telemetry + raised queue to 2048; 0 dropped telemetry events in Run #2.
- `DM-05` (P1, `VERIFIED FIXED (Run #2)`, commit `d4ecc02951`): Added Leviathan orb impact spotanims; `2490` (Ranged) and `2492` (Magic) verified live (35x and 40x), `2491` (Melee) fired 0x as harmless fallback.
- `DM-06` (P1, `VERIFIED FIXED (Run #2)`, commit `d4ecc02951`): Restored `STEP OUT OF MELEE` tiles + melee-range alert (follow-up phase reset tracked under `DM-13`).
- `DM-07` (P2, `VERIFIED FIXED (Run #2)`, commit `d4ecc02951`): Adjusted `DoomHudOverlay` top-left margin and filtered `splatType == 6` heals out of `player_dmg_taken` in `video_prep.py`.

## 6. Watchlist for Next Video

- Capture Delve 7-8+ with `.telemetry.jsonl` sidecar to confirm region IDs beyond Delve 6 (`14180` vs new region), giant larvae (`14788/14789`), and double rock throw shadow rotation.
- Verify `DM-10` eliminates bogus lobby/gravestone `escape` clips and lobby `SAFE` tiles.
- Verify `DM-08`/`DM-09` display live `13t` Beam and `6t` Car Slam countdowns, accurate behind-boulder ray cover tiles, and `Gear Role: Melee Punish` even with auto-switch OFF.
- Verify `DM-12` flash banner clears the boss HP bar cleanly.
