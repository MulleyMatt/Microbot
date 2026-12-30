# Solo Bosses, Quest Encounters & Wilderness Entities

## 4. Phantom Muspah & Boss Prayer Overlays

- **Carapace Form NPC IDs**:
  - Green (Ranged): `NpcID.PHANTOM_MUSPAH = 12077` (Quest: `12073`).
  - Brown (Melee): `NpcID.PHANTOM_MUSPAH_12078 = 12078` (Quest: `12074`).
  - Teal (Prayer Shield): `NpcID.PHANTOM_MUSPAH_12079 = 12079` (Quest: `12075`).
  - Green (Post-Shield): `NpcID.PHANTOM_MUSPAH_12080 = 12080` (Quest: `12076`).
  - Dark (Teleporting / Shadow Orbs): `NpcID.PHANTOM_MUSPAH_12082 = 12082` (Quest: `12081`).
  - Wandering Shadow Orb: `NpcID.MUSPAH_PROJECTILE = 12083`.
- **Attack & Special Animations (`net.runelite.api.gameval.AnimationID`)**:
  - Charged Magic Corruption Attack (4-tick windup, pray Magic): `NPC_MUSPAH_ATTACK_MAGIC_01 = 9918`.
  - Standard Melee Attack: `NPC_MUSPAH_ATTACK_MELEE_01 = 9920`.
  - Standard Ranged Attack: `NPC_MUSPAH_ATTACK_RANGED_01 = 9922`.
  - Floor Spike Summon: `NPC_MUSPAH_ATTACK_SUMMON_01 = 9923`.
  - Center Shockwave Explosion (6-tick windup, hide behind spike): `NPC_MUSPAH_ATTACK_EXPLOSION_01 = 9925`.
  - Teleport Orbs Barrage: `NPC_MUSPAH_TELEPORT_DISAPPEAR_01 = 9928`, `NPC_MUSPAH_TELEPORT_ATTACK_01 = 9930`.
- **Floor Spike Objects (`net.runelite.api.gameval.ObjectID1`) & Spotanims**:
  - Pre-spike ground object: `MUSPAH_SPIKE_PRE = 46693`; warning spotanims: `2335`, `2336`.
  - Stationary floor spikes: `46694`, `46695`, `46696`.
  - Homing / moving floor spike: `MUSPAH_SPIKE_FOLLOW = 46697`.
  - Form transformation gotcha: A spike always spawns on the player's current tile whenever Muspah switches forms (`NpcChanged`).
- **Prayer Tab Marker & Sprites**:
  - Check if Prayer tab is open via `client.getVarcIntValue(171) == 5`.
  - Prayer widgets: `InterfaceID.Prayerbook.PRAYER13` (Magic), `PRAYER14` (Missiles), `PRAYER15` (Melee), `PRAYER18` (Smite).
  - Prayer sprites: `SpriteID.PRAYER_PROTECT_FROM_MAGIC = 127`, `PRAYER_PROTECT_FROM_MISSILES = 128`, `PRAYER_PROTECT_FROM_MELEE = 129`, `PRAYER_SMITE = 132`.

---

## 6. Spindel & Venenatis (Wilderness Boss Caves)

- **Regions & Wilderness Levels**:
  - **Web Chasm (Spindel)**: Region `6580` (`x=1600..1663, y=11520..11583`), Level `29` Wilderness (allows instant Level-30 teleports like `ItemID.MM2_ROYAL_SEED_POD = 19564`).
  - **Silk Chasm (Venenatis)**: Region `13727` (`x=3392..3455, y=10176..10239`), Level `35` Wilderness.
- **Boss & Minion NPC IDs (`net.runelite.api.gameval.NpcID`)**:
  - Spindel: `NpcID.VENENATIS_SINGLES = 11998`; Venenatis: `NpcID.VENENATIS = 6610`.
  - Spiderlings: `NpcID.SPINDEL_SPIDERLING = 12001`, `NpcID.VENENATIS_SPIDERLING = 12000`.
- **Attack Animations (`AnimationID`) & Projectiles (`SpotanimID`)**:
  - 16-attack cycle alternating 8 Ranged (`NPC_VENENATIS_RANGED_01 = 9989`, projectile `FX_VENENATIS_RANGED_PROJECTILE = 2356`) and 8 Magic (`NPC_VENENATIS_MAGIC_01 = 9990`, projectile `FX_VENENATIS_MAGIC_PROJECTILE = 2358`); Melee (`NPC_VENENATIS_MELEE_01 = 9991`); Death (`NPC_VENENATIS_DEATH_01 = 9992`).
