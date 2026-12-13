package net.runelite.client.plugins.microbot.cox;

import lombok.Value;
import net.runelite.api.Client;
import net.runelite.api.ItemContainer;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.client.plugins.microbot.helpercommon.HelperRunePouchUtil;
import net.runelite.client.plugins.microbot.util.bank.Rs2Bank;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Evaluates required, carried (Inventory + Equipment), Bank-withdrawable, and GE-purchasable
 * gear and supplies for Chambers of Xeric, plus an in-raid Farming/Herblore prep checklist.
 */
@Singleton
public class CoxSupplyCalculator
{
    private final Client client;
    private final CoxConfig config;

    @Inject
    public CoxSupplyCalculator(Client client, CoxConfig config)
    {
        this.client = client;
        this.config = config;
    }

    @Value
    public static class SupplyRequirement
    {
        String displayName;
        int primaryItemId;
        int[] acceptedItemIds;
        int singleRunQuantity;
        boolean tradeable;
    }

    @Value
    public static class SupplyStatus
    {
        SupplyRequirement requirement;
        int carriedQuantity;
        int totalOwnedWithBank;

        public boolean isReadyInInventory()
        {
            return carriedQuantity >= requirement.getSingleRunQuantity();
        }

        public int getMissingFromInventory()
        {
            return Math.max(0, requirement.getSingleRunQuantity() - carriedQuantity);
        }

        public int getMissingFromTotalOwned()
        {
            return Math.max(0, requirement.getSingleRunQuantity() - totalOwnedWithBank);
        }
    }

    @Value
    public static class InRaidPrepStatus
    {
        int aidCarried;
        int aidTarget;
        int revitCarried;
        int revitTarget;
        int overloadCarried;
        int overloadTarget;
        int enhanceCarried;
        int enhanceTarget;

        public boolean isPrepComplete()
        {
            return aidCarried >= aidTarget
                    && revitCarried >= revitTarget
                    && overloadCarried >= overloadTarget
                    && enhanceCarried >= enhanceTarget;
        }
    }

