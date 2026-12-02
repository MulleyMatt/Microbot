package net.runelite.client.plugins.microbot.dukesucellus;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import net.runelite.api.gameval.ItemID;
import net.runelite.client.config.Alpha;
import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigSection;
import net.runelite.client.config.FontType;
import net.runelite.client.config.Range;
import net.runelite.client.config.Units;
import net.runelite.client.plugins.microbot.util.magic.thralls.ThrallType;

import java.awt.Color;

@ConfigGroup(DukeSucellusConfig.GROUP)
public interface DukeSucellusConfig extends Config
{
    String GROUP = "dukesucellushelper";

    @ConfigSection(
            name = "Fight & Micro-Assists",
            description = "Opt-in client-thread-safe auto-prayer, offensive melee prayer, auto-thralls, Shift-click Walk Here, and prayer markers",
            position = 0
    )
    String fightAssistsSection = "fightAssistsSection";

    @ConfigSection(
            name = "Prep, Mechanics & Safe Tiles",
            description = "Guided poison prep, Extremity cones, Ice Falls, 3x3 gas vents, Freezing Gaze, pillar safe tiles, and Awakened hazards",
            position = 1
    )
    String prepHazardsSection = "prepHazardsSection";

    @ConfigSection(
            name = "Supply Prep (Bank & GE)",
            description = "Duke Sucellus trip supply checklist and 1-click Bank & Grand Exchange filter buttons",
            position = 2
    )
    String supplyPrepSection = "supplyPrepSection";

    @ConfigSection(
            name = "Display & Audio",
            description = "HUD panel, kill timer, sound alerts, and scene rendering styles",
            position = 3,
            closedByDefault = true
    )
    String displayAudioSection = "displayAudioSection";

    // =========================================================================
    // Section 0: Fight & Micro-Assists
    // =========================================================================

    @ConfigItem(
            name = "Auto-Switch Overhead Prayers",
            keyName = "autoSwitchPrayers",
            description = "Automatically switches to Protect from Melee in melee/pillar range and Protect from Magic when out of melee range or on incoming Magic orb",
            position = 0,
            section = fightAssistsSection
    )
    default boolean autoSwitchPrayers()
    {
        return true;
    }

    @ConfigItem(
            name = "Auto Offensive Melee Prayer",
            keyName = "autoOffensivePrayer",
            description = "Automatically activates your best unlocked Melee offensive prayer (Piety / Chivalry / Ultimate Strength) during active combat",
            position = 1,
            section = fightAssistsSection
    )
    default boolean autoOffensivePrayer()
    {
        return true;
    }

    @ConfigItem(
            name = "Auto-Disable Prayers After Kill",
            keyName = "autoDisablePrayersOnKill",
            description = "Automatically turns off active prayers when Duke Sucellus dies or enters the prep phase",
            position = 2,
            section = fightAssistsSection
    )
    default boolean autoDisablePrayersOnKill()
    {
        return true;
    }

    @ConfigItem(
            name = "Auto-Cast Thralls",
            keyName = "autoCastThrall",
            description = "Automatically summons your Thrall on cooldown during active combat (requires Arceuus spellbook, Book of the Dead, and runes)",
            position = 3,
            section = fightAssistsSection
    )
    default boolean autoCastThrall()
    {
        return true;
    }

    @ConfigItem(
            name = "Thrall Style",
            keyName = "thrallStyle",
            description = "Which Thrall style to summon when Auto-Cast Thralls is enabled (uses highest tier unlocked)",
            position = 4,
            section = fightAssistsSection
    )
    default ThrallStyle thrallStyle()
    {
        return ThrallStyle.RANGED;
    }

    @ConfigItem(
            name = "Shift-Click Walk Here Over Duke",
            keyName = "shiftClickWalkHere",
            description = "Swaps Walk here above Attack/Feed when holding Shift over Duke Sucellus so you never misclick while dodging",
            position = 5,
            section = fightAssistsSection
    )
    default boolean shiftClickWalkHere()
    {
        return true;
    }

