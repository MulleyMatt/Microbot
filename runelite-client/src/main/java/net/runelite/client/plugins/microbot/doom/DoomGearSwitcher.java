package net.runelite.client.plugins.microbot.doom;

import com.google.common.collect.ImmutableSet;
import lombok.Value;
import net.runelite.api.HeadIcon;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.NpcID;
import net.runelite.client.util.Text;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.LongSupplier;

/**
 * Pure gear-switch planner and client-thread-safe CC_OP dispatch debouncer for Doom of Mokhaiotl.
 * Handles Main Ranged, Melee Punish, Shield Demonbane, Colored/Neutral Demonic Larvae, and Car Phase swaps.
 */
public final class DoomGearSwitcher
{
    public enum GearRole
    {
        MAIN_RANGED("Main Ranged"),
        MELEE_PUNISH("Melee Punish"),
        SHIELD_DEMONBANE("Shield Demonbane"),
        MELEE_LARVA("Melee Larva"),
        MAGIC_LARVA("Magic Larva"),
        RANGED_LARVA("Ranged Larva"),
        CAR_PHASE("Car Phase");

        private final String displayName;

        GearRole(String displayName)
        {
            this.displayName = displayName;
        }

        public String getDisplayName()
        {
            return displayName;
        }
    }

    public static final int SAME_ROLE_RETRY_TICKS = 2;
    public static final long SAME_ROLE_RETRY_COOLDOWN_MS = 1_000L;

    private static final List<String> EQUIP_VERBS = List.of("Wear", "Wield", "Equip");

    private static final Set<Integer> OFFHAND_ITEM_IDS = ImmutableSet.of(
            ItemID.BOOK_OF_THE_DEAD,
            ItemID.INFERNAL_DEFENDER,
            ItemID.INFERNAL_DEFENDER_TROUVER,
            ItemID.INFERNAL_DEFENDER_GHOMMAL_5,
            ItemID.INFERNAL_DEFENDER_GHOMMAL_5_TROUVER,
            ItemID.INFERNAL_DEFENDER_GHOMMAL_6,
            ItemID.INFERNAL_DEFENDER_GHOMMAL_6_TROUVER
    );

    private static final Set<Integer> TWO_HANDED_WEAPON_IDS = ImmutableSet.of(
            ItemID.SCORCHING_BOW,
            ItemID.TWISTED_BOW,
            ItemID.CRYSTAL_HALBERD,
            ItemID.NZONE_CRYSTAL_HALBERD_NEW,
            ItemID.NZONE_CRYSTAL_HALBERD_1000,
            ItemID.NZONE_CRYSTAL_HALBERD_900,
            ItemID.NZONE_CRYSTAL_HALBERD_800,
            ItemID.NZONE_CRYSTAL_HALBERD_700,
            ItemID.NZONE_CRYSTAL_HALBERD_600,
            ItemID.NZONE_CRYSTAL_HALBERD_500,
            ItemID.NZONE_CRYSTAL_HALBERD_400,
            ItemID.NOXIOUS_HALBERD,
            ItemID.SCYTHE_OF_VITUR,
            ItemID.DUAL_MACUAHUITL,
            ItemID.ROSEWOOD_BLOWPIPE,
            ItemID.TOXIC_BLOWPIPE,
            ItemID.TOXIC_BLOWPIPE_LOADED,
            ItemID.TOXIC_BLOWPIPE_ORNAMENT,
            ItemID.TOXIC_BLOWPIPE_LOADED_ORNAMENT
    );

    @Value
    public static class InventoryItemSnapshot
    {
        int slot;
        int itemId;
        String itemName;
        boolean noted;
        String[] widgetActions;
        String[] compositionActions;
    }

    @Value
    public static class WornItemSnapshot
    {
        int itemId;
        String itemName;
    }

    @Value
    public static class OptionAndIdentifier
    {
        String option;
        int identifier;
    }

    @Value
    public static class EquipAction
    {
        int slot;
        int itemId;
        String itemName;
        String option;
        int identifier;
    }

    @Value
    public static class SwitchPlan
    {
        List<EquipAction> actions;
        boolean blockedTwoHandedForFullInventory;
    }

    private GearRole lastTargetRole;
    private int lastAttemptTick = Integer.MIN_VALUE;
    private long lastAttemptMs = Long.MIN_VALUE;

    private Consumer<EquipAction> testDispatcher;
    private LongSupplier clockMillis = System::currentTimeMillis;

    public void setDispatcherForTest(Consumer<EquipAction> testDispatcher)
    {
        this.testDispatcher = testDispatcher;
    }

