package net.runelite.client.plugins.microbot.mortimerslayer;

import com.google.inject.Provides;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Item;
import net.runelite.api.ItemComposition;
import net.runelite.api.ItemContainer;
import net.runelite.api.Skill;
import net.runelite.api.events.ClientTick;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.events.VarbitChanged;
import net.runelite.api.events.WidgetClosed;
import net.runelite.api.events.WidgetLoaded;
import net.runelite.api.gameval.DBTableID;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.VarPlayerID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.microbot.mortimerslayer.MortimerModels.ActiveMortimerTask;
import net.runelite.client.plugins.microbot.mortimerslayer.MortimerModels.EvaluatedTaskChoice;
import net.runelite.client.plugins.microbot.mortimerslayer.MortimerModels.MethodAvailability;
import net.runelite.client.plugins.microbot.mortimerslayer.MortimerModels.MortimerGoal;
import net.runelite.client.plugins.microbot.mortimerslayer.MortimerModels.MortimerModifier;
import net.runelite.client.plugins.microbot.mortimerslayer.MortimerModels.MortimerModifierType;
import net.runelite.client.plugins.microbot.mortimerslayer.MortimerModels.MortimerStateSnapshot;
import net.runelite.client.plugins.microbot.mortimerslayer.MortimerModels.OfferedTaskChoice;
import net.runelite.client.plugins.microbot.mortimerslayer.MortimerModels.SpecialItemCheckResult;
import net.runelite.client.plugins.microbot.mortimerslayer.overlays.MortimerActiveTaskHudOverlay;
import net.runelite.client.plugins.microbot.mortimerslayer.overlays.MortimerChoiceHudOverlay;
import net.runelite.client.plugins.microbot.mortimerslayer.overlays.MortimerChoiceWidgetOverlay;
import net.runelite.client.plugins.microbot.mortimerslayer.ui.MortimerSlayerPanel;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;
import net.runelite.client.ui.overlay.OverlayManager;

import javax.inject.Inject;
import javax.swing.SwingUtilities;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Slf4j
@PluginDescriptor(
        name = "Mortimer Slayer Helper",
        description = "Ranks Mortimer Slayer task choices by goal (Rush 50, XP/hr, AFK, Superior hunt) with direct window highlights, HUD comparison, active task guide, and sidebar reference.",
        tags = {"user", "slayer", "mortimer", "helper", "overlay", "afk", "xp", "microbot"},
        enabledByDefault = false
)
public class MortimerSlayerPlugin extends Plugin
{
    private static final int MORTIMER_SLAYER_MASTER_ID = 10;

    @Inject
    private Client client;

    @Inject
    private ClientThread clientThread;

    @Inject
    private ConfigManager configManager;

    @Inject
    private OverlayManager overlayManager;

    @Inject
    private ClientToolbar clientToolbar;

    @Inject
    private MortimerSlayerConfig config;

    @Inject
    private MortimerChoiceWidgetOverlay choiceWidgetOverlay;

    @Inject
    private MortimerChoiceHudOverlay choiceHudOverlay;

    @Inject
    private MortimerActiveTaskHudOverlay activeTaskHudOverlay;

    private volatile MortimerSlayerPanel sidebarPanel;
    private volatile NavigationButton navButton;

    @Getter
    private volatile MortimerStateSnapshot stateSnapshot = MortimerStateSnapshot.empty();

    private volatile boolean pendingChoiceLayoutCapture = false;
    private volatile int layoutCaptureTicksRemaining = 0;
    private static final int MAX_LAYOUT_CAPTURE_TICKS = 20;

    @Provides
    MortimerSlayerConfig provideConfig(ConfigManager configManager)
    {
        return configManager.getConfig(MortimerSlayerConfig.class);
    }

    @Override
    protected void startUp()
    {
        stateSnapshot = MortimerStateSnapshot.empty();
        pendingChoiceLayoutCapture = false;
        layoutCaptureTicksRemaining = 0;

        if (overlayManager != null)
        {
            if (choiceWidgetOverlay != null)
            {
                overlayManager.add(choiceWidgetOverlay);
            }
            if (choiceHudOverlay != null)
            {
                overlayManager.add(choiceHudOverlay);
            }
            if (activeTaskHudOverlay != null)
            {
                overlayManager.add(activeTaskHudOverlay);
            }
        }

        setupSidebarPanel();

        if (clientThread != null)
        {
            clientThread.invokeLater(() -> {
                refreshState();
            });
        }
    }

