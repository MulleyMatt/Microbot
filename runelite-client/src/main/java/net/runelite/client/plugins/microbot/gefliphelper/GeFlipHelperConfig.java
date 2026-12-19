package net.runelite.client.plugins.microbot.gefliphelper;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigSection;
import net.runelite.client.config.Keybind;
import net.runelite.client.config.Range;
import net.runelite.client.plugins.microbot.gefliphelper.GeFlipModels.FlipFillTime;
import net.runelite.client.plugins.microbot.gefliphelper.GeFlipModels.FlipFocusMode;
import net.runelite.client.plugins.microbot.gefliphelper.GeFlipModels.FlipScope;

import java.awt.event.KeyEvent;

@ConfigGroup(GeFlipHelperConfig.GROUP)
public interface GeFlipHelperConfig extends Config
{
    String GROUP = "gefliphelper";

    String KEY_SITE_BASE_URL = "siteBaseUrl";
    String KEY_CASH_STACK = "cashStack";
    String KEY_SCOPE = "scope";
    String KEY_FILL_TIME = "fillTime";
    String KEY_FLIP_FOCUS = "flipFocus";
    String KEY_TOP_COUNT = "topCount";
    String KEY_POLL_INTERVAL_SECONDS = "pollIntervalSeconds";
    String KEY_ENABLE_GE_SEARCH_FILTER = "enableGeSearchFilter";
    String KEY_AUTO_OPEN_GE_SEARCH_FILTER = "autoOpenGeSearchFilter";
    String KEY_HIDE_ACTIVE_GE_OFFERS = "hideActiveGeOffers";
    String KEY_ENABLE_CHATBOX_QUICK_FILL = "enableChatboxQuickFill";
    String KEY_QUICK_FILL_HOTKEY = "quickFillHotkey";
    String KEY_REMEMBER_TRACKED_FLIPS = "rememberTrackedFlips";
    String KEY_SHOW_HUD_OVERLAY = "showHudOverlay";
    String KEY_ONLY_SHOW_HUD_AT_GE = "onlyShowHudAtGe";
    String KEY_SHOW_OFFER_WIDGET_HIGHLIGHTS = "showOfferWidgetHighlights";
    String KEY_SHOW_SIDEBAR_PANEL = "showSidebarPanel";
    String KEY_TRACKED_FLIPS_JSON = "trackedFlipsJson";

    @ConfigSection(
            name = "Flip Site & Filters",
            description = "Connection and ranking filters for your local OSRSFlipSite.",
            position = 0
    )
    String siteSection = "siteSection";

    @ConfigSection(
            name = "Grand Exchange Helpers",
            description = "Search filter, quick-fill prompt, and offer tracking settings.",
            position = 1
    )
    String geFilterSection = "geFilterSection";

    @ConfigSection(
            name = "Overlays & Panel",
            description = "HUD overlay, GE offer highlights, and RuneLite sidebar panel.",
            position = 2
    )
    String overlaySection = "overlaySection";

    @ConfigItem(
            keyName = KEY_SITE_BASE_URL,
            name = "Site Base URL",
            description = "Base URL of your running OSRSFlipSite server (e.g. http://localhost:3000).",
            position = 0,
            section = siteSection
    )
    default String siteBaseUrl()
    {
        return "http://localhost:3000";
    }

    @ConfigItem(
            keyName = KEY_CASH_STACK,
            name = "Cash Stack",
            description = "Stack amount used to rank flips. Supports presets (10m, 50m, 100m, 1b, any) or exact values like 725k, 2.5m, 500000.",
            position = 1,
            section = siteSection
    )
    default String cashStack()
    {
        return "725k";
    }

    @ConfigItem(
            keyName = KEY_SCOPE,
            name = "Item Scope",
            description = "Include all items or free-to-play items only.",
            position = 2,
            section = siteSection
    )
    default FlipScope scope()
    {
        return FlipScope.ALL;
    }

    @ConfigItem(
            keyName = KEY_FILL_TIME,
            name = "Fill Time Window",
            description = "Target fill window used to rank and size flips.",
            position = 3,
            section = siteSection
    )
    default FlipFillTime fillTime()
    {
        return FlipFillTime.ONE_HOUR;
    }

    @ConfigItem(
            keyName = KEY_FLIP_FOCUS,
            name = "Flip Focus",
            description = "Show all profitable flips or high-volume items only.",
            position = 4,
            section = siteSection
    )
    default FlipFocusMode flipFocus()
    {
        return FlipFocusMode.ALL;
    }