    public void setClockForTest(LongSupplier clockMillis)
    {
        if (clockMillis != null)
        {
            this.clockMillis = clockMillis;
        }
    }

    public void reset()
    {
        lastTargetRole = null;
        lastAttemptTick = Integer.MIN_VALUE;
        lastAttemptMs = Long.MIN_VALUE;
    }

    /**
     * Pure decision helper: maps a larva NPC ID and overheads to its required gear role.
     */
    public static GearRole resolveLarvaGearRole(
            int larvaNpcId,
            Set<HeadIcon> protectedStyles,
            boolean hasMagicLarvaGearAvailable,
            boolean hasMeleeLarvaGearAvailable)
    {
        if (larvaNpcId == NpcID.DOM_DEMONIC_ENERGY_MAGE
                || larvaNpcId == NpcID.DOM_DEMONIC_ENERGY_GIANT_MAGE)
        {
            return GearRole.MAGIC_LARVA;
        }
        if (larvaNpcId == NpcID.DOM_DEMONIC_ENERGY_MELEE)
        {
            return GearRole.MELEE_LARVA;
        }
        if (larvaNpcId == NpcID.DOM_DEMONIC_ENERGY_RANGE
                || larvaNpcId == NpcID.DOM_DEMONIC_ENERGY_GIANT_RANGE)
        {
            return GearRole.RANGED_LARVA;
        }
        if (larvaNpcId == NpcID.DOM_DEMONIC_ENERGY)
        {
            if (protectedStyles != null && protectedStyles.contains(HeadIcon.RANGED))
            {
                if (hasMagicLarvaGearAvailable)
                {
                    return GearRole.MAGIC_LARVA;
                }
                if (hasMeleeLarvaGearAvailable)
                {
                    return GearRole.MELEE_LARVA;
                }
            }
            return GearRole.RANGED_LARVA;
        }
        return null;
    }

    /**
     * Pure decision helper: detects whether the player is currently wearing a dedicated
     * Magic or Melee larva weapon (not shared with Main Ranged / Shield / Melee Punish)
     * so manual larva swaps are preserved while larvae remain alive.
     */
    public static GearRole detectManualLarvaWeaponRole(
            List<WornItemSnapshot> worn,
            List<String> magicLarvaEntries,
            List<String> meleeLarvaEntries,
            List<String> mainRangedEntries,
            List<String> shieldEntries,
            List<String> meleePunishEntries)
    {
        if (worn == null || worn.isEmpty())
        {
            return null;
        }
        for (WornItemSnapshot item : worn)
        {
            if (item == null)
            {
                continue;
            }
            int id = item.getItemId();
            String name = item.getItemName();
            if (matchesAnyConfiguredEntry(magicLarvaEntries, id, name)
                    && !matchesAnyConfiguredEntry(mainRangedEntries, id, name)
                    && !matchesAnyConfiguredEntry(shieldEntries, id, name))
            {
                return GearRole.MAGIC_LARVA;
            }
            if (matchesAnyConfiguredEntry(meleeLarvaEntries, id, name)
                    && !matchesAnyConfiguredEntry(mainRangedEntries, id, name)
                    && !matchesAnyConfiguredEntry(shieldEntries, id, name)
                    && !matchesAnyConfiguredEntry(meleePunishEntries, id, name))
            {
                return GearRole.MELEE_LARVA;
            }
        }
        return null;
    }

    /**
     * Pure decision helper: resolves which gear role should be equipped right now.
     */
    public static GearRole resolveDesiredGearRole(
            boolean inActiveFight,
            DoomPhase phase,
            int targetedLarvaNpcId,
            Set<HeadIcon> targetedLarvaProtectedStyles,
            boolean autoSwitchMeleePunish,
            boolean autoSwitchShieldPhase,
            boolean autoSwitchLarvae,
            boolean autoSwitchCarPhase,
            boolean hasCarPhaseGearAvailable,
            boolean hasMagicLarvaGearAvailable,
            boolean hasMeleeLarvaGearAvailable)
    {
        return resolveDesiredGearRole(
                inActiveFight,
                phase,
                targetedLarvaNpcId,
                targetedLarvaProtectedStyles,
                null,
                false,
                autoSwitchMeleePunish,
                autoSwitchShieldPhase,
                autoSwitchLarvae,
                autoSwitchCarPhase,
                hasCarPhaseGearAvailable,
                hasMagicLarvaGearAvailable,
                hasMeleeLarvaGearAvailable
        );
    }

