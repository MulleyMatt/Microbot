package net.runelite.client.plugins.microbot.vardorvis;

import net.runelite.api.Prayer;
import net.runelite.api.SpriteID;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.NpcID;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.microbot.util.magic.Rs2Spellbook;
import net.runelite.client.plugins.microbot.util.magic.thralls.Rs2Thrall;
import net.runelite.client.plugins.microbot.util.magic.thralls.ThrallType;
import net.runelite.client.plugins.microbot.util.prayer.Rs2PrayerEnum;
import net.runelite.client.plugins.microbot.vardorvis.overlays.VardorvisPrayerHelperOverlay;
import net.runelite.client.plugins.microbot.vardorvis.overlays.VardorvisWidgetOverlay;
import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class VardorvisPluginTest
{
    @Test
    public void testPluginDescriptorIncludesUserTag()
    {
        PluginDescriptor descriptor = VardorvisPlugin.class.getAnnotation(PluginDescriptor.class);
        assertNotNull(descriptor);
        assertTrue(Arrays.asList(descriptor.tags()).contains("user"));
    }

    @Test
    public void testVariantDetectionHpEstimationAndEnrageThreshold()
    {
        assertEquals(VardorvisVariant.QUEST, VardorvisVariant.fromNpcId(NpcID.VARDORVIS_QUEST));
        assertEquals(VardorvisVariant.QUEST, VardorvisVariant.fromNpcId(NpcID.VARDORVIS_BASE_QUEST));
        assertEquals(VardorvisVariant.QUEST, VardorvisVariant.fromNpcId(NpcID.VARDORVIS_CUTSCENE));
        assertEquals(VardorvisVariant.NORMAL, VardorvisVariant.fromNpcId(NpcID.VARDORVIS));
        assertEquals(VardorvisVariant.NORMAL, VardorvisVariant.fromNpcId(NpcID.VARDORVIS_BASE_POSTQUEST));

        assertEquals(500, VardorvisVariant.QUEST.getMaxHp());
        assertEquals(165, VardorvisVariant.QUEST.getEnrageHpThreshold());
        assertEquals(5, VardorvisVariant.QUEST.getStrangleTicks());

        assertEquals(700, VardorvisVariant.NORMAL.getMaxHp());
        assertEquals(1400, VardorvisVariant.AWAKENED.getMaxHp());
        assertEquals(3, VardorvisVariant.AWAKENED.getStrangleTicks());

        assertEquals(-1, VardorvisVariant.QUEST.estimateHp(-1, 30));
        assertEquals(-1, VardorvisVariant.QUEST.estimateHp(10, 0));
        assertEquals(250, VardorvisVariant.QUEST.estimateHp(15, 30));

        assertFalse(VardorvisVariant.QUEST.isEnraged(0.0));
        assertFalse(VardorvisVariant.QUEST.isEnraged(0.35));
        assertTrue(VardorvisVariant.QUEST.isEnraged(0.333));
        assertTrue(VardorvisVariant.NORMAL.isEnraged(0.20));
    }

    @Test
    public void testResolveRequiredOverheadPrayerAndStaggeredAwakenedPairs()
    {
        assertNull(VardorvisPlugin.resolveRequiredOverheadPrayer(false, Collections.emptyList(), null));

        // Default fight overhead is Protect from Melee
        assertEquals(
                Prayer.PROTECT_FROM_MELEE,
                VardorvisPlugin.resolveRequiredOverheadPrayer(true, Collections.emptyList(), null)
        );

        // Chat telegraph fallback before projectile arrives
        assertEquals(
                Prayer.PROTECT_FROM_MISSILES,
                VardorvisPlugin.resolveRequiredOverheadPrayer(true, Collections.emptyList(), Prayer.PROTECT_FROM_MISSILES)
        );

        // Single Ranged Head Gaze projectile
        assertEquals(
                Prayer.PROTECT_FROM_MISSILES,
                VardorvisPlugin.resolveRequiredOverheadPrayer(
                        true,
                        Collections.singletonList(new VardorvisPlugin.IncomingPrayerThreat(Prayer.PROTECT_FROM_MISSILES, 45)),
                        null
                )
        );

        // Awakened staggered pair: Magic lands sooner (20 cycles) than Ranged (50 cycles)
        assertEquals(
                Prayer.PROTECT_FROM_MAGIC,
                VardorvisPlugin.resolveRequiredOverheadPrayer(
                        true,
                        Arrays.asList(
                                new VardorvisPlugin.IncomingPrayerThreat(Prayer.PROTECT_FROM_MISSILES, 50),
                                new VardorvisPlugin.IncomingPrayerThreat(Prayer.PROTECT_FROM_MAGIC, 20)
                        ),
                        null
                )
        );

        // Once Magic has expired (0 cycles), Ranged becomes priority
        assertEquals(
                Prayer.PROTECT_FROM_MISSILES,
                VardorvisPlugin.resolveRequiredOverheadPrayer(
                        true,
                        Arrays.asList(
                                new VardorvisPlugin.IncomingPrayerThreat(Prayer.PROTECT_FROM_MISSILES, 30),
                                new VardorvisPlugin.IncomingPrayerThreat(Prayer.PROTECT_FROM_MAGIC, 0)
                        ),
                        null
                )
        );
    }

    @Test
    public void testPrayerEnumSpriteAndWidgetMappings()
    {
        assertEquals(Rs2PrayerEnum.PROTECT_MELEE, VardorvisPlugin.toRs2PrayerEnum(Prayer.PROTECT_FROM_MELEE));
        assertEquals(Rs2PrayerEnum.PROTECT_RANGE, VardorvisPlugin.toRs2PrayerEnum(Prayer.PROTECT_FROM_MISSILES));
        assertEquals(Rs2PrayerEnum.PROTECT_MAGIC, VardorvisPlugin.toRs2PrayerEnum(Prayer.PROTECT_FROM_MAGIC));
        assertNull(VardorvisPlugin.toRs2PrayerEnum(Prayer.SMITE));

        assertEquals(SpriteID.PRAYER_PROTECT_FROM_MELEE, VardorvisPrayerHelperOverlay.prayerToSpriteId(Prayer.PROTECT_FROM_MELEE));
        assertEquals(SpriteID.PRAYER_PROTECT_FROM_MISSILES, VardorvisPrayerHelperOverlay.prayerToSpriteId(Prayer.PROTECT_FROM_MISSILES));
        assertEquals(SpriteID.PRAYER_PROTECT_FROM_MAGIC, VardorvisPrayerHelperOverlay.prayerToSpriteId(Prayer.PROTECT_FROM_MAGIC));

        assertEquals(InterfaceID.Prayerbook.PRAYER13, VardorvisWidgetOverlay.prayerToComponentId(Prayer.PROTECT_FROM_MAGIC));
        assertEquals(InterfaceID.Prayerbook.PRAYER14, VardorvisWidgetOverlay.prayerToComponentId(Prayer.PROTECT_FROM_MISSILES));
        assertEquals(InterfaceID.Prayerbook.PRAYER15, VardorvisWidgetOverlay.prayerToComponentId(Prayer.PROTECT_FROM_MELEE));
    }

    @Test
    public void testThrallEligibilityAndResolution()
    {
        int arceuus = Rs2Spellbook.ARCEUUS.getValue();

        assertTrue(VardorvisPlugin.shouldAttemptThrallCast(true, false, false, false, arceuus, true, 10, 5));
        assertFalse(VardorvisPlugin.shouldAttemptThrallCast(false, false, false, false, arceuus, true, 10, 5));
        assertFalse(VardorvisPlugin.shouldAttemptThrallCast(true, true, false, false, arceuus, true, 10, 5));
        assertFalse(VardorvisPlugin.shouldAttemptThrallCast(true, false, true, false, arceuus, true, 10, 5));
        assertFalse(VardorvisPlugin.shouldAttemptThrallCast(true, false, false, true, arceuus, true, 10, 5));
        assertFalse(VardorvisPlugin.shouldAttemptThrallCast(true, false, false, false, 0, true, 10, 5));
        assertFalse(VardorvisPlugin.shouldAttemptThrallCast(true, false, false, false, arceuus, false, 10, 5));
        assertFalse(VardorvisPlugin.shouldAttemptThrallCast(true, false, false, false, arceuus, true, 10, 8));

        assertEquals(Rs2Thrall.GREATER_SKELETON, VardorvisPlugin.resolveBestThrall(ThrallType.RANGED, 99, 50, t -> true));
        assertEquals(Rs2Thrall.SUPERIOR_SKELETON, VardorvisPlugin.resolveBestThrall(ThrallType.RANGED, 70, 50, t -> true));
        assertEquals(Rs2Thrall.LESSER_SKELETON, VardorvisPlugin.resolveBestThrall(ThrallType.RANGED, 99, 2, t -> true));
        assertNull(VardorvisPlugin.resolveBestThrall(ThrallType.RANGED, 99, 1, t -> true));

        assertEquals(
                InterfaceID.MagicSpellbook.RESURRECT_GREATER_SKELETON,
                VardorvisPlugin.thrallToComponentId(Rs2Thrall.GREATER_SKELETON)
        );
    }
}
