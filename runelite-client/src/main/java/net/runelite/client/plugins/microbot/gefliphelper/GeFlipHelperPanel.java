package net.runelite.client.plugins.microbot.gefliphelper;

import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.game.ItemManager;
import net.runelite.client.plugins.microbot.gefliphelper.GeFlipModels.FlipCandidate;
import net.runelite.client.plugins.microbot.gefliphelper.GeFlipModels.FlipFillTime;
import net.runelite.client.plugins.microbot.gefliphelper.GeFlipModels.FlipFocusMode;
import net.runelite.client.plugins.microbot.gefliphelper.GeFlipModels.FlipScope;
import net.runelite.client.plugins.microbot.gefliphelper.GeFlipModels.FlipsSnapshot;
import net.runelite.client.plugins.microbot.gefliphelper.GeFlipModels.TrackedFlipPosition;
import net.runelite.client.plugins.microbot.gefliphelper.GeFlipModels.TrackedFlipStatus;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.PluginPanel;
import net.runelite.client.util.AsyncBufferedImage;
import net.runelite.client.util.LinkBrowser;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.Locale;

/**
 * RuneLite sidebar panel for live stack editing, filter controls, manual refresh,
 * Top N flip cards, and tracked flip sell-price positions.
 */
public class GeFlipHelperPanel extends PluginPanel
{
    private static final Color COLOR_PROFIT = new Color(36, 209, 126);
    private static final Color COLOR_WARNING = new Color(255, 179, 71);
    private static final Color COLOR_DANGER = new Color(235, 87, 130);
    private static final Color COLOR_ACCENT = new Color(255, 204, 51);
    private static final Color COLOR_BUY = new Color(116, 185, 255);

    private final GeFlipHelperPlugin plugin;
    private final GeFlipHelperConfig config;
    private final ConfigManager configManager;
    private final ItemManager itemManager;
    private final ClientThread clientThread;

    private final JLabel statusLabel = new JLabel("Loading flips...");
    private final JTextField stackField = new JTextField();
    private final JComboBox<FlipScope> scopeBox = new JComboBox<>(FlipScope.values());
    private final JComboBox<FlipFillTime> fillBox = new JComboBox<>(FlipFillTime.values());
    private final JComboBox<FlipFocusMode> focusBox = new JComboBox<>(FlipFocusMode.values());
    private final JPanel flipsContainer = new JPanel();
    private final JPanel trackedContainer = new JPanel();

    private boolean updatingControls = false;

