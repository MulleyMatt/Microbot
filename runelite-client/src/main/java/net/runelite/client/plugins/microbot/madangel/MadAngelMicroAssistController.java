package net.runelite.client.plugins.microbot.madangel;

import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Client;
import net.runelite.api.EquipmentInventorySlot;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.KeyCode;
import net.runelite.api.Menu;
import net.runelite.api.MenuAction;
import net.runelite.api.MenuEntry;
import net.runelite.api.Prayer;
import net.runelite.api.Skill;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InventoryID;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.plugins.microbot.helpercommon.HelperClientInvoker;
import net.runelite.client.plugins.microbot.helpercommon.HelperConsumableManager;
import net.runelite.client.plugins.microbot.helpercommon.HelperGearSwitcher;
import net.runelite.client.plugins.microbot.helpercommon.HelperHumanizationProfile;
import net.runelite.client.plugins.microbot.helpercommon.HelperHumanizer;
import net.runelite.client.plugins.microbot.helpercommon.HelperMicroAssistDispatcher;
import net.runelite.client.plugins.microbot.helpercommon.HelperPrayerDebouncer;
import net.runelite.client.plugins.microbot.helpercommon.HelperRunePouchUtil;
import net.runelite.client.plugins.microbot.util.magic.Rs2Spellbook;
import net.runelite.client.plugins.microbot.util.magic.Runes;
import net.runelite.client.plugins.microbot.util.prayer.Rs2Prayer;
import net.runelite.client.plugins.microbot.util.prayer.Rs2PrayerEnum;
import net.runelite.client.util.Text;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BooleanSupplier;

/**
 * Coordinates all opt-in humanized silent micro-assists for Mad Angel without hijacking the real mouse cursor:
 * overhead prayers (with urgent 75ms-capped Smite parry & enraged reset-between-strikes), best melee offensive
 * prayer, staggered gear/spec switching (with 2-tick spec role lock and base-armour snapshot), Auto Spec Orb,
 * auto-consumables, Arceuus thralls, Death Charge, and PostMenuSort menu swaps.
 */
@Slf4j
public class MadAngelMicroAssistController
{
    public static final int SMITE_PARRY_MAX_DELAY_MS = 75;
    public static final int DEFAULT_OVERHEAD_MAX_DELAY_MS = 130;
    public static final int SPEC_ORB_DEBOUNCE_TICKS = 2;
    public static final int THRALL_RECAST_DEBOUNCE_TICKS = 3;
    public static final int DEATH_CHARGE_RECAST_DEBOUNCE_TICKS = 3;
    public static final int SPEC_ROLE_LOCK_TICKS = 2;

    private static final String ROLE_LOCK_SPEC = "SPEC";

    @Getter
    private final HelperHumanizer humanizer = new HelperHumanizer();
    @Getter
    private final HelperMicroAssistDispatcher dispatcher = new HelperMicroAssistDispatcher("mad-angel-assist");
    @Getter
    private final HelperPrayerDebouncer prayerDebouncer = new HelperPrayerDebouncer();
    @Getter
    private final HelperGearSwitcher gearSwitcher = new HelperGearSwitcher();
    @Getter
    private final HelperConsumableManager consumableManager = new HelperConsumableManager();
    @Getter
    private final HelperClientInvoker clientInvoker = new HelperClientInvoker();

    private volatile List<Integer> capturedBaseArmourIds;
    private volatile int lastSpecOrbTick = Integer.MIN_VALUE;
    private volatile int lastThrallCastTick = Integer.MIN_VALUE;
    private volatile int lastDeathChargeCastTick = Integer.MIN_VALUE;
    @Getter
    private volatile boolean lastSwitchBlockedTwoHanded;

    public void reset()
    {
        dispatcher.cancelAllPending();
        prayerDebouncer.reset();
        gearSwitcher.reset();
        consumableManager.reset();
        capturedBaseArmourIds = null;
        lastSpecOrbTick = Integer.MIN_VALUE;
        lastThrallCastTick = Integer.MIN_VALUE;
        lastDeathChargeCastTick = Integer.MIN_VALUE;
        lastSwitchBlockedTwoHanded = false;
    }

    public void shutdown()
    {
        dispatcher.shutdown();
        humanizer.resetSession();
        reset();
    }

    public void setSynchronousTestModeForTest(boolean sync)
    {
        dispatcher.setSynchronousTestModeForTest(sync);
    }

    public void onConfigChanged()
    {
        dispatcher.cancelAllPending();
        capturedBaseArmourIds = null;
    }

    public void refreshBoundsCache(Client client)
    {
        if (client != null)
        {
            dispatcher.refreshWidgetBoundsCache(client, InterfaceID.MagicSpellbook.DEATH_CHARGE);
        }
    }

    // =========================================================================
    // 1. Overhead Prayers (Smite Exact-Tick Parry + Enraged Reset + Post-Kill)
    // =========================================================================