- **Expanding Web Hazard & Cave Exit Objects (`ObjectID1`)**:
  - Web projectile: `FX_VENENATIS_WEB_PROJECTILE = 2360`; Web objects: `WBR_VENENATIS_WEB_CENTRE = 47084`, `WBR_VENENATIS_WEB_EDGE = 47085`, `WBR_VENENATIS_WEB_CORNER = 47086`, `VENENATIS_WEBBED_FLOOR = 26764` (expands to a 7x7 area around center).
  - Cave Exits: `WILD_BOSS_ESCAPE_CAVE_EXIT_VENENATIS = 47155`, `WILD_BOSS_ESCAPE_CAVE_EXIT01 = 47147`, `WILD_BOSS_ESCAPE_CAVE_EXIT02 = 47148`.
- **Client-Thread Safe Inventory Teleport**:
  - Never call `Rs2Inventory.interact(...)` on the client thread because `Rs2Tab.switchTo(InterfaceTab.INVENTORY)` calls `sleepUntil(...)`. Instead, invoke `MenuAction.CC_OP` directly on `InterfaceID.Inventory.ITEMS` (`param0 = slot`, `identifier = 2` for `"Commune"` on `ItemID.MM2_ROYAL_SEED_POD`) via `Microbot.doInvoke`.

---

## 8. Wilderness Slayer & Anti-PK Detection

- **Wilderness Presence**:
  - Check `client.getVarbitValue(VarbitID.INSIDE_WILDERNESS) == 1` or `Rs2Pvp.getWildernessLevelFrom(worldPoint) > 0`.
- **Wilderness Level Resolution**:
  - Parse `InterfaceID.PvpIcons.WILDERNESSLEVEL` widget text (`"Level:\\s*(\\d+)"`) when `!wildyWidget.isHidden()`, falling back to `Rs2Pvp.getWildernessLevelFrom(worldPoint)` (which covers surface Wilderness, Wilderness Slayer Cave, Revenant Caves, and boss caves).
- **Teleblock Detection**:
  - `client.getVarbitValue(VarbitID.TELEBLOCK_CYCLES) > 0`.
- **Attackable Combat Bracket**:
  - Compare `Math.abs(localCombat - otherCombat) <= Math.max(1, Math.max(localWildy, otherWildy)) + (WorldType.isPvpWorld(client.getWorldType()) ? 15 : 0)`, factoring in `other.isFriend() || other.isClanMember() || other.isFriendsChatMember()`.

---

## 9. While Guthix Sleeps (Surok Magis, Balance Elemental, Tormented Demons)

- **Boss 1 — Surok Magis**:
  - Boss NPC IDs: `NpcID.DARK_SQUALL_COMBAT = 13482`, `NpcID.WGS_SUROK = 13548`, `NpcID.WGS_SUROK_TRANSITION = 3205`; post-fight unconscious body: `NpcID.WGS_SUROK_UNCONSCIOUS = 13551`.
  - Summoned Warriors: `NpcID.DARK_SQUALL_AGILE_MINION = 13483` (Bind/Snare/Entangle), `NpcID.DARK_SQUALL_STRONG_MINION = 13484` (Weaken/Enfeeble).
  - Raised Elemental Surge Orbs (cast opposite element): `NpcID.EARTH_SURGE_RAISED = 13505` (-> Air), `WATER_SURGE_RAISED = 13506` (-> Fire), `FIRE_SURGE_RAISED = 13507` (-> Water), `WIND_SURGE_RAISED = 13508` (-> Earth).
  - Lit Explosive: `ItemID.WGS_BOMB = 29573` (Telegrab on ground -> Alchemise in inventory before detonation).
  - Required Dark Squall Robes: `ItemID.WGS_DARK_SQUALL_HOOD = 29566`, `WGS_DARK_SQUALL_ROBE_TOP = 29568`, `WGS_DARK_SQUALL_ROBE_BOTTOM = 29570`; Post-fight Teleorb: `WGS_LUCIEN_TELEORB = 29535` (`WGS_COM_TELE_ORB = 29536`, `WGS_COM_TELE_ORB_2 = 29537`).
