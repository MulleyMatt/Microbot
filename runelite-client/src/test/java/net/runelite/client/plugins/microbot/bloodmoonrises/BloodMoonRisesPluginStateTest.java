package net.runelite.client.plugins.microbot.bloodmoonrises;

import net.runelite.api.Client;
import net.runelite.api.GameObject;
import net.runelite.api.GameState;
import net.runelite.api.GraphicsObject;
import net.runelite.api.GroundObject;
import net.runelite.api.Hitsplat;
import net.runelite.api.HitsplatID;
import net.runelite.api.NPC;
import net.runelite.api.NPCComposition;
import net.runelite.api.Player;
import net.runelite.api.Prayer;
import net.runelite.api.Projectile;
import net.runelite.api.Skill;
import net.runelite.api.Tile;
import net.runelite.api.WorldView;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.AnimationChanged;
import net.runelite.api.events.AreaSoundEffectPlayed;
import net.runelite.api.events.GameObjectDespawned;
import net.runelite.api.events.GameObjectSpawned;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.GraphicChanged;
import net.runelite.api.events.GraphicsObjectCreated;
import net.runelite.api.events.GroundObjectDespawned;
import net.runelite.api.events.GroundObjectSpawned;
import net.runelite.api.events.HitsplatApplied;
import net.runelite.api.events.NpcSpawned;
import net.runelite.api.events.ProjectileMoved;
import net.runelite.api.gameval.AnimationID;
import net.runelite.api.gameval.NpcID;
import net.runelite.api.gameval.ObjectID1;
import net.runelite.api.gameval.SoundEffectID;
import net.runelite.api.gameval.SpotanimID;
import net.runelite.api.Scene;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesCombatSolver.DrakanDodgePlan;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesEncounter.DrakanComboPhase;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesEncounter.DrakanComboStep;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesEncounter.OverheadDirective;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesEncounter.WyrdArm;
import net.runelite.client.plugins.microbot.bloodmoonrises.BloodMoonRisesEncounter.WyrdCycleStep;
import net.runelite.client.plugins.microbot.helpercommon.HelperOverlayUtils;
import net.runelite.client.plugins.microbot.util.prayer.Rs2PrayerEnum;
import org.junit.Test;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doReturn;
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
        assertFalse(defaults.invertDrakanComboSides());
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
        assertFalse(BloodMoonRisesIds.DRAKAN_COMBO_LEFT_SPOTANIMS.contains(SpotanimID.VFX_LOWERNIEL_DRAKAN_COMBO_LEFT_JAB));
        assertFalse(BloodMoonRisesIds.DRAKAN_COMBO_RIGHT_SPOTANIMS.contains(SpotanimID.VFX_LOWERNIEL_DRAKAN_COMBO_RIGHT_JAB));
        assertFalse(BloodMoonRisesIds.DRAKAN_COMBO_SPIN_SPOTANIMS.contains(SpotanimID.VFX_LOWERNIEL_DRAKAN_COMBO_SPIN));
        assertTrue(BloodMoonRisesIds.DRAKAN_COMBO_LEFT_EXEC_SPOTANIMS.contains(SpotanimID.VFX_LOWERNIEL_DRAKAN_COMBO_LEFT_JAB));
        assertTrue(BloodMoonRisesIds.DRAKAN_COMBO_RIGHT_EXEC_SPOTANIMS.contains(SpotanimID.VFX_LOWERNIEL_DRAKAN_COMBO_RIGHT_JAB));
        assertTrue(BloodMoonRisesIds.DRAKAN_COMBO_SPIN_EXEC_SPOTANIMS.contains(SpotanimID.VFX_LOWERNIEL_DRAKAN_COMBO_SPIN));
        assertFalse(BloodMoonRisesIds.MAIDEN_ACTIVE_IDS.isEmpty());
        assertFalse(BloodMoonRisesIds.FERAL_VYRE_IDS.isEmpty());
        assertEquals(61318, BloodMoonRisesIds.OBJ_BLOOD_RAIN);
        assertTrue(BloodMoonRisesIds.WYRD_BLOOD_POOL_ACTIVE_SPOTANIMS.contains(SpotanimID.VFX_WYRD_BLOOD_POOL_BURST_01));
        assertEquals(3859, SpotanimID.VFX_WYRD_BLOOD_POOL_BURST_01);
        assertTrue(BloodMoonRisesIds.WYRD_BLOODY_SCREECH_EFFECT_SPOTANIMS.contains(SpotanimID.VFX_WYRD_MAGIC_SHIELD_01));
        assertTrue(BloodMoonRisesIds.WYRD_BLOODY_SCREECH_EFFECT_SPOTANIMS.contains(SpotanimID.VFX_ICEYNE_LIGHTNING_STRIKE01));
        assertTrue(BloodMoonRisesIds.WYRD_BLOODY_SCREECH_SOUND_IDS.contains(SoundEffectID.MYQ6_WYRD_BLOOD_SPAWN_01));
        assertTrue(BloodMoonRisesIds.WYRD_BLOODY_SCREECH_SOUND_IDS.contains(SoundEffectID.MYQ6_WYRD_THUNDER_01));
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

        // Drakan combo telegraphing -> red glow -> single-pop execution -> IDLE
        Player local = mock(Player.class);
        when(local.getWorldLocation()).thenReturn(new WorldPoint(3001, 3004, 0));
        when(client.getLocalPlayer()).thenReturn(local);

        NPC drakan = mock(NPC.class);
        NPCComposition drakanComp = mock(NPCComposition.class);
        when(drakanComp.getSize()).thenReturn(2);
        when(drakan.getId()).thenReturn(NpcID.MYQ6_LOWERNIEL_FINAL_COMBAT);
        when(drakan.getWorldLocation()).thenReturn(new WorldPoint(3000, 3005, 0));
        when(drakan.getOrientation()).thenReturn(0);
        when(drakan.getComposition()).thenReturn(drakanComp);
        injectField(plugin, "drakanNpc", drakan);

        // 1. Cleave red glow while queue is empty must NOT activate dodge window
        plugin.triggerDrakanRedGlow(false);
        assertEquals(DrakanComboPhase.IDLE, plugin.getDrakanComboPhase());
        assertFalse(plugin.isDrakanDodgeWindowActive());
        assertTrue(plugin.getDrakanDodgeSafeTiles().isEmpty());

        // 2. Coalescing & chronological ordering by startCycle; TELEGRAPHING keeps green tiles empty
        plugin.recordDrakanTelegraph(DrakanComboStep.RIGHT, 160);
        plugin.recordDrakanTelegraph(DrakanComboStep.LEFT, 100);
        plugin.recordDrakanTelegraph(DrakanComboStep.LEFT, 102); // same beat <=10 cycles -> coalesced
        plugin.recordDrakanTelegraph(DrakanComboStep.SPIN_SLAM, 130);
        assertEquals(DrakanComboPhase.TELEGRAPHING, plugin.getDrakanComboPhase());
        assertFalse(plugin.isDrakanDodgeWindowActive());
        assertTrue(plugin.getDrakanDodgeSafeTiles().isEmpty());
        assertEquals(Arrays.asList(DrakanComboStep.LEFT, DrakanComboStep.SPIN_SLAM, DrakanComboStep.RIGHT),
                plugin.getDrakanComboQueueSnapshot());

        // 3. Red glow GO cue activates dodge window and computes exact green tile
        plugin.triggerDrakanRedGlow(false);
        assertEquals(DrakanComboPhase.READY_CLICK_NOW, plugin.getDrakanComboPhase());
        assertTrue(plugin.isDrakanDodgeWindowActive());
        assertEquals(1, plugin.getDrakanDodgeSafeTiles().size());
        assertEquals(new WorldPoint(3001, 3003, 0), plugin.getDrakanDodgeSafeTiles().get(0));

        // 4. Single-pop debounce: both player roll & boss jab on same tick pop ONLY 1 step
        when(local.getAnimation()).thenReturn(AnimationID.HUMAN_MYQ6_WYRD_ROLL);
        AnimationChanged rollEvent = new AnimationChanged();
        rollEvent.setActor(local);
        plugin.onAnimationChanged(rollEvent);

        when(drakan.getAnimation()).thenReturn(AnimationID.NPC_LOWERNIEL_DRAKAN_COMBO_LEFT_JAB01);
        AnimationChanged jabEvent = new AnimationChanged();
        jabEvent.setActor(drakan);
        plugin.onAnimationChanged(jabEvent);

        assertEquals(Arrays.asList(DrakanComboStep.SPIN_SLAM, DrakanComboStep.RIGHT),
                plugin.getDrakanComboQueueSnapshot());
        assertEquals(DrakanComboStep.LEFT, plugin.getLastDrakanSideStep());
        assertEquals(DrakanComboPhase.EXECUTING, plugin.getDrakanComboPhase());

        // 5. Normal melee animation clears all combo state & green tiles immediately
        when(drakan.getAnimation()).thenReturn(AnimationID.NPC_LOWERNIEL_DRAKAN_MELEE_ATTACK01);
        AnimationChanged meleeEvent = new AnimationChanged();
        meleeEvent.setActor(drakan);
        plugin.onAnimationChanged(meleeEvent);
        assertEquals(DrakanComboPhase.IDLE, plugin.getDrakanComboPhase());
        assertFalse(plugin.isDrakanDodgeWindowActive());
        assertTrue(plugin.getDrakanDodgeSafeTiles().isEmpty());
        assertTrue(plugin.getDrakanComboQueueSnapshot().isEmpty());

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

    @Test
    public void testWyrdBloodPoolImmediatePrayerOffAcrossAllSpawnTypes() throws Exception
    {
        // 1. GameObjectSpawned (ObjectID1.SAFALAAN_BLOOD_RAIN)
        verifyWyrdImmediateTrigger(true, false, (plugin, client, wyrd) -> {
            GameObject poolObj = mock(GameObject.class);
            when(poolObj.getId()).thenReturn(ObjectID1.SAFALAAN_BLOOD_RAIN);
            when(poolObj.getWorldLocation()).thenReturn(new WorldPoint(3501, 3500, 0));
            GameObjectSpawned spawned = new GameObjectSpawned();
            spawned.setGameObject(poolObj);
            plugin.onGameObjectSpawned(spawned);
        });

        // 2. GroundObjectSpawned (ObjectID1.SAFALAAN_BLOOD_RAIN)
        verifyWyrdImmediateTrigger(true, false, (plugin, client, wyrd) -> {
            GroundObject poolObj = mock(GroundObject.class);
            when(poolObj.getId()).thenReturn(ObjectID1.SAFALAAN_BLOOD_RAIN);
            when(poolObj.getWorldLocation()).thenReturn(new WorldPoint(3501, 3500, 0));
            GroundObjectSpawned spawned = new GroundObjectSpawned();
            spawned.setGroundObject(poolObj);
            plugin.onGroundObjectSpawned(spawned);
        });

        // 3. NpcSpawned (NpcID.SAFALAAN_BLOOD_RAIN)
        verifyWyrdImmediateTrigger(true, false, (plugin, client, wyrd) -> {
            NPC poolNpc = mock(NPC.class);
            when(poolNpc.getId()).thenReturn(NpcID.SAFALAAN_BLOOD_RAIN);
            when(poolNpc.getWorldLocation()).thenReturn(new WorldPoint(3501, 3500, 0));
            plugin.onNpcSpawned(new NpcSpawned(poolNpc));
        });

        // 4. GraphicsObjectCreated: blood pool spawn, magic shield, lightning strike
        for (int spotId : new int[]{
                SpotanimID.VFX_WYRD_BLOOD_POOL_SPAWN_01,
                SpotanimID.VFX_WYRD_MAGIC_SHIELD_01,
                SpotanimID.VFX_ICEYNE_LIGHTNING_STRIKE01
        })
        {
            verifyWyrdImmediateTrigger(spotId == SpotanimID.VFX_WYRD_BLOOD_POOL_SPAWN_01, false,
                    (plugin, client, wyrd) -> {
                        GraphicsObject gfx = mock(GraphicsObject.class);
                        when(gfx.getId()).thenReturn(spotId);
                        LocalPoint lp = new LocalPoint(6400, 6400);
                        when(gfx.getLocation()).thenReturn(lp);
                        GraphicsObjectCreated event = new GraphicsObjectCreated(gfx);
                        plugin.onGraphicsObjectCreated(event);
                    });
        }

        // 5. AreaSoundEffectPlayed (MYQ6_WYRD_BLOOD_SPAWN_01 and MYQ6_WYRD_THUNDER_01)
        for (int soundId : new int[]{
                SoundEffectID.MYQ6_WYRD_BLOOD_SPAWN_01,
                SoundEffectID.MYQ6_WYRD_THUNDER_01
        })
        {
            verifyWyrdImmediateTrigger(false, false, (plugin, client, wyrd) -> {
                AreaSoundEffectPlayed event = new AreaSoundEffectPlayed(wyrd);
                event.setSoundId(soundId);
                plugin.onAreaSoundEffectPlayed(event);
            });
        }
    }

    @Test
    public void testWyrdBloodPoolSustainedOffDebounceAndDrakanIsolation() throws Exception
    {
        BloodMoonRisesPlugin plugin = new BloodMoonRisesPlugin();
        Client client = mock(Client.class);
        BloodMoonRisesConfig config = new BloodMoonRisesConfig()
        {
            @Override
            public boolean autoOffensivePrayer()
            {
                return true;
            }
        };
        injectField(plugin, "client", client);
        injectField(plugin, "config", config);
        injectField(plugin, "activeEncounter", BloodMoonRisesEncounter.WYRD_FIGHT);
        injectField(plugin, "equippedWeaponName", "Hallowed flail");

        Set<Rs2PrayerEnum> activePrayers = EnumSet.of(Rs2PrayerEnum.PROTECT_MELEE, Rs2PrayerEnum.PIETY);
        List<Rs2PrayerEnum> toggleLog = new ArrayList<>();
        AtomicInteger serverTick = new AtomicInteger(100);
        AtomicLong nowMs = new AtomicLong(10_000L);

        plugin.prayerToggleAction = p -> {
            toggleLog.add(p);
            if (!activePrayers.add(p))
            {
                activePrayers.remove(p);
            }
        };
        plugin.offensivePrayerSelector = style -> Rs2PrayerEnum.PIETY;
        plugin.clockMillis = nowMs::get;

        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
        when(client.getTickCount()).thenAnswer(inv -> serverTick.get());
        when(client.getBoostedSkillLevel(Skill.HITPOINTS)).thenReturn(99);
        when(client.getBoostedSkillLevel(Skill.PRAYER)).thenReturn(70);
        when(client.getRealSkillLevel(Skill.PRAYER)).thenReturn(77);
        when(client.isPrayerActive(Prayer.PROTECT_FROM_MELEE))
                .thenAnswer(inv -> activePrayers.contains(Rs2PrayerEnum.PROTECT_MELEE));
        when(client.isPrayerActive(Prayer.PIETY))
                .thenAnswer(inv -> activePrayers.contains(Rs2PrayerEnum.PIETY));
        when(client.getVarbitValue(Rs2PrayerEnum.PROTECT_MELEE.getVarbit()))
                .thenAnswer(inv -> activePrayers.contains(Rs2PrayerEnum.PROTECT_MELEE) ? 1 : 0);
        when(client.getVarbitValue(Rs2PrayerEnum.PIETY.getVarbit()))
                .thenAnswer(inv -> activePrayers.contains(Rs2PrayerEnum.PIETY) ? 1 : 0);

        Player local = mock(Player.class);
        when(local.getWorldLocation()).thenReturn(new WorldPoint(3500, 3500, 0));
        when(client.getLocalPlayer()).thenReturn(local);

        NPC wyrd = mock(NPC.class);
        NPCComposition wyrdComp = mock(NPCComposition.class);
        when(wyrdComp.getSize()).thenReturn(3);
        when(wyrd.getId()).thenReturn(NpcID.SAFALAAN_WYRD);
        when(wyrd.getWorldLocation()).thenReturn(new WorldPoint(3500, 3502, 0));
        when(wyrd.getComposition()).thenReturn(wyrdComp);
        when(wyrd.getAnimation()).thenReturn(-1);
        injectField(plugin, "wyrdNpc", wyrd);

        WorldView wv = mock(WorldView.class);
        Scene scene = mock(Scene.class);
        Tile[][][] tiles = new Tile[1][104][104];
        when(client.getTopLevelWorldView()).thenReturn(wv);
        when(wv.getScene()).thenReturn(scene);
        when(wv.getPlane()).thenReturn(0);
        when(scene.getTiles()).thenReturn(tiles);
        @SuppressWarnings("unchecked")
        net.runelite.api.Deque<GraphicsObject> emptyGfx = mock(net.runelite.api.Deque.class);
        when(emptyGfx.iterator()).thenReturn(Collections.emptyIterator());
        when(wv.getGraphicsObjects()).thenReturn(emptyGfx);
        List<NPC> worldNpcs = new ArrayList<>();
        worldNpcs.add(wyrd);
        @SuppressWarnings("unchecked")
        net.runelite.api.IndexedObjectSet<NPC> npcSet = mock(net.runelite.api.IndexedObjectSet.class);
        when(npcSet.iterator()).thenAnswer(inv -> worldNpcs.iterator());
        doReturn(npcSet).when(wv).npcs();
        when(client.getWorldView(anyInt())).thenReturn(wv);

        // Multiple blood pools spawn on tick 100, followed by onGameTick on same tick 100
        GameObject pool1 = mock(GameObject.class);
        when(pool1.getId()).thenReturn(ObjectID1.SAFALAAN_BLOOD_RAIN);
        when(pool1.getWorldLocation()).thenReturn(new WorldPoint(3501, 3500, 0));
        Tile poolTile = mock(Tile.class);
        when(poolTile.getGameObjects()).thenReturn(new GameObject[]{pool1});
        tiles[0][50][50] = poolTile;
        GameObjectSpawned e1 = new GameObjectSpawned();
        e1.setGameObject(pool1);
        plugin.onGameObjectSpawned(e1);

        GameObject pool2 = mock(GameObject.class);
        when(pool2.getId()).thenReturn(ObjectID1.SAFALAAN_BLOOD_RAIN);
        when(pool2.getWorldLocation()).thenReturn(new WorldPoint(3502, 3500, 0));
        GameObjectSpawned e2 = new GameObjectSpawned();
        e2.setGameObject(pool2);
        plugin.onGameObjectSpawned(e2);

        // First call disabled PROTECT_MELEE then PIETY; second pool on same tick did NOT double-toggle!
        assertEquals(Arrays.asList(Rs2PrayerEnum.PROTECT_MELEE, Rs2PrayerEnum.PIETY), toggleLog);
        assertFalse(activePrayers.contains(Rs2PrayerEnum.PROTECT_MELEE));
        assertFalse(activePrayers.contains(Rs2PrayerEnum.PIETY));
        assertTrue(plugin.isWyrdBloodPoolPhaseActive());
        assertEquals(OverheadDirective.FORCE_OFF_SCREECH, plugin.getRequiredOverheadDirective());

        // Same-tick onGameTick + sub-300ms next-tick event must NOT double-toggle
        plugin.onGameTick(new GameTick());
        serverTick.set(101);
        nowMs.set(10_150L);
        plugin.onGameObjectSpawned(e1);
        assertEquals(2, toggleLog.size());

        // Punch animation while pools are still on the floor must NOT clear BLOODY_SCREECH
        when(wyrd.getAnimation()).thenReturn(AnimationID.NPC_WYRD01_PUNCH_RIGHT);
        AnimationChanged punchWhilePools = new AnimationChanged();
        punchWhilePools.setActor(wyrd);
        plugin.onAnimationChanged(punchWhilePools);
        assertEquals(WyrdCycleStep.BLOODY_SCREECH, plugin.getWyrdCycleStep());
        assertTrue(plugin.isWyrdBloodPoolPhaseActive());
        when(wyrd.getAnimation()).thenReturn(-1);

        // Simulate user accidentally re-enabling PROTECT_MELEE mid-phase; next tick (>= 600ms) re-disables it
        activePrayers.add(Rs2PrayerEnum.PROTECT_MELEE);
        serverTick.set(102);
        nowMs.set(10_750L);
        plugin.onGameTick(new GameTick());
        assertFalse(activePrayers.contains(Rs2PrayerEnum.PROTECT_MELEE));
        assertFalse(activePrayers.contains(Rs2PrayerEnum.PIETY));

        // Advance 4 ticks while pools remain on the floor: timer counts down to hold floor (6) and stays >= 6
        for (int i = 0; i < 4; i++)
        {
            serverTick.set(103 + i);
            nowMs.addAndGet(600L);
            plugin.onGameTick(new GameTick());
            assertTrue(plugin.isWyrdBloodPoolPhaseActive());
            assertFalse(activePrayers.contains(Rs2PrayerEnum.PROTECT_MELEE));
            assertFalse(activePrayers.contains(Rs2PrayerEnum.PIETY));
        }
        assertEquals(6, plugin.getWyrdBloodyScreechTicks());

        // Despawn both pools -> enters 6-tick post-pool safety tail (blue dome dissipation)
        tiles[0][50][50] = null;
        GameObjectDespawned d1 = new GameObjectDespawned();
        d1.setGameObject(pool1);
        plugin.onGameObjectDespawned(d1);
        GameObjectDespawned d2 = new GameObjectDespawned();
        d2.setGameObject(pool2);
        plugin.onGameObjectDespawned(d2);
        assertTrue(plugin.getWyrdBloodPools().isEmpty());
        assertTrue(plugin.isWyrdBloodPoolPhaseActive());
        assertEquals(6, plugin.getWyrdBloodyScreechTicks());

        // For ticks 1..5 of safety tail, prayers must stay OFF (including offensive prayer)
        for (int i = 1; i <= 5; i++)
        {
            serverTick.set(106 + i);
            nowMs.addAndGet(600L);
            plugin.onGameTick(new GameTick());
            assertTrue("Expected phase active during safety tail tick " + i, plugin.isWyrdBloodPoolPhaseActive());
            assertFalse(activePrayers.contains(Rs2PrayerEnum.PROTECT_MELEE));
            assertFalse(activePrayers.contains(Rs2PrayerEnum.PIETY));
        }

        // On tick 6 of safety tail, wyrdBloodyScreechTicks reaches 0 -> phase ends and Protect Melee re-enables
        serverTick.set(112);
        nowMs.addAndGet(600L);
        plugin.onGameTick(new GameTick());
        assertFalse(plugin.isWyrdBloodPoolPhaseActive());
        assertEquals(WyrdCycleStep.PUNCH_SET_1, plugin.getWyrdCycleStep());
        assertTrue(activePrayers.contains(Rs2PrayerEnum.PROTECT_MELEE));
        assertTrue(activePrayers.contains(Rs2PrayerEnum.PIETY));

        // Punch animation when pools and shield/lightning are gone clears BLOODY_SCREECH immediately
        injectField(plugin, "wyrdCycleStep", WyrdCycleStep.BLOODY_SCREECH);
        injectField(plugin, "wyrdBloodyScreechTicks", 4);
        when(wyrd.getAnimation()).thenReturn(AnimationID.NPC_WYRD01_PUNCH_LEFT);
        AnimationChanged punchClean = new AnimationChanged();
        punchClean.setActor(wyrd);
        plugin.onAnimationChanged(punchClean);
        assertEquals(WyrdCycleStep.PUNCH_SET_1, plugin.getWyrdCycleStep());
        assertEquals(0, plugin.getWyrdBloodyScreechTicks());

        // Drakan Phase 3 isolation: NPC_BLOOD_RAIN & lightning in DRAKAN_FIGHT must NOT trigger Wyrd BLOODY_SCREECH
        plugin.resetAllState();
        injectField(plugin, "activeEncounter", BloodMoonRisesEncounter.DRAKAN_FIGHT);
        NPC drakanBloodPool = mock(NPC.class);
        when(drakanBloodPool.getId()).thenReturn(NpcID.SAFALAAN_BLOOD_RAIN);
        when(drakanBloodPool.getWorldLocation()).thenReturn(new WorldPoint(2505, 7835, 3));
        plugin.onNpcSpawned(new NpcSpawned(drakanBloodPool));
        assertFalse(plugin.isWyrdBloodPoolPhaseActive());
        assertEquals(WyrdCycleStep.PUNCH_SET_1, plugin.getWyrdCycleStep());
        assertEquals(OverheadDirective.PROTECT_MELEE, plugin.getRequiredOverheadDirective());
    }

    @Test
    public void testDrakanSpinRingMergeSameTickDoublePopGuardAndLiveVideoGeometry() throws Exception
    {
        BloodMoonRisesPlugin plugin = new BloodMoonRisesPlugin();
        Client client = mock(Client.class);
        BloodMoonRisesConfig config = new BloodMoonRisesConfig() {};
        injectField(plugin, "client", client);
        injectField(plugin, "config", config);

        // Part A: 360-degree blood ring (simultaneous LEFT + RIGHT telegraphs <= 5 cycles) merges to SPIN_SLAM
        plugin.recordDrakanTelegraph(DrakanComboStep.LEFT, 100);
        plugin.recordDrakanTelegraph(DrakanComboStep.RIGHT, 130);
        plugin.recordDrakanTelegraph(DrakanComboStep.LEFT, 160);
        plugin.recordDrakanTelegraph(DrakanComboStep.RIGHT, 160);
        assertEquals(Arrays.asList(DrakanComboStep.LEFT, DrakanComboStep.RIGHT, DrakanComboStep.SPIN_SLAM),
                plugin.getDrakanComboQueueSnapshot());

        // Also merges on the 4th beat even when queue already has 4 entries before merging
        plugin.clearDrakanComboState();
        plugin.recordDrakanTelegraph(DrakanComboStep.LEFT, 100);
        plugin.recordDrakanTelegraph(DrakanComboStep.LEFT, 130);
        plugin.recordDrakanTelegraph(DrakanComboStep.RIGHT, 160);
        plugin.recordDrakanTelegraph(DrakanComboStep.LEFT, 190);
        plugin.recordDrakanTelegraph(DrakanComboStep.RIGHT, 192);
        assertEquals(Arrays.asList(
                DrakanComboStep.LEFT, DrakanComboStep.LEFT, DrakanComboStep.RIGHT, DrakanComboStep.SPIN_SLAM),
                plugin.getDrakanComboQueueSnapshot());

        // Part B: Same-tick packet-batch single-pop across onAnimationChanged -> onGameTick
        // + lingering EXEC spotanim startCycle dedup across ticks + live-video WEST-axis geometry
        plugin.clearDrakanComboState();
        AtomicInteger serverTick = new AtomicInteger(10);
        AtomicInteger gameCycle = new AtomicInteger(500);
        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
        when(client.getTickCount()).thenAnswer(inv -> serverTick.get());
        when(client.getGameCycle()).thenAnswer(inv -> gameCycle.get());

        Player local = mock(Player.class);
        when(local.getWorldLocation()).thenReturn(new WorldPoint(2999, 3006, 0));
        when(local.getAnimation()).thenReturn(-1);
        when(client.getLocalPlayer()).thenReturn(local);

        NPC drakan = mock(NPC.class);
        NPCComposition drakanComp = mock(NPCComposition.class);
        when(drakanComp.getSize()).thenReturn(2);
        when(drakan.getId()).thenReturn(NpcID.MYQ6_LOWERNIEL_FINAL_COMBAT);
        when(drakan.getWorldLocation()).thenReturn(new WorldPoint(3000, 3005, 0));
        when(drakan.getOrientation()).thenReturn(512); // WEST
        when(drakan.getComposition()).thenReturn(drakanComp);
        when(drakan.getAnimation()).thenReturn(-1);

        net.runelite.api.ActorSpotAnim execSpotAnim = mock(net.runelite.api.ActorSpotAnim.class);
        AtomicInteger execId = new AtomicInteger(SpotanimID.VFX_LOWERNIEL_DRAKAN_COMBO_LEFT_JAB);
        AtomicInteger execStartCycle = new AtomicInteger(500);
        when(execSpotAnim.getId()).thenAnswer(inv -> execId.get());
        when(execSpotAnim.getStartCycle()).thenAnswer(inv -> execStartCycle.get());
        List<net.runelite.api.ActorSpotAnim> drakanSpotAnimsList = new ArrayList<>();
        drakanSpotAnimsList.add(execSpotAnim);
        @SuppressWarnings("unchecked")
        net.runelite.api.IterableHashTable<net.runelite.api.ActorSpotAnim> spotAnimTable =
                mock(net.runelite.api.IterableHashTable.class);
        when(spotAnimTable.iterator()).thenAnswer(inv -> drakanSpotAnimsList.iterator());
        when(drakan.getSpotAnims()).thenReturn(spotAnimTable);

        WorldView wv = mock(WorldView.class);
        Scene scene = mock(Scene.class);
        Tile[][][] tiles = new Tile[1][104][104];
        when(client.getTopLevelWorldView()).thenReturn(wv);
        when(client.getWorldView(anyInt())).thenReturn(wv);
        when(wv.getScene()).thenReturn(scene);
        when(wv.getPlane()).thenReturn(0);
        when(scene.getTiles()).thenReturn(tiles);
        @SuppressWarnings("unchecked")
        net.runelite.api.Deque<GraphicsObject> emptyGfx = mock(net.runelite.api.Deque.class);
        when(emptyGfx.iterator()).thenReturn(Collections.emptyIterator());
        when(wv.getGraphicsObjects()).thenReturn(emptyGfx);
        List<NPC> worldNpcs = new ArrayList<>();
        worldNpcs.add(drakan);
        @SuppressWarnings("unchecked")
        net.runelite.api.IndexedObjectSet<NPC> npcSet = mock(net.runelite.api.IndexedObjectSet.class);
        when(npcSet.iterator()).thenAnswer(inv -> worldNpcs.iterator());
        doReturn(npcSet).when(wv).npcs();

        plugin.recordDrakanTelegraph(DrakanComboStep.LEFT, 100);
        plugin.recordDrakanTelegraph(DrakanComboStep.RIGHT, 130);
        plugin.recordDrakanTelegraph(DrakanComboStep.SPIN_SLAM, 160);
        plugin.recordDrakanTelegraph(DrakanComboStep.RIGHT, 190);
        injectField(plugin, "drakanNpc", drakan);
        plugin.triggerDrakanRedGlow(false);

        // Player stands at (2999, 3006) in front of WEST-facing Drakan; LEFT strikes y=3006 -> dodge tile is (2998, 3005)
        DrakanDodgePlan step1Plan = plugin.getDrakanDodgePlan();
        assertNotNull(step1Plan);
        assertEquals(new WorldPoint(2998, 3005, 0), step1Plan.getPrimarySafeTile());
        assertEquals(Arrays.asList(
                new WorldPoint(2999, 3006, 0),
                new WorldPoint(2998, 3006, 0),
                new WorldPoint(2997, 3006, 0)), step1Plan.getDangerLaneTiles());

        // Player rolls before onGameTick on same tick: pops Step 1 only
        when(local.getAnimation()).thenReturn(AnimationID.HUMAN_MYQ6_WYRD_ROLL);
        AnimationChanged rollEvent = new AnimationChanged();
        rollEvent.setActor(local);
        plugin.onAnimationChanged(rollEvent);
        assertEquals(1, plugin.getDrakanComboCompletedSteps());
        assertEquals(Arrays.asList(DrakanComboStep.RIGHT, DrakanComboStep.SPIN_SLAM, DrakanComboStep.RIGHT),
                plugin.getDrakanComboQueueSnapshot());

        // Same-tick onGameTick sees Drakan's EXEC spotanim in scanActorSpotanimsForDrakan: MUST NOT double-pop Step 2
        when(local.getAnimation()).thenReturn(-1);
        plugin.onGameTick(new GameTick());
        assertEquals(1, plugin.getDrakanComboCompletedSteps());
        assertEquals(Arrays.asList(DrakanComboStep.RIGHT, DrakanComboStep.SPIN_SLAM, DrakanComboStep.RIGHT),
                plugin.getDrakanComboQueueSnapshot());

        // Next tick (T+1) with the SAME lingering EXEC spotanim (same id + startCycle): MUST NOT re-pop Step 2
        serverTick.set(11);
        gameCycle.set(530);
        plugin.onGameTick(new GameTick());
        assertEquals(1, plugin.getDrakanComboCompletedSteps());
        assertEquals(Arrays.asList(DrakanComboStep.RIGHT, DrakanComboStep.SPIN_SLAM, DrakanComboStep.RIGHT),
                plugin.getDrakanComboQueueSnapshot());

        // Next tick with a NEW EXEC spotanim (new id + startCycle) advances cleanly to Step 3
        execId.set(SpotanimID.VFX_LOWERNIEL_DRAKAN_COMBO_RIGHT_JAB);
        execStartCycle.set(530);
        serverTick.set(12);
        gameCycle.set(560);
        plugin.onGameTick(new GameTick());
        assertEquals(2, plugin.getDrakanComboCompletedSteps());
        assertEquals(Arrays.asList(DrakanComboStep.SPIN_SLAM, DrakanComboStep.RIGHT),
                plugin.getDrakanComboQueueSnapshot());
    }

    @Test
    public void testDrakanPhase2MagicProjectileImmediateReturnToMelee() throws Exception
    {
        BloodMoonRisesPlugin plugin = new BloodMoonRisesPlugin();
        Client client = mock(Client.class);
        BloodMoonRisesConfig config = new BloodMoonRisesConfig() {};
        injectField(plugin, "client", client);
        injectField(plugin, "config", config);
        injectField(plugin, "activeEncounter", BloodMoonRisesEncounter.DRAKAN_FIGHT);

        Set<Rs2PrayerEnum> activePrayers = EnumSet.of(Rs2PrayerEnum.PROTECT_MELEE);
        List<Rs2PrayerEnum> toggleLog = new ArrayList<>();
        plugin.prayerToggleAction = p -> {
            toggleLog.add(p);
            if (p == Rs2PrayerEnum.PROTECT_MAGIC)
            {
                activePrayers.clear();
                activePrayers.add(Rs2PrayerEnum.PROTECT_MAGIC);
            }
            else if (p == Rs2PrayerEnum.PROTECT_MELEE)
            {
                activePrayers.clear();
                activePrayers.add(Rs2PrayerEnum.PROTECT_MELEE);
            }
            else if (!activePrayers.add(p))
            {
                activePrayers.remove(p);
            }
        };

        AtomicInteger serverTick = new AtomicInteger(200);
        AtomicInteger gameCycle = new AtomicInteger(1000);
        AtomicLong nowMs = new AtomicLong(20_000L);
        plugin.clockMillis = nowMs::get;

        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
        when(client.getTickCount()).thenAnswer(inv -> serverTick.get());
        when(client.getGameCycle()).thenAnswer(inv -> gameCycle.get());
        when(client.getBoostedSkillLevel(Skill.HITPOINTS)).thenReturn(99);
        when(client.getBoostedSkillLevel(Skill.PRAYER)).thenReturn(70);
        when(client.getRealSkillLevel(Skill.PRAYER)).thenReturn(70);
        when(client.isPrayerActive(Prayer.PROTECT_FROM_MELEE))
                .thenAnswer(inv -> activePrayers.contains(Rs2PrayerEnum.PROTECT_MELEE));
        when(client.isPrayerActive(Prayer.PROTECT_FROM_MAGIC))
                .thenAnswer(inv -> activePrayers.contains(Rs2PrayerEnum.PROTECT_MAGIC));
        when(client.getVarbitValue(Rs2PrayerEnum.PROTECT_MELEE.getVarbit()))
                .thenAnswer(inv -> activePrayers.contains(Rs2PrayerEnum.PROTECT_MELEE) ? 1 : 0);
        when(client.getVarbitValue(Rs2PrayerEnum.PROTECT_MAGIC.getVarbit()))
                .thenAnswer(inv -> activePrayers.contains(Rs2PrayerEnum.PROTECT_MAGIC) ? 1 : 0);

        Player local = mock(Player.class);
        when(local.getWorldLocation()).thenReturn(new WorldPoint(2999, 3005, 0));
        when(local.getAnimation()).thenReturn(-1);
        List<net.runelite.api.ActorSpotAnim> localSpotAnims = new ArrayList<>();
        @SuppressWarnings("unchecked")
        net.runelite.api.IterableHashTable<net.runelite.api.ActorSpotAnim> localSpotAnimTable =
                mock(net.runelite.api.IterableHashTable.class);
        when(localSpotAnimTable.iterator()).thenAnswer(inv -> localSpotAnims.iterator());
        when(local.getSpotAnims()).thenReturn(localSpotAnimTable);
        when(client.getLocalPlayer()).thenReturn(local);

        NPC drakan = mock(NPC.class);
        NPCComposition drakanComp = mock(NPCComposition.class);
        when(drakanComp.getSize()).thenReturn(2);
        when(drakan.getId()).thenReturn(NpcID.MYQ6_LOWERNIEL_FINAL_COMBAT);
        when(drakan.getWorldLocation()).thenReturn(new WorldPoint(3000, 3005, 0));
        when(drakan.getOrientation()).thenReturn(512);
        when(drakan.getComposition()).thenReturn(drakanComp);
        when(drakan.getAnimation()).thenReturn(-1);
        List<net.runelite.api.ActorSpotAnim> drakanSpotAnims = new ArrayList<>();
        @SuppressWarnings("unchecked")
        net.runelite.api.IterableHashTable<net.runelite.api.ActorSpotAnim> drakanSpotAnimTable =
                mock(net.runelite.api.IterableHashTable.class);
        when(drakanSpotAnimTable.iterator()).thenAnswer(inv -> drakanSpotAnims.iterator());
        when(drakan.getSpotAnims()).thenReturn(drakanSpotAnimTable);
        injectField(plugin, "drakanNpc", drakan);

        WorldView wv = mock(WorldView.class);
        Scene scene = mock(Scene.class);
        Tile[][][] tiles = new Tile[1][104][104];
        when(client.getTopLevelWorldView()).thenReturn(wv);
        when(client.getWorldView(anyInt())).thenReturn(wv);
        when(wv.getScene()).thenReturn(scene);
        when(wv.getPlane()).thenReturn(0);
        when(scene.getTiles()).thenReturn(tiles);
        @SuppressWarnings("unchecked")
        net.runelite.api.Deque<GraphicsObject> emptyGfx = mock(net.runelite.api.Deque.class);
        when(emptyGfx.iterator()).thenReturn(Collections.emptyIterator());
        when(wv.getGraphicsObjects()).thenReturn(emptyGfx);
        List<NPC> worldNpcs = new ArrayList<>();
        worldNpcs.add(drakan);
        @SuppressWarnings("unchecked")
        net.runelite.api.IndexedObjectSet<NPC> npcSet = mock(net.runelite.api.IndexedObjectSet.class);
        when(npcSet.iterator()).thenAnswer(inv -> worldNpcs.iterator());
        doReturn(npcSet).when(wv).npcs();

        List<Projectile> liveProjectiles = new ArrayList<>();
        @SuppressWarnings("unchecked")
        net.runelite.api.Deque<Projectile> projDeque = mock(net.runelite.api.Deque.class);
        when(projDeque.iterator()).thenAnswer(inv -> liveProjectiles.iterator());
        when(client.getProjectiles()).thenReturn(projDeque);

        // 1. Magic attack animation immediately toggles PROTECT_MAGIC ON before onGameTick
        when(drakan.getAnimation()).thenReturn(AnimationID.NPC_LOWERNIEL_DRAKAN_MAGIC_ATTACK01);
        AnimationChanged magicAnim = new AnimationChanged();
        magicAnim.setActor(drakan);
        plugin.onAnimationChanged(magicAnim);
        assertTrue(plugin.getDrakanMagicThreatTicks() > 0);
        assertTrue(activePrayers.contains(Rs2PrayerEnum.PROTECT_MAGIC));
        assertEquals(Arrays.asList(Rs2PrayerEnum.PROTECT_MAGIC), toggleLog);

        // 2. Overhead blood bolt projectile spawns with 45 cycles; stray same-tick 0 hitsplat does NOT cancel PROTECT_MAGIC
        Projectile bolt1 = mock(Projectile.class);
        AtomicInteger bolt1Rem = new AtomicInteger(45);
        when(bolt1.getId()).thenReturn(SpotanimID.VFX_BLOOD_MAGIC_BOLT_PROJECTILE_OVERHEAD01);
        when(bolt1.getTargetActor()).thenReturn(local);
        when(bolt1.getRemainingCycles()).thenAnswer(inv -> bolt1Rem.get());
        liveProjectiles.add(bolt1);

        ProjectileMoved pm1 = new ProjectileMoved();
        pm1.setProjectile(bolt1);
        plugin.onProjectileMoved(pm1);
        assertTrue(plugin.getDrakanMagicThreatTicks() > 0);
        assertTrue(activePrayers.contains(Rs2PrayerEnum.PROTECT_MAGIC));

        Hitsplat zeroSplat = mock(Hitsplat.class);
        when(zeroSplat.isMine()).thenReturn(true);
        when(zeroSplat.getHitsplatType()).thenReturn(HitsplatID.BLOCK_ME);
        when(zeroSplat.getAmount()).thenReturn(0);
        HitsplatApplied straySplat = new HitsplatApplied();
        straySplat.setActor(local);
        straySplat.setHitsplat(zeroSplat);
        plugin.onHitsplatApplied(straySplat);
        assertTrue("Stray same-tick 0 hitsplat on spawn tick must NOT drop Protect from Magic",
                activePrayers.contains(Rs2PrayerEnum.PROTECT_MAGIC));

        // 3. Advance 1 tick -> on impact tick (remainingCycles = 15), 0 hitsplat immediately snaps back to PROTECT_MELEE
        serverTick.incrementAndGet();
        gameCycle.addAndGet(30);
        nowMs.addAndGet(600L);
        bolt1Rem.set(15);
        plugin.onGameTick(new GameTick());
        assertTrue(activePrayers.contains(Rs2PrayerEnum.PROTECT_MAGIC));

        HitsplatApplied blockSplat = new HitsplatApplied();
        blockSplat.setActor(local);
        blockSplat.setHitsplat(zeroSplat);
        plugin.onHitsplatApplied(blockSplat);
        assertEquals(0, plugin.getDrakanMagicThreatTicks());
        assertTrue("Expected immediate snap back to Protect from Melee on hitsplat",
                activePrayers.contains(Rs2PrayerEnum.PROTECT_MELEE));
        int togglesAfterSnapBack = toggleLog.size();

        // 4. Subsequent projectile movement, lingering spawn spotanim (same startCycle), and same-tick onGameTick do NOT re-arm magic
        bolt1Rem.set(5);
        plugin.onProjectileMoved(pm1);
        net.runelite.api.ActorSpotAnim spawnSpot = mock(net.runelite.api.ActorSpotAnim.class);
        when(spawnSpot.getId()).thenReturn(SpotanimID.VFX_BLOOD_BOLT_SPAWN_OVERHEAD01);
        when(spawnSpot.getStartCycle()).thenReturn(1000);
        drakanSpotAnims.add(spawnSpot);
        GraphicChanged bossGfx = new GraphicChanged();
        bossGfx.setActor(drakan);
        plugin.onGraphicChanged(bossGfx);
        plugin.onGameTick(new GameTick());
        assertEquals(0, plugin.getDrakanMagicThreatTicks());
        assertTrue(activePrayers.contains(Rs2PrayerEnum.PROTECT_MELEE));
        assertEquals(togglesAfterSnapBack, toggleLog.size());
        liveProjectiles.remove(bolt1);
        drakanSpotAnims.clear();

        // 5. Local player SPOTANIM_BLOOD_BOLT_IMPACT (3881) fires onGraphicChanged cleanly and snaps back to PROTECT_MELEE
        serverTick.incrementAndGet();
        gameCycle.addAndGet(30);
        nowMs.addAndGet(600L);
        Projectile boltGraphic = mock(Projectile.class);
        AtomicInteger boltGraphicRem = new AtomicInteger(40);
        when(boltGraphic.getId()).thenReturn(SpotanimID.VFX_BLOOD_BOLT_PROJECTILE_LEFT01);
        when(boltGraphic.getTargetActor()).thenReturn(local);
        when(boltGraphic.getRemainingCycles()).thenAnswer(inv -> boltGraphicRem.get());
        liveProjectiles.add(boltGraphic);
        ProjectileMoved pmGraphic = new ProjectileMoved();
        pmGraphic.setProjectile(boltGraphic);
        plugin.onProjectileMoved(pmGraphic);
        assertTrue(activePrayers.contains(Rs2PrayerEnum.PROTECT_MAGIC));

        serverTick.incrementAndGet();
        gameCycle.addAndGet(30);
        nowMs.addAndGet(600L);
        boltGraphicRem.set(10);
        net.runelite.api.ActorSpotAnim impactSpot = mock(net.runelite.api.ActorSpotAnim.class);
        when(impactSpot.getId()).thenReturn(BloodMoonRisesIds.SPOTANIM_BLOOD_BOLT_IMPACT);
        when(impactSpot.getStartCycle()).thenReturn(gameCycle.get());
        localSpotAnims.add(impactSpot);
        GraphicChanged localImpactGfx = new GraphicChanged();
        localImpactGfx.setActor(local);
        plugin.onGraphicChanged(localImpactGfx);
        assertEquals(0, plugin.getDrakanMagicThreatTicks());
        assertTrue("Expected immediate Protect from Melee snap back on SPOTANIM_BLOOD_BOLT_IMPACT",
                activePrayers.contains(Rs2PrayerEnum.PROTECT_MELEE));
        liveProjectiles.remove(boltGraphic);
        localSpotAnims.clear();

        // 6. Multi-bolt volley: Bolt 1 impact graphic + hitsplat on same tick resolve ONLY Bolt 1, keeping PROTECT_MAGIC for Bolt 2
        serverTick.incrementAndGet();
        gameCycle.addAndGet(30);
        nowMs.addAndGet(600L);
        plugin.onGameTick(new GameTick());
        Projectile volley1 = mock(Projectile.class);
        AtomicInteger volley1Rem = new AtomicInteger(35);
        when(volley1.getId()).thenReturn(SpotanimID.VFX_BLOOD_BOLT_PROJECTILE_LEFT02);
        when(volley1.getTargetActor()).thenReturn(local);
        when(volley1.getRemainingCycles()).thenAnswer(inv -> volley1Rem.get());
        Projectile volley2 = mock(Projectile.class);
        AtomicInteger volley2Rem = new AtomicInteger(65);
        when(volley2.getId()).thenReturn(SpotanimID.VFX_BLOOD_BOLT_PROJECTILE_RIGHT02);
        when(volley2.getTargetActor()).thenReturn(local);
        when(volley2.getRemainingCycles()).thenAnswer(inv -> volley2Rem.get());
        liveProjectiles.add(volley1);
        liveProjectiles.add(volley2);
        ProjectileMoved pv1 = new ProjectileMoved();
        pv1.setProjectile(volley1);
        plugin.onProjectileMoved(pv1);
        ProjectileMoved pv2 = new ProjectileMoved();
        pv2.setProjectile(volley2);
        plugin.onProjectileMoved(pv2);
        assertTrue(activePrayers.contains(Rs2PrayerEnum.PROTECT_MAGIC));

        serverTick.incrementAndGet();
        gameCycle.addAndGet(30);
        nowMs.addAndGet(600L);
        volley1Rem.set(5);
        volley2Rem.set(35);
        plugin.onGameTick(new GameTick());
        net.runelite.api.ActorSpotAnim volley1Impact = mock(net.runelite.api.ActorSpotAnim.class);
        when(volley1Impact.getId()).thenReturn(BloodMoonRisesIds.SPOTANIM_BLOOD_BOLT_IMPACT);
        when(volley1Impact.getStartCycle()).thenReturn(gameCycle.get());
        localSpotAnims.add(volley1Impact);
        plugin.onGraphicChanged(localImpactGfx);
        plugin.onHitsplatApplied(blockSplat); // same tick packet batch -> must NOT resolve Bolt 2
        assertTrue("Bolt 2 still in flight -> must keep Protect from Magic active",
                plugin.getDrakanMagicThreatTicks() > 0);
        assertTrue(activePrayers.contains(Rs2PrayerEnum.PROTECT_MAGIC));

        // When Bolt 2 finishes flying (remainingCycles <= 0), onProjectileMoved snaps back to PROTECT_MELEE
        serverTick.incrementAndGet();
        gameCycle.addAndGet(30);
        nowMs.addAndGet(600L);
        plugin.onGameTick(new GameTick());
        volley2Rem.set(0);
        plugin.onProjectileMoved(pv2);
        assertEquals(0, plugin.getDrakanMagicThreatTicks());
        assertTrue(activePrayers.contains(Rs2PrayerEnum.PROTECT_MELEE));
        liveProjectiles.clear();
        localSpotAnims.clear();

        // 7. Normal Drakan melee attack cancels any leftover pre-launch magic timer and immediately enables PROTECT_MELEE
        serverTick.incrementAndGet();
        gameCycle.addAndGet(30);
        nowMs.addAndGet(600L);
        plugin.onGameTick(new GameTick());
        when(drakan.getAnimation()).thenReturn(AnimationID.NPC_LOWERNIEL_DRAKAN_MAGIC_ATTACK01);
        plugin.onAnimationChanged(magicAnim);
        assertTrue(activePrayers.contains(Rs2PrayerEnum.PROTECT_MAGIC));

        serverTick.incrementAndGet();
        gameCycle.addAndGet(30);
        nowMs.addAndGet(600L);
        plugin.onGameTick(new GameTick());
        when(drakan.getAnimation()).thenReturn(AnimationID.NPC_LOWERNIEL_DRAKAN_MELEE_ATTACK01);
        AnimationChanged meleeAnim = new AnimationChanged();
        meleeAnim.setActor(drakan);
        plugin.onAnimationChanged(meleeAnim);
        assertEquals(0, plugin.getDrakanMagicThreatTicks());
        assertTrue(activePrayers.contains(Rs2PrayerEnum.PROTECT_MELEE));
    }

    @FunctionalInterface
    private interface WyrdTriggerAction
    {
        void trigger(BloodMoonRisesPlugin plugin, Client client, NPC wyrd) throws Exception;
    }

    private static void verifyWyrdImmediateTrigger(
            boolean expectBloodPoolRecorded,
            boolean ignoreWorldView,
            WyrdTriggerAction action) throws Exception
    {
        BloodMoonRisesPlugin plugin = new BloodMoonRisesPlugin();
        Client client = mock(Client.class);
        BloodMoonRisesConfig config = new BloodMoonRisesConfig()
        {
            @Override
            public boolean autoOffensivePrayer()
            {
                return true;
            }
        };
        injectField(plugin, "client", client);
        injectField(plugin, "config", config);
        injectField(plugin, "activeEncounter", BloodMoonRisesEncounter.WYRD_FIGHT);

        Set<Rs2PrayerEnum> activePrayers = EnumSet.of(Rs2PrayerEnum.PROTECT_MELEE, Rs2PrayerEnum.PIETY);
        plugin.prayerToggleAction = p -> {
            if (!activePrayers.add(p))
            {
                activePrayers.remove(p);
            }
        };
        plugin.clockMillis = () -> 10_000L;

        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
        when(client.getTickCount()).thenReturn(50);
        when(client.getBoostedSkillLevel(Skill.HITPOINTS)).thenReturn(99);
        when(client.getBoostedSkillLevel(Skill.PRAYER)).thenReturn(70);
        Player local = mock(Player.class);
        when(client.getLocalPlayer()).thenReturn(local);
        when(client.isPrayerActive(Prayer.PROTECT_FROM_MELEE))
                .thenAnswer(inv -> activePrayers.contains(Rs2PrayerEnum.PROTECT_MELEE));
        when(client.isPrayerActive(Prayer.PIETY))
                .thenAnswer(inv -> activePrayers.contains(Rs2PrayerEnum.PIETY));
        when(client.getVarbitValue(Rs2PrayerEnum.PROTECT_MELEE.getVarbit()))
                .thenAnswer(inv -> activePrayers.contains(Rs2PrayerEnum.PROTECT_MELEE) ? 1 : 0);
        when(client.getVarbitValue(Rs2PrayerEnum.PIETY.getVarbit()))
                .thenAnswer(inv -> activePrayers.contains(Rs2PrayerEnum.PIETY) ? 1 : 0);

        WorldView wv = mock(WorldView.class);
        when(client.getTopLevelWorldView()).thenReturn(wv);
        when(client.getWorldView(anyInt())).thenReturn(wv);
        when(wv.getBaseX()).thenReturn(3456);
        when(wv.getBaseY()).thenReturn(3456);
        when(wv.getPlane()).thenReturn(0);

        NPC wyrd = mock(NPC.class);
        when(wyrd.getId()).thenReturn(NpcID.SAFALAAN_WYRD);
        injectField(plugin, "wyrdNpc", wyrd);

        action.trigger(plugin, client, wyrd);

        assertEquals(WyrdCycleStep.BLOODY_SCREECH, plugin.getWyrdCycleStep());
        assertTrue(plugin.isWyrdBloodPoolPhaseActive());
        assertEquals(OverheadDirective.FORCE_OFF_SCREECH, plugin.getRequiredOverheadDirective());
        assertFalse("PROTECT_MELEE must be disabled immediately", activePrayers.contains(Rs2PrayerEnum.PROTECT_MELEE));
        assertFalse("PIETY must be disabled immediately", activePrayers.contains(Rs2PrayerEnum.PIETY));
        if (expectBloodPoolRecorded)
        {
            assertFalse("Blood pool tile should be tracked", plugin.getWyrdBloodPools().isEmpty());
        }
    }

    @Test
    public void testDeadPlayerSuppressesAutoPrayerToggles() throws Exception
    {
        BloodMoonRisesPlugin plugin = new BloodMoonRisesPlugin();
        Client client = mock(Client.class);
        injectField(plugin, "client", client);
        injectField(plugin, "config", new BloodMoonRisesConfig() {});
        injectField(plugin, "activeEncounter", BloodMoonRisesEncounter.WYRD_FIGHT);

        List<Rs2PrayerEnum> toggles = new ArrayList<>();
        plugin.prayerToggleAction = toggles::add;

        Player local = mock(Player.class);
        when(local.isDead()).thenReturn(true);
        when(client.getLocalPlayer()).thenReturn(local);
        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
        when(client.getTickCount()).thenReturn(120);
        when(client.getBoostedSkillLevel(Skill.HITPOINTS)).thenReturn(0);
        when(client.getBoostedSkillLevel(Skill.PRAYER)).thenReturn(70);
        when(client.getRealSkillLevel(Skill.PRAYER)).thenReturn(77);

        plugin.onGameTick(new GameTick());
        assertTrue("Dead player must not queue prayer toggles", toggles.isEmpty());
    }

    private static void injectField(Object target, String fieldName, Object value) throws Exception
    {
        Field f = target.getClass().getDeclaredField(fieldName);
        f.setAccessible(true);
        f.set(target, value);
    }
}
