package net.runelite.client.plugins.microbot.dukesucellus;

import net.runelite.api.Menu;
import net.runelite.api.MenuAction;
import net.runelite.api.MenuEntry;
import net.runelite.api.Prayer;
import net.runelite.api.gameval.AnimationID;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.NpcID;
import net.runelite.api.gameval.SpotanimID;
import net.runelite.client.plugins.microbot.util.magic.Rs2Spellbook;
import net.runelite.client.plugins.microbot.util.magic.thralls.Rs2Thrall;
import net.runelite.client.plugins.microbot.util.magic.thralls.ThrallType;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class DukeSucellusPluginTest
{
    @Test
    public void testVariantResolutionHpAndMechanics()
    {
        assertEquals(DukeSucellusVariant.QUEST, DukeSucellusVariant.fromNpcId(NpcID.DUKE_SUCELLUS_ASLEEP_QUEST));
        assertEquals(DukeSucellusVariant.QUEST, DukeSucellusVariant.fromNpcId(NpcID.DUKE_SUCELLUS_AWAKE_QUEST));
        assertEquals(DukeSucellusVariant.NORMAL, DukeSucellusVariant.fromNpcId(NpcID.DUKE_SUCELLUS_AWAKE));

        assertEquals(330, DukeSucellusVariant.QUEST.getMaxHp());
        assertEquals(6, DukeSucellusVariant.QUEST.getAttackSpeedTicks(false));
        assertEquals(5, DukeSucellusVariant.QUEST.getAttackSpeedTicks(true));
        assertEquals(2, DukeSucellusVariant.QUEST.getPoisonsToWake());

        assertEquals(485, DukeSucellusVariant.NORMAL.getMaxHp());
        assertEquals(5, DukeSucellusVariant.NORMAL.getAttackSpeedTicks(false));
        assertEquals(4, DukeSucellusVariant.NORMAL.getAttackSpeedTicks(true));
        assertEquals(1, DukeSucellusVariant.NORMAL.getGasFlareCount(0.60));
        assertEquals(2, DukeSucellusVariant.NORMAL.getGasFlareCount(0.50));

        assertEquals(1697, DukeSucellusVariant.AWAKENED.getMaxHp());
        assertEquals(3, DukeSucellusVariant.AWAKENED.getPoisonsToWake());
        assertEquals(4, DukeSucellusVariant.AWAKENED.getGasFlareCount(0.76));
        assertEquals(1, DukeSucellusVariant.AWAKENED.getGasFlareCount(0.80));
        assertTrue(DukeSucellusVariant.AWAKENED.isEnraged(0.25));
        assertFalse(DukeSucellusVariant.AWAKENED.isEnraged(0.30));
        assertEquals(849, DukeSucellusVariant.AWAKENED.estimateHp(50, 100));
    }

    @Test
    public void testPrepSkillYieldsAndStepProgression()
    {
        assertEquals(4, DukeSucellusPhase.powderPerMushroom(62));
        assertEquals(5, DukeSucellusPhase.powderPerMushroom(70));
        assertEquals(6, DukeSucellusPhase.powderPerMushroom(80));
        assertEquals(3, DukeSucellusPhase.mushroomsNeededForPowder(12, 70));
        assertEquals(2, DukeSucellusPhase.mushroomsNeededForPowder(12, 80));

        assertEquals(3, DukeSucellusPhase.saltPerHarvest(69));
        assertEquals(4, DukeSucellusPhase.saltPerHarvest(70));
        assertEquals(5, DukeSucellusPhase.saltPerHarvest(75));
        assertEquals(6, DukeSucellusPhase.saltPerHarvest(80));

        // 1. Missing tools -> Grab tools
        assertEquals(DukeSucellusPhase.PrepStep.GRAB_TOOLS,
                DukeSucellusPhase.resolvePrepStep(2, 0, 0, 0, 0, 0, 0, 0, 0, 0, false, false, 80));
        // 2. Has tools -> Pick Arder -> Pick Musca -> Mine Salt -> Grind -> Fill -> Wait -> Collect -> Feed -> Ready
        assertEquals(DukeSucellusPhase.PrepStep.PICK_ARDER,
                DukeSucellusPhase.resolvePrepStep(2, 0, 0, 0, 0, 0, 0, 0, 0, 0, true, true, 80));
        assertEquals(DukeSucellusPhase.PrepStep.PICK_MUSCA,
                DukeSucellusPhase.resolvePrepStep(2, 0, 0, 0, 0, 2, 0, 0, 0, 0, true, true, 80));
        assertEquals(DukeSucellusPhase.PrepStep.MINE_SALT,
                DukeSucellusPhase.resolvePrepStep(2, 0, 0, 0, 0, 2, 0, 2, 0, 6, true, true, 80));
        assertEquals(DukeSucellusPhase.PrepStep.GRIND_MUSHROOMS,
                DukeSucellusPhase.resolvePrepStep(2, 0, 0, 0, 0, 2, 0, 2, 0, 12, true, true, 80));
        assertEquals(DukeSucellusPhase.PrepStep.FILL_VATS,
                DukeSucellusPhase.resolvePrepStep(2, 0, 0, 0, 0, 0, 12, 0, 12, 12, true, true, 80));
        assertEquals(DukeSucellusPhase.PrepStep.WAIT_FERMENT,
                DukeSucellusPhase.resolvePrepStep(2, 0, 0, 0, 2, 0, 0, 0, 0, 0, true, true, 80));
        assertEquals(DukeSucellusPhase.PrepStep.COLLECT_POISON,
                DukeSucellusPhase.resolvePrepStep(2, 0, 0, 2, 0, 0, 0, 0, 0, 0, true, true, 80));
        assertEquals(DukeSucellusPhase.PrepStep.FEED_DUKE,
                DukeSucellusPhase.resolvePrepStep(2, 0, 2, 0, 0, 0, 0, 0, 0, 0, true, true, 80));
        assertEquals(DukeSucellusPhase.PrepStep.READY,
                DukeSucellusPhase.resolvePrepStep(2, 2, 0, 0, 0, 0, 0, 0, 0, 0, true, true, 80));
    }

    @Test
    public void testOverheadPrayerResolutionAndAntiDoubleToggle()
    {
        assertNull(DukeSucellusPlugin.resolveRequiredOverheadPrayer(false, true, true, true));
        assertEquals(Prayer.PROTECT_FROM_MELEE,
                DukeSucellusPlugin.resolveRequiredOverheadPrayer(true, false, false, true));
        assertEquals(Prayer.PROTECT_FROM_MAGIC,
                DukeSucellusPlugin.resolveRequiredOverheadPrayer(true, false, false, false));
        assertEquals(Prayer.PROTECT_FROM_MAGIC,
                DukeSucellusPlugin.resolveRequiredOverheadPrayer(true, true, false, true));
        assertEquals(Prayer.PROTECT_FROM_MAGIC,
                DukeSucellusPlugin.resolveRequiredOverheadPrayer(true, false, true, true));

        assertTrue(DukeSucellusPlugin.shouldToggleOverhead(Prayer.PROTECT_FROM_MELEE, null, 70, 50));
        assertFalse(DukeSucellusPlugin.shouldToggleOverhead(Prayer.PROTECT_FROM_MELEE, Prayer.PROTECT_FROM_MELEE, 70, 50));
        assertFalse(DukeSucellusPlugin.shouldToggleOverhead(Prayer.PROTECT_FROM_MAGIC, Prayer.PROTECT_FROM_MELEE, 36, 50));
        assertFalse(DukeSucellusPlugin.shouldToggleOverhead(Prayer.PROTECT_FROM_MAGIC, Prayer.PROTECT_FROM_MELEE, 70, 0));
    }

    @Test
    public void testThrallCastingAndComponentMapping()
    {
        int arceuus = Rs2Spellbook.ARCEUUS.getValue();
        assertTrue(DukeSucellusPlugin.shouldAttemptThrallCast(true, false, false, arceuus, true, 10, 0));
        assertFalse(DukeSucellusPlugin.shouldAttemptThrallCast(false, false, false, arceuus, true, 10, 0));
        assertFalse(DukeSucellusPlugin.shouldAttemptThrallCast(true, false, true, arceuus, true, 10, 0));
        assertFalse(DukeSucellusPlugin.shouldAttemptThrallCast(true, false, false, arceuus, false, 10, 0));
        assertFalse(DukeSucellusPlugin.shouldAttemptThrallCast(true, false, false, arceuus, true, 12, 10));

        assertEquals(Rs2Thrall.GREATER_SKELETON,
                DukeSucellusPlugin.resolveBestThrall(ThrallType.RANGED, 76, 20, t -> true));
        assertEquals(Rs2Thrall.SUPERIOR_SKELETON,
                DukeSucellusPlugin.resolveBestThrall(ThrallType.RANGED, 60, 20, t -> true));
        assertEquals(InterfaceID.MagicSpellbook.RESURRECT_GREATER_SKELETON,
                DukeSucellusPlugin.thrallToComponentId(Rs2Thrall.GREATER_SKELETON));
    }

    @Test
    public void testShiftWalkSwapAndVentAnimationHelpers()
    {
        Menu root = mock(Menu.class);
        MenuEntry walkEntry = mock(MenuEntry.class);
        when(walkEntry.getType()).thenReturn(MenuAction.WALK);
        MenuEntry attackDuke = mock(MenuEntry.class);
        when(attackDuke.getType()).thenReturn(MenuAction.NPC_SECOND_OPTION);
        when(attackDuke.getTarget()).thenReturn("<col=ffff00>Duke Sucellus</col> (level-758)");

        MenuEntry[] entries = new MenuEntry[]{walkEntry, attackDuke};
        when(root.getMenuEntries()).thenReturn(entries);

        assertTrue(DukeSucellusPlugin.swapWalkHereOverDuke(root));
        assertSame(walkEntry, entries[1]);
        assertSame(attackDuke, entries[0]);
        verify(root).setMenuEntries(entries);

        assertTrue(DukeSucellusPlugin.isVentNpcActive(AnimationID.SPOTANIM_DUKE_VENT_01_SPAWN_01));
        assertTrue(DukeSucellusPlugin.isVentNpcActive(AnimationID.SPOTANIM_DUKE_VENT_01_IDLE_04));
        assertFalse(DukeSucellusPlugin.isVentNpcActive(AnimationID.SPOTANIM_DUKE_VENT_01_DESPAWN_01));
        assertTrue(DukeSucellusPlugin.isActiveMagicProjectile(SpotanimID.VFX_DUKE_SUCELLUS_ATTACK_MAGIC_PROJECTILE_01));
    }
}
