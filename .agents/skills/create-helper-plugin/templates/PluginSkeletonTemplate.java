package net.runelite.client.plugins.microbot.createhelper.templates;

import com.google.inject.Provides;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Client;
import net.runelite.api.EquipmentInventorySlot;
import net.runelite.api.GameState;
import net.runelite.api.Item;
import net.runelite.api.ItemComposition;
import net.runelite.api.ItemContainer;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.gameval.InventoryID;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.microbot.helpercommon.HelperClientInvoker;
import net.runelite.client.plugins.microbot.helpercommon.HelperPrayerDebouncer;
import net.runelite.client.plugins.microbot.helpercommon.HelperProjectileTracker;
import net.runelite.client.ui.overlay.OverlayManager;

import javax.inject.Inject;

/**
 * Safe main-plugin skeleton demonstrating:
 * - "user" tag registration for My Plugins
 * - Client-thread deferral in startUp() and shutDown() (never init/destroy Bank/GE widgets on Swing EDT)
 * - Shared HelperPrayerDebouncer lifecycle & reset()
 * - Client-thread caching of equipped weapon name (never call getItemDefinition() inside overlays)
 */
@Slf4j
@PluginDescriptor(
        name = "My Helper",
        description = "Interactive helper and overlay plugin",
        tags = {"user", "helper", "microbot"},
        enabledByDefault = false
)
public class PluginSkeletonTemplate extends Plugin {

    @Inject
    private Client client;

    @Inject
    private ClientThread clientThread;

    @Inject
    private OverlayManager overlayManager;

    // @Inject private <Feature>Config config;
    // @Inject private <Feature>BankInterface bankInterface;
    // @Inject private <Feature>GrandExchangeInterface geInterface;
    // @Inject private <Feature>HudOverlay hudOverlay;

    private final HelperPrayerDebouncer prayerDebouncer = new HelperPrayerDebouncer();
    private final HelperProjectileTracker projectileTracker = new HelperProjectileTracker();
    private final HelperClientInvoker clientInvoker = new HelperClientInvoker();

    @Getter
    private String equippedWeaponName;
    private int totalTicks;

    // Package-private seams for unit tests
    HelperPrayerDebouncer getPrayerDebouncer() {
        return prayerDebouncer;
    }

    HelperProjectileTracker getProjectileTracker() {
        return projectileTracker;
    }

    HelperClientInvoker getClientInvoker() {
        return clientInvoker;
    }

    // @Provides
    // <Feature>Config provideConfig(ConfigManager configManager) {
    //     return configManager.getConfig(<Feature>Config.class);
    // }

    @Override
    protected void startUp() {
        resetEncounterState();

        // Register overlays:
        // overlayManager.add(hudOverlay);

        // Always defer widget/client state inspection onto ClientThread — startUp() runs on Swing EDT!
        if (clientThread != null) {
            clientThread.invokeLater(() -> {
                // if (bankInterface != null && bankInterface.isBankOpen()) { bankInterface.init(); }
                // if (geInterface != null && geInterface.isAtGrandExchange()) { geInterface.init(); }
                refreshCachedEquipment();
            });
        }
    }

    @Override
    protected void shutDown() {
        // overlayManager.remove(hudOverlay);

        // Always defer widget teardown and clearHintArrow() onto ClientThread — shutDown() runs on Swing EDT!
        if (clientThread != null) {
            clientThread.invokeLater(() -> {
                // if (bankInterface != null) { bankInterface.destroy(); }
                // if (geInterface != null) { geInterface.destroy(); }
                if (client != null) {
                    client.clearHintArrow();
                }
            });
        }

        resetEncounterState();
    }

    private void resetEncounterState() {
        totalTicks = 0;
        equippedWeaponName = null;
        prayerDebouncer.reset();
        projectileTracker.clear();
    }

    @Subscribe
    public void onGameStateChanged(GameStateChanged event) {
        if (event.getGameState() == GameState.LOADING) {
            resetEncounterState();
        }
    }

    @Subscribe
    public void onItemContainerChanged(ItemContainerChanged event) {
        if (event.getContainerId() == InventoryID.WORN) {
            refreshCachedEquipment();
        }
        // Forward to bankInterface.onItemContainerChanged(event);
    }

    @Subscribe
    public void onGameTick(GameTick event) {
        if (client == null || client.getGameState() != GameState.LOGGED_IN) {
            return;
        }
        totalTicks++;
        projectileTracker.pruneExpired();
    }

    private void refreshCachedEquipment() {
        if (client == null) {
            equippedWeaponName = null;
            return;
        }
        ItemContainer worn = client.getItemContainer(InventoryID.WORN);
        if (worn == null) {
            equippedWeaponName = null;
            return;
        }
        Item[] items = worn.getItems();
        int weaponSlot = EquipmentInventorySlot.WEAPON.getSlotIdx();
        if (items == null || weaponSlot < 0 || weaponSlot >= items.length) {
            equippedWeaponName = null;
            return;
        }
        int weaponId = items[weaponSlot].getId();
        if (weaponId <= 0) {
            equippedWeaponName = null;
            return;
        }
        ItemComposition comp = client.getItemDefinition(weaponId);
        equippedWeaponName = comp != null ? comp.getName() : null;
    }
}
