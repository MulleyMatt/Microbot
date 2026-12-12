package net.runelite.client.plugins.microbot.toa;

import net.runelite.api.gameval.ItemID;
import net.runelite.client.util.Text;

import java.util.Locale;

/**
 * Combat gear switch and offensive-prayer styles used in Tombs of Amascut.
 */
public enum ToaCombatStyle
{
    MELEE,
    RANGED,
    MAGIC,
    CORE_SPEC;

    /**
     * Classifies an equipped weapon by ID or display name into MELEE, RANGED, or MAGIC
     * so style-aware offensive prayers stay aligned with whatever the player is holding.
     */
    public static ToaCombatStyle classifyEquippedWeapon(int itemId, String itemName)
    {
        if (itemId == ItemID.TUMEKENS_SHADOW
                || itemId == ItemID.SANGUINESTI_STAFF
                || itemId == ItemID.SANGUINESTI_STAFF_OR
                || itemId == ItemID.TOXIC_TOTS_CHARGED
                || itemId == ItemID.TOTS_CHARGED
                || itemId == ItemID.TOTS_I_CHARGED
                || itemId == ItemID.WARPED_SCEPTRE)
        {
            return MAGIC;
        }

        if (itemId == ItemID.BOW_OF_FAERDHINEN
                || itemId == ItemID.BOW_OF_FAERDHINEN_INFINITE
                || itemId == ItemID.BOW_OF_FAERDHINEN_INFINITE_ITHELL
                || itemId == ItemID.BOW_OF_FAERDHINEN_INFINITE_IORWERTH
                || itemId == ItemID.BOW_OF_FAERDHINEN_INFINITE_TRAHAEARN
                || itemId == ItemID.BOW_OF_FAERDHINEN_INFINITE_CADARN
                || itemId == ItemID.BOW_OF_FAERDHINEN_INFINITE_CRWYS
                || itemId == ItemID.BOW_OF_FAERDHINEN_INFINITE_MEILYR
                || itemId == ItemID.BOW_OF_FAERDHINEN_INFINITE_AMLODD
                || itemId == ItemID.TOXIC_BLOWPIPE
                || itemId == ItemID.TOXIC_BLOWPIPE_LOADED
                || itemId == ItemID.TWISTED_BOW)
        {
            return RANGED;
        }

        if (itemId == ItemID.OSMUMTENS_FANG
                || itemId == ItemID.OSMUMTENS_FANG_ORNAMENT
                || itemId == ItemID.KERIS_PARTISAN
                || itemId == ItemID.KERIS_PARTISAN_BREACH
                || itemId == ItemID.KERIS_PARTISAN_CORRUPTION
                || itemId == ItemID.KERIS_PARTISAN_SUN
                || itemId == ItemID.KERIS_PARTISAN_AMASCUT
                || itemId == ItemID.DRAGON_DAGGER
                || itemId == ItemID.DRAGON_DAGGER_P
                || itemId == ItemID.DRAGON_DAGGER_P_
                || itemId == ItemID.DRAGON_DAGGER_P__
                || itemId == ItemID.BGS)
        {
            return MELEE;
        }

        if (itemName != null && !itemName.isEmpty())
        {
            String lower = Text.removeTags(itemName).toLowerCase(Locale.ROOT);
            if (lower.contains("shadow")
                    || lower.contains("sanguinesti")
                    || lower.contains("trident")
                    || lower.contains("sceptre")
                    || lower.contains("wand")
                    || lower.contains("staff")
                    || lower.contains("ayak"))
            {
                return MAGIC;
            }
            if (lower.contains("bow")
                    || lower.contains("blowpipe")
                    || lower.contains("crossbow")
                    || lower.contains("atlatl")
                    || lower.contains("chinchompa")
                    || lower.contains("ballista"))
            {
                return RANGED;
            }
            if (lower.contains("fang")
                    || lower.contains("keris")
                    || lower.contains("dagger")
                    || lower.contains("godsword")
                    || lower.contains("rapier")
                    || lower.contains("blade")
                    || lower.contains("mace")
                    || lower.contains("tentacle")
                    || lower.contains("whip")
                    || lower.contains("halberd")
                    || lower.contains("claws")
                    || lower.contains("voidwaker")
                    || lower.contains("scythe")
                    || lower.contains("maul")
                    || lower.contains("hasta")
                    || lower.contains("pickaxe")
                    || lower.contains("sword"))
            {
                return MELEE;
            }
        }

        return null;
    }

    /**
     * Maps {@link CORE_SPEC} down to {@link MELEE} for offensive prayers.
     */
    public ToaCombatStyle toPrayerStyle()
    {
        return this == CORE_SPEC ? MELEE : this;
    }
}
