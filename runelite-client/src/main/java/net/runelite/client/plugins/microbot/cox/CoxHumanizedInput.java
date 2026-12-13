package net.runelite.client.plugins.microbot.cox;

import net.runelite.api.Client;
import net.runelite.api.MenuAction;
import net.runelite.api.Point;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.plugins.microbot.Microbot;
import net.runelite.client.plugins.microbot.ScriptPauseController;
import net.runelite.client.plugins.microbot.helpercommon.HelperHumanizationProfile;
import net.runelite.client.plugins.microbot.helpercommon.HelperHumanizedInput;
import net.runelite.client.plugins.microbot.util.menu.NewMenuEntry;
import net.runelite.client.plugins.microbot.util.prayer.Rs2PrayerEnum;

import java.awt.Rectangle;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.LongConsumer;
import java.util.function.Supplier;

/**
 * Dual-lane off-client-thread humanized micro-assist dispatcher for Chambers of Xeric.
 * Keeps urgent prayer toggles on {@code prayerExecutor} and staggered gear switches,
 * consumables, and thrall casts on {@code actionExecutor}, always invoking via
 * {@link Microbot#doInvokeQuick(NewMenuEntry, Rectangle)} with scattered widget bounds so
 * the player's real mouse cursor is never hijacked.
 */
public final class CoxHumanizedInput
{
    private final HelperHumanizedInput coreInput = new HelperHumanizedInput("cox-humanizer-core");

    private final AtomicLong overheadGeneration = new AtomicLong(0L);
    private final AtomicLong offensiveGeneration = new AtomicLong(0L);
    private final AtomicLong gearGeneration = new AtomicLong(0L);
    private final AtomicLong consumableGeneration = new AtomicLong(0L);

    private final List<ScheduledFuture<?>> overheadFutures = new CopyOnWriteArrayList<>();
    private final List<ScheduledFuture<?>> offensiveFutures = new CopyOnWriteArrayList<>();
    private final List<ScheduledFuture<?>> gearFutures = new CopyOnWriteArrayList<>();
    private final List<ScheduledFuture<?>> consumableFutures = new CopyOnWriteArrayList<>();

    private final Map<Integer, Rectangle> cachedInventorySlotBounds = new ConcurrentHashMap<>();
    private final Map<Integer, Rectangle> cachedPrayerBounds = new ConcurrentHashMap<>();

    private final Object executorLock = new Object();
    private volatile ScheduledExecutorService prayerExecutor;
    private volatile ScheduledExecutorService actionExecutor;