    public void handleOverheadPrayer(
            Client client,
            ClientThread clientThread,
            MadAngelConfig config,
            MadAngelCombatTracker.OverheadDecision decision,
            int currentTick,
            BooleanSupplier activeGuard)
    {
        if (client == null || config == null || !config.autoSwitchOverheadPrayers())
        {
            return;
        }
        if (decision == null || decision == MadAngelCombatTracker.OverheadDecision.NONE)
        {
            return;
        }
        if (!HelperPrayerDebouncer.isPlayerAlive(client) || client.getBoostedSkillLevel(Skill.PRAYER) <= 0)
        {
            return;
        }

        final Prayer rlPrayer;
        final Rs2PrayerEnum target;
        final boolean urgent;
        switch (decision)
        {
            case PROTECT_MAGIC_PARRY_NOW:
                rlPrayer = Prayer.PROTECT_FROM_MAGIC;
                target = Rs2PrayerEnum.PROTECT_MAGIC;
                urgent = true;
                break;
            case PROTECT_MAGIC_CAMP:
            case PROTECT_MAGIC_BLAST_FALLBACK:
                rlPrayer = Prayer.PROTECT_FROM_MAGIC;
                target = Rs2PrayerEnum.PROTECT_MAGIC;
                urgent = false;
                break;
            case RESET_MAGIC_OFF_FOR_NEXT_PARRY:
                rlPrayer = Prayer.PROTECT_FROM_MELEE;
                target = Rs2PrayerEnum.PROTECT_MELEE;
                urgent = true;
                break;
            case PROTECT_MELEE:
            default:
                rlPrayer = Prayer.PROTECT_FROM_MELEE;
                target = Rs2PrayerEnum.PROTECT_MELEE;
                urgent = false;
                break;
        }

        if (client.getRealSkillLevel(Skill.PRAYER) < target.getLevel())
        {
            return;
        }
        if (HelperPrayerDebouncer.isPrayerActive(client, rlPrayer, target))
        {
            return;
        }

        HelperHumanizationProfile profile = resolveProfile(config);
        if (!profile.isEnabled())
        {
            prayerDebouncer.tryToggle(target, true, false, currentTick);
            return;
        }

        if (dispatcher.isPendingOverheadFor(target, true))
        {
            return;
        }
        dispatcher.cancelPendingOverheadIfDifferent(target, true);
        int maxDelay = urgent ? SMITE_PARRY_MAX_DELAY_MS : DEFAULT_OVERHEAD_MAX_DELAY_MS;
        int delayMs = HelperMicroAssistDispatcher.sampleOverheadDelayMs(humanizer, profile, maxDelay);
        dispatcher.schedulePrayerToggle(
                client, clientThread, humanizer, profile,
                true, target, true, false, delayMs, activeGuard
        );
    }

    public void handleOffensivePrayer(
            Client client,
            ClientThread clientThread,
            MadAngelConfig config,
            int currentTick,
            boolean skipForUrgentParry,
            BooleanSupplier activeGuard)
    {
        if (client == null || config == null || !config.autoOffensivePrayer() || skipForUrgentParry)
        {
            return;
        }
        if (!HelperPrayerDebouncer.isPlayerAlive(client) || client.getBoostedSkillLevel(Skill.PRAYER) <= 0)
        {
            return;
        }
        Rs2PrayerEnum bestMelee = Rs2Prayer.getBestMeleePrayer();
        if (bestMelee == null || client.getRealSkillLevel(Skill.PRAYER) < bestMelee.getLevel())
        {
            return;
        }
        if (HelperPrayerDebouncer.isPrayerActive(client, bestMelee))
        {
            return;
        }
        HelperHumanizationProfile profile = resolveProfile(config);
        if (!profile.isEnabled())
        {
            prayerDebouncer.tryToggle(bestMelee, true, false, currentTick);
            return;
        }
        int delayMs = HelperMicroAssistDispatcher.sampleOffensiveDelayMs(humanizer, profile);
        dispatcher.schedulePrayerToggle(
                client, clientThread, humanizer, profile,
                false, bestMelee, true, false, delayMs, activeGuard
        );
    }

    public void handlePostKillDisablePrayers(
            Client client,
            ClientThread clientThread,
            MadAngelConfig config,
            int currentTick,
            BooleanSupplier postKillGuard)
    {
        if (client == null || config == null || !config.autoDisablePrayersOnKill())
        {
            return;
        }
        dispatcher.cancelFightPending();
        HelperHumanizationProfile profile = resolveProfile(config);
        if (!profile.isEnabled())
        {
            prayerDebouncer.disableActivePrayers(client, currentTick);
            return;
        }
        Rs2PrayerEnum[] allToCheck = {
                Rs2PrayerEnum.PROTECT_MAGIC,
                Rs2PrayerEnum.PROTECT_RANGE,
                Rs2PrayerEnum.PROTECT_MELEE,
                Rs2PrayerEnum.PIETY,
                Rs2PrayerEnum.CHIVALRY,
                Rs2PrayerEnum.ULTIMATE_STRENGTH,
                Rs2PrayerEnum.RIGOUR,
                Rs2PrayerEnum.EAGLE_EYE,
                Rs2PrayerEnum.AUGURY,
                Rs2PrayerEnum.MYSTIC_MIGHT
        };
        int offset = 0;
        for (Rs2PrayerEnum p : allToCheck)
        {
            if (HelperPrayerDebouncer.isPrayerActive(client, p))
            {
                int delayMs = offset + HelperMicroAssistDispatcher.sampleUtilityDelayMs(humanizer, profile);
                dispatcher.schedulePostKillPrayerDisable(client, clientThread, humanizer, profile, p, delayMs, postKillGuard);
                offset += 65;
            }
        }
    }