    @ConfigItem(
            name = "Prayer Helper Box",
            keyName = "prayerHelper",
            description = "Displays a floating overhead prayer box above the chatbox with impact or attack countdown ticks",
            position = 6,
            section = fightAssistsSection
    )
    default boolean prayerHelper()
    {
        return true;
    }

    @ConfigItem(
            name = "Prayer Tab Marker",
            keyName = "prayerMarker",
            description = "Highlights the required overhead prayer inside the Prayer book tab (Green = active, Red = off)",
            position = 7,
            section = fightAssistsSection
    )
    default boolean prayerMarker()
    {
        return true;
    }

    @ConfigItem(
            name = "Force Awakened Mode",
            keyName = "forceAwakenedMode",
            description = "Forces Awakened thresholds (1697 HP, 3 poisons to wake, 4 Gas Flares <= 76% HP) before Awakened triggers appear",
            position = 8,
            section = fightAssistsSection
    )
    default boolean forceAwakenedMode()
    {
        return false;
    }

    // =========================================================================
    // Section 1: Prep, Mechanics & Safe Tiles
    // =========================================================================

    @ConfigItem(
            name = "Show Prep Phase Guide",
            keyName = "highlightPrepGuide",
            description = "Highlights next prep target (Pestle, Pickaxe, Mushrooms, Salt, Vats, Sleeping Duke), corridor run-skip tiles, and inventory items",
            position = 0,
            section = prepHazardsSection
    )
    default boolean highlightPrepGuide()
    {
        return true;
    }

    @ConfigItem(
            name = "Highlight Extremities & Ice Falls",
            keyName = "highlightExtremities",
            description = "Highlights awake Extremity gaze cones and falling ice shadow tiles in the western and eastern mushroom corridors",
            position = 1,
            section = prepHazardsSection
    )
    default boolean highlightExtremities()
    {
        return true;
    }

    @ConfigItem(
            name = "Highlight 3x3 Gas Vents",
            keyName = "highlightGasVents",
            description = "Highlights active 3x3 gas vent hazard tiles and incoming Gas Flare spit targets",
            position = 2,
            section = prepHazardsSection
    )
    default boolean highlightGasVents()
    {
        return true;
    }

    @ConfigItem(
            name = "Highlight Duke & Cycle Counters",
            keyName = "highlightDukeAndTicks",
            description = "Outlines Duke Sucellus, shifts color for Gaze / Gas Flare / Enrage, and displays attack & Gaze countdowns",
            position = 3,
            section = prepHazardsSection
    )
    default boolean highlightDukeAndTicks()
    {
        return true;
    }

    @ConfigItem(
            name = "Highlight Pillar Safe Tiles",
            keyName = "highlightPillarSafeTiles",
            description = "Marks the West and East diagonal pillar safe tiles for flinching melee slams and hiding from Freezing Gaze",
            position = 4,
            section = prepHazardsSection
    )
    default boolean highlightPillarSafeTiles()
    {
        return true;
    }

    @ConfigItem(
            name = "Highlight Melee Slam Row",
            keyName = "highlightSlamRow",
            description = "Highlights the 7-tile melee slam row directly in front of Duke when a melee slam is imminent",
            position = 5,
            section = prepHazardsSection
    )
    default boolean highlightSlamRow()
    {
        return true;
    }

    @ConfigItem(
            name = "Highlight Awakened Bile & Orbs",
            keyName = "highlightAwakenedHazards",
            description = "Highlights Awakened acid/bile pools and Orb of Darkness true tiles with projected travel paths",
            position = 6,
            section = prepHazardsSection
    )
    default boolean highlightAwakenedHazards()
    {
        return true;
    }

    @ConfigItem(
            name = "Show Dynamic Safe Dodge Tiles",
            keyName = "showDynamicSafeTiles",
            description = "Highlights recommended safe dodge tiles when standing on a hazard, slam row, or exposed to Freezing Gaze",
            position = 7,
            section = prepHazardsSection
    )
    default boolean showDynamicSafeTiles()
    {
        return true;
    }

