package net.runelite.client.plugins.microbot.helpercommon;

import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.ItemComposition;
import net.runelite.api.MenuAction;
import net.runelite.api.Point;
import net.runelite.api.Skill;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.plugins.microbot.Microbot;
import net.runelite.client.plugins.microbot.ScriptPauseController;
import net.runelite.client.plugins.microbot.util.menu.NewMenuEntry;
import net.runelite.client.plugins.microbot.util.prayer.Rs2PrayerEnum;

import java.awt.Rectangle;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.LongConsumer;
import java.util.function.Supplier;

/**
 * Shared dual-lane off-client-thread dispatcher for humanized silent micro-assists.
 * <p>
 * Keeps urgent prayer toggles on {@code prayerExecutor} and staggered gear switches,
 * consumables, and utility spells on {@code actionExecutor}. Always invokes through
 * {@link Microbot#doInvokeQuick(NewMenuEntry, Rectangle)} with cached widget bounds and
 * non-repeating anisotropic click scatter so the player's real mouse cursor is never hijacked.
 */
public final class HelperMicroAssistDispatcher
{
    public static final int RECENT_CLICK_HISTORY_LIMIT = 6;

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

    private static final int[] SPEC_ORB_WIDGET_IDS = {
            InterfaceID.Orbs.SPECBUTTON,
            InterfaceID.OrbsNomap.SPECBUTTON,
            InterfaceID.Orbs.SPECENERGY_BACKING
    };

    private static final int[] SIDE_PANEL_WIDGET_IDS = {
            InterfaceID.ToplevelOsrsStretch.SIDE_MENU,
            InterfaceID.ToplevelPreEoc.SIDE_CONTAINER,
            InterfaceID.Toplevel.SIDE_PANELS
    };

    private final String threadPrefix;
    private final HelperHumanizedInput coreInput;

    private final AtomicLong overheadGeneration = new AtomicLong(0L);
    private final AtomicLong offensiveGeneration = new AtomicLong(0L);
    private final AtomicLong postKillGeneration = new AtomicLong(0L);
    private final AtomicLong gearGeneration = new AtomicLong(0L);
    private final AtomicLong consumableGeneration = new AtomicLong(0L);
    private final AtomicLong specGeneration = new AtomicLong(0L);

    private final List<ScheduledFuture<?>> overheadFutures = new CopyOnWriteArrayList<>();
    private final List<ScheduledFuture<?>> offensiveFutures = new CopyOnWriteArrayList<>();
    private final List<ScheduledFuture<?>> postKillFutures = new CopyOnWriteArrayList<>();
    private final List<ScheduledFuture<?>> gearFutures = new CopyOnWriteArrayList<>();
    private final List<ScheduledFuture<?>> consumableFutures = new CopyOnWriteArrayList<>();
    private final List<ScheduledFuture<?>> specFutures = new CopyOnWriteArrayList<>();

    private final Object executorLock = new Object();
    private volatile ScheduledExecutorService prayerExecutor;
    private volatile ScheduledExecutorService actionExecutor;

    private volatile Rs2PrayerEnum pendingOverheadPrayer;
    private volatile AtomicBoolean pendingOverheadExecuted;

    private final Map<Integer, Rectangle> cachedPrayerBounds = new ConcurrentHashMap<>();
    private final Map<Integer, Rectangle> cachedInventorySlotBounds = new ConcurrentHashMap<>();
    private final Map<Integer, Rectangle> cachedMiscWidgetBounds = new ConcurrentHashMap<>();
    private volatile Rectangle cachedSidePanelBounds;

    private final Object clickHistoryLock = new Object();
    private final Map<String, Deque<Point>> recentClicksByTarget = new HashMap<>();
    private Point lastGlobalClickPoint;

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
    private volatile LongConsumer sleeper = HelperMicroAssistDispatcher::sleepUninterruptibly;

    public HelperMicroAssistDispatcher()
    {
        this("helper-micro-assist");
    }

    public HelperMicroAssistDispatcher(String threadPrefix)
    {
        this.threadPrefix = (threadPrefix == null || threadPrefix.trim().isEmpty())
                ? "helper-micro-assist"
                : threadPrefix.trim();
        this.coreInput = new HelperHumanizedInput(this.threadPrefix + "-core");
    }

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
    // Widget Bounds Cache & Geometric Estimation (Client Thread)
    // =========================================================================