    /**
     * Pure decision helper: resolves which gear role should be equipped right now,
     * holding {@code lockedLarvaRole} calmly while larvae remain alive.
     */
    public static GearRole resolveDesiredGearRole(
            boolean inActiveFight,
            DoomPhase phase,
            int targetedLarvaNpcId,
            Set<HeadIcon> targetedLarvaProtectedStyles,
            GearRole lockedLarvaRole,
            boolean hasLivingLarvae,
            boolean autoSwitchMeleePunish,
            boolean autoSwitchShieldPhase,
            boolean autoSwitchLarvae,
            boolean autoSwitchCarPhase,
            boolean hasCarPhaseGearAvailable,
            boolean hasMagicLarvaGearAvailable,
            boolean hasMeleeLarvaGearAvailable)
    {
        if (!inActiveFight)
        {
            return null;
        }

        if (phase == DoomPhase.MELEE_PUNISH && autoSwitchMeleePunish)
        {
            return GearRole.MELEE_PUNISH;
        }

        if (autoSwitchLarvae)
        {
            if (targetedLarvaNpcId > 0)
            {
                GearRole targetRole = resolveLarvaGearRole(
                        targetedLarvaNpcId,
                        targetedLarvaProtectedStyles,
                        hasMagicLarvaGearAvailable,
                        hasMeleeLarvaGearAvailable
                );
                if (targetRole != null)
                {
                    return targetRole;
                }
            }
            if (lockedLarvaRole != null && hasLivingLarvae)
            {
                return lockedLarvaRole;
            }
        }

        if (phase == DoomPhase.SHIELD && autoSwitchShieldPhase)
        {
            return GearRole.SHIELD_DEMONBANE;
        }
        if (phase == DoomPhase.BURROW_CAR && autoSwitchCarPhase && hasCarPhaseGearAvailable)
        {
            return GearRole.CAR_PHASE;
        }
        return GearRole.MAIN_RANGED;
    }

    public boolean canAttemptSwitch(GearRole targetRole, int currentTick)
    {
        if (targetRole == null)
        {
            return false;
        }
        if (lastTargetRole == null || lastTargetRole != targetRole)
        {
            return true;
        }
        boolean enoughTicks = lastAttemptTick == Integer.MIN_VALUE
                || (currentTick - lastAttemptTick) >= SAME_ROLE_RETRY_TICKS;
        long nowMs = clockMillis.getAsLong();
        boolean enoughMs = lastAttemptMs == Long.MIN_VALUE
                || (nowMs - lastAttemptMs) >= SAME_ROLE_RETRY_COOLDOWN_MS;
        return enoughTicks && enoughMs;
    }

    public boolean tryAcceptBatch(GearRole targetRole, SwitchPlan plan, int currentTick)
    {
        if (targetRole == null || plan == null || plan.getActions().isEmpty())
        {
            return false;
        }
        if (!canAttemptSwitch(targetRole, currentTick))
        {
            return false;
        }
        lastTargetRole = targetRole;
        lastAttemptTick = currentTick;
        lastAttemptMs = clockMillis.getAsLong();
        return true;
    }

    public boolean tryDispatch(
            GearRole targetRole,
            SwitchPlan plan,
            int currentTick,
            Consumer<EquipAction> liveDispatcher)
    {
        if (targetRole == null || plan == null || plan.getActions().isEmpty())
        {
            return false;
        }
        if (!canAttemptSwitch(targetRole, currentTick))
        {
            return false;
        }

        Consumer<EquipAction> dispatcher = testDispatcher != null ? testDispatcher : liveDispatcher;
        if (dispatcher == null)
        {
            return false;
        }

        for (EquipAction action : plan.getActions())
        {
            dispatcher.accept(action);
        }

        lastTargetRole = targetRole;
        lastAttemptTick = currentTick;
        lastAttemptMs = clockMillis.getAsLong();
        return true;
    }

    public static List<String> parseConfiguredEntries(String rawConfig)
    {
        if (rawConfig == null || rawConfig.trim().isEmpty())
        {
            return Collections.emptyList();
        }
        String[] parts = rawConfig.split("[,;\\r\\n]+");
        Set<String> deduplicated = new LinkedHashSet<>();
        for (String part : parts)
        {
            String normalized = normalizeEntryToken(part);
            if (!normalized.isEmpty())
            {
                deduplicated.add(normalized);
            }
        }
        return deduplicated.isEmpty() ? Collections.emptyList() : new ArrayList<>(deduplicated);
    }

