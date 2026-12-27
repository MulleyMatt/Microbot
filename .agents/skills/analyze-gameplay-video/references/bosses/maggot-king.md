# Maggot King — Video Evidence Dossier

| Field | Value |
|---|---|
| Boss | Maggot King |
| Variants Covered | Solo (Post-Blood Moon Rises) |
| Plugin Package | `net.runelite.client.plugins.microbot.maggotking` |
| Key Plugin Files | `MaggotKingPlugin.java`, `MaggotKingCombatTracker.java`, `MaggotKingArenaSolver.java`, `MaggotKingMicroAssistController.java`, `overlays/*` |
| Static Entity Ref | [`bosses-quests-and-wildy.md`](file:///c:/DEV/Microbot/.agents/skills/create-helper-plugin/references/entities/bosses-quests-and-wildy.md) §15 |
| Local Folder | `G:\My Drive\OSRS Boss Recordings\Maggot King` |
| Drive Folder ID | `1TW3VoVyPYFlxpGaPXcAToLj-NSKfkBqn` |
| Videos Analyzed | 3 |
| Last Updated | 2026-12-27 |

> Keep verified `gameval` ID tables inside `create-helper-plugin/references/entities/`. This dossier stores compounding gameplay observations, active failure patterns, upgrade history, and watchlists across recorded fights. Never record RSNs, private messages, or clan chat.

## 1. Video Run Log

| Run # | Date | Drive ID / File | Variant | Outcome | Sidecar | Key Takeaway |
|---|---|---|---|---|---|---|
| 1 | 2026-12-23 | `15uLc76cfHfAvBN2xPr9PLoSyuLUzqlJa` (`2026-12-23_19-26-22_Maggot_King_death.mp4`) | Solo | Death 02:46.5 (boss 725/1500, 48%, `HYBRID_MELEE`; 2:51) | No | 7/7 screeches prayed off cleanly; ran out of food, took 2 slams (31, 35) + lethal 19 carrion hit masked by 3x3 overlay flood, East slam flip, and cancelled melee switches. |
| 2 | 2026-12-24 | `1j3ih64DabtfHFe8IX_P2OmsiIBgn0H-a` (`2026-12-24_09-27-55_Maggot_King_death.mp4`) | Solo | Death 241.4s (boss 326/1500, 22%, `HYBRID_MELEE`; 4:06) | No | MK-01..MK-05, MK-07 verified working (MK-06 1t late); P0 overhead flip MELEE->MISSILES on 18+ slams; 4 slams (32, 32, 30, 28); 28/28 full inv blocked 2H Bowfa; bracelet unused in inv. |
| 3 | 2026-12-24 | `1BzK34hjjeU1DuQTHghzsdHVGMTMfrcTP` (`2026-12-24_09-39-59_Maggot_King_death.mp4`) | Solo | Death 04:27.8 (boss ~18%, `MELEE_ONLY`; 4:33) | No | Died to 11 (-5 pray) and 18 (-10 pray) during <=20% `MELEE_ONLY` screech with Protect from Melee ON (4-larvae burst); 5/5 slams (37, 32, 37, 37, 30) in 3x4 red zone; 28/28 inv blocked Bowfa. |

## 2. Observed Player Setup & Preferences (Current Baseline + Deltas)

- **Baseline Gear & Switches** `[Runs #1-#3]`:
  - Distance: `Void ranger helm`, `Dragon crossbow`, `Odium ward` (confirmed `[Runs #2, #3]`, initially misread as `Twisted buckler`), `Ava's assembler` (`AMBIGUOUS`), `Necklace of anguish` (confirmed `[Run #3]`), `Elite void top/robe` & `Void knight gloves` (`AMBIGUOUS` tier).
  - Melee: `Serpentine helm` (charged), `Ursine chainmace`, `Avernic defender` (confirmed `[Runs #1, #3]`), `Fire cape`, `Eclipse moon chestplate/tassets` (`AMBIGUOUS` tier), `Ferocious gloves` (`AMBIGUOUS`), `Amulet of fury` (confirmed `[Run #3]`), `Zombie axe` (punish swap).
  - Larvae: `Bow of faerdhinen` (2H, `AMBIGUOUS` recolor).
- **Consumables Baseline & Deltas**:
  - `[Run #3]` baseline (28/28 full, 79 max HP): `10x Anglerfish`, `2x Sanfew serum (4)`, `0 brews`, `Extended anti-venom+`, `Divine bastion` / `Divine super combat` (`AMBIGUOUS` dose), `Drakan's medallion`, `Book of the dead`, `Divine rune pouch`, extra Blood runes, House tabs.
  - Deltas: `[Run #1]` brought `4x Anglerfish`, `2x Saradomin brew (4)`, `3x Sanfew (4)`. `[Run #2]` brought `8x Anglerfish`, `2x Sanfew/restore (4)` (`AMBIGUOUS`), standard anti-venom (empty by 153s), and carried `Inoculation bracelet` unused in inv.
  - Missing across all runs: equipped `Inoculation bracelet`, spec weapon (`Spec` 100% all runs), `Stymphike tartare`, `Dull ancient medal`.
- **Manual vs Micro-Assist Preferences** `[Runs #1-#3]`:
  - Active assists: Overhead prayers, Screech Pray-OFF, Auto Gear Switch, Auto-Eat/Brew + Restore pairing, Auto Thrall, `Auto Punish Weapon Swap` (`[Run #2]`), Humanizer Balanced (`[Run #2]`), `showDebugTelemetry` ON (`Atk Interval: 5t` `[Runs #2, #3]`).
  - Layout/camera: `[Run #1]` collapsed chatbox + North-up (Aranei Scout, Bank Chest, 73-Agil Pillar unlocked); `[Run #2]` compass ~25° CCW; `[Run #3]` chatbox open.

## 3. Live-Observed Mechanics, Timings & Visual/Telemetry Quirks

- Screeches: `[Run #1]` 7/7 prayed off with 0 recoil (`PRAY OFF!` extended ~3.9–4.2s / 6.5–7t via `screechSpotAnimActive`). `[Run #3]` at `267.0s` (`MELEE_ONLY` ~18% HP, 4-larvae burst active), player took `11` (`-5` pray) at `267.3s` and `18` (`-10` pray, HP `6 -> 0`) at `267.8s` with Protect from Melee ON, disproving the Wiki claim that `<= 20%` HP screeches skip Pray-OFF.
- Melee slams & transitions: Land at `T+2` (1.2s) after `ANIM_MELEE_ATTACK` (`[Run #3]`), cycle every ~2.5–3.0s (`[Run #1]`), always oriented South, dealing `28–37` dmg through Protect from Melee inside the 3x4 red box (`0/9` dmg on outer `SAFE` cols in `[Run #3]`). At `206.8s` (`[Run #3]`, `MELEE -> DISTANCED`), Magic cast rolled `35` dmg before client switched off Melee.
- Bile pools & anti-venom: Ranged green (`1792 -> 33423`) and Magic yellow (unverified proj -> `33424`) fire 1 projectile splitting into 3 droplets landing ~1.8–2.1s later as 1–4 `1x1` pools lasting ~25–36s unless wiped by carrion (`26s, 48s` `[Run #3]`). Green bile drains 45s/step down to plain antipoison (`poisonVarp >= -38`, `[Run #2]`). `Extended anti-venom+` stayed active all fight (`10:44` at 151s, `7:39` at 264s `[Run #3]`).
- Carrion, thralls & recovery: Big carrion (`3796`) splits into 8 splatter projectiles (`3797`, max 10 dmg); landed `OBJ_CARRION_GROUND` (`33425`) clears bile and is safe for players (`19` dmg airborne lethal hit at `166.5s` `[Run #1]`). Greater Ghost thrall recast cost `6` Prayer (`[Run #3]`). Auto-eat/restore pairing worked cleanly; Death Helper Aranei gravestone step verified (`[Run #1]`).

## 4. Active & Pending Failure / Damage Patterns

| Pattern | Frequency | Key Timestamps | Correlated Java `Class:line` | Root Cause Summary |
|---|---|---|---|---|
| Slam wind-up / `PUNISH CRUSH!` 1t late & banner gating | Seen in 2/3 runs (`[Runs #1, #2]`) | `[Run #1]` `104.8–115.3s`; `[Run #2]` slams | `MaggotKingCombatTracker.java`, `MaggotKingPlugin.java`, `overlays/MaggotKingSceneOverlay.java`, `overlays/MaggotKingFlashOverlay.java` | `MELEE_SLAM_ACTIVE_TICKS = 3` delayed `PUNISH CRUSH!` by 1t (`MK-06`, pending verification). |
| Prayer box docked at bottom edge on collapsed chatbox | Seen in 1/3 runs (`[Run #1]`; open `[Run #3]`) | `[Run #1]` all fight | `overlays/MaggotKingPrayerHelperOverlay.java:47` | `ABOVE_CHATBOX_RIGHT` hugs `y≈96%` when chatbox is minimized (`MK-08`). |
| Safe-tile fallback selection & green fallback color | Seen in 1/3 runs (`[Run #1]`) | `[Run #1]` `106.0s`, `155.0s` | `MaggotKingArenaSolver.java`, `overlays/MaggotKingSceneOverlay.java` | West tie-break & green `MOVE HERE` on `STICKY` fallback tiles (`MK-09`, pending verification). |
| `<= 20%` HP `MELEE_ONLY` screech Pray-OFF suppressed | Seen in 1/3 runs (`[Run #3]`, only run `<= 20%`) | `[Run #3]` `267.0–267.8s` | `MaggotKingCombatTracker.java`, `MaggotKingConfig.java` | Suppressed `PRAY_OFF` below 20% HP in `MELEE_ONLY`, causing lethal `11 + 18` recoil (`MK-11`). |
| P0 overhead flip `MELEE -> MISSILES` on slam cycles | Seen in 2/3 runs (`[Runs #2, #3]`) | `[Run #2]` 18+ cycles; `[Run #3]` `206.8s` | `MaggotKingCombatTracker.java`, `MaggotKingPlugin.java` | Unguarded ranged/magic sounds and poison projectiles flipped overhead in melee stance (`MK-12`). |
| 28/28 full inventory blocks 2H Bowfa switch | Seen in 2/3 runs (`[Runs #2, #3]`) | `[Runs #2, #3]` larvae spawns | `MaggotKingPlugin.java`, `overlays/MaggotKingHudOverlay.java`, `overlays/MaggotKingSceneOverlay.java` | Equipping 2H Bowfa from 1H+offhand fails silently when all 28 slots are full (`MK-13`). |
| Bile spread, missing bracelet reminder & text overlap | Seen in 2/3 runs (`[Runs #2, #3]`) | `[Run #2]` unused bracelet; `[Runs #2, #3]` bile | `MaggotKingArenaSolver.java`, `MaggotKingPlugin.java`, `overlays/*` | No unified back-row bile-bait tile, globule tracking, `EQUIP BRACELET` alert, or `STEP OFF!` z-offset (`MK-14`). |
| `ANIM_WALK_BACKWARD_MELEE` delays distanced pre-pray | Seen in 1/3 runs (`[Run #3]`) | `[Run #3]` `206.8s` (`35` dmg) | `MaggotKingCombatTracker.java` | Transition to `DISTANCED` waited past Magic cast roll (`MK-15`). |

## 5. Prioritized Plugin Upgrade & Bugfix Backlog

Status tags: `OPEN (P0/P1/P2)`, `IMPLEMENTED (Pending Verification)`, `VERIFIED FIXED (Run #N)`, `DECLINED (Manual Preferred)`.

| ID | Priority | Status | Upgrade / Bugfix | Evidence & Target File |
|---|---|---|---|---|
| MK-06 | P1 | `IMPLEMENTED (Pending Verification)` | `MELEE_SLAM_ACTIVE_TICKS` trimmed `3 -> 2`, `PUNISH CRUSH!` aligned to `T+2..T+3`, `DODGE SIDE!` / `STEP OUT OF SLAM!` gated on `playerInSlamDanger` | `MaggotKingCombatTracker.java`, `MaggotKingPlugin.java`, `overlays/MaggotKingSceneOverlay.java`, `overlays/MaggotKingFlashOverlay.java` |
| MK-08 | P2 | `OPEN (P2)` | Make `MaggotKingPrayerHelperOverlay` movable/configurable higher when chatbox is collapsed | `overlays/MaggotKingPrayerHelperOverlay.java:47` |
| MK-09 | P2 | `IMPLEMENTED (Pending Verification)` | Depth-1 safe-tile priority (`-500` vs `-100`), Chebyshev + Euclidean tie-break + `preferredSide`, amber `FALLBACK`, dashed guide line | `MaggotKingArenaSolver.java`, `overlays/MaggotKingSceneOverlay.java` |
| MK-10 | P2 | `OPEN (P2)` | Audit `screechSpotAnimActive` ~6.5t `PRAY OFF!` extension against Run #4 `.telemetry.jsonl` timing | `MaggotKingCombatTracker.java` |
| MK-11 | P0 | `IMPLEMENTED (Pending Verification)` | Removed `<= 20% HP` / `MELEE_ONLY` suppression of `PRAY_OFF` on screeches | `MaggotKingCombatTracker.java`, `MaggotKingConfig.java` |
| MK-12 | P0 | `IMPLEMENTED (Pending Verification)` | Guarded `RANGED_SOUND_IDS`, `SFX_MAGIC_02`, and `SPOT_POISON_PROJECTILE` with `!isInMeleeStance()` + `targetsLocalPlayer`; added debug logging | `MaggotKingCombatTracker.java`, `MaggotKingPlugin.java` |
| MK-13 | P0 | `IMPLEMENTED (Pending Verification)` | Added pre-fight `2H Bow Space: NEED 1 FREE SLOT`, in-fight `EAT 1 / FREE SLOT`, and overhead red `FREE 1 SLOT FOR 2H BOW!` alerts | `MaggotKingPlugin.java`, `overlays/MaggotKingHudOverlay.java`, `overlays/MaggotKingSceneOverlay.java` |
| MK-14 | P1 | `IMPLEMENTED (Pending Verification)` | Unified single back-row bile-bait tile, incoming bile globule tracking, south-wall reversal, `showBileGroupingTile` / `showSafeTileGuideLine`, `EQUIP BRACELET` alert, `STEP OFF!` z-offset `45` | `MaggotKingArenaSolver.java`, `MaggotKingPlugin.java`, `MaggotKingConfig.java`, `overlays/*` |
| MK-15 | P2 | `IMPLEMENTED (Pending Verification)` | `ANIM_WALK_BACKWARD_MELEE` guards `MELEE_ONLY` and pre-prays `lastDistancedOverhead` immediately | `MaggotKingCombatTracker.java` |

### Resolved History

- **MK-01** (P0, verified Runs #2/#3): Fixed `computeCarrionZones()` to check `hazard.isBig()`, deduplicated tile labels, and hid `POISON (IMM)` when immune.
- **MK-02** (P0, verified Runs #2/#3): Locked `computeMeleeSlamZones()` to South arena axis and added collision-map walkable validation.
- **MK-03** (P0, verified Run #2): Stopped melee-punish flips/retries from cancelling armor switches, released `LARVAE_BOW` lock on landing, added opt-in `Auto Punish Weapon Swap` (2H full-inv split to `MK-13`).
- **MK-04** (P1, verified Runs #2/#3): Widened `MaggotKingHudOverlay` to `215px` and shortened phase labels.
- **MK-05** (P1, verified Runs #2/#3): Unmasked cyan airborne-larva alert during amber carrion danger flash.
- **MK-07** (P1, verified Run #2): Required Serpentine helm + Anti-venom+ (`< -38` cutoff) + `Inoculation bracelet` sticky-bile check.

## 6. Watchlist for Next Video

- Verify `MK-06`, `MK-09`, `MK-11`, `MK-12`, `MK-13`, `MK-14`, and `MK-15` in Run #4: `<= 20%` HP screech Pray-OFF, zero `MELEE -> MISSILES` flips during slams, 1 free inventory slot warning for 2H Bowfa, unified bile-bait tile + `EQUIP BRACELET` reminder, and `T+2..T+3` `PUNISH CRUSH!` timing.
- Capture Run #4 with `Boss Fight Recorder` `Write telemetry sidecar` ON (`.telemetry.jsonl`) to record exact gear IDs, unverified yellow/gold Magic bile projectile ID, melee-stance sound/projectile IDs, Extended anti-venom+ `VarPlayerID.POISON` values, and exact screech tick duration (`MK-10`).
- Complete a full kill to verify `LOOT_CORPSE` 9-tick respawn timer, `Inoculation bracelet` sticky-bile immunity, and spec weapon usage after Screech defense drops.
- Test `MK-08` with collapsed chatbox layout to confirm whether `MaggotKingPrayerHelperOverlay` needs a vertical offset setting.
