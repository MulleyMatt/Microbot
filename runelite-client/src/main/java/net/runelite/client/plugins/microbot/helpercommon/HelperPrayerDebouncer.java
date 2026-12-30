package net.runelite.client.plugins.microbot.helpercommon;

import net.runelite.api.Client;
import net.runelite.api.Prayer;
import net.runelite.api.Skill;
import net.runelite.client.plugins.microbot.util.prayer.Rs2Prayer;
import net.runelite.client.plugins.microbot.util.prayer.Rs2PrayerEnum;

import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.LongSupplier;

/**
 * Shared client-thread prayer toggle debouncer and player-alive guard for helper plugins.
 * Prevents duplicate same-tick or sub-tick toggles from flooding VirtualMouse / Microbot.targetMenu
 * across rapid RuneLite callbacks (onAnimationChanged, onProjectileMoved, onGameTick).
 */
public final class HelperPrayerDebouncer
{
    public static final long DEFAULT_SAME_PRAYER_COOLDOWN_MS = 650L;

    private static final Rs2PrayerEnum[] OVERHEAD_PRAYER_ENUMS = {
            Rs2PrayerEnum.PROTECT_MELEE,
            Rs2PrayerEnum.PROTECT_MAGIC,
            Rs2PrayerEnum.PROTECT_RANGE,
            Rs2PrayerEnum.SMITE,
            Rs2PrayerEnum.REDEMPTION,
            Rs2PrayerEnum.RETRIBUTION
    };

    private static final Map<Integer, Prayer> VARBIT_TO_PRAYER;

    static
    {
        Map<Integer, Prayer> map = new HashMap<>();
        for (Prayer p : Prayer.values())
        {
            map.put(p.getVarbit(), p);
        }
        VARBIT_TO_PRAYER = Collections.unmodifiableMap(map);
    }

    private final long samePrayerCooldownMs;
    private final Map<Rs2PrayerEnum, Integer> lastToggleTick = new EnumMap<>(Rs2PrayerEnum.class);
    private final Map<Rs2PrayerEnum, Long> lastToggleMillis = new EnumMap<>(Rs2PrayerEnum.class);
    private final Map<Rs2PrayerEnum, Boolean> lastToggleTargetState = new EnumMap<>(Rs2PrayerEnum.class);

    private Consumer<Rs2PrayerEnum> toggleAction = Rs2Prayer::toggle;
    private LongSupplier clockMillis = System::currentTimeMillis;

    public HelperPrayerDebouncer()
    {
        this(DEFAULT_SAME_PRAYER_COOLDOWN_MS);
    }

    public HelperPrayerDebouncer(long samePrayerCooldownMs)
    {
        this.samePrayerCooldownMs = Math.max(0L, samePrayerCooldownMs);
    }

    public void setToggleActionForTest(Consumer<Rs2PrayerEnum> toggleAction)
    {
        if (toggleAction != null)
        {
            this.toggleAction = toggleAction;
        }
    }

    public void setClockForTest(LongSupplier clockMillis)
    {
        if (clockMillis != null)
        {
            this.clockMillis = clockMillis;
        }
    }

    public void reset()
    {
        lastToggleTick.clear();
        lastToggleMillis.clear();
        lastToggleTargetState.clear();
    }

    public void clearPrayer(Rs2PrayerEnum prayer)
    {
        if (prayer == null)
        {
            return;
        }
        lastToggleTick.remove(prayer);
        lastToggleMillis.remove(prayer);
        lastToggleTargetState.remove(prayer);
    }

    public static int resolveTick(Client client, int fallbackTick)
    {
        if (client != null && client.getTickCount() > 0)
        {
            return client.getTickCount();
        }
        return fallbackTick;
    }

    public static boolean isPlayerAlive(Client client)
    {
        return client != null
                && client.getLocalPlayer() != null
                && !client.getLocalPlayer().isDead()
                && client.getBoostedSkillLevel(Skill.HITPOINTS) > 0;
    }

    public static boolean isPrayerActive(Client client, Prayer rlPrayer, Rs2PrayerEnum rs2Prayer)
    {
        if (client == null || rs2Prayer == null)
        {
            return false;
        }
        return (rlPrayer != null && client.isPrayerActive(rlPrayer))
                || client.getVarbitValue(rs2Prayer.getVarbit()) == 1;
    }

    public static boolean isPrayerActive(Client client, Rs2PrayerEnum rs2Prayer)
    {
        if (rs2Prayer == null)
        {
            return false;
        }
        return isPrayerActive(client, VARBIT_TO_PRAYER.get(rs2Prayer.getVarbit()), rs2Prayer);
    }

    /**
     * Toggles {@code prayer} toward {@code desiredActive} only when {@code currentlyActive != desiredActive}
     * and the same prayer has not already been toggled toward {@code desiredActive} on this tick or within
     * {@code samePrayerCooldownMs}.
     */
    public boolean tryToggle(Rs2PrayerEnum prayer, boolean desiredActive, boolean currentlyActive, int currentTick)
    {
        if (prayer == null || currentlyActive == desiredActive)
        {
            return false;
        }

        long nowMs = clockMillis.getAsLong();
        Boolean prevDesired = lastToggleTargetState.get(prayer);
        Integer prevTick = lastToggleTick.get(prayer);
        Long prevMs = lastToggleMillis.get(prayer);

        if (prevDesired != null && prevDesired == desiredActive)
        {
            if (prevTick != null && currentTick <= prevTick)
            {
                return false;
            }
            if (prevMs != null && (nowMs - prevMs) < samePrayerCooldownMs)
            {
                return false;
            }
        }

        toggleAction.accept(prayer);
        lastToggleTick.put(prayer, currentTick);
        lastToggleMillis.put(prayer, nowMs);
        lastToggleTargetState.put(prayer, desiredActive);
        return true;
    }

    /**
     * Disables all currently active overhead prayers once per debounce window while leaving
     * offensive prayers untouched.
     */
    public int disableActiveOverheadPrayers(Client client, int currentTick)
    {
        if (client == null)
        {
            return 0;
        }
        int toggled = 0;
        for (Rs2PrayerEnum prayer : OVERHEAD_PRAYER_ENUMS)
        {
            if (isPrayerActive(client, prayer) && tryToggle(prayer, false, true, currentTick))
            {
                toggled++;
            }
        }
        return toggled;
    }

    /**
     * Disables all currently active prayers once per debounce window.
     */
    public int disableActivePrayers(Client client, int currentTick)
    {
        if (client == null)
        {
            return 0;
        }
        int toggled = 0;
        for (Rs2PrayerEnum prayer : Rs2PrayerEnum.values())
        {
            if (isPrayerActive(client, prayer) && tryToggle(prayer, false, true, currentTick))
            {
                toggled++;
            }
        }
        return toggled;
    }
}
