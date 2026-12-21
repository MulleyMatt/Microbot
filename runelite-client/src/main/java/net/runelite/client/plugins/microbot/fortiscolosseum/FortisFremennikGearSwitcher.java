package net.runelite.client.plugins.microbot.fortiscolosseum;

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
 * Pure gear-switch planner and client-thread-safe CC_OP debouncer for Fremennik Warband
 * switches in Fortis Colosseum. Matches recolored Crystal armour, corrupted/recolored Bowfa,
 * degraded Eclipse moon, mutagen Serpentine helms, holy Sanguinesti staff, Ghommal's Avernic
 * defenders, and imbued Berserker rings; picks one melee weapon without oscillating; omits
 * offhand when equipping a 2H weapon; and orders main-hand before offhand.
 */
public final class FortisFremennikGearSwitcher
{
    public enum FremStyle
    {
        MAGIC,
        RANGED,
        MELEE
    }

    public static final int SAME_STYLE_RETRY_TICKS = 2;
    public static final long SAME_STYLE_RETRY_COOLDOWN_MS = 1_000L;
    public static final int MANUAL_TARGET_LOCK_TICKS = 3;

    private static final List<String> EQUIP_VERBS = List.of("Wear", "Wield", "Equip");

    private static final Set<Integer> OFFHAND_ITEM_IDS = ImmutableSet.of(
            ItemID.INFERNAL_DEFENDER,
            ItemID.INFERNAL_DEFENDER_TROUVER,
            ItemID.INFERNAL_DEFENDER_GHOMMAL_5,
            ItemID.INFERNAL_DEFENDER_GHOMMAL_5_TROUVER,
            ItemID.INFERNAL_DEFENDER_GHOMMAL_6,
            ItemID.INFERNAL_DEFENDER_GHOMMAL_6_TROUVER,
            ItemID.DRAGON_PARRYINGDAGGER,
            ItemID.DRAGON_PARRYINGDAGGER_T,
            ItemID.BOOK_OF_THE_DEAD
    );

    private static final Set<Integer> TWO_HANDED_WEAPON_IDS;

    static
    {
        ImmutableSet.Builder<Integer> b = ImmutableSet.<Integer>builder()
                .add(ItemID.NOXIOUS_HALBERD)
                .add(ItemID.SGS)
                .add(ItemID.TOXIC_BLOWPIPE)
                .add(ItemID.TWISTED_BOW)
                .add(ItemID.VENATOR_BOW)
                .add(ItemID.SCYTHE_OF_VITUR);
        for (int id : FortisColosseumConstants.BOWFA_IDS)
        {
            b.add(id);
        }
        TWO_HANDED_WEAPON_IDS = b.build();
    }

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

    private FremStyle lastTargetStyle;
    private int lastAttemptTick = Integer.MIN_VALUE;
    private long lastAttemptMs = Long.MIN_VALUE;

