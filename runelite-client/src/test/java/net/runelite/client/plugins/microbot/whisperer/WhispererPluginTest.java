package net.runelite.client.plugins.microbot.whisperer;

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
import net.runelite.api.gameval.ObjectID1;
import net.runelite.api.gameval.SpotanimID;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.microbot.util.magic.Rs2Spellbook;
import net.runelite.client.plugins.microbot.util.magic.thralls.Rs2Thrall;
import net.runelite.client.plugins.microbot.util.magic.thralls.ThrallType;
import net.runelite.client.plugins.microbot.util.prayer.Rs2PrayerEnum;
import net.runelite.client.plugins.microbot.whisperer.overlays.WhispererFlashOverlay;
import net.runelite.client.plugins.microbot.whisperer.overlays.WhispererHudOverlay;
import net.runelite.client.plugins.microbot.whisperer.overlays.WhispererPrayerHelperOverlay;
import net.runelite.client.plugins.microbot.whisperer.overlays.WhispererSceneOverlay;
import net.runelite.client.plugins.microbot.whisperer.overlays.WhispererWidgetOverlay;
import net.runelite.client.ui.overlay.OverlayManager;
import org.junit.Test;
import org.mockito.ArgumentCaptor;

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
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class WhispererPluginTest
{
    @Test
    public void testPluginDescriptorIncludesUserTagAndDefaultConfigAssists()
    {
        PluginDescriptor descriptor = WhispererPlugin.class.getAnnotation(PluginDescriptor.class);
        assertNotNull(descriptor);
        assertTrue(Arrays.asList(descriptor.tags()).contains("user"));

        WhispererConfig defaults = new WhispererConfig() {};
        assertTrue(defaults.autoSwitchPrayers());
        assertTrue(defaults.autoOffensivePrayer());
        assertTrue(defaults.autoDisablePrayersOnKill());
        assertTrue(defaults.autoCastThrall());
        assertTrue(defaults.shiftClickWalkHere());
    }

    @Test
    public void testVariantDetectionAndHpEstimation()
    {
        assertEquals(WhispererVariant.QUEST, WhispererVariant.fromNpcId(NpcID.WHISPERER_QUEST));
        assertEquals(WhispererVariant.QUEST, WhispererVariant.fromNpcId(NpcID.WHISPERER_MELEE_QUEST));
        assertEquals(WhispererVariant.NORMAL, WhispererVariant.fromNpcId(NpcID.WHISPERER));
        assertEquals(WhispererVariant.NORMAL, WhispererVariant.fromNpcId(NpcID.WHISPERER_MELEE));

        assertEquals(WhispererVariant.QUEST, WhispererVariant.resolveEffectiveVariant(NpcID.WHISPERER_QUEST, true, true));
        assertEquals(WhispererVariant.AWAKENED, WhispererVariant.resolveEffectiveVariant(NpcID.WHISPERER, true, false));
        assertEquals(WhispererVariant.AWAKENED, WhispererVariant.resolveEffectiveVariant(NpcID.WHISPERER, false, true));
        assertEquals(WhispererVariant.NORMAL, WhispererVariant.resolveEffectiveVariant(NpcID.WHISPERER, false, false));

        assertEquals(660, WhispererVariant.QUEST.getMaxHp());
        assertEquals(900, WhispererVariant.NORMAL.getMaxHp());
        assertEquals(2700, WhispererVariant.AWAKENED.getMaxHp());
        assertEquals(450, WhispererVariant.NORMAL.estimateHp(15, 30));
        assertEquals(-1, WhispererVariant.NORMAL.estimateHp(-1, 30));
    }

    @Test
    public void testCorruptedSeedClassificationAndSoulChants()
    {
        // Verified cache mapping: 47575 = Light Green (safe), 47573 = Dark Green (danger), 47574 = Real World
        assertEquals(
                WhispererPlugin.CorruptedSeedType.LIGHT_GREEN,
                WhispererPlugin.classifyCorruptedSeedObject(ObjectID1.WHISPERER_SEED_REGULAR_REALM_WEAK)
        );
        assertEquals(
                WhispererPlugin.CorruptedSeedType.DARK_GREEN,
                WhispererPlugin.classifyCorruptedSeedObject(ObjectID1.WHISPERER_SEED_SHADOW_REALM_WEAK)
        );
        assertEquals(
                WhispererPlugin.CorruptedSeedType.REAL_WORLD,
                WhispererPlugin.classifyCorruptedSeedObject(ObjectID1.WHISPERER_SEED_SHADOW_REALM_DANGER)
        );
        assertNull(WhispererPlugin.classifyCorruptedSeedObject(999999));

        assertEquals(WhispererPhase.SoulType.VITA, WhispererPhase.SoulType.fromOverheadText("Vita!"));
        assertEquals(WhispererPhase.SoulType.SANITAS, WhispererPhase.SoulType.fromOverheadText("Sanitas!"));
        assertEquals(WhispererPhase.SoulType.ORATIO, WhispererPhase.SoulType.fromOverheadText("Oratio!"));
        assertEquals(WhispererPhase.SoulType.MORS, WhispererPhase.SoulType.fromOverheadText("Mors!"));
        assertEquals(WhispererPhase.SoulType.UNKNOWN, WhispererPhase.SoulType.fromOverheadText(""));
    }

    @Test
    public void testProjectileMappingQueueSortingAndPrayerResolution()
    {
        assertEquals(Prayer.PROTECT_FROM_MAGIC, WhispererPlugin.prayerForProjectileId(SpotanimID.PROJ_WHISPERER_01_MAGIC_01));
        assertEquals(Prayer.PROTECT_FROM_MISSILES, WhispererPlugin.prayerForProjectileId(SpotanimID.PROJ_WHISPERER_01_RANGED_01));
        assertNull(WhispererPlugin.prayerForProjectileId(SpotanimID.WHISPERER_ENTANGLE_TRAVEL));

        List<WhispererPlugin.IncomingProjectileThreat> ordered = WhispererPlugin.getOrderedIncomingProjectiles(Arrays.asList(
                new WhispererPlugin.IncomingProjectileThreat(Prayer.PROTECT_FROM_MISSILES, 90, 2),
                new WhispererPlugin.IncomingProjectileThreat(Prayer.PROTECT_FROM_MAGIC, 30, 0),
                new WhispererPlugin.IncomingProjectileThreat(Prayer.PROTECT_FROM_MISSILES, 60, 1),
                new WhispererPlugin.IncomingProjectileThreat(Prayer.PROTECT_FROM_MAGIC, 0, 3)
        ));
        assertEquals(3, ordered.size());
        assertEquals(Prayer.PROTECT_FROM_MAGIC, ordered.get(0).getPrayer());
        assertEquals(Prayer.PROTECT_FROM_MISSILES, ordered.get(1).getPrayer());
        assertEquals(Prayer.PROTECT_FROM_MISSILES, ordered.get(2).getPrayer());

        // Earliest projectile wins
        assertEquals(
                Prayer.PROTECT_FROM_MAGIC,
                WhispererPlugin.resolveRequiredOverheadPrayer(true, ordered, false, WhispererPhase.VOLLEY, WhispererVariant.NORMAL, Prayer.PROTECT_FROM_MISSILES)
        );

        // Melee fallback outside specials
        assertEquals(
                Prayer.PROTECT_FROM_MELEE,
                WhispererPlugin.resolveRequiredOverheadPrayer(true, Collections.emptyList(), true, WhispererPhase.VOLLEY, WhispererVariant.NORMAL, Prayer.PROTECT_FROM_MAGIC)
        );

        // Specials conserve prayer when no volleys are active
        assertNull(WhispererPlugin.resolveRequiredOverheadPrayer(true, Collections.emptyList(), false, WhispererPhase.CORRUPTED_SEEDS, WhispererVariant.NORMAL, Prayer.PROTECT_FROM_MAGIC));
        assertNull(WhispererPlugin.resolveRequiredOverheadPrayer(true, Collections.emptyList(), true, WhispererPhase.SCREECH, WhispererVariant.NORMAL, Prayer.PROTECT_FROM_MAGIC));

        // Enrage defaults: Quest/Normal start Missiles, Awakened starts Magic
        assertEquals(
                Prayer.PROTECT_FROM_MISSILES,
                WhispererPlugin.resolveRequiredOverheadPrayer(true, Collections.emptyList(), false, WhispererPhase.ENRAGE, WhispererVariant.QUEST, null)
        );
        assertEquals(
                Prayer.PROTECT_FROM_MAGIC,
                WhispererPlugin.resolveRequiredOverheadPrayer(true, Collections.emptyList(), false, WhispererPhase.ENRAGE, WhispererVariant.AWAKENED, null)
        );

        assertNull(WhispererPlugin.resolveRequiredOverheadPrayer(false, ordered, false, WhispererPhase.VOLLEY, WhispererVariant.NORMAL, Prayer.PROTECT_FROM_MAGIC));
    }

    @Test
    public void testAntiDoubleToggleWeaponStyleThrallsAndFreezeSpell()
    {
        assertFalse(WhispererPlugin.shouldToggleOverhead(Prayer.PROTECT_FROM_MAGIC, Prayer.PROTECT_FROM_MAGIC, 99, 50));
        assertFalse(WhispererPlugin.shouldToggleOverhead(Prayer.PROTECT_FROM_MAGIC, null, 99, 0));
        assertFalse(WhispererPlugin.shouldToggleOverhead(Prayer.PROTECT_FROM_MAGIC, null, 30, 30));
        assertTrue(WhispererPlugin.shouldToggleOverhead(Prayer.PROTECT_FROM_MISSILES, Prayer.PROTECT_FROM_MAGIC, 40, 40));

        assertEquals(Rs2PrayerEnum.PROTECT_MAGIC, WhispererPlugin.toRs2PrayerEnum(Prayer.PROTECT_FROM_MAGIC));
        assertEquals(Rs2PrayerEnum.PROTECT_RANGE, WhispererPlugin.toRs2PrayerEnum(Prayer.PROTECT_FROM_MISSILES));
        assertEquals(Rs2PrayerEnum.PROTECT_MELEE, WhispererPlugin.toRs2PrayerEnum(Prayer.PROTECT_FROM_MELEE));

        assertEquals(
                WhispererConfig.OffensivePrayerMode.MAGIC,
                WhispererPlugin.resolveOffensivePrayerStyle(WhispererConfig.OffensivePrayerMode.AUTO_WEAPON, "Tumeken's shadow")
        );
        assertEquals(
                WhispererConfig.OffensivePrayerMode.RANGED,
                WhispererPlugin.resolveOffensivePrayerStyle(WhispererConfig.OffensivePrayerMode.AUTO_WEAPON, "Venator bow")
        );
        assertEquals(
                WhispererConfig.OffensivePrayerMode.RANGED,
                WhispererPlugin.resolveOffensivePrayerStyle(WhispererConfig.OffensivePrayerMode.AUTO_WEAPON, "Toxic blowpipe")
        );

        assertTrue(WhispererPlugin.shouldAttemptThrallCast(true, false, false, Rs2Spellbook.ARCEUUS.getValue(), true, 10, 5));
        assertFalse(WhispererPlugin.shouldAttemptThrallCast(true, false, false, Rs2Spellbook.ARCEUUS.getValue(), true, 10, 8));
        assertFalse(WhispererPlugin.shouldAttemptThrallCast(true, false, true, Rs2Spellbook.ARCEUUS.getValue(), true, 10, 0));
        assertFalse(WhispererPlugin.shouldAttemptThrallCast(true, false, false, Rs2Spellbook.ANCIENT.getValue(), true, 10, 0));

        assertEquals(Rs2Thrall.GREATER_GHOST, WhispererPlugin.resolveBestThrall(ThrallType.MAGIC, 99, 50, t -> true));
        assertEquals(Rs2Thrall.SUPERIOR_GHOST, WhispererPlugin.resolveBestThrall(ThrallType.MAGIC, 60, 5, t -> true));
        assertEquals(InterfaceID.MagicSpellbook.RESURRECT_GREATER_GHOST, WhispererPlugin.thrallToComponentId(Rs2Thrall.GREATER_GHOST));

        assertEquals(InterfaceID.MagicSpellbook.ICE_BARRAGE, WhispererWidgetOverlay.resolveBestBindSpellComponentId(Rs2Spellbook.ANCIENT.getValue(), 94));
        assertEquals(InterfaceID.MagicSpellbook.ENTANGLE, WhispererWidgetOverlay.resolveBestBindSpellComponentId(Rs2Spellbook.MODERN.getValue(), 85));
        assertEquals(InterfaceID.MagicSpellbook.UNDEAD_GRASP, WhispererWidgetOverlay.resolveBestBindSpellComponentId(Rs2Spellbook.ARCEUUS.getValue(), 80));

        assertEquals(SpriteID.PRAYER_PROTECT_FROM_MAGIC, WhispererPrayerHelperOverlay.prayerToSpriteId(Prayer.PROTECT_FROM_MAGIC));
        assertEquals(InterfaceID.Prayerbook.PRAYER14, WhispererWidgetOverlay.prayerToComponentId(Prayer.PROTECT_FROM_MISSILES));
    }

    @Test
    public void testShiftClickWalkHereSwapOverWhisperer()
    {
        NPC boss = mock(NPC.class);
        when(boss.getId()).thenReturn(NpcID.WHISPERER_QUEST);

        MenuEntry walkEntry = mock(MenuEntry.class);
        when(walkEntry.getType()).thenReturn(MenuAction.WALK);

        MenuEntry attackEntry = mock(MenuEntry.class);
        when(attackEntry.getType()).thenReturn(MenuAction.NPC_SECOND_OPTION);
        when(attackEntry.getNpc()).thenReturn(boss);

        Menu menu = mock(Menu.class);
        when(menu.getMenuEntries()).thenReturn(new MenuEntry[]{walkEntry, attackEntry});

        assertTrue(WhispererPlugin.swapWalkHereOverWhisperer(menu));
        verify(menu).setMenuEntries(new MenuEntry[]{attackEntry, walkEntry});

        assertTrue(WhispererPlugin.isWhispererMenuTarget("<col=ffff00>The Whisperer</col> (level-587)"));
        assertTrue(WhispererPlugin.isWhispererMenuTarget("<col=ffff00>Odd Figure</col>"));
        assertFalse(WhispererPlugin.isWhispererMenuTarget("<col=ffff00>Lost Soul</col>"));
    }

    @Test
    public void testMagicWeaponNameAndClientThreadLifecycleDeferral() throws Exception
    {
        assertTrue(WhispererPlugin.isMagicWeaponName("Tumeken's shadow"));
        assertTrue(WhispererPlugin.isMagicWeaponName("Trident of the swamp"));
        assertTrue(WhispererPlugin.isMagicWeaponName("Eye of Ayak"));
        assertFalse(WhispererPlugin.isMagicWeaponName("Venator bow"));
        assertFalse(WhispererPlugin.isMagicWeaponName(null));

        WhispererPlugin plugin = new WhispererPlugin();
        Client client = mock(Client.class);
        when(client.getGameState()).thenReturn(GameState.LOGIN_SCREEN);
        ClientThread clientThread = mock(ClientThread.class);
        OverlayManager overlayManager = mock(OverlayManager.class);
        WhispererBankInterface bankInterface = mock(WhispererBankInterface.class);
        when(bankInterface.isBankOpen()).thenReturn(true);
        WhispererGrandExchangeInterface geInterface = mock(WhispererGrandExchangeInterface.class);
        when(geInterface.isAtGrandExchange()).thenReturn(true);

        setField(plugin, "client", client);
        setField(plugin, "clientThread", clientThread);
        setField(plugin, "overlayManager", overlayManager);
        setField(plugin, "config", new WhispererConfig() {});
        setField(plugin, "bankInterface", bankInterface);
        setField(plugin, "geInterface", geInterface);
        setField(plugin, "hudOverlay", mock(WhispererHudOverlay.class));
        setField(plugin, "sceneOverlay", mock(WhispererSceneOverlay.class));
        setField(plugin, "prayerHelperOverlay", mock(WhispererPrayerHelperOverlay.class));
        setField(plugin, "widgetOverlay", mock(WhispererWidgetOverlay.class));
        setField(plugin, "flashOverlay", mock(WhispererFlashOverlay.class));

        plugin.startUp();
        verify(bankInterface, never()).init();
        verify(geInterface, never()).init();

        ArgumentCaptor<Runnable> startCaptor = ArgumentCaptor.forClass(Runnable.class);
        verify(clientThread).invokeLater(startCaptor.capture());
        startCaptor.getValue().run();
        verify(bankInterface).init();
        verify(geInterface).init();

        plugin.shutDown();
        verify(bankInterface, never()).destroy();
        verify(geInterface, never()).destroy();

        ArgumentCaptor<Runnable> stopCaptor = ArgumentCaptor.forClass(Runnable.class);
        verify(clientThread, org.mockito.Mockito.times(2)).invokeLater(stopCaptor.capture());
        stopCaptor.getValue().run();
        verify(bankInterface).destroy();
        verify(geInterface).destroy();
    }

    @Test
    public void testAutoPrayerDebouncesVolleyAndSkipsDeadPlayer() throws Exception
    {
        WhispererPlugin plugin = new WhispererPlugin();
        Client client = mock(Client.class);
        Player local = mock(Player.class);
        when(local.isDead()).thenReturn(false);
        when(client.getLocalPlayer()).thenReturn(local);
        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
        when(client.getTickCount()).thenReturn(600);
        when(client.getBoostedSkillLevel(Skill.HITPOINTS)).thenReturn(99);
        when(client.getBoostedSkillLevel(Skill.PRAYER)).thenReturn(70);
        when(client.getRealSkillLevel(Skill.PRAYER)).thenReturn(70);

        setField(plugin, "client", client);
        setField(plugin, "config", new WhispererConfig() {});
        setField(plugin, "inWhispererArena", true);
        setField(plugin, "inActiveFight", true);

        List<Rs2PrayerEnum> toggles = new ArrayList<>();
        AtomicLong nowMs = new AtomicLong(10_000L);
        plugin.getPrayerDebouncer().setToggleActionForTest(toggles::add);
        plugin.getPrayerDebouncer().setClockForTest(nowMs::get);
        plugin.offensivePrayerSelector = mode -> Rs2PrayerEnum.AUGURY;

        Projectile magicOrb = mock(Projectile.class);
        when(magicOrb.getId()).thenReturn(SpotanimID.PROJ_WHISPERER_01_MAGIC_01);
        when(magicOrb.getRemainingCycles()).thenReturn(40);
        ProjectileMoved pm = new ProjectileMoved();
        pm.setProjectile(magicOrb);

        plugin.onProjectileMoved(pm);
        plugin.onProjectileMoved(pm);
        assertEquals(Collections.singletonList(Rs2PrayerEnum.PROTECT_MAGIC), toggles);

        // Closer ranged orb switches immediately to PROTECT_RANGE on the same tick
        Projectile rangedOrb = mock(Projectile.class);
        when(rangedOrb.getId()).thenReturn(SpotanimID.PROJ_WHISPERER_01_RANGED_01);
        when(rangedOrb.getRemainingCycles()).thenReturn(15);
        ProjectileMoved pmRange = new ProjectileMoved();
        pmRange.setProjectile(rangedOrb);
        plugin.onProjectileMoved(pmRange);
        assertEquals(Arrays.asList(Rs2PrayerEnum.PROTECT_MAGIC, Rs2PrayerEnum.PROTECT_RANGE), toggles);

        // Dead player suppresses prayer toggles
        toggles.clear();
        when(local.isDead()).thenReturn(true);
        when(client.getBoostedSkillLevel(Skill.HITPOINTS)).thenReturn(0);
        plugin.onGameTick(new GameTick());
        assertTrue(toggles.isEmpty());
    }

    private static void setField(Object target, String name, Object value) throws Exception
    {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }
}
