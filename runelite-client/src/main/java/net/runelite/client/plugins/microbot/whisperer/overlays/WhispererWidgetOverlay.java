package net.runelite.client.plugins.microbot.whisperer.overlays;

import net.runelite.api.Client;
import net.runelite.api.ItemComposition;
import net.runelite.api.Prayer;
import net.runelite.api.Skill;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.plugins.microbot.helpercommon.HelperOverlayUtils;
import net.runelite.client.plugins.microbot.util.magic.Rs2Spellbook;
import net.runelite.client.plugins.microbot.whisperer.WhispererArenaSolver;
import net.runelite.client.plugins.microbot.whisperer.WhispererConfig;
import net.runelite.client.plugins.microbot.whisperer.WhispererPhase;
import net.runelite.client.plugins.microbot.whisperer.WhispererPlugin;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.OverlayPriority;

import javax.inject.Inject;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.util.Locale;

/**
 * Widget highlights (ABOVE_WIDGETS):
 * 1. Prayer tab marker for the required overhead prayer during combat.
 * 2. Inventory highlights: Blackstone Fragment (enter/exit Shadow Realm), Ranged switch during Soul Siphon,
 *    Magic switch-back after Soul Siphon, and Emergency Teleport at 0% Sanity.
 * 3. Magic tab highlight for Freeze / Bind spells when bound < 10 tiles from The Whisperer.
 */
public class WhispererWidgetOverlay extends Overlay
{
    private static final int VARCLIENT_INVENTORY_TAB = 171;
    private static final int INVENTORY_TAB_INDEX = 3;
    private static final int PRAYER_TAB_INDEX = 5;
    private static final int MAGIC_TAB_INDEX = 6;
    private static final Color BIND_SPELL_COLOR = new Color(90, 210, 255);

    private final Client client;
    private final WhispererPlugin plugin;
    private final WhispererConfig config;

    @Inject
    public WhispererWidgetOverlay(Client client, WhispererPlugin plugin, WhispererConfig config)
    {
        this.client = client;
        this.plugin = plugin;
        this.config = config;

        setPosition(OverlayPosition.DYNAMIC);
        setLayer(OverlayLayer.ABOVE_WIDGETS);
        setPriority(OverlayPriority.HIGH);
    }

    @Override
    public Dimension render(Graphics2D graphics)
    {
        if (!plugin.isInWhispererArena())
        {
            return null;
        }

        int currentTab = client.getVarcIntValue(VARCLIENT_INVENTORY_TAB);

        if (config.prayerMarker() && plugin.isInActiveFight() && currentTab == PRAYER_TAB_INDEX)
        {
            renderPrayerMarker(graphics);
        }

        if (config.highlightInventoryGuides() && plugin.isInActiveFight() && currentTab == INVENTORY_TAB_INDEX)
        {
            renderInventoryGuides(graphics);
        }

        if (config.highlightFreezeSpell()
                && plugin.isInActiveFight()
                && plugin.getPhase() == WhispererPhase.POST_SPECIAL_BIND
                && plugin.getDistanceToBoss() < WhispererArenaSolver.BIND_SKIP_MIN_DISTANCE
                && currentTab == MAGIC_TAB_INDEX)
        {
            renderFreezeSpellHighlight(graphics);
        }

        return null;
    }

    private void renderPrayerMarker(Graphics2D graphics)
    {
        Prayer requiredPrayer = plugin.getRequiredOverheadPrayer();
        int componentId = prayerToComponentId(requiredPrayer);
        if (componentId == -1)
        {
            return;
        }

        Widget prayerWidget = client.getWidget(componentId);
        if (prayerWidget != null && !prayerWidget.isHidden())
        {
            boolean active = client.isPrayerActive(requiredPrayer);
            Color color = active ? Color.GREEN : Color.RED;
            HelperOverlayUtils.renderWidgetPolygon(graphics, prayerWidget, color, true, !active);
        }
    }