- **Boss 2 — Balance Elemental (750 HP)**:
  - Boss NPC IDs: `NpcID.WGS_BALANCE_ELEMENTAL = 13528`, dying `NpcID.WGS_BALANCE_ELEMENTAL_DYING = 13529`.
  - Read head colour via stance transitions/idle/walk/attack animations & spotanims (`WATER` = Blue -> `Protect from Magic`, `FIRE` = Orange -> `Protect from Missiles`, `AIR` = White -> `Protect from Melee`); ignore visual attack animations since melee looks like a projectile.
  - Decode boss overhead prayers via `NPC.getOverheadSpriteIds()` (handling both combined `HeadIcon` ordinals like `RANGE_MAGE` and multi-entry arrays) to prompt the remaining unprayed style (`CRUSH` / `HEAVY RANGED` / `MAGIC`).
- **Boss 3 — Tormented Demons**:
  - NPC IDs: `TORMENTED_DEMON_1 = 13599`, `TORMENTED_DEMON_2 = 13600`, `TORMENTED_DEMON_QUEST_1 = 13601`, `TORMENTED_DEMON_QUEST_2 = 13602`.
  - Attack Animations (`AnimationID`) & Projectiles (`SpotanimID`): Magic (`LUC2_UNDEAD_DEMON_FIREY_BALLS = 11388`, proj `2853`), Ranged (`LUC2_UNDEAD_DEMON_SPARE_RIBS = 11389`, proj `2857`), Melee (`LUC2_UNDEAD_DEMON_MELEE = 11392`), Death (`LUC2_UNDEAD_DEMON_DEATH = 11394`).
  - Fire Bomb / Shield / Defenceless: `AnimationID.LUC2_UNDEAD_DEMON_EXPLOSION_FIRE = 11387`, `SpotanimID.LUC2_UNDEAD_DEMON_FIREBALL_LARGE_PROJ = 2855`, impacts `2846`/`2856`, shield down `2849`, shield restore `2850`/`4032`, flames extinguished (100% accuracy) `LUC2_UNDEAD_DEMON_SHIELD_DEPLETE_SPOT = 4033`; Stone of Jas quest boost: `VarbitID.WGS_STONE_OF_JAS_BOOST = 10934`.
  - Post-Quest Temple Farming IDs: Regions `16196, 16197, 16452, 16453`; Multi-combat counter varbit `VarbitID.TD_MULTIWAY_INDICATOR = 10960` (`1` = Single, `2` = Double, `3` = Triple); Uniques `ItemID.TORMENTED_SYNAPSE = 29580`, `ItemID.BONE_CLAW = 29574` (drop), `ItemID.BONE_CLAWS = 29577` (combined); Temple scroll `ItemID.TELEPORTSCROLL_GUTHIXIAN_TEMPLE = 29684`; Smouldering drops `SMOULDERING_HEART = 29583`, `SMOULDERING_PILE_OF_FLESH = 29585`, `SMOULDERING_GLAND = 29587`.
  - Hybrid Gear IDs & Gotchas: Eclipse Moon armour (`ECLIPSE_MOON_CHESTPLATE = 29004`, `ECLIPSE_MOON_TASSETS = 29007`, `_DEGRADED` = `29031`/`29033`) is hybrid Melee/Ranged armor used for Melee switches with `ARCLIGHT = 19675`, `TZHAAR_CAPE_FIRE = 6570`, `INFERNAL_DEFENDER = 22322` (whereas `ECLIPSE_ATLATL` is the Ranged weapon); Crystal armour uses `CRYSTAL_CHESTPLATE*` / `CRYSTAL_PLATELEGS*` (not `CRYSTAL_BODY` / `CRYSTAL_LEGS`, including clan recolors `HEFIN`, `ITHELL`, `IORWERTH`, `TRAHAEARN`, `CADARN`, `CRWYS`, `AMLODD`) paired with `BOW_OF_FAERDHINEN*` and `AVAS_ASSEMBLER*`. Always reject `*_BROKEN` / `*_INACTIVE*` IDs.

---

## 14. The Blood Moon Rises (MYQ6)