    private volatile boolean synchronousTestMode;
    private volatile BiConsumer<NewMenuEntry, Rectangle> quickMenuInvoker = Microbot::doInvokeQuick;
    private volatile BooleanSupplier pausedSupplier = ScriptPauseController::isPaused;
    private volatile Supplier<Point> cursorPosSupplier = () ->
    {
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
    private volatile LongConsumer sleeper = CoxHumanizedInput::sleepUninterruptibly;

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
    // Test Seams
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
            Widget[] children = invContainer.getDynamicChildren();
            if (children != null)
            {
                for (int slot = 0; slot < Math.min(28, children.length); slot++)
                {
                    Widget child = children[slot];
                    if (child != null && !child.isHidden())
                    {
                        Rectangle b = validBounds(child.getBounds());
                        if (b != null)
                        {
                            cachedInventorySlotBounds.put(slot, b);
                        }
                    }
                }
            }
        }
        for (Rs2PrayerEnum prayer : new Rs2PrayerEnum[]{
                Rs2PrayerEnum.PROTECT_MAGIC,
                Rs2PrayerEnum.PROTECT_RANGE,
                Rs2PrayerEnum.PROTECT_MELEE,
                Rs2PrayerEnum.PIETY,
                Rs2PrayerEnum.RIGOUR,
                Rs2PrayerEnum.AUGURY
        })
        {
            Widget w = client.getWidget(prayer.getIndex());
            if (w != null && !w.isHidden())
            {
                Rectangle b = validBounds(w.getBounds());
                if (b != null)
                {
                    cachedPrayerBounds.put(prayer.getIndex(), b);
                }
            }
        }
    }

    public void clearWidgetBoundsCache()
    {
        cachedInventorySlotBounds.clear();
        cachedPrayerBounds.clear();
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
                    Rectangle live = validBounds(children[slot].getBounds());
                    if (live != null)
                    {
                        cachedInventorySlotBounds.put(slot, live);
                        return live;
                    }
                }
            }
            Rectangle cached = cachedInventorySlotBounds.get(slot);
            if (cached != null)
            {
                return cached;
            }
        }
        int col = Math.max(0, slot) % 4;
        int row = Math.max(0, slot) / 4;
        return new Rectangle(562 + col * 42, 213 + row * 36, 32, 32);
    }

    public Rectangle resolvePrayerBounds(Client client, Rs2PrayerEnum prayer)
    {
        if (client != null && prayer != null)
        {
            Widget w = client.getWidget(prayer.getIndex());
            if (w != null)
            {
                Rectangle live = validBounds(w.getBounds());
                if (live != null)
                {
                    cachedPrayerBounds.put(prayer.getIndex(), live);
                    return live;
                }
            }
            Rectangle cached = cachedPrayerBounds.get(prayer.getIndex());
            if (cached != null)
            {
                return cached;
            }
        }
        return new Rectangle(600, 320, 28, 28);
    }

    private static Rectangle validBounds(Rectangle b)
    {
        if (b == null || b.width < 8 || b.height < 8 || b.x <= 1 || b.y <= 1)
        {
            return null;
        }
        return new Rectangle(b);
    }

    // =========================================================================
    // Cancellation & Shutdown
    // =========================================================================

    public void cancelPending()
    {
        overheadGeneration.incrementAndGet();
        offensiveGeneration.incrementAndGet();
        gearGeneration.incrementAndGet();
        consumableGeneration.incrementAndGet();

        cancelFutures(overheadFutures);
        cancelFutures(offensiveFutures);
        cancelFutures(gearFutures);
        cancelFutures(consumableFutures);
        coreInput.cancelPending(false);
    }

    public void shutdown()
    {
        cancelPending();
        coreInput.shutdown();
        clearWidgetBoundsCache();
        synchronized (executorLock)
        {
            if (prayerExecutor != null)
            {
                prayerExecutor.shutdownNow();
                prayerExecutor = null;
            }
            if (actionExecutor != null)
            {
                actionExecutor.shutdownNow();
                actionExecutor = null;
            }
        }
    }

    // =========================================================================
    // Scheduled Quick Invocations (No Cursor Hijack)
    // =========================================================================

    public void schedulePrayerTask(boolean urgentOverhead, int delayMs, BooleanSupplier activeGuard, Runnable task)
    {
        if (task == null)
        {
            return;
        }
        AtomicLong genCounter = urgentOverhead ? overheadGeneration : offensiveGeneration;
        List<ScheduledFuture<?>> list = urgentOverhead ? overheadFutures : offensiveFutures;
        long myGen = genCounter.incrementAndGet();
        cancelFutures(list);
        scheduleOnLane(getOrCreatePrayerExecutor(), list, genCounter, myGen, delayMs, activeGuard, task);
    }

    public void scheduleGearSwitch(
            Client client,
            CoxHumanizer humanizer,
            HelperHumanizationProfile profile,
            boolean staggerSwitches,
            List<CoxGearSwitcher.EquipAction> actions,
            BooleanSupplier activeGuard)
    {
        if (actions == null || actions.isEmpty())
        {
            return;
        }
        long myGen = gearGeneration.incrementAndGet();
        cancelFutures(gearFutures);

        int cumulativeDelayMs = 0;
        for (int i = 0; i < actions.size(); i++)
        {
            CoxGearSwitcher.EquipAction action = actions.get(i);
            if (staggerSwitches && humanizer != null && profile != null && profile.isEnabled())
            {
                cumulativeDelayMs += humanizer.sampleGearItemStaggerMs(profile, i);
            }
            final int dispatchDelay = cumulativeDelayMs;
            scheduleOnLane(getOrCreateActionExecutor(), gearFutures, gearGeneration, myGen, dispatchDelay, activeGuard, () ->
            {
                Rectangle rawBounds = resolveInventorySlotBounds(client, action.getSlot());
                Rectangle bounds = humanizer != null
                        ? humanizer.sampleClickBounds(
                        "gear:" + action.getSlot(),
                        rawBounds,
                        cursorPosSupplier.get(),
                        profile,
                        client != null ? client.getCanvasWidth() : 0,
                        client != null ? client.getCanvasHeight() : 0)
                        : rawBounds;

                NewMenuEntry entry = new NewMenuEntry()
                        .option(action.getOption())
                        .target("<col=ff9040>" + action.getItemName() + "</col>")
                        .identifier(action.getIdentifier())
                        .opcode(MenuAction.CC_OP.getId())
                        .param0(action.getSlot())
                        .param1(InterfaceID.Inventory.ITEMS)
                        .itemId(action.getItemId());
                quickMenuInvoker.accept(entry, bounds);
            });
        }
    }

    public void scheduleInventoryAction(
            Client client,
            CoxHumanizer humanizer,
            HelperHumanizationProfile profile,
            int slot,
            int itemId,
            String itemName,
            String option,
            int identifier,
            int delayMs,
            BooleanSupplier activeGuard)
    {
        if (slot < 0 || itemId <= 0 || option == null)
        {
            return;
        }
        long myGen = consumableGeneration.incrementAndGet();
        cancelFutures(consumableFutures);

        scheduleOnLane(getOrCreateActionExecutor(), consumableFutures, consumableGeneration, myGen, delayMs, activeGuard, () ->
        {
            Rectangle rawBounds = resolveInventorySlotBounds(client, slot);
            Rectangle bounds = humanizer != null
                    ? humanizer.sampleClickBounds(
                    "inv:" + slot,
                    rawBounds,
                    cursorPosSupplier.get(),
                    profile,
                    client != null ? client.getCanvasWidth() : 0,
                    client != null ? client.getCanvasHeight() : 0)
                    : rawBounds;

            NewMenuEntry entry = new NewMenuEntry()
                    .option(option)
                    .target("<col=ff9040>" + (itemName != null ? itemName : "") + "</col>")
                    .identifier(identifier)
                    .opcode(MenuAction.CC_OP.getId())
                    .param0(slot)
                    .param1(InterfaceID.Inventory.ITEMS)
                    .itemId(itemId);
            quickMenuInvoker.accept(entry, bounds);
        });
    }

    public void scheduleSpellCast(
            Client client,
            CoxHumanizer humanizer,
            HelperHumanizationProfile profile,
            int componentId,
            String spellName,
            int delayMs,
            BooleanSupplier activeGuard)
    {
        if (componentId <= 0 || spellName == null)
        {
            return;
        }
        long myGen = consumableGeneration.incrementAndGet();
        cancelFutures(consumableFutures);

        scheduleOnLane(getOrCreateActionExecutor(), consumableFutures, consumableGeneration, myGen, delayMs, activeGuard, () ->
        {
            Rectangle rawBounds = new Rectangle(600, 300, 24, 24);
            if (client != null)
            {
                Widget w = client.getWidget(componentId);
                if (w != null && !w.isHidden() && w.getBounds() != null
                        && w.getBounds().width > 0 && w.getBounds().height > 0)
                {
                    rawBounds = w.getBounds();
                }
            }
            Rectangle bounds = humanizer != null
                    ? humanizer.sampleClickBounds(
                    "spell:" + componentId,
                    rawBounds,
                    cursorPosSupplier.get(),
                    profile,
                    client != null ? client.getCanvasWidth() : 0,
                    client != null ? client.getCanvasHeight() : 0)
                    : rawBounds;

            NewMenuEntry entry = new NewMenuEntry()
                    .option("Cast")
                    .target("<col=00ff00>" + spellName + "</col>")
                    .identifier(1)
                    .opcode(MenuAction.CC_OP.getId())
                    .param0(-1)
                    .param1(componentId)
                    .itemId(-1);
            quickMenuInvoker.accept(entry, bounds);
        });
    }

    private void scheduleOnLane(
            ScheduledExecutorService executor,
            List<ScheduledFuture<?>> futures,
            AtomicLong genCounter,
            long expectedGen,
            int delayMs,
            BooleanSupplier activeGuard,
            Runnable task)
    {
        Runnable wrapped = () ->
        {
            if (genCounter.get() != expectedGen)
            {
                return;
            }
            if (pausedSupplier.getAsBoolean())
            {
                return;
            }
            if (activeGuard != null && !activeGuard.getAsBoolean())
            {
                return;
            }
            task.run();
        };

        if (synchronousTestMode)
        {
            if (delayMs > 0)
            {
                sleeper.accept(delayMs);
            }
            wrapped.run();
            return;
        }

        ScheduledFuture<?> future = executor.schedule(wrapped, Math.max(0, delayMs), TimeUnit.MILLISECONDS);
        futures.add(future);
    }

    private static void cancelFutures(List<ScheduledFuture<?>> list)
    {
        for (ScheduledFuture<?> f : list)
        {
            if (f != null && !f.isDone())
            {
                f.cancel(false);
            }
        }
        list.clear();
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
                prayerExecutor = Executors.newSingleThreadScheduledExecutor(r ->
                {
                    Thread t = new Thread(r, "cox-humanizer-prayer");
                    t.setDaemon(true);
                    return t;
                });
            }
            return prayerExecutor;
        }
    }

    private ScheduledExecutorService getOrCreateActionExecutor()
    {
        ScheduledExecutorService exec = actionExecutor;
        if (exec != null && !exec.isShutdown())
        {
            return exec;
        }
        synchronized (executorLock)
        {
            if (actionExecutor == null || actionExecutor.isShutdown())
            {
                actionExecutor = Executors.newSingleThreadScheduledExecutor(r ->
                {
                    Thread t = new Thread(r, "cox-humanizer-action");
                    t.setDaemon(true);
                    return t;
                });
            }
            return actionExecutor;
        }
    }
}
