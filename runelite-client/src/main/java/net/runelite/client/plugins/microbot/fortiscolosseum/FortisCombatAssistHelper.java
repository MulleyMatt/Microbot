package net.runelite.client.plugins.microbot.fortiscolosseum;

import lombok.Value;
import net.runelite.api.Client;
import net.runelite.api.Menu;
import net.runelite.api.MenuAction;
import net.runelite.api.MenuEntry;
import net.runelite.api.Prayer;
import net.runelite.api.Skill;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.VarPlayerID;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.plugins.microbot.helpercommon.HelperClientInvoker;
import net.runelite.client.plugins.microbot.helpercommon.HelperConsumableManager;
import net.runelite.client.plugins.microbot.helpercommon.HelperGearSwitcher;
import net.runelite.client.plugins.microbot.helpercommon.HelperHumanizationProfile;
import net.runelite.client.plugins.microbot.helpercommon.HelperMicroAssistDispatcher;
import net.runelite.client.plugins.microbot.helpercommon.HelperPrayerDebouncer;
import net.runelite.client.plugins.microbot.util.magic.Rs2Spellbook;
import net.runelite.client.plugins.microbot.util.magic.thralls.Rs2Thrall;
import net.runelite.client.plugins.microbot.util.magic.thralls.ThrallType;
import net.runelite.client.plugins.microbot.util.prayer.Rs2Prayer;
import net.runelite.client.plugins.microbot.util.prayer.Rs2PrayerEnum;
import net.runelite.client.util.Text;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;

/**
 * Package-private helper housing pure combat assist logic, consumable planning/dispatch,
 * thrall selection, weapon range/prayer mapping, and menu entry swaps for Fortis Colosseum.
 */
final class FortisCombatAssistHelper
{
    static final int[] THRALL_WIDGET_IDS = {
            InterfaceID.MagicSpellbook.RESURRECT_LESSER_GHOST,
            InterfaceID.MagicSpellbook.RESURRECT_LESSER_SKELETON,
            InterfaceID.MagicSpellbook.RESURRECT_LESSER_ZOMBIE,
            InterfaceID.MagicSpellbook.RESURRECT_SUPERIOR_GHOST,
            InterfaceID.MagicSpellbook.RESURRECT_SUPERIOR_SKELETON,
            InterfaceID.MagicSpellbook.RESURRECT_SUPERIOR_ZOMBIE,
            InterfaceID.MagicSpellbook.RESURRECT_GREATER_GHOST,
            InterfaceID.MagicSpellbook.RESURRECT_GREATER_SKELETON,
            InterfaceID.MagicSpellbook.RESURRECT_GREATER_ZOMBIE
    };

    static final int[] ALL_CACHE_WIDGET_IDS = {
            InterfaceID.MagicSpellbook.RESURRECT_LESSER_GHOST,
            InterfaceID.MagicSpellbook.RESURRECT_LESSER_SKELETON,
            InterfaceID.MagicSpellbook.RESURRECT_LESSER_ZOMBIE,
            InterfaceID.MagicSpellbook.RESURRECT_SUPERIOR_GHOST,
            InterfaceID.MagicSpellbook.RESURRECT_SUPERIOR_SKELETON,
            InterfaceID.MagicSpellbook.RESURRECT_SUPERIOR_ZOMBIE,
            InterfaceID.MagicSpellbook.RESURRECT_GREATER_GHOST,
            InterfaceID.MagicSpellbook.RESURRECT_GREATER_SKELETON,
            InterfaceID.MagicSpellbook.RESURRECT_GREATER_ZOMBIE,
            InterfaceID.Wornitems.SLOT1,
            InterfaceID.Wornitems.SLOT4,
            InterfaceID.Wornitems.SLOT7,
            InterfaceID.Wornitems.SLOT9,
            InterfaceID.Wornitems.SLOT10
    };

    private FortisCombatAssistHelper()
    {
    }

    @Value
    static class ConsumableTickResult
    {
        static final ConsumableTickResult NONE = new ConsumableTickResult(false, -1);

