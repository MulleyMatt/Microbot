package net.runelite.client.plugins.microbot.ardyknight;

import net.runelite.api.Client;
import net.runelite.api.NPC;
import net.runelite.api.Perspective;
import net.runelite.api.Player;
import net.runelite.api.Point;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.plugins.microbot.Microbot;
import net.runelite.client.plugins.microbot.api.npc.models.Rs2NpcModel;
import net.runelite.client.plugins.microbot.helpercommon.HelperOverlayUtils;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;

import javax.inject.Inject;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.Shape;

/**
 * 3D scene overlay highlighting nearby Knights of Ardougne and active hover state.
 */
public class ArdyKnightSceneOverlay extends Overlay
{
    private final Client client;
    private final ArdyKnightPlugin plugin;
    private final ArdyKnightConfig config;

    @Inject
    public ArdyKnightSceneOverlay(Client client, ArdyKnightPlugin plugin, ArdyKnightConfig config)
    {
        this.client = client;
        this.plugin = plugin;
        this.config = config;
        setPosition(OverlayPosition.DYNAMIC);
        setLayer(OverlayLayer.ABOVE_SCENE);
    }

    @Override
    public Dimension render(Graphics2D graphics)
    {
        if (!config.showSceneOverlay() || client == null)
        {
            return null;
        }
        Player localPlayer = client.getLocalPlayer();
        if (localPlayer == null)
        {
            return null;
        }

        WorldPoint playerWp = localPlayer.getWorldLocation();
        NPC hovered = plugin.getHoveredKnight();
        int maxDist = Math.max(1, config.maxHoverDistance());

        Microbot.getRs2NpcCache().getStream().forEach((Rs2NpcModel model) ->
        {
            NPC npc = model != null ? model.getNpc() : null;
            if (npc == null || npc.isDead())
            {
                return;
            }
            if (!ArdyKnightDecisionEngine.isKnightOfArdougne(npc.getId(), npc.getName()))
            {
                return;
            }
            WorldPoint npcWp = npc.getWorldLocation();
            if (npcWp == null || playerWp == null || npcWp.distanceTo(playerWp) > maxDist + 2)
            {
                return;
            }

            boolean isHovered = hovered != null && npc.getIndex() == hovered.getIndex() && plugin.isHoverActive();
            Color color;
            String label = null;
            if (isHovered)
            {
                if (plugin.isOutOfFoodStopActive())
                {
                    color = Color.RED;
                    label = "NO FOOD";
                }
                else if (config.pauseWhileStunned() && plugin.isStunned())
                {
                    color = Color.ORANGE;
                    label = "STUNNED";
                }
                else
                {
                    color = Color.GREEN;
                    label = config.enableAutoClick() ? "CLICKING" : "HOVERED";
                }
            }
            else
            {
                color = Color.CYAN;
            }

            Shape hull = npc.getConvexHull();
            if (hull != null)
            {
                HelperOverlayUtils.renderPolygon(graphics, hull, color, isHovered ? 2 : 1, isHovered ? 35 : 15);
            }

            if (config.includeKnightTileArea())
            {
                LocalPoint lp = npc.getLocalLocation();
                if (lp != null)
                {
                    Polygon tilePoly = Perspective.getCanvasTilePoly(client, lp);
                    if (tilePoly != null)
                    {
                        HelperOverlayUtils.renderPolygon(graphics, tilePoly, color, 1, isHovered ? 25 : 10);
                    }
                }
            }

            if (label != null)
            {
                Point textLoc = npc.getCanvasTextLocation(graphics, label, npc.getLogicalHeight() + 20);
                HelperOverlayUtils.renderTextLocation(graphics, textLoc, label, color, true);
            }
        });

        return null;
    }
}