    // =========================================================================
    // 2. Auto Gear / Spec Weapon Switching + Exact Spec Energy Cost Resolution
    // =========================================================================

    public void handleGearSwitch(
            Client client,
            ClientThread clientThread,
            MadAngelConfig config,
            MadAngelCombatTracker.TargetWeaponRole desiredRole,
            List<HelperGearSwitcher.InventoryItemSnapshot> inventory,
            List<HelperGearSwitcher.WornItemSnapshot> worn,
            int emptySlots,
            int currentTick,
            boolean skipForUrgentParry,
            BooleanSupplier activeGuard)
    {
        if (client == null || config == null || !config.autoGearSwitch() || skipForUrgentParry)
        {
            return;
        }
        if (desiredRole == null || inventory == null || worn == null)
        {
            return;
        }

        List<String> mainEntries = HelperGearSwitcher.parseConfiguredEntries(config.mainWeaponGearNames());
        List<String> specEntries = HelperGearSwitcher.parseConfiguredEntries(config.specWeaponGearNames());
        List<String> fastEntries = HelperGearSwitcher.parseConfiguredEntries(config.fastSweepWeaponNames());

        // Capture shared base armour dynamically when wearing main weapon
        boolean wearingMain = isAnyMatchingWorn(worn, mainEntries);
        if (wearingMain)
        {
            List<Integer> captured = HelperGearSwitcher.captureBaseArmour(true, worn, specEntries);
            if (captured != null && !captured.isEmpty())
            {
                capturedBaseArmourIds = captured;
            }
        }

        // Prevent equip-cancels-interaction snap-back while a spec role lock is active
        if (desiredRole == MadAngelCombatTracker.TargetWeaponRole.MAIN
                && ROLE_LOCK_SPEC.equals(gearSwitcher.getLockedRole())
                && gearSwitcher.isRoleLocked(currentTick))
        {
            return;
        }

        final List<String> targetEntries;
        switch (desiredRole)
        {
            case SPEC_SMITE_PUNISH:
            case SPEC_SWEEP_PUNISH:
                targetEntries = HelperGearSwitcher.withBaseArmour(specEntries, capturedBaseArmourIds);
                break;
            case FAST_ENRAGED_SWEEP:
                targetEntries = HelperGearSwitcher.withBaseArmour(fastEntries, capturedBaseArmourIds);
                break;
            case MAIN:
            default:
                targetEntries = HelperGearSwitcher.withBaseArmour(mainEntries, capturedBaseArmourIds);
                break;
        }

        if (targetEntries.isEmpty())
        {
            return;
        }

        HelperGearSwitcher.SwitchPlan plan = HelperGearSwitcher.planGearSwitch(targetEntries, inventory, worn, emptySlots);
        lastSwitchBlockedTwoHanded = plan.isBlockedTwoHandedForFullInventory();
        if (plan.getActions().isEmpty())
        {
            return;
        }
        if (!gearSwitcher.canAttemptSwitch(desiredRole, currentTick))
        {
            return;
        }

        HelperHumanizationProfile profile = resolveProfile(config);
        boolean isSpecSwitch = desiredRole == MadAngelCombatTracker.TargetWeaponRole.SPEC_SMITE_PUNISH
                || desiredRole == MadAngelCombatTracker.TargetWeaponRole.SPEC_SWEEP_PUNISH;
        if (!profile.isEnabled())
        {
            boolean dispatched = gearSwitcher.tryDispatch(desiredRole, plan, currentTick, action ->
                    clientInvoker.invokeInventoryAction(
                            client,
                            action.getSlot(),
                            action.getItemId(),
                            action.getOption(),
                            "<col=ff9040>" + action.getItemName() + "</col>",
                            action.getIdentifier()
                    ));
            if (dispatched && isSpecSwitch)
            {
                gearSwitcher.lockRole(ROLE_LOCK_SPEC, currentTick, SPEC_ROLE_LOCK_TICKS);
            }
            return;
        }

        gearSwitcher.markDispatched(desiredRole, currentTick);
        if (isSpecSwitch)
        {
            gearSwitcher.lockRole(ROLE_LOCK_SPEC, currentTick, SPEC_ROLE_LOCK_TICKS);
        }
        dispatcher.scheduleGearSwitch(
                client, clientThread, humanizer, profile,
                true, plan.getActions(), activeGuard
        );
    }

