package net.runelite.client.plugins.microbot.helpercommon;

import net.runelite.api.Client;
import net.runelite.api.Player;
import net.runelite.api.Prayer;
import net.runelite.api.Skill;
import net.runelite.client.plugins.microbot.util.prayer.Rs2PrayerEnum;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class HelperPrayerDebouncerTest
{
    @Test
    public void testSameTickAndSubCooldownDuplicateEnableSuppressed()
    {
        HelperPrayerDebouncer debouncer = new HelperPrayerDebouncer();
        List<Rs2PrayerEnum> toggles = new ArrayList<>();
        AtomicLong nowMs = new AtomicLong(10_000L);
        debouncer.setToggleActionForTest(toggles::add);
        debouncer.setClockForTest(nowMs::get);

        // First enable at tick 100 succeeds
        assertTrue(debouncer.tryToggle(Rs2PrayerEnum.PROTECT_RANGE, true, false, 100));
        assertEquals(Collections.singletonList(Rs2PrayerEnum.PROTECT_RANGE), toggles);

        // Same tick (e.g. onAnimationChanged -> onProjectileMoved) is suppressed even if server hasn't flipped active yet
        nowMs.addAndGet(20L);
        assertFalse(debouncer.tryToggle(Rs2PrayerEnum.PROTECT_RANGE, true, false, 100));
        assertEquals(1, toggles.size());

        // Next tick (101) only 2ms later (e.g. onGameTick immediately after late packet) is still < 650ms -> suppressed
        nowMs.addAndGet(2L);
        assertFalse(debouncer.tryToggle(Rs2PrayerEnum.PROTECT_RANGE, true, false, 101));
        assertEquals(1, toggles.size());

        // Even if >= 650ms passes on the SAME tick (100), tick <= prevTick -> suppressed
        nowMs.addAndGet(700L);
        assertFalse(debouncer.tryToggle(Rs2PrayerEnum.PROTECT_RANGE, true, false, 100));
        assertEquals(1, toggles.size());

        // Once BOTH tick > prevTick AND >= 650ms elapsed, retry is allowed if still inactive
        assertTrue(debouncer.tryToggle(Rs2PrayerEnum.PROTECT_RANGE, true, false, 101));
        assertEquals(2, toggles.size());

        // No-op when currentlyActive already equals desiredActive
        assertFalse(debouncer.tryToggle(Rs2PrayerEnum.PROTECT_RANGE, true, true, 103));
        assertEquals(2, toggles.size());
    }

    @Test
    public void testSwitchToDifferentPrayerAndDirectionChangeAreImmediate()
    {
        HelperPrayerDebouncer debouncer = new HelperPrayerDebouncer();
        List<Rs2PrayerEnum> toggles = new ArrayList<>();
        AtomicLong nowMs = new AtomicLong(5_000L);
        debouncer.setToggleActionForTest(toggles::add);
        debouncer.setClockForTest(nowMs::get);

        // Enable PROTECT_RANGE at tick 50
        assertTrue(debouncer.tryToggle(Rs2PrayerEnum.PROTECT_RANGE, true, false, 50));

        // Immediate switch to PROTECT_MELEE on same tick with 0ms elapsed succeeds
        assertTrue(debouncer.tryToggle(Rs2PrayerEnum.PROTECT_MELEE, true, false, 50));
        assertEquals(2, toggles.size());
        assertEquals(Rs2PrayerEnum.PROTECT_MELEE, toggles.get(1));

        // Direction change (true -> false) on PROTECT_MELEE succeeds immediately
        assertTrue(debouncer.tryToggle(Rs2PrayerEnum.PROTECT_MELEE, false, true, 50));
        assertEquals(3, toggles.size());

        // Duplicate disable in same window is suppressed
        assertFalse(debouncer.tryToggle(Rs2PrayerEnum.PROTECT_MELEE, false, true, 50));
        assertEquals(3, toggles.size());

        // Reset clears cooldown history
        debouncer.reset();
        assertTrue(debouncer.tryToggle(Rs2PrayerEnum.PROTECT_MELEE, false, true, 50));
        assertEquals(4, toggles.size());
    }

    @Test
    public void testIsPlayerAliveAndDisableActivePrayers()
    {
        assertFalse(HelperPrayerDebouncer.isPlayerAlive(null));

        Client client = mock(Client.class);
        assertFalse(HelperPrayerDebouncer.isPlayerAlive(client));

        Player player = mock(Player.class);
        when(client.getLocalPlayer()).thenReturn(player);
        when(player.isDead()).thenReturn(false);
        when(client.getBoostedSkillLevel(Skill.HITPOINTS)).thenReturn(0);
        assertFalse(HelperPrayerDebouncer.isPlayerAlive(client));

        when(client.getBoostedSkillLevel(Skill.HITPOINTS)).thenReturn(45);
        when(player.isDead()).thenReturn(true);
        assertFalse(HelperPrayerDebouncer.isPlayerAlive(client));

        when(player.isDead()).thenReturn(false);
        assertTrue(HelperPrayerDebouncer.isPlayerAlive(client));

        when(client.isPrayerActive(Prayer.PROTECT_FROM_MISSILES)).thenReturn(true);
        when(client.getVarbitValue(Rs2PrayerEnum.PROTECT_RANGE.getVarbit())).thenReturn(1);
        when(client.isPrayerActive(Prayer.PIETY)).thenReturn(true);
        when(client.getVarbitValue(Rs2PrayerEnum.PIETY.getVarbit())).thenReturn(1);

        HelperPrayerDebouncer debouncer = new HelperPrayerDebouncer();
        List<Rs2PrayerEnum> disabled = new ArrayList<>();
        AtomicLong nowMs = new AtomicLong(1_000L);
        debouncer.setToggleActionForTest(disabled::add);
        debouncer.setClockForTest(nowMs::get);

        assertEquals(2, debouncer.disableActivePrayers(client, 10));
        assertTrue(disabled.contains(Rs2PrayerEnum.PROTECT_RANGE));
        assertTrue(disabled.contains(Rs2PrayerEnum.PIETY));

        // Repeated call on same tick (even before server updates varbits) does not re-toggle
        assertEquals(0, debouncer.disableActivePrayers(client, 10));
        assertEquals(2, disabled.size());

        // Overhead-only disable turns off PROTECT_RANGE without touching PIETY
        debouncer.reset();
        disabled.clear();
        assertEquals(1, debouncer.disableActiveOverheadPrayers(client, 11));
        assertEquals(Collections.singletonList(Rs2PrayerEnum.PROTECT_RANGE), disabled);
    }

    @Test
    public void testClearPrayerResetsOnlyTargetedPrayer()
    {
        HelperPrayerDebouncer debouncer = new HelperPrayerDebouncer(650L);
        List<Rs2PrayerEnum> toggles = new ArrayList<>();
        AtomicLong nowMs = new AtomicLong(2_000L);
        debouncer.setToggleActionForTest(toggles::add);
        debouncer.setClockForTest(nowMs::get);

        assertTrue(debouncer.tryToggle(Rs2PrayerEnum.PROTECT_MAGIC, true, false, 10));
        assertTrue(debouncer.tryToggle(Rs2PrayerEnum.PROTECT_MELEE, true, false, 10));

        // Clear only PROTECT_MAGIC
        debouncer.clearPrayer(null);
        debouncer.clearPrayer(Rs2PrayerEnum.PROTECT_MAGIC);

        nowMs.addAndGet(50L);
        assertTrue(debouncer.tryToggle(Rs2PrayerEnum.PROTECT_MAGIC, true, false, 10));
        assertFalse(debouncer.tryToggle(Rs2PrayerEnum.PROTECT_MELEE, true, false, 10));
    }
}
