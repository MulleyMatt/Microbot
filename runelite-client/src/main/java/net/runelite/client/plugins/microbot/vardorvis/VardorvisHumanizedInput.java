package net.runelite.client.plugins.microbot.vardorvis;

import lombok.Getter;
import net.runelite.api.Client;
import net.runelite.api.MenuAction;
import net.runelite.api.NPC;
import net.runelite.api.Point;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.widgets.Widget;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.Keybind;
import net.runelite.client.plugins.microbot.globval.enums.InterfaceTab;
import net.runelite.client.plugins.microbot.helpercommon.HelperHumanizationProfile;
import net.runelite.client.plugins.microbot.helpercommon.HelperHumanizedInput;
import net.runelite.client.plugins.microbot.helpercommon.HelperHumanizer;
import net.runelite.client.plugins.microbot.util.menu.NewMenuEntry;
import net.runelite.client.plugins.microbot.util.misc.Rs2UiHelper;
import net.runelite.client.plugins.microbot.util.prayer.Rs2PrayerEnum;
import net.runelite.client.plugins.microbot.vardorvis.VardorvisConfig.HumanizationProfile;

import java.awt.Rectangle;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.LongConsumer;
import java.util.function.Supplier;
import java.util.function.ToIntFunction;

/**
 * Vardorvis-specific adapter delegating all generic off-client-thread humanized input
 * operations to {@link HelperHumanizedInput}, while preserving Vardorvis signatures and
 * implementing the Strangle QTE spore sweep.
 */
public final class VardorvisHumanizedInput
{
    @Getter
    private final HelperHumanizedInput core = new HelperHumanizedInput("vardorvis-humanizer");
    private final AtomicBoolean sporeSequenceInFlight = new AtomicBoolean(false);

    public VardorvisHumanizedInput()
    {
        core.setExtraUrgentSupplier(sporeSequenceInFlight::get);
    }

    private static HelperHumanizationProfile toShared(HumanizationProfile profile)
    {
        return VardorvisConfig.HumanizationProfile.toSharedProfile(profile);
    }

    private static HelperHumanizer toCoreHumanizer(VardorvisHumanizer humanizer)
    {
        return humanizer != null ? humanizer.getCore() : null;
    }

    private static HumanizationProfile resolveProfile(VardorvisConfig config)
    {
        return config != null && config.humanizationProfile() != null
                ? config.humanizationProfile()
                : HumanizationProfile.BALANCED;
    }

    void setSynchronousTestModeForTest(boolean synchronousTestMode)
    {
        core.setSynchronousTestModeForTest(synchronousTestMode);
    }

    void setMenuInvokerForTest(BiConsumer<NewMenuEntry, Rectangle> menuInvoker)
    {
        core.setMenuInvokerForTest(menuInvoker);
    }

    void setRawPointClickerForTest(Consumer<Point> rawPointClicker)
    {
        core.setRawPointClickerForTest(rawPointClicker);
    }

    void setKeyPresserForTest(IntConsumer keyPresser)
    {
        core.setKeyPresserForTest(keyPresser);
    }

    void setHoverMoverForTest(Consumer<Point> hoverMover)
    {
        core.setHoverMoverForTest(hoverMover);
    }

    void setOffScreenMoverForTest(Runnable offScreenMover)
    {
        core.setOffScreenMoverForTest(offScreenMover);
    }

    void setMiddleMouseDraggerForTest(BiConsumer<Point, Point> middleMouseDragger)
    {
        core.setMiddleMouseDraggerForTest(middleMouseDragger);
    }

    void setWheelScrollerForTest(BiConsumer<Point, Boolean> wheelScroller)
    {
        core.setWheelScrollerForTest(wheelScroller);
    }

    void setCanvasPointProjectorForTest(BiFunction<Client, LocalPoint, Point> canvasPointProjector)
    {
        core.setCanvasPointProjectorForTest(canvasPointProjector);
    }

    void setKeyHolderForTest(BiConsumer<Integer, Long> keyHolder)
    {
        core.setKeyHolderForTest(keyHolder);
    }

    void setShiftActionsForTest(Runnable shiftHolder, Runnable shiftReleaser)
    {
        core.setShiftActionsForTest(shiftHolder, shiftReleaser);
    }

    void setPausedSupplierForTest(BooleanSupplier pausedSupplier)
    {
        core.setPausedSupplierForTest(pausedSupplier);
    }

