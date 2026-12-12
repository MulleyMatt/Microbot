package net.runelite.client.plugins.microbot.fortiscolosseum;

import net.runelite.api.Prayer;
import net.runelite.api.gameval.AnimationID;
import net.runelite.api.gameval.NpcID;
import net.runelite.api.gameval.SpotanimID;
import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

public class FortisPrayerEngineTest
{
    @Test
    public void testSteadyMobClocksAndJavelinArtilleryReset()
    {
        FortisPrayerEngine engine = new FortisPrayerEngine();
        FortisPrayerEngine.MobSnapshot javelin = new FortisPrayerEngine.MobSnapshot(
                10,
                NpcID.COLOSSEUM_JAVELIN_COLOSSUS,
                8,
                true,
                false,
                false,
                Collections.emptyList()
        );

        // Unclocked on tick 10 -> guessed Missiles for tick 11
        FortisPrayerEngine.Decision d1 = engine.evaluate(10, false, null, false, Collections.singletonList(javelin));
        assertEquals(Prayer.PROTECT_FROM_MISSILES, d1.getPrayer());
        assertTrue(d1.getAnswering().isGuessed());

        // Javelin uses artillery at tick 10 -> consumes 5-tick clock so next attack is tick 15
        engine.queueAnimation(10, NpcID.COLOSSEUM_JAVELIN_COLOSSUS, AnimationID.NPC_COLOSSI_JAVELIN_01_ARTILLERY_ATTACK);
        FortisPrayerEngine.Decision d2 = engine.evaluate(11, false, Prayer.PROTECT_FROM_MISSILES, false, Collections.singletonList(javelin));
        assertEquals(null, d2.getPrayer());
        assertNotNull(d2.getUpcoming());
        assertEquals(16, d2.getUpcoming().getDueTick());
    }

    @Test
    public void testMinotaurOneTickCheckDelay()
    {
        FortisPrayerEngine engine = new FortisPrayerEngine();
        FortisPrayerEngine.MobSnapshot minotaur = new FortisPrayerEngine.MobSnapshot(
                20,
                NpcID.COLOSSEUM_MINOTAUR,
                1,
                true,
                false,
                false,
                Collections.emptyList()
        );

        // Minotaur swings on tick 50 -> check occurs on tick 51 (nextTick = 51)
        engine.queueAnimation(20, NpcID.COLOSSEUM_MINOTAUR, AnimationID.NPC_MINOTAUR_BOSS_ATTACK_MELEE);
        FortisPrayerEngine.Decision d50 = engine.evaluate(50, false, null, false, Collections.singletonList(minotaur));
        assertEquals(Prayer.PROTECT_FROM_MELEE, d50.getPrayer());
        assertFalse(d50.getAnswering().isGuessed());
        assertEquals(51, d50.getAnswering().getDueTick());

        // On tick 51, next scheduled hit is 50 + 5 + 1 = 56
        FortisPrayerEngine.Decision d51 = engine.evaluate(51, false, Prayer.PROTECT_FROM_MELEE, false, Collections.singletonList(minotaur));
        assertEquals(null, d51.getPrayer());
        assertNotNull(d51.getUpcoming());
        assertEquals(56, d51.getUpcoming().getDueTick());
    }