    @Override
    protected void shutDown()
    {
        pendingChoiceLayoutCapture = false;
        layoutCaptureTicksRemaining = 0;
        stateSnapshot = MortimerStateSnapshot.empty();

        if (overlayManager != null)
        {
            if (choiceWidgetOverlay != null)
            {
                overlayManager.remove(choiceWidgetOverlay);
            }
            if (choiceHudOverlay != null)
            {
                overlayManager.remove(choiceHudOverlay);
            }
            if (activeTaskHudOverlay != null)
            {
                overlayManager.remove(activeTaskHudOverlay);
            }
        }

        removeSidebarPanel();

        if (clientThread != null)
        {
            clientThread.invokeLater(() -> {
                if (client != null)
                {
                    client.clearHintArrow();
                }
            });
        }
    }

    public MethodAvailability buildMethodAvailability()
    {
        if (config == null)
        {
            return MethodAvailability.allEnabled();
        }
        return MethodAvailability.builder()
                .useBarrage(config.useBarrage())
                .useCannon(config.useCannon())
                .useVenatorBow(config.useVenatorBow())
                .useBracelets(config.useBracelets())
                .useWildernessCave(config.useWildernessCave())
                .build();
    }

    @Subscribe
    public void onGameStateChanged(GameStateChanged event)
    {
        GameState state = event.getGameState();
        if (state == GameState.LOGIN_SCREEN || state == GameState.HOPPING || state == GameState.CONNECTION_LOST)
        {
            pendingChoiceLayoutCapture = false;
            publishSnapshot(MortimerStateSnapshot.empty());
        }
        else if (state == GameState.LOGGED_IN && clientThread != null)
        {
            clientThread.invokeLater(() -> {
                refreshState();
            });
        }
    }

    @Subscribe
    public void onGameTick(GameTick event)
    {
        refreshState();
    }

    @Subscribe
    public void onItemContainerChanged(ItemContainerChanged event)
    {
        int id = event.getContainerId();
        if (id == InventoryID.WORN || id == InventoryID.INV)
        {
            if (client != null && client.getGameState() == GameState.LOGGED_IN)
            {
                refreshState();
            }
        }
    }

    @Subscribe
    public void onClientTick(ClientTick event)
    {
        if (!pendingChoiceLayoutCapture)
        {
            return;
        }
        if (layoutCaptureTicksRemaining <= 0)
        {
            pendingChoiceLayoutCapture = false;
            return;
        }
        layoutCaptureTicksRemaining--;
        refreshState();
        MortimerStateSnapshot snap = stateSnapshot;
        if (!snap.isChoiceInterfaceOpen())
        {
            pendingChoiceLayoutCapture = false;
            layoutCaptureTicksRemaining = 0;
            return;
        }
        List<EvaluatedTaskChoice> choices = snap.getEvaluatedChoices();
        if (choices != null && !choices.isEmpty())
        {
            boolean allHaveBounds = true;
            for (EvaluatedTaskChoice e : choices)
            {
                if (e.getOffered().getCardBounds() == null)
                {
                    allHaveBounds = false;
                    break;
                }
            }
            if (allHaveBounds)
            {
                pendingChoiceLayoutCapture = false;
                layoutCaptureTicksRemaining = 0;
            }
        }
    }

    @Subscribe
    public void onWidgetLoaded(WidgetLoaded event)
    {
        if (event.getGroupId() == InterfaceID.SLAYER_TASK_CHOICE)
        {
            pendingChoiceLayoutCapture = true;
            layoutCaptureTicksRemaining = MAX_LAYOUT_CAPTURE_TICKS;
            refreshState();
        }
    }

    @Subscribe
    public void onWidgetClosed(WidgetClosed event)
    {
        if (event.getGroupId() == InterfaceID.SLAYER_TASK_CHOICE)
        {
            pendingChoiceLayoutCapture = false;
            layoutCaptureTicksRemaining = 0;
            refreshState();
        }
    }

    @Subscribe
    public void onVarbitChanged(VarbitChanged event)
    {
        if (isRelevantVarChange(event.getVarbitId(), event.getVarpId()))
        {
            if (clientThread != null)
            {
                clientThread.invokeLater(() -> {
                    refreshState();
                });
            }
        }
    }