    void setTabIndexReaderForTest(ToIntFunction<Client> tabIndexReader)
    {
        core.setTabIndexReaderForTest(tabIndexReader);
    }

    void setCursorPosSupplierForTest(Supplier<Point> cursorPosSupplier)
    {
        core.setCursorPosSupplierForTest(cursorPosSupplier);
    }

    void setSleeperForTest(LongConsumer sleeper)
    {
        core.setSleeperForTest(sleeper);
    }

    public boolean isSporeSequenceInFlight()
    {
        return sporeSequenceInFlight.get();
    }

    public boolean hasPendingUrgentWork()
    {
        return core.hasPendingUrgentWork();
    }

    public Point getCursorPosition()
    {
        return core.getCursorPosition();
    }

    public void ensureCombatMouseSpeed(HumanizationProfile profile)
    {
        core.ensureActiveMouseSpeed(toShared(profile));
    }

    public void restoreMouseSpeed()
    {
        core.restoreMouseSpeed();
    }

    public void cancelPending()
    {
        cancelPending(false);
    }

    public void cancelPending(boolean preserveEscapeTeleport)
    {
        sporeSequenceInFlight.set(false);
        core.cancelPending(preserveEscapeTeleport);
    }

    public void shutdown()
    {
        sporeSequenceInFlight.set(false);
        core.shutdown();
    }