    @ConfigItem(
            name = "Emergency Screen Flash Alerts",
            keyName = "screenFlashAlerts",
            description = "Pulses the screen for unshielded Freezing Gaze, Magic orb off-prayer, active hazard tiles, or missing overhead prayer",
            position = 8,
            section = prepHazardsSection
    )
    default boolean screenFlashAlerts()
    {
        return true;
    }

    @Alpha
    @ConfigItem(
            name = "Gas Vent Color",
            keyName = "gasVentColor",
            description = "Color for 3x3 active and incoming gas vent hazard tiles",
            position = 9,
            section = prepHazardsSection
    )
    default Color gasVentColor()
    {
        return new Color(95, 225, 65);
    }

    @Alpha
    @ConfigItem(
            name = "Freezing Gaze Color",
            keyName = "gazeDangerColor",
            description = "Color for Duke Sucellus outline and alert highlights during Freezing Gaze",
            position = 10,
            section = prepHazardsSection
    )
    default Color gazeDangerColor()
    {
        return new Color(215, 50, 255);
    }

    @Alpha
    @ConfigItem(
            name = "Melee Slam Color",
            keyName = "slamColor",
            description = "Color for Duke's melee slam row and icicle impact tiles",
            position = 11,
            section = prepHazardsSection
    )
    default Color slamColor()
    {
        return new Color(255, 70, 40);
    }

    @Alpha
    @ConfigItem(
            name = "Extremity / Ice Color",
            keyName = "extremityColor",
            description = "Color for awake Extremity cones and corridor Ice Fall shadow tiles",
            position = 12,
            section = prepHazardsSection
    )
    default Color extremityColor()
    {
        return new Color(255, 165, 0);
    }

    @Alpha
    @ConfigItem(
            name = "Safe Tile Color",
            keyName = "safeTileColor",
            description = "Color for pillar safe tiles and dynamic dodge recommendations",
            position = 13,
            section = prepHazardsSection
    )
    default Color safeTileColor()
    {
        return new Color(0, 230, 118);
    }

    @Alpha
    @ConfigItem(
            name = "Prep Target Color",
            keyName = "prepTargetColor",
            description = "Color for guided prep objects and corridor run-skip markers",
            position = 14,
            section = prepHazardsSection
    )
    default Color prepTargetColor()
    {
        return new Color(0, 215, 255);
    }

    @Alpha
    @ConfigItem(
            name = "Awakened Hazard Color",
            keyName = "awakenedHazardColor",
            description = "Color for Awakened Bile pools and Orb of Darkness paths",
            position = 15,
            section = prepHazardsSection
    )
    default Color awakenedHazardColor()
    {
        return new Color(255, 35, 115);
    }

    // =========================================================================
    // Section 2: Supply Prep (Bank & GE)
    // =========================================================================

    @ConfigItem(
            name = "Enable Bank Filter Button",
            keyName = "enableBankFilter",
            description = "Adds a 1-click button in the Bank header to filter missing Duke Sucellus trip supplies",
            position = 0,
            section = supplyPrepSection
    )
    default boolean enableBankFilter()
    {
        return true;
    }

    @ConfigItem(
            name = "Enable GE Quick-Search Button",
            keyName = "enableGeFilter",
            description = "Adds a 1-click button in the Grand Exchange search bar to list missing tradeable Duke Sucellus supplies",
            position = 1,
            section = supplyPrepSection
    )
    default boolean enableGeFilter()
    {
        return true;
    }

    @Range(min = 1, max = 10)
    @ConfigItem(
            name = "Trips to Prep (Batch Count)",
            keyName = "batchCount",
            description = "Number of trips to multiply consumable supply quantities by for Grand Exchange checks",
            position = 2,
            section = supplyPrepSection
    )
    default int batchCount()
    {
        return 1;
    }

