package net.runelite.client.plugins.microbot.doom;

import lombok.Getter;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Item;
import net.runelite.api.ItemComposition;
import net.runelite.api.ItemContainer;
import net.runelite.api.MenuAction;
import net.runelite.api.Point;
import net.runelite.api.Skill;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.plugins.microbot.Microbot;
import net.runelite.client.plugins.microbot.ScriptPauseController;
import net.runelite.client.plugins.microbot.globval.enums.InterfaceTab;
import net.runelite.client.plugins.microbot.helpercommon.HelperClientInvoker;
import net.runelite.client.plugins.microbot.helpercommon.HelperHumanizationProfile;
import net.runelite.client.plugins.microbot.helpercommon.HelperHumanizedInput;
import net.runelite.client.plugins.microbot.helpercommon.HelperPrayerDebouncer;
import net.runelite.client.plugins.microbot.util.input.InputLoop;
import net.runelite.client.plugins.microbot.util.menu.NewMenuEntry;
import net.runelite.client.plugins.microbot.util.prayer.Rs2PrayerEnum;

import java.awt.Rectangle;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.LongConsumer;
import java.util.function.Supplier;

/**
 * Off-client-thread humanized input dispatcher for Doom of Mokhaiotl Helper.
 * Keeps prayer toggles and gear switches on separate daemon lanes so multi-item
 * gear swaps never delay urgent Delve overhead prayer switches, while ensuring
 * every click coordinate varies anisotropically inside target widget bounds and
 * never degrades to static {@code (1, 1)} resting-point repeats.
 */
public final class DoomHumanizedInput
{
    private static final Rs2PrayerEnum[] COMBAT_PRAYER_BOUNDS_TARGETS = {
            Rs2PrayerEnum.PROTECT_MAGIC,
            Rs2PrayerEnum.PROTECT_RANGE,
            Rs2PrayerEnum.PROTECT_MELEE,
            Rs2PrayerEnum.EAGLE_EYE,
            Rs2PrayerEnum.DEAD_EYE,
            Rs2PrayerEnum.MYSTIC_MIGHT,
            Rs2PrayerEnum.MYSTIC_VIGOUR,
            Rs2PrayerEnum.CHIVALRY,
            Rs2PrayerEnum.PIETY,
            Rs2PrayerEnum.RIGOUR,
            Rs2PrayerEnum.AUGURY
    };

    private static final int[] MISC_WIDGET_IDS_TO_CACHE = {
            InterfaceID.Orbs.SPECBUTTON,
            InterfaceID.OrbsNomap.SPECBUTTON,
            InterfaceID.Orbs.SPECENERGY_BACKING,
            InterfaceID.MagicSpellbook.DEATH_CHARGE
    };

    private static final int[] SIDE_PANEL_WIDGET_IDS = {
            InterfaceID.ToplevelOsrsStretch.SIDE_MENU,
            InterfaceID.ToplevelPreEoc.SIDE_CONTAINER,
            InterfaceID.Toplevel.SIDE_PANELS
    };

    @Getter
    private final HelperHumanizedInput coreInput = new HelperHumanizedInput("doom-humanizer-core");

    private final AtomicLong overheadPrayerGeneration = new AtomicLong(0L);
    private final AtomicLong offensivePrayerGeneration = new AtomicLong(0L);
    private final AtomicLong postKillGeneration = new AtomicLong(0L);
    private final AtomicLong gearGeneration = new AtomicLong(0L);
    private final AtomicLong specGeneration = new AtomicLong(0L);
    private final AtomicLong consumableGeneration = new AtomicLong(0L);
    private final AtomicLong widgetActionGeneration = new AtomicLong(0L);

    private final List<ScheduledFuture<?>> overheadPrayerFutures = new CopyOnWriteArrayList<>();
    private final List<ScheduledFuture<?>> offensivePrayerFutures = new CopyOnWriteArrayList<>();
    private final List<ScheduledFuture<?>> postKillFutures = new CopyOnWriteArrayList<>();
    private final List<ScheduledFuture<?>> gearFutures = new CopyOnWriteArrayList<>();
    private final List<ScheduledFuture<?>> specFutures = new CopyOnWriteArrayList<>();
    private final List<ScheduledFuture<?>> consumableFutures = new CopyOnWriteArrayList<>();
    private final List<ScheduledFuture<?>> widgetActionFutures = new CopyOnWriteArrayList<>();

    private final Object executorLock = new Object();
    private volatile ScheduledExecutorService prayerExecutor;
    private volatile ScheduledExecutorService gearExecutor;
    private volatile ScheduledExecutorService auxExecutor;
    private final Object tabLock = new Object();

    private volatile Rs2PrayerEnum pendingOverheadPrayer;
    private volatile AtomicBoolean pendingOverheadExecuted;
    private final AtomicReference<Rs2PrayerEnum> droppedOverheadRetryPrayer = new AtomicReference<>();

    private final Map<Integer, Rectangle> cachedPrayerBounds = new ConcurrentHashMap<>();
    private final Map<Integer, Rectangle> cachedInventorySlotBounds = new ConcurrentHashMap<>();
    private final Map<Integer, Rectangle> cachedMiscWidgetBounds = new ConcurrentHashMap<>();
    private volatile Rectangle cachedSidePanelBounds;

    // Test seams
    private volatile boolean synchronousTestMode;
    private volatile BiConsumer<NewMenuEntry, Rectangle> quickMenuInvoker = Microbot::doInvokeQuick;
    private volatile BiConsumer<NewMenuEntry, Rectangle> naturalMenuInvoker = Microbot::doInvoke;
    private volatile BooleanSupplier pausedSupplier = ScriptPauseController::isPaused;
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
    private volatile LongConsumer sleeper = DoomHumanizedInput::sleepUninterruptibly;

    private static void sleepUninterruptibly(long millis)
    {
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
    }

    // =========================================================================
    // Test Seams & Mouse Speed Management
    // =========================================================================

    public void setSynchronousTestModeForTest(boolean synchronousTestMode)
    {
        this.synchronousTestMode = synchronousTestMode;
        coreInput.setSynchronousTestModeForTest(synchronousTestMode);
    }

