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
| Videos Analyzed | 4 |
| Last Updated | 2026-12-27 |

> Keep verified `gameval` ID tables inside `create-helper-plugin/references/entities/`. This dossier stores compounding gameplay observations, active failure patterns, upgrade history, and watchlists across recorded fights. Never record RSNs, private messages, or clan chat.

## 1. Video Run Log

| Run # | Date | Drive ID / File | Variant | Outcome | Sidecar | Key Takeaway |
|---|---|---|---|---|---|---|
| 1 | 2026-12-23 | `15uLc76cfHfAvBN2xPr9PLoSyuLUzqlJa` (`2026-12-23_19-26-22_Maggot_King_death.mp4`) | Solo | Death 02:46.5 (boss 725/1500, 48%, `HYBRID_MELEE`; 2:51) | No | 7/7 screeches prayed off cleanly; ran out of food, took 2 slams (31, 35) + lethal 19 carrion hit masked by 3x3 overlay flood, East slam flip, and cancelled melee switches. |
| 2 | 2026-12-24 | `1j3ih64DabtfHFe8IX_P2OmsiIBgn0H-a` (`2026-12-24_09-27-55_Maggot_King_death.mp4`) | Solo | Death 241.4s (boss 326/1500, 22%, `HYBRID_MELEE`; 4:06) | No | MK-01..MK-05, MK-07 verified working (MK-06 1t late); P0 overhead flip MELEE->MISSILES on 18+ slams; 4 slams (32, 32, 30, 28); 28/28 full inv blocked 2H Bowfa; bracelet unused in inv. |
| 3 | 2026-12-24 | `1BzK34hjjeU1DuQTHghzsdHVGMTMfrcTP` (`2026-12-24_09-39-59_Maggot_King_death.mp4`) | Solo | Death 04:27.8 (boss ~18%, `MELEE_ONLY`; 4:33) | No | Died to 11 (-5 pray) and 18 (-10 pray) during <=20% `MELEE_ONLY` screech with Protect from Melee ON (4-larvae burst); 5/5 slams (37, 32, 37, 37, 30) in 3x4 red zone; 28/28 inv blocked Bowfa. |
| 4 | 2026-12-27 | `19XFQvUX-T1x6971j02jpA507IpuR8-wJ` (`2026-12-27_15-20-18_Maggot_King_death.mp4`) | Solo | Death 309.96s (boss ~15.8%, `MELEE_ONLY`; 5:15) | Yes (`1ubL_-MguHs9Y-bA171zLFWHYO-s6mw7h`) | Telemetry confirmed Magic bile proj `3445`, T+1 slam snapshot, Y-shift stance changes during Screech (0 walk anims), 14/14 Pray-OFF (incl. <=20% HP), 0 slam prayer flips; died to 2 sticky-bile disease dmg after 10 slams (308 dmg). |

## 2. Observed Player Setup & Preferences (Current Baseline + Deltas)

- **Baseline Gear & Switches** `[Runs #1-#4]` (IDs confirmed by `[Run #4]` sidecar):
  - Distance: `Void ranger helm (or)` (`26475`), `Ava's assembler` (`22109`), `Necklace of anguish` (`19547`), `Dragon crossbow` (`21902`), `Elite void top (or)` (`26469`), `Odium ward` (`11926`), `Elite void robe (or)` (`26471`), `Void knight gloves (or)` (`26467`), `Aranea boots` (`29806`), `Berserker ring (i)` (`11773`), `Ruby dragon bolts (e)` (`21944`).
  - Melee: `Serpentine helm` (`12931`), `Avernic defender` (`22322`), `Fire cape` (`6570`), `Eclipse Moon chestplate` (`29031`) / `tassets` (`29033`), `Amulet of fury` (`6585`), `Zombie axe` (`28810`); `[Runs #1-#3]` also carried `Ursine chainmace` + `Ferocious gloves` (`AMBIGUOUS`).
  - Larvae: `Bow of Faerdhinen` (`25865`, unrecolored, 2H).