    public GeFlipHelperPanel(
            GeFlipHelperPlugin plugin,
            GeFlipHelperConfig config,
            ConfigManager configManager,
            ItemManager itemManager,
            ClientThread clientThread)
    {
        super(true);
        this.plugin = plugin;
        this.config = config;
        this.configManager = configManager;
        this.itemManager = itemManager;
        this.clientThread = clientThread;

        setBackground(ColorScheme.DARK_GRAY_COLOR);
        setBorder(new EmptyBorder(8, 8, 8, 8));
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));

        buildHeader();
        add(Box.createVerticalStrut(6));
        buildControls();
        add(Box.createVerticalStrut(8));

        JLabel flipsHeader = new JLabel("Top Flip Picks");
        flipsHeader.setFont(FontManager.getRunescapeBoldFont());
        flipsHeader.setForeground(COLOR_ACCENT);
        flipsHeader.setAlignmentX(LEFT_ALIGNMENT);
        add(flipsHeader);
        add(Box.createVerticalStrut(4));

        flipsContainer.setLayout(new BoxLayout(flipsContainer, BoxLayout.Y_AXIS));
        flipsContainer.setBackground(ColorScheme.DARK_GRAY_COLOR);
        flipsContainer.setAlignmentX(LEFT_ALIGNMENT);
        add(flipsContainer);

        add(Box.createVerticalStrut(10));

        JPanel trackedHeaderRow = new JPanel(new BorderLayout(4, 0));
        trackedHeaderRow.setBackground(ColorScheme.DARK_GRAY_COLOR);
        trackedHeaderRow.setAlignmentX(LEFT_ALIGNMENT);
        JLabel trackedHeader = new JLabel("Tracked Flip Positions");
        trackedHeader.setFont(FontManager.getRunescapeBoldFont());
        trackedHeader.setForeground(COLOR_ACCENT);
        trackedHeaderRow.add(trackedHeader, BorderLayout.WEST);

        JButton clearAllBtn = new JButton("Clear All");
        clearAllBtn.setFocusable(false);
        clearAllBtn.setMargin(new java.awt.Insets(1, 5, 1, 5));
        clearAllBtn.addActionListener(e -> plugin.clearAllTrackedFlips());
        trackedHeaderRow.add(clearAllBtn, BorderLayout.EAST);
        add(trackedHeaderRow);
        add(Box.createVerticalStrut(4));

        trackedContainer.setLayout(new BoxLayout(trackedContainer, BoxLayout.Y_AXIS));
        trackedContainer.setBackground(ColorScheme.DARK_GRAY_COLOR);
        trackedContainer.setAlignmentX(LEFT_ALIGNMENT);
        add(trackedContainer);

        syncControlsFromConfig();
    }

    private void buildHeader()
    {
        JPanel header = new JPanel(new BorderLayout(4, 2));
        header.setBackground(ColorScheme.DARK_GRAY_COLOR);
        header.setAlignmentX(LEFT_ALIGNMENT);

        JLabel title = new JLabel("GE Flip Helper");
        title.setFont(FontManager.getRunescapeBoldFont());
        title.setForeground(Color.WHITE);
        header.add(title, BorderLayout.WEST);

        JButton refreshBtn = new JButton("Refresh");
        refreshBtn.setFocusable(false);
        refreshBtn.addActionListener(e -> plugin.requestRefresh(true));
        header.add(refreshBtn, BorderLayout.EAST);

        statusLabel.setFont(FontManager.getRunescapeSmallFont());
        statusLabel.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
        header.add(statusLabel, BorderLayout.SOUTH);

        add(header);
    }

    private void buildControls()
    {
        JPanel controls = new JPanel();
        controls.setLayout(new BoxLayout(controls, BoxLayout.Y_AXIS));
        controls.setBackground(ColorScheme.DARKER_GRAY_COLOR);
        controls.setBorder(new EmptyBorder(6, 6, 6, 6));
        controls.setAlignmentX(LEFT_ALIGNMENT);

        // Cash Stack row
        JPanel stackRow = new JPanel(new BorderLayout(4, 0));
        stackRow.setBackground(ColorScheme.DARKER_GRAY_COLOR);
        JLabel stackLbl = new JLabel("Stack:");
        stackLbl.setFont(FontManager.getRunescapeSmallFont());
        stackLbl.setForeground(Color.WHITE);
        stackRow.add(stackLbl, BorderLayout.WEST);

        stackField.setColumns(8);
        stackField.addActionListener(e -> applyStackFromInput());
        stackRow.add(stackField, BorderLayout.CENTER);

        JButton applyBtn = new JButton("Apply");
        applyBtn.setFocusable(false);
        applyBtn.addActionListener(e -> applyStackFromInput());
        stackRow.add(applyBtn, BorderLayout.EAST);
        controls.add(stackRow);

        // Quick preset buttons
        JPanel presetRow = new JPanel(new GridLayout(1, 4, 3, 0));
        presetRow.setBackground(ColorScheme.DARKER_GRAY_COLOR);
        presetRow.setBorder(new EmptyBorder(4, 0, 6, 0));
        String[] presets = {"10m", "50m", "100m", "any"};
        String[] labels = {"10m", "50m", "100m", "Any"};
        for (int i = 0; i < presets.length; i++)
        {
            final String preset = presets[i];
            JButton btn = new JButton(labels[i]);
            btn.setFocusable(false);
            btn.setMargin(new java.awt.Insets(2, 2, 2, 2));
            btn.addActionListener(e -> {
                stackField.setText(preset);
                configManager.setConfiguration(GeFlipHelperConfig.GROUP, GeFlipHelperConfig.KEY_CASH_STACK, preset);
                plugin.requestRefresh(true);
            });
            presetRow.add(btn);
        }
        controls.add(presetRow);

        // Filter dropdowns
        JPanel filterGrid = new JPanel(new GridLayout(3, 2, 4, 3));
        filterGrid.setBackground(ColorScheme.DARKER_GRAY_COLOR);

        filterGrid.add(smallLabel("Scope:"));
        scopeBox.addActionListener(e -> {
            if (!updatingControls && scopeBox.getSelectedItem() != null)
            {
                configManager.setConfiguration(GeFlipHelperConfig.GROUP, GeFlipHelperConfig.KEY_SCOPE, scopeBox.getSelectedItem());
                plugin.requestRefresh(true);
            }
        });
        filterGrid.add(scopeBox);

        filterGrid.add(smallLabel("Fill Time:"));
        fillBox.addActionListener(e -> {
            if (!updatingControls && fillBox.getSelectedItem() != null)
            {
                configManager.setConfiguration(GeFlipHelperConfig.GROUP, GeFlipHelperConfig.KEY_FILL_TIME, fillBox.getSelectedItem());
                plugin.requestRefresh(true);
            }
        });
        filterGrid.add(fillBox);

        filterGrid.add(smallLabel("Focus:"));
        focusBox.addActionListener(e -> {
            if (!updatingControls && focusBox.getSelectedItem() != null)
            {
                configManager.setConfiguration(GeFlipHelperConfig.GROUP, GeFlipHelperConfig.KEY_FLIP_FOCUS, focusBox.getSelectedItem());
                plugin.requestRefresh(true);
            }
        });
        filterGrid.add(focusBox);

        controls.add(filterGrid);
        add(controls);
    }

    private void applyStackFromInput()
    {
        String raw = stackField.getText();
        String normalized = GeFlipCalculator.normalizeCashQueryParam(raw);
        stackField.setText(GeFlipCalculator.formatCashLabel(normalized));
        configManager.setConfiguration(GeFlipHelperConfig.GROUP, GeFlipHelperConfig.KEY_CASH_STACK,
                raw != null && !raw.trim().isEmpty() ? raw.trim() : normalized);
        plugin.requestRefresh(true);
    }

    public void syncControlsFromConfig()
    {
        SwingUtilities.invokeLater(() -> {
            updatingControls = true;
            try
            {
                stackField.setText(config.cashStack());
                scopeBox.setSelectedItem(config.scope());
                fillBox.setSelectedItem(config.fillTime());
                focusBox.setSelectedItem(config.flipFocus());
            }
            finally
            {
                updatingControls = false;
            }
        });
    }

    public void refreshView(
            FlipsSnapshot snapshot,
            List<FlipCandidate> visiblePicks,
            List<TrackedFlipPosition> tracked)
    {
        SwingUtilities.invokeLater(() -> {
            if (snapshot == null)
            {
                statusLabel.setText("Connecting to flip site...");
                statusLabel.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
            }
            else if (snapshot.hasError())
            {
                statusLabel.setText(snapshot.getErrorMessage());
                statusLabel.setForeground(COLOR_DANGER);
            }
            else
            {
                String age = GeFlipCalculator.formatShortAge(snapshot.getGeneratedAtEpochSec(), System.currentTimeMillis() / 1000L);
                String cash = GeFlipCalculator.formatCashLabel(snapshot.getQueryCashStack());
                statusLabel.setText("Online (" + cash + ") | " + snapshot.getTotalAvailable() + " flips | " + age + " ago");
                statusLabel.setForeground(COLOR_PROFIT);
            }

            flipsContainer.removeAll();
            if (visiblePicks == null || visiblePicks.isEmpty())
            {
                JLabel empty = new JLabel("No flips available.");
                empty.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
                empty.setFont(FontManager.getRunescapeSmallFont());
                empty.setBorder(new EmptyBorder(4, 2, 4, 2));
                flipsContainer.add(empty);
            }
            else
            {
                for (FlipCandidate c : visiblePicks)
                {
                    flipsContainer.add(createFlipCard(c));
                    flipsContainer.add(Box.createVerticalStrut(5));
                }
            }

            trackedContainer.removeAll();
            if (tracked == null || tracked.isEmpty())
            {
                JLabel empty = new JLabel("No tracked positions yet.");
                empty.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
                empty.setFont(FontManager.getRunescapeSmallFont());
                empty.setBorder(new EmptyBorder(4, 2, 4, 2));
                trackedContainer.add(empty);
            }
            else
            {
                for (TrackedFlipPosition pos : tracked)
                {
                    trackedContainer.add(createTrackedCard(pos));
                    trackedContainer.add(Box.createVerticalStrut(5));
                }
            }

            flipsContainer.revalidate();
            flipsContainer.repaint();
            trackedContainer.revalidate();
            trackedContainer.repaint();
        });
    }

    private JPanel createFlipCard(FlipCandidate c)
    {
        JPanel card = new JPanel(new BorderLayout(4, 4));
        card.setBackground(ColorScheme.DARKER_GRAY_COLOR);
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(ColorScheme.MEDIUM_GRAY_COLOR, 1),
                new EmptyBorder(6, 6, 6, 6)
        ));
        card.setAlignmentX(LEFT_ALIGNMENT);

        // Top row: icon + rank/name
        JPanel top = new JPanel(new BorderLayout(6, 0));
        top.setBackground(ColorScheme.DARKER_GRAY_COLOR);
        JLabel iconLabel = new JLabel();
        iconLabel.setPreferredSize(new Dimension(32, 32));
        iconLabel.setHorizontalAlignment(SwingConstants.CENTER);
        loadItemIcon(iconLabel, c.getId());
        top.add(iconLabel, BorderLayout.WEST);

        JPanel titleCol = new JPanel(new GridLayout(2, 1));
        titleCol.setBackground(ColorScheme.DARKER_GRAY_COLOR);
        JLabel nameLbl = new JLabel("#" + c.getRank() + " " + c.getName());
        nameLbl.setFont(FontManager.getRunescapeBoldFont());
        nameLbl.setForeground(Color.WHITE);
        titleCol.add(nameLbl);

        JLabel qtyLbl = new JLabel("Qty: " + GeFlipCalculator.formatGp(c.getRecommendedQuantity())
                + " / " + GeFlipCalculator.formatAbbreviated(c.getBuyLimit()) + " limit");
        qtyLbl.setFont(FontManager.getRunescapeSmallFont());
        qtyLbl.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
        titleCol.add(qtyLbl);
        top.add(titleCol, BorderLayout.CENTER);
        card.add(top, BorderLayout.NORTH);

        // Center stats
        JPanel stats = new JPanel(new GridLayout(3, 2, 2, 1));
        stats.setBackground(ColorScheme.DARKER_GRAY_COLOR);
        stats.add(coloredSmall("Buy: " + GeFlipCalculator.formatGp(c.getBuyPrice()), COLOR_BUY));
        stats.add(coloredSmall("Sell: " + GeFlipCalculator.formatGp(c.getSellPrice()), COLOR_PROFIT));
        stats.add(coloredSmall("Cost: " + GeFlipCalculator.formatAbbreviated(c.getTotalCost()), ColorScheme.LIGHT_GRAY_COLOR));
        stats.add(coloredSmall("Profit: " + GeFlipCalculator.formatSignedGp(c.getTotalProfit())
                + " (" + String.format(Locale.US, "%.1f%%", c.getRoiPercent()) + ")", COLOR_PROFIT));
        stats.add(coloredSmall(c.getLiquidityLabel(), COLOR_ACCENT));
        stats.add(coloredSmall("B " + c.getBuyFillLabel() + " / S " + c.getSellFillLabel(), ColorScheme.LIGHT_GRAY_COLOR));
        card.add(stats, BorderLayout.CENTER);

        // Bottom actions
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
        actions.setBackground(ColorScheme.DARKER_GRAY_COLOR);
        JButton buyBtn = new JButton("Buy");
        buyBtn.setFocusable(false);
        buyBtn.setMargin(new java.awt.Insets(1, 6, 1, 6));
        buyBtn.setToolTipText("Filter open GE Buy search box to this item");
        buyBtn.addActionListener(e -> plugin.filterGeSearchToCandidate(c));
        actions.add(buyBtn);

        JButton trackBtn = new JButton("Track");
        trackBtn.setFocusable(false);
        trackBtn.setMargin(new java.awt.Insets(1, 6, 1, 6));
        trackBtn.addActionListener(e -> plugin.trackCandidateManually(c));
        actions.add(trackBtn);

        JButton webBtn = new JButton("Web");
        webBtn.setFocusable(false);
        webBtn.setMargin(new java.awt.Insets(1, 6, 1, 6));
        webBtn.addActionListener(e -> {
            String base = GeFlipApiClient.normalizeBaseUrl(config.siteBaseUrl());
            String path = (c.getSlug() != null && !c.getSlug().isEmpty())
                    ? "/item/" + c.getSlug()
                    : "/money-making/flips";
            LinkBrowser.browse(base + path);
        });
        actions.add(webBtn);
        card.add(actions, BorderLayout.SOUTH);

        return card;
    }

    private JPanel createTrackedCard(TrackedFlipPosition pos)
    {
        JPanel card = new JPanel(new BorderLayout(4, 3));
        card.setBackground(ColorScheme.DARKER_GRAY_COLOR);
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(ColorScheme.MEDIUM_GRAY_COLOR, 1),
                new EmptyBorder(5, 6, 5, 6)
        ));
        card.setAlignmentX(LEFT_ALIGNMENT);

        JPanel top = new JPanel(new BorderLayout(4, 0));
        top.setBackground(ColorScheme.DARKER_GRAY_COLOR);
        JLabel nameLbl = new JLabel(pos.getItemName() + " [" + shortStatus(pos.getStatus()) + "]");
        nameLbl.setFont(FontManager.getRunescapeBoldFont());
        nameLbl.setForeground(pos.getStatus() == TrackedFlipStatus.READY_TO_SELL ? COLOR_PROFIT : COLOR_ACCENT);
        top.add(nameLbl, BorderLayout.CENTER);

        JButton clearBtn = new JButton("Clear");
        clearBtn.setFocusable(false);
        clearBtn.setMargin(new java.awt.Insets(1, 5, 1, 5));
        clearBtn.addActionListener(e -> plugin.removeTrackedFlip(pos.getItemId()));
        top.add(clearBtn, BorderLayout.EAST);
        card.add(top, BorderLayout.NORTH);

        JPanel stats = new JPanel(new GridLayout(2, 2, 2, 1));
        stats.setBackground(ColorScheme.DARKER_GRAY_COLOR);
        int paid = pos.getActualAvgBuyPrice() > 0 ? pos.getActualAvgBuyPrice() : pos.getTargetBuyPrice();
        stats.add(coloredSmall("Bought: " + GeFlipCalculator.formatGp(paid), COLOR_BUY));
        stats.add(coloredSmall("Sell: " + GeFlipCalculator.formatGp(pos.getTargetSellPrice()), COLOR_PROFIT));
        stats.add(coloredSmall("Qty: " + GeFlipCalculator.formatGp(pos.getTargetQuantity()), ColorScheme.LIGHT_GRAY_COLOR));

        String liveText = pos.getLiveSellPrice() != null
                ? "Live S: " + GeFlipCalculator.formatGp(pos.getLiveSellPrice())
                : "Live S: -";
        Color liveColor = ColorScheme.LIGHT_GRAY_COLOR;
        if (pos.getLiveSellPrice() != null && paid > 0)
        {
            int liveProfit = GeFlipCalculator.calculateProfit(pos.getLiveSellPrice(), paid, pos.getItemId());
            if (liveProfit <= 0)
            {
                liveColor = COLOR_DANGER;
            }
            else if (pos.getLiveSellPrice() < pos.getTargetSellPrice())
            {
                liveColor = COLOR_WARNING;
            }
            else
            {
                liveColor = COLOR_PROFIT;
            }
        }
        stats.add(coloredSmall(liveText, liveColor));
        card.add(stats, BorderLayout.CENTER);

        return card;
    }

    private void loadItemIcon(JLabel label, int itemId)
    {
        if (clientThread == null || itemManager == null || itemId <= 0)
        {
            return;
        }
        clientThread.invokeLater(() -> {
            AsyncBufferedImage img = itemManager.getImage(itemId);
            if (img != null)
            {
                SwingUtilities.invokeLater(() -> img.addTo(label));
            }
        });
    }

    private static JLabel smallLabel(String text)
    {
        JLabel label = new JLabel(text);
        label.setFont(FontManager.getRunescapeSmallFont());
        label.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
        return label;
    }

    private static JLabel coloredSmall(String text, Color color)
    {
        JLabel label = new JLabel(text);
        label.setFont(FontManager.getRunescapeSmallFont());
        label.setForeground(color);
        return label;
    }

    private static String shortStatus(TrackedFlipStatus status)
    {
        if (status == null)
        {
            return "?";
        }
        switch (status)
        {
            case READY_TO_SELL:
                return "SELL";
            case SELLING:
                return "LISTED";
            case BUYING:
            default:
                return "BUY";
        }
    }

    /**
     * Generates a crisp 16x16 sidebar icon (gold coin with emerald flip arrows).
     */
    public static BufferedImage createSidebarIcon()
    {
        BufferedImage img = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        // Gold coin circle
        g.setColor(new Color(235, 180, 35));
        g.fillOval(1, 1, 14, 14);
        g.setColor(new Color(140, 95, 10));
        g.setStroke(new BasicStroke(1.2f));
        g.drawOval(1, 1, 13, 13);

        // Top right arrow (emerald)
        g.setColor(new Color(20, 120, 60));
        g.setStroke(new BasicStroke(1.5f));
        g.drawLine(4, 6, 11, 6);
        g.drawLine(9, 4, 11, 6);
        g.drawLine(9, 8, 11, 6);

        // Bottom left arrow (dark teal)
        g.setColor(new Color(30, 80, 140));
        g.drawLine(12, 10, 5, 10);
        g.drawLine(7, 8, 5, 10);
        g.drawLine(7, 12, 5, 10);

        g.dispose();
        return img;
    }
}