        boolean consumed;
        int highlightSlot;
    }

    static ConsumableTickResult processConsumables(
            Client client,
            ClientThread clientThread,
            FortisColosseumConfig config,
            HelperConsumableManager consumableManager,
            FortisHumanizer fortisHumanizer,
            HelperClientInvoker clientInvoker,
            HelperMicroAssistDispatcher assistDispatcher,
            List<HelperGearSwitcher.InventoryItemSnapshot> inventory,
            FortisWaveHandler.WaveStateSnapshot snap,
            int tick,
            HelperHumanizationProfile profile,
            BooleanSupplier activeGuard)
    {
        if (!HelperPrayerDebouncer.isPlayerAlive(client)
                || snap.isIntermissionOpen()
                || snap.isBlockingUiOpen())
        {
            return ConsumableTickResult.NONE;
        }

        int currentHp = client.getBoostedSkillLevel(Skill.HITPOINTS);
        int maxHp = client.getRealSkillLevel(Skill.HITPOINTS);
        int currentPrayer = client.getBoostedSkillLevel(Skill.PRAYER);
        int maxPrayer = client.getRealSkillLevel(Skill.PRAYER);
        int maxCombatDrain = computeMaxCombatStatDrain(client);
        int poisonVarp = client.getVarpValue(VarPlayerID.POISON);

        int effectiveEatHp = fortisHumanizer.getEffectiveEatHp(
                config.eatAtHp(), maxHp, profile, config.fuzzConsumableThresholds());
        int effectivePrayerThreshold = fortisHumanizer.getEffectivePrayerThreshold(
                config.drinkPrayerAtPoints(), maxPrayer, profile, config.fuzzConsumableThresholds());

        HelperConsumableManager.ConsumableInput input = HelperConsumableManager.ConsumableInput.builder()
                .active(true)
                .playerAlive(true)
                .blockingUiOpen(false)
                .inventory(inventory)
                .currentHp(currentHp)
                .maxHp(maxHp)
                .currentPrayer(currentPrayer)
                .maxPrayer(maxPrayer)
                .maxCombatStatDrain(maxCombatDrain)
                .poisonVarp(poisonVarp)
                .currentTick(tick)
                .autoEatFood(config.autoEatFood())
                .eatAtHp(effectiveEatHp)
                .comboEatAtHp(config.comboEatAtHp())
                .preferredFoodId(-1)
                .useSaradominBrews(config.useSaradominBrews())
                .preferBrewsFirst(false)
                .autoRestorePrayer(config.autoDrinkPrayer())
                .prayerThreshold(effectivePrayerThreshold)
                .autoBrewRestorePairing(config.autoBrewRestorePairing())
                .brewSipsPerRestore(config.brewSipsPerRestore())
                .autoDrinkAntiVenom(false)
                .autoDrinkStamina(false)
                .build();

        List<HelperConsumableManager.ConsumableAction> actions = consumableManager.planTickActions(input);
        int highlightSlot = actions.isEmpty() ? -1 : actions.get(0).getSlot();
        if (actions.isEmpty())
        {
            return ConsumableTickResult.NONE;
        }

        if (!profile.isEnabled())
        {
            consumableManager.tryConsumeTick(client, clientInvoker, input);
        }
        else if (actions.size() > 1)
        {
            // Multi-item emergency combo-eat in one tick without cancelling earlier actions
            for (HelperConsumableManager.ConsumableAction action : actions)
            {
                String target = "<col=ff9040>" + action.getItemName() + "</col>";
                assistDispatcher.invokeImmediateScatteredInventoryAction(
                        client,
                        fortisHumanizer.getCore(),
                        profile,
                        action.getSlot(),
                        action.getItemId(),
                        action.getOption(),
                        target,
                        action.getIdentifier()
                );
                consumableManager.recordExecutedAction(action, tick);
            }
        }
        else
        {
            HelperConsumableManager.ConsumableAction action = actions.get(0);
            boolean critical = (config.comboEatAtHp() > 0 && currentHp <= config.comboEatAtHp())
                    || action.getType() == HelperConsumableManager.ActionType.HARD_FOOD;
            int delayMs = fortisHumanizer.sampleConsumableDelayMs(profile, critical);
            consumableManager.recordExecutedAction(action, tick);
            assistDispatcher.scheduleInventoryAction(
                    client,
                    clientThread,
                    fortisHumanizer.getCore(),
                    profile,
                    action.getSlot(),
                    action.getItemId(),
                    action.getItemName(),
                    action.getOption(),
                    action.getIdentifier(),
                    delayMs,
                    activeGuard
            );
        }

        for (HelperConsumableManager.ConsumableAction action : actions)
        {
            if (action.getType() == HelperConsumableManager.ActionType.HARD_FOOD
                    || action.getType() == HelperConsumableManager.ActionType.SARADOMIN_BREW
                    || action.getType() == HelperConsumableManager.ActionType.KARAMBWAN)
            {
                fortisHumanizer.invalidateEatThreshold();
            }
            if (action.getType() == HelperConsumableManager.ActionType.PRAYER_RESTORE
                    || action.getType() == HelperConsumableManager.ActionType.STAT_RESTORE)
            {
                fortisHumanizer.invalidatePrayerThreshold();
            }
        }
        return new ConsumableTickResult(true, highlightSlot);
    }