- **Consumables Baseline & Deltas**:
  - `[Run #4]` (25/28 start, max 26/28, min 20/28): `3x Saradomin brew(4)` (`6685`), `3x Sanfew serum(4)` (`10925`), `5x Anglerfish` (`13441`), `1x Anti-venom+(3)` (`12915`, regular, never sipped), `Drakan's medallion` (`22400`), `1153x Blood rune` (`565`), `Book of the Dead` (`25818`), `21x House tab` (`8013`), `Rune pouch` (`12791`). Omitted vs `[Run #3]` baseline (`10x Anglerfish`, `2x Sanfew (4)`, `Extended anti-venom+`, `Divine bastion`, `Divine super combat`): `Ursine chainmace`, `Ferocious gloves`, `Extended anti-venom+`, divine potions, `Inoculation bracelet` (`11088`), spec weapon.
  - Prior deltas: `[Run #1]` brought `4x Anglerfish`, `2x Saradomin brew (4)`, `3x Sanfew (4)`. `[Run #2]` brought `8x Anglerfish`, `2x Sanfew/restore (4)` (`AMBIGUOUS`), standard anti-venom (empty by 153s), and carried `Inoculation bracelet` unused in inv.
  - Missing across all runs: equipped `Inoculation bracelet`, spec weapon (`Spec` 100% all runs), `Stymphike tartare`, `Dull ancient medal`.
- **Manual vs Micro-Assist Preferences** `[Runs #1-#4]`:
  - Active assists: Overhead prayers, Screech Pray-OFF, Auto Gear Switch, Auto-Eat/Brew + Restore pairing, Auto Thrall, `Auto Punish Weapon Swap` (`[Runs #2, #4]`), Humanizer Balanced (`[Runs #2, #4]`), `showDebugTelemetry` ON (`Atk Interval: 5t` `[Runs #2-#4]`).
  - Layout/camera: `[Runs #1, #4]` collapsed chatbox + North-up (Aranei Scout, Bank Chest, 73-Agil Pillar unlocked); `[Run #2]` compass ~25° CCW; `[Run #3]` chatbox open.

## 3. Live-Observed Mechanics, Timings & Visual/Telemetry Quirks

- Screeches: `[Runs #1, #3, #4]` — Screech (`13922`) spotanims `3793` (`T+0..T+2/3`) + `3794` (`T+3..T+5/6`) last `6t` (`9/13`) or `7t` (`4/13` `[Run #4]`); Ruby bolt spec `754` overwrites single-slot `NPC.getGraphic()` telemetry without breaking `hasSpotAnim` (`#3` at `67.48s`). Pray-OFF is required even at `<= 20%` HP in `MELEE_ONLY` (`14/14` prayed off cleanly with 0 recoil incl. 3 screeches `<= 20%` HP `[Run #4]`, vs lethal `11 + 18` recoil in `[Run #3]`).
- Melee slams & stance transitions: `[Runs #1, #3, #4]` — Slam snapshots player tile on `T+1` after `ANIM_MELEE_ATTACK` (`13925`) and deals the hitsplat on `T+2` (`6/6` hit inside 3x4 at `T+1` even when stepping out on `T+2`; `8/8` dodged when outside at `T+1` `[Run #4]`), dealing `28–37` dmg through Protect from Melee (`0/9` dmg on outer `SAFE` cols `[Run #3]`). Boss shifts Y (`15655 <-> 15654 <-> 15653`) at `T+3..T+4` of `ANIM_SCREECH` (`13922`); `ANIM_WALK_FORWARD_MELEE` (`13928`) and `ANIM_WALK_BACKWARD_MELEE` (`13930`) fired `0` times across all 9 transitions, and distanced styles alternate strictly `RANGED <-> MAGIC` across cycles even with intervening melee cycles `[Run #4]`.
- Bile pools, status hitsplats & anti-venom: `[Runs #2-#4]` — Ranged green (`1792 -> 33423`) and Magic yellow (`13934`, `SpotanimID` `3445` `VFX_DOOM_BOSS_BLOOD_PROJECTILE -> 33424`) spawn at cast `T+2` (`remainingCycles=14–15`) and split into 3 splash droplets (`targetsPlayer=false`, `21/21` each `[Run #4]`), landing as 1–4 `1x1` pools lasting ~25–36s unless wiped by carrion. Sticky bile inflicts `HitsplatID.DISEASE` (`4`); Poisonous bile inflicts `HitsplatID.POISON` (`65`). Sanfew serum sets `VarPlayerID.POISON = -20` (plain antipoison, decays 1 per `30t` / 18s), not venom immunity (`> -38`) `[Run #4]`; `Extended anti-venom+` stayed active all fight (`10:44` at 151s `[Run #3]`).
- Carrion, thralls & telemetry quirks: `[Runs #1, #3, #4]` — Big carrion (`3796`) splits into 8 splatter projectiles (`3797`, max 10 dmg); landed `OBJ_CARRION_GROUND` (`33425`) clears bile and is safe for players. Greater Ghost thrall recast cost `6` Prayer (`[Run #3]`); Death Helper gravestone verified (`[Run #1]`). `BossRecorderPlugin` telemetry sidecar schema 1 does not emit `SoundEffectPlayed` events (`[Run #4]`).

