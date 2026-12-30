package net.runelite.client.plugins.microbot.helpercommon;

import com.google.common.collect.ImmutableSet;
import lombok.Getter;
import lombok.Value;
import net.runelite.api.Client;
import net.runelite.api.EquipmentInventorySlot;
import net.runelite.api.Item;
import net.runelite.api.ItemComposition;
import net.runelite.api.ItemContainer;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.util.Text;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.LongSupplier;

/**
 * Shared pure gear-switch planner, equip-verb resolver, dynamic base-armour snapshot helper,
 * sub-target role-lock debouncer, and manual weapon style-highlight classifier for helper plugins.
 * <p>
 * Designed to avoid client-thread-blocking calls ({@code Rs2Inventory.wear/wield/interact}) by
 * producing {@code CC_OP}-ready {@link EquipAction} plans with main-hand items ordered before
 * offhands and two-handed full-inventory deadlock guards.
 */
public final class HelperGearSwitcher
{
    public static final int SAME_STYLE_RETRY_TICKS = 2;
    public static final long SAME_STYLE_RETRY_COOLDOWN_MS = 1_000L;

    private static final int INVENTORY_CAPACITY = 28;
    private static final List<String> EQUIP_VERBS = List.of("Wear", "Wield", "Equip");

    public enum WeaponStyleHighlight
    {
        RANGED,
        MAGIC,
        MELEE,
        MELEE_SPEC
    }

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

    private static final Set<Integer> MELEE_SPEC_WEAPON_IDS = ImmutableSet.<Integer>builder()
            .add(ItemID.CRYSTAL_HALBERD)
            .add(ItemID.CRYSTAL_HALBERD_2500)
            .add(ItemID.CRYSTAL_HALBERD_NEW)
            .add(ItemID.CRYSTAL_HALBERD_1000)
            .add(ItemID.CRYSTAL_HALBERD_900)
            .add(ItemID.CRYSTAL_HALBERD_800)
            .add(ItemID.CRYSTAL_HALBERD_700)
            .add(ItemID.CRYSTAL_HALBERD_600)
            .add(ItemID.CRYSTAL_HALBERD_500)
            .add(ItemID.CRYSTAL_HALBERD_400)
            .add(ItemID.CRYSTAL_HALBERD_300)
            .add(ItemID.CRYSTAL_HALBERD_200)
            .add(ItemID.CRYSTAL_HALBERD_100)
            .add(ItemID.NZONE_CRYSTAL_HALBERD_NEW)
            .add(ItemID.NZONE_CRYSTAL_HALBERD_1000)
            .add(ItemID.NZONE_CRYSTAL_HALBERD_900)
            .add(ItemID.NZONE_CRYSTAL_HALBERD_800)
            .add(ItemID.NZONE_CRYSTAL_HALBERD_700)
            .add(ItemID.NZONE_CRYSTAL_HALBERD_600)
            .add(ItemID.NZONE_CRYSTAL_HALBERD_500)
            .add(ItemID.NZONE_CRYSTAL_HALBERD_400)
            .add(ItemID.NZONE_CRYSTAL_HALBERD_300)
            .add(ItemID.NZONE_CRYSTAL_HALBERD_200)
            .add(ItemID.NZONE_CRYSTAL_HALBERD_100)
            .build();