    @Subscribe
    public void onConfigChanged(ConfigChanged event)
    {
        if (!MortimerSlayerConfig.GROUP.equals(event.getGroup()))
        {
            return;
        }
        if ("showSidebarPanel".equals(event.getKey()))
        {
            SwingUtilities.invokeLater(() -> {
                if (config != null && config.showSidebarPanel())
                {
                    setupSidebarPanel();
                }
                else
                {
                    removeSidebarPanel();
                }
            });
        }
        if (clientThread != null)
        {
            clientThread.invokeLater(() -> {
                refreshState();
            });
        }
    }

    void refreshState()
    {
        if (client == null || client.getGameState() != GameState.LOGGED_IN)
        {
            publishSnapshot(MortimerStateSnapshot.empty());
            return;
        }

        int mortimerCompleted = Math.max(0, client.getVarpValue(VarPlayerID.SLAYER_MORTIMER_TASKS_COMPLETED));
        int slayerLevel = client.getRealSkillLevel(Skill.SLAYER);
        boolean rolledByPartner = client.getVarbitValue(VarbitID.SLAYER_TASK_CHOICE_ROLLED_BY_PARTNER) == 1;

        MortimerTask blocked1 = resolveTaskBySlayerId(client.getVarbitValue(VarbitID.SLAYER_BLOCKED_MORTIMER_1));
        MortimerTask blocked2 = resolveTaskBySlayerId(client.getVarbitValue(VarbitID.SLAYER_BLOCKED_MORTIMER_2));

        MortimerGoal configuredGoal = config != null ? config.rankingGoal() : MortimerGoal.AUTO_RUSH_50_THEN_XP;
        MortimerGoal effectiveGoal = MortimerTaskEvaluator.resolveEffectiveGoal(configuredGoal, mortimerCompleted);
        MethodAvailability avail = buildMethodAvailability();

        Widget frameWidget = client.getWidget(InterfaceID.SlayerTaskChoice.FRAME);
        Widget contentWidget = client.getWidget(InterfaceID.SlayerTaskChoice.CONTENT);
        boolean choiceOpen = isVisible(frameWidget) || isVisible(contentWidget);
        Rectangle frameBounds = isVisible(frameWidget) ? frameWidget.getBounds() : null;

        List<EvaluatedTaskChoice> evaluatedChoices = Collections.emptyList();
        if (choiceOpen)
        {
            List<OfferedTaskChoice> varbitChoices = readVarbitChoices();
            List<OfferedTaskChoice> merged = MortimerWidgetScanner.scanAndMerge(contentWidget, frameWidget, varbitChoices);
            evaluatedChoices = MortimerTaskEvaluator.rankChoices(merged, effectiveGoal, avail);
        }

        ActiveMortimerTask activeTask = readActiveMortimerTask(effectiveGoal, avail);

        MortimerStateSnapshot next = MortimerStateSnapshot.builder()
                .loggedIn(true)
                .choiceInterfaceOpen(choiceOpen)
                .mortimerTasksCompleted(mortimerCompleted)
                .slayerLevel(slayerLevel)
                .rolledByPartner(rolledByPartner)
                .blockedSlot1(blocked1)
                .blockedSlot2(blocked2)
                .effectiveGoal(effectiveGoal)
                .evaluatedChoices(evaluatedChoices)
                .activeTask(activeTask)
                .choiceFrameBounds(frameBounds)
                .build();

        publishSnapshot(next);
    }

    private void publishSnapshot(MortimerStateSnapshot next)
    {
        MortimerStateSnapshot prev = this.stateSnapshot;
        this.stateSnapshot = next;
        MortimerSlayerPanel panel = this.sidebarPanel;
        if (panel != null && !next.equals(prev))
        {
            panel.updateFromSnapshot(next);
        }
    }

