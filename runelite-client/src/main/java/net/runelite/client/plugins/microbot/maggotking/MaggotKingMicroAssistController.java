package net.runelite.client.plugins.microbot.maggotking;

import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.KeyCode;
import net.runelite.api.Menu;
import net.runelite.api.MenuAction;
import net.runelite.api.MenuEntry;
import net.runelite.api.Prayer;
import net.runelite.api.Skill;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.ItemID;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.plugins.microbot.helpercommon.HelperClientInvoker;
import net.runelite.client.plugins.microbot.helpercommon.HelperConsumableManager;
import net.runelite.client.plugins.microbot.helpercommon.HelperGearSwitcher;
import net.runelite.client.plugins.microbot.helpercommon.HelperHumanizationProfile;
import net.runelite.client.plugins.microbot.helpercommon.HelperHumanizer;
import net.runelite.client.plugins.microbot.helpercommon.HelperMicroAssistDispatcher;
import net.runelite.client.plugins.microbot.helpercommon.HelperPrayerDebouncer;
import net.runelite.client.plugins.microbot.util.equipment.Rs2Equipment;
import net.runelite.client.plugins.microbot.util.inventory.Rs2Inventory;
import net.runelite.client.plugins.microbot.util.magic.Rs2Magic;
import net.runelite.client.plugins.microbot.util.magic.Rs2Spellbook;
import net.runelite.client.plugins.microbot.util.magic.Runes;
import net.runelite.client.plugins.microbot.util.prayer.Rs2Prayer;
import net.runelite.client.plugins.microbot.util.prayer.Rs2PrayerEnum;
import net.runelite.client.util.Text;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BooleanSupplier;

/**
 * Coordinates all 7 opt-in humanized silent micro-assists for Maggot King without moving
 * the real mouse cursor: overhead prayers (with urgent Screech Pray-OFF), weapon-aware
 * offensive prayers, staggered auto gear switching (with larvae bow role lock & manual color
 * highlights), special attack orb activation, auto-consumables (including Stymphike tartare
 * & Dull ancient medal), Arceuus thrall summoning, and PostMenuSort menu swaps.
 */
@Slf4j
public class MaggotKingMicroAssistController
{
    public static final int THRALL_RECAST_DEBOUNCE_TICKS = 3;
    public static final int SPEC_ORB_DEBOUNCE_TICKS = 2;
    public static final int MEDAL_DEBOUNCE_TICKS = 3;
    public static final int URGENT_SCREECH_MAX_DELAY_MS = 80;
    public static final int DEFAULT_OVERHEAD_MAX_DELAY_MS = 140;
    public static final int[] VAMPYRIUM_EXTRA_SOLID_FOOD_IDS = {MaggotKingIds.ITEM_STYMPHIKE_TARTARE};

    private static final String ROLE_LOCK_LARVAE = "LARVAE";

    @Getter
    private final HelperHumanizer humanizer = new HelperHumanizer();
    @Getter
    private final HelperMicroAssistDispatcher dispatcher = new HelperMicroAssistDispatcher("maggot-king-assist");
    @Getter
    private final HelperPrayerDebouncer prayerDebouncer = new HelperPrayerDebouncer();
    @Getter
    private final HelperGearSwitcher gearSwitcher = new HelperGearSwitcher();
    @Getter
    private final HelperConsumableManager consumableManager = new HelperConsumableManager();
    @Getter
    private final HelperClientInvoker clientInvoker = new HelperClientInvoker();

    private enum PendingConsumableKind
    {
        NONE,
        MEDAL,
        CONSUMABLE
    }

    private volatile List<Integer> capturedBaseArmourIds;
    private volatile int lastThrallCastTick = Integer.MIN_VALUE;
    private volatile int prevThrallCastTick = Integer.MIN_VALUE;
    private volatile int lastSpecOrbTick = Integer.MIN_VALUE;
    private volatile int prevSpecOrbTick = Integer.MIN_VALUE;
    private volatile int lastMedalUseTick = Integer.MIN_VALUE;
    private volatile int prevMedalUseTick = Integer.MIN_VALUE;
    private volatile PendingConsumableKind pendingConsumableKind = PendingConsumableKind.NONE;
    private volatile int[] prevConsumableState;
    @Getter
    private volatile boolean lastSwitchBlockedTwoHanded = false;
    private volatile MaggotKingCombatTracker.CombatRole inFlightRole;

    public void reset()
    {
        dispatcher.cancelAllPending();
        prayerDebouncer.reset();
        gearSwitcher.reset();
        consumableManager.reset();
        capturedBaseArmourIds = null;
        lastThrallCastTick = Integer.MIN_VALUE;
        prevThrallCastTick = Integer.MIN_VALUE;
        lastSpecOrbTick = Integer.MIN_VALUE;
        prevSpecOrbTick = Integer.MIN_VALUE;
        lastMedalUseTick = Integer.MIN_VALUE;
        prevMedalUseTick = Integer.MIN_VALUE;
        pendingConsumableKind = PendingConsumableKind.NONE;
        prevConsumableState = null;
        lastSwitchBlockedTwoHanded = false;
        inFlightRole = null;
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
        inFlightRole = null;
        pendingConsumableKind = PendingConsumableKind.NONE;
        prevConsumableState = null;
    }

