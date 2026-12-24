# Maggot King — Video Evidence Dossier

| Field | Value |
|---|---|
| Boss | Maggot King |
| Variants Covered | Solo (Post-Blood Moon Rises) |
| Plugin Package | `net.runelite.client.plugins.microbot.maggotking` |
| Key Plugin Files | `MaggotKingPlugin.java`, `MaggotKingCombatTracker.java`, `MaggotKingArenaSolver.java`, `MaggotKingMicroAssistController.java`, `overlays/*` |
| Static Entity Ref | [`bosses-quests-and-wildy.md`](file:///c:/DEV/Microbot/.agents/skills/create-helper-plugin/references/entities/bosses-quests-and-wildy.md) §15 |
| Drive Folder ID | `1TW3VoVyPYFlxpGaPXcAToLj-NSKfkBqn` |
| Videos Analyzed | 1 |
| Last Updated | 2026-12-23 |

> Keep verified `gameval` ID tables inside `create-helper-plugin/references/entities/`. This dossier stores compounding gameplay observations, failure frequencies, upgrade history, and watchlists across recorded fights. Never record RSNs, private messages, or clan chat.

## 1. Video Run Log

| Run # | Date | Drive ID / File | Variant | Outcome | Key Takeaway |
|---|---|---|---|---|---|
| 1 | 2026-12-23 | `15uLc76cfHfAvBN2xPr9PLoSyuLUzqlJa` (`2026-12-23_19-26-22_Maggot_King_death.mp4`) | Solo | Death at 02:46.5 (boss 725/1500 HP, 48%, `HYBRID_MELEE`; 2:51 recording, no audio) | 7/7 screeches prayed off cleanly with 0 recoil damage; died after running out of food (only 4 Anglerfish + 2 brews), taking 2 melee slams (31, 35) through Protect from Melee, and taking a lethal 19 carrion hit masked by small-projectile 3x3 overlay flood, 90-degree East slam-zone flip, and interrupted 4-9s melee gear switches. |

## 2. Observed Player Setup & Preferences

- **Gear & Switches** `[Run #1]`:
  - Distance: `Void ranger helm`, `Dragon crossbow`, `Twisted buckler` (`AMBIGUOUS`), `Ava's assembler` (`AMBIGUOUS`), `Necklace of anguish` (`AMBIGUOUS`), `Elite void top/robe` & `Void knight gloves` (`AMBIGUOUS` tier), dark boots (`AMBIGUOUS`).
  - Melee: `Serpentine helm`, `Ursine chainmace`, `Avernic defender`, `Fire cape`, `Eclipse moon chestplate/tassets` (`AMBIGUOUS`), `Ferocious gloves` (`AMBIGUOUS`), `Amulet of fury` (`AMBIGUOUS`), `Zombie axe` (punish swap).
  - Larvae: `Bow of faerdhinen` (`AMBIGUOUS` variant).
- **Inventory & Consumables** `[Run #1]`: `4x Anglerfish`, `2x Saradomin brew (4)`, `3x Sanfew serum (4)`, `1x` anti-venom (`AMBIGUOUS` tier), `1x` ranged/bastion potion (`AMBIGUOUS` tier), `Book of the dead`, `Divine rune pouch`, `Teleport to house`. Missing: `Inoculation bracelet`, spec weapon (`Spec` stayed 100% all fight), `Stymphike tartare`, `Dull ancient medal`.
- **Manual vs Micro-Assist Preferences** `[Run #1]`: Overhead prayers, Screech Pray-OFF, Auto Gear Switch, Auto-Eat/Brew + Restore pairing, and Auto Thrall active; resizable layout with collapsed chatbox; compass North-up; Aranei Scout unlocked, Bank Chest built, 73-Agil Pillar cleared.

## 3. Live-Observed Mechanics, Timings & Audio/Visual Quirks

- `has_audio: false` (no game sound captured) `[Run #1]`.
- Screeches at `21.9s`, `51.0s`, `73.0s`, `99.0s`, `118.5s`, `138.5s`, `162.5s`: all 7 auto-prayed off with 0 screech recoil; `PRAY OFF!` stayed active ~3.9-4.2s (~6.5-7 ticks) because `screechSpotAnimActive` extends past `SCREECH_PRAY_OFF_DURATION_TICKS = 4` `[Run #1]`.
- Melee slams cycled every ~2.5-3.0s (`104.8-115.3s`, `155.0-158.5s`), dealing `31` dmg (`106.0s`) and `35` dmg (`156.0s`) through Protect from Melee when standing in the center 3x4 zone; boss always slams South onto the arena floor even when shifted West while the player stands East (`158.7s`) `[Run #1]`.
- Carrion wave: big carrion (`3796`) splits into 8 small splatter projectiles (`3797`, max 10 dmg); landed `OBJ_CARRION_GROUND` (`33425`) piles wipe bile and are safe to stand on (only landed larvae eat them to heal the boss); lethal `19` dmg hit landed at `166.5s` (`HP 9 -> 0`) `[Run #1]`.
- Auto-eat/brew + restore pairing worked cleanly (`4x Anglerfish` consumed by `112s`, `2x Brew (4)` by `152s`, stats restored cleanly after brewing) `[Run #1]`.
- Death recovery at `171.8s` confirmed `Recover Gravestone` step and `MOVE GRAVE (50k)` highlight on Death Helper Aranei at Castle Drakan `[Run #1]`.

## 4. Recurring Failure & Damage Patterns

| Pattern | Frequency | Key Timestamps | Correlated Java `Class:line` | Root Cause Summary |
|---|---|---|---|---|
| Carrion small-projectile 3x3 overlay flood | Seen in 1/1 runs | `24-26.7s`, `54s`, `125s`, `164-168.6s` | `MaggotKingArenaSolver.java:131-162`, `MaggotKingSceneOverlay.java:202-223` | `computeCarrionZones()` ignores `hazard.isBig()`, putting every `SPOT_BLOOD_PROJ_SMALL` into red `CARRION -25` centers and expanding a second 3x3 `-10` ring; `POISON (IMM)` text stacks over lethal tiles. |
| Melee slam zone flips 90 deg East onto cliff + unwalkable safe tiles | Seen in 1/1 runs | `158.7s`, `165.0-166.4s` | `MaggotKingArenaSolver.java:86-123, 196-234` | `\|dx\| > \|dy\|` rotates slam zone onto unwalkable northern pit when boss walks West; `findBestSafeTile()` lacks collision-flag checks. |
| Interrupted 8-piece melee gear switch (4-9s delay, missing Serpentine helm) | Seen in 1/1 runs | `106-115s`, `144-150s` | `MaggotKingCombatTracker.java:20, 498-511`, `MaggotKingMicroAssistController.java:417-494`, `HelperMicroAssistDispatcher.java:1512-1513`, `MaggotKingPlugin.java:589-596` | 1-tick `MELEE_CRUSH <-> MELEE_PUNISH` flips and `SAME_STYLE_RETRY` cancel in-flight `scheduleGearSwitch` futures; `onAnimationChanged` does not release `LARVAE_BOW` lock when a larva lands. |
| HUD OverlayPanel text collision | Seen in 1/1 runs | `54s`, `106s`, `168.4s`, `171.8s` | `MaggotKingHudOverlay.java:33-40, 77-97, 144-174` | Narrow default width causes `PhaDISTANCE_LARVAE`, `PhaHYBRID_MELEE`, `Aranei ScouUNLOCKED`, `73-Agil PillarCLEARED`. |
| Amber carrion flash masks cyan airborne-larva flash | Seen in 1/1 runs | `55s`, `102-103.3s`, `166.1-167.6s` | `MaggotKingFlashOverlay.java:51-62` | `isPlayerInImmediateDanger()` shadows `hasAirborneLarva()` during carrion waves. |
| Permanent red slam zone without wind-up telegraph | Seen in 1/1 runs | `104.8-115.3s`, `155.0-158.5s` | `MaggotKingCombatTracker.java:20, 249-259, 481-485`, `MaggotKingSceneOverlay.java:187-199` | Solid red `SLAM` stays lit all melee stance; `PUNISH CRUSH!` lights before impact, contributing to 31 + 35 slam hits. |
| Incomplete bile immunity checks | Seen in 1/1 runs | All fight | `MaggotKingPlugin.java:901-921`, `MaggotKingArenaSolver.java:34-46` | `poisonImmune` checks only Serpentine helm (not Anti-venom+); no `Inoculation bracelet` check for sticky bile immunity. |
| Prayer box docked at bottom edge on collapsed chatbox | Seen in 1/1 runs | All fight | `MaggotKingPrayerHelperOverlay.java:47` | `ABOVE_CHATBOX_RIGHT` hugs `y≈96%` when chatbox is minimized. |
| Safe-tile West tie-break and green color on hazardous fallback tiles | Seen in 1/1 runs | `106.0s`, `155.0s` | `MaggotKingArenaSolver.java:211-274`, `MaggotKingSceneOverlay.java:240-244` | `dx=-5..+5` favors West; `MOVE HERE` draws green even on `STICKY` tiles. |

## 5. Prioritized Plugin Upgrade & Bugfix Backlog

Status tags: `OPEN (P0/P1/P2)`, `IMPLEMENTED (Pending Verification)`, `VERIFIED FIXED (Run #N)`, `DECLINED (Manual Preferred)`.

| ID | Priority | Status | Upgrade / Bugfix | Evidence & Target File |
|---|---|---|---|---|
| MK-01 | P0 | `IMPLEMENTED (Pending Verification)` | Fix `computeCarrionZones()` to respect `hazard.isBig()`, deduplicate tile labels by priority, and hide `POISON (IMM)` text when immune | `MaggotKingArenaSolver.java:131-162`, `MaggotKingSceneOverlay.java:202-223` |
| MK-02 | P0 | `IMPLEMENTED (Pending Verification)` | Lock `computeMeleeSlamZones()` to South arena axis and add collision-map walkable validation to `findBestSafeTile()` | `MaggotKingArenaSolver.java:86-123, 196-234`, `MaggotKingPlugin.java:1138-1168` |
| MK-03 | P0 | `IMPLEMENTED (Pending Verification)` | Prevent `MELEE_CRUSH <-> MELEE_PUNISH` and retry ticks from cancelling in-flight armor switches; release `LARVAE_BOW` lock on larva landing; add opt-in `Auto Punish Weapon Swap` toggle | `MaggotKingCombatTracker.java:20, 498-511`, `MaggotKingMicroAssistController.java:417-494`, `MaggotKingPlugin.java:589-596`, `HelperMicroAssistDispatcher.java:1512-1513` |
| MK-04 | P1 | `IMPLEMENTED (Pending Verification)` | Widen `MaggotKingHudOverlay` via `setPreferredSize(new Dimension(215, 0))` and shorten phase labels | `overlays/MaggotKingHudOverlay.java:33-40, 144-174` |
| MK-05 | P1 | `IMPLEMENTED (Pending Verification)` | Unmask airborne-larva cyan alert during amber carrion danger flash | `overlays/MaggotKingFlashOverlay.java:51-62` |
| MK-06 | P1 | `IMPLEMENTED (Pending Verification)` | Distinguish idle melee stance outline from active `ANIM_MELEE_ATTACK` slam wind-up with tick countdown | `MaggotKingCombatTracker.java:249-259, 481-485`, `overlays/MaggotKingSceneOverlay.java:187-199` |
| MK-07 | P1 | `IMPLEMENTED (Pending Verification)` | Require both Serpentine helm + active Anti-venom+ for `poisonImmune` and add `Inoculation bracelet` sticky-bile immunity check | `MaggotKingPlugin.java:901-921`, `MaggotKingArenaSolver.java:34-46` |
| MK-08 | P2 | `OPEN (P2)` | Make `MaggotKingPrayerHelperOverlay` movable/configurable higher on screen when chatbox is collapsed | `overlays/MaggotKingPrayerHelperOverlay.java:47` |
| MK-09 | P2 | `OPEN (P2)` | Improve `findBestSafeTile()` tie-breaking (current side / `nextLarvaSide`) and color `MOVE HERE` amber on non-clean fallback tiles | `MaggotKingArenaSolver.java:211-274`, `overlays/MaggotKingSceneOverlay.java:240-244` |
| MK-10 | P2 | `OPEN (P2)` | Audit `screechSpotAnimActive` ~6.5-tick `PRAY OFF!` extension against live audio/telemetry on Run #2 | `MaggotKingCombatTracker.java:17, 441-479` |

## 6. Watchlist for Next Video

- Record with game audio enabled and `showDebugTelemetry` turned on to capture Magic yellow-spit projectile ID and exact screech damage ticks.
- Test a full kill through <= 20% HP `MELEE_ONLY` phase (no Pray-OFF on screech, 4-larvae burst alert) and `LOOT_CORPSE` 9-tick respawn timer.
- Bring 10 solid food, an `Inoculation bracelet`, and a spec weapon for Screech defense drops (100 Def) to verify sticky immunity and auto spec orb.
- Verify whether `Auto Punish Weapon Swap` (`Zombie axe`) feels smooth after armor-switch cancellation is fixed, or if manual punish is preferred.