    private static final Set<Integer> TWO_HANDED_WEAPON_IDS = ImmutableSet.<Integer>builder()
            .add(ItemID.TWISTED_BOW)
            .add(ItemID.TOXIC_BLOWPIPE)
            .add(ItemID.TOXIC_BLOWPIPE_LOADED)
            .add(ItemID.TOXIC_BLOWPIPE_ORNAMENT)
            .add(ItemID.TOXIC_BLOWPIPE_LOADED_ORNAMENT)
            .add(ItemID.ROSEWOOD_BLOWPIPE)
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
            .add(ItemID.ECLIPSE_ATLATL)
            .add(ItemID.DUAL_MACUAHUITL)
            .add(ItemID.HEAVY_BALLISTA)
            .add(ItemID.HEAVY_BALLISTA_ORNAMENT)
            .add(ItemID.BARROWS_DHAROK_WEAPON)
            .add(ItemID.BARROWS_DHAROK_WEAPON_100)
            .add(ItemID.BARROWS_DHAROK_WEAPON_75)
            .add(ItemID.BARROWS_DHAROK_WEAPON_50)
            .add(ItemID.BARROWS_DHAROK_WEAPON_25)
            .add(ItemID.VENATOR_BOW)
            .add(ItemID.VENATOR_BOW_ORNAMENT)
            .add(ItemID.WILD_CAVE_WEBWEAVER_CHARGED)
            .add(ItemID.BOW_OF_FAERDHINEN)
            .add(ItemID.BOW_OF_FAERDHINEN_INFINITE)
            .add(ItemID.BOW_OF_FAERDHINEN_INFINITE_ITHELL)
            .add(ItemID.BOW_OF_FAERDHINEN_INFINITE_IORWERTH)
            .add(ItemID.BOW_OF_FAERDHINEN_INFINITE_TRAHAEARN)
            .add(ItemID.BOW_OF_FAERDHINEN_INFINITE_CADARN)
            .add(ItemID.BOW_OF_FAERDHINEN_INFINITE_CRWYS)
            .add(ItemID.BOW_OF_FAERDHINEN_INFINITE_MEILYR)
            .add(ItemID.BOW_OF_FAERDHINEN_INFINITE_AMLODD)
            .addAll(MELEE_SPEC_WEAPON_IDS)
            .build();

    private static final Set<Integer> MELEE_WEAPON_IDS = ImmutableSet.of(
            ItemID.DARKLIGHT,
            ItemID.ARCLIGHT,
            ItemID.EMBERLIGHT,
            ItemID.NOXIOUS_HALBERD,
            ItemID.SCYTHE_OF_VITUR,
            ItemID.DUAL_MACUAHUITL,
            ItemID.OBLIGATOR,
            ItemID.CRIMSON_KISTEN,
            ItemID.WILD_CAVE_URSINE_CHARGED,
            ItemID.WILD_CAVE_URSINE_UNCHARGED,
            ItemID.ZOMBIE_AXE
    );

    private static final Set<Integer> MAGIC_WEAPON_IDS = ImmutableSet.of(
            ItemID.SLAYER_STAFF,
            ItemID.SLAYER_STAFF_ENCHANTED,
            ItemID.EYE_OF_AYAK,
            ItemID.PURGING_STAFF
    );

    private static final Set<Integer> RANGED_WEAPON_IDS = ImmutableSet.of(
            ItemID.SCORCHING_BOW,
            ItemID.TWISTED_BOW,
            ItemID.ROSEWOOD_BLOWPIPE,
            ItemID.TOXIC_BLOWPIPE,
            ItemID.TOXIC_BLOWPIPE_LOADED,
            ItemID.TOXIC_BLOWPIPE_ORNAMENT,
            ItemID.TOXIC_BLOWPIPE_LOADED_ORNAMENT,
            ItemID.ZARYTE_XBOW,
            ItemID.HEAVY_BALLISTA,
            ItemID.HEAVY_BALLISTA_ORNAMENT,
            ItemID.VENATOR_BOW,
            ItemID.VENATOR_BOW_ORNAMENT,
            ItemID.WILD_CAVE_WEBWEAVER_CHARGED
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
        int slotIdx;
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

    private Object lastTargetStyleKey;
    private int lastAttemptTick = Integer.MIN_VALUE;
    private long lastAttemptMs = Long.MIN_VALUE;

    @Getter
    private Object lockedRole;
    private int roleLockUntilTick = Integer.MIN_VALUE;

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
        clearDebounce();
        clearRoleLock();
    }

    /**
     * Clears same-style retry debounce without disturbing any active sub-target role lock.
     */
    public void clearDebounce()
    {
        lastTargetStyleKey = null;
        lastAttemptTick = Integer.MIN_VALUE;
        lastAttemptMs = Long.MIN_VALUE;
    }

    // =========================================================================
    // Sub-Target Role Lock (prevents equip-cancels-interaction thrashing)
    // =========================================================================