- **Quest Varbits & Supplies (`VarbitID` / `ItemID`)**:
  - Quest varbit `VarbitID.MYQ6 = 15464`; Sotfa Forest instance `VarbitID.IN_SOTFA_FOREST_INSTANCE = 15604`; Sangvesti pursuit `VarbitID.SANGVESTI_BEING_PURSUED = 15603`.
  - Vampyrium-only supplies: `VAMPYRIUM_CONGEALED_BLOOD = 33819` (full HP + Prayer), `VAMPYRIUM_SLIMY_POTION_1..4 = 33811..33814` (brew draining offensive stats by 1), `VAMPYRIUM_CHUNKY_POTION_1..4 = 33807..33810`, `VAMPYRIUM_FROTHY_POTION_1..4 = 33815..33818`, `HALLOWED_FLAIL = 33718`, `BLISTERWOOD_STAKE = 33716` (need at least 5 in inventory during Palace Hall Defence), `SOTFA_FOREST_TICK = 33793`.
- **Early Quest Fights & Castle Drakan / Sangvesti**:
  - Defending Ivan: `MYQ6_IVAN_DEFENCE = 15861`, `MYQ6_DEFENDING_IVAN_BLOODVELD = 16143` (explodes on Ivan for 25-30), `MYQ6_DEFENDING_IVAN_VYREWATCH_ELITE_1..4 = 16144..16147` (blood-spell Sentinels).
  - Daeyalt Refinery: `MYQ6_VYREWATCH_ELITE = 16136`, `_2 = 16137`, blood orb `ObjectID1.MYQ5_VANSTROM_ORB = 38015` (stay 2+ tiles away; lure Vyres into orb).
  - Venators (`CASTLE_DRAKAN_VENATOR.._5 = 16213..16217`): screech `AnimationID.NPC_VENATOR_SPECIAL01 = 14050` / `SpotanimID.VFX_VENATOR_ROAR_01 = 3850` punishes active overhead prayers; paired `CASTLE_DRAKAN_CROW = 16226` enrages and pierces prayer if one crow is killed before the other.
- **Sotfa Forest & Drakan's Siege**:
  - Ancient feral vyres (`SOTFA_FOREST_ANCIENT_FERAL_VYRE_1..4 = 16229..16232`) swap places (`SpotanimID.MYQ6_FERAL_VYRE_SPOTANIM = 3954`) and heal; switch targets back to the healing vyre.
  - Maxilla beasts (`SOTFA_FOREST_MAXILLA_BEAST = 16233`): hear running within 9 tiles, walking within 2 tiles, and knock down at 1 tile regardless of Run (`VarPlayerID.OPTION_RUN = 173`).
  - Blood serpents (`SOTFA_FOREST_BLOOD_SERPENT = 16238`): must be wrangled from directly behind (front deals 5 poison damage).
  - Bridge Defence (`MYQ6_BRIDGE_DEFENCE_PORTAL = 16251`, `ItemID.MYQ6_BALLISTA = 33800`); Palace Hall (`MYQ6_ENTRY_HALL_DEFENCE_ARANEI_INJURED_1..6 = 16262..16267`, `ObjectID1.MYQ6_ENTRY_HALL_PILLAR_DAMAGED = 62155`, `WINDOW_DAMAGED = 62158`).
- **Another Night at the Theatre (NORMAL DEATH RULES)**:
  - `MYQ6_THEATRE_NYLOCAS_MELEE/RANGED/MAGIC` (`15976..15981`), `MYQ6_MAIDEN_100..30` (`15987..15990`), healer `MYQ6_MAIDEN_ELEMENTAL = 15993`, blood pool `ObjectID1.MYQ6_MAIDEN_BLOOD = 62171`, `MYQ6_NYLOCAS_BOSS_MELEE/MAGIC/RANGED` (`15983..15985`).
- **Wyrd (Safalaan, `NpcID.SAFALAAN_WYRD = 16212`, size 3x3)**:
  - Repeats `2 punches -> screech -> 2 punches -> screech -> double slam`, swapping screeches for Bloody Screech below ~60% HP.
  - Watch the arms of the second punch set (`NPC_WYRD01_PUNCH_RIGHT = 14018`, `PUNCH_LEFT = 14019`) and dodge **exactly 1 tile** to the opposite side after the second screech (`NPC_WYRD01_TANTRUM01..02 = 14021..14022`).
  - Turn overhead prayers **OFF** during normal screeches (`14023..14025`, `SpotanimID.VFX_WYRD_ROAR_01 = 3863`) and Bloody Screech (`SpotanimID.VFX_WYRD_MAGIC_SHIELD_01 = 3862`, blood pools `ObjectID1.SAFALAAN_BLOOD_RAIN = 61318`, `NpcID.SAFALAAN_BLOOD_RAIN = 16207`, `VFX_WYRD_BLOOD_POOL_SPAWN_01..BURST_01 = 3856..3859`, lightning `3861` / `3866`). Keep prayers off until all pools and the blue lightning dome clear.
