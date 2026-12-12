package net.runelite.client.plugins.microbot.fortiscolosseum;

import lombok.Value;
import net.runelite.api.Client;
import net.runelite.api.ItemContainer;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.client.plugins.microbot.helpercommon.HelperRunePouchUtil;
import net.runelite.client.plugins.microbot.util.bank.Rs2Bank;
import net.runelite.client.plugins.microbot.util.magic.Runes;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Calculates required, carried (Inventory + Equipment + Rune Pouch), Bank-withdrawable,
 * and GE-purchasable supplies for Fortis Colosseum using the user's budget hybrid setup.
 */
@Singleton
public class FortisSupplyCalculator
{
    private final Client client;
    private final FortisColosseumConfig config;

    @Inject
    public FortisSupplyCalculator(Client client, FortisColosseumConfig config)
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
        Runes runeType;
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

    /**
     * Pure helper building the full Fortis Colosseum gear and supply checklist.
     */
    public static List<SupplyRequirement> buildRequirements(FortisColosseumConfig config)
    {
        if (config == null)
        {
            return Collections.emptyList();
        }

        List<SupplyRequirement> list = new ArrayList<>();

        // Always-worn core gear
        list.add(itemReq("Crystal legs", ItemID.CRYSTAL_PLATELEGS, FortisColosseumConstants.CRYSTAL_LEGS_IDS, 1, false));
        list.add(itemReq("Fire cape", ItemID.TZHAAR_CAPE_FIRE, FortisColosseumConstants.FIRE_CAPE_IDS, 1, false));
        list.add(itemReq("Barrows gloves", ItemID.HUNDRED_GAUNTLETS_LEVEL_10, new int[]{ItemID.HUNDRED_GAUNTLETS_LEVEL_10}, 1, false));
        list.add(itemReq("Aranea boots", ItemID.ARANEA_BOOTS, new int[]{ItemID.ARANEA_BOOTS}, 1, true));
        list.add(itemReq("Berserker ring (i)", ItemID.BERZERKER_RING, FortisColosseumConstants.BERSERKER_RING_IDS, 1, true));
        list.add(itemReq("Unholy blessing", ItemID.BLESSING_ZAMORAK, FortisColosseumConstants.BLESSING_IDS, 1, true));

        // Ranged switch
        list.add(itemReq("Bow of faerdhinen", ItemID.BOW_OF_FAERDHINEN, FortisColosseumConstants.BOWFA_IDS, 1, false));
        list.add(itemReq("Crystal helm", ItemID.CRYSTAL_HELMET, FortisColosseumConstants.CRYSTAL_HELM_IDS, 1, false));
        list.add(itemReq("Crystal body", ItemID.CRYSTAL_CHESTPLATE, FortisColosseumConstants.CRYSTAL_BODY_IDS, 1, false));
        list.add(itemReq("Necklace of anguish", ItemID.ZENYTE_NECKLACE_ENCHANTED, new int[]{ItemID.ZENYTE_NECKLACE_ENCHANTED}, 1, true));

        // Melee switch + primary wave weapon + Abyssal tentacle for Sol Heredit
        list.add(itemReq("Serpentine helm", ItemID.SERPENTINE_HELM, FortisColosseumConstants.SERPENTINE_HELM_IDS, 1, true));
        list.add(itemReq("Eclipse moon chestplate", ItemID.ECLIPSE_MOON_CHESTPLATE, FortisColosseumConstants.ECLIPSE_MOON_CHESTPLATE_IDS, 1, true));
        list.add(itemReq("Amulet of fury", ItemID.ENCHANTED_ONYX_AMULET, new int[]{ItemID.ENCHANTED_ONYX_AMULET}, 1, true));

        FortisColosseumConfig.MeleeWeaponChoice waveWeapon = config.meleeWaveWeapon() != null
                ? config.meleeWaveWeapon()
                : FortisColosseumConfig.MeleeWeaponChoice.OSMUMTENS_FANG;
        list.add(itemReq(waveWeapon.getDisplayName(), waveWeapon.getItemId(), new int[]{waveWeapon.getItemId()}, 1, true));

        if (waveWeapon != FortisColosseumConfig.MeleeWeaponChoice.ABYSSAL_TENTACLE)
        {
            list.add(itemReq("Abyssal tentacle (Sol)", ItemID.ABYSSAL_TENTACLE, new int[]{ItemID.ABYSSAL_TENTACLE}, 1, true));
        }
        list.add(itemReq("Avernic defender", ItemID.INFERNAL_DEFENDER, FortisColosseumConstants.AVERNIC_DEFENDER_IDS, 1, false));

        // Magic switch (Berserker Frem)
        list.add(itemReq("Sanguinesti staff", ItemID.SANGUINESTI_STAFF, FortisColosseumConstants.SANGUINESTI_STAFF_IDS, 1, true));

        // Arceuus Thralls + Death Charge runes
        if (config.includeBookOfTheDeadAndRunes())
        {
            list.add(itemReq("Book of the dead", ItemID.BOOK_OF_THE_DEAD, new int[]{ItemID.BOOK_OF_THE_DEAD}, 1, false));
            list.add(itemReq("Rune pouch", ItemID.DIVINE_RUNE_POUCH, toIntArray(HelperRunePouchUtil.getPouchItemIds()), 1, false));
            list.add(runeReq("Fire runes", Runes.FIRE, 120));
            list.add(runeReq("Blood runes", Runes.BLOOD, 100));
            list.add(runeReq("Death runes", Runes.DEATH, 50));
            list.add(runeReq("Soul runes", Runes.SOUL, 50));
            list.add(runeReq("Cosmic runes", Runes.COSMIC, 30));
        }

        // Potions
        int scb = Math.max(0, config.divineSuperCombatCount());
        if (scb > 0)
        {
            list.add(itemReq("Divine super combat(4)", ItemID._4DOSEDIVINECOMBAT, FortisColosseumConstants.DIVINE_SUPER_COMBAT_IDS, scb, true));
        }
        int drange = Math.max(0, config.divineRangingCount());
        if (drange > 0)
        {
            list.add(itemReq("Divine ranging(4)", ItemID._4DOSEDIVINERANGE, FortisColosseumConstants.DIVINE_RANGING_IDS, drange, true));
        }
        int brews = Math.max(0, config.saradominBrewCount());
        if (brews > 0)
        {
            list.add(itemReq("Saradomin brew(4)", ItemID._4DOSEPOTIONOFSARADOMIN, FortisColosseumConstants.SARADOMIN_BREW_IDS, brews, true));
        }
        int restores = Math.max(0, config.superRestoreCount());
        if (restores > 0)
        {
            list.add(itemReq("Super restore(4)", ItemID._4DOSE2RESTORE, FortisColosseumConstants.SUPER_RESTORE_IDS, restores, true));
        }
        if (config.includeSanfewSerum())
        {
            list.add(itemReq("Sanfew serum(4)", ItemID.SANFEW_SALVE_4_DOSE, FortisColosseumConstants.SANFEW_SERUM_IDS, 1, true));
        }

        return list;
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

    private static SupplyRequirement itemReq(
            String displayName,
            int primaryItemId,
            int[] acceptedItemIds,
            int qty,
            boolean tradeable)
    {
        return new SupplyRequirement(displayName, primaryItemId, acceptedItemIds, qty, tradeable, null);
    }

    private static SupplyRequirement runeReq(String displayName, Runes rune, int qty)
    {
        Runes[] combos = Runes.getComboRunes(rune);
        int[] accepted = new int[1 + combos.length];
        accepted[0] = rune.getItemId();
        for (int i = 0; i < combos.length; i++)
        {
            accepted[i + 1] = combos[i].getItemId();
        }
        return new SupplyRequirement(displayName, rune.getItemId(), accepted, qty, true, rune);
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

            if (req.getRuneType() != null)
            {
                carried = HelperRunePouchUtil.getRuneCountInPossession(client, inv, equip, req.getRuneType());
                for (int id : req.getAcceptedItemIds())
                {
                    if (bank != null)
                    {
                        bankCount += HelperRunePouchUtil.countItemInContainer(bank, id);
                    }
                    else if (bankMirrorAvailable)
                    {
                        bankCount += Rs2Bank.count(id);
                    }
                }
            }
            else
            {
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