    public static List<SupplyRequirement> buildRequirements(CoxConfig config)
    {
        if (config == null)
        {
            return Collections.emptyList();
        }

        List<SupplyRequirement> list = new ArrayList<>();

        // Melee Switch
        list.add(req("Dragon hunter lance", ItemID.DRAGONHUNTER_LANCE,
                new int[]{ItemID.DRAGONHUNTER_LANCE, ItemID.SCYTHE_OF_VITUR}, 1, true));
        list.add(req("Osmumten's fang", ItemID.OSMUMTENS_FANG, CoxConstants.FANG_IDS, 1, true));
        list.add(req("Avernic / Dragon defender", ItemID.INFERNAL_DEFENDER, CoxConstants.AVERNIC_DEFENDER_IDS, 1, false));
        list.add(req("Bandos chestplate", ItemID.BANDOS_CHESTPLATE, new int[]{ItemID.BANDOS_CHESTPLATE}, 1, true));
        list.add(req("Bandos tassets", ItemID.BANDOS_SKIRT, new int[]{ItemID.BANDOS_SKIRT}, 1, true));
        list.add(req("Amulet of torture", ItemID.ZENYTE_AMULET_ENCHANTED,
                new int[]{ItemID.ZENYTE_AMULET_ENCHANTED, ItemID.BLOOD_AMULET}, 1, true));
        list.add(req("Ferocious gloves", ItemID.FEROCIOUS_GLOVES, new int[]{ItemID.FEROCIOUS_GLOVES}, 1, true));
        list.add(req("Fire cape", ItemID.TZHAAR_CAPE_FIRE, CoxConstants.FIRE_CAPE_IDS, 1, false));

        // Ranged Switch
        list.add(req("Bow of faerdhinen", ItemID.BOW_OF_FAERDHINEN, CoxConstants.BOWFA_IDS, 1, false));
        list.add(req("Crystal helm", ItemID.CRYSTAL_HELMET, CoxConstants.CRYSTAL_HELM_IDS, 1, false));
        list.add(req("Crystal body", ItemID.CRYSTAL_CHESTPLATE, CoxConstants.CRYSTAL_BODY_IDS, 1, false));
        list.add(req("Crystal legs", ItemID.CRYSTAL_PLATELEGS, CoxConstants.CRYSTAL_LEGS_IDS, 1, false));
        list.add(req("Ava's assembler", ItemID.AVAS_ASSEMBLER, CoxConstants.ASSEMBLER_IDS, 1, false));
        list.add(req("Necklace of anguish", ItemID.ZENYTE_NECKLACE_ENCHANTED,
                new int[]{ItemID.ZENYTE_NECKLACE_ENCHANTED}, 1, true));

        // Magic Switch
        list.add(req("Trident / Sang", ItemID.TOXIC_TOTS_CHARGED, CoxConstants.TRIDENT_SWAMP_IDS, 1, true));
        list.add(req("Ahrim's robetop", ItemID.BARROWS_AHRIM_BODY, CoxConstants.AHRIM_BODY_IDS, 1, true));
        list.add(req("Ahrim's robeskirt", ItemID.BARROWS_AHRIM_LEGS, CoxConstants.AHRIM_LEGS_IDS, 1, true));
        list.add(req("Occult necklace", ItemID.OCCULT_NECKLACE, new int[]{ItemID.OCCULT_NECKLACE}, 1, true));
        list.add(req("Tormented bracelet", ItemID.ZENYTE_BRACELET_ENCHANTED,
                new int[]{ItemID.ZENYTE_BRACELET_ENCHANTED}, 1, true));
        list.add(req("Imbued god cape", ItemID.MA2_SARADOMIN_CAPE, CoxConstants.MAGE_CAPE_IDS, 1, false));
        list.add(req("Elidinis' ward", ItemID.ELIDINIS_WARD, CoxConstants.ELIDINIS_WARD_IDS, 1, true));

        list.add(req("Rune pouch", ItemID.DIVINE_RUNE_POUCH, toIntArray(HelperRunePouchUtil.getPouchItemIds()), 1, false));

        if (config.includeDwhOrBgs())
        {
            list.add(req("DWH / BGS / Elder maul", ItemID.DRAGON_WARHAMMER, CoxConstants.DWH_OR_BGS_IDS, 1, true));
        }
        if (config.includeDragonPickaxe())
        {
            list.add(req("Dragon / Crystal pickaxe", ItemID.DRAGON_PICKAXE, CoxConstants.PICKAXE_IDS, 1, true));
        }
        if (config.includeDragonAxe())
        {
            list.add(req("Dragon / Crystal axe", ItemID.DRAGON_AXE, CoxConstants.AXE_IDS, 1, true));
        }

        // Entry Consumables
        int brews = Math.max(0, config.saradominBrewCount());
        if (brews > 0)
        {
            list.add(req("Saradomin brew(4)", ItemID._4DOSEPOTIONOFSARADOMIN,
                    CoxConstants.SARADOMIN_BREW_LOW_TO_HIGH_IDS, brews, true));
        }
        int restores = Math.max(0, config.superRestoreCount());
        if (restores > 0)
        {
            list.add(req("Super restore(4)", ItemID._4DOSE2RESTORE,
                    CoxConstants.SUPER_RESTORE_LOW_TO_HIGH_IDS, restores, true));
        }
        int staminas = Math.max(0, config.staminaPotionCount());
        if (staminas > 0)
        {
            list.add(req("Stamina potion(4)", ItemID._4DOSESTAMINA,
                    CoxConstants.STAMINA_LOW_TO_HIGH_IDS, staminas, true));
        }
        int sanfews = Math.max(0, config.sanfewSerumCount());
        if (sanfews > 0)
        {
            list.add(req("Sanfew serum(4)", ItemID.SANFEW_SALVE_4_DOSE,
                    CoxConstants.SANFEW_SERUM_LOW_TO_HIGH_IDS, sanfews, true));
        }

        return list;
    }