    public void lockRole(Object roleKey, int currentTick, int minHoldTicks)
    {
        if (roleKey == null)
        {
            clearRoleLock();
            return;
        }
        this.lockedRole = roleKey;
        this.roleLockUntilTick = currentTick + Math.max(1, minHoldTicks);
    }

    public boolean isRoleLocked(int currentTick)
    {
        return lockedRole != null && currentTick < roleLockUntilTick;
    }

    public void clearRoleLock()
    {
        this.lockedRole = null;
        this.roleLockUntilTick = Integer.MIN_VALUE;
    }

    // =========================================================================
    // Same-Style Retry Debouncer & Dispatch
    // =========================================================================

    public boolean canAttemptSwitch(Object targetStyleKey, int currentTick)
    {
        if (targetStyleKey == null)
        {
            return false;
        }
        if (lastTargetStyleKey == null || !lastTargetStyleKey.equals(targetStyleKey))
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
            Object targetStyleKey,
            SwitchPlan plan,
            int currentTick,
            Consumer<EquipAction> liveDispatcher)
    {
        if (targetStyleKey == null || plan == null || plan.getActions().isEmpty())
        {
            return false;
        }
        if (!canAttemptSwitch(targetStyleKey, currentTick))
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

        markDispatched(targetStyleKey, currentTick);
        return true;
    }

    public void markDispatched(Object targetStyleKey, int currentTick)
    {
        lastTargetStyleKey = targetStyleKey;
        lastAttemptTick = currentTick;
        lastAttemptMs = clockMillis.getAsLong();
    }

    // =========================================================================
    // Client-Thread Snapshot Utilities
    // =========================================================================

    public static List<InventoryItemSnapshot> snapshotInventory(Client client)
    {
        if (client == null)
        {
            return Collections.emptyList();
        }
        ItemContainer inv = client.getItemContainer(InventoryID.INV);
        if (inv == null)
        {
            return Collections.emptyList();
        }
        Item[] items = inv.getItems();
        if (items == null || items.length == 0)
        {
            return Collections.emptyList();
        }
        Widget invWidget = client.getWidget(InterfaceID.Inventory.ITEMS);
        Widget[] children = invWidget != null ? invWidget.getDynamicChildren() : null;

        List<InventoryItemSnapshot> snapshots = new ArrayList<>(items.length);
        for (int slot = 0; slot < Math.min(INVENTORY_CAPACITY, items.length); slot++)
        {
            Item item = items[slot];
            if (item == null || item.getId() <= 0 || item.getQuantity() <= 0)
            {
                continue;
            }
            ItemComposition comp = client.getItemDefinition(item.getId());
            String name = comp != null ? comp.getName() : "";
            boolean noted = comp != null && comp.getNote() != -1;
            String[] compActions = comp != null ? comp.getInventoryActions() : null;
            String[] widgetActions = null;
            if (children != null && slot < children.length && children[slot] != null)
            {
                widgetActions = children[slot].getActions();
            }
            snapshots.add(new InventoryItemSnapshot(slot, item.getId(), name, noted, widgetActions, compActions));
        }
        return snapshots;
    }

    public static List<WornItemSnapshot> snapshotWorn(Client client)
    {
        if (client == null)
        {
            return Collections.emptyList();
        }
        ItemContainer worn = client.getItemContainer(InventoryID.WORN);
        if (worn == null)
        {
            return Collections.emptyList();
        }
        Item[] items = worn.getItems();
        if (items == null || items.length == 0)
        {
            return Collections.emptyList();
        }
        List<WornItemSnapshot> snapshots = new ArrayList<>(items.length);
        for (int slotIdx = 0; slotIdx < items.length; slotIdx++)
        {
            Item item = items[slotIdx];
            if (item == null || item.getId() <= 0 || item.getQuantity() <= 0)
            {
                continue;
            }
            ItemComposition comp = client.getItemDefinition(item.getId());
            String name = comp != null ? comp.getName() : "";
            snapshots.add(new WornItemSnapshot(slotIdx, item.getId(), name));
        }
        return snapshots;
    }