    public void refreshWidgetBoundsCache(Client client, int... extraWidgetIds)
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

        for (int componentId : SPEC_ORB_WIDGET_IDS)
        {
            cacheWidgetBoundsIfVisible(client, componentId);
        }

        if (extraWidgetIds != null)
        {
            for (int componentId : extraWidgetIds)
            {
                if (componentId > 0)
                {
                    cacheWidgetBoundsIfVisible(client, componentId);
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

    private void cacheWidgetBoundsIfVisible(Client client, int componentId)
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

    public void clearWidgetBoundsCache()
    {
        cachedPrayerBounds.clear();
        cachedInventorySlotBounds.clear();
        cachedMiscWidgetBounds.clear();
        cachedSidePanelBounds = null;
    }

    public Rectangle resolvePrayerBounds(Client client, Rs2PrayerEnum prayer)
    {
        if (client != null && prayer != null)
        {
            Widget w = client.getWidget(prayer.getIndex());
            if (w != null && !w.isHidden())
            {
                Rectangle live = validBounds(client, w.getBounds());
                if (live != null)
                {
                    cachedPrayerBounds.put(prayer.getIndex(), live);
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
                    estimatePrayerSlotBounds(prayer, resolveSidePanelBounds(client))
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
            if (invContainer != null && !invContainer.isHidden())
            {
                Widget[] children = invContainer.getDynamicChildren();
                if (children != null && slot < children.length && children[slot] != null && !children[slot].isHidden())
                {
                    Rectangle live = validBounds(client, children[slot].getBounds());
                    if (live != null)
                    {
                        cachedInventorySlotBounds.put(slot, live);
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
                    estimateInventorySlotBounds(slot, resolveSidePanelBounds(client))
            );
            if (estimated != null && estimated.width >= 8 && estimated.height >= 8)
            {
                return estimated;
            }
        }
        return canvasSafeFallbackRect(client);
    }

    public Rectangle resolveWidgetBounds(Client client, int componentId)
    {
        if (client != null && componentId > 0)
        {
            Widget w = client.getWidget(componentId);
            if (w != null && !w.isHidden())
            {
                Rectangle live = validBounds(client, w.getBounds());
                if (live != null)
                {
                    cachedMiscWidgetBounds.put(componentId, live);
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

    public static int resolveSpecOrbComponentId(Client client)
    {
        if (client != null)
        {
            Widget orbsSpec = client.getWidget(InterfaceID.Orbs.SPECBUTTON);
            if (hasVisibleNonEmptyAction(orbsSpec))
            {
                return InterfaceID.Orbs.SPECBUTTON;
            }
            Widget nomapSpec = client.getWidget(InterfaceID.OrbsNomap.SPECBUTTON);
            if (hasVisibleNonEmptyAction(nomapSpec))
            {
                return InterfaceID.OrbsNomap.SPECBUTTON;
            }
        }
        return InterfaceID.Orbs.SPECENERGY_BACKING;
    }

    private static boolean hasVisibleNonEmptyAction(Widget widget)
    {
        if (widget == null || widget.isHidden() || widget.getActions() == null)
        {
            return false;
        }
        for (String action : widget.getActions())
        {
            if (action != null && !action.trim().isEmpty())
            {
                return true;
            }
        }
        return false;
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

    public static Rectangle estimatePrayerSlotBounds(Rs2PrayerEnum prayer, Rectangle sidePanelBounds)
    {
        if (prayer == null)
        {
            return null;
        }
        int gridIdx = prayerGridIndex(prayer);
        int col = gridIdx % 5;
        int row = gridIdx / 5;

        int panelX = (sidePanelBounds != null && sidePanelBounds.width >= 140) ? sidePanelBounds.x : 552;
        int panelY = (sidePanelBounds != null && sidePanelBounds.height >= 200) ? sidePanelBounds.y : 210;
        int panelW = (sidePanelBounds != null && sidePanelBounds.width >= 140) ? sidePanelBounds.width : 190;
        int panelH = (sidePanelBounds != null && sidePanelBounds.height >= 200) ? sidePanelBounds.height : 252;

        int cellW = Math.max(24, panelW / 5);
        int cellH = Math.max(24, panelH / 6);
        int x = panelX + col * cellW + Math.max(1, (cellW - 28) / 2);
        int y = panelY + row * cellH + Math.max(1, (cellH - 28) / 2);
        return new Rectangle(Math.max(2, x), Math.max(2, y), Math.max(18, cellW - 4), Math.max(18, cellH - 4));
    }

    public static Rectangle estimateInventorySlotBounds(int slot, Rectangle sidePanelBounds)
    {
        int clampedSlot = HelperHumanizer.clampInt(slot, 0, 27);
        Map<Integer, Point> centers = HelperHumanizer.buildDefaultInventorySlotCenters(sidePanelBounds);
        Point center = HelperHumanizer.resolveSlotCenter(clampedSlot, centers);
        int x = Math.max(2, center.getX() - 16);
        int y = Math.max(2, center.getY() - 16);
        return new Rectangle(x, y, 32, 32);
    }

    private static int prayerGridIndex(Rs2PrayerEnum prayer)
    {
        switch (prayer)
        {
            case THICK_SKIN:
                return 0;
            case BURST_STRENGTH:
                return 1;
            case CLARITY_THOUGHT:
                return 2;
            case SHARP_EYE:
                return 3;
            case MYSTIC_WILL:
                return 4;
            case ROCK_SKIN:
                return 5;
            case SUPERHUMAN_STRENGTH:
                return 6;
            case IMPROVED_REFLEXES:
                return 7;
            case RAPID_RESTORE:
                return 8;
            case RAPID_HEAL:
                return 9;
            case PROTECT_ITEM:
                return 10;
            case HAWK_EYE:
                return 11;
            case MYSTIC_LORE:
                return 12;
            case STEEL_SKIN:
                return 13;
            case ULTIMATE_STRENGTH:
                return 14;
            case INCREDIBLE_REFLEXES:
                return 15;
            case PROTECT_MAGIC:
                return 16;
            case PROTECT_RANGE:
                return 17;
            case PROTECT_MELEE:
                return 18;
            case EAGLE_EYE:
            case DEAD_EYE:
                return 19;
            case MYSTIC_MIGHT:
            case MYSTIC_VIGOUR:
                return 20;
            case RETRIBUTION:
                return 21;
            case REDEMPTION:
                return 22;
            case SMITE:
                return 23;
            case PRESERVE:
                return 24;
            case CHIVALRY:
                return 25;
            case PIETY:
                return 26;
            case RIGOUR:
                return 27;
            case AUGURY:
                return 28;
            default:
                return 17;
        }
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
    // Non-Repeating Anisotropic Click Scatter
    // =========================================================================

    public void resetClickHistory()
    {
        synchronized (clickHistoryLock)
        {
            recentClicksByTarget.clear();
            lastGlobalClickPoint = null;
        }
    }

    public Point sampleScatteredClickPoint(
            HelperHumanizer humanizer,
            Rectangle widgetBounds,
            String targetKey,
            Point cursorPos,
            HelperHumanizationProfile profile)
    {
        if (widgetBounds == null || widgetBounds.width <= 0 || widgetBounds.height <= 0)
        {
            return null;
        }

        int insetX = Math.min(3, Math.max(0, (widgetBounds.width - 6) / 2));
        int insetY = Math.min(3, Math.max(0, (widgetBounds.height - 6) / 2));

        int rawX = widgetBounds.x + insetX;
        int rawY = widgetBounds.y + insetY;
        int rawW = Math.max(1, widgetBounds.width - insetX * 2);
        int rawH = Math.max(1, widgetBounds.height - insetY * 2);

        int safeX = Math.max(2, rawX);
        int safeY = Math.max(2, rawY);
        int safeW = Math.max(1, (rawX + rawW) - safeX);
        int safeH = Math.max(1, (rawY + rawH) - safeY);
        Rectangle insetRect = new Rectangle(safeX, safeY, safeW, safeH);

        if (humanizer == null || profile == null || !profile.isEnabled())
        {
            int cx = HelperHumanizer.clampInt((int) Math.round(insetRect.getCenterX()),
                    insetRect.x, insetRect.x + Math.max(0, insetRect.width - 1));
            int cy = HelperHumanizer.clampInt((int) Math.round(insetRect.getCenterY()),
                    insetRect.y, insetRect.y + Math.max(0, insetRect.height - 1));
            return new Point(cx, cy);
        }

        synchronized (clickHistoryLock)
        {
            String key = targetKey != null ? targetKey : "__default__";
            Deque<Point> history = recentClicksByTarget.computeIfAbsent(key, k -> new ArrayDeque<>());
            Point prevForTarget = history.peekLast();

            double minSepPx = Math.min(
                    profile == HelperHumanizationProfile.CAREFUL ? 4.0 : 3.5,
                    Math.min(insetRect.width, insetRect.height) * 0.35
            );

            Point chosen = null;
            boolean allowLargeSep = insetRect.width >= 4 && insetRect.height >= 4;

            for (int attempt = 0; attempt < 16; attempt++)
            {
                Point sampled = humanizer.sampleGaussianPointInRect(insetRect, cursorPos, profile);
                if (sampled == null)
                {
                    break;
                }
                int px = HelperHumanizer.clampInt(sampled.getX(), insetRect.x, insetRect.x + insetRect.width - 1);
                int py = HelperHumanizer.clampInt(sampled.getY(), insetRect.y, insetRect.y + insetRect.height - 1);
                Point candidate = new Point(px, py);

                if (candidate.equals(lastGlobalClickPoint) || history.contains(candidate))
                {
                    continue;
                }
                if (allowLargeSep && prevForTarget != null
                        && HelperHumanizer.distanceBetween(candidate, prevForTarget) < minSepPx)
                {
                    continue;
                }
                chosen = candidate;
                break;
            }

            if (chosen == null)
            {
                Random rng = humanizer.getRandom();
                for (int attempt = 0; attempt < 12; attempt++)
                {
                    int px = insetRect.x + rng.nextInt(insetRect.width);
                    int py = insetRect.y + rng.nextInt(insetRect.height);
                    Point candidate = new Point(px, py);
                    if (!candidate.equals(lastGlobalClickPoint) && !candidate.equals(prevForTarget))
                    {
                        chosen = candidate;
                        break;
                    }
                }
            }

            if (chosen == null)
            {
                Random rng = humanizer.getRandom();
                int px = insetRect.x + (insetRect.width > 1 ? rng.nextInt(insetRect.width) : 0);
                int py = insetRect.y + (insetRect.height > 1 ? rng.nextInt(insetRect.height) : 0);
                Point candidate = new Point(px, py);
                if (prevForTarget != null && candidate.equals(prevForTarget))
                {
                    if (insetRect.width > 1)
                    {
                        px = (px == insetRect.x) ? insetRect.x + insetRect.width - 1 : insetRect.x;
                    }
                    else if (insetRect.height > 1)
                    {
                        py = (py == insetRect.y) ? insetRect.y + insetRect.height - 1 : insetRect.y;
                    }
                    candidate = new Point(px, py);
                }
                chosen = candidate;
            }

            if (history.size() >= RECENT_CLICK_HISTORY_LIMIT)
            {
                history.pollFirst();
            }
            history.addLast(chosen);
            lastGlobalClickPoint = chosen;
            return chosen;
        }
    }

    public Rectangle sampleClickBounds(
            HelperHumanizer humanizer,
            String targetKey,
            Rectangle widgetBounds,
            HelperHumanizationProfile profile,
            int canvasWidth,
            int canvasHeight)
    {
        Point pt = sampleScatteredClickPoint(humanizer, widgetBounds, targetKey, cursorPosSupplier.get(), profile);
        return toNonFallbackClickRect(pt, canvasWidth, canvasHeight);
    }

    public static Rectangle toNonFallbackClickRect(Point pt, int canvasWidth, int canvasHeight)
    {
        if (pt == null)
        {
            return new Rectangle(40, 40, 1, 1);
        }
        int x = canvasWidth > 5
                ? HelperHumanizer.clampInt(pt.getX(), 2, canvasWidth - 3)
                : Math.max(2, pt.getX());
        int y = canvasHeight > 5
                ? HelperHumanizer.clampInt(pt.getY(), 2, canvasHeight - 3)
                : Math.max(2, pt.getY());
        return new Rectangle(x, y, 1, 1);
    }

    // =========================================================================
    // Micro-Assist Delay Samplers
    // =========================================================================

    public static int sampleOverheadDelayMs(
            HelperHumanizer humanizer,
            HelperHumanizationProfile profile,
            int maxSafeDelayMs)
    {
        if (humanizer == null || profile == null || !profile.isEnabled() || maxSafeDelayMs <= 0)
        {
            return 0;
        }
        int baseMin;
        int baseMax;
        switch (profile)
        {
            case FAST:
                baseMin = 15;
                baseMax = 55;
                break;
            case CAREFUL:
                baseMin = 45;
                baseMax = 140;
                break;
            case BALANCED:
            default:
                baseMin = 25;
                baseMax = 95;
                break;
        }
        int cappedMax = Math.max(1, Math.min(baseMax, maxSafeDelayMs));
        int cappedMin = Math.min(baseMin, Math.max(1, cappedMax / 2));
        return humanizer.sampleLogNormalMs(cappedMin, cappedMax, humanizer.getCombinedSpeedMultiplier(profile));
    }

    public static int sampleOffensiveDelayMs(
            HelperHumanizer humanizer,
            HelperHumanizationProfile profile)
    {
        if (humanizer == null || profile == null || !profile.isEnabled())
        {
            return 0;
        }
        int baseMin;
        int baseMax;
        switch (profile)
        {
            case FAST:
                baseMin = 30;
                baseMax = 90;
                break;
            case CAREFUL:
                baseMin = 85;
                baseMax = 210;
                break;
            case BALANCED:
            default:
                baseMin = 50;
                baseMax = 145;
                break;
        }
        return humanizer.sampleLogNormalMs(baseMin, baseMax, humanizer.getCombinedSpeedMultiplier(profile));
    }

    public static int sampleGearItemStaggerMs(
            HelperHumanizer humanizer,
            HelperHumanizationProfile profile,
            int itemIndex)
    {
        if (humanizer == null || profile == null || !profile.isEnabled())
        {
            return 0;
        }
        double scale = humanizer.getCombinedSpeedMultiplier(profile);
        if (itemIndex <= 0)
        {
            switch (profile)
            {
                case FAST:
                    return humanizer.sampleLogNormalMs(25, 75, scale);
                case CAREFUL:
                    return humanizer.sampleLogNormalMs(70, 175, scale);
                case BALANCED:
                default:
                    return humanizer.sampleLogNormalMs(40, 115, scale);
            }
        }
        switch (profile)
        {
            case FAST:
                return humanizer.sampleLogNormalMs(12, 42, scale);
            case CAREFUL:
                return humanizer.sampleLogNormalMs(35, 105, scale);
            case BALANCED:
            default:
                return humanizer.sampleLogNormalMs(20, 68, scale);
        }
    }

    public static int sampleConsumableDelayMs(
            HelperHumanizer humanizer,
            HelperHumanizationProfile profile,
            boolean critical)
    {
        if (humanizer == null || profile == null || !profile.isEnabled())
        {
            return 0;
        }
        int baseMin;
        int baseMax;
        if (critical)
        {
            switch (profile)
            {
                case FAST:
                    baseMin = 20;
                    baseMax = 65;
                    break;
                case CAREFUL:
                    baseMin = 50;
                    baseMax = 135;
                    break;
                case BALANCED:
                default:
                    baseMin = 30;
                    baseMax = 95;
                    break;
            }
        }
        else
        {
            switch (profile)
            {
                case FAST:
                    baseMin = 45;
                    baseMax = 120;
                    break;
                case CAREFUL:
                    baseMin = 100;
                    baseMax = 250;
                    break;
                case BALANCED:
                default:
                    baseMin = 70;
                    baseMax = 175;
                    break;
            }
        }
        return humanizer.sampleLogNormalMs(baseMin, baseMax, humanizer.getCombinedSpeedMultiplier(profile));
    }

    public static int sampleUtilityDelayMs(
            HelperHumanizer humanizer,
            HelperHumanizationProfile profile)
    {
        if (humanizer == null || profile == null || !profile.isEnabled())
        {
            return 0;
        }
        int baseMin;
        int baseMax;
        switch (profile)
        {
            case FAST:
                baseMin = 80;
                baseMax = 210;
                break;
            case CAREFUL:
                baseMin = 180;
                baseMax = 450;
                break;
            case BALANCED:
            default:
                baseMin = 120;
                baseMax = 310;
                break;
        }
        return humanizer.sampleLogNormalMs(baseMin, baseMax, humanizer.getCombinedSpeedMultiplier(profile));
    }

    // =========================================================================
    // Cancellation & Shutdown
    // =========================================================================

    public boolean cancelPendingOverheadIfDifferent(Rs2PrayerEnum nextPrayer)
    {
        Rs2PrayerEnum pending = pendingOverheadPrayer;
        AtomicBoolean executed = pendingOverheadExecuted;
        if (pending == null || (executed != null && executed.get()))
        {
            return false;
        }
        if (pending == nextPrayer)
        {
            return false;
        }
        overheadGeneration.incrementAndGet();
        cancelFutures(overheadFutures);
        pendingOverheadPrayer = null;
        pendingOverheadExecuted = null;
        return true;
    }

    public void cancelFightPending()
    {
        overheadGeneration.incrementAndGet();
        offensiveGeneration.incrementAndGet();
        gearGeneration.incrementAndGet();
        consumableGeneration.incrementAndGet();
        specGeneration.incrementAndGet();
        pendingOverheadPrayer = null;
        pendingOverheadExecuted = null;

        cancelFutures(overheadFutures);
        cancelFutures(offensiveFutures);
        cancelFutures(gearFutures);
        cancelFutures(consumableFutures);
        cancelFutures(specFutures);
    }

    public void cancelAllPending()
    {
        cancelFightPending();
        postKillGeneration.incrementAndGet();
        cancelFutures(postKillFutures);
        coreInput.cancelPending(false);
    }

    public void shutdown()
    {
        cancelAllPending();
        coreInput.shutdown();
        clearWidgetBoundsCache();
        resetClickHistory();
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
    // Dual-Lane Silent doInvokeQuick Schedulers
    // =========================================================================

    public void schedulePrayerToggle(
            Client client,
            ClientThread clientThread,
            HelperHumanizer humanizer,
            HelperHumanizationProfile profile,
            boolean urgentOverhead,
            Rs2PrayerEnum prayer,
            boolean desiredActive,
            boolean allowZeroPrayerPoints,
            int delayMs,
            BooleanSupplier activeGuard)
    {
        if (client == null || prayer == null)
        {
            return;
        }
        AtomicLong genCounter = urgentOverhead ? overheadGeneration : offensiveGeneration;
        List<ScheduledFuture<?>> list = urgentOverhead ? overheadFutures : offensiveFutures;
        long myGen = genCounter.incrementAndGet();
        cancelFutures(list);

        AtomicBoolean executedFlag = urgentOverhead ? new AtomicBoolean(false) : null;
        if (urgentOverhead)
        {
            pendingOverheadPrayer = prayer;
            pendingOverheadExecuted = executedFlag;
        }

        scheduleOnLane(
                getOrCreatePrayerExecutor(),
                list,
                genCounter,
                myGen,
                delayMs,
                activeGuard,
                () -> executePrayerToggle(
                        client, clientThread, humanizer, profile, prayer,
                        desiredActive, allowZeroPrayerPoints, genCounter, myGen, activeGuard, executedFlag),
                () ->
                {
                    if (executedFlag != null && pendingOverheadExecuted == executedFlag)
                    {
                        pendingOverheadPrayer = null;
                        pendingOverheadExecuted = null;
                    }
                }
        );
    }

    public void schedulePostKillPrayerDisable(
            Client client,
            ClientThread clientThread,
            HelperHumanizer humanizer,
            HelperHumanizationProfile profile,
            Rs2PrayerEnum prayer,
            int delayMs,
            BooleanSupplier postKillGuard)
    {
        if (client == null || prayer == null)
        {
            return;
        }
        long myGen = postKillGeneration.get();
        scheduleOnLane(
                getOrCreatePrayerExecutor(),
                postKillFutures,
                postKillGeneration,
                myGen,
                delayMs,
                postKillGuard,
                () -> executePrayerToggle(
                        client, clientThread, humanizer, profile, prayer,
                        false, true, postKillGeneration, myGen, postKillGuard, null),
                null
        );
    }

    private void executePrayerToggle(
            Client client,
            ClientThread clientThread,
            HelperHumanizer humanizer,
            HelperHumanizationProfile profile,
            Rs2PrayerEnum prayer,
            boolean desiredActive,
            boolean allowZeroPrayerPoints,
            AtomicLong genCounter,
            long expectedGen,
            BooleanSupplier activeGuard,
            AtomicBoolean executedFlag)
    {
        if (!isStillValid(genCounter, expectedGen, activeGuard))
        {
            return;
        }
        Rectangle bounds = coreInput.runOnClientThread(client, clientThread, () ->
        {
            if (!isPrayerStateEligible(client, prayer, desiredActive, allowZeroPrayerPoints))
            {
                return null;
            }
            return resolvePrayerBounds(client, prayer);
        });
        if (bounds == null || !isStillValid(genCounter, expectedGen, activeGuard))
        {
            if (bounds == null && executedFlag != null)
            {
                executedFlag.set(true);
            }
            return;
        }
        Rectangle clickRect = sampleClickBounds(
                humanizer,
                "prayer:" + prayer.name(),
                bounds,
                profile,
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
        if (executedFlag != null)
        {
            executedFlag.set(true);
        }
        quickMenuInvoker.accept(entry, clickRect);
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

    public void scheduleGearSwitch(
            Client client,
            HelperHumanizer humanizer,
            HelperHumanizationProfile profile,
            boolean staggerSwitches,
            List<HelperGearSwitcher.EquipAction> actions,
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
            HelperGearSwitcher.EquipAction action = actions.get(i);
            if (action == null)
            {
                continue;
            }
            if (staggerSwitches && humanizer != null && profile != null && profile.isEnabled())
            {
                cumulativeDelayMs += sampleGearItemStaggerMs(humanizer, profile, i);
            }
            final int dispatchDelay = cumulativeDelayMs;
            scheduleOnLane(getOrCreateActionExecutor(), gearFutures, gearGeneration, myGen, dispatchDelay, activeGuard, () ->
            {
                Rectangle rawBounds = resolveInventorySlotBounds(client, action.getSlot());
                Rectangle bounds = sampleClickBounds(
                        humanizer,
                        "gear:" + action.getSlot(),
                        rawBounds,
                        profile,
                        client != null ? client.getCanvasWidth() : 0,
                        client != null ? client.getCanvasHeight() : 0
                );
                NewMenuEntry entry = new NewMenuEntry()
                        .option(action.getOption())
                        .target("<col=ff9040>" + action.getItemName() + "</col>")
                        .identifier(action.getIdentifier())
                        .opcode(MenuAction.CC_OP.getId())
                        .param0(action.getSlot())
                        .param1(InterfaceID.Inventory.ITEMS)
                        .itemId(action.getItemId());
                quickMenuInvoker.accept(entry, bounds);
            }, null);
        }
    }

    public void scheduleInventoryAction(
            Client client,
            HelperHumanizer humanizer,
            HelperHumanizationProfile profile,
            int slot,
            int itemId,
            String itemName,
            String option,
            int identifier,
            int delayMs,
            BooleanSupplier activeGuard)
    {
        if (slot < 0 || itemId <= 0 || option == null || option.isEmpty())
        {
            return;
        }
        long myGen = consumableGeneration.incrementAndGet();
        cancelFutures(consumableFutures);

        scheduleOnLane(getOrCreateActionExecutor(), consumableFutures, consumableGeneration, myGen, delayMs, activeGuard, () ->
        {
            Rectangle rawBounds = resolveInventorySlotBounds(client, slot);
            Rectangle bounds = sampleClickBounds(
                    humanizer,
                    "inv:" + slot,
                    rawBounds,
                    profile,
                    client != null ? client.getCanvasWidth() : 0,
                    client != null ? client.getCanvasHeight() : 0
            );
            NewMenuEntry entry = new NewMenuEntry()
                    .option(option)
                    .target("<col=ff9040>" + (itemName != null ? itemName : "") + "</col>")
                    .identifier(identifier)
                    .opcode(MenuAction.CC_OP.getId())
                    .param0(slot)
                    .param1(InterfaceID.Inventory.ITEMS)
                    .itemId(itemId);
            quickMenuInvoker.accept(entry, bounds);
        }, null);
    }

    public void scheduleSpellCast(
            Client client,
            HelperHumanizer humanizer,
            HelperHumanizationProfile profile,
            int componentId,
            String spellName,
            int delayMs,
            BooleanSupplier activeGuard)
    {
        if (componentId <= 0 || spellName == null || spellName.isEmpty())
        {
            return;
        }
        long myGen = consumableGeneration.incrementAndGet();
        cancelFutures(consumableFutures);

        scheduleOnLane(getOrCreateActionExecutor(), consumableFutures, consumableGeneration, myGen, delayMs, activeGuard, () ->
        {
            Rectangle rawBounds = resolveWidgetBounds(client, componentId);
            Rectangle bounds = sampleClickBounds(
                    humanizer,
                    "spell:" + componentId,
                    rawBounds,
                    profile,
                    client != null ? client.getCanvasWidth() : 0,
                    client != null ? client.getCanvasHeight() : 0
            );
            NewMenuEntry entry = new NewMenuEntry()
                    .option("Cast")
                    .target("<col=00ff00>" + spellName + "</col>")
                    .identifier(1)
                    .opcode(MenuAction.CC_OP.getId())
                    .param0(-1)
                    .param1(componentId)
                    .itemId(-1);
            quickMenuInvoker.accept(entry, bounds);
        }, null);
    }

    public void scheduleSpecOrbClick(
            Client client,
            ClientThread clientThread,
            HelperHumanizer humanizer,
            HelperHumanizationProfile profile,
            int delayMs,
            BooleanSupplier activeGuard,
            BooleanSupplier recheckOnClientThread)
    {
        if (client == null)
        {
            return;
        }
        long myGen = specGeneration.incrementAndGet();
        cancelFutures(specFutures);

        scheduleOnLane(getOrCreatePrayerExecutor(), specFutures, specGeneration, myGen, delayMs, activeGuard, () ->
        {
            Object[] prepared = coreInput.runOnClientThread(client, clientThread, () ->
            {
                if (client.getGameState() != GameState.LOGGED_IN || !HelperPrayerDebouncer.isPlayerAlive(client))
                {
                    return null;
                }
                if (recheckOnClientThread != null && !recheckOnClientThread.getAsBoolean())
                {
                    return null;
                }
                int specOrbId = resolveSpecOrbComponentId(client);
                Rectangle bounds = resolveWidgetBounds(client, specOrbId);
                Rectangle rect = sampleClickBounds(
                        humanizer,
                        "spec:orb",
                        bounds,
                        profile,
                        client.getCanvasWidth(),
                        client.getCanvasHeight()
                );
                NewMenuEntry entry = new NewMenuEntry()
                        .option("Use")
                        .target("<col=00ff00>Special Attack</col>")
                        .identifier(1)
                        .opcode(MenuAction.CC_OP.getId())
                        .param0(-1)
                        .param1(specOrbId)
                        .itemId(-1);
                return new Object[]{entry, rect};
            });
            if (prepared != null && isStillValid(specGeneration, myGen, activeGuard))
            {
                quickMenuInvoker.accept((NewMenuEntry) prepared[0], (Rectangle) prepared[1]);
            }
        }, null);
    }

    /**
     * Client-thread synchronous scattered click for latency-critical consumables (e.g., combo eats).
     */
    public boolean invokeImmediateScatteredInventoryAction(
            Client client,
            HelperHumanizer humanizer,
            HelperHumanizationProfile profile,
            int slot,
            int itemId,
            String option,
            String target,
            int defaultIdentifier)
    {
        if (client == null || slot < 0 || itemId <= 0 || option == null || option.isEmpty())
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

        Rectangle rawBounds = resolveInventorySlotBounds(client, slot);
        Rectangle clickRect = sampleClickBounds(
                humanizer,
                "inv:" + slot,
                rawBounds,
                profile,
                client.getCanvasWidth(),
                client.getCanvasHeight()
        );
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

    // =========================================================================
    // Lane Scheduling & Executors
    // =========================================================================

    private boolean isStillValid(AtomicLong genCounter, long expectedGen, BooleanSupplier activeGuard)
    {
        return genCounter.get() == expectedGen
                && !pausedSupplier.getAsBoolean()
                && (activeGuard == null || activeGuard.getAsBoolean());
    }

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
        Runnable wrapped = () ->
        {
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
                    Thread t = new Thread(r, threadPrefix + "-prayer");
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
                    Thread t = new Thread(r, threadPrefix + "-action");
                    t.setDaemon(true);
                    return t;
                });
            }
            return actionExecutor;
        }
    }
}
