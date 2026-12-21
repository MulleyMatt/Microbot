# Game Entities, Object IDs & Domain Gotchas

This reference catalogs verified game object IDs, widget IDs, and gotchas discovered during the development of previous Microbot helper plugins.

---

## 1. Woodcutting & Redwoods (Woodcutting Guild)

- **Platform Navigation**:
  - Upper platform rope ladder (plane 1 down to ground): `ObjectID.WCGUILD_REDWOOD_ROPETOP = 28858`.
  - Ground level rope ladder (plane 0 up to platform): `ObjectID.WCGUILD_REDWOOD_ROPEBOTTOM = 28857`.
  - Ground level bank chest: `ObjectID.WCGUILD_BANKCHEST = 28861`.
- **Chop Spots**:
  - Ready chop spots: `ObjectID.REDWOODTREE_L = 29668`, `ObjectID.REDWOODTREE_R = 29670`.
  - Depleted cut spots: `ObjectID.REDWOODTREE_L_CUT = 29669`, `ObjectID.REDWOODTREE_R_CUT = 29671`.
- **Special Attack Energy**:
  - `VarPlayerID.SA_ENERGY` stores energy where `1000 = 100%`.
  - Axes with the "Lumber Up" spec (+3 WC boost): `DRAGON_AXE`, `DRAGON_AXE_2H`, `CRYSTAL_AXE`, `CRYSTAL_AXE_2H`, `INFERNAL_AXE`, `_3A_AXE`, `TRAIL_GILDED_AXE`.
  - Axe must be equipped in the weapon slot to execute special attack.

---

## 2. Farming & Herb Patches

- **Teleport Items**:
  - POH House Tabs: `ItemID.POH_TABLET_TELEPORTTOHOUSE` (useful for Hosidius portal and Varlamore nexus/portal).
  - Basalt: `ItemID.STRONGHOLD_TELEPORT_BASALT`, `ItemID.WEISS_TELEPORT_BASALT`.
  - Tablets: `ItemID.LUNAR_TABLET_CATHERBY_TELEPORT`, `ItemID.POH_TABLET_ARDOUGNETELEPORT`, `ItemID.POH_TABLET_FALADORTELEPORT`, `ItemID.POH_TABLET_CAMELOTTELEPORT`.
- **Tools**:
  - `ItemID.MAGIC_SECATEURS` (or regular secateurs), `ItemID.SPADE`, `ItemID.DIBBER`, `ItemID.BUCKET_ULTRACOMPOST`, `ItemID.BOTTOMLESS_COMPOST_BUCKET`.

---

## 3. Chat Filtering via CS2 & Logback

- **ScriptCallbackEvent `"chatFilterCheck"`**:
  - Stack state:
    - `intStack[intStackSize - 3]`: Display flag (1 = show, 0 = hide).
    - `intStack[intStackSize - 2]`: `ChatMessageType` ordinal.
    - `intStack[intStackSize - 1]`: Unique `MessageNode` ID.
    - `objectStack[objectStackSize - 1]`: Message string.
  - Set `intStack[intStackSize - 3] = 0;` to hide.
- **Immediate Chat Refresh**:
  - Call `clientThread.invokeLater(client::refreshChat)` when filter settings change.
- **Logback Appender Filter**:
  - Pair CS2 filter with `GameChatAppender.addCustomFilter(Predicate<ILoggingEvent>)` to prevent blocked engine messages from filling the 100-message chat history ring buffer.

---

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

## 5. Mage Training Arena (MTA) & Lumbridge Hard Diary

- **Regions & Portals**:
  - Surface Lobby / Shop Region: `13363` (`x=3353..3374, y=3296..3325`; Plane 0 = Lobby portals, Plane 1 = Rewards Guardian `NpcID.MAGICTRAINING_GUARD_REWARDS = 5984`; also detectable via `InterfaceID.MAGICTRAINING_MAIN` / `InterfaceID.MAGICTRAINING_SHOP` widgets).
  - Underground Rooms Regions: `13462` (Plane 0 = Enchanting, Plane 1 = Graveyard, Plane 2 = Alchemy) and `13463` (Telekinetic Theatre).
  - Room Portals: `MAGICTRAINING_TELEDOOR = 23673`, `MAGICTRAINING_ENCHANTDOOR = 23674`, `MAGICTRAINING_ALCHEMDOOR = 23675`, `MAGICTRAINING_GRAVEDOOR = 23676`, `MAGICTRAINING_RETURNDOOR = 23677`.
- **Points & Diary Varbits/VarPlayers**:
  - Bones to Peaches unlocked: `VarbitID.MAGICTRAINING_BONESPEACHES = 1505` (`== 1`).
  - Lumbridge & Draynor Hard Diary "Cast Bones to Peaches in Al Kharid Palace": `(client.getVarpValue(VarPlayerID.LUMB_DRAY_ACHIEVEMENT_DIARY) & (1 << 25)) != 0` inside zone `(3282..3303, 3159..3166, plane 0)`.
  - Room Point Widgets: `InterfaceID.MagictrainingTele.MAGICTRAIN_TELE_PTS`, `MagictrainingAlchem.MAGICTRAIN_ALCHEM_PTS`, `MagictrainingEncha.MAGICTRAIN_ENCHA_PTS`, `MagictrainingGrave.MAGICTRAIN_GRAVE_PTS`, and overview `InterfaceID.MagictrainingMain` (`553`).
- **Room Object & Item IDs**:
  - **Enchanting**: Shape piles `MAGICTRAINING_ENCHAN_SHAPEPILE1..4 = 23694..23697` (Cube, Cylinder, Icosahedron, Pentamid); bonus shape indicated by visible widget among `MagictrainingEncha.MAGICTRAIN_CUBE / CYLINDER / PENTAMID / ICOSAHEDRON`. Dragonstone ground spawn: `ItemID.MAGICTRAINING_DRAGONSTONE = 6903`; Orb deposit hole: `ObjectID.MAGICTRAINING_ENCHA_HOLE = 23698`.
  - **Alchemy**: Cupboards `MAGICTRAINING_ALCHEM_CUPBOARD0..5 = 23678..23689` (clockwise order: Boots -> Kiteshield -> Med Helm -> Emerald -> Longsword -> Empty); Coin Collector: `ObjectID.MAGICTRAINING_COIN_COLLECTOR = 10734`.
  - **Graveyard**: Bone piles `MAGICTRAINING_BONES_PILE1..4 = 10725..10728`; bone items `MAGICTRAINING_BONES1..4 = 6904..6907` (worth 1..4 bananas); Food Chute: `ObjectID.MAGICTRAINING_GRAVE_FOODSHUTE = 10735`; chute remainder varbit: `VarbitID.MAGICTRAINING_ENCH_CONVCOUNT = 1506`.
  - **Telekinetic**: Maze walls `MAGICTRAINING_MINIWALL = 10755`, finish pit `MAGICTRAINING_MINI_STATUE_PITFALL = 23672`, Maze Guardian `NpcID.MAGICTRAINING_GUARD_MAZE_INCOMPLETE = 6777`, `MOVING = 6778`, `COMPLETE = 6779`.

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

## 7. Barbarian Fishing (Otto's Grotto & Mount Quidamortem)

- **Fishing Spot NPC IDs (`net.runelite.api.gameval.NpcID`)**:
  - Otto's Grotto: `NpcID._0_39_54_BRUT_FISHING_SPOT = 1542`.
  - Mount Quidamortem (Chambers of Xeric exterior): `NpcID._0_19_55_BRUT_FISHING_SPOT = 7323`.
- **Rods & Bait (`net.runelite.api.gameval.ItemID`)**:
  - Rods: `ItemID.BRUT_FISHING_ROD`, `ItemID.FISHINGROD_PEARL_BRUT`.
  - Bait: `ItemID.FEATHER`, `ItemID.FISHING_BAIT`, `ItemID.HUNTING_STRIPY_BIRD_FEATHER`, `ItemID.BRUT_FISH_CUTS`, `ItemID.BRUT_ROE`, `ItemID.BRUT_CAVIAR`.
- **Leaping Fish (`ItemID`)**:
  - `ItemID.BRUT_SPAWNING_TROUT`, `ItemID.BRUT_SPAWNING_SALMON`, `ItemID.BRUT_STURGEON`.
- **Fishing Animations (`net.runelite.api.AnimationID`)**:
  - `FISHING_OILY_ROD`, `FISHING_POLE_CAST`, `FISHING_BARBARIAN_ROD`, `FISHING_PEARL_BARBARIAN_ROD`, `FISHING_PEARL_BARBARIAN_ROD_2`.
- **Special Attack Harpoons (`VarPlayerID.SA_ENERGY >= 1000`)**:
  - `DRAGON_HARPOON`, `INFERNAL_HARPOON`, `CRYSTAL_HARPOON`, `TRAILBLAZER_HARPOON`, `TRAILBLAZER_HARPOON_NO_INFERNAL`, `TRAILBLAZER_RELOADED_HARPOON`, `TRAILBLAZER_RELOADED_HARPOON_NO_INFERNAL`.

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