    /**
     * Cancels in-flight non-survival micro-assists (gear switches, offensive prayers,
     * scheduled non-critical consumables, spells, spec orb) during a slam dodge window
     * while clearing gear-switch debounce so switching resumes cleanly once safe.
     */
    public void cancelNonSurvivalPendingForDodge()
    {
        boolean gearWasInFlight = dispatcher.isGearSwitchInFlight();
        boolean consumableWasInFlight = dispatcher.isConsumableInFlight();
        boolean spellWasInFlight = dispatcher.isSpellInFlight();
        boolean specWasInFlight = dispatcher.isSpecInFlight();
        dispatcher.cancelNonUrgentFightPending();
        inFlightRole = null;
        if (gearWasInFlight)
        {
            gearSwitcher.clearDebounce();
        }
        if (consumableWasInFlight)
        {
            PendingConsumableKind kind = pendingConsumableKind;
            int[] prevState = prevConsumableState;
            if (kind == PendingConsumableKind.MEDAL)
            {
                lastMedalUseTick = prevMedalUseTick;
            }
            else if (kind == PendingConsumableKind.CONSUMABLE && prevState != null)
            {
                consumableManager.restoreState(prevState[0], prevState[1], prevState[2], prevState[3]);
            }
        }
        pendingConsumableKind = PendingConsumableKind.NONE;
        prevConsumableState = null;
        if (spellWasInFlight)
        {
            lastThrallCastTick = prevThrallCastTick;
        }
        if (specWasInFlight)
        {
            lastSpecOrbTick = prevSpecOrbTick;
        }
    }

    public void refreshBoundsCache(Client client)
    {
        if (client != null)
        {
            dispatcher.refreshWidgetBoundsCache(client);
        }
    }

    // =========================================================================
    // 1. Overhead Prayers + Urgent Screech Pray-OFF + Post-Kill Disable
    // =========================================================================

    public void handleUrgentScreechPrayOff(
            Client client,
            ClientThread clientThread,
            MaggotKingConfig config,
            int currentTick,
            BooleanSupplier activeGuard)
    {
        if (client == null || config == null || !config.autoPrayOffOnScreech())
        {
            return;
        }
        if (!HelperPrayerDebouncer.isPlayerAlive(client))
        {
            return;
        }
        HelperHumanizationProfile profile = resolveProfile(config);
        Rs2PrayerEnum[] overheads = {
                Rs2PrayerEnum.PROTECT_MAGIC,
                Rs2PrayerEnum.PROTECT_RANGE,
                Rs2PrayerEnum.PROTECT_MELEE
        };
        if (!profile.isEnabled())
        {
            prayerDebouncer.disableActiveOverheadPrayers(client, currentTick);
            return;
        }
        // Cancel any queued overhead activation unconditionally so a stale toggle cannot fire during Screech
        dispatcher.cancelPendingOverheadIfDifferent(null, false);
        for (Rs2PrayerEnum p : overheads)
        {
            if (HelperPrayerDebouncer.isPrayerActive(client, p))
            {
                if (dispatcher.isPendingOverheadFor(p, false))
                {
                    continue;
                }
                int delayMs = HelperMicroAssistDispatcher.sampleOverheadDelayMs(
                        humanizer, profile, URGENT_SCREECH_MAX_DELAY_MS);
                dispatcher.schedulePrayerToggle(
                        client, clientThread, humanizer, profile,
                        true, p, false, true, delayMs, activeGuard
                );
            }
        }
    }

    public void handleOverheadPrayer(
            Client client,
            ClientThread clientThread,
            MaggotKingConfig config,
            MaggotKingCombatTracker.OverheadDecision decision,
            int currentTick,
            BooleanSupplier activeGuard)
    {
        if (client == null || config == null || !config.autoSwitchOverheadPrayers())
        {
            return;
        }
        if (!HelperPrayerDebouncer.isPlayerAlive(client))
        {
            return;
        }
        if (decision == MaggotKingCombatTracker.OverheadDecision.PRAY_OFF)
        {
            handleUrgentScreechPrayOff(client, clientThread, config, currentTick, activeGuard);
            return;
        }
        if (decision == null || decision == MaggotKingCombatTracker.OverheadDecision.NONE)
        {
            return;
        }
        if (client.getBoostedSkillLevel(Skill.PRAYER) <= 0)
        {
            return;
        }
        Rs2PrayerEnum target = decision.getRs2Prayer();
        Prayer rlPrayer = decision.getPrayer();
        if (target == null || client.getRealSkillLevel(Skill.PRAYER) < target.getLevel())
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
        dispatcher.cancelPendingOverheadIfDifferent(target);
        int delayMs = HelperMicroAssistDispatcher.sampleOverheadDelayMs(
                humanizer, profile, DEFAULT_OVERHEAD_MAX_DELAY_MS);
        dispatcher.schedulePrayerToggle(
                client, clientThread, humanizer, profile,
                true, target, true, false, delayMs, activeGuard
        );
    }

    public void handlePostKillDisablePrayers(
            Client client,
            ClientThread clientThread,
            MaggotKingConfig config,
            int currentTick,
            BooleanSupplier postKillGuard)
    {
        if (client == null || config == null || !config.autoDisablePrayersOnKill())
        {
            return;
        }
        dispatcher.cancelFightPending();
        dispatcher.cancelPostKillPending();
        HelperHumanizationProfile profile = resolveProfile(config);
        if (!profile.isEnabled())
        {
            prayerDebouncer.disableActivePrayers(client, currentTick);
            return;
        }
        int stagger = 0;
        for (Rs2PrayerEnum prayer : Rs2PrayerEnum.values())
        {
            if (isOverheadPrayer(prayer) || isCommonOffensivePrayer(prayer))
            {
                if (HelperPrayerDebouncer.isPrayerActive(client, prayer))
                {
                    int delayMs = 60 + stagger * 90 + HelperMicroAssistDispatcher.sampleOffensiveDelayMs(humanizer, profile);
                    stagger++;
                    dispatcher.schedulePostKillPrayerDisable(
                            client, clientThread, humanizer, profile,
                            prayer, delayMs, postKillGuard
                    );
                }
            }
        }
    }

    // =========================================================================
    // 2. Weapon-Aware Auto Offensive Prayer
    // =========================================================================

