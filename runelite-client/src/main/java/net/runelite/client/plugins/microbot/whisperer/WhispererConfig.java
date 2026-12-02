package net.runelite.client.plugins.microbot.whisperer;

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

@ConfigGroup(WhispererConfig.GROUP)
public interface WhispererConfig extends Config
{
    String GROUP = "whispererhelper";

    @ConfigSection(
            name = "Fight & Micro-Assists",
            description = "Opt-in client-thread-safe auto-prayer, offensive prayer, auto-thralls, Shift-click Walk Here, and prayer/inventory guides",
            position = 0
    )
    String fightAssistsSection = "fightAssistsSection";

    @ConfigSection(
            name = "Mechanics, Specials & Safe Tiles",
            description = "Tentacle L-dodge tiles, Corrupted Seeds memory, Screech pillar order, Lost Souls, bind-skip tiles, and alerts",
            position = 1
    )
    String mechanicsHazardsSection = "mechanicsHazardsSection";

    @ConfigSection(
            name = "Supply Prep (Bank & GE)",
            description = "Whisperer trip supply checklist and 1-click Bank & Grand Exchange filter buttons",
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
            description = "Automatically switches Protect from Magic and Protect from Missiles on incoming volleys and Enrage",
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
            description = "Automatically activates your best unlocked Magic or Ranged offensive prayer during combat",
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
            description = "Weapon-aware auto-detection (Magic by default, Ranged when holding a bow/blowpipe/darts) or manual lock",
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
            description = "Automatically turns off active prayers when The Whisperer dies",
            position = 3,
            section = fightAssistsSection
    )
    default boolean autoDisablePrayersOnKill()
    {
        return true;
    }

    @ConfigItem(
            name = "Auto-Cast Thralls",
            keyName = "autoCastThrall",
            description = "Automatically summons your Thrall on cooldown during combat (requires Arceuus spellbook, Book of the Dead, and runes)",
            position = 4,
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
            position = 5,
            section = fightAssistsSection
    )
    default ThrallStyle thrallStyle()
    {
        return ThrallStyle.MAGIC;
    }

    @ConfigItem(
            name = "Shift-Click Walk Here Over Whisperer",
            keyName = "shiftClickWalkHere",
            description = "Swaps Walk here above Attack/Disturb when holding Shift over The Whisperer or Odd Figure so you never misclick while dodging",
            position = 6,
            section = fightAssistsSection
    )
    default boolean shiftClickWalkHere()
    {
        return true;
    }

    @ConfigItem(
            name = "Prayer Helper Queue Box",
            keyName = "prayerHelper",
            description = "Displays a floating overhead prayer box above the chatbox with queued incoming volley icons and tick countdowns",
            position = 7,
            section = fightAssistsSection
    )
    default boolean prayerHelper()
    {
        return true;
    }

    @Range(min = 1, max = 5)
    @ConfigItem(
            name = "Volley Queue Preview Count",
            keyName = "showVolleyQueueCount",
            description = "Number of incoming projectile boxes to show in the Prayer Helper strip (1 = current only, up to 5)",
            position = 8,
            section = fightAssistsSection
    )
    default int showVolleyQueueCount()
    {
        return 3;
    }

    @ConfigItem(
            name = "Prayer Tab Marker",
            keyName = "prayerMarker",
            description = "Highlights the required overhead prayer inside the Prayer book tab (Green = active, Red = off)",
            position = 9,
            section = fightAssistsSection
    )
    default boolean prayerMarker()
    {
        return true;
    }

    @ConfigItem(
            name = "Highlight Inventory Guides",
            keyName = "highlightInventoryGuides",
            description = "Highlights the Blackstone Fragment when entering/exiting the Shadow Realm, Ranged switches for Lost Souls, and Emergency TP at 0% sanity",
            position = 10,
            section = fightAssistsSection
    )
    default boolean highlightInventoryGuides()
    {
        return true;
    }

    @ConfigItem(
            name = "Highlight Freeze / Bind Spell",
            keyName = "highlightFreezeSpell",
            description = "Highlights Ice / Bind / Undead Grasp in the Magic tab when bound closer than 10 tiles after a special attack",
            position = 11,
            section = fightAssistsSection
    )
    default boolean highlightFreezeSpell()
    {
        return true;
    }

