# Utility, Sidebar Panel, Map & External-API Helpers

Reusable patterns for Path D helper plugins (visual HUDs, sidebar economic panels, local web-app integrations, chatbox quick-fill helpers, and draw-only navigation tools) proven by [`GeFlipHelperPlugin`](file:///c:/DEV/Microbot/runelite-client/src/main/java/net/runelite/client/plugins/microbot/gefliphelper/GeFlipHelperPlugin.java), [`RoutePathfinderPlugin`](file:///c:/DEV/Microbot/runelite-client/src/main/java/net/runelite/client/plugins/microbot/routepathfinder/RoutePathfinderPlugin.java), and [`TrueTileLockPlugin`](file:///c:/DEV/Microbot/runelite-client/src/main/java/net/runelite/client/plugins/microbot/truetilelock/TrueTileLockPlugin.java).

---

## 1. Sidebar `PluginPanel`, `NavigationButton` & `ClientToolbar` Lifecycle

Used in [`GeFlipHelperPlugin`](file:///c:/DEV/Microbot/runelite-client/src/main/java/net/runelite/client/plugins/microbot/gefliphelper/GeFlipHelperPlugin.java) and [`GeFlipHelperPanel`](file:///c:/DEV/Microbot/runelite-client/src/main/java/net/runelite/client/plugins/microbot/gefliphelper/GeFlipHelperPanel.java):

- Build the `PluginPanel` and `NavigationButton` inside `startUp()`, register with `clientToolbar.addNavigation(navButton)`, and unregister with `clientToolbar.removeNavigation(navButton)` inside `shutDown()`.
- Update Swing UI components strictly inside `SwingUtilities.invokeLater(...)` — never mutate Swing widgets directly from the client thread or background HTTP threads.
- Never call `client.*` directly from Swing button listeners. Marshal client actions (such as activating a GE search filter) onto `clientThread.invokeLater(() -> { ... })`.

---

## 2. Background HTTP & Local API Polling (`OkHttpClient` & Bundled Gson)

Used in [`GeFlipApiClient`](file:///c:/DEV/Microbot/runelite-client/src/main/java/net/runelite/client/plugins/microbot/gefliphelper/GeFlipApiClient.java):

- Derive a timeout-bounded client from the injected `OkHttpClient` via `okHttpClient.newBuilder()...build()` and run polling on a daemon `ScheduledExecutorService` (always shut it down in `shutDown()`).
- Parse JSON with `new JsonParser().parse(json)` or `Gson.fromJson(...)` — never call `JsonParser.parseString(...)`, which fails to compile on RuneLite's bundled Gson version.
- Publish immutable `@Value` snapshots through `volatile` fields so Swing panels, overlays, and AWT key listeners read consistent state without locks or client-thread access.

---

## 3. Chatbox Numeric Prompt Quick-Fill & AWT Hotkey Suppression

Used in [`GeFlipChatboxQuickFill`](file:///c:/DEV/Microbot/runelite-client/src/main/java/net/runelite/client/plugins/microbot/gefliphelper/GeFlipChatboxQuickFill.java):

- Detect active numeric input via `client.getVarcIntValue(VarClientID.MESLAYERMODE) == 7` and classify the prompt from `InterfaceID.Chatbox.MES_TEXT`.
- Populate `VarClientID.MESLAYERINPUT` with plain digits and set `InterfaceID.Chatbox.MES_TEXT2` text to `digits + "*"` followed by `revalidate()`. Keep pressing Enter and Confirm manual.
- Check whether a cached dynamic child widget is still live by verifying membership in `parent.getDynamicChildren()` rather than checking only `widget.getParent() != null`.
- Register and unregister `KeyListener` instances through `KeyManager`:
  - Inside `keyPressed`, read ONLY a `volatile` state snapshot (zero `client.*` calls), call `e.consume()`, and suppress the immediately following `keyTyped` event within a short window (`~120 ms`) so letter hotkeys never leak into the numeric box.
  - Wrap `boolean`-returning methods inside a block lambda: `clientThread.invokeLater(() -> { applyQuickFill(targetValue); });` so Java binds to `Runnable` instead of `BooleanSupplier` (which retries every client tick forever on `false`).

---

## 4. World Map, Minimap & Side-Effect-Free `shortestpath` Reuse

Used in [`RoutePathfinderPlugin`](file:///c:/DEV/Microbot/runelite-client/src/main/java/net/runelite/client/plugins/microbot/routepathfinder/RoutePathfinderPlugin.java) and [`RouteTransportEvaluator`](file:///c:/DEV/Microbot/runelite-client/src/main/java/net/runelite/client/plugins/microbot/routepathfinder/RouteTransportEvaluator.java):

- Use verified `InterfaceID.Worldmap.*` constants (`MAP_CONTAINER`, `OVERVIEW_CONTAINER`, `MAPLIST_BOX_GRAPHIC0`, `MAPLIST_DISPLAY`) and minimap widgets (`Toplevel.MINIMAP`, `ToplevelOsrsStretch.MINIMAP`, `ToplevelPreEoc.MINIMAP`, switched by `VarbitID.RESIZABLE_STONE_ARRANGEMENT`) instead of deprecated `ComponentID` constants.
- Construct a fresh `PathfinderConfig` subclass for each `Pathfinder.run()` because `Pathfinder` mutates `transports` and `transportsPacked` in place via `refreshTeleports(...)`.
- Never call `PathfinderConfig.refresh()` inside draw-only helpers: `hasChronicleCharges()` calls `Rs2Inventory.interact(ItemID.CHRONICLE, "Check charges")`. Read `ItemChargeConfig.KEY_CHRONICLE` directly instead.
- Iterate all unique destinations across `baseTransports` for POH Fairy Ring and Spirit Tree connections instead of relying on `PohPanel.createTransportsToPoh(...)`, which only connects `.findFirst()`.

---

## 5. Chunk-Safe Visual Tile & Destination Persistence

Used in [`TrueTileLockPlugin`](file:///c:/DEV/Microbot/runelite-client/src/main/java/net/runelite/client/plugins/microbot/truetilelock/TrueTileLockPlugin.java) and [`DestinationLockTracker`](file:///c:/DEV/Microbot/runelite-client/src/main/java/net/runelite/client/plugins/microbot/truetilelock/DestinationLockTracker.java):

- Store locked or pinned tiles as absolute `(WorldPoint, worldViewId)` pairs instead of `LocalPoint` so visual state survives destination flickers and scene chunk reloads.
- Expose an immutable `volatile` snapshot for overlays so rendering never contends with tick updates.
- Auto-clear on arrival, new destination click, teleport, plane or instance change, or logout, and suppress stale live-destination re-locking after a manual clear until the live destination changes or clears.
- When replacing an existing plugin (such as Web Walker or Tile Indicators), reuse its keybind and right-click menu conventions cleanly; when both stay active together, pick distinct non-conflicting bindings.