    @ConfigItem(
            name = "Ghorrock Travel Method",
            keyName = "travelMethod",
            description = "Travel item for reaching Weiss / Ghorrock Dungeon",
            position = 3,
            section = supplyPrepSection
    )
    default TravelMethod travelMethod()
    {
        return TravelMethod.ICY_BASALT;
    }

    @ConfigItem(
            name = "Emergency Teleport",
            keyName = "emergencyTeleport",
            description = "One-click emergency escape / bank teleport item",
            position = 4,
            section = supplyPrepSection
    )
    default EmergencyTeleport emergencyTeleport()
    {
        return EmergencyTeleport.HOUSE_TABLET;
    }

    @ConfigItem(
            name = "Mining Pickaxe",
            keyName = "pickaxeType",
            description = "Optional upgraded pickaxe for faster Salax salt mining (or take the free Iron pickaxe inside the asylum)",
            position = 5,
            section = supplyPrepSection
    )
    default PickaxeType pickaxeType()
    {
        return PickaxeType.WALL_IRON;
    }

    @ConfigItem(
            name = "Melee Boost Potion",
            keyName = "combatPotion",
            description = "Super combat potion tier for melee DPS",
            position = 6,
            section = supplyPrepSection
    )
    default CombatPotionType combatPotion()
    {
        return CombatPotionType.DIVINE_SUPER_COMBAT;
    }

    @Range(min = 0, max = 4)
    @ConfigItem(
            name = "Combat Potion Count",
            keyName = "combatPotionCount",
            description = "Number of 4-dose combat boost potions per trip",
            position = 7,
            section = supplyPrepSection
    )
    default int combatPotionCount()
    {
        return 1;
    }

    @ConfigItem(
            name = "Restore / Prayer Potion",
            keyName = "restorePotionType",
            description = "Prayer restoration potion type",
            position = 8,
            section = supplyPrepSection
    )
    default RestorePotionType restorePotionType()
    {
        return RestorePotionType.SUPER_RESTORE;
    }

    @Range(min = 0, max = 16)
    @ConfigItem(
            name = "Restore Potion Count",
            keyName = "restorePotionCount",
            description = "Number of 4-dose restore/prayer potions per trip",
            position = 9,
            section = supplyPrepSection
    )
    default int restorePotionCount()
    {
        return 4;
    }

    @Range(min = 0, max = 6)
    @ConfigItem(
            name = "Prayer Regeneration(4) Count",
            keyName = "prayerRegenCount",
            description = "Optional Prayer regeneration potion(4) count for extended post-quest trips",
            position = 10,
            section = supplyPrepSection
    )
    default int prayerRegenCount()
    {
        return 0;
    }

    @Range(min = 0, max = 10)
    @ConfigItem(
            name = "Saradomin Brew(4) Count",
            keyName = "saradominBrewCount",
            description = "Optional Saradomin brew(4) count for learning or Awakened Duke attempts",
            position = 11,
            section = supplyPrepSection
    )
    default int saradominBrewCount()
    {
        return 0;
    }

    @ConfigItem(
            name = "Stamina Potion",
            keyName = "staminaPotion",
            description = "Optional Stamina potion(4) for running mushroom corridors during prep phase",
            position = 12,
            section = supplyPrepSection
    )
    default StaminaPotionType staminaPotion()
    {
        return StaminaPotionType.STAMINA_4;
    }

    @ConfigItem(
            name = "Primary Food Type",
            keyName = "foodType",
            description = "Primary hard food to bring for Duke Sucellus",
            position = 13,
            section = supplyPrepSection
    )
    default FoodType foodType()
    {
        return FoodType.ANGLERFISH;
    }

    @Range(min = 0, max = 28)
    @ConfigItem(
            name = "Primary Food Count",
            keyName = "foodCount",
            description = "Number of primary food items per trip",
            position = 14,
            section = supplyPrepSection
    )
    default int foodCount()
    {
        return 12;
    }