    @ConfigItem(
            name = "Force Awakened Mode",
            keyName = "forceAwakenedMode",
            description = "Forces Awakened thresholds (2700 HP, 5-orb volleys, 5 screech waves, 16 souls) before Awakened signals appear",
            position = 12,
            section = fightAssistsSection
    )
    default boolean forceAwakenedMode()
    {
        return false;
    }

    // =========================================================================
    // Section 1: Mechanics, Specials & Safe Tiles
    // =========================================================================

    @ConfigItem(
            name = "Highlight Whisperer & Phase",
            keyName = "highlightWhisperer",
            description = "Outlines The Whisperer (and Odd Figure), shifts color by phase, and shows phase/distance labels",
            position = 0,
            section = mechanicsHazardsSection
    )
    default boolean highlightWhisperer()
    {
        return true;
    }

    @ConfigItem(
            name = "Show 3D Projectile Labels",
            keyName = "showProjectileLabels",
            description = "Draws MAGE / RANGE and impact tick countdown labels directly on airborne projectiles",
            position = 1,
            section = mechanicsHazardsSection
    )
    default boolean showProjectileLabels()
    {
        return true;
    }

    @ConfigItem(
            name = "Show Melee Danger Ring",
            keyName = "showMeleeDangerRing",
            description = "Marks the 1-tile ring around The Whisperer where she cancels volleys for a heavy double melee hit",
            position = 2,
            section = mechanicsHazardsSection
    )
    default boolean showMeleeDangerRing()
    {
        return true;
    }

    @ConfigItem(
            name = "Highlight Tentacles & L-Dodge Tiles",
            keyName = "highlightTentaclesAndDodge",
            description = "Highlights active Tentacle convergence lanes and optimal knight-move L-dodge safe tiles",
            position = 3,
            section = mechanicsHazardsSection
    )
    default boolean highlightTentaclesAndDodge()
    {
        return true;
    }

    @ConfigItem(
            name = "Highlight & Memorize Corrupted Seeds",
            keyName = "highlightCorruptedSeeds",
            description = "Memorizes Light Green and Dark Green Corrupted Seeds from 1 tick in the Shadow Realm and draws the shortest step route in the Real World",
            position = 4,
            section = mechanicsHazardsSection
    )
    default boolean highlightCorruptedSeeds()
    {
        return true;
    }

    @ConfigItem(
            name = "Highlight & Memorize Screech Pillars",
            keyName = "highlightScreechPillars",
            description = "Memorizes Floating Column HP from 1 tick in the Shadow Realm and highlights the 2x2 safe zones behind pillars in lowest-to-highest HP order",
            position = 5,
            section = mechanicsHazardsSection
    )
    default boolean highlightScreechPillars()
    {
        return true;
    }

    @ConfigItem(
            name = "Highlight Lost Souls & Venator Targets",
            keyName = "highlightLostSouls",
            description = "Color-codes Lost Souls by chant (Vita/Sanitas/Oratio/Mors) and marks collinear Venator bow ricochet endpoints",
            position = 6,
            section = mechanicsHazardsSection
    )
    default boolean highlightLostSouls()
    {
        return true;
    }

    @ConfigItem(
            name = "Show 10-Tile Bind-Skip Safe Tiles",
            keyName = "showBindSkipTiles",
            description = "Highlights 10+ tile bind-skip positions around The Whisperer after special attacks",
            position = 7,
            section = mechanicsHazardsSection
    )
    default boolean showBindSkipTiles()
    {
        return true;
    }

    @ConfigItem(
            name = "Emergency Screen Flash Alerts",
            keyName = "screenFlashAlerts",
            description = "Pulses the screen for 0% Sanity, Melee range, unshielded Screech, Tentacle danger, or missing overhead prayer",
            position = 8,
            section = mechanicsHazardsSection
    )
    default boolean screenFlashAlerts()
    {
        return true;
    }

    @Alpha
    @ConfigItem(
            name = "Melee Danger Ring Color",
            keyName = "meleeDangerColor",
            description = "Color for the 1-tile melee danger perimeter around The Whisperer",
            position = 9,
            section = mechanicsHazardsSection
    )
    default Color meleeDangerColor()
    {
        return new Color(255, 70, 50, 150);
    }