    /**
     * Pure helper returning the OSRS 0..1000 special attack energy cost for a weapon.
     */
    public static int resolveSpecEnergyCost(int itemId, String itemName, int defaultPercent)
    {
        if (itemId == MadAngelIds.ITEM_ARKAN_BLADE)
        {
            return MadAngelIds.ARKAN_BLADE_SPEC_COST;
        }
        if (itemId == MadAngelIds.ITEM_DRAGON_MACE)
        {
            return 250;
        }
        if (itemId == MadAngelIds.ITEM_BONE_CLAWS || itemId == MadAngelIds.ITEM_CRYSTAL_HALBERD)
        {
            return 300;
        }
        if (itemId == MadAngelIds.ITEM_CRIMSON_KISTEN
                || itemId == MadAngelIds.ITEM_VOIDWAKER
                || itemId == MadAngelIds.ITEM_DRAGON_CLAWS
                || itemId == MadAngelIds.ITEM_ELDER_MAUL
                || itemId == MadAngelIds.ITEM_BGS
                || itemId == MadAngelIds.ITEM_SGS
                || itemId == MadAngelIds.ITEM_DRAGON_WARHAMMER)
        {
            return 500;
        }
        if (itemId == MadAngelIds.ITEM_ANCIENT_MACE)
        {
            return 1000;
        }

        String lower = itemName != null ? itemName.toLowerCase(Locale.ENGLISH) : "";
        if (lower.contains("arkan blade") || lower.contains("burning claws") || lower.contains("crystal halberd"))
        {
            return 300;
        }
        if (lower.contains("dragon mace"))
        {
            return 250;
        }
        if (lower.contains("crimson kisten") || lower.contains("voidwaker") || lower.contains("dragon claws")
                || lower.contains("elder maul") || lower.contains("bandos godsword")
                || lower.contains("saradomin godsword") || lower.contains("dragon warhammer"))
        {
            return 500;
        }
        if (lower.contains("ancient mace"))
        {
            return 1000;
        }
        return Math.max(100, Math.min(1000, defaultPercent * 10));
    }

    public boolean isKnownSpecWeaponWorn(
            MadAngelConfig config,
            List<HelperGearSwitcher.WornItemSnapshot> worn)
    {
        if (config == null || worn == null)
        {
            return false;
        }
        int weaponSlot = EquipmentInventorySlot.WEAPON.getSlotIdx();
        HelperGearSwitcher.WornItemSnapshot weapon = null;
        for (HelperGearSwitcher.WornItemSnapshot item : worn)
        {
            if (item != null && item.getSlotIdx() == weaponSlot && item.getItemId() > 0)
            {
                weapon = item;
                break;
            }
        }
        if (weapon == null)
        {
            return false;
        }
        List<String> specEntries = HelperGearSwitcher.parseConfiguredEntries(config.specWeaponGearNames());
        List<String> knownEntries = HelperGearSwitcher.parseConfiguredEntries(config.knownSpecWeaponNames());
        return HelperGearSwitcher.matchesAnyConfiguredEntry(specEntries, weapon.getItemId(), weapon.getItemName())
                || HelperGearSwitcher.matchesAnyConfiguredEntry(knownEntries, weapon.getItemId(), weapon.getItemName());
    }

    // =========================================================================
    // 3. Auto Special Attack Orb Activation
    // =========================================================================

    public void handleAutoSpecOrb(
            Client client,
            ClientThread clientThread,
            MadAngelConfig config,
            List<HelperGearSwitcher.WornItemSnapshot> worn,
            int specEnergy,
            int specActive,
            int currentTick,
            boolean skipForUrgentParry,
            boolean isPunishRole,
            BooleanSupplier activeGuard)
    {
        if (client == null || config == null || !config.autoActivateSpecOrb() || skipForUrgentParry || !isPunishRole)
        {
            return;
        }
        if (specActive != 0 || worn == null)
        {
            return;
        }
        if (lastSpecOrbTick != Integer.MIN_VALUE && (currentTick - lastSpecOrbTick) < SPEC_ORB_DEBOUNCE_TICKS)
        {
            return;
        }
        HelperGearSwitcher.WornItemSnapshot weapon = findWornWeapon(worn);
        if (weapon == null || !isKnownSpecWeaponWorn(config, worn))
        {
            return;
        }
        int requiredEnergy = resolveSpecEnergyCost(weapon.getItemId(), weapon.getItemName(), config.defaultSpecEnergyCost());
        if (specEnergy < requiredEnergy)
        {
            return;
        }

        lastSpecOrbTick = currentTick;
        HelperHumanizationProfile profile = resolveProfile(config);
        if (!profile.isEnabled())
        {
            int specOrbId = HelperMicroAssistDispatcher.resolveSpecOrbComponentId(client);
            clientInvoker.invokeWidgetOp(client, specOrbId, 1, "Use", "<col=00ff00>Special Attack</col>");
            return;
        }
        int expectedWeaponId = weapon.getItemId();
        int delayMs = HelperMicroAssistDispatcher.sampleUtilityDelayMs(humanizer, profile);
        dispatcher.scheduleSpecOrbClick(
                client, clientThread, humanizer, profile, delayMs, activeGuard,
                () -> {
                    if (client.getVarpValue(MadAngelIds.VARP_SA_ATTACK) != 0
                            || client.getVarpValue(MadAngelIds.VARP_SA_ENERGY) < requiredEnergy)
                    {
                        return false;
                    }
                    ItemContainer liveWorn = client.getItemContainer(InventoryID.WORN);
                    if (liveWorn == null || liveWorn.getItems() == null)
                    {
                        return false;
                    }
                    int slot = EquipmentInventorySlot.WEAPON.getSlotIdx();
                    Item[] items = liveWorn.getItems();
                    return slot >= 0 && slot < items.length && items[slot] != null && items[slot].getId() == expectedWeaponId;
                }
        );
    }

    // =========================================================================
    // 4. Auto-Consumables
    // =========================================================================

