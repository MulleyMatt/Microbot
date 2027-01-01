package net.runelite.client.plugins.microbot.madangel;

import net.runelite.api.Client;
import net.runelite.api.EquipmentInventorySlot;
import net.runelite.api.GameState;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.KeyCode;
import net.runelite.api.Menu;
import net.runelite.api.MenuAction;
import net.runelite.api.MenuEntry;
import net.runelite.api.Player;
import net.runelite.api.Prayer;
import net.runelite.api.Skill;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.plugins.microbot.helpercommon.HelperGearSwitcher;
import net.runelite.client.plugins.microbot.helpercommon.HelperHumanizationProfile;
import net.runelite.client.plugins.microbot.madangel.MadAngelCombatTracker.OverheadDecision;
import net.runelite.client.plugins.microbot.util.magic.Rs2Spellbook;
import net.runelite.client.plugins.microbot.util.magic.Runes;
import net.runelite.client.plugins.microbot.util.menu.NewMenuEntry;
import net.runelite.client.plugins.microbot.util.prayer.Rs2PrayerEnum;
import org.junit.After;
import org.junit.Test;

import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class MadAngelMicroAssistControllerTest
{
    private final List<MadAngelMicroAssistController> toShutdown = new ArrayList<>();

    @After
    public void tearDown()
    {
        for (MadAngelMicroAssistController c : toShutdown)
        {
            c.shutdown();
        }
        toShutdown.clear();
    }

    private MadAngelMicroAssistController newController()
    {
        MadAngelMicroAssistController c = new MadAngelMicroAssistController();
        toShutdown.add(c);
        return c;
    }

    private static Client mockAliveClient()
    {
        Client client = mock(Client.class);
        Player player = mock(Player.class);
        when(player.isDead()).thenReturn(false);
        when(client.getLocalPlayer()).thenReturn(player);
        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
        when(client.isClientThread()).thenReturn(true);
        when(client.getBoostedSkillLevel(Skill.HITPOINTS)).thenReturn(99);
        when(client.getRealSkillLevel(Skill.HITPOINTS)).thenReturn(99);
        when(client.getBoostedSkillLevel(Skill.PRAYER)).thenReturn(70);
        when(client.getRealSkillLevel(Skill.PRAYER)).thenReturn(70);
        when(client.getBoostedSkillLevel(Skill.MAGIC)).thenReturn(85);
        when(client.getRealSkillLevel(Skill.MAGIC)).thenReturn(85);
        when(client.getCanvasWidth()).thenReturn(800);
        when(client.getCanvasHeight()).thenReturn(600);
        return client;
    }

    private static ClientThread immediateClientThread()
    {
        ClientThread ct = mock(ClientThread.class);
        return ct;
    }

    private static MadAngelConfig configWithProfile(HelperHumanizationProfile profile)
    {
        return new MadAngelConfig()
        {
            @Override
            public HelperHumanizationProfile humanizationProfile()
            {
                return profile;
            }
        };
    }

    @Test
    public void testHumanizationOffParityVsBalancedUrgentSmiteParryAndReset()
    {
        // OFF profile routes immediately through prayerDebouncer
        MadAngelMicroAssistController offCtrl = newController();
        List<Rs2PrayerEnum> debouncerToggles = new ArrayList<>();
        offCtrl.getPrayerDebouncer().setToggleActionForTest(debouncerToggles::add);
        offCtrl.getPrayerDebouncer().setClockForTest(() -> 10_000L);

        Client client = mockAliveClient();
        ClientThread ct = immediateClientThread();
        MadAngelConfig offCfg = configWithProfile(HelperHumanizationProfile.OFF);

        offCtrl.handleOverheadPrayer(client, ct, offCfg, OverheadDecision.PROTECT_MAGIC_PARRY_NOW, 10, () -> true);
        assertEquals(Collections.singletonList(Rs2PrayerEnum.PROTECT_MAGIC), debouncerToggles);

        when(client.isPrayerActive(Prayer.PROTECT_FROM_MAGIC)).thenReturn(true);
        offCtrl.handleOverheadPrayer(client, ct, offCfg, OverheadDecision.RESET_MAGIC_OFF_FOR_NEXT_PARRY, 11, () -> true);
        assertEquals(Arrays.asList(Rs2PrayerEnum.PROTECT_MAGIC, Rs2PrayerEnum.PROTECT_MELEE), debouncerToggles);

        // BALANCED profile in synchronous test mode routes through dispatcher quickMenuInvoker
        MadAngelMicroAssistController balCtrl = newController();
        balCtrl.setSynchronousTestModeForTest(true);
        balCtrl.getDispatcher().setPausedSupplierForTest(() -> false);
        List<NewMenuEntry> dispatched = new ArrayList<>();
        balCtrl.getDispatcher().setQuickMenuInvokerForTest((entry, rect) -> dispatched.add(entry));

        Client balClient = mockAliveClient();
        MadAngelConfig balCfg = configWithProfile(HelperHumanizationProfile.BALANCED);

        balCtrl.handleOverheadPrayer(balClient, ct, balCfg, OverheadDecision.PROTECT_MAGIC_PARRY_NOW, 10, () -> true);
        assertEquals(1, dispatched.size());
        assertEquals(MenuAction.CC_OP, dispatched.get(0).getType());
        assertEquals(Rs2PrayerEnum.PROTECT_MAGIC.getIndex(), dispatched.get(0).getParam1());

        when(balClient.isPrayerActive(Prayer.PROTECT_FROM_MAGIC)).thenReturn(true);
        balCtrl.handleOverheadPrayer(balClient, ct, balCfg, OverheadDecision.RESET_MAGIC_OFF_FOR_NEXT_PARRY, 11, () -> true);
        assertEquals(2, dispatched.size());
        assertEquals(MenuAction.CC_OP, dispatched.get(1).getType());
        assertEquals(Rs2PrayerEnum.PROTECT_MELEE.getIndex(), dispatched.get(1).getParam1());
    }

    @Test
    public void testResolveSpecEnergyCostAllWeaponsAndFallback()
    {
        assertEquals(300, MadAngelMicroAssistController.resolveSpecEnergyCost(MadAngelIds.ITEM_ARKAN_BLADE, "Arkan blade", 50));
        assertEquals(250, MadAngelMicroAssistController.resolveSpecEnergyCost(MadAngelIds.ITEM_DRAGON_MACE, "Dragon mace", 50));
        assertEquals(300, MadAngelMicroAssistController.resolveSpecEnergyCost(ItemID.BONE_CLAWS, "Burning claws", 50));
        assertEquals(300, MadAngelMicroAssistController.resolveSpecEnergyCost(MadAngelIds.ITEM_CRYSTAL_HALBERD, "Crystal halberd", 50));
        assertEquals(500, MadAngelMicroAssistController.resolveSpecEnergyCost(MadAngelIds.ITEM_CRIMSON_KISTEN, "Crimson kisten", 30));
        assertEquals(500, MadAngelMicroAssistController.resolveSpecEnergyCost(MadAngelIds.ITEM_VOIDWAKER, "Voidwaker", 30));
        assertEquals(500, MadAngelMicroAssistController.resolveSpecEnergyCost(MadAngelIds.ITEM_DRAGON_CLAWS, "Dragon claws", 30));
        assertEquals(500, MadAngelMicroAssistController.resolveSpecEnergyCost(MadAngelIds.ITEM_ELDER_MAUL, "Elder maul", 30));
        assertEquals(500, MadAngelMicroAssistController.resolveSpecEnergyCost(MadAngelIds.ITEM_BGS, "Bandos godsword", 30));
        assertEquals(500, MadAngelMicroAssistController.resolveSpecEnergyCost(MadAngelIds.ITEM_SGS, "Saradomin godsword", 30));
        assertEquals(500, MadAngelMicroAssistController.resolveSpecEnergyCost(MadAngelIds.ITEM_DRAGON_WARHAMMER, "Dragon warhammer", 30));
        assertEquals(1000, MadAngelMicroAssistController.resolveSpecEnergyCost(ItemID.ANCIENT_GOBLIN_MACE, "Ancient mace", 30));

        // Unknown weapon falls back to clamped defaultPercent * 10
        assertEquals(400, MadAngelMicroAssistController.resolveSpecEnergyCost(-1, "Bronze sword", 40));
        assertEquals(100, MadAngelMicroAssistController.resolveSpecEnergyCost(-1, "Bronze sword", 5));
        assertEquals(1000, MadAngelMicroAssistController.resolveSpecEnergyCost(-1, "Bronze sword", 150));
    }

    @Test
    public void testHandleAutoSpecOrbGatingAndWeaponStillWornCheck()
    {
        MadAngelMicroAssistController ctrl = newController();
        ctrl.setSynchronousTestModeForTest(true);
        ctrl.getDispatcher().setPausedSupplierForTest(() -> false);
        List<NewMenuEntry> dispatched = new ArrayList<>();
        ctrl.getDispatcher().setQuickMenuInvokerForTest((entry, rect) -> dispatched.add(entry));

        Client client = mockAliveClient();
        ClientThread ct = immediateClientThread();
        MadAngelConfig cfg = configWithProfile(HelperHumanizationProfile.BALANCED);
        List<HelperGearSwitcher.WornItemSnapshot> arkanWorn = Collections.singletonList(
                new HelperGearSwitcher.WornItemSnapshot(EquipmentInventorySlot.WEAPON.getSlotIdx(), MadAngelIds.ITEM_ARKAN_BLADE, "Arkan blade")
        );

        // Gated off when not punish role
        ctrl.handleAutoSpecOrb(client, ct, cfg, arkanWorn, 500, 0, 10, false, false, () -> true);
        assertTrue(dispatched.isEmpty());

        // Gated off when spec already active (SA_ATTACK != 0)
        ctrl.handleAutoSpecOrb(client, ct, cfg, arkanWorn, 500, 1, 10, false, true, () -> true);
        assertTrue(dispatched.isEmpty());

        // Gated off when insufficient SA_ENERGY (< 300 for Arkan blade)
        ctrl.handleAutoSpecOrb(client, ct, cfg, arkanWorn, 290, 0, 10, false, true, () -> true);
        assertTrue(dispatched.isEmpty());

        // Live worn container has a different weapon -> aborted by recheck guard
        when(client.getVarpValue(MadAngelIds.VARP_SA_ATTACK)).thenReturn(0);
        when(client.getVarpValue(MadAngelIds.VARP_SA_ENERGY)).thenReturn(500);
        ItemContainer wornContainer = mock(ItemContainer.class);
        Item[] wrongItems = new Item[14];
        wrongItems[EquipmentInventorySlot.WEAPON.getSlotIdx()] = new Item(MadAngelIds.ITEM_ZOMBIE_AXE, 1);
        when(wornContainer.getItems()).thenReturn(wrongItems);
        when(client.getItemContainer(InventoryID.WORN)).thenReturn(wornContainer);

        ctrl.handleAutoSpecOrb(client, ct, cfg, arkanWorn, 500, 0, 10, false, true, () -> true);
        assertTrue(dispatched.isEmpty());

        // Live worn container still has Arkan blade -> fires (after debounce window at tick 12)
        Item[] arkanItems = new Item[14];
        arkanItems[EquipmentInventorySlot.WEAPON.getSlotIdx()] = new Item(MadAngelIds.ITEM_ARKAN_BLADE, 1);
        when(wornContainer.getItems()).thenReturn(arkanItems);

        ctrl.handleAutoSpecOrb(client, ct, cfg, arkanWorn, 500, 0, 12, false, true, () -> true);
        assertEquals(1, dispatched.size());
        assertEquals(MenuAction.CC_OP, dispatched.get(0).getType());
        assertEquals("Use", dispatched.get(0).getOption());
    }

    @Test
    public void testIsDeathChargeReadyRequiresArceuusMagic80RunesAndIdleVarbits()
    {
        Client client = mockAliveClient();
        MadAngelConfig cfg = new MadAngelConfig() {};

        when(client.getVarbitValue(MadAngelIds.VARBIT_SPELLBOOK)).thenReturn(Rs2Spellbook.ARCEUUS.getValue());
        when(client.getVarbitValue(MadAngelIds.VARBIT_DEATH_CHARGE_ACTIVE)).thenReturn(0);
        when(client.getVarbitValue(MadAngelIds.VARBIT_DEATH_CHARGE_COOLDOWN)).thenReturn(0);
        when(client.getBoostedSkillLevel(Skill.MAGIC)).thenReturn(80);

        ItemContainer inv = mock(ItemContainer.class);
        when(inv.getItems()).thenReturn(new Item[]{
                new Item(Runes.BLOOD.getItemId(), 1),
                new Item(Runes.DEATH.getItemId(), 1),
                new Item(Runes.SOUL.getItemId(), 1)
        });
        when(client.getItemContainer(InventoryID.INV)).thenReturn(inv);

        assertTrue(MadAngelMicroAssistController.isDeathChargeReady(client, cfg, 25.0));

        // Magic 79 must return false
        when(client.getBoostedSkillLevel(Skill.MAGIC)).thenReturn(79);
        assertFalse(MadAngelMicroAssistController.isDeathChargeReady(client, cfg, 25.0));
        when(client.getBoostedSkillLevel(Skill.MAGIC)).thenReturn(80);

        // Wrong spellbook
        when(client.getVarbitValue(MadAngelIds.VARBIT_SPELLBOOK)).thenReturn(Rs2Spellbook.MODERN.getValue());
        assertFalse(MadAngelMicroAssistController.isDeathChargeReady(client, cfg, 25.0));
        when(client.getVarbitValue(MadAngelIds.VARBIT_SPELLBOOK)).thenReturn(Rs2Spellbook.ARCEUUS.getValue());

        // Active / cooldown varbit non-zero
        when(client.getVarbitValue(MadAngelIds.VARBIT_DEATH_CHARGE_ACTIVE)).thenReturn(1);
        assertFalse(MadAngelMicroAssistController.isDeathChargeReady(client, cfg, 25.0));
        when(client.getVarbitValue(MadAngelIds.VARBIT_DEATH_CHARGE_ACTIVE)).thenReturn(0);

        when(client.getVarbitValue(MadAngelIds.VARBIT_DEATH_CHARGE_COOLDOWN)).thenReturn(1);
        assertFalse(MadAngelMicroAssistController.isDeathChargeReady(client, cfg, 25.0));
        when(client.getVarbitValue(MadAngelIds.VARBIT_DEATH_CHARGE_COOLDOWN)).thenReturn(0);

        // Boss HP above threshold
        assertFalse(MadAngelMicroAssistController.isDeathChargeReady(client, cfg, 26.0));

        // Missing Soul rune
        when(inv.getItems()).thenReturn(new Item[]{
                new Item(Runes.BLOOD.getItemId(), 1),
                new Item(Runes.DEATH.getItemId(), 1)
        });
        assertFalse(MadAngelMicroAssistController.isDeathChargeReady(client, cfg, 25.0));
    }

    @Test
    public void testHandleAutoThrallRuneRequirementsForGreaterSuperiorAndLesser()
    {
        List<HelperGearSwitcher.InventoryItemSnapshot> invWithBook = Collections.singletonList(
                new HelperGearSwitcher.InventoryItemSnapshot(0, MadAngelIds.ITEM_BOOK_OF_THE_DEAD, "Book of the dead", false, null, null)
        );
        MadAngelConfig offCfg = configWithProfile(HelperHumanizationProfile.OFF);
        ClientThread ct = immediateClientThread();

        // Greater (Cosmic/Blood/Fire, Magic >= 76, Prayer >= 6)
        assertThrallCast(offCfg, ct, invWithBook, 76, 6, new Item[]{
                new Item(Runes.COSMIC.getItemId(), 1),
                new Item(Runes.BLOOD.getItemId(), 5),
                new Item(Runes.FIRE.getItemId(), 10)
        }, InterfaceID.MagicSpellbook.RESURRECT_GREATER_GHOST, "Resurrect Greater Ghost");

        // Superior (Cosmic/Death/Earth, Magic >= 57, Prayer >= 4)
        assertThrallCast(offCfg, ct, invWithBook, 76, 6, new Item[]{
                new Item(Runes.COSMIC.getItemId(), 1),
                new Item(Runes.DEATH.getItemId(), 5),
                new Item(Runes.EARTH.getItemId(), 10)
        }, InterfaceID.MagicSpellbook.RESURRECT_SUPERIOR_GHOST, "Resurrect Superior Ghost");

        // Lesser (Cosmic/Mind/Air, Magic >= 38, Prayer >= 2)
        assertThrallCast(offCfg, ct, invWithBook, 76, 6, new Item[]{
                new Item(Runes.COSMIC.getItemId(), 1),
                new Item(Runes.MIND.getItemId(), 5),
                new Item(Runes.AIR.getItemId(), 10)
        }, InterfaceID.MagicSpellbook.RESURRECT_LESSER_GHOST, "Resurrect Lesser Ghost");

        // Insufficient runes -> no cast
        MadAngelMicroAssistController ctrl = newController();
        List<NewMenuEntry> calls = new ArrayList<>();
        ctrl.getClientInvoker().setInvokeActionForTest((e, r) -> calls.add(e));
        Client client = mockAliveClient();
        when(client.getVarbitValue(MadAngelIds.VARBIT_SPELLBOOK)).thenReturn(Rs2Spellbook.ARCEUUS.getValue());
        when(client.getVarbitValue(MadAngelIds.VARBIT_RESURRECTION_ACTIVE)).thenReturn(0);
        when(client.getVarbitValue(MadAngelIds.VARBIT_RESURRECTION_COOLDOWN)).thenReturn(0);
        ItemContainer inv = mock(ItemContainer.class);
        when(inv.getItems()).thenReturn(new Item[]{new Item(Runes.COSMIC.getItemId(), 1)});
        when(client.getItemContainer(InventoryID.INV)).thenReturn(inv);
        ctrl.handleAutoThrall(client, ct, offCfg, invWithBook, Collections.emptyList(), 10, false, () -> true);
        assertTrue(calls.isEmpty());
    }

    private void assertThrallCast(
            MadAngelConfig cfg,
            ClientThread ct,
            List<HelperGearSwitcher.InventoryItemSnapshot> invSnap,
            int magicLvl,
            int prayerLvl,
            Item[] runes,
            int expectedComponentId,
            String expectedSpellName)
    {
        MadAngelMicroAssistController ctrl = newController();
        List<NewMenuEntry> calls = new ArrayList<>();
        ctrl.getClientInvoker().setInvokeActionForTest((e, r) -> calls.add(e));

        Client client = mockAliveClient();
        when(client.getBoostedSkillLevel(Skill.MAGIC)).thenReturn(magicLvl);
        when(client.getBoostedSkillLevel(Skill.PRAYER)).thenReturn(prayerLvl);
        when(client.getVarbitValue(MadAngelIds.VARBIT_SPELLBOOK)).thenReturn(Rs2Spellbook.ARCEUUS.getValue());
        when(client.getVarbitValue(MadAngelIds.VARBIT_RESURRECTION_ACTIVE)).thenReturn(0);
        when(client.getVarbitValue(MadAngelIds.VARBIT_RESURRECTION_COOLDOWN)).thenReturn(0);

        ItemContainer inv = mock(ItemContainer.class);
        when(inv.getItems()).thenReturn(runes);
        when(client.getItemContainer(InventoryID.INV)).thenReturn(inv);

        ctrl.handleAutoThrall(client, ct, cfg, invSnap, Collections.emptyList(), 10, false, () -> true);
        assertEquals(1, calls.size());
        assertEquals(MenuAction.CC_OP, calls.get(0).getType());
        assertEquals(expectedComponentId, calls.get(0).getParam1());
        assertTrue(calls.get(0).getTarget().contains(expectedSpellName));
    }

    @Test
    public void testApplyMenuSwapsShiftWalkWakePewAndGuards()
    {
        MadAngelMicroAssistController ctrl = newController();
        MadAngelConfig cfg = new MadAngelConfig() {};

        // 1. Shift-click Walk here over Mad Angel
        Client client = mock(Client.class);
        Menu menu = mock(Menu.class);
        when(client.getMenu()).thenReturn(menu);
        when(client.isKeyPressed(KeyCode.KC_SHIFT)).thenReturn(true);

        MenuEntry walk = mockEntry("Walk here", "", MenuAction.WALK, 0);
        MenuEntry attack = mockEntry("Attack", "<col=ffff00>Mad Angel</col>", MenuAction.NPC_SECOND_OPTION, 123);
        MenuEntry[] shiftEntries = new MenuEntry[]{walk, attack};
        when(menu.getMenuEntries()).thenReturn(shiftEntries);

        ctrl.applyMenuSwaps(client, cfg);
        assertSame(walk, shiftEntries[shiftEntries.length - 1]);
        verify(menu).setMenuEntries(shiftEntries);

        // 2. Guards: isMenuOpen() and isWidgetSelected() block swaps
        when(client.isMenuOpen()).thenReturn(true);
        Menu menuBlocked = mock(Menu.class);
        when(client.getMenu()).thenReturn(menuBlocked);
        ctrl.applyMenuSwaps(client, cfg);
        verify(menuBlocked, never()).setMenuEntries(org.mockito.ArgumentMatchers.any());

        when(client.isMenuOpen()).thenReturn(false);
        when(client.isWidgetSelected()).thenReturn(true);
        ctrl.applyMenuSwaps(client, cfg);
        verify(menuBlocked, never()).setMenuEntries(org.mockito.ArgumentMatchers.any());

        // 3. Left-click Wake (NPC option only)
        when(client.isWidgetSelected()).thenReturn(false);
        when(client.isKeyPressed(KeyCode.KC_SHIFT)).thenReturn(false);
        Menu wakeMenu = mock(Menu.class);
        when(client.getMenu()).thenReturn(wakeMenu);
        MenuEntry wakeNpc = mockEntry("Wake", "<col=ffff00>Mad Angel</col>", MenuAction.NPC_FIRST_OPTION, MadAngelIds.NPC_MAD_ANGEL_INITIAL);
        MenuEntry examine = mockEntry("Examine", "<col=ffff00>Mad Angel</col>", MenuAction.EXAMINE_NPC, MadAngelIds.NPC_MAD_ANGEL_INITIAL);
        MenuEntry[] wakeEntries = new MenuEntry[]{wakeNpc, examine};
        when(wakeMenu.getMenuEntries()).thenReturn(wakeEntries);

        ctrl.applyMenuSwaps(client, cfg);
        assertSame(wakeNpc, wakeEntries[wakeEntries.length - 1]);
        verify(wakeMenu).setMenuEntries(wakeEntries);

        // Non-NPC "Wake" is NOT swapped
        Menu badWakeMenu = mock(Menu.class);
        when(client.getMenu()).thenReturn(badWakeMenu);
        MenuEntry wakeObj = mockEntry("Wake", "<col=ffff00>Mad Angel</col>", MenuAction.GAME_OBJECT_FIRST_OPTION, 1);
        MenuEntry[] badWakeEntries = new MenuEntry[]{wakeObj, examine};
        when(badWakeMenu.getMenuEntries()).thenReturn(badWakeEntries);
        ctrl.applyMenuSwaps(client, cfg);
        verify(badWakeMenu, never()).setMenuEntries(org.mockito.ArgumentMatchers.any());

        // 4. Left-click Climb / Climb-over on broken pew GameObject IDs only
        Menu pewMenu = mock(Menu.class);
        when(client.getMenu()).thenReturn(pewMenu);
        MenuEntry climbPew = mockEntry("Climb-over", "<col=ffff>Broken pew</col>", MenuAction.GAME_OBJECT_FIRST_OPTION, MadAngelIds.OBJ_PEW_BROKEN_CLIMB);
        MenuEntry pewExamine = mockEntry("Examine", "<col=ffff>Broken pew</col>", MenuAction.EXAMINE_OBJECT, MadAngelIds.OBJ_PEW_BROKEN_CLIMB);
        MenuEntry[] pewEntries = new MenuEntry[]{climbPew, pewExamine};
        when(pewMenu.getMenuEntries()).thenReturn(pewEntries);

        ctrl.applyMenuSwaps(client, cfg);
        assertSame(climbPew, pewEntries[pewEntries.length - 1]);
        verify(pewMenu).setMenuEntries(pewEntries);

        // Non-broken-pew object ID is NOT swapped
        Menu otherObjMenu = mock(Menu.class);
        when(client.getMenu()).thenReturn(otherObjMenu);
        MenuEntry otherClimb = mockEntry("Climb", "<col=ffff>Ladder</col>", MenuAction.GAME_OBJECT_FIRST_OPTION, 999999);
        MenuEntry[] otherEntries = new MenuEntry[]{otherClimb, pewExamine};
        when(otherObjMenu.getMenuEntries()).thenReturn(otherEntries);
        ctrl.applyMenuSwaps(client, cfg);
        verify(otherObjMenu, never()).setMenuEntries(org.mockito.ArgumentMatchers.any());
    }

    @Test
    public void testBuildManualWeaponHighlightsClassifiesMainAndSpec()
    {
        MadAngelConfig cfg = new MadAngelConfig() {};
        List<HelperGearSwitcher.InventoryItemSnapshot> inv = Arrays.asList(
                new HelperGearSwitcher.InventoryItemSnapshot(0, MadAngelIds.ITEM_ZOMBIE_AXE, "Zombie axe", false, null, null),
                new HelperGearSwitcher.InventoryItemSnapshot(1, MadAngelIds.ITEM_ARKAN_BLADE, "Arkan blade", false, null, null),
                new HelperGearSwitcher.InventoryItemSnapshot(2, MadAngelIds.ITEM_ARKAN_BLADE + 1, "Arkan blade", true, null, null),
                new HelperGearSwitcher.InventoryItemSnapshot(3, ItemID.SHARK, "Shark", false, null, null)
        );

        Map<Integer, HelperGearSwitcher.WeaponStyleHighlight> highlights =
                MadAngelMicroAssistController.buildManualWeaponHighlights(cfg, inv);

        assertEquals(2, highlights.size());
        assertEquals(HelperGearSwitcher.WeaponStyleHighlight.MELEE, highlights.get(0));
        assertEquals(HelperGearSwitcher.WeaponStyleHighlight.MELEE_SPEC, highlights.get(1));
        assertFalse(highlights.containsKey(2)); // noted item skipped
        assertFalse(highlights.containsKey(3)); // food skipped
    }

    private static MenuEntry mockEntry(String option, String target, MenuAction type, int identifier)
    {
        MenuEntry entry = mock(MenuEntry.class);
        when(entry.getOption()).thenReturn(option);
        when(entry.getTarget()).thenReturn(target);
        when(entry.getType()).thenReturn(type);
        when(entry.getIdentifier()).thenReturn(identifier);
        return entry;
    }
}