    private List<OfferedTaskChoice> readVarbitChoices()
    {
        int[] taskVarbits = {
                VarbitID.SLAYER_CHOOSE_TASK_1,
                VarbitID.SLAYER_CHOOSE_TASK_2,
                VarbitID.SLAYER_CHOOSE_TASK_3
        };
        int[] modIdVarbits = {
                VarbitID.SLAYER_CHOOSE_TASK_1_MODIFIER_ID,
                VarbitID.SLAYER_CHOOSE_TASK_2_MODIFIER_ID,
                VarbitID.SLAYER_CHOOSE_TASK_3_MODIFIER_ID
        };
        int[] modValVarbits = {
                VarbitID.SLAYER_CHOOSE_TASK_1_MODIFIER_VALUE,
                VarbitID.SLAYER_CHOOSE_TASK_2_MODIFIER_VALUE,
                VarbitID.SLAYER_CHOOSE_TASK_3_MODIFIER_VALUE
        };
        int[] modNegVarbits = {
                VarbitID.SLAYER_CHOOSE_TASK_1_MODIFIER_NEGATIVE,
                VarbitID.SLAYER_CHOOSE_TASK_2_MODIFIER_NEGATIVE,
                VarbitID.SLAYER_CHOOSE_TASK_3_MODIFIER_NEGATIVE
        };

        List<OfferedTaskChoice> list = new ArrayList<>(3);
        for (int i = 0; i < 3; i++)
        {
            int rawTaskId = client.getVarbitValue(taskVarbits[i]);
            if (rawTaskId <= 0)
            {
                continue;
            }
            MortimerTask task = resolveTaskBySlayerId(rawTaskId);
            if (task == null)
            {
                continue;
            }
            MortimerModifier mod = readModifier(
                    client.getVarbitValue(modIdVarbits[i]),
                    client.getVarbitValue(modValVarbits[i]),
                    client.getVarbitValue(modNegVarbits[i]) == 1);

            list.add(OfferedTaskChoice.builder()
                    .slotIndex(i)
                    .task(task)
                    .modifier(mod)
                    .displayedMin(task.getBaseMinAmount())
                    .displayedMax(task.getBaseMaxAmount())
                    .build());
        }
        return list;
    }

    private ActiveMortimerTask readActiveMortimerTask(MortimerGoal effectiveGoal, MethodAvailability avail)
    {
        int remaining = client.getVarpValue(VarPlayerID.SLAYER_COUNT);
        if (remaining <= 0)
        {
            return null;
        }
        int master = client.getVarbitValue(VarbitID.SLAYER_MASTER);
        int modId = client.getVarbitValue(VarbitID.SLAYER_MODIFIER_ID);
        if (master != MORTIMER_SLAYER_MASTER_ID && modId <= 0)
        {
            return null;
        }
        int taskId = client.getVarpValue(VarPlayerID.SLAYER_TARGET);
        MortimerTask task = resolveTaskBySlayerId(taskId);
        if (task == null)
        {
            return null;
        }

        int modVal = client.getVarbitValue(VarbitID.SLAYER_MODIFIER_VALUE);
        boolean modNeg = client.getVarbitValue(VarbitID.SLAYER_MODIFIER_NEGATIVE) == 1;
        MortimerModifier mod = readModifier(modId, modVal, modNeg);

        int initialAmount = client.getVarpValue(VarPlayerID.SLAYER_COUNT_ORIGINAL);
        if (mod.getType() == MortimerModifierType.QUANTITY)
        {
            initialAmount = Math.max(remaining, initialAmount + mod.getSignedValue());
        }
        if (initialAmount <= 0)
        {
            initialAmount = remaining;
        }

        // Evaluate using remaining count so time-left reflects progress dynamically.
        OfferedTaskChoice asOffered = OfferedTaskChoice.builder()
                .slotIndex(0)
                .task(task)
                .modifier(mod.getType() == MortimerModifierType.QUANTITY ? MortimerModifier.none() : mod)
                .displayedMin(remaining)
                .displayedMax(remaining)
                .build();
        EvaluatedTaskChoice eval = MortimerTaskEvaluator.evaluateTask(asOffered, effectiveGoal, avail);
        List<SpecialItemCheckResult> specialChecks = evaluateSpecialItems(task);

        return ActiveMortimerTask.builder()
                .task(task)
                .modifier(mod)
                .remaining(remaining)
                .initialAmount(initialAmount)
                .evaluation(eval)
                .specialItemChecks(specialChecks)
                .build();
    }

    private List<SpecialItemCheckResult> evaluateSpecialItems(MortimerTask task)
    {
        if (MortimerSpecialItemChecker.getRequirementsFor(task).isEmpty())
        {
            return Collections.emptyList();
        }
        Set<Integer> wornIds = new HashSet<>();
        Set<String> wornNames = new HashSet<>();
        collectContainerItems(InventoryID.WORN, wornIds, wornNames);

        Set<Integer> invIds = new HashSet<>();
        Set<String> invNames = new HashSet<>();
        collectContainerItems(InventoryID.INV, invIds, invNames);

        boolean kourendElite = client.getVarbitValue(VarbitID.KOUREND_DIARY_ELITE_COMPLETE) == 1;
        return MortimerSpecialItemChecker.evaluate(task, wornIds, wornNames, invIds, invNames, kourendElite);
    }

