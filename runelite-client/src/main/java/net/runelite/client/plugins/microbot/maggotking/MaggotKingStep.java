package net.runelite.client.plugins.microbot.maggotking;

import lombok.Builder;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Value;
import net.runelite.api.coords.WorldPoint;

/**
 * End-to-end progression state machine covering pre-fight Aranei scout rescue,
 * Sangvesti bank chest construction, optional 73-Agility Pillar rubble clearing,
 * quick travel, lair entry, boss combat, corpse looting, and death recovery.
 */
@Getter
@RequiredArgsConstructor
public enum MaggotKingStep
{
    PREPARE_SCOUT_AND_CHEST_SUPPLIES(
            "Prepare Scout & Bank Chest",
            "Grab Drakan's medallion, build mats, hammer, saw & food"
    ),
    TELEPORT_TO_CASTLE_DRAKAN(
            "Teleport to Castle Drakan",
            "Use Drakan's medallion -> Ver Sinhaza / Castle Drakan"
    ),
    ENTER_VAMPYRIUM_PORTAL(
            "Enter Vampyrium Portal",
            "Click the Portal at Castle Drakan (3161, 7711)"
    ),
    TRAVEL_TO_ARANEI_SCOUT(
            "Run to Aranei Scout",
            "Head SE past Sangvesti to (2658, 7792)"
    ),
    RESCUE_ARANEI_SCOUT(
            "Rescue Aranei Scout",
            "Kill 3x Sanguidae (typeless), then talk to Aranei"
    ),
    BUILD_SANGVESTI_BANK_CHEST(
            "Build Sangvesti Bank Chest",
            "Return to Sangvesti (2576, 7833) & Build (70 Con)"
    ),
    CLEAR_PILLAR_RUBBLE(
            "Clear Pillar Rubble (Opt.)",
            "Mine Rubble at (2572, 7794) for 73 Agility shortcut"
    ),
    BANK_AND_RESTOCK(
            "Bank & Restock",
            "Use Sangvesti Bank Chest & Altar before boss trip"
    ),
    FOLLOW_WEST_ARANEI_SCOUT(
            "Quick Travel East",
            "Click Follow on West Aranei scout (2577, 7818)"
    ),
    TRAVEL_TO_LAIR(
            "Enter Maggot King Lair",
            "Use NORTHERN bush (64 Agil) -> Darkwood trees"
    ),
    FIGHT_MAGGOT_KING(
            "Fight Maggot King",
            "Dodge bile/carrion/slams, bow airborne larvae, Pray OFF on Screech"
    ),
    LOOT_CORPSE(
            "Loot Maggot King Corpse",
            "Choose Open-stomach (loot) or Take-eggs (pet hunt)"
    ),
    RECOVER_GRAVESTONE(
            "Recover Gravestone",
            "Gravestone is at lair entrance (or pay Death Helper Aranei)"
    );

    private final String title;
    private final String defaultInstruction;

    @Value
    @Builder
    public static class ProgressionContext
    {
        boolean inVampyrium;
        boolean inInstance;
        boolean inLairRegion;
        boolean bossAlive;
        boolean corpsePresent;
        @Builder.Default
        boolean bossDying = false;
        @Builder.Default
        boolean waitingForRespawn = false;
        boolean bankOpen;
        boolean scoutSavedVarbit;
        boolean scoutTalkedAfterVarbit;
        boolean observedScoutUnlocked;
        boolean bankChestBuiltVarbit;
        boolean observedBankChestBuilt;
        boolean pillarRubbleCleared;
        boolean includePillarShortcutStep;
        int agilityLevel;
        boolean hasPickaxe;
        boolean hasMissingScoutOrChestSupplies;
        boolean hasMissingBossSupplies;
        boolean bulliedScoutOrSanguidaeVisible;
        boolean recentlyDiedInLair;
        WorldPoint playerWorldPoint;

        public boolean isScoutUnlocked()
        {
            return (scoutSavedVarbit && scoutTalkedAfterVarbit) || observedScoutUnlocked;
        }

        public boolean isBankChestBuilt()
        {
            return bankChestBuiltVarbit || observedBankChestBuilt;
        }
    }

