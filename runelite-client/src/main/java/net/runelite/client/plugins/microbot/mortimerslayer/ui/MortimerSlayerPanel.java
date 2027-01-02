package net.runelite.client.plugins.microbot.mortimerslayer.ui;

import net.runelite.client.config.ConfigManager;
import net.runelite.client.plugins.microbot.mortimerslayer.MortimerModels.AfkTier;
import net.runelite.client.plugins.microbot.mortimerslayer.MortimerModels.EvaluatedTaskChoice;
import net.runelite.client.plugins.microbot.mortimerslayer.MortimerModels.MethodAvailability;
import net.runelite.client.plugins.microbot.mortimerslayer.MortimerModels.MortimerGoal;
import net.runelite.client.plugins.microbot.mortimerslayer.MortimerModels.MortimerStateSnapshot;
import net.runelite.client.plugins.microbot.mortimerslayer.MortimerModels.MortimerTaskCategory;
import net.runelite.client.plugins.microbot.mortimerslayer.MortimerSlayerConfig;
import net.runelite.client.plugins.microbot.mortimerslayer.MortimerSlayerPlugin;
import net.runelite.client.plugins.microbot.mortimerslayer.MortimerSpecialItemChecker;
import net.runelite.client.plugins.microbot.mortimerslayer.MortimerTask;
import net.runelite.client.plugins.microbot.mortimerslayer.MortimerTaskEvaluator;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.PluginPanel;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * RuneLite sidebar reference panel displaying Mortimer milestone progress, live offered
 * task choices, block-list advice, and a searchable/sortable 29-task table.
 * All UI updates run on the Swing EDT; zero client.* calls inside Swing listeners.
 */
public class MortimerSlayerPanel extends PluginPanel
{
    private static final Color COLOR_GOOD = new Color(46, 224, 130);
    private static final Color COLOR_AFK = new Color(77, 195, 255);
    private static final Color COLOR_WARN = new Color(255, 196, 84);
    private static final Color COLOR_BAD = new Color(235, 95, 95);
    private static final Color COLOR_LOCKED = new Color(90, 96, 108);
    private static final Color COLOR_SUBTLE = new Color(175, 180, 190);

    private enum CategoryFilter
    {
        ALL("All Tasks"),
        FAST("Fast"),
        SKIP("Skip"),
        SLOW("Slow");

        private final String label;

        CategoryFilter(String label)
        {
            this.label = label;
        }

        @Override
        public String toString()
        {
            return label;
        }
    }

    private enum SortMode
    {
        GOAL_SCORE("Goal Score"),
        XP_PER_HOUR("Est. XP/hr"),
        AFK_RATING("AFK Rating"),
        FASTEST_TIME("Fastest Time"),
        SUPERIOR_RATE("Superior Rate"),
        SLAYER_LEVEL("Slayer Level");

        private final String label;

        SortMode(String label)
        {
            this.label = label;
        }

        @Override
        public String toString()
        {
            return label;
        }
    }

    private final MortimerSlayerPlugin plugin;
    private final MortimerSlayerConfig config;
    private final ConfigManager configManager;

    private final JLabel progressLabel = new JLabel("Tasks: 0 / 50");
    private final JLabel slayerLevelLabel = new JLabel("Slayer: -");
    private final JLabel nextMilestoneLabel = new JLabel("Next: Clue mod (0/15)");
    private final JLabel milestoneClues = createMilestoneBadge("15 Clues");
    private final JLabel milestoneSup = createMilestoneBadge("25 Sup");
    private final JLabel milestoneXp = createMilestoneBadge("40 XP");
    private final JLabel milestoneThird = createMilestoneBadge("50 3rd");

    private final JComboBox<MortimerGoal> goalBox = new JComboBox<>(MortimerGoal.values());
    private final JPanel liveChoicesPanel = new JPanel();
    private final JPanel blockListPanel = new JPanel();
    private final JTextField searchField = new JTextField();
    private final JComboBox<CategoryFilter> categoryBox = new JComboBox<>(CategoryFilter.values());
    private final JComboBox<SortMode> sortBox = new JComboBox<>(SortMode.values());
    private final JPanel taskListContainer = new JPanel();

    private volatile MortimerStateSnapshot lastSnapshot = MortimerStateSnapshot.empty();
    private boolean updatingControls = false;