    public static InRaidPrepStatus evaluateInRaidPrep(
            List<CoxGearSwitcher.InventoryItemSnapshot> inventory,
            CoxConfig config)
    {
        int aid = countMatchingIds(inventory, CoxConstants.XERICS_AID_LOW_TO_HIGH_IDS);
        int rev = countMatchingIds(inventory, CoxConstants.REVITALISATION_LOW_TO_HIGH_IDS);
        int ovl = countMatchingIds(inventory, CoxConstants.OVERLOAD_LOW_TO_HIGH_IDS);
        int enh = countMatchingIds(inventory, CoxConstants.PRAYER_ENHANCE_LOW_TO_HIGH_IDS);
        if (config == null)
        {
            return new InRaidPrepStatus(aid, 6, rev, 3, ovl, 2, enh, 1);
        }
        return new InRaidPrepStatus(
                aid, Math.max(0, config.prepAidTarget()),
                rev, Math.max(0, config.prepRevitalisationTarget()),
                ovl, Math.max(0, config.prepOverloadTarget()),
                enh, Math.max(0, config.prepEnhanceTarget())
        );
    }

    private static int countMatchingIds(List<CoxGearSwitcher.InventoryItemSnapshot> inventory, int[] ids)
    {
        if (inventory == null || inventory.isEmpty() || ids == null)
        {
            return 0;
        }
        int count = 0;
        for (CoxGearSwitcher.InventoryItemSnapshot item : inventory)
        {
            if (item == null || item.isNoted())
            {
                continue;
            }
            for (int id : ids)
            {
                if (item.getItemId() == id)
                {
                    count++;
                    break;
                }
            }
        }
        return count;
    }

    private static SupplyRequirement req(
            String displayName,
            int primaryItemId,
            int[] acceptedItemIds,
            int qty,
            boolean tradeable)
    {
        return new SupplyRequirement(displayName, primaryItemId, acceptedItemIds, qty, tradeable);
    }

    private static int[] toIntArray(Set<Integer> ids)
    {
        int[] out = new int[ids.size()];
        int i = 0;
        for (Integer id : ids)
        {
            out[i++] = id;
        }
        return out;
    }

    public List<SupplyStatus> evaluateSupplies()
    {
        return evaluateSupplies(buildRequirements(config));
    }

    public List<SupplyStatus> evaluateSupplies(List<SupplyRequirement> requirements)
    {
        if (requirements == null || requirements.isEmpty())
        {
            return Collections.emptyList();
        }

        ItemContainer inv = client != null ? client.getItemContainer(InventoryID.INV) : null;
        ItemContainer equip = client != null ? client.getItemContainer(InventoryID.WORN) : null;
        ItemContainer bank = client != null ? client.getItemContainer(InventoryID.BANK) : null;
        boolean bankMirrorAvailable = Rs2Bank.hasBankMirrorSnapshot();

        List<SupplyStatus> statuses = new ArrayList<>(requirements.size());
        for (SupplyRequirement req : requirements)
        {
            int carried = 0;
            int bankCount = 0;
            for (int id : req.getAcceptedItemIds())
            {
                if (inv != null)
                {
                    carried += HelperRunePouchUtil.countItemInContainer(inv, id);
                }
                if (equip != null)
                {
                    carried += HelperRunePouchUtil.countItemInContainer(equip, id);
                }
                if (bank != null)
                {
                    bankCount += HelperRunePouchUtil.countItemInContainer(bank, id);
                }
                else if (bankMirrorAvailable)
                {
                    bankCount += Rs2Bank.count(id);
                }
            }
            statuses.add(new SupplyStatus(req, carried, carried + bankCount));
        }

        return statuses;
    }

    public Set<Integer> getMissingBankItemIds()
    {
        Set<Integer> missingIds = new LinkedHashSet<>();
        for (SupplyStatus status : evaluateSupplies())
        {
            if (!status.isReadyInInventory())
            {
                for (int acceptedId : status.getRequirement().getAcceptedItemIds())
                {
                    missingIds.add(acceptedId);
                }
            }
        }
        return missingIds;
    }

    public Set<Integer> getMissingTradeableItemIds()
    {
        Set<Integer> missingTradeable = new LinkedHashSet<>();
        for (SupplyStatus status : evaluateSupplies())
        {
            SupplyRequirement req = status.getRequirement();
            if (req.isTradeable() && status.getMissingFromTotalOwned() > 0)
            {
                missingTradeable.add(req.getPrimaryItemId());
            }
        }
        return missingTradeable;
    }
}