    public static MaggotKingConfig.OffensivePrayerMode resolveOffensiveStyle(
            MaggotKingConfig.OffensivePrayerMode mode,
            String equippedWeaponName)
    {
        if (mode == MaggotKingConfig.OffensivePrayerMode.RANGED
                || mode == MaggotKingConfig.OffensivePrayerMode.MELEE
                || mode == MaggotKingConfig.OffensivePrayerMode.MAGIC)
        {
            return mode;
        }
        if (equippedWeaponName != null && !equippedWeaponName.isEmpty())
        {
            String lower = equippedWeaponName.toLowerCase(Locale.ROOT);
            if (lower.contains("crossbow")
                    || lower.contains("xbow")
                    || lower.contains("bow")
                    || lower.contains("ballista")
                    || lower.contains("blowpipe")
                    || lower.contains("dart")
                    || lower.contains("knife")
                    || lower.contains("atlatl"))
            {
                return MaggotKingConfig.OffensivePrayerMode.RANGED;
            }
            if (lower.contains("staff")
                    || lower.contains("wand")
                    || lower.contains("trident")
                    || lower.contains("sceptre")
                    || lower.contains("shadow")
                    || lower.contains("eye of ayak"))
            {
                return MaggotKingConfig.OffensivePrayerMode.MAGIC;
            }
        }
        return MaggotKingConfig.OffensivePrayerMode.MELEE;
    }

    public void handleOffensivePrayer(
            Client client,
            ClientThread clientThread,
            MaggotKingConfig config,
            String equippedWeaponName,
            int currentTick,
            BooleanSupplier activeGuard)
    {
        if (client == null || config == null || !config.autoOffensivePrayer())
        {
            return;
        }
        if (!HelperPrayerDebouncer.isPlayerAlive(client) || client.getBoostedSkillLevel(Skill.PRAYER) <= 0)
        {
            return;
        }
        MaggotKingConfig.OffensivePrayerMode style = resolveOffensiveStyle(config.offensivePrayerMode(), equippedWeaponName);
        Rs2PrayerEnum best;
        switch (style)
        {
            case RANGED:
                best = Rs2Prayer.getBestRangePrayer();
                break;
            case MAGIC:
                best = Rs2Prayer.getBestMagePrayer();
                break;
            case MELEE:
            default:
                best = Rs2Prayer.getBestMeleePrayer();
                break;
        }
        if (best == null || client.getRealSkillLevel(Skill.PRAYER) < best.getLevel())
        {
            return;
        }
        if (HelperPrayerDebouncer.isPrayerActive(client, best))
        {
            return;
        }
        HelperHumanizationProfile profile = resolveProfile(config);
        if (!profile.isEnabled())
        {
            prayerDebouncer.tryToggle(best, true, false, currentTick);
            return;
        }
        int delayMs = HelperMicroAssistDispatcher.sampleOffensiveDelayMs(humanizer, profile);
        dispatcher.schedulePrayerToggle(
                client, clientThread, humanizer, profile,
                false, best, true, false, delayMs, activeGuard
        );
    }

    // =========================================================================
    // 3. Auto Gear Switching + Larvae Bow Role Lock + Manual Highlights
    // =========================================================================

    public void lockLarvaeRole(int currentTick)
    {
        gearSwitcher.lockRole(ROLE_LOCK_LARVAE, currentTick, 3);
    }

    public void releaseLarvaeRoleIfCleared(boolean hasAirborneLarva)
    {
        if (!hasAirborneLarva)
        {
            gearSwitcher.clearRoleLock();
        }
    }

    public Map<Integer, HelperGearSwitcher.WeaponStyleHighlight> buildManualWeaponHighlights(
            MaggotKingConfig config,
            List<HelperGearSwitcher.InventoryItemSnapshot> inventory)
    {
        if (config == null || !config.manualWeaponStyleHighlights() || inventory == null || inventory.isEmpty())
        {
            return Collections.emptyMap();
        }
        List<String> meleeSpec = HelperGearSwitcher.parseConfiguredEntries(config.specWeaponNames());
        List<String> melee = new ArrayList<>();
        melee.addAll(HelperGearSwitcher.parseConfiguredEntries(config.meleeCrushGearNames()));
        melee.addAll(HelperGearSwitcher.parseConfiguredEntries(config.meleePunishGearNames()));
        List<String> distance = HelperGearSwitcher.parseConfiguredEntries(config.distanceGearNames());
        List<String> magic = config.distanceStyle() == MaggotKingConfig.DistanceStyle.FIRE_MAGIC
                ? distance : Collections.emptyList();
        List<String> ranged = new ArrayList<>(HelperGearSwitcher.parseConfiguredEntries(config.larvaeBowGearNames()));
        if (config.distanceStyle() == MaggotKingConfig.DistanceStyle.HEAVY_RANGED)
        {
            ranged.addAll(distance);
        }
        return HelperGearSwitcher.buildManualWeaponStyleMap(inventory, meleeSpec, melee, magic, ranged);
    }

    public static List<String> buildMeleePunishEntries(List<String> punishEntries, List<String> meleeEntries)
    {
        List<String> merged = new ArrayList<>();
        if (punishEntries != null)
        {
            for (String entry : punishEntries)
            {
                if (entry != null && !entry.isEmpty())
                {
                    merged.add(entry);
                }
            }
        }
        if (meleeEntries != null)
        {
            for (String entry : meleeEntries)
            {
                if (entry == null || entry.isEmpty())
                {
                    continue;
                }
                if (!HelperGearSwitcher.isWeaponItem(-1, entry) || HelperGearSwitcher.isOffhandItem(-1, entry))
                {
                    merged.add(entry);
                }
            }
        }
        return merged;
    }