## 4. Active & Pending Failure / Damage Patterns

| Pattern | Frequency | Key Timestamps | Correlated Java `Class:line` | Root Cause Summary |
|---|---|---|---|---|
| Slam wind-up countdown 1t optimistic vs `T+1` snapshot | Seen in 3/4 runs (`[Runs #1, #2, #4]`) | `[Run #4]` `116.1s, 156.3s, 159.3s, 195.9s, 239.1s, 283.5s` (166 dmg across 6 T+2-escape hits) | `MaggotKingCombatTracker.java:19,267,537-544`, `overlays/MaggotKingFlashOverlay.java:105-120` | `PUNISH CRUSH!` aligns OK to `T+2..T+3`, but `MELEE_SLAM_ACTIVE_TICKS = 2` yields `3t/2t/1t` countdown instead of flagging `T+0` as final escape tick (`MK-06`). |
| Prayer box docked at bottom edge on collapsed chatbox | Seen in 2/4 runs (`[Runs #1, #4]`) | `[Runs #1, #4]` all fight | `overlays/MaggotKingPrayerHelperOverlay.java:47` | `ABOVE_CHATBOX_RIGHT` hugs `y≈95%` when chatbox is minimized (`MK-08`). |
| 28/28 full inventory blocks 2H Bowfa switch | Seen in 2/4 runs (`[Runs #2, #3]`; max 26/28 `[Run #4]`) | `[Runs #2, #3]` larvae spawns | `MaggotKingPlugin.java`, `overlays/MaggotKingHudOverlay.java` | Equipping 2H Bowfa fails silently when all 28 slots are full (`MK-13`, pending verification). |
| Y-shift stance change masked by Screech anim | Seen in 2/4 runs (`[Runs #3, #4]`) | `[Run #3]` `206.8s` (35 dmg); `[Run #4]` `123.3s, 165.3–168.3s` (20 dmg), `204.3–207.9s` (5 dmg), `248.7–251.7s` (3 dmg) | `MaggotKingCombatTracker.java:244-298`, `MaggotKingPlugin.java:447-468` | Boss moves Y during `13922` with 0 walk anims (`13928`/`13930`), leaving stale `MELEE` stance/slam grid and late overhead swap (`MK-15`). |
| Anti-venom+ never sipped when `poisonVarp` hits `0` / `>= -38` | Seen in 1/4 runs (`[Run #4]`) | `[Run #4]` `76.5–90.9s` & rest of fight (14 dmg `POISON`) | `helpercommon/HelperConsumableManager.java:395-408`, `MaggotKingMicroAssistController.java:749-767` | Trigger checks `poisonVarp > 0` only, never sipping Anti-venom+ when immunity expires (`MK-17`). |
| Post-death arena & `PRAY OFF!` overlay persistence | Seen in 1/4 runs (`[Run #4]`) | `[Run #4]` `309.96–315.2s` | `MaggotKingPlugin.java:912-924,1486-1489` | `onActorDeath` sets `recentlyDiedInLair = true` without making `isFightActive()` false, leaving `PRAY OFF!` & hazard tiles rendered at 0 HP (`MK-18`). |
| Screech #5 delayed overhead re-activation | Seen in 1/4 runs (`[Run #4]`) | `[Run #4]` `120.92–123.30s` (`+6t` to `+10t`) | `MaggotKingMicroAssistController.java:165-221` | Overhead stayed `NONE` 3 extra ticks after `3794` cleared and HUD showed `MELEE` during Bowfa larva switch/kill (`MK-19`). |
| Missing `Inoculation bracelet` lethal sticky-bile disease | Seen in 2/4 runs (`[Run #2]` unused in inv; `[Run #4]` omitted) | `[Run #4]` `173.1–309.96s` (20 dmg incl. lethal 2 dmg) | `overlays/MaggotKingHudOverlay.java:218-228` | Alert only shows when bracelet is in inventory, not when omitted entirely (`MK-20`). |

