package net.runelite.client.plugins.microbot.ardyknight;

import net.runelite.client.plugins.microbot.helpercommon.HelperHumanizationProfile;
import net.runelite.client.plugins.microbot.util.input.InputArbiter;
import net.runelite.client.ui.overlay.OverlayPanel;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.components.LineComponent;
import net.runelite.client.ui.overlay.components.TitleComponent;

import javax.inject.Inject;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.text.NumberFormat;

/**
 * HUD status panel displaying hover state, HP %, Coin pouch random target,
 * Shadow Veil status, Dodgy necklace status, and optional session stats.
 */
public class ArdyKnightOverlay extends OverlayPanel
{
    private final ArdyKnightPlugin plugin;
    private final ArdyKnightConfig config;

    @Inject
    public ArdyKnightOverlay(ArdyKnightPlugin plugin, ArdyKnightConfig config)
    {
        this.plugin = plugin;
        this.config = config;
        setPosition(OverlayPosition.TOP_LEFT);
    }

    @Override
    public Dimension render(Graphics2D graphics)
    {
        if (!config.showHudOverlay())
        {
            return null;
        }

        panelComponent.getChildren().clear();
        panelComponent.setPreferredSize(new Dimension(235, 0));

        panelComponent.getChildren().add(TitleComponent.builder()
                .text("Ardy Knight Helper")
                .color(Color.CYAN)
                .build());

        String statusText;
        Color statusColor;
        if (plugin.isOutOfFoodStopActive())
        {
            statusText = "NO FOOD - PAUSED";
            statusColor = Color.RED;
        }
        else if (!plugin.isHoverActive())
        {
            statusText = "IDLE (Hover Knight)";
            statusColor = Color.LIGHT_GRAY;
        }
        else if (InputArbiter.isHuman())
        {
            statusText = "YIELDING";
            statusColor = Color.YELLOW;
        }
        else if (config.pauseWhileStunned() && plugin.isStunned())
        {
            statusText = "STUNNED";
            statusColor = Color.ORANGE;
        }
        else if (config.enableAutoClick())
        {
            statusText = "CLICKING";
            statusColor = Color.GREEN;
        }
        else
        {
            statusText = "HOVER (Auto-Click Off)";
            statusColor = Color.CYAN;
        }

        panelComponent.getChildren().add(LineComponent.builder()
                .left("Status:")
                .right(statusText)
                .rightColor(statusColor)
                .build());

        int currentHp = plugin.getCurrentHp();
        int maxHp = plugin.getMaxHp();
        int hpPct = maxHp > 0 ? (int) Math.round((currentHp * 100.0) / maxHp) : 0;
        Color hpColor = plugin.isBelowEatThreshold() ? Color.RED : Color.GREEN;
        String hpText = maxHp > 0
                ? String.format("%d/%d (%d%%) | Food: %d", currentHp, maxHp, hpPct, plugin.getTotalFoodCount())
                : "--";
        panelComponent.getChildren().add(LineComponent.builder()
                .left("HP (<" + plugin.getActiveEatHpPercent() + "%):")
                .right(hpText)
                .rightColor(hpColor)
                .build());

        addHumanizerStatusLine();

        int pouches = plugin.getCoinPouchCount();
        int target = plugin.getNextPouchOpenThreshold();
        int cap = plugin.getMaxCoinPouches();
        Color pouchColor = pouches >= target ? Color.ORANGE : (pouches > 0 ? Color.WHITE : Color.LIGHT_GRAY);
        panelComponent.getChildren().add(LineComponent.builder()
                .left("Pouches:")
                .right(String.format("%d / %d (Cap %d)", pouches, target, cap))
                .rightColor(pouchColor)
                .build());

        String veilText;
        Color veilColor;
        if (!config.autoShadowVeil())
        {
            veilText = plugin.isShadowVeilActive() ? "ACTIVE (Manual)" : "OFF";
            veilColor = plugin.isShadowVeilActive() ? Color.GREEN : Color.LIGHT_GRAY;
        }
        else if (!plugin.isOnArceuusSpellbook())
        {
            veilText = "NEED ARCEUUS";
            veilColor = Color.RED;
        }
        else if (plugin.getBoostedMagicLevel() < ArdyKnightDecisionEngine.SHADOW_VEIL_REQUIRED_MAGIC)
        {
            veilText = "NEED 47 MAGIC";
            veilColor = Color.RED;
        }
        else if (!plugin.isHasShadowVeilRunes())
        {
            veilText = "NO RUNES";
            veilColor = Color.RED;
        }
        else if (plugin.isShadowVeilActive())
        {
            veilText = plugin.isShadowVeilOnCooldown() ? "ACTIVE" : "ACTIVE (Recast)";
            veilColor = Color.GREEN;
        }
        else if (plugin.isShadowVeilOnCooldown())
        {
            veilText = "COOLDOWN";
            veilColor = Color.ORANGE;
        }
        else
        {
            veilText = "READY";
            veilColor = Color.CYAN;
        }
        panelComponent.getChildren().add(LineComponent.builder()
                .left("Shadow Veil:")
                .right(veilText)
                .rightColor(veilColor)
                .build());

        String dodgyText = (plugin.isWearingDodgyNecklace() ? "WORN" : "MISSING")
                + " (+" + plugin.getDodgyInventoryCount() + " inv)";
        Color dodgyColor = plugin.isWearingDodgyNecklace()
                ? Color.GREEN
                : (plugin.getDodgyInventoryCount() > 0 ? Color.YELLOW : Color.LIGHT_GRAY);
        panelComponent.getChildren().add(LineComponent.builder()
                .left("Dodgy:")
                .right(dodgyText)
                .rightColor(dodgyColor)
                .build());

        if (config.showSessionStats())
        {
            NumberFormat nf = NumberFormat.getIntegerInstance();
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Pickpockets:")
                    .right(nf.format(plugin.getPickpocketsCompleted()))
                    .rightColor(Color.WHITE)
                    .build());

            panelComponent.getChildren().add(LineComponent.builder()
                    .left("XP Gained:")
                    .right(nf.format(plugin.getThievingXpGained()) + " (" + nf.format(plugin.getXpPerHour()) + "/hr)")
                    .rightColor(Color.CYAN)
                    .build());

            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Dodgy Broken:")
                    .right(nf.format(plugin.getDodgyNecklacesBroken()))
                    .rightColor(Color.LIGHT_GRAY)
                    .build());
        }

        return super.render(graphics);
    }

    private void addHumanizerStatusLine()
    {
        HelperHumanizationProfile profile = plugin.resolveProfile();
        String text;
        Color color;
        if (profile == null || !profile.isEnabled())
        {
            text = "Off (Instant)";
            color = Color.LIGHT_GRAY;
        }
        else
        {
            double speed = plugin.getHumanizer().getCombinedSpeedMultiplier(profile);
            text = String.format("%s (%.2fx)", profile.getDisplayName(), speed);
            color = new Color(160, 235, 200);
        }
        panelComponent.getChildren().add(LineComponent.builder()
                .left("Humanizer:")
                .right(text)
                .rightColor(color)
                .build());
    }
}