    static int computeMaxCombatStatDrain(Client client)
    {
        int maxDrain = 0;
        Skill[] skills = {Skill.ATTACK, Skill.STRENGTH, Skill.DEFENCE, Skill.RANGED, Skill.MAGIC};
        for (Skill skill : skills)
        {
            int drain = client.getRealSkillLevel(skill) - client.getBoostedSkillLevel(skill);
            if (drain > maxDrain)
            {
                maxDrain = drain;
            }
        }
        return maxDrain;
    }

    static boolean hasAnyActivePrayer(Client client)
    {
        if (client == null)
        {
            return false;
        }
        for (Rs2PrayerEnum prayer : Rs2PrayerEnum.values())
        {
            if (HelperPrayerDebouncer.isPrayerActive(client, prayer))
            {
                return true;
            }
        }
        return false;
    }

    static FortisFremennikGearSwitcher.FremStyle fremStyleForNpcId(int npcId)
    {
        if (npcId == FortisColosseumConstants.NPC_WARBANDER_BERSERKER)
        {
            return FortisFremennikGearSwitcher.FremStyle.MAGIC;
        }
        if (npcId == FortisColosseumConstants.NPC_WARBANDER_SEER)
        {
            return FortisFremennikGearSwitcher.FremStyle.RANGED;
        }
        if (npcId == FortisColosseumConstants.NPC_WARBANDER_ARCHER)
        {
            return FortisFremennikGearSwitcher.FremStyle.MELEE;
        }
        return null;
    }

    static boolean shouldAttemptThrallCast(
            boolean combatActive,
            int waveNumber,
            boolean solPresent,
            boolean thrallActiveOrCooldown,
            int spellbookVarbit,
            boolean hasBookOfTheDead,
            int currentTick,
            int lastCastTick)
    {
        if (!combatActive || waveNumber >= 12 || solPresent || thrallActiveOrCooldown)
        {
            return false;
        }
        if (spellbookVarbit != Rs2Spellbook.ARCEUUS.getValue() || !hasBookOfTheDead)
        {
            return false;
        }
        return currentTick - lastCastTick >= FortisColosseumPlugin.THRALL_RECAST_DEBOUNCE_TICKS;
    }

    static List<Rs2Thrall> getThrallsByPriority(ThrallType type)
    {
        if (type == null)
        {
            return Collections.emptyList();
        }
        switch (type)
        {
            case MAGIC:
                return Arrays.asList(Rs2Thrall.GREATER_GHOST, Rs2Thrall.SUPERIOR_GHOST, Rs2Thrall.LESSER_GHOST);
            case RANGED:
                return Arrays.asList(Rs2Thrall.GREATER_SKELETON, Rs2Thrall.SUPERIOR_SKELETON, Rs2Thrall.LESSER_SKELETON);
            case MELEE:
                return Arrays.asList(Rs2Thrall.GREATER_ZOMBIE, Rs2Thrall.SUPERIOR_ZOMBIE, Rs2Thrall.LESSER_ZOMBIE);
            default:
                return Collections.emptyList();
        }
    }