    public void setQuickMenuInvokerForTest(BiConsumer<NewMenuEntry, Rectangle> quickMenuInvoker)
    {
        if (quickMenuInvoker != null)
        {
            this.quickMenuInvoker = quickMenuInvoker;
        }
    }

    public void setNaturalMenuInvokerForTest(BiConsumer<NewMenuEntry, Rectangle> naturalMenuInvoker)
    {
        if (naturalMenuInvoker != null)
        {
            this.naturalMenuInvoker = naturalMenuInvoker;
            coreInput.setMenuInvokerForTest(naturalMenuInvoker);
        }
    }

    public void setSleeperForTest(LongConsumer sleeper)
    {
        if (sleeper != null)
        {
            this.sleeper = sleeper;
            coreInput.setSleeperForTest(sleeper);
        }
    }

    public void setPausedSupplierForTest(BooleanSupplier pausedSupplier)
    {
        if (pausedSupplier != null)
        {
            this.pausedSupplier = pausedSupplier;
            coreInput.setPausedSupplierForTest(pausedSupplier);
        }
    }

    public void setCursorPosSupplierForTest(Supplier<Point> cursorPosSupplier)
    {
        if (cursorPosSupplier != null)
        {
            this.cursorPosSupplier = cursorPosSupplier;
            coreInput.setCursorPosSupplierForTest(cursorPosSupplier);
        }
    }

    public Point getCursorPosition()
    {
        return cursorPosSupplier.get();
    }

    public void ensureActiveMouseSpeed(HelperHumanizationProfile profile)
    {
        coreInput.ensureActiveMouseSpeed(profile);
    }

    public void restoreMouseSpeed()
    {
        coreInput.restoreMouseSpeed();
    }

    // =========================================================================
    // Widget Bounds Cache (Client Thread)
    // =========================================================================

    public void refreshWidgetBoundsCache(Client client)
    {
        if (client == null)
        {
            return;
        }

        Widget invContainer = client.getWidget(InterfaceID.Inventory.ITEMS);
        if (invContainer != null && !invContainer.isHidden())
        {
            Rectangle invBounds = validBounds(client, invContainer.getBounds());
            if (invBounds != null)
            {
                cachedSidePanelBounds = invBounds;
            }
            Widget[] children = invContainer.getDynamicChildren();
            if (children != null)
            {
                for (int slot = 0; slot < Math.min(28, children.length); slot++)
                {
                    Widget child = children[slot];
                    if (child != null && !child.isHidden())
                    {
                        Rectangle b = validBounds(client, child.getBounds());
                        if (b != null)
                        {
                            cachedInventorySlotBounds.put(slot, b);
                        }
                    }
                }
            }
        }

        Widget prayerContainer = client.getWidget(InterfaceID.Prayerbook.CONTAINER);
        if (prayerContainer != null && !prayerContainer.isHidden())
        {
            Rectangle pbBounds = validBounds(client, prayerContainer.getBounds());
            if (pbBounds != null)
            {
                cachedSidePanelBounds = pbBounds;
            }
        }

        for (Rs2PrayerEnum prayer : COMBAT_PRAYER_BOUNDS_TARGETS)
        {
            Widget w = client.getWidget(prayer.getIndex());
            if (w != null && !w.isHidden())
            {
                Rectangle b = validBounds(client, w.getBounds());
                if (b != null)
                {
                    cachedPrayerBounds.put(prayer.getIndex(), b);
                }
            }
        }

        for (int componentId : MISC_WIDGET_IDS_TO_CACHE)
        {
            Widget w = client.getWidget(componentId);
            if (w != null && !w.isHidden())
            {
                Rectangle b = validBounds(client, w.getBounds());
                if (b != null)
                {
                    cachedMiscWidgetBounds.put(componentId, b);
                }
            }
        }

        if (cachedSidePanelBounds == null)
        {
            for (int sideId : SIDE_PANEL_WIDGET_IDS)
            {
                Widget side = client.getWidget(sideId);
                if (side != null && !side.isHidden())
                {
                    Rectangle b = validBounds(client, side.getBounds());
                    if (b != null)
                    {
                        cachedSidePanelBounds = b;
                        break;
                    }
                }
            }
        }
    }

    public void clearWidgetBoundsCache()
    {
        cachedPrayerBounds.clear();
        cachedInventorySlotBounds.clear();
        cachedMiscWidgetBounds.clear();
        cachedSidePanelBounds = null;
    }

    public Rectangle resolvePrayerWidgetBounds(Client client, Rs2PrayerEnum prayer)
    {
        if (client != null && prayer != null)
        {
            Widget w = client.getWidget(prayer.getIndex());
            if (w != null)
            {
                Rectangle live = validBounds(client, w.getBounds());
                if (live != null)
                {
                    if (!w.isHidden())
                    {
                        cachedPrayerBounds.put(prayer.getIndex(), live);
                    }
                    return live;
                }
            }
            Rectangle cached = clipIfCanvasKnown(client, cachedPrayerBounds.get(prayer.getIndex()));
            if (cached != null)
            {
                return cached;
            }
            Rectangle estimated = clipIfCanvasKnown(
                    client,
                    DoomHumanizer.estimatePrayerSlotBounds(prayer, resolveSidePanelBounds(client))
            );
            if (estimated != null && estimated.width >= 8 && estimated.height >= 8)
            {
                return estimated;
            }
        }
        return canvasSafeFallbackRect(client);
    }

    public Rectangle resolveInventorySlotBounds(Client client, int slot)
    {
        if (client != null && slot >= 0 && slot < 28)
        {
            Widget invContainer = client.getWidget(InterfaceID.Inventory.ITEMS);
            if (invContainer != null)
            {
                Widget[] children = invContainer.getDynamicChildren();
                if (children != null && slot < children.length && children[slot] != null)
                {
                    Rectangle live = validBounds(client, children[slot].getBounds());
                    if (live != null)
                    {
                        if (!invContainer.isHidden() && !children[slot].isHidden())
                        {
                            cachedInventorySlotBounds.put(slot, live);
                        }
                        return live;
                    }
                }
            }
            Rectangle cached = clipIfCanvasKnown(client, cachedInventorySlotBounds.get(slot));
            if (cached != null)
            {
                return cached;
            }
            Rectangle estimated = clipIfCanvasKnown(
                    client,
                    DoomHumanizer.estimateInventorySlotBounds(slot, resolveSidePanelBounds(client))
            );
            if (estimated != null && estimated.width >= 8 && estimated.height >= 8)
            {
                return estimated;
            }
        }
        return canvasSafeFallbackRect(client);
    }

