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

## 16. Mad Angel (Wyrmscraig / Ardeaglais)

- **Regions & Coords**:
  - **Ardeaglais Cathedral**: Region `10018` (`~2532, 2215, 0`).
  - **Auchrie Bank Chest**: Region `10275` (`2587, 2260, 0`).
- **NPCs (`net.runelite.api.gameval.NpcID`)**:
  - Boss (post-quest): `MAD_ANGEL = 16305`, `MAD_ANGEL_INITIAL = 16306`, `MAD_ANGEL_ANIM = 16307`, `MAD_ANGEL_DEAD = 16308`.
  - Boss (quest): `MAD_ANGEL_QUEST = 16309`, `MAD_ANGEL_INITIAL_QUEST = 16310`, `MAD_ANGEL_ANIM_QUEST = 16311`, `MAD_ANGEL_DEAD_QUEST = 16312`.
  - Cathedral / Pet: `MAD_ANGEL_CATHEDRAL = 16313`, `MAD_ANGEL_CATHEDRAL_VIS = 16314`, `MAD_ANGEL_CATHEDRAL_VIS_QUEST = 16315`, `MAD_ANGEL_PET = 16317`, `POH_MAD_ANGEL_PET = 16334`.
- **Animations (`AnimationID`)**:
  - Idle / Spawn / Death: `NPC_MAD_ANGEL_INACTIVE = 1991`, `NPC_MAD_ANGEL_SPAWN = 3321`, `VFX_MAD_ANGEL_SPAWN = 4587`, `NPC_MAD_ANGEL_IDLE = 4588`, `NPC_MAD_ANGEL_ATTACK_DEATH = 14448`.
  - Attacks: `NPC_MAD_ANGEL_ATTACK_MELEE = 4589`, `NPC_MAD_ANGEL_ATTACK_SMITE = 4590`, `VFX_MAD_ANGEL_ATTACK_SMITE = 8542`, `NPC_MAD_ANGEL_ATTACK_SMITE_ENRAGED = 8543`, `VFX_MAD_ANGEL_ATTACK_SMITE_ENRAGED = 8544`, `NPC_MAD_ANGEL_ATTACK_BOMB_THROW = 14443`.
  - Sweeps (normal): Right `NPC_MAD_ANGEL_ATTACK_SWEEP_RIGHT_01 = 14429`, `_02 = 14430`, `_RIGHT_LEFT = 14431`, `_RESET = 14432`; Left `NPC_MAD_ANGEL_ATTACK_SWEEP_LEFT_01 = 14433`, `_02 = 14434`, `_LEFT_RIGHT = 14435`, `_RESET = 14436`.
  - Sweeps (enraged): Right `NPC_MAD_ANGEL_ATTACK_SWEEP_RIGHT_ENRAGED_01 = 14437`, `_02 = 14438`, `_RIGHT_LEFT_ENRAGED = 14439`; Left `NPC_MAD_ANGEL_ATTACK_SWEEP_LEFT_ENRAGED_01 = 14440`, `_02 = 14441`, `_LEFT_RIGHT_ENRAGED = 14442`.
- **Spotanims (`SpotanimID`) & Sound Effects (`SoundEffectID`)**:
  - Spotanims: `VFX_MAD_ANGEL_SPAWN = 4010`, `VFX_MAD_ANGEL_ATTACK_SMITE = 4011`, `VFX_MAD_ANGEL_ATTACK_SMITE_ENRAGED = 4012`, `VFX_MAD_ANGEL_ATTACK_SMITE_IMPACT = 4013`, `VFX_MAD_ANGEL_ATTACK_BOMB_THROW = 4014`, `VFX_MAD_ANGEL_ATTACK_BOMB_THROW_PROJECTILE = 4015`, `VFX_MAD_ANGEL_ATTACK_BOMB_THROW_IMPACT_01 = 4016`, `_IMPACT_02 = 4017`.
  - Sound Effects: `FFG_MAD_ANGEL_BOMB_CHARGE_01 = 12053`, `_IMPACT_01 = 12054`, `_IMPACT_02 = 12055`, `_REBOUND_01 = 12056`, `FFG_MAD_ANGEL_SMITE_CHARGE_01 = 12067`, `FFG_MAD_ANGEL_SMITE_ENRAGED_CHARGE_01 = 12068`, `_02 = 12069`, `FFG_MAD_ANGEL_SMITE_HIT_01 = 12071`.