    public static boolean hasMatchingGear(
            List<String> entries,
            List<HelperGearSwitcher.InventoryItemSnapshot> inventory,
            List<HelperGearSwitcher.WornItemSnapshot> worn)
    {
        if (entries == null || entries.isEmpty())
        {
            return false;
        }
        if (inventory != null)
        {
            for (HelperGearSwitcher.InventoryItemSnapshot item : inventory)
            {
                if (item != null
                        && !item.isNoted()
                        && !HelperGearSwitcher.isUnusableBrokenItem(item.getItemId(), item.getItemName())
                        && HelperGearSwitcher.matchesAnyConfiguredEntry(entries, item.getItemId(), item.getItemName()))
                {
                    return true;
                }
            }
        }
        if (worn != null)
        {
            for (HelperGearSwitcher.WornItemSnapshot item : worn)
            {
                if (item != null
                        && item.getItemId() > 0
                        && !HelperGearSwitcher.isUnusableBrokenItem(item.getItemId(), item.getItemName())
                        && HelperGearSwitcher.matchesAnyConfiguredEntry(entries, item.getItemId(), item.getItemName()))
                {
                    return true;
                }
            }
        }
        return false;
    }

    static boolean isMeleeFamilyRole(MaggotKingCombatTracker.CombatRole role)
    {
        return role == MaggotKingCombatTracker.CombatRole.MELEE_CRUSH
                || role == MaggotKingCombatTracker.CombatRole.MELEE_PUNISH;
    }

    public void handleGearSwitch(
            Client client,
            ClientThread clientThread,
            MaggotKingConfig config,
            MaggotKingCombatTracker.CombatRole targetRole,
            boolean hasAirborneLarva,
            List<HelperGearSwitcher.InventoryItemSnapshot> inventory,
            List<HelperGearSwitcher.WornItemSnapshot> worn,
            int currentTick,
            BooleanSupplier activeGuard)
    {
        if (client == null || config == null || !config.autoGearSwitch() || targetRole == null)
        {
            return;
        }
        if (inventory == null || inventory.isEmpty())
        {
            return;
        }

        // Sub-target lock: keep larvae bow equipped while airborne larvae remain alive or within 3-tick hold
        if (hasAirborneLarva)
        {
            gearSwitcher.lockRole(ROLE_LOCK_LARVAE, currentTick, 3);
            targetRole = MaggotKingCombatTracker.CombatRole.LARVAE_BOW;
        }
        else if (gearSwitcher.isRoleLocked(currentTick))
        {
            targetRole = MaggotKingCombatTracker.CombatRole.LARVAE_BOW;
        }

        if (targetRole == MaggotKingCombatTracker.CombatRole.MELEE_PUNISH && !config.autoPunishWeaponSwap())
        {
            targetRole = MaggotKingCombatTracker.CombatRole.MELEE_CRUSH;
        }

        if (dispatcher.isGearSwitchInFlight())
        {
            MaggotKingCombatTracker.CombatRole activeRole = inFlightRole;
            if (activeRole == targetRole || (isMeleeFamilyRole(activeRole) && isMeleeFamilyRole(targetRole)))
            {
                return;
            }
        }

        List<String> distanceEntries = HelperGearSwitcher.parseConfiguredEntries(config.distanceGearNames());
        List<String> meleeEntries = HelperGearSwitcher.parseConfiguredEntries(config.meleeCrushGearNames());
        List<String> punishEntries = HelperGearSwitcher.parseConfiguredEntries(config.meleePunishGearNames());
        List<String> bowEntries = HelperGearSwitcher.parseConfiguredEntries(config.larvaeBowGearNames());

        // Capture shared base armor dynamically once when wearing primary distance gear
        if (capturedBaseArmourIds == null && targetRole == MaggotKingCombatTracker.CombatRole.DISTANCE)
        {
            List<String> excluded = new ArrayList<>();
            excluded.addAll(meleeEntries);
            excluded.addAll(punishEntries);
            excluded.addAll(bowEntries);
            capturedBaseArmourIds = HelperGearSwitcher.captureBaseArmour(true, worn, excluded);
        }

        List<String> targetEntries;
        switch (targetRole)
        {
            case LARVAE_BOW:
                targetEntries = bowEntries;
                break;
            case MELEE_PUNISH:
                List<String> mergedPunish = buildMeleePunishEntries(punishEntries, meleeEntries);
                targetEntries = mergedPunish.isEmpty() ? meleeEntries : mergedPunish;
                break;
            case MELEE_CRUSH:
                targetEntries = meleeEntries;
                break;
            case DISTANCE:
            default:
                targetEntries = HelperGearSwitcher.withBaseArmour(distanceEntries, capturedBaseArmourIds);
                break;
        }

        if (targetEntries.isEmpty() || !gearSwitcher.canAttemptSwitch(targetRole, currentTick))
        {
            return;
        }

        int emptySlots = HelperGearSwitcher.countEmptyInventorySlots(inventory);
        HelperGearSwitcher.SwitchPlan plan = HelperGearSwitcher.planGearSwitch(targetEntries, inventory, worn, emptySlots);
        lastSwitchBlockedTwoHanded = plan.isBlockedTwoHandedForFullInventory();
        if (plan.getActions().isEmpty())
        {
            return;
        }

        gearSwitcher.markDispatched(targetRole, currentTick);
        HelperHumanizationProfile profile = resolveProfile(config);
        if (!profile.isEnabled())
        {
            inFlightRole = null;
            for (HelperGearSwitcher.EquipAction action : plan.getActions())
            {
                String target = "<col=ff9040>" + action.getItemName() + "</col>";
                clientInvoker.invokeInventoryAction(
                        client, action.getSlot(), action.getItemId(), action.getOption(), target, action.getIdentifier()
                );
            }
            return;
        }
        inFlightRole = targetRole;
        dispatcher.scheduleGearSwitch(
                client, clientThread, humanizer, profile,
                config.staggerGearSwitches(), plan.getActions(), activeGuard
        );
    }

