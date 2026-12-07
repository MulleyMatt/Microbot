package net.runelite.client.plugins.microbot.vardorvis;

import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Item;
import net.runelite.api.ItemComposition;
import net.runelite.api.ItemContainer;
import net.runelite.api.MenuAction;
import net.runelite.api.NPC;
import net.runelite.api.Player;
import net.runelite.api.Prayer;
import net.runelite.api.Projectile;
import net.runelite.api.Skill;
import net.runelite.api.SpriteID;
import net.runelite.api.WorldView;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.ProjectileMoved;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.NpcID;
import net.runelite.api.gameval.SpotanimID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.input.KeyManager;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.microbot.util.magic.Rs2Spellbook;
import net.runelite.client.plugins.microbot.util.magic.thralls.Rs2Thrall;
import net.runelite.client.plugins.microbot.util.magic.thralls.ThrallType;
import net.runelite.client.plugins.microbot.util.menu.NewMenuEntry;
import net.runelite.client.plugins.microbot.util.prayer.Rs2PrayerEnum;
import net.runelite.client.plugins.microbot.vardorvis.overlays.VardorvisFlashOverlay;
import net.runelite.client.plugins.microbot.vardorvis.overlays.VardorvisHudOverlay;
import net.runelite.client.plugins.microbot.vardorvis.overlays.VardorvisPrayerHelperOverlay;
import net.runelite.client.plugins.microbot.vardorvis.overlays.VardorvisSceneOverlay;
import net.runelite.client.plugins.microbot.vardorvis.overlays.VardorvisWidgetOverlay;
import net.runelite.client.ui.overlay.OverlayManager;
import org.junit.Test;
import org.mockito.ArgumentCaptor;

