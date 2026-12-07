package net.runelite.client.plugins.microbot.vardorvis;

import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Item;
import net.runelite.api.ItemComposition;
import net.runelite.api.ItemContainer;
import net.runelite.api.MenuAction;
import net.runelite.api.NPC;
import net.runelite.api.NPCComposition;
import net.runelite.api.Perspective;
import net.runelite.api.Player;
import net.runelite.api.Point;
import net.runelite.api.Prayer;
import net.runelite.api.WorldView;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.VarClientID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.Keybind;
import net.runelite.client.plugins.microbot.Microbot;
import net.runelite.client.plugins.microbot.ScriptPauseController;
import net.runelite.client.plugins.microbot.globval.enums.InterfaceTab;
import net.runelite.client.plugins.microbot.helpercommon.HelperClientInvoker;
import net.runelite.client.plugins.microbot.helpercommon.HelperPrayerDebouncer;
import net.runelite.client.plugins.microbot.util.antiban.Rs2Antiban;
import net.runelite.client.plugins.microbot.util.antiban.Rs2AntibanSettings;
import net.runelite.client.plugins.microbot.util.antiban.SessionFatigue;
import net.runelite.client.plugins.microbot.util.antiban.enums.ActivityIntensity;
import net.runelite.client.plugins.microbot.util.keyboard.Rs2Keyboard;
import net.runelite.client.plugins.microbot.util.menu.NewMenuEntry;
import net.runelite.client.plugins.microbot.util.misc.Rs2UiHelper;
import net.runelite.client.plugins.microbot.util.prayer.Rs2PrayerEnum;
import net.runelite.client.plugins.microbot.vardorvis.VardorvisConfig.HumanizationProfile;

import java.awt.Polygon;
import java.awt.Rectangle;
import java.awt.Shape;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.LongConsumer;
import java.util.function.Supplier;
import java.util.function.ToIntFunction;

/**
 * Off-client-thread humanized input dispatcher for Vardorvis Full Fight Automation.
 * Executes F-key tab switches, NaturalMouse trajectories, jittered tile clicks,
 * Strangle QTE sweeps, anticipatory hovers, and subtle between-kill camera nudges
 * on a dedicated single-thread executor so the RuneLite client thread never blocks.
 */
public final class VardorvisHumanizedInput
{
    private static final int TAB_SWITCH_SCRIPT_ID = 915;

    private final AtomicLong combatGeneration = new AtomicLong(0L);
    private final AtomicLong escapeGeneration = new AtomicLong(0L);
    private final AtomicLong latestMoveSeq = new AtomicLong(0L);
    private final AtomicLong latestHoverSeq = new AtomicLong(0L);
    private final AtomicInteger pendingUrgentCount = new AtomicInteger(0);
    private final AtomicBoolean sporeSequenceInFlight = new AtomicBoolean(false);
    private final List<ScheduledFuture<?>> combatFutures = new CopyOnWriteArrayList<>();
    private final List<ScheduledFuture<?>> escapeFutures = new CopyOnWriteArrayList<>();

    private volatile ScheduledExecutorService executor;
    private final Object executorLock = new Object();

    private volatile boolean savedIntensityValid;
    private volatile ActivityIntensity savedIntensity;
    private volatile boolean savedDynamicIntensity;