    // =========================================================================
    // 4. Auto Special Attack Orb Activation
    // =========================================================================

    /**
     * Exact special attack energy cost on OSRS's 0..1000 VarPlayerID.SA_ENERGY scale.
     * Returns -1 for unknown/non-spec weapons so the orb is never toggled by mistake.
     */
    public static int getSpecCostForWeapon(int itemId, String weaponName)
    {
        switch (itemId)
        {
            case MaggotKingIds.ITEM_ZARYTE_XBOW:
                return 750;
            case MaggotKingIds.ITEM_BONE_CLAWS:
            case MaggotKingIds.ITEM_CRYSTAL_HALBERD:
                return 300;
            case MaggotKingIds.ITEM_CRIMSON_KISTEN:
            case MaggotKingIds.ITEM_ELDER_MAUL:
            case MaggotKingIds.ITEM_DRAGON_CLAWS:
            case MaggotKingIds.ITEM_VOIDWAKER:
            case MaggotKingIds.ITEM_SGS:
            case MaggotKingIds.ITEM_DRAGON_WARHAMMER:
            case MaggotKingIds.ITEM_WEBWEAVER_CHARGED:
                return 500;
            default:
                break;
        }
        if (weaponName != null)
        {
            String lower = weaponName.toLowerCase(Locale.ROOT);
            if (lower.contains("zaryte crossbow"))
            {
                return 750;
            }
            if (lower.contains("burning claws") || lower.contains("crystal halberd"))
            {
                return 300;
            }
            if (lower.contains("crimson kisten")
                    || lower.contains("elder maul")
                    || lower.contains("dragon claws")
                    || lower.contains("voidwaker")
                    || lower.contains("saradomin godsword")
                    || lower.contains("dragon warhammer")
                    || lower.contains("webweaver"))
            {
                return 500;
            }
        }
        return -1;
    }

    public void handleAutoSpecOrb(
            Client client,
            ClientThread clientThread,
            MaggotKingConfig config,
            int equippedWeaponId,
            String equippedWeaponName,
            int currentTick,
            BooleanSupplier activeGuard)
    {
        if (client == null || config == null || !config.autoSpecialAttackOrb())
        {
            return;
        }
        if (lastSpecOrbTick != Integer.MIN_VALUE && (currentTick - lastSpecOrbTick) < SPEC_ORB_DEBOUNCE_TICKS)
        {
            return;
        }
        int cost = getSpecCostForWeapon(equippedWeaponId, equippedWeaponName);
        if (cost <= 0)
        {
            return;
        }
        List<String> specEntries = HelperGearSwitcher.parseConfiguredEntries(config.specWeaponNames());
        if (!HelperGearSwitcher.matchesAnyConfiguredEntry(specEntries, equippedWeaponId, equippedWeaponName))
        {
            return;
        }
        int energy = client.getVarpValue(MaggotKingIds.VARP_SA_ENERGY);
        int specActive = client.getVarpValue(MaggotKingIds.VARP_SA_ATTACK);
        if (energy < cost || specActive != 0)
        {
            return;
        }
        prevSpecOrbTick = lastSpecOrbTick;
        lastSpecOrbTick = currentTick;
        HelperHumanizationProfile profile = resolveProfile(config);
        int delayMs = HelperMicroAssistDispatcher.sampleOverheadDelayMs(humanizer, profile, 95);
        dispatcher.scheduleSpecOrbClick(
                client,
                clientThread,
                humanizer,
                profile,
                delayMs,
                activeGuard,
                () -> client.getVarpValue(MaggotKingIds.VARP_SA_ENERGY) >= cost
                        && client.getVarpValue(MaggotKingIds.VARP_SA_ATTACK) == 0
        );
    }

    // =========================================================================
    // 5. Auto-Consumables (including Stymphike tartare & Dull ancient medal)
    // =========================================================================

    public void handleConsumables(
            Client client,
            ClientThread clientThread,
            MaggotKingConfig config,
            List<HelperGearSwitcher.InventoryItemSnapshot> inventory,
            int currentTick,
            boolean blockingUiOpen,
            BooleanSupplier activeGuard)
    {
        handleConsumables(client, clientThread, config, inventory, currentTick, blockingUiOpen, false, activeGuard);
    }

