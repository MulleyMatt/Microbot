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
import net.runelite.api.Skill;
import net.runelite.api.WorldView;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.AnimationChanged;
import net.runelite.api.events.GrandExchangeSearched;
import net.runelite.api.events.InteractingChanged;
import net.runelite.api.events.NpcDespawned;
import net.runelite.api.events.NpcSpawned;
import net.runelite.api.events.PostMenuSort;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.NpcID;
import net.runelite.api.gameval.VarClientID;
import net.runelite.api.widgets.Widget;
import net.runelite.api.widgets.WidgetType;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.game.ItemManager;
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
import org.junit.After;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.awt.Rectangle;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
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
                new HelperGearSwitcher.InventoryItemSnapshot(0, MaggotKingIds.ITEM_VENATOR_BOW, "Venator bow", false, new String[]{"Wield"}, new String[]{"Wield"}),
                new HelperGearSwitcher.InventoryItemSnapshot(1, MaggotKingIds.ITEM_INQUISITORS_MACE, "Inquisitor's mace", false, new String[]{"Wield"}, new String[]{"Wield"})
        );
        List<HelperGearSwitcher.WornItemSnapshot> worn = Collections.singletonList(
                new HelperGearSwitcher.WornItemSnapshot(3, MaggotKingIds.ITEM_ZARYTE_XBOW, "Zaryte crossbow")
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
        assertEquals(MaggotKingIds.ITEM_VENATOR_BOW, dispatched.get(0).getItemId());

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
        assertEquals(MaggotKingIds.ITEM_INQUISITORS_MACE, offInvoked.get(0).getItemId());
        assertTrue(sleeps.isEmpty());

        // Even if hasAirborneLarva briefly reads false before expiry, handleGearSwitch holds the 3-tick lock
        dispatched.clear();
        controller.handleGearSwitch(
                client, null, balancedConfig, MaggotKingCombatTracker.CombatRole.MELEE_CRUSH,
                false, inv, worn, 2, () -> true);
        assertTrue("3-tick larvae bow role lock should persist at tick 2 before expiry",
                controller.getGearSwitcher().isRoleLocked(2));
        // Still targets LARVAE_BOW (Venator bow), NOT MELEE_CRUSH (Inquisitor's mace)
        assertEquals(1, dispatched.size());
        assertEquals(MaggotKingIds.ITEM_VENATOR_BOW, dispatched.get(0).getItemId());

        // Despawning the airborne larva immediately clears the lock via releaseLarvaeRoleIfCleared
        plugin.onNpcDespawned(new NpcDespawned(larva));
        assertFalse(plugin.getCombatTracker().hasAirborneLarva());
        assertFalse("Despawn should immediately release the larvae bow role lock",
                controller.getGearSwitcher().isRoleLocked(2));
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
