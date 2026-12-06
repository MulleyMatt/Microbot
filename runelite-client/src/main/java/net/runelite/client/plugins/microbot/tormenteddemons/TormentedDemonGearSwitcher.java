package net.runelite.client.plugins.microbot.tormenteddemons;

import com.google.common.collect.ImmutableSet;
import lombok.Value;
import net.runelite.api.gameval.ItemID;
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
 * Pure gear-switch planner and client-thread-safe dispatch debouncer for Tormented Demons Helper.
 * Maps configured Melee/Ranged/Magic gear lists to real inventory equip actions while preserving
 * main-hand-before-offhand ordering, avoiding 2H-vs-offhand full-inventory deadlocks, and preventing
 * duplicate clicks on consecutive ticks.
 */
public final class TormentedDemonGearSwitcher
{
    public static final String DEFAULT_MELEE_GEAR =
            "Eclipse moon chestplate, Eclipse moon tassets, Arclight, Fire cape, Avernic defender";
    public static final String DEFAULT_RANGED_GEAR =
            "Crystal body, Crystal legs, Bow of faerdhinen, Ava's assembler";
    public static final String DEFAULT_MAGIC_GEAR = "";

    public static final int SAME_STYLE_RETRY_TICKS = 2;
    public static final long SAME_STYLE_RETRY_COOLDOWN_MS = 1_000L;

    private static final List<String> EQUIP_VERBS = List.of("Wear", "Wield", "Equip");

    private static final Set<Integer> OFFHAND_ITEM_IDS = ImmutableSet.of(
            ItemID.INFERNAL_DEFENDER,
            ItemID.INFERNAL_DEFENDER_TROUVER,
            ItemID.INFERNAL_DEFENDER_GHOMMAL_5,
            ItemID.INFERNAL_DEFENDER_GHOMMAL_5_TROUVER,
            ItemID.INFERNAL_DEFENDER_GHOMMAL_6,
            ItemID.INFERNAL_DEFENDER_GHOMMAL_6_TROUVER,
            ItemID.DRAGON_PARRYINGDAGGER,
            ItemID.DRAGON_PARRYINGDAGGER_T
    );

    private static final Set<Integer> TWO_HANDED_WEAPON_IDS = ImmutableSet.of(
            ItemID.BOW_OF_FAERDHINEN,
            ItemID.BOW_OF_FAERDHINEN_INFINITE,
            ItemID.BOW_OF_FAERDHINEN_INFINITE_ITHELL,
            ItemID.BOW_OF_FAERDHINEN_INFINITE_IORWERTH,
            ItemID.BOW_OF_FAERDHINEN_INFINITE_TRAHAEARN,
            ItemID.BOW_OF_FAERDHINEN_INFINITE_CADARN,
            ItemID.BOW_OF_FAERDHINEN_INFINITE_CRWYS,
            ItemID.BOW_OF_FAERDHINEN_INFINITE_MEILYR,
            ItemID.BOW_OF_FAERDHINEN_INFINITE_AMLODD,
            ItemID.SCORCHING_BOW,
            ItemID.TWISTED_BOW,
            ItemID.TOXIC_BLOWPIPE,
            ItemID.TOXIC_BLOWPIPE_LOADED,
            ItemID.TOXIC_BLOWPIPE_ORNAMENT,
            ItemID.TOXIC_BLOWPIPE_LOADED_ORNAMENT,
            ItemID.ECLIPSE_ATLATL,
            ItemID.HEAVY_BALLISTA,
            ItemID.HEAVY_BALLISTA_ORNAMENT,
            ItemID.LIGHT_BALLISTA,
            ItemID.SCYTHE_OF_VITUR,
            ItemID.SOULREAPER,
            ItemID.ABYSSAL_BLUDGEON,
            ItemID.ELDER_MAUL,
            ItemID.ELDER_MAUL_ORNAMENT,
            ItemID.BARROWS_DHAROK_WEAPON,
            ItemID.BARROWS_DHAROK_WEAPON_100,
            ItemID.BARROWS_DHAROK_WEAPON_75,
            ItemID.BARROWS_DHAROK_WEAPON_50,
            ItemID.BARROWS_DHAROK_WEAPON_25,
            ItemID.DRAGON_2H_SWORD,
            ItemID.TZHAAR_MAUL,
            ItemID.TZHAAR_MAUL_T,
            ItemID.GIANTS_FOUNDRY_COLOSSAL_BLADE,
            ItemID.SGS,
            ItemID.SGSG,
            ItemID.FROSTMOON_SPEAR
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

    private TormentedDemonGearClassifier.CombatStyle lastTargetStyle;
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
        lastTargetStyle = null;
        lastAttemptTick = Integer.MIN_VALUE;
        lastAttemptMs = Long.MIN_VALUE;
    }