    public static String normalizeEntryToken(String raw)
    {
        if (raw == null)
        {
            return "";
        }
        String normalized = normalizeItemText(raw);
        if (normalized.isEmpty())
        {
            return "";
        }
        switch (normalized)
        {
            case "scobo":
                return "scorching bow";
            case "tbow":
                return "twisted bow";
            case "chally":
                return "crystal halberd";
            case "nhally":
            case "nox hally":
                return "noxious halberd";
            case "zcb":
                return "zaryte crossbow";
            case "ayak":
                return "eye of ayak";
            case "slayer staff":
            case "slayers staff":
                return "slayer's staff";
            default:
                return normalized;
        }
    }

    public static boolean isUnusableGear(int itemId, String itemName)
    {
        if (itemId == ItemID.ROSEWOOD_BLOWPIPE_EMPTY)
        {
            return true;
        }
        String lower = normalizeItemText(itemName);
        if (lower.isEmpty())
        {
            return false;
        }
        return lower.contains("(broken)")
                || lower.contains("(uncharged)")
                || lower.contains("(empty)")
                || lower.endsWith(" (0)")
                || lower.endsWith("(0)");
    }

    public static boolean matchesConfiguredEntry(String normalizedToken, int itemId, String itemName)
    {
        if (normalizedToken == null || normalizedToken.isEmpty() || isUnusableGear(itemId, itemName))
        {
            return false;
        }
        if (isAllDigits(normalizedToken))
        {
            try
            {
                return Integer.parseInt(normalizedToken) == itemId;
            }
            catch (NumberFormatException ignored)
            {
                return false;
            }
        }
        String normName = normalizeItemText(itemName);
        if (normName.isEmpty())
        {
            return false;
        }
        return normName.equals(normalizedToken)
                || normName.startsWith(normalizedToken + " (")
                || normName.startsWith(normalizedToken + " ")
                || (normalizedToken.length() >= 4 && normName.contains(normalizedToken));
    }

    public static boolean matchesAnyConfiguredEntry(List<String> normalizedTokens, int itemId, String itemName)
    {
        if (normalizedTokens == null || normalizedTokens.isEmpty())
        {
            return false;
        }
        for (String token : normalizedTokens)
        {
            if (matchesConfiguredEntry(token, itemId, itemName))
            {
                return true;
            }
        }
        return false;
    }

    public static boolean hasMatchingGearInInventoryOrWorn(
            List<String> normalizedTokens,
            List<InventoryItemSnapshot> inventory,
            List<WornItemSnapshot> worn)
    {
        if (normalizedTokens == null || normalizedTokens.isEmpty())
        {
            return false;
        }
        if (worn != null)
        {
            for (WornItemSnapshot item : worn)
            {
                if (item != null && matchesAnyConfiguredEntry(normalizedTokens, item.getItemId(), item.getItemName()))
                {
                    return true;
                }
            }
        }
        if (inventory != null)
        {
            for (InventoryItemSnapshot item : inventory)
            {
                if (item != null && !item.isNoted()
                        && matchesAnyConfiguredEntry(normalizedTokens, item.getItemId(), item.getItemName()))
                {
                    return true;
                }
            }
        }
        return false;
    }

    public static OptionAndIdentifier resolveEquipOptionAndIdentifier(
            String[] widgetActions,
            String[] compositionActions)
    {
        for (String verb : EQUIP_VERBS)
        {
            if (widgetActions != null)
            {
                for (int i = 0; i < widgetActions.length; i++)
                {
                    String action = widgetActions[i];
                    if (action == null)
                    {
                        continue;
                    }
                    String clean = normalizeWhitespace(Text.removeTags(action));
                    if (clean.equalsIgnoreCase(verb))
                    {
                        return new OptionAndIdentifier(clean, i + 1);
                    }
                }
            }
        }
        for (String verb : EQUIP_VERBS)
        {
            if (compositionActions != null)
            {
                for (int i = 0; i < compositionActions.length; i++)
                {
                    String action = compositionActions[i];
                    if (action == null)
                    {
                        continue;
                    }
                    String clean = normalizeWhitespace(Text.removeTags(action));
                    if (clean.equalsIgnoreCase(verb))
                    {
                        return new OptionAndIdentifier(clean, i + 2);
                    }
                }
            }
        }
        return null;
    }

    public static boolean isOffhandItem(int itemId, String itemName)
    {
        if (OFFHAND_ITEM_IDS.contains(itemId))
        {
            return true;
        }
        String lower = normalizeItemText(itemName);
        if (lower.isEmpty())
        {
            return false;
        }
        return lower.contains("defender")
                || lower.contains("shield")
                || lower.contains("buckler")
                || lower.contains("kiteshield")
                || lower.contains("ward")
                || lower.contains("tome of")
                || lower.contains("book of")
                || lower.contains("offhand");
    }

