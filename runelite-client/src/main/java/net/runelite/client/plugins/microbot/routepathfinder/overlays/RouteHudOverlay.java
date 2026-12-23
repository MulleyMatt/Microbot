package net.runelite.client.plugins.microbot.routepathfinder.overlays;

import net.runelite.client.plugins.microbot.routepathfinder.ActiveRoute;
import net.runelite.client.plugins.microbot.routepathfinder.ActiveRoute.RouteStep;
import net.runelite.client.plugins.microbot.routepathfinder.RoutePathfinderConfig;
import net.runelite.client.plugins.microbot.routepathfinder.RoutePathfinderPlugin;
import net.runelite.client.plugins.microbot.routepathfinder.RouteTeleportMode;
import net.runelite.client.plugins.microbot.routepathfinder.RouteTeleportSource;
import net.runelite.client.ui.overlay.OverlayPanel;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.components.LineComponent;
import net.runelite.client.ui.overlay.components.TitleComponent;

import javax.inject.Inject;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.util.List;

/**
 * Compact status HUD displaying remaining tiles, next teleport/transport steps, source tags,
 * partial-route notices, and the active cancel hotkey.
 */
public class RouteHudOverlay extends OverlayPanel
{
    private static final Color COLOR_READY = new Color(110, 255, 130);
    private static final Color COLOR_LOOKUP = new Color(255, 220, 100);
    private static final Color COLOR_NETWORK = new Color(100, 220, 255);
    private static final Color COLOR_WARN = new Color(255, 150, 90);
    private static final Color COLOR_MUTED = new Color(190, 190, 190);

    private final RoutePathfinderPlugin plugin;
    private final RoutePathfinderConfig config;

    @Inject
    public RouteHudOverlay(RoutePathfinderPlugin plugin, RoutePathfinderConfig config)
    {
        this.plugin = plugin;
        this.config = config;
        setPosition(OverlayPosition.TOP_LEFT);
    }

    @Override
    public Dimension render(Graphics2D graphics)
    {
        if (!config.showRouteHud())
        {
            return null;
        }
        ActiveRoute route = plugin.getActiveRoute();
        if (route == null)
        {
            return null;
        }

        panelComponent.getChildren().clear();
        panelComponent.setPreferredSize(new Dimension(240, 0));

        panelComponent.getChildren().add(TitleComponent.builder()
                .text("Route Pathfinder")
                .color(config.colourPath())
                .build());

        if (route.getDestinationLabel() != null && !route.getDestinationLabel().isEmpty())
        {
            panelComponent.getChildren().add(LineComponent.builder()
                    .left(route.getDestinationLabel())
                    .leftColor(Color.WHITE)
                    .build());
        }

        if (route.isCalculating())
        {
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Status:")
                    .right("Calculating...")
                    .rightColor(config.colourPathCalculating())
                    .build());
        }
        else if (route.getPath().isEmpty())
        {
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Status:")
                    .right("No route found")
                    .rightColor(COLOR_WARN)
                    .build());
        }
        else
        {
            int progress = plugin.getProgressIndex();
            int remaining = route.remainingTilesFrom(progress);
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Remaining:")
                    .right(remaining + " tiles")
                    .rightColor(Color.WHITE)
                    .build());

            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Mode:")
                    .right(shortModeLabel(route.getMode()))
                    .rightColor(COLOR_MUTED)
                    .build());

            List<RouteStep> upcoming = route.upcomingSteps(progress, 4);
            if (!upcoming.isEmpty())
            {
                panelComponent.getChildren().add(LineComponent.builder()
                        .left("Next steps:")
                        .leftColor(COLOR_MUTED)
                        .build());
                for (RouteStep step : upcoming)
                {
                    RouteTeleportSource source = step.getSource();
                    String sourceLabel = source == null ? "Network" : source.getLabel();
                    panelComponent.getChildren().add(LineComponent.builder()
                            .left(step.getLabel())
                            .right("[" + sourceLabel + "]")
                            .rightColor(colorForSource(source))
                            .build());
                }
            }

            if (route.isPartial())
            {
                panelComponent.getChildren().add(LineComponent.builder()
                        .left("Partial route:")
                        .right("closest reachable")
                        .rightColor(COLOR_WARN)
                        .build());
            }

            if (!route.isBankMirrorAvailable() && route.getMode() == RouteTeleportMode.OWNED_AND_UNLOCKED)
            {
                panelComponent.getChildren().add(LineComponent.builder()
                        .left("Tip:")
                        .right("Open bank to cache items")
                        .rightColor(COLOR_LOOKUP)
                        .build());
            }
        }

        panelComponent.getChildren().add(LineComponent.builder()
                .left("Cancel:")
                .right(config.cancelRouteHotkey() == null ? "Unset" : config.cancelRouteHotkey().toString())
                .rightColor(COLOR_MUTED)
                .build());

        return super.render(graphics);
    }

    private static String shortModeLabel(RouteTeleportMode mode)
    {
        if (mode == null)
        {
            return "Owned";
        }
        switch (mode)
        {
            case ALL_ACCOUNT_UNLOCKED:
                return "All Unlocked";
            case READY_NOW:
                return "Ready Now";
            case OWNED_AND_UNLOCKED:
            default:
                return "Owned + Bank";
        }
    }

    private static Color colorForSource(RouteTeleportSource source)
    {
        if (source == null)
        {
            return COLOR_NETWORK;
        }
        switch (source)
        {
            case CARRIED:
            case SPELLBOOK:
            case POH:
            case SHORTCUT:
                return COLOR_READY;
            case BANK:
            case OTHER_SPELLBOOK:
            case ACCOUNT_UNLOCKED:
                return COLOR_LOOKUP;
            case NETWORK:
            default:
                return COLOR_NETWORK;
        }
    }
}