    @Alpha
    @ConfigItem(
            name = "Tentacle Hazard Color",
            keyName = "tentacleColor",
            description = "Color for Shadow Tentacles and convergence lanes",
            position = 10,
            section = mechanicsHazardsSection
    )
    default Color tentacleColor()
    {
        return new Color(255, 110, 30);
    }

    @Alpha
    @ConfigItem(
            name = "Safe Dodge Tile Color",
            keyName = "safeTileColor",
            description = "Color for L-movement dodge tiles",
            position = 11,
            section = mechanicsHazardsSection
    )
    default Color safeTileColor()
    {
        return new Color(0, 230, 118);
    }

    @Alpha
    @ConfigItem(
            name = "Light Green Seed Color",
            keyName = "lightSeedColor",
            description = "Color for safe Light Green Corrupted Seeds to step on",
            position = 12,
            section = mechanicsHazardsSection
    )
    default Color lightSeedColor()
    {
        return new Color(80, 255, 100);
    }

    @Alpha
    @ConfigItem(
            name = "Dark Green Seed Color",
            keyName = "darkSeedColor",
            description = "Color for dangerous Dark Green Corrupted Seeds to avoid",
            position = 13,
            section = mechanicsHazardsSection
    )
    default Color darkSeedColor()
    {
        return new Color(255, 45, 75);
    }

    @Alpha
    @ConfigItem(
            name = "Screech Pillar Safe Zone Color",
            keyName = "pillarSafeColor",
            description = "Color for the active 2x2 safe zone behind the target Floating Column",
            position = 14,
            section = mechanicsHazardsSection
    )
    default Color pillarSafeColor()
    {
        return new Color(0, 225, 255);
    }

    @Alpha
    @ConfigItem(
            name = "Bind-Skip Tile Color",
            keyName = "bindSkipColor",
            description = "Color for 10+ tile post-special bind-skip positions",
            position = 15,
            section = mechanicsHazardsSection
    )
    default Color bindSkipColor()
    {
        return new Color(185, 95, 255);
    }

    // =========================================================================
    // Section 2: Supply Prep (Bank & GE)
    // =========================================================================

    @ConfigItem(
            name = "Enable Bank Filter Button",
            keyName = "enableBankFilter",
            description = "Adds a 1-click button in the Bank header to filter missing Whisperer trip supplies",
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
            description = "Adds a 1-click button in the Grand Exchange search bar to list missing tradeable Whisperer supplies",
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
            name = "Lassar Travel Method",
            keyName = "travelMethod",
            description = "Travel item for reaching Camdozaal / Lassar Undercity",
            position = 3,
            section = supplyPrepSection
    )
    default TravelMethod travelMethod()
    {
        return TravelMethod.MIND_ALTAR_TABLET;
    }

    @ConfigItem(
            name = "Emergency Teleport",
            keyName = "emergencyTeleport",
            description = "One-click emergency escape / sanity reset teleport item",
            position = 4,
            section = supplyPrepSection
    )
    default EmergencyTeleport emergencyTeleport()
    {
        return EmergencyTeleport.HOUSE_TABLET;
    }

    @ConfigItem(
            name = "Magic Boost Item",
            keyName = "magicBoostType",
            description = "Magic boost heart or potion per trip",
            position = 5,
            section = supplyPrepSection
    )
    default MagicBoostType magicBoostType()
    {
        return MagicBoostType.FORGOTTEN_BREW;
    }

