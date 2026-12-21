package net.runelite.client.plugins.microbot.routepathfinder;

import lombok.Builder;
import lombok.Getter;
import net.runelite.api.Client;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.Player;
import net.runelite.api.Quest;
import net.runelite.api.QuestState;
import net.runelite.api.Skill;
import net.runelite.api.WorldType;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.VarPlayerID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.plugins.itemcharges.ItemChargeConfig;
import net.runelite.client.plugins.microbot.helpercommon.HelperRunePouchUtil;
import net.runelite.client.plugins.microbot.shortestpath.Transport;
import net.runelite.client.plugins.microbot.util.bank.Rs2Bank;
import net.runelite.client.plugins.microbot.util.inventory.Rs2ItemModel;
import net.runelite.client.plugins.microbot.util.magic.Runes;
import net.runelite.client.plugins.microbot.util.poh.PohPresence;

import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Immutable account-state snapshot captured strictly on the RuneLite ClientThread.
 * Contains zero side effects (never interacts with items, never calls {@code Rs2ItemModel.getName()}).
 */
@Getter
@Builder
public final class AccountTransportSnapshot
{
    @Builder.Default
    private final boolean membersWorld = true;
    @Builder.Default
    private final int[] effectiveLevels = new int[Transport.REQUIREMENT_LEVEL_COUNT];
    @Builder.Default
    private final int[] realSkillLevels = new int[Skill.values().length];
    @Builder.Default
    private final Map<Quest, QuestState> questStates = Collections.emptyMap();
    @Builder.Default
    private final Map<Integer, Integer> varbits = Collections.emptyMap();
    @Builder.Default
    private final Map<Integer, Integer> varplayers = Collections.emptyMap();
    private final int activeSpellbook;
    private final int houseLocationVarbit;
    @Builder.Default
    private final Map<Integer, Integer> carriedItems = Collections.emptyMap();
    @Builder.Default
    private final Map<Integer, Integer> bankItems = Collections.emptyMap();
    private final boolean bankMirrorAvailable;
    @Builder.Default
    private final Map<Runes, Integer> runePouchRunes = Collections.emptyMap();
    private final boolean hasRunePouchCarried;
    private final boolean hasRunePouchBanked;
    /** -1 = unknown (allow if owned), 0 = empty, >0 = charged. */
    @Builder.Default
    private final int chronicleCharges = -1;
    @Builder.Default
    private final RoutePohCatalog.PohConfigSnapshot pohConfig = RoutePohCatalog.PohConfigSnapshot.empty();
    private final boolean inPoh;

