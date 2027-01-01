package net.runelite.client.plugins.microbot.tormenteddemons;

import net.runelite.api.Client;
import net.runelite.api.EquipmentInventorySlot;
import net.runelite.api.GameState;
import net.runelite.api.HeadIcon;
import net.runelite.api.InventoryID;
import net.runelite.api.Item;
import net.runelite.api.ItemComposition;
import net.runelite.api.ItemContainer;
import net.runelite.api.Menu;
import net.runelite.api.MenuAction;
import net.runelite.api.MenuEntry;
import net.runelite.api.NPC;
import net.runelite.api.Player;
import net.runelite.api.Prayer;
import net.runelite.api.Projectile;
import net.runelite.api.Skill;
import net.runelite.api.SpriteID;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.AnimationChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.NpcDespawned;
import net.runelite.api.events.NpcSpawned;
import net.runelite.api.events.ProjectileMoved;
import net.runelite.api.gameval.AnimationID;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.NpcID;
import net.runelite.api.gameval.SpotanimID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.plugins.microbot.tormenteddemons.overlays.TormentedDemonPrayerHelperOverlay;
import net.runelite.client.plugins.microbot.tormenteddemons.overlays.TormentedDemonWidgetOverlay;
import net.runelite.client.plugins.microbot.util.magic.Rs2Spellbook;
import net.runelite.client.plugins.microbot.util.magic.thralls.Rs2Thrall;
import net.runelite.client.plugins.microbot.util.magic.thralls.ThrallType;
import net.runelite.client.plugins.microbot.util.menu.NewMenuEntry;
import net.runelite.client.plugins.microbot.util.prayer.Rs2PrayerEnum;
import org.junit.Test;