    public static int countEmptyInventorySlots(Client client)
    {
        if (client == null)
        {
            return 0;
        }
        ItemContainer inv = client.getItemContainer(InventoryID.INV);
        if (inv == null || inv.getItems() == null)
        {
            return INVENTORY_CAPACITY;
        }
        int occupied = 0;
        Item[] items = inv.getItems();
        for (int i = 0; i < Math.min(INVENTORY_CAPACITY, items.length); i++)
        {
            Item item = items[i];
            if (item != null && item.getId() > 0 && item.getQuantity() > 0)
            {
                occupied++;
            }
        }
        return Math.max(0, INVENTORY_CAPACITY - occupied);
    }

    public static int countEmptyInventorySlots(List<InventoryItemSnapshot> inventory)
    {
        if (inventory == null || inventory.isEmpty())
        {
            return INVENTORY_CAPACITY;
        }
        Set<Integer> occupiedSlots = new LinkedHashSet<>();
        for (InventoryItemSnapshot item : inventory)
        {
            if (item != null && item.getSlot() >= 0 && item.getSlot() < INVENTORY_CAPACITY && item.getItemId() > 0)
            {
                occupiedSlots.add(item.getSlot());
            }
        }
        return Math.max(0, INVENTORY_CAPACITY - occupiedSlots.size());
    }

    // =========================================================================
    // Dynamic Base Armour Snapshot Fallback
    // =========================================================================

    public static List<Integer> captureBaseArmour(
            boolean eligibleStyleWorn,
            List<WornItemSnapshot> worn,
            List<String> excludedSwitchEntries)
    {
        if (!eligibleStyleWorn || worn == null || worn.isEmpty())
        {
            return null;
        }
        int weaponSlot = EquipmentInventorySlot.WEAPON.getSlotIdx();
        int shieldSlot = EquipmentInventorySlot.SHIELD.getSlotIdx();
        int ammoSlot = EquipmentInventorySlot.AMMO.getSlotIdx();

        List<Integer> captured = new ArrayList<>(worn.size());
        for (WornItemSnapshot item : worn)
        {
            if (item == null || item.getItemId() <= 0)
            {
                continue;
            }
            if (item.getSlotIdx() == weaponSlot
                    || item.getSlotIdx() == shieldSlot
                    || item.getSlotIdx() == ammoSlot)
            {
                continue;
            }
            if (matchesAnyConfiguredEntry(excludedSwitchEntries, item.getItemId(), item.getItemName()))
            {
                return null;
            }
            captured.add(item.getItemId());
        }
        return captured;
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

    // =========================================================================
    // Entry Parsing, Alias Normalization & Broken-Item Guard
    // =========================================================================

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
            case "scobo":
                return "scorching bow";
            case "chally":
                return "crystal halberd";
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
            case "dds":
                return "dragon dagger";
            case "vw":
                return "voidwaker";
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

    // =========================================================================
    // Equip Verb Resolution, Classification & Switch Planning
    // =========================================================================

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
                || lower.contains("bow of faerdhinen")
                || lower.contains("twisted bow")
                || lower.contains("blowpipe")
                || lower.contains("tumeken's shadow")
                || lower.contains("shortbow")
                || lower.contains("longbow")
                || lower.contains("godsword")
                || lower.contains("halberd")
                || lower.contains("scythe")
                || lower.contains("maul")
                || lower.contains("bludgeon")
                || lower.contains("soulreaper")
                || lower.contains("macuahuitl")
                || lower.contains("atlatl")
                || lower.contains("ballista")
                || lower.contains("venator bow")
                || lower.contains("webweaver bow")
                || lower.contains("greataxe");
    }