    @Range(min = 0, max = 16)
    @ConfigItem(
            name = "Cooked Karambwan Count",
            keyName = "karambwanCount",
            description = "Number of 2-tick Cooked Karambwans for combo-eating",
            position = 15,
            section = supplyPrepSection
    )
    default int karambwanCount()
    {
        return 4;
    }

    @ConfigItem(
            name = "Include Awakener's Orb",
            keyName = "includeAwakenersOrb",
            description = "Include 1 Awakener's orb in supply checks for Awakened Duke attempts",
            position = 16,
            section = supplyPrepSection
    )
    default boolean includeAwakenersOrb()
    {
        return false;
    }

    @ConfigItem(
            name = "Prep Arceuus Thrall Supplies",
            keyName = "prepArceuusThralls",
            description = "Include Book of the Dead, Rune pouch, and Fire/Blood/Cosmic runes in supply checks",
            position = 17,
            section = supplyPrepSection
    )
    default boolean prepArceuusThralls()
    {
        return false;
    }

    // =========================================================================
    // Section 3: Display & Audio
    // =========================================================================

    @ConfigItem(
            name = "Show HUD Panel",
            keyName = "showHudOverlay",
            description = "Displays the status HUD panel during Duke Sucellus prep, combat, and Bank/GE supply prep",
            position = 0,
            section = displayAudioSection
    )
    default boolean showHudOverlay()
    {
        return true;
    }

    @ConfigItem(
            name = "Kill Timer",
            keyName = "showKillTimer",
            description = "Tracks and displays elapsed fight duration in the HUD",
            position = 1,
            section = displayAudioSection
    )
    default boolean showKillTimer()
    {
        return true;
    }

    @ConfigItem(
            name = "Mechanic Sound Alerts",
            keyName = "soundAlerts",
            description = "Plays an audio alert for unshielded Freezing Gaze, Gas Flares, or Awakened Bile",
            position = 2,
            section = displayAudioSection
    )
    default boolean soundAlerts()
    {
        return true;
    }

    @ConfigItem(
            name = "Low Prayer Sound Alert",
            keyName = "lowPrayerSoundAlert",
            description = "Plays an audio alert when Prayer drops to or below threshold during combat",
            position = 3,
            section = displayAudioSection
    )
    default boolean lowPrayerSoundAlert()
    {
        return true;
    }

    @Range(min = 1, max = 99)
    @ConfigItem(
            name = "Low Prayer Threshold",
            keyName = "lowPrayerThreshold",
            description = "Prayer points threshold that triggers the low prayer sound alert",
            position = 4,
            section = displayAudioSection
    )
    default int lowPrayerThreshold()
    {
        return 20;
    }

    @Range(min = 0, max = 100)
    @ConfigItem(
            name = "Sound Volume",
            keyName = "soundVolume",
            description = "Volume for audio alert notifications (0-100%)",
            position = 5,
            section = displayAudioSection
    )
    default int soundVolume()
    {
        return 80;
    }

    @ConfigItem(
            name = "Font Type",
            keyName = "fontType",
            description = "Font used for 3D scene text labels",
            position = 6,
            section = displayAudioSection
    )
    default FontType fontType()
    {
        return FontType.SMALL;
    }

    @ConfigItem(
            name = "Text Outline",
            keyName = "textOutline",
            description = "Use an outline around scene text instead of a drop shadow",
            position = 7,
            section = displayAudioSection
    )
    default boolean textOutline()
    {
        return true;
    }

    @Range(min = 1, max = 10)
    @Units(Units.PIXELS)
    @ConfigItem(
            name = "Outline Width",
            keyName = "outlineWidth",
            description = "Stroke width of scene tile polygons",
            position = 8,
            section = displayAudioSection
    )
    default int outlineWidth()
    {
        return 2;
    }

    @Range(min = 0, max = 255)
    @ConfigItem(
            name = "Fill Alpha",
            keyName = "fillAlpha",
            description = "Fill opacity of scene tile polygons",
            position = 9,
            section = displayAudioSection
    )
    default int fillAlpha()
    {
        return 30;
    }