    /**
     * Captures a full read-only snapshot from live client state. Must be called on the ClientThread.
     */
    public static AccountTransportSnapshot capture(
            Client client,
            ConfigManager configManager,
            RouteStaticData staticData)
    {
        boolean members = client.getWorldType() != null && client.getWorldType().contains(WorldType.MEMBERS);

        Skill[] skills = Skill.values();
        int[] effective = new int[Transport.REQUIREMENT_LEVEL_COUNT];
        int[] real = new int[skills.length];
        for (int i = 0; i < skills.length; i++)
        {
            int realLvl = client.getRealSkillLevel(skills[i]);
            int boostedLvl = client.getBoostedSkillLevel(skills[i]);
            real[i] = realLvl;
            effective[i] = Math.max(realLvl, boostedLvl);
        }
        effective[Transport.TOTAL_LEVEL_INDEX] = client.getTotalLevel();
        Player local = client.getLocalPlayer();
        effective[Transport.COMBAT_LEVEL_INDEX] = local == null ? 0 : local.getCombatLevel();
        effective[Transport.QUEST_POINTS_INDEX] = client.getVarpValue(VarPlayerID.QP);

        Map<Quest, QuestState> quests = new EnumMap<>(Quest.class);
        for (Quest q : staticData.getReferencedQuests())
        {
            try
            {
                QuestState state = q.getState(client);
                quests.put(q, state != null ? state : QuestState.NOT_STARTED);
            }
            catch (RuntimeException ignored)
            {
                quests.put(q, QuestState.NOT_STARTED);
            }
        }

        Map<Integer, Integer> varbits = new HashMap<>(staticData.getReferencedVarbitIds().length * 2);
        for (int id : staticData.getReferencedVarbitIds())
        {
            varbits.put(id, client.getVarbitValue(id));
        }

        Map<Integer, Integer> varplayers = new HashMap<>(staticData.getReferencedVarplayerIds().length * 2);
        for (int id : staticData.getReferencedVarplayerIds())
        {
            varplayers.put(id, client.getVarpValue(id));
        }

        int spellbook = client.getVarbitValue(VarbitID.SPELLBOOK);
        int houseLoc = client.getVarbitValue(VarbitID.POH_HOUSE_LOCATION);

        Map<Integer, Integer> carried = new HashMap<>();
        ItemContainer inv = client.getItemContainer(InventoryID.INV);
        ItemContainer worn = client.getItemContainer(InventoryID.WORN);
        addContainerItems(carried, inv);
        addContainerItems(carried, worn);

        Map<Integer, Integer> bank = new HashMap<>();
        boolean hasBankMirror = Rs2Bank.hasBankMirrorSnapshot();
        if (hasBankMirror)
        {
            List<Rs2ItemModel> cached = Rs2Bank.bankItems();
            if (cached != null)
            {
                for (Rs2ItemModel item : cached)
                {
                    if (item != null && item.getId() > 0 && item.getQuantity() > 0)
                    {
                        bank.merge(item.getId(), item.getQuantity(), Integer::sum);
                    }
                }
            }
        }

        Set<Integer> pouchIds = HelperRunePouchUtil.getPouchItemIds();
        boolean pouchCarried = containsAnyKey(carried, pouchIds);
        boolean pouchBanked = containsAnyKey(bank, pouchIds);

        Map<Runes, Integer> pouchRunes = new EnumMap<>(Runes.class);
        if (pouchCarried || pouchBanked)
        {
            for (int i = 0; i < HelperRunePouchUtil.RUNE_POUCH_TYPE_VARBITS.length; i++)
            {
                int typeVal = client.getVarbitValue(HelperRunePouchUtil.RUNE_POUCH_TYPE_VARBITS[i]);
                int qty = client.getVarbitValue(HelperRunePouchUtil.RUNE_POUCH_QUANTITY_VARBITS[i]);
                if (typeVal > 0 && qty > 0)
                {
                    Runes rune = Runes.byVarbitId(typeVal);
                    if (rune != null)
                    {
                        pouchRunes.merge(rune, qty, Integer::sum);
                    }
                }
            }
        }

        int chronicleCharges = -1;
        if (configManager != null)
        {
            String rawCharges = configManager.getRSProfileConfiguration(
                    ItemChargeConfig.GROUP, ItemChargeConfig.KEY_CHRONICLE);
            if (rawCharges != null && !rawCharges.trim().isEmpty())
            {
                try
                {
                    chronicleCharges = Integer.parseInt(rawCharges.trim());
                }
                catch (NumberFormatException ignored)
                {
                    chronicleCharges = -1;
                }
            }
        }

        RoutePohCatalog.PohConfigSnapshot poh = RoutePohCatalog.readFromConfig(configManager);
        boolean inInstance = client.getTopLevelWorldView() != null
                && client.getTopLevelWorldView().getScene() != null
                && client.getTopLevelWorldView().getScene().isInstance();
        boolean inPoh = inInstance && PohPresence.isInHouse();

        return AccountTransportSnapshot.builder()
                .membersWorld(members)
                .effectiveLevels(effective)
                .realSkillLevels(real)
                .questStates(Collections.unmodifiableMap(quests))
                .varbits(Collections.unmodifiableMap(varbits))
                .varplayers(Collections.unmodifiableMap(varplayers))
                .activeSpellbook(spellbook)
                .houseLocationVarbit(houseLoc)
                .carriedItems(Collections.unmodifiableMap(carried))
                .bankItems(Collections.unmodifiableMap(bank))
                .bankMirrorAvailable(hasBankMirror)
                .runePouchRunes(Collections.unmodifiableMap(pouchRunes))
                .hasRunePouchCarried(pouchCarried)
                .hasRunePouchBanked(pouchBanked)
                .chronicleCharges(chronicleCharges)
                .pohConfig(poh)
                .inPoh(inPoh)
                .build();
    }

