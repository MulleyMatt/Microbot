# Skilling, Minigames & Sailing Entities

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
- **Jubbly Jive Fetid Pools & Minimap Wind Mote Orb (Verified)**:
  - **Fetid Pool Hazard IDs (`ObjectID1`)**: `SAILING_FETID_POOL = 60359`, `SAILING_FETID_POOL_2X2 = 60360`, `SAILING_FETID_POOL_3X3A = 60361`, `SAILING_FETID_POOL_3X3B = 60362`, `SAILING_FETID_POOL_3X3C = 60363`. Exclude ambient VFX (`SAILING_HAZARD_FETID_WATERS_AMBIENT_* = 60356..60358`) and rock outcrops (`OCEAN_OUTCROP_ROCK* = 60436..60444`).
  - **Wind Mote Orb, Speed Boost & Move Mode Varbits/Sprites**: `VarbitID.SETTINGS_SAILING_WIND_ON_ORB_DISABLED = 11624`, `VarbitID.SAILING_BOAT_SPEEDBOOST_DURATION = 19112` (distinct from sidepanel stat `SAILING_SIDEPANEL_BOAT_SPEEDBOOST_DURATION = 19256`), `SpriteID.IconSailingFacilities24x24._7 = 7075` (active), `_8 = 7076` (inactive). `SAILING_SIDEPANEL_BOAT_MOVE_MODE = 19175` uses `1` = slow forward, `2` = full forward, `0` = stopped, `3` = backward.
  - **Shared Combat Spec / Wind Mote Orb Gotcha**: `InterfaceID.Orbs.SPECBUTTON` / `InterfaceID.OrbsNomap.SPECBUTTON` is shared with combat Special Attack. Gate on `boardedBoat && SETTINGS_SAILING_WIND_ON_ORB_DISABLED == 0`, reject any name/action containing `"special"`, `"deactivate"`, `"disable"`, or `"settings"`, clamp parsed orb text charges to `0..5`, and require `"release"` or `"mote"` actions on sprite `7075` sidepanel rows so `"Deactivate"` is never counted as a charge or clicked.
- **Jubbly Jive Toad Supply Boat & 8 Colored Flag Outcrops (Verified)**:
  - **Trial & Pillar Varbits (`VarbitID`)**: `SAILING_BT_JUBBLY_JIVE_MASTER_STATE = 18432` (`2` = active), `SAILING_BT_JUBBLY_JIVE_PILLAR_0_STATE_PLAYER..7_STATE_PLAYER = 18411..18418`.
  - **Toad Supply Boat (`ObjectID1`, `worldViewId = WorldView.TOPLEVEL = 0`)**: parent `SAILING_BT_JUBBLY_JIVE_TOAD_SUPPLIES_PARENT = 59169`, active impostor `CHILD = 59170` (`"Collect-from"`, `"Balloon toad pile"`), inactive impostor `CHILD_NOOP = 59171`.
  - **8 Outcrops (`ObjectID1`, index `0..7` = Green, Yellow, Red, Blue, Orange, Teal, Purple/`PINK`, White)**:
    - Visual rock+flag parents (DO NOT click): `PILLAR_{0..7}_PARENT = 59121, 59127, 59133, 59139, 59145, 59151, 59157, 59163` (`NO_TOAD = +1`, `TOAD = +2`).
    - Interactive clickbox parents (click these): `PILLAR_CLICKBOX_{0..7}_PARENT = 59124, 59130, 59136, 59142, 59148, 59154, 59160, 59166` (`NOOP = +1`, active `"Launch-toad-at"` `"Outcrop"` = `+2`).
    - Jubbly bird NPC: `NpcID.SAILING_BT_JUBBLY_JIVE_BIRD = 15114`.
  - **Interaction & Smart Proximity Gotchas**: Always pass parent `obj.getId()` as `NewMenuEntry.identifier`, inspect `comp.getImpostor()` without falling back to the parent when `getImpostor()` returns `null`, and measure throw/collect distance from the player's helm tile (`WorldEntity.transformToMainWorld(player.getLocalLocation())`) rather than boat center alone. Skip `GREEN` (`59124`, bird spawn), skip `{YELLOW, RED, BLUE}` on Swordfish, and skip any flag with a live Jubbly bird perched within `3` tiles (Chebyshev).
  - **Wiki Alternate Marlin Route (`Module:Tile_markers/Jubbly_Marlin_Alternate.json`, 5:10 target)**: Replaced the default Jubbly Jive Marlin route with 4 color-coded segments (`JUBBLY_LAP_1_GREEN` -> `JUBBLY_LAP_2_ORANGE` -> `JUBBLY_LAP_2_YELLOW` -> `JUBBLY_LAP_3_RED`), `18` throws split `4/5/5/4` (`ORANGE, TEAL, WHITE, PINK` / `TEAL, ORANGE, BLUE, RED, YELLOW` / `YELLOW, RED, BLUE, PINK, WHITE` / `TEAL, ORANGE, PINK, WHITE`), `6` Wind Mote boost hotspots, and par splits (`0:45`, `3:15`, `4:05`, `5:10`). Skip `YELLOW` on Marlin Lap 1 Green (`isColorEligibleForRouteStage`) so auto-throws match the 4-throw split, and default `windMoteMode()` to `FETID_POOLS_AND_HOTSPOTS` so rapid boosts fire alongside Fetid Pools.
  - **Wind Mote Trim & Fetid Pool Corridor Gotchas (Live-Verified)**: When trimming sails with a Wind Catcher active, chat logs `"You trim the sails, catching the wind and storing a wind mote in your helm."` which does NOT grant a speed boost — exclude messages containing `"storing"` before starting the 5-tick speed-boost lockout. Fetid Pool forward-corridor detection uses `DEFAULT_CORRIDOR_HALF_WIDTH = 0.40`, `DEFAULT_LOOKAHEAD_TILES = 3`, `RAY_START_TILES = 0.5`, and prefers `WorldEntity.getTargetOrientation()` over lagging `getOrientation()` so passing adjacent channels or turning away never false-triggers a mote release.