## 5. Prioritized Plugin Upgrade & Bugfix Backlog

Status tags: `OPEN (P0/P1/P2)`, `IMPLEMENTED (Pending Verification)`, `VERIFIED FIXED (Run #N)`, `DECLINED (Manual Preferred)`.

| ID | Priority | Status | Upgrade / Bugfix | Evidence & Target File |
|---|---|---|---|---|
| MK-06 | P1 | `IMPLEMENTED (Pending Verification)` | Trimmed `MELEE_SLAM_ACTIVE_TICKS` `2 -> 1`; `T+0` shows `DODGE NOW (1t)!` / `SLAM 1t`, `T+1` shows `SLAM HIT (LATE)!`, `T+2..T+3` keeps `PUNISH CRUSH!` | `MaggotKingCombatTracker.java`, `overlays/MaggotKingFlashOverlay.java` |
| MK-08 | P2 | `IMPLEMENTED (Pending Verification)` | Enabled `setMovable(true)` and `prayerHelperVerticalOffset` (`0..400` px) above `ABOVE_CHATBOX_RIGHT` (disabled if dragged/snapped) | `overlays/MaggotKingPrayerHelperOverlay.java`, `MaggotKingConfig.java` |
| MK-13 | P0 | `IMPLEMENTED (Pending Verification)` | Added pre-fight `2H Bow Space: NEED 1 FREE SLOT`, in-fight `EAT 1 / FREE SLOT`, and overhead red `FREE 1 SLOT FOR 2H BOW!` alerts (untested Run #4, max 26/28 inv) | `MaggotKingPlugin.java`, `overlays/MaggotKingHudOverlay.java`, `overlays/MaggotKingSceneOverlay.java` |
| MK-14 | P1 | `IMPLEMENTED (Pending Verification)` | Unified single bile-bait tile + dashed line verified in Run #4; `EQUIP BRACELET` alert untested (omitted Run #4); Magic proj ID split to `MK-16` | `MaggotKingArenaSolver.java`, `MaggotKingPlugin.java`, `overlays/*` |
| MK-15 | P0 | `IMPLEMENTED (Pending Verification)` | Added `bossDistancedY` via `onBossPosition(bossWorldY, tick)` (`southDelta >= 2` -> `MELEE_WALKED_UP`, `0` -> `DISTANCED` + clears slam timers; resets on corpse/`LOADING`/`HOPPING`) | `MaggotKingCombatTracker.java`, `MaggotKingPlugin.java` |
| MK-16 | P1 | `IMPLEMENTED (Pending Verification)` | Added `SPOT_MAGIC_BILE_PROJECTILE` (`3445`) to `KNOWN_PROJECTILE_IDS` and `onProjectile`/`onProjectileMoved`; dropped `recentMagicSpit` | `MaggotKingIds.java`, `MaggotKingCombatTracker.java`, `MaggotKingPlugin.java` |
| MK-17 | P1 | `IMPLEMENTED (Pending Verification)` | Added opt-in `maintainAntiVenomImmunity` (`>= -38` cutoff) + `VENOM_IMMUNITY_ONLY_PRIORITY_IDS` (Anti-venom+ / Extended only) | `helpercommon/HelperConsumableManager.java`, `MaggotKingMicroAssistController.java` |
| MK-18 | P2 | `IMPLEMENTED (Pending Verification)` | Added `localPlayerAlive` + `!recentlyDiedInLair` to `isFightActive()`, cleared overlays on `onActorDeath`, guarded death-flag clear & post-kill prayer guards | `MaggotKingPlugin.java` |
| MK-19 | P2 | `IMPLEMENTED (Pending Verification)` | Added atomic `PendingOverhead` retry guard, unconditional `cancelPendingOverheadIfDifferent(null, false)` on Screech, and `leftClickPrioritizeLarvae` menu swap | `HelperMicroAssistDispatcher.java`, `MaggotKingPlugin.java` |
| MK-20 | P2 | `IMPLEMENTED (Pending Verification)` | Added `NO BRACELET!` danger line to `MaggotKingHudOverlay` (pre-fight & in-fight) when `bringInoculationBracelet` is enabled and missing from gear/inv | `overlays/MaggotKingHudOverlay.java` |

### Resolved History

- **MK-01** (P0, verified Runs #2/#3): Fixed `computeCarrionZones()` to check `hazard.isBig()`, deduplicated tile labels, and hid `POISON (IMM)` when immune.
- **MK-02** (P0, verified Runs #2/#3): Locked `computeMeleeSlamZones()` to South arena axis and added collision-map walkable validation.
- **MK-03** (P0, verified Run #2): Stopped melee-punish flips/retries from cancelling armor switches, released `LARVAE_BOW` lock on landing, added opt-in `Auto Punish Weapon Swap` (2H full-inv split to `MK-13`).
- **MK-04** (P1, verified Runs #2/#3): Widened `MaggotKingHudOverlay` to `215px` and shortened phase labels.
- **MK-05** (P1, verified Runs #2/#3): Unmasked cyan airborne-larva alert during amber carrion danger flash.
- **MK-07** (P1, verified Run #2): Required Serpentine helm + Anti-venom+ (`< -38` cutoff) + `Inoculation bracelet` sticky-bile check.
- **MK-09** (P2, verified Run #4): Depth-1 outer safe tile priority, dashed guide line, and single target tile rendered cleanly with no green fallback miscoloring.
- **MK-10** (P2, measured Run #4): Telemetry confirmed `screechSpotAnimActive` (`3793` + `3794`) lasts `6t` (`9/13`) or `7t` (`4/13`); re-pray lag split to `MK-19`.
- **MK-11** (P0, verified Run #4): 14/14 screeches prayed off cleanly with 0 recoil damage, including all 3 screeches at `<= 20%` HP.
- **MK-12** (P0, verified Run #4): 0/29 melee slam cycles produced spurious `MELEE -> MISSILES` flips; all 4 transitions were genuine distanced casts.

## 6. Watchlist for Next Video

- Verify `MK-15` boss-Y stance transitions during Screech (`Stance` flips before cast, no stale 3x4 slam grid, timely pre-pray), `MK-16` Magic bile `3445` tracking, and `MK-06` `T+0` `DODGE NOW (1t)!` / `T+1` `SLAM HIT!` timing.
- Verify `MK-17` proactive Anti-venom+ sipping (bring `Extended anti-venom+` to log exact `VarPlayerID.POISON` range), `MK-18` immediate overlay clear on death, `MK-19` left-click larva priority + clean post-Screech overhead restore, `MK-08` vertical offset on collapsed chatbox, and `MK-20` `NO BRACELET!` / `EQUIP BRACELET` alerts (plus sticky-bile immunity with `Inoculation bracelet` `11088`).
- Still pending from prior watchlist: `MK-13` `28/28` full-inventory 2H Bowfa alert, full kill `LOOT_CORPSE` 9t respawn timer, spec weapon usage, and `BossRecorderPlugin` sound-event capture.