- **Lowerniel Drakan (`MYQ6_LOWERNIEL_COMBAT_1..3 = 16211..16209`, `MYQ6_LOWERNIEL_FINAL_COMBAT = 16204`)**:
  - Round 1 stops at 85% HP, Round 2 at 58% HP, Round 3 at 30% HP, Round 4 is 3,000 -> 0 HP.
  - Dodge cue sparkles (`SpotanimID.DR_DODGE_VISUALS.._6 = 3834..3840`) disappear below 2,900 HP.
  - **Telegraph vs Execution Spotanim Split & Spin Ring Merge**: `VFX_DRAKAN_BLOOD_COMBO_*` / `VFX_DRAKAN_BLOOD_COMBO_PARTICLE_*` (`3898..3928`, `3944..3945`) are telegraphs; `VFX_LOWERNIEL_DRAKAN_COMBO_LEFT_JAB / RIGHT_JAB / SPIN` (`3935..3940`) are execution frames (never put execution IDs in telegraph sets). Deduplicate same-side telegraphs within `<= 8` cycles using `ActorSpotAnim.getStartCycle()`, and merge opposite-side (`LEFT` + `RIGHT`) telegraphs arriving within `<= 5` cycles BEFORE any `size >= 4` cap check because the `SPIN_SLAM` 360-degree blood ring spawns both side spotanims simultaneously on the same cycle.
  - **Packet-Batch Single-Pop & L/R Column Side Convention**: `onAnimationChanged` fires before `onGameTick` on the same server tick while `totalTicks` is still `T - 1`, so guard `advanceDrakanComboStep()` with a batch boolean reset at the very end of `onGameTick()` and deduplicate execution spotanims by `(id, startCycle)` so lingering `EXEC` graphics cannot pop an extra step on `T` or `T + 1`. Jagex's `LEFT` combo strikes the boss's right edge (`drakanRightEdge`, player's left), making `drakanLeftEdge` safe (`RIGHT` strikes `drakanLeftEdge`, making `drakanRightEdge` safe). Safe click tiles sit `1` tile back behind the player on the safe column (`straight back` or `diagonal back`). For `SPIN_SLAM`, stay adjacent (`1` tile from Drakan's front edge); stepping back moves into the shockwave. Cleaves also show red underglow (`VFX_DRAKAN_UNDERGLOW`), so guard `READY_CLICK_NOW` with a non-empty telegraph queue; `FRONT_BACK_STAB` hits an exact 2x3 strip in front and behind Drakan. After a slam (`NPC_LOWERNIEL_DRAKAN_COMBO_SPIN01 = 14325`), side lunges alternate (`left <-> right`).
  - Phase 2 (<2100 HP): 19-wave fixed Blood Wave pattern (`DRAKAN_BLOOD_WAVE = 16205`: `L, R, T, L, R, L, T, Pincer, L, R, T, L, R, L, T, Pincer, L, T, R`), run straight through waves, then pray `Protect from Magic` on 4 Blood Bolts (`VFX_BLOOD_BOLT_* = 3867..3880`) and woven single Blood Magic projectiles. Wait: deduplicate `VFX_BLOOD_BOLT_SPAWN_*` on Drakan by `(id, startCycle)`, track live `Projectile` objects only while `getRemainingCycles() > 0`, handle `VFX_BLOOD_MAGIC_BOLT_IMPACT01 = 3881` on `client.getLocalPlayer()` BEFORE checking `actor instanceof NPC` in `onGraphicChanged`, snap back to `Protect from Melee` immediately via `handleAutoPrayers()` when `HitsplatApplied` (`isMine()`), `3881` impact, or `remainingCycles <= 0` resolves the last airborne bolt (guarded per packet batch so same-tick stray hitsplats or double-resolution in multi-bolt volleys cannot drop prayer early).
  - Phase 3 (<900 HP): `LOWERNIEL_DRAKAN_AFTERIMAGE_HOLDER = 16208` appears 3 times rotating 90 deg; move 2-5 tiles toward the first spawn direction. Lightning shadows (`GARGBOSS_DEBRIS_SHADOW_*_DARK = 3996..4003`) and blood pools (`SAFALAAN_BLOOD_RAIN = 16207`) disable overhead prayers.

