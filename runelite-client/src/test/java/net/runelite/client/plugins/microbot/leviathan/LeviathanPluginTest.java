package net.runelite.client.plugins.microbot.leviathan;

import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Menu;
import net.runelite.api.MenuAction;
import net.runelite.api.MenuEntry;
import net.runelite.api.NPC;
import net.runelite.api.Player;
import net.runelite.api.Prayer;
import net.runelite.api.Projectile;
import net.runelite.api.Skill;
import net.runelite.api.SpriteID;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.ProjectileMoved;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.NpcID;
import net.runelite.api.gameval.SpotanimID;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.microbot.leviathan.overlays.LeviathanPrayerHelperOverlay;
import net.runelite.client.plugins.microbot.leviathan.overlays.LeviathanWidgetOverlay;
import net.runelite.client.plugins.microbot.util.prayer.Rs2PrayerEnum;
import org.junit.Test;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class LeviathanPluginTest
{
    @Test
    public void testPluginDescriptorIncludesUserTagAndDefaultConfigAssists()
    {
        PluginDescriptor descriptor = LeviathanPlugin.class.getAnnotation(PluginDescriptor.class);
        assertNotNull(descriptor);
        assertTrue(Arrays.asList(descriptor.tags()).contains("user"));

        LeviathanConfig defaults = new LeviathanConfig() {};
        assertTrue(defaults.autoSwitchPrayers());
        assertTrue(defaults.autoOffensivePrayer());
        assertTrue(defaults.autoDisablePrayersOnKill());
        assertTrue(defaults.shiftClickWalkHere());
    }

    @Test
    public void testVariantDetectionHpEstimationAndEnrageThreshold()
    {
        assertEquals(LeviathanVariant.QUEST, LeviathanVariant.fromNpcId(NpcID.LEVIATHAN_QUEST));
        assertEquals(LeviathanVariant.QUEST, LeviathanVariant.fromNpcId(NpcID.LEVIATHAN_CUTSCENE));
        assertEquals(LeviathanVariant.QUEST, LeviathanVariant.fromNpcId(NpcID.LEVIATHAN_CUTSCENE_FAKE));
        assertEquals(LeviathanVariant.NORMAL, LeviathanVariant.fromNpcId(NpcID.LEVIATHAN));

        assertEquals(720, LeviathanVariant.QUEST.getMaxHp());
        assertEquals(144, LeviathanVariant.QUEST.getEnrageHpThreshold());
        assertEquals(15, LeviathanVariant.QUEST.getStunTicks());
        assertEquals(5, LeviathanVariant.QUEST.getPathfinderAoeSize());

        assertEquals(900, LeviathanVariant.NORMAL.getMaxHp());
        assertEquals(180, LeviathanVariant.NORMAL.getEnrageHpThreshold());

        assertEquals(2700, LeviathanVariant.AWAKENED.getMaxHp());
        assertEquals(540, LeviathanVariant.AWAKENED.getEnrageHpThreshold());
        assertEquals(8, LeviathanVariant.AWAKENED.getStunTicks());
        assertEquals(7, LeviathanVariant.AWAKENED.getPathfinderAoeSize());
        assertEquals(1, LeviathanVariant.AWAKENED.getEnrageAttackSpeedTicks());

        assertEquals(-1, LeviathanVariant.QUEST.estimateHp(-1, 30));
        assertEquals(-1, LeviathanVariant.QUEST.estimateHp(10, 0));
        assertEquals(360, LeviathanVariant.QUEST.estimateHp(15, 30));

        assertFalse(LeviathanVariant.QUEST.isEnraged(0.0));
        assertFalse(LeviathanVariant.QUEST.isEnraged(0.25));
        assertTrue(LeviathanVariant.QUEST.isEnraged(0.20));
        assertTrue(LeviathanVariant.NORMAL.isEnraged(0.15));
    }

    @Test
    public void testProjectileMappingAndOrderedOrbQueue()
    {
        assertEquals(Prayer.PROTECT_FROM_MAGIC, LeviathanPlugin.prayerForProjectileId(SpotanimID.VFX_LEVIATHAN_01_PROJECTILE_MAGIC_01));
        assertEquals(Prayer.PROTECT_FROM_MAGIC, LeviathanPlugin.prayerForProjectileId(SpotanimID.VFX_LEVIATHAN_01_PROJECTILE_MAGIC_01_SMALL));
        assertEquals(Prayer.PROTECT_FROM_MISSILES, LeviathanPlugin.prayerForProjectileId(SpotanimID.VFX_LEVIATHAN_01_PROJECTILE_RANGED_01));
        assertEquals(Prayer.PROTECT_FROM_MISSILES, LeviathanPlugin.prayerForProjectileId(SpotanimID.VFX_LEVIATHAN_01_PROJECTILE_RANGED_01_SMALL));
        assertEquals(Prayer.PROTECT_FROM_MELEE, LeviathanPlugin.prayerForProjectileId(SpotanimID.VFX_LEVIATHAN_01_PROJECTILE_MELEE_01));
        assertNull(LeviathanPlugin.prayerForProjectileId(999999));

        List<LeviathanPlugin.IncomingOrbThreat> ordered = LeviathanPlugin.getOrderedIncomingOrbs(Arrays.asList(
                new LeviathanPlugin.IncomingOrbThreat(Prayer.PROTECT_FROM_MELEE, 90, 2),
                new LeviathanPlugin.IncomingOrbThreat(Prayer.PROTECT_FROM_MAGIC, 30, 0),
                new LeviathanPlugin.IncomingOrbThreat(Prayer.PROTECT_FROM_MISSILES, 60, 1),
                new LeviathanPlugin.IncomingOrbThreat(Prayer.PROTECT_FROM_MISSILES, 0, 3)
        ));
        assertEquals(3, ordered.size());
        assertEquals(Prayer.PROTECT_FROM_MAGIC, ordered.get(0).getPrayer());
        assertEquals(Prayer.PROTECT_FROM_MISSILES, ordered.get(1).getPrayer());
        assertEquals(Prayer.PROTECT_FROM_MELEE, ordered.get(2).getPrayer());

        // Earliest-impact orb takes priority
        assertEquals(
                Prayer.PROTECT_FROM_MAGIC,
                LeviathanPlugin.resolveRequiredOverheadPrayer(true, ordered, false, LeviathanPhase.VOLLEY, Prayer.PROTECT_FROM_MISSILES)
        );

        // Melee bite fallback when standing next to pool and unstunned without active orbs
        assertEquals(
                Prayer.PROTECT_FROM_MELEE,
                LeviathanPlugin.resolveRequiredOverheadPrayer(true, Collections.emptyList(), true, LeviathanPhase.VOLLEY, Prayer.PROTECT_FROM_MAGIC)
        );

        // Stunned phase does not force melee bite fallback
        assertEquals(
                Prayer.PROTECT_FROM_MAGIC,
                LeviathanPlugin.resolveRequiredOverheadPrayer(true, Collections.emptyList(), true, LeviathanPhase.STUNNED, Prayer.PROTECT_FROM_MAGIC)
        );

        assertNull(LeviathanPlugin.resolveRequiredOverheadPrayer(false, ordered, true, LeviathanPhase.VOLLEY, Prayer.PROTECT_FROM_MAGIC));
    }

    @Test
    public void testShouldToggleOverheadAndOffensivePrayerResolution()
    {
        assertTrue(LeviathanPlugin.shouldToggleOverhead(Prayer.PROTECT_FROM_MAGIC, null, 45, 40));
        assertTrue(LeviathanPlugin.shouldToggleOverhead(Prayer.PROTECT_FROM_MISSILES, Prayer.PROTECT_FROM_MAGIC, 45, 40));
        // Anti-double-toggle guard prevents toggling the same prayer twice in a single tick
        assertFalse(LeviathanPlugin.shouldToggleOverhead(Prayer.PROTECT_FROM_MAGIC, Prayer.PROTECT_FROM_MAGIC, 45, 40));
        // Level & prayer-point guards
        assertFalse(LeviathanPlugin.shouldToggleOverhead(Prayer.PROTECT_FROM_MAGIC, null, 36, 40));
        assertFalse(LeviathanPlugin.shouldToggleOverhead(Prayer.PROTECT_FROM_MAGIC, null, 45, 0));

        assertEquals(
                LeviathanConfig.OffensivePrayerMode.RANGED,
                LeviathanPlugin.resolveOffensivePrayerStyle(LeviathanConfig.OffensivePrayerMode.AUTO_WEAPON, "Bow of faerdhinen")
        );
        assertEquals(
                LeviathanConfig.OffensivePrayerMode.RANGED,
                LeviathanPlugin.resolveOffensivePrayerStyle(LeviathanConfig.OffensivePrayerMode.AUTO_WEAPON, "Zaryte crossbow")
        );
        assertEquals(
                LeviathanConfig.OffensivePrayerMode.MAGIC,
                LeviathanPlugin.resolveOffensivePrayerStyle(LeviathanConfig.OffensivePrayerMode.AUTO_WEAPON, "Tumeken's shadow")
        );
        assertEquals(
                LeviathanConfig.OffensivePrayerMode.MAGIC,
                LeviathanPlugin.resolveOffensivePrayerStyle(LeviathanConfig.OffensivePrayerMode.AUTO_WEAPON, "Thammaron's sceptre")
        );
        assertEquals(
                LeviathanConfig.OffensivePrayerMode.RANGED,
                LeviathanPlugin.resolveOffensivePrayerStyle(LeviathanConfig.OffensivePrayerMode.RANGED, "Tumeken's shadow")
        );
    }

    @Test
    public void testShiftClickWalkHereMenuSwapAndOverlayMappings()
    {
        Menu root = mock(Menu.class);
        MenuEntry walkEntry = mock(MenuEntry.class);
        MenuEntry examineEntry = mock(MenuEntry.class);
        MenuEntry attackEntry = mock(MenuEntry.class);
        NPC leviNpc = mock(NPC.class);

        when(walkEntry.getType()).thenReturn(MenuAction.WALK);
        when(examineEntry.getType()).thenReturn(MenuAction.EXAMINE_NPC);
        when(attackEntry.getType()).thenReturn(MenuAction.NPC_SECOND_OPTION);
        when(attackEntry.getNpc()).thenReturn(leviNpc);
        when(leviNpc.getId()).thenReturn(NpcID.LEVIATHAN_QUEST);

        MenuEntry[] entries = new MenuEntry[]{walkEntry, examineEntry, attackEntry};
        when(root.getMenuEntries()).thenReturn(entries);

        assertTrue(LeviathanPlugin.swapWalkHereOverLeviathan(root));
        assertEquals(walkEntry, entries[2]);
        assertEquals(attackEntry, entries[0]);
        verify(root).setMenuEntries(entries);

        assertTrue(LeviathanPlugin.isLeviathanMenuTarget("<col=ffff00>The Leviathan</col>  (level-593)"));
        assertFalse(LeviathanPlugin.isLeviathanMenuTarget("Abyssal pathfinder"));

        assertEquals(Rs2PrayerEnum.PROTECT_MELEE, LeviathanPlugin.toRs2PrayerEnum(Prayer.PROTECT_FROM_MELEE));
        assertEquals(Rs2PrayerEnum.PROTECT_RANGE, LeviathanPlugin.toRs2PrayerEnum(Prayer.PROTECT_FROM_MISSILES));
        assertEquals(Rs2PrayerEnum.PROTECT_MAGIC, LeviathanPlugin.toRs2PrayerEnum(Prayer.PROTECT_FROM_MAGIC));
        assertNull(LeviathanPlugin.toRs2PrayerEnum(Prayer.SMITE));

        assertEquals(SpriteID.PRAYER_PROTECT_FROM_MELEE, LeviathanPrayerHelperOverlay.prayerToSpriteId(Prayer.PROTECT_FROM_MELEE));
        assertEquals(SpriteID.PRAYER_PROTECT_FROM_MISSILES, LeviathanPrayerHelperOverlay.prayerToSpriteId(Prayer.PROTECT_FROM_MISSILES));
        assertEquals(SpriteID.PRAYER_PROTECT_FROM_MAGIC, LeviathanPrayerHelperOverlay.prayerToSpriteId(Prayer.PROTECT_FROM_MAGIC));

        assertEquals(InterfaceID.Prayerbook.PRAYER13, LeviathanWidgetOverlay.prayerToComponentId(Prayer.PROTECT_FROM_MAGIC));
        assertEquals(InterfaceID.Prayerbook.PRAYER14, LeviathanWidgetOverlay.prayerToComponentId(Prayer.PROTECT_FROM_MISSILES));
        assertEquals(InterfaceID.Prayerbook.PRAYER15, LeviathanWidgetOverlay.prayerToComponentId(Prayer.PROTECT_FROM_MELEE));
    }

    @Test
    public void testOrbDebouncerSwitchesDistinctOrbsImmediatelyAndSkipsDeadPlayer() throws Exception
    {
        LeviathanPlugin plugin = new LeviathanPlugin();
        Client client = mock(Client.class);
        Player local = mock(Player.class);
        when(local.isDead()).thenReturn(false);
        when(client.getLocalPlayer()).thenReturn(local);
        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
        when(client.getTickCount()).thenReturn(500);
        when(client.getBoostedSkillLevel(Skill.HITPOINTS)).thenReturn(99);
        when(client.getBoostedSkillLevel(Skill.PRAYER)).thenReturn(70);
        when(client.getRealSkillLevel(Skill.PRAYER)).thenReturn(70);

        setField(plugin, "client", client);
        setField(plugin, "config", new LeviathanConfig() {});
        setField(plugin, "inLeviathanArena", true);
        setField(plugin, "inActiveFight", true);

        NPC leviathan = mock(NPC.class);
        when(leviathan.getId()).thenReturn(NpcID.LEVIATHAN);
        when(leviathan.getAnimation()).thenReturn(-1);
        setField(plugin, "leviathanNpc", leviathan);
        net.runelite.api.WorldView wv = mock(net.runelite.api.WorldView.class);
        @SuppressWarnings("unchecked")
        net.runelite.api.Deque<net.runelite.api.GraphicsObject> emptyGfx = mock(net.runelite.api.Deque.class);
        when(emptyGfx.iterator()).thenReturn(Collections.emptyIterator());
        when(wv.getGraphicsObjects()).thenReturn(emptyGfx);
        when(client.getTopLevelWorldView()).thenReturn(wv);
        @SuppressWarnings("unchecked")
        net.runelite.api.Deque<Projectile> emptyProjectiles = mock(net.runelite.api.Deque.class);
        when(emptyProjectiles.iterator()).thenReturn(Collections.emptyIterator());
        when(client.getProjectiles()).thenReturn(emptyProjectiles);

        List<Rs2PrayerEnum> toggles = new ArrayList<>();
        AtomicLong nowMs = new AtomicLong(10_000L);
        plugin.getPrayerDebouncer().setToggleActionForTest(toggles::add);
        plugin.getPrayerDebouncer().setClockForTest(nowMs::get);
        plugin.offensivePrayerSelector = mode -> Rs2PrayerEnum.RIGOUR;

        Projectile rangedOrb = mock(Projectile.class);
        when(rangedOrb.getId()).thenReturn(SpotanimID.VFX_LEVIATHAN_01_PROJECTILE_RANGED_01);
        when(rangedOrb.getRemainingCycles()).thenReturn(45);
        ProjectileMoved pmRange = new ProjectileMoved();
        pmRange.setProjectile(rangedOrb);

        // Duplicate client-cycle ProjectileMoved for the same orb toggles only once
        plugin.onProjectileMoved(pmRange);
        plugin.onProjectileMoved(pmRange);
        assertEquals(Collections.singletonList(Rs2PrayerEnum.PROTECT_RANGE), toggles);

        // Closer magic orb on the same tick switches immediately to PROTECT_MAGIC
        Projectile magicOrb = mock(Projectile.class);
        when(magicOrb.getId()).thenReturn(SpotanimID.VFX_LEVIATHAN_01_PROJECTILE_MAGIC_01);
        when(magicOrb.getRemainingCycles()).thenReturn(15);
        ProjectileMoved pmMagic = new ProjectileMoved();
        pmMagic.setProjectile(magicOrb);
        plugin.onProjectileMoved(pmMagic);
        assertEquals(Arrays.asList(Rs2PrayerEnum.PROTECT_RANGE, Rs2PrayerEnum.PROTECT_MAGIC), toggles);

        // Dead player suppresses toggles
        toggles.clear();
        when(local.isDead()).thenReturn(true);
        when(client.getBoostedSkillLevel(Skill.HITPOINTS)).thenReturn(0);
        plugin.onGameTick(new GameTick());
        assertTrue(toggles.isEmpty());
    }

    private static void setField(Object target, String name, Object value) throws Exception
    {
        Field f = target.getClass().getDeclaredField(name);
        f.setAccessible(true);
        f.set(target, value);
    }
}