    public void handleConsumables(
            Client client,
            ClientThread clientThread,
            MadAngelConfig config,
            List<HelperGearSwitcher.InventoryItemSnapshot> inventory,
            int currentTick,
            boolean blockingUiOpen,
            boolean criticalOnly,
            BooleanSupplier activeGuard)
    {
        if (client == null || config == null || inventory == null || inventory.isEmpty() || blockingUiOpen)
        {
            return;
        }
        if (!HelperPrayerDebouncer.isPlayerAlive(client))
        {
            return;
        }

        int currentHp = client.getBoostedSkillLevel(Skill.HITPOINTS);
        int maxHp = client.getRealSkillLevel(Skill.HITPOINTS);
        int currentPrayer = client.getBoostedSkillLevel(Skill.PRAYER);
        int maxPrayer = client.getRealSkillLevel(Skill.PRAYER);
        boolean isCritical = currentHp > 0 && currentHp <= config.comboEatHpThreshold();
        if (criticalOnly && !isCritical)
        {
            return;
        }

        int maxDrain = Math.max(
                0,
                Math.max(
                        client.getRealSkillLevel(Skill.ATTACK) - client.getBoostedSkillLevel(Skill.ATTACK),
                        Math.max(
                                client.getRealSkillLevel(Skill.STRENGTH) - client.getBoostedSkillLevel(Skill.STRENGTH),
                                client.getRealSkillLevel(Skill.DEFENCE) - client.getBoostedSkillLevel(Skill.DEFENCE)
                        )
                )
        );

        HelperConsumableManager.ConsumableInput input = HelperConsumableManager.ConsumableInput.builder()
                .active(true)
                .playerAlive(true)
                .blockingUiOpen(false)
                .inventory(inventory)
                .currentHp(currentHp)
                .maxHp(maxHp)
                .currentPrayer(currentPrayer)
                .maxPrayer(maxPrayer)
                .maxCombatStatDrain(maxDrain)
                .poisonVarp(client.getVarpValue(MadAngelIds.VARP_POISON))
                .staminaActive(false)
                .runEnergy(client.getEnergy() / 100)
                .currentTick(currentTick)
                .autoEatFood(config.autoEatFood())
                .eatAtHp(config.autoEatHpThreshold())
                .comboEatAtHp(config.comboEatHpThreshold())
                .preferredFoodId(config.foodType() != null ? config.foodType().getPrimaryItemId() : -1)
                .useSaradominBrews(config.useSaradominBrews())
                .preferBrewsFirst(config.preferBrewsFirst())
                .autoRestorePrayer(!criticalOnly && config.autoRestorePrayer())
                .prayerThreshold(config.prayerRestoreThreshold())
                .autoBrewRestorePairing(!criticalOnly && config.autoBrewRestorePairing())
                .brewSipsPerRestore(config.brewSipsPerRestore())
                .autoDrinkAntiVenom(false)
                .autoDrinkStamina(false)
                .build();

        List<HelperConsumableManager.ConsumableAction> actions = consumableManager.planTickActions(input);
        if (actions.isEmpty())
        {
            return;
        }

        HelperHumanizationProfile profile = resolveProfile(config);
        if (isCritical || !profile.isEnabled())
        {
            for (HelperConsumableManager.ConsumableAction action : actions)
            {
                consumableManager.recordExecutedAction(action, currentTick);
                String target = "<col=ff9040>" + action.getItemName() + "</col>";
                dispatcher.invokeImmediateScatteredInventoryAction(
                        client, humanizer, profile,
                        action.getSlot(), action.getItemId(), action.getOption(), target, action.getIdentifier()
                );
            }
        }
        else
        {
            HelperConsumableManager.ConsumableAction action = actions.get(0);
            consumableManager.recordExecutedAction(action, currentTick);
            int delayMs = HelperMicroAssistDispatcher.sampleConsumableDelayMs(humanizer, profile, false);
            dispatcher.scheduleInventoryAction(
                    client, clientThread, humanizer, profile,
                    action.getSlot(), action.getItemId(), action.getItemName(),
                    action.getOption(), action.getIdentifier(), delayMs, activeGuard
            );
        }
    }

    // =========================================================================
    // 5. Auto-Cast Arceuus Thralls & Death Charge
    // =========================================================================

