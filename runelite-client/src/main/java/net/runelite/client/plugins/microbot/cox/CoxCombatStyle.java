package net.runelite.client.plugins.microbot.cox;

import net.runelite.api.gameval.ItemID;

import java.util.Locale;

/**
 * Combat style classifications used for Chambers of Xeric gear switching,
 * offensive prayer selection, and puzzle room cues.
 */
public enum CoxCombatStyle
{
    MELEE,
    RANGED,
    MAGIC,
    SPEC,
    PICKAXE,
    AXE;

    public CoxCombatStyle toPrayerStyle()
    {
        switch (this)
        {
            case RANGED:
                return RANGED;
            case MAGIC:
                return MAGIC;
            case MELEE:
            case SPEC:
            case PICKAXE:
            case AXE:
            default:
                return MELEE;
        }
    }

    public static CoxCombatStyle classifyEquippedWeapon(int itemId, String itemName)
    {
        if (itemId == ItemID.DRAGON_PICKAXE
                || itemId == ItemID.DRAGON_PICKAXE_PRETTY
                || itemId == ItemID.CRYSTAL_PICKAXE
                || itemId == ItemID.INFERNAL_PICKAXE)
        {
            return PICKAXE;
        }
        if (itemId == ItemID.DRAGON_AXE
                || itemId == ItemID.CRYSTAL_AXE
                || itemId == ItemID.INFERNAL_AXE)
        {
            return AXE;
        }
        if (itemId == ItemID.TUMEKENS_SHADOW
                || itemId == ItemID.SANGUINESTI_STAFF
                || itemId == ItemID.SANGUINESTI_STAFF_OR
                || itemId == ItemID.TOXIC_TOTS_CHARGED
                || itemId == ItemID.TOXIC_TOTS_CHARGED_ORN
                || itemId == ItemID.TOXIC_TOTS_I_CHARGED
                || itemId == ItemID.TOXIC_TOTS_I_CHARGED_ORN
                || itemId == ItemID.TOTS_CHARGED
                || itemId == ItemID.TOTS_I_CHARGED
                || itemId == ItemID.KODAI_WAND)
        {
            return MAGIC;
        }
        if (itemId == ItemID.TWISTED_BOW
                || itemId == ItemID.DRAGONHUNTER_XBOW
                || itemId == ItemID.TOXIC_BLOWPIPE
                || itemId == ItemID.TOXIC_BLOWPIPE_LOADED)
        {
            return RANGED;
        }
        for (int bowfaId : CoxConstants.BOWFA_IDS)
        {
            if (itemId == bowfaId)
            {
                return RANGED;
            }
        }
        if (itemId == ItemID.DRAGONHUNTER_LANCE
                || itemId == ItemID.OSMUMTENS_FANG
                || itemId == ItemID.OSMUMTENS_FANG_ORNAMENT
                || itemId == ItemID.SCYTHE_OF_VITUR
                || itemId == ItemID.ABYSSAL_WHIP
                || itemId == ItemID.ABYSSAL_TENTACLE
                || itemId == ItemID.DRAGON_WARHAMMER
                || itemId == ItemID.BGS
                || itemId == ItemID.BGSG
                || itemId == ItemID.ELDER_MAUL)
        {
            return MELEE;
        }

        if (itemName != null && !itemName.isEmpty())
        {
            String lower = itemName.toLowerCase(Locale.ROOT);
            if (lower.contains("pickaxe"))
            {
                return PICKAXE;
            }
            if (lower.contains("axe") && !lower.contains("soulreaper") && !lower.contains("thrownaxe"))
            {
                return AXE;
            }
            if (lower.contains("trident") || lower.contains("sanguinesti")
                    || lower.contains("shadow") || lower.contains("wand")
                    || lower.contains("staff") || lower.contains("sceptre"))
            {
                return MAGIC;
            }
            if (lower.contains("bow") || lower.contains("blowpipe")
                    || lower.contains("crossbow") || lower.contains("atlatl")
                    || lower.contains("ballista"))
            {
                return RANGED;
            }
            if (lower.contains("lance") || lower.contains("fang")
                    || lower.contains("scythe") || lower.contains("whip")
                    || lower.contains("tentacle") || lower.contains("rapier")
                    || lower.contains("warhammer") || lower.contains("godsword")
                    || lower.contains("maul") || lower.contains("claws")
                    || lower.contains("halberd") || lower.contains("macuahuitl"))
            {
                return MELEE;
            }
        }
        return null;
    }
}