    public int getVarbitValue(int id)
    {
        return varbits.getOrDefault(id, 0);
    }

    public int getVarplayerValue(int id)
    {
        return varplayers.getOrDefault(id, 0);
    }

    public QuestState getQuestState(Quest quest)
    {
        return questStates.getOrDefault(quest, QuestState.NOT_STARTED);
    }

    public int getEffectiveLevel(int index)
    {
        if (effectiveLevels == null || index < 0 || index >= effectiveLevels.length)
        {
            return 0;
        }
        return effectiveLevels[index];
    }

    public int getRealSkillLevel(Skill skill)
    {
        if (skill == null || realSkillLevels == null)
        {
            return 0;
        }
        int idx = skill.ordinal();
        return idx >= 0 && idx < realSkillLevels.length ? realSkillLevels[idx] : 0;
    }

    public boolean hasItemCarried(int itemId)
    {
        if (itemId == ItemID.CHRONICLE && chronicleCharges == 0)
        {
            return false;
        }
        return carriedItems.getOrDefault(itemId, 0) > 0;
    }

    public boolean hasItemBanked(int itemId)
    {
        if (itemId == ItemID.CHRONICLE && chronicleCharges == 0)
        {
            return false;
        }
        return bankItems.getOrDefault(itemId, 0) > 0;
    }

    public boolean hasItem(int itemId, boolean includeBank)
    {
        return hasItemCarried(itemId) || (includeBank && hasItemBanked(itemId));
    }

    public int getItemQuantity(int itemId, boolean includeBank)
    {
        if (itemId == ItemID.CHRONICLE && chronicleCharges == 0)
        {
            return 0;
        }
        int qty = carriedItems.getOrDefault(itemId, 0);
        if (includeBank)
        {
            qty += bankItems.getOrDefault(itemId, 0);
        }
        return qty;
    }

    /**
     * Returns available quantity for an item or rune requirement. For runes, sums loose base runes,
     * combo runes, and matching Rune Pouch slots (when the pouch is carried, or banked if {@code includeBank}).
     */
    public int getAvailableQuantity(int itemId, boolean includeBank)
    {
        Runes rune = Runes.byItemId(itemId);
        if (rune == null)
        {
            return getItemQuantity(itemId, includeBank);
        }

        int total = getItemQuantity(rune.getItemId(), includeBank);
        for (Runes combo : Runes.getComboRunes(rune))
        {
            total += getItemQuantity(combo.getItemId(), includeBank);
        }

        boolean pouchAvailable = hasRunePouchCarried || (includeBank && hasRunePouchBanked);
        if (pouchAvailable && !runePouchRunes.isEmpty())
        {
            for (Map.Entry<Runes, Integer> entry : runePouchRunes.entrySet())
            {
                if (entry.getKey() != null && entry.getKey().providesRune(rune))
                {
                    total += Math.max(0, entry.getValue());
                }
            }
        }
        return total;
    }

    private static void addContainerItems(Map<Integer, Integer> dest, ItemContainer container)
    {
        if (container == null || container.getItems() == null)
        {
            return;
        }
        for (Item item : container.getItems())
        {
            if (item != null && item.getId() > 0 && item.getQuantity() > 0)
            {
                dest.merge(item.getId(), item.getQuantity(), Integer::sum);
            }
        }
    }

    private static boolean containsAnyKey(Map<Integer, Integer> map, Set<Integer> keys)
    {
        for (int key : keys)
        {
            if (map.getOrDefault(key, 0) > 0)
            {
                return true;
            }
        }
        return false;
    }
}