    @Range(min = 1, max = 12)
    @ConfigItem(
            keyName = KEY_TOP_COUNT,
            name = "Top Picks Count",
            description = "Number of top flip items to display and filter in the GE search bar.",
            position = 5,
            section = siteSection
    )
    default int topCount()
    {
        return 6;
    }

    @Range(min = 15, max = 300)
    @ConfigItem(
            keyName = KEY_POLL_INTERVAL_SECONDS,
            name = "Refresh Interval (s)",
            description = "How often to refresh flips and live prices from the site.",
            position = 6,
            section = siteSection
    )
    default int pollIntervalSeconds()
    {
        return 45;
    }

    @ConfigItem(
            keyName = KEY_ENABLE_GE_SEARCH_FILTER,
            name = "1-Click GE Search Filter",
            description = "Adds a button to the Grand Exchange search bar showing your top ranked flips in profit order.",
            position = 0,
            section = geFilterSection
    )
    default boolean enableGeSearchFilter()
    {
        return true;
    }

    @ConfigItem(
            keyName = KEY_AUTO_OPEN_GE_SEARCH_FILTER,
            name = "Auto-Show Top Flips in GE Buy",
            description = "Automatically display your Top N flips as soon as you open the GE 'What would you like to buy?' search box.",
            position = 1,
            section = geFilterSection
    )
    default boolean autoOpenGeSearchFilter()
    {
        return true;
    }

    @ConfigItem(
            keyName = KEY_HIDE_ACTIVE_GE_OFFERS,
            name = "Hide Active GE Offers",
            description = "Skip items that already have an active GE offer and pull the next ranked flips to keep a full list.",
            position = 2,
            section = geFilterSection
    )
    default boolean hideActiveGeOffers()
    {
        return true;
    }

    @ConfigItem(
            keyName = KEY_ENABLE_CHATBOX_QUICK_FILL,
            name = "Chatbox Quick-Fill Prompt",
            description = "Shows a clickable quick-fill prompt and enables the hotkey inside GE price/quantity entry prompts.",
            position = 3,
            section = geFilterSection
    )
    default boolean enableChatboxQuickFill()
    {
        return true;
    }

    @ConfigItem(
            keyName = KEY_QUICK_FILL_HOTKEY,
            name = "Quick-Fill Hotkey",
            description = "Key that fills the suggested price or quantity when the GE numeric chatbox prompt is open.",
            position = 4,
            section = geFilterSection
    )
    default Keybind quickFillHotkey()
    {
        return new Keybind(KeyEvent.VK_E, 0);
    }

    @ConfigItem(
            keyName = KEY_REMEMBER_TRACKED_FLIPS,
            name = "Remember Target Sell Prices",
            description = "Tracks items you buy or have active GE offers for so their target sell prices stay visible after the top list rotates.",
            position = 5,
            section = geFilterSection
    )
    default boolean rememberTrackedFlips()
    {
        return true;
    }

    @ConfigItem(
            keyName = KEY_SHOW_HUD_OVERLAY,
            name = "Show HUD Overlay",
            description = "Display the in-game GE Flip Helper HUD with top flips, active offer targets, and tracked sells.",
            position = 0,
            section = overlaySection
    )
    default boolean showHudOverlay()
    {
        return true;
    }

    @ConfigItem(
            keyName = KEY_ONLY_SHOW_HUD_AT_GE,
            name = "Only Show HUD at GE",
            description = "Hide the HUD overlay when you leave the Grand Exchange area.",
            position = 1,
            section = overlaySection
    )
    default boolean onlyShowHudAtGe()
    {
        return true;
    }

    @ConfigItem(
            keyName = KEY_SHOW_OFFER_WIDGET_HIGHLIGHTS,
            name = "GE Offer Widget Highlights",
            description = "Highlight Quantity, Price, and Confirm buttons on the GE offer setup screen and ready slots on the overview.",
            position = 2,
            section = overlaySection
    )
    default boolean showOfferWidgetHighlights()
    {
        return true;
    }

    @ConfigItem(
            keyName = KEY_SHOW_SIDEBAR_PANEL,
            name = "Show Sidebar Panel",
            description = "Add the GE Flip Helper sidebar panel for live stack editing, filters, manual refresh, and flip cards.",
            position = 3,
            section = overlaySection
    )
    default boolean showSidebarPanel()
    {
        return true;
    }

    @ConfigItem(
            keyName = KEY_TRACKED_FLIPS_JSON,
            name = "Tracked Flips Data",
            description = "Internal serialized storage for remembered flip positions.",
            hidden = true
    )
    default String trackedFlipsJson()
    {
        return "[]";
    }
}
