package net.runelite.client.plugins.microbot.leviathan;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.ItemID;
import net.runelite.client.config.Alpha;
import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigSection;
import net.runelite.client.config.FontType;
import net.runelite.client.config.Range;
import net.runelite.client.config.Units;

import java.awt.Color;

@ConfigGroup(LeviathanConfig.GROUP)
public interface LeviathanConfig extends Config
{
    String GROUP = "leviathanhelper";

    @ConfigSection(
            name = "Fight & Micro-Assists",
            description = "Opt-in client-thread-safe auto-prayer, offensive prayer, Shift-click Walk Here, and prayer/spell markers",
            position = 0
    )
    String fightAssistsSection = "fightAssistsSection";

    @ConfigSection(
            name = "Mechanics, Hazards & Safe Tiles",
            description = "Melee bite ring, boulders, Smoke Blast hiding tiles, stunned backside zone, Pathfinder aura, Tornado, and dynamic safe tiles",
            position = 1
    )
    String hazardsMovementSection = "hazardsMovementSection";

    @ConfigSection(
            name = "Supply Prep (Bank & GE)",
            description = "Leviathan trip supply checklist, Shadow spell runes, and 1-click Bank & Grand Exchange filter buttons",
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
            description = "Automatically switches to Protect from Magic/Missiles/Melee on incoming orb impact, and Protect from Melee if standing next to Leviathan's pool",
            position = 0,
            section = fightAssistsSection
    )
    default boolean autoSwitchPrayers()
    {
        return true;
    }

    @ConfigItem(
            name = "Auto Offensive Prayer",
            keyName = "autoOffensivePrayer",
            description = "Automatically activates your best unlocked Ranged or Magic offensive prayer during combat",
            position = 1,
            section = fightAssistsSection
    )
    default boolean autoOffensivePrayer()
    {
        return true;
    }

    @ConfigItem(
            name = "Offensive Prayer Style",
            keyName = "offensivePrayerMode",
            description = "Weapon-aware auto-detection (Ranged by default, Magic if a staff/Shadow is equipped) or manual Ranged/Magic lock",
            position = 2,
            section = fightAssistsSection
    )
    default OffensivePrayerMode offensivePrayerMode()
    {
        return OffensivePrayerMode.AUTO_WEAPON;
    }

    @ConfigItem(
            name = "Auto-Disable Prayers After Kill",
            keyName = "autoDisablePrayersOnKill",
            description = "Automatically turns off active prayers when The Leviathan dies",
            position = 3,
            section = fightAssistsSection
    )
    default boolean autoDisablePrayersOnKill()
    {
        return true;
    }

    @ConfigItem(
            name = "Shift-Click Walk Here Over Leviathan",
            keyName = "shiftClickWalkHere",
            description = "Swaps Walk here above Attack when holding Shift over Leviathan so you never misclick while dodging",
            position = 4,
            section = fightAssistsSection
    )
    default boolean shiftClickWalkHere()
    {
        return true;
    }

    @ConfigItem(
            name = "Prayer Helper Queue Box",
            keyName = "prayerHelper",
            description = "Displays a floating overhead prayer box above the chatbox with queued incoming orb icons and tick countdowns",
            position = 5,
            section = fightAssistsSection
    )
    default boolean prayerHelper()
    {
        return true;
    }

    @Range(min = 1, max = 4)
    @ConfigItem(
            name = "Orb Queue Preview Count",
            keyName = "showOrbQueueCount",
            description = "Number of incoming orb boxes to show in the Prayer Helper strip (1 = current only, up to 4)",
            position = 6,
            section = fightAssistsSection
    )
    default int showOrbQueueCount()
    {
        return 3;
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
            name = "Highlight Shadow Spell",
            keyName = "highlightShadowSpell",
            description = "Highlights your configured Ancient Magicks Shadow spell in the Magic tab when Leviathan is unstunned",
            position = 8,
            section = fightAssistsSection
    )
    default boolean highlightShadowSpell()
    {
        return true;
    }

    @ConfigItem(
            name = "Force Awakened Mode",
            keyName = "forceAwakenedMode",
            description = "Forces Awakened thresholds (2700 HP, 7x7 Pathfinder aura, 8-tick stun) before the 50% Tornado spawns",
            position = 9,
            section = fightAssistsSection
    )
    default boolean forceAwakenedMode()
    {
        return false;
    }