    /**
     * Pure step resolver evaluated from client-thread-cached world and varbit state.
     */
    public static MaggotKingStep resolveStep(ProgressionContext ctx)
    {
        if (ctx == null)
        {
            return PREPARE_SCOUT_AND_CHEST_SUPPLIES;
        }

        WorldPoint pos = ctx.getPlayerWorldPoint();
        boolean nearCastleDrakan = pos != null
                && pos.getPlane() == MaggotKingIds.CASTLE_DRAKAN_PORTAL.getPlane()
                && pos.distanceTo2D(MaggotKingIds.CASTLE_DRAKAN_PORTAL) <= 25;

        // Instanced lair states always take top priority while inside the arena
        if (ctx.isInInstance() && (ctx.isBossAlive() || ctx.isCorpsePresent() || ctx.isBossDying() || ctx.isWaitingForRespawn() || ctx.isInLairRegion()))
        {
            return (!ctx.isBossAlive() && (ctx.isCorpsePresent() || ctx.isBossDying() || ctx.isWaitingForRespawn()))
                    ? LOOT_CORPSE
                    : FIGHT_MAGGOT_KING;
        }

        if (ctx.isRecentlyDiedInLair())
        {
            return RECOVER_GRAVESTONE;
        }

        // Stage 1: Unlock quick travel by rescuing the Aranei scout SE of Sangvesti
        if (!ctx.isScoutUnlocked())
        {
            if (ctx.isInVampyrium())
            {
                boolean nearRescue = pos != null
                        && pos.getPlane() == MaggotKingIds.ARANEI_SCOUT_RESCUE.getPlane()
                        && pos.distanceTo2D(MaggotKingIds.ARANEI_SCOUT_RESCUE) <= 16;
                if (ctx.isBulliedScoutOrSanguidaeVisible() || nearRescue || ctx.isScoutSavedVarbit())
                {
                    return RESCUE_ARANEI_SCOUT;
                }
                return TRAVEL_TO_ARANEI_SCOUT;
            }
            if (ctx.isHasMissingScoutOrChestSupplies() && !nearCastleDrakan)
            {
                return PREPARE_SCOUT_AND_CHEST_SUPPLIES;
            }
            if (ctx.isBankOpen() && ctx.isHasMissingScoutOrChestSupplies())
            {
                return PREPARE_SCOUT_AND_CHEST_SUPPLIES;
            }
            return nearCastleDrakan ? ENTER_VAMPYRIUM_PORTAL : TELEPORT_TO_CASTLE_DRAKAN;
        }

        // Stage 2: Build the Sangvesti bank chest right after rescuing the scout
        if (!ctx.isBankChestBuilt())
        {
            if (!ctx.isInVampyrium())
            {
                if (ctx.isHasMissingScoutOrChestSupplies())
                {
                    return PREPARE_SCOUT_AND_CHEST_SUPPLIES;
                }
                return nearCastleDrakan ? ENTER_VAMPYRIUM_PORTAL : TELEPORT_TO_CASTLE_DRAKAN;
            }
            if (ctx.isBankOpen() && ctx.isHasMissingScoutOrChestSupplies())
            {
                return PREPARE_SCOUT_AND_CHEST_SUPPLIES;
            }
            return BUILD_SANGVESTI_BANK_CHEST;
        }

        // Optional Stage 2b: Clear rubble south of the 73-Agility Pillar shortcut with a pickaxe
        if (ctx.isIncludePillarShortcutStep()
                && !ctx.isPillarRubbleCleared()
                && ctx.getAgilityLevel() >= MaggotKingIds.PILLAR_AGILITY_REQ
                && ctx.isHasPickaxe()
                && ctx.isInVampyrium())
        {
            return CLEAR_PILLAR_RUBBLE;
        }

        // Stage 3: Boss supply prep, quick travel, and lair entry
        if (ctx.isBankOpen() || ctx.isHasMissingBossSupplies())
        {
            return BANK_AND_RESTOCK;
        }

        if (!ctx.isInVampyrium())
        {
            return nearCastleDrakan ? ENTER_VAMPYRIUM_PORTAL : TELEPORT_TO_CASTLE_DRAKAN;
        }

        if (pos != null && pos.getX() >= MaggotKingIds.EAST_SIDE_X_THRESHOLD)
        {
            return TRAVEL_TO_LAIR;
        }

        return FOLLOW_WEST_ARANEI_SCOUT;
    }

    /**
     * Returns contextual sub-instructions for multi-action steps like scout rescue and chest building.
     */
    public static String describeSubAction(MaggotKingStep step, ProgressionContext ctx, int sanguidaeAliveCount)
    {
        if (step == null || ctx == null)
        {
            return "";
        }
        WorldPoint pos = ctx.getPlayerWorldPoint();
        switch (step)
        {
            case RESCUE_ARANEI_SCOUT:
                if (sanguidaeAliveCount > 0)
                {
                    return "Kill " + sanguidaeAliveCount + "x Sanguidae (typeless, cannot pray)";
                }
                return "Talk to Aranei scout to unlock quick travel!";
            case BUILD_SANGVESTI_BANK_CHEST:
                if (pos != null && pos.getX() >= MaggotKingIds.EAST_SIDE_X_THRESHOLD)
                {
                    return "Click 'Sangvesti' on East Aranei scout (2655, 7817)";
                }
                if (ctx.isHasMissingScoutOrChestSupplies())
                {
                    return "Missing build mats/tools: 1x Magic stone, 2x Cupronickel, 2x Addy, 4x Ironwood, Hammer, Saw";
                }
                return "Left-click Build on Bank chest space (2576, 7833)";
            case CLEAR_PILLAR_RUBBLE:
                return "Mine Rubble (61120) south of Pillar (2572, 7794)";
            case TRAVEL_TO_LAIR:
                return "Take NORTH bush (64 Agil) — skip South bush (Ancient feral vyre)";
            case FOLLOW_WEST_ARANEI_SCOUT:
                return "Click Follow on West Aranei scout (2577, 7818) -> East entrance";
            case LOOT_CORPSE:
                if (ctx.isBossDying())
                {
                    return "Boss defeated — wait for corpse to spawn";
                }
                if (!ctx.isCorpsePresent() && ctx.isWaitingForRespawn())
                {
                    return "Boss respawning — prep prayers & gear";
                }
                return step.getDefaultInstruction();
            default:
                return step.getDefaultInstruction();
        }
    }
}