    public Rectangle resolveMiscWidgetBounds(Client client, int componentId)
    {
        if (client != null && componentId > 0)
        {
            Widget w = client.getWidget(componentId);
            if (w != null)
            {
                Rectangle live = validBounds(client, w.getBounds());
                if (live != null)
                {
                    if (!w.isHidden())
                    {
                        cachedMiscWidgetBounds.put(componentId, live);
                    }
                    return live;
                }
            }
            Rectangle cached = clipIfCanvasKnown(client, cachedMiscWidgetBounds.get(componentId));
            if (cached != null)
            {
                return cached;
            }
        }
        return canvasSafeFallbackRect(client);
    }

    private Rectangle resolveSidePanelBounds(Client client)
    {
        Rectangle cached = cachedSidePanelBounds;
        if (cached != null && cached.width >= 120 && cached.height >= 180)
        {
            return cached;
        }
        if (client != null)
        {
            for (int sideId : SIDE_PANEL_WIDGET_IDS)
            {
                Widget w = client.getWidget(sideId);
                if (w != null && !w.isHidden())
                {
                    Rectangle b = validBounds(client, w.getBounds());
                    if (b != null)
                    {
                        cachedSidePanelBounds = b;
                        return b;
                    }
                }
            }
        }
        return null;
    }

    private static Rectangle validBounds(Client client, Rectangle b)
    {
        if (b == null || b.width < 8 || b.height < 8 || b.x <= 1 || b.y <= 1)
        {
            return null;
        }
        return clipIfCanvasKnown(client, b);
    }

    private static Rectangle clipIfCanvasKnown(Client client, Rectangle rect)
    {
        if (rect == null || rect.width <= 0 || rect.height <= 0)
        {
            return null;
        }
        if (client == null || client.getCanvasWidth() <= 0 || client.getCanvasHeight() <= 0)
        {
            return new Rectangle(rect);
        }
        Rectangle canvas = new Rectangle(0, 0, client.getCanvasWidth(), client.getCanvasHeight());
        Rectangle clipped = rect.intersection(canvas);
        if (clipped.isEmpty() || clipped.width < 4 || clipped.height < 4)
        {
            return null;
        }
        return clipped;
    }

    private static Rectangle canvasSafeFallbackRect(Client client)
    {
        if (client != null && client.getCanvasWidth() > 24 && client.getCanvasHeight() > 24)
        {
            int cw = client.getCanvasWidth();
            int ch = client.getCanvasHeight();
            int x = Math.max(4, cw - 210);
            int y = Math.max(4, ch - 290);
            int w = Math.max(12, Math.min(160, cw - 4 - x));
            int h = Math.max(12, Math.min(220, ch - 4 - y));
            return new Rectangle(x, y, w, h);
        }
        return new Rectangle(40, 40, 120, 120);
    }

    // =========================================================================
    // Cancellation & Shutdown
    // =========================================================================

    public boolean isOverheadSwitchPending()
    {
        return pendingOverheadPrayer != null
                && (pendingOverheadExecuted == null || !pendingOverheadExecuted.get());
    }

    public boolean isOverheadSwitchPendingFor(Rs2PrayerEnum prayer)
    {
        return prayer != null
                && pendingOverheadPrayer == prayer
                && (pendingOverheadExecuted == null || !pendingOverheadExecuted.get());
    }

    public Rs2PrayerEnum pollDroppedOverheadRetry()
    {
        return droppedOverheadRetryPrayer.getAndSet(null);
    }

    public boolean cancelPendingOverheadIfDifferent(Rs2PrayerEnum nextPrayer)
    {
        Rs2PrayerEnum prev = pendingOverheadPrayer;
        if (prev == null || prev == nextPrayer)
        {
            return false;
        }
        overheadPrayerGeneration.incrementAndGet();
        cancelFutureList(overheadPrayerFutures);
        AtomicBoolean executedFlag = pendingOverheadExecuted;
        pendingOverheadPrayer = null;
        pendingOverheadExecuted = null;
        droppedOverheadRetryPrayer.set(null);
        return executedFlag != null && !executedFlag.get();
    }

    public void cancelFightPending()
    {
        overheadPrayerGeneration.incrementAndGet();
        offensivePrayerGeneration.incrementAndGet();
        gearGeneration.incrementAndGet();
        specGeneration.incrementAndGet();
        consumableGeneration.incrementAndGet();
        widgetActionGeneration.incrementAndGet();

        cancelFutureList(overheadPrayerFutures);
        cancelFutureList(offensivePrayerFutures);
        cancelFutureList(gearFutures);
        cancelFutureList(specFutures);
        cancelFutureList(consumableFutures);
        cancelFutureList(widgetActionFutures);

        pendingOverheadPrayer = null;
        pendingOverheadExecuted = null;
        droppedOverheadRetryPrayer.set(null);

        coreInput.cancelPending(false);
    }

    public void cancelPostKillPending()
    {
        postKillGeneration.incrementAndGet();
        cancelFutureList(postKillFutures);
    }

    public void cancelAllPending()
    {
        cancelFightPending();
        cancelPostKillPending();
    }

    public void shutdown()
    {
        cancelAllPending();
        coreInput.shutdown();
        clearWidgetBoundsCache();
        synchronized (executorLock)
        {
            if (prayerExecutor != null)
            {
                prayerExecutor.shutdownNow();
                prayerExecutor = null;
            }
            if (gearExecutor != null)
            {
                gearExecutor.shutdownNow();
                gearExecutor = null;
            }
            if (auxExecutor != null)
            {
                auxExecutor.shutdownNow();
                auxExecutor = null;
            }
        }
    }