## 10. Desert Treasure II — Vardorvis (Stranglewood Ritual Site)

- **Template Region & Instanced Arena**:
  - Template region `4405` (instanced encounter — always map via `WorldPoint.fromLocalInstance` / `WorldPoint.toLocalInstance`).
  - 11x11 combat arena: `x=1124..1134, y=3413..3423`, center `(1129, 3418, 0)`, Ritual Site entrance zone `x=1118..1142, y=3404..3432, plane=0`.
  - 4 Cardinal Edge safe tiles: `(1124,3418)`, `(1134,3418)`, `(1129,3423)`, `(1129,3413)`.
  - 8 Pillar Axe-Skip tiles: `(1125,3420)`, `(1125,3416)`, `(1127,3422)`, `(1131,3422)`, `(1133,3420)`, `(1133,3416)`, `(1127,3414)`, `(1131,3414)`.
- **Boss & Mechanic NPC IDs (`net.runelite.api.gameval.NpcID`)**:
  - Active combat forms: `VARDORVIS = 12223` (Post-Quest/Awakened), `VARDORVIS_QUEST = 12224`, `DEADMAN_BREACH_VARDORVIS = 13656`.
  - Dormant / cutscene forms: `VARDORVIS_BASE_QUEST = 12425`, `VARDORVIS_BASE_POSTQUEST = 12426`, `VARDORVIS_BASE = 12427`, `VARDORVIS_CUTSCENE = 12228`.
  - Head & Axes: `VARDORVIS_HEAD_TENTACLE = 12226`, `VARDORVIS_BIG_TENTACLE = 12225`, `VARDORVIS_AXE = 12227` (moving), `VARDORVIS_AXE_STATIC = 12229` (spawning).
- **Animations (`net.runelite.api.gameval.AnimationID`)**:
  - `NPC_VARDORVIS_01_IDLE_01 = 10337`, `MELEE_01 = 10340`, `DASH_01 = 10341`, `ENTANGLE_START = 10342`, `DEATH_01 = 10346`, `HEAD_01_SCREAM_01 = 10348`.
  - Strangle QTE clicked/dead blood spore: `UI_VARDORVIS_QTE_SPORT_DEATH01 = 10375`.
- **Spotanims & Projectiles (`net.runelite.api.gameval.SpotanimID`)**:
  - Head Gaze projectiles: `VFX_VARDORVIS_HEAD_PROJECTILE_MAGIC_01 = 2520`, `VFX_VARDORVIS_HEAD_PROJECTILE_RANGED_01 = 2521` (impacts `2551` / `2552`).
  - Head Gaze screams: `VFX_VARDORVIS_01_HEAD_01_SCREAM_MAGIC_01 = 2549`, `VFX_VARDORVIS_01_HEAD_01_SCREAM_RANGED_01 = 2550`.
  - Darting Spikes: `VARDORVIS_SPIKE_IMPALE = 2508`, `VFX_VARDORVIS_SPIKE_SPAWN_02 = 2509`, `VFX_VARDORVIS_SPIKE_WARNING_01 = 2510`, `WARNING_02 = 2511`, `COMBINED = 2512`, `VARDORVIS_SPIKE_SPAWN_SHORT = 2516`, `MED = 2517`, `TALL = 2518`.
- **Strangle QTE Interface (`net.runelite.api.gameval.InterfaceID` / `VarbitID`)**:
  - Group `InterfaceID.VARDORVIS_QTE = 833`, root `VardorvisQte.MAIN` / `UNIVERSE`.
  - 6 blood spore widgets: `VardorvisQte.QTE_MODEL_1..6` (active when non-null, `!isHidden()`, non-empty `getBounds()`, and `getAnimationId() != AnimationID.UI_VARDORVIS_QTE_SPORT_DEATH01`).
  - QTE spore varbits: `VarbitID.VARDORVIS_QTE_1..6` (`15071..15076`).
- **Quest Key, Uniques, Drops & Supplies (`ItemID`)**:
  - `ItemID.DT2_STRANGLEWOOD_KEY = 28389` (dropped on quest kill), Haemostatic dressing `ItemID._4DOSEHAEMOSTATICDRESSING`..`_1DOSEHAEMOSTATICDRESSING`.
  - Rare / unique drops: `ULTOR_VESTIGE = 28285`, `SOULREAPER_AXE_HEAD = 28319`, `CHROMIUM_INGOT = 28276`, `VIRTUS_MASK = 26241`, `VIRTUS_TOP = 26243`, `VIRTUS_LEGS = 26245`, `DT2_AWAKENERS_ORB = 28334`, `VARDORVIS_TABLET = 28330`, `BLOOD_QUARTZ = 28268`, `VARDORVISPET = 28248`.
- **Arceuus Death Charge & Orbs (`InterfaceID` / `VarbitID` / `VarPlayerID`)**:
  - Death Charge spell widget: `InterfaceID.MagicSpellbook.DEATH_CHARGE` (`0x00da_00bc`), varbits `VarbitID.ARCEUUS_DEATH_CHARGE_ACTIVE = 12411`, `ARCEUUS_DEATH_CHARGE_COOLDOWN = 12138` (requires Magic 80, Fire + Blood + Death runes).
  - Run orb: `VarPlayerID.OPTION_RUN = 173`, `InterfaceID.Orbs.RUNBUTTON` (`0x00a0_001c`) / `OrbsNomap.RUNBUTTON`.
  - Special attack orb: `VarPlayerID.SA_ENERGY = 300`, `VarPlayerID.SA_ATTACK = 301`, `InterfaceID.Orbs.SPECBUTTON` (`0x00a0_0024`) / `SPECENERGY_BACKING` (`0x00a0_0023`).

---

## 11. Desert Treasure II — The Leviathan (The Scar)

- **Template Region & Instanced Arena**:
  - Region `8291` (instanced encounter — always map via `WorldPoint.fromLocalInstance` / `WorldPoint.toLocalInstance`).
  - Arena/island zone: `x=2060..2094, y=6356..6387, plane=0`; Quest exit handholds: `(2091, 6380, 0)`.
  - Leviathan occupies a 7x7 pool; standing on the 1-tile Chebyshev perimeter around the pool (including diagonals) triggers an untelegraphed Melee bite (pray `Protect from Melee`).
- **Boss & Mechanic NPC IDs (`net.runelite.api.gameval.NpcID`)**:
  - Active combat forms: `LEVIATHAN = 12214` (Post-Quest 900 HP / Awakened 2700 HP), `LEVIATHAN_QUEST = 12215` (Quest 720 HP).
  - Cutscene / transmog forms: `LEVIATHAN_CUTSCENE = 12219`, `LEVIATHAN_CUTSCENE_FAKE = 12221`, `LEVIATHAN_TRANSMOG = 12591`.
  - Enrage & Awakened mechanics: `LEVIATHAN_BUFF_NPC = 12220` (Abyssal Pathfinder — 5x5 buff aura in Quest/Normal, 7x7 in Awakened), `LEVIATHAN_TORNADO = 12222` (Awakened Tornado spawning at 50% HP).
- **Animations (`net.runelite.api.gameval.AnimationID`)**:
  - Idle / Spawn / Death: `NPC_LEVIATHAN_01_IDLE_01 = 10276`, `IDLE_02 = 10277`, `SPAWN = 10291`, `DEATH = 10293`.
  - Orb volley: `NPC_LEVIATHAN_01_PROJECTILE_START_01 = 10278`, `LOOP_01 = 10279`, `END_01 = 10280`, `SINGLE_01 = 10281`.
  - Shadow Spell Stun: `NPC_LEVIATHAN_01_STUN_01 = 10282`, `NPC_LEVIATHAN_01_STUN_IDLE = 10294` (15 ticks normal/quest, 8 ticks awakened).
  - Melee bite: `NPC_LEVIATHAN_01_MELEE_01 = 10283`, `MELEE_02 = 10284`.
  - Lightning Barrage (360): `NPC_LEVIATHAN_01_360_START = 10285`, `LOOP = 10286`, `END = 10287`.
  - Smoke Blast: `NPC_LEVIATHAN_01_SPIT_START = 10288`, `SPIT_LOOP = 10289`, `EXPLOSION_START = 10290` (10 boulders dropped before blast).