    public void handleAutoThrall(
            Client client,
            ClientThread clientThread,
            MadAngelConfig config,
            List<HelperGearSwitcher.InventoryItemSnapshot> inventory,
            List<HelperGearSwitcher.WornItemSnapshot> worn,
            int currentTick,
            boolean skipForUrgentParry,
            BooleanSupplier activeGuard)
    {
        if (client == null || config == null || !config.autoCastThralls() || skipForUrgentParry)
        {
            return;
        }
        if (lastThrallCastTick != Integer.MIN_VALUE && (currentTick - lastThrallCastTick) < THRALL_RECAST_DEBOUNCE_TICKS)
        {
            return;
        }
        if (client.getVarbitValue(MadAngelIds.VARBIT_RESURRECTION_ACTIVE) != 0
                || client.getVarbitValue(MadAngelIds.VARBIT_RESURRECTION_COOLDOWN) != 0
                || client.getVarbitValue(MadAngelIds.VARBIT_SPELLBOOK) != Rs2Spellbook.ARCEUUS.getValue())
        {
            return;
        }
        if (!hasBookOfTheDead(inventory, worn))
        {
            return;
        }

        int magicLvl = client.getBoostedSkillLevel(Skill.MAGIC);
        int prayerLvl = client.getBoostedSkillLevel(Skill.PRAYER);
        ItemContainer inv = client.getItemContainer(InventoryID.INV);
        ItemContainer wornC = client.getItemContainer(InventoryID.WORN);
        int cosmic = HelperRunePouchUtil.getRuneCountInPossession(client, inv, wornC, Runes.COSMIC);
        int blood = HelperRunePouchUtil.getRuneCountInPossession(client, inv, wornC, Runes.BLOOD);
        int fire = HelperRunePouchUtil.getRuneCountInPossession(client, inv, wornC, Runes.FIRE);
        int death = HelperRunePouchUtil.getRuneCountInPossession(client, inv, wornC, Runes.DEATH);
        int earth = HelperRunePouchUtil.getRuneCountInPossession(client, inv, wornC, Runes.EARTH);
        int mind = HelperRunePouchUtil.getRuneCountInPossession(client, inv, wornC, Runes.MIND);
        int air = HelperRunePouchUtil.getRuneCountInPossession(client, inv, wornC, Runes.AIR);

        MadAngelConfig.PreferredThrallType type = config.preferredThrallType() != null
                ? config.preferredThrallType()
                : MadAngelConfig.PreferredThrallType.GHOST;

        int componentId = -1;
        String spellName = null;
        if (magicLvl >= 76 && prayerLvl >= 6 && cosmic >= 1 && blood >= 5 && fire >= 10)
        {
            componentId = thrallComponentId(type, 3);
            spellName = "Resurrect Greater " + shortThrallName(type);
        }
        else if (magicLvl >= 57 && prayerLvl >= 4 && cosmic >= 1 && death >= 5 && earth >= 10)
        {
            componentId = thrallComponentId(type, 2);
            spellName = "Resurrect Superior " + shortThrallName(type);
        }
        else if (magicLvl >= 38 && prayerLvl >= 2 && cosmic >= 1 && mind >= 5 && air >= 10)
        {
            componentId = thrallComponentId(type, 1);
            spellName = "Resurrect Lesser " + shortThrallName(type);
        }
        if (componentId <= 0 || spellName == null)
        {
            return;
        }

        lastThrallCastTick = currentTick;
        HelperHumanizationProfile profile = resolveProfile(config);
        if (!profile.isEnabled())
        {
            clientInvoker.invokeSpellWidget(client, componentId, spellName);
            return;
        }
        int delayMs = HelperMicroAssistDispatcher.sampleUtilityDelayMs(humanizer, profile);
        dispatcher.scheduleSpellCast(client, clientThread, humanizer, profile, componentId, spellName, delayMs, activeGuard);
    }

    /**
     * Shared readiness check for Death Charge casting and Magic-tab highlighting.
     * Requires Arceuus spellbook, boosted Magic >= 80, Blood/Death/Soul runes, and idle active/cooldown varbits.
     */
    public static boolean isDeathChargeReady(Client client, MadAngelConfig config, double bossHpPercent)
    {
        if (client == null || config == null || !config.autoCastDeathCharge())
        {
            return false;
        }
        if (bossHpPercent > config.deathChargeBossHpPercent())
        {
            return false;
        }
        if (client.getVarbitValue(MadAngelIds.VARBIT_DEATH_CHARGE_ACTIVE) != 0
                || client.getVarbitValue(MadAngelIds.VARBIT_DEATH_CHARGE_COOLDOWN) != 0
                || client.getVarbitValue(MadAngelIds.VARBIT_SPELLBOOK) != Rs2Spellbook.ARCEUUS.getValue())
        {
            return false;
        }
        if (client.getBoostedSkillLevel(Skill.MAGIC) < MadAngelIds.DEATH_CHARGE_MAGIC_LEVEL)
        {
            return false;
        }
        ItemContainer inv = client.getItemContainer(InventoryID.INV);
        ItemContainer wornC = client.getItemContainer(InventoryID.WORN);
        int blood = HelperRunePouchUtil.getRuneCountInPossession(client, inv, wornC, Runes.BLOOD);
        int death = HelperRunePouchUtil.getRuneCountInPossession(client, inv, wornC, Runes.DEATH);
        int soul = HelperRunePouchUtil.getRuneCountInPossession(client, inv, wornC, Runes.SOUL);
        return blood >= 1 && death >= 1 && soul >= 1;
    }

    public void handleAutoDeathCharge(
            Client client,
            ClientThread clientThread,
            MadAngelConfig config,
            double bossHpPercent,
            int currentTick,
            boolean skipForUrgentParry,
            BooleanSupplier activeGuard)
    {
        if (client == null || config == null || !config.autoCastDeathCharge() || skipForUrgentParry)
        {
            return;
        }
        if (lastDeathChargeCastTick != Integer.MIN_VALUE
                && (currentTick - lastDeathChargeCastTick) < DEATH_CHARGE_RECAST_DEBOUNCE_TICKS)
        {
            return;
        }
        if (!isDeathChargeReady(client, config, bossHpPercent))
        {
            return;
        }

        lastDeathChargeCastTick = currentTick;
        HelperHumanizationProfile profile = resolveProfile(config);
        if (!profile.isEnabled())
        {
            clientInvoker.invokeSpellWidget(client, InterfaceID.MagicSpellbook.DEATH_CHARGE, "Death Charge");
            return;
        }
        int delayMs = HelperMicroAssistDispatcher.sampleUtilityDelayMs(humanizer, profile);
        dispatcher.scheduleSpellCast(
                client, clientThread, humanizer, profile,
                InterfaceID.MagicSpellbook.DEATH_CHARGE, "Death Charge", delayMs, activeGuard
        );
    }

