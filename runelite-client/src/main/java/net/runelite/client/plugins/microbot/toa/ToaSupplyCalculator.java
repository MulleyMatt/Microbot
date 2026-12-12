package net.runelite.client.plugins.microbot.toa;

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
 * gear and supplies for Tombs of Amascut.
 */
@Singleton
public class ToaSupplyCalculator
{
    private final Client client;
    private final ToaConfig config;

    @Inject
    public ToaSupplyCalculator(Client client, ToaConfig config)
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

    public static List<SupplyRequirement> buildRequirements(ToaConfig config)
    {
        if (config == null)
        {
            return Collections.emptyList();
        }

        List<SupplyRequirement> list = new ArrayList<>();

        // Core Tribrid Weapons & Switches
        list.add(req("Osmumten's fang", ItemID.OSMUMTENS_FANG, ToaConstants.FANG_IDS, 1, true));
        list.add(req("Avernic defender", ItemID.INFERNAL_DEFENDER, ToaConstants.AVERNIC_DEFENDER_IDS, 1, false));
        list.add(req("Bandos chestplate", ItemID.BANDOS_CHESTPLATE, new int[]{ItemID.BANDOS_CHESTPLATE}, 1, true));
        list.add(req("Bandos tassets", ItemID.BANDOS_SKIRT, new int[]{ItemID.BANDOS_SKIRT}, 1, true));
        list.add(req("Amulet of torture", ItemID.ZENYTE_AMULET_ENCHANTED,
                new int[]{ItemID.ZENYTE_AMULET_ENCHANTED, ItemID.BLOOD_AMULET}, 1, true));
        list.add(req("Ferocious gloves", ItemID.FEROCIOUS_GLOVES, new int[]{ItemID.FEROCIOUS_GLOVES}, 1, true));
        list.add(req("Fire cape", ItemID.TZHAAR_CAPE_FIRE, ToaConstants.FIRE_CAPE_IDS, 1, false));

        list.add(req("Bow of faerdhinen", ItemID.BOW_OF_FAERDHINEN, ToaConstants.BOWFA_IDS, 1, false));
        list.add(req("Crystal helm", ItemID.CRYSTAL_HELMET, ToaConstants.CRYSTAL_HELM_IDS, 1, false));
        list.add(req("Crystal body", ItemID.CRYSTAL_CHESTPLATE, ToaConstants.CRYSTAL_BODY_IDS, 1, false));
        list.add(req("Crystal legs", ItemID.CRYSTAL_PLATELEGS, ToaConstants.CRYSTAL_LEGS_IDS, 1, false));
        list.add(req("Ava's assembler", ItemID.AVAS_ASSEMBLER, ToaConstants.ASSEMBLER_IDS, 1, false));
        list.add(req("Necklace of anguish", ItemID.ZENYTE_NECKLACE_ENCHANTED,
                new int[]{ItemID.ZENYTE_NECKLACE_ENCHANTED}, 1, true));

        list.add(req("Trident / Sang", ItemID.TOXIC_TOTS_CHARGED, ToaConstants.TRIDENT_SWAMP_IDS, 1, true));
        list.add(req("Ahrim's robetop", ItemID.BARROWS_AHRIM_BODY, ToaConstants.AHRIM_BODY_IDS, 1, true));
        list.add(req("Ahrim's robeskirt", ItemID.BARROWS_AHRIM_LEGS, ToaConstants.AHRIM_LEGS_IDS, 1, true));
        list.add(req("Occult necklace", ItemID.OCCULT_NECKLACE, new int[]{ItemID.OCCULT_NECKLACE}, 1, true));
        list.add(req("Tormented bracelet", ItemID.ZENYTE_BRACELET_ENCHANTED,
                new int[]{ItemID.ZENYTE_BRACELET_ENCHANTED}, 1, true));
        list.add(req("Imbued god cape", ItemID.MA2_SARADOMIN_CAPE, ToaConstants.MAGE_CAPE_IDS, 1, false));
        list.add(req("Elidinis' ward", ItemID.ELIDINIS_WARD, ToaConstants.ELIDINIS_WARD_IDS, 1, true));
        list.add(req("Lightbearer", ItemID.LIGHTBEARER, new int[]{ItemID.LIGHTBEARER}, 1, true));
        list.add(req("Rune pouch", ItemID.DIVINE_RUNE_POUCH, toIntArray(HelperRunePouchUtil.getPouchItemIds()), 1, false));

        if (config.includeDds())
        {
            list.add(req("Dragon dagger(p++)", ItemID.DRAGON_DAGGER_P__, ToaConstants.DDS_IDS, 1, true));
        }
        if (config.includeKerisPartisan())
        {
            list.add(req("Keris partisan", ItemID.KERIS_PARTISAN, ToaConstants.KERIS_IDS, 1, false));
        }
        if (config.includePickaxe())
        {
            list.add(req("Dragon pickaxe", ItemID.DRAGON_PICKAXE, new int[]{ItemID.DRAGON_PICKAXE}, 1, true));
        }

        // Consumables
        int brews = Math.max(0, config.saradominBrewCount());
        if (brews > 0)
        {
            list.add(req("Saradomin brew(4)", ItemID._4DOSEPOTIONOFSARADOMIN,
                    ToaConstants.SARADOMIN_BREW_LOW_TO_HIGH_IDS, brews, true));
        }
        int restores = Math.max(0, config.superRestoreCount());
        if (restores > 0)
        {
            list.add(req("Super restore(4)", ItemID._4DOSE2RESTORE,
                    ToaConstants.SUPER_RESTORE_LOW_TO_HIGH_IDS, restores, true));
        }
        int ppots = Math.max(0, config.prayerPotionCount());
        if (ppots > 0)
        {
            list.add(req("Prayer potion(4)", ItemID._4DOSEPRAYERRESTORE,
                    ToaConstants.PRAYER_POTION_LOW_TO_HIGH_IDS, ppots, true));
        }
        int food = Math.max(0, config.hardFoodCount());
        if (food > 0 && !config.onADietActive())
        {
            list.add(req("Anglerfish / Manta", ItemID.ANGLERFISH,
                    new int[]{ItemID.ANGLERFISH, ItemID.MANTARAY, ItemID.DARK_CRAB, ItemID.SHARK}, food, true));
        }
        int scb = Math.max(0, config.divineSuperCombatCount());
        if (scb > 0)
        {
            list.add(req("Divine super combat(4)", ItemID._4DOSEDIVINECOMBAT,
                    ToaConstants.DIVINE_SUPER_COMBAT_IDS, scb, true));
        }
        int drange = Math.max(0, config.divineRangingCount());
        if (drange > 0)
        {
            list.add(req("Divine ranging(4)", ItemID._4DOSEDIVINERANGE,
                    ToaConstants.DIVINE_RANGING_IDS, drange, true));
        }
        if (config.includeSanfewOrAntidote())
        {
            int[] cureIds = new int[ToaConstants.SANFEW_SERUM_LOW_TO_HIGH_IDS.length + ToaConstants.ANTIDOTE_PP_IDS.length];
            System.arraycopy(ToaConstants.SANFEW_SERUM_LOW_TO_HIGH_IDS, 0, cureIds, 0,
                    ToaConstants.SANFEW_SERUM_LOW_TO_HIGH_IDS.length);
            System.arraycopy(ToaConstants.ANTIDOTE_PP_IDS, 0, cureIds,
                    ToaConstants.SANFEW_SERUM_LOW_TO_HIGH_IDS.length, ToaConstants.ANTIDOTE_PP_IDS.length);
            list.add(req("Sanfew / Antidote++", ItemID.SANFEW_SALVE_4_DOSE, cureIds, 1, true));
        }

        return list;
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