    public static boolean isWeaponItem(int itemId, String itemName)
    {
        if (isTwoHandedWeapon(itemId, itemName))
        {
            return true;
        }
        if (MELEE_WEAPON_IDS.contains(itemId)
                || MAGIC_WEAPON_IDS.contains(itemId)
                || RANGED_WEAPON_IDS.contains(itemId)
                || itemId == ItemID.DRAGONHUNTER_LANCE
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
        if (lower.isEmpty() || isNonWeaponItemName(lower))
        {
            return false;
        }
        return containsAnyKeyword(lower,
                "lance",
                "fang",
                "warhammer",
                "pickaxe",
                "dagger",
                "staff",
                "trident",
                "sceptre",
                "wand",
                "crossbow",
                "blade",
                "rapier",
                "whip",
                "tentacle",
                "claws",
                "voidwaker",
                "hasta",
                "macuahuitl",
                "scimitar",
                "sword",
                "mace",
                "spear",
                "keris",
                "flail",
                "cudgel",
                "obligator",
                "kisten",
                "ballista")
                || (lower.contains("axe") && !lower.contains("thrownaxe"));
    }

    public static SwitchPlan planGearSwitch(
            List<String> configuredEntries,
            List<InventoryItemSnapshot> inventory,
            List<WornItemSnapshot> worn,
            int emptyInventorySlots)
    {
        if (configuredEntries == null || configuredEntries.isEmpty()
                || inventory == null || inventory.isEmpty())
        {
            return new SwitchPlan(Collections.emptyList(), false);
        }

        int weaponSlotIdx = EquipmentInventorySlot.WEAPON.getSlotIdx();
        int shieldSlotIdx = EquipmentInventorySlot.SHIELD.getSlotIdx();
        int wornWeaponId = -1;
        String wornWeaponName = null;
        boolean wearingOffhand = false;

        if (worn != null)
        {
            for (WornItemSnapshot w : worn)
            {
                if (w == null || w.getItemId() <= 0)
                {
                    continue;
                }
                if (w.getSlotIdx() == weaponSlotIdx)
                {
                    wornWeaponId = w.getItemId();
                    wornWeaponName = w.getItemName();
                }
                else if (w.getSlotIdx() == shieldSlotIdx)
                {
                    wearingOffhand = true;
                }
            }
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
                    offhandActions.clear();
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

    // =========================================================================
    // Manual Weapon Style-Color Highlight Classification
    // =========================================================================

    public static WeaponStyleHighlight inferFallbackWeaponStyle(int itemId, String itemName)
    {
        if (itemId <= 0 || isUnusableBrokenItem(itemId, itemName) || isOffhandItem(itemId, itemName))
        {
            return null;
        }
        if (MELEE_SPEC_WEAPON_IDS.contains(itemId))
        {
            return WeaponStyleHighlight.MELEE_SPEC;
        }
        if (MELEE_WEAPON_IDS.contains(itemId))
        {
            return WeaponStyleHighlight.MELEE;
        }
        if (MAGIC_WEAPON_IDS.contains(itemId))
        {
            return WeaponStyleHighlight.MAGIC;
        }
        if (RANGED_WEAPON_IDS.contains(itemId))
        {
            return WeaponStyleHighlight.RANGED;
        }

        String lower = normalizeItemText(itemName);
        if (lower.isEmpty() || isNonWeaponItemName(lower))
        {
            return null;
        }

        if (containsAnyKeyword(lower,
                "crystal halberd",
                "dragon halberd",
                "burning claws",
                "dragon claws",
                "voidwaker",
                "elder maul",
                "dragon warhammer",
                "godsword",
                "granite maul",
                "dragon dagger"))
        {
            return WeaponStyleHighlight.MELEE_SPEC;
        }

        if (containsAnyKeyword(lower,
                "eye of ayak",
                "staff",
                "wand",
                "sceptre",
                "trident",
                "sanguinesti",
                "tumeken's shadow",
                "blue moon spear"))
        {
            return WeaponStyleHighlight.MAGIC;
        }

        if (containsAnyKeyword(lower,
                "blowpipe",
                "crossbow",
                "shortbow",
                "longbow",
                "comp bow",
                "scorching bow",
                "twisted bow",
                "bow of faerdhinen",
                "crystal bow",
                "dark bow",
                "venator bow",
                "craw's bow",
                "webweaver bow",
                "seercull",
                "ballista",
                "atlatl",
                "chinchompa",
                "tonalztics",
                "throwing axe"))
        {
            return WeaponStyleHighlight.RANGED;
        }

        if (containsAnyKeyword(lower,
                "darklight",
                "arclight",
                "emberlight",
                "silverlight",
                "halberd",
                "scythe",
                "macuahuitl",
                "fang",
                "blade",
                "rapier",
                "whip",
                "tentacle",
                "bludgeon",
                "scimitar",
                "sword",
                "mace",
                "spear",
                "hasta",
                "lance",
                "flail",
                "warhammer",
                "battleaxe",
                "soulreaper axe",
                "zombie axe",
                "keris",
                "cudgel",
                "dagger",
                "claws",
                "maul"))
        {
            return WeaponStyleHighlight.MELEE;
        }

        return null;
    }

    public static WeaponStyleHighlight classifyInventoryWeaponStyle(
            int itemId,
            String itemName,
            boolean noted,
            List<String> meleeSpecEntries,
            List<String> meleeEntries,
            List<String> magicEntries,
            List<String> rangedEntries)
    {
        if (itemId <= 0 || noted || isUnusableBrokenItem(itemId, itemName) || isOffhandItem(itemId, itemName))
        {
            return null;
        }
        String lower = normalizeItemText(itemName);
        if (isNonWeaponItemName(lower))
        {
            return null;
        }

        if (matchesAnyConfiguredEntry(meleeSpecEntries, itemId, itemName))
        {
            return WeaponStyleHighlight.MELEE_SPEC;
        }
        if (matchesAnyConfiguredEntry(meleeEntries, itemId, itemName))
        {
            return WeaponStyleHighlight.MELEE;
        }
        if (matchesAnyConfiguredEntry(magicEntries, itemId, itemName))
        {
            return WeaponStyleHighlight.MAGIC;
        }
        if (matchesAnyConfiguredEntry(rangedEntries, itemId, itemName))
        {
            return WeaponStyleHighlight.RANGED;
        }

        return inferFallbackWeaponStyle(itemId, itemName);
    }

    public static Map<Integer, WeaponStyleHighlight> buildManualWeaponStyleMap(
            List<InventoryItemSnapshot> inventory,
            List<String> meleeSpecEntries,
            List<String> meleeEntries,
            List<String> magicEntries,
            List<String> rangedEntries)
    {
        if (inventory == null || inventory.isEmpty())
        {
            return Collections.emptyMap();
        }

        Map<Integer, WeaponStyleHighlight> result = new LinkedHashMap<>();
        for (InventoryItemSnapshot item : inventory)
        {
            if (item == null || item.getItemId() <= 0 || item.isNoted())
            {
                continue;
            }
            if (resolveEquipOptionAndIdentifier(item.getWidgetActions(), item.getCompositionActions()) == null)
            {
                continue;
            }
            WeaponStyleHighlight style = classifyInventoryWeaponStyle(
                    item.getItemId(),
                    item.getItemName(),
                    item.isNoted(),
                    meleeSpecEntries,
                    meleeEntries,
                    magicEntries,
                    rangedEntries
            );
            if (style != null)
            {
                result.put(item.getItemId(), style);
            }
        }
        return result.isEmpty() ? Collections.emptyMap() : Collections.unmodifiableMap(result);
    }

    private static boolean isNonWeaponItemName(String lower)
    {
        if (lower == null || lower.isEmpty())
        {
            return false;
        }
        return containsAnyKeyword(lower,
                "arrow",
                "bolt",
                "dart",
                "javelin",
                "bowstring",
                " rune",
                "runes",
                "rune pouch",
                "potion",
                "brew",
                "restore",
                "salve",
                "anti-venom",
                "antidote",
                "tablet",
                "waystone",
                "helm",
                "hood",
                "hat",
                "coif",
                "mask",
                "body",
                "platebody",
                "chainbody",
                "chestplate",
                "top",
                "robe",
                "legs",
                "skirt",
                "chaps",
                "tassets",
                "boots",
                "gloves",
                "vambraces",
                "bracers",
                "gauntlets",
                "bracelet",
                "amulet",
                "necklace",
                "pendant",
                "ring",
                "cape",
                "cloak",
                "quiver",
                "assembler",
                "accumulator",
                "blessing",
                "seed",
                "shard",
                "ornament kit");
    }

    private static boolean containsAnyKeyword(String text, String... keywords)
    {
        for (String keyword : keywords)
        {
            if (text.contains(keyword))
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