import java.awt.Rectangle;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class TormentedDemonPluginTest
{
    @Test
    public void testPostFireBombStylePredictionMatrix()
    {
        // Moving toward player always predicts Protect from Melee regardless of previous style
        assertEquals(Prayer.PROTECT_FROM_MELEE,
                TormentedDemonPlugin.predictPostFireBombPrayer(Prayer.PROTECT_FROM_MAGIC, true, false));
        assertEquals(Prayer.PROTECT_FROM_MELEE,
                TormentedDemonPlugin.predictPostFireBombPrayer(Prayer.PROTECT_FROM_MISSILES, true, true));
        assertEquals(Prayer.PROTECT_FROM_MELEE,
                TormentedDemonPlugin.predictPostFireBombPrayer(Prayer.PROTECT_FROM_MELEE, true, false));

        // Before 2 ticks have passed without movement, do not guess off Magic/Ranged yet
        assertNull(TormentedDemonPlugin.predictPostFireBombPrayer(Prayer.PROTECT_FROM_MAGIC, false, false));
        assertNull(TormentedDemonPlugin.predictPostFireBombPrayer(Prayer.PROTECT_FROM_MISSILES, false, false));

        // Stationary confirmed after 2+ ticks: Magic <-> Ranged swap, Melee -> Ranged fallback
        assertEquals(Prayer.PROTECT_FROM_MISSILES,
                TormentedDemonPlugin.predictPostFireBombPrayer(Prayer.PROTECT_FROM_MAGIC, false, true));
        assertEquals(Prayer.PROTECT_FROM_MAGIC,
                TormentedDemonPlugin.predictPostFireBombPrayer(Prayer.PROTECT_FROM_MISSILES, false, true));
        assertEquals(Prayer.PROTECT_FROM_MISSILES,
                TormentedDemonPlugin.predictPostFireBombPrayer(Prayer.PROTECT_FROM_MELEE, false, true));
        assertNull(TormentedDemonPlugin.predictPostFireBombPrayer(null, false, true));
    }

    @Test
    public void testAnimationAndProjectilePrayerMappings()
    {
        assertEquals(Prayer.PROTECT_FROM_MAGIC,
                TormentedDemonPlugin.resolvePrayerFromAnimation(AnimationID.LUC2_UNDEAD_DEMON_FIREY_BALLS));
        assertEquals(Prayer.PROTECT_FROM_MISSILES,
                TormentedDemonPlugin.resolvePrayerFromAnimation(AnimationID.LUC2_UNDEAD_DEMON_SPARE_RIBS));
        assertEquals(Prayer.PROTECT_FROM_MELEE,
                TormentedDemonPlugin.resolvePrayerFromAnimation(AnimationID.LUC2_UNDEAD_DEMON_MELEE));
        assertNull(TormentedDemonPlugin.resolvePrayerFromAnimation(AnimationID.LUC2_UNDEAD_DEMON_EXPLOSION_FIRE));

        assertEquals(Prayer.PROTECT_FROM_MAGIC,
                TormentedDemonPlugin.resolvePrayerFromProjectile(SpotanimID.LUC2_UNDEAD_DEMON_FIREBALL_PROJ));
        assertEquals(Prayer.PROTECT_FROM_MISSILES,
                TormentedDemonPlugin.resolvePrayerFromProjectile(SpotanimID.LUC2_RIB_BONE_SHARD_PROJECTILE));
        assertNull(TormentedDemonPlugin.resolvePrayerFromProjectile(SpotanimID.LUC2_UNDEAD_DEMON_FIREBALL_LARGE_PROJ));

        assertEquals(Rs2PrayerEnum.PROTECT_MAGIC, TormentedDemonPlugin.toRs2PrayerEnum(Prayer.PROTECT_FROM_MAGIC));
        assertEquals(Rs2PrayerEnum.PROTECT_RANGE, TormentedDemonPlugin.toRs2PrayerEnum(Prayer.PROTECT_FROM_MISSILES));
        assertEquals(Rs2PrayerEnum.PROTECT_MELEE, TormentedDemonPlugin.toRs2PrayerEnum(Prayer.PROTECT_FROM_MELEE));

        assertEquals(SpriteID.PRAYER_PROTECT_FROM_MAGIC, TormentedDemonPrayerHelperOverlay.prayerToSpriteId(Prayer.PROTECT_FROM_MAGIC));
        assertEquals(SpriteID.PRAYER_PROTECT_FROM_MISSILES, TormentedDemonPrayerHelperOverlay.prayerToSpriteId(Prayer.PROTECT_FROM_MISSILES));
        assertEquals(SpriteID.PRAYER_PROTECT_FROM_MELEE, TormentedDemonPrayerHelperOverlay.prayerToSpriteId(Prayer.PROTECT_FROM_MELEE));

        assertEquals(InterfaceID.Prayerbook.PRAYER13, TormentedDemonWidgetOverlay.prayerToComponentId(Prayer.PROTECT_FROM_MAGIC));
        assertEquals(InterfaceID.Prayerbook.PRAYER14, TormentedDemonWidgetOverlay.prayerToComponentId(Prayer.PROTECT_FROM_MISSILES));
        assertEquals(InterfaceID.Prayerbook.PRAYER15, TormentedDemonWidgetOverlay.prayerToComponentId(Prayer.PROTECT_FROM_MELEE));
    }

    @Test
    public void testStateDamageSwapShieldAndDefencelessLifecycle()
    {
        NPC demon = mock(NPC.class);
        TormentedDemonState state = new TormentedDemonState(demon);

        // Engage on tick 10 -> Shield Down active for 1 punish hit
        state.onFirstHitEngaged(10);
        assertTrue(state.isInCombatWithPlayer());
        assertTrue(state.isShieldDown());
        assertFalse(state.isDefenceless());
        assertEquals(150, state.getDamageRemainingToPrayerSwap());

        // Same-tick hitsplat does not prematurely clear Shield Down
        state.onPlayerHitConsumedShield(10);
        assertTrue(state.isShieldDown());

        // Punish hit on tick 11 consumes Shield Down
        state.recordDamage(65);
        state.onPlayerHitConsumedShield(11);
        assertFalse(state.isShieldDown());
        assertEquals(65, state.getDamageSincePrayerSwap());
        assertEquals(85, state.getDamageRemainingToPrayerSwap());

        // Cross 150 damage threshold and observe demon overhead swap -> resets damage counter
        state.recordDamage(90);
        assertEquals(0, state.getDamageRemainingToPrayerSwap());
        Set<HeadIcon> newOverheads = EnumSet.of(HeadIcon.MELEE);
        assertTrue(state.onProtectedStylesChanged(newOverheads));
        assertEquals(0, state.getDamageSincePrayerSwap());
        assertEquals(TormentedDemonState.PRAYER_SWAP_PAUSE_TICKS, state.getPostPrayerSwapPauseTicks());

        // 30 ticks into combat -> flames go out (100% Accuracy)
        for (int i = 0; i < TormentedDemonState.DEFENCELESS_TICKS; i++)
        {
            state.onTick();
        }
        assertTrue(state.isDefenceless());
        assertEquals(0, state.getTicksUntilDefenceless());

        // Fire bomb drops shield again while keeping 100% accuracy until first post-bomb player hit
        state.onConfirmedAttack(Prayer.PROTECT_FROM_MAGIC, 40);
        state.onFireBombStarted(42, new WorldPoint(4136, 4372, 0));
        assertTrue(state.isShieldDown());
        assertTrue(state.isAwaitingPostFireBombStyle());
        assertTrue(state.isDefenceless());
        assertEquals(Prayer.PROTECT_FROM_MAGIC, state.getStyleBeforeFireBomb());

        // Post-fire-bomb player hit on tick 44 consumes both Shield Down & carryover 100% accuracy
        state.onPlayerHitConsumedShield(44);
        assertFalse(state.isShieldDown());
        assertFalse(state.isDefenceless());
        assertEquals(TormentedDemonState.DEFENCELESS_TICKS, state.getTicksUntilDefenceless());
    }

    @Test
    public void testAutoThrallEligibilityAndResolution()
    {
        int arceuus = Rs2Spellbook.ARCEUUS.getValue();

        assertTrue(TormentedDemonPlugin.shouldAttemptThrallCast(true, true, false, arceuus, true, 10, 5));
        assertFalse(TormentedDemonPlugin.shouldAttemptThrallCast(false, true, false, arceuus, true, 10, 5));
        assertFalse(TormentedDemonPlugin.shouldAttemptThrallCast(true, false, false, arceuus, true, 10, 5));
        assertFalse(TormentedDemonPlugin.shouldAttemptThrallCast(true, true, true, arceuus, true, 10, 5));
        assertFalse(TormentedDemonPlugin.shouldAttemptThrallCast(true, true, false, Rs2Spellbook.MODERN.getValue(), true, 10, 5));
        assertFalse(TormentedDemonPlugin.shouldAttemptThrallCast(true, true, false, arceuus, false, 10, 5));
        assertFalse(TormentedDemonPlugin.shouldAttemptThrallCast(true, true, false, arceuus, true, 10, 8));

        // Magic Ghost (3rd style for Melee+Ranged) selects highest unlocked tier
        assertEquals(Rs2Thrall.GREATER_GHOST, TormentedDemonPlugin.resolveBestThrall(ThrallType.MAGIC, 76, 10, t -> true));
        assertEquals(Rs2Thrall.SUPERIOR_GHOST, TormentedDemonPlugin.resolveBestThrall(ThrallType.MAGIC, 60, 10, t -> true));
        assertEquals(Rs2Thrall.LESSER_GHOST, TormentedDemonPlugin.resolveBestThrall(ThrallType.MAGIC, 40, 10, t -> true));
        assertNull(TormentedDemonPlugin.resolveBestThrall(ThrallType.MAGIC, 76, 1, t -> true));

        assertEquals(InterfaceID.MagicSpellbook.RESURRECT_GREATER_GHOST, TormentedDemonPlugin.thrallToComponentId(Rs2Thrall.GREATER_GHOST));
        assertEquals(InterfaceID.MagicSpellbook.RESURRECT_GREATER_SKELETON, TormentedDemonPlugin.thrallToComponentId(Rs2Thrall.GREATER_SKELETON));
        assertEquals(InterfaceID.MagicSpellbook.RESURRECT_GREATER_ZOMBIE, TormentedDemonPlugin.thrallToComponentId(Rs2Thrall.GREATER_ZOMBIE));
    }

    @Test
    public void testShiftClickWalkHereSwapOverTormentedDemon()
    {
        NPC tdNpc = mock(NPC.class);
        when(tdNpc.getId()).thenReturn(NpcID.TORMENTED_DEMON_1);

        MenuEntry cancelEntry = mock(MenuEntry.class);
        when(cancelEntry.getType()).thenReturn(MenuAction.CANCEL);

        MenuEntry walkEntry = mock(MenuEntry.class);
        when(walkEntry.getType()).thenReturn(MenuAction.WALK);
        when(walkEntry.getOption()).thenReturn("Walk here");

        MenuEntry attackTdEntry = mock(MenuEntry.class);
        when(attackTdEntry.getType()).thenReturn(MenuAction.NPC_SECOND_OPTION);
        when(attackTdEntry.getNpc()).thenReturn(tdNpc);
        when(attackTdEntry.getTarget()).thenReturn("<col=ffff00>Tormented Demon</col>  (level-450)");

        Menu menu = mock(Menu.class);
        MenuEntry[] entries = new MenuEntry[]{cancelEntry, walkEntry, attackTdEntry};
        when(menu.getMenuEntries()).thenReturn(entries);

        assertTrue(TormentedDemonPlugin.swapWalkHereOverTormentedDemon(menu));
        assertSame(attackTdEntry, entries[1]);
        assertSame(walkEntry, entries[2]);
        verify(menu).setMenuEntries(entries);

        // Non-TD NPC should never be swapped
        NPC otherNpc = mock(NPC.class);
        when(otherNpc.getId()).thenReturn(NpcID.GREATER_DEMON);
        MenuEntry attackOtherEntry = mock(MenuEntry.class);
        when(attackOtherEntry.getType()).thenReturn(MenuAction.NPC_SECOND_OPTION);
        when(attackOtherEntry.getNpc()).thenReturn(otherNpc);
        when(attackOtherEntry.getTarget()).thenReturn("<col=ffff00>Greater demon</col>");

        Menu otherMenu = mock(Menu.class);
        MenuEntry[] otherEntries = new MenuEntry[]{cancelEntry, walkEntry, attackOtherEntry};
        when(otherMenu.getMenuEntries()).thenReturn(otherEntries);

        assertFalse(TormentedDemonPlugin.swapWalkHereOverTormentedDemon(otherMenu));
        verify(otherMenu, never()).setMenuEntries(any());
    }

    @Test
    public void testOverheadDecodingGpFormattingAndHelperTags()
    {
        Set<HeadIcon> decoded = TormentedDemonOverlayUtils.extractProtectedStyles(
                new short[]{(short) HeadIcon.RANGE_MAGE.ordinal(), -1}
        );
        assertEquals(EnumSet.of(HeadIcon.RANGED, HeadIcon.MAGIC), decoded);

        assertEquals("850 gp", TormentedDemonOverlayUtils.formatGp(850));
        assertEquals("450K", TormentedDemonOverlayUtils.formatGp(450_000));
        assertEquals("45.2M", TormentedDemonOverlayUtils.formatGp(45_200_000));
        assertEquals(1_000_000L, TormentedDemonOverlayUtils.computeRatePerHour(500_000L, 1_800_000L));

        NPC demon = mock(NPC.class);
        TormentedDemonState state = new TormentedDemonState(demon);
        assertEquals("FIRE!", TormentedDemonPrayerHelperOverlay.resolveBoxTag(true, state));

        state.onFirstHitEngaged(1);
        assertEquals("SHIELD", TormentedDemonPrayerHelperOverlay.resolveBoxTag(false, state));

        state.onPlayerHitConsumedShield(2);
        state.onDefencelessDetected();
        assertEquals("100%", TormentedDemonPrayerHelperOverlay.resolveBoxTag(false, state));
    }

    @Test
    public void testProjectileMovedAndSameTickCallbacksTogglePrayerOnce() throws Exception
    {
        TormentedDemonPlugin plugin = new TormentedDemonPlugin();
        Client client = mock(Client.class);
        TormentedDemonConfig config = new TormentedDemonConfig()
        {
            @Override
            public boolean autoOffensivePrayer()
            {
                return false;
            }

            @Override
            public boolean autoSwitchGear()
            {
                return false;
            }

            @Override
            public boolean autoCastThrall()
            {
                return false;
            }

            @Override
            public boolean soundAlerts()
            {
                return false;
            }
        };
        injectField(plugin, "client", client);
        injectField(plugin, "config", config);

        List<Rs2PrayerEnum> toggles = new ArrayList<>();
        AtomicLong nowMs = new AtomicLong(10_000L);
        plugin.getPrayerDebouncer().setToggleActionForTest(toggles::add);
        plugin.getPrayerDebouncer().setClockForTest(nowMs::get);

        Player local = mock(Player.class);
        Player otherPlayer = mock(Player.class);
        when(local.isDead()).thenReturn(false);

        NPC demon = mock(NPC.class);
        when(demon.getId()).thenReturn(NpcID.TORMENTED_DEMON_1);
        when(demon.isDead()).thenReturn(false);
        when(demon.getInteracting()).thenReturn(local);
        when(demon.getOverheadSpriteIds()).thenReturn(new short[0]);
        when(demon.getHealthRatio()).thenReturn(30);
        when(demon.getHealthScale()).thenReturn(30);

        NPC otherDemon = mock(NPC.class);
        when(otherDemon.getId()).thenReturn(NpcID.TORMENTED_DEMON_2);
        when(otherDemon.isDead()).thenReturn(false);
        when(otherDemon.getInteracting()).thenReturn(otherPlayer);

        List<NPC> npcs = new ArrayList<>();
        npcs.add(demon);
        npcs.add(otherDemon);

        AtomicInteger serverTick = new AtomicInteger(100);
        AtomicInteger hp = new AtomicInteger(99);
        AtomicInteger activeMagicVarbit = new AtomicInteger(0);
        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
        when(client.getLocalPlayer()).thenReturn(local);
        when(client.getNpcs()).thenReturn(npcs);
        when(client.getTickCount()).thenAnswer(inv -> serverTick.get());
        when(client.getBoostedSkillLevel(Skill.HITPOINTS)).thenAnswer(inv -> hp.get());
        when(client.getBoostedSkillLevel(Skill.PRAYER)).thenReturn(70);
        when(client.getRealSkillLevel(Skill.PRAYER)).thenReturn(70);
        when(client.isPrayerActive(Prayer.PROTECT_FROM_MISSILES)).thenReturn(false);
        when(client.isPrayerActive(Prayer.PROTECT_FROM_MAGIC)).thenAnswer(inv -> activeMagicVarbit.get() == 1);
        when(client.getVarbitValue(Rs2PrayerEnum.PROTECT_MAGIC.getVarbit())).thenAnswer(inv -> activeMagicVarbit.get());

        // 1. Ranged attack animation + 30 repeated ProjectileMoved frames + immediate GameTick
        when(demon.getAnimation()).thenReturn(AnimationID.LUC2_UNDEAD_DEMON_SPARE_RIBS);
        AnimationChanged rangedAnim = new AnimationChanged();
        rangedAnim.setActor(demon);
        plugin.onAnimationChanged(rangedAnim);

        AtomicInteger remainingCycles = new AtomicInteger(40);
        Projectile rangedProj = mock(Projectile.class);
        when(rangedProj.getId()).thenReturn(SpotanimID.LUC2_RIB_BONE_SHARD_PROJECTILE);
        when(rangedProj.getSourceActor()).thenReturn(demon);
        when(rangedProj.getTargetActor()).thenReturn(local);
        when(rangedProj.getRemainingCycles()).thenAnswer(inv -> remainingCycles.get());

        ProjectileMoved pm = new ProjectileMoved();
        pm.setProjectile(rangedProj);
        for (int i = 0; i < 30; i++)
        {
            remainingCycles.set(40 - i);
            nowMs.addAndGet(15L);
            plugin.onProjectileMoved(pm);
        }

        serverTick.incrementAndGet();
        nowMs.addAndGet(2L);
        plugin.onGameTick(new GameTick());
        assertEquals(Collections.singletonList(Rs2PrayerEnum.PROTECT_RANGE), toggles);

        // 2. Immediate style switch to Magic on the same tick succeeds with 0ms delay
        when(demon.getAnimation()).thenReturn(AnimationID.LUC2_UNDEAD_DEMON_FIREY_BALLS);
        AnimationChanged magicAnim = new AnimationChanged();
        magicAnim.setActor(demon);
        plugin.onAnimationChanged(magicAnim);
        assertEquals(2, toggles.size());
        assertEquals(Rs2PrayerEnum.PROTECT_MAGIC, toggles.get(1));
        activeMagicVarbit.set(1);

        // 3. Another player's Tormented Demon does not hijack required prayer or trigger toggles
        when(otherDemon.getAnimation()).thenReturn(AnimationID.LUC2_UNDEAD_DEMON_MELEE);
        AnimationChanged otherAnim = new AnimationChanged();
        otherAnim.setActor(otherDemon);
        plugin.onAnimationChanged(otherAnim);

        Projectile otherProj = mock(Projectile.class);
        when(otherProj.getId()).thenReturn(SpotanimID.LUC2_RIB_BONE_SHARD_PROJECTILE);
        when(otherProj.getSourceActor()).thenReturn(otherDemon);
        when(otherProj.getTargetActor()).thenReturn(otherPlayer);
        when(otherProj.getRemainingCycles()).thenReturn(30);
        ProjectileMoved otherPm = new ProjectileMoved();
        otherPm.setProjectile(otherProj);
        plugin.onProjectileMoved(otherPm);
        assertEquals(Prayer.PROTECT_FROM_MAGIC, plugin.getRequiredOverheadPrayer());
        assertEquals(2, toggles.size());

        // 4. When HP drops to 0, subsequent attacks/ticks produce zero toggles
        hp.set(0);
        activeMagicVarbit.set(0);
        nowMs.addAndGet(1_000L);
        serverTick.incrementAndGet();
        when(demon.getAnimation()).thenReturn(AnimationID.LUC2_UNDEAD_DEMON_SPARE_RIBS);
        plugin.onAnimationChanged(rangedAnim);
        plugin.onGameTick(new GameTick());
        assertEquals(2, toggles.size());

        // 5. Repeated death signals disable an active prayer at most once
        hp.set(99);
        activeMagicVarbit.set(1);
        serverTick.incrementAndGet();
        nowMs.addAndGet(1_000L);
        when(demon.getAnimation()).thenReturn(AnimationID.LUC2_UNDEAD_DEMON_DEATH);
        AnimationChanged deathAnim = new AnimationChanged();
        deathAnim.setActor(demon);
        plugin.onAnimationChanged(deathAnim);
        NpcDespawned despawned = new NpcDespawned(demon);
        plugin.onNpcDespawned(despawned);
        assertEquals(3, toggles.size());
        assertEquals(Rs2PrayerEnum.PROTECT_MAGIC, toggles.get(2));
    }

    @Test
    public void testAutoGearSwitchAndOffensivePrayerOnDemonOverheadChanges() throws Exception
    {
        TormentedDemonPlugin plugin = new TormentedDemonPlugin();
        Client client = mock(Client.class);
        TormentedDemonConfig config = new TormentedDemonConfig()
        {
            @Override
            public boolean autoCastThrall()
            {
                return false;
            }

            @Override
            public boolean soundAlerts()
            {
                return false;
            }
        };
        injectField(plugin, "client", client);
        injectField(plugin, "config", config);

        List<Rs2PrayerEnum> prayerToggles = new ArrayList<>();
        AtomicLong nowMs = new AtomicLong(20_000L);
        plugin.getPrayerDebouncer().setToggleActionForTest(prayerToggles::add);
        plugin.getPrayerDebouncer().setClockForTest(nowMs::get);

        List<TormentedDemonGearSwitcher.EquipAction> gearDispatches = new ArrayList<>();
        plugin.getGearSwitcher().setDispatcherForTest(gearDispatches::add);
        plugin.getGearSwitcher().setClockForTest(nowMs::get);

        plugin.setOffensivePrayerResolverForTest(style -> {
            if (style == TormentedDemonGearClassifier.CombatStyle.MELEE)
            {
                return Rs2PrayerEnum.PIETY;
            }
            if (style == TormentedDemonGearClassifier.CombatStyle.RANGED)
            {
                return Rs2PrayerEnum.RIGOUR;
            }
            return Rs2PrayerEnum.AUGURY;
        });

        Player local = mock(Player.class);
        when(local.isDead()).thenReturn(false);

        NPC demon = mock(NPC.class);
        when(demon.getId()).thenReturn(NpcID.TORMENTED_DEMON_1);
        when(demon.isDead()).thenReturn(false);
        when(demon.getInteracting()).thenReturn(local);
        when(demon.getHealthRatio()).thenReturn(30);
        when(demon.getHealthScale()).thenReturn(30);
        AtomicReference<short[]> demonOverheads = new AtomicReference<>(new short[]{(short) HeadIcon.MELEE.ordinal()});
        when(demon.getOverheadSpriteIds()).thenAnswer(inv -> demonOverheads.get());

        List<NPC> npcs = Collections.singletonList(demon);

        AtomicInteger serverTick = new AtomicInteger(200);
        AtomicInteger hp = new AtomicInteger(99);
        AtomicBoolean widgetSelected = new AtomicBoolean(false);
        AtomicBoolean pietyActive = new AtomicBoolean(false);
        AtomicBoolean rigourActive = new AtomicBoolean(false);

        ItemContainer equipContainer = mock(ItemContainer.class);
        ItemContainer invContainer = mock(ItemContainer.class);
        AtomicReference<Item[]> equipItems = new AtomicReference<>(new Item[14]);
        AtomicReference<Item[]> invItems = new AtomicReference<>(new Item[28]);
        when(equipContainer.getItems()).thenAnswer(inv -> equipItems.get());
        when(invContainer.getItems()).thenAnswer(inv -> invItems.get());

        // Set up initial state: wearing Melee gear, Ranged gear in inventory
        equipItems.get()[EquipmentInventorySlot.WEAPON.getSlotIdx()] = new Item(ItemID.ARCLIGHT, 1);
        equipItems.get()[EquipmentInventorySlot.SHIELD.getSlotIdx()] = new Item(ItemID.INFERNAL_DEFENDER, 1);
        invItems.get()[0] = new Item(ItemID.CRYSTAL_CHESTPLATE_CRWYS, 1);
        invItems.get()[1] = new Item(ItemID.CRYSTAL_PLATELEGS_CRWYS, 1);
        invItems.get()[2] = new Item(ItemID.BOW_OF_FAERDHINEN_INFINITE_CRWYS, 1);
        invItems.get()[3] = new Item(ItemID.AVAS_ASSEMBLER, 1);

        mockItemDef(client, ItemID.ARCLIGHT, "Arclight", "Wield");
        mockItemDef(client, ItemID.INFERNAL_DEFENDER, "Avernic defender", "Wield");
        mockItemDef(client, ItemID.ECLIPSE_MOON_CHESTPLATE, "Eclipse moon chestplate", "Wear");
        mockItemDef(client, ItemID.ECLIPSE_MOON_TASSETS, "Eclipse moon tassets", "Wear");
        mockItemDef(client, ItemID.TZHAAR_CAPE_FIRE, "Fire cape", "Wear");
        mockItemDef(client, ItemID.CRYSTAL_CHESTPLATE_CRWYS, "Crystal body (Crwys)", "Wear");
        mockItemDef(client, ItemID.CRYSTAL_PLATELEGS_CRWYS, "Crystal legs (Crwys)", "Wear");
        mockItemDef(client, ItemID.BOW_OF_FAERDHINEN_INFINITE_CRWYS, "Bow of faerdhinen (c)", "Wield");
        mockItemDef(client, ItemID.AVAS_ASSEMBLER, "Ava's assembler", "Wear");
        mockItemDef(client, ItemID.BARROWS_DHAROK_WEAPON, "Dharok's greataxe", "Wield");
        mockItemDef(client, ItemID.BONE_CLAWS, "Burning claws", "Wield");

        Widget invWidget = mock(Widget.class);
        when(invWidget.isHidden()).thenReturn(false);
        when(client.getWidget(InterfaceID.Inventory.ITEMS)).thenReturn(invWidget);

        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
        when(client.getLocalPlayer()).thenReturn(local);
        when(client.getNpcs()).thenReturn(npcs);
        when(client.getTickCount()).thenAnswer(inv -> serverTick.get());
        when(client.getBoostedSkillLevel(Skill.HITPOINTS)).thenAnswer(inv -> hp.get());
        when(client.getBoostedSkillLevel(Skill.PRAYER)).thenReturn(70);
        when(client.getRealSkillLevel(Skill.PRAYER)).thenReturn(77);
        when(client.isWidgetSelected()).thenAnswer(inv -> widgetSelected.get());
        when(client.getItemContainer(InventoryID.EQUIPMENT)).thenReturn(equipContainer);
        when(client.getItemContainer(InventoryID.INVENTORY)).thenReturn(invContainer);
        when(client.getVarbitValue(Rs2PrayerEnum.PIETY.getVarbit())).thenAnswer(inv -> pietyActive.get() ? 1 : 0);
        when(client.getVarbitValue(Rs2PrayerEnum.RIGOUR.getVarbit())).thenAnswer(inv -> rigourActive.get() ? 1 : 0);

        // Engage demon (spawns with Protect from Melee)
        plugin.onNpcSpawned(new NpcSpawned(demon));
        plugin.onGameTick(new GameTick());

        // Should equip all 4 Ranged pieces and activate Rigour
        assertEquals(4, gearDispatches.size());
        assertEquals(ItemID.CRYSTAL_CHESTPLATE_CRWYS, gearDispatches.get(0).getItemId());
        assertEquals(ItemID.CRYSTAL_PLATELEGS_CRWYS, gearDispatches.get(1).getItemId());
        assertEquals(ItemID.BOW_OF_FAERDHINEN_INFINITE_CRWYS, gearDispatches.get(2).getItemId());
        assertEquals(ItemID.AVAS_ASSEMBLER, gearDispatches.get(3).getItemId());
        assertTrue(prayerToggles.contains(Rs2PrayerEnum.RIGOUR));
        rigourActive.set(true);

        // 2. Next tick (T+1) with unchanged inventory -> 0 duplicate gear clicks
        serverTick.incrementAndGet();
        nowMs.addAndGet(600L);
        plugin.onGameTick(new GameTick());
        assertEquals(4, gearDispatches.size());

        // Simulate Ranged gear now equipped and Melee gear moved to inventory (with Avernic before Arclight!)
        equipItems.set(new Item[14]);
        equipItems.get()[EquipmentInventorySlot.WEAPON.getSlotIdx()] = new Item(ItemID.BOW_OF_FAERDHINEN_INFINITE_CRWYS, 1);
        invItems.set(new Item[28]);
        invItems.get()[0] = new Item(ItemID.INFERNAL_DEFENDER, 1);
        invItems.get()[1] = new Item(ItemID.ECLIPSE_MOON_CHESTPLATE, 1);
        invItems.get()[2] = new Item(ItemID.ECLIPSE_MOON_TASSETS, 1);
        invItems.get()[3] = new Item(ItemID.TZHAAR_CAPE_FIRE, 1);
        invItems.get()[4] = new Item(ItemID.ARCLIGHT, 1);

        // 3. Demon switches overhead to Protect from Missiles -> immediate Melee switch (Arclight before Avernic!) + Piety
        demonOverheads.set(new short[]{(short) HeadIcon.RANGED.ordinal()});
        serverTick.incrementAndGet();
        nowMs.addAndGet(600L);
        plugin.onGameTick(new GameTick());

        assertEquals(9, gearDispatches.size());
        assertEquals(ItemID.ECLIPSE_MOON_CHESTPLATE, gearDispatches.get(4).getItemId());
        assertEquals(ItemID.ECLIPSE_MOON_TASSETS, gearDispatches.get(5).getItemId());
        assertEquals(ItemID.ARCLIGHT, gearDispatches.get(6).getItemId());
        assertEquals(ItemID.TZHAAR_CAPE_FIRE, gearDispatches.get(7).getItemId());
        assertEquals(ItemID.INFERNAL_DEFENDER, gearDispatches.get(8).getItemId());
        assertTrue(prayerToggles.contains(Rs2PrayerEnum.PIETY));
        rigourActive.set(false);
        pietyActive.set(true);

        // 4. Demon switches overhead to Protect from Magic while wearing Ranged -> switches to Melee
        equipItems.set(new Item[14]);
        equipItems.get()[EquipmentInventorySlot.WEAPON.getSlotIdx()] = new Item(ItemID.BOW_OF_FAERDHINEN_INFINITE_CRWYS, 1);
        invItems.set(new Item[28]);
        invItems.get()[0] = new Item(ItemID.ARCLIGHT, 1);
        // First put plugin into RANGED lastTargetStyle via Protect from Melee, then Magic -> Melee
        demonOverheads.set(new short[]{(short) HeadIcon.MELEE.ordinal()});
        invItems.get()[1] = new Item(ItemID.BOW_OF_FAERDHINEN_INFINITE_CRWYS, 1);
        serverTick.incrementAndGet();
        nowMs.addAndGet(600L);
        plugin.onGameTick(new GameTick());
        assertEquals(10, gearDispatches.size());

        demonOverheads.set(new short[]{(short) HeadIcon.MAGIC.ordinal()});
        invItems.set(new Item[28]);
        invItems.get()[0] = new Item(ItemID.ARCLIGHT, 1);
        serverTick.incrementAndGet();
        nowMs.addAndGet(600L);
        plugin.onGameTick(new GameTick());
        assertEquals(11, gearDispatches.size());
        assertEquals(ItemID.ARCLIGHT, gearDispatches.get(10).getItemId());

        // 5. Partial switch retry after >= 2 ticks and >= 1000ms clicks only remaining unequipped piece
        invItems.set(new Item[28]);
        invItems.get()[0] = new Item(ItemID.TZHAAR_CAPE_FIRE, 1);
        serverTick.addAndGet(2);
        nowMs.addAndGet(1_100L);
        plugin.onGameTick(new GameTick());
        assertEquals(12, gearDispatches.size());
        assertEquals(ItemID.TZHAAR_CAPE_FIRE, gearDispatches.get(11).getItemId());

        // 6. Shield Down with Dharok's greataxe equipped defers auto gear switch
        demonOverheads.set(new short[]{(short) HeadIcon.MELEE.ordinal()});
        equipItems.set(new Item[14]);
        equipItems.get()[EquipmentInventorySlot.WEAPON.getSlotIdx()] = new Item(ItemID.BARROWS_DHAROK_WEAPON, 1);
        invItems.set(new Item[28]);
        invItems.get()[0] = new Item(ItemID.BOW_OF_FAERDHINEN_INFINITE_CRWYS, 1);
        plugin.getPrimaryDemonState().onShieldDownSpotanim(serverTick.get());
        serverTick.addAndGet(2);
        nowMs.addAndGet(1_100L);
        plugin.onGameTick(new GameTick());
        assertEquals(12, gearDispatches.size());

        // 7. Widget selected or dead player blocks gear switch
        plugin.getPrimaryDemonState().onShieldRestored();
        widgetSelected.set(true);
        serverTick.addAndGet(2);
        nowMs.addAndGet(1_100L);
        plugin.onGameTick(new GameTick());
        assertEquals(12, gearDispatches.size());
        widgetSelected.set(false);

        // 8. Demon death disables active Piety once
        int togglesBeforeDeath = prayerToggles.size();
        serverTick.incrementAndGet();
        nowMs.addAndGet(1_100L);
        when(demon.getAnimation()).thenReturn(AnimationID.LUC2_UNDEAD_DEMON_DEATH);
        AnimationChanged deathAnim = new AnimationChanged();
        deathAnim.setActor(demon);
        plugin.onAnimationChanged(deathAnim);
        plugin.onNpcDespawned(new NpcDespawned(demon));
        assertEquals(togglesBeforeDeath + 1, prayerToggles.size());
        assertEquals(Rs2PrayerEnum.PIETY, prayerToggles.get(prayerToggles.size() - 1));
    }

    @Test
    public void testDefaultAutoDrinkPrayerConfigAndClassifierCoverage()
    {
        TormentedDemonConfig defaults = new TormentedDemonConfig() {};
        assertTrue(defaults.autoDrinkPrayerPotion());
        assertEquals(20, defaults.autoDrinkPrayerThreshold());

        assertTrue(TormentedDemonGearClassifier.isPrayerRestoreItem(ItemID.SANFEW_SALVE_4_DOSE, "Sanfew serum(4)"));
        assertTrue(TormentedDemonGearClassifier.isPrayerRestoreItem(ItemID.SANFEW_SALVE_1_DOSE, "Sanfew serum(1)"));
        assertTrue(TormentedDemonGearClassifier.isPrayerRestoreItem(ItemID.HUNTER_MIX_MOONMOTH_2DOSE, "Moonlight moth mix (2)"));
        assertTrue(TormentedDemonGearClassifier.isPrayerRestoreItem(ItemID.HUNTER_MIX_MOONMOTH_1DOSE, "Moonlight moth mix (1)"));
        assertTrue(TormentedDemonGearClassifier.isPrayerRestoreItem(999123, "Moonlight moth mix (2)"));
    }

    @Test
    public void testAutoDrinkPrayerPotionFlowCooldownAndSafetyGates() throws Exception
    {
        TormentedDemonPlugin plugin = new TormentedDemonPlugin();
        Client client = mock(Client.class);
        AtomicBoolean autoDrinkEnabled = new AtomicBoolean(true);
        TormentedDemonConfig config = new TormentedDemonConfig()
        {
            @Override
            public boolean autoSwitchPrayers()
            {
                return false;
            }

            @Override
            public boolean autoOffensivePrayer()
            {
                return false;
            }

            @Override
            public boolean autoSwitchGear()
            {
                return false;
            }

            @Override
            public boolean autoCastThrall()
            {
                return false;
            }

            @Override
            public boolean soundAlerts()
            {
                return false;
            }

            @Override
            public boolean autoDrinkPrayerPotion()
            {
                return autoDrinkEnabled.get();
            }
        };
        injectField(plugin, "client", client);
        injectField(plugin, "config", config);

        List<NewMenuEntry> dispatched = new ArrayList<>();
        plugin.getClientInvoker().setInvokeActionForTest((entry, bounds) -> dispatched.add(entry));

        Player local = mock(Player.class);
        when(local.isDead()).thenReturn(false);

        NPC demon = mock(NPC.class);
        when(demon.getId()).thenReturn(NpcID.TORMENTED_DEMON_1);
        when(demon.isDead()).thenReturn(false);
        AtomicReference<Player> demonTarget = new AtomicReference<>(local);
        when(demon.getInteracting()).thenAnswer(inv -> demonTarget.get());
        when(demon.getOverheadSpriteIds()).thenReturn(new short[0]);
        when(demon.getHealthRatio()).thenReturn(30);
        when(demon.getHealthScale()).thenReturn(30);

        List<NPC> npcs = new ArrayList<>();
        npcs.add(demon);

        AtomicInteger serverTick = new AtomicInteger(300);
        AtomicInteger hp = new AtomicInteger(99);
        AtomicInteger currentPrayer = new AtomicInteger(20);
        AtomicInteger maxPrayer = new AtomicInteger(77);
        AtomicBoolean menuOpen = new AtomicBoolean(false);
        AtomicBoolean widgetSelected = new AtomicBoolean(false);

        ItemContainer invContainer = mock(ItemContainer.class);
        AtomicReference<Item[]> invItems = new AtomicReference<>(new Item[28]);
        when(invContainer.getItems()).thenAnswer(inv -> invItems.get());

        invItems.get()[0] = new Item(ItemID._4DOSEPRAYERRESTORE, 1);
        invItems.get()[4] = new Item(ItemID._1DOSEPRAYERRESTORE, 1);
        invItems.get()[5] = new Item(ItemID._1DOSE2RESTORE, 1);

        mockItemDef(client, ItemID._4DOSEPRAYERRESTORE, "Prayer potion(4)", "Drink");
        mockItemDef(client, ItemID._1DOSEPRAYERRESTORE, "Prayer potion(1)", "Drink");
        mockItemDef(client, ItemID._1DOSE2RESTORE, "Super restore(1)", "Drink");

        Widget invWidget = mock(Widget.class);
        when(invWidget.isHidden()).thenReturn(false);
        Widget[] slotWidgets = new Widget[28];
        for (int i = 0; i < 28; i++)
        {
            Widget slotWidget = mock(Widget.class);
            when(slotWidget.getIndex()).thenReturn(i);
            when(slotWidget.isHidden()).thenReturn(false);
            when(slotWidget.getBounds()).thenReturn(new Rectangle(600 + (i % 4) * 36, 220 + (i / 4) * 36, 32, 32));
            when(slotWidget.getActions()).thenReturn(new String[]{null, "Drink", null, null, null, "Drop"});
            slotWidgets[i] = slotWidget;
        }
        when(invWidget.getDynamicChildren()).thenReturn(slotWidgets);
        when(client.getWidget(InterfaceID.Inventory.ITEMS)).thenReturn(invWidget);

        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
        when(client.getLocalPlayer()).thenReturn(local);
        when(client.getNpcs()).thenReturn(npcs);
        when(client.getTickCount()).thenAnswer(inv -> serverTick.get());
        when(client.getBoostedSkillLevel(Skill.HITPOINTS)).thenAnswer(inv -> hp.get());
        when(client.getRealSkillLevel(Skill.HITPOINTS)).thenReturn(99);
        when(client.getBoostedSkillLevel(Skill.PRAYER)).thenAnswer(inv -> currentPrayer.get());
        when(client.getRealSkillLevel(Skill.PRAYER)).thenAnswer(inv -> maxPrayer.get());
        when(client.isMenuOpen()).thenAnswer(inv -> menuOpen.get());
        when(client.isWidgetSelected()).thenAnswer(inv -> widgetSelected.get());
        when(client.getItemContainer(InventoryID.INVENTORY)).thenReturn(invContainer);

        plugin.onNpcSpawned(new NpcSpawned(demon));

        // 1. At exactly 20 prayer (threshold is 20): do not drink
        plugin.onGameTick(new GameTick());
        assertEquals(0, dispatched.size());

        // 2. At 19 prayer (below 20): drinks lowest-dose Prayer potion(1) in slot 4
        currentPrayer.set(19);
        serverTick.incrementAndGet();
        plugin.onGameTick(new GameTick());
        assertEquals(1, dispatched.size());
        NewMenuEntry first = dispatched.get(0);
        assertEquals(MenuAction.CC_OP, first.getType());
        assertEquals("Drink", first.getOption());
        assertEquals(2, first.getIdentifier());
        assertEquals(4, first.getParam0());
        assertEquals(InterfaceID.Inventory.ITEMS, first.getParam1());
        assertEquals(ItemID._1DOSEPRAYERRESTORE, first.getItemId());

        // 3. Cooldown: T+1 and T+2 produce zero duplicate drinks even if prayer stays < 20
        invItems.get()[4] = null;
        serverTick.incrementAndGet();
        plugin.onGameTick(new GameTick());
        serverTick.incrementAndGet();
        plugin.onGameTick(new GameTick());
        assertEquals(1, dispatched.size());

        // 4. T+3 drinks next highest-priority restore (Prayer potion(4) in slot 0 before Super restore(1) in slot 5)
        serverTick.incrementAndGet();
        plugin.onGameTick(new GameTick());
        assertEquals(2, dispatched.size());
        assertEquals(0, dispatched.get(1).getParam0());
        assertEquals(ItemID._4DOSEPRAYERRESTORE, dispatched.get(1).getItemId());

        // 5. Zero-prayer recovery after cooldown drinks Super restore(1) in slot 5
        invItems.get()[0] = null;
        currentPrayer.set(0);
        serverTick.addAndGet(3);
        plugin.onGameTick(new GameTick());
        assertEquals(3, dispatched.size());
        assertEquals(5, dispatched.get(2).getParam0());
        assertEquals(ItemID._1DOSE2RESTORE, dispatched.get(2).getItemId());

        // 6. Reset runtime state clears cooldown so a new session can drink immediately
        invItems.get()[0] = new Item(ItemID._4DOSEPRAYERRESTORE, 1);
        invItems.get()[5] = null;
        plugin.resetRuntimeState();
        plugin.onNpcSpawned(new NpcSpawned(demon));
        currentPrayer.set(18);
        serverTick.incrementAndGet();
        plugin.onGameTick(new GameTick());
        assertEquals(4, dispatched.size());

        // 7. Safety gates block drinking
        serverTick.addAndGet(3);
        autoDrinkEnabled.set(false);
        plugin.onGameTick(new GameTick());
        assertEquals(4, dispatched.size());
        autoDrinkEnabled.set(true);

        hp.set(0);
        plugin.onGameTick(new GameTick());
        assertEquals(4, dispatched.size());
        hp.set(99);

        menuOpen.set(true);
        plugin.onGameTick(new GameTick());
        assertEquals(4, dispatched.size());
        menuOpen.set(false);

        widgetSelected.set(true);
        plugin.onGameTick(new GameTick());
        assertEquals(4, dispatched.size());
        widgetSelected.set(false);

        currentPrayer.set(15);
        maxPrayer.set(15);
        plugin.onGameTick(new GameTick());
        assertEquals(4, dispatched.size());
        maxPrayer.set(77);
        currentPrayer.set(18);

        // 8. Noted Prayer potion(4) is never drunk
        ItemComposition notedComp = mock(ItemComposition.class);
        when(notedComp.getName()).thenReturn("Prayer potion(4)");
        when(notedComp.getNote()).thenReturn(799);
        when(notedComp.getInventoryActions()).thenReturn(new String[]{"Drink", null, null, null, "Drop"});
        when(client.getItemDefinition(ItemID._4DOSEPRAYERRESTORE)).thenReturn(notedComp);
        plugin.onGameTick(new GameTick());
        assertEquals(4, dispatched.size());

        // 9. Restore unnoted item and leave combat -> no drink outside active fight
        mockItemDef(client, ItemID._4DOSEPRAYERRESTORE, "Prayer potion(4)", "Drink");
        plugin.resetRuntimeState();
        demonTarget.set(null);
        plugin.onNpcSpawned(new NpcSpawned(demon));
        serverTick.addAndGet(3);
        plugin.onGameTick(new GameTick());
        assertEquals(4, dispatched.size());
    }

    private static void mockItemDef(Client client, int itemId, String name, String equipAction)
    {
        ItemComposition comp = mock(ItemComposition.class);
        when(comp.getName()).thenReturn(name);
        when(comp.getNote()).thenReturn(-1);
        when(comp.getInventoryActions()).thenReturn(new String[]{null, equipAction, null, null, "Drop"});
        when(client.getItemDefinition(itemId)).thenReturn(comp);
    }

    private static void injectField(Object target, String fieldName, Object value) throws Exception
    {
        Field field = target.getClass().getDeclaredField(fieldName);
        field.setAccessible(true);
        field.set(target, value);
    }
}