    // =========================================================================
    // Enums
    // =========================================================================

    @Getter
    @RequiredArgsConstructor
    enum ThrallStyle
    {
        RANGED("Ranged (Skeleton)", ThrallType.RANGED),
        MAGIC("Magic (Ghost)", ThrallType.MAGIC),
        MELEE("Melee (Zombie)", ThrallType.MELEE);

        private final String displayName;
        private final ThrallType thrallType;

        @Override
        public String toString()
        {
            return displayName;
        }
    }

    @Getter
    @RequiredArgsConstructor
    enum TravelMethod
    {
        ICY_BASALT(
                "Icy basalt (Weiss)",
                ItemID.WEISS_TELEPORT_BASALT,
                new int[]{ItemID.WEISS_TELEPORT_BASALT},
                true,
                true
        ),
        RING_OF_SHADOWS(
                "Ring of shadows (Frozen tablet)",
                ItemID.RING_OF_SHADOWS,
                new int[]{ItemID.RING_OF_SHADOWS, ItemID.RING_OF_SHADOWS_UNCHARGED},
                false,
                false
        ),
        FAIRY_RING_DKS(
                "Dramen / Lunar staff (DKS)",
                ItemID.DRAMEN_STAFF,
                new int[]{ItemID.DRAMEN_STAFF, ItemID.LUNAR_MOONCLAN_LIMINAL_STAFF},
                false,
                false
        ),
        NONE("None", -1, new int[0], false, false);

        private final String displayName;
        private final int primaryItemId;
        private final int[] acceptedIds;
        private final boolean tradeable;
        private final boolean scalesWithBatch;

        @Override
        public String toString()
        {
            return displayName;
        }
    }

    @Getter
    @RequiredArgsConstructor
    enum EmergencyTeleport
    {
        HOUSE_TABLET(
                "Teleport to house (tablet)",
                ItemID.POH_TABLET_TELEPORTTOHOUSE,
                new int[]{ItemID.POH_TABLET_TELEPORTTOHOUSE},
                true,
                true
        ),
        ROYAL_SEED_POD(
                "Royal seed pod",
                ItemID.MM2_ROYAL_SEED_POD,
                new int[]{ItemID.MM2_ROYAL_SEED_POD},
                false,
                false
        ),
        ECTOPHIAL(
                "Ectophial",
                ItemID.ECTOPHIAL,
                new int[]{ItemID.ECTOPHIAL, ItemID.ECTOPHIAL_EMPTY},
                false,
                false
        ),
        NONE("None", -1, new int[0], false, false);

        private final String displayName;
        private final int primaryItemId;
        private final int[] acceptedIds;
        private final boolean tradeable;
        private final boolean scalesWithBatch;

        @Override
        public String toString()
        {
            return displayName;
        }
    }

    @Getter
    @RequiredArgsConstructor
    enum PickaxeType
    {
        WALL_IRON("None (Asylum Iron pickaxe)", -1, new int[0], false),
        RUNE_PICKAXE("Rune pickaxe", ItemID.RUNE_PICKAXE, new int[]{ItemID.RUNE_PICKAXE}, true),
        DRAGON_PICKAXE(
                "Dragon pickaxe",
                ItemID.DRAGON_PICKAXE,
                new int[]{ItemID.DRAGON_PICKAXE, ItemID.DRAGON_PICKAXE_PRETTY},
                true
        ),
        INFERNAL_PICKAXE(
                "Infernal pickaxe",
                ItemID.INFERNAL_PICKAXE,
                new int[]{ItemID.INFERNAL_PICKAXE, ItemID.INFERNAL_PICKAXE_EMPTY},
                false
        ),
        CRYSTAL_PICKAXE(
                "Crystal pickaxe",
                ItemID.CRYSTAL_PICKAXE,
                new int[]{ItemID.CRYSTAL_PICKAXE, ItemID.CRYSTAL_PICKAXE_INACTIVE},
                false
        );

