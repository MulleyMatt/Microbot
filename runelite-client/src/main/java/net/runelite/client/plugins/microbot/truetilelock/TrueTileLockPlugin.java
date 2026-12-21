package net.runelite.client.plugins.microbot.truetilelock;

import com.google.inject.Provides;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.KeyCode;
import net.runelite.api.MenuAction;
import net.runelite.api.Player;
import net.runelite.api.Tile;
import net.runelite.api.WorldView;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.ClientTick;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.MenuEntryAdded;
import net.runelite.api.events.MenuOptionClicked;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.input.KeyManager;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.util.ColorUtil;
import net.runelite.client.util.HotkeyListener;

import javax.inject.Inject;
import java.awt.Color;

/**
 * Helper plugin showing the player's current true tile, a sticky visual lock on
 * the active travel destination, a connecting line, and the hovered tile.
 */
@Slf4j
@PluginDescriptor(
        name = "True Tile & Destination Lock",
        description = "Shows your current true tile, locks a highlight onto the tile you are traveling to, previews hovered tiles, and draws a connecting line",
        tags = {"user", "tile", "true", "destination", "lock", "indicator", "movement", "overlay", "helper", "microbot"},
        enabledByDefault = false
)
public class TrueTileLockPlugin extends Plugin
{
    public static final String CONFIG_GROUP = "truetilelock";

    private static final String TARGET_LOCKED_TILE = ColorUtil.wrapWithColorTag("Locked Tile", new Color(255, 196, 0));

    @Inject
    private Client client;

    @Inject
    private ClientThread clientThread;

    @Inject
    private OverlayManager overlayManager;

    @Inject
    private KeyManager keyManager;

    @Inject
    private TrueTileLockConfig config;

    @Inject
    private TrueTileLockOverlay overlay;

    private final DestinationLockTracker tracker = new DestinationLockTracker();

    private final HotkeyListener clearLockHotkeyListener = new HotkeyListener(() -> config.clearLockHotkey())
    {
        @Override
        public void hotkeyPressed()
        {
            clearLockedDestinationManually();
        }
    };

    DestinationLockTracker getTracker()
    {
        return tracker;
    }

    @Provides
    TrueTileLockConfig provideConfig(ConfigManager configManager)
    {
        return configManager.getConfig(TrueTileLockConfig.class);
    }

    @Override
    protected void startUp()
    {
        tracker.resetAll();
        overlayManager.add(overlay);
        if (keyManager != null)
        {
            keyManager.registerKeyListener(clearLockHotkeyListener);
        }
        if (clientThread != null)
        {
            clientThread.invokeLater(this::syncFromClient);
        }
    }

    @Override
    protected void shutDown()
    {
        if (keyManager != null)
        {
            keyManager.unregisterKeyListener(clearLockHotkeyListener);
        }
        overlayManager.remove(overlay);
        tracker.resetAll();
    }

    @Subscribe
    public void onGameStateChanged(GameStateChanged event)
    {
        tracker.onGameStateChanged(event.getGameState());
    }

    @Subscribe
    public void onClientTick(ClientTick event)
    {
        syncFromClient();
    }

    @Subscribe
    public void onGameTick(GameTick event)
    {
        syncOnGameTick();
    }

    @Subscribe
    public void onMenuOptionClicked(MenuOptionClicked event)
    {
        if (event.getMenuAction() != MenuAction.WALK || client == null)
        {
            return;
        }
        Player player = client.getLocalPlayer();
        if (player == null)
        {
            return;
        }
        WorldView wv = client.getWorldView(event.getMenuEntry().getWorldViewId());
        if (wv == null)
        {
            wv = player.getWorldView();
        }
        if (wv == null)
        {
            return;
        }
        Tile selected = wv.getSelectedSceneTile();
        if (selected == null)
        {
            return;
        }
        tracker.onWalkClickOnTile(selected.getWorldLocation(), player.getWorldLocation());
    }

    @Subscribe
    public void onMenuEntryAdded(MenuEntryAdded event)
    {
        if (config == null
                || !config.shiftClickClearOption()
                || !tracker.getSnapshot().isLocked()
                || client == null
                || !client.isKeyPressed(KeyCode.KC_SHIFT))
        {
            return;
        }

        MenuAction action = event.getMenuEntry().getType();
        if (action == MenuAction.WALK || action == MenuAction.SET_HEADING)
        {
            client.createMenuEntry(-1)
                    .setOption("Clear")
                    .setTarget(TARGET_LOCKED_TILE)
                    .setType(MenuAction.RUNELITE)
                    .onClick(e -> clearLockedDestinationManually());
        }
    }

    void clearLockedDestinationManually()
    {
        tracker.clearManually();
    }

    private void syncFromClient()
    {
        if (client == null || client.getGameState() != GameState.LOGGED_IN)
        {
            return;
        }
        Player player = client.getLocalPlayer();
        if (player == null)
        {
            return;
        }
        WorldView playerWv = player.getWorldView() != null ? player.getWorldView() : client.getTopLevelWorldView();
        if (playerWv == null)
        {
            return;
        }

        WorldPoint playerTile = player.getWorldLocation();
        int playerWvId = playerWv.getId();
        boolean inInstance = playerWv.isInstance();

        WorldPoint liveDest = null;
        int liveDestWvId = playerWvId;
        LocalPoint destLp = client.getLocalDestinationLocation();
        if (destLp != null)
        {
            WorldView destWv = client.getWorldView(destLp.getWorldView());
            if (destWv == null)
            {
                destWv = playerWv;
            }
            liveDestWvId = destWv.getId();
            liveDest = WorldPoint.fromLocal(destWv, destLp.getX(), destLp.getY(), destWv.getPlane());
        }

        tracker.onClientStateUpdate(playerTile, playerWvId, inInstance, liveDest, liveDestWvId);
    }

    private void syncOnGameTick()
    {
        if (client == null || client.getGameState() != GameState.LOGGED_IN)
        {
            return;
        }
        Player player = client.getLocalPlayer();
        if (player == null)
        {
            return;
        }
        WorldView playerWv = player.getWorldView() != null ? player.getWorldView() : client.getTopLevelWorldView();
        if (playerWv == null)
        {
            return;
        }

        WorldPoint playerTile = player.getWorldLocation();
        int playerWvId = playerWv.getId();
        boolean inInstance = playerWv.isInstance();

        WorldPoint liveDest = null;
        int liveDestWvId = playerWvId;
        LocalPoint destLp = client.getLocalDestinationLocation();
        if (destLp != null)
        {
            WorldView destWv = client.getWorldView(destLp.getWorldView());
            if (destWv == null)
            {
                destWv = playerWv;
            }
            liveDestWvId = destWv.getId();
            liveDest = WorldPoint.fromLocal(destWv, destLp.getX(), destLp.getY(), destWv.getPlane());
        }

        int autoClearTicks = config != null ? config.autoClearIdleTicks() : 0;
        tracker.onGameTick(
                playerTile,
                playerWvId,
                inInstance,
                liveDest,
                liveDestWvId,
                (wvId, wp) -> isWorldPointInScene(client, wvId, wp),
                autoClearTicks);
    }

    static boolean isWorldPointInScene(Client client, int worldViewId, WorldPoint worldPoint)
    {
        if (client == null || worldPoint == null)
        {
            return false;
        }
        WorldView wv = client.getWorldView(worldViewId);
        return wv != null
                && wv.getPlane() == worldPoint.getPlane()
                && WorldPoint.isInScene(wv, worldPoint.getX(), worldPoint.getY());
    }
}
