package net.runelite.client.plugins.microbot.wgs;

import net.runelite.api.HeadIcon;

import java.util.EnumSet;
import java.util.Set;

/**
 * NPC overhead prayer decoders for WGS Boss Helper.
 * Generic drawing methods live in {@link net.runelite.client.plugins.microbot.helpercommon.HelperOverlayUtils}.
 */
public final class WgsOverlayUtils
{
    private WgsOverlayUtils()
    {
    }

    /**
     * Decodes an NPC's sparse {@code overheadSpriteIds} array into the basic combat protection styles
     * ({@link HeadIcon#MELEE}, {@link HeadIcon#RANGED}, {@link HeadIcon#MAGIC}), expanding combined icons.
     */
    public static Set<HeadIcon> extractProtectedStyles(short[] overheadSpriteIds)
    {
        Set<HeadIcon> styles = EnumSet.noneOf(HeadIcon.class);
        if (overheadSpriteIds == null)
        {
            return styles;
        }

        HeadIcon[] allIcons = HeadIcon.values();
        for (short spriteId : overheadSpriteIds)
        {
            if (spriteId < 0 || spriteId >= allIcons.length)
            {
                continue;
            }
            HeadIcon icon = allIcons[spriteId];
            switch (icon)
            {
                case MELEE:
                case DEFLECT_MELEE:
                    styles.add(HeadIcon.MELEE);
                    break;
                case RANGED:
                case DEFLECT_RANGE:
                    styles.add(HeadIcon.RANGED);
                    break;
                case MAGIC:
                case DEFLECT_MAGE:
                    styles.add(HeadIcon.MAGIC);
                    break;
                case RANGE_MAGE:
                    styles.add(HeadIcon.RANGED);
                    styles.add(HeadIcon.MAGIC);
                    break;
                case RANGE_MELEE:
                    styles.add(HeadIcon.RANGED);
                    styles.add(HeadIcon.MELEE);
                    break;
                case MAGE_MELEE:
                    styles.add(HeadIcon.MAGIC);
                    styles.add(HeadIcon.MELEE);
                    break;
                case RANGE_MAGE_MELEE:
                    styles.add(HeadIcon.RANGED);
                    styles.add(HeadIcon.MAGIC);
                    styles.add(HeadIcon.MELEE);
                    break;
                default:
                    break;
            }
        }
        return styles;
    }

    /**
     * Recommends which combat style(s) the player should attack with based on the boss's overhead prayers.
     */
    public static String recommendPlayerAttackStyle(Set<HeadIcon> protectedStyles, WgsBossStage stage)
    {
        if (stage == WgsBossStage.SUROK_MAGIS)
        {
            return "Standard Spellbook Magic";
        }
        if (protectedStyles == null || protectedStyles.isEmpty())
        {
            if (stage == WgsBossStage.BALANCE_ELEMENTAL)
            {
                return "Any (Crush / Heavy Ranged / Magic)";
            }
            if (stage == WgsBossStage.TORMENTED_DEMONS)
            {
                return "Demonbane / Abyssal / Water Spell";
            }
            return "Any Style";
        }

        boolean meleePray = protectedStyles.contains(HeadIcon.MELEE);
        boolean rangePray = protectedStyles.contains(HeadIcon.RANGED);
        boolean magicPray = protectedStyles.contains(HeadIcon.MAGIC);

        if (meleePray && rangePray && magicPray)
        {
            return "ALL PRAYED (Wait for switch)";
        }

        if (stage == WgsBossStage.BALANCE_ELEMENTAL)
        {
            StringBuilder sb = new StringBuilder();
            if (!meleePray)
            {
                sb.append("CRUSH");
            }
            if (!rangePray)
            {
                if (sb.length() > 0)
                {
                    sb.append(" / ");
                }
                sb.append("HEAVY RANGED");
            }
            if (!magicPray)
            {
                if (sb.length() > 0)
                {
                    sb.append(" / ");
                }
                sb.append("MAGIC");
            }
            return "HIT WITH: " + sb;
        }

        if (stage == WgsBossStage.TORMENTED_DEMONS)
        {
            StringBuilder sb = new StringBuilder();
            if (!meleePray)
            {
                sb.append("MELEE (Demonbane/Crush)");
            }
            if (!rangePray)
            {
                if (sb.length() > 0)
                {
                    sb.append(" / ");
                }
                sb.append("RANGED");
            }
            if (!magicPray)
            {
                if (sb.length() > 0)
                {
                    sb.append(" / ");
                }
                sb.append("WATER SPELLS");
            }
            return "USE: " + sb;
        }

        return "Any Unprayed Style";
    }
}
