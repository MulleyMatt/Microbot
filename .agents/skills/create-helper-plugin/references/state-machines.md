# State Machines & Robust Step Tracking

Helper plugins guide the player through multi-phase activities (e.g. Herb Runs, Slayer tasks, Boss encounters). Fragile state tracking causes the overlay to get stuck or desync from the player's true progress.

---

## 1. Multi-Signal Advancement

Never rely on a single event type to advance state. Network latency, missed game ticks, or non-standard player actions will cause single-signal trackers to fail.

Combine multiple complementary signals:
1. **Varbits / Game State**: (e.g., farming patch stages, quest progress).
2. **Item Container Changes**: (e.g., herbs in inventory, seed count decrements, tool presence).
3. **Menu Option Clicks**: (e.g., player clicks "Harvest", "Note", or "Teleport").
4. **Chat Messages**: (e.g., "The patch is fully grown", "You dig up...", "The leprechaun notes your herbs").

### Example: Herb Patch State Machine
```
Step 1: TELEPORT_TO_PATCH (Waiting until player enters patch region)
Step 2: HARVEST_HERBS (Waiting until patch transitions to empty OR inventory fills)
Step 3: NOTE_AT_LEPRECHAUN (Triggered if herbs > 0 and patch is empty)
Step 4: PLANT_SEED (Triggered when patch is empty and seed dibber in inv)
Step 5: COMPOST_PATCH (Triggered after seed planted)
Step 6: PROCEED_NEXT_PATCH
```

---

## 2. Animation Debounce Pattern

When tracking combat or skilling activity (chopping, mining, fishing):
- Player animations can momentarily flicker to `-1` for 1 tick during resource roll checks while character is still actively engaged.
- Always enforce an idle debounce threshold (e.g. 1.8 to 2.5 seconds) before flagging the player as `IDLE_AFK`:
  ```java
  if (player.getAnimation() != -1) {
      lastActiveAnimationTime = Instant.now();
  }
  boolean isAfk = Instant.now().minusMillis(afkThresholdMs).isAfter(lastActiveAnimationTime);
  ```

---

## 3. Configurable Batching vs Single-Run

Never hardcode run counts (e.g. assuming 5 runs of supplies). Always provide a configuration setting (`runsToPurchase()` or `batchCount()`) defaulting to 1 so players with limited inventory or capital are not blocked by the supply calculator.

---

## 4. Optional Consumables Must Never Block Phase Progression

Distinguish clearly between **hard requirements** (tools, staves, required runes, quest/diary items) and **optional consumables** (food counts, stamina/prayer potion counts):
- Hard requirements block transition out of `PREPARE_SUPPLIES` until met.
- Optional consumables should be shown in the supply checklist / GE filter, **never** trap the state machine in `PREPARE_SUPPLIES` when the player brings fewer pieces of food or skips an optional potion (e.g., bringing 2 Sharks instead of 4 in MTA).

---

## 5. Strict Region Verification vs. Cached Widgets

OSRS often keeps closed room/minigame interface widgets cached in memory after a player teleports or walks out (for example, Mage Training Arena room widgets remain non-null after leaving a chamber):
- **Never** rely solely on `widget != null` or `!widget.isHidden()` to decide whether the player is inside a room.
- Always require strict `WorldPoint.getRegionID()` (and `plane`, when floors share a region ID like MTA region `13462`) checks alongside any widget checks.
- Provide a clean outside-room fallback step (e.g., `"Go to MTA & Choose a Room"`) whenever the player is not inside an active room region.

---

## 6. Packet-Batch Event Ordering & Same-Tick Double-Pop Prevention

In RuneLite, actor/projectile/hitsplat events arriving in a server tick packet batch (`onAnimationChanged`, `onGraphicChanged`, `onProjectileMoved`, `onHitsplatApplied`) fire **before** `onGameTick` for that tick, while `totalTicks` is still `T - 1`:
- **Guard Step Pops and Snap-Backs per Packet Batch**: If an execution animation and a lingering spotanim or projectile resolve on the same tick (or across `T - 1` event -> `T` tick), unguarded handlers can pop two combo steps or drop a prayer early on stray hitsplats. Maintain a per-tick boolean guard (e.g., `stepAdvancedThisBatch` or `projectileResolvedThisBatch`) that is checked before advancing/popping and cleared at the **end** of `onGameTick()`.
- **Deduplicate Multi-Tick Spawn Graphics**: Spotanims linger across ticks, so deduplicating with a per-tick set that gets cleared in `onGameTick()` lets the same graphic re-trigger on `T + 1`. Deduplicate by `(spotAnimId, ActorSpotAnim.getStartCycle())` or per-actor cycle window (`<= 8` cycles) instead.