    private FremStyle lockedManualStyle;
    private int lockedManualNpcIndex = -1;
    private int lockedManualUntilTick = Integer.MIN_VALUE;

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
        clearManualTargetLock();
    }

    public void lockManualTarget(FremStyle style, int npcIndex, int currentTick)
    {
        if (style == null || npcIndex < 0)
        {
            clearManualTargetLock();
            return;
        }
        lockedManualStyle = style;
        lockedManualNpcIndex = npcIndex;
        lockedManualUntilTick = currentTick + MANUAL_TARGET_LOCK_TICKS;
    }

    public FremStyle getActiveLockedStyle(int currentTick, boolean npcStillAlive)
    {
        if (lockedManualStyle != null && npcStillAlive && currentTick < lockedManualUntilTick)
        {
            return lockedManualStyle;
        }
        clearManualTargetLock();
        return null;
    }

    public int getLockedManualNpcIndex()
    {
        return lockedManualNpcIndex;
    }

    public void clearManualTargetLock()
    {
        lockedManualStyle = null;
        lockedManualNpcIndex = -1;
        lockedManualUntilTick = Integer.MIN_VALUE;
    }

    public boolean canAttemptSwitch(FremStyle targetStyle, int currentTick)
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
            FremStyle targetStyle,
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

        markDispatched(targetStyle, currentTick);
        return true;
    }

    public void markDispatched(FremStyle targetStyle, int currentTick)
    {
        lastTargetStyle = targetStyle;
        lastAttemptTick = currentTick;
        lastAttemptMs = clockMillis.getAsLong();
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
            case "sang":
            case "sang staff":
                return "sanguinesti staff";
            case "fang":
                return "osmumten's fang";
            case "nox":
            case "nox hally":
                return "noxious halberd";
            case "tent":
            case "tentacle":
                return "abyssal tentacle";
            case "serp":
            case "serp helm":
                return "serpentine helm";
            case "crystal helmet":
            case "crystal helm":
                return "crystal helm";
            case "crystal chestplate":
            case "crystal top":
                return "crystal body";
            case "crystal platelegs":
            case "crystal bottom":
                return "crystal legs";
            case "avernic":
                return "avernic defender";
            default:
                return normalized;
        }
    }

    public static boolean isUnusableBrokenItem(int itemId, String itemName)
    {
        if (itemId == ItemID.BOW_OF_FAERDHINEN_INACTIVE
                || itemId == ItemID.CRYSTAL_HELMET_INACTIVE
                || itemId == ItemID.CRYSTAL_CHESTPLATE_INACTIVE
                || itemId == ItemID.CRYSTAL_PLATELEGS_INACTIVE
                || itemId == ItemID.ECLIPSE_MOON_CHESTPLATE_BROKEN
                || itemId == ItemID.SANGUINESTI_STAFF_UNCHARGED
                || itemId == ItemID.SANGUINESTI_STAFF_UNCHARGED_OR
                || itemId == ItemID.INFERNAL_DEFENDER_BROKEN)
        {
            return true;
        }
        if (itemName == null)
        {
            return false;
        }
        String lower = normalizeItemText(itemName);
        return lower.contains("(inactive)") || lower.contains("(broken)") || lower.contains("(uncharged)");
    }

    public static boolean matchesConfiguredEntry(String normalizedToken, int itemId, String itemName)
    {
        if (normalizedToken == null || normalizedToken.isEmpty() || isUnusableBrokenItem(itemId, itemName))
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
        if (normalizedToken.equals("sanguinesti staff") && normName.contains("sanguinesti staff"))
        {
            return true;
        }
        if (normalizedToken.equals("avernic defender") && normName.contains("avernic defender"))
        {
            return true;
        }
        if (normalizedToken.equals("serpentine helm"))
        {
            for (int id : FortisColosseumConstants.SERPENTINE_HELM_IDS)
            {
                if (id == itemId)
                {
                    return true;
                }
            }
            if (normName.contains("serpentine helm")
                    || normName.contains("tanzanite helm")
                    || normName.contains("magma helm"))
            {
                return true;
            }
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
                || lower.contains("ward")
                || lower.contains("book of");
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
                || lower.contains("twisted bow")
                || lower.contains("venator bow")
                || lower.contains("blowpipe")
                || lower.contains("godsword")
                || lower.contains("halberd")
                || lower.contains("scythe");
    }

    public static boolean isWeaponItem(int itemId, String itemName)
    {
        if (isTwoHandedWeapon(itemId, itemName))
        {
            return true;
        }
        if (itemId == ItemID.OSMUMTENS_FANG
                || itemId == ItemID.ABYSSAL_TENTACLE
                || itemId == ItemID.SANGUINESTI_STAFF
                || itemId == ItemID.SANGUINESTI_STAFF_OR
                || itemId == ItemID.TOXIC_TOTS_CHARGED)
        {
            return true;
        }
        String lower = normalizeItemText(itemName);
        if (lower.isEmpty())
        {
            return false;
        }
        return lower.contains("fang")
                || lower.contains("tentacle")
                || lower.contains("staff")
                || lower.contains("trident")
                || lower.contains("wand")
                || lower.contains("sceptre")
                || lower.contains("blade")
                || lower.contains("rapier")
                || lower.contains("whip")
                || lower.contains("claws");
    }

    public static SwitchPlan planGearSwitch(
            List<String> configuredEntries,
            List<InventoryItemSnapshot> inventory,
            int wornWeaponId,
            String wornWeaponName,
            boolean wearingOffhand,
            int emptyInventorySlots)
    {
        if (configuredEntries == null || configuredEntries.isEmpty()
                || inventory == null || inventory.isEmpty())
        {
            return new SwitchPlan(Collections.emptyList(), false);
        }

        boolean wearingWeapon = wornWeaponId > 0;
        boolean alreadyWearingConfiguredWeapon = wearingWeapon
                && matchesAnyConfiguredEntry(configuredEntries, wornWeaponId, wornWeaponName);
        boolean selectedWeaponIsTwoHanded = alreadyWearingConfiguredWeapon
                && isTwoHandedWeapon(wornWeaponId, wornWeaponName);

        Set<Integer> usedSlots = new LinkedHashSet<>();
        List<EquipAction> nonOffhandActions = new ArrayList<>();
        List<EquipAction> offhandActions = new ArrayList<>();
        boolean pickedMainWeapon = alreadyWearingConfiguredWeapon;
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
                if (usedSlots.contains(item.getSlot()) || isUnusableBrokenItem(item.getItemId(), item.getItemName()))
                {
                    continue;
                }
                if (!matchesConfiguredEntry(entry, item.getItemId(), item.getItemName()))
                {
                    continue;
                }

                boolean offhand = isOffhandItem(item.getItemId(), item.getItemName());
                boolean weapon = !offhand && isWeaponItem(item.getItemId(), item.getItemName());
                if (weapon && pickedMainWeapon)
                {
                    // Avoid oscillating across alternative listed melee weapons
                    break;
                }
                if (offhand && selectedWeaponIsTwoHanded)
                {
                    // Skip offhand when a 2H weapon (e.g. Noxious halberd) was chosen
                    break;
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
                if (offhand)
                {
                    offhandActions.add(action);
                }
                else
                {
                    nonOffhandActions.add(action);
                    if (weapon)
                    {
                        pickedMainWeapon = true;
                        selectedWeaponIsTwoHanded = isTwoHandedWeapon(item.getItemId(), item.getItemName());
                        if (selectedWeaponIsTwoHanded)
                        {
                            offhandActions.clear();
                        }
                    }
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