    // =========================================================================
    // Section 1: Mechanics, Hazards & Safe Tiles
    // =========================================================================

    @ConfigItem(
            name = "Highlight Leviathan & Phase",
            keyName = "highlightLeviathan",
            description = "Outlines The Leviathan, shifts color during Stun/Specials/Enrage, and shows phase/stun countdown",
            position = 0,
            section = hazardsMovementSection
    )
    default boolean highlightLeviathan()
    {
        return true;
    }

    @ConfigItem(
            name = "Show 3D Projectile Labels",
            keyName = "showProjectileLabels",
            description = "Draws MAGE / RANGE / MELEE and impact tick countdown labels directly on airborne orbs",
            position = 1,
            section = hazardsMovementSection
    )
    default boolean showProjectileLabels()
    {
        return true;
    }

    @ConfigItem(
            name = "Show Melee Bite Ring",
            keyName = "showMeleeBiteRing",
            description = "Marks the 1-tile ring around Leviathan's pool (including diagonals) where it uses its untelegraphed bite",
            position = 2,
            section = hazardsMovementSection
    )
    default boolean showMeleeBiteRing()
    {
        return true;
    }

    @ConfigItem(
            name = "Highlight Falling Rocks",
            keyName = "highlightFallingRocks",
            description = "Highlights ground shadow warnings for falling debris and Smoke Blast rocks",
            position = 3,
            section = hazardsMovementSection
    )
    default boolean highlightFallingRocks()
    {
        return true;
    }

    @ConfigItem(
            name = "Highlight Permanent Boulders",
            keyName = "highlightBoulders",
            description = "Highlights permanent arena boulders (47590) that block movement and shield Smoke Blast",
            position = 4,
            section = hazardsMovementSection
    )
    default boolean highlightBoulders()
    {
        return true;
    }

    @ConfigItem(
            name = "Show Smoke Blast Hiding Tiles",
            keyName = "highlightSmokeBlastSafeTiles",
            description = "Highlights boulder-shielded safe tiles during Smoke Blast (after 10 rocks)",
            position = 5,
            section = hazardsMovementSection
    )
    default boolean highlightSmokeBlastSafeTiles()
    {
        return true;
    }

    @ConfigItem(
            name = "Highlight Lightning Barrage",
            keyName = "highlightLightning",
            description = "Highlights active Lightning Barrage hazard tiles",
            position = 6,
            section = hazardsMovementSection
    )
    default boolean highlightLightning()
    {
        return true;
    }

    @ConfigItem(
            name = "Show Stunned Backside Zone",
            keyName = "highlightBacksideZone",
            description = "Highlights optimal backside tiles behind Leviathan when stunned by a Shadow spell",
            position = 7,
            section = hazardsMovementSection
    )
    default boolean highlightBacksideZone()
    {
        return true;
    }

    @ConfigItem(
            name = "Show Abyssal Pathfinder Aura",
            keyName = "highlightPathfinder",
            description = "Draws the Abyssal Pathfinder's 5x5 (or 7x7 Awakened) protective buff zone during 20% Enrage",
            position = 8,
            section = hazardsMovementSection
    )
    default boolean highlightPathfinder()
    {
        return true;
    }

    @ConfigItem(
            name = "Highlight Awakened Tornado",
            keyName = "highlightTornado",
            description = "Highlights the Awakened Tornado (12222) true tile and 1-tile danger radius",
            position = 9,
            section = hazardsMovementSection
    )
    default boolean highlightTornado()
    {
        return true;
    }

    @ConfigItem(
            name = "Show Dynamic Safe Dodge Tiles",
            keyName = "showDynamicSafeTiles",
            description = "Highlights recommended safe dodge tiles when standing on hazards or outside the Pathfinder aura",
            position = 10,
            section = hazardsMovementSection
    )
    default boolean showDynamicSafeTiles()
    {
        return true;
    }

    @ConfigItem(
            name = "Emergency Screen Flash Alerts",
            keyName = "screenFlashAlerts",
            description = "Pulses the screen for unshielded Smoke Blast, leaving Pathfinder during Enrage, off-prayer orbs, or hazard tiles",
            position = 11,
            section = hazardsMovementSection
    )
    default boolean screenFlashAlerts()
    {
        return true;
    }