    public MortimerSlayerPanel(
            MortimerSlayerPlugin plugin,
            MortimerSlayerConfig config,
            ConfigManager configManager)
    {
        super(true);
        this.plugin = plugin;
        this.config = config;
        this.configManager = configManager;

        setBackground(ColorScheme.DARK_GRAY_COLOR);
        setBorder(new EmptyBorder(8, 8, 8, 8));
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));

        buildHeader();
        add(Box.createVerticalStrut(6));
        buildGoalSelector();
        add(Box.createVerticalStrut(6));
        buildLiveChoicesSection();
        add(Box.createVerticalStrut(6));
        buildBlockListSection();
        add(Box.createVerticalStrut(6));
        buildTaskExplorer();

        updateFromSnapshot(MortimerStateSnapshot.empty());
    }

    public static BufferedImage createSidebarIcon()
    {
        BufferedImage img = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        try
        {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            // Dark rounded plate
            g.setColor(new Color(32, 24, 24));
            g.fillRoundRect(0, 0, 16, 16, 4, 4);
            // Crossed sword blade (crimson + silver)
            g.setStroke(new BasicStroke(2.0f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(new Color(220, 60, 60));
            g.drawLine(3, 13, 13, 3);
            g.setColor(new Color(255, 210, 90));
            g.drawLine(4, 9, 7, 12);
            // Stylized skull emblem
            g.setColor(new Color(238, 232, 218));
            g.fillOval(5, 3, 7, 6);
            g.fillRect(6, 7, 5, 3);
            // Eye sockets
            g.setColor(new Color(32, 24, 24));
            g.fillOval(6, 5, 2, 2);
            g.fillOval(9, 5, 2, 2);
        }
        finally
        {
            g.dispose();
        }
        return img;
    }

    public void updateFromSnapshot(MortimerStateSnapshot snapshot)
    {
        MortimerStateSnapshot safe = snapshot != null ? snapshot : MortimerStateSnapshot.empty();
        this.lastSnapshot = safe;
        SwingUtilities.invokeLater(() -> renderSnapshotOnEdt(safe));
    }

    private void buildHeader()
    {
        JPanel card = createSectionCard("Mortimer Slayer Helper");

        JPanel topRow = new JPanel(new BorderLayout());
        topRow.setOpaque(false);
        progressLabel.setFont(FontManager.getRunescapeBoldFont());
        progressLabel.setForeground(Color.WHITE);
        slayerLevelLabel.setFont(FontManager.getRunescapeSmallFont());
        slayerLevelLabel.setForeground(COLOR_SUBTLE);
        topRow.add(progressLabel, BorderLayout.WEST);
        topRow.add(slayerLevelLabel, BorderLayout.EAST);
        card.add(topRow);

        nextMilestoneLabel.setFont(FontManager.getRunescapeSmallFont());
        nextMilestoneLabel.setForeground(COLOR_WARN);
        nextMilestoneLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.add(Box.createVerticalStrut(3));
        card.add(nextMilestoneLabel);

        JPanel badgeGrid = new JPanel(new GridLayout(1, 4, 3, 0));
        badgeGrid.setOpaque(false);
        badgeGrid.setBorder(new EmptyBorder(4, 0, 0, 0));
        badgeGrid.add(milestoneClues);
        badgeGrid.add(milestoneSup);
        badgeGrid.add(milestoneXp);
        badgeGrid.add(milestoneThird);
        card.add(badgeGrid);

        add(card);
    }

    private void buildGoalSelector()
    {
        JPanel card = createSectionCard("Ranking Goal");
        goalBox.setMaximumSize(new Dimension(Integer.MAX_VALUE, 26));
        goalBox.setFont(FontManager.getRunescapeSmallFont());
        goalBox.setSelectedItem(config.rankingGoal());
        goalBox.addActionListener(e -> {
            if (updatingControls)
            {
                return;
            }
            MortimerGoal selected = (MortimerGoal) goalBox.getSelectedItem();
            if (selected != null && configManager != null)
            {
                configManager.setConfiguration(MortimerSlayerConfig.GROUP, "rankingGoal", selected);
            }
            rebuildTaskList();
        });
        card.add(goalBox);
        add(card);
    }

    private void buildLiveChoicesSection()
    {
        liveChoicesPanel.setLayout(new BoxLayout(liveChoicesPanel, BoxLayout.Y_AXIS));
        liveChoicesPanel.setBackground(ColorScheme.DARKER_GRAY_COLOR);
        liveChoicesPanel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(COLOR_GOOD, 1),
                new EmptyBorder(6, 6, 6, 6)));
        liveChoicesPanel.setAlignmentX(Component.LEFT_ALIGNMENT);
        liveChoicesPanel.setVisible(false);
        add(liveChoicesPanel);
    }

    private void buildBlockListSection()
    {
        blockListPanel.setLayout(new BoxLayout(blockListPanel, BoxLayout.Y_AXIS));
        blockListPanel.setBackground(ColorScheme.DARKER_GRAY_COLOR);
        blockListPanel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(ColorScheme.MEDIUM_GRAY_COLOR, 1),
                new EmptyBorder(6, 6, 6, 6)));
        blockListPanel.setAlignmentX(Component.LEFT_ALIGNMENT);
        add(blockListPanel);
    }

    private void buildTaskExplorer()
    {
        JPanel headerCard = createSectionCard("29-Task Explorer");

        searchField.setToolTipText("Search Mortimer tasks...");
        searchField.setMaximumSize(new Dimension(Integer.MAX_VALUE, 24));
        searchField.getDocument().addDocumentListener(new DocumentListener()
        {
            @Override
            public void insertUpdate(DocumentEvent e)
            {
                rebuildTaskList();
            }

            @Override
            public void removeUpdate(DocumentEvent e)
            {
                rebuildTaskList();
            }

            @Override
            public void changedUpdate(DocumentEvent e)
            {
                rebuildTaskList();
            }
        });
        headerCard.add(searchField);
        headerCard.add(Box.createVerticalStrut(4));

        JPanel filterRow = new JPanel(new GridLayout(1, 2, 4, 0));
        filterRow.setOpaque(false);
        categoryBox.setFont(FontManager.getRunescapeSmallFont());
        sortBox.setFont(FontManager.getRunescapeSmallFont());
        categoryBox.addActionListener(e -> rebuildTaskList());
        sortBox.addActionListener(e -> rebuildTaskList());
        filterRow.add(categoryBox);
        filterRow.add(sortBox);
        headerCard.add(filterRow);
        add(headerCard);

        add(Box.createVerticalStrut(4));
        taskListContainer.setLayout(new BoxLayout(taskListContainer, BoxLayout.Y_AXIS));
        taskListContainer.setOpaque(false);
        taskListContainer.setAlignmentX(Component.LEFT_ALIGNMENT);
        add(taskListContainer);
    }

    private void renderSnapshotOnEdt(MortimerStateSnapshot snapshot)
    {
        updatingControls = true;
        try
        {
            MortimerGoal configured = config.rankingGoal();
            if (goalBox.getSelectedItem() != configured)
            {
                goalBox.setSelectedItem(configured);
            }
        }
        finally
        {
            updatingControls = false;
        }

        int done = snapshot.getMortimerTasksCompleted();
        progressLabel.setText("Tasks: " + done + " / " + MortimerTaskEvaluator.MILESTONE_THIRD_CHOICE);
        slayerLevelLabel.setText(snapshot.isLoggedIn() ? "Slayer: " + snapshot.getSlayerLevel() : "Slayer: -");
        nextMilestoneLabel.setText(MortimerTaskEvaluator.nextMilestoneText(done));

        updateMilestoneBadge(milestoneClues, done >= MortimerTaskEvaluator.MILESTONE_CLUES);
        updateMilestoneBadge(milestoneSup, done >= MortimerTaskEvaluator.MILESTONE_SUPERIORS);
        updateMilestoneBadge(milestoneXp, done >= MortimerTaskEvaluator.MILESTONE_XP_BOOST);
        updateMilestoneBadge(milestoneThird, done >= MortimerTaskEvaluator.MILESTONE_THIRD_CHOICE);

        rebuildLiveChoices(snapshot);
        rebuildBlockList(snapshot);
        rebuildTaskList();
        revalidate();
        repaint();
    }

    private void rebuildLiveChoices(MortimerStateSnapshot snapshot)
    {
        liveChoicesPanel.removeAll();
        List<EvaluatedTaskChoice> choices = snapshot.getEvaluatedChoices();
        if (!snapshot.isChoiceInterfaceOpen() || choices == null || choices.isEmpty())
        {
            liveChoicesPanel.setVisible(false);
            return;
        }

        JLabel title = new JLabel("Live Task Choices");
        title.setFont(FontManager.getRunescapeBoldFont());
        title.setForeground(COLOR_GOOD);
        title.setAlignmentX(Component.LEFT_ALIGNMENT);
        liveChoicesPanel.add(title);
        liveChoicesPanel.add(Box.createVerticalStrut(4));

        for (EvaluatedTaskChoice eval : choices)
        {
            JPanel row = new JPanel(new BorderLayout(4, 2));
            row.setBackground(ColorScheme.DARK_GRAY_COLOR);
            row.setBorder(new EmptyBorder(4, 6, 4, 6));
            row.setAlignmentX(Component.LEFT_ALIGNMENT);

            String labelText = (eval.isBestPick() ? "[BEST] " : "")
                    + (eval.isMostAfk() && !eval.isBestPick() ? "[AFK] " : "")
                    + eval.getOffered().getTask().getDisplayName();
            JLabel name = new JLabel(labelText);
            name.setFont(FontManager.getRunescapeBoldFont());
            name.setForeground(eval.isBestPick() ? COLOR_GOOD
                    : (eval.isMostAfk() ? COLOR_AFK : Color.WHITE));

            JLabel metrics = new JLabel(MortimerTaskEvaluator.formatXpRate(eval.getEffectiveXpPerHour())
                    + " · " + MortimerTaskEvaluator.formatMinutes(eval.getEstimatedMinutes()));
            metrics.setFont(FontManager.getRunescapeSmallFont());
            metrics.setForeground(Color.WHITE);

            row.add(name, BorderLayout.WEST);
            row.add(metrics, BorderLayout.EAST);

            JLabel sub = new JLabel(eval.getOffered().getModifier().formatShort()
                    + " | AFK: " + eval.getPrimaryMethod().getAfkTier().getLabel()
                    + " | " + eval.getEffectiveBracelet().getLabel());
            sub.setFont(FontManager.getRunescapeSmallFont());
            sub.setForeground(eval.getPrimaryMethod().getAfkTier().getColor());
            row.add(sub, BorderLayout.SOUTH);

            liveChoicesPanel.add(row);
            liveChoicesPanel.add(Box.createVerticalStrut(3));
        }

        liveChoicesPanel.setVisible(true);
    }

    private void rebuildBlockList(MortimerStateSnapshot snapshot)
    {
        blockListPanel.removeAll();
        JLabel title = new JLabel("Block List Advisor (2 Slots)");
        title.setFont(FontManager.getRunescapeBoldFont());
        title.setForeground(COLOR_WARN);
        title.setAlignmentX(Component.LEFT_ALIGNMENT);
        blockListPanel.add(title);
        blockListPanel.add(Box.createVerticalStrut(3));

        blockListPanel.add(createSlotRow("Slot 1:", snapshot.getBlockedSlot1()));
        blockListPanel.add(createSlotRow("Slot 2:", snapshot.getBlockedSlot2()));

        String recText = MortimerTaskEvaluator.getRecommendedBlocksSorted().stream()
                .map(t -> "#" + t.getBlockRank() + " " + t.getDisplayName())
                .collect(Collectors.joining(", "));
        JLabel rec = new JLabel("<html><body style='width:185px'>Best blocks: " + recText + "</body></html>");
        rec.setFont(FontManager.getRunescapeSmallFont());
        rec.setForeground(COLOR_SUBTLE);
        rec.setAlignmentX(Component.LEFT_ALIGNMENT);
        blockListPanel.add(Box.createVerticalStrut(3));
        blockListPanel.add(rec);
    }

    private JLabel createSlotRow(String slotLabel, MortimerTask blocked)
    {
        String text;
        Color color;
        if (blocked == null)
        {
            text = slotLabel + " Empty";
            color = COLOR_WARN;
        }
        else if (blocked.isRecommendedBlock())
        {
            text = slotLabel + " " + blocked.getDisplayName() + " (Good)";
            color = COLOR_GOOD;
        }
        else
        {
            text = slotLabel + " " + blocked.getDisplayName() + " (Suboptimal)";
            color = COLOR_BAD;
        }
        JLabel label = new JLabel(text);
        label.setFont(FontManager.getRunescapeSmallFont());
        label.setForeground(color);
        label.setAlignmentX(Component.LEFT_ALIGNMENT);
        return label;
    }

    private void rebuildTaskList()
    {
        taskListContainer.removeAll();
        MortimerStateSnapshot snapshot = lastSnapshot;
        MortimerGoal effectiveGoal = MortimerTaskEvaluator.resolveEffectiveGoal(
                config.rankingGoal(), snapshot.getMortimerTasksCompleted());
        MethodAvailability avail = plugin.buildMethodAvailability();

        List<EvaluatedTaskChoice> all = MortimerTaskEvaluator.evaluateAllTasksForReference(effectiveGoal, avail);
        String query = searchField.getText() != null ? searchField.getText().trim().toLowerCase(Locale.ROOT) : "";
        CategoryFilter cat = (CategoryFilter) categoryBox.getSelectedItem();
        SortMode sort = (SortMode) sortBox.getSelectedItem();

        List<EvaluatedTaskChoice> filtered = all.stream()
                .filter(e -> matchesCategory(e.getOffered().getTask(), cat))
                .filter(e -> query.isEmpty() || matchesQuery(e, query))
                .sorted(comparatorFor(sort))
                .collect(Collectors.toList());

        for (EvaluatedTaskChoice eval : filtered)
        {
            taskListContainer.add(createTaskCard(eval));
            taskListContainer.add(Box.createVerticalStrut(4));
        }

        if (filtered.isEmpty())
        {
            JLabel empty = new JLabel("No matching tasks.");
            empty.setForeground(COLOR_SUBTLE);
            empty.setFont(FontManager.getRunescapeSmallFont());
            taskListContainer.add(empty);
        }

        taskListContainer.revalidate();
        taskListContainer.repaint();
    }

    private boolean matchesCategory(MortimerTask task, CategoryFilter cat)
    {
        if (cat == null || cat == CategoryFilter.ALL)
        {
            return true;
        }
        switch (cat)
        {
            case FAST:
                return task.getCategory() == MortimerTaskCategory.FAST;
            case SKIP:
                return task.getCategory() == MortimerTaskCategory.SKIP;
            case SLOW:
                return task.getCategory() == MortimerTaskCategory.SLOW;
            default:
                return true;
        }
    }

    private boolean matchesQuery(EvaluatedTaskChoice eval, String query)
    {
        MortimerTask task = eval.getOffered().getTask();
        if (task.getDisplayName().toLowerCase(Locale.ROOT).contains(query))
        {
            return true;
        }
        if (task.getNotes().toLowerCase(Locale.ROOT).contains(query))
        {
            return true;
        }
        if (eval.getPrimaryMethod().getMethodLabel().toLowerCase(Locale.ROOT).contains(query))
        {
            return true;
        }
        return eval.getPrimaryMethod().getLocation().toLowerCase(Locale.ROOT).contains(query);
    }

    private Comparator<EvaluatedTaskChoice> comparatorFor(SortMode sort)
    {
        if (sort == null)
        {
            sort = SortMode.GOAL_SCORE;
        }
        switch (sort)
        {
            case XP_PER_HOUR:
                return Comparator.comparingInt(EvaluatedTaskChoice::getEffectiveXpPerHour).reversed();
            case AFK_RATING:
                return Comparator.comparingInt((EvaluatedTaskChoice e) -> e.getPrimaryMethod().getAfkTier().getRank()).reversed()
                        .thenComparing(Comparator.comparingInt(EvaluatedTaskChoice::getEffectiveXpPerHour).reversed());
            case FASTEST_TIME:
                return Comparator.comparingDouble(EvaluatedTaskChoice::getEstimatedMinutes);
            case SUPERIOR_RATE:
                return Comparator.comparingDouble((EvaluatedTaskChoice e) ->
                        MortimerTaskEvaluator.computeSuperiorUniqueChance(e.getOffered().getTask().getSlayerLevelReq())
                                * e.getPrimaryMethod().getBaseKillsPerHour()).reversed();
            case SLAYER_LEVEL:
                return Comparator.comparingInt(e -> e.getOffered().getTask().getSlayerLevelReq());
            case GOAL_SCORE:
            default:
                return Comparator.comparingDouble(EvaluatedTaskChoice::getScore).reversed();
        }
    }

    private JPanel createTaskCard(EvaluatedTaskChoice eval)
    {
        MortimerTask task = eval.getOffered().getTask();
        AfkTier afk = eval.getPrimaryMethod().getAfkTier();

        JPanel card = new JPanel();
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setBackground(ColorScheme.DARKER_GRAY_COLOR);
        Color accent = task.isRecommendedBlock() ? COLOR_BAD : task.getCategory().getColor();
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 3, 0, 0, accent),
                new EmptyBorder(4, 6, 4, 6)));
        card.setAlignmentX(Component.LEFT_ALIGNMENT);

        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        JLabel name = new JLabel(task.getDisplayName() + " (Lv " + task.getSlayerLevelReq() + ")");
        name.setFont(FontManager.getRunescapeBoldFont());
        name.setForeground(Color.WHITE);
        JLabel cat = new JLabel(task.isRecommendedBlock() ? "BLOCK #" + task.getBlockRank() : task.getCategory().getLabel());
        cat.setFont(FontManager.getRunescapeSmallFont());
        cat.setForeground(accent);
        top.add(name, BorderLayout.WEST);
        top.add(cat, BorderLayout.EAST);
        card.add(top);

        JPanel stats = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        stats.setOpaque(false);
        stats.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel metrics = new JLabel(MortimerTaskEvaluator.formatXpRate(eval.getEffectiveXpPerHour())
                + " · " + MortimerTaskEvaluator.formatMinutes(eval.getEstimatedMinutes())
                + " · AFK: " + afk.getLabel());
        metrics.setFont(FontManager.getRunescapeSmallFont());
        metrics.setForeground(afk.getColor());
        stats.add(metrics);
        card.add(stats);

        JLabel method = new JLabel("<html><body style='width:185px'>"
                + eval.getPrimaryMethod().getMethodLabel() + " @ " + eval.getPrimaryMethod().getLocation()
                + " | " + eval.getEffectiveBracelet().getLabel()
                + "</body></html>");
        method.setFont(FontManager.getRunescapeSmallFont());
        method.setForeground(COLOR_SUBTLE);
        method.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.add(method);

        String itemsSummary = MortimerSpecialItemChecker.formatAllLabelsSummary(task);
        if (itemsSummary != null)
        {
            JLabel itemsLabel = new JLabel("<html><body style='width:185px'>Items: " + itemsSummary + "</body></html>");
            itemsLabel.setFont(FontManager.getRunescapeSmallFont());
            itemsLabel.setForeground(COLOR_WARN);
            itemsLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
            card.add(itemsLabel);
        }

        return card;
    }

    private static JPanel createSectionCard(String titleText)
    {
        JPanel card = new JPanel();
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setBackground(ColorScheme.DARKER_GRAY_COLOR);
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(ColorScheme.MEDIUM_GRAY_COLOR, 1),
                new EmptyBorder(6, 6, 6, 6)));
        card.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel title = new JLabel(titleText);
        title.setFont(FontManager.getRunescapeBoldFont());
        title.setForeground(ColorScheme.BRAND_ORANGE);
        title.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.add(title);
        card.add(Box.createVerticalStrut(4));
        return card;
    }

    private static JLabel createMilestoneBadge(String text)
    {
        JLabel lbl = new JLabel(text, JLabel.CENTER);
        lbl.setFont(FontManager.getRunescapeSmallFont());
        lbl.setOpaque(true);
        lbl.setBackground(COLOR_LOCKED);
        lbl.setForeground(Color.WHITE);
        lbl.setBorder(new EmptyBorder(2, 2, 2, 2));
        return lbl;
    }

    private static void updateMilestoneBadge(JLabel badge, boolean unlocked)
    {
        badge.setBackground(unlocked ? new Color(36, 138, 82) : COLOR_LOCKED);
        badge.setForeground(unlocked ? Color.WHITE : new Color(200, 205, 215));
    }
}