    @Test
    public void testManticoreOrbExtractionAndMantimayhem3Shuffle()
    {
        List<FortisPrayerEngine.OrbSpotAnim> meleeFirstHeights = Arrays.asList(
                new FortisPrayerEngine.OrbSpotAnim(SpotanimID.VFX_MANTICORE_01_PROJECTILE_MELEE_01, 100, 10),
                new FortisPrayerEngine.OrbSpotAnim(SpotanimID.VFX_MANTICORE_01_PROJECTILE_RANGED_01, 200, 10),
                new FortisPrayerEngine.OrbSpotAnim(SpotanimID.VFX_MANTICORE_01_PROJECTILE_MAGIC_01, 300, 10)
        );

        // Without Mantimayhem III, melee-first height ordering reverses to Magic -> Ranged -> Melee
        List<Prayer> normalOrder = FortisPrayerEngine.extractOrbOrder(meleeFirstHeights, false);
        assertEquals(Arrays.asList(
                Prayer.PROTECT_FROM_MAGIC,
                Prayer.PROTECT_FROM_MISSILES,
                Prayer.PROTECT_FROM_MELEE
        ), normalOrder);

        // With Mantimayhem III, melee-first ordering is preserved
        List<Prayer> shuffledOrder = FortisPrayerEngine.extractOrbOrder(meleeFirstHeights, true);
        assertEquals(Arrays.asList(
                Prayer.PROTECT_FROM_MELEE,
                Prayer.PROTECT_FROM_MISSILES,
                Prayer.PROTECT_FROM_MAGIC
        ), shuffledOrder);

        FortisPrayerEngine engine = new FortisPrayerEngine();
        FortisPrayerEngine.MobSnapshot manti = new FortisPrayerEngine.MobSnapshot(
                30,
                NpcID.COLOSSEUM_MANTICORE,
                7,
                true,
                false,
                false,
                meleeFirstHeights
        );

        // While charged with LOS, hold Orb 1 (Magic)
        FortisPrayerEngine.Decision hold = engine.evaluate(70, false, null, false, Collections.singletonList(manti));
        assertEquals(Prayer.PROTECT_FROM_MAGIC, hold.getPrayer());

        // On triple throw animation at tick 71, Orb 2 (Missiles) is due tick 72 and Orb 3 (Melee) at tick 73
        engine.queueAnimation(30, NpcID.COLOSSEUM_MANTICORE, AnimationID.NPC_MANTICORE_01_TRIPLE_THROW);
        FortisPrayerEngine.Decision orb2 = engine.evaluate(71, false, Prayer.PROTECT_FROM_MAGIC, false, Collections.singletonList(manti));
        assertEquals(Prayer.PROTECT_FROM_MISSILES, orb2.getPrayer());
        assertFalse(orb2.getAnswering().isGuessed());

        FortisPrayerEngine.Decision orb3 = engine.evaluate(72, false, Prayer.PROTECT_FROM_MISSILES, false, Collections.singletonList(manti));
        assertEquals(Prayer.PROTECT_FROM_MELEE, orb3.getPrayer());
        assertFalse(orb3.getAnswering().isGuessed());
    }

    @Test
    public void testConflictResolutionConfirmedBeatsGuessedAndMaxHitWins()
    {
        List<FortisPrayerEngine.ScheduledThreat> threats = Arrays.asList(
                new FortisPrayerEngine.ScheduledThreat("Unclocked Shocker", Prayer.PROTECT_FROM_MAGIC, 25, 56, true),
                new FortisPrayerEngine.ScheduledThreat("Manticore", Prayer.PROTECT_FROM_MISSILES, 25, 36, false)
        );
        FortisPrayerEngine.Decision d = FortisPrayerEngine.decide(threats, 25, Prayer.PROTECT_FROM_MAGIC);
        assertEquals(Prayer.PROTECT_FROM_MISSILES, d.getPrayer());
        assertTrue(d.isConflict());

        // Equal certainty: Shockwave (56) beats Javelin (48)
        List<FortisPrayerEngine.ScheduledThreat> bothConfirmed = Arrays.asList(
                new FortisPrayerEngine.ScheduledThreat("Javelin", Prayer.PROTECT_FROM_MISSILES, 26, 48, false),
                new FortisPrayerEngine.ScheduledThreat("Shockwave", Prayer.PROTECT_FROM_MAGIC, 26, 56, false)
        );
        FortisPrayerEngine.Decision d2 = FortisPrayerEngine.decide(bothConfirmed, 26, Prayer.PROTECT_FROM_MISSILES);
        assertEquals(Prayer.PROTECT_FROM_MAGIC, d2.getPrayer());
        assertTrue(d2.isConflict());
    }
}