    public static boolean isTwoHandedWeapon(int itemId, String itemName)
    {
        if (TWO_HANDED_WEAPON_IDS.contains(itemId))
        {
            return true;
        }
        String lower = normalizeItemText(itemName);
        if (lower.isEmpty())
        {
            return false;
        }
        return lower.contains("scorching bow")
                || lower.contains("twisted bow")
                || lower.contains("bow of faerdhinen")
                || lower.contains("blowpipe")
                || lower.contains("halberd")
                || lower.contains("scythe")
                || lower.contains("macuahuitl")
                || lower.contains("shortbow")
                || lower.contains("longbow")
                || lower.contains("godsword")
                || lower.contains("maul")
                || lower.contains("bludgeon");
    }

    public static SwitchPlan planGearSwitch(
            List<String> configuredEntries,
            List<InventoryItemSnapshot> inventory,
            List<WornItemSnapshot> worn,
            boolean wearingWeapon,
            boolean wearingOffhand,
            int emptyInventorySlots)
    {
        if (configuredEntries == null || configuredEntries.isEmpty()
                || inventory == null || inventory.isEmpty())
        {
            return new SwitchPlan(Collections.emptyList(), false);
        }

        Set<Integer> usedSlots = new LinkedHashSet<>();
        List<EquipAction> nonOffhandActions = new ArrayList<>();
        List<EquipAction> offhandActions = new ArrayList<>();
        boolean blockedTwoHanded = false;

        for (String entry : configuredEntries)
        {
            if (entry == null || entry.isEmpty())
            {
                continue;
            }
            if (isEntryAlreadyWorn(entry, worn))
            {
                continue;
            }
            for (InventoryItemSnapshot item : inventory)
            {
                if (item == null || item.getSlot() < 0 || item.getItemId() <= 0 || item.isNoted())
                {
                    continue;
                }
                if (usedSlots.contains(item.getSlot()))
                {
                    continue;
                }
                if (!matchesConfiguredEntry(entry, item.getItemId(), item.getItemName()))
                {
                    continue;
                }

                OptionAndIdentifier opt = resolveEquipOptionAndIdentifier(
                        item.getWidgetActions(),
                        item.getCompositionActions()
                );
                if (opt == null)
                {
                    continue;
                }

                usedSlots.add(item.getSlot());

                if (isTwoHandedWeapon(item.getItemId(), item.getItemName())
                        && wearingWeapon
                        && wearingOffhand
                        && emptyInventorySlots <= 0)
                {
                    blockedTwoHanded = true;
                    break;
                }

                EquipAction action = new EquipAction(
                        item.getSlot(),
                        item.getItemId(),
                        item.getItemName() != null ? item.getItemName() : "",
                        opt.getOption(),
                        opt.getIdentifier()
                );
                if (isOffhandItem(item.getItemId(), item.getItemName()))
                {
                    offhandActions.add(action);
                }
                else
                {
                    nonOffhandActions.add(action);
                }
                break;
            }
        }

        if (nonOffhandActions.isEmpty() && offhandActions.isEmpty())
        {
            return new SwitchPlan(Collections.emptyList(), blockedTwoHanded);
        }

        List<EquipAction> orderedActions = new ArrayList<>(nonOffhandActions.size() + offhandActions.size());
        orderedActions.addAll(nonOffhandActions);
        orderedActions.addAll(offhandActions);
        return new SwitchPlan(orderedActions, blockedTwoHanded);
    }

    private static boolean isEntryAlreadyWorn(String entry, List<WornItemSnapshot> worn)
    {
        if (worn == null || worn.isEmpty())
        {
            return false;
        }
        for (WornItemSnapshot item : worn)
        {
            if (item != null && matchesConfiguredEntry(entry, item.getItemId(), item.getItemName()))
            {
                return true;
            }
        }
        return false;
    }

    private static String normalizeItemText(String text)
    {
        if (text == null)
        {
            return "";
        }
        return normalizeWhitespace(Text.removeTags(text)).toLowerCase(Locale.ROOT);
    }

    private static String normalizeWhitespace(String text)
    {
        if (text == null)
        {
            return "";
        }
        return text.trim().replaceAll("\\s+", " ");
    }

    private static boolean isAllDigits(String text)
    {
        for (int i = 0; i < text.length(); i++)
        {
            if (!Character.isDigit(text.charAt(i)))
            {
                return false;
            }
        }
        return !text.isEmpty();
    }
}
