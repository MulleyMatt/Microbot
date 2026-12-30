package net.runelite.client.plugins.microbot.helpercommon;

import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Client;
import net.runelite.api.EquipmentInventorySlot;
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
import net.runelite.client.plugins.microbot.util.menu.NewMenuEntry;
import net.runelite.client.plugins.microbot.util.misc.Rs2UiHelper;
import net.runelite.client.plugins.microbot.util.prayer.Rs2PrayerEnum;

import java.awt.Rectangle;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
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
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.LongConsumer;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Shared dual-lane off-client-thread dispatcher for humanized silent micro-assists.
 * <p>
 * Keeps urgent prayer toggles on {@code prayerExecutor} and staggered gear switches,
 * consumables, and utility spells on {@code actionExecutor}. Always invokes through
 * {@link Microbot#doInvokeQuick(NewMenuEntry, Rectangle)} with cached widget bounds and
 * non-repeating anisotropic click scatter so the player's real mouse cursor is never hijacked.
 */
@Slf4j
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

    private static final int[] STRETCH_OVERLAY_WIDGET_IDS = {
            InterfaceID.ToplevelOsrsStretch.SIDE_MENU,
            InterfaceID.ToplevelOsrsStretch.CHAT_CONTAINER,
            InterfaceID.ToplevelOsrsStretch.MAP_CONTAINER
    };

    private static final int[] PRE_EOC_OVERLAY_WIDGET_IDS = {
            InterfaceID.ToplevelPreEoc.SIDE_CONTAINER,
            InterfaceID.ToplevelPreEoc.CHAT_CONTAINER,
            InterfaceID.ToplevelPreEoc.MAP_CONTAINER
    };

    private static final int OVERLAY_CHILD_DEPTH = 4;

    private static final class PreparedClick
    {
        final NewMenuEntry entry;
        final Rectangle clickRect;

        PreparedClick(NewMenuEntry entry, Rectangle clickRect)
        {
            this.entry = entry;
            this.clickRect = clickRect;
        }
    }

    private final String threadPrefix;
    private final HelperHumanizedInput coreInput;

    private final AtomicLong overheadGeneration = new AtomicLong(0L);
    private final AtomicLong offensiveGeneration = new AtomicLong(0L);
    private final AtomicLong postKillGeneration = new AtomicLong(0L);
    private final AtomicLong gearGeneration = new AtomicLong(0L);
    private final AtomicLong consumableGeneration = new AtomicLong(0L);
    private final AtomicLong spellGeneration = new AtomicLong(0L);
    private final AtomicLong specGeneration = new AtomicLong(0L);
    private final AtomicLong equipmentGeneration = new AtomicLong(0L);

    private final List<ScheduledFuture<?>> overheadFutures = new CopyOnWriteArrayList<>();
    private final List<ScheduledFuture<?>> offensiveFutures = new CopyOnWriteArrayList<>();
    private final List<ScheduledFuture<?>> postKillFutures = new CopyOnWriteArrayList<>();
    private final List<ScheduledFuture<?>> gearFutures = new CopyOnWriteArrayList<>();
    private final List<ScheduledFuture<?>> consumableFutures = new CopyOnWriteArrayList<>();
    private final List<ScheduledFuture<?>> spellFutures = new CopyOnWriteArrayList<>();
    private final List<ScheduledFuture<?>> specFutures = new CopyOnWriteArrayList<>();
    private final List<ScheduledFuture<?>> equipmentFutures = new CopyOnWriteArrayList<>();

    private final Object executorLock = new Object();
    private volatile ScheduledExecutorService prayerExecutor;
    private volatile ScheduledExecutorService actionExecutor;
    private volatile ScheduledExecutorService consumableExecutor;
    private volatile ScheduledExecutorService equipmentExecutor;

    private static final class PendingOverhead
    {
        final Rs2PrayerEnum prayer;
        final boolean desiredActive;
        final AtomicBoolean executed;

        PendingOverhead(Rs2PrayerEnum prayer, boolean desiredActive, AtomicBoolean executed)
        {
            this.prayer = prayer;
            this.desiredActive = desiredActive;
            this.executed = executed;
        }
    }

    private final AtomicReference<PendingOverhead> pendingOverhead = new AtomicReference<>();

    private final Map<Integer, Rectangle> cachedPrayerBounds = new ConcurrentHashMap<>();
    private final Map<Integer, Rectangle> cachedInventorySlotBounds = new ConcurrentHashMap<>();
    private final Map<Integer, Rectangle> cachedMiscWidgetBounds = new ConcurrentHashMap<>();
    private volatile Rectangle cachedSidePanelBounds;

    private final Object clickHistoryLock = new Object();
    private final Map<String, Deque<Point>> recentClicksByTarget = new HashMap<>();
    private Point lastGlobalClickPoint;

    private volatile boolean synchronousTestMode;
    private volatile boolean customQuickMenuInvokerForTest;
    private volatile Predicate<NewMenuEntry> leakedTargetMenuCleanerForTest;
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
            this.customQuickMenuInvokerForTest = true;
        }
    }

    public void setLeakedTargetMenuCleanerForTest(Predicate<NewMenuEntry> cleaner)
    {
        this.leakedTargetMenuCleanerForTest = cleaner;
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

    private Rectangle resolveVisiblePrayerBounds(Client client, Rs2PrayerEnum prayer)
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
        }
        return null;
    }

    private Rectangle resolveVisibleInventorySlotBounds(Client client, int slot)
    {
        if (client != null && slot >= 0 && slot < 28)
        {
            Widget invContainer = client.getWidget(InterfaceID.Inventory.ITEMS);
            if (invContainer != null && !invContainer.isHidden())
            {
                Widget slotWidget = findInventorySlotWidget(getInventorySlotWidgets(invContainer), slot);
                if (slotWidget != null && !slotWidget.isHidden())
                {
                    Rectangle live = validBounds(client, slotWidget.getBounds());
                    if (live != null)
                    {
                        cachedInventorySlotBounds.put(slot, live);
                        return live;
                    }
                }
            }
        }
        return null;
    }

    private Rectangle resolveVisibleWidgetBounds(Client client, int componentId)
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
        }
        return null;
    }

    /**
     * Resolves a clear interior rectangle inside the 3D scene viewport unobstructed by
     * side panels, chatbox, or minimap. Must be called on the client thread.
     */
    public Rectangle resolveClearSceneViewportBounds(Client client)
    {
        if (client == null)
        {
            return null;
        }
        int vw = client.getViewportWidth();
        int vh = client.getViewportHeight();
        int vx = client.getViewportXOffset();
        int vy = client.getViewportYOffset();
        if (vw >= 40 && vh >= 40)
        {
            Rectangle viewport = new Rectangle(vx, vy, vw, vh);
            List<Rectangle> overlayBounds = collectVisibleSceneOverlayBounds(client, viewport);
            Rectangle clear = Rs2UiHelper.clearOfInterfaces(viewport, viewport, overlayBounds);
            if (clear != null && clear.width >= 20 && clear.height >= 20)
            {
                int insetX = Math.min(8, clear.width / 6);
                int insetY = Math.min(8, clear.height / 6);
                Rectangle inset = new Rectangle(
                        clear.x + insetX,
                        clear.y + insetY,
                        Math.max(1, clear.width - insetX * 2),
                        Math.max(1, clear.height - insetY * 2)
                );
                Rectangle clipped = clipIfCanvasKnown(client, inset);
                if (clipped != null)
                {
                    return clipped;
                }
            }
        }

        int cw = client.getCanvasWidth();
        int ch = client.getCanvasHeight();
        if (cw > 24 && ch > 24)
        {
            int w = cw > 300 ? Math.max(40, cw - 240) : Math.max(12, cw - 12);
            int h = ch > 240 ? Math.max(40, ch - 180) : Math.max(12, ch - 12);
            int x = Math.max(4, Math.min(20, cw - w - 4));
            int y = Math.max(4, Math.min(20, ch - h - 4));
            return new Rectangle(x, y, w, h);
        }
        return new Rectangle(40, 40, 120, 120);
    }

    private static List<Rectangle> collectVisibleSceneOverlayBounds(Client client, Rectangle viewport)
    {
        int[] components = client.getTopLevelInterfaceId() == InterfaceID.TOPLEVEL_PRE_EOC
                ? PRE_EOC_OVERLAY_WIDGET_IDS
                : STRETCH_OVERLAY_WIDGET_IDS;
        List<Widget> level = new ArrayList<>();
        for (int componentId : components)
        {
            Widget w = client.getWidget(componentId);
            if (w != null)
            {
                level.add(w);
            }
        }
        List<Rectangle> bounds = new ArrayList<>();
        for (int depth = 0; depth <= OVERLAY_CHILD_DEPTH && !level.isEmpty(); depth++)
        {
            List<Widget> next = new ArrayList<>();
            for (Widget widget : level)
            {
                if (widget == null || widget.isHidden())
                {
                    continue;
                }
                Rectangle wb = widget.getBounds();
                if (wb == null || wb.isEmpty())
                {
                    continue;
                }
                Rectangle covered = wb.intersection(viewport);
                boolean coversMost = !covered.isEmpty()
                        && (long) covered.width * covered.height * 2 > (long) viewport.width * viewport.height;
                if (!coversMost)
                {
                    bounds.add(wb);
                    continue;
                }
                addNonNullChildren(next, widget.getStaticChildren());
                addNonNullChildren(next, widget.getDynamicChildren());
                addNonNullChildren(next, widget.getNestedChildren());
            }
            level = next;
        }
        return bounds;
    }

    private static void addNonNullChildren(List<Widget> target, Widget[] children)
    {
        if (children != null)
        {
            Collections.addAll(target, children);
        }
    }

    private Rectangle resolveDispatchClickRect(
            Client client,
            Rectangle liveVisibleBounds,
            HelperHumanizer humanizer,
            String targetKey,
            HelperHumanizationProfile profile)
    {
        int cw = client != null ? client.getCanvasWidth() : 0;
        int ch = client != null ? client.getCanvasHeight() : 0;
        if (liveVisibleBounds != null)
        {
            return sampleClickBounds(humanizer, targetKey, liveVisibleBounds, profile, cw, ch);
        }
        Rectangle clearScene = resolveClearSceneViewportBounds(client);
        Point cur = cursorPosSupplier.get();
        if (cur != null && clearScene != null && clearScene.contains(cur.getX(), cur.getY()))
        {
            return toNonFallbackClickRect(cur, cw, ch);
        }
        return sampleClickBounds(
                humanizer,
                targetKey + ":scene",
                clearScene != null ? clearScene : canvasSafeFallbackRect(client),
                profile,
                cw,
                ch
        );
    }

    /**
     * Resolves click bounds for off-tab prayers and spells without landing on the live cursor
     * or center 3D scene over the boss. Uses the top-left corner margin of the clear scene.
     */
    private Rectangle resolveOffTabSafeCornerClickRect(
            Client client,
            Rectangle liveVisibleBounds,
            HelperHumanizer humanizer,
            String targetKey,
            HelperHumanizationProfile profile)
    {
        int cw = client != null ? client.getCanvasWidth() : 0;
        int ch = client != null ? client.getCanvasHeight() : 0;
        if (liveVisibleBounds != null)
        {
            return sampleClickBounds(humanizer, targetKey, liveVisibleBounds, profile, cw, ch);
        }
        Rectangle clearScene = resolveClearSceneViewportBounds(client);
        Rectangle base = clearScene != null ? clearScene : canvasSafeFallbackRect(client);
        int marginW = Math.min(base.width, Math.max(8, Math.min(48, base.width / 8)));
        int marginH = Math.min(base.height, Math.max(8, Math.min(36, base.height / 8)));
        Rectangle corner = new Rectangle(base.x, base.y, marginW, marginH);
        Rectangle clipped = clipIfCanvasKnown(client, corner);
        return sampleClickBounds(
                humanizer,
                targetKey + ":corner",
                clipped != null ? clipped : base,
                profile,
                cw,
                ch
        );
    }

    private static Widget[] getInventorySlotWidgets(Widget invContainer)
    {
        if (invContainer == null)
        {
            return null;
        }
        Widget[] dynamic = invContainer.getDynamicChildren();
        return (dynamic != null && dynamic.length > 0) ? dynamic : invContainer.getChildren();
    }

    private static Widget findInventorySlotWidget(Widget[] children, int slot)
    {
        if (children == null || slot < 0)
        {
            return null;
        }
        if (slot < children.length && children[slot] != null
                && (children[slot].getIndex() == slot || children[slot].getIndex() < 0))
        {
            return children[slot];
        }
        for (Widget child : children)
        {
            if (child != null && child.getIndex() == slot)
            {
                return child;
            }
        }
        return null;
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
        for (int i = 0; i < Math.min(28, items.length); i++)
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
        int empty = Math.max(0, 28 - items.length);
        for (int i = 0; i < Math.min(28, items.length); i++)
        {
            Item item = items[i];
            if (item == null || item.getId() <= 0 || item.getQuantity() <= 0)
            {
                empty++;
            }
        }
        return empty;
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

    public boolean isPendingOverheadFor(Rs2PrayerEnum prayer, boolean desiredActive)
    {
        PendingOverhead pending = pendingOverhead.get();
        if (prayer == null
                || pending == null
                || pending.prayer != prayer
                || pending.desiredActive != desiredActive
                || pending.executed.get())
        {
            return false;
        }
        for (ScheduledFuture<?> future : overheadFutures)
        {
            if (future != null && !future.isDone())
            {
                return true;
            }
        }
        return false;
    }

    public boolean cancelPendingOverheadIfDifferent(Rs2PrayerEnum nextPrayer)
    {
        return cancelPendingOverheadIfDifferent(nextPrayer, true);
    }

    public boolean cancelPendingOverheadIfDifferent(Rs2PrayerEnum nextPrayer, boolean desiredActive)
    {
        PendingOverhead pending = pendingOverhead.get();
        if (pending == null || pending.executed.get())
        {
            return false;
        }
        if (nextPrayer != null && pending.prayer == nextPrayer && pending.desiredActive == desiredActive)
        {
            return false;
        }
        overheadGeneration.incrementAndGet();
        cancelFutures(overheadFutures);
        pendingOverhead.compareAndSet(pending, null);
        return true;
    }

    public void cancelEquipmentPending()
    {
        equipmentGeneration.incrementAndGet();
        cancelFutures(equipmentFutures);
    }

    /**
     * Cancels queued non-survival combat micro-assists (offensive prayers, gear switches,
     * scheduled non-critical consumables, utility spells, and spec orb clicks) while leaving
     * urgent overhead prayer toggles and post-kill disables untouched.
     */
    public void cancelNonUrgentFightPending()
    {
        offensiveGeneration.incrementAndGet();
        gearGeneration.incrementAndGet();
        consumableGeneration.incrementAndGet();
        spellGeneration.incrementAndGet();
        specGeneration.incrementAndGet();

        cancelFutures(offensiveFutures);
        cancelFutures(gearFutures);
        cancelFutures(consumableFutures);
        cancelFutures(spellFutures);
        cancelFutures(specFutures);
    }

    public void cancelFightPending()
    {
        overheadGeneration.incrementAndGet();
        offensiveGeneration.incrementAndGet();
        gearGeneration.incrementAndGet();
        consumableGeneration.incrementAndGet();
        spellGeneration.incrementAndGet();
        specGeneration.incrementAndGet();
        equipmentGeneration.incrementAndGet();
        pendingOverhead.set(null);

        cancelFutures(overheadFutures);
        cancelFutures(offensiveFutures);
        cancelFutures(gearFutures);
        cancelFutures(consumableFutures);
        cancelFutures(spellFutures);
        cancelFutures(specFutures);
        cancelFutures(equipmentFutures);
    }

    public void cancelPostKillPending()
    {
        postKillGeneration.incrementAndGet();
        cancelFutures(postKillFutures);
    }

    public void cancelAllPending()
    {
        cancelFightPending();
        cancelPostKillPending();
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
            if (consumableExecutor != null)
            {
                consumableExecutor.shutdownNow();
                consumableExecutor = null;
            }
            if (equipmentExecutor != null)
            {
                equipmentExecutor.shutdownNow();
                equipmentExecutor = null;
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
        PendingOverhead pendingEntry = urgentOverhead ? new PendingOverhead(prayer, desiredActive, executedFlag) : null;
        if (pendingEntry != null)
        {
            pendingOverhead.set(pendingEntry);
        }

        ScheduledExecutorService targetExecutor = urgentOverhead
                ? getOrCreatePrayerExecutor()
                : getOrCreateActionExecutor();
        scheduleOnLane(
                targetExecutor,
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
                    if (pendingEntry != null)
                    {
                        pendingOverhead.compareAndSet(pendingEntry, null);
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
        Rectangle clickRect = coreInput.runOnClientThread(client, clientThread, () ->
        {
            if (!isPrayerStateEligible(client, prayer, desiredActive, allowZeroPrayerPoints))
            {
                return null;
            }
            Rectangle liveBounds = resolveVisiblePrayerBounds(client, prayer);
            return resolveOffTabSafeCornerClickRect(client, liveBounds, humanizer, "prayer:" + prayer.name(), profile);
        });
        if (clickRect == null || !isStillValid(genCounter, expectedGen, activeGuard))
        {
            if (clickRect == null && executedFlag != null)
            {
                executedFlag.set(true);
            }
            return;
        }
        NewMenuEntry entry = new NewMenuEntry()
                .param0(-1)
                .param1(prayer.getIndex())
                .opcode(MenuAction.CC_OP.getId())
                .identifier(1)
                .itemId(-1)
                .option(desiredActive ? "Activate" : "Deactivate");
        try
        {
            boolean leaked = invokeQuickAndCleanLeakedMenu(client, clientThread, entry, clickRect);
            if (executedFlag != null && leaked && isStillValid(genCounter, expectedGen, activeGuard))
            {
                Boolean stillNeeded = coreInput.runOnClientThread(client, clientThread, () ->
                        isPrayerStateEligible(client, prayer, desiredActive, allowZeroPrayerPoints));
                if (Boolean.TRUE.equals(stillNeeded) && isStillValid(genCounter, expectedGen, activeGuard))
                {
                    if (!synchronousTestMode)
                    {
                        sleeper.accept(55L);
                    }
                    if (isStillValid(genCounter, expectedGen, activeGuard))
                    {
                        invokeQuickAndCleanLeakedMenu(client, clientThread, entry, clickRect);
                    }
                }
            }
        }
        finally
        {
            if (executedFlag != null)
            {
                executedFlag.set(true);
            }
        }
    }

    private boolean invokeQuickAndCleanLeakedMenu(
            Client client,
            ClientThread clientThread,
            NewMenuEntry entry,
            Rectangle clickRect)
    {
        quickMenuInvoker.accept(entry, clickRect);
        Predicate<NewMenuEntry> testCleaner = leakedTargetMenuCleanerForTest;
        if (testCleaner != null)
        {
            return testCleaner.test(entry);
        }
        if (customQuickMenuInvokerForTest || client == null || client.isClientThread())
        {
            return false;
        }
        // Skip client-thread round-trip entirely if targetMenu already drained or was cleared
        if (Microbot.targetMenu != entry)
        {
            return false;
        }
        // Allow a short settle grace period so a stuttered client thread can drain a live click
        if (!synchronousTestMode)
        {
            sleeper.accept(80L);
        }
        if (Microbot.targetMenu != entry)
        {
            return false;
        }
        ClientThread effectiveClientThread = resolveEffectiveClientThread(clientThread);
        if (effectiveClientThread == null && !synchronousTestMode)
        {
            return false;
        }
        Boolean leaked = coreInput.runOnClientThread(client, effectiveClientThread, () ->
        {
            if (Microbot.targetMenu == entry)
            {
                Microbot.targetMenu = null;
                return Boolean.TRUE;
            }
            return Boolean.FALSE;
        });
        return Boolean.TRUE.equals(leaked);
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

    public boolean isConsumableInFlight()
    {
        return hasPendingFuture(consumableFutures);
    }

    public boolean isSpellInFlight()
    {
        return hasPendingFuture(spellFutures);
    }

    public boolean isSpecInFlight()
    {
        return hasPendingFuture(specFutures);
    }

    private static boolean hasPendingFuture(List<ScheduledFuture<?>> list)
    {
        for (ScheduledFuture<?> future : list)
        {
            if (future != null && !future.isDone())
            {
                return true;
            }
        }
        return false;
    }

    public boolean isGearSwitchInFlight()
    {
        return hasPendingFuture(gearFutures);
    }

    public void scheduleGearSwitch(
            Client client,
            HelperHumanizer humanizer,
            HelperHumanizationProfile profile,
            boolean staggerSwitches,
            List<HelperGearSwitcher.EquipAction> actions,
            BooleanSupplier activeGuard)
    {
        scheduleGearSwitch(client, null, humanizer, profile, staggerSwitches, actions, activeGuard);
    }

    public void scheduleGearSwitch(
            Client client,
            ClientThread clientThread,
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

        int initialDelayMs = (staggerSwitches && humanizer != null && profile != null && profile.isEnabled())
                ? sampleGearItemStaggerMs(humanizer, profile, 0)
                : 0;
        scheduleOnLane(getOrCreateActionExecutor(), gearFutures, gearGeneration, myGen, initialDelayMs, activeGuard, () ->
        {
            for (int i = 0; i < actions.size(); i++)
            {
                if (i > 0 && staggerSwitches && humanizer != null && profile != null && profile.isEnabled())
                {
                    int gapMs = sampleGearItemStaggerMs(humanizer, profile, i);
                    if (gapMs > 0)
                    {
                        sleeper.accept(gapMs);
                    }
                }
                if (!isStillValid(gearGeneration, myGen, activeGuard))
                {
                    return;
                }
                HelperGearSwitcher.EquipAction action = actions.get(i);
                if (action == null)
                {
                    continue;
                }
                PreparedClick prepared = coreInput.runOnClientThread(client, clientThread, () ->
                        prepareInventoryClickOnClientThread(
                                client,
                                humanizer,
                                profile,
                                action.getSlot(),
                                action.getItemId(),
                                action.getItemName(),
                                action.getOption(),
                                action.getIdentifier(),
                                "gear",
                                true
                        ));
                if (prepared != null && isStillValid(gearGeneration, myGen, activeGuard))
                {
                    invokeQuickAndCleanLeakedMenu(client, clientThread, prepared.entry, prepared.clickRect);
                }
            }
        }, null);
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
        scheduleInventoryAction(client, null, humanizer, profile, slot, itemId, itemName, option, identifier, delayMs, activeGuard);
    }

    public void scheduleInventoryAction(
            Client client,
            ClientThread clientThread,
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

        scheduleOnLane(getOrCreateConsumableExecutor(), consumableFutures, consumableGeneration, myGen, delayMs, activeGuard, () ->
        {
            PreparedClick prepared = coreInput.runOnClientThread(client, clientThread, () ->
                    prepareInventoryClickOnClientThread(
                            client,
                            humanizer,
                            profile,
                            slot,
                            itemId,
                            itemName,
                            option,
                            identifier,
                            "inv",
                            false
                    ));
            if (prepared != null && isStillValid(consumableGeneration, myGen, activeGuard))
            {
                invokeQuickAndCleanLeakedMenu(client, clientThread, prepared.entry, prepared.clickRect);
            }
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
        scheduleSpellCast(client, null, humanizer, profile, componentId, spellName, delayMs, activeGuard);
    }

    public void scheduleSpellCast(
            Client client,
            ClientThread clientThread,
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
        long myGen = spellGeneration.incrementAndGet();
        cancelFutures(spellFutures);

        scheduleOnLane(getOrCreateActionExecutor(), spellFutures, spellGeneration, myGen, delayMs, activeGuard, () ->
        {
            PreparedClick prepared = coreInput.runOnClientThread(client, clientThread, () ->
                    prepareSpellClickOnClientThread(client, humanizer, profile, componentId, spellName));
            if (prepared != null && isStillValid(spellGeneration, myGen, activeGuard))
            {
                invokeQuickAndCleanLeakedMenu(client, clientThread, prepared.entry, prepared.clickRect);
            }
        }, null);
    }

    private PreparedClick prepareInventoryClickOnClientThread(
            Client client,
            HelperHumanizer humanizer,
            HelperHumanizationProfile profile,
            int preferredSlot,
            int itemId,
            String itemName,
            String option,
            int defaultIdentifier,
            String keyPrefix,
            boolean checkTwoHandedFullInvGuard)
    {
        if (client == null || client.getGameState() != GameState.LOGGED_IN || !HelperPrayerDebouncer.isPlayerAlive(client))
        {
            return null;
        }
        ItemContainer inv = client.getItemContainer(InventoryID.INV);
        Item[] items = inv != null ? inv.getItems() : null;
        int resolvedSlot = resolveSlotForItem(items, preferredSlot, itemId);
        if (resolvedSlot < 0)
        {
            return null;
        }
        if (checkTwoHandedFullInvGuard && items != null && HelperGearSwitcher.isTwoHandedWeapon(itemId, itemName))
        {
            ItemContainer worn = client.getItemContainer(InventoryID.WORN);
            Item[] wornItems = worn != null ? worn.getItems() : null;
            int weaponIdx = EquipmentInventorySlot.WEAPON.getSlotIdx();
            int shieldIdx = EquipmentInventorySlot.SHIELD.getSlotIdx();
            boolean hasWeapon = wornItems != null && weaponIdx < wornItems.length
                    && wornItems[weaponIdx] != null && wornItems[weaponIdx].getId() > 0;
            boolean hasOffhand = wornItems != null && shieldIdx < wornItems.length
                    && wornItems[shieldIdx] != null && wornItems[shieldIdx].getId() > 0;
            if (hasWeapon && hasOffhand && countEmptyInventorySlots(items) <= 0)
            {
                return null;
            }
        }

        Widget invContainer = client.getWidget(InterfaceID.Inventory.ITEMS);
        Widget slotWidget = findInventorySlotWidget(getInventorySlotWidgets(invContainer), resolvedSlot);
        String[] widgetActions = slotWidget != null ? slotWidget.getActions() : null;

        ItemComposition comp = client.getItemDefinition(itemId);
        String[] compActions = comp != null ? comp.getInventoryActions() : null;
        int resolvedIdentifier = HelperClientInvoker.resolveInventoryCcOpIdentifier(
                widgetActions, compActions, option, defaultIdentifier);

        Rectangle liveBounds = resolveVisibleInventorySlotBounds(client, resolvedSlot);
        Rectangle clickRect = resolveDispatchClickRect(
                client, liveBounds, humanizer, keyPrefix + ":" + resolvedSlot, profile);

        String resolvedName = (itemName != null && !itemName.isEmpty())
                ? itemName
                : (comp != null && comp.getName() != null ? comp.getName() : "");
        NewMenuEntry entry = new NewMenuEntry()
                .option(option)
                .target("<col=ff9040>" + resolvedName + "</col>")
                .identifier(resolvedIdentifier)
                .opcode(MenuAction.CC_OP.getId())
                .param0(resolvedSlot)
                .param1(InterfaceID.Inventory.ITEMS)
                .itemId(itemId);
        return new PreparedClick(entry, clickRect);
    }

    private PreparedClick prepareSpellClickOnClientThread(
            Client client,
            HelperHumanizer humanizer,
            HelperHumanizationProfile profile,
            int componentId,
            String spellName)
    {
        if (client == null || client.getGameState() != GameState.LOGGED_IN || !HelperPrayerDebouncer.isPlayerAlive(client))
        {
            return null;
        }
        Rectangle liveBounds = resolveVisibleWidgetBounds(client, componentId);
        Rectangle clickRect = resolveOffTabSafeCornerClickRect(
                client, liveBounds, humanizer, "spell:" + componentId, profile);
        NewMenuEntry entry = new NewMenuEntry()
                .option("Cast")
                .target("<col=00ff00>" + spellName + "</col>")
                .identifier(1)
                .opcode(MenuAction.CC_OP.getId())
                .param0(-1)
                .param1(componentId)
                .itemId(-1);
        return new PreparedClick(entry, clickRect);
    }

    public void scheduleEquipmentSlotAction(
            Client client,
            ClientThread clientThread,
            HelperHumanizer humanizer,
            HelperHumanizationProfile profile,
            EquipmentInventorySlot slot,
            int componentId,
            String option,
            int delayMs,
            BooleanSupplier activeGuard)
    {
        scheduleEquipmentSlotAction(
                client, clientThread, humanizer, profile,
                slot, -1, componentId, option, delayMs, activeGuard, null);
    }

    public void scheduleEquipmentSlotAction(
            Client client,
            ClientThread clientThread,
            HelperHumanizer humanizer,
            HelperHumanizationProfile profile,
            EquipmentInventorySlot slot,
            int expectedItemId,
            int componentId,
            String option,
            int delayMs,
            BooleanSupplier activeGuard,
            BooleanSupplier recheckOnClientThread)
    {
        if (client == null || slot == null || componentId <= 0 || option == null || option.isEmpty())
        {
            return;
        }
        ClientThread effectiveClientThread = resolveEffectiveClientThread(clientThread);
        if (!synchronousTestMode && effectiveClientThread == null)
        {
            log.debug("[{}] Skipping equipment slot action without ClientThread off test mode", threadPrefix);
            return;
        }
        long myGen = equipmentGeneration.incrementAndGet();
        cancelFutures(equipmentFutures);

        scheduleOnLane(getOrCreateEquipmentExecutor(), equipmentFutures, equipmentGeneration, myGen, delayMs, activeGuard, () ->
        {
            PreparedClick prepared = coreInput.runOnClientThread(client, effectiveClientThread, () ->
                    prepareEquipmentSlotClickOnClientThread(
                            client, humanizer, profile, slot, expectedItemId, componentId, option, recheckOnClientThread));
            if (prepared != null && isStillValid(equipmentGeneration, myGen, activeGuard))
            {
                invokeQuickAndCleanLeakedMenu(client, effectiveClientThread, prepared.entry, prepared.clickRect);
            }
        }, null);
    }

    private ClientThread resolveEffectiveClientThread(ClientThread clientThread)
    {
        return clientThread != null ? clientThread : Microbot.getClientThread();
    }

    private PreparedClick prepareEquipmentSlotClickOnClientThread(
            Client client,
            HelperHumanizer humanizer,
            HelperHumanizationProfile profile,
            EquipmentInventorySlot slot,
            int expectedItemId,
            int componentId,
            String option,
            BooleanSupplier recheckOnClientThread)
    {
        if (client == null || client.getGameState() != GameState.LOGGED_IN || !HelperPrayerDebouncer.isPlayerAlive(client))
        {
            return null;
        }
        if (recheckOnClientThread != null && !recheckOnClientThread.getAsBoolean())
        {
            return null;
        }
        ItemContainer worn = client.getItemContainer(InventoryID.WORN);
        Item[] items = worn != null ? worn.getItems() : null;
        int idx = slot.getSlotIdx();
        if (items == null || idx < 0 || idx >= items.length || items[idx] == null || items[idx].getId() <= 0)
        {
            return null;
        }
        if (expectedItemId > 0 && items[idx].getId() != expectedItemId)
        {
            return null;
        }
        ItemComposition comp = client.getItemDefinition(items[idx].getId());
        String itemName = (comp != null && comp.getName() != null) ? comp.getName() : slot.name();
        Rectangle liveBounds = resolveVisibleWidgetBounds(client, componentId);
        Rectangle clickRect = resolveDispatchClickRect(
                client, liveBounds, humanizer, "equip:" + slot.name(), profile);
        NewMenuEntry entry = new NewMenuEntry()
                .option(option)
                .target("<col=ff9040>" + itemName + "</col>")
                .identifier(1)
                .opcode(MenuAction.CC_OP.getId())
                .param0(-1)
                .param1(componentId)
                .itemId(-1);
        return new PreparedClick(entry, clickRect);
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

        scheduleOnLane(getOrCreateActionExecutor(), specFutures, specGeneration, myGen, delayMs, activeGuard, () ->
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
                Rectangle liveBounds = resolveVisibleWidgetBounds(client, specOrbId);
                Rectangle rect = resolveDispatchClickRect(client, liveBounds, humanizer, "spec:orb", profile);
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
                invokeQuickAndCleanLeakedMenu(client, clientThread, (NewMenuEntry) prepared[0], (Rectangle) prepared[1]);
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
        Widget slotWidget = findInventorySlotWidget(getInventorySlotWidgets(invContainer), slot);
        String[] widgetActions = slotWidget != null ? slotWidget.getActions() : null;
        ItemComposition comp = client.getItemDefinition(itemId);
        String[] compActions = comp != null ? comp.getInventoryActions() : null;
        int identifier = HelperClientInvoker.resolveInventoryCcOpIdentifier(
                widgetActions, compActions, option, defaultIdentifier);

        Rectangle liveBounds = resolveVisibleInventorySlotBounds(client, slot);
        Rectangle clickRect = resolveDispatchClickRect(client, liveBounds, humanizer, "inv:" + slot, profile);
        NewMenuEntry entry = new NewMenuEntry()
                .option(option)
                .target(target != null ? target : "")
                .identifier(identifier)
                .opcode(MenuAction.CC_OP.getId())
                .param0(slot)
                .param1(InterfaceID.Inventory.ITEMS)
                .itemId(itemId);
        invokeQuickAndCleanLeakedMenu(client, null, entry, clickRect);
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
            catch (Throwable t)
            {
                log.warn("[{}] Micro-assist task failed", threadPrefix, t);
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

    private ScheduledExecutorService getOrCreateConsumableExecutor()
    {
        ScheduledExecutorService exec = consumableExecutor;
        if (exec != null && !exec.isShutdown())
        {
            return exec;
        }
        synchronized (executorLock)
        {
            if (consumableExecutor == null || consumableExecutor.isShutdown())
            {
                consumableExecutor = Executors.newSingleThreadScheduledExecutor(r ->
                {
                    Thread t = new Thread(r, threadPrefix + "-consumable");
                    t.setDaemon(true);
                    return t;
                });
            }
            return consumableExecutor;
        }
    }

    private ScheduledExecutorService getOrCreateEquipmentExecutor()
    {
        ScheduledExecutorService exec = equipmentExecutor;
        if (exec != null && !exec.isShutdown())
        {
            return exec;
        }
        synchronized (executorLock)
        {
            if (equipmentExecutor == null || equipmentExecutor.isShutdown())
            {
                equipmentExecutor = Executors.newSingleThreadScheduledExecutor(r ->
                {
                    Thread t = new Thread(r, threadPrefix + "-equipment");
                    t.setDaemon(true);
                    return t;
                });
            }
            return equipmentExecutor;
        }
    }
}