    private void collectContainerItems(int containerId, Set<Integer> outIds, Set<String> outLowerNames)
    {
        ItemContainer container = client.getItemContainer(containerId);
        if (container == null)
        {
            return;
        }
        Item[] items = container.getItems();
        if (items == null)
        {
            return;
        }
        for (Item item : items)
        {
            if (item == null || item.getId() <= 0)
            {
                continue;
            }
            int itemId = item.getId();
            outIds.add(itemId);
            try
            {
                ItemComposition comp = client.getItemDefinition(itemId);
                if (comp != null && comp.getName() != null)
                {
                    outLowerNames.add(comp.getName().toLowerCase(Locale.ROOT));
                }
            }
            catch (RuntimeException ex)
            {
                log.debug("Failed to resolve item definition for {}", itemId, ex);
            }
        }
    }

    private MortimerTask resolveTaskBySlayerId(int slayerTaskId)
    {
        if (slayerTaskId <= 0 || client == null)
        {
            return null;
        }
        try
        {
            List<Integer> rows = client.getDBRowsByValue(
                    DBTableID.SlayerTask.ID,
                    DBTableID.SlayerTask.COL_ID,
                    0,
                    slayerTaskId);
            if (rows == null || rows.isEmpty())
            {
                return null;
            }
            int dbRow = rows.get(0);
            MortimerTask byRow = MortimerTask.fromDbRow(dbRow);
            if (byRow != null)
            {
                return byRow;
            }
            Object[] names = client.getDBTableField(dbRow, DBTableID.SlayerTask.COL_NAME_UPPERCASE, 0);
            if (names != null && names.length > 0 && names[0] instanceof String)
            {
                return MortimerTask.fromName((String) names[0]);
            }
        }
        catch (RuntimeException ex)
        {
            log.debug("Failed to resolve slayer task id {}", slayerTaskId, ex);
        }
        return null;
    }

    private MortimerModifier readModifier(int modId, int rawValue, boolean isNegative)
    {
        MortimerModifierType type = resolveModifierType(modId);
        if (type == MortimerModifierType.NONE)
        {
            return MortimerModifier.none();
        }
        int signed = isNegative ? -Math.abs(rawValue) : Math.abs(rawValue);
        return MortimerModifier.builder()
                .type(type)
                .signedValue(signed)
                .rawLabel(type.formatValue(signed))
                .build();
    }

    private MortimerModifierType resolveModifierType(int modifierId)
    {
        if (modifierId <= 0)
        {
            return MortimerModifierType.NONE;
        }
        if (client != null)
        {
            try
            {
                List<Integer> rows = client.getDBRowsByValue(
                        DBTableID.SlayerModifiers.ID,
                        DBTableID.SlayerModifiers.COL_ID,
                        0,
                        modifierId);
                if (rows != null && !rows.isEmpty())
                {
                    int row = rows.get(0);
                    switch (row)
                    {
                        case DBTableID.SlayerModifiers.Row.SLAYER_MODIFIER_POINTS:
                            return MortimerModifierType.POINTS;
                        case DBTableID.SlayerModifiers.Row.SLAYER_MODIFIER_QUANTITY:
                            return MortimerModifierType.QUANTITY;
                        case DBTableID.SlayerModifiers.Row.SLAYER_MODIFIER_CLUES:
                            return MortimerModifierType.CLUES;
                        case DBTableID.SlayerModifiers.Row.SLAYER_MODIFIER_SUPERIOR_CHANCE:
                            return MortimerModifierType.SUPERIOR_CHANCE;
                        case DBTableID.SlayerModifiers.Row.SLAYER_MODIFIER_XP_BOOST:
                            return MortimerModifierType.XP_BOOST;
                        case DBTableID.SlayerModifiers.Row.SLAYER_MODIFIER_NONE:
                        default:
                            return MortimerModifierType.NONE;
                    }
                }
            }
            catch (RuntimeException ex)
            {
                log.debug("Failed to resolve modifier DB row for id {}", modifierId, ex);
            }
        }
        // Fallback numeric mapping verified against SlayerPlugin (QUANTITY == 2).
        switch (modifierId)
        {
            case 1:
                return MortimerModifierType.POINTS;
            case 2:
                return MortimerModifierType.QUANTITY;
            case 3:
                return MortimerModifierType.CLUES;
            case 4:
                return MortimerModifierType.SUPERIOR_CHANCE;
            case 5:
                return MortimerModifierType.XP_BOOST;
            default:
                return MortimerModifierType.NONE;
        }
    }