    // Testable seams
    private volatile boolean synchronousTestMode;
    private volatile BiConsumer<NewMenuEntry, Rectangle> menuInvoker = Microbot::doInvoke;
    private volatile Consumer<Point> rawPointClicker = point -> {
        if (point != null)
        {
            Microbot.getMouse().click(point);
        }
    };
    private volatile IntConsumer keyPresser = Rs2Keyboard::keyPress;
    private volatile Runnable shiftHolder = Rs2Keyboard::holdShift;
    private volatile Runnable shiftReleaser = Rs2Keyboard::releaseShift;
    private volatile BiConsumer<Integer, Long> keyHolder = (keyCode, durationMs) -> {
        if (keyCode == null || keyCode <= 0 || durationMs == null || durationMs <= 0L)
        {
            return;
        }
        Rs2Keyboard.keyHold(keyCode);
        try
        {
            long deadline = System.currentTimeMillis() + durationMs;
            while (System.currentTimeMillis() < deadline)
            {
                if (ScriptPauseController.isPaused() || Thread.currentThread().isInterrupted())
                {
                    break;
                }
                long remaining = deadline - System.currentTimeMillis();
                if (remaining <= 0L)
                {
                    break;
                }
                try
                {
                    Thread.sleep(Math.min(25L, remaining));
                }
                catch (InterruptedException e)
                {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }
        finally
        {
            Rs2Keyboard.keyRelease(keyCode);
        }
    };
    private volatile Consumer<Point> hoverMover = point -> {
        if (point != null && Microbot.naturalMouse != null)
        {
            Microbot.naturalMouse.moveTo(point.getX(), point.getY());
        }
    };
    private volatile Runnable offScreenMover = () -> {
        if (Microbot.naturalMouse != null)
        {
            Microbot.naturalMouse.moveOffScreen(100.0);
        }
    };
    private volatile BooleanSupplier pausedSupplier = ScriptPauseController::isPaused;
    private volatile ToIntFunction<Client> tabIndexReader = client ->
            client != null ? client.getVarcIntValue(VarClientID.TOPLEVEL_PANEL) : -1;
    private volatile Supplier<Point> cursorPosSupplier = () -> {
        if (Microbot.getMouse() != null)
        {
            java.awt.Point p = Microbot.getMouse().getMousePosition();
            if (p != null)
            {
                return new Point(p.x, p.y);
            }
        }
        return null;
    };
    private volatile LongConsumer sleeper = millis -> {
        if (millis <= 0L)
        {
            return;
        }
        try
        {
            Thread.sleep(millis);
        }
        catch (InterruptedException e)
        {
            Thread.currentThread().interrupt();
        }
    };

    void setSynchronousTestModeForTest(boolean synchronousTestMode)
    {
        this.synchronousTestMode = synchronousTestMode;
    }

    void setMenuInvokerForTest(BiConsumer<NewMenuEntry, Rectangle> menuInvoker)
    {
        if (menuInvoker != null)
        {
            this.menuInvoker = menuInvoker;
        }
    }

    void setRawPointClickerForTest(Consumer<Point> rawPointClicker)
    {
        if (rawPointClicker != null)
        {
            this.rawPointClicker = rawPointClicker;
        }
    }

    void setKeyPresserForTest(IntConsumer keyPresser)
    {
        if (keyPresser != null)
        {
            this.keyPresser = keyPresser;
        }
    }

    void setHoverMoverForTest(Consumer<Point> hoverMover)
    {
        if (hoverMover != null)
        {
            this.hoverMover = hoverMover;
        }
    }

    void setOffScreenMoverForTest(Runnable offScreenMover)
    {
        if (offScreenMover != null)
        {
            this.offScreenMover = offScreenMover;
        }
    }

    void setKeyHolderForTest(BiConsumer<Integer, Long> keyHolder)
    {
        if (keyHolder != null)
        {
            this.keyHolder = keyHolder;
        }
    }

    void setShiftActionsForTest(Runnable shiftHolder, Runnable shiftReleaser)
    {
        if (shiftHolder != null)
        {
            this.shiftHolder = shiftHolder;
        }
        if (shiftReleaser != null)
        {
            this.shiftReleaser = shiftReleaser;
        }
    }

    void setPausedSupplierForTest(BooleanSupplier pausedSupplier)
    {
        if (pausedSupplier != null)
        {
            this.pausedSupplier = pausedSupplier;
        }
    }

    void setTabIndexReaderForTest(ToIntFunction<Client> tabIndexReader)
    {
        if (tabIndexReader != null)
        {
            this.tabIndexReader = tabIndexReader;
        }
    }

    void setCursorPosSupplierForTest(Supplier<Point> cursorPosSupplier)
    {
        if (cursorPosSupplier != null)
        {
            this.cursorPosSupplier = cursorPosSupplier;
        }
    }

    void setSleeperForTest(LongConsumer sleeper)
    {
        if (sleeper != null)
        {
            this.sleeper = sleeper;
        }
    }

    public boolean isSporeSequenceInFlight()
    {
        return sporeSequenceInFlight.get();
    }

    public boolean hasPendingUrgentWork()
    {
        return pendingUrgentCount.get() > 0 || sporeSequenceInFlight.get();
    }

    public Point getCursorPosition()
    {
        return cursorPosSupplier.get();
    }

    public void ensureCombatMouseSpeed(HumanizationProfile profile)
    {
        if (profile == null || profile == HumanizationProfile.OFF)
        {
            restoreMouseSpeed();
            return;
        }
        if (!SessionFatigue.isActive())
        {
            SessionFatigue.startSession();
        }
        ActivityIntensity current = Rs2Antiban.getActivityIntensity();
        if (!savedIntensityValid && (current == null || current == ActivityIntensity.VERY_LOW || current == ActivityIntensity.LOW))
        {
            savedIntensity = current;
            savedDynamicIntensity = Rs2AntibanSettings.dynamicIntensity;
            savedIntensityValid = true;
            Rs2Antiban.setActivityIntensity(profile == HumanizationProfile.FAST
                    ? ActivityIntensity.EXTREME
                    : ActivityIntensity.HIGH);
        }
    }

    public void restoreMouseSpeed()
    {
        if (savedIntensityValid)
        {
            ActivityIntensity prev = savedIntensity;
            boolean prevDynamic = savedDynamicIntensity;
            savedIntensityValid = false;
            if (prev != null)
            {
                Rs2Antiban.setActivityIntensity(prev);
            }
            Rs2AntibanSettings.dynamicIntensity = prevDynamic;
        }
    }

    public void cancelPending()
    {
        cancelPending(false);
    }

    public void cancelPending(boolean preserveEscapeTeleport)
    {
        combatGeneration.incrementAndGet();
        latestMoveSeq.incrementAndGet();
        latestHoverSeq.incrementAndGet();
        pendingUrgentCount.set(0);
        sporeSequenceInFlight.set(false);
        cancelFutureList(combatFutures);
        if (!preserveEscapeTeleport)
        {
            escapeGeneration.incrementAndGet();
            cancelFutureList(escapeFutures);
        }
        restoreMouseSpeed();
    }

    public void shutdown()
    {
        cancelPending(false);
        synchronized (executorLock)
        {
            if (executor != null)
            {
                executor.shutdownNow();
                executor = null;
            }
        }
    }

    private ScheduledExecutorService getOrCreateExecutor()
    {
        ScheduledExecutorService exec = executor;
        if (exec != null && !exec.isShutdown())
        {
            return exec;
        }
        synchronized (executorLock)
        {
            if (executor == null || executor.isShutdown())
            {
                executor = Executors.newSingleThreadScheduledExecutor(r -> {
                    Thread t = new Thread(r, "vardorvis-humanizer");
                    t.setDaemon(true);
                    return t;
                });
            }
            return executor;
        }
    }

    private static void cancelFutureList(List<ScheduledFuture<?>> list)
    {
        for (ScheduledFuture<?> future : list)
        {
            if (future != null)
            {
                future.cancel(true);
            }
        }
        list.clear();
    }

    private static void pruneCompleted(List<ScheduledFuture<?>> list)
    {
        Iterator<ScheduledFuture<?>> it = list.iterator();
        while (it.hasNext())
        {
            ScheduledFuture<?> f = it.next();
            if (f == null || f.isDone() || f.isCancelled())
            {
                list.remove(f);
            }
        }
    }

    private void scheduleTask(
            int delayMs,
            boolean urgent,
            boolean isEscape,
            BooleanSupplier activeGuard,
            Runnable action)
    {
        final long myGen = isEscape ? escapeGeneration.get() : combatGeneration.get();
        final AtomicLong genCounter = isEscape ? escapeGeneration : combatGeneration;
        final List<ScheduledFuture<?>> list = isEscape ? escapeFutures : combatFutures;

        if (synchronousTestMode)
        {
            if (delayMs > 0)
            {
                sleeper.accept(delayMs);
            }
            if (isStillValid(genCounter, myGen, activeGuard))
            {
                action.run();
            }
            return;
        }

        if (urgent)
        {
            pendingUrgentCount.incrementAndGet();
        }

        Runnable wrapped = () -> {
            try
            {
                if (!isStillValid(genCounter, myGen, activeGuard))
                {
                    return;
                }
                action.run();
            }
            finally
            {
                if (urgent)
                {
                    pendingUrgentCount.updateAndGet(v -> Math.max(0, v - 1));
                }
            }
        };

        pruneCompleted(list);
        ScheduledExecutorService exec = getOrCreateExecutor();
        ScheduledFuture<?> future = exec.schedule(wrapped, Math.max(0, delayMs), TimeUnit.MILLISECONDS);
        list.add(future);
    }

    private boolean isStillValid(AtomicLong genCounter, long expectedGen, BooleanSupplier activeGuard)
    {
        if (genCounter.get() != expectedGen || pausedSupplier.getAsBoolean() || Thread.currentThread().isInterrupted())
        {
            return false;
        }
        return activeGuard == null || activeGuard.getAsBoolean();
    }

    private <T> T runOnClientThread(Client client, ClientThread clientThread, Supplier<T> supplier)
    {
        if (supplier == null)
        {
            return null;
        }
        if (synchronousTestMode || clientThread == null || (client != null && client.isClientThread()))
        {
            return supplier.get();
        }
        return clientThread.runOnClientThreadOptional(supplier::get).orElse(null);
    }

    // =========================================================================
    // Technique 1: Real F-Key Tab Switching + Stone Widget Fallback
    // =========================================================================

    public boolean ensureTabOpen(
            Client client,
            ClientThread clientThread,
            VardorvisConfig config,
            InterfaceTab targetTab,
            AtomicLong genCounter,
            long expectedGen,
            BooleanSupplier activeGuard)
    {
        return ensureTabOpen(client, clientThread, config, null, targetTab, genCounter, expectedGen, activeGuard);
    }

    public boolean ensureTabOpen(
            Client client,
            ClientThread clientThread,
            VardorvisConfig config,
            VardorvisHumanizer humanizer,
            InterfaceTab targetTab,
            AtomicLong genCounter,
            long expectedGen,
            BooleanSupplier activeGuard)
    {
        if (client == null || targetTab == null || targetTab == InterfaceTab.NOTHING_SELECTED)
        {
            return false;
        }
        if (!isStillValid(genCounter, expectedGen, activeGuard))
        {
            return false;
        }

        Integer currentTabIndex = runOnClientThread(client, clientThread, () -> tabIndexReader.applyAsInt(client));
        if (currentTabIndex != null && currentTabIndex == targetTab.getVarcIntIndex())
        {
            return true;
        }

        Integer hotkey = runOnClientThread(client, clientThread, () -> resolveTabHotkey(client, targetTab));
        int stopKeyCode = resolveStopAutomationKeyCode(config);
        boolean keyCollides = hotkey != null && hotkey > 0 && stopKeyCode > 0 && hotkey == stopKeyCode;

        if (hotkey != null && hotkey > 0 && !keyCollides)
        {
            keyPresser.accept(hotkey);
        }
        else
        {
            Rectangle stoneBounds = runOnClientThread(client, clientThread, () -> resolveTabStoneBounds(client, targetTab));
            if (stoneBounds != null)
            {
                Point pt = Rs2UiHelper.getClickingPoint(stoneBounds, true, false);
                rawPointClicker.accept(pt);
            }
            else
            {
                runOnClientThread(client, clientThread, () -> {
                    if (client.getGameState() == GameState.LOGGED_IN && client.getTopLevelInterfaceId() != -1)
                    {
                        client.runScript(TAB_SWITCH_SCRIPT_ID, targetTab.getVarcIntIndex());
                        return Boolean.TRUE;
                    }
                    return Boolean.FALSE;
                });
            }
        }

        if (synchronousTestMode)
        {
            return true;
        }

        long deadline = System.currentTimeMillis() + 180L;
        while (System.currentTimeMillis() < deadline)
        {
            if (!isStillValid(genCounter, expectedGen, activeGuard))
            {
                return false;
            }
            Integer nowTab = runOnClientThread(client, clientThread, () -> tabIndexReader.applyAsInt(client));
            if (nowTab != null && nowTab == targetTab.getVarcIntIndex())
            {
                HumanizationProfile profile = config != null && config.humanizationProfile() != null
                        ? config.humanizationProfile()
                        : HumanizationProfile.BALANCED;
                long settleMs = humanizer != null
                        ? humanizer.samplePostTabSettleMs(profile)
                        : (22L + (Math.abs(System.nanoTime()) % 55L));
                sleeper.accept(settleMs);
                return true;
            }
            sleeper.accept(15L);
        }
        Integer finalTab = runOnClientThread(client, clientThread, () -> tabIndexReader.applyAsInt(client));
        return finalTab != null && finalTab == targetTab.getVarcIntIndex();
    }

    public static int resolveTabHotkey(Client client, InterfaceTab tab)
    {
        if (client == null || tab == null || tab.getHotkeyVarbit() == -1)
        {
            return -1;
        }
        int val = client.getVarbitValue(tab.getHotkeyVarbit());
        if (val >= 1 && val <= 12)
        {
            return KeyEvent.VK_F1 + (val - 1);
        }
        if (val == 13)
        {
            return KeyEvent.VK_ESCAPE;
        }
        return -1;
    }

    public static int resolveStopAutomationKeyCode(VardorvisConfig config)
    {
        if (config == null || config.stopAutomationKeybind() == null)
        {
            return -1;
        }
        Keybind kb = config.stopAutomationKeybind();
        return kb.getKeyCode();
    }

    public static Rectangle resolveTabStoneBounds(Client client, InterfaceTab tab)
    {
        if (client == null || tab == null)
        {
            return null;
        }
        int[] candidateIds;
        switch (tab)
        {
            case INVENTORY:
                candidateIds = new int[]{
                        InterfaceID.ToplevelOsrsStretch.STONE3,
                        InterfaceID.ToplevelPreEoc.STONE3,
                        InterfaceID.Toplevel.STONE3
                };
                break;
            case PRAYER:
                candidateIds = new int[]{
                        InterfaceID.ToplevelOsrsStretch.STONE5,
                        InterfaceID.ToplevelPreEoc.STONE5,
                        InterfaceID.Toplevel.STONE5
                };
                break;
            case MAGIC:
                candidateIds = new int[]{
                        InterfaceID.ToplevelOsrsStretch.STONE6,
                        InterfaceID.ToplevelPreEoc.STONE6,
                        InterfaceID.Toplevel.STONE6
                };
                break;
            case SKILLS:
                candidateIds = new int[]{
                        InterfaceID.ToplevelOsrsStretch.STONE1,
                        InterfaceID.ToplevelPreEoc.STONE1,
                        InterfaceID.Toplevel.STONE1
                };
                break;
            case EQUIPMENT:
                candidateIds = new int[]{
                        InterfaceID.ToplevelOsrsStretch.STONE4,
                        InterfaceID.ToplevelPreEoc.STONE4,
                        InterfaceID.Toplevel.STONE4
                };
                break;
            default:
                candidateIds = new int[0];
                break;
        }
        for (int id : candidateIds)
        {
            Widget w = client.getWidget(id);
            if (w != null && !w.isHidden())
            {
                Rectangle bounds = w.getBounds();
                if (bounds != null && bounds.width > 0 && bounds.height > 0)
                {
                    return bounds;
                }
            }
        }
        return null;
    }

    private void maybeScheduleReturnHomeTab(
            Client client,
            ClientThread clientThread,
            VardorvisConfig config,
            VardorvisHumanizer humanizer,
            InterfaceTab currentTab,
            BooleanSupplier activeGuard)
    {
        if (config == null || humanizer == null)
        {
            return;
        }
        HumanizationProfile profile = config.humanizationProfile();
        InterfaceTab homeTab = humanizer.getPersonality() != null
                ? humanizer.getPersonality().getPreferredHomeTab()
                : InterfaceTab.INVENTORY;
        if (homeTab == null || homeTab == currentTab || !humanizer.shouldReturnToHomeTab(profile))
        {
            return;
        }
        int delay = humanizer.sampleLogNormalMs(110, 240, 1.0);
        long expectedGen = combatGeneration.get();
        scheduleTask(delay, false, false, activeGuard, () ->
                ensureTabOpen(client, clientThread, config, homeTab, combatGeneration, expectedGen, activeGuard));
    }

    // =========================================================================
    // Combat & Between-Kill Humanized Action Schedulers
    // =========================================================================

    public void schedulePrayerToggle(
            Client client,
            ClientThread clientThread,
            VardorvisConfig config,
            VardorvisHumanizer humanizer,
            Rs2PrayerEnum prayer,
            boolean desiredActive,
            int delayMs,
            boolean urgent,
            boolean allowReturnHome,
            BooleanSupplier activeGuard)
    {
        if (client == null || prayer == null)
        {
            return;
        }
        final long myGen = combatGeneration.get();
        scheduleTask(delayMs, urgent, false, activeGuard, () -> {
            if (!ensureTabOpen(client, clientThread, config, InterfaceTab.PRAYER, combatGeneration, myGen, activeGuard))
            {
                return;
            }
            if (!isStillValid(combatGeneration, myGen, activeGuard))
            {
                return;
            }
            Rectangle bounds = runOnClientThread(client, clientThread, () -> {
                if (client.getGameState() != GameState.LOGGED_IN || !HelperPrayerDebouncer.isPlayerAlive(client))
                {
                    return null;
                }
                if (HelperPrayerDebouncer.isPrayerActive(client, prayer) == desiredActive)
                {
                    return null;
                }
                Widget widget = client.getWidget(prayer.getIndex());
                if (widget == null || widget.isHidden())
                {
                    return null;
                }
                Rectangle b = widget.getBounds();
                return (b != null && b.width > 0 && b.height > 0) ? b : null;
            });
            if (bounds == null)
            {
                return;
            }
            NewMenuEntry entry = new NewMenuEntry()
                    .param0(-1)
                    .param1(prayer.getIndex())
                    .opcode(MenuAction.CC_OP.getId())
                    .identifier(1)
                    .itemId(-1)
                    .option("Activate");
            menuInvoker.accept(entry, bounds);

            if (allowReturnHome && !urgent)
            {
                maybeScheduleReturnHomeTab(client, clientThread, config, humanizer, InterfaceTab.PRAYER, activeGuard);
            }
        });
    }

    public void scheduleInventoryAction(
            Client client,
            ClientThread clientThread,
            VardorvisConfig config,
            int preferredSlot,
            int itemId,
            String option,
            int defaultIdentifier,
            int delayMs,
            boolean urgent,
            boolean isEscape,
            BooleanSupplier activeGuard)
    {
        if (client == null || itemId <= 0 || option == null || option.isEmpty())
        {
            return;
        }
        final AtomicLong genCounter = isEscape ? escapeGeneration : combatGeneration;
        final long myGen = genCounter.get();

        scheduleTask(delayMs, urgent, isEscape, activeGuard, () -> {
            if (!ensureTabOpen(client, clientThread, config, InterfaceTab.INVENTORY, genCounter, myGen, activeGuard))
            {
                return;
            }
            if (!isStillValid(genCounter, myGen, activeGuard))
            {
                return;
            }
            InventoryDispatch dispatch = runOnClientThread(client, clientThread, () ->
                    buildInventoryDispatch(client, preferredSlot, itemId, option, defaultIdentifier));
            if (dispatch == null)
            {
                return;
            }
            if ("Drop".equalsIgnoreCase(option))
            {
                shiftHolder.run();
                try
                {
                    if (!synchronousTestMode)
                    {
                        sleeper.accept(25L + (Math.abs(System.nanoTime()) % 35L));
                    }
                    if (!isStillValid(genCounter, myGen, activeGuard))
                    {
                        return;
                    }
                    menuInvoker.accept(dispatch.entry, dispatch.bounds);
                    if (!synchronousTestMode)
                    {
                        sleeper.accept(20L + (Math.abs(System.nanoTime()) % 30L));
                    }
                }
                finally
                {
                    shiftReleaser.run();
                }
                return;
            }
            menuInvoker.accept(dispatch.entry, dispatch.bounds);
        });
    }

    public void scheduleComboEat(
            Client client,
            ClientThread clientThread,
            VardorvisConfig config,
            int hardFoodSlot,
            int hardFoodId,
            int karambwanSlot,
            int karambwanId,
            int initialDelayMs,
            int comboGapMs,
            BooleanSupplier activeGuard)
    {
        if (client == null || hardFoodId <= 0)
        {
            return;
        }
        final long myGen = combatGeneration.get();
        scheduleTask(initialDelayMs, true, false, activeGuard, () -> {
            if (!ensureTabOpen(client, clientThread, config, InterfaceTab.INVENTORY, combatGeneration, myGen, activeGuard))
            {
                return;
            }
            if (!isStillValid(combatGeneration, myGen, activeGuard))
            {
                return;
            }
            InventoryDispatch hardDispatch = runOnClientThread(client, clientThread, () ->
                    buildInventoryDispatch(client, hardFoodSlot, hardFoodId, "Eat", 2));
            if (hardDispatch != null)
            {
                menuInvoker.accept(hardDispatch.entry, hardDispatch.bounds);
            }
            if (karambwanId <= 0)
            {
                return;
            }
            if (comboGapMs > 0 && !synchronousTestMode)
            {
                sleeper.accept(comboGapMs);
            }
            if (!isStillValid(combatGeneration, myGen, activeGuard))
            {
                return;
            }
            InventoryDispatch bwDispatch = runOnClientThread(client, clientThread, () ->
                    buildInventoryDispatch(client, karambwanSlot, karambwanId, "Eat", 2));
            if (bwDispatch != null)
            {
                menuInvoker.accept(bwDispatch.entry, bwDispatch.bounds);
            }
        });
    }

    public void scheduleSpellCast(
            Client client,
            ClientThread clientThread,
            VardorvisConfig config,
            VardorvisHumanizer humanizer,
            int componentId,
            String spellName,
            int delayMs,
            BooleanSupplier activeGuard)
    {
        if (client == null || componentId <= 0)
        {
            return;
        }
        final long myGen = combatGeneration.get();
        scheduleTask(delayMs, false, false, activeGuard, () -> {
            if (!ensureTabOpen(client, clientThread, config, InterfaceTab.MAGIC, combatGeneration, myGen, activeGuard))
            {
                return;
            }
            if (!isStillValid(combatGeneration, myGen, activeGuard))
            {
                return;
            }
            Rectangle bounds = runOnClientThread(client, clientThread, () -> {
                Widget w = client.getWidget(componentId);
                if (w == null || w.isHidden())
                {
                    return null;
                }
                Rectangle b = w.getBounds();
                return (b != null && b.width > 0 && b.height > 0) ? b : null;
            });
            if (bounds == null)
            {
                return;
            }
            String target = spellName != null && !spellName.isEmpty()
                    ? "<col=00ff00>" + spellName + "</col>"
                    : "";
            NewMenuEntry entry = new NewMenuEntry()
                    .option("Cast")
                    .target(target)
                    .identifier(1)
                    .opcode(MenuAction.CC_OP.getId())
                    .param0(-1)
                    .param1(componentId)
                    .itemId(-1);
            menuInvoker.accept(entry, bounds);
            maybeScheduleReturnHomeTab(client, clientThread, config, humanizer, InterfaceTab.MAGIC, activeGuard);
        });
    }

    public void scheduleOrbClick(
            Client client,
            ClientThread clientThread,
            int componentId,
            int identifier,
            String option,
            String target,
            int delayMs,
            BooleanSupplier activeGuard)
    {
        if (client == null || componentId <= 0)
        {
            return;
        }
        final long myGen = combatGeneration.get();
        scheduleTask(delayMs, false, false, activeGuard, () -> {
            Rectangle bounds = runOnClientThread(client, clientThread, () -> {
                Widget w = client.getWidget(componentId);
                if (w == null || w.isHidden())
                {
                    return null;
                }
                Rectangle b = w.getBounds();
                return (b != null && b.width > 0 && b.height > 0) ? b : null;
            });
            if (bounds == null)
            {
                return;
            }
            NewMenuEntry entry = new NewMenuEntry()
                    .option(option)
                    .target(target != null ? target : "")
                    .identifier(identifier)
                    .opcode(MenuAction.CC_OP.getId())
                    .param0(-1)
                    .param1(componentId)
                    .itemId(-1);
            menuInvoker.accept(entry, bounds);
        });
    }

    public void scheduleWalkTile(
            Client client,
            ClientThread clientThread,
            VardorvisPlugin plugin,
            WorldPoint templateTile,
            VardorvisHumanizer humanizer,
            HumanizationProfile profile,
            int delayMs,
            boolean urgent,
            BooleanSupplier activeGuard)
    {
        scheduleWalkTile(client, clientThread, plugin, templateTile, humanizer, profile, delayMs, urgent, false, activeGuard);
    }

    public void scheduleWalkTile(
            Client client,
            ClientThread clientThread,
            VardorvisPlugin plugin,
            WorldPoint templateTile,
            VardorvisHumanizer humanizer,
            HumanizationProfile profile,
            int delayMs,
            boolean urgent,
            boolean doubleClick,
            BooleanSupplier activeGuard)
    {
        if (client == null || plugin == null || templateTile == null)
        {
            return;
        }
        final long myGen = combatGeneration.get();
        final long moveSeq = latestMoveSeq.incrementAndGet();

        scheduleTask(delayMs, urgent, false, activeGuard, () -> {
            if (latestMoveSeq.get() != moveSeq)
            {
                return;
            }
            WalkProjection projection = runOnClientThread(client, clientThread, () -> {
                LocalPoint lp = plugin.toInstanceLocalPoint(templateTile);
                WorldView wv = client.getTopLevelWorldView();
                if (lp == null || wv == null)
                {
                    return null;
                }
                Point center = Perspective.localToCanvas(client, lp, wv.getPlane());
                if (center == null)
                {
                    return null;
                }
                Polygon poly = Perspective.getCanvasTilePoly(client, lp);
                int vw = client.getViewportWidth();
                int vh = client.getViewportHeight();
                Rectangle viewport = (vw > 0 && vh > 0)
                        ? new Rectangle(client.getViewportXOffset(), client.getViewportYOffset(), vw, vh)
                        : null;
                if (viewport != null && !viewport.contains(center.getX(), center.getY()))
                {
                    return null;
                }
                return new WalkProjection(center, poly, viewport);
            });
            if (projection == null || latestMoveSeq.get() != moveSeq)
            {
                return;
            }
            Point clickPt = humanizer != null
                    ? humanizer.jitterPointInTile(projection.tilePoly, projection.center, projection.viewport, profile)
                    : projection.center;
            if (clickPt == null)
            {
                clickPt = projection.center;
            }
            Rectangle clickBounds = new Rectangle(
                    Math.max(1, clickPt.getX() - 2),
                    Math.max(1, clickPt.getY() - 2),
                    4,
                    4
            );
            NewMenuEntry entry = new NewMenuEntry()
                    .param0(clickPt.getX())
                    .param1(clickPt.getY())
                    .type(MenuAction.WALK)
                    .identifier(0)
                    .itemId(-1)
                    .option("Walk here")
                    .target("");
            menuInvoker.accept(entry, clickBounds);

            if (doubleClick)
            {
                int gapMs = humanizer != null ? humanizer.sampleDoubleClickGapMs(profile) : 85;
                if (gapMs > 0 && !synchronousTestMode)
                {
                    sleeper.accept(gapMs);
                }
                if (latestMoveSeq.get() != moveSeq || !isStillValid(combatGeneration, myGen, activeGuard))
                {
                    return;
                }
                Point secondPt = humanizer != null
                        ? humanizer.jitterPointInTile(projection.tilePoly, clickPt, projection.viewport, profile)
                        : clickPt;
                if (secondPt == null)
                {
                    secondPt = clickPt;
                }
                Rectangle secondBounds = new Rectangle(
                        Math.max(1, secondPt.getX() - 2),
                        Math.max(1, secondPt.getY() - 2),
                        4,
                        4
                );
                NewMenuEntry secondEntry = new NewMenuEntry()
                        .param0(secondPt.getX())
                        .param1(secondPt.getY())
                        .type(MenuAction.WALK)
                        .identifier(0)
                        .itemId(-1)
                        .option("Walk here")
                        .target("");
                menuInvoker.accept(secondEntry, secondBounds);
            }
        });
    }

    public void scheduleNpcAttack(
            Client client,
            ClientThread clientThread,
            NPC boss,
            int delayMs,
            BooleanSupplier activeGuard)
    {
        scheduleNpcAttack(client, clientThread, boss, null, HumanizationProfile.BALANCED, delayMs, false, activeGuard);
    }

    public void scheduleNpcAttack(
            Client client,
            ClientThread clientThread,
            NPC boss,
            VardorvisHumanizer humanizer,
            HumanizationProfile profile,
            int delayMs,
            boolean doubleClick,
            BooleanSupplier activeGuard)
    {
        if (client == null || boss == null)
        {
            return;
        }
        final long myGen = combatGeneration.get();
        scheduleTask(delayMs, false, false, activeGuard, () -> {
            NpcDispatch dispatch = runOnClientThread(client, clientThread, () ->
                    buildNpcAttackDispatch(client, boss, humanizer, profile));
            if (dispatch == null || !isStillValid(combatGeneration, myGen, activeGuard))
            {
                return;
            }
            menuInvoker.accept(dispatch.entry, dispatch.bounds);

            if (doubleClick)
            {
                int gapMs = humanizer != null ? humanizer.sampleDoubleClickGapMs(profile) : 85;
                if (gapMs > 0 && !synchronousTestMode)
                {
                    sleeper.accept(gapMs);
                }
                if (!isStillValid(combatGeneration, myGen, activeGuard))
                {
                    return;
                }
                NpcDispatch second = runOnClientThread(client, clientThread, () ->
                        buildNpcAttackDispatch(client, boss, humanizer, profile));
                if (second != null)
                {
                    menuInvoker.accept(second.entry, second.bounds);
                }
            }
        });
    }

    private static NpcDispatch buildNpcAttackDispatch(
            Client client,
            NPC boss,
            VardorvisHumanizer humanizer,
            HumanizationProfile profile)
    {
        if (boss.isDead())
        {
            return null;
        }
        NPCComposition comp = boss.getTransformedComposition();
        if (comp == null)
        {
            comp = client.getNpcDefinition(boss.getId());
        }
        String[] actions = comp != null ? comp.getActions() : null;
        int actionIdx = VardorvisFightAutomation.findAttackActionIndex(actions);
        if (actionIdx < 0)
        {
            return null;
        }
        MenuAction menuAction = VardorvisFightAutomation.npcActionIndexToMenuAction(actionIdx);
        if (menuAction == null)
        {
            return null;
        }

        Rectangle bounds = null;
        Shape hull = boss.getConvexHull();
        if (hull != null && humanizer != null)
        {
            int vw = client.getViewportWidth();
            int vh = client.getViewportHeight();
            Rectangle viewport = (vw > 0 && vh > 0)
                    ? new Rectangle(client.getViewportXOffset(), client.getViewportYOffset(), vw, vh)
                    : null;
            Point insidePt = humanizer.samplePointInShape(hull, viewport, profile);
            if (insidePt != null)
            {
                bounds = new Rectangle(Math.max(1, insidePt.getX() - 2), Math.max(1, insidePt.getY() - 2), 4, 4);
            }
        }
        if (bounds == null)
        {
            bounds = resolveNpcBounds(boss);
        }

        int worldViewId = boss.getWorldView() != null ? boss.getWorldView().getId() : WorldView.TOPLEVEL;
        String targetName = boss.getName() != null ? boss.getName() : "Vardorvis";
        NewMenuEntry entry = new NewMenuEntry()
                .param0(0)
                .param1(0)
                .opcode(menuAction.getId())
                .identifier(boss.getIndex())
                .itemId(-1)
                .option(actions[actionIdx])
                .target(targetName)
                .actor(boss)
                .worldViewId(worldViewId);
        return new NpcDispatch(entry, bounds);
    }

    public void scheduleGroundLoot(
            Client client,
            ClientThread clientThread,
            LocalPoint localPoint,
            int itemId,
            String itemName,
            int delayMs,
            BooleanSupplier activeGuard)
    {
        if (client == null || localPoint == null || itemId <= 0)
        {
            return;
        }
        final long myGen = combatGeneration.get();
        scheduleTask(delayMs, false, false, activeGuard, () -> {
            Rectangle bounds = runOnClientThread(client, clientThread, () -> {
                WorldView wv = client.getTopLevelWorldView();
                if (wv == null)
                {
                    return null;
                }
                Point pt = Perspective.localToCanvas(client, localPoint, wv.getPlane());
                if (pt != null && pt.getX() > 0 && pt.getY() > 0)
                {
                    return new Rectangle(Math.max(1, pt.getX() - 4), Math.max(1, pt.getY() - 4), 8, 8);
                }
                return new Rectangle(1, 1, 10, 10);
            });
            if (bounds == null || !isStillValid(combatGeneration, myGen, activeGuard))
            {
                return;
            }
            String target = itemName != null && !itemName.isEmpty()
                    ? "<col=ff9040>" + itemName
                    : "";
            NewMenuEntry entry = new NewMenuEntry()
                    .option("Take")
                    .target(target)
                    .identifier(itemId)
                    .opcode(MenuAction.GROUND_ITEM_THIRD_OPTION.getId())
                    .param0(localPoint.getSceneX())
                    .param1(localPoint.getSceneY())
                    .itemId(-1)
                    .worldViewId(localPoint.getWorldView());
            menuInvoker.accept(entry, bounds);
        });
    }

    public void scheduleStrangleSequence(
            Client client,
            ClientThread clientThread,
            VardorvisHumanizer humanizer,
            VardorvisConfig config,
            VardorvisVariant variant,
            BooleanSupplier activeGuard)
    {
        if (client == null || humanizer == null || config == null)
        {
            return;
        }
        if (!sporeSequenceInFlight.compareAndSet(false, true))
        {
            return;
        }
        HumanizationProfile profile = config.humanizationProfile();
        int initialDelay = humanizer.sampleStrangleInitialDelayMs(profile, variant);
        final long myGen = combatGeneration.get();

        Runnable sequenceTask = () -> {
            try
            {
                if (!isStillValid(combatGeneration, myGen, activeGuard))
                {
                    return;
                }
                List<VardorvisHumanizer.SporeTarget> snapshot = runOnClientThread(client, clientThread, () -> collectActiveSpores(client));
                if (snapshot == null || snapshot.isEmpty())
                {
                    return;
                }
                List<VardorvisHumanizer.SporeTarget> ordered = humanizer.orderSpores(
                        snapshot, cursorPosSupplier.get(), profile);
                for (int i = 0; i < ordered.size(); i++)
                {
                    if (!isStillValid(combatGeneration, myGen, activeGuard))
                    {
                        return;
                    }
                    VardorvisHumanizer.SporeTarget target = ordered.get(i);
                    VardorvisHumanizer.SporeTarget live = runOnClientThread(client, clientThread, () -> {
                        Widget w = client.getWidget(target.getWidgetId());
                        if (!VardorvisPlugin.isSporeWidgetActive(w))
                        {
                            return null;
                        }
                        return new VardorvisHumanizer.SporeTarget(target.getWidgetId(), w.getBounds(), w.getActions());
                    });
                    if (live == null)
                    {
                        continue;
                    }
                    int actionIdx = findFirstNonEmptyActionIndex(live.getActions());
                    if (actionIdx >= 0)
                    {
                        NewMenuEntry entry = new NewMenuEntry()
                                .option(live.getActions()[actionIdx])
                                .target("")
                                .identifier(actionIdx + 1)
                                .opcode(MenuAction.CC_OP.getId())
                                .param0(-1)
                                .param1(live.getWidgetId())
                                .itemId(-1);
                        menuInvoker.accept(entry, live.getBounds());
                    }
                    else
                    {
                        Point clickPt = Rs2UiHelper.getClickingPoint(live.getBounds(), true, false);
                        rawPointClicker.accept(clickPt);
                    }

                    if (i < ordered.size() - 1)
                    {
                        int stepDelay = humanizer.sampleStrangleStepDelayMs(profile, variant);
                        if (stepDelay > 0 && !synchronousTestMode)
                        {
                            sleeper.accept(stepDelay);
                        }
                    }
                }
            }
            finally
            {
                sporeSequenceInFlight.set(false);
            }
        };

        if (synchronousTestMode)
        {
            if (initialDelay > 0)
            {
                sleeper.accept(initialDelay);
            }
            sequenceTask.run();
            return;
        }

        pruneCompleted(combatFutures);
        ScheduledFuture<?> future = getOrCreateExecutor().schedule(sequenceTask, Math.max(0, initialDelay), TimeUnit.MILLISECONDS);
        combatFutures.add(future);
    }

    // =========================================================================
    // Technique 5 & 6: Anticipatory Hover, Off-Canvas Drift & Camera Nudges
    // =========================================================================

    public void scheduleHover(
            Client client,
            ClientThread clientThread,
            Supplier<Rectangle> targetBoundsSupplier,
            VardorvisHumanizer humanizer,
            HumanizationProfile profile,
            int delayMs,
            BooleanSupplier activeGuard)
    {
        if (client == null || targetBoundsSupplier == null || hasPendingUrgentWork())
        {
            return;
        }
        final long hoverSeq = latestHoverSeq.incrementAndGet();
        scheduleTask(delayMs, false, false, activeGuard, () -> {
            if (latestHoverSeq.get() != hoverSeq || hasPendingUrgentWork())
            {
                return;
            }
            Rectangle bounds = runOnClientThread(client, clientThread, targetBoundsSupplier);
            if (bounds == null || bounds.width <= 0 || bounds.height <= 0)
            {
                return;
            }
            Point pt = humanizer != null
                    ? humanizer.sampleGaussianPointInRect(bounds, profile)
                    : new Point((int) Math.round(bounds.getCenterX()), (int) Math.round(bounds.getCenterY()));
            if (pt != null)
            {
                hoverMover.accept(pt);
            }
        });
    }

    public void scheduleOffCanvasDrift(int delayMs, BooleanSupplier activeGuard)
    {
        if (hasPendingUrgentWork())
        {
            return;
        }
        final long hoverSeq = latestHoverSeq.incrementAndGet();
        scheduleTask(delayMs, false, false, activeGuard, () -> {
            if (latestHoverSeq.get() != hoverSeq || hasPendingUrgentWork())
            {
                return;
            }
            offScreenMover.run();
        });
    }

    public void scheduleCameraArrowNudge(int yawHoldMs, int pitchHoldMs, int delayMs, BooleanSupplier activeGuard)
    {
        if (yawHoldMs == 0 && pitchHoldMs == 0)
        {
            return;
        }
        scheduleTask(delayMs, false, false, activeGuard, () -> {
            if (hasPendingUrgentWork())
            {
                return;
            }
            if (yawHoldMs != 0)
            {
                int yawKey = yawHoldMs > 0 ? KeyEvent.VK_RIGHT : KeyEvent.VK_LEFT;
                keyHolder.accept(yawKey, (long) Math.abs(yawHoldMs));
            }
            if (pitchHoldMs != 0 && !hasPendingUrgentWork())
            {
                int pitchKey = pitchHoldMs > 0 ? KeyEvent.VK_UP : KeyEvent.VK_DOWN;
                keyHolder.accept(pitchKey, (long) Math.abs(pitchHoldMs));
            }
        });
    }

    public void scheduleQuickPrayerOrbToggle(
            Client client,
            ClientThread clientThread,
            boolean desiredActive,
            int delayMs,
            BooleanSupplier activeGuard)
    {
        if (client == null)
        {
            return;
        }
        final long myGen = combatGeneration.get();
        scheduleTask(delayMs, false, false, activeGuard, () -> {
            Rectangle bounds = runOnClientThread(client, clientThread, () -> {
                if (client.getGameState() != GameState.LOGGED_IN || !HelperPrayerDebouncer.isPlayerAlive(client))
                {
                    return null;
                }
                boolean currentlyActive = client.getVarbitValue(VarbitID.QUICKPRAYER_ACTIVE) == 1;
                if (currentlyActive == desiredActive)
                {
                    return null;
                }
                Widget orb = client.getWidget(InterfaceID.Orbs.PRAYERBUTTON);
                if (orb == null || orb.isHidden())
                {
                    return null;
                }
                Rectangle b = orb.getBounds();
                return (b != null && b.width > 0 && b.height > 0) ? b : null;
            });
            if (bounds == null || !isStillValid(combatGeneration, myGen, activeGuard))
            {
                return;
            }
            NewMenuEntry entry = new NewMenuEntry()
                    .param0(-1)
                    .param1(InterfaceID.Orbs.PRAYERBUTTON)
                    .opcode(MenuAction.CC_OP.getId())
                    .identifier(1)
                    .itemId(-1)
                    .option(desiredActive ? "Activate" : "Deactivate")
                    .target("Quick-prayers");
            menuInvoker.accept(entry, bounds);
        });
    }

    public void scheduleHarmlessTabGlance(
            Client client,
            ClientThread clientThread,
            VardorvisConfig config,
            VardorvisHumanizer humanizer,
            InterfaceTab glanceTab,
            InterfaceTab returnTab,
            int delayMs,
            BooleanSupplier activeGuard)
    {
        if (client == null || glanceTab == null || hasPendingUrgentWork())
        {
            return;
        }
        final long myGen = combatGeneration.get();
        final long hoverSeq = latestHoverSeq.incrementAndGet();
        scheduleTask(delayMs, false, false, activeGuard, () -> {
            if (latestHoverSeq.get() != hoverSeq || hasPendingUrgentWork())
            {
                return;
            }
            if (!ensureTabOpen(client, clientThread, config, humanizer, glanceTab, combatGeneration, myGen, activeGuard))
            {
                return;
            }
            if (!synchronousTestMode && humanizer != null)
            {
                sleeper.accept(humanizer.sampleLogNormalMs(600, 1600, 1.0));
            }
            if (returnTab != null && returnTab != glanceTab && isStillValid(combatGeneration, myGen, activeGuard))
            {
                ensureTabOpen(client, clientThread, config, humanizer, returnTab, combatGeneration, myGen, activeGuard);
            }
        });
    }

    public static boolean canSafelyUseQuickPrayersForMeleeStart(Client client)
    {
        if (client == null)
        {
            return false;
        }
        int selected = client.getVarbitValue(VarbitID.QUICKPRAYER_SELECTED);
        if ((selected & (1 << Rs2PrayerEnum.PROTECT_MELEE.getQuickPrayerIndex())) == 0)
        {
            return false;
        }
        int forbiddenMask = (1 << Rs2PrayerEnum.PROTECT_MAGIC.getQuickPrayerIndex())
                | (1 << Rs2PrayerEnum.PROTECT_RANGE.getQuickPrayerIndex())
                | (1 << Rs2PrayerEnum.SMITE.getQuickPrayerIndex())
                | (1 << Rs2PrayerEnum.REDEMPTION.getQuickPrayerIndex())
                | (1 << Rs2PrayerEnum.RETRIBUTION.getQuickPrayerIndex());
        return (selected & forbiddenMask) == 0;
    }

    // =========================================================================
    // Inventory & Widget Resolution Helpers
    // =========================================================================

    public static Map<Integer, Point> snapshotInventorySlotCenters(Client client)
    {
        if (client == null)
        {
            return VardorvisHumanizer.buildDefaultInventorySlotCenters(null);
        }
        Widget invContainer = client.getWidget(InterfaceID.Inventory.ITEMS);
        Rectangle containerBounds = (invContainer != null && !invContainer.isHidden())
                ? invContainer.getBounds()
                : null;
        Map<Integer, Point> centers = VardorvisHumanizer.buildDefaultInventorySlotCenters(containerBounds);
        if (invContainer != null && !invContainer.isHidden())
        {
            Widget[] children = invContainer.getDynamicChildren();
            if (children != null)
            {
                for (int i = 0; i < Math.min(28, children.length); i++)
                {
                    Widget child = children[i];
                    if (child != null && !child.isHidden())
                    {
                        Rectangle b = child.getBounds();
                        if (b != null && b.width > 0 && b.height > 0)
                        {
                            centers.put(i, new Point((int) b.getCenterX(), (int) b.getCenterY()));
                        }
                    }
                }
            }
        }
        return centers;
    }

    private static InventoryDispatch buildInventoryDispatch(
            Client client,
            int preferredSlot,
            int itemId,
            String option,
            int defaultIdentifier)
    {
        ItemContainer inv = client.getItemContainer(InventoryID.INV);
        Item[] items = inv != null ? inv.getItems() : null;
        int resolvedSlot = resolveSlotForItem(items, preferredSlot, itemId);
        if (resolvedSlot < 0)
        {
            return null;
        }

        Widget invContainer = client.getWidget(InterfaceID.Inventory.ITEMS);
        Widget slotWidget = null;
        String[] widgetActions = null;
        if (invContainer != null)
        {
            Widget[] children = invContainer.getDynamicChildren();
            if (children != null && resolvedSlot < children.length)
            {
                slotWidget = children[resolvedSlot];
                if (slotWidget != null)
                {
                    widgetActions = slotWidget.getActions();
                }
            }
        }

        ItemComposition comp = client.getItemDefinition(itemId);
        String[] compActions = comp != null ? comp.getInventoryActions() : null;
        int identifier = HelperClientInvoker.resolveInventoryCcOpIdentifier(
                widgetActions, compActions, option, defaultIdentifier);
        Rectangle bounds = HelperClientInvoker.resolveWidgetBounds(slotWidget);
        String target = (comp != null && comp.getName() != null && !comp.getName().isEmpty())
                ? "<col=ff9040>" + comp.getName() + "</col>"
                : "";

        NewMenuEntry entry = new NewMenuEntry()
                .option(option)
                .target(target)
                .identifier(identifier)
                .opcode(MenuAction.CC_OP.getId())
                .param0(resolvedSlot)
                .param1(InterfaceID.Inventory.ITEMS)
                .itemId(itemId);

        return new InventoryDispatch(entry, bounds);
    }

    private static int resolveSlotForItem(Item[] items, int preferredSlot, int itemId)
    {
        if (items == null)
        {
            return preferredSlot;
        }
        if (preferredSlot >= 0 && preferredSlot < items.length)
        {
            Item atPreferred = items[preferredSlot];
            if (atPreferred != null && atPreferred.getQuantity() > 0 && atPreferred.getId() == itemId)
            {
                return preferredSlot;
            }
        }
        for (int i = 0; i < items.length; i++)
        {
            Item item = items[i];
            if (item != null && item.getQuantity() > 0 && item.getId() == itemId)
            {
                return i;
            }
        }
        return -1;
    }

    private static List<VardorvisHumanizer.SporeTarget> collectActiveSpores(Client client)
    {
        List<VardorvisHumanizer.SporeTarget> list = new ArrayList<>(6);
        for (int widgetId : VardorvisPlugin.STRANGLE_QTE_SPORE_WIDGET_IDS)
        {
            Widget spore = client.getWidget(widgetId);
            if (VardorvisPlugin.isSporeWidgetActive(spore))
            {
                list.add(new VardorvisHumanizer.SporeTarget(widgetId, spore.getBounds(), spore.getActions()));
            }
        }
        return list;
    }

    private static Rectangle resolveNpcBounds(NPC npc)
    {
        Shape hull = npc.getConvexHull();
        if (hull != null)
        {
            Rectangle bounds = hull.getBounds();
            if (bounds != null && bounds.width > 0 && bounds.height > 0)
            {
                return bounds;
            }
        }
        return Microbot.getClient() != null
                ? Rs2UiHelper.getDefaultRectangle()
                : new Rectangle(1, 1, 10, 10);
    }

    private static int findFirstNonEmptyActionIndex(String[] actions)
    {
        if (actions == null)
        {
            return -1;
        }
        for (int i = 0; i < actions.length; i++)
        {
            if (actions[i] != null && !actions[i].trim().isEmpty())
            {
                return i;
            }
        }
        return -1;
    }

    private static final class InventoryDispatch
    {
        final NewMenuEntry entry;
        final Rectangle bounds;

        InventoryDispatch(NewMenuEntry entry, Rectangle bounds)
        {
            this.entry = entry;
            this.bounds = bounds;
        }
    }

    private static final class WalkProjection
    {
        final Point center;
        final Polygon tilePoly;
        final Rectangle viewport;

        WalkProjection(Point center, Polygon tilePoly, Rectangle viewport)
        {
            this.center = center;
            this.tilePoly = tilePoly;
            this.viewport = viewport;
        }
    }

    private static final class NpcDispatch
    {
        final NewMenuEntry entry;
        final Rectangle bounds;

        NpcDispatch(NewMenuEntry entry, Rectangle bounds)
        {
            this.entry = entry;
            this.bounds = bounds;
        }
    }
}