---

## 15. Maggot King, Aranei Scout Rescue & Sangvesti Bank Chest

- **Pre-Fight Step 1 — Aranei Scout Rescue (Quick Travel Unlock)**:
  - Route: `Drakan's medallion` (`ItemID.DRAKANS_MEDALLION = 22400`) -> Castle Drakan (`(3166, 7711)`, Region `12664`) -> Vampyrium Portal (`ObjectID1.MYQ6_VAMPYRIUM_PORTAL = 61214`, `MYQ6_VAMPYRIUM_PORTAL_VIS = 61216`, `(3161, 7711)`) -> Vampyrium (`VarbitID.IN_VAMPYRIUM = 15482`, arrival `(2534, 7843)`, Region `10106`) -> Rockslide shortcut (`ObjectID1.VOROS_ROCKSLIDE02_SHORTCUT_DOWN = 60920` 78 Agil / `VOROS_ROCKSLIDE02_SHORTCUT_UP_OP = 60922` 61 Agil) -> SE of Sangvesti `(2658, 7792)` (Region `10617`).
  - Rescue NPCs: `NpcID.VAMPYRIUM_ARANEI_FOREST_GUIDE_BULLY = 15755` attacked by 3x `NpcID.CASTLE_DRAKAN_SANGUIDAE_ARANEI_BULLY = 15756` (10 HP, typeless ramp damage 1..10, cannot pray, 40% Fire weakness). Kill all 3 then talk to the scout again.
  - Varbits: `VarbitID.VAMPYRIUM_TRAVERSAL_ARANEI_SAVED = 15446`, `VAMPYRIUM_TRAVERSAL_ARANEI_SAVED_TALKED_AFTER = 15447`.
  - Quick Travel Scouts: West `NpcID.VAMPYRIUM_ARANEI_FOREST_GUIDE_WEST = 15752` (`_MULTI_WEST = 15751`, `(2577, 7818)`, option `Follow` -> east entrance); East `NpcID.VAMPYRIUM_ARANEI_FOREST_GUIDE_EAST = 15754` (`_MULTI_EAST = 15753`, `(2655, 7817)`, options `Sangvesti` / `Morytania`).
  - Optional 73-Agil Pillar Shortcut Rubble: `ObjectID1.VAMPYRIUM_STEPPING_STONE_NOCLEARED = 61120` -> `VAMPYRIUM_STEPPING_STONE_HASCLEARED = 61121`, `VAMPYRIUM_STEPPING_STONE_SHORTCUT_PILLAR_OP = 61117`, `VarbitID.VAMPYRIUM_TRAVERSAL_ROCK_MINED = 15445` at `(2572, 7794)`.
- **Pre-Fight Step 2 — Sangvesti Bank Chest**:
  - Location `(2576, 7833)` (Region `10362`), 70 Construction (boostable: Crystal saw `ItemID.EYEGLO_CRYSTAL_SAW = 9625` +3, Spicy stew +5). Materials: 1x Magic stone (`ItemID.POH_MAGIC_CRYSTAL = 8788`, untradeable), 2x Cupronickel bar (`ItemID.CUPRONICKEL_BAR = 32892`), 2x Adamantite bar (`ItemID.ADAMANTITE_BAR = 2361`), 4x Ironwood plank (`ItemID.PLANK_IRONWOOD = 31435`), Hammer (`ItemID.HAMMER = 2347`), Saw (`ItemID.POH_SAW = 8794` / `9625`).
  - Objects (`ObjectID1`): multiloc `AMENITY_BANKCHEST_SANGVESTI = 62185`, unbuilt `AMENITY_BANKCHEST_SANGVESTI_UNBUILT = 62186` (`Build`), built `AMENITY_BANKCHEST_SANGVESTI_BUILT = 62187` (`Bank`). Varbit: `VarbitID.AMENITY_BANKCHEST_SANGVESTI = 15621`. Nearby altar: `ObjectID1.ALTAR_DRAKAN01_CHAPEL01_USABLE = 61446` (`(2580, 7848)`).
