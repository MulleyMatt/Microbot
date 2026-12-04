package net.runelite.client.plugins.microbot.bloodmoonrises;

import net.runelite.api.Client;
import net.runelite.api.NPC;
import net.runelite.api.Prayer;
import net.runelite.api.events.AnimationChanged;
import net.runelite.api.gameval.AnimationID;
import net.runelite.api.gameval.NpcID;
import net.runelite.api.gameval.ObjectID1;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesEncounter.DrakanComboStep;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesEncounter.WyrdArm;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesEncounter.WyrdCycleStep;
import net.runelite.client.plugins.microbot.helpercommon.HelperOverlayUtils;
import net.runelite.client.plugins.microbot.util.prayer.Rs2PrayerEnum;
import org.junit.Test;

import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class BloodMoonRisesPluginStateTest
{
    @Test
    public void testPluginDescriptorAndConfigDefaults()
    {
        PluginDescriptor descriptor = BloodMoonRisesPlugin.class.getAnnotation(PluginDescriptor.class);
        assertNotNull(descriptor);
        assertTrue(Arrays.asList(descriptor.tags()).contains("user"));

        BloodMoonRisesConfig defaults = new BloodMoonRisesConfig() {};
        assertTrue(defaults.autoSwitchPrayers());
        assertFalse(defaults.autoOffensivePrayer());
        assertTrue(defaults.autoDisablePrayersOnKill());
        assertTrue(defaults.prayerHelperBox());
        assertTrue(defaults.highlightDrakan());
        assertTrue(defaults.highlightWyrd());
        assertTrue(defaults.highlightTheatre());
    }

    @Test
    public void testVerifiedGameValIds()
    {
        assertEquals(16204, BloodMoonRisesIds.NPC_DRAKAN_4);
        assertEquals(16212, BloodMoonRisesIds.NPC_WYRD);
        assertEquals(15987, NpcID.MYQ6_MAIDEN_100);
        assertEquals(15983, BloodMoonRisesIds.NPC_VASILIAS_MELEE);
        assertEquals(38015, ObjectID1.MYQ5_VANSTROM_ORB);

        assertTrue(BloodMoonRisesIds.DRAKAN_BOSS_IDS.contains(NpcID.MYQ6_LOWERNIEL_COMBAT_1));
        assertTrue(BloodMoonRisesIds.DRAKAN_BOSS_IDS.contains(NpcID.MYQ6_LOWERNIEL_COMBAT_2));
        assertTrue(BloodMoonRisesIds.DRAKAN_BOSS_IDS.contains(NpcID.MYQ6_LOWERNIEL_COMBAT_3));
        assertTrue(BloodMoonRisesIds.DRAKAN_BOSS_IDS.contains(NpcID.MYQ6_LOWERNIEL_FINAL_COMBAT));
        assertFalse(BloodMoonRisesIds.DRAKAN_COMBO_LEFT_SPOTANIMS.isEmpty());
        assertFalse(BloodMoonRisesIds.DRAKAN_COMBO_RIGHT_SPOTANIMS.isEmpty());
        assertFalse(BloodMoonRisesIds.DRAKAN_BLOOD_BOLT_SPOTANIMS.isEmpty());
        assertFalse(BloodMoonRisesIds.MAIDEN_ACTIVE_IDS.isEmpty());
        assertFalse(BloodMoonRisesIds.FERAL_VYRE_IDS.isEmpty());
    }

    @Test
    public void testEncounterResolutionPriority()
    {
        assertEquals(BloodMoonRisesEncounter.DRAKAN_FIGHT,
                BloodMoonRisesPlugin.resolveActiveEncounter(true, true, true, true, true, true, true, true, true, true, true));
        assertEquals(BloodMoonRisesEncounter.WYRD_FIGHT,
                BloodMoonRisesPlugin.resolveActiveEncounter(false, true, true, false, false, false, false, false, false, false, false));
        assertEquals(BloodMoonRisesEncounter.THEATRE_GAUNTLET,
                BloodMoonRisesPlugin.resolveActiveEncounter(false, false, true, false, false, false, false, false, false, false, false));
        assertEquals(BloodMoonRisesEncounter.DRAKANS_SIEGE,
                BloodMoonRisesPlugin.resolveActiveEncounter(false, false, false, true, false, false, false, false, false, false, false));
        assertEquals(BloodMoonRisesEncounter.DEFENDING_IVAN,
                BloodMoonRisesPlugin.resolveActiveEncounter(false, false, false, false, true, false, false, false, false, false, false));
        assertEquals(BloodMoonRisesEncounter.DAEYALT_REFINERY,
                BloodMoonRisesPlugin.resolveActiveEncounter(false, false, false, false, false, true, false, false, false, false, false));
        assertEquals(BloodMoonRisesEncounter.SOTFA_FOREST,
                BloodMoonRisesPlugin.resolveActiveEncounter(false, false, false, false, false, false, true, false, false, false, false));
        assertEquals(BloodMoonRisesEncounter.SANGVESTI_PURSUIT,
                BloodMoonRisesPlugin.resolveActiveEncounter(false, false, false, false, false, false, false, true, false, false, false));
        assertEquals(BloodMoonRisesEncounter.CASTLE_DRAKAN_HAZARDS,
                BloodMoonRisesPlugin.resolveActiveEncounter(false, false, false, false, false, false, false, false, true, false, false));
        assertEquals(BloodMoonRisesEncounter.CROMBWICK_MANOR,
                BloodMoonRisesPlugin.resolveActiveEncounter(false, false, false, false, false, false, false, false, false, true, false));
        assertEquals(BloodMoonRisesEncounter.PATERDOMUS_MONKS,
                BloodMoonRisesPlugin.resolveActiveEncounter(false, false, false, false, false, false, false, false, false, false, true));
        assertEquals(BloodMoonRisesEncounter.NONE,
                BloodMoonRisesPlugin.resolveActiveEncounter(false, false, false, false, false, false, false, false, false, false, false));
    }

    @Test
    public void testDrakanComboQueueAndWyrdCycleStateTransitions() throws Exception
    {
        BloodMoonRisesPlugin plugin = new BloodMoonRisesPlugin();
        Client client = mock(Client.class);
        BloodMoonRisesConfig config = new BloodMoonRisesConfig() {};
        injectField(plugin, "client", client);
        injectField(plugin, "config", config);

        // Drakan combo queueing and advancing on jab animation
        plugin.enqueueDrakanComboStep(DrakanComboStep.LEFT);
        plugin.enqueueDrakanComboStep(DrakanComboStep.SPIN_SLAM);
        plugin.enqueueDrakanComboStep(DrakanComboStep.RIGHT);
        assertEquals(Arrays.asList(DrakanComboStep.LEFT, DrakanComboStep.SPIN_SLAM, DrakanComboStep.RIGHT),
                plugin.getDrakanComboQueueSnapshot());

        NPC drakan = mock(NPC.class);
        when(drakan.getId()).thenReturn(NpcID.MYQ6_LOWERNIEL_FINAL_COMBAT);
        when(drakan.getAnimation()).thenReturn(AnimationID.NPC_LOWERNIEL_DRAKAN_COMBO_LEFT_JAB01);
        AnimationChanged jabEvent = new AnimationChanged();
        jabEvent.setActor(drakan);
        plugin.onAnimationChanged(jabEvent);

        assertEquals(Arrays.asList(DrakanComboStep.SPIN_SLAM, DrakanComboStep.RIGHT),
                plugin.getDrakanComboQueueSnapshot());
        assertEquals(DrakanComboStep.LEFT, plugin.getLastDrakanSideStep());

        // Wyrd cycle: Punch Set 1 -> Screech 1 -> Punch Set 2 (Right, Left) -> Screech 2 -> Double Slam
        NPC wyrd = mock(NPC.class);
        when(wyrd.getId()).thenReturn(NpcID.SAFALAAN_WYRD);

        when(wyrd.getAnimation()).thenReturn(AnimationID.NPC_WYRD01_SCREECH01);
        AnimationChanged screech1 = new AnimationChanged();
        screech1.setActor(wyrd);
        plugin.onAnimationChanged(screech1);
        assertEquals(WyrdCycleStep.SCREECH_1, plugin.getWyrdCycleStep());
        assertTrue(plugin.getWyrdScreechTicks() > 0);

        // Simulate screech timer expiring into Punch Set 2
        injectField(plugin, "wyrdScreechTicks", 0);
        injectField(plugin, "wyrdCycleStep", WyrdCycleStep.PUNCH_SET_2);

        when(wyrd.getAnimation()).thenReturn(AnimationID.NPC_WYRD01_PUNCH_RIGHT);
        AnimationChanged p1 = new AnimationChanged();
        p1.setActor(wyrd);
        plugin.onAnimationChanged(p1);

        when(wyrd.getAnimation()).thenReturn(AnimationID.NPC_WYRD01_PUNCH_LEFT);
        AnimationChanged p2 = new AnimationChanged();
        p2.setActor(wyrd);
        plugin.onAnimationChanged(p2);

        List<WyrdArm> arms = plugin.getWyrdRecordedSet2Arms();
        assertEquals(Arrays.asList(WyrdArm.RIGHT, WyrdArm.LEFT), arms);

        when(wyrd.getAnimation()).thenReturn(AnimationID.NPC_WYRD01_SCREECH02);
        AnimationChanged screech2 = new AnimationChanged();
        screech2.setActor(wyrd);
        plugin.onAnimationChanged(screech2);
        assertEquals(WyrdCycleStep.SCREECH_2, plugin.getWyrdCycleStep());

        when(wyrd.getAnimation()).thenReturn(AnimationID.NPC_WYRD01_TANTRUM01);
        AnimationChanged tantrum = new AnimationChanged();
        tantrum.setActor(wyrd);
        plugin.onAnimationChanged(tantrum);
        assertEquals(WyrdCycleStep.DOUBLE_SLAM, plugin.getWyrdCycleStep());
        assertEquals(1, plugin.getWyrdSlamIndex());
    }

    @Test
    public void testPrayerComponentMappings()
    {
        assertEquals(Rs2PrayerEnum.PROTECT_MAGIC, BloodMoonRisesCombatSolver.toRs2PrayerEnum(Prayer.PROTECT_FROM_MAGIC));
        assertEquals(Rs2PrayerEnum.PROTECT_RANGE, BloodMoonRisesCombatSolver.toRs2PrayerEnum(Prayer.PROTECT_FROM_MISSILES));
        assertEquals(Rs2PrayerEnum.PROTECT_MELEE, BloodMoonRisesCombatSolver.toRs2PrayerEnum(Prayer.PROTECT_FROM_MELEE));
        assertTrue(HelperOverlayUtils.prayerToComponentId(Prayer.PROTECT_FROM_MAGIC) > 0);
        assertTrue(HelperOverlayUtils.prayerToComponentId(Prayer.PROTECT_FROM_MISSILES) > 0);
        assertTrue(HelperOverlayUtils.prayerToComponentId(Prayer.PROTECT_FROM_MELEE) > 0);
    }

    private static void injectField(Object target, String fieldName, Object value) throws Exception
    {
        Field f = target.getClass().getDeclaredField(fieldName);
        f.setAccessible(true);
        f.set(target, value);
    }
}