    private void renderInventoryGuides(Graphics2D graphics)
    {
        Widget invWidget = client.getWidget(InterfaceID.Inventory.ITEMS);
        if (invWidget == null || invWidget.isHidden())
        {
            return;
        }
        Widget[] children = invWidget.getDynamicChildren();
        if (children == null)
        {
            return;
        }

        WhispererPhase.RealmAction realmAction = plugin.getRecommendedRealmAction();
        boolean highlightRangedSwitch = plugin.getPhase() == WhispererPhase.SOUL_SIPHON
                && !WhispererPlugin.isRangedWeaponName(plugin.getEquippedWeaponName());
        boolean highlightMagicSwitchBack = plugin.getPhase() != WhispererPhase.SOUL_SIPHON
                && WhispererPlugin.isRangedWeaponName(plugin.getEquippedWeaponName());
        boolean insane = plugin.isInsane();

        for (Widget itemWidget : children)
        {
            if (itemWidget == null || itemWidget.isHidden())
            {
                continue;
            }
            int itemId = itemWidget.getItemId();
            if (itemId <= 0)
            {
                continue;
            }

            if (insane && isEmergencyTeleportItem(itemId))
            {
                HelperOverlayUtils.renderWidgetPolygon(graphics, itemWidget, Color.RED, true, true);
                continue;
            }

            if (realmAction != WhispererPhase.RealmAction.NONE && WhispererPlugin.BLACKSTONE_FRAGMENT_IDS.contains(itemId))
            {
                Color color = realmAction == WhispererPhase.RealmAction.ENTER_SHADOW_REALM
                        ? Color.MAGENTA
                        : Color.CYAN;
                HelperOverlayUtils.renderWidgetPolygon(graphics, itemWidget, color, true, true);
                continue;
            }

            if (highlightRangedSwitch && isRangedSwitchItem(itemId))
            {
                HelperOverlayUtils.renderWidgetPolygon(graphics, itemWidget, Color.GREEN, true, true);
            }
            else if (highlightMagicSwitchBack && isMagicWeaponItem(itemId))
            {
                HelperOverlayUtils.renderWidgetPolygon(graphics, itemWidget, Color.CYAN, true, true);
            }
        }
    }

    private void renderFreezeSpellHighlight(Graphics2D graphics)
    {
        int spellbook = client.getVarbitValue(VarbitID.SPELLBOOK);
        int magicLevel = client.getBoostedSkillLevel(Skill.MAGIC);
        int componentId = resolveBestBindSpellComponentId(spellbook, magicLevel);
        if (componentId == -1)
        {
            return;
        }
        Widget spellWidget = client.getWidget(componentId);
        if (spellWidget != null && !spellWidget.isHidden())
        {
            HelperOverlayUtils.renderWidgetPolygon(graphics, spellWidget, BIND_SPELL_COLOR, true, true);
        }
    }

    /**
     * Pure helper: selects the best freeze/bind spell widget ID for the active spellbook and Magic level.
     */
    public static int resolveBestBindSpellComponentId(int spellbookVarbit, int boostedMagicLevel)
    {
        if (spellbookVarbit == Rs2Spellbook.ANCIENT.getValue())
        {
            if (boostedMagicLevel >= 94)
            {
                return InterfaceID.MagicSpellbook.ICE_BARRAGE;
            }
            if (boostedMagicLevel >= 82)
            {
                return InterfaceID.MagicSpellbook.ICE_BLITZ;
            }
            if (boostedMagicLevel >= 70)
            {
                return InterfaceID.MagicSpellbook.ICE_BURST;
            }
            if (boostedMagicLevel >= 58)
            {
                return InterfaceID.MagicSpellbook.ICE_RUSH;
            }
        }
        else if (spellbookVarbit == Rs2Spellbook.MODERN.getValue())
        {
            if (boostedMagicLevel >= 79)
            {
                return InterfaceID.MagicSpellbook.ENTANGLE;
            }
            if (boostedMagicLevel >= 50)
            {
                return InterfaceID.MagicSpellbook.SNARE;
            }
            if (boostedMagicLevel >= 20)
            {
                return InterfaceID.MagicSpellbook.BIND;
            }
        }
        else if (spellbookVarbit == Rs2Spellbook.ARCEUUS.getValue())
        {
            if (boostedMagicLevel >= 79)
            {
                return InterfaceID.MagicSpellbook.UNDEAD_GRASP;
            }
        }
        return -1;
    }

    private boolean isRangedSwitchItem(int itemId)
    {
        ItemComposition comp = client.getItemDefinition(itemId);
        return comp != null && WhispererPlugin.isRangedWeaponName(comp.getName());
    }

    private boolean isMagicWeaponItem(int itemId)
    {
        ItemComposition comp = client.getItemDefinition(itemId);
        if (comp == null || comp.getName() == null)
        {
            return false;
        }
        String lower = comp.getName().toLowerCase(Locale.ROOT);
        return lower.contains("shadow")
                || lower.contains("staff")
                || lower.contains("wand")
                || lower.contains("trident")
                || lower.contains("sanguinesti")
                || lower.contains("sceptre")
                || lower.contains("eye of ayak")
                || lower.contains("zorya");
    }

    private boolean isEmergencyTeleportItem(int itemId)
    {
        return itemId == ItemID.POH_TABLET_TELEPORTTOHOUSE
                || itemId == ItemID.MM2_ROYAL_SEED_POD
                || itemId == ItemID.RING_OF_SHADOWS
                || itemId == ItemID.TELETAB_MIND_ALTAR
                || itemId == ItemID.TABLET_LASSAR;
    }

    public static int prayerToComponentId(Prayer prayer)
    {
        return HelperOverlayUtils.prayerToComponentId(prayer);
    }
}