    @Alpha
    @ConfigItem(
            name = "Melee Bite Ring Color",
            keyName = "meleeBiteRingColor",
            description = "Color for the 1-tile melee bite danger perimeter around the pool",
            position = 12,
            section = hazardsMovementSection
    )
    default Color meleeBiteRingColor()
    {
        return new Color(255, 140, 0, 140);
    }

    @Alpha
    @ConfigItem(
            name = "Falling Rock Color",
            keyName = "fallingRockColor",
            description = "Color for falling debris shadow warning tiles",
            position = 13,
            section = hazardsMovementSection
    )
    default Color fallingRockColor()
    {
        return new Color(255, 65, 0);
    }

    @Alpha
    @ConfigItem(
            name = "Lightning Color",
            keyName = "lightningColor",
            description = "Color for Lightning Barrage hazard tiles",
            position = 14,
            section = hazardsMovementSection
    )
    default Color lightningColor()
    {
        return new Color(255, 225, 40);
    }

    @Alpha
    @ConfigItem(
            name = "Boulder Color",
            keyName = "boulderColor",
            description = "Color for permanent rubble boulders",
            position = 15,
            section = hazardsMovementSection
    )
    default Color boulderColor()
    {
        return new Color(165, 145, 120, 175);
    }

    @Alpha
    @ConfigItem(
            name = "Safe Tile Color",
            keyName = "safeTileColor",
            description = "Color for Smoke Blast hiding tiles and dynamic safe dodge tiles",
            position = 16,
            section = hazardsMovementSection
    )
    default Color safeTileColor()
    {
        return new Color(0, 230, 118);
    }

    @Alpha
    @ConfigItem(
            name = "Pathfinder Aura Color",
            keyName = "pathfinderColor",
            description = "Color for the Abyssal Pathfinder protective area-of-effect",
            position = 17,
            section = hazardsMovementSection
    )
    default Color pathfinderColor()
    {
        return new Color(0, 215, 255);
    }

    @Alpha
    @ConfigItem(
            name = "Stunned Backside Color",
            keyName = "backsideColor",
            description = "Color for the stunned backside weakspot attack zone",
            position = 18,
            section = hazardsMovementSection
    )
    default Color backsideColor()
    {
        return new Color(185, 95, 255);
    }

    @Alpha
    @ConfigItem(
            name = "Awakened Tornado Color",
            keyName = "tornadoColor",
            description = "Color for the Awakened Tornado true tile and 1-tile danger ring",
            position = 19,
            section = hazardsMovementSection
    )
    default Color tornadoColor()
    {
        return new Color(255, 35, 95);
    }

    // =========================================================================
    // Section 2: Supply Prep (Bank & GE)
    // =========================================================================

    @ConfigItem(
            name = "Enable Bank Filter Button",
            keyName = "enableBankFilter",
            description = "Adds a 1-click button in the Bank header to filter missing Leviathan trip supplies",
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
            description = "Adds a 1-click button in the Grand Exchange search bar to list missing tradeable Leviathan supplies",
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
            name = "The Scar Travel Method",
            keyName = "travelMethod",
            description = "Travel item for reaching Temple of the Eye / The Scar",
            position = 3,
            section = supplyPrepSection
    )
    default TravelMethod travelMethod()
    {
        return TravelMethod.AMULET_OF_THE_EYE;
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
            name = "Ranged Boost Potion",
            keyName = "boostPotion",
            description = "Ranged / Bastion / Armadyl brew boost potion per trip",
            position = 5,
            section = supplyPrepSection
    )
    default BoostPotionType boostPotion()
    {
        return BoostPotionType.DIVINE_RANGING;
    }

    @Range(min = 0, max = 6)
    @ConfigItem(
            name = "Boost Potion Count",
            keyName = "boostPotionCount",
            description = "Number of boost potions per trip",
            position = 6,
            section = supplyPrepSection
    )
    default int boostPotionCount()
    {
        return 1;
    }

    @ConfigItem(
            name = "Restore / Prayer Potion",
            keyName = "restorePotionType",
            description = "Prayer restoration potion type",
            position = 7,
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
            position = 8,
            section = supplyPrepSection
    )
    default int restorePotionCount()
    {
        return 4;
    }

