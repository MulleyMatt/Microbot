package net.runelite.client.plugins.microbot.cox;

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
 * Pure gear-switch planner and client-thread-safe {@code CC_OP} debouncer for Chambers of Xeric.
 * Supports Melee, Ranged, Magic, Spec, and Guardians Pickaxe switches, handles common aliases,
 * excludes broken/uncharged items, omits offhands when equipping 2H weapons, orders main-hand
 * before offhand, and guards against 2H-vs-offhand full-inventory deadlocks.
 */
public final class CoxGearSwitcher
{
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
            ItemID.DRAGON_PARRYINGDAGGER_T,
            ItemID.DRAGON_PARRYINGDAGGER_TROUVER,
            ItemID.DRAGON_PARRYINGDAGGER_T_TROUVER,
            ItemID.ELIDINIS_WARD,
            ItemID.ELIDINIS_WARD_FORTIFIED,
            ItemID.ELIDINIS_WARD_ORNAMENT,
            ItemID.TWISTED_BUCKLER,
            ItemID.BOOK_OF_THE_DEAD
    );

    private static final Set<Integer> TWO_HANDED_WEAPON_IDS;

    static
    {
        ImmutableSet.Builder<Integer> b = ImmutableSet.<Integer>builder()
                .add(ItemID.TWISTED_BOW)
                .add(ItemID.TOXIC_BLOWPIPE)
                .add(ItemID.TOXIC_BLOWPIPE_LOADED)
                .add(ItemID.TOXIC_BLOWPIPE_ORNAMENT)
                .add(ItemID.TOXIC_BLOWPIPE_LOADED_ORNAMENT)
                .add(ItemID.TUMEKENS_SHADOW)
                .add(ItemID.SCYTHE_OF_VITUR)
                .add(ItemID.ELDER_MAUL)
                .add(ItemID.ELDER_MAUL_ORNAMENT)
                .add(ItemID.BGS)
                .add(ItemID.BGSG)
                .add(ItemID.ZGS)
                .add(ItemID.ZGSG)
                .add(ItemID.SOULREAPER)
                .add(ItemID.ABYSSAL_BLUDGEON)
                .add(ItemID.NOXIOUS_HALBERD)
                .add(ItemID.ECLIPSE_ATLATL);
        for (int id : CoxConstants.BOWFA_IDS)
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

    private CoxCombatStyle lastTargetStyle;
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

    public boolean canAttemptSwitch(CoxCombatStyle targetStyle, int currentTick)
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
            CoxCombatStyle targetStyle,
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

    public void markDispatched(CoxCombatStyle targetStyle, int currentTick)
    {
        lastTargetStyle = targetStyle;
        lastAttemptTick = currentTick;
        lastAttemptMs = clockMillis.getAsLong();
    }

    public static List<String> withBaseArmour(List<String> configuredEntries, List<Integer> baseArmourIds)
    {
        if (baseArmourIds == null || baseArmourIds.isEmpty())
        {
            return configuredEntries == null ? Collections.emptyList() : configuredEntries;
        }
        Set<String> merged = new LinkedHashSet<>();
        if (configuredEntries != null)
        {
            merged.addAll(configuredEntries);
        }
        for (Integer id : baseArmourIds)
        {
            if (id != null && id > 0)
            {
                merged.add(String.valueOf(id));
            }
        }
        return new ArrayList<>(merged);
    }

    public static List<Integer> captureBaseArmour(
            CoxCombatStyle wornWeaponStyle,
            int[] armourIds,
            String[] armourNames,
            List<String> magicEntries)
    {
        if (wornWeaponStyle != CoxCombatStyle.MELEE && wornWeaponStyle != CoxCombatStyle.RANGED)
        {
            return null;
        }
        if (armourIds == null)
        {
            return null;
        }
        List<Integer> captured = new ArrayList<>(armourIds.length);
        for (int i = 0; i < armourIds.length; i++)
        {
            int id = armourIds[i];
            if (id <= 0)
            {
                continue;
            }
            String name = armourNames != null && i < armourNames.length ? armourNames[i] : null;
            if (matchesAnyConfiguredEntry(magicEntries, id, name))
            {
                return null;
            }
            captured.add(id);
        }
        return captured;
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
            case "bp":
            case "blowpipe":
                return "toxic blowpipe";
            case "tbow":
                return "twisted bow";
            case "dhcb":
                return "dragon hunter crossbow";
            case "dhl":
            case "lance":
                return "dragon hunter lance";
            case "dwh":
                return "dragon warhammer";
            case "bgs":
                return "bandos godsword";
            case "zgs":
                return "zamorak godsword";
            case "maul":
                return "elder maul";
            case "shadow":
                return "tumeken's shadow";
            case "sang":
            case "sang staff":
                return "sanguinesti staff";
            case "swamp trident":
                return "trident of the swamp";
            case "trident":
            case "seas trident":
            case "tots":
                return "trident of the seas";
            case "fang":
                return "osmumten's fang";
            case "avernic":
                return "avernic defender";
            case "bcp":
                return "bandos chestplate";
            case "tassets":
                return "bandos tassets";
            case "crystal top":
            case "crystal chestplate":
                return "crystal body";
            case "crystal bottom":
            case "crystal platelegs":
                return "crystal legs";
            case "crystal helmet":
                return "crystal helm";
            case "ahrims top":
            case "ahrim's top":
                return "ahrim's robetop";
            case "ahrims bottom":
            case "ahrim's bottom":
                return "ahrim's robeskirt";
            case "occult":
                return "occult necklace";
            case "anguish":
                return "necklace of anguish";
            case "torture":
                return "amulet of torture";
            case "assembler":
                return "ava's assembler";
            case "torm":
            case "tormented":
                return "tormented bracelet";
            case "ward":
                return "elidinis' ward";
            case "dpick":
                return "dragon pickaxe";
            case "daxe":
                return "dragon axe";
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
                || itemId == ItemID.SANGUINESTI_STAFF_UNCHARGED
                || itemId == ItemID.SANGUINESTI_STAFF_UNCHARGED_OR
                || itemId == ItemID.TUMEKENS_SHADOW_UNCHARGED
                || itemId == ItemID.TOXIC_TOTS_UNCHARGED
                || itemId == ItemID.TOTS_UNCHARGED
                || itemId == ItemID.INFERNAL_DEFENDER_BROKEN
                || itemId == ItemID.AVAS_ASSEMBLER_BROKEN
                || itemId == ItemID.AVAS_ASSEMBLER_MASORI_BROKEN
                || itemId == ItemID.CRYSTAL_PICKAXE_INACTIVE
                || itemId == ItemID.CRYSTAL_AXE_INACTIVE)
        {
            return true;
        }
        if (itemName == null)
        {
            return false;
        }
        String lower = normalizeItemText(itemName);
        return lower.contains("(inactive)")
                || lower.contains("(broken)")
                || lower.contains("(uncharged)")
                || lower.contains("(empty)");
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
                || lower.contains("tome of")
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
                || lower.contains("blowpipe")
                || lower.contains("tumeken's shadow")
                || lower.contains("godsword")
                || lower.contains("halberd")
                || lower.contains("scythe")
                || lower.contains("maul")
                || lower.contains("bludgeon")
                || lower.contains("soulreaper")
                || lower.contains("atlatl");
    }

    public static boolean isWeaponItem(int itemId, String itemName)
    {
        if (isTwoHandedWeapon(itemId, itemName))
        {
            return true;
        }
        if (itemId == ItemID.DRAGONHUNTER_LANCE
                || itemId == ItemID.OSMUMTENS_FANG
                || itemId == ItemID.OSMUMTENS_FANG_ORNAMENT
                || itemId == ItemID.DRAGON_WARHAMMER
                || itemId == ItemID.DRAGON_PICKAXE
                || itemId == ItemID.DRAGON_PICKAXE_PRETTY
                || itemId == ItemID.CRYSTAL_PICKAXE
                || itemId == ItemID.INFERNAL_PICKAXE
                || itemId == ItemID.DRAGON_AXE
                || itemId == ItemID.CRYSTAL_AXE
                || itemId == ItemID.INFERNAL_AXE
                || itemId == ItemID.SANGUINESTI_STAFF
                || itemId == ItemID.SANGUINESTI_STAFF_OR
                || itemId == ItemID.TOXIC_TOTS_CHARGED
                || itemId == ItemID.TOTS_CHARGED
                || itemId == ItemID.TOTS_I_CHARGED
                || itemId == ItemID.DRAGONHUNTER_XBOW
                || itemId == ItemID.ABYSSAL_WHIP
                || itemId == ItemID.ABYSSAL_TENTACLE)
        {
            return true;
        }
        String lower = normalizeItemText(itemName);
        if (lower.isEmpty())
        {
            return false;
        }
        return lower.contains("lance")
                || lower.contains("fang")
                || lower.contains("warhammer")
                || lower.contains("pickaxe")
                || (lower.contains("axe") && !lower.contains("thrownaxe"))
                || lower.contains("dagger")
                || lower.contains("staff")
                || lower.contains("trident")
                || lower.contains("sceptre")
                || lower.contains("wand")
                || lower.contains("crossbow")
                || lower.contains("blade")
                || lower.contains("rapier")
                || lower.contains("whip")
                || lower.contains("tentacle")
                || lower.contains("claws")
                || lower.contains("voidwaker")
                || lower.contains("hasta")
                || lower.contains("macuahuitl");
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
                    break;
                }
                if (offhand && selectedWeaponIsTwoHanded)
                {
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
