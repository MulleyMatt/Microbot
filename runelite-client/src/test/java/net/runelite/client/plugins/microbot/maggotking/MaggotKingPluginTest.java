package net.runelite.client.plugins.microbot.maggotking;

import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.ItemComposition;
import net.runelite.api.KeyCode;
import net.runelite.api.Menu;
import net.runelite.api.MenuAction;
import net.runelite.api.MenuEntry;
import net.runelite.api.NPC;
import net.runelite.api.Player;
import net.runelite.api.Point;
import net.runelite.api.Projectile;
import net.runelite.api.Skill;
import net.runelite.api.WorldView;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.ActorDeath;
import net.runelite.api.events.AnimationChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.GrandExchangeSearched;
import net.runelite.api.events.InteractingChanged;
import net.runelite.api.events.NpcDespawned;
import net.runelite.api.events.NpcSpawned;
import net.runelite.api.events.PostMenuSort;
import net.runelite.api.events.ProjectileMoved;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.NpcID;
import net.runelite.api.gameval.VarClientID;
import net.runelite.api.widgets.Widget;
import net.runelite.api.widgets.WidgetType;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.game.ItemManager;
import net.runelite.client.game.SpriteManager;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.bank.BankSearch;
import net.runelite.client.plugins.microbot.helpercommon.HelperGearSwitcher;
import net.runelite.client.plugins.microbot.helpercommon.HelperHumanizationProfile;
import net.runelite.client.plugins.microbot.helpercommon.HelperMicroAssistDispatcher;
import net.runelite.client.plugins.microbot.maggotking.overlays.MaggotKingFlashOverlay;
import net.runelite.client.plugins.microbot.maggotking.overlays.MaggotKingHudOverlay;
import net.runelite.client.plugins.microbot.maggotking.overlays.MaggotKingPrayerHelperOverlay;
import net.runelite.client.plugins.microbot.maggotking.overlays.MaggotKingSceneOverlay;
import net.runelite.client.plugins.microbot.maggotking.overlays.MaggotKingWidgetOverlay;
import net.runelite.client.plugins.microbot.util.menu.NewMenuEntry;
import net.runelite.client.plugins.microbot.util.prayer.Rs2Prayer;
import net.runelite.client.plugins.microbot.util.prayer.Rs2PrayerEnum;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.ui.overlay.components.LineComponent;
import org.junit.After;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class MaggotKingPluginTest
{
    private MaggotKingMicroAssistController controllerToShutdown;

    @After
    public void tearDown()
    {
        if (controllerToShutdown != null)
        {
            controllerToShutdown.shutdown();
            controllerToShutdown = null;
        }
    }

    @Test
    public void testPluginDescriptorIncludesUserTag()
    {
        PluginDescriptor descriptor = MaggotKingPlugin.class.getAnnotation(PluginDescriptor.class);
        assertNotNull(descriptor);
        assertTrue(Arrays.asList(descriptor.tags()).contains("user"));
    }

    @Test
    public void testStartUpAndShutDownDeferBankGeAndHintArrowToClientThread() throws Exception
    {
        MaggotKingPlugin plugin = new MaggotKingPlugin();
        Client client = mock(Client.class);
        ClientThread clientThread = mock(ClientThread.class);
        OverlayManager overlayManager = mock(OverlayManager.class);
        MaggotKingConfig config = new MaggotKingConfig() {};
        MaggotKingSupplyCalculator supplyCalculator = mock(MaggotKingSupplyCalculator.class);
        MaggotKingBankInterface bankInterface = mock(MaggotKingBankInterface.class);
        MaggotKingGrandExchangeInterface geInterface = mock(MaggotKingGrandExchangeInterface.class);

        when(bankInterface.isBankOpen()).thenReturn(true);
        when(geInterface.isAtGrandExchange()).thenReturn(true);

        WorldView wv = mock(WorldView.class);
        @SuppressWarnings("unchecked")
        net.runelite.api.IndexedObjectSet<NPC> emptyNpcs = mock(net.runelite.api.IndexedObjectSet.class);
        when(emptyNpcs.iterator()).thenReturn(Collections.emptyIterator());
        doReturn(emptyNpcs).when(wv).npcs();
        when(client.getTopLevelWorldView()).thenReturn(wv);

        setField(plugin, "client", client);
        setField(plugin, "clientThread", clientThread);
        setField(plugin, "overlayManager", overlayManager);
        setField(plugin, "config", config);
        setField(plugin, "supplyCalculator", supplyCalculator);
        setField(plugin, "bankInterface", bankInterface);
        setField(plugin, "geInterface", geInterface);
        setField(plugin, "hudOverlay", mock(MaggotKingHudOverlay.class));
        setField(plugin, "sceneOverlay", mock(MaggotKingSceneOverlay.class));
        setField(plugin, "prayerHelperOverlay", mock(MaggotKingPrayerHelperOverlay.class));
        setField(plugin, "widgetOverlay", mock(MaggotKingWidgetOverlay.class));
        setField(plugin, "flashOverlay", mock(MaggotKingFlashOverlay.class));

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
        verify(client, never()).clearHintArrow();

        ArgumentCaptor<Runnable> stopCaptor = ArgumentCaptor.forClass(Runnable.class);
        verify(clientThread, times(2)).invokeLater(stopCaptor.capture());
        stopCaptor.getValue().run();
        verify(bankInterface).destroy();
        verify(geInterface).destroy();
        verify(client).clearHintArrow();
    }

    @Test
    public void testBankAndGeFilterWidgetsInitDestroyRepeatedAndDetachedChildren()
    {
        Client client = mock(Client.class);
        ClientThread clientThread = mock(ClientThread.class);
        BankSearch bankSearch = mock(BankSearch.class);
        ItemManager itemManager = mock(ItemManager.class);
        MaggotKingSupplyCalculator supplyCalculator = mock(MaggotKingSupplyCalculator.class);
        MaggotKingConfig config = new MaggotKingConfig() {};

        when(supplyCalculator.getMissingBankItemIds()).thenReturn(Collections.singleton(ItemID.ANGLERFISH));
        when(supplyCalculator.getMissingTradeableItemIds()).thenReturn(Collections.singleton(ItemID.ANGLERFISH));
        when(itemManager.canonicalize(anyInt())).thenAnswer(inv -> inv.getArgument(0));

        ItemComposition tradeableComp = mock(ItemComposition.class);
        when(tradeableComp.isGeTradeable()).thenReturn(true);
        when(itemManager.getItemComposition(ItemID.ANGLERFISH)).thenReturn(tradeableComp);

        // Bank widget tree including repeated init and detached dynamic children array
        Widget bankUniverse = mock(Widget.class);
        Widget bankBg1 = mock(Widget.class);
        Widget bankIcon1 = mock(Widget.class);
        Widget bankBg2 = mock(Widget.class);
        Widget bankIcon2 = mock(Widget.class);
        when(client.getWidget(InterfaceID.Bankmain.UNIVERSE)).thenReturn(bankUniverse);
        when(bankUniverse.isHidden()).thenReturn(false);
        when(bankUniverse.createChild(-1, WidgetType.GRAPHIC))
                .thenReturn(bankBg1, bankIcon1, bankBg2, bankIcon2);
        // Simulate detached dynamic children array that does not contain previously created widgets
        when(bankUniverse.getDynamicChildren()).thenReturn(new Widget[]{mock(Widget.class)});

        MaggotKingBankInterface bankInterface = new MaggotKingBankInterface(
                client, clientThread, bankSearch, supplyCalculator, config, itemManager);
        assertTrue(bankInterface.isBankOpen());
        bankInterface.init();
        bankInterface.activateFilter();
        assertTrue(bankInterface.isActive());
        assertTrue(bankInterface.shouldShowItem(ItemID.ANGLERFISH));
        assertFalse(bankInterface.shouldShowItem(ItemID.SHARK));

        // Repeated init() must clean up old widgets without NPE even when children are detached
        bankInterface.init();
        bankInterface.destroy();
        assertFalse(bankInterface.isActive());
        // Repeated destroy() must be idempotent
        bankInterface.destroy();
        assertFalse(bankInterface.isActive());

        // GE widget tree including repeated init and detached dynamic children
        Player local = mock(Player.class);
        when(client.getLocalPlayer()).thenReturn(local);
        when(local.getWorldLocation()).thenReturn(new WorldPoint(3164, 3489, 0));

        Widget mesLayer = mock(Widget.class);
        Widget geBg1 = mock(Widget.class);
        Widget geIcon1 = mock(Widget.class);
        Widget geTitle1 = mock(Widget.class);
        Widget geBg2 = mock(Widget.class);
        Widget geIcon2 = mock(Widget.class);
        Widget geTitle2 = mock(Widget.class);
        when(client.getWidget(InterfaceID.Chatbox.MES_LAYER)).thenReturn(mesLayer);
        when(mesLayer.isHidden()).thenReturn(false);
        when(mesLayer.createChild(-1, WidgetType.GRAPHIC))
                .thenReturn(geBg1, geIcon1, geBg2, geIcon2);
        when(mesLayer.createChild(-1, WidgetType.TEXT))
                .thenReturn(geTitle1, geTitle2);
        when(mesLayer.getDynamicChildren()).thenReturn(new Widget[]{mock(Widget.class)});

        MaggotKingGrandExchangeInterface geInterface = new MaggotKingGrandExchangeInterface(
                client, clientThread, supplyCalculator, config, itemManager);
        assertTrue(geInterface.isAtGrandExchange());
        geInterface.init();
        geInterface.init();
        geInterface.refreshMissingTradeableIds();

        GrandExchangeSearched searchEvent = new GrandExchangeSearched();
        when(client.getVarcStrValue(VarClientID.MESLAYERINPUT)).thenReturn(MaggotKingGrandExchangeInterface.SEARCH_TAG);
        geInterface.onGrandExchangeSearched(searchEvent);
        assertTrue(searchEvent.isConsumed());
        verify(client).setGeSearchResultIds(new short[]{(short) ItemID.ANGLERFISH});

        geInterface.destroy();
        assertFalse(geInterface.isActive());
        geInterface.destroy();
        assertFalse(geInterface.isActive());
    }

    @Test
    public void testPostMenuSortSwapsWalkHereCorpseAndScouts() throws Exception
    {
        MaggotKingPlugin plugin = new MaggotKingPlugin();
        Client client = mock(Client.class);
        Menu menu = mock(Menu.class);
        when(client.getMenu()).thenReturn(menu);
        when(client.isMenuOpen()).thenReturn(false);
        when(client.isWidgetSelected()).thenReturn(false);

        MaggotKingConfig config = new MaggotKingConfig()
        {
            @Override
            public boolean shiftClickWalkHere()
            {
                return true;
            }

            @Override
            public boolean leftClickCorpseSwap()
            {
                return true;
            }

            @Override
            public CorpseLootPreference corpseLootPreference()
            {
                return CorpseLootPreference.TAKE_EGGS;
            }

            @Override
            public boolean leftClickScoutTravelSwap()
            {
                return true;
            }
        };

        setField(plugin, "client", client);
        setField(plugin, "config", config);

        // Shift + Walk Here over Maggot King, Ur-maggot larvae, and Maggot King head clickbox
        when(client.isKeyPressed(KeyCode.KC_SHIFT)).thenReturn(true);
        for (String target : Arrays.asList(
                "<col=ffff00>Maggot King</col>  (level-700)",
                "Ur-maggot larvae  (level-100)",
                "Maggot King head"))
        {
            MenuEntry walk = menuEntry("Walk here", "", MenuAction.WALK);
            MenuEntry attack = menuEntry("Attack", target, MenuAction.NPC_SECOND_OPTION);
            MenuEntry[] entries = {menuEntry("Cancel", "", MenuAction.CANCEL), walk, attack};
            when(menu.getMenuEntries()).thenReturn(entries);

            plugin.onPostMenuSort(new PostMenuSort());
            assertSame("Expected Walk here swapped to top for " + target, walk, entries[entries.length - 1]);
            assertSame(attack, entries[1]);
        }

        // Ctrl + Walk Here also swaps
        when(client.isKeyPressed(KeyCode.KC_SHIFT)).thenReturn(false);
        when(client.isKeyPressed(KeyCode.KC_CONTROL)).thenReturn(true);
        MenuEntry walkCtrl = menuEntry("Walk here", "", MenuAction.WALK);
        MenuEntry attackCtrl = menuEntry("Attack", "Maggot King", MenuAction.NPC_SECOND_OPTION);
        MenuEntry[] ctrlEntries = {walkCtrl, attackCtrl};
        when(menu.getMenuEntries()).thenReturn(ctrlEntries);
        plugin.onPostMenuSort(new PostMenuSort());
        assertSame(walkCtrl, ctrlEntries[ctrlEntries.length - 1]);

        // Unrelated target is not swapped
        MenuEntry walkOther = menuEntry("Walk here", "", MenuAction.WALK);
        MenuEntry attackOther = menuEntry("Attack", "Sanguidae", MenuAction.NPC_SECOND_OPTION);
        MenuEntry[] otherEntries = {walkOther, attackOther};
        when(menu.getMenuEntries()).thenReturn(otherEntries);
        plugin.onPostMenuSort(new PostMenuSort());
        assertSame(attackOther, otherEntries[otherEntries.length - 1]);

        // No modifier pressed -> Corpse preference swap promotes Take-eggs
        when(client.isKeyPressed(KeyCode.KC_CONTROL)).thenReturn(false);
        MenuEntry takeEggs = menuEntry("Take-eggs", "Maggot King", MenuAction.NPC_THIRD_OPTION);
        MenuEntry openStomach = menuEntry("Open-stomach", "Maggot King", MenuAction.NPC_FIRST_OPTION);
        MenuEntry[] corpseEntries = {menuEntry("Cancel", "", MenuAction.CANCEL), takeEggs, openStomach};
        when(menu.getMenuEntries()).thenReturn(corpseEntries);
        plugin.onPostMenuSort(new PostMenuSort());
        assertSame(takeEggs, corpseEntries[corpseEntries.length - 1]);

        // Open-stomach preference swaps Open-stomach to top
        MenuEntry openStomach2 = menuEntry("Open-stomach", "Maggot King", MenuAction.NPC_FIRST_OPTION);
        MenuEntry takeEggs2 = menuEntry("Take-eggs", "Maggot King", MenuAction.NPC_THIRD_OPTION);
        MenuEntry[] corpseEntries2 = {openStomach2, takeEggs2};
        assertTrue(MaggotKingMicroAssistController.swapCorpseOptionToTop(menu, corpseEntries2, "Open-stomach"));
        assertSame(openStomach2, corpseEntries2[corpseEntries2.length - 1]);

        // Missing one of the two corpse options -> no swap
        MenuEntry[] nonCorpseEntries = {menuEntry("Open-stomach", "Something", MenuAction.NPC_FIRST_OPTION), menuEntry("Talk-to", "Something", MenuAction.NPC_FIRST_OPTION)};
        assertFalse(MaggotKingMicroAssistController.swapCorpseOptionToTop(menu, nonCorpseEntries, "Open-stomach"));

        // Left-click scout travel swap: Follow (west scout) and Sangvesti (east scout)
        MenuEntry follow = menuEntry("Follow", "Aranei scout", MenuAction.NPC_THIRD_OPTION);
        MenuEntry talkWest = menuEntry("Talk-to", "Aranei scout", MenuAction.NPC_FIRST_OPTION);
        MenuEntry[] westEntries = {follow, talkWest};
        when(menu.getMenuEntries()).thenReturn(westEntries);
        plugin.onPostMenuSort(new PostMenuSort());
        assertSame(follow, westEntries[westEntries.length - 1]);

        MenuEntry sangvesti = menuEntry("Sangvesti", "Aranei scout", MenuAction.NPC_THIRD_OPTION);
        MenuEntry talkEast = menuEntry("Talk-to", "Aranei scout", MenuAction.NPC_FIRST_OPTION);
        MenuEntry[] eastEntries = {sangvesti, talkEast};
        when(menu.getMenuEntries()).thenReturn(eastEntries);
        plugin.onPostMenuSort(new PostMenuSort());
        assertSame(sangvesti, eastEntries[eastEntries.length - 1]);

        // When both Follow and Sangvesti exist, Sangvesti must NOT overwrite Follow
        MenuEntry bothFollow = menuEntry("Follow", "Aranei scout", MenuAction.NPC_THIRD_OPTION);
        MenuEntry bothSangvesti = menuEntry("Sangvesti", "Aranei scout", MenuAction.NPC_FOURTH_OPTION);
        MenuEntry bothTalk = menuEntry("Talk-to", "Aranei scout", MenuAction.NPC_FIRST_OPTION);
        MenuEntry[] bothEntries = {bothFollow, bothSangvesti, bothTalk};
        when(menu.getMenuEntries()).thenReturn(bothEntries);
        plugin.onPostMenuSort(new PostMenuSort());
        assertSame(bothFollow, bothEntries[bothEntries.length - 1]);

        // Menu open blocks swaps
        when(client.isMenuOpen()).thenReturn(true);
        MenuEntry followBlocked = menuEntry("Follow", "Aranei scout", MenuAction.NPC_THIRD_OPTION);
        MenuEntry talkBlocked = menuEntry("Talk-to", "Aranei scout", MenuAction.NPC_FIRST_OPTION);
        MenuEntry[] blockedEntries = {followBlocked, talkBlocked};
        when(menu.getMenuEntries()).thenReturn(blockedEntries);
        plugin.onPostMenuSort(new PostMenuSort());
        assertSame(talkBlocked, blockedEntries[blockedEntries.length - 1]);
    }

    @Test
    public void testScreechUrgentPrayOffAboveTwentyPercentWithOffAndBalancedProfiles() throws Exception
    {
        MaggotKingPlugin plugin = new MaggotKingPlugin();
        MaggotKingMicroAssistController controller = plugin.getMicroAssistController();
        controllerToShutdown = controller;
        controller.setSynchronousTestModeForTest(true);

        List<NewMenuEntry> dispatched = new ArrayList<>();
        List<Long> sleeps = new ArrayList<>();
        List<Rs2PrayerEnum> debouncedToggles = new ArrayList<>();
        setupDispatcherSeams(controller, dispatched, sleeps);
        controller.getPrayerDebouncer().setToggleActionForTest(debouncedToggles::add);
        AtomicLong clock = new AtomicLong(10_000L);
        controller.getPrayerDebouncer().setClockForTest(clock::get);

        Client client = mockAliveClient(80, 99, 60, 70);
        when(client.getVarbitValue(Rs2PrayerEnum.PROTECT_RANGE.getVarbit())).thenReturn(1);
        setField(plugin, "client", client);
        setField(plugin, "clientThread", mock(ClientThread.class));

        NPC boss = mock(NPC.class);
        when(boss.getId()).thenReturn(MaggotKingIds.NPC_MAGGOT_KING);
        when(boss.getHealthRatio()).thenReturn(50);
        when(boss.getHealthScale()).thenReturn(100);
        when(boss.getAnimation()).thenReturn(MaggotKingIds.ANIM_SCREECH);

        // BALANCED profile dispatches urgent Pray-OFF immediately in same event (no wait for next tick)
        MaggotKingConfig balancedConfig = new MaggotKingConfig()
        {
            @Override
            public HelperHumanizationProfile humanizationProfile()
            {
                return HelperHumanizationProfile.BALANCED;
            }
        };
        setField(plugin, "config", balancedConfig);

        NpcSpawned spawned = new NpcSpawned(boss);
        plugin.onNpcSpawned(spawned);
        assertEquals(MaggotKingCombatTracker.OverheadDecision.PROTECT_MISSILES, plugin.getCombatTracker().getOverheadDecision());

        AnimationChanged anim = new AnimationChanged();
        anim.setActor(boss);
        plugin.onAnimationChanged(anim);

        assertEquals(MaggotKingCombatTracker.OverheadDecision.PRAY_OFF, plugin.getCombatTracker().getOverheadDecision());
        assertEquals(1, dispatched.size());
        assertEquals(MenuAction.CC_OP, dispatched.get(0).getType());
        assertEquals(Rs2PrayerEnum.PROTECT_RANGE.getIndex(), dispatched.get(0).getParam1());
        assertEquals(1, sleeps.size());
        assertTrue("Urgent screech delay should be <= URGENT_SCREECH_MAX_DELAY_MS",
                sleeps.get(0) <= MaggotKingMicroAssistController.URGENT_SCREECH_MAX_DELAY_MS);

        // OFF profile toggles off synchronously via prayerDebouncer with zero sleep
        dispatched.clear();
        sleeps.clear();
        MaggotKingConfig offConfig = new MaggotKingConfig()
        {
            @Override
            public HelperHumanizationProfile humanizationProfile()
            {
                return HelperHumanizationProfile.OFF;
            }
        };
        controller.handleUrgentScreechPrayOff(client, null, offConfig, 20, () -> true);
        assertEquals(Collections.singletonList(Rs2PrayerEnum.PROTECT_RANGE), debouncedToggles);
        assertTrue(dispatched.isEmpty());
        assertTrue(sleeps.isEmpty());
    }

    @Test
    public void testWeaponAwareOffensivePrayerResolutionAndToggle()
    {
        assertEquals(MaggotKingConfig.OffensivePrayerMode.RANGED,
                MaggotKingMicroAssistController.resolveOffensiveStyle(MaggotKingConfig.OffensivePrayerMode.RANGED, "Inquisitor's mace"));
        assertEquals(MaggotKingConfig.OffensivePrayerMode.MELEE,
                MaggotKingMicroAssistController.resolveOffensiveStyle(MaggotKingConfig.OffensivePrayerMode.MELEE, "Zaryte crossbow"));
        assertEquals(MaggotKingConfig.OffensivePrayerMode.MAGIC,
                MaggotKingMicroAssistController.resolveOffensiveStyle(MaggotKingConfig.OffensivePrayerMode.MAGIC, "Zaryte crossbow"));

        assertEquals(MaggotKingConfig.OffensivePrayerMode.RANGED,
                MaggotKingMicroAssistController.resolveOffensiveStyle(MaggotKingConfig.OffensivePrayerMode.AUTO, "Zaryte crossbow"));
        assertEquals(MaggotKingConfig.OffensivePrayerMode.RANGED,
                MaggotKingMicroAssistController.resolveOffensiveStyle(MaggotKingConfig.OffensivePrayerMode.AUTO, "Venator bow"));
        assertEquals(MaggotKingConfig.OffensivePrayerMode.RANGED,
                MaggotKingMicroAssistController.resolveOffensiveStyle(MaggotKingConfig.OffensivePrayerMode.AUTO, "Heavy ballista"));
        assertEquals(MaggotKingConfig.OffensivePrayerMode.MAGIC,
                MaggotKingMicroAssistController.resolveOffensiveStyle(MaggotKingConfig.OffensivePrayerMode.AUTO, "Tumeken's shadow"));
        assertEquals(MaggotKingConfig.OffensivePrayerMode.MAGIC,
                MaggotKingMicroAssistController.resolveOffensiveStyle(MaggotKingConfig.OffensivePrayerMode.AUTO, "Eye of Ayak"));
        assertEquals(MaggotKingConfig.OffensivePrayerMode.MELEE,
                MaggotKingMicroAssistController.resolveOffensiveStyle(MaggotKingConfig.OffensivePrayerMode.AUTO, "Inquisitor's mace"));
        assertEquals(MaggotKingConfig.OffensivePrayerMode.MELEE,
                MaggotKingMicroAssistController.resolveOffensiveStyle(MaggotKingConfig.OffensivePrayerMode.AUTO, ""));

        MaggotKingMicroAssistController controller = new MaggotKingMicroAssistController();
        controllerToShutdown = controller;
        controller.setSynchronousTestModeForTest(true);
        List<NewMenuEntry> dispatched = new ArrayList<>();
        List<Long> sleeps = new ArrayList<>();
        setupDispatcherSeams(controller, dispatched, sleeps);
        AtomicLong clock = new AtomicLong(10_000L);
        controller.getGearSwitcher().setClockForTest(clock::get);

        Client client = mockAliveClient(99, 99, 99, 99);
        MaggotKingConfig balancedConfig = new MaggotKingConfig()
        {
            @Override
            public HelperHumanizationProfile humanizationProfile()
            {
                return HelperHumanizationProfile.BALANCED;
            }
        };

        try (MockedStatic<Rs2Prayer> rs2Prayer = Mockito.mockStatic(Rs2Prayer.class))
        {
            rs2Prayer.when(Rs2Prayer::getBestRangePrayer).thenReturn(Rs2PrayerEnum.RIGOUR);
            rs2Prayer.when(Rs2Prayer::getBestMeleePrayer).thenReturn(Rs2PrayerEnum.PIETY);
            rs2Prayer.when(Rs2Prayer::getBestMagePrayer).thenReturn(Rs2PrayerEnum.AUGURY);

            controller.handleOffensivePrayer(client, null, balancedConfig, "Zaryte crossbow", 1, () -> true);
            assertEquals(1, dispatched.size());
            assertEquals(Rs2PrayerEnum.RIGOUR.getIndex(), dispatched.get(0).getParam1());

            dispatched.clear();
            controller.handleOffensivePrayer(client, null, balancedConfig, "Inquisitor's mace", 2, () -> true);
            assertEquals(1, dispatched.size());
            assertEquals(Rs2PrayerEnum.PIETY.getIndex(), dispatched.get(0).getParam1());

            dispatched.clear();
            controller.handleOffensivePrayer(client, null, balancedConfig, "Sanguinesti staff", 3, () -> true);
            assertEquals(1, dispatched.size());
            assertEquals(Rs2PrayerEnum.AUGURY.getIndex(), dispatched.get(0).getParam1());
        }
    }

    @Test
    public void testAutoGearSwitchAirborneLarvaRoleLockAndIgnoresNullInteractingChanged() throws Exception
    {
        MaggotKingPlugin plugin = new MaggotKingPlugin();
        MaggotKingMicroAssistController controller = plugin.getMicroAssistController();
        controllerToShutdown = controller;
        controller.setSynchronousTestModeForTest(true);

        List<NewMenuEntry> dispatched = new ArrayList<>();
        List<Long> sleeps = new ArrayList<>();
        setupDispatcherSeams(controller, dispatched, sleeps);
        AtomicLong clock = new AtomicLong(10_000L);
        controller.getGearSwitcher().setClockForTest(clock::get);

        Client client = mockAliveClient(99, 99, 70, 70);
        setField(plugin, "client", client);
        setField(plugin, "config", new MaggotKingConfig()
        {
            @Override
            public HelperHumanizationProfile humanizationProfile()
            {
                return HelperHumanizationProfile.BALANCED;
            }
        });

        NPC boss = mock(NPC.class);
        when(boss.getId()).thenReturn(MaggotKingIds.NPC_MAGGOT_KING);
        plugin.onNpcSpawned(new NpcSpawned(boss));

        NPC larva = mock(NPC.class);
        when(larva.getId()).thenReturn(MaggotKingIds.NPC_UR_MAGGOT_LARVAE);
        when(larva.getIndex()).thenReturn(42);
        when(larva.getAnimation()).thenReturn(MaggotKingIds.ANIM_LARVA_FLY);
        plugin.onNpcSpawned(new NpcSpawned(larva));

        assertTrue(plugin.getCombatTracker().hasAirborneLarva());
        assertTrue(controller.getGearSwitcher().isRoleLocked(0));

        // Null InteractingChanged drop must NOT clear the larvae bow role lock
        Player local = client.getLocalPlayer();
        plugin.onInteractingChanged(new InteractingChanged(local, null));
        assertTrue(controller.getGearSwitcher().isRoleLocked(0));

        // Even when requesting DISTANCE role, active airborne larva forces LARVAE_BOW gear switch
        List<HelperGearSwitcher.InventoryItemSnapshot> inv = Arrays.asList(
                new HelperGearSwitcher.InventoryItemSnapshot(0, MaggotKingIds.ITEM_BOW_OF_FAERDHINEN, "Bow of faerdhinen", false, new String[]{"Wield"}, new String[]{"Wield"}),
                new HelperGearSwitcher.InventoryItemSnapshot(1, ItemID.WILD_CAVE_URSINE_CHARGED, "Ursine chainmace", false, new String[]{"Wield"}, new String[]{"Wield"})
        );
        List<HelperGearSwitcher.WornItemSnapshot> worn = Collections.singletonList(
                new HelperGearSwitcher.WornItemSnapshot(3, MaggotKingIds.ITEM_DRAGON_XBOW, "Dragon crossbow")
        );
        MaggotKingConfig balancedConfig = new MaggotKingConfig()
        {
            @Override
            public HelperHumanizationProfile humanizationProfile()
            {
                return HelperHumanizationProfile.BALANCED;
            }
        };
        controller.handleGearSwitch(
                client, null, balancedConfig, MaggotKingCombatTracker.CombatRole.DISTANCE,
                plugin.getCombatTracker().hasAirborneLarva(), inv, worn, 1, () -> true);
        assertEquals(1, dispatched.size());
        assertEquals(MaggotKingIds.ITEM_BOW_OF_FAERDHINEN, dispatched.get(0).getItemId());

        // OFF profile invokes directly via clientInvoker with zero sleeps
        List<NewMenuEntry> offInvoked = new ArrayList<>();
        controller.getClientInvoker().setInvokeActionForTest((entry, rect) -> offInvoked.add(entry));
        dispatched.clear();
        sleeps.clear();
        MaggotKingConfig offConfig = new MaggotKingConfig()
        {
            @Override
            public HelperHumanizationProfile humanizationProfile()
            {
                return HelperHumanizationProfile.OFF;
            }
        };
        controller.handleGearSwitch(
                client, null, offConfig, MaggotKingCombatTracker.CombatRole.MELEE_CRUSH,
                false, inv, worn, 10, () -> true);
        assertEquals(1, offInvoked.size());
        assertEquals(ItemID.WILD_CAVE_URSINE_CHARGED, offInvoked.get(0).getItemId());
        assertTrue(sleeps.isEmpty());

        // Even if hasAirborneLarva briefly reads false before expiry, handleGearSwitch holds the 3-tick lock
        dispatched.clear();
        controller.handleGearSwitch(
                client, null, balancedConfig, MaggotKingCombatTracker.CombatRole.MELEE_CRUSH,
                false, inv, worn, 2, () -> true);
        assertTrue("3-tick larvae bow role lock should persist at tick 2 before expiry",
                controller.getGearSwitcher().isRoleLocked(2));
        // Still targets LARVAE_BOW (Bow of faerdhinen), NOT MELEE_CRUSH (Ursine chainmace)
        assertEquals(1, dispatched.size());
        assertEquals(MaggotKingIds.ITEM_BOW_OF_FAERDHINEN, dispatched.get(0).getItemId());

        // Despawning the airborne larva immediately clears the lock via releaseLarvaeRoleIfCleared
        plugin.onNpcDespawned(new NpcDespawned(larva));
        assertFalse(plugin.getCombatTracker().hasAirborneLarva());
        assertFalse("Despawn should immediately release the larvae bow role lock",
                controller.getGearSwitcher().isRoleLocked(2));
    }

    @Test
    public void testUserEightWaySwitchesPunishMergeAndLarvaeTwoHandedGuard()
    {
        MaggotKingMicroAssistController controller = new MaggotKingMicroAssistController();
        controllerToShutdown = controller;
        controller.setSynchronousTestModeForTest(true);
        List<NewMenuEntry> dispatched = new ArrayList<>();
        List<Long> sleeps = new ArrayList<>();
        setupDispatcherSeams(controller, dispatched, sleeps);
        AtomicLong clock = new AtomicLong(10_000L);
        controller.getGearSwitcher().setClockForTest(clock::get);

        Client client = mockAliveClient(99, 99, 70, 70);
        MaggotKingConfig defaultConfig = new MaggotKingConfig()
        {
            @Override
            public HelperHumanizationProfile humanizationProfile()
            {
                return HelperHumanizationProfile.BALANCED;
            }
        };

        List<HelperGearSwitcher.WornItemSnapshot> distanceWorn = Arrays.asList(
                new HelperGearSwitcher.WornItemSnapshot(0, ItemID.GAME_PEST_ARCHER_HELM, "Void ranger helm"),
                new HelperGearSwitcher.WornItemSnapshot(1, ItemID.AVAS_ASSEMBLER, "Ava's assembler"),
                new HelperGearSwitcher.WornItemSnapshot(2, ItemID.ZENYTE_NECKLACE_ENCHANTED, "Necklace of anguish"),
                new HelperGearSwitcher.WornItemSnapshot(3, ItemID.XBOWS_CROSSBOW_DRAGON, "Dragon crossbow"),
                new HelperGearSwitcher.WornItemSnapshot(4, ItemID.ELITE_VOID_KNIGHT_TOP, "Elite void top"),
                new HelperGearSwitcher.WornItemSnapshot(5, ItemID.TWISTED_BUCKLER, "Twisted buckler"),
                new HelperGearSwitcher.WornItemSnapshot(7, ItemID.ELITE_VOID_KNIGHT_ROBES, "Elite void robe"),
                new HelperGearSwitcher.WornItemSnapshot(9, ItemID.PEST_VOID_KNIGHT_GLOVES, "Void knight gloves")
        );
        List<HelperGearSwitcher.InventoryItemSnapshot> meleeInv = Arrays.asList(
                new HelperGearSwitcher.InventoryItemSnapshot(0, ItemID.WILD_CAVE_URSINE_UNCHARGED, "Ursine chainmace (u)", false, new String[]{"Wield"}, new String[]{"Wield"}),
                new HelperGearSwitcher.InventoryItemSnapshot(1, ItemID.INFERNAL_DEFENDER, "Avernic defender", false, new String[]{"Wield"}, new String[]{"Wield"}),
                new HelperGearSwitcher.InventoryItemSnapshot(2, ItemID.SERPENTINE_HELM_CHARGED, "Serpentine helm", false, new String[]{"Wear"}, new String[]{"Wear"}),
                new HelperGearSwitcher.InventoryItemSnapshot(3, ItemID.ECLIPSE_MOON_CHESTPLATE, "Eclipse moon chestplate", false, new String[]{"Wear"}, new String[]{"Wear"}),
                new HelperGearSwitcher.InventoryItemSnapshot(4, ItemID.ECLIPSE_MOON_TASSETS, "Eclipse moon tassets", false, new String[]{"Wear"}, new String[]{"Wear"}),
                new HelperGearSwitcher.InventoryItemSnapshot(5, ItemID.FEROCIOUS_GLOVES, "Ferocious gloves", false, new String[]{"Wear"}, new String[]{"Wear"}),
                new HelperGearSwitcher.InventoryItemSnapshot(6, ItemID.TZHAAR_CAPE_FIRE, "Fire cape", false, new String[]{"Wear"}, new String[]{"Wear"}),
                new HelperGearSwitcher.InventoryItemSnapshot(7, ItemID.ENCHANTED_ONYX_AMULET, "Amulet of fury", false, new String[]{"Wear"}, new String[]{"Wear"}),
                new HelperGearSwitcher.InventoryItemSnapshot(8, ItemID.ZOMBIE_AXE, "Zombie axe", false, new String[]{"Wield"}, new String[]{"Wield"}),
                new HelperGearSwitcher.InventoryItemSnapshot(9, ItemID.BOW_OF_FAERDHINEN, "Bow of faerdhinen", false, new String[]{"Wield"}, new String[]{"Wield"})
        );

        // 1a. Full 8-way Distance -> Melee Crush (including Ursine chainmace (u)), main-hand before Avernic defender
        controller.handleGearSwitch(
                client, null, defaultConfig, MaggotKingCombatTracker.CombatRole.MELEE_CRUSH,
                false, meleeInv, distanceWorn, 1, () -> true);
        assertEquals(8, dispatched.size());
        int ursineIdx = indexOfItem(dispatched, ItemID.WILD_CAVE_URSINE_UNCHARGED);
        int avernicIdx = indexOfItem(dispatched, ItemID.INFERNAL_DEFENDER);
        assertTrue(ursineIdx >= 0 && avernicIdx >= 0 && ursineIdx < avernicIdx);

        // 1b. Full 8-way Melee Crush -> Distance, Dragon crossbow before Twisted buckler
        List<HelperGearSwitcher.WornItemSnapshot> meleeWorn = Arrays.asList(
                new HelperGearSwitcher.WornItemSnapshot(0, ItemID.SERPENTINE_HELM_CHARGED, "Serpentine helm"),
                new HelperGearSwitcher.WornItemSnapshot(1, ItemID.TZHAAR_CAPE_FIRE, "Fire cape"),
                new HelperGearSwitcher.WornItemSnapshot(2, ItemID.ENCHANTED_ONYX_AMULET, "Amulet of fury"),
                new HelperGearSwitcher.WornItemSnapshot(3, ItemID.WILD_CAVE_URSINE_UNCHARGED, "Ursine chainmace (u)"),
                new HelperGearSwitcher.WornItemSnapshot(4, ItemID.ECLIPSE_MOON_CHESTPLATE, "Eclipse moon chestplate"),
                new HelperGearSwitcher.WornItemSnapshot(5, ItemID.INFERNAL_DEFENDER, "Avernic defender"),
                new HelperGearSwitcher.WornItemSnapshot(7, ItemID.ECLIPSE_MOON_TASSETS, "Eclipse moon tassets"),
                new HelperGearSwitcher.WornItemSnapshot(9, ItemID.FEROCIOUS_GLOVES, "Ferocious gloves")
        );
        List<HelperGearSwitcher.InventoryItemSnapshot> distanceInv = Arrays.asList(
                new HelperGearSwitcher.InventoryItemSnapshot(0, ItemID.XBOWS_CROSSBOW_DRAGON, "Dragon crossbow", false, new String[]{"Wield"}, new String[]{"Wield"}),
                new HelperGearSwitcher.InventoryItemSnapshot(1, ItemID.TWISTED_BUCKLER, "Twisted buckler", false, new String[]{"Wield"}, new String[]{"Wield"}),
                new HelperGearSwitcher.InventoryItemSnapshot(2, ItemID.GAME_PEST_ARCHER_HELM, "Void ranger helm", false, new String[]{"Wear"}, new String[]{"Wear"}),
                new HelperGearSwitcher.InventoryItemSnapshot(3, ItemID.ELITE_VOID_KNIGHT_TOP, "Elite void top", false, new String[]{"Wear"}, new String[]{"Wear"}),
                new HelperGearSwitcher.InventoryItemSnapshot(4, ItemID.ELITE_VOID_KNIGHT_ROBES, "Elite void robe", false, new String[]{"Wear"}, new String[]{"Wear"}),
                new HelperGearSwitcher.InventoryItemSnapshot(5, ItemID.PEST_VOID_KNIGHT_GLOVES, "Void knight gloves", false, new String[]{"Wear"}, new String[]{"Wear"}),
                new HelperGearSwitcher.InventoryItemSnapshot(6, ItemID.AVAS_ASSEMBLER, "Ava's assembler", false, new String[]{"Wear"}, new String[]{"Wear"}),
                new HelperGearSwitcher.InventoryItemSnapshot(7, ItemID.ZENYTE_NECKLACE_ENCHANTED, "Necklace of anguish", false, new String[]{"Wear"}, new String[]{"Wear"})
        );
        dispatched.clear();
        controller.handleGearSwitch(
                client, null, defaultConfig, MaggotKingCombatTracker.CombatRole.DISTANCE,
                false, distanceInv, meleeWorn, 4, () -> true);
        assertEquals(8, dispatched.size());
        int dcbIdx = indexOfItem(dispatched, ItemID.XBOWS_CROSSBOW_DRAGON);
        int bucklerIdx = indexOfItem(dispatched, ItemID.TWISTED_BUCKLER);
        assertTrue(dcbIdx >= 0 && bucklerIdx >= 0 && dcbIdx < bucklerIdx);

        // 2. MELEE_CRUSH -> MELEE_PUNISH swaps ONLY Zombie axe; returning swaps ONLY Ursine chainmace
        dispatched.clear();
        controller.handleGearSwitch(
                client, null, defaultConfig, MaggotKingCombatTracker.CombatRole.MELEE_PUNISH,
                false, meleeInv, meleeWorn, 7, () -> true);
        assertEquals(1, dispatched.size());
        assertEquals(ItemID.ZOMBIE_AXE, dispatched.get(0).getItemId());

        List<HelperGearSwitcher.WornItemSnapshot> punishWorn = new ArrayList<>(meleeWorn);
        punishWorn.set(3, new HelperGearSwitcher.WornItemSnapshot(3, ItemID.ZOMBIE_AXE, "Zombie axe"));
        dispatched.clear();
        controller.handleGearSwitch(
                client, null, defaultConfig, MaggotKingCombatTracker.CombatRole.MELEE_CRUSH,
                false, meleeInv, punishWorn, 10, () -> true);
        assertEquals(1, dispatched.size());
        assertEquals(ItemID.WILD_CAVE_URSINE_UNCHARGED, dispatched.get(0).getItemId());

        // 3. DISTANCE -> MELEE_PUNISH equips Zombie axe + Avernic defender + full melee armor
        dispatched.clear();
        controller.handleGearSwitch(
                client, null, defaultConfig, MaggotKingCombatTracker.CombatRole.MELEE_PUNISH,
                false, meleeInv, distanceWorn, 13, () -> true);
        assertEquals(8, dispatched.size());
        int zaxeIdx = indexOfItem(dispatched, ItemID.ZOMBIE_AXE);
        int punishAvernicIdx = indexOfItem(dispatched, ItemID.INFERNAL_DEFENDER);
        assertTrue(zaxeIdx >= 0 && punishAvernicIdx >= 0 && zaxeIdx < punishAvernicIdx);
        assertEquals(-1, indexOfItem(dispatched, ItemID.WILD_CAVE_URSINE_UNCHARGED));

        // 4. hasMatchingGear returns false when Zombie axe is absent
        List<String> punishEntries = HelperGearSwitcher.parseConfiguredEntries(defaultConfig.meleePunishGearNames());
        assertFalse(MaggotKingMicroAssistController.hasMatchingGear(punishEntries, distanceInv, distanceWorn));
        assertTrue(MaggotKingMicroAssistController.hasMatchingGear(punishEntries, meleeInv, distanceWorn));
        assertTrue(MaggotKingMicroAssistController.hasMatchingGear(punishEntries, distanceInv, punishWorn));

        // 5. LARVAE_BOW (Bow of faerdhinen): succeeds with 1 free slot, blocks when 28/28 full holding 1H+offhand
        dispatched.clear();
        controller.handleGearSwitch(
                client, null, defaultConfig, MaggotKingCombatTracker.CombatRole.LARVAE_BOW,
                true, meleeInv, distanceWorn, 16, () -> true);
        assertFalse(controller.isLastSwitchBlockedTwoHanded());
        assertEquals(1, dispatched.size());
        assertEquals(ItemID.BOW_OF_FAERDHINEN, dispatched.get(0).getItemId());

        List<HelperGearSwitcher.InventoryItemSnapshot> fullInv = new ArrayList<>();
        fullInv.add(new HelperGearSwitcher.InventoryItemSnapshot(0, ItemID.BOW_OF_FAERDHINEN, "Bow of faerdhinen", false, new String[]{"Wield"}, new String[]{"Wield"}));
        for (int slot = 1; slot < 28; slot++)
        {
            fullInv.add(new HelperGearSwitcher.InventoryItemSnapshot(slot, ItemID.ANGLERFISH, "Anglerfish", false, new String[]{"Eat"}, new String[]{"Eat"}));
        }
        dispatched.clear();
        clock.addAndGet(2_000L);
        controller.handleGearSwitch(
                client, null, defaultConfig, MaggotKingCombatTracker.CombatRole.LARVAE_BOW,
                true, fullInv, distanceWorn, 19, () -> true);
        assertTrue(controller.isLastSwitchBlockedTwoHanded());
        assertTrue(dispatched.isEmpty());
    }

    private static int indexOfItem(List<NewMenuEntry> entries, int itemId)
    {
        for (int i = 0; i < entries.size(); i++)
        {
            if (entries.get(i).getItemId() == itemId)
            {
                return i;
            }
        }
        return -1;
    }

    @Test
    public void testExactSpecAttackCostAndOrbGating()
    {
        assertEquals(750, MaggotKingMicroAssistController.getSpecCostForWeapon(MaggotKingIds.ITEM_ZARYTE_XBOW, "Zaryte crossbow"));
        assertEquals(750, MaggotKingMicroAssistController.getSpecCostForWeapon(-1, "Zaryte crossbow"));
        assertEquals(300, MaggotKingMicroAssistController.getSpecCostForWeapon(MaggotKingIds.ITEM_BONE_CLAWS, "Burning claws"));
        assertEquals(300, MaggotKingMicroAssistController.getSpecCostForWeapon(MaggotKingIds.ITEM_CRYSTAL_HALBERD, "Crystal halberd"));
        assertEquals(500, MaggotKingMicroAssistController.getSpecCostForWeapon(MaggotKingIds.ITEM_ELDER_MAUL, "Elder maul"));
        assertEquals(500, MaggotKingMicroAssistController.getSpecCostForWeapon(MaggotKingIds.ITEM_CRIMSON_KISTEN, "Crimson kisten"));
        assertEquals(-1, MaggotKingMicroAssistController.getSpecCostForWeapon(ItemID.SHARK, "Shark"));
        assertEquals(-1, MaggotKingMicroAssistController.getSpecCostForWeapon(MaggotKingIds.ITEM_INQUISITORS_MACE, "Inquisitor's mace"));

        MaggotKingMicroAssistController controller = new MaggotKingMicroAssistController();
        controllerToShutdown = controller;
        controller.setSynchronousTestModeForTest(true);
        List<NewMenuEntry> dispatched = new ArrayList<>();
        List<Long> sleeps = new ArrayList<>();
        setupDispatcherSeams(controller, dispatched, sleeps);
        AtomicLong clock = new AtomicLong(10_000L);
        controller.getGearSwitcher().setClockForTest(clock::get);

        Client client = mockAliveClient(99, 99, 70, 70);
        Widget specOrb = mock(Widget.class);
        when(specOrb.isHidden()).thenReturn(false);
        when(specOrb.getActions()).thenReturn(new String[]{"Use"});
        when(client.getWidget(InterfaceID.Orbs.SPECBUTTON)).thenReturn(specOrb);

        MaggotKingConfig config = new MaggotKingConfig()
        {
            @Override
            public HelperHumanizationProfile humanizationProfile()
            {
                return HelperHumanizationProfile.OFF;
            }
        };

        // 749 energy is insufficient for Zaryte crossbow (750)
        when(client.getVarpValue(MaggotKingIds.VARP_SA_ENERGY)).thenReturn(749);
        when(client.getVarpValue(MaggotKingIds.VARP_SA_ATTACK)).thenReturn(0);
        controller.handleAutoSpecOrb(client, null, config, MaggotKingIds.ITEM_ZARYTE_XBOW, "Zaryte crossbow", 10, () -> true);
        assertTrue(dispatched.isEmpty());

        // 750 energy triggers spec orb
        when(client.getVarpValue(MaggotKingIds.VARP_SA_ENERGY)).thenReturn(750);
        controller.handleAutoSpecOrb(client, null, config, MaggotKingIds.ITEM_ZARYTE_XBOW, "Zaryte crossbow", 10, () -> true);
        assertEquals(1, dispatched.size());
        assertEquals(InterfaceID.Orbs.SPECBUTTON, dispatched.get(0).getParam1());

        // Debounce blocks repeat on next tick
        dispatched.clear();
        controller.handleAutoSpecOrb(client, null, config, MaggotKingIds.ITEM_ZARYTE_XBOW, "Zaryte crossbow", 11, () -> true);
        assertTrue(dispatched.isEmpty());

        // Already active spec (SA_ATTACK == 1) blocks toggle
        when(client.getVarpValue(MaggotKingIds.VARP_SA_ATTACK)).thenReturn(1);
        controller.handleAutoSpecOrb(client, null, config, MaggotKingIds.ITEM_BONE_CLAWS, "Burning claws", 15, () -> true);
        assertTrue(dispatched.isEmpty());

        // Unknown weapon (-1) never triggers spec orb even at 1000 energy
        when(client.getVarpValue(MaggotKingIds.VARP_SA_ENERGY)).thenReturn(1000);
        when(client.getVarpValue(MaggotKingIds.VARP_SA_ATTACK)).thenReturn(0);
        controller.handleAutoSpecOrb(client, null, config, MaggotKingIds.ITEM_INQUISITORS_MACE, "Inquisitor's mace", 20, () -> true);
        assertTrue(dispatched.isEmpty());

        // Weapon with valid spec cost that is NOT in specWeaponNames() must NOT trigger spec orb
        MaggotKingConfig customSpecConfig = new MaggotKingConfig()
        {
            @Override
            public HelperHumanizationProfile humanizationProfile()
            {
                return HelperHumanizationProfile.OFF;
            }

            @Override
            public String specWeaponNames()
            {
                return "Dragon claws";
            }
        };
        controller.handleAutoSpecOrb(client, null, customSpecConfig, MaggotKingIds.ITEM_ZARYTE_XBOW, "Zaryte crossbow", 25, () -> true);
        assertTrue(dispatched.isEmpty());
        controller.handleAutoSpecOrb(client, null, customSpecConfig, MaggotKingIds.ITEM_DRAGON_CLAWS, "Dragon claws", 25, () -> true);
        assertEquals(1, dispatched.size());
    }

    @Test
    public void testAutoConsumablesStymphikeTartareAndDullAncientMedalBeforePrayerPot()
    {
        MaggotKingMicroAssistController controller = new MaggotKingMicroAssistController();
        controllerToShutdown = controller;
        controller.setSynchronousTestModeForTest(true);
        List<NewMenuEntry> dispatched = new ArrayList<>();
        List<Long> sleeps = new ArrayList<>();
        setupDispatcherSeams(controller, dispatched, sleeps);
        AtomicLong clock = new AtomicLong(10_000L);
        controller.getGearSwitcher().setClockForTest(clock::get);

        // Low prayer (20/70), medal timer idle (0) -> activate Dull ancient medal before prayer potion
        Client client = mockAliveClient(90, 99, 20, 70);
        when(client.getVarbitValue(MaggotKingIds.VARBIT_MEDAL_PRAYER_TIMER)).thenReturn(0);
        when(client.getRealSkillLevel(Skill.ATTACK)).thenReturn(99);
        when(client.getBoostedSkillLevel(Skill.ATTACK)).thenReturn(99);
        when(client.getRealSkillLevel(Skill.STRENGTH)).thenReturn(99);
        when(client.getBoostedSkillLevel(Skill.STRENGTH)).thenReturn(99);
        when(client.getRealSkillLevel(Skill.RANGED)).thenReturn(99);
        when(client.getBoostedSkillLevel(Skill.RANGED)).thenReturn(99);

        MaggotKingConfig config = new MaggotKingConfig()
        {
            @Override
            public HelperHumanizationProfile humanizationProfile()
            {
                return HelperHumanizationProfile.BALANCED;
            }
        };

        List<HelperGearSwitcher.InventoryItemSnapshot> invWithMedal = Arrays.asList(
                new HelperGearSwitcher.InventoryItemSnapshot(0, MaggotKingIds.ITEM_DULL_ANCIENT_MEDAL, "Dull ancient medal", false, new String[]{"Activate"}, new String[]{"Activate"}),
                new HelperGearSwitcher.InventoryItemSnapshot(1, ItemID._4DOSEPRAYERRESTORE, "Prayer potion(4)", false, new String[]{"Drink"}, new String[]{"Drink"})
        );
        controller.handleConsumables(client, null, config, invWithMedal, 10, false, () -> true);
        assertEquals(1, dispatched.size());
        assertEquals(MaggotKingIds.ITEM_DULL_ANCIENT_MEDAL, dispatched.get(0).getItemId());
        assertEquals("Activate", dispatched.get(0).getOption());

        // When medal timer is already running -> fall back to prayer potion
        dispatched.clear();
        when(client.getVarbitValue(MaggotKingIds.VARBIT_MEDAL_PRAYER_TIMER)).thenReturn(5);
        controller.handleConsumables(client, null, config, invWithMedal, 15, false, () -> true);
        assertEquals(1, dispatched.size());
        assertEquals(ItemID._4DOSEPRAYERRESTORE, dispatched.get(0).getItemId());

        // At critical HP, skip Dull ancient medal so combo-eat runs first
        dispatched.clear();
        when(client.getVarbitValue(MaggotKingIds.VARBIT_MEDAL_PRAYER_TIMER)).thenReturn(0);
        when(client.getBoostedSkillLevel(Skill.HITPOINTS)).thenReturn(25);
        when(client.getBoostedSkillLevel(Skill.PRAYER)).thenReturn(15);
        List<HelperGearSwitcher.InventoryItemSnapshot> invCritical = Arrays.asList(
                new HelperGearSwitcher.InventoryItemSnapshot(0, MaggotKingIds.ITEM_DULL_ANCIENT_MEDAL, "Dull ancient medal", false, new String[]{"Activate"}, new String[]{"Activate"}),
                new HelperGearSwitcher.InventoryItemSnapshot(1, ItemID.ANGLERFISH, "Anglerfish", false, new String[]{"Eat"}, new String[]{"Eat"})
        );
        controller.handleConsumables(client, null, config, invCritical, 18, false, () -> true);
        assertFalse(dispatched.isEmpty());
        assertEquals(ItemID.ANGLERFISH, dispatched.get(0).getItemId());

        // Stymphike tartare recognized as extra solid food (after 3-tick hard-food cooldown from tick 18)
        dispatched.clear();
        when(client.getBoostedSkillLevel(Skill.HITPOINTS)).thenReturn(50);
        when(client.getBoostedSkillLevel(Skill.PRAYER)).thenReturn(70);
        List<HelperGearSwitcher.InventoryItemSnapshot> invWithTartare = Collections.singletonList(
                new HelperGearSwitcher.InventoryItemSnapshot(2, MaggotKingIds.ITEM_STYMPHIKE_TARTARE, "Stymphike tartare", false, new String[]{"Eat"}, new String[]{"Eat"})
        );
        controller.handleConsumables(client, null, config, invWithTartare, 22, false, () -> true);
        assertEquals(1, dispatched.size());
        assertEquals(MaggotKingIds.ITEM_STYMPHIKE_TARTARE, dispatched.get(0).getItemId());
        assertEquals("Eat", dispatched.get(0).getOption());

        // OFF profile parity: zero sleep delay on consumable action
        dispatched.clear();
        sleeps.clear();
        MaggotKingConfig offConfig = new MaggotKingConfig()
        {
            @Override
            public HelperHumanizationProfile humanizationProfile()
            {
                return HelperHumanizationProfile.OFF;
            }
        };
        controller.handleConsumables(client, null, offConfig, invWithTartare, 26, false, () -> true);
        assertEquals(1, dispatched.size());
        assertTrue(sleeps.isEmpty());
    }

    @Test
    public void testShutDownCancelsPendingAsyncTasks() throws Exception
    {
        MaggotKingPlugin plugin = new MaggotKingPlugin();
        MaggotKingMicroAssistController controller = plugin.getMicroAssistController();
        controllerToShutdown = controller;
        controller.setSynchronousTestModeForTest(false);

        Client client = mockAliveClient(80, 99, 60, 70);
        when(client.getVarbitValue(Rs2PrayerEnum.PROTECT_RANGE.getVarbit())).thenReturn(0);
        ClientThread clientThread = mock(ClientThread.class);

        setField(plugin, "client", client);
        setField(plugin, "clientThread", clientThread);
        setField(plugin, "overlayManager", mock(OverlayManager.class));
        setField(plugin, "config", new MaggotKingConfig() {});
        setField(plugin, "bankInterface", mock(MaggotKingBankInterface.class));
        setField(plugin, "geInterface", mock(MaggotKingGrandExchangeInterface.class));
        setField(plugin, "hudOverlay", mock(MaggotKingHudOverlay.class));
        setField(plugin, "sceneOverlay", mock(MaggotKingSceneOverlay.class));
        setField(plugin, "prayerHelperOverlay", mock(MaggotKingPrayerHelperOverlay.class));
        setField(plugin, "widgetOverlay", mock(MaggotKingWidgetOverlay.class));
        setField(plugin, "flashOverlay", mock(MaggotKingFlashOverlay.class));

        HelperMicroAssistDispatcher dispatcher = controller.getDispatcher();
        dispatcher.schedulePrayerToggle(
                client, clientThread, controller.getHumanizer(), HelperHumanizationProfile.BALANCED,
                true, Rs2PrayerEnum.PROTECT_RANGE, true, false, 5_000, () -> true);
        assertFalse("Pending task should be cancellable before shutDown",
                dispatcher.cancelPendingOverheadIfDifferent(Rs2PrayerEnum.PROTECT_RANGE));

        plugin.shutDown();
        assertFalse("After shutDown, pending overhead task must be cleared",
                dispatcher.cancelPendingOverheadIfDifferent(Rs2PrayerEnum.PROTECT_MAGIC));
    }

    @Test
    public void testAntiVenomVarpCutoff()
    {
        assertTrue(MaggotKingPlugin.isAntiVenomActive(-39));
        assertTrue(MaggotKingPlugin.isAntiVenomActive(-50));
        assertFalse(MaggotKingPlugin.isAntiVenomActive(-38));
        assertFalse(MaggotKingPlugin.isAntiVenomActive(-1));
        assertFalse(MaggotKingPlugin.isAntiVenomActive(0));
        assertFalse(MaggotKingPlugin.isAntiVenomActive(10));
    }

    @Test
    public void testLarvaLandingAnimationImmediatelyReleasesBowLock() throws Exception
    {
        MaggotKingPlugin plugin = new MaggotKingPlugin();
        MaggotKingMicroAssistController controller = plugin.getMicroAssistController();
        controllerToShutdown = controller;

        Client client = mockAliveClient(99, 99, 70, 70);
        setField(plugin, "client", client);
        setField(plugin, "config", new MaggotKingConfig() {});

        NPC larva = mock(NPC.class);
        when(larva.getId()).thenReturn(MaggotKingIds.NPC_UR_MAGGOT_LARVAE);
        when(larva.getIndex()).thenReturn(77);
        when(larva.getAnimation()).thenReturn(MaggotKingIds.ANIM_LARVA_FLY);
        plugin.onNpcSpawned(new NpcSpawned(larva));

        assertTrue(plugin.getCombatTracker().hasAirborneLarva());
        assertTrue(controller.getGearSwitcher().isRoleLocked(0));

        // Transition to non-flying animation -> immediately releases LARVAE_BOW lock
        when(larva.getAnimation()).thenReturn(-1);
        AnimationChanged landed = new AnimationChanged();
        landed.setActor(larva);
        plugin.onAnimationChanged(landed);

        assertFalse(plugin.getCombatTracker().hasAirborneLarva());
        assertFalse(controller.getGearSwitcher().isRoleLocked(0));
    }

    @Test
    public void testAutoPunishWeaponSwapDisabledFallsBackToMeleeCrush()
    {
        MaggotKingMicroAssistController controller = new MaggotKingMicroAssistController();
        controllerToShutdown = controller;
        controller.setSynchronousTestModeForTest(true);
        List<NewMenuEntry> dispatched = new ArrayList<>();
        List<Long> sleeps = new ArrayList<>();
        setupDispatcherSeams(controller, dispatched, sleeps);
        AtomicLong clock = new AtomicLong(10_000L);
        controller.getGearSwitcher().setClockForTest(clock::get);

        Client client = mockAliveClient(99, 99, 70, 70);
        MaggotKingConfig noPunishConfig = new MaggotKingConfig()
        {
            @Override
            public HelperHumanizationProfile humanizationProfile()
            {
                return HelperHumanizationProfile.BALANCED;
            }

            @Override
            public boolean autoPunishWeaponSwap()
            {
                return false;
            }
        };

        List<HelperGearSwitcher.InventoryItemSnapshot> inv = Arrays.asList(
                new HelperGearSwitcher.InventoryItemSnapshot(0, ItemID.ZOMBIE_AXE, "Zombie axe", false, new String[]{"Wield"}, new String[]{"Wield"}),
                new HelperGearSwitcher.InventoryItemSnapshot(1, ItemID.WILD_CAVE_URSINE_CHARGED, "Ursine chainmace", false, new String[]{"Wield"}, new String[]{"Wield"})
        );
        List<HelperGearSwitcher.WornItemSnapshot> worn = Collections.singletonList(
                new HelperGearSwitcher.WornItemSnapshot(3, ItemID.XBOWS_CROSSBOW_DRAGON, "Dragon crossbow")
        );

        controller.handleGearSwitch(
                client, null, noPunishConfig, MaggotKingCombatTracker.CombatRole.MELEE_PUNISH,
                false, inv, worn, 1, () -> true);
        assertEquals(1, dispatched.size());
        assertEquals(ItemID.WILD_CAVE_URSINE_CHARGED, dispatched.get(0).getItemId());
    }

    @Test
    public void testInFlightMeleeSwitchNotCancelledBySameOrPunishButPreemptedByLarvae() throws Exception
    {
        MaggotKingMicroAssistController controller = new MaggotKingMicroAssistController();
        controllerToShutdown = controller;
        controller.setSynchronousTestModeForTest(false);

        CountDownLatch enteredSleeper = new CountDownLatch(1);
        CountDownLatch releaseSleeper = new CountDownLatch(1);
        List<NewMenuEntry> dispatched = Collections.synchronizedList(new ArrayList<>());

        HelperMicroAssistDispatcher dispatcher = controller.getDispatcher();
        dispatcher.setPausedSupplierForTest(() -> false);
        dispatcher.setCursorPosSupplierForTest(() -> new Point(620, 340));
        dispatcher.setQuickMenuInvokerForTest((entry, rect) -> dispatched.add(entry));
        dispatcher.setSleeperForTest(ms ->
        {
            enteredSleeper.countDown();
            try
            {
                releaseSleeper.await(2, TimeUnit.SECONDS);
            }
            catch (InterruptedException e)
            {
                Thread.currentThread().interrupt();
            }
        });

        Client client = mockAliveClient(99, 99, 70, 70);
        ClientThread clientThread = mock(ClientThread.class);
        MaggotKingConfig config = new MaggotKingConfig()
        {
            @Override
            public HelperHumanizationProfile humanizationProfile()
            {
                return HelperHumanizationProfile.BALANCED;
            }
        };

        List<HelperGearSwitcher.InventoryItemSnapshot> inv = Arrays.asList(
                new HelperGearSwitcher.InventoryItemSnapshot(0, ItemID.WILD_CAVE_URSINE_CHARGED, "Ursine chainmace", false, new String[]{"Wield"}, new String[]{"Wield"}),
                new HelperGearSwitcher.InventoryItemSnapshot(1, ItemID.SERPENTINE_HELM_CHARGED, "Serpentine helm", false, new String[]{"Wear"}, new String[]{"Wear"}),
                new HelperGearSwitcher.InventoryItemSnapshot(2, ItemID.ZOMBIE_AXE, "Zombie axe", false, new String[]{"Wield"}, new String[]{"Wield"}),
                new HelperGearSwitcher.InventoryItemSnapshot(3, ItemID.BOW_OF_FAERDHINEN, "Bow of faerdhinen", false, new String[]{"Wield"}, new String[]{"Wield"})
        );
        List<HelperGearSwitcher.WornItemSnapshot> worn = Collections.singletonList(
                new HelperGearSwitcher.WornItemSnapshot(3, ItemID.XBOWS_CROSSBOW_DRAGON, "Dragon crossbow")
        );

        try
        {
            // Dispatch initial 2-item MELEE_CRUSH switch; capture exact future while waiting in sleeper/schedule
            controller.handleGearSwitch(
                    client, clientThread, config, MaggotKingCombatTracker.CombatRole.MELEE_CRUSH,
                    false, inv, worn, 1, () -> true);
            assertTrue("Expected in-flight melee switch", dispatcher.isGearSwitchInFlight());
            Field gearFuturesField = HelperMicroAssistDispatcher.class.getDeclaredField("gearFutures");
            gearFuturesField.setAccessible(true);
            @SuppressWarnings("unchecked")
            List<java.util.concurrent.ScheduledFuture<?>> gearFutures =
                    (List<java.util.concurrent.ScheduledFuture<?>>) gearFuturesField.get(dispatcher);
            assertEquals(1, gearFutures.size());
            java.util.concurrent.ScheduledFuture<?> firstFuture = gearFutures.get(0);

            // Same-role retry and MELEE_PUNISH flip must NOT cancel or replace the in-flight melee switch
            controller.handleGearSwitch(
                    client, clientThread, config, MaggotKingCombatTracker.CombatRole.MELEE_CRUSH,
                    false, inv, worn, 4, () -> true);
            assertFalse("Same-role retry must not cancel in-flight melee switch", firstFuture.isCancelled());
            assertSame(firstFuture, gearFutures.get(0));

            controller.handleGearSwitch(
                    client, clientThread, config, MaggotKingCombatTracker.CombatRole.MELEE_PUNISH,
                    false, inv, worn, 5, () -> true);
            assertFalse("MELEE_PUNISH flip must not cancel in-flight melee switch", firstFuture.isCancelled());
            assertSame(firstFuture, gearFutures.get(0));

            // Urgent LARVAE_BOW switch MUST preempt immediately (cancelling firstFuture) and lock role
            controller.handleGearSwitch(
                    client, clientThread, config, MaggotKingCombatTracker.CombatRole.DISTANCE,
                    true, inv, worn, 6, () -> true);
            assertTrue("Urgent larvae bow switch must cancel in-flight melee switch", firstFuture.isCancelled());
            assertTrue("Urgent larvae bow switch must preempt and lock role",
                    controller.getGearSwitcher().isRoleLocked(6));
        }
        finally
        {
            releaseSleeper.countDown();
            enteredSleeper.await(50, TimeUnit.MILLISECONDS);
        }
    }

    @Test
    public void testGroundTargetedPoisonProjectileDuringMeleeKeepsProtectMeleeAndTracksIncomingTile() throws Exception
    {
        MaggotKingPlugin plugin = new MaggotKingPlugin();
        Client client = mockAliveClient(80, 99, 60, 70);
        MaggotKingConfig config = new MaggotKingConfig() {};
        setField(plugin, "client", client);
        setField(plugin, "clientThread", mock(ClientThread.class));
        setField(plugin, "config", config);

        NPC boss = mock(NPC.class);
        when(boss.getId()).thenReturn(MaggotKingIds.NPC_MAGGOT_KING);
        when(boss.getHealthRatio()).thenReturn(50);
        when(boss.getHealthScale()).thenReturn(100);
        when(boss.getWorldLocation()).thenReturn(new WorldPoint(100, 100, 0));
        when(boss.getAnimation()).thenReturn(MaggotKingIds.ANIM_WALK_FORWARD_MELEE);

        plugin.onNpcSpawned(new NpcSpawned(boss));
        AnimationChanged walkMelee = new AnimationChanged();
        walkMelee.setActor(boss);
        plugin.onAnimationChanged(walkMelee);

        assertTrue(plugin.getCombatTracker().isInMeleeStance());
        assertEquals(MaggotKingCombatTracker.OverheadDecision.PROTECT_MELEE,
                plugin.getCombatTracker().getOverheadDecision());

        LocalPoint targetLocal = new LocalPoint(6400, 6400);
        WorldPoint landingWorld = new WorldPoint(102, 98, 0);
        when(client.getWorldView(anyInt())).thenReturn(mock(WorldView.class));
        Projectile proj = mock(Projectile.class);
        when(proj.getId()).thenReturn(MaggotKingIds.SPOT_POISON_PROJECTILE);
        when(proj.getTargetActor()).thenReturn(null);
        when(proj.getTarget()).thenReturn(targetLocal);
        when(proj.getRemainingCycles()).thenReturn(45);

        ProjectileMoved moved = new ProjectileMoved();
        moved.setProjectile(proj);
        moved.setPosition(targetLocal);

        try (MockedStatic<WorldPoint> worldPointMock = Mockito.mockStatic(WorldPoint.class))
        {
            worldPointMock.when(() -> WorldPoint.fromLocal(client, targetLocal)).thenReturn(landingWorld);
            plugin.onProjectileMoved(moved);
        }

        assertEquals(MaggotKingCombatTracker.OverheadDecision.PROTECT_MELEE,
                plugin.getCombatTracker().getOverheadDecision());
        assertTrue("Expected ground-targeted bile landing tile to be tracked",
                plugin.getActiveIncomingBileTiles().contains(landingWorld));
    }

    @Test
    public void testMagicBileProjectile3445TrackedWithoutHeuristicAndTriggersProtectMagic() throws Exception
    {
        MaggotKingPlugin plugin = new MaggotKingPlugin();
        Client client = mockAliveClient(80, 99, 60, 70);
        MaggotKingConfig config = new MaggotKingConfig() {};
        setField(plugin, "client", client);
        setField(plugin, "clientThread", mock(ClientThread.class));
        setField(plugin, "config", config);

        NPC boss = mock(NPC.class);
        when(boss.getId()).thenReturn(MaggotKingIds.NPC_MAGGOT_KING);
        when(boss.getHealthRatio()).thenReturn(50);
        when(boss.getHealthScale()).thenReturn(100);
        when(boss.getWorldLocation()).thenReturn(new WorldPoint(100, 100, 0));
        plugin.onNpcSpawned(new NpcSpawned(boss));

        // Ground-targeted sticky bile droplet (3445) tracked even without prior ANIM_MAGIC_ATTACK
        LocalPoint targetLocal = new LocalPoint(6400, 6400);
        WorldPoint landingWorld = new WorldPoint(102, 97, 0);
        when(client.getWorldView(anyInt())).thenReturn(mock(WorldView.class));
        Projectile splash = mock(Projectile.class);
        when(splash.getId()).thenReturn(MaggotKingIds.SPOT_MAGIC_BILE_PROJECTILE);
        when(splash.getTargetActor()).thenReturn(null);
        when(splash.getTarget()).thenReturn(targetLocal);
        when(splash.getRemainingCycles()).thenReturn(15);

        ProjectileMoved splashMoved = new ProjectileMoved();
        splashMoved.setProjectile(splash);
        splashMoved.setPosition(targetLocal);

        // Player-targeted 3445 switches tracker overhead to PROTECT_MAGIC
        Player local = client.getLocalPlayer();
        Projectile direct = mock(Projectile.class);
        when(direct.getId()).thenReturn(MaggotKingIds.SPOT_MAGIC_BILE_PROJECTILE);
        when(direct.getTargetActor()).thenReturn(local);
        when(direct.getRemainingCycles()).thenReturn(15);
        ProjectileMoved directMoved = new ProjectileMoved();
        directMoved.setProjectile(direct);
        directMoved.setPosition(targetLocal);

        try (MockedStatic<WorldPoint> worldPointMock = Mockito.mockStatic(WorldPoint.class))
        {
            worldPointMock.when(() -> WorldPoint.fromLocal(client, targetLocal)).thenReturn(landingWorld);
            plugin.onProjectileMoved(splashMoved);
            plugin.onProjectileMoved(directMoved);
        }

        assertTrue("Expected Magic bile 3445 ground droplet tile to be tracked",
                plugin.getActiveIncomingBileTiles().contains(landingWorld));
        assertEquals(MaggotKingCombatTracker.OverheadDecision.PROTECT_MAGIC,
                plugin.getCombatTracker().getOverheadDecision());
    }

    @Test
    public void testLocalPlayerDeathImmediatelyDeactivatesFightAndClearsDanger() throws Exception
    {
        MaggotKingPlugin plugin = new MaggotKingPlugin();
        Client client = mockAliveClient(10, 99, 30, 70);
        WorldView wv = mock(WorldView.class);
        when(wv.isInstance()).thenReturn(true);
        when(client.getTopLevelWorldView()).thenReturn(wv);
        setField(plugin, "client", client);
        setField(plugin, "clientThread", mock(ClientThread.class));
        setField(plugin, "config", new MaggotKingConfig()
        {
            @Override
            public boolean autoSwitchOverheadPrayers()
            {
                return false;
            }

            @Override
            public boolean autoOffensivePrayer()
            {
                return false;
            }

            @Override
            public boolean autoGearSwitch()
            {
                return false;
            }

            @Override
            public boolean autoSpecialAttackOrb()
            {
                return false;
            }

            @Override
            public boolean autoEatFood()
            {
                return false;
            }

            @Override
            public boolean autoRestorePrayer()
            {
                return false;
            }

            @Override
            public boolean autoCastThralls()
            {
                return false;
            }
        });
        setField(plugin, "supplyCalculator", mock(MaggotKingSupplyCalculator.class));
        setField(plugin, "bankInterface", mock(MaggotKingBankInterface.class));
        setField(plugin, "geInterface", mock(MaggotKingGrandExchangeInterface.class));
        setField(plugin, "recommendedSafeTile", new WorldPoint(100, 99, 0));
        setField(plugin, "playerInImmediateDanger", true);
        setField(plugin, "playerInSlamDanger", true);

        NPC boss = mock(NPC.class);
        when(boss.getId()).thenReturn(MaggotKingIds.NPC_MAGGOT_KING);
        plugin.onNpcSpawned(new NpcSpawned(boss));
        assertTrue(plugin.isFightActive());

        plugin.onActorDeath(new ActorDeath(client.getLocalPlayer()));
        assertFalse(plugin.isFightActive());
        assertEquals(null, plugin.getRecommendedSafeTile());
        assertFalse(plugin.isPlayerInImmediateDanger());
        assertFalse(plugin.isPlayerInSlamDanger());

        // Also verify 0 HP on onGameTick sets isFightActive() false even without ActorDeath
        setField(plugin, "recentlyDiedInLair", false);
        setField(plugin, "localPlayerAlive", true);
        assertTrue(plugin.isFightActive());
        when(client.getBoostedSkillLevel(Skill.HITPOINTS)).thenReturn(0);
        when(client.getLocalPlayer().isDead()).thenReturn(true);
        plugin.onGameTick(new GameTick());
        assertFalse(plugin.isFightActive());

        // LOADING resets bossDistancedY in combatTracker
        plugin.getCombatTracker().onBossPosition(15655, 5);
        assertEquals(15655, plugin.getCombatTracker().getBossDistancedY());
        net.runelite.api.events.GameStateChanged loading = new net.runelite.api.events.GameStateChanged();
        loading.setGameState(GameState.LOADING);
        plugin.onGameStateChanged(loading);
        assertEquals(Integer.MIN_VALUE, plugin.getCombatTracker().getBossDistancedY());
    }

    @Test
    public void testLarvaLeftClickPriorityAndSameTargetOverheadNotReset() throws Exception
    {
        MaggotKingPlugin plugin = new MaggotKingPlugin();
        MaggotKingMicroAssistController controller = plugin.getMicroAssistController();
        controllerToShutdown = controller;
        controller.setSynchronousTestModeForTest(false);

        Client client = mockAliveClient(80, 99, 60, 70);
        Menu menu = mock(Menu.class);
        when(client.getMenu()).thenReturn(menu);
        when(client.isMenuOpen()).thenReturn(false);
        when(client.isWidgetSelected()).thenReturn(false);
        MaggotKingConfig config = new MaggotKingConfig()
        {
            @Override
            public HelperHumanizationProfile humanizationProfile()
            {
                return HelperHumanizationProfile.BALANCED;
            }
        };

        // Without Shift/Ctrl, Attack Ur-maggot larvae swaps above Attack Maggot King
        when(client.isKeyPressed(KeyCode.KC_SHIFT)).thenReturn(false);
        when(client.isKeyPressed(KeyCode.KC_CONTROL)).thenReturn(false);
        MenuEntry larvaAtk = menuEntry("Attack", "Ur-maggot larvae (level-65)", MenuAction.NPC_SECOND_OPTION);
        MenuEntry bossAtk = menuEntry("Attack", "Maggot King (level-741)", MenuAction.NPC_SECOND_OPTION);
        MenuEntry[] entries = {menuEntry("Cancel", "", MenuAction.CANCEL), larvaAtk, bossAtk};
        when(menu.getMenuEntries()).thenReturn(entries);
        controller.applyMenuSwaps(client, config);
        assertSame(larvaAtk, entries[entries.length - 1]);

        // With Shift held, Walk here still takes precedence over larva attack swap
        when(client.isKeyPressed(KeyCode.KC_SHIFT)).thenReturn(true);
        MenuEntry walk = menuEntry("Walk here", "", MenuAction.WALK);
        MenuEntry larvaAtk2 = menuEntry("Attack", "Ur-maggot larvae (level-65)", MenuAction.NPC_SECOND_OPTION);
        MenuEntry bossAtk2 = menuEntry("Attack", "Maggot King (level-741)", MenuAction.NPC_SECOND_OPTION);
        MenuEntry[] shiftEntries = {walk, larvaAtk2, bossAtk2};
        when(menu.getMenuEntries()).thenReturn(shiftEntries);
        controller.applyMenuSwaps(client, config);
        assertSame(walk, shiftEntries[shiftEntries.length - 1]);

        // Same-target pending overhead prayer must NOT be cancelled/reset; different prayer MUST cancel it
        when(client.getVarbitValue(Rs2PrayerEnum.PROTECT_MELEE.getVarbit())).thenReturn(0);
        when(client.getVarbitValue(Rs2PrayerEnum.PROTECT_RANGE.getVarbit())).thenReturn(0);
        HelperMicroAssistDispatcher dispatcher = controller.getDispatcher();
        Field overheadFuturesField = HelperMicroAssistDispatcher.class.getDeclaredField("overheadFutures");
        overheadFuturesField.setAccessible(true);
        @SuppressWarnings("unchecked")
        List<java.util.concurrent.ScheduledFuture<?>> overheadFutures =
                (List<java.util.concurrent.ScheduledFuture<?>>) overheadFuturesField.get(dispatcher);

        controller.handleOverheadPrayer(
                client, mock(ClientThread.class), config,
                MaggotKingCombatTracker.OverheadDecision.PROTECT_MELEE, 10, () -> true);
        assertEquals(1, overheadFutures.size());
        java.util.concurrent.ScheduledFuture<?> firstOverheadFuture = overheadFutures.get(0);

        controller.handleOverheadPrayer(
                client, mock(ClientThread.class), config,
                MaggotKingCombatTracker.OverheadDecision.PROTECT_MELEE, 11, () -> true);
        assertFalse("Same-target overhead retry must not cancel pending toggle", firstOverheadFuture.isCancelled());
        assertSame(firstOverheadFuture, overheadFutures.get(0));

        controller.handleOverheadPrayer(
                client, mock(ClientThread.class), config,
                MaggotKingCombatTracker.OverheadDecision.PROTECT_MISSILES, 12, () -> true);
        assertTrue("Different overhead target must cancel prior pending toggle", firstOverheadFuture.isCancelled());

        // Screech Pray-OFF cancels a pending overhead activation even when no overhead is active on client
        assertEquals(1, overheadFutures.size());
        java.util.concurrent.ScheduledFuture<?> missilesFuture = overheadFutures.get(0);
        controller.handleUrgentScreechPrayOff(client, mock(ClientThread.class), config, 13, () -> true);
        assertTrue("Urgent screech pray-off must cancel queued overhead activation", missilesFuture.isCancelled());
    }

    @Test
    public void testProactiveAntiVenomPlusMaintenanceIgnoresSanfewOnlyAtMinusTwenty()
    {
        MaggotKingMicroAssistController controller = new MaggotKingMicroAssistController();
        controllerToShutdown = controller;
        controller.setSynchronousTestModeForTest(true);
        List<NewMenuEntry> dispatched = new ArrayList<>();
        List<Long> sleeps = new ArrayList<>();
        setupDispatcherSeams(controller, dispatched, sleeps);

        Client client = mockAliveClient(90, 99, 70, 99);
        when(client.getVarpValue(MaggotKingIds.VARP_POISON)).thenReturn(-20);
        when(client.getRealSkillLevel(Skill.ATTACK)).thenReturn(99);
        when(client.getBoostedSkillLevel(Skill.ATTACK)).thenReturn(99);
        when(client.getRealSkillLevel(Skill.STRENGTH)).thenReturn(99);
        when(client.getBoostedSkillLevel(Skill.STRENGTH)).thenReturn(99);
        when(client.getRealSkillLevel(Skill.RANGED)).thenReturn(99);
        when(client.getBoostedSkillLevel(Skill.RANGED)).thenReturn(99);

        MaggotKingConfig config = new MaggotKingConfig()
        {
            @Override
            public HelperHumanizationProfile humanizationProfile()
            {
                return HelperHumanizationProfile.OFF;
            }
        };

        // At poisonVarp = -20 with Sanfew + Anti-venom+(3), sip Anti-venom+(3)
        List<HelperGearSwitcher.InventoryItemSnapshot> invWithAv = Arrays.asList(
                new HelperGearSwitcher.InventoryItemSnapshot(0, ItemID.SANFEW_SALVE_4_DOSE, "Sanfew serum(4)", false, new String[]{"Drink"}, new String[]{"Drink"}),
                new HelperGearSwitcher.InventoryItemSnapshot(1, ItemID.ANTIVENOM_3, "Anti-venom+(3)", false, new String[]{"Drink"}, new String[]{"Drink"})
        );
        controller.handleConsumables(client, null, config, invWithAv, 10, false, () -> true);
        assertEquals(1, dispatched.size());
        assertEquals(ItemID.ANTIVENOM_3, dispatched.get(0).getItemId());

        // At poisonVarp = -20 with ONLY Sanfew serum(4), do NOT waste Sanfew
        dispatched.clear();
        List<HelperGearSwitcher.InventoryItemSnapshot> invSanfewOnly = Collections.singletonList(
                new HelperGearSwitcher.InventoryItemSnapshot(0, ItemID.SANFEW_SALVE_4_DOSE, "Sanfew serum(4)", false, new String[]{"Drink"}, new String[]{"Drink"})
        );
        controller.handleConsumables(client, null, config, invSanfewOnly, 20, false, () -> true);
        assertTrue(dispatched.isEmpty());
    }

    @Test
    public void testPrayerHelperVerticalOffsetAndHudBraceletWarnings() throws Exception
    {
        MaggotKingPlugin plugin = new MaggotKingPlugin();
        Client client = mockAliveClient(90, 99, 70, 99);
        SpriteManager spriteManager = mock(SpriteManager.class);
        MaggotKingConfig config = new MaggotKingConfig()
        {
            @Override
            public int prayerHelperVerticalOffset()
            {
                return 120;
            }

            @Override
            public boolean bringInoculationBracelet()
            {
                return true;
            }
        };
        setField(plugin, "client", client);
        setField(plugin, "config", config);

        NPC boss = mock(NPC.class);
        when(boss.getId()).thenReturn(MaggotKingIds.NPC_MAGGOT_KING);
        plugin.onNpcSpawned(new NpcSpawned(boss));

        MaggotKingPrayerHelperOverlay prayerOverlay = new MaggotKingPrayerHelperOverlay(client, spriteManager, plugin, config);
        assertTrue(prayerOverlay.isMovable());
        BufferedImage img = new BufferedImage(200, 200, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        try
        {
            assertEquals(new Dimension(44, 164), prayerOverlay.render(g));
            // Snapped to another corner -> offset disabled
            prayerOverlay.setPreferredPosition(net.runelite.client.ui.overlay.OverlayPosition.TOP_RIGHT);
            assertEquals(new Dimension(44, 44), prayerOverlay.render(g));
            prayerOverlay.setPreferredPosition(null);
            assertEquals(new Dimension(44, 164), prayerOverlay.render(g));
            // Pray-OFF banner keeps offset when docked at default corner
            plugin.getCombatTracker().onBossAnimation(MaggotKingIds.ANIM_SCREECH, 1);
            assertEquals(new Dimension(82, 164), prayerOverlay.render(g));
            // Alt-dragged custom location -> offset disabled
            prayerOverlay.setPreferredLocation(new java.awt.Point(200, 200));
            assertEquals(new Dimension(82, 44), prayerOverlay.render(g));
        }
        finally
        {
            g.dispose();
        }

        // HUD: in-fight missing bracelet -> NO BRACELET!
        MaggotKingHudOverlay hud = new MaggotKingHudOverlay(plugin, config);
        hud.setClearChildren(false);
        setField(plugin, "stickyImmune", false);
        setField(plugin, "hasInoculationBraceletInInventory", false);
        Graphics2D g2 = img.createGraphics();
        try
        {
            hud.render(g2);
            assertTrue(hudContainsLine(hud, "Sticky Bile:", "NO BRACELET!"));

            // In inventory -> EQUIP BRACELET
            setField(plugin, "hasInoculationBraceletInInventory", true);
            hud.render(g2);
            assertTrue(hudContainsLine(hud, "Sticky Bile:", "EQUIP BRACELET"));

            // Sticky immune -> hidden
            setField(plugin, "stickyImmune", true);
            hud.render(g2);
            assertFalse(hudContainsLine(hud, "Sticky Bile:", "NO BRACELET!"));
            assertFalse(hudContainsLine(hud, "Sticky Bile:", "EQUIP BRACELET"));

            // Pre-fight BOSS_SUPPLIES missing bracelet -> NO BRACELET!
            setField(plugin, "bossNpc", null);
            setField(plugin, "stickyImmune", false);
            setField(plugin, "hasInoculationBraceletInInventory", false);
            setField(plugin, "effectivePrepStage", MaggotKingSupplyCalculator.PrepStage.BOSS_SUPPLIES);
            hud.render(g2);
            assertTrue(hudContainsLine(hud, "Sticky Bile:", "NO BRACELET!"));
        }
        finally
        {
            g2.dispose();
        }
    }

    @Test
    public void testSlamAnimationBeforeGameTickAlignsCountdownAndPunishWindow() throws Exception
    {
        MaggotKingPlugin plugin = new MaggotKingPlugin();
        Client client = mockAliveClient(80, 99, 60, 70);
        setField(plugin, "client", client);
        setField(plugin, "clientThread", mock(ClientThread.class));
        setField(plugin, "config", new MaggotKingConfig()
        {
            @Override
            public boolean autoSwitchOverheadPrayers()
            {
                return false;
            }

            @Override
            public boolean autoOffensivePrayer()
            {
                return false;
            }

            @Override
            public boolean autoGearSwitch()
            {
                return false;
            }

            @Override
            public boolean autoSpecialAttackOrb()
            {
                return false;
            }

            @Override
            public boolean autoEatFood()
            {
                return false;
            }

            @Override
            public boolean autoRestorePrayer()
            {
                return false;
            }

            @Override
            public boolean autoCastThralls()
            {
                return false;
            }
        });
        setField(plugin, "supplyCalculator", mock(MaggotKingSupplyCalculator.class));
        setField(plugin, "bankInterface", mock(MaggotKingBankInterface.class));
        setField(plugin, "geInterface", mock(MaggotKingGrandExchangeInterface.class));

        NPC boss = mock(NPC.class);
        when(boss.getId()).thenReturn(MaggotKingIds.NPC_MAGGOT_KING);
        when(boss.getHealthRatio()).thenReturn(50);
        when(boss.getHealthScale()).thenReturn(100);
        when(boss.getWorldLocation()).thenReturn(new WorldPoint(100, 100, 0));
        when(boss.getAnimation()).thenReturn(MaggotKingIds.ANIM_MELEE_ATTACK);
        plugin.onNpcSpawned(new NpcSpawned(boss));

        // Previous tick completed at cycle 300 (totalTicks == 1)
        when(client.getGameCycle()).thenReturn(300);
        plugin.onGameTick(new GameTick());
        assertEquals(1, plugin.getTotalTicks());

        // Server tick T+0 packet batch: boss is walked up at Y=98 and onAnimationChanged fires at cycle 330 BEFORE onGameTick
        when(boss.getWorldLocation()).thenReturn(new WorldPoint(100, 98, 0));
        when(client.getGameCycle()).thenReturn(330);
        AnimationChanged slam = new AnimationChanged();
        slam.setActor(boss);
        plugin.onAnimationChanged(slam);
        plugin.onGameTick(new GameTick());
        int t0 = plugin.getTotalTicks();
        assertEquals(2, t0);
        assertTrue(plugin.getCombatTracker().isMeleeSlamWindingUp(t0));
        assertEquals("T+0 must show 1t remaining (DODGE NOW (1t)!)",
                1, plugin.getCombatTracker().getMeleeSlamTicksRemaining(t0));
        assertFalse(plugin.getCombatTracker().isMeleePunishWindowActive(t0));

        // T+1 snapshot tick: winding up with 0t remaining (SLAM HIT (LATE)!)
        when(client.getGameCycle()).thenReturn(360);
        plugin.onGameTick(new GameTick());
        int t1 = plugin.getTotalTicks();
        assertTrue(plugin.getCombatTracker().isMeleeSlamWindingUp(t1));
        assertEquals(0, plugin.getCombatTracker().getMeleeSlamTicksRemaining(t1));
        assertFalse(plugin.getCombatTracker().isMeleePunishWindowActive(t1));

        // T+2 and T+3: wind-up cleared, punish window active
        when(client.getGameCycle()).thenReturn(390);
        plugin.onGameTick(new GameTick());
        int t2 = plugin.getTotalTicks();
        assertFalse(plugin.getCombatTracker().isMeleeSlamWindingUp(t2));
        assertTrue(plugin.getCombatTracker().isMeleePunishWindowActive(t2));

        when(client.getGameCycle()).thenReturn(420);
        plugin.onGameTick(new GameTick());
        int t3 = plugin.getTotalTicks();
        assertTrue(plugin.getCombatTracker().isMeleePunishWindowActive(t3));
    }

    @Test
    public void testDeathAnimationImmediatelyCancelsFightAndDisablesPrayers() throws Exception
    {
        MaggotKingPlugin plugin = new MaggotKingPlugin();
        MaggotKingMicroAssistController controller = plugin.getMicroAssistController();
        controllerToShutdown = controller;
        controller.setSynchronousTestModeForTest(true);
        List<NewMenuEntry> dispatched = new ArrayList<>();
        List<Long> sleeps = new ArrayList<>();
        setupDispatcherSeams(controller, dispatched, sleeps);

        Client client = mockAliveClient(80, 99, 60, 70);
        when(client.getVarbitValue(Rs2PrayerEnum.PROTECT_MELEE.getVarbit())).thenReturn(1);
        setField(plugin, "client", client);
        setField(plugin, "clientThread", mock(ClientThread.class));
        setField(plugin, "loggedIn", true);
        setField(plugin, "config", new MaggotKingConfig()
        {
            @Override
            public HelperHumanizationProfile humanizationProfile()
            {
                return HelperHumanizationProfile.BALANCED;
            }
        });

        NPC boss = mock(NPC.class);
        when(boss.getId()).thenReturn(MaggotKingIds.NPC_MAGGOT_KING);
        when(boss.getHealthRatio()).thenReturn(1);
        when(boss.getHealthScale()).thenReturn(120);
        when(boss.getAnimation()).thenReturn(MaggotKingIds.ANIM_DEATH_01);
        plugin.onNpcSpawned(new NpcSpawned(boss));
        assertTrue(plugin.isFightActive());

        // Death animation triggers immediate deactivation and prayer-off without waiting for corpse spawn
        AnimationChanged deathAnim = new AnimationChanged();
        deathAnim.setActor(boss);
        plugin.onAnimationChanged(deathAnim);

        assertTrue(plugin.getCombatTracker().isBossDying());
        assertFalse(plugin.isFightActive());
        assertEquals(1, dispatched.size());
        assertEquals("Deactivate", dispatched.get(0).getOption());
        assertEquals(Rs2PrayerEnum.PROTECT_MELEE.getIndex(), dispatched.get(0).getParam1());
    }

    @Test
    public void testProactiveAntiVenomSipsAtMinusThirtyNineAndHudAntiVenomWarnings() throws Exception
    {
        MaggotKingMicroAssistController controller = new MaggotKingMicroAssistController();
        controllerToShutdown = controller;
        controller.setSynchronousTestModeForTest(true);
        List<NewMenuEntry> dispatched = new ArrayList<>();
        List<Long> sleeps = new ArrayList<>();
        setupDispatcherSeams(controller, dispatched, sleeps);

        Client client = mockAliveClient(90, 99, 70, 99);
        when(client.getRealSkillLevel(Skill.ATTACK)).thenReturn(99);
        when(client.getBoostedSkillLevel(Skill.ATTACK)).thenReturn(99);
        when(client.getRealSkillLevel(Skill.STRENGTH)).thenReturn(99);
        when(client.getBoostedSkillLevel(Skill.STRENGTH)).thenReturn(99);
        when(client.getRealSkillLevel(Skill.RANGED)).thenReturn(99);
        when(client.getBoostedSkillLevel(Skill.RANGED)).thenReturn(99);

        MaggotKingConfig config = new MaggotKingConfig()
        {
            @Override
            public HelperHumanizationProfile humanizationProfile()
            {
                return HelperHumanizationProfile.OFF;
            }
        };
        List<HelperGearSwitcher.InventoryItemSnapshot> invWithAv = Collections.singletonList(
                new HelperGearSwitcher.InventoryItemSnapshot(0, ItemID.ANTIVENOM_3, "Anti-venom+(3)", false, new String[]{"Drink"}, new String[]{"Drink"})
        );

        // At -42, do not sip proactively
        when(client.getVarpValue(MaggotKingIds.VARP_POISON)).thenReturn(-42);
        controller.handleConsumables(client, null, config, invWithAv, 10, false, () -> true);
        assertTrue(dispatched.isEmpty());

        // At -41, sip proactively even though isAntiVenomActive(-41) is still true
        assertTrue(MaggotKingPlugin.isAntiVenomActive(-41));
        assertTrue(MaggotKingPlugin.isAntiVenomActive(-39));
        assertFalse(MaggotKingPlugin.isAntiVenomActive(-38));
        when(client.getVarpValue(MaggotKingIds.VARP_POISON)).thenReturn(-41);
        controller.handleConsumables(client, null, config, invWithAv, 20, false, () -> true);
        assertEquals(1, dispatched.size());
        assertEquals(ItemID.ANTIVENOM_3, dispatched.get(0).getItemId());

        // At -41 with prayer=25 (>15) and Sanfew + Medal + Anti-venom+(3), sip Anti-venom+(3) ahead of Sanfew/Medal
        dispatched.clear();
        when(client.getBoostedSkillLevel(Skill.PRAYER)).thenReturn(25);
        when(client.getVarbitValue(MaggotKingIds.VARBIT_MEDAL_PRAYER_TIMER)).thenReturn(0);
        List<HelperGearSwitcher.InventoryItemSnapshot> invWithSanfewAndMedal = Arrays.asList(
                new HelperGearSwitcher.InventoryItemSnapshot(0, MaggotKingIds.ITEM_DULL_ANCIENT_MEDAL, "Dull ancient medal", false, new String[]{"Activate"}, new String[]{"Activate"}),
                new HelperGearSwitcher.InventoryItemSnapshot(1, ItemID.SANFEW_SALVE_4_DOSE, "Sanfew serum(4)", false, new String[]{"Drink"}, new String[]{"Drink"}),
                new HelperGearSwitcher.InventoryItemSnapshot(2, ItemID.ANTIVENOM_3, "Anti-venom+(3)", false, new String[]{"Drink"}, new String[]{"Drink"})
        );
        controller.handleConsumables(client, null, config, invWithSanfewAndMedal, 30, false, () -> true);
        assertEquals(1, dispatched.size());
        assertEquals(ItemID.ANTIVENOM_3, dispatched.get(0).getItemId());
        when(client.getBoostedSkillLevel(Skill.PRAYER)).thenReturn(70);

        // HUD warnings
        MaggotKingPlugin plugin = new MaggotKingPlugin();
        setField(plugin, "client", client);
        setField(plugin, "config", config);
        NPC boss = mock(NPC.class);
        when(boss.getId()).thenReturn(MaggotKingIds.NPC_MAGGOT_KING);
        plugin.onNpcSpawned(new NpcSpawned(boss));

        MaggotKingHudOverlay hud = new MaggotKingHudOverlay(plugin, config);
        hud.setClearChildren(false);
        BufferedImage img = new BufferedImage(220, 220, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        try
        {
            setField(plugin, "currentPoisonVarp", -38);
            setField(plugin, "hasAntiVenomPlusInInventory", false);
            hud.render(g);
            assertTrue(hudContainsLine(hud, "Anti-Venom:", "EXPIRED (0 DOSES)"));

            setField(plugin, "hasAntiVenomPlusInInventory", true);
            hud.render(g);
            assertTrue(hudContainsLine(hud, "Anti-Venom:", "EXPIRED (SIP!)"));

            setField(plugin, "currentPoisonVarp", -45);
            setField(plugin, "hasAntiVenomPlusInInventory", false);
            hud.render(g);
            assertTrue(hudContainsLine(hud, "Anti-Venom:", "ACTIVE (0 DOSES)"));

            setField(plugin, "hasAntiVenomPlusInInventory", true);
            hud.render(g);
            assertFalse(hudContainsLine(hud, "Anti-Venom:", "ACTIVE (0 DOSES)"));
            assertFalse(hudContainsLine(hud, "Anti-Venom:", "EXPIRED (SIP!)"));
            assertFalse(hudContainsLine(hud, "Anti-Venom:", "EXPIRED (0 DOSES)"));
        }
        finally
        {
            g.dispose();
        }
    }

    @Test
    public void testHudLandedLarvaWarningAndCompactLootCorpseHud() throws Exception
    {
        MaggotKingPlugin plugin = new MaggotKingPlugin();
        Client client = mockAliveClient(90, 99, 70, 99);
        MaggotKingConfig config = new MaggotKingConfig() {};
        setField(plugin, "client", client);
        setField(plugin, "config", config);

        NPC boss = mock(NPC.class);
        when(boss.getId()).thenReturn(MaggotKingIds.NPC_MAGGOT_KING);
        plugin.onNpcSpawned(new NpcSpawned(boss));
        setField(plugin, "landedLarvaCount", 2);
        setField(plugin, "currentPoisonVarp", -45);
        setField(plugin, "hasAntiVenomPlusInInventory", true);
        setField(plugin, "stickyImmune", true);

        MaggotKingHudOverlay hud = new MaggotKingHudOverlay(plugin, config);
        hud.setClearChildren(false);
        BufferedImage img = new BufferedImage(220, 220, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        try
        {
            hud.render(g);
            assertTrue(hudContainsLine(hud, "Larvae Heal:", "2 ACTIVE / KILL"));

            // LOOT_CORPSE hides both pre-fight checklist AND combat rows, showing compact Loot Pref + Respawn
            setField(plugin, "bossNpc", null);
            setField(plugin, "currentStep", MaggotKingStep.LOOT_CORPSE);
            setField(plugin, "currentPoisonVarp", -38);
            setField(plugin, "hasAntiVenomPlusInInventory", false);
            setField(plugin, "stickyImmune", false);
            setField(plugin, "hasInoculationBraceletInInventory", false);
            plugin.getCombatTracker().onCorpseSpawned();
            plugin.getCombatTracker().onCorpseInteracted(0);
            hud.render(g);
            assertTrue(hudContainsLine(hud, "Loot Pref:", "Open-stomach"));
            assertTrue(hudContainsLine(hud, "Respawn:", "9t"));
            assertFalse(hudContainsLine(hud, "Aranei Scout:", "RESCUE SE"));
            assertFalse(hudContainsLine(hud, "Aranei Scout:", "UNLOCKED"));
            assertFalse(hudContainsLine(hud, "Phase / HP:", "Corpse (100%)"));
            assertFalse(hudContainsLine(hud, "Overhead:", "NONE"));
            int stickyWarnCount = hudCountLines(hud, "Sticky Bile:", "NO BRACELET!");
            int avWarnCount = hudCountLines(hud, "Anti-Venom:", "EXPIRED (0 DOSES)");
            assertEquals("Sticky Bile warning must render once in LOOT_CORPSE", 1, stickyWarnCount);
            assertEquals("Anti-Venom warning must render once in LOOT_CORPSE", 1, avWarnCount);
        }
        finally
        {
            g.dispose();
        }
    }

    @Test
    public void testSlamDodgeWindowCancelsAndDefersNonSurvivalAssistsButKeepsOverheadAndCriticalComboEat() throws Exception
    {
        MaggotKingPlugin plugin = new MaggotKingPlugin();
        MaggotKingMicroAssistController controller = plugin.getMicroAssistController();
        controllerToShutdown = controller;
        controller.setSynchronousTestModeForTest(true);
        List<NewMenuEntry> dispatched = new ArrayList<>();
        List<Long> sleeps = new ArrayList<>();
        setupDispatcherSeams(controller, dispatched, sleeps);

        Client client = mockAliveClient(55, 99, 25, 99);
        when(client.getVarbitValue(Rs2PrayerEnum.PROTECT_MELEE.getVarbit())).thenReturn(0);
        when(client.getVarbitValue(Rs2PrayerEnum.PIETY.getVarbit())).thenReturn(0);
        when(client.getRealSkillLevel(Skill.ATTACK)).thenReturn(99);
        when(client.getBoostedSkillLevel(Skill.ATTACK)).thenReturn(99);
        when(client.getRealSkillLevel(Skill.STRENGTH)).thenReturn(99);
        when(client.getBoostedSkillLevel(Skill.STRENGTH)).thenReturn(99);
        when(client.getRealSkillLevel(Skill.RANGED)).thenReturn(99);
        when(client.getBoostedSkillLevel(Skill.RANGED)).thenReturn(99);
        when(client.getVarpValue(MaggotKingIds.VARP_POISON)).thenReturn(-38);
        when(client.getGameCycle()).thenReturn(300);

        Player local = client.getLocalPlayer();
        WorldPoint bossSw = new WorldPoint(100, 98, 0);
        // Center column directly south of boss -> inside 3x4 melee slam danger zone
        WorldPoint dangerPos = new WorldPoint(102, 97, 0);
        // West outer safe column (depth 1)
        WorldPoint safePos = new WorldPoint(100, 97, 0);
        when(local.getWorldLocation()).thenReturn(dangerPos);

        MaggotKingConfig config = new MaggotKingConfig()
        {
            @Override
            public HelperHumanizationProfile humanizationProfile()
            {
                return HelperHumanizationProfile.BALANCED;
            }

            @Override
            public boolean autoCastThralls()
            {
                return false;
            }
        };

        setField(plugin, "client", client);
        setField(plugin, "clientThread", mock(ClientThread.class));
        setField(plugin, "config", config);
        setField(plugin, "loggedIn", true);
        setField(plugin, "supplyCalculator", mock(MaggotKingSupplyCalculator.class));
        setField(plugin, "bankInterface", mock(MaggotKingBankInterface.class));
        setField(plugin, "geInterface", mock(MaggotKingGrandExchangeInterface.class));

        List<HelperGearSwitcher.InventoryItemSnapshot> inv = Arrays.asList(
                new HelperGearSwitcher.InventoryItemSnapshot(0, ItemID.ZOMBIE_AXE, "Zombie axe", false, new String[]{"Wield"}, new String[]{"Wield"}),
                new HelperGearSwitcher.InventoryItemSnapshot(1, ItemID.ANGLERFISH, "Anglerfish", false, new String[]{"Eat"}, new String[]{"Eat"}),
                new HelperGearSwitcher.InventoryItemSnapshot(2, ItemID._4DOSEPOTIONOFSARADOMIN, "Saradomin brew(4)", false, new String[]{"Drink"}, new String[]{"Drink"}),
                new HelperGearSwitcher.InventoryItemSnapshot(3, ItemID.SANFEW_SALVE_4_DOSE, "Sanfew serum(4)", false, new String[]{"Drink"}, new String[]{"Drink"})
        );
        List<HelperGearSwitcher.WornItemSnapshot> worn = Collections.singletonList(
                new HelperGearSwitcher.WornItemSnapshot(3, ItemID.XBOWS_CROSSBOW_DRAGON, "Dragon crossbow")
        );
        setField(plugin, "cachedInventory", inv);
        setField(plugin, "cachedWorn", worn);
        setField(plugin, "equippedWeaponId", ItemID.XBOWS_CROSSBOW_DRAGON);
        setField(plugin, "equippedWeaponName", "Dragon crossbow");

        NPC boss = mock(NPC.class);
        when(boss.getId()).thenReturn(MaggotKingIds.NPC_MAGGOT_KING);
        when(boss.getHealthRatio()).thenReturn(50);
        when(boss.getHealthScale()).thenReturn(100);
        // Spawn boss at its distanced Y (100), then walk south 2 tiles to Y=98 for melee slam
        when(boss.getWorldLocation()).thenReturn(new WorldPoint(100, 100, 0));
        when(boss.getAnimation()).thenReturn(MaggotKingIds.ANIM_MELEE_ATTACK);
        plugin.onNpcSpawned(new NpcSpawned(boss));
        when(boss.getWorldLocation()).thenReturn(bossSw);

        try (MockedStatic<Rs2Prayer> rs2Prayer = Mockito.mockStatic(Rs2Prayer.class))
        {
            rs2Prayer.when(Rs2Prayer::getBestRangePrayer).thenReturn(Rs2PrayerEnum.RIGOUR);
            rs2Prayer.when(Rs2Prayer::getBestMeleePrayer).thenReturn(Rs2PrayerEnum.PIETY);
            rs2Prayer.when(Rs2Prayer::getBestMagePrayer).thenReturn(Rs2PrayerEnum.AUGURY);

            // Trigger slam wind-up on tick T+0 while standing inside 3x4 danger zone
            AnimationChanged slam = new AnimationChanged();
            slam.setActor(boss);
            plugin.onAnimationChanged(slam);
            dispatched.clear();

            plugin.onGameTick(new GameTick());
            assertTrue("Expected slam dodge window while in danger during T+0", plugin.isInSlamDodgeWindow());
            // Overhead prayer runs, while offensive prayer / gear swap / normal food / brew / sanfew are all deferred
            assertEquals(1, dispatched.size());
            assertEquals(Rs2PrayerEnum.PROTECT_MELEE.getIndex(), dispatched.get(0).getParam1());

            // Below critical HP (30 <= 35%), combo-eat STILL fires immediately while gear/Sanfew remain deferred
            dispatched.clear();
            when(client.getBoostedSkillLevel(Skill.HITPOINTS)).thenReturn(30);
            when(client.getGameCycle()).thenReturn(330);
            plugin.onGameTick(new GameTick());
            assertTrue(dispatched.stream().anyMatch(e -> e.getItemId() == ItemID.ANGLERFISH));
            assertTrue(dispatched.stream().anyMatch(e -> e.getItemId() == ItemID._4DOSEPOTIONOFSARADOMIN));
            assertFalse(dispatched.stream().anyMatch(e -> e.getItemId() == ItemID.SANFEW_SALVE_4_DOSE));
            assertFalse(dispatched.stream().anyMatch(e -> e.getItemId() == ItemID.ZOMBIE_AXE));
            assertFalse(dispatched.stream().anyMatch(e -> e.getParam1() == Rs2PrayerEnum.RIGOUR.getIndex()));

            // Stepping out onto safe tile immediately resumes gear swap + consumables (debounce was cleared)
            dispatched.clear();
            controller.getGearSwitcher().markDispatched(MaggotKingCombatTracker.CombatRole.MELEE_CRUSH, plugin.getTotalTicks());
            controller.getGearSwitcher().clearDebounce();
            when(local.getWorldLocation()).thenReturn(safePos);
            when(client.getBoostedSkillLevel(Skill.HITPOINTS)).thenReturn(80);
            when(client.getGameCycle()).thenReturn(360);
            plugin.onGameTick(new GameTick());
            assertFalse(plugin.isInSlamDodgeWindow());
            assertTrue("Gear swap should resume once safe",
                    dispatched.stream().anyMatch(e -> e.getItemId() == ItemID.ZOMBIE_AXE));
            // Combo-eat drank Saradomin brew on tick 2, so Sanfew obeys the 3-tick potion cooldown until tick 5
            assertFalse("Sanfew must respect 3-tick potion cooldown on tick 3",
                    dispatched.stream().anyMatch(e -> e.getItemId() == ItemID.SANFEW_SALVE_4_DOSE));

            when(client.getGameCycle()).thenReturn(390);
            plugin.onGameTick(new GameTick());
            assertFalse("Sanfew must still respect 3-tick potion cooldown on tick 4",
                    dispatched.stream().anyMatch(e -> e.getItemId() == ItemID.SANFEW_SALVE_4_DOSE));

            when(client.getGameCycle()).thenReturn(420);
            plugin.onGameTick(new GameTick());
            assertTrue("Sanfew restore should resume once safe and off potion cooldown",
                    dispatched.stream().anyMatch(e -> e.getItemId() == ItemID.SANFEW_SALVE_4_DOSE));
        }
    }

    @Test
    public void testDodgeCancelRollsBackConsumableCooldownAndRespectsMedalPotionCooldownAndPrayerFloor15()
    {
        MaggotKingMicroAssistController controller = new MaggotKingMicroAssistController();
        controllerToShutdown = controller;
        controller.setSynchronousTestModeForTest(false);

        List<NewMenuEntry> dispatched = Collections.synchronizedList(new ArrayList<>());
        HelperMicroAssistDispatcher dispatcher = controller.getDispatcher();
        dispatcher.setPausedSupplierForTest(() -> false);
        dispatcher.setCursorPosSupplierForTest(() -> new Point(620, 340));
        dispatcher.setQuickMenuInvokerForTest((entry, rect) -> dispatched.add(entry));

        Client client = mockAliveClient(55, 99, 70, 99);
        when(client.getRealSkillLevel(Skill.ATTACK)).thenReturn(99);
        when(client.getBoostedSkillLevel(Skill.ATTACK)).thenReturn(99);
        when(client.getRealSkillLevel(Skill.STRENGTH)).thenReturn(99);
        when(client.getBoostedSkillLevel(Skill.STRENGTH)).thenReturn(99);
        when(client.getRealSkillLevel(Skill.RANGED)).thenReturn(99);
        when(client.getBoostedSkillLevel(Skill.RANGED)).thenReturn(99);
        when(client.getVarpValue(MaggotKingIds.VARP_POISON)).thenReturn(-50);

        MaggotKingConfig config = new MaggotKingConfig()
        {
            @Override
            public HelperHumanizationProfile humanizationProfile()
            {
                return HelperHumanizationProfile.CAREFUL;
            }

            @Override
            public int prayerRestoreThreshold()
            {
                return 15;
            }
        };

        List<HelperGearSwitcher.InventoryItemSnapshot> inv = Arrays.asList(
                new HelperGearSwitcher.InventoryItemSnapshot(0, ItemID.ANGLERFISH, "Anglerfish", false, new String[]{"Eat"}, new String[]{"Eat"}),
                new HelperGearSwitcher.InventoryItemSnapshot(1, MaggotKingIds.ITEM_DULL_ANCIENT_MEDAL, "Dull ancient medal", false, new String[]{"Activate"}, new String[]{"Activate"}),
                new HelperGearSwitcher.InventoryItemSnapshot(2, ItemID.ANTIVENOM_3, "Anti-venom+(3)", false, new String[]{"Drink"}, new String[]{"Drink"})
        );

        // 1. Schedule delayed normal Anglerfish eat (records tick 10), then cancel for slam dodge -> rolls back tick
        controller.handleConsumables(client, mock(ClientThread.class), config, inv, 10, false, false, () -> true);
        assertEquals(10, controller.getConsumableManager().getLastHardFoodTick());
        assertTrue(dispatcher.isConsumableInFlight());
        controller.cancelNonSurvivalPendingForDodge();
        assertEquals("Cancelled consumable must roll back lastHardFoodTick",
                Integer.MIN_VALUE, controller.getConsumableManager().getLastHardFoodTick());
        assertFalse(dispatcher.isConsumableInFlight());

        // 2. With poisonVarp=-41, prayer=15 (threshold=15), Anti-venom+ must NOT preempt Dull ancient medal
        dispatched.clear();
        when(client.getVarpValue(MaggotKingIds.VARP_POISON)).thenReturn(-41);
        when(client.getBoostedSkillLevel(Skill.HITPOINTS)).thenReturn(90);
        when(client.getBoostedSkillLevel(Skill.PRAYER)).thenReturn(15);
        when(client.getVarbitValue(MaggotKingIds.VARBIT_MEDAL_PRAYER_TIMER)).thenReturn(0);
        controller.setSynchronousTestModeForTest(true);
        controller.handleConsumables(client, null, config, inv, 20, false, false, () -> true);
        assertEquals("At prayer == 15, medal must run instead of AV+",
                MaggotKingIds.ITEM_DULL_ANCIENT_MEDAL, dispatched.get(0).getItemId());

        // 3. With prayer=20 (>15) and potion on cooldown (lastPotionTick=29, currentTick=30), medal is NOT blocked
        dispatched.clear();
        controller.cancelNonSurvivalPendingForDodge();
        controller.getConsumableManager().restoreState(Integer.MIN_VALUE, Integer.MIN_VALUE, 29, 0);
        when(client.getBoostedSkillLevel(Skill.PRAYER)).thenReturn(20);
        MaggotKingConfig threshold30Config = new MaggotKingConfig()
        {
            @Override
            public HelperHumanizationProfile humanizationProfile()
            {
                return HelperHumanizationProfile.OFF;
            }

            @Override
            public int prayerRestoreThreshold()
            {
                return 30;
            }
        };
        controller.handleConsumables(client, null, threshold30Config, inv, 30, false, false, () -> true);
        assertEquals("Medal must not be starved while potion is on cooldown",
                MaggotKingIds.ITEM_DULL_ANCIENT_MEDAL, dispatched.get(0).getItemId());
    }

    @Test
    public void testConsecutiveFourTickSlamDetectedViaRc60DropletsAlignsCountdownAndDodgeWindow() throws Exception
    {
        MaggotKingPlugin plugin = new MaggotKingPlugin();
        MaggotKingMicroAssistController controller = plugin.getMicroAssistController();
        controllerToShutdown = controller;
        controller.setSynchronousTestModeForTest(true);
        List<NewMenuEntry> dispatched = new ArrayList<>();
        List<Long> sleeps = new ArrayList<>();
        setupDispatcherSeams(controller, dispatched, sleeps);

        Client client = mockAliveClient(70, 99, 70, 99);
        when(client.getVarbitValue(Rs2PrayerEnum.PROTECT_MELEE.getVarbit())).thenReturn(1);
        when(client.getVarpValue(MaggotKingIds.VARP_POISON)).thenReturn(-50);
        when(client.getWorldView(anyInt())).thenReturn(mock(WorldView.class));
        Player local = client.getLocalPlayer();
        WorldPoint bossSw = new WorldPoint(11101, 6821, 0);
        WorldPoint centerPlayer = new WorldPoint(11102, 6820, 0);
        when(local.getWorldLocation()).thenReturn(centerPlayer);

        MaggotKingConfig config = new MaggotKingConfig()
        {
            @Override
            public HelperHumanizationProfile humanizationProfile()
            {
                return HelperHumanizationProfile.BALANCED;
            }

            @Override
            public boolean autoCastThralls()
            {
                return false;
            }
        };

        setField(plugin, "client", client);
        setField(plugin, "clientThread", mock(ClientThread.class));
        setField(plugin, "config", config);
        setField(plugin, "loggedIn", true);
        setField(plugin, "supplyCalculator", mock(MaggotKingSupplyCalculator.class));
        setField(plugin, "bankInterface", mock(MaggotKingBankInterface.class));
        setField(plugin, "geInterface", mock(MaggotKingGrandExchangeInterface.class));

        List<HelperGearSwitcher.InventoryItemSnapshot> inv = Collections.singletonList(
                new HelperGearSwitcher.InventoryItemSnapshot(0, ItemID.ZOMBIE_AXE, "Zombie axe", false, new String[]{"Wield"}, new String[]{"Wield"})
        );
        setField(plugin, "cachedInventory", inv);
        setField(plugin, "cachedWorn", Collections.emptyList());

        NPC boss = mock(NPC.class);
        when(boss.getId()).thenReturn(MaggotKingIds.NPC_MAGGOT_KING);
        when(boss.getHealthRatio()).thenReturn(50);
        when(boss.getHealthScale()).thenReturn(100);
        when(boss.getWorldLocation()).thenReturn(new WorldPoint(11101, 6823, 0));
        when(boss.getAnimation()).thenReturn(MaggotKingIds.ANIM_MELEE_ATTACK);
        plugin.onNpcSpawned(new NpcSpawned(boss));
        when(boss.getWorldLocation()).thenReturn(bossSw);

        try (MockedStatic<WorldPoint> worldPointMock = Mockito.mockStatic(WorldPoint.class);
             MockedStatic<Rs2Prayer> rs2Prayer = Mockito.mockStatic(Rs2Prayer.class))
        {
            rs2Prayer.when(Rs2Prayer::getBestMeleePrayer).thenReturn(Rs2PrayerEnum.PIETY);
            rs2Prayer.when(Rs2Prayer::getBestRangePrayer).thenReturn(Rs2PrayerEnum.RIGOUR);
            rs2Prayer.when(Rs2Prayer::getBestMagePrayer).thenReturn(Rs2PrayerEnum.AUGURY);

            when(client.getGameCycle()).thenReturn(300);
            plugin.onGameTick(new GameTick()); // tick 1
            assertTrue(plugin.getCombatTracker().isInMeleeStance());
            assertEquals(0, plugin.getCombatTracker().getMeleePhaseSlamCount());
            assertFalse("playerInSlamDanger must stay false during pre-first-slam MELEE START setup",
                    plugin.isPlayerInSlamDanger());

            // Slam 1 at tick 2 via normal AnimationChanged
            when(client.getGameCycle()).thenReturn(330);
            AnimationChanged slam1 = new AnimationChanged();
            slam1.setActor(boss);
            plugin.onAnimationChanged(slam1);
            plugin.onGameTick(new GameTick()); // tick 2 (T+0)
            assertEquals(2, plugin.getTotalTicks());
            assertEquals(1, plugin.getCombatTracker().getMeleePhaseSlamCount());
            assertTrue("playerInSlamDanger must be true when slam 1 winds up",
                    plugin.isPlayerInSlamDanger());

            // Advance ticks 3, 4, 5
            for (int cycle : new int[]{360, 390, 420})
            {
                when(client.getGameCycle()).thenReturn(cycle);
                plugin.onGameTick(new GameTick());
            }
            assertEquals(5, plugin.getTotalTicks());
            assertFalse(plugin.getCombatTracker().isMeleeSlamWindingUp(5));

            LocalPoint targetLp = new LocalPoint(6400, 6400);
            WorldPoint validFootprint = new WorldPoint(11103, 6820, 0);
            WorldPoint outsideFootprint = new WorldPoint(11101, 6820, 0);

            Projectile outsideProj = mockProjectile(MaggotKingIds.SPOT_MAGIC_BILE_PROJECTILE, null, targetLp, 60);
            Projectile distRc90Proj = mockProjectile(MaggotKingIds.SPOT_MAGIC_BILE_PROJECTILE, null, targetLp, 90);
            Projectile midFlightRc59 = mockProjectile(MaggotKingIds.SPOT_MAGIC_BILE_PROJECTILE, null, targetLp, 59);
            Projectile slam2a = mockProjectile(MaggotKingIds.SPOT_MAGIC_BILE_PROJECTILE, null, targetLp, 60);
            Projectile slam2b = mockProjectile(MaggotKingIds.SPOT_MAGIC_BILE_PROJECTILE, null, targetLp, 60);
            Projectile slam2c = mockProjectile(MaggotKingIds.SPOT_MAGIC_BILE_PROJECTILE, null, targetLp, 60);

            // Next server tick batch BEFORE onGameTick (cycle 450 -> eventTick == 6)
            when(client.getGameCycle()).thenReturn(450);

            // Outside footprint and distanced rc=90 must NOT trigger slam wind-up
            worldPointMock.when(() -> WorldPoint.fromLocal(client, targetLp)).thenReturn(outsideFootprint);
            plugin.onProjectileMoved(projectileMovedEvent(outsideProj, targetLp));
            assertFalse("Outside-footprint rc=60 droplet must not trigger slam",
                    plugin.getCombatTracker().isMeleeSlamWindingUp(6));

            worldPointMock.when(() -> WorldPoint.fromLocal(client, targetLp)).thenReturn(validFootprint);
            plugin.onProjectileMoved(projectileMovedEvent(distRc90Proj, targetLp));
            assertFalse("Distanced rc=90 droplet must not trigger slam",
                    plugin.getCombatTracker().isMeleeSlamWindingUp(6));

            // 3x consecutive 4t slam droplets (no AnimationChanged!) trigger slam 2 at T+0 (tick 6)
            dispatched.clear();
            plugin.onProjectileMoved(projectileMovedEvent(slam2a, targetLp));
            plugin.onProjectileMoved(projectileMovedEvent(slam2b, targetLp));
            plugin.onProjectileMoved(projectileMovedEvent(slam2c, targetLp));
            plugin.onGameTick(new GameTick()); // tick 6 (T+0)

            assertEquals(6, plugin.getTotalTicks());
            assertEquals(2, plugin.getCombatTracker().getMeleePhaseSlamCount());
            assertTrue(plugin.getCombatTracker().isMeleeSlamWindingUp(6));
            assertEquals("T+0 must show 1t remaining (DODGE NOW (1t)!)",
                    1, plugin.getCombatTracker().getMeleeSlamTicksRemaining(6));
            assertTrue(plugin.isPlayerInSlamDanger());
            assertTrue(plugin.isInSlamDodgeWindow());
            assertTrue("Non-survival gear swap must be deferred during droplet-detected slam dodge window",
                    dispatched.stream().noneMatch(e -> e.getItemId() == ItemID.ZOMBIE_AXE));

            // T+1 (tick 7): 0t remaining; re-emitted rc=59 does not re-trigger or reset
            when(client.getGameCycle()).thenReturn(480);
            plugin.onProjectileMoved(projectileMovedEvent(midFlightRc59, targetLp));
            plugin.onGameTick(new GameTick());
            assertEquals(2, plugin.getCombatTracker().getMeleePhaseSlamCount());
            assertTrue(plugin.getCombatTracker().isMeleeSlamWindingUp(7));
            assertEquals(0, plugin.getCombatTracker().getMeleeSlamTicksRemaining(7));
            assertFalse(plugin.getCombatTracker().isMeleePunishWindowActive(7));

            // T+2 (tick 8): wind-up cleared, punish window active
            when(client.getGameCycle()).thenReturn(510);
            plugin.onGameTick(new GameTick());
            assertFalse(plugin.getCombatTracker().isMeleeSlamWindingUp(8));
            assertTrue(plugin.getCombatTracker().isMeleePunishWindowActive(8));
        }
    }

    private static Projectile mockProjectile(int id, Player targetActor, LocalPoint targetLp, int remainingCycles)
    {
        Projectile proj = mock(Projectile.class);
        when(proj.getId()).thenReturn(id);
        when(proj.getTargetActor()).thenReturn(targetActor);
        when(proj.getTarget()).thenReturn(targetLp);
        when(proj.getRemainingCycles()).thenReturn(remainingCycles);
        return proj;
    }

    private static ProjectileMoved projectileMovedEvent(Projectile proj, LocalPoint pos)
    {
        ProjectileMoved moved = new ProjectileMoved();
        moved.setProjectile(proj);
        moved.setPosition(pos);
        return moved;
    }

    private static int hudCountLines(MaggotKingHudOverlay hud, String left, String right)
    {
        try
        {
            Field leftField = LineComponent.class.getDeclaredField("left");
            Field rightField = LineComponent.class.getDeclaredField("right");
            leftField.setAccessible(true);
            rightField.setAccessible(true);
            int count = 0;
            for (Object child : hud.getPanelComponent().getChildren())
            {
                if (child instanceof LineComponent
                        && left.equals(leftField.get(child))
                        && right.equals(rightField.get(child)))
                {
                    count++;
                }
            }
            return count;
        }
        catch (ReflectiveOperationException e)
        {
            throw new RuntimeException(e);
        }
    }

    private static boolean hudContainsLine(MaggotKingHudOverlay hud, String left, String right)
    {
        try
        {
            Field leftField = LineComponent.class.getDeclaredField("left");
            Field rightField = LineComponent.class.getDeclaredField("right");
            leftField.setAccessible(true);
            rightField.setAccessible(true);
            for (Object child : hud.getPanelComponent().getChildren())
            {
                if (child instanceof LineComponent)
                {
                    if (left.equals(leftField.get(child)) && right.equals(rightField.get(child)))
                    {
                        return true;
                    }
                }
            }
            return false;
        }
        catch (ReflectiveOperationException e)
        {
            throw new RuntimeException(e);
        }
    }

    private static Client mockAliveClient(int hp, int maxHp, int prayer, int maxPrayer)
    {
        Client client = mock(Client.class);
        Player local = mock(Player.class);
        when(local.isDead()).thenReturn(false);
        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
        when(client.getLocalPlayer()).thenReturn(local);
        when(client.getBoostedSkillLevel(Skill.HITPOINTS)).thenReturn(hp);
        when(client.getRealSkillLevel(Skill.HITPOINTS)).thenReturn(maxHp);
        when(client.getBoostedSkillLevel(Skill.PRAYER)).thenReturn(prayer);
        when(client.getRealSkillLevel(Skill.PRAYER)).thenReturn(maxPrayer);
        when(client.getCanvasWidth()).thenReturn(765);
        when(client.getCanvasHeight()).thenReturn(503);
        return client;
    }

    private static void setupDispatcherSeams(
            MaggotKingMicroAssistController controller,
            List<NewMenuEntry> dispatched,
            List<Long> sleeps)
    {
        HelperMicroAssistDispatcher dispatcher = controller.getDispatcher();
        dispatcher.setPausedSupplierForTest(() -> false);
        dispatcher.setSleeperForTest(sleeps::add);
        dispatcher.setCursorPosSupplierForTest(() -> new Point(620, 340));
        dispatcher.setQuickMenuInvokerForTest((entry, rect) -> dispatched.add(entry));
    }

    private static MenuEntry menuEntry(String option, String target, MenuAction type)
    {
        MenuEntry entry = mock(MenuEntry.class);
        when(entry.getOption()).thenReturn(option);
        when(entry.getTarget()).thenReturn(target);
        when(entry.getType()).thenReturn(type);
        return entry;
    }

    private static void setField(Object target, String name, Object value) throws Exception
    {
        Field f = target.getClass().getDeclaredField(name);
        f.setAccessible(true);
        f.set(target, value);
    }
}