---

## 7. `onGraphicChanged` Actor Filtering & Telegraph vs. Execution Spotanims

- **Check Local Player Before Filtering to NPCs**: Never write `if (!(actor instanceof NPC)) return;` at the top of `onGraphicChanged` if any mechanic triggers an impact graphic on the player (`client.getLocalPlayer()`, such as projectile impacts or debuffs). Branch on `actor == client.getLocalPlayer()` first, then handle `actor instanceof NPC`.
- **Keep Telegraph Sets Strictly Separate from Execution Sets**: Never mix boss attack execution spotanims (jab, swing, spin impact) into telegraph detection sets. Keep telegraph IDs and execution IDs in distinct sets so lingering execution frames never re-queue dodges or hold green safe-tile highlights open during normal attacks.
- **Merge Simultaneous Multi-Side Telegraphs Before Queue Caps**: For 360-degree or multi-tile specials that spawn left and right telegraph spotanims on the same cycle (e.g., Drakan `SPIN_SLAM`), merge opposite-side telegraphs arriving within `<= 5` cycles **before** checking queue size caps (`size >= maxSteps`).

---

## 8. Multi-`WorldView` (Boats & Sub-Scenes) Scanning, Ownership Isolation & State-Confirmed Flags

Proven by [`SailingHelperPlugin`](file:///c:/DEV/Microbot/runelite-client/src/main/java/net/runelite/client/plugins/microbot/sailinghelper/SailingHelperPlugin.java) and [`SailingDockZoneDetector`](file:///c:/DEV/Microbot/runelite-client/src/main/java/net/runelite/client/plugins/microbot/sailinghelper/SailingDockZoneDetector.java):

- **Scan the Active `WorldView` on `startUp()` and After `GameState.LOADING`**: Subscribing only to `onGameObjectSpawned` misses objects that already existed when the player enabled the plugin mid-voyage or crossed an ocean chunk boundary (`GameState.LOADING` clears cached scene objects). Scan the tiles of `localPlayer.getWorldView()` inside `clientThread.invokeLater(...)` in `startUp()` and re-scan lazily on `onGameTick()` whenever a required boat facility reference is `null` or no longer matches the active `WorldView`.
- **Isolate Facilities by Local `WorldView` Ownership**: In Sailing and shared sub-`WorldView` zones, other players' boats spawn identical sail, helm, wind-catcher, and keg object IDs. Always check `obj.getWorldView() == boatWv` (where `boatWv = localPlayer.getWorldView()` and `!boatWv.isTopLevel()`) before caching or replacing boat object references so nearby players' boats never overwrite your boat's cached objects.
- **Pass `worldViewId` on Sub-`WorldView` `NewMenuEntry` Invocations**: When invoking a `GameObject` on a boat or sub-`WorldView`, always attach `.worldViewId(obj.getWorldView() != null ? obj.getWorldView().getId() : WorldView.TOPLEVEL)`. To inspect the boat's top-level world position, look up `topLevelWorldView.worldEntities().byIndex(boatWv.getId())`.
- **Scope `onWorldViewUnloaded` Cleanup**: On `WorldViewUnloaded`, clear only cached object references whose `getWorldView() == event.getWorldView()` so unloading another nearby boat's `WorldView` never wipes your own boat's cached objects.
- **Keep Pending Action Flags Until Confirmed by Live State**: Never clear a pending micro-assist flag (such as "sails need trimming") on the tick a click is dispatched. If a click is dropped during a chunk load or animation transition, eager clearing stalls the assist until the next trigger. Keep the flag armed with a short retry cooldown (`2–3` ticks) and clear it only when live game state (varbit, chat message, or object/animation state) confirms completion or the player disembarks.
- **Use Hysteresis Arming for One-Shot Boundary Triggers**: For arrival actions triggered by entering a zone (such as auto stop-navigating inside dock buoys), require an explicit arming window outside all target zones (e.g., `>= 3` consecutive ticks outside all dock zones) before arming the one-shot trigger, and disarm immediately once the action completes so departing the zone never fights the player.
