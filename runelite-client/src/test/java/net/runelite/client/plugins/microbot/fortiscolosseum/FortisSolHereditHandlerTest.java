package net.runelite.client.plugins.microbot.fortiscolosseum;

import net.runelite.api.Client;
import net.runelite.api.EquipmentInventorySlot;
import net.runelite.api.GameState;
import net.runelite.api.GraphicsObject;
import net.runelite.api.Item;
import net.runelite.api.ItemComposition;
import net.runelite.api.ItemContainer;
import net.runelite.api.NPC;
import net.runelite.api.Player;
import net.runelite.api.Prayer;
import net.runelite.api.Skill;
import net.runelite.api.WorldView;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.gameval.AnimationID;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.NpcID;
import net.runelite.api.gameval.SpotanimID;
import net.runelite.client.plugins.microbot.helpercommon.HelperClientInvoker;
import net.runelite.client.plugins.microbot.helpercommon.HelperHumanizationProfile;
import net.runelite.client.plugins.microbot.helpercommon.HelperMicroAssistDispatcher;
import net.runelite.client.plugins.microbot.helpercommon.HelperPrayerDebouncer;
import net.runelite.client.plugins.microbot.util.menu.NewMenuEntry;
import net.runelite.client.plugins.microbot.util.prayer.Rs2PrayerEnum;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class FortisSolHereditHandlerTest
{
    @Test
    public void testTripleParryExactTicksDropsEagerOverheadAndHandlesDelayedThirdHit()
    {
        SolFixture fx = new SolFixture(80, 100); // > 50% HP
        FortisColosseumConfig config = solConfig(FortisColosseumConfig.SolGrappleAssistMode.VISUAL_ONLY);

        // Eager Protect from Melee is ON when Triple Parry animation starts at tick 100
        fx.setOverhead(Prayer.PROTECT_FROM_MELEE, true);
        when(fx.sol.getAnimation()).thenReturn(AnimationID.NPC_COLOSSI_FINALBOSS_TRIPLEATTACK);
        fx.handler.onAnimationChanged(fx.sol);

        fx.tick(100, config, FortisModifierState.EMPTY);
        assertEquals(Collections.singletonList(Rs2PrayerEnum.PROTECT_MELEE), fx.toggled);

        // Tick 101: stays OFF
        fx.clearActions();
        fx.setOverhead(Prayer.PROTECT_FROM_MELEE, false);
        fx.tick(101, config, FortisModifierState.EMPTY);
        assertTrue(fx.toggled.isEmpty());

        // Tick 102 (hit 1 at 103): turn ON Melee
        fx.tick(102, config, FortisModifierState.EMPTY);
        assertEquals(Collections.singletonList(Rs2PrayerEnum.PROTECT_MELEE), fx.toggled);

        // Tick 103 (hit 1 landed): drop Melee
        fx.clearActions();
        fx.setOverhead(Prayer.PROTECT_FROM_MELEE, true);
        fx.tick(103, config, FortisModifierState.EMPTY);
        assertEquals(Collections.singletonList(Rs2PrayerEnum.PROTECT_MELEE), fx.toggled);

        // Tick 105 (hit 2 at 106): turn ON Melee
        fx.clearActions();
        fx.setOverhead(Prayer.PROTECT_FROM_MELEE, false);
        fx.tick(105, config, FortisModifierState.EMPTY);
        assertEquals(Collections.singletonList(Rs2PrayerEnum.PROTECT_MELEE), fx.toggled);

        // Tick 108 (hit 3 at 109): turn ON Melee
        fx.clearActions();
        fx.setOverhead(Prayer.PROTECT_FROM_MELEE, false);
        fx.tick(108, config, FortisModifierState.EMPTY);
        assertEquals(Collections.singletonList(Rs2PrayerEnum.PROTECT_MELEE), fx.toggled);

        // Tick 109 (hit 3 landed): drop Melee
        fx.clearActions();
        fx.setOverhead(Prayer.PROTECT_FROM_MELEE, true);
        fx.tick(109, config, FortisModifierState.EMPTY);
        assertEquals(Collections.singletonList(Rs2PrayerEnum.PROTECT_MELEE), fx.toggled);

        // Now <50% HP: hit 3 delays to start + 10
        fx.clearActions();
        fx.setOverhead(Prayer.PROTECT_FROM_MELEE, false);
        when(fx.sol.getHealthRatio()).thenReturn(40);
        when(fx.sol.getHealthScale()).thenReturn(100);
        when(fx.sol.getAnimation()).thenReturn(AnimationID.NPC_COLOSSI_FINALBOSS_TRIPLEATTACK_SHORTER);
        fx.handler.onAnimationChanged(fx.sol);
        fx.tick(200, config, FortisModifierState.EMPTY);
        fx.tick(208, config, FortisModifierState.EMPTY);
        assertTrue(fx.toggled.isEmpty());
        fx.tick(209, config, FortisModifierState.EMPTY);
        assertEquals(Collections.singletonList(Rs2PrayerEnum.PROTECT_MELEE), fx.toggled);
    }

    @Test
    public void testGrappleModesAndEmptySlotSafety()
    {
        // VISUAL_ONLY: 0 invocations
        SolFixture visual = new SolFixture(60, 100);
        FortisColosseumConfig visualCfg = solConfig(FortisColosseumConfig.SolGrappleAssistMode.VISUAL_ONLY);
        visual.handler.onOverheadTextChanged(visual.sol, "I'LL BREAK YOUR BACK!");
        for (int t = 100; t <= 104; t++)
        {
            visual.tick(t, visualCfg, FortisModifierState.EMPTY);
        }
        assertTrue(visual.invoked.isEmpty());

        // AUTO_SAFE_DEFEND: fires exactly once on elapsed == 1 (tick 101)
        SolFixture safe = new SolFixture(60, 100);
        FortisColosseumConfig safeCfg = solConfig(FortisColosseumConfig.SolGrappleAssistMode.AUTO_SAFE_DEFEND);
        safe.handler.onOverheadTextChanged(safe.sol, "I'LL BREAK YOUR BACK!");
        safe.tick(100, safeCfg, FortisModifierState.EMPTY);
        assertTrue(safe.invoked.isEmpty());
        safe.tick(101, safeCfg, FortisModifierState.EMPTY);
        assertEquals(1, safe.invoked.size());
        assertEquals(InterfaceID.Wornitems.SLOT1, safe.invoked.get(0).getParam1());
        safe.tick(102, safeCfg, FortisModifierState.EMPTY);
        safe.tick(103, safeCfg, FortisModifierState.EMPTY);
        assertEquals(1, safe.invoked.size());

        // AUTO_PERFECT_PARRY: fires exactly once on elapsed == 3 (tick 103), cancels if already resolved
        SolFixture parry = new SolFixture(60, 100);
        FortisColosseumConfig parryCfg = solConfig(FortisColosseumConfig.SolGrappleAssistMode.AUTO_PERFECT_PARRY);
        parry.handler.onOverheadTextChanged(parry.sol, "I'LL CRUSH YOUR BODY!");
        parry.tick(100, parryCfg, FortisModifierState.EMPTY);
        parry.tick(101, parryCfg, FortisModifierState.EMPTY);
        parry.tick(102, parryCfg, FortisModifierState.EMPTY);
        assertTrue(parry.invoked.isEmpty());
        parry.tick(103, parryCfg, FortisModifierState.EMPTY);
        assertEquals(1, parry.invoked.size());
        assertEquals(InterfaceID.Wornitems.SLOT4, parry.invoked.get(0).getParam1());

        // Empty slot is never clicked
        SolFixture empty = new SolFixture(60, 100);
        empty.wornItems[EquipmentInventorySlot.BOOTS.getSlotIdx()] = new Item(-1, 0);
        empty.handler.onOverheadTextChanged(empty.sol, "I'LL CUT YOUR FEET OFF!");
        empty.tick(100, safeCfg, FortisModifierState.EMPTY);
        empty.tick(101, safeCfg, FortisModifierState.EMPTY);
        assertTrue(empty.invoked.isEmpty());
    }

    @Test
    public void testLiveGfxTrackingAndPostDeathVolatilityBlast()
    {
        SolFixture fx = new SolFixture(5, 100);
        FortisColosseumConfig cfg = solConfig(FortisColosseumConfig.SolGrappleAssistMode.VISUAL_ONLY);

        GraphicsObject laserGfx = mock(GraphicsObject.class);
        when(laserGfx.getId()).thenReturn(SpotanimID.VFX_COLOSSEUM_CRYSTAL_CHARGE_01_BEAM_01);
        when(laserGfx.getLocation()).thenReturn(new LocalPoint(32 * 128 + 64, 31 * 128 + 64));
        fx.handler.onGraphicsObjectCreated(fx.client, laserGfx, 100);

        GraphicsObject sandGfx = mock(GraphicsObject.class);
        when(sandGfx.getId()).thenReturn(SpotanimID.VFX_COLOSSEUM_SUNFIRE_LIGHTNING_01_BEAM_01);
        when(sandGfx.getLocation()).thenReturn(new LocalPoint(33 * 128 + 64, 31 * 128 + 64));
        fx.handler.onGraphicsObjectCreated(fx.client, sandGfx, 100);

        FortisModifierState volMods = new FortisModifierState(0, 0, 0, 0, 0, 0, 0, 1, 0, 0, 0);
        FortisSolHereditHandler.SolStateSnapshot liveSnap = fx.tick(100, cfg, volMods);
        assertTrue(liveSnap.isPlayerInLaserDanger());
        assertTrue(liveSnap.getIncomingSandTiles().contains(FortisColosseumConstants.templatePoint(33, 31)));

        // Sol dies with Volatility 1 -> blast danger persists for 4 ticks
        when(fx.sol.getAnimation()).thenReturn(AnimationID.NPC_COLOSSI_FINALBOSS_01_DEATH);
        fx.handler.onAnimationChanged(fx.sol);
        FortisSolHereditHandler.SolStateSnapshot deathSnap = fx.tick(101, cfg, volMods);
        assertTrue(deathSnap.isSolDead());
        assertTrue(deathSnap.isPlayerInVolatilityDanger());
        assertFalse(deathSnap.getVolatilityBlastTiles().isEmpty());
    }

    @Test
    public void testResolveNpcSwTemplateConvertsCenteredLocalLocation()
    {
        SolFixture fx = new SolFixture(80, 100);
        // RuneLite getLocalLocation() returns the center tile of a 5x5 NPC: (32, 34) -> SW must be (30, 32)
        when(fx.sol.getWorldLocation()).thenReturn(null);
        when(fx.sol.getLocalLocation()).thenReturn(new LocalPoint(32 * 128 + 64, 34 * 128 + 64));
        assertEquals(FortisColosseumConstants.templatePoint(30, 32),
                FortisSolHereditHandler.resolveNpcSwTemplate(fx.client, fx.wv, fx.sol, FortisColosseumConstants.SOL_SIZE));
    }

    @Test
    public void testAutoKeepOverheadsOffWorksWhenTripleParryDisabled()
    {
        SolFixture fx = new SolFixture(80, 100);
        FortisColosseumConfig manualParryKeepOff = new FortisColosseumConfig()
        {
            @Override
            public HelperHumanizationProfile humanizationProfile()
            {
                return HelperHumanizationProfile.OFF;
            }

            @Override
            public boolean autoSolTripleParry()
            {
                return false;
            }

            @Override
            public boolean autoSolKeepOverheadsOff()
            {
                return true;
            }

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
        };

        fx.setOverhead(Prayer.PROTECT_FROM_MAGIC, true);
        fx.tick(100, manualParryKeepOff, FortisModifierState.EMPTY);
        assertEquals(Collections.singletonList(Rs2PrayerEnum.PROTECT_MAGIC), fx.toggled);
    }

    @Test
    public void testGrappleDuplicateChatDeduplicatesAndClearsOnResolve()
    {
        SolFixture fx = new SolFixture(60, 100);
        FortisColosseumConfig safeCfg = solConfig(FortisColosseumConfig.SolGrappleAssistMode.AUTO_SAFE_DEFEND);

        // Overhead arrives on tick 100, duplicate chat arrives on tick 101 -> must NOT shift window or fire twice
        fx.handler.onOverheadTextChanged(fx.sol, "I'LL BREAK YOUR BACK!");
        fx.tick(100, safeCfg, FortisModifierState.EMPTY);
        fx.handler.onChatMessage("Sol Heredit: I'LL BREAK YOUR BACK!");
        fx.tick(101, safeCfg, FortisModifierState.EMPTY);
        assertEquals(1, fx.invoked.size());

        // Subsequent ticks inside window do NOT fire a second time
        fx.tick(102, safeCfg, FortisModifierState.EMPTY);
        assertEquals(1, fx.invoked.size());

        // Resolve message clears grapple immediately
        assertTrue(fx.handler.onChatMessage("You successfully defend your back from Sol Heredit's grapple!"));
        assertFalse(fx.handler.isGrappleActiveNow());
    }

    @Test
    public void testBalancedTripleParryCancelsStalePendingMeleeOnDropTick() throws Exception
    {
        SolFixture fx = new SolFixture(80, 100);
        fx.dispatcher.setSynchronousTestModeForTest(false);
        FortisColosseumConfig balancedCfg = new FortisColosseumConfig()
        {
            @Override
            public HelperHumanizationProfile humanizationProfile()
            {
                return HelperHumanizationProfile.BALANCED;
            }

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
        };

        when(fx.sol.getAnimation()).thenReturn(AnimationID.NPC_COLOSSI_FINALBOSS_TRIPLEATTACK);
        fx.handler.onAnimationChanged(fx.sol);
        fx.tick(100, balancedCfg, FortisModifierState.EMPTY);
        // Tick 102 schedules delayed PROTECT_MELEE ON
        fx.tick(102, balancedCfg, FortisModifierState.EMPTY);
        // Tick 103 (DROP_OFF_NOW) arrives BEFORE click fires/flips varbit -> must cancel stale pending ON task!
        fx.setOverhead(Prayer.PROTECT_FROM_MELEE, false);
        fx.tick(103, balancedCfg, FortisModifierState.EMPTY);
        Thread.sleep(120L);
        assertTrue("Stale pending PROTECT_MELEE ON must be cancelled on DROP_OFF_NOW tick", fx.invoked.isEmpty());
        fx.dispatcher.shutdown();
    }

    private static FortisColosseumConfig solConfig(FortisColosseumConfig.SolGrappleAssistMode grappleMode)
    {
        return new FortisColosseumConfig()
        {
            @Override
            public HelperHumanizationProfile humanizationProfile()
            {
                return HelperHumanizationProfile.OFF;
            }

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
            public SolGrappleAssistMode solGrappleAssistMode()
            {
                return grappleMode;
            }
        };
    }

    private static final class SolFixture
    {
        final Client client = mock(Client.class);
        final WorldView wv = mock(WorldView.class);
        final Player local = mock(Player.class);
        final NPC sol = mock(NPC.class);
        final Item[] wornItems = new Item[14];
        final FortisSolHereditHandler handler = new FortisSolHereditHandler();
        final HelperPrayerDebouncer debouncer = new HelperPrayerDebouncer();
        final HelperPrayerDebouncer gate = new HelperPrayerDebouncer();
        final HelperClientInvoker invoker = new HelperClientInvoker();
        final FortisHumanizer humanizer = new FortisHumanizer();
        final HelperMicroAssistDispatcher dispatcher = new HelperMicroAssistDispatcher("sol-test");
        final AtomicLong fakeClock = new AtomicLong(1_000L);
        final List<Rs2PrayerEnum> toggled = new ArrayList<>();
        final List<NewMenuEntry> invoked = new ArrayList<>();

        SolFixture(int hpRatio, int hpScale)
        {
            when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
            when(client.getLocalPlayer()).thenReturn(local);
            when(client.getTopLevelWorldView()).thenReturn(wv);
            when(client.getWorldView(anyInt())).thenReturn(wv);
            when(wv.isInstance()).thenReturn(false);
            when(wv.getBaseX()).thenReturn(FortisColosseumConstants.TEMPLATE_ORIGIN_X);
            when(wv.getBaseY()).thenReturn(FortisColosseumConstants.TEMPLATE_ORIGIN_Y);
            when(wv.getPlane()).thenReturn(0);
            when(wv.getGraphicsObjects()).thenReturn(null);

            when(local.isDead()).thenReturn(false);
            when(local.getLocalLocation()).thenReturn(new LocalPoint(32 * 128 + 64, 31 * 128 + 64));
            when(client.getBoostedSkillLevel(Skill.HITPOINTS)).thenReturn(99);
            when(client.getBoostedSkillLevel(Skill.PRAYER)).thenReturn(80);
            when(client.getRealSkillLevel(Skill.PRAYER)).thenReturn(80);

            when(sol.getId()).thenReturn(NpcID.COLOSSEUM_SOL_P1);
            when(sol.getIndex()).thenReturn(99);
            when(sol.isDead()).thenReturn(false);
            when(sol.getHealthRatio()).thenReturn(hpRatio);
            when(sol.getHealthScale()).thenReturn(hpScale);
            when(sol.getOrientation()).thenReturn(0);
            // RuneLite getLocalLocation() returns the center tile of a 5x5 NPC: (32, 34) -> SW (30, 32)
            when(sol.getLocalLocation()).thenReturn(new LocalPoint(32 * 128 + 64, 34 * 128 + 64));
            doReturn(new SimpleIndexedSet<>(Collections.singletonList(sol))).when(wv).npcs();

            for (int i = 0; i < wornItems.length; i++)
            {
                wornItems[i] = new Item(-1, 0);
            }
            wornItems[EquipmentInventorySlot.CAPE.getSlotIdx()] = new Item(ItemID.TZHAAR_CAPE_FIRE, 1);
            wornItems[EquipmentInventorySlot.BODY.getSlotIdx()] = new Item(ItemID.ECLIPSE_MOON_CHESTPLATE, 1);
            wornItems[EquipmentInventorySlot.BOOTS.getSlotIdx()] = new Item(ItemID.ARANEA_BOOTS, 1);
            wornItems[EquipmentInventorySlot.WEAPON.getSlotIdx()] = new Item(ItemID.ABYSSAL_TENTACLE, 1);
            ItemContainer worn = mock(ItemContainer.class);
            when(worn.getItems()).thenReturn(wornItems);
            when(client.getItemContainer(InventoryID.WORN)).thenReturn(worn);

            ItemComposition tentComp = mock(ItemComposition.class);
            when(tentComp.getName()).thenReturn("Abyssal tentacle");
            when(client.getItemDefinition(ItemID.ABYSSAL_TENTACLE)).thenReturn(tentComp);

            debouncer.setClockForTest(fakeClock::get);
            debouncer.setToggleActionForTest(toggled::add);
            gate.setClockForTest(fakeClock::get);
            gate.setToggleActionForTest(p -> {});
            invoker.setInvokeActionForTest((entry, rect) -> invoked.add(entry));
            dispatcher.setSynchronousTestModeForTest(true);
            dispatcher.setQuickMenuInvokerForTest((entry, rect) -> invoked.add(entry));
        }

        void setOverhead(Prayer p, boolean active)
        {
            when(client.isPrayerActive(p)).thenReturn(active);
            when(client.getVarbitValue(p.getVarbit())).thenReturn(active ? 1 : 0);
        }

        void clearActions()
        {
            toggled.clear();
            invoked.clear();
        }

        FortisSolHereditHandler.SolStateSnapshot tick(int tickCount, FortisColosseumConfig config, FortisModifierState mods)
        {
            when(client.getTickCount()).thenReturn(tickCount);
            fakeClock.addAndGet(1_000L);
            FortisWaveHandler.WaveStateSnapshot waveSnap = new FortisWaveHandler.WaveStateSnapshot(
                    true, 12, false, false, true, false, false, true, 10, 0,
                    mods, null, false, null, null, false,
                    Collections.emptyList(), Collections.emptySet(), Collections.emptySet(),
                    Collections.emptySet(), Collections.emptySet(), Collections.emptySet(), false, null
            );
            FortisSolHereditHandler.SolStateSnapshot snap = handler.onGameTick(
                    client, tickCount, config, waveSnap, ItemID.ABYSSAL_TENTACLE, "Abyssal tentacle");
            handler.processAssists(
                    client, null, config, waveSnap, debouncer, gate, invoker, humanizer, dispatcher,
                    config.humanizationProfile(), Collections.emptyList(), ItemID.ABYSSAL_TENTACLE, "Abyssal tentacle",
                    tickCount, () -> true, () -> true
            );
            return snap;
        }
    }

    private static final class SimpleIndexedSet<T> implements net.runelite.api.IndexedObjectSet<T>
    {
        private final List<T> items;

        SimpleIndexedSet(List<T> items)
        {
            this.items = items;
        }

        @Override
        public T byIndex(int index)
        {
            return null;
        }

        @Override
        public java.util.Iterator<T> iterator()
        {
            return items.iterator();
        }
    }
}