    static int getThrallPrayerCost(Rs2Thrall thrall)
    {
        if (thrall == null)
        {
            return Integer.MAX_VALUE;
        }
        switch (thrall)
        {
            case LESSER_GHOST:
            case LESSER_SKELETON:
            case LESSER_ZOMBIE:
                return 2;
            case SUPERIOR_GHOST:
            case SUPERIOR_SKELETON:
            case SUPERIOR_ZOMBIE:
                return 4;
            case GREATER_GHOST:
            case GREATER_SKELETON:
            case GREATER_ZOMBIE:
                return 6;
            default:
                return Integer.MAX_VALUE;
        }
    }

    static Rs2Thrall resolveBestThrall(
            ThrallType type,
            int boostedMagicLevel,
            int boostedPrayerPoints,
            Predicate<Rs2Thrall> runeCheck)
    {
        for (Rs2Thrall candidate : getThrallsByPriority(type))
        {
            if (boostedMagicLevel >= candidate.getRequiredLevel()
                    && boostedPrayerPoints >= getThrallPrayerCost(candidate)
                    && (runeCheck == null || runeCheck.test(candidate)))
            {
                return candidate;
            }
        }
        return null;
    }

    static int thrallToComponentId(Rs2Thrall thrall)
    {
        if (thrall == null)
        {
            return -1;
        }
        switch (thrall)
        {
            case LESSER_GHOST:
                return InterfaceID.MagicSpellbook.RESURRECT_LESSER_GHOST;
            case LESSER_SKELETON:
                return InterfaceID.MagicSpellbook.RESURRECT_LESSER_SKELETON;
            case LESSER_ZOMBIE:
                return InterfaceID.MagicSpellbook.RESURRECT_LESSER_ZOMBIE;
            case SUPERIOR_GHOST:
                return InterfaceID.MagicSpellbook.RESURRECT_SUPERIOR_GHOST;
            case SUPERIOR_SKELETON:
                return InterfaceID.MagicSpellbook.RESURRECT_SUPERIOR_SKELETON;
            case SUPERIOR_ZOMBIE:
                return InterfaceID.MagicSpellbook.RESURRECT_SUPERIOR_ZOMBIE;
            case GREATER_GHOST:
                return InterfaceID.MagicSpellbook.RESURRECT_GREATER_GHOST;
            case GREATER_SKELETON:
                return InterfaceID.MagicSpellbook.RESURRECT_GREATER_SKELETON;
            case GREATER_ZOMBIE:
                return InterfaceID.MagicSpellbook.RESURRECT_GREATER_ZOMBIE;
            default:
                return -1;
        }
    }

    static Rs2PrayerEnum toRs2PrayerEnum(Prayer prayer)
    {
        if (prayer == null)
        {
            return null;
        }
        switch (prayer)
        {
            case PROTECT_FROM_MAGIC:
                return Rs2PrayerEnum.PROTECT_MAGIC;
            case PROTECT_FROM_MISSILES:
                return Rs2PrayerEnum.PROTECT_RANGE;
            case PROTECT_FROM_MELEE:
                return Rs2PrayerEnum.PROTECT_MELEE;
            default:
                return null;
        }
    }

    static Rs2PrayerEnum resolveBestOffensivePrayer(int weaponId, String weaponName)
    {
        if (weaponId <= 0 && (weaponName == null || weaponName.isEmpty()))
        {
            return null;
        }
        String lower = weaponName != null ? weaponName.toLowerCase(Locale.ROOT) : "";
        for (int id : FortisColosseumConstants.BOWFA_IDS)
        {
            if (weaponId == id)
            {
                return Rs2Prayer.getBestRangePrayer();
            }
        }
        for (int id : FortisColosseumConstants.SANGUINESTI_STAFF_IDS)
        {
            if (weaponId == id)
            {
                return Rs2Prayer.getBestMagePrayer();
            }
        }
        if (lower.contains("bow") || lower.contains("blowpipe") || lower.contains("crossbow"))
        {
            return Rs2Prayer.getBestRangePrayer();
        }
        if (lower.contains("staff") || lower.contains("trident") || lower.contains("wand") || lower.contains("sceptre"))
        {
            return Rs2Prayer.getBestMagePrayer();
        }
        return Rs2Prayer.getBestMeleePrayer();
    }