    public void handleConsumables(
            Client client,
            ClientThread clientThread,
            MaggotKingConfig config,
            List<HelperGearSwitcher.InventoryItemSnapshot> inventory,
            int currentTick,
            boolean blockingUiOpen,
            boolean criticalOnly,
            BooleanSupplier activeGuard)
    {
        if (client == null || config == null || inventory == null || inventory.isEmpty())
        {
            return;
        }
        boolean alive = HelperPrayerDebouncer.isPlayerAlive(client);
        if (!alive || blockingUiOpen)
        {
            return;
        }

        int currentHp = client.getBoostedSkillLevel(Skill.HITPOINTS);
        int maxHp = client.getRealSkillLevel(Skill.HITPOINTS);
        int currentPrayer = client.getBoostedSkillLevel(Skill.PRAYER);
        int maxPrayer = client.getRealSkillLevel(Skill.PRAYER);
        boolean critical = currentHp > 0 && currentHp <= HelperConsumableManager.percentToHp(config.comboEatAtHpPercent(), maxHp);
        if (criticalOnly && !critical)
        {
            return;
        }

        int lastPotionTick = consumableManager.getLastPotionTick();
        boolean canPotion = lastPotionTick == Integer.MIN_VALUE
                || (currentTick - lastPotionTick) >= HelperConsumableManager.POTION_COOLDOWN_TICKS;
        boolean needsPriorityAntiVenom = config.autoDrinkAntiVenom()
                && canPotion
                && currentPrayer > 15
                && client.getVarpValue(MaggotKingIds.VARP_POISON) >= MaggotKingPlugin.ANTIVENOM_PROACTIVE_SIP_CUTOFF
                && hasAntiVenomPlusInSnapshot(inventory);

        // Prefer Dull ancient medal over prayer pots when regen timer is idle and HP is not critical
        if (!critical
                && !needsPriorityAntiVenom
                && config.autoUseDullAncientMedal()
                && config.autoRestorePrayer()
                && currentPrayer <= config.prayerRestoreThreshold()
                && client.getVarbitValue(MaggotKingIds.VARBIT_MEDAL_PRAYER_TIMER) == 0
                && (lastMedalUseTick == Integer.MIN_VALUE || (currentTick - lastMedalUseTick) >= MEDAL_DEBOUNCE_TICKS))
        {
            HelperGearSwitcher.InventoryItemSnapshot medal = findItemById(inventory, MaggotKingIds.ITEM_DULL_ANCIENT_MEDAL);
            if (medal != null)
            {
                prevMedalUseTick = lastMedalUseTick;
                lastMedalUseTick = currentTick;
                pendingConsumableKind = PendingConsumableKind.MEDAL;
                prevConsumableState = null;
                HelperHumanizationProfile profile = resolveProfile(config);
                int delayMs = HelperMicroAssistDispatcher.sampleConsumableDelayMs(humanizer, profile, false);
                dispatcher.scheduleInventoryAction(
                        client, clientThread, humanizer, profile,
                        medal.getSlot(), medal.getItemId(), medal.getItemName(),
                        "Activate", 2, delayMs, activeGuard
                );
                return;
            }
        }

        int maxDrain = Math.max(
                0,
                Math.max(
                        client.getRealSkillLevel(Skill.ATTACK) - client.getBoostedSkillLevel(Skill.ATTACK),
                        Math.max(
                                client.getRealSkillLevel(Skill.STRENGTH) - client.getBoostedSkillLevel(Skill.STRENGTH),
                                client.getRealSkillLevel(Skill.RANGED) - client.getBoostedSkillLevel(Skill.RANGED)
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
                .poisonVarp(client.getVarpValue(MaggotKingIds.VARP_POISON))
                .staminaActive(false)
                .runEnergy(client.getEnergy() / 100)
                .currentTick(currentTick)
                .autoEatFood(config.autoEatFood())
                .eatAtHp(HelperConsumableManager.percentToHp(config.eatAtHpPercent(), maxHp))
                .comboEatAtHp(HelperConsumableManager.percentToHp(config.comboEatAtHpPercent(), maxHp))
                .preferredFoodId(config.foodType() != null ? config.foodType().getPrimaryItemId() : ItemID.ANGLERFISH)
                .useSaradominBrews(config.useSaradominBrews())
                .preferBrewsFirst(config.preferBrewsFirst())
                .autoRestorePrayer(!criticalOnly && config.autoRestorePrayer())
                .prayerThreshold(config.prayerRestoreThreshold())
                .autoBrewRestorePairing(!criticalOnly && config.autoBrewRestorePairing())
                .brewSipsPerRestore(config.brewSipsPerRestore())
                .autoDrinkAntiVenom(!criticalOnly && config.autoDrinkAntiVenom())
                .maintainAntiVenomImmunity(!criticalOnly && config.autoDrinkAntiVenom())
                .prioritizeAntiVenomImmunityMaintenance(!criticalOnly && config.autoDrinkAntiVenom())
                .antiVenomImmunityVarpCutoff(MaggotKingPlugin.ANTIVENOM_PROACTIVE_SIP_CUTOFF)
                .autoDrinkStamina(false)
                .extraSolidFoodIds(VAMPYRIUM_EXTRA_SOLID_FOOD_IDS)
                .build();

        List<HelperConsumableManager.ConsumableAction> actions = consumableManager.planTickActions(input);
        if (actions.isEmpty())
        {
            return;
        }

        HelperHumanizationProfile profile = resolveProfile(config);
        if (critical || !profile.isEnabled())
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
            // Schedule only the highest-priority single action per tick so a second call never cancels the first
            HelperConsumableManager.ConsumableAction action = actions.get(0);
            prevConsumableState = new int[]{
                    consumableManager.getLastHardFoodTick(),
                    consumableManager.getLastKarambwanTick(),
                    consumableManager.getLastPotionTick(),
                    consumableManager.getBrewSipsSinceRestore()
            };
            pendingConsumableKind = PendingConsumableKind.CONSUMABLE;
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
    // 6. Auto-Cast Arceuus Thralls
    // =========================================================================

    public void handleAutoThrall(
            Client client,
            ClientThread clientThread,
            MaggotKingConfig config,
            int currentTick,
            BooleanSupplier activeGuard)
    {
        if (client == null || config == null || !config.autoCastThralls())
        {
            return;
        }
        if (lastThrallCastTick != Integer.MIN_VALUE && (currentTick - lastThrallCastTick) < THRALL_RECAST_DEBOUNCE_TICKS)
        {
            return;
        }
        if (client.getVarbitValue(MaggotKingIds.VARBIT_RESURRECTION_ACTIVE) != 0
                || client.getVarbitValue(MaggotKingIds.VARBIT_RESURRECTION_COOLDOWN) != 0
                || client.getVarbitValue(MaggotKingIds.VARBIT_SPELLBOOK) != Rs2Spellbook.ARCEUUS.getValue())
        {
            return;
        }
        if (!Rs2Inventory.hasItem(MaggotKingIds.ITEM_BOOK_OF_THE_DEAD)
                && !Rs2Equipment.isWearing(MaggotKingIds.ITEM_BOOK_OF_THE_DEAD))
        {
            return;
        }

        int magicLvl = client.getBoostedSkillLevel(Skill.MAGIC);
        int prayerLvl = client.getBoostedSkillLevel(Skill.PRAYER);
        ThrallSelection selection = resolveBestThrall(client, config.preferredThrall(), magicLvl, prayerLvl);
        if (selection == null)
        {
            return;
        }

        prevThrallCastTick = lastThrallCastTick;
        lastThrallCastTick = currentTick;
        HelperHumanizationProfile profile = resolveProfile(config);
        int delayMs = HelperMicroAssistDispatcher.sampleUtilityDelayMs(humanizer, profile);
        dispatcher.scheduleSpellCast(
                client, clientThread, humanizer, profile,
                selection.componentId, selection.name, delayMs, activeGuard
        );
    }

    private static final class ThrallSelection
    {
        final int componentId;
        final String name;

        ThrallSelection(int componentId, String name)
        {
            this.componentId = componentId;
            this.name = name;
        }
    }

    private static ThrallSelection resolveBestThrall(Client client, MaggotKingConfig.ThrallType type, int magicLvl, int prayerLvl)
    {
        MaggotKingConfig.ThrallType t = type != null ? type : MaggotKingConfig.ThrallType.GHOST;
        if (magicLvl >= 76 && prayerLvl >= 6 && hasThrallRunes(client, 1, 5, 10))
        {
            return new ThrallSelection(thrallComponentId(t, 3), "Resurrect Greater " + t.getDisplayName());
        }
        if (magicLvl >= 57 && prayerLvl >= 4 && hasThrallRunes(client, 1, 1, 5))
        {
            return new ThrallSelection(thrallComponentId(t, 2), "Resurrect Superior " + t.getDisplayName());
        }
        if (magicLvl >= 38 && prayerLvl >= 2 && hasThrallRunes(client, 1, 0, 1))
        {
            return new ThrallSelection(thrallComponentId(t, 1), "Resurrect Lesser " + t.getDisplayName());
        }
        return null;
    }

    private static boolean hasThrallRunes(Client client, int cosmic, int blood, int fire)
    {
        if (client == null)
        {
            return false;
        }
        net.runelite.api.ItemContainer inv = client.getItemContainer(net.runelite.api.gameval.InventoryID.INV);
        net.runelite.api.ItemContainer worn = client.getItemContainer(net.runelite.api.gameval.InventoryID.WORN);
        int cosmicOwned = net.runelite.client.plugins.microbot.helpercommon.HelperRunePouchUtil.getRuneCountInPossession(client, inv, worn, Runes.COSMIC);
        int bloodOwned = net.runelite.client.plugins.microbot.helpercommon.HelperRunePouchUtil.getRuneCountInPossession(client, inv, worn, Runes.BLOOD);
        int fireOwned = net.runelite.client.plugins.microbot.helpercommon.HelperRunePouchUtil.getRuneCountInPossession(client, inv, worn, Runes.FIRE);
        return cosmicOwned >= cosmic && bloodOwned >= blood && fireOwned >= fire;
    }

    private static int thrallComponentId(MaggotKingConfig.ThrallType type, int tier)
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

    // =========================================================================
    // 7. Menu Entry Swaps (onPostMenuSort)
    // =========================================================================

    public void applyMenuSwaps(Client client, MaggotKingConfig config)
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

        // Shift/Ctrl + Walk Here swap over Maggot King, larvae, and head clickbox
        if (config.shiftClickWalkHere()
                && (client.isKeyPressed(KeyCode.KC_SHIFT) || client.isKeyPressed(KeyCode.KC_CONTROL)))
        {
            if (swapWalkHereToTop(menu, entries))
            {
                return;
            }
        }

        // Prioritize Attack Ur-maggot larvae above Attack Maggot King when overlapping
        if (config.leftClickPrioritizeLarvae())
        {
            if (swapLarvaAttackAboveBoss(menu, entries))
            {
                return;
            }
        }

        // Corpse loot preference swap (Open-stomach vs Take-eggs)
        if (config.leftClickCorpseSwap())
        {
            String preferredOption = config.corpseLootPreference().getMenuOption();
            if (swapCorpseOptionToTop(menu, entries, preferredOption))
            {
                return;
            }
        }

        // Opt-in Aranei scout quick-travel left-click swap
        if (config.leftClickScoutTravelSwap())
        {
            if (!swapOptionToTopByTarget(menu, entries, "aranei", "Follow"))
            {
                swapOptionToTopByTarget(menu, entries, "aranei", "Sangvesti");
            }
        }
    }

    public static boolean swapLarvaAttackAboveBoss(Menu menu, MenuEntry[] entries)
    {
        if (menu == null || entries == null || entries.length < 2)
        {
            return false;
        }
        int topIdx = entries.length - 1;
        MenuEntry top = entries[topIdx];
        if (top == null || !cleanLower(top.getOption()).equals("attack")
                || !cleanLower(top.getTarget()).contains("maggot king"))
        {
            return false;
        }
        for (int i = topIdx - 1; i >= 0; i--)
        {
            MenuEntry candidate = entries[i];
            if (candidate != null
                    && cleanLower(candidate.getOption()).equals("attack")
                    && cleanLower(candidate.getTarget()).contains("ur-maggot"))
            {
                entries[i] = top;
                entries[topIdx] = candidate;
                menu.setMenuEntries(entries);
                return true;
            }
        }
        return false;
    }

    public static boolean swapWalkHereToTop(Menu menu, MenuEntry[] entries)
    {
        if (menu == null || entries == null || entries.length < 2)
        {
            return false;
        }
        int topIdx = entries.length - 1;
        MenuEntry top = entries[topIdx];
        if (top == null || top.getType() == MenuAction.WALK)
        {
            return false;
        }
        String topTarget = cleanLower(top.getTarget());
        if (!topTarget.contains("maggot king")
                && !topTarget.contains("ur-maggot")
                && !topTarget.contains("maggot king head"))
        {
            return false;
        }
        for (int i = topIdx - 1; i >= 0; i--)
        {
            if (entries[i] != null && entries[i].getType() == MenuAction.WALK)
            {
                MenuEntry walk = entries[i];
                entries[i] = top;
                entries[topIdx] = walk;
                menu.setMenuEntries(entries);
                return true;
            }
        }
        return false;
    }

    public static boolean swapCorpseOptionToTop(Menu menu, MenuEntry[] entries, String preferredOption)
    {
        if (menu == null || entries == null || entries.length < 2 || preferredOption == null)
        {
            return false;
        }
        boolean hasOpenStomach = false;
        boolean hasTakeEggs = false;
        int preferredIdx = -1;
        for (int i = 0; i < entries.length; i++)
        {
            MenuEntry e = entries[i];
            if (e == null)
            {
                continue;
            }
            String opt = cleanLower(e.getOption());
            if (opt.equals("open-stomach"))
            {
                hasOpenStomach = true;
            }
            else if (opt.equals("take-eggs"))
            {
                hasTakeEggs = true;
            }
            if (opt.equals(preferredOption.toLowerCase(Locale.ROOT)))
            {
                preferredIdx = i;
            }
        }
        if (!hasOpenStomach || !hasTakeEggs || preferredIdx < 0 || preferredIdx == entries.length - 1)
        {
            return false;
        }
        int topIdx = entries.length - 1;
        MenuEntry tmp = entries[topIdx];
        entries[topIdx] = entries[preferredIdx];
        entries[preferredIdx] = tmp;
        menu.setMenuEntries(entries);
        return true;
    }

    private static boolean swapOptionToTopByTarget(Menu menu, MenuEntry[] entries, String targetSubstr, String option)
    {
        String targetLower = targetSubstr.toLowerCase(Locale.ROOT);
        String optLower = option.toLowerCase(Locale.ROOT);
        int topIdx = entries.length - 1;
        for (int i = 0; i < topIdx; i++)
        {
            MenuEntry e = entries[i];
            if (e == null)
            {
                continue;
            }
            if (cleanLower(e.getTarget()).contains(targetLower) && cleanLower(e.getOption()).equals(optLower))
            {
                MenuEntry tmp = entries[topIdx];
                entries[topIdx] = e;
                entries[i] = tmp;
                menu.setMenuEntries(entries);
                return true;
            }
        }
        return false;
    }

    private static String cleanLower(String raw)
    {
        return raw == null ? "" : Text.removeTags(raw).toLowerCase(Locale.ROOT).trim();
    }

    private static HelperHumanizationProfile resolveProfile(MaggotKingConfig config)
    {
        return config != null && config.humanizationProfile() != null
                ? config.humanizationProfile()
                : HelperHumanizationProfile.BALANCED;
    }

    private static boolean isOverheadPrayer(Rs2PrayerEnum prayer)
    {
        return prayer == Rs2PrayerEnum.PROTECT_MAGIC
                || prayer == Rs2PrayerEnum.PROTECT_RANGE
                || prayer == Rs2PrayerEnum.PROTECT_MELEE
                || prayer == Rs2PrayerEnum.RETRIBUTION
                || prayer == Rs2PrayerEnum.REDEMPTION
                || prayer == Rs2PrayerEnum.SMITE;
    }

    private static boolean isCommonOffensivePrayer(Rs2PrayerEnum prayer)
    {
        return prayer == Rs2PrayerEnum.PIETY
                || prayer == Rs2PrayerEnum.RIGOUR
                || prayer == Rs2PrayerEnum.AUGURY
                || prayer == Rs2PrayerEnum.CHIVALRY
                || prayer == Rs2PrayerEnum.ULTIMATE_STRENGTH
                || prayer == Rs2PrayerEnum.SUPERHUMAN_STRENGTH
                || prayer == Rs2PrayerEnum.BURST_STRENGTH
                || prayer == Rs2PrayerEnum.EAGLE_EYE
                || prayer == Rs2PrayerEnum.DEAD_EYE
                || prayer == Rs2PrayerEnum.HAWK_EYE
                || prayer == Rs2PrayerEnum.SHARP_EYE
                || prayer == Rs2PrayerEnum.MYSTIC_MIGHT
                || prayer == Rs2PrayerEnum.MYSTIC_VIGOUR
                || prayer == Rs2PrayerEnum.MYSTIC_LORE
                || prayer == Rs2PrayerEnum.MYSTIC_WILL;
    }

    private static HelperGearSwitcher.InventoryItemSnapshot findItemById(
            List<HelperGearSwitcher.InventoryItemSnapshot> inventory,
            int itemId)
    {
        for (HelperGearSwitcher.InventoryItemSnapshot item : inventory)
        {
            if (item != null && item.getItemId() == itemId && !item.isNoted())
            {
                return item;
            }
        }
        return null;
    }

    private static boolean hasAntiVenomPlusInSnapshot(List<HelperGearSwitcher.InventoryItemSnapshot> inventory)
    {
        if (inventory == null || inventory.isEmpty())
        {
            return false;
        }
        for (HelperGearSwitcher.InventoryItemSnapshot item : inventory)
        {
            if (item == null || item.isNoted())
            {
                continue;
            }
            for (int avId : HelperConsumableManager.VENOM_IMMUNITY_ONLY_PRIORITY_IDS)
            {
                if (item.getItemId() == avId)
                {
                    return true;
                }
            }
        }
        return false;
    }
}