    // =========================================================================
    // 6. Menu Entry Swaps (onPostMenuSort)
    // =========================================================================

    public void applyMenuSwaps(Client client, MadAngelConfig config)
    {
        if (client == null || config == null || client.isMenuOpen() || client.isWidgetSelected())
        {
            return;
        }
        Menu menu = client.getMenu();
        if (menu == null)
        {
            return;
        }
        MenuEntry[] entries = menu.getMenuEntries();
        if (entries == null || entries.length < 2)
        {
            return;
        }

        // Shift-Click "Walk here" swap over Mad Angel
        if (config.shiftClickWalkHereSwap() && client.isKeyPressed(KeyCode.KC_SHIFT))
        {
            MenuEntry top = entries[entries.length - 1];
            if (top != null && top.getType() != MenuAction.WALK && isMadAngelTarget(top.getTarget()))
            {
                if (promoteMenuOption(menu, entries, e -> e.getType() == MenuAction.WALK, false))
                {
                    return;
                }
            }
        }

        // Left-Click Wake on dormant Mad Angel & Climb / Climb-over on broken church pew
        if (config.leftClickWakeAndPewSwap())
        {
            if (promoteMenuOption(menu, entries, e ->
                    isNpcOption(e) && isOption(e, "Wake") && isMadAngelTarget(e.getTarget()), false))
            {
                return;
            }
            promoteMenuOption(menu, entries, e ->
                    isGameObjectOption(e)
                            && (isOption(e, "Climb") || isOption(e, "Climb-over"))
                            && e.getIdentifier() != 0
                            && MadAngelIds.BROKEN_PEW_IDS.contains(e.getIdentifier()), false);
        }
    }

    /**
     * Builds inventory slot -> style highlight map for manual switching when Auto Gear Switching is OFF.
     */
    public static Map<Integer, HelperGearSwitcher.WeaponStyleHighlight> buildManualWeaponHighlights(
            MadAngelConfig config,
            List<HelperGearSwitcher.InventoryItemSnapshot> inventory)
    {
        if (config == null || inventory == null || inventory.isEmpty())
        {
            return Collections.emptyMap();
        }
        List<String> mainEntries = HelperGearSwitcher.parseConfiguredEntries(config.mainWeaponGearNames());
        List<String> fastEntries = HelperGearSwitcher.parseConfiguredEntries(config.fastSweepWeaponNames());
        List<String> specEntries = HelperGearSwitcher.parseConfiguredEntries(config.specWeaponGearNames());
        List<String> knownSpecEntries = HelperGearSwitcher.parseConfiguredEntries(config.knownSpecWeaponNames());

        Map<Integer, HelperGearSwitcher.WeaponStyleHighlight> highlights = new LinkedHashMap<>();
        for (HelperGearSwitcher.InventoryItemSnapshot item : inventory)
        {
            if (item == null || item.isNoted() || item.getSlot() < 0 || item.getItemId() <= 0)
            {
                continue;
            }
            if (HelperGearSwitcher.matchesAnyConfiguredEntry(specEntries, item.getItemId(), item.getItemName())
                    || HelperGearSwitcher.matchesAnyConfiguredEntry(knownSpecEntries, item.getItemId(), item.getItemName()))
            {
                highlights.put(item.getSlot(), HelperGearSwitcher.WeaponStyleHighlight.MELEE_SPEC);
            }
            else if (HelperGearSwitcher.matchesAnyConfiguredEntry(mainEntries, item.getItemId(), item.getItemName())
                    || HelperGearSwitcher.matchesAnyConfiguredEntry(fastEntries, item.getItemId(), item.getItemName()))
            {
                highlights.put(item.getSlot(), HelperGearSwitcher.WeaponStyleHighlight.MELEE);
            }
        }
        return highlights;
    }

    // =========================================================================
    // Helpers
    // =========================================================================

    private static HelperHumanizationProfile resolveProfile(MadAngelConfig config)
    {
        return (config != null && config.humanizationProfile() != null)
                ? config.humanizationProfile()
                : HelperHumanizationProfile.BALANCED;
    }

    private static HelperGearSwitcher.WornItemSnapshot findWornWeapon(List<HelperGearSwitcher.WornItemSnapshot> worn)
    {
        int weaponSlot = EquipmentInventorySlot.WEAPON.getSlotIdx();
        for (HelperGearSwitcher.WornItemSnapshot item : worn)
        {
            if (item != null && item.getSlotIdx() == weaponSlot && item.getItemId() > 0)
            {
                return item;
            }
        }
        return null;
    }