    @ConfigItem(
            name = "Primary Food Type",
            keyName = "foodType",
            description = "Primary hard food to bring for Leviathan",
            position = 9,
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
            position = 10,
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
            position = 11,
            section = supplyPrepSection
    )
    default int karambwanCount()
    {
        return 4;
    }

    @ConfigItem(
            name = "Stamina Potion",
            keyName = "staminaPotion",
            description = "Optional Stamina potion(4) for running during Lightning Barrage and Awakened mode",
            position = 12,
            section = supplyPrepSection
    )
    default StaminaPotionType staminaPotion()
    {
        return StaminaPotionType.NONE;
    }

    @ConfigItem(
            name = "Include Awakener's Orb",
            keyName = "includeAwakenersOrb",
            description = "Include 1 Awakener's orb in supply checks for Awakened Leviathan attempts",
            position = 13,
            section = supplyPrepSection
    )
    default boolean includeAwakenersOrb()
    {
        return false;
    }

    @ConfigItem(
            name = "Prep Shadow Spell Runes",
            keyName = "prepShadowSpellRunes",
            description = "Include Rune pouch and Ancient Shadow spell stun runes in supply checks",
            position = 14,
            section = supplyPrepSection
    )
    default boolean prepShadowSpellRunes()
    {
        return true;
    }

    @ConfigItem(
            name = "Shadow Spell Tier",
            keyName = "shadowSpellTier",
            description = "Shadow spell to highlight and calculate rune quantities for (Shadow Rush is cheapest and stuns equally long)",
            position = 15,
            section = supplyPrepSection
    )
    default ShadowSpellTier shadowSpellTier()
    {
        return ShadowSpellTier.SHADOW_RUSH;
    }

    @Range(min = 5, max = 100)
    @ConfigItem(
            name = "Shadow Spell Casts",
            keyName = "shadowSpellCasts",
            description = "Number of Shadow spell casts worth of runes to include per trip",
            position = 16,
            section = supplyPrepSection
    )
    default int shadowSpellCasts()
    {
        return 15;
    }

    // =========================================================================
    // Section 3: Display & Audio
    // =========================================================================