    private ScheduledExecutorService getOrCreatePrayerExecutor()
    {
        ScheduledExecutorService exec = prayerExecutor;
        if (exec != null && !exec.isShutdown())
        {
            return exec;
        }
        synchronized (executorLock)
        {
            if (prayerExecutor == null || prayerExecutor.isShutdown())
            {
                prayerExecutor = Executors.newSingleThreadScheduledExecutor(r -> {
                    Thread t = new Thread(r, "doom-humanizer-prayer");
                    t.setDaemon(true);
                    return t;
                });
            }
            return prayerExecutor;
        }
    }

    private ScheduledExecutorService getOrCreateGearExecutor()
    {
        ScheduledExecutorService exec = gearExecutor;
        if (exec != null && !exec.isShutdown())
        {
            return exec;
        }
        synchronized (executorLock)
        {
            if (gearExecutor == null || gearExecutor.isShutdown())
            {
                gearExecutor = Executors.newSingleThreadScheduledExecutor(r -> {
                    Thread t = new Thread(r, "doom-humanizer-gear");
                    t.setDaemon(true);
                    return t;
                });
            }
            return gearExecutor;
        }
    }

    private ScheduledExecutorService getOrCreateAuxExecutor()
    {
        ScheduledExecutorService exec = auxExecutor;
        if (exec != null && !exec.isShutdown())
        {
            return exec;
        }
        synchronized (executorLock)
        {
            if (auxExecutor == null || auxExecutor.isShutdown())
            {
                auxExecutor = Executors.newSingleThreadScheduledExecutor(r -> {
                    Thread t = new Thread(r, "doom-humanizer-aux");
                    t.setDaemon(true);
                    return t;
                });
            }
            return auxExecutor;
        }
    }

    private void awaitNoOverheadPending()
    {
        if (synchronousTestMode)
        {
            return;
        }
        long deadline = System.currentTimeMillis() + 250L;
        while (isOverheadSwitchPending()
                && System.currentTimeMillis() < deadline
                && !Thread.currentThread().isInterrupted())
        {
            sleeper.accept(20L);
        }
    }

    // =========================================================================
    // Scheduled Prayer Actions
    // =========================================================================

    public void scheduleOverheadPrayerToggle(
            Client client,
            ClientThread clientThread,
            DoomHumanizer humanizer,
            HelperHumanizationProfile profile,
            boolean useTabAndMouse,
            Rs2PrayerEnum prayer,
            boolean desiredActive,
            int delayMs,
            BooleanSupplier activeGuard)
    {
        if (client == null || humanizer == null || prayer == null)
        {
            return;
        }

        overheadPrayerGeneration.incrementAndGet();
        cancelFutureList(overheadPrayerFutures);
        final long myGen = overheadPrayerGeneration.get();
        final AtomicBoolean executedFlag = new AtomicBoolean(false);
        pendingOverheadPrayer = prayer;
        pendingOverheadExecuted = executedFlag;

        scheduleOnLane(
                getOrCreatePrayerExecutor(),
                overheadPrayerFutures,
                overheadPrayerGeneration,
                myGen,
                delayMs,
                activeGuard,
                () -> executePrayerToggle(
                        client, clientThread, humanizer, profile, useTabAndMouse,
                        prayer, desiredActive, false, true, overheadPrayerGeneration, myGen, activeGuard, executedFlag),
                () -> {
                    if (pendingOverheadExecuted == executedFlag)
                    {
                        pendingOverheadPrayer = null;
                        pendingOverheadExecuted = null;
                    }
                }
        );
    }

    public void scheduleOffensivePrayerToggle(
            Client client,
            ClientThread clientThread,
            DoomHumanizer humanizer,
            HelperHumanizationProfile profile,
            boolean useTabAndMouse,
            Rs2PrayerEnum prayer,
            boolean desiredActive,
            int delayMs,
            BooleanSupplier activeGuard)
    {
        if (client == null || humanizer == null || prayer == null)
        {
            return;
        }

        offensivePrayerGeneration.incrementAndGet();
        cancelFutureList(offensivePrayerFutures);
        final long myGen = offensivePrayerGeneration.get();

        scheduleOnLane(
                getOrCreatePrayerExecutor(),
                offensivePrayerFutures,
                offensivePrayerGeneration,
                myGen,
                delayMs,
                activeGuard,
                () -> executePrayerToggle(
                        client, clientThread, humanizer, profile, useTabAndMouse,
                        prayer, desiredActive, false, false, offensivePrayerGeneration, myGen, activeGuard, null),
                null
        );
    }

    public void schedulePostKillPrayerDisable(
            Client client,
            ClientThread clientThread,
            DoomHumanizer humanizer,
            HelperHumanizationProfile profile,
            boolean useTabAndMouse,
            Rs2PrayerEnum prayer,
            int delayMs,
            BooleanSupplier postKillGuard)
    {
        if (client == null || humanizer == null || prayer == null)
        {
            return;
        }

        final long myGen = postKillGeneration.get();
        scheduleOnLane(
                getOrCreatePrayerExecutor(),
                postKillFutures,
                postKillGeneration,
                myGen,
                delayMs,
                postKillGuard,
                () -> executePrayerToggle(
                        client, clientThread, humanizer, profile, useTabAndMouse,
                        prayer, false, true, false, postKillGeneration, myGen, postKillGuard, null),
                null
        );
    }