    private void setupSidebarPanel()
    {
        if (clientToolbar == null || config == null || !config.showSidebarPanel() || GraphicsEnvironment.isHeadless())
        {
            return;
        }
        Runnable install = () -> {
            removeSidebarPanelOnEdt();
            sidebarPanel = new MortimerSlayerPanel(this, config, configManager);
            sidebarPanel.updateFromSnapshot(stateSnapshot);
            navButton = NavigationButton.builder()
                    .tooltip("Mortimer Slayer Helper")
                    .icon(MortimerSlayerPanel.createSidebarIcon())
                    .priority(6)
                    .panel(sidebarPanel)
                    .build();
            clientToolbar.addNavigation(navButton);
        };
        if (SwingUtilities.isEventDispatchThread())
        {
            install.run();
        }
        else
        {
            SwingUtilities.invokeLater(install);
        }
    }

    private void removeSidebarPanel()
    {
        if (GraphicsEnvironment.isHeadless() && navButton == null)
        {
            sidebarPanel = null;
            return;
        }
        if (SwingUtilities.isEventDispatchThread())
        {
            removeSidebarPanelOnEdt();
        }
        else
        {
            SwingUtilities.invokeLater(this::removeSidebarPanelOnEdt);
        }
    }

    private void removeSidebarPanelOnEdt()
    {
        if (clientToolbar != null && navButton != null)
        {
            clientToolbar.removeNavigation(navButton);
        }
        navButton = null;
        sidebarPanel = null;
    }

    private static boolean isVisible(Widget w)
    {
        return w != null && !w.isHidden();
    }

    private static boolean isRelevantVarChange(int varbitId, int varpId)
    {
        return varpId == VarPlayerID.SLAYER_MORTIMER_TASKS_COMPLETED
                || varpId == VarPlayerID.SLAYER_TARGET
                || varpId == VarPlayerID.SLAYER_COUNT
                || varpId == VarPlayerID.SLAYER_COUNT_ORIGINAL
                || varpId == VarPlayerID.SLAYER_MODIFIERS
                || varbitId == VarbitID.SLAYER_MASTER
                || varbitId == VarbitID.SLAYER_MODIFIER_ID
                || varbitId == VarbitID.SLAYER_MODIFIER_VALUE
                || varbitId == VarbitID.SLAYER_MODIFIER_NEGATIVE
                || varbitId == VarbitID.SLAYER_BLOCKED_MORTIMER_1
                || varbitId == VarbitID.SLAYER_BLOCKED_MORTIMER_2
                || varbitId == VarbitID.SLAYER_CHOOSE_ROLLED_MASTER
                || varbitId == VarbitID.SLAYER_TASK_CHOICE_ROLLED_BY_PARTNER
                || varbitId == VarbitID.SLAYER_CHOOSE_TASK_1
                || varbitId == VarbitID.SLAYER_CHOOSE_TASK_2
                || varbitId == VarbitID.SLAYER_CHOOSE_TASK_3
                || varbitId == VarbitID.SLAYER_CHOOSE_TASK_1_BOSS_ID
                || varbitId == VarbitID.SLAYER_CHOOSE_TASK_2_BOSS_ID
                || varbitId == VarbitID.SLAYER_CHOOSE_TASK_3_BOSS_ID
                || varbitId == VarbitID.SLAYER_CHOOSE_TASK_1_MODIFIER_ID
                || varbitId == VarbitID.SLAYER_CHOOSE_TASK_2_MODIFIER_ID
                || varbitId == VarbitID.SLAYER_CHOOSE_TASK_3_MODIFIER_ID
                || varbitId == VarbitID.SLAYER_CHOOSE_TASK_1_MODIFIER_VALUE
                || varbitId == VarbitID.SLAYER_CHOOSE_TASK_2_MODIFIER_VALUE
                || varbitId == VarbitID.SLAYER_CHOOSE_TASK_3_MODIFIER_VALUE
                || varbitId == VarbitID.SLAYER_CHOOSE_TASK_1_MODIFIER_NEGATIVE
                || varbitId == VarbitID.SLAYER_CHOOSE_TASK_2_MODIFIER_NEGATIVE
                || varbitId == VarbitID.SLAYER_CHOOSE_TASK_3_MODIFIER_NEGATIVE
                || varbitId == VarbitID.KOUREND_DIARY_ELITE_COMPLETE;
    }
}