    private static boolean isAnyMatchingWorn(List<HelperGearSwitcher.WornItemSnapshot> worn, List<String> entries)
    {
        if (worn == null || entries == null || entries.isEmpty())
        {
            return false;
        }
        for (HelperGearSwitcher.WornItemSnapshot item : worn)
        {
            if (item != null && HelperGearSwitcher.matchesAnyConfiguredEntry(entries, item.getItemId(), item.getItemName()))
            {
                return true;
            }
        }
        return false;
    }

    private static boolean hasBookOfTheDead(
            List<HelperGearSwitcher.InventoryItemSnapshot> inventory,
            List<HelperGearSwitcher.WornItemSnapshot> worn)
    {
        if (inventory != null)
        {
            for (HelperGearSwitcher.InventoryItemSnapshot item : inventory)
            {
                if (item != null && !item.isNoted() && item.getItemId() == MadAngelIds.ITEM_BOOK_OF_THE_DEAD)
                {
                    return true;
                }
            }
        }
        if (worn != null)
        {
            for (HelperGearSwitcher.WornItemSnapshot item : worn)
            {
                if (item != null && item.getItemId() == MadAngelIds.ITEM_BOOK_OF_THE_DEAD)
                {
                    return true;
                }
            }
        }
        return false;
    }

    private static int thrallComponentId(MadAngelConfig.PreferredThrallType type, int tier)
    {
        switch (type)
        {
            case SKELETON:
                if (tier == 3) return InterfaceID.MagicSpellbook.RESURRECT_GREATER_SKELETON;
                if (tier == 2) return InterfaceID.MagicSpellbook.RESURRECT_SUPERIOR_SKELETON;
                return InterfaceID.MagicSpellbook.RESURRECT_LESSER_SKELETON;
            case ZOMBIE:
                if (tier == 3) return InterfaceID.MagicSpellbook.RESURRECT_GREATER_ZOMBIE;
                if (tier == 2) return InterfaceID.MagicSpellbook.RESURRECT_SUPERIOR_ZOMBIE;
                return InterfaceID.MagicSpellbook.RESURRECT_LESSER_ZOMBIE;
            case GHOST:
            default:
                if (tier == 3) return InterfaceID.MagicSpellbook.RESURRECT_GREATER_GHOST;
                if (tier == 2) return InterfaceID.MagicSpellbook.RESURRECT_SUPERIOR_GHOST;
                return InterfaceID.MagicSpellbook.RESURRECT_LESSER_GHOST;
        }
    }

    private static String shortThrallName(MadAngelConfig.PreferredThrallType type)
    {
        switch (type)
        {
            case SKELETON:
                return "Skeleton";
            case ZOMBIE:
                return "Zombie";
            case GHOST:
            default:
                return "Ghost";
        }
    }

    private static boolean isMadAngelTarget(String rawTarget)
    {
        if (rawTarget == null)
        {
            return false;
        }
        return Text.removeTags(rawTarget).toLowerCase(Locale.ENGLISH).contains("mad angel");
    }

    private static boolean isOption(MenuEntry entry, String option)
    {
        return entry != null && entry.getOption() != null
                && Text.removeTags(entry.getOption()).equalsIgnoreCase(option);
    }

    private static boolean isNpcOption(MenuEntry entry)
    {
        if (entry == null || entry.getType() == null)
        {
            return false;
        }
        MenuAction t = entry.getType();
        return t == MenuAction.NPC_FIRST_OPTION
                || t == MenuAction.NPC_SECOND_OPTION
                || t == MenuAction.NPC_THIRD_OPTION
                || t == MenuAction.NPC_FOURTH_OPTION
                || t == MenuAction.NPC_FIFTH_OPTION;
    }

    private static boolean isGameObjectOption(MenuEntry entry)
    {
        if (entry == null || entry.getType() == null)
        {
            return false;
        }
        MenuAction t = entry.getType();
        return t == MenuAction.GAME_OBJECT_FIRST_OPTION
                || t == MenuAction.GAME_OBJECT_SECOND_OPTION
                || t == MenuAction.GAME_OBJECT_THIRD_OPTION
                || t == MenuAction.GAME_OBJECT_FOURTH_OPTION
                || t == MenuAction.GAME_OBJECT_FIFTH_OPTION;
    }

    private static boolean promoteMenuOption(
            Menu menu,
            MenuEntry[] entries,
            java.util.function.Predicate<MenuEntry> matcher,
            boolean upgradeLowPriority)
    {
        int matchIdx = -1;
        for (int i = entries.length - 1; i >= 0; i--)
        {
            if (entries[i] != null && matcher.test(entries[i]))
            {
                matchIdx = i;
                break;
            }
        }
        if (matchIdx < 0)
        {
            return false;
        }
        int topIdx = entries.length - 1;
        if (matchIdx == topIdx)
        {
            if (upgradeLowPriority && entries[topIdx].getType() == MenuAction.CC_OP_LOW_PRIORITY)
            {
                entries[topIdx].setType(MenuAction.CC_OP);
                menu.setMenuEntries(entries);
            }
            return true;
        }
        MenuEntry chosen = entries[matchIdx];
        if (upgradeLowPriority && chosen.getType() == MenuAction.CC_OP_LOW_PRIORITY)
        {
            chosen.setType(MenuAction.CC_OP);
        }
        entries[matchIdx] = entries[topIdx];
        entries[topIdx] = chosen;
        menu.setMenuEntries(entries);
        return true;
    }
}