- **Lair Access & Boss Fight**:
  - Bush shortcuts (`ObjectID1.BUSH_SHORTCUT = 40787`, 64 Agil): use **Northern** `(2667, 7837)` (closest to lair); skip Southern `(2657, 7816)` (passes Ancient feral vyre).
  - Lair entrance `(2678, 7851)` (Region `10618`): `ObjectID1.DARKWOOD_TREE_DOORWAY01 = 61047`, `_4X3 = 61048`, `_EXIT = 61049`, `_ESCAPE = 61050`; Scoreboard `ObjectID1.SCOREBOARD_MAGGGOT01_DEFAULT01 = 61105` (note triple-`G`); Template Region `11645` (instanced).
  - Boss NPCs (`NpcID`): `MAGGOT_KING = 15742` (5x5, 1,500 HP, starts every kill with Ranged), `MAGGOT_KING_CORPSE = 15741` (`Open-stomach` / `Take-eggs`, 9-tick respawn after looting), `UR_MAGGOT_LARVAE = 15743` (30 HP, airborne `AnimationID.UR_MAGGOT_LARVAE_FLY = 13914` 1-hit by standard bow with zero cooldown), `MAGGOT_KING_PET = 15740`.
  - Animations (`AnimationID`): Ranged `MAGGOT_KING_RANGEATTACK = 13933`, Magic `MAGGOT_KING_MAGEATTACK = 13934`, Melee slam `MAGGOT_KING_MELEEATTACK = 13925`, Screech `MAGGOT_KING_SCREECH = 13922` / `VFX_MAGGOT_KING_SCREECH_01 = 13923` / `VFX_MAGGOT_KING_SCREECH_02 = 13924`, Walk forward melee `NPC_MAGGOT_KING_WALK_FORWARD_MELEE_01 = 13928`, Walk backward melee `NPC_MAGGOT_KING_WALK_BACKWARD_MELEE_01 = 13930`, Death `NPC_MAGGOT_KING_DEATH_01..03 = 13936..13938`.
  - Spotanims (`SpotanimID`): Ranged green bile proj `MAGGOT_KING_POISON_PROJECTILE = 1792` and Magic yellow bile spit proj `VFX_DOOM_BOSS_BLOOD_PROJECTILE = 3445` (both spawn at `T+2` of `13933`/`13934` with `remainingCycles = 15`, 1 targeted + 3 splash droplets); Screech `VFX_MAGGOT_KING_SCREECH_01 = 3793` (`T+0..T+2/3`) / `_02 = 3794` (`T+3..T+5/6`); Death `VFX_MAGGOT_KING_DEATH_01 = 3795`; Carrion big/small proj `MAGGOT_KING_BLOOD_PROJECTILE_BIG = 3796` / `_SMALL = 3797`; Carrion ground `MAGGOT_KING_BLOOD_GROUND_HIT = 3798`, `MAGGOT_KING_GROUND_DESPAWN = 3799` (ground despawn), `MAGGOT_KING_BLOOD_GROUND_IDLE = 3800`, `MAGGOT_KING_BLOOD_GROUND_DESPAWN = 3801`. Reused VFX Spotanims: `GARGBOSS_DEBRIS_SHADOW_120 = 1447` (big carrion shadow), `GARGBOSS_DEBRIS_SHADOW_60_DARK = 3998` / `_90_DARK = 3999` (splatter/bile shadows), `ZEBAK_ROAR_WAVE_DUST_SHORT = 2953` (melee slam dust), `MUSPAH_RANGE_IMPACT = 2293` (player impact).
  - Arena Objects (`ObjectID1`): Poisonous bile `MAGGOT_KING_POISONOUS_BILE = 33423` (inflicts `HitsplatID.POISON = 65`), Sticky bile `MAGGOT_KING_STICKY_BILE = 33424` (inflicts `HitsplatID.DISEASE = 4`), Carrion `MAGGOT_KING_BLOOD = 33425`, Head clickbox `MAGGOT_KING_HEAD_CLICKBOX = 33426`.
  - Sounds (`SoundEffectID`): Screech `MYQ6_MAGGOT_KING_SCREECH_01 = 11838` / `_CHARGE_01 = 11839`, Ranged `MYQ6_MAGGOT_KING_RANGED_ATTACK_01 = 11835` / `_02 = 11836`, Magic `MYQ6_MAGGOT_KING_MAGIC_ATTACK_02 = 11821`, Melee `MYQ6_MAGGOT_KING_MELEE_ATTACK_* = 11823..11834`, Larva spawn `MYQ6_MAGGOT_KING_UR_MAGGOT_LARVAE_SPAWN_01 = 11845`.
  - Varbits / VarPs: `VarbitID.MAGGOT_KING_ENTERED = 15449`, `VarbitID.MAGGOT_KING_REDUCED_DEATH_FEE_KILLS = 15626`, `VarbitID.ZAROSIAN_MEDAL_PRAYER_TIMER = 15438`, `VarPlayerID.POISON = 102`, `VarPlayerID.TOTAL_MAGGOT_KING_KILLS = 5614`, `VarPlayerID.MAGGOT_KING_ATTEMPTS = 5665`.
  - Key Drops & Protection Items (`ItemID`): `STYMPHIKE_TARTARE = 33628`, `DULL_ZAROSIAN_MEDAL = 33627`, `SERPENTINE_HELM = 12929` (charged `12931`, cyan `13197`, red `13199`), `ANTIVENOM_4 = 12913` / `ANTIVENOM_3 = 12915` (Anti-venom+; underscore separates `+` from regular `ANTIVENOM4 = 12905`), `JEWL_BRACELET_OF_INNOCULATION = 11088`, `TARNISHED_SPEAR = 33679` (looted via `Open-stomach` on `MAGGOT_KING_CORPSE = 15741`), `ELDER_VENATOR_FANG = 33634`, `CRIMSON_KISTEN = 33631`, `NECKLACE_OF_RUPTURE = 33639`, `OBLIGATOR = 34715`, `ASCENSION_CROSSBOWS = 34681`.
  - Encounter quirks:
    - **Screech Pray-OFF (`<= 20%` HP correction)**: **ALL** screeches punish active overhead prayers with recoil, including `<= 20%` HP (do not rely on stale Wiki claims that `<= 20%` HP skips Pray-OFF; Run #3 took lethal recoil, Run #4 prayed off on all 14/14 screeches including 3 at `<= 20%` HP with 0 recoil). The first `<= 20%` HP screech also spawns 4x larvae. Screech spotanims (`3793` `T+0..T+2/3` -> `3794` `T+3..T+5/6`) last `6t` (`9/13`) or `7t` (`4/13`).
    - **Landed Larvae Healing**: Landed `UR_MAGGOT_LARVAE` (`15743`, level-65) passively heal Maggot King (level-741) via `HitsplatID.HEAL` (`6`), and standing on a landed larva deals 2–5 typeless dmg/tick while healing the boss 1:1.
    - **Melee Slam, Stance Transitions & Death Timing**: Melee slam (`MAGGOT_KING_MELEEATTACK = 13925`) snapshots the player tile on `T+1` and applies the hitsplat on `T+2` (stepping out of the 3x4 zone on `T+2` still takes damage if inside on `T+1`; outside on `T+1` takes 0 damage). Packet-batch quirk: `onAnimationChanged` runs before `onGameTick` increments `totalTicks`, so slam anchor ticks must account for pre-tick delivery; death anim `13936` + spotanim `3795` runs 8 ticks before `MAGGOT_KING_CORPSE` (`15741`) spawns. Stance transitions shift the boss Y coordinate (`15655 <-> 15654 <-> 15653`) at `T+3..T+4` of `MAGGOT_KING_SCREECH = 13922` without emitting `NPC_MAGGOT_KING_WALK_FORWARD_MELEE_01` (`13928`) or `NPC_MAGGOT_KING_WALK_BACKWARD_MELEE_01` (`13930`). Distanced styles alternate strictly `RANGED <-> MAGIC` across cycles even with intervening melee cycles.
    - **Poison / Anti-Venom Quirk**: Sanfew serum sets `VarPlayerID.POISON = -20` (plain antipoison, decays 1 per 30t / 18s), which does **not** prevent poisonous bile (`33423`) venom/drain (`> -38`). `Anti-venom+` sets `VarPlayerID.POISON = -50` (12 steps above `-38` expiry, decaying 1 per 30t / 18s); stepping on poisonous bile (`33423`) drains `VarPlayerID.POISON` by `+1..+5` immediately (not reflected in RuneLite's vanilla buff timer). Extended anti-venom+ `VarPlayerID.POISON` range is still pending capture.
    - **Death Helper**: Aranei at Castle Drakan portal (`NpcID.VAMPYRIUM_ARANEI_DEATH_HELPER_1OP = 15749` / `_3OP = 15750`) moves gravestone for 50k gp.
