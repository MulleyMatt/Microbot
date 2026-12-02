package net.runelite.client.plugins.microbot.createhelper.templates;

import net.runelite.api.Point;
import net.runelite.api.Prayer;
import net.runelite.api.widgets.Widget;
import net.runelite.client.plugins.microbot.helpercommon.HelperOverlayUtils;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.image.BufferedImage;

/**
 * Reference template showing the shared HelperOverlayUtils drawing primitives.
 * Do NOT copy 140 lines of OverlayUtils into every new plugin — call HelperOverlayUtils directly:
 * net.runelite.client.plugins.microbot.helpercommon.HelperOverlayUtils
 */
public final class OverlayUtilsTemplate {

    private OverlayUtilsTemplate() {
    }

    public static void exampleDrawCalls(
            Graphics2D graphics,
            Shape tilePolygon,
            Point textLoc,
            Point imageLoc,
            BufferedImage icon,
            Widget targetWidget,
            Prayer prayer
    ) {
        // 1. Tile / clickbox polygon with outline + translucent fill
        HelperOverlayUtils.renderPolygon(graphics, tilePolygon, Color.CYAN, 2, 45);

        // 2. Outlined floating text on scene
        HelperOverlayUtils.renderTextLocation(graphics, textLoc, "SAFE", Color.GREEN, true);

        // 3. Sprite / image draw at projected point
        HelperOverlayUtils.renderImageLocation(graphics, imageLoc, icon);

        // 4. Flashing widget highlight (e.g. Prayer tab, Spellbook icon, or boss QTE spore)
        HelperOverlayUtils.renderWidgetPolygon(graphics, targetWidget, Color.RED, true, true);

        // 5. Prayer -> SpriteID / InterfaceID.Prayerbook mappings
        int spriteId = HelperOverlayUtils.prayerToSpriteId(prayer);
        int componentId = HelperOverlayUtils.prayerToComponentId(prayer);
    }
}