    // =========================================================================
    // Tab Switching & Hotkeys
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
        return core.ensureTabOpen(
                client,
                clientThread,
                toShared(resolveProfile(config)),
                resolveStopAutomationKeyCode(config),
                toCoreHumanizer(humanizer),
                targetTab,
                genCounter,
                expectedGen,
                activeGuard);
    }

    public static int resolveTabHotkey(Client client, InterfaceTab tab)
    {
        return HelperHumanizedInput.resolveTabHotkey(client, tab);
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
        return HelperHumanizedInput.resolveTabStoneBounds(client, tab);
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
        core.schedulePrayerToggle(
                client,
                clientThread,
                toShared(resolveProfile(config)),
                resolveStopAutomationKeyCode(config),
                toCoreHumanizer(humanizer),
                prayer,
                desiredActive,
                delayMs,
                urgent,
                allowReturnHome,
                activeGuard);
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
        scheduleInventoryAction(
                client, clientThread, config, null, false,
                preferredSlot, itemId, option, defaultIdentifier, delayMs, urgent, isEscape, activeGuard);
    }

    public void scheduleInventoryAction(
            Client client,
            ClientThread clientThread,
            VardorvisConfig config,
            VardorvisHumanizer humanizer,
            boolean allowSafeMinorMistakes,
            int preferredSlot,
            int itemId,
            String option,
            int defaultIdentifier,
            int delayMs,
            boolean urgent,
            boolean isEscape,
            BooleanSupplier activeGuard)
    {
        core.scheduleInventoryAction(
                client,
                clientThread,
                toShared(resolveProfile(config)),
                resolveStopAutomationKeyCode(config),
                toCoreHumanizer(humanizer),
                allowSafeMinorMistakes,
                preferredSlot,
                itemId,
                option,
                defaultIdentifier,
                delayMs,
                urgent,
                isEscape,
                activeGuard);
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
        scheduleComboEat(
                client, clientThread, config, null,
                hardFoodSlot, hardFoodId, karambwanSlot, karambwanId, initialDelayMs, comboGapMs, activeGuard);
    }

    public void scheduleComboEat(
            Client client,
            ClientThread clientThread,
            VardorvisConfig config,
            VardorvisHumanizer humanizer,
            int hardFoodSlot,
            int hardFoodId,
            int karambwanSlot,
            int karambwanId,
            int initialDelayMs,
            int comboGapMs,
            BooleanSupplier activeGuard)
    {
        core.scheduleComboEat(
                client,
                clientThread,
                toShared(resolveProfile(config)),
                resolveStopAutomationKeyCode(config),
                toCoreHumanizer(humanizer),
                hardFoodSlot,
                hardFoodId,
                karambwanSlot,
                karambwanId,
                initialDelayMs,
                comboGapMs,
                activeGuard);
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
        core.scheduleSpellCast(
                client,
                clientThread,
                toShared(resolveProfile(config)),
                resolveStopAutomationKeyCode(config),
                toCoreHumanizer(humanizer),
                componentId,
                spellName,
                delayMs,
                activeGuard);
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
        core.scheduleOrbClick(client, clientThread, componentId, identifier, option, target, delayMs, activeGuard);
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
        scheduleWalkTile(client, clientThread, plugin, templateTile, null, humanizer, profile, delayMs, urgent, false, activeGuard);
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
        scheduleWalkTile(client, clientThread, plugin, templateTile, null, humanizer, profile, delayMs, urgent, doubleClick, activeGuard);
    }

    public void scheduleWalkTile(
            Client client,
            ClientThread clientThread,
            VardorvisPlugin plugin,
            WorldPoint templateTile,
            WorldPoint misclickTemplateTile,
            VardorvisHumanizer humanizer,
            HumanizationProfile profile,
            int delayMs,
            boolean urgent,
            boolean doubleClick,
            BooleanSupplier activeGuard)
    {
        if (plugin == null)
        {
            return;
        }
        core.scheduleWalkPoint(
                client,
                clientThread,
                plugin::toInstanceLocalPoint,
                templateTile,
                misclickTemplateTile,
                toCoreHumanizer(humanizer),
                toShared(profile),
                delayMs,
                urgent,
                doubleClick,
                activeGuard);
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
        core.scheduleNpcAction(
                client,
                clientThread,
                boss,
                action -> action.equalsIgnoreCase("Attack"),
                toCoreHumanizer(humanizer),
                toShared(profile),
                delayMs,
                doubleClick,
                activeGuard);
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
        scheduleGroundLoot(
                client, clientThread, localPoint, itemId, itemName, null, HumanizationProfile.BALANCED, delayMs, activeGuard);
    }

    public void scheduleGroundLoot(
            Client client,
            ClientThread clientThread,
            LocalPoint localPoint,
            int itemId,
            String itemName,
            VardorvisHumanizer humanizer,
            HumanizationProfile profile,
            int delayMs,
            BooleanSupplier activeGuard)
    {
        core.scheduleGroundLoot(
                client,
                clientThread,
                localPoint,
                itemId,
                itemName,
                toCoreHumanizer(humanizer),
                toShared(profile),
                delayMs,
                activeGuard);
    }

    public void scheduleStrangleSequence(
            Client client,
            ClientThread clientThread,
            VardorvisHumanizer humanizer,
            VardorvisConfig config,
            VardorvisVariant variant,
            BooleanSupplier activeGuard)
    {
        scheduleStrangleSequence(client, clientThread, humanizer, config, variant, false, 99, 0, activeGuard);
    }

    public void scheduleStrangleSequence(
            Client client,
            ClientThread clientThread,
            VardorvisHumanizer humanizer,
            VardorvisConfig config,
            VardorvisVariant variant,
            boolean allowSafeMinorMistakes,
            int currentHp,
            int bleedTicksRemaining,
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
        final AtomicLong primaryGen = core.getPrimaryGeneration();
        final long myGen = primaryGen.get();

        Runnable sequenceTask = () -> {
            if (!core.isStillValid(primaryGen, myGen, activeGuard))
            {
                return;
            }
            List<VardorvisHumanizer.SporeTarget> snapshot = core.runOnClientThread(client, clientThread, () -> collectActiveSpores(client));
            if (snapshot == null || snapshot.isEmpty())
            {
                return;
            }
            List<VardorvisHumanizer.SporeTarget> ordered = humanizer.orderSpores(
                    snapshot, core.getCursorPosition(), profile);
            int misclickIdx = -1;
            if (humanizer.shouldMisclickSpore(profile, allowSafeMinorMistakes, variant, currentHp, bleedTicksRemaining, ordered.size()))
            {
                misclickIdx = humanizer.getRandom().nextInt(ordered.size());
            }
            Rectangle viewport = core.runOnClientThread(client, clientThread, () -> HelperHumanizedInput.resolveViewportBounds(client));

            for (int i = 0; i < ordered.size(); i++)
            {
                if (!core.isStillValid(primaryGen, myGen, activeGuard))
                {
                    return;
                }
                VardorvisHumanizer.SporeTarget target = ordered.get(i);
                VardorvisHumanizer.SporeTarget live = core.runOnClientThread(client, clientThread, () -> {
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

                if (i == misclickIdx && live.getBounds() != null)
                {
                    Point missPt = HelperHumanizedInput.sampleNearMissPoint(live.getBounds(), viewport, humanizer.getRandom());
                    if (missPt != null)
                    {
                        core.clickRawPoint(missPt);
                        if (!core.isSynchronousTestMode())
                        {
                            core.sleepMs(humanizer.sampleLogNormalMs(90, 210, 1.0));
                        }
                        if (!core.isStillValid(primaryGen, myGen, activeGuard))
                        {
                            return;
                        }
                        live = core.runOnClientThread(client, clientThread, () -> {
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
                    }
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
                    core.invokeMenu(entry, live.getBounds());
                }
                else
                {
                    Point clickPt = Rs2UiHelper.getClickingPoint(live.getBounds(), true, false);
                    core.clickRawPoint(clickPt);
                }

                if (i < ordered.size() - 1)
                {
                    int stepDelay = humanizer.sampleStrangleStepDelayMs(profile, variant);
                    if (stepDelay > 0 && !core.isSynchronousTestMode())
                    {
                        core.sleepMs(stepDelay);
                    }
                }
            }
        };

        core.scheduleTask(initialDelay, true, false, activeGuard, sequenceTask, () -> sporeSequenceInFlight.set(false));
    }

    // =========================================================================
    // Anticipatory Hover, Idle Realism, Camera Drag & Zoom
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
        core.scheduleHover(
                client,
                clientThread,
                targetBoundsSupplier,
                toCoreHumanizer(humanizer),
                toShared(profile),
                delayMs,
                activeGuard);
    }

    public void scheduleOffCanvasDrift(int delayMs, BooleanSupplier activeGuard)
    {
        core.scheduleOffCanvasDrift(delayMs, activeGuard);
    }

    public void scheduleMouseFidget(
            Client client,
            ClientThread clientThread,
            VardorvisHumanizer humanizer,
            HumanizationProfile profile,
            int delayMs,
            BooleanSupplier activeGuard)
    {
        core.scheduleMouseFidget(
                client,
                clientThread,
                toCoreHumanizer(humanizer),
                toShared(profile),
                delayMs,
                activeGuard);
    }

    public void scheduleScrollZoom(
            Client client,
            ClientThread clientThread,
            int direction,
            int delayMs,
            BooleanSupplier activeGuard)
    {
        core.scheduleScrollZoom(client, clientThread, direction, delayMs, activeGuard);
    }

    public void scheduleCameraMiddleMouseDrag(
            Client client,
            ClientThread clientThread,
            VardorvisHumanizer humanizer,
            int deltaX,
            int deltaY,
            int delayMs,
            BooleanSupplier activeGuard)
    {
        scheduleCameraMiddleMouseDrag(
                client, clientThread, humanizer, deltaX, deltaY, delayMs, false, false, activeGuard);
    }

    public void scheduleCameraMiddleMouseDrag(
            Client client,
            ClientThread clientThread,
            VardorvisHumanizer humanizer,
            int deltaX,
            int deltaY,
            int delayMs,
            boolean nearCurrentCursor,
            boolean brisk,
            BooleanSupplier activeGuard)
    {
        core.scheduleCameraMiddleMouseDrag(
                client,
                clientThread,
                toCoreHumanizer(humanizer),
                deltaX,
                deltaY,
                delayMs,
                nearCurrentCursor,
                brisk,
                activeGuard);
    }

    public void scheduleCameraArrowNudge(int yawHoldMs, int pitchHoldMs, int delayMs, BooleanSupplier activeGuard)
    {
        core.scheduleCameraArrowNudge(yawHoldMs, pitchHoldMs, delayMs, activeGuard);
    }

    public void scheduleQuickPrayerOrbToggle(
            Client client,
            ClientThread clientThread,
            boolean desiredActive,
            int delayMs,
            BooleanSupplier activeGuard)
    {
        core.scheduleQuickPrayerOrbToggle(client, clientThread, desiredActive, delayMs, activeGuard);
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
        core.scheduleHarmlessTabGlance(
                client,
                clientThread,
                toShared(resolveProfile(config)),
                resolveStopAutomationKeyCode(config),
                toCoreHumanizer(humanizer),
                glanceTab,
                returnTab,
                delayMs,
                activeGuard);
    }

    public static boolean canSafelyUseQuickPrayersForMeleeStart(Client client)
    {
        return HelperHumanizedInput.canSafelyUseQuickPrayersForMeleeStart(client);
    }

    public static Map<Integer, Point> snapshotInventorySlotCenters(Client client)
    {
        return HelperHumanizedInput.snapshotInventorySlotCenters(client);
    }

    private static List<VardorvisHumanizer.SporeTarget> collectActiveSpores(Client client)
    {
        List<VardorvisHumanizer.SporeTarget> list = new java.util.ArrayList<>(6);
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
}