    private void executePrayerToggle(
            Client client,
            ClientThread clientThread,
            DoomHumanizer humanizer,
            HelperHumanizationProfile profile,
            boolean useTabAndMouse,
            Rs2PrayerEnum prayer,
            boolean desiredActive,
            boolean allowZeroPrayerPoints,
            boolean isOverhead,
            AtomicLong genCounter,
            long expectedGen,
            BooleanSupplier activeGuard,
            AtomicBoolean executedFlag)
    {
        if (!isStillValid(genCounter, expectedGen, activeGuard))
        {
            return;
        }

        if (useTabAndMouse)
        {
            synchronized (tabLock)
            {
                if (!coreInput.ensureTabOpen(
                        client, clientThread, profile, -1, humanizer.getCore(),
                        InterfaceTab.PRAYER, genCounter, expectedGen, activeGuard))
                {
                    return;
                }
                if (!isStillValid(genCounter, expectedGen, activeGuard))
                {
                    return;
                }
                Rectangle visibleBounds = coreInput.runOnClientThread(client, clientThread, () -> {
                    if (!isPrayerStateEligible(client, prayer, desiredActive, allowZeroPrayerPoints))
                    {
                        return null;
                    }
                    Widget w = client.getWidget(prayer.getIndex());
                    if (w == null || w.isHidden())
                    {
                        return null;
                    }
                    return validBounds(client, w.getBounds());
                });
                if (visibleBounds == null)
                {
                    if (executedFlag != null)
                    {
                        executedFlag.set(true);
                    }
                    return;
                }
                dispatchScatteredPrayerClick(client, humanizer, profile, prayer, visibleBounds, true, isOverhead, executedFlag);
            }
            return;
        }

        Rectangle bounds = coreInput.runOnClientThread(client, clientThread, () -> {
            if (!isPrayerStateEligible(client, prayer, desiredActive, allowZeroPrayerPoints))
            {
                return null;
            }
            return resolvePrayerWidgetBounds(client, prayer);
        });
        if (bounds == null || !isStillValid(genCounter, expectedGen, activeGuard))
        {
            if (bounds == null && executedFlag != null)
            {
                executedFlag.set(true);
            }
            return;
        }
        dispatchScatteredPrayerClick(client, humanizer, profile, prayer, bounds, false, isOverhead, executedFlag);
    }

    private static boolean isPrayerStateEligible(
            Client client,
            Rs2PrayerEnum prayer,
            boolean desiredActive,
            boolean allowZeroPrayerPoints)
    {
        if (client == null || prayer == null || client.getGameState() != GameState.LOGGED_IN)
        {
            return false;
        }
        if (!HelperPrayerDebouncer.isPlayerAlive(client))
        {
            return false;
        }
        if (!allowZeroPrayerPoints && desiredActive && client.getBoostedSkillLevel(Skill.PRAYER) <= 0)
        {
            return false;
        }
        return HelperPrayerDebouncer.isPrayerActive(client, prayer) != desiredActive;
    }

    private void dispatchScatteredPrayerClick(
            Client client,
            DoomHumanizer humanizer,
            HelperHumanizationProfile profile,
            Rs2PrayerEnum prayer,
            Rectangle bounds,
            boolean useNaturalInvoker,
            boolean isOverhead,
            AtomicBoolean executedFlag)
    {
        Point clickPt = humanizer.sampleScatteredClickPoint(
                bounds,
                "prayer:" + prayer.name(),
                cursorPosSupplier.get(),
                profile
        );
        Rectangle clickRect = DoomHumanizer.toNonFallbackClickRect(
                clickPt,
                client.getCanvasWidth(),
                client.getCanvasHeight()
        );
        NewMenuEntry entry = new NewMenuEntry()
                .param0(-1)
                .param1(prayer.getIndex())
                .opcode(MenuAction.CC_OP.getId())
                .identifier(1)
                .itemId(-1)
                .option("Activate");

        boolean dropped = false;
        try
        {
            if (useNaturalInvoker)
            {
                naturalMenuInvoker.accept(entry, clickRect);
            }
            else
            {
                quickMenuInvoker.accept(entry, clickRect);
            }
            if (isOverhead)
            {
                final boolean[] cleared = {false};
                InputLoop.Result clearResult = InputLoop.run(emit -> {
                    if (Microbot.targetMenu == entry)
                    {
                        Microbot.targetMenu = null;
                        cleared[0] = true;
                    }
                });
                if (clearResult == InputLoop.Result.ABORTED)
                {
                    if (Microbot.targetMenu == entry)
                    {
                        Microbot.targetMenu = null;
                        cleared[0] = true;
                    }
                    if (!pausedSupplier.getAsBoolean())
                    {
                        dropped = true;
                    }
                }
                if (cleared[0])
                {
                    dropped = true;
                }
            }
        }
        finally
        {
            if (executedFlag != null)
            {
                executedFlag.set(true);
            }
            if (dropped)
            {
                droppedOverheadRetryPrayer.set(prayer);
            }
        }
    }

    // =========================================================================
    // Scheduled Multi-Item Gear Switch
    // =========================================================================

    public void scheduleGearSwitch(
            Client client,
            ClientThread clientThread,
            DoomHumanizer humanizer,
            HelperHumanizationProfile profile,
            boolean useTabAndMouse,
            DoomGearSwitcher.GearRole role,
            List<DoomGearSwitcher.EquipAction> actions,
            int initialDelayMs,
            BooleanSupplier activeGuard,
            BooleanSupplier uiBusySupplier)
    {
        if (client == null || humanizer == null || actions == null || actions.isEmpty())
        {
            return;
        }

        gearGeneration.incrementAndGet();
        cancelFutureList(gearFutures);
        final long myGen = gearGeneration.get();

        scheduleOnLane(
                getOrCreateGearExecutor(),
                gearFutures,
                gearGeneration,
                myGen,
                initialDelayMs,
                activeGuard,
                () -> {
                    for (int i = 0; i < actions.size(); i++)
                    {
                        if (i > 0)
                        {
                            int gapMs = humanizer.sampleGearInterItemDelayMs(profile, useTabAndMouse);
                            if (gapMs > 0)
                            {
                                sleeper.accept(gapMs);
                            }
                        }
                        if (!isStillValid(gearGeneration, myGen, activeGuard))
                        {
                            return;
                        }

                        DoomGearSwitcher.EquipAction action = actions.get(i);
                        if (action == null)
                        {
                            continue;
                        }

                        if (useTabAndMouse)
                        {
                            synchronized (tabLock)
                            {
                                if (!coreInput.ensureTabOpen(
                                        client, clientThread, profile, -1, humanizer.getCore(),
                                        InterfaceTab.INVENTORY, gearGeneration, myGen, activeGuard))
                                {
                                    return;
                                }
                                if (!isStillValid(gearGeneration, myGen, activeGuard))
                                {
                                    return;
                                }
                                PreparedInventoryClick prepared = coreInput.runOnClientThread(client, clientThread, () ->
                                        prepareGearClickOnClientThread(
                                                client, humanizer, profile, action, true, uiBusySupplier));
                                if (prepared != null && isStillValid(gearGeneration, myGen, activeGuard))
                                {
                                    naturalMenuInvoker.accept(prepared.entry, prepared.clickRect);
                                }
                            }
                        }
                        else
                        {
                            PreparedInventoryClick prepared = coreInput.runOnClientThread(client, clientThread, () ->
                                    prepareGearClickOnClientThread(
                                            client, humanizer, profile, action, false, uiBusySupplier));
                            if (prepared != null && isStillValid(gearGeneration, myGen, activeGuard))
                            {
                                quickMenuInvoker.accept(prepared.entry, prepared.clickRect);
                            }
                        }
                    }
                },
                null
        );
    }

