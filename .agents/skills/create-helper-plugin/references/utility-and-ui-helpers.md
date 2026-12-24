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

---

## 6. Frame Capture, FFmpeg Pipe & Privacy Redaction

Used in [`BossRecorderPlugin`](file:///c:/DEV/Microbot/runelite-client/src/main/java/net/runelite/client/plugins/microbot/bossrecorder/BossRecorderPlugin.java), [`BossRecorderSessionManager`](file:///c:/DEV/Microbot/runelite-client/src/main/java/net/runelite/client/plugins/microbot/bossrecorder/BossRecorderSessionManager.java), [`FfmpegVideoEncoder`](file:///c:/DEV/Microbot/runelite-client/src/main/java/net/runelite/client/plugins/microbot/bossrecorder/FfmpegVideoEncoder.java), and [`FramePrivacyAndCursorProcessor`](file:///c:/DEV/Microbot/runelite-client/src/main/java/net/runelite/client/plugins/microbot/bossrecorder/FramePrivacyAndCursorProcessor.java):

- **`DrawManager` capture slot safety**: `DrawManager.processDrawComplete` clears `nextFrame` without invoking callbacks if `imageSupplier.get()` returns `null` or throws (minimized window, lost GPU context). Guard the in-flight slot with an `AtomicLong` request timestamp + stale recovery window (e.g., `2s`) and a generation counter (`pluginGeneration`) instead of an `AtomicBoolean`, so dropped callbacks auto-recover and stale callbacks cannot clear a newer session's slot.
- **`ffmpeg` raw BGR24 pipe**: Encode with `-f rawvideo -pix_fmt bgr24 -c:v libx264 -pix_fmt yuv420p -movflags +faststart`. Scale frames on the worker thread into a reusable `BufferedImage.TYPE_3BYTE_BGR` with even width and height, keep a single FIFO queue with bounded frame capacity (`6` frames) so control commands never reorder or leak frames across sessions, discard stdout (`ProcessBuilder.Redirect.DISCARD`), drain stderr on a bounded daemon thread, and retry `Files.move` with backoff (preserving the temp file on persistent failure) for OneDrive-redirected Desktop folders.
- **Non-destructive frame-level privacy redaction**: Capture widget bounds into an immutable `volatile` snapshot on the client thread and paint masks onto the off-screen BGR frame rather than hiding live widgets. Mask `InterfaceID.Chatbox.INPUT`, non-empty visible `InterfaceID.Chatbox.MES_TEXT2`, non-empty visible `InterfaceID.PmChat.PM1`..`PM5` and `InterfaceID.PmChat.CONTAINER` dynamic children (never mask an empty container), and `InterfaceID.Chatbox.SCROLLAREA` 4-widget dynamic-child groups (sender, content, clan, clanIcon) clipped to the scroll area after `Text.removeTags(...)` and replacing `\u00A0` with `' '`.
- **`WorldPoint.fromLocalInstance` null safety**: Always check `WorldView wv = client.getWorldView(lp.getWorldView())` for `null` before passing `wv.getPlane()` during scene transitions.