- **Projectiles, Spotanims & Objects (`SpotanimID` / `ObjectID1`)**:
  - Ranged orbs (Green -> `Protect from Missiles`): `VFX_LEVIATHAN_01_PROJECTILE_RANGED_01 = 2487`, `VFX_LEVIATHAN_01_PROJECTILE_RANGED_01_SMALL = 4025` (impact `2490`).
  - Melee orb (Orange -> `Protect from Melee`): `VFX_LEVIATHAN_01_PROJECTILE_MELEE_01 = 2488` (impact `2491`).
  - Magic orbs (Blue -> `Protect from Magic`): `VFX_LEVIATHAN_01_PROJECTILE_MAGIC_01 = 2489`, `VFX_LEVIATHAN_01_PROJECTILE_MAGIC_01_SMALL = 4026` (impact `2492`, `4027`).
  - Falling debris shadows: `GARGBOSS_DEBRIS_SHADOW_60 = 2111`, `60_SMALL = 2299`, `90 = 1446`, `90_SMALL = 2380`, `120 = 1447`, `SPOTANIM_BRAIN_01_FALLING_BREAK_01..02 = 2475..2476`, `STAY_01..04 = 2477..2480`, `DT2_LEVIATHAN_BOMB01 = 2506`.
  - Lightning & Smoke Explosion: `VFX_LEVIATHAN_360_GROUND = 2503`, `VFX_LEVIATHAN_360_LIGHTNING = 2504`, `BEAM_360_ATTACK_VFX_01 = 2493`, `SPOTANIM_LEVIATHAN_EXPLODE = 2494`, `EXPLODE_02 = 2505`, `VFX_LEVIATHAN_EXPLOSION_01..08 = 2495..2502`.
  - Pathfinder spawn & Tornado GFX: `LEVIATHAN_BUFF_SPAWN = 2298`, `LEVIATHAN_TORNADO_SPOTANIM = 2507`.
  - Permanent rubble boulder object: `ObjectID1.LEVIATHAN_RUBBLE = 47590`; Wall handholds: `LEVIATHAN_WALL_CLIMB = 47592`, `LEVIATHAN_WALL_CLIMB_QUEST = 47593`, `LEVIATHAN_WALL_CLIMB_QUEST_EXIT = 47594`.
- **Orb Impact & Stun Gotchas**:
  - Leviathan's orb hits register upon projectile impact (`remainingCycles <= 0` or impact spotanim), so prayers must prioritize the orb with the smallest `remainingCycles` (tie-broken by spawn order).
  - First roar debris orientation predicts the first special attack (East/West debris -> Lightning Barrage; North/South debris -> Smoke Blast); specials alternate afterwards.

---

## 12. Desert Treasure II — Duke Sucellus (Ghorrock Prison Asylum)

