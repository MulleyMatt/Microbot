# Raids, Wave Minigames & Delve Entities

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
  - `DOOM_ARENA_REGION_ID = 14180` (Delve 6+ canonical delve arena, confirmed live on Delve 6 with all 37 Rockblock markers aligned).
  - Live template region mapping: `5269` covers BOTH the non-instanced surface lobby/gravestone (`[1311..1313, 9540..9555, 0]`, `NpcID.GRAVESTONE_DEFAULT = 9856`) and instanced Delve 1; `13668` covers Delves 2–5; `14180` covers Delve 6+ (instanced delve arena — always map via `WorldPoint.fromLocalInstance` / `WorldPoint.toLocalInstance`).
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
  - Standard orbs & live impacts: `VFX_STANDARD_PROJECTILE_MELEE = 3378`, `VFX_STANDARD_PROJECTILE_MAGIC = 3379`, `VFX_STANDARD_PROJECTILE_RANGE = 3380` (gameval orb impacts `3381..3383`; live impacts observed as `VFX_LEVIATHAN_01_PROJECTILE_IMPACT_RANGED_01 = 2490`, `VFX_LEVIATHAN_01_PROJECTILE_IMPACT_MELEE_01 = 2491`, `VFX_LEVIATHAN_01_PROJECTILE_IMPACT_MAGIC_01 = 2492`).
  - Rock Throw launch & split orbs: `VFX_ROCK_PROJECTILE_LAUNCH_RANGE = 3384`, `VFX_ROCK_PROJECTILE_LAUNCH_MAGIC = 3385`, `VFX_ROCK_PROJECTILE_SPLIT_RANGE = 3386`, `VFX_ROCK_PROJECTILE_SPLIT_MAGIC = 3387`.
  - Falling rock debris & shadows: `VFX_ROCK_PROJECTILE_PROJECTILE01..08 = 3388..3395`, `VFX_ROCK_PROJECTILE_PROJECTILE_ALT01..08 = 3396..3403`, `VFX_ROCK_PROJECTILE_IMPACT = 3404`.
  - Area slam / Car eye / Acid blood / Grub & Burrow VFX: `VFX_DOOM_AREA_SLAM = 3370`, `VFX_DOM_BURROWED_MOVEMENT = 3371`, `VFX_DOM_BURROWED_EMERGE = 3372`, `VFX_DOM_BURROWED_EXPLOSION = 3373`, `VFX_DOM_BURROWED_EXPLOSION_AOE = 3374`, `VFX_DOM_BURROW = 3375`, `VFX_DOM_DESPAWN = 3377`, `VFX_AREA_SLAM_01..04 = 3405..3408`, `VFX_DOOM_BOSS_BURROWED_MOVEMENT_TELEGRAPH = 3415`, `VFX_DOOM_BOSS_BURROWED_TELEGRAPH_SPAWN = 3416`, `VFX_DEMONIC_GRUB_PLAYER_IMPACT01 = 3426`, `VFX_DOOM_BOSS_BLOOD_SPLAT_N = 3429`, `VFX_DOOM_BOSS_BLOOD_SPLAT_E = 3430`, `VFX_DOOM_BOSS_BLOOD_SPLAT_S = 3431`, `VFX_DOOM_BOSS_BLOOD_SPLAT_W = 3432`, `VFX_DOOM_BOSS_BLOOD_PROJECTILE = 3445`.
  - Beam / Punish VFX (`SpotanimID`): `VFX_BEAM_ATTACK_HEAD_01 = 3409`, `VFX_BEAM_MIDDLE_SEGMENT_01 = 3410`, `VFX_BEAM_END_SEGMENT_01 = 3411`, `VFX_BEAM_CHARGE_UP_01 = 3412`, `VFX_BEAM_IMPACT_01 = 3413`, `VFX_BEAM_CHARGE_UP_BURROW_01 = 3414`, `VFX_DOOM_MOUND_BEAM_CANCEL = 3447`.
  - Reused vanilla VFX observed on Doom mechanics (`SpotanimID`): `WATERSPLASH = 68` (post-kill puddle/splash), `HOLY_WATER_TRAVEL = 192` (despawn orbs), `GARGBOSS_DEBRIS_SHADOW_90 = 1446` (rock debris shadow), `GARGBOSS_DEBRIS_SHADOW_90_SMALL = 2380` (rock debris shadow), `DT2_GUARDIAN_ROCK_FALL = 2529`, `VFX_COLOSSI_STAB_DUST_01 = 2699`.
  - Boss attack, slam, beam & burrow animations (`AnimationID`): `DOM_STANDARD_RANGE_ATTACK = 12406`, `DOM_ROCK_THROW_ATTACK = 12407`, `DOM_BEAM_CHARGE = 12408`, `DOM_BEAM_CHARGE_LOOP = 12409`, `DOM_BEAM_CANCEL = 12410`, `DOM_BEAM_FIRE = 12411`, `DOM_AREA_CHARGE = 12412`, `DOM_AREA_CHARGE_LOOP = 12413`, `DOOM_AREA_SLAM = 12414`, `DOOM_AREA_SLAM_RETURN_IDLE = 12415`, `DOM_MELEE_ATTACK = 12416`, `DOM_BURROWED_MOVEMENT = 12417`, `DOM_BURROWED_EMERGE = 12418`, `DOM_BURROWED_EXPLOSION = 12419`, `DOM_BURROW = 12420`, `DOM_DESPAWN = 12422` (note: `DOM_BURROW_IDLE = 12421` exists in gameval, not yet observed live).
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