import java.awt.Rectangle;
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
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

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

    @Test
    public void testAutoPrayerDebouncesHeadProjectileAndSkipsDeadPlayer() throws Exception
    {
        VardorvisPlugin plugin = new VardorvisPlugin();
        Client client = mock(Client.class);
        Player local = mock(Player.class);
        when(local.isDead()).thenReturn(false);
        when(client.getLocalPlayer()).thenReturn(local);
        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
        when(client.getTickCount()).thenReturn(700);
        when(client.getBoostedSkillLevel(Skill.HITPOINTS)).thenReturn(99);
        when(client.getBoostedSkillLevel(Skill.PRAYER)).thenReturn(70);
        when(client.getRealSkillLevel(Skill.PRAYER)).thenReturn(70);

        setField(plugin, "client", client);
        setField(plugin, "config", new VardorvisConfig() {
            @Override
            public boolean autoSwitchPrayers()
            {
                return true;
            }

            @Override
            public boolean autoOffensivePrayer()
            {
                return true;
            }
        });
        setField(plugin, "inVardorvisArena", true);
        setField(plugin, "inActiveFight", true);

        NPC vardorvis = mock(NPC.class);
        when(vardorvis.getId()).thenReturn(NpcID.VARDORVIS);
        when(vardorvis.getAnimation()).thenReturn(-1);
        setField(plugin, "vardorvisNpc", vardorvis);

        WorldView wv = mock(WorldView.class);
        @SuppressWarnings("unchecked")
        net.runelite.api.IndexedObjectSet<NPC> emptyNpcs = mock(net.runelite.api.IndexedObjectSet.class);
        when(emptyNpcs.iterator()).thenReturn(Collections.emptyIterator());
        doReturn(emptyNpcs).when(wv).npcs();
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
        plugin.offensivePrayerSelector = () -> Rs2PrayerEnum.PIETY;

        Projectile headProj = mock(Projectile.class);
        when(headProj.getId()).thenReturn(SpotanimID.VFX_VARDORVIS_HEAD_PROJECTILE_RANGED_01);
        when(headProj.getRemainingCycles()).thenReturn(35);

        @SuppressWarnings("unchecked")
        net.runelite.api.Deque<Projectile> liveProjectiles = mock(net.runelite.api.Deque.class);
        when(liveProjectiles.iterator()).thenAnswer(inv -> Collections.singletonList(headProj).iterator());
        when(client.getProjectiles()).thenReturn(liveProjectiles);

        ProjectileMoved pm = new ProjectileMoved();
        pm.setProjectile(headProj);

        plugin.onProjectileMoved(pm);
        plugin.onProjectileMoved(pm);
        assertEquals(Arrays.asList(Rs2PrayerEnum.PROTECT_RANGE, Rs2PrayerEnum.PIETY), toggles);

        // Next tick within 650ms while projectile is still in flight does not spam duplicate toggle
        nowMs.addAndGet(50L);
        when(client.getTickCount()).thenReturn(701);
        plugin.onGameTick(new GameTick());
        assertEquals(2, toggles.size());

        // Dead player suppresses prayer toggles
        toggles.clear();
        when(local.isDead()).thenReturn(true);
        when(client.getBoostedSkillLevel(Skill.HITPOINTS)).thenReturn(0);
        plugin.onGameTick(new GameTick());
        assertTrue(toggles.isEmpty());
    }

    @Test
    public void testFindBestPrayerPotionSlotPrioritizesTypeAndLowestDose()
    {
        assertNull(VardorvisPlugin.findBestPrayerPotionSlot(null));
        assertNull(VardorvisPlugin.findBestPrayerPotionSlot(new Item[0]));

        // Non-prayer items (food, combat potion, Saradomin brew, prayer regen potion) are ignored
        assertNull(VardorvisPlugin.findBestPrayerPotionSlot(new Item[]{
                new Item(ItemID.ANGLERFISH, 1),
                new Item(ItemID._4DOSEDIVINECOMBAT, 1),
                new Item(ItemID._4DOSEPOTIONOFSARADOMIN, 1),
                new Item(ItemID._4DOSE1PRAYER_REGENERATION, 1)
        }));

        // Zero-quantity items are skipped
        assertNull(VardorvisPlugin.findBestPrayerPotionSlot(new Item[]{
                new Item(ItemID._4DOSEPRAYERRESTORE, 0)
        }));

        // Prayer potion(1) beats Prayer potion(4) and Super restore(1)
        VardorvisPlugin.PrayerPotionSlot bestPrayer = VardorvisPlugin.findBestPrayerPotionSlot(new Item[]{
                new Item(ItemID._4DOSEPRAYERRESTORE, 1),
                new Item(ItemID._1DOSE2RESTORE, 1),
                new Item(ItemID._1DOSEPRAYERRESTORE, 1)
        });
        assertNotNull(bestPrayer);
        assertEquals(2, bestPrayer.getSlot());
        assertEquals(ItemID._1DOSEPRAYERRESTORE, bestPrayer.getItemId());

        // Super restore(1) beats Super restore(4) when no Prayer potion is present
        VardorvisPlugin.PrayerPotionSlot bestRestore = VardorvisPlugin.findBestPrayerPotionSlot(new Item[]{
                new Item(ItemID._4DOSE2RESTORE, 1),
                new Item(ItemID._1DOSE2RESTORE, 1),
                new Item(ItemID.SANFEW_SALVE_1_DOSE, 1)
        });
        assertNotNull(bestRestore);
        assertEquals(1, bestRestore.getSlot());
        assertEquals(ItemID._1DOSE2RESTORE, bestRestore.getItemId());

        // Fallback to Sanfew serum and Moonlight moth mix (lowest dose first)
        VardorvisPlugin.PrayerPotionSlot bestSanfew = VardorvisPlugin.findBestPrayerPotionSlot(new Item[]{
                new Item(ItemID.SANFEW_SALVE_4_DOSE, 1),
                new Item(ItemID.HUNTER_MIX_MOONMOTH_1DOSE, 1),
                new Item(ItemID.SANFEW_SALVE_2_DOSE, 1)
        });
        assertNotNull(bestSanfew);
        assertEquals(2, bestSanfew.getSlot());
        assertEquals(ItemID.SANFEW_SALVE_2_DOSE, bestSanfew.getItemId());

        VardorvisPlugin.PrayerPotionSlot bestMoth = VardorvisPlugin.findBestPrayerPotionSlot(new Item[]{
                new Item(ItemID.HUNTER_MIX_MOONMOTH_2DOSE, 1),
                new Item(ItemID.HUNTER_MIX_MOONMOTH_1DOSE, 1)
        });
        assertNotNull(bestMoth);
        assertEquals(1, bestMoth.getSlot());
        assertEquals(ItemID.HUNTER_MIX_MOONMOTH_1DOSE, bestMoth.getItemId());
    }

    @Test
    public void testShouldAttemptPrayerPotionDrinkDecisionGuards()
    {
        // Strict < 20 threshold (drinks at 19 or 0, skips at 20)
        assertFalse(VardorvisPlugin.shouldAttemptPrayerPotionDrink(
                true, true, true, false, false, false, 20, 99, 20, 10, 0));
        assertTrue(VardorvisPlugin.shouldAttemptPrayerPotionDrink(
                true, true, true, false, false, false, 19, 99, 20, 10, 0));
        assertTrue(VardorvisPlugin.shouldAttemptPrayerPotionDrink(
                true, true, true, false, false, false, 0, 99, 20, 10, 0));

        // Do not drink if already at/above max prayer
        assertFalse(VardorvisPlugin.shouldAttemptPrayerPotionDrink(
                true, true, true, false, false, false, 15, 15, 20, 10, 0));

        // Disabled, not in active fight, player dead, boss dead, Strangle QTE active, UI busy
        assertFalse(VardorvisPlugin.shouldAttemptPrayerPotionDrink(
                false, true, true, false, false, false, 10, 99, 20, 10, 0));
        assertFalse(VardorvisPlugin.shouldAttemptPrayerPotionDrink(
                true, false, true, false, false, false, 10, 99, 20, 10, 0));
        assertFalse(VardorvisPlugin.shouldAttemptPrayerPotionDrink(
                true, true, false, false, false, false, 10, 99, 20, 10, 0));
        assertFalse(VardorvisPlugin.shouldAttemptPrayerPotionDrink(
                true, true, true, true, false, false, 10, 99, 20, 10, 0));
        assertFalse(VardorvisPlugin.shouldAttemptPrayerPotionDrink(
                true, true, true, false, true, false, 10, 99, 20, 10, 0));
        assertFalse(VardorvisPlugin.shouldAttemptPrayerPotionDrink(
                true, true, true, false, false, true, 10, 99, 20, 10, 0));

        // 3-tick drink cooldown
        assertFalse(VardorvisPlugin.shouldAttemptPrayerPotionDrink(
                true, true, true, false, false, false, 10, 99, 20, 12, 10));
        assertTrue(VardorvisPlugin.shouldAttemptPrayerPotionDrink(
                true, true, true, false, false, false, 10, 99, 20, 13, 10));
    }

    @Test
    public void testAutoDrinkPrayerPotionRuntimeDispatchCooldownAndGuards() throws Exception
    {
        VardorvisPlugin plugin = new VardorvisPlugin();
        Client client = mock(Client.class);
        Player local = mock(Player.class);
        when(local.isDead()).thenReturn(false);
        when(client.getLocalPlayer()).thenReturn(local);
        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
        when(client.getBoostedSkillLevel(Skill.HITPOINTS)).thenReturn(99);
        when(client.getRealSkillLevel(Skill.PRAYER)).thenReturn(99);
        when(client.getBoostedSkillLevel(Skill.PRAYER)).thenReturn(20);
        when(client.isMenuOpen()).thenReturn(false);
        when(client.isWidgetSelected()).thenReturn(false);

        setField(plugin, "client", client);
        setField(plugin, "config", new VardorvisConfig()
        {
            @Override
            public boolean autoSwitchPrayers()
            {
                return false;
            }

            @Override
            public boolean lowPrayerSoundAlert()
            {
                return false;
            }
        });
        setField(plugin, "inVardorvisArena", true);
        setField(plugin, "inActiveFight", true);

        NPC vardorvis = mock(NPC.class);
        when(vardorvis.getId()).thenReturn(NpcID.VARDORVIS);
        when(vardorvis.getAnimation()).thenReturn(-1);
        when(vardorvis.isDead()).thenReturn(false);
        setField(plugin, "vardorvisNpc", vardorvis);

        WorldView wv = mock(WorldView.class);
        @SuppressWarnings("unchecked")
        net.runelite.api.IndexedObjectSet<NPC> emptyNpcs = mock(net.runelite.api.IndexedObjectSet.class);
        when(emptyNpcs.iterator()).thenReturn(Collections.emptyIterator());
        doReturn(emptyNpcs).when(wv).npcs();
        @SuppressWarnings("unchecked")
        net.runelite.api.Deque<net.runelite.api.GraphicsObject> emptyGfx = mock(net.runelite.api.Deque.class);
        when(emptyGfx.iterator()).thenReturn(Collections.emptyIterator());
        when(wv.getGraphicsObjects()).thenReturn(emptyGfx);
        when(client.getTopLevelWorldView()).thenReturn(wv);

        @SuppressWarnings("unchecked")
        net.runelite.api.Deque<Projectile> emptyProjectiles = mock(net.runelite.api.Deque.class);
        when(emptyProjectiles.iterator()).thenReturn(Collections.emptyIterator());
        when(client.getProjectiles()).thenReturn(emptyProjectiles);

        ItemContainer inv = mock(ItemContainer.class);
        when(client.getItemContainer(InventoryID.INV)).thenReturn(inv);
        when(inv.getItems()).thenReturn(new Item[]{
                new Item(ItemID._3DOSE2RESTORE, 1),
                new Item(ItemID._4DOSEPRAYERRESTORE, 1),
                new Item(ItemID._1DOSEPRAYERRESTORE, 1)
        });

        Widget invContainer = mock(Widget.class);
        Widget slotWidget0 = mock(Widget.class);
        Widget slotWidget2 = mock(Widget.class);
        when(client.getWidget(InterfaceID.Inventory.ITEMS)).thenReturn(invContainer);
        when(invContainer.isHidden()).thenReturn(false);
        when(invContainer.getDynamicChildren()).thenReturn(new Widget[]{slotWidget0, null, slotWidget2});
        when(slotWidget0.isHidden()).thenReturn(false);
        when(slotWidget0.getBounds()).thenReturn(new Rectangle(570, 210, 32, 32));
        when(slotWidget0.getActions()).thenReturn(new String[]{"Drink", "Use", null, null, "Drop"});
        when(slotWidget2.isHidden()).thenReturn(false);
        when(slotWidget2.getBounds()).thenReturn(new Rectangle(640, 210, 32, 32));
        when(slotWidget2.getActions()).thenReturn(new String[]{"Drink", "Use", null, null, "Drop"});

        ItemComposition prayer1Comp = mock(ItemComposition.class);
        when(prayer1Comp.getName()).thenReturn("Prayer potion(1)");
        when(client.getItemDefinition(ItemID._1DOSEPRAYERRESTORE)).thenReturn(prayer1Comp);

        ItemComposition restore3Comp = mock(ItemComposition.class);
        when(restore3Comp.getName()).thenReturn("Super restore(3)");
        when(client.getItemDefinition(ItemID._3DOSE2RESTORE)).thenReturn(restore3Comp);

        List<NewMenuEntry> dispatched = new ArrayList<>();
        plugin.getClientInvoker().setInvokeActionForTest((entry, bounds) -> dispatched.add(entry));

        // Prayer == 20 does not trigger drink
        plugin.onGameTick(new GameTick());
        assertTrue(dispatched.isEmpty());

        // Prayer == 19 drinks Prayer potion(1) in slot 2
        when(client.getBoostedSkillLevel(Skill.PRAYER)).thenReturn(19);
        plugin.onGameTick(new GameTick());
        assertEquals(1, dispatched.size());
        NewMenuEntry first = dispatched.get(0);
        assertEquals("Drink", first.getOption());
        assertEquals("<col=ff9040>Prayer potion(1)</col>", first.getTarget());
        assertEquals(1, first.getIdentifier());
        assertEquals(MenuAction.CC_OP, first.getType());
        assertEquals(2, first.getParam0());
        assertEquals(InterfaceID.Inventory.ITEMS, first.getParam1());
        assertEquals(ItemID._1DOSEPRAYERRESTORE, first.getItemId());

        // Consume Prayer potion(1) and Prayer potion(4), leaving Super restore(3) in slot 0
        when(inv.getItems()).thenReturn(new Item[]{
                new Item(ItemID._3DOSE2RESTORE, 1)
        });

        // Next 2 ticks are blocked by 3-tick cooldown
        plugin.onGameTick(new GameTick());
        plugin.onGameTick(new GameTick());
        assertEquals(1, dispatched.size());

        // 3rd tick drinks Super restore(3)
        plugin.onGameTick(new GameTick());
        assertEquals(2, dispatched.size());
        NewMenuEntry second = dispatched.get(1);
        assertEquals("Drink", second.getOption());
        assertEquals("<col=ff9040>Super restore(3)</col>", second.getTarget());
        assertEquals(0, second.getParam0());
        assertEquals(ItemID._3DOSE2RESTORE, second.getItemId());

        // Advance past cooldown and drop prayer to 0 -> still triggers drink
        plugin.onGameTick(new GameTick());
        plugin.onGameTick(new GameTick());
        assertEquals(2, dispatched.size());
        when(client.getBoostedSkillLevel(Skill.PRAYER)).thenReturn(0);
        plugin.onGameTick(new GameTick());
        assertEquals(3, dispatched.size());

        // Strangle QTE active suppresses drinking (QTE widget visible keeps strangleActive true)
        plugin.onGameTick(new GameTick());
        plugin.onGameTick(new GameTick());
        Widget qteMain = mock(Widget.class);
        when(qteMain.isHidden()).thenReturn(false);
        when(client.getWidget(InterfaceID.VardorvisQte.MAIN)).thenReturn(qteMain);
        setField(plugin, "strangleActive", true);
        plugin.onGameTick(new GameTick());
        assertEquals(3, dispatched.size());

        // Dead player suppresses drinking
        when(client.getWidget(InterfaceID.VardorvisQte.MAIN)).thenReturn(null);
        setField(plugin, "strangleActive", false);
        when(local.isDead()).thenReturn(true);
        when(client.getBoostedSkillLevel(Skill.HITPOINTS)).thenReturn(0);
        plugin.onGameTick(new GameTick());
        assertEquals(3, dispatched.size());
    }

    @Test
    public void testFindBestAutoEatFoodSlotPrioritizesPreferredHardFoodKarambwanAndSafeFallback()
    {
        assertNull(VardorvisPlugin.findBestAutoEatFoodSlot(null, ItemID.ANGLERFISH, null));
        assertNull(VardorvisPlugin.findBestAutoEatFoodSlot(new Item[0], ItemID.ANGLERFISH, null));

        // Zero-quantity and non-food potion items are ignored
        ItemComposition potionComp = mock(ItemComposition.class);
        when(potionComp.getInventoryActions()).thenReturn(new String[]{"Drink", "Use", null, null, "Drop"});
        assertNull(VardorvisPlugin.findBestAutoEatFoodSlot(
                new Item[]{
                        new Item(ItemID.SHARK, 0),
                        new Item(ItemID._4DOSEPRAYERRESTORE, 1)
                },
                ItemID.ANGLERFISH,
                id -> potionComp));

        // Configured preferred food beats higher-ranked hard food
        VardorvisFightAutomation.ItemSlot preferred = VardorvisPlugin.findBestAutoEatFoodSlot(
                new Item[]{
                        new Item(ItemID.MANTARAY, 1),
                        new Item(ItemID.SHARK, 1),
                        new Item(ItemID.TBWT_COOKED_KARAMBWAN, 1)
                },
                ItemID.SHARK,
                null);
        assertNotNull(preferred);
        assertEquals(1, preferred.getSlot());
        assertEquals(ItemID.SHARK, preferred.getItemId());

        // Ranked hard food (including newly added Marlin/Bluefin) beats Cooked karambwan
        VardorvisFightAutomation.ItemSlot marlin = VardorvisPlugin.findBestAutoEatFoodSlot(
                new Item[]{
                        new Item(ItemID.TBWT_COOKED_KARAMBWAN, 1),
                        new Item(ItemID.BLUEFIN, 1),
                        new Item(ItemID.MARLIN, 1)
                },
                ItemID.ANGLERFISH,
                null);
        assertNotNull(marlin);
        assertEquals(2, marlin.getSlot());
        assertEquals(ItemID.MARLIN, marlin.getItemId());

        // Falls back to Cooked karambwan when no hard food remains
        VardorvisFightAutomation.ItemSlot karambwan = VardorvisPlugin.findBestAutoEatFoodSlot(
                new Item[]{
                        new Item(ItemID._4DOSEPRAYERRESTORE, 1),
                        new Item(ItemID.TBWT_COOKED_KARAMBWAN, 1)
                },
                ItemID.ANGLERFISH,
                null);
        assertNotNull(karambwan);
        assertEquals(1, karambwan.getSlot());
        assertEquals(ItemID.TBWT_COOKED_KARAMBWAN, karambwan.getItemId());

        // Hazardous items, noted foods (getNote() == 799), and Drink-only items are skipped in favor of safe unnoted Eat item
        ItemComposition notedShark = mock(ItemComposition.class);
        when(notedShark.getNote()).thenReturn(799);
        when(notedShark.getInventoryActions()).thenReturn(new String[]{"Eat", null, null, null, "Drop"});

        ItemComposition genericEat = mock(ItemComposition.class);
        when(genericEat.getNote()).thenReturn(-1);
        when(genericEat.getInventoryActions()).thenReturn(new String[]{"Eat", null, null, null, "Drop"});

        VardorvisFightAutomation.ItemSlot safeFallback = VardorvisPlugin.findBestAutoEatFoodSlot(
                new Item[]{
                        new Item(ItemID.ROCKCAKE, 1),
                        new Item(ItemID.DS2_ORB, 1),
                        new Item(ItemID.NIGHTSHADE, 1),
                        new Item(ItemID.TBWT_POORLY_COOKED_KARAMBWAN, 1),
                        new Item(ItemID.SHARK + 1, 1),
                        new Item(ItemID._4DOSE2RESTORE, 1),
                        new Item(ItemID.TROUT, 1)
                },
                ItemID.ANGLERFISH,
                id -> {
                    if (id == ItemID.SHARK + 1)
                    {
                        return notedShark;
                    }
                    if (id == ItemID._4DOSE2RESTORE)
                    {
                        return potionComp;
                    }
                    return genericEat;
                });
        assertNotNull(safeFallback);
        assertEquals(6, safeFallback.getSlot());
        assertEquals(ItemID.TROUT, safeFallback.getItemId());
    }

    @Test
    public void testShouldAttemptAutoEatDecisionGuards()
    {
        // Strict < 40 threshold (eats at 39 or 1, skips at 40 or 0)
        assertFalse(VardorvisPlugin.shouldAttemptAutoEat(
                true, true, true, false, false, 40, 99, 40, 10, 0));
        assertTrue(VardorvisPlugin.shouldAttemptAutoEat(
                true, true, true, false, false, 39, 99, 40, 10, 0));
        assertTrue(VardorvisPlugin.shouldAttemptAutoEat(
                true, true, true, false, false, 1, 99, 40, 10, 0));
        assertFalse(VardorvisPlugin.shouldAttemptAutoEat(
                true, true, true, false, false, 0, 99, 40, 10, 0));

        // Do not eat if already at/above max HP
        assertFalse(VardorvisPlugin.shouldAttemptAutoEat(
                true, true, true, false, false, 35, 35, 40, 10, 0));

        // Disabled, not in active fight, player dead, boss dead, UI busy
        assertFalse(VardorvisPlugin.shouldAttemptAutoEat(
                false, true, true, false, false, 20, 99, 40, 10, 0));
        assertFalse(VardorvisPlugin.shouldAttemptAutoEat(
                true, false, true, false, false, 20, 99, 40, 10, 0));
        assertFalse(VardorvisPlugin.shouldAttemptAutoEat(
                true, true, false, false, false, 20, 99, 40, 10, 0));
        assertFalse(VardorvisPlugin.shouldAttemptAutoEat(
                true, true, true, true, false, 20, 99, 40, 10, 0));
        assertFalse(VardorvisPlugin.shouldAttemptAutoEat(
                true, true, true, false, true, 20, 99, 40, 10, 0));

        // 3-tick eat cooldown
        assertFalse(VardorvisPlugin.shouldAttemptAutoEat(
                true, true, true, false, false, 20, 99, 40, 12, 10));
        assertTrue(VardorvisPlugin.shouldAttemptAutoEat(
                true, true, true, false, false, 20, 99, 40, 13, 10));
    }

    @Test
    public void testAutoEatFoodRuntimeDispatchCooldownStrangleAndFullAutoExclusion() throws Exception
    {
        VardorvisConfig defaultConfig = new VardorvisConfig()
        {
            @Override
            public boolean autoSwitchPrayers()
            {
                return false;
            }

            @Override
            public boolean autoDrinkPrayerPotion()
            {
                return false;
            }

            @Override
            public boolean lowPrayerSoundAlert()
            {
                return false;
            }
        };
        assertTrue(defaultConfig.autoEatFood());
        assertEquals(40, defaultConfig.autoEatHpThreshold());

        VardorvisPlugin plugin = new VardorvisPlugin();
        Client client = mock(Client.class);
        Player local = mock(Player.class);
        when(local.isDead()).thenReturn(false);
        when(client.getLocalPlayer()).thenReturn(local);
        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
        when(client.getRealSkillLevel(Skill.HITPOINTS)).thenReturn(99);
        when(client.getBoostedSkillLevel(Skill.HITPOINTS)).thenReturn(40);
        when(client.getRealSkillLevel(Skill.PRAYER)).thenReturn(99);
        when(client.getBoostedSkillLevel(Skill.PRAYER)).thenReturn(70);
        when(client.isMenuOpen()).thenReturn(false);
        when(client.isWidgetSelected()).thenReturn(false);

        setField(plugin, "client", client);
        setField(plugin, "config", defaultConfig);
        setField(plugin, "inVardorvisArena", true);
        setField(plugin, "inActiveFight", true);

        NPC vardorvis = mock(NPC.class);
        when(vardorvis.getId()).thenReturn(NpcID.VARDORVIS);
        when(vardorvis.getAnimation()).thenReturn(-1);
        when(vardorvis.isDead()).thenReturn(false);
        setField(plugin, "vardorvisNpc", vardorvis);

        WorldView wv = mock(WorldView.class);
        @SuppressWarnings("unchecked")
        net.runelite.api.IndexedObjectSet<NPC> emptyNpcs = mock(net.runelite.api.IndexedObjectSet.class);
        when(emptyNpcs.iterator()).thenReturn(Collections.emptyIterator());
        doReturn(emptyNpcs).when(wv).npcs();
        @SuppressWarnings("unchecked")
        net.runelite.api.Deque<net.runelite.api.GraphicsObject> emptyGfx = mock(net.runelite.api.Deque.class);
        when(emptyGfx.iterator()).thenReturn(Collections.emptyIterator());
        when(wv.getGraphicsObjects()).thenReturn(emptyGfx);
        when(client.getTopLevelWorldView()).thenReturn(wv);

        @SuppressWarnings("unchecked")
        net.runelite.api.Deque<Projectile> emptyProjectiles = mock(net.runelite.api.Deque.class);
        when(emptyProjectiles.iterator()).thenReturn(Collections.emptyIterator());
        when(client.getProjectiles()).thenReturn(emptyProjectiles);

        ItemContainer inv = mock(ItemContainer.class);
        when(client.getItemContainer(InventoryID.INV)).thenReturn(inv);
        when(inv.getItems()).thenReturn(new Item[]{
                new Item(ItemID.TBWT_COOKED_KARAMBWAN, 1),
                new Item(ItemID.ANGLERFISH, 1)
        });

        Widget invContainer = mock(Widget.class);
        Widget slotWidget0 = mock(Widget.class);
        Widget slotWidget1 = mock(Widget.class);
        when(client.getWidget(InterfaceID.Inventory.ITEMS)).thenReturn(invContainer);
        when(invContainer.isHidden()).thenReturn(false);
        when(invContainer.getDynamicChildren()).thenReturn(new Widget[]{slotWidget0, slotWidget1});
        when(slotWidget0.isHidden()).thenReturn(false);
        when(slotWidget0.getBounds()).thenReturn(new Rectangle(570, 210, 32, 32));
        when(slotWidget0.getActions()).thenReturn(new String[]{"Eat", "Use", null, null, "Drop"});
        when(slotWidget1.isHidden()).thenReturn(false);
        when(slotWidget1.getBounds()).thenReturn(new Rectangle(610, 210, 32, 32));
        when(slotWidget1.getActions()).thenReturn(new String[]{"Eat", "Use", null, null, "Drop"});

        ItemComposition anglerComp = mock(ItemComposition.class);
        when(anglerComp.getName()).thenReturn("Anglerfish");
        when(client.getItemDefinition(ItemID.ANGLERFISH)).thenReturn(anglerComp);

        ItemComposition bwamComp = mock(ItemComposition.class);
        when(bwamComp.getName()).thenReturn("Cooked karambwan");
        when(client.getItemDefinition(ItemID.TBWT_COOKED_KARAMBWAN)).thenReturn(bwamComp);

        List<NewMenuEntry> dispatched = new ArrayList<>();
        plugin.getClientInvoker().setInvokeActionForTest((entry, bounds) -> dispatched.add(entry));
        plugin.getPrayerDebouncer().setToggleActionForTest(p -> {});
        plugin.offensivePrayerSelector = () -> null;
        plugin.getFightAutomation().setMenuInvokerForTest((entry, bounds) -> {});

        // HP == 40 does not trigger eat
        plugin.onGameTick(new GameTick());
        assertTrue(dispatched.isEmpty());

        // HP == 39 eats Anglerfish in slot 1
        when(client.getBoostedSkillLevel(Skill.HITPOINTS)).thenReturn(39);
        plugin.onGameTick(new GameTick());
        assertEquals(1, dispatched.size());
        NewMenuEntry first = dispatched.get(0);
        assertEquals("Eat", first.getOption());
        assertEquals("<col=ff9040>Anglerfish</col>", first.getTarget());
        assertEquals(1, first.getIdentifier());
        assertEquals(MenuAction.CC_OP, first.getType());
        assertEquals(1, first.getParam0());
        assertEquals(InterfaceID.Inventory.ITEMS, first.getParam1());
        assertEquals(ItemID.ANGLERFISH, first.getItemId());

        // Consume Anglerfish, leaving Cooked karambwan in slot 0
        when(inv.getItems()).thenReturn(new Item[]{
                new Item(ItemID.TBWT_COOKED_KARAMBWAN, 1)
        });

        // Next 2 ticks are blocked by 3-tick cooldown
        plugin.onGameTick(new GameTick());
        plugin.onGameTick(new GameTick());
        assertEquals(1, dispatched.size());

        // 3rd tick eats Cooked karambwan
        plugin.onGameTick(new GameTick());
        assertEquals(2, dispatched.size());
        NewMenuEntry second = dispatched.get(1);
        assertEquals("Eat", second.getOption());
        assertEquals("<col=ff9040>Cooked karambwan</col>", second.getTarget());
        assertEquals(0, second.getParam0());
        assertEquals(ItemID.TBWT_COOKED_KARAMBWAN, second.getItemId());

        // Strangle QTE active STILL allows auto-eat once off cooldown
        plugin.onGameTick(new GameTick());
        plugin.onGameTick(new GameTick());
        assertEquals(2, dispatched.size());
        Widget qteMain = mock(Widget.class);
        when(qteMain.isHidden()).thenReturn(false);
        when(client.getWidget(InterfaceID.VardorvisQte.MAIN)).thenReturn(qteMain);
        setField(plugin, "strangleActive", true);
        plugin.onGameTick(new GameTick());
        assertEquals(3, dispatched.size());

        // Dead player suppresses eating
        when(client.getWidget(InterfaceID.VardorvisQte.MAIN)).thenReturn(null);
        setField(plugin, "strangleActive", false);
        when(local.isDead()).thenReturn(true);
        when(client.getBoostedSkillLevel(Skill.HITPOINTS)).thenReturn(0);
        plugin.onGameTick(new GameTick());
        plugin.onGameTick(new GameTick());
        plugin.onGameTick(new GameTick());
        assertEquals(3, dispatched.size());

        // When automateFight is active, handleAutoEatFood() yields to VardorvisFightAutomation (no double-eat)
        when(local.isDead()).thenReturn(false);
        when(client.getBoostedSkillLevel(Skill.HITPOINTS)).thenReturn(39);
        when(client.getEnergy()).thenReturn(10000);
        when(client.getVarpValue(net.runelite.api.gameval.VarPlayerID.OPTION_RUN)).thenReturn(1);
        when(inv.getItems()).thenReturn(new Item[]{
                new Item(ItemID.ANGLERFISH, 1)
        });
        setField(plugin, "config", new VardorvisConfig()
        {
            @Override
            public boolean automateFight()
            {
                return true;
            }

            @Override
            public HumanizationProfile humanizationProfile()
            {
                return HumanizationProfile.OFF;
            }

            @Override
            public int eatHpThreshold()
            {
                return 55;
            }

            @Override
            public int comboEatHpThreshold()
            {
                return 35;
            }

            @Override
            public boolean autoSwitchPrayers()
            {
                return false;
            }

            @Override
            public boolean autoDrinkPrayerPotion()
            {
                return false;
            }

            @Override
            public boolean autoCastThrall()
            {
                return false;
            }

            @Override
            public boolean lowPrayerSoundAlert()
            {
                return false;
            }
        });
        plugin.getFightAutomation().setScriptPausedSupplierForTest(() -> false);
        plugin.getFightAutomation().setWeaponRangeSupplierForTest(() -> 1);

        int countBeforeFullAuto = dispatched.size();
        plugin.onGameTick(new GameTick());
        // Only VardorvisFightAutomation dispatches 1 eat (no duplicate from handleAutoEatFood)
        assertEquals(countBeforeFullAuto + 1, dispatched.size());
    }

    @Test
    public void testLifecycleDefersBankAndGeInitAndDestroyToClientThread() throws Exception
    {
        VardorvisPlugin plugin = new VardorvisPlugin();
        ClientThread clientThread = mock(ClientThread.class);
        OverlayManager overlayManager = mock(OverlayManager.class);
        VardorvisBankInterface bankInterface = mock(VardorvisBankInterface.class);
        VardorvisGrandExchangeInterface geInterface = mock(VardorvisGrandExchangeInterface.class);
        when(bankInterface.isBankOpen()).thenReturn(true);
        when(geInterface.isAtGrandExchange()).thenReturn(true);

        setField(plugin, "clientThread", clientThread);
        setField(plugin, "overlayManager", overlayManager);
        setField(plugin, "bankInterface", bankInterface);
        setField(plugin, "geInterface", geInterface);
        setField(plugin, "hudOverlay", mock(VardorvisHudOverlay.class));
        setField(plugin, "sceneOverlay", mock(VardorvisSceneOverlay.class));
        setField(plugin, "prayerHelperOverlay", mock(VardorvisPrayerHelperOverlay.class));
        setField(plugin, "widgetOverlay", mock(VardorvisWidgetOverlay.class));
        setField(plugin, "flashOverlay", mock(VardorvisFlashOverlay.class));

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
        verify(clientThread, times(2)).invokeLater(stopCaptor.capture());
        stopCaptor.getValue().run();
        verify(bankInterface).destroy();
        verify(geInterface).destroy();
    }

    @Test
    public void testAutomateFightEnablesEffectiveAutoPrayersAndThrallsAndPrayerPot() throws Exception
    {
        VardorvisPlugin plugin = new VardorvisPlugin();
        Client client = mock(Client.class);
        Player local = mock(Player.class);
        when(local.isDead()).thenReturn(false);
        when(client.getLocalPlayer()).thenReturn(local);
        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
        when(client.getTickCount()).thenReturn(900);
        when(client.getBoostedSkillLevel(Skill.HITPOINTS)).thenReturn(90);
        when(client.getRealSkillLevel(Skill.HITPOINTS)).thenReturn(99);
        when(client.getBoostedSkillLevel(Skill.PRAYER)).thenReturn(15);
        when(client.getRealSkillLevel(Skill.PRAYER)).thenReturn(70);
        when(client.getBoostedSkillLevel(Skill.MAGIC)).thenReturn(99);
        when(client.getVarbitValue(net.runelite.api.gameval.VarbitID.SPELLBOOK)).thenReturn(Rs2Spellbook.ARCEUUS.getValue());
        when(client.getEnergy()).thenReturn(10000);
        when(client.getVarpValue(net.runelite.api.gameval.VarPlayerID.OPTION_RUN)).thenReturn(1);

        setField(plugin, "client", client);
        setField(plugin, "config", new VardorvisConfig()
        {
            @Override
            public boolean automateFight()
            {
                return true;
            }

            @Override
            public HumanizationProfile humanizationProfile()
            {
                return HumanizationProfile.OFF;
            }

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
            public boolean autoDrinkPrayerPotion()
            {
                return false;
            }

            @Override
            public boolean autoCastThrall()
            {
                return false;
            }

            @Override
            public boolean lowPrayerSoundAlert()
            {
                return false;
            }
        });
        setField(plugin, "inVardorvisArena", true);
        setField(plugin, "inActiveFight", true);

        WorldView wv = mock(WorldView.class);
        @SuppressWarnings("unchecked")
        net.runelite.api.IndexedObjectSet<NPC> emptyNpcs = mock(net.runelite.api.IndexedObjectSet.class);
        when(emptyNpcs.iterator()).thenReturn(Collections.emptyIterator());
        doReturn(emptyNpcs).when(wv).npcs();
        @SuppressWarnings("unchecked")
        net.runelite.api.Deque<net.runelite.api.GraphicsObject> emptyGfx = mock(net.runelite.api.Deque.class);
        when(emptyGfx.iterator()).thenReturn(Collections.emptyIterator());
        when(wv.getGraphicsObjects()).thenReturn(emptyGfx);
        when(client.getTopLevelWorldView()).thenReturn(wv);

        @SuppressWarnings("unchecked")
        net.runelite.api.Deque<Projectile> emptyProjectiles = mock(net.runelite.api.Deque.class);
        when(emptyProjectiles.iterator()).thenReturn(Collections.emptyIterator());
        when(client.getProjectiles()).thenReturn(emptyProjectiles);

        NPC vardorvis = mock(NPC.class);
        when(vardorvis.getId()).thenReturn(NpcID.VARDORVIS);
        when(vardorvis.getAnimation()).thenReturn(-1);
        when(vardorvis.isDead()).thenReturn(false);
        when(vardorvis.getInteracting()).thenReturn(local);
        when(local.getInteracting()).thenReturn(vardorvis);
        setField(plugin, "vardorvisNpc", vardorvis);

        ItemContainer inv = mock(ItemContainer.class);
        when(client.getItemContainer(InventoryID.INV)).thenReturn(inv);
        when(inv.getItems()).thenReturn(new Item[]{
                new Item(ItemID._1DOSEPRAYERRESTORE, 1),
                new Item(ItemID.BOOK_OF_THE_DEAD, 1)
        });

        List<Rs2PrayerEnum> toggles = new ArrayList<>();
        plugin.getPrayerDebouncer().setToggleActionForTest(toggles::add);
        plugin.offensivePrayerSelector = () -> Rs2PrayerEnum.PIETY;
        plugin.thrallRuneChecker = t -> true;

        List<NewMenuEntry> dispatched = new ArrayList<>();
        plugin.getClientInvoker().setInvokeActionForTest((entry, bounds) -> dispatched.add(entry));
        plugin.getFightAutomation().setScriptPausedSupplierForTest(() -> false);
        plugin.getFightAutomation().setWeaponRangeSupplierForTest(() -> 1);

        plugin.onGameTick(new GameTick());

        assertTrue(toggles.contains(Rs2PrayerEnum.PROTECT_MELEE));
        assertTrue(toggles.contains(Rs2PrayerEnum.PIETY));
        assertTrue(dispatched.stream().anyMatch(e -> e.getItemId() == ItemID._1DOSEPRAYERRESTORE));
        assertTrue(dispatched.stream().anyMatch(e -> e.getParam1() == InterfaceID.MagicSpellbook.RESURRECT_GREATER_SKELETON));
    }

    @Test
    public void testKeybindRegistrationOverrideAndLeaveArenaAutoDisable() throws Exception
    {
        VardorvisPlugin plugin = new VardorvisPlugin();
        Client client = mock(Client.class);
        ClientThread clientThread = mock(ClientThread.class);
        OverlayManager overlayManager = mock(OverlayManager.class);
        ConfigManager configManager = mock(ConfigManager.class);
        KeyManager keyManager = mock(KeyManager.class);
        VardorvisBankInterface bankInterface = mock(VardorvisBankInterface.class);
        VardorvisGrandExchangeInterface geInterface = mock(VardorvisGrandExchangeInterface.class);

        Player local = mock(Player.class);
        when(local.isDead()).thenReturn(false);
        when(client.getLocalPlayer()).thenReturn(local);
        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
        when(client.getTickCount()).thenReturn(1000);

        WorldView wv = mock(WorldView.class);
        when(wv.isInstance()).thenReturn(false);
        when(wv.getPlane()).thenReturn(0);
        when(wv.getBaseX()).thenReturn(1078);
        when(wv.getBaseY()).thenReturn(3368);
        when(wv.getSizeX()).thenReturn(104);
        when(wv.getSizeY()).thenReturn(104);
        @SuppressWarnings("unchecked")
        net.runelite.api.IndexedObjectSet<NPC> emptyNpcs = mock(net.runelite.api.IndexedObjectSet.class);
        when(emptyNpcs.iterator()).thenReturn(Collections.emptyIterator());
        doReturn(emptyNpcs).when(wv).npcs();
        @SuppressWarnings("unchecked")
        net.runelite.api.Deque<net.runelite.api.GraphicsObject> emptyGfx = mock(net.runelite.api.Deque.class);
        when(emptyGfx.iterator()).thenReturn(Collections.emptyIterator());
        when(wv.getGraphicsObjects()).thenReturn(emptyGfx);
        when(client.getTopLevelWorldView()).thenReturn(wv);
        when(client.getWorldView(org.mockito.ArgumentMatchers.anyInt())).thenReturn(wv);

        @SuppressWarnings("unchecked")
        net.runelite.api.Deque<Projectile> emptyProjectiles = mock(net.runelite.api.Deque.class);
        when(emptyProjectiles.iterator()).thenReturn(Collections.emptyIterator());
        when(client.getProjectiles()).thenReturn(emptyProjectiles);

        setField(plugin, "client", client);
        setField(plugin, "clientThread", clientThread);
        setField(plugin, "overlayManager", overlayManager);
        setField(plugin, "configManager", configManager);
        setField(plugin, "keyManager", keyManager);
        setField(plugin, "bankInterface", bankInterface);
        setField(plugin, "geInterface", geInterface);
        setField(plugin, "hudOverlay", mock(VardorvisHudOverlay.class));
        setField(plugin, "sceneOverlay", mock(VardorvisSceneOverlay.class));
        setField(plugin, "prayerHelperOverlay", mock(VardorvisPrayerHelperOverlay.class));
        setField(plugin, "widgetOverlay", mock(VardorvisWidgetOverlay.class));
        setField(plugin, "flashOverlay", mock(VardorvisFlashOverlay.class));
        setField(plugin, "config", new VardorvisConfig()
        {
            @Override
            public boolean automateFight()
            {
                return true;
            }

            @Override
            public HumanizationProfile humanizationProfile()
            {
                return HumanizationProfile.OFF;
            }
        });

        plugin.startUp();
        verify(keyManager).registerKeyListener(plugin.getStopAutomationHotkeyListener());

        // Standing outside the arena BEFORE engaging does NOT auto-disable automation
        when(local.getLocalLocation()).thenReturn(new net.runelite.api.coords.LocalPoint(10 * 128 + 64, 10 * 128 + 64));
        plugin.onGameTick(new GameTick());
        assertTrue(plugin.isFullAutomationActive());
        verify(configManager, never()).setConfiguration(
                VardorvisConfig.GROUP, VardorvisConfig.KEY_AUTOMATE_FIGHT, false);

        // Engage inside the 11x11 arena (1128, 3417, 0) -> sceneX=50, sceneY=49
        when(local.getLocalLocation()).thenReturn(new net.runelite.api.coords.LocalPoint(50 * 128 + 64, 49 * 128 + 64));
        plugin.getFightAutomation().setScriptPausedSupplierForTest(() -> false);
        plugin.onGameTick(new GameTick());
        assertTrue(plugin.isFullAutomationActive());

        // Teleporting outside the Ritual Site after engaging automatically disables automation
        when(local.getLocalLocation()).thenReturn(new net.runelite.api.coords.LocalPoint(10 * 128 + 64, 10 * 128 + 64));
        plugin.onGameTick(new GameTick());
        assertFalse(plugin.isFullAutomationActive());
        verify(configManager, times(1)).setConfiguration(
                VardorvisConfig.GROUP, VardorvisConfig.KEY_AUTOMATE_FIGHT, false);

        // Re-arming via ConfigChanged("automateFight" -> "true") clears override
        ConfigChanged reEnable = new ConfigChanged();
        reEnable.setGroup(VardorvisConfig.GROUP);
        reEnable.setKey(VardorvisConfig.KEY_AUTOMATE_FIGHT);
        reEnable.setNewValue("true");
        plugin.onConfigChanged(reEnable);
        assertTrue(plugin.isFullAutomationActive());

        // Pressing Stop Automation keybind immediately overrides and disables automation
        plugin.getStopAutomationHotkeyListener().hotkeyPressed();
        assertFalse(plugin.isFullAutomationActive());
        assertTrue(plugin.isAutomationStoppedOverride());
        verify(configManager, times(2)).setConfiguration(
                VardorvisConfig.GROUP, VardorvisConfig.KEY_AUTOMATE_FIGHT, false);

        plugin.shutDown();
        verify(keyManager).unregisterKeyListener(plugin.getStopAutomationHotkeyListener());
    }

    private static void setField(Object target, String name, Object value) throws Exception
    {
        Field f = target.getClass().getDeclaredField(name);
        f.setAccessible(true);
        f.set(target, value);
    }
}