        private final String displayName;
        private final int primaryItemId;
        private final int[] acceptedIds;
        private final boolean tradeable;

        @Override
        public String toString()
        {
            return displayName;
        }
    }

    @Getter
    @RequiredArgsConstructor
    enum CombatPotionType
    {
        DIVINE_SUPER_COMBAT(
                "Divine super combat potion(4)",
                ItemID._4DOSEDIVINECOMBAT,
                new int[]{
                        ItemID._4DOSEDIVINECOMBAT,
                        ItemID._3DOSEDIVINECOMBAT,
                        ItemID._2DOSEDIVINECOMBAT,
                        ItemID._1DOSEDIVINECOMBAT
                }
        ),
        SUPER_COMBAT(
                "Super combat potion(4)",
                ItemID._4DOSE2COMBAT,
                new int[]{
                        ItemID._4DOSE2COMBAT,
                        ItemID._3DOSE2COMBAT,
                        ItemID._2DOSE2COMBAT,
                        ItemID._1DOSE2COMBAT
                }
        ),
        NONE("None", -1, new int[0]);

        private final String displayName;
        private final int primaryItemId;
        private final int[] acceptedIds;

        @Override
        public String toString()
        {
            return displayName;
        }
    }

    @Getter
    @RequiredArgsConstructor
    enum RestorePotionType
    {
        SUPER_RESTORE(
                "Super restore(4)",
                ItemID._4DOSE2RESTORE,
                new int[]{
                        ItemID._4DOSE2RESTORE,
                        ItemID._3DOSE2RESTORE,
                        ItemID._2DOSE2RESTORE,
                        ItemID._1DOSE2RESTORE
                }
        ),
        PRAYER_POTION(
                "Prayer potion(4)",
                ItemID._4DOSEPRAYERRESTORE,
                new int[]{
                        ItemID._4DOSEPRAYERRESTORE,
                        ItemID._3DOSEPRAYERRESTORE,
                        ItemID._2DOSEPRAYERRESTORE,
                        ItemID._1DOSEPRAYERRESTORE
                }
        ),
        SANFEW_SERUM(
                "Sanfew serum(4)",
                ItemID.SANFEW_SALVE_4_DOSE,
                new int[]{
                        ItemID.SANFEW_SALVE_4_DOSE,
                        ItemID.SANFEW_SALVE_3_DOSE,
                        ItemID.SANFEW_SALVE_2_DOSE,
                        ItemID.SANFEW_SALVE_1_DOSE
                }
        );

        private final String displayName;
        private final int primaryItemId;
        private final int[] acceptedIds;

        @Override
        public String toString()
        {
            return displayName;
        }
    }

    @Getter
    @RequiredArgsConstructor
    enum StaminaPotionType
    {
        STAMINA_4(
                "Stamina potion(4)",
                ItemID._4DOSESTAMINA,
                new int[]{
                        ItemID._4DOSESTAMINA,
                        ItemID._3DOSESTAMINA,
                        ItemID._2DOSESTAMINA,
                        ItemID._1DOSESTAMINA
                }
        ),
        NONE("None", -1, new int[0]);

        private final String displayName;
        private final int primaryItemId;
        private final int[] acceptedIds;

        @Override
        public String toString()
        {
            return displayName;
        }
    }

    @Getter
    @RequiredArgsConstructor
    enum FoodType
    {
        ANGLERFISH("Anglerfish", ItemID.ANGLERFISH),
        COOKED_MOONLIGHT_ANTELOPE("Cooked moonlight antelope", ItemID.ANTELOPEMOON_COOKED),
        MANTA_RAY("Manta ray", ItemID.MANTARAY),
        SHARK("Shark", ItemID.SHARK),
        DARK_CRAB("Dark crab", ItemID.DARK_CRAB),
        SUMMER_PIE("Summer pie", ItemID.SUMMER_PIE);

        private final String displayName;
        private final int itemId;

        @Override
        public String toString()
        {
            return displayName;
        }
    }
}
