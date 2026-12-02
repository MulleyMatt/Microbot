package net.runelite.client.plugins.microbot.tormenteddemons;

import net.runelite.api.HeadIcon;

import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;

/**
 * Overhead prayer decoding and GP formatting helpers for Tormented Demons Helper.
 * Generic drawing methods live in {@link net.runelite.client.plugins.microbot.helpercommon.HelperOverlayUtils}.
 */
public final class TormentedDemonOverlayUtils
{
    private TormentedDemonOverlayUtils()
    {
    }

    /**
     * Decodes an NPC's sparse {@code overheadSpriteIds} array into combat protection styles.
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

    public static String formatGp(long gp)
    {
        long abs = Math.abs(gp);
        String sign = gp < 0 ? "-" : "";
        if (abs >= 1_000_000L)
        {
            return String.format(Locale.US, "%s%.1fM", sign, abs / 1_000_000.0);
        }
        if (abs >= 1_000L)
        {
            return String.format(Locale.US, "%s%dK", sign, Math.round(abs / 1_000.0));
        }
        return gp + " gp";
    }

    public static long computeRatePerHour(long value, long elapsedMs)
    {
        if (value <= 0 || elapsedMs <= 0)
        {
            return 0;
        }
        double hours = Math.max(1_000L, elapsedMs) / 3_600_000.0;
        return Math.round(value / hours);
    }
}
