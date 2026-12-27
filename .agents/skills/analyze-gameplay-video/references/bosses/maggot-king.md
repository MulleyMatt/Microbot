# Maggot King — Video Evidence Dossier

| Field | Value |
|---|---|
| Boss | Maggot King |
| Variants Covered | Solo (Post-Blood Moon Rises) |
| Plugin Package | `net.runelite.client.plugins.microbot.maggotking` |
| Key Plugin Files | `MaggotKingPlugin.java`, `MaggotKingCombatTracker.java`, `MaggotKingArenaSolver.java`, `MaggotKingMicroAssistController.java`, `overlays/*` |
| Static Entity Ref | [`bosses-quests-and-wildy.md`](file:///c:/DEV/Microbot/.agents/skills/create-helper-plugin/references/entities/bosses-quests-and-wildy.md) §15 |
| Drive Folder ID | `1TW3VoVyPYFlxpGaPXcAToLj-NSKfkBqn` |
| Videos Analyzed | 3 |
| Last Updated | 2026-12-27 |

> Keep verified `gameval` ID tables inside `create-helper-plugin/references/entities/`. This dossier stores compounding gameplay observations, failure frequencies, upgrade history, and watchlists across recorded fights. Never record RSNs, private messages, or clan chat.

## 1. Video Run Log

| Run # | Date | Drive ID / File | Variant | Outcome | Key Takeaway |
|---|---|---|---|---|---|
| 1 | 2026-12-23 | `15uLc76cfHfAvBN2xPr9PLoSyuLUzqlJa` (`2026-12-23_19-26-22_Maggot_King_death.mp4`) | Solo | Death at 02:46.5 (boss 725/1500 HP, 48%, `HYBRID_MELEE`; 2:51 recording, no audio) | 7/7 screeches prayed off cleanly with 0 recoil damage; died after running out of food (only 4 Anglerfish + 2 brews), taking 2 melee slams (31, 35) through Protect from Melee, and taking a lethal 19 carrion hit masked by small-projectile 3x3 overlay flood, 90-degree East slam-zone flip, and interrupted 4-9s melee gear switches. |
| 2 | 2026-12-24 | `1j3ih64DabtfHFe8IX_P2OmsiIBgn0H-a` (`2026-12-24_09-27-55_Maggot_King_death.mp4`) | Solo | Death at 241.40s (boss 326/1500 HP, 22%, `HYBRID_MELEE`; 4:06, no audio) | MK-01..MK-07 deployed and working (MK-06 1t late); P0 overhead flip MELEE -> MISSILES on 18+ slam cycles; 4 slams (32, 32, 30, 28) all inside 3x4 red zone, 0 food left after ~162s, Inoculation bracelet unused in inv; 28/28 full inv blocked 2H Bowfa. |
| 3 | 2026-12-24 | `1BzK34hjjeU1DuQTHghzsdHVGMTMfrcTP` (`2026-12-24_09-39-59_Maggot_King_death.mp4`) | Solo | Death 0 HP at 04:27.8 (boss ~18% HP, `MELEE_ONLY`; 4:33, no audio) | Died taking 11 (-5 pray) and 18 (-10 pray) during <=20% HP Melee Only screech with Protect from Melee ON (4-larvae burst active); 5/5 slam hits (37, 32, 37, 37, 30) inside 3x4 red zone (0/9 dmg on SAFE cols); 28/28 full inv blocked 2H Bowfa; bile spits spawn 3x 1x1 pools 1.8-2.1s post-hit. |

## 2. Observed Player Setup & Preferences

- **Gear & Switches** `[Runs #1-#3]`:
  - Distance: `Void ranger helm`, `Dragon crossbow`, `Odium ward` (`AMBIGUOUS` Twisted buckler in `[Run #1]`, confirmed `Odium ward` in `[Runs #2, #3]`), `Ava's assembler` (`AMBIGUOUS`), `Necklace of anguish` (`AMBIGUOUS` `[Runs #1, #2]`, confirmed `[Run #3]`), `Elite void top/robe` & `Void knight gloves` (`AMBIGUOUS` tier), dark boots (`AMBIGUOUS` `[Run #1]`).
  - Melee: `Serpentine helm` (charged `[Runs #2, #3]`), `Ursine chainmace`, `Avernic defender` (`AMBIGUOUS` `[Run #2]`, confirmed `[Runs #1, #3]`), `Fire cape`, `Eclipse moon chestplate/tassets` (`AMBIGUOUS` tier/degradation), `Ferocious gloves` (`AMBIGUOUS` `[Run #1]`), `Amulet of fury` (`AMBIGUOUS` `[Runs #1, #2]`, confirmed `[Run #3]`), `Zombie axe` (punish swap).
  - Larvae: `Bow of faerdhinen` (2H, `AMBIGUOUS` variant/recolor `[Runs #1-#3]`).
- **Inventory & Consumables**:
  - `[Run #1]`: `4x Anglerfish`, `2x Saradomin brew (4)`, `3x Sanfew serum (4)`, `1x` anti-venom (`AMBIGUOUS`), `1x` ranged/bastion (`AMBIGUOUS`), `Book of the dead`, `Divine rune pouch`, `Teleport to house`.
  - `[Run #2]`: 28/28 full inv (79 max HP); `8x Anglerfish` (0 left after ~162s), `0 brews`, `2x Sanfew/restore (4)` (`AMBIGUOUS` tier), `1x` anti-venom (`AMBIGUOUS` tier, empty by 153s), `1x Divine bastion (4)`, `Book of the dead`, `Divine rune pouch`, House tabs, `Inoculation bracelet` (carried unused in inv all fight).
  - `[Run #3]`: 28/28 full inv; `10x Anglerfish` (all eaten), `2x Sanfew serum (4)` (5 doses used), `0 brews`, `Extended anti-venom+` (active all fight: 10:44 at 151s, 7:39 at 264s), `Divine bastion` (`AMBIGUOUS` dose), `Divine super combat` (`AMBIGUOUS` dose), `Drakan's medallion`, `Book of the dead`, `Divine rune pouch`, extra Blood rune stack, House tabs.
  - Missing across runs: `Inoculation bracelet` equipped (`[Runs #1, #3]` absent, `[Run #2]` unequipped in inv), spec weapon (`Spec` 100% `[Runs #1-#3]`), `Stymphike tartare`, `Dull ancient medal`.
- **Manual vs Micro-Assist Preferences** `[Runs #1-#3]`:
  - Active assists: Overhead prayers, Screech Pray-OFF, Auto Gear Switch, Auto-Eat/Brew + Restore pairing, Auto Thrall, `Auto Punish Weapon Swap` (`[Run #2]`), Humanizer Balanced (`[Run #2]`), `showDebugTelemetry` ON (`Atk Interval: 5t` `[Runs #2, #3]`).
  - Layout & camera: `[Run #1]` collapsed chatbox + compass North-up (Aranei Scout, Bank Chest, 73-Agil Pillar unlocked); `[Run #2]` compass ~25 deg CCW; `[Run #3]` chatbox open.

## 3. Live-Observed Mechanics, Timings & Audio/Visual Quirks

- `has_audio: false` (no game sound captured) `[Runs #1-#3]`.
- Screeches:
  - `[Run #1]`: 7/7 screeches (`21.9s..162.5s`) prayed off cleanly with 0 recoil; `PRAY OFF!` stayed active ~3.9-4.2s (~6.5-7t) because `screechSpotAnimActive` extends past `SCREECH_PRAY_OFF_DURATION_TICKS = 4`.
  - `[Run #3]`: At `267.0s` (`MELEE_ONLY` ~18% HP screech, 4-larvae burst active), player took `11` dmg (`-5` pray) at `267.3s` and `18` dmg (`-10` pray, HP `6 -> 0`) at `267.8s` while Protect from Melee stayed ON, contradicting the Wiki claim that `<= 20%` HP screeches do not require Pray-OFF.
- Melee slams & stance transitions:
  - Slams cycle every ~2.5-3.0s (`[Run #1]`) and land at `T+2` (1.2s) after `ANIM_MELEE_ATTACK` (`[Run #3]`), dealing `28-37` dmg through Protect from Melee (`31, 35` `[Run #1]`; `32, 32, 30, 28` `[Run #2]`; `37, 32, 37, 37, 30` `[Run #3]`). All hits in `[Runs #2, #3]` landed inside the accurate 3x4 red box; outer `SAFE` columns took `0` slam dmg (`0/9` in `[Run #3]`). Boss always slams South even when shifted West (`[Run #1]`).
  - `[Run #3]` at `206.8s` (`MELEE -> DISTANCED` transition): Magic hit dealt `35` dmg rolled on cast while Melee overhead was active before client switched to Protect from Magic.
- Bile pools & anti-venom decay:
  - `[Runs #2, #3]`: Both Ranged green bile (`1792 -> 33423`) and Magic yellow bile (unverified yellow/gold proj -> `33424`) fire 1 projectile at player that splits into 3 bouncing droplets and lands ~1.8-2.1s (3-3.5t) later as 1-4 `1x1` pools (`Poisonous bile` `33423`, `Sticky bile` `33424`) clustered within ~2 tiles of impact. Natural lifetime ~25-36s unless wiped earlier by landed carrion piles (`26s, 48s` `[Run #3]`).
  - `[Runs #2, #3]`: `Anti-venom+` decayed from dark bottle (`3:12` at 27s) to bright green antipoison (`10:06` at 153s, `7:07` at 242s); `Extended anti-venom+` stayed active all fight (`10:44` at 151s, `7:39` at 264s). Green bile drains 45s per step down to plain antipoison (`poisonVarp >= -38`), keeping `POISON` text shown (`[Run #2]`).
- Carrion wave, thralls & recovery:
  - Big carrion (`3796`) splits into 8 small splatter projectiles (`3797`, max 10 dmg); landed `OBJ_CARRION_GROUND` (`33425`) piles wipe bile underneath and are safe to stand on (only landed larvae eat them to heal boss); lethal `19` dmg hit landed at `166.5s` (`[Run #1]`).
  - Greater Ghost thrall recast cost `6` Prayer at `265.8-266.1s` (`[Run #3]`).
  - Auto-eat/brew + restore pairing worked cleanly (`[Run #1]`); death recovery at `171.8s` confirmed `Recover Gravestone` step and `MOVE GRAVE (50k)` highlight on Death Helper Aranei at Castle Drakan (`[Run #1]`).

## 4. Recurring Failure & Damage Patterns

| Pattern | Frequency | Key Timestamps | Correlated Java `Class:line` | Root Cause Summary |
|---|---|---|---|---|
| Carrion small-projectile 3x3 overlay flood | Seen in 1/3 runs (`[Run #1]`; fixed `[Runs #2, #3]`) | `[Run #1]` `24-26.7s`, `54s`, `125s`, `164-168.6s` | `MaggotKingArenaSolver.java:131-162`, `MaggotKingSceneOverlay.java:202-223` | `computeCarrionZones()` ignored `hazard.isBig()`, putting every `SPOT_BLOOD_PROJ_SMALL` into red `CARRION -25` centers; fixed via `MK-01`. |
| Melee slam zone flips 90 deg East + unwalkable safe tiles | Seen in 1/3 runs (`[Run #1]`; fixed `[Runs #2, #3]`) | `[Run #1]` `158.7s`, `165.0-166.4s` | `MaggotKingArenaSolver.java:86-123, 196-234` | `\|dx\| > \|dy\|` rotated slam zone onto northern pit; fixed via `MK-02`. |
| Interrupted 8-piece melee gear switch (4-9s delay) | Seen in 1/3 runs (`[Run #1]`; fixed `[Run #2]`) | `[Run #1]` `106-115s`, `144-150s` | `MaggotKingCombatTracker.java`, `MaggotKingMicroAssistController.java` | 1t `MELEE_CRUSH <-> MELEE_PUNISH` flips and `SAME_STYLE_RETRY` cancelled switches; fixed via `MK-03` (full-inv 2H block split to `MK-13`). |
| HUD OverlayPanel text collision | Seen in 1/3 runs (`[Run #1]`; fixed `[Runs #2, #3]`) | `[Run #1]` `54s`, `106s`, `168.4s`, `171.8s` | `overlays/MaggotKingHudOverlay.java` | Narrow default width clipped phase/unlock labels; fixed via `MK-04`. |
| Amber carrion flash masks cyan airborne-larva flash | Seen in 1/3 runs (`[Run #1]`; fixed `[Runs #2, #3]`) | `[Run #1]` `55s`, `102-103.3s`, `166.1-167.6s` | `overlays/MaggotKingFlashOverlay.java` | `isPlayerInImmediateDanger()` shadowed `hasAirborneLarva()`; fixed via `MK-05`. |
| Slam wind-up / `PUNISH CRUSH!` 1t late & banner gating | Seen in 2/3 runs (`[Runs #1, #2]`) | `[Run #1]` `104.8-115.3s`; `[Run #2]` slam cycles | `MaggotKingCombatTracker.java`, `MaggotKingPlugin.java`, `overlays/MaggotKingSceneOverlay.java`, `overlays/MaggotKingFlashOverlay.java` | `[Run #1]` permanent red slam box; `[Run #2]` `MELEE_SLAM_ACTIVE_TICKS = 3` made `PUNISH CRUSH!` 1t late. Fix (`MK-06`) implemented, pending verification. |
| Incomplete bile/venom immunity checks | Seen in 1/3 runs (`[Run #1]`; fixed `[Run #2]`) | `[Run #1]` all fight; `[Run #2]` `153s`, `242s` | `MaggotKingPlugin.java`, `MaggotKingArenaSolver.java` | `poisonImmune` needed both Serpentine helm + active Anti-venom+ (`< -38` cutoff) and bracelet check; fixed via `MK-07`. |
| Prayer box docked at bottom edge on collapsed chatbox | Seen in 1/3 runs (`[Run #1]`; chatbox open `[Run #3]`) | `[Run #1]` all fight | `overlays/MaggotKingPrayerHelperOverlay.java:47` | `ABOVE_CHATBOX_RIGHT` hugs `y≈96%` when chatbox is minimized (`MK-08`). |
| Safe-tile fallback selection & green fallback color | Seen in 1/3 runs (`[Run #1]`) | `[Run #1]` `106.0s`, `155.0s` | `MaggotKingArenaSolver.java`, `overlays/MaggotKingSceneOverlay.java` | West tie-break & green `MOVE HERE` on `STICKY` fallback tiles (`MK-09` implemented, pending verification). |
| `<= 20%` HP `MELEE_ONLY` screech Pray-OFF suppressed | Seen in 1/3 runs (`[Run #3]`, only run reaching `<= 20%`) | `[Run #3]` `267.0-267.8s` | `MaggotKingCombatTracker.java`, `MaggotKingConfig.java` | Suppressed `PRAY_OFF` below 20% HP in `MELEE_ONLY`, causing `11` (`-5` pray) + `18` (`-10` pray) death (`MK-11`). |
| P0 overhead flip `MELEE -> MISSILES` on slam cycles | Seen in 2/3 runs (`[Runs #2, #3]`) | `[Run #2]` 18+ slam cycles; `[Run #3]` `206.8s` | `MaggotKingCombatTracker.java`, `MaggotKingPlugin.java` | Unguarded `RANGED_SOUND_IDS`, `SFX_MAGIC_02`, and `SPOT_POISON_PROJECTILE` flipped overhead in melee stance (`MK-12`). |
| 28/28 full inventory blocks 2H Bowfa switch | Seen in 2/3 runs (`[Runs #2, #3]`) | `[Runs #2, #3]` larvae spawns | `MaggotKingPlugin.java`, `overlays/MaggotKingHudOverlay.java`, `overlays/MaggotKingSceneOverlay.java` | Equipping 2H Bowfa from 1H+offhand fails silently with 28/28 slots full (`MK-13`). |
| Bile pool spread, missing bracelet reminder & text overlap | Seen in 2/3 runs (`[Runs #2, #3]`) | `[Run #2]` unused bracelet; `[Runs #2, #3]` bile | `MaggotKingArenaSolver.java`, `MaggotKingPlugin.java`, `overlays/MaggotKingSceneOverlay.java`, `overlays/MaggotKingHudOverlay.java` | No unified back-row bile-bait tile, globule tracking, `EQUIP BRACELET` alert, or `STEP OFF!` z-offset (`MK-14`). |
| `ANIM_WALK_BACKWARD_MELEE` delays distanced pre-pray | Seen in 1/3 runs (`[Run #3]`) | `[Run #3]` `206.8s` (`35` dmg) | `MaggotKingCombatTracker.java` | Transition to `DISTANCED` waited past cast roll (`35` dmg Magic hit before overhead switch) (`MK-15`). |

## 5. Prioritized Plugin Upgrade & Bugfix Backlog

Status tags: `OPEN (P0/P1/P2)`, `IMPLEMENTED (Pending Verification)`, `VERIFIED FIXED (Run #N)`, `DECLINED (Manual Preferred)`.

| ID | Priority | Status | Upgrade / Bugfix | Evidence & Target File |
|---|---|---|---|---|
| MK-01 | P0 | `VERIFIED FIXED (Run #2/#3)` | Fix `computeCarrionZones()` to respect `hazard.isBig()`, deduplicate tile labels by priority, and hide `POISON (IMM)` text when immune | `MaggotKingArenaSolver.java`, `overlays/MaggotKingSceneOverlay.java` |
| MK-02 | P0 | `VERIFIED FIXED (Run #2/#3)` | Lock `computeMeleeSlamZones()` to South arena axis and add collision-map walkable validation to `findBestSafeTile()` | `MaggotKingArenaSolver.java`, `MaggotKingPlugin.java` |
| MK-03 | P0 | `VERIFIED FIXED (Run #2)` | Prevent `MELEE_CRUSH <-> MELEE_PUNISH` and retry ticks from cancelling in-flight armor switches; release `LARVAE_BOW` lock on larva landing; opt-in `Auto Punish Weapon Swap` (note: 2H Bowfa full-inv warning split to `MK-13`) | `MaggotKingCombatTracker.java`, `MaggotKingMicroAssistController.java`, `MaggotKingPlugin.java`, `HelperMicroAssistDispatcher.java` |
| MK-04 | P1 | `VERIFIED FIXED (Run #2/#3)` | Widen `MaggotKingHudOverlay` via `setPreferredSize(new Dimension(215, 0))` and shorten phase labels | `overlays/MaggotKingHudOverlay.java` |
| MK-05 | P1 | `VERIFIED FIXED (Run #2/#3)` | Unmask airborne-larva cyan alert during amber carrion danger flash | `overlays/MaggotKingFlashOverlay.java` |
| MK-06 | P1 | `IMPLEMENTED (Pending Verification)` | Trimmed `MELEE_SLAM_ACTIVE_TICKS` from 3 to 2, aligned `PUNISH CRUSH!` start to `T+2..T+3`, gated `DODGE SIDE!` and `STEP OUT OF SLAM!` banner on dedicated `playerInSlamDanger` | `MaggotKingCombatTracker.java`, `MaggotKingPlugin.java`, `overlays/MaggotKingSceneOverlay.java`, `overlays/MaggotKingFlashOverlay.java` |
| MK-07 | P1 | `VERIFIED FIXED (Run #2)` | Require both Serpentine helm + active Anti-venom+ (`< -38` cutoff matching `TimersAndBuffsPlugin.VENOM_VALUE_CUTOFF`; green bile drains 45s/step to plain antipoison) + `Inoculation bracelet` sticky-bile check; added Extended anti-venom+ `VarPlayerID.POISON` telemetry log for Run #4 | `MaggotKingPlugin.java`, `MaggotKingArenaSolver.java` |
| MK-08 | P2 | `OPEN (P2)` | Make `MaggotKingPrayerHelperOverlay` movable/configurable higher on screen when chatbox is collapsed (chatbox open in Run #3, untested collapsed) | `overlays/MaggotKingPrayerHelperOverlay.java:47` |
| MK-09 | P2 | `IMPLEMENTED (Pending Verification)` | Depth-1 `meleeAttackSafeTiles` (`-500`) beats depth-2 (`-100`), Chebyshev + squared-Euclidean tie-breaking + breathing room + `preferredSide`, amber `FALLBACK` when non-clean, single target tile + dashed guide line | `MaggotKingArenaSolver.java`, `overlays/MaggotKingSceneOverlay.java` |
| MK-10 | P2 | `OPEN (P2)` | Audit `screechSpotAnimActive` ~6.5-tick `PRAY OFF!` extension against live audio/telemetry (no audio/telemetry yet) | `MaggotKingCombatTracker.java` |
| MK-11 | P0 | `IMPLEMENTED (Pending Verification)` | Removed `<= 20% HP` / `MELEE_ONLY` suppression of `PRAY_OFF` on screeches | `MaggotKingCombatTracker.java`, `MaggotKingConfig.java` |
| MK-12 | P0 | `IMPLEMENTED (Pending Verification)` | Guarded `RANGED_SOUND_IDS`, `SFX_MAGIC_02`, and `SPOT_POISON_PROJECTILE` with `!isInMeleeStance()` + `targetsLocalPlayer` and added `showDebugTelemetry` logging for melee-stance sound/projectile IDs and `VarPlayerID.POISON` | `MaggotKingCombatTracker.java`, `MaggotKingPlugin.java` |
| MK-13 | P0 | `IMPLEMENTED (Pending Verification)` | Added pre-fight `2H Bow Space: NEED 1 FREE SLOT` HUD warning, in-fight `EAT 1 / FREE SLOT` HUD row, and overhead red `FREE 1 SLOT FOR 2H BOW!` player warning | `MaggotKingPlugin.java`, `overlays/MaggotKingHudOverlay.java`, `overlays/MaggotKingSceneOverlay.java` |
| MK-14 | P1 | `IMPLEMENTED (Pending Verification)` | Added unified single back-row bile-grouping tile (`BILE_DODGE` / `BILE_BAIT_POSITION`), incoming bile globule tile tracking (restricted to `SPOT_POISON_PROJECTILE` or active distanced Magic spit), sweeping south-wall edge reversal, `showBileGroupingTile` + `showSafeTileGuideLine` toggles, `EQUIP BRACELET` HUD reminder, and `STEP OFF!` vertical offset (`zOffset = 45`) | `MaggotKingArenaSolver.java`, `MaggotKingPlugin.java`, `MaggotKingConfig.java`, `overlays/MaggotKingSceneOverlay.java`, `overlays/MaggotKingHudOverlay.java` |
| MK-15 | P2 | `IMPLEMENTED (Pending Verification)` | `ANIM_WALK_BACKWARD_MELEE` now guards `MELEE_ONLY` and pre-prays the alternating distanced overhead (`lastDistancedOverhead`) immediately | `MaggotKingCombatTracker.java` |

## 6. Watchlist for Next Video

- Verify `MK-06`, `MK-09`, `MK-11`, `MK-12`, `MK-13`, `MK-14`, and `MK-15` in Run #4: specifically `<= 20%` HP `MELEE_ONLY` screech Pray-OFF, zero `MELEE -> MISSILES` overhead flips during slam cycles, 1 free inventory slot warning/handling for 2H Bowfa, unified bile-bait tile + `EQUIP BRACELET` HUD reminder, and `T+2..T+3` `PUNISH CRUSH!` timing.
- Record with game audio enabled and `showDebugTelemetry` ON to capture the unverified yellow/gold Magic bile projectile ID, any melee-stance sound/projectile IDs, Extended anti-venom+ `VarPlayerID.POISON` values, and exact screech tick alignment (`MK-10`).
- Complete a full kill to verify `LOOT_CORPSE` 9-tick respawn timer, `Inoculation bracelet` sticky-bile immunity, and spec weapon usage after Screech defense drops.
- Test `MK-08` with collapsed chatbox layout to confirm whether `MaggotKingPrayerHelperOverlay` needs vertical offset config.