- **Objects (`ObjectID1`)**:
  - Cathedral entry/doors: `WYRMSCRAIG_CATHEDRAL_PEW_BROKEN_CLIMB = 62250`, `_EXIT = 62251`, `MAD_ANGEL_CATHERDRAL_DOORL = 62368`, `MAD_ANGEL_CATHERDRAL_DOORR = 62369` (Jagex typo: `CATHERDRAL`).
  - Cliff shortcut & Bank chest: `WYRMSCRAIG_CLIFF_SHORTCUT_BLOCKAGE = 62263`, `_VIS = 62264`, `_TOP = 62265`, `_TOP_VIS = 62266`, `_BOTTOM = 62267`; `WYRMSCRAIG_BANK_CHEST_BUILT = 51368`, `_NOTBUILT = 51369`, `AMENITY_BANKCHEST_WYRMSCRAIG = 62390`.
- **Items (`ItemID`), Varbits, VarPlayers & Sprites**:
  - Drops / Scrolls / Pet: `HALLOWFELL = 34027`, `JAR_OF_LIGHT = 34030`, `SUNSTONE_CRYSTAL = 34032`, `TELEPORTSCROLL_ARDEAGLAIS = 34033`, `MADANGELPET = 34042`.
  - Auchrie Bank Chest (48 Construction): 1x `SUNSTONE_CRYSTAL = 34032`, 2x `LEAD_BAR = 32889`, 32x `NAILS_MITHRIL = 4822`, 8x `PLANK_MAHOGANY = 8782`, hammer, and saw.
  - Spec / Utility weapons: `ARKAN_BLADE = 30955` (30% spec / 300 `SA_ENERGY`), `BONE_CLAWS = 29577` (Burning claws), `ANCIENT_GOBLIN_MACE = 11061` (Ancient mace).
  - VarPs / Varbits / Sprites: `VarPlayerID.TOTAL_MAD_ANGEL_KILLS = 5712`, `VarPlayerID.FFG_PRIMARY = 5715`, `VarPlayerID.OPTION_NODEF = 172` (`0` = Auto-Retaliate ON, `1` = OFF), `VarbitID.CA_TOTAL_TASKS_COMPLETED_MAD_ANGEL = 15718`, `WYRMSCRAIG_CLIFF_SHORTCUT = 15720`, `MAD_ANGEL_WARNING_DISMISSED = 15723`, `AMENITY_BANKCHEST_WYRMSCRAIG = 15774`, `SpriteID.IconBoss25x25.MAD_ANGEL = 8359`.
- **Encounter Quirks & Gotchas**:
  - **Enraged Triple Smite (`+4`, `+8`, `+10`)**: `Protect from Magic` must be turned OFF (reset to `Protect from Melee`) between strikes so each strike receives a fresh Magic activation for the parry buff.
  - **Auto-Retaliate vs Blast Bounce**: `VarPlayerID.OPTION_NODEF == 0` means Auto-Retaliate is ON, which drags the player off Blast bounce tiles.
  - **Sweep Wall-Proximity Fallback**: When walls block all 3 outer opposite-side tiles, stepping inside the middle-edge tile of Mad Angel's 3x3 footprint dodges safely and still awards the punish buff.
  - **Naming Traps**: `MAD_ANGEL_CATHERDRAL_DOORL/R` (extra `R` in `CATHERDRAL`), `SpriteID.IconBoss25x25.MAD_ANGEL` (not `IconBoss`), `SoundEffectID.FFG_MAD_ANGEL_SMITE_ENRAGED_CHARGE_01/02` (not `SMITE_CHARGE_ENRAGED_01/02`), `ItemID.BONE_CLAWS` (Burning claws), and `ItemID.ANCIENT_GOBLIN_MACE` (Ancient mace).
  - **Arceuus Spellbook Requirements**: Death Charge (`MagicAction.DEATH_CHARGE`) requires Magic level `80` (not `50`); Superior Thrall uses Earth/Death/Cosmic (`10/5/1`), while Lesser Thrall uses Air/Mind/Cosmic (`10/5/1`).