    static int estimateBaseWeaponRange(int weaponId, String weaponName)
    {
        for (int id : FortisColosseumConstants.BOWFA_IDS)
        {
            if (weaponId == id)
            {
                return 10;
            }
        }
        if (weaponId == ItemID.NOXIOUS_HALBERD)
        {
            return 2;
        }
        String lower = weaponName != null ? weaponName.toLowerCase(Locale.ROOT) : "";
        if (lower.contains("bow of faerdhinen") || lower.contains("twisted bow"))
        {
            return 10;
        }
        if (lower.contains("venator bow"))
        {
            return 6;
        }
        if (lower.contains("blowpipe"))
        {
            return 5;
        }
        if (lower.contains("sanguinesti") || lower.contains("trident"))
        {
            return 7;
        }
        if (lower.contains("halberd"))
        {
            return 2;
        }
        return 1;
    }

    static boolean swapWalkHereOverNpcs(Menu root)
    {
        if (root == null)
        {
            return false;
        }
        MenuEntry[] entries = root.getMenuEntries();
        if (entries == null || entries.length < 2)
        {
            return false;
        }
        int topIdx = entries.length - 1;
        MenuEntry topEntry = entries[topIdx];
        if (topEntry == null || topEntry.getNpc() == null || topEntry.getType() == MenuAction.WALK)
        {
            return false;
        }
        int walkIdx = -1;
        for (int i = topIdx - 1; i >= 0; i--)
        {
            if (entries[i] != null && entries[i].getType() == MenuAction.WALK)
            {
                walkIdx = i;
                break;
            }
        }
        if (walkIdx < 0)
        {
            return false;
        }
        entries[topIdx] = entries[walkIdx];
        entries[walkIdx] = topEntry;
        root.setMenuEntries(entries);
        return true;
    }

    static boolean prioritizeFremennikAttack(Menu root)
    {
        if (root == null)
        {
            return false;
        }
        MenuEntry[] entries = root.getMenuEntries();
        if (entries == null || entries.length < 2)
        {
            return false;
        }
        int topIdx = entries.length - 1;
        MenuEntry topEntry = entries[topIdx];
        int topRank = fremennikMenuPriority(topEntry);
        if (topRank <= 0)
        {
            return false;
        }
        int bestIdx = topIdx;
        int bestRank = topRank;
        for (int i = topIdx - 1; i >= 0; i--)
        {
            int rank = fremennikMenuPriority(entries[i]);
            if (rank > bestRank)
            {
                bestRank = rank;
                bestIdx = i;
            }
        }
        if (bestIdx == topIdx)
        {
            return false;
        }
        entries[topIdx] = entries[bestIdx];
        entries[bestIdx] = topEntry;
        root.setMenuEntries(entries);
        return true;
    }

    private static int fremennikMenuPriority(MenuEntry entry)
    {
        if (entry == null || entry.getNpc() == null)
        {
            return 0;
        }
        String opt = entry.getOption() != null ? Text.removeTags(entry.getOption()) : "";
        if (!"Attack".equalsIgnoreCase(opt))
        {
            return 0;
        }
        int id = entry.getNpc().getId();
        if (id == FortisColosseumConstants.NPC_WARBANDER_BERSERKER)
        {
            return 3;
        }
        if (id == FortisColosseumConstants.NPC_WARBANDER_SEER)
        {
            return 2;
        }
        if (id == FortisColosseumConstants.NPC_WARBANDER_ARCHER)
        {
            return 1;
        }
        return 0;
    }
}