    @Range(min = 0, max = 6)
    @ConfigItem(
            name = "Magic Boost Potion Count",
            keyName = "magicBoostCount",
            description = "Number of boost potions per trip (ignored for Saturated/Imbued heart)",
            position = 6,
            section = supplyPrepSection
    )
    default int magicBoostCount()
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
        return 6;
    }

    @Range(min = 0, max = 6)
    @ConfigItem(
            name = "Prayer Regeneration(4) Count",
            keyName = "prayerRegenCount",
            description = "Optional Prayer regeneration potion(4) count for extended post-quest trips",
            position = 9,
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
            description = "Optional Saradomin brew(4) count for quest learning or Awakened attempts",
            position = 10,
            section = supplyPrepSection
    )
    default int saradominBrewCount()
    {
        return 0;
    }

    @ConfigItem(
            name = "Stamina Potion",
            keyName = "staminaPotion",
            description = "Optional Stamina potion(4) for running during Enrage and Corrupted Seeds",
            position = 11,
            section = supplyPrepSection
    )
    default StaminaPotionType staminaPotion()
    {
        return StaminaPotionType.NONE;
    }

    @ConfigItem(
            name = "Primary Food Type",
            keyName = "foodType",
            description = "Primary hard food to bring for The Whisperer",
            position = 12,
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
            position = 13,
            section = supplyPrepSection
    )
    default int foodCount()
    {
        return 8;
    }

    @Range(min = 0, max = 16)
    @ConfigItem(
            name = "Cooked Karambwan Count",
            keyName = "karambwanCount",
            description = "Number of 2-tick Cooked Karambwans for combo-eating",
            position = 14,
            section = supplyPrepSection
    )
    default int karambwanCount()
    {
        return 4;
    }

    @ConfigItem(
            name = "Lost Souls Ranged Switch",
            keyName = "soulsWeaponSwitch",
            description = "Optional fast Ranged weapon to include in supply prep for Soul Siphon",
            position = 15,
            section = supplyPrepSection
    )
    default SoulsWeaponSwitch soulsWeaponSwitch()
    {
        return SoulsWeaponSwitch.NONE;
    }

    @ConfigItem(
            name = "Spellbook Prep",
            keyName = "spellbookPrep",
            description = "Rune pouch and spell runes to include for your chosen spellbook",
            position = 16,
            section = supplyPrepSection
    )
    default SpellbookPrep spellbookPrep()
    {
        return SpellbookPrep.ARCEUUS_THRALLS;
    }

    @ConfigItem(
            name = "Include Awakener's Orb",
            keyName = "includeAwakenersOrb",
            description = "Include 1 Awakener's orb in supply checks for Awakened Whisperer attempts",
            position = 17,
            section = supplyPrepSection
    )
    default boolean includeAwakenersOrb()
    {
        return false;
    }

    // =========================================================================
    // Section 3: Display & Audio
    // =========================================================================

    @ConfigItem(
            name = "Show HUD Panel",
            keyName = "showHudOverlay",
            description = "Displays the status HUD panel during Whisperer fights and Bank/GE supply prep",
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
            description = "Plays an audio alert for special attacks, Enrage, low sanity, or melee range danger",
            position = 2,
            section = displayAudioSection
    )
    default boolean soundAlerts()
    {
        return true;
    }

    @Range(min = 5, max = 80)
    @ConfigItem(
            name = "Low Sanity Threshold (%)",
            keyName = "lowSanityThreshold",
            description = "Sanity percentage that triggers a low-sanity audio alert",
            position = 3,
            section = displayAudioSection
    )
    default int lowSanityThreshold()
    {
        return 30;
    }

    @ConfigItem(
            name = "Low Prayer Sound Alert",
            keyName = "lowPrayerSoundAlert",
            description = "Plays an audio alert when Prayer drops to or below threshold during combat",
            position = 4,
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
            position = 5,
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
            position = 6,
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
            position = 7,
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
            position = 8,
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
            position = 9,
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
            position = 10,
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
        MAGIC("Magic (Augury / Mystic Might)"),
        RANGED("Ranged (Rigour / Eagle Eye)");

        private final String displayName;

        @Override
        public String toString()
        {
            return displayName;
        }
    }

    @Getter
    @RequiredArgsConstructor
    enum ThrallStyle
    {
        MAGIC("Magic (Ghost)", ThrallType.MAGIC),
        RANGED("Ranged (Skeleton)", ThrallType.RANGED),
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
        MIND_ALTAR_TABLET(
                "Mind altar teleport (tablet)",
                ItemID.TELETAB_MIND_ALTAR,
                new int[]{ItemID.TELETAB_MIND_ALTAR},
                true,
                true
        ),
        RING_OF_SHADOWS(
                "Ring of shadows (Sirenic tablet)",
                ItemID.RING_OF_SHADOWS,
                new int[]{ItemID.RING_OF_SHADOWS, ItemID.RING_OF_SHADOWS_UNCHARGED},
                false,
                false
        ),
        LASSAR_TABLET(
                "Lassar teleport (tablet)",
                ItemID.TABLET_LASSAR,
                new int[]{ItemID.TABLET_LASSAR},
                true,
                true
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
    enum MagicBoostType
    {
        SATURATED_HEART(
                "Saturated heart",
                ItemID.SATURATED_HEART,
                new int[]{ItemID.SATURATED_HEART},
                false,
                false
        ),
        IMBUED_HEART(
                "Imbued heart",
                ItemID.IMBUED_HEART,
                new int[]{ItemID.IMBUED_HEART},
                false,
                false
        ),
        FORGOTTEN_BREW(
                "Forgotten brew(4)",
                ItemID._4DOSEFORGOTTENBREW,
                new int[]{
                        ItemID._4DOSEFORGOTTENBREW,
                        ItemID._3DOSEFORGOTTENBREW,
                        ItemID._2DOSEFORGOTTENBREW,
                        ItemID._1DOSEFORGOTTENBREW
                },
                true,
                true
        ),
        ANCIENT_BREW(
                "Ancient brew(4)",
                ItemID._4DOSEANCIENTBREW,
                new int[]{
                        ItemID._4DOSEANCIENTBREW,
                        ItemID._3DOSEANCIENTBREW,
                        ItemID._2DOSEANCIENTBREW,
                        ItemID._1DOSEANCIENTBREW
                },
                true,
                true
        ),
        DIVINE_MAGIC(
                "Divine magic potion(4)",
                ItemID._4DOSEDIVINEMAGIC,
                new int[]{
                        ItemID._4DOSEDIVINEMAGIC,
                        ItemID._3DOSEDIVINEMAGIC,
                        ItemID._2DOSEDIVINEMAGIC,
                        ItemID._1DOSEDIVINEMAGIC
                },
                true,
                true
        ),
        NONE("None", -1, new int[0], false, false);

        private final String displayName;
        private final int primaryItemId;
        private final int[] acceptedIds;
        private final boolean potion;
        private final boolean scalesWithBatch;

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
        STAMINA_4(
                "Stamina potion(4)",
                ItemID._4DOSESTAMINA,
                new int[]{
                        ItemID._4DOSESTAMINA,
                        ItemID._3DOSESTAMINA,
                        ItemID._2DOSESTAMINA,
                        ItemID._1DOSESTAMINA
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
        DARK_CRAB("Dark crab", ItemID.DARK_CRAB),
        BLUEFIN("Bluefin", ItemID.BLUEFIN),
        SHARK("Shark", ItemID.SHARK);

        private final String displayName;
        private final int itemId;

        @Override
        public String toString()
        {
            return displayName;
        }
    }

    @Getter
    @RequiredArgsConstructor
    enum SoulsWeaponSwitch
    {
        NONE("None", -1, new int[0], false),
        VENATOR_BOW(
                "Venator bow",
                ItemID.VENATOR_BOW,
                new int[]{ItemID.VENATOR_BOW, ItemID.VENATOR_BOW_UNCHARGED, ItemID.VENATOR_BOW_ORNAMENT},
                true
        ),
        TOXIC_BLOWPIPE(
                "Toxic blowpipe",
                ItemID.TOXIC_BLOWPIPE_LOADED,
                new int[]{
                        ItemID.TOXIC_BLOWPIPE_LOADED,
                        ItemID.TOXIC_BLOWPIPE,
                        ItemID.TOXIC_BLOWPIPE_LOADED_ORNAMENT,
                        ItemID.TOXIC_BLOWPIPE_ORNAMENT
                },
                true
        ),
        BLISTERWOOD_STAKE(
                "Blisterwood stake",
                ItemID.BLISTERWOOD_STAKE,
                new int[]{ItemID.BLISTERWOOD_STAKE},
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
    enum SpellbookPrep
    {
        ARCEUUS_THRALLS("Arceuus (Thralls + Death Charge)"),
        ANCIENT_ICE("Ancient Magicks (Ice spells)"),
        STANDARD_EARTH("Standard (Earth spells + Bind)"),
        NONE("None");

        private final String displayName;

        @Override
        public String toString()
        {
            return displayName;
        }
    }
}
