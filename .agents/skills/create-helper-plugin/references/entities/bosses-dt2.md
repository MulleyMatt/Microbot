# Desert Treasure II Boss Entities & Gotchas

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
