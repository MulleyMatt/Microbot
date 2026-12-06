package net.runelite.client.plugins.microbot.spindel;

import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.NPC;
import net.runelite.api.Player;
import net.runelite.api.Prayer;
import net.runelite.api.Projectile;
import net.runelite.api.Skill;
import net.runelite.api.SpriteID;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.ProjectileMoved;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.NpcID;
import net.runelite.client.plugins.microbot.spindel.overlays.SpindelPrayerHelperOverlay;
import net.runelite.client.plugins.microbot.spindel.overlays.SpindelPrayerMarkerOverlay;
import net.runelite.client.plugins.microbot.util.prayer.Rs2PrayerEnum;
import org.junit.Test;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class SpindelPluginTest
{
    @Test
    public void testSpindel16AttackRotationCycle()
    {
        SpindelPhase phase = SpindelPhase.RANGED;
        int attacksInPhase = 0;

        // First 7 Ranged attacks keep Spindel in RANGED phase
        for (int i = 1; i <= 7; i++)
        {
            SpindelPlugin.RotationState state = SpindelPlugin.computeNextRotationState(
                    phase,
                    attacksInPhase,
                    SpindelPlugin.ANIM_RANGED
            );
            assertEquals(SpindelPhase.RANGED, state.getPhase());
            assertEquals(i, state.getAttacksInPhase());
            assertFalse(state.isPhaseSwitched());
            phase = state.getPhase();
            attacksInPhase = state.getAttacksInPhase();
        }

        // 8th Ranged attack immediately transitions to MAGIC phase (0 attacks done in Magic)
        SpindelPlugin.RotationState eighthRanged = SpindelPlugin.computeNextRotationState(
                phase,
                attacksInPhase,
                SpindelPlugin.ANIM_RANGED
        );
        assertEquals(SpindelPhase.MAGIC, eighthRanged.getPhase());
        assertEquals(0, eighthRanged.getAttacksInPhase());
        assertTrue(eighthRanged.isPhaseSwitched());
        phase = eighthRanged.getPhase();
        attacksInPhase = eighthRanged.getAttacksInPhase();

        // Next 7 Magic attacks keep Spindel in MAGIC phase
        for (int i = 1; i <= 7; i++)
        {
            SpindelPlugin.RotationState state = SpindelPlugin.computeNextRotationState(
                    phase,
                    attacksInPhase,
                    SpindelPlugin.ANIM_MAGIC
            );
            assertEquals(SpindelPhase.MAGIC, state.getPhase());
            assertEquals(i, state.getAttacksInPhase());
            assertFalse(state.isPhaseSwitched());
            phase = state.getPhase();
            attacksInPhase = state.getAttacksInPhase();
        }

        // 8th Magic attack transitions back to RANGED phase
        SpindelPlugin.RotationState eighthMagic = SpindelPlugin.computeNextRotationState(
                phase,
                attacksInPhase,
                SpindelPlugin.ANIM_MAGIC
        );
        assertEquals(SpindelPhase.RANGED, eighthMagic.getPhase());
        assertEquals(0, eighthMagic.getAttacksInPhase());
        assertTrue(eighthMagic.isPhaseSwitched());
    }

    @Test
    public void testRotationSelfSyncMidKill()
    {
        // If player enters cave mid-kill while tracker defaults to RANGED (0),
        // but Spindel fires a MAGIC attack, tracker immediately syncs to MAGIC (1/8)
        SpindelPlugin.RotationState synced = SpindelPlugin.computeNextRotationState(
                SpindelPhase.RANGED,
                0,
                SpindelPlugin.ANIM_MAGIC
        );
        assertEquals(SpindelPhase.MAGIC, synced.getPhase());
        assertEquals(1, synced.getAttacksInPhase());
        assertTrue(synced.isPhaseSwitched());
    }

    @Test
    public void testNpcAndPrayerMappings()
    {
        assertTrue(SpindelPlugin.isSpindelBossId(NpcID.VENENATIS_SINGLES));
        assertTrue(SpindelPlugin.isSpindelBossId(NpcID.VENENATIS));
        assertFalse(SpindelPlugin.isSpindelBossId(NpcID.SPINDEL_SPIDERLING));

        assertTrue(SpindelPlugin.isSpiderlingId(NpcID.SPINDEL_SPIDERLING));
        assertTrue(SpindelPlugin.isSpiderlingId(NpcID.VENENATIS_SPIDERLING));

        assertEquals(Prayer.PROTECT_FROM_MISSILES, SpindelPhase.RANGED.getDefaultPrayer());
        assertEquals(Prayer.PROTECT_FROM_MAGIC, SpindelPhase.MAGIC.getDefaultPrayer());

        assertEquals(Rs2PrayerEnum.PROTECT_RANGE, SpindelPlugin.toRs2PrayerEnum(Prayer.PROTECT_FROM_MISSILES));
        assertEquals(Rs2PrayerEnum.PROTECT_MAGIC, SpindelPlugin.toRs2PrayerEnum(Prayer.PROTECT_FROM_MAGIC));
        assertEquals(Rs2PrayerEnum.PROTECT_MELEE, SpindelPlugin.toRs2PrayerEnum(Prayer.PROTECT_FROM_MELEE));

        assertEquals(SpriteID.PRAYER_PROTECT_FROM_MISSILES, SpindelPrayerHelperOverlay.prayerToSpriteId(Prayer.PROTECT_FROM_MISSILES));
        assertEquals(SpriteID.PRAYER_PROTECT_FROM_MAGIC, SpindelPrayerHelperOverlay.prayerToSpriteId(Prayer.PROTECT_FROM_MAGIC));

        assertEquals(InterfaceID.Prayerbook.PRAYER14, SpindelPrayerMarkerOverlay.prayerToComponentId(Prayer.PROTECT_FROM_MISSILES));
        assertEquals(InterfaceID.Prayerbook.PRAYER13, SpindelPrayerMarkerOverlay.prayerToComponentId(Prayer.PROTECT_FROM_MAGIC));
    }

    @Test
    public void testAntiPkThreatDetection()
    {
        // Level 100 player in Level 29 Wilderness (Spindel's cave): bracket is 71..126
        assertTrue(SpindelPlugin.isThreatPlayer(
                100, 126, 29, false, false, true, false, SpindelConfig.PkerDetectionMode.COMBAT_BRACKET
        ));
        assertTrue(SpindelPlugin.isThreatPlayer(
                100, 71, 29, false, false, true, false, SpindelConfig.PkerDetectionMode.COMBAT_BRACKET
        ));
        // Level 65 is outside bracket (100 - 29 = 71)
        assertFalse(SpindelPlugin.isThreatPlayer(
                100, 65, 29, false, false, true, false, SpindelConfig.PkerDetectionMode.COMBAT_BRACKET
        ));
        // Friend/Clan member is ignored when ignoreFriendsAndClan is true
        assertFalse(SpindelPlugin.isThreatPlayer(
                100, 105, 29, false, false, true, true, SpindelConfig.PkerDetectionMode.COMBAT_BRACKET
        ));
        // ANY_PLAYER mode triggers even outside combat bracket
        assertTrue(SpindelPlugin.isThreatPlayer(
                126, 3, 29, false, false, true, false, SpindelConfig.PkerDetectionMode.ANY_PLAYER
        ));
    }

    @Test
    public void testWebHazardAndSafeEscapeTiles()
    {
        WorldPoint webCenter = new WorldPoint(1630, 11550, 2);
        Set<WorldPoint> hazardTiles = SpindelPlugin.calculateExpandedWebTiles(
                Collections.emptyList(),
                Collections.singletonList(webCenter)
        );

        // 7x7 expansion around center = 49 tiles
        assertEquals(49, hazardTiles.size());
        assertTrue(hazardTiles.contains(webCenter));
        assertTrue(hazardTiles.contains(new WorldPoint(1633, 11553, 2)));
        assertFalse(hazardTiles.contains(new WorldPoint(1634, 11550, 2)));

        // Player standing on edge of web at (1633, 11550, 2), boss at (1620, 11550, 2)
        WorldPoint playerTile = new WorldPoint(1633, 11550, 2);
        WorldPoint bossSw = new WorldPoint(1620, 11550, 2);
        List<WorldPoint> safeTiles = SpindelPlugin.calculateWebSafeEscapeTiles(
                playerTile,
                hazardTiles,
                bossSw,
                SpindelPlugin.SPINDEL_SIZE
        );

        assertFalse(safeTiles.isEmpty());
        for (WorldPoint safe : safeTiles)
        {
            assertFalse(hazardTiles.contains(safe));
        }
        // Closest tile outside the East edge of the web is (1634, 11550, 2) (1 tile East)
        assertEquals(new WorldPoint(1634, 11550, 2), safeTiles.get(0));
    }

    @Test
    public void testSupplyCalculatorRequirementsAndBatchScaling()
    {
        SpindelConfig defaultConfig = new SpindelConfig()
        {
        };
        List<SpindelSupplyCalculator.SupplyRequirement> reqs = SpindelSupplyCalculator.buildRequirements(defaultConfig);
        assertNotNull(reqs);
        assertFalse(reqs.isEmpty());

        Map<Integer, Integer> requiredMap = new LinkedHashMap<>();
        requiredMap.put(ItemID.MM2_ROYAL_SEED_POD, 1);
        requiredMap.put(ItemID.BLIGHTED_4DOSE2RESTORE, 4);
        requiredMap.put(ItemID.BLIGHTED_MANTARAY, 16);
        requiredMap.put(ItemID.LOOTING_BAG, 1);

        Map<Integer, Integer> ownedMap = new LinkedHashMap<>();
        ownedMap.put(ItemID.MM2_ROYAL_SEED_POD, 0);
        ownedMap.put(ItemID.BLIGHTED_4DOSE2RESTORE, 2);
        ownedMap.put(ItemID.BLIGHTED_MANTARAY, 10);
        ownedMap.put(ItemID.LOOTING_BAG, 1);

        // With batchCount = 3:
        // - Seed pod (non-consumable) needs 1 -> missing 1
        // - Blighted super restore (4 * 3 = 12) - 2 owned = 10 missing
        // - Blighted manta ray (16 * 3 = 48) - 10 owned = 38 missing
        // - Looting bag (1 owned) -> not missing
        Map<Integer, Integer> missing = SpindelSupplyCalculator.calculateMissingQuantities(requiredMap, ownedMap, 3);
        assertEquals(Integer.valueOf(1), missing.get(ItemID.MM2_ROYAL_SEED_POD));
        assertEquals(Integer.valueOf(10), missing.get(ItemID.BLIGHTED_4DOSE2RESTORE));
        assertEquals(Integer.valueOf(38), missing.get(ItemID.BLIGHTED_MANTARAY));
        assertFalse(missing.containsKey(ItemID.LOOTING_BAG));
    }

    @Test
    public void testProjectileSpamDoesNotDoubleToggleOrDoubleCountRotation() throws Exception
    {
        SpindelPlugin plugin = new SpindelPlugin();
        Client client = mock(Client.class);
        SpindelGrandExchangeInterface geInterface = mock(SpindelGrandExchangeInterface.class);
        when(geInterface.isAtGrandExchange()).thenReturn(false);
        when(geInterface.isActive()).thenReturn(false);

        SpindelConfig config = new SpindelConfig()
        {
            @Override
            public boolean autoOffensivePrayer()
            {
                return false;
            }

            @Override
            public boolean soundAlerts()
            {
                return false;
            }

            @Override
            public boolean lowPrayerSoundAlert()
            {
                return false;
            }

            @Override
            public boolean autoSeedPodOnPker()
            {
                return false;
            }
        };

        injectField(plugin, "client", client);
        injectField(plugin, "config", config);
        injectField(plugin, "geInterface", geInterface);

        List<Rs2PrayerEnum> toggles = new ArrayList<>();
        AtomicLong nowMs = new AtomicLong(10_000L);
        plugin.getPrayerDebouncer().setToggleActionForTest(toggles::add);
        plugin.getPrayerDebouncer().setClockForTest(nowMs::get);

        Player local = mock(Player.class);
        when(local.isDead()).thenReturn(false);

        NPC spindel = mock(NPC.class);
        when(spindel.getId()).thenReturn(NpcID.VENENATIS_SINGLES);
        when(spindel.isDead()).thenReturn(false);
        injectField(plugin, "spindelNpc", spindel);

        AtomicInteger serverTick = new AtomicInteger(200);
        AtomicInteger hp = new AtomicInteger(99);
        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
        when(client.getLocalPlayer()).thenReturn(local);
        when(client.getNpcs()).thenReturn(Collections.singletonList(spindel));
        when(client.getTickCount()).thenAnswer(inv -> serverTick.get());
        when(client.getBoostedSkillLevel(Skill.HITPOINTS)).thenAnswer(inv -> hp.get());
        when(client.getBoostedSkillLevel(Skill.PRAYER)).thenReturn(70);
        when(client.getRealSkillLevel(Skill.PRAYER)).thenReturn(70);
        when(client.isPrayerActive(Prayer.PROTECT_FROM_MAGIC)).thenReturn(false);

        AtomicInteger remainingCycles = new AtomicInteger(40);
        Projectile magicProj = mock(Projectile.class);
        when(magicProj.getId()).thenReturn(SpindelPlugin.PROJ_MAGIC);
        when(magicProj.getTargetActor()).thenReturn(local);
        when(magicProj.getRemainingCycles()).thenAnswer(inv -> remainingCycles.get());

        ProjectileMoved pm = new ProjectileMoved();
        pm.setProjectile(magicProj);
        for (int i = 0; i < 30; i++)
        {
            remainingCycles.set(40 - i);
            if (i == 10 || i == 20)
            {
                serverTick.incrementAndGet();
                plugin.onGameTick(new GameTick());
            }
            nowMs.addAndGet(15L);
            plugin.onProjectileMoved(pm);
        }

        assertEquals(Collections.singletonList(Rs2PrayerEnum.PROTECT_MAGIC), toggles);
        assertEquals(SpindelPhase.MAGIC, plugin.getCurrentPhase());
        assertEquals(1, plugin.getAttacksInCurrentPhase());

        // When HP drops to 0, further attacks / ticks do not toggle prayers
        hp.set(0);
        nowMs.addAndGet(1_000L);
        serverTick.incrementAndGet();
        Projectile secondProj = mock(Projectile.class);
        when(secondProj.getId()).thenReturn(SpindelPlugin.PROJ_RANGED);
        when(secondProj.getTargetActor()).thenReturn(local);
        when(secondProj.getRemainingCycles()).thenReturn(30);
        ProjectileMoved pm2 = new ProjectileMoved();
        pm2.setProjectile(secondProj);
        plugin.onProjectileMoved(pm2);
        plugin.onGameTick(new GameTick());
        assertEquals(1, toggles.size());
    }

    private static void injectField(Object target, String fieldName, Object value) throws Exception
    {
        Field field = target.getClass().getDeclaredField(fieldName);
        field.setAccessible(true);
        field.set(target, value);
    }
}