    private PreparedInventoryClick prepareGearClickOnClientThread(
            Client client,
            DoomHumanizer humanizer,
            HelperHumanizationProfile profile,
            DoomGearSwitcher.EquipAction action,
            boolean requireVisibleTab,
            BooleanSupplier uiBusySupplier)
    {
        if (client == null || client.getGameState() != GameState.LOGGED_IN || !HelperPrayerDebouncer.isPlayerAlive(client))
        {
            return null;
        }
        if (uiBusySupplier != null && uiBusySupplier.getAsBoolean())
        {
            return null;
        }

        ItemContainer inv = client.getItemContainer(InventoryID.INV);
        Item[] items = inv != null ? inv.getItems() : null;
        int resolvedSlot = resolveSlotForItem(items, action.getSlot(), action.getItemId());
        if (resolvedSlot < 0)
        {
            return null;
        }

        // Re-verify 2H + weapon + offhand + full inventory safety guard right before clicking
        if (DoomGearSwitcher.isTwoHandedWeapon(action.getItemId(), action.getItemName()))
        {
            int emptySlots = countEmptyInventorySlots(items);
            ItemContainer worn = client.getItemContainer(InventoryID.WORN);
            Item[] wornItems = worn != null ? worn.getItems() : null;
            int weaponIdx = net.runelite.api.EquipmentInventorySlot.WEAPON.getSlotIdx();
            int shieldIdx = net.runelite.api.EquipmentInventorySlot.SHIELD.getSlotIdx();
            boolean hasWeapon = wornItems != null && weaponIdx < wornItems.length
                    && wornItems[weaponIdx] != null && wornItems[weaponIdx].getId() > 0;
            boolean hasOffhand = wornItems != null && shieldIdx < wornItems.length
                    && wornItems[shieldIdx] != null && wornItems[shieldIdx].getId() > 0;
            if (hasWeapon && hasOffhand && emptySlots <= 0)
            {
                return null;
            }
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

        Rectangle bounds;
        if (requireVisibleTab)
        {
            if (invContainer == null || invContainer.isHidden() || slotWidget == null || slotWidget.isHidden())
            {
                return null;
            }
            bounds = validBounds(client, slotWidget.getBounds());
            if (bounds == null)
            {
                return null;
            }
        }
        else
        {
            bounds = resolveInventorySlotBounds(client, resolvedSlot);
        }

        ItemComposition comp = client.getItemDefinition(action.getItemId());
        String[] compActions = comp != null ? comp.getInventoryActions() : null;
        int identifier = HelperClientInvoker.resolveInventoryCcOpIdentifier(
                widgetActions, compActions, action.getOption(), action.getIdentifier());

        String itemName = action.getItemName();
        if ((itemName == null || itemName.isEmpty()) && comp != null && comp.getName() != null)
        {
            itemName = comp.getName();
        }
        String target = (itemName != null && !itemName.isEmpty())
                ? "<col=ff9040>" + itemName + "</col>"
                : "";

        Point clickPt = humanizer.sampleScatteredClickPoint(
                bounds,
                "inv:" + resolvedSlot,
                cursorPosSupplier.get(),
                profile
        );
        Rectangle clickRect = DoomHumanizer.toNonFallbackClickRect(
                clickPt,
                client.getCanvasWidth(),
                client.getCanvasHeight()
        );
        NewMenuEntry entry = new NewMenuEntry()
                .option(action.getOption())
                .target(target)
                .identifier(identifier)
                .opcode(MenuAction.CC_OP.getId())
                .param0(resolvedSlot)
                .param1(InterfaceID.Inventory.ITEMS)
                .itemId(action.getItemId());

        return new PreparedInventoryClick(entry, clickRect);
    }

    // =========================================================================
    // Scheduled Crystal Halberd Spec Orb & Synchronous Scattered Helpers
    // =========================================================================

    public void scheduleSpecOrbClick(
            Client client,
            ClientThread clientThread,
            DoomHumanizer humanizer,
            HelperHumanizationProfile profile,
            int delayMs,
            BooleanSupplier activeGuard,
            BooleanSupplier recheckStillValidOnClientThread)
    {
        if (client == null || humanizer == null)
        {
            return;
        }

        specGeneration.incrementAndGet();
        cancelFutureList(specFutures);
        final long myGen = specGeneration.get();

        scheduleOnLane(
                getOrCreatePrayerExecutor(),
                specFutures,
                specGeneration,
                myGen,
                delayMs,
                activeGuard,
                () -> {
                    PreparedWidgetClick prepared = coreInput.runOnClientThread(client, clientThread, () -> {
                        if (client.getGameState() != GameState.LOGGED_IN || !HelperPrayerDebouncer.isPlayerAlive(client))
                        {
                            return null;
                        }
                        if (recheckStillValidOnClientThread != null && !recheckStillValidOnClientThread.getAsBoolean())
                        {
                            return null;
                        }
                        int specOrbId = DoomPlugin.resolveSpecOrbComponentId(client);
                        Rectangle bounds = resolveMiscWidgetBounds(client, specOrbId);
                        Point pt = humanizer.sampleScatteredClickPoint(
                                bounds, "spec:orb", cursorPosSupplier.get(), profile);
                        Rectangle rect = DoomHumanizer.toNonFallbackClickRect(
                                pt, client.getCanvasWidth(), client.getCanvasHeight());
                        NewMenuEntry entry = new NewMenuEntry()
                                .option("Use")
                                .target("<col=00ff00>Special Attack</col>")
                                .identifier(1)
                                .opcode(MenuAction.CC_OP.getId())
                                .param0(-1)
                                .param1(specOrbId)
                                .itemId(-1);
                        return new PreparedWidgetClick(entry, rect);
                    });
                    if (prepared != null && isStillValid(specGeneration, myGen, activeGuard))
                    {
                        quickMenuInvoker.accept(prepared.entry, prepared.clickRect);
                    }
                },
                null
        );
    }

    /**
     * Serializes consumable clicks onto the single-threaded prayer executor so they never race
     * overhead switches on {@code Microbot.targetMenu} / {@code VirtualMouse}. Does NOT cancel
     * prior queued consumables so combo-eat sequences (Hard Food + Brew + Karambwan) execute FIFO.
     */
    public void scheduleConsumableAction(
            Client client,
            ClientThread clientThread,
            DoomHumanizer humanizer,
            HelperHumanizationProfile profile,
            int slot,
            int itemId,
            String option,
            String target,
            int defaultIdentifier,
            BooleanSupplier activeGuard,
            BooleanSupplier recheckStillValidOnClientThread)
    {
        if (client == null || humanizer == null || slot < 0 || itemId <= 0 || option == null || option.isEmpty())
        {
            return;
        }

        final long myGen = consumableGeneration.get();
        scheduleOnLane(
                getOrCreateAuxExecutor(),
                consumableFutures,
                consumableGeneration,
                myGen,
                0,
                activeGuard,
                () -> {
                    awaitNoOverheadPending();
                    if (!isStillValid(consumableGeneration, myGen, activeGuard))
                    {
                        return;
                    }
                    PreparedInventoryClick prepared = coreInput.runOnClientThread(client, clientThread, () -> {
                        if (client.getGameState() != GameState.LOGGED_IN || !HelperPrayerDebouncer.isPlayerAlive(client))
                        {
                            return null;
                        }
                        if (recheckStillValidOnClientThread != null && !recheckStillValidOnClientThread.getAsBoolean())
                        {
                            return null;
                        }
                        ItemContainer inv = client.getItemContainer(InventoryID.INV);
                        Item[] items = inv != null ? inv.getItems() : null;
                        int resolvedSlot = resolveSlotForItem(items, slot, itemId);
                        if (resolvedSlot < 0)
                        {
                            return null;
                        }
                        Widget invContainer = client.getWidget(InterfaceID.Inventory.ITEMS);
                        String[] widgetActions = null;
                        if (invContainer != null)
                        {
                            Widget[] children = invContainer.getDynamicChildren();
                            if (children != null && resolvedSlot < children.length && children[resolvedSlot] != null)
                            {
                                widgetActions = children[resolvedSlot].getActions();
                            }
                        }
                        ItemComposition comp = client.getItemDefinition(itemId);
                        String[] compActions = comp != null ? comp.getInventoryActions() : null;
                        int identifier = HelperClientInvoker.resolveInventoryCcOpIdentifier(
                                widgetActions, compActions, option, defaultIdentifier);

                        Rectangle bounds = resolveInventorySlotBounds(client, resolvedSlot);
                        Point pt = humanizer.sampleScatteredClickPoint(
                                bounds, "inv:" + resolvedSlot, cursorPosSupplier.get(), profile);
                        Rectangle clickRect = DoomHumanizer.toNonFallbackClickRect(
                                pt, client.getCanvasWidth(), client.getCanvasHeight());

                        NewMenuEntry entry = new NewMenuEntry()
                                .option(option)
                                .target(target != null ? target : "")
                                .identifier(identifier)
                                .opcode(MenuAction.CC_OP.getId())
                                .param0(resolvedSlot)
                                .param1(InterfaceID.Inventory.ITEMS)
                                .itemId(itemId);
                        return new PreparedInventoryClick(entry, clickRect);
                    });
                    if (prepared != null && isStillValid(consumableGeneration, myGen, activeGuard))
                    {
                        quickMenuInvoker.accept(prepared.entry, prepared.clickRect);
                    }
                },
                null
        );
    }

    /**
     * Serializes non-urgent spell/widget clicks (e.g. Death Charge) onto the single-threaded prayer
     * executor so they never race overhead switches on {@code Microbot.targetMenu} / {@code VirtualMouse}.
     */
    public void scheduleWidgetAction(
            Client client,
            ClientThread clientThread,
            DoomHumanizer humanizer,
            HelperHumanizationProfile profile,
            int componentId,
            int identifier,
            String option,
            String target,
            BooleanSupplier activeGuard,
            BooleanSupplier recheckStillValidOnClientThread)
    {
        if (client == null || humanizer == null || componentId <= 0 || option == null || option.isEmpty())
        {
            return;
        }

        widgetActionGeneration.incrementAndGet();
        cancelFutureList(widgetActionFutures);
        final long myGen = widgetActionGeneration.get();

        scheduleOnLane(
                getOrCreateAuxExecutor(),
                widgetActionFutures,
                widgetActionGeneration,
                myGen,
                0,
                activeGuard,
                () -> {
                    awaitNoOverheadPending();
                    if (!isStillValid(widgetActionGeneration, myGen, activeGuard))
                    {
                        return;
                    }
                    PreparedWidgetClick prepared = coreInput.runOnClientThread(client, clientThread, () -> {
                        if (client.getGameState() != GameState.LOGGED_IN || !HelperPrayerDebouncer.isPlayerAlive(client))
                        {
                            return null;
                        }
                        if (recheckStillValidOnClientThread != null && !recheckStillValidOnClientThread.getAsBoolean())
                        {
                            return null;
                        }
                        Rectangle bounds = resolveMiscWidgetBounds(client, componentId);
                        Point pt = humanizer.sampleScatteredClickPoint(
                                bounds, "widget:" + componentId, cursorPosSupplier.get(), profile);
                        Rectangle clickRect = DoomHumanizer.toNonFallbackClickRect(
                                pt, client.getCanvasWidth(), client.getCanvasHeight());
                        NewMenuEntry entry = new NewMenuEntry()
                                .option(option)
                                .target(target != null ? target : "")
                                .identifier(identifier)
                                .opcode(MenuAction.CC_OP.getId())
                                .param0(-1)
                                .param1(componentId)
                                .itemId(-1);
                        return new PreparedWidgetClick(entry, clickRect);
                    });
                    if (prepared != null && isStillValid(widgetActionGeneration, myGen, activeGuard))
                    {
                        quickMenuInvoker.accept(prepared.entry, prepared.clickRect);
                    }
                },
                null
        );
    }

    /**
     * Client-thread synchronous scattered click for latency-critical consumables (e.g. combo eats).
     */
    public boolean invokeImmediateScatteredInventoryAction(
            Client client,
            DoomHumanizer humanizer,
            HelperHumanizationProfile profile,
            int slot,
            int itemId,
            String option,
            String target,
            int defaultIdentifier)
    {
        if (client == null || humanizer == null || slot < 0 || itemId <= 0 || option == null || option.isEmpty())
        {
            return false;
        }

        Widget invContainer = client.getWidget(InterfaceID.Inventory.ITEMS);
        String[] widgetActions = null;
        if (invContainer != null)
        {
            Widget[] children = invContainer.getDynamicChildren();
            if (children != null && slot < children.length && children[slot] != null)
            {
                widgetActions = children[slot].getActions();
            }
        }
        ItemComposition comp = client.getItemDefinition(itemId);
        String[] compActions = comp != null ? comp.getInventoryActions() : null;
        int identifier = HelperClientInvoker.resolveInventoryCcOpIdentifier(
                widgetActions, compActions, option, defaultIdentifier);

        Rectangle bounds = resolveInventorySlotBounds(client, slot);
        Point pt = humanizer.sampleScatteredClickPoint(bounds, "inv:" + slot, cursorPosSupplier.get(), profile);
        Rectangle clickRect = DoomHumanizer.toNonFallbackClickRect(
                pt, client.getCanvasWidth(), client.getCanvasHeight());

        NewMenuEntry entry = new NewMenuEntry()
                .option(option)
                .target(target != null ? target : "")
                .identifier(identifier)
                .opcode(MenuAction.CC_OP.getId())
                .param0(slot)
                .param1(InterfaceID.Inventory.ITEMS)
                .itemId(itemId);

        quickMenuInvoker.accept(entry, clickRect);
        return true;
    }

    /**
     * Client-thread synchronous scattered click for non-delayed spell/widget casts (e.g. Death Charge).
     */
    public boolean invokeImmediateScatteredWidgetOp(
            Client client,
            DoomHumanizer humanizer,
            HelperHumanizationProfile profile,
            int componentId,
            int identifier,
            String option,
            String target)
    {
        if (client == null || humanizer == null || componentId <= 0 || option == null || option.isEmpty())
        {
            return false;
        }
        Rectangle bounds = resolveMiscWidgetBounds(client, componentId);
        Point pt = humanizer.sampleScatteredClickPoint(
                bounds, "widget:" + componentId, cursorPosSupplier.get(), profile);
        Rectangle clickRect = DoomHumanizer.toNonFallbackClickRect(
                pt, client.getCanvasWidth(), client.getCanvasHeight());

        NewMenuEntry entry = new NewMenuEntry()
                .option(option)
                .target(target != null ? target : "")
                .identifier(identifier)
                .opcode(MenuAction.CC_OP.getId())
                .param0(-1)
                .param1(componentId)
                .itemId(-1);

        quickMenuInvoker.accept(entry, clickRect);
        return true;
    }

    // =========================================================================
    // Internal Scheduling & Inventory Helpers
    // =========================================================================

    private void scheduleOnLane(
            ScheduledExecutorService executor,
            List<ScheduledFuture<?>> futures,
            AtomicLong genCounter,
            long expectedGen,
            int delayMs,
            BooleanSupplier activeGuard,
            Runnable task,
            Runnable onFinally)
    {
        if (synchronousTestMode)
        {
            try
            {
                if (delayMs > 0)
                {
                    sleeper.accept(delayMs);
                }
                if (isStillValid(genCounter, expectedGen, activeGuard))
                {
                    task.run();
                }
            }
            finally
            {
                if (onFinally != null)
                {
                    onFinally.run();
                }
            }
            return;
        }

        Runnable wrapped = () -> {
            try
            {
                if (!isStillValid(genCounter, expectedGen, activeGuard))
                {
                    return;
                }
                task.run();
            }
            finally
            {
                if (onFinally != null)
                {
                    onFinally.run();
                }
            }
        };

        pruneCompleted(futures);
        try
        {
            ScheduledFuture<?> future = executor.schedule(wrapped, Math.max(0, delayMs), TimeUnit.MILLISECONDS);
            futures.add(future);
        }
        catch (RejectedExecutionException ignored)
        {
            if (onFinally != null)
            {
                onFinally.run();
            }
        }
    }

    private boolean isStillValid(AtomicLong genCounter, long expectedGen, BooleanSupplier activeGuard)
    {
        if (genCounter.get() != expectedGen || pausedSupplier.getAsBoolean() || Thread.currentThread().isInterrupted())
        {
            return false;
        }
        return activeGuard == null || activeGuard.getAsBoolean();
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

    private static int countEmptyInventorySlots(Item[] items)
    {
        if (items == null)
        {
            return 28;
        }
        int occupied = 0;
        for (Item item : items)
        {
            if (item != null && item.getId() > 0)
            {
                occupied++;
            }
        }
        return Math.max(0, 28 - occupied);
    }

    private static final class PreparedInventoryClick
    {
        final NewMenuEntry entry;
        final Rectangle clickRect;

        PreparedInventoryClick(NewMenuEntry entry, Rectangle clickRect)
        {
            this.entry = entry;
            this.clickRect = clickRect;
        }
    }

    private static final class PreparedWidgetClick
    {
        final NewMenuEntry entry;
        final Rectangle clickRect;

        PreparedWidgetClick(NewMenuEntry entry, Rectangle clickRect)
        {
            this.entry = entry;
            this.clickRect = clickRect;
        }
    }
}