    @ConfigItem(
            name = "Show HUD Panel",
            keyName = "showHudOverlay",
            description = "Displays the status HUD panel during Leviathan fights and Bank/GE supply prep",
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
            description = "Plays an audio alert for Lightning Barrage, Smoke Blast, Enrage Pathfinder, or Awakened Tornado",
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
    enum OffensivePrayerMode
    {
        AUTO_WEAPON("Auto (Weapon-Aware)"),
        RANGED("Ranged (Rigour / Eagle Eye)"),
        MAGIC("Magic (Augury / Mystic Might)");

        private final String displayName;

        @Override
        public String toString()
        {
            return displayName;
        }
    }

    @Getter
    @RequiredArgsConstructor
    enum ShadowSpellTier
    {
        SHADOW_RUSH("Shadow Rush", InterfaceID.MagicSpellbook.SHADOW_RUSH, 1, 2, 2, 1, 0),
        SHADOW_BURST("Shadow Burst", InterfaceID.MagicSpellbook.SHADOW_BURST, 1, 4, 2, 2, 0),
        SHADOW_BLITZ("Shadow Blitz", InterfaceID.MagicSpellbook.SHADOW_BLITZ, 2, 0, 2, 2, 2),
        SHADOW_BARRAGE("Shadow Barrage", InterfaceID.MagicSpellbook.SHADOW_BARRAGE, 4, 0, 4, 3, 2);

        private final String displayName;
        private final int spellWidgetId;
        private final int airRunes;
        private final int chaosRunes;
        private final int deathRunes;
        private final int soulRunes;
        private final int bloodRunes;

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
        AMULET_OF_THE_EYE(
                "Amulet of the eye",
                ItemID.GOTR_AMULET_OF_THE_EYE,
                new int[]{
                        ItemID.GOTR_AMULET_OF_THE_EYE,
                        ItemID.GOTR_AMULET_OF_THE_EYE_RED,
                        ItemID.GOTR_AMULET_OF_THE_EYE_GREEN,
                        ItemID.GOTR_AMULET_OF_THE_EYE_BLUE
                },
                false
        ),
        RING_OF_SHADOWS(
                "Ring of shadows",
                ItemID.RING_OF_SHADOWS,
                new int[]{ItemID.RING_OF_SHADOWS, ItemID.RING_OF_SHADOWS_UNCHARGED},
                false
        ),
        NECKLACE_OF_PASSAGE(
                "Necklace of passage(5)",
                ItemID.NECKLACE_OF_PASSAGE_5,
                new int[]{
                        ItemID.NECKLACE_OF_PASSAGE_5,
                        ItemID.NECKLACE_OF_PASSAGE_4,
                        ItemID.NECKLACE_OF_PASSAGE_3,
                        ItemID.NECKLACE_OF_PASSAGE_2,
                        ItemID.NECKLACE_OF_PASSAGE_1
                },
                true
        ),
        FAIRY_RING_DIS(
                "Dramen / Lunar staff (DIS)",
                ItemID.DRAMEN_STAFF,
                new int[]{ItemID.DRAMEN_STAFF, ItemID.LUNAR_MOONCLAN_LIMINAL_STAFF},
                false
        ),
        NONE("None", -1, new int[0], false);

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
    enum BoostPotionType
    {
        DIVINE_RANGING(
                "Divine ranging potion(4)",
                ItemID._4DOSEDIVINERANGE,
                new int[]{
                        ItemID._4DOSEDIVINERANGE,
                        ItemID._3DOSEDIVINERANGE,
                        ItemID._2DOSEDIVINERANGE,
                        ItemID._1DOSEDIVINERANGE
                }
        ),
        DIVINE_BASTION(
                "Divine bastion potion(4)",
                ItemID._4DOSEDIVINEBASTION,
                new int[]{
                        ItemID._4DOSEDIVINEBASTION,
                        ItemID._3DOSEDIVINEBASTION,
                        ItemID._2DOSEDIVINEBASTION,
                        ItemID._1DOSEDIVINEBASTION
                }
        ),
        RANGING(
                "Ranging potion(4)",
                ItemID._4DOSERANGERSPOTION,
                new int[]{
                        ItemID._4DOSERANGERSPOTION,
                        ItemID._3DOSERANGERSPOTION,
                        ItemID._2DOSERANGERSPOTION,
                        ItemID._1DOSERANGERSPOTION
                }
        ),
        BASTION(
                "Bastion potion(4)",
                ItemID._4DOSEBASTION,
                new int[]{
                        ItemID._4DOSEBASTION,
                        ItemID._3DOSEBASTION,
                        ItemID._2DOSEBASTION,
                        ItemID._1DOSEBASTION
                }
        ),
        ARMADYL_BREW(
                "Armadyl brew(4)",
                ItemID._4DOSEARMADYLBREW,
                new int[]{
                        ItemID._4DOSEARMADYLBREW,
                        ItemID._3DOSEARMADYLBREW,
                        ItemID._2DOSEARMADYLBREW,
                        ItemID._1DOSEARMADYLBREW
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
        NONE("None", -1, new int[0]),
        STAMINA(
                "Stamina potion(4)",
                ItemID._4DOSESTAMINA,
                new int[]{
                        ItemID._4DOSESTAMINA,
                        ItemID._3DOSESTAMINA,
                        ItemID._2DOSESTAMINA,
                        ItemID._1DOSESTAMINA
                }
        ),
        EXTENDED_STAMINA(
                "Extended stamina potion(4)",
                ItemID._4DOSE2STAMINA,
                new int[]{
                        ItemID._4DOSE2STAMINA,
                        ItemID._3DOSE2STAMINA,
                        ItemID._2DOSE2STAMINA,
                        ItemID._1DOSE2STAMINA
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
    enum FoodType
    {
        ANGLERFISH("Anglerfish", ItemID.ANGLERFISH),
        MANTA_RAY("Manta ray", ItemID.MANTARAY),
        COOKED_MOONLIGHT_ANTELOPE("Cooked moonlight antelope", ItemID.ANTELOPEMOON_COOKED),
        SHARK("Shark", ItemID.SHARK),
        HALIBUT("Halibut", ItemID.HALIBUT);

        private final String displayName;
        private final int itemId;

        @Override
        public String toString()
        {
            return displayName;
        }
    }
}