- **Template Region & Instanced Arena**:
  - Region `12132` (instanced encounter — always map via `WorldPoint.fromLocalInstance` / `WorldPoint.toLocalInstance`).
  - Asylum bounds: `x=3024..3054, y=6432..6460, plane=0`. Quest medallion gate outside asylum: `(3023, 6425, 0)`.
  - Boss SW corner `(3036, 6452, 0)`, size `7x7`. Melee slam row in front of boss: `x=3036..3042, y=6451, plane=0`.
  - Canonical pillar safe/flinch tiles: West `(3035, 6451, 0)` and East `(3043, 6451, 0)` — standing diagonally here keeps Chebyshev distance `1` (preventing Duke's Magic orb) while shielding both melee slams and Freezing Gaze.
  - Corridor Extremity run-skip tiles: West `x=3030, y=6441,43,45,47,49,51` (safe mushroom spots `(3030,6452)` & `(3031,6452)`); East `x=3048, y=6441,43,45,47,49,51` (safe mushroom spots `(3048,6452)` & `(3047,6452)`).
- **Boss & Mechanic NPC IDs (`net.runelite.api.gameval.NpcID`)**:
  - Post-Quest / Awakened: `DUKE_SUCELLUS_INACTIVE = 12166`, `ASLEEP = 12167`, `AWAKE = 12191` (485 HP / Awakened 1697 HP), `DEAD = 12192`.
  - Quest: `DUKE_SUCELLUS_INACTIVE_QUEST = 12193`, `ASLEEP_QUEST = 12194`, `AWAKE_QUEST = 12195` (330 HP), `DEAD_QUEST = 12196`.
  - Base / Prep / Mechanics: `DUKE_SUCELLUS_BASE = 12202`, `DUKE_SUCELLUS_VAT_FERMENT = 12197`, `DUKE_VENT_SPOTANIM_NPC = 12198`, `DUKE_EXTREMITY_CONE_1..3 = 12199..12201`.
  - **Shared Orb ID Gotcha**: Awakened Duke's Orb of Darkness reuses `NpcID.TOA_HET_ORB = 11708` — guard tracking strictly with `inDukeArena` so ToA Path of Het does not trigger Duke overlays.
- **Prep & Hazard Objects (`ObjectID1`) & Items (`ItemID`)**:
  - Shelves: `DUKE_SUCELLUS_PESTLE_MORTAR = 47560`, `DUKE_SUCELLUS_PICKAXE = 47561`.
  - Salt & Mushrooms: `DUKE_SUCELLUS_SALT = 47522`, `DUKE_SUCELLUS_MUSHROOMS_1 = 47524` (Musca East), `DUKE_SUCELLUS_MUSHROOMS_3 = 47528` (Arder West).
  - Fermentation Vats: `DUKE_SUCELLUS_VAT_CHECK = 47536`, `VAT_NOOP = 47537`, `VAT_COLLECT_1_3 = 47539`.
  - Extremity Eyes (awake): `DT2_DUKE_PRISONDOOR_EYE01_AWAKE..EYE03_AWAKE = 47547..47549`.
  - Prep Items (June 2025 rework — stackable and persist across kills inside the instance): `DUKE_SUCELLUS_MUSHROOM_1 = 28341` / `GROUND = 28342` (Musca), `MUSHROOM_3 = 28345` / `GROUND = 28346` (Arder), `SALT = 28349`, `POTION_1_3 = 28351` (Arder-musca poison), Quest `DT2_DUKE_MEDALLION_KEY = 28430` (Odd key).
- **Animations, Spotanims & Interface (`AnimationID` / `SpotanimID` / `InterfaceID`)**:
  - Boss anims: `NPC_DUKE_SUCELLUS01_WAKE_UP_01 = 10179`, `ATTACK_MELEE_01 = 10176`, `MAGIC_ATTACK_01 = 10177`, `MAGIC_ATTACK_FASTER01 = 10178`, `SIGHT_ATTACK_01 = 10180`, `DEATH_01 = 10181`.
  - Vent NPC anims: active spawn/idle `SPOTANIM_DUKE_VENT_01_SPAWN_01..04 = 10192..10195` & `IDLE_01..04 = 10196..10199`; despawn `10200..10203`.
  - Projectiles & Spotanims: Magic orb `VFX_DUKE_SUCELLUS_ATTACK_MAGIC_PROJECTILE_01 = 2434`, Gas Flare spit `PROJANIM_DUKE_SPIT_01 = 2436`, vent GFX `SPOTANIM_DUKE_VENT_01_SPAWN_01 = 2431` / `IDLE_01 = 2432`, melee slam tiles `2437, 2438, 2440..2443`.
  - Freezing Gaze overlay widget group: `InterfaceID.DUKE_SIGHT = 829` (`DukeSight.DUKE_EYE_MODEL`).

---

## 13. Desert Treasure II — The Whisperer (Lassar Undercity — Sunken Cathedral)

- **Template Region & Instanced Arena**:
  - Template region `10595` (instanced encounter — always map via `WorldPoint.fromLocalInstance` / `WorldPoint.toLocalInstance`).
  - Sunken Cathedral zone: `x=2638..2674, y=6350..6395, plane=0`, center / Odd Figure / Quest Entrails: `(2656, 6369, 0)` / `(2656, 6370, 0)`.
- **Boss & Mechanic NPC IDs (`net.runelite.api.gameval.NpcID`)**:
  - Odd Figure: `WHISPERER_SPAWN = 12203`, `WHISPERER_CUTSCENE = 12213` (size 3).
  - Post-Quest (900 HP, 140 Enrage heal) / Awakened (2700 HP, 250 Enrage heal): `WHISPERER = 12204`, `WHISPERER_MELEE = 12205`.
  - Quest (660 HP, 100 Enrage heal): `WHISPERER_QUEST = 12206`, `WHISPERER_MELEE_QUEST = 12207`.
  - Tentacles: `WHISPERER_TENTACLE = 12208` (size 3; center is `(sw.x + 1, sw.y + 1)`).
  - Screech Floating Columns: `WHISPERER_SCREECH_SAFESPOT_SHADOW = 12209` (Shadow Realm, exposes health ratio), `WHISPERER_SCREECH_SAFESPOT = 12210` (Real World) — both size 2; 2x2 safe zone is directly north `(px..px+1, py+2..py+3)`.
  - Lost Souls: `WHISPERER_SOUL = 12211` (Real World), `WHISPERER_SOUL_VULNERABLE = 12212` (Shadow Realm, chants `"Vita!"`, `"Oratio!"`, `"Sanitas!"`, `"Mors!"`).
- **CRITICAL Corrupted Seed Object ID Gotcha (`net.runelite.api.gameval.ObjectID1`)**:
  - `WHISPERER_SEED_REGULAR_REALM_WEAK = 47575` (`model 49230`, bright lime-green with water ripple) = **LIGHT GREEN (SAFE — STEP ON IT!)** — do NOT be misled by Jagex's internal name `REGULAR_REALM_WEAK`.
  - `WHISPERER_SEED_SHADOW_REALM_WEAK = 47573` (`model 49231`) = **DARK GREEN (DANGER — DO NOT STEP ON!)**.
  - `WHISPERER_SEED_SHADOW_REALM_DANGER = 47574` (`model 49231`) = **REAL WORLD (UNREVEALED)** seed.
  - Other objects: Screech column blockers `WHISPERER_SCREECH_SAFESPOT_FULL = 47576`, `WHISPERER_SCREECH_SAFESPOT = 47577`; Quest Entrails `WHISPERER_MEDALLION_LOC = 47578`, `WHISPERER_MEDALLION_LOC_OP = 49555`; Escape tentacles `WHISPERER_ESCAPE = 47584`, `WHISPERER_ESCAPE_SHADOW = 47585`, `WHISPERER_EXIT = 47586`.
- **Animations (`AnimationID`) & Spotanims (`SpotanimID`)**:
  - Ranged volleys: `NPC_WHISPERER_01_ATTACK_RANGED_01..06 = 10235..10240`, projectile `PROJ_WHISPERER_01_RANGED_01 = 2444`.
  - Magic volleys: `NPC_WHISPERER_01_ATTACK_MAGIC_01..06 = 10241..10246`, projectile `PROJ_WHISPERER_01_MAGIC_01 = 2445`, impact `WHISPERER_MAGIC_IMPACT = 2446`.
  - Specials & Death: Corrupted Seeds `NPC_WHISPERER_01_SUMMON_LEECHES_01 = 10254` / `TELEPORT_SUMMON_LEECHES_01 = 10255`; Screech `NPC_WHISPERER_01_ATTACK_SCREECH_01_START = 10250` / `IDLE = 10251` / `END = 10252`, projectile `WHISPERER_SCREECH_PROJ = 2471`; Soul Siphon `NPC_WHISPERER_01_TELEPORT_SUMMON_SOULS_01_START..ATTACK = 10256..10259`; Death `NPC_WHISPERER_01_DEATH_01 = 10260` / `DEATH_02 = 10261`.
  - Post-special Bind: `WHISPERER_ENTANGLE_TRAVEL = 2467`, impact `WHISPERER_ENTANGLE_IMPACT = 2466`; Egg squash/vanish `NPC_WHISPERER_EGG_SQUASH_NORMAL = 2460` / `SHADOW = 2463`, `VANISH_NORMAL = 2461` / `SHADOW = 2464`.
- **Varbits, Items & Interfaces (`VarbitID` / `ItemID` / `InterfaceID`)**:
  - Sanity: `VarbitID.SANITY = 15064` (0..100%), widget `InterfaceID.Sanity.SANITY_PERCENTAGE = 0x0342_000d`.
  - Realm state: `VarbitID.DT2_LASSAR_IN_SHADOW_REALM = 15162`, `VarbitID.SHADOW_REALM_VISIBILITY = 15152`, `VarbitID.WHISPERER_ALLOWED_TO_SWITCH_REALMS = 15067`.
  - Items: Blackstone fragment `BLACKSTONE_FRAGMENT = 28357`, `BLACKSTONE_FRAGMENT_ACTIVE = 28356`, `BLACKSTONE_FRAGMENT_INITIAL = 28359`; Quest medallion `DT2_MEDALLION_WHISPERER = 28407`.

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

## 15. Ardy Knight Thieving (`ardyknight`)

- **Knight of Ardougne NPC IDs (`net.runelite.api.gameval.NpcID`)**:
  - East Ardougne: `KNIGHT_OF_ARDOUGNE = 3297`, `KNIGHT_OF_ARDOUGNE2 = 3300`, `KNIGHT_OF_ARDOUGNE_F = 11936`.
  - West Ardougne: `KNIGHT_OF_ARDOUGNE_WEST_VIS = 8854`, `KNIGHT_OF_ARDOUGNE_F_WEST_VIS = 11902`.
- **Coin Pouches, Dodgy Necklace & Thieving Gear (`ItemID` / `VarbitID` / `SpotanimID`)**:
  - Coin pouch: `ItemID.PICKPOCKET_COIN_POUCH_KNIGHT = 22531` (`Open-all` is `MenuAction.CC_OP` with `identifier = 2` on `InterfaceID.Inventory.ITEMS`).
  - Pouch capacity varbits: `28` base, `56` with `VarbitID.ARDOUGNE_DIARY_MEDIUM_COMPLETE = 4459`, `84` with `HARD = 4460`, `140` with `ELITE = 4461`.
  - Dodgy necklace: `ItemID.DODGY_NECKLACE = 21143`; equipped slot `EquipmentInventorySlot.AMULET.getSlotIdx()`.
  - Stun graphic: `SpotanimID.STUNNED_THIEVING = 245` (check via `localPlayer.hasSpotAnim(245)`).
  - Rogue outfit (`ItemID`): `ROGUESDEN_HELM = 5554`, `ROGUESDEN_BODY = 5553`, `ROGUESDEN_LEGS = 5555`, `ROGUESDEN_GLOVES = 5556`, `ROGUESDEN_BOOTS = 5557`.
  - Ardougne cloaks / Thieving capes (`ItemID`): `ARDY_CAPE_EASY..ELITE = 13121..13124`, `SKILLCAPE_THIEVING = 9777`, `SKILLCAPE_THIEVING_TRIMMED = 9778`.
- **Shadow Veil (`VarbitID` / `InterfaceID`)**:
  - Requires level `47` Magic, Arceuus spellbook (`VarbitID.SPELLBOOK == Rs2Spellbook.ARCEUUS.getValue()`), and `5` Earth + `5` Fire + `5` Cosmic runes.
  - Active buff varbit: `VarbitID.ARCEUUS_SHADOW_VEIL_ACTIVE = 12414`; 30-second cast cooldown varbit: `VarbitID.ARCEUUS_SHADOW_VEIL_COOLDOWN = 12291`.
  - Spellbook widget: `InterfaceID.MagicSpellbook.SHADOW_VEIL = 0x00da_00b9`.
- **Real-Mouse Hover Tracking Gotcha (`BotEventGuard.isSynthetic()` + `StretchMapper.toCanvas()`)**:
  - Never read `client.getMouseCanvasPosition()` for hover-to-click triggers: synthetic `Microbot.doInvokeQuick` clicks overwrite the client's tracked mouse position. Attach AWT `MouseListener` / `MouseMotionListener` / `FocusListener` directly on `client.getCanvas()`, drop events whenever `BotEventGuard.isSynthetic()` is true, and convert coordinates via `StretchMapper.toCanvas(e.getX(), e.getY())`.

---

## 16. Sailing 1-62 Helper (`sailinghelper`)

- **Boat Slot & Sidepanel Varbits (`net.runelite.api.gameval.VarbitID`)**:
  - Boat fleet slots `1..5`: `SAILING_BOAT_{1..5}_OWNED`, `SAILING_BOAT_{1..5}_TYPE` (`0` = Raft, `1` = Skiff, `2` = Sloop), `SAILING_BOAT_{1..5}_STEERING` (`1` = Iron, `3` = Mithril), `SAILING_BOAT_{1..5}_SAIL` (`1` = Oak & Linen), `SAILING_BOAT_{1..5}_HULL` (`2` = Teak), `SAILING_BOAT_{1..5}_HOTSPOT_5` (`1` = Inoculation Station on Skiff).
  - Boarded / sidepanel state: `SAILING_BOARDED_BOAT = 19136`, `SAILING_BOARDED_BOAT_TYPE = 19137`, `SAILING_SIDEPANEL_BOAT_MOVE_MODE = 19175` (`2` = forward), `SAILING_SIDEPANEL_BOAT_WIND_CHARGES = 19178`, `SAILING_SIDEPANEL_BOAT_MAX_WIND_CHARGES = 11629`, `SAILING_SIDEPANEL_BOAT_WIND_CATCHER_ENABLED = 19179`, `SAILING_SIDEPANEL_BOAT_FETIDWATER_RESISTANT = 19252`, `SAILING_SIDEPANEL_WHIRLPOOL_SURPRISE_ACTIVE = 19180`.
  - Crew onboard slots: `SAILING_CREW_SLOT_1..5 = 19468..19472` (must all be `0` before starting The Tempor Tantrum).
  - Barracuda Trials: `SAILING_BT_IN_TRIAL = 18410`, `SAILING_BT_TEMPOR_TANTRUM_{SWORDFISH,SHARK,MARLIN}_FIRST = 18429..18431`, `SAILING_BT_TEMPOR_TANTRUM_PB_{SWORDFISH,SHARK,MARLIN} = 18544..18546`, `SAILING_BT_JUBBLY_JIVE_{SWORDFISH,SHARK,MARLIN}_FIRST = 18434..18436`, `SAILING_BT_JUBBLY_JIVE_PB_{SWORDFISH,SHARK,MARLIN} = 18547..18549`.
- **Key NPCs, Objects & Interfaces (`NpcID` / `ObjectID1` / `InterfaceID` / `SpriteID`)**:
  - NPCs: Will/Anne (`SAILING_INTRO_WILL_SARIM = 14957`, `SAILING_INTRO_ANNE_SARIM = 14962`), Junior Jim (`JUNIOR_JIM = 14972`, `JUNIOR_JIM_SHIPYARD = 14973`, `JUNIOR_JIM_1OP = 14974`, `JUNIOR_JIM_4OPS = 14975`), Rum-dashed Ralph (`SAILING_BT_TRIAL_MASTER_1_PARENT = 15094`), Gurtob (`SAILING_BT_TRIAL_MASTER_2_PARENT = 15098`), Steve Beanie (`STEVE_BEANIE = 14967`), Shipwright Soraya (`SAILING_SHIPWRIGHT_CORSAIR_COVE = 15373`).
  - Objects: Shipyard schematics `SAILING_SHIPYARD_SCHEMATICS = 59718`, workbenches `SHIPWRIGHT_WORKBENCH = 59723` / `SMALL = 59724`, Wind Catcher `SAILING_WIND_CATCHER_ACTIVATED = 59683` / `DEACTIVATED = 59684`, Whirlpool Keg `SAILING_KEG_WHIRLPOOL_SURPRISE = 59694`, Large Shipwreck `SAILING_LARGE_SHIPWRECK = 60470` / `STUMP = 60471`, Rum boats `SAILING_BT_TEMPOR_TANTRUM_NORTH_LOC_PARENT = 59237` / `SOUTH = 59240`, Toad supply boat `SAILING_BT_JUBBLY_JIVE_TOAD_SUPPLIES_PARENT = 59169`, Toad pillars `SAILING_BT_JUBBLY_JIVE_PILLAR_{0..7}_PARENT` (`59121..59163`) & `CLICKBOX_{0..7}_PARENT` (`59124..59166`).
  - Interfaces & Sprites: `InterfaceID.SailingSidepanel.FACILITIES_ROWS`, `InterfaceID.SailingBtHud` (rank sprites `7027` Swordfish, `7028` Shark, `7029` Marlin; partial sprites `7022` Rum, `7024` Toads; Wind Mote active sprite `7075`), `InterfaceID.PortTaskBoard.CONTAINER`, `InterfaceID.PortTaskInfo.WINDOW`, and `SpriteID.Staticons2.SAILING`.
- **Verified Skiff Shipyard Recipes & ItemID Gotchas (`ItemID`)**:
  - Steel nails constant is `ItemID.NAILS` (`1539`, NOT `NAILS_STEEL`); planks are `PLANK_OAK = 8778`, `PLANK_TEAK = 8780`, `PLANK_MAHOGANY = 8782`; Air runes are `AIRRUNE = 556`.
  - **Iron Helm (Skiff, 17 Sailing / 14 Con)**: `3x PLANK_OAK`, `6x IRON_BAR`.
  - **Oak Mast & Linen Sails (Skiff, 24 Sailing / 11 Con)**: `10x OAK_LOGS`, `40x NAILS_IRON`, `5x BOLT_OF_LINEN`.
  - **Teak Hull (Skiff, 31 Sailing / 23 Con)**: `10x SAILING_BOAT_HULL_PART_TEAK` (made at Shipwrights' Workbench from `50x PLANK_TEAK`), `300x NAILS` (Steel), `20x SWAMP_TAR`, `5x LEAD_BAR`.
  - **Whirlpool Surprise Keg (33 Sailing / 25 Con)**: `5x PLANK_OAK`, `20x NAILS_IRON`, `BARREL_STAND` (Tempor Shark), `25x WHIRLPOOL_SURPRISE` (300 gp each at Pandemonium pub).
  - **Inoculation Station (40 Sailing / 37 Con + partial *Zogre Flesh Eaters*)**: `8x PLANK_TEAK`, `32x NAILS` (Steel), `6x RELICYMS_BALM4`.
  - **Mithril Helm (Skiff, 55 Sailing / 47 Con)**: `3x PLANK_MAHOGANY`, `6x MITHRIL_BAR`.
  - **Wind Catcher (53 Sailing / 47 Con + Jubbly Shark)**: `4x PLANK_TEAK`, `16x NAILS` (Steel), `8x STEEL_BAR`, `4x LEAD_BAR`, `10000x AIRRUNE`, `CAPTURED_WIND_MOTE`.
- **Sail Trim & Boat `WorldView` Gotchas (Live-Verified)**:
  - **Split `ObjectID` / `ObjectID1` Sail IDs**: Sail `GameObject` IDs span BOTH `ObjectID` (`SAILING_BOAT_SAIL_KANDARIN_3X8_PIRATE = 29497`, plus all `1X3`/`2X5`/`3X8` `LINEN`/`CANVAS`/`COTTON`/`BLACK`/`YELLOW`/`PURPLE`/`GREEN`/`BLUE`/`PINK`/`RED` variants `29506..29535`, e.g., Linen `1X3` Skiff/Raft sails = `29506`) and `ObjectID1` (`59530..59553`, `63913`, `63915..63920`). Always combine both sets and fall back to checking `ObjectComposition` name (`"sail"`) / actions (`"Trim"`, `"Set sails"`, `"Unset sails"`).
  - **Persistent Sub-`WorldView` Lifecycle**: A boarded boat lives on a persistent sub-`WorldView` (`!player.getWorldView().isTopLevel()`). Never wipe boat deck objects (`sailGameObject`, `windCatcherObject`, `kegObject`) or `needsSailTrim` on `GameState.LOADING` (chunk loads happen continuously while sailing without reloading the boat `WorldView`), filter `GameObjectSpawned` to `player.getWorldView()` so passing boats never overwrite your facilities, and scan `boatWv.getScene().getTiles()` on demand when a cached facility is `null` so enabling a plugin while already boarded still finds the sails and Wind Catcher. Clear them only on `WorldViewUnloaded`, `GameObjectDespawned`, `LOGIN_SCREEN`, or disembark (`SAILING_BOARDED_BOAT == 0`).
  - **Sidepanel vs Object Invoke & Confirmation Retries**: `InterfaceID.SailingSidepanel.FACILITIES_ROWS` (group `937`) is hidden whenever the Sailing sidepanel tab is closed, so trim and mote micro-assists should invoke the sail / Wind Catcher `GameObject` directly with `entry.worldViewId(obj.getWorldView().getId())` (and fall back to `FACILITIES_ROWS` `CC_OP` when visible). Gust prompts arrive on `GAMEMESSAGE` (`"You feel a gust of wind."`), successful trims arrive on `SPAM` (`"You trim the sails, catching the wind for a burst of speed!"`), and window expiry arrives on `GAMEMESSAGE` (`"The wind dies down and your sails with it."`, ~20 ticks / 12s). Leave `needsSailTrim` true until server confirmation or expiry so `TRIM_DEBOUNCE_TICKS = 2` cleanly retries if a simultaneous manual click disarms `Microbot.targetMenu`.
- **Dock Buoys, Helm Navigation & Disembark Objects (Live-Verified)**:
  - **Helm Object & Navigation Varbit**: Helm multilocs live on the boat sub-`WorldView` (`ObjectID1.SAILING_BOAT_STEERING_KANDARIN_1X3_WOOD..3X8_CRYSTALLISED` `59554..59619`, plus `ObjectID.SAILING_BOAT_STEERING_KANDARIN_3X8_PIRATE = 29536` and `ObjectID1.SAILING_GRAVEYARD_HELM = 63922`). While navigating (`VarbitID.SAILING_SIDEPANEL_PLAYER_AT_HELM = 19205 == 1`), `comp.getImpostor()` exposes `"Stop-navigating"` at `GAME_OBJECT_FIRST_OPTION` (e.g., `identifier = 59554`, `param0 = 3`, `param1 = 4`).
  - **Dock Buoys vs Shore Anchors**: Perimeter dock buoys marking docking bounds all share `ObjectID1.BUOY_DOCK_DEFAULT01 = 60461` (`GameObject`; distinct from Barracuda Trial `SAILING_BT_BOUNDARY_BUOY = 59236`), while mooring buoys (`SAILING_DOCKING_BUOY_* = 59769..59827, 62395, 62396, 63924`) spawn as `GameObject` and port gangplanks/mooring points (`SAILING_GANGPLANK_* / SAILING_MOORING_* = 59831..59893, 63925`) spawn as `GroundObject` on the top-level `WorldView`. Cluster markers with Chebyshev link distance `<= 18` to form per-port bounding boxes (even between adjacent Aldarin and Sunset Coast `39` tiles apart) and require `>= 3` ticks outside all dock zones before arming one-shot arrival `"Stop-navigating"` so departing a dock never fights the player.

---

## 17. Fortis Colosseum (`fortiscolosseum`)

- **Region & Canonical Template Coordinates**:
  - `COLOSSEUM_REGION_ID = 7216` (template world origin `X = 1792, Y = 3072, plane = 0`).
  - NW Pillar footprint (inclusive region offsets): `X [24..26], Y [41..43]` (SW `24..26, 26..28`, NE `39..41, 41..43`, SE `39..41, 26..28`).
  - Canonical NW tactical offsets (`1792 + rx, 3072 + ry`): Start `(23,36)`, Tile A `(23,43)`, Tile B `(23,42)`, North Rotation `(26,44)`, Shaman Offtick `(21,43)`, Jaguar Trap `(26,50)` & `(25,50)`, Triangle Drag `(19,46)`, Destack `(17,41)` & `(16,38)`, SW Start `(23,33)`, SW Stall `(21,26)`.
- **NPCs, Animations, Spotanims, Objects (`NpcID` / `AnimationID` / `SpotanimID` / `ObjectID1`)**:
  - NPCs: `COLOSSEUM_MASTER = 12808` (Minimus), `COLOSSEUM_JAGUAR_WARRIOR = 12810`, `COLOSSEUM_STANDARD_MAGER = 12811` (Serpent Shaman), `COLOSSEUM_MINOTAUR = 12812`, `COLOSSEUM_MINOTAUR_ROUTEFIND = 12813`, `COLOSSEUM_WARBANDER_RANGED_FEMALE = 12814` (Archer), `COLOSSEUM_WARBANDER_MAGE_MALE = 12815` (Seer), `COLOSSEUM_WARBANDER_MELEE_MALE = 12816` (Berserker), `COLOSSEUM_JAVELIN_COLOSSUS = 12817`, `COLOSSEUM_MANTICORE = 12818`, `COLOSSEUM_SHOCKWAVE_COLOSSUS = 12819`, `COLOSSEUM_SOL_P1 = 12821`, `COLOSSEUM_MODIFIER_BEES = 12823`, `COLOSSEUM_BEAM_CRYSTAL = 12824`, `COLOSSEUM_HEALING_TOTEM = 12825`, `COLOSSEUM_SOLAR_FLARE = 12826`, `COLOSSEUM_BOSS_SEATED = 12827`.
  - Animations: `NPC_SERPENT_MAGER_CASTING = 10859`, `NPC_JAGUAR_RANGER_CLAWS_ATTACK = 10847`, `NPC_MINOTAUR_BOSS_ATTACK_MELEE = 10843`, `NPC_MINOTAUR_BOSS_ATTACK_MELEE_LOUDER = 11747`, `NPC_FREMENNIK_WARBANDER_ARCHER_ATT_COLOSSEUM = 10850`, `NPC_FREMENNIK_WARBANDER_MAGE_ZAROS_VERTICAL_CASTING_WALKMERGE = 10853`, `NPC_FREMENNIK_WARBANDER_MELEE_HUMAN_SWORD_STAB = 10856`, `NPC_COLOSSI_JAVELIN_01_RANGE_ATTACK = 10892`, `NPC_COLOSSI_JAVELIN_01_ARTILLERY_ATTACK = 10893`, `NPC_COLOSSI_SHOCKWAVE_01_CLAPATTACK = 10903`, `NPC_MANTICORE_01_TRIPLE_CHARGE = 10868`, `NPC_MANTICORE_01_TRIPLE_THROW = 10869`.
  - Spotanims: Manticore orbs `VFX_MANTICORE_01_PROJECTILE_MAGIC_01 = 2681`, `..._RANGED_01 = 2683`, `..._MELEE_01 = 2685`; Javelin artillery `NPC_COLOSSI_JAVELIN_01_SPEARHEAD = 2673`..`SPEARHEAD_FIRE_FAST = 2678`; Volatility `2713..2723`.
  - Objects (`ObjectID1`): Molten sand `COLOSSEUM_MOLTEN_POOL_1..3 = 50743..50745`, `COLOSSEUM_HOLY_FIRE = 50746`, `COLOSSEUM_REWARD = 50741`, `COLOSSEUM_BANK = 50748`, `COLOSSEUM_ENTRANCE = 50751`, `SHIELD_COMBATANT_1..6 = 50753..50758`.
- **Varbits & Interfaces (`VarbitID` / `InterfaceID`)**:
  - Modifiers: `COLOSSEUM_MODIFIER_MANTIMAYHEM_STACKS_CLIENT = 4588`, `COLOSSEUM_SELECTED_MODIFIER = 9788`, `BLASPHEMY = 9790`, `TOXICITY = 9791`, `REENTRY = 9792`, `MYOPIA = 9795`, `FRAILTY = 9796`, `SOLARFLARE = 9797`, `RELENTLESS = 9798`, `VOLATILITY = 9799`, `COLOSSEUM_SOL_GRAPPLE_PENDING = 9800`, `COLOSSEUM_DOOM_STACKS_CLIENT = 9801`, `COLOSSEUM_MODIFIER_DOOM_STACKS_CLIENT = 10681`.
  - Interfaces: `ColosseumIntermission2.MOD_BUTTON_1..3` (`865`), `ColosseumReward.CHOICE_FIRST..THIRD` (`866`), `Wornitems.SLOT4` (Body), `SLOT1` (Cape), `SLOT9` (Gloves), `SLOT7` (Legs), `SLOT10` (Boots).
- **Encounter & API Gotchas**:
  - **Manticore prayer timing**: Prayer checks on launch, NOT projectile arrival. Read charged order from `npc.getSpotAnims()` sorted by `(height, startCycle)`; unless Mantimayhem III is active, Melee is always third, so reverse if height sorting puts Melee first. On `NPC_MANTICORE_01_TRIPLE_THROW`, schedule orb 2 on `tick + 1` and orb 3 on `tick + 2`.
  - **Minotaur 1-tick delay**: Minotaur damage checks `1` tick after `10843`/`11747`, so keep `checkDelay = 1` (`5`-tick speed, `6`-tick rhythm).
  - **Javelin Artillery**: `10893` is typeless ground AoE, but it consumes Javelin Colossus's `5`-tick attack slot so reset its attack clock on `10893`.
  - **Sol Heredit Thrall Immunity**: Sol Heredit (`12821`) is immune to thralls; skip auto-thralls on Wave 12.
  - **RuneLite `Deque`**: `worldView.getGraphicsObjects()` returns `net.runelite.api.Deque<GraphicsObject>` (not `java.util.Deque`).

---

## 18. Tombs of Amascut (`toa`)

- **Map Region IDs (`ToaRoom`)**:
  - Lobby / Nexus / Vault: `13454` (Lobby), `14160` (Nexus), `14672` (Osmumten's Vault).
  - Crondis / Zebak: `15698` (Crondis), `15700` (Zebak).
  - Scabaras / Kephri: `14162` (Scabaras), `14164` (Kephri).
  - Apmeken / Ba-Ba: `15186` (Apmeken), `15188` (Ba-Ba).
  - Het / Akkha: `14674` (Het), `14676` (Akkha).
  - Wardens: `15184` (Wardens P1/P2), `15696` (Wardens P3/P4).
- **Raid Varbits (`net.runelite.api.gameval.VarbitID`)**:
  - `TOA_CLIENT_RAID_LEVEL`, `TOA_CLIENT_CURRENT_PATH`, `TOA_CLIENT_CRONDIS_LEVEL`, `TOA_CLIENT_SCABARAS_LEVEL`, `TOA_CLIENT_HET_LEVEL`, `TOA_CLIENT_APMEKEN_LEVEL`, `TOA_MIDRAIDLOOT_STATS_TIMER` (Smelling Salts timer), `TOA_MIDRAIDLOOT_ENERGY_ACTIVE` (Liquid Adrenaline active).
- **Wardens Divine Projectiles & Prayer Debouncer Gotcha (`SpotanimID`)**:
  - Warden P2 Divine attacks drop the player's overhead prayer and require an immediate forced reset on `HelperPrayerDebouncer` before re-enabling protection prayers:
    - Melee: `SpotanimID.TOA_WARDENS_PRAYER_MELEE_TRAVEL`
    - Ranged: `SpotanimID.TOA_WARDENS_PRAYER_RANGED_TRAVEL`, `SpotanimID.PROJECTILE_WARDEN_RANGED01`
    - Magic: `SpotanimID.TOA_WARDENS_PRAYER_MAGIC_TRAVEL`, `SpotanimID.TOA_WARDENS_PRAYER_MAGIC_TRAVEL_SMALL` (note: there is no `TOA_WARDENS_MAGIC_TRAVEL_SMALL`).
- **Instanced Coordinate Gotcha**:
  - All ToA rooms are dynamically instanced. Convert local tiles (`player.getLocalLocation()`, `GraphicsObject.getLocation()`, `GameObject.getLocalLocation()`) using `WorldPoint.fromLocalInstance(client, localPoint)` instead of `WorldPoint.fromLocal(...)` so canonical template offsets match regardless of instance placement.
- **Prayer Widget / Sprite Gotcha (`Prayer.REDEMPTION`)**:
  - `HelperOverlayUtils.prayerToSpriteId` and `HelperOverlayUtils.prayerToComponentId` do not map `Prayer.REDEMPTION`; map it explicitly to `SpriteID.PRAYER_REDEMPTION` and `InterfaceID.Prayerbook.PRAYER17` if Warden P1/P2 Redemption overlays are shown.

---

## 19. Doom of Mokhaiotl (`doom`)

- **Template Arena & Region**:
  - `DOOM_ARENA_REGION_ID = 14180` (instanced delve arena — always map via `WorldPoint.fromLocalInstance` / `WorldPoint.toLocalInstance`).
  - Boss spawn center: `WorldPoint.fromRegion(14180, 31, 37, 0)`. Boss footprint is `5x5`; Halberd safe drag radius ring sits at Chebyshev distance `4` from the `5x5` footprint.
- **NPCs (`net.runelite.api.gameval.NpcID`)**:
  - Boss forms (all `5x5`; transitions between `14707`, `14708`, and `14709` are phase changes, NOT deaths): `DOM_BOSS = 14707`, `DOM_BOSS_SHIELDED = 14708`, `DOM_BOSS_BURROWED = 14709`.
  - Delve level combat-level progression: `558 -> 1`, `608 -> 2`, `658 -> 3`, `708 -> 4`, `758 -> 5`, `808 -> 6`, `858 -> 7`, `908 -> 8+` (Deep Delves).
  - Demonic Larvae: `DOM_DEMONIC_ENERGY = 14710` (neutral, Delve 1–3), `DOM_DEMONIC_ENERGY_RANGE = 14711`, `DOM_DEMONIC_ENERGY_MAGE = 14712`, `DOM_DEMONIC_ENERGY_MELEE = 14713`, `DOM_DEMONIC_ENERGY_GIANT_RANGE = 14788` (4x4 AoE, Delve 8+), `DOM_DEMONIC_ENERGY_GIANT_MAGE = 14789` (4x4 AoE, Delve 8+).
  - Shockwave entities: `DOM_SHOCKWAVE_PATH_NODE = 14714` (Volatile earth, 20 ticks before shockwave), `DOM_SHOCKWAVE_SHIELD = 14715` (Earthen shield, `3x3` safe bubble).
- **Objects (`net.runelite.api.gameval.ObjectID1`, NOT `ObjectID`)**:
  - Acid blood: `DOM_ACIDPOOL = 57283`, `DOM_ACIDPOOL_DIAGONAL = 57284`.
  - Solid rocks / Car slam cover: `DOM_ROCK = 57286`, `DOM_ROCK_BLOCKRANGE = 57287`.
  - Burrow hole & lobby: `DOM_DESCEND_HOLE = 57285`, `DOM_DESCEND_HOLE_UNIQUE = 50940`, `DOM_CHEST_LOOT = 50938`, `DOM_SCOREBOARD = 57288`, `DOM_ENTRANCE = 57289`, `DOM_ENTRANCE_EXIT = 57290`.
- **Spotanims, Projectiles & Animations (`SpotanimID` / `AnimationID`)**:
  - Standard orbs: `VFX_STANDARD_PROJECTILE_MELEE = 3378`, `VFX_STANDARD_PROJECTILE_MAGIC = 3379`, `VFX_STANDARD_PROJECTILE_RANGE = 3380` (impacts `3381..3383`).
  - Rock Throw launch & split orbs: `VFX_ROCK_PROJECTILE_LAUNCH_RANGE = 3384`, `VFX_ROCK_PROJECTILE_LAUNCH_MAGIC = 3385`, `VFX_ROCK_PROJECTILE_SPLIT_RANGE = 3386`, `VFX_ROCK_PROJECTILE_SPLIT_MAGIC = 3387`.
  - Falling rock debris & shadows: `VFX_ROCK_PROJECTILE_PROJECTILE01..08 = 3388..3395`, `VFX_ROCK_PROJECTILE_PROJECTILE_ALT01..08 = 3396..3403`, `VFX_ROCK_PROJECTILE_IMPACT = 3404`.
  - Area slam / Car eye / Acid blood: `VFX_DOOM_AREA_SLAM = 3370`, `VFX_AREA_SLAM_01..04 = 3405..3408`, `VFX_DOOM_BOSS_BURROWED_MOVEMENT_TELEGRAPH = 3415`, `VFX_DOOM_BOSS_BURROWED_TELEGRAPH_SPAWN = 3416`, `VFX_DOOM_BOSS_BLOOD_PROJECTILE = 3445`.
  - Beam / Punish / Burrow animations: `DOM_BEAM_CHARGE = 12408`, `DOM_BEAM_CHARGE_LOOP = 12409`, `DOM_BEAM_CANCEL = 12410`, `DOM_BEAM_FIRE = 12411`, `DOM_AREA_CHARGE = 12412`, `DOM_AREA_CHARGE_LOOP = 12413`, `DOM_DESPAWN = 12422`, `VFX_BEAM_CHARGE_UP_01 = 3412`, `VFX_DOOM_MOUND_BEAM_CANCEL = 3447`.
- **Interfaces, Varbits & Items (`InterfaceID` / `VarbitID` / `VarPlayerID` / `ItemID`)**:
  - End-level UI: `InterfaceID.DOM_END_LEVEL_UI = 919` (`InterfaceID.DomEndLevelUi.UNIVERSE`, `InterfaceID.DomEndLevelUi.DELVE_HEADER`).
  - Death Charge (`80` Magic, Arceuus): `InterfaceID.MagicSpellbook.DEATH_CHARGE`, `VarbitID.ARCEUUS_DEATH_CHARGE_COOLDOWN = 12138`, `VarbitID.ARCEUUS_DEATH_CHARGE_ACTIVE = 12411`.
  - Waystone & Doom uniques: `ItemID.DOM_TELEPORT_ITEM = 31099` (`Mokhaiotl waystone`), `SCORCHING_BOW = 29591`, `EYE_OF_AYAK = 31113`, `ROSEWOOD_BLOWPIPE = 31583`, `AVERNIC_TREADS = 31088`, `MOKHAIOTL_CLOTH = 31109`.
- **Rock Throw & Delve 8 Prayer Gotcha**:
  - Rock Throw shatters disable active overhead prayers on impact. On Delve 8+, two rock throws launch in sequence and projectiles from the first rock do not hit until the second rock explodes, while debris from the second rock never overlaps the first rock's shadows. Defer prayer activation while a launch projectile (`3384`/`3385`) is still pending shatter before the front split orb hits, and reset `HelperPrayerDebouncer` if overheads unexpectedly drop right after a rock shatter.

---

## 20. Chambers of Xeric & Great Olm (`cox`)

- **Room Detection via `InstanceTemplates`**:
  - Chambers of Xeric uses instanced rooms mapped cleanly through `InstanceTemplates` (`RAIDS_LOBBY`, `RAIDS_START`, `RAIDS_END`, `RAIDS_SCAVENGERS`, `RAIDS_SCAVENGERS2`, `RAIDS_FARMING`, `RAIDS_FARMING2`, `RAIDS_TEKTON`, `RAIDS_CRABS`, `RAIDS_ICE_DEMON`, `RAIDS_SHAMANS`, `RAIDS_VANGUARDS`, `RAIDS_THIEVING`, `RAIDS_VESPULA`, `RAIDS_TIGHTROPE`, `RAIDS_GUARDIANS`, `RAIDS_VASA`, `RAIDS_MYSTICS`, `RAIDS_MUTTADILES`), while Great Olm is identified by canonical region ID `12889` (`OLM_TEMPLATE_BASE_X = 3200`, `OLM_TEMPLATE_BASE_Y = 5696`, `plane = 0`).
  - Inside instanced raids, resolve live player/NPC/object `WorldPoint`s to canonical template space via `WorldPoint.fromLocalInstance(client, localPoint)` before comparing against room or Olm geometry markers, and project solved template tiles back to live instance `LocalPoint`s (`LocalPoint.fromWorld(...)` / instance conversion) for scene rendering.
- **Great Olm Arena & East/West 180-Degree Symmetry (`12889`)**:
  - Walkable arena template bounds are `X = 3228..3237`, `Y = 5731..5749`, `plane = 0`.
  - Detect East vs West wall spawn from `ObjectID.OLM_HEAD` / `OLM_HEAD_SPAWNING` or `NpcID.OLM_HEAD` / `OLM_HEAD_SPAWNING` template `X` relative to chamber center; mirror all East markers to West via `mirrorTemplate(tile) -> (6465 - x, 11480 - y, plane)`.
  - Head and hand animations live on `DynamicObject` (`ObjectID.OLM_HEAD`, `OLM_HAND_LEFT`, `OLM_HAND_RIGHT`), read via `((DynamicObject) obj.getRenderable()).getAnimation().getId()`. Track front/left/right/enraged animation IDs via `AnimationID.OLM_HEAD_*` and hand heal casts via `AnimationID.OLM_HAND_LEFT_CAST_HEAL` / `OLM_HAND_LEFT_GRIPPING_ATTACK_HEAL`.
  - Auto-attack & special projectiles/spotanims: `SpotanimID.OLM_FIREBREATH_TRAVEL` (Magic auto), `OLM_GENERIC_RANGE_PROJ` (Range auto), `OLM_WEAK_MAGE_PROJ` / `OLM_WEAK_RANGE_PROJ` / `OLM_WEAK_MELEE_PROJ` (Prayer Spheres — always override standard prayer), `OLM_ACID_SPIT`, `OLM_CRYSTALROCK_FALLING`, `OLM_SHOCKWAVE` (Lightning), `OLM_HEALME_SPOTANIM` / `OLM_HEALME_SPIT`, `OLM_FIREWALL_TRAVEL` / `OLM_FIREWALL_TRAVEL_2`, `OLM_CRYSTAL_BOMB_TRAVEL`, `OLM_PLAYERSWAP_0..3`.
- **Varbits, Overload Guard & Puzzle Entities**:
  - Core raid varbits: `VarbitID.RAIDS_CLIENT_INDUNGEON` (in raid), `RAIDS_CHALLENGE_MODE`, `RAIDS_CLIENT_PARTYSIZE`, `RAIDS_CLIENT_PROGRESS`, `RAIDS_OVERLOAD_TIMER`, `RAIDS_PRAYERENHANCE_TIMER`, `STAMINA_ACTIVE`, `ARCEUUS_RESURRECTION_ACTIVE` / `ARCEUUS_RESURRECTION_COOLDOWN`, `SPELLBOOK`, and `VarPlayerID.POISON`.
  - Overload deals `50` damage (`5 x 10`); always enforce `currentHp >= 56` (`OVERLOAD_MIN_SAFE_HP = 56`) before sipping Overload (+)/standard Overload.
  - Puzzle entities: Crabs (`RAIDS_LASERCRABS_CRAB_*`, `RAIDS_LASERCRABS_SMALLCRYSTAL_*`), Ice Demon (`RAIDS_ICEDEMON_NONCOMBAT`, `RAIDS_ICEDEMON_COMBAT`, `RAIDS_ICEDEMON_BRAZIER_UNLIT/LIT`, `ItemID.RAIDS_WOOD`), Thieving (`RAIDS_THIEVINGCHEST_CLOSED/OPEN`, `RAIDS_THIEVINGCHEST_BEAST_ACTIVE/SLEEPING`, `ItemID.RAIDS_THIEVINGCHEST_GRUBS`), Tightrope (`RAIDS_TIGHTROPE_RANGER`, `RAIDS_TIGHTROPE_MAGE`, `ItemID.RAIDS_TIGHTROPE_KEYSTONE`).
  - Vasa crystal left-click swap: keep crystal attack/priority over boss walk-here when crystals are up (`RAIDS_VASANISTIRIO_CRYSTAL`, `RAIDS_VASANISTIRIO_CRYSTAL_ON`).

---

## 21. Grand Exchange Offer Setup & Numeric Prompt (`gefliphelper`)

- **Offer Setup & Overview Widgets (`net.runelite.api.gameval.InterfaceID`)**:
  - GE offers group: `InterfaceID.GE_OFFERS = 465`. Frame visibility check: `client.getWidget(InterfaceID.GE_OFFERS, 1)`.
  - Overview slots: `InterfaceID.GeOffers.INDEX_0` through `INDEX_7`.
  - Offer setup screen: `InterfaceID.GeOffers.SETUP`, confirm button `InterfaceID.GeOffers.SETUP_CONFIRM`.
  - Setup child buttons: child `7` = custom quantity (`...`), child `12` = custom price (`...`).
  - Item search results container: `InterfaceID.Chatbox.MES_LAYER_SCROLLCONTENTS` (dynamic children grouped in triples: `[i * 3]` container, `[i * 3 + 1]` name text widget, `[i * 3 + 2]` item icon widget with `getItemId()`).
- **GE VarPlayers, Varbits & Scripts**:
  - Selected item ID: `VarPlayerID.TRADINGPOST_SEARCH = 1151`.
  - Offer price: `VarPlayerID.GE_NEWOFFER_PRICE = 5753` (prefer `client.getVarpLongValue(...)` with fallback to `getVarpValue(...)`).
  - Offer quantity: `VarbitID.GE_NEWOFFER_QUANTITY = 4396`.
  - Offer type: `VarbitID.GE_NEWOFFER_TYPE = 4397` (`0` = Buy, `1` = Sell).
  - Setup build script: `ScriptID.GE_OFFERS_SETUP_BUILD = 779`; search script: `ScriptID.GE_ITEM_SEARCH = 752`; searchbox loaded script: `750`.
- **Numeric Chatbox Prompt Quick-Fill (`VarClientID` / `InterfaceID.Chatbox`)**:
  - Active numeric input mode: `client.getVarcIntValue(VarClientID.MESLAYERMODE) == 7`.
  - Prompt label: `InterfaceID.Chatbox.MES_TEXT` (contains `"price"` for price entry, `"how many"` / `"quantity"` for quantity entry).
  - Editable numeric field: `InterfaceID.Chatbox.MES_TEXT2` (update `VarClientID.MESLAYERINPUT` to digits string and `setText(digits + "*")` without pressing Enter).
  - When binding an AWT letter hotkey (such as `E`) to fill numeric input, read only a `volatile` state snapshot on the AWT thread and suppress both `keyPressed` and the immediately following `keyTyped` event so the hotkey letter never leaks into the chatbox.

---

## 22. Route Pathfinder, World Map & Minimap (`routepathfinder`)

- **Verified World Map & Minimap `InterfaceID` Constants (`net.runelite.api.gameval.InterfaceID`)**:
  - World Map root interface: `InterfaceID.WORLDMAP` (`595`).
  - Map viewport container (replaces legacy `ComponentID.WORLD_MAP_MAPVIEW`): `InterfaceID.Worldmap.MAP_CONTAINER` (`0x0253_0007`).
  - Overview inset (replaces `ComponentID.WORLD_MAP_OVERVIEW_MAP`): `InterfaceID.Worldmap.OVERVIEW_CONTAINER` (`0x0253_000a`).
  - Surface selector box (replaces `ComponentID.WORLD_MAP_SURFACE_SELECTOR`): `InterfaceID.Worldmap.MAPLIST_BOX_GRAPHIC0` (`0x0253_0022`).
  - Map list display (used to resolve viewed `WorldMapArea` via child `4`): `InterfaceID.Worldmap.MAPLIST_DISPLAY` (`0x0253_001a`).
  - Minimap draw widgets: Fixed `InterfaceID.Toplevel.MINIMAP` (`0x0224_0016`), Resizable classic `InterfaceID.ToplevelOsrsStretch.MINIMAP` (`0x00a1_001e`), Resizable modern `InterfaceID.ToplevelPreEoc.MINIMAP` (`0x00a4_001e`), toggled by `VarbitID.RESIZABLE_STONE_ARRANGEMENT` (`4607`).
- **Diary & Account Varbit/VarPlayer Gotchas**:
  - Karamja Hard diary completion varbit is `VarbitID.ATJUN_HARD_DONE` (`3611`), NOT `KARAMJA_DIARY_HARD_COMPLETE`. Karamja Elite is `VarbitID.KARAMJA_DIARY_ELITE_COMPLETE` (`4566`).
  - Quest Points varplayer is `VarPlayerID.QP` (`101`).
  - `net.runelite.api.Skill` includes `SAILING` (24 enum constants total); check `Skill.values()` dynamically for Max cape checks. `Skill.OVERALL` is a `@Deprecated public static final Skill OVERALL = null;` field, not an enum constant.
- **Side-Effect & Threading Pitfalls in `shortestpath`**:
  - `PathfinderConfig.hasChronicleCharges()` calls `Rs2Inventory.interact(ItemID.CHRONICLE, "Check charges")` / `Rs2Equipment.interact(...)` when Chronicle charges are unknown. Read `ItemChargeConfig.KEY_CHRONICLE` directly instead of calling `PathfinderConfig.refresh()` in draw-only helpers.
  - `PohPanel.createTransportsToPoh(...)` uses `.findFirst()` on `transportsMap`, which only connects the first origin tile entry for POH Fairy Ring / Spirit Tree networks. Iterate all unique destinations across `baseTransports` instead.
  - Always construct a fresh `PathfinderConfig` subclass per `Pathfinder.run()` because `Pathfinder` calls `config.refreshTeleports(start, ...)` which mutates `transports` / `transportsPacked` in-place.