    public boolean canAttemptSwitch(TormentedDemonGearClassifier.CombatStyle targetStyle, int currentTick)
    {
        if (targetStyle == null)
        {
            return false;
        }
        if (lastTargetStyle == null || lastTargetStyle != targetStyle)
        {
            return true;
        }
        boolean enoughTicks = lastAttemptTick == Integer.MIN_VALUE
                || (currentTick - lastAttemptTick) >= SAME_STYLE_RETRY_TICKS;
        long nowMs = clockMillis.getAsLong();
        boolean enoughMs = lastAttemptMs == Long.MIN_VALUE
                || (nowMs - lastAttemptMs) >= SAME_STYLE_RETRY_COOLDOWN_MS;
        return enoughTicks && enoughMs;
    }

    public boolean tryDispatch(
            TormentedDemonGearClassifier.CombatStyle targetStyle,
            SwitchPlan plan,
            int currentTick,
            Consumer<EquipAction> liveDispatcher)
    {
        if (targetStyle == null || plan == null || plan.getActions().isEmpty())
        {
            return false;
        }
        if (!canAttemptSwitch(targetStyle, currentTick))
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

        lastTargetStyle = targetStyle;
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
            case "bowfa":
                return "bow of faerdhinen";
            case "eclipse moon top":
                return "eclipse moon chestplate";
            case "eclipse moon bottom":
                return "eclipse moon tassets";
            case "crystal top":
                return "crystal body";
            case "crystal bottom":
                return "crystal legs";
            default:
                return normalized;
        }
    }

    public static boolean matchesConfiguredEntry(String normalizedToken, int itemId, String itemName)
    {
        if (normalizedToken == null || normalizedToken.isEmpty()
                || TormentedDemonGearClassifier.isUnusableGear(itemId, itemName))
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

    /**
     * Derives the real equip menu verb and CC_OP identifier from the widget/composition actions
     * instead of hardcoding "Wear" or "Wield" (see docs/entity-guides/items.md gotcha #1).
     */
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
                || lower.contains("sq shield")
                || lower.contains("elidinis' ward")
                || lower.contains("ward")
                || lower.contains("tome of")
                || lower.contains("book of")
                || lower.contains("unholy book")
                || lower.contains("malediction")
                || lower.contains("odium")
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
        return lower.contains("bow of faerdhinen")
                || lower.contains("scorching bow")
                || lower.contains("twisted bow")
                || lower.contains("blowpipe")
                || lower.contains("ballista")
                || lower.contains("atlatl")
                || lower.contains("shortbow")
                || lower.contains("longbow")
                || lower.contains("dark bow")
                || lower.contains("crystal bow")
                || lower.contains("venator bow")
                || lower.contains("webweaver bow")
                || lower.contains("godsword")
                || lower.contains("greataxe")
                || lower.contains("maul")
                || lower.contains("2h sword")
                || lower.contains("scythe")
                || lower.contains("bludgeon")
                || lower.contains("colossal blade")
                || lower.contains("halberd")
                || lower.contains("soulreaper")
                || lower.contains("spear");
    }

    public static SwitchPlan planGearSwitch(
            List<String> configuredEntries,
            List<InventoryItemSnapshot> inventory,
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
                if (TormentedDemonGearClassifier.isUnusableGear(item.getItemId(), item.getItemName()))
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
