# Client-Thread-Safe Micro-Assists & Menu Swaps

Helper plugins keep movement, positioning, target selection, eating, and banking in the player's hands while offering **opt-in, configurable micro-assist toggles** (auto-prayers, auto-thralls, anti-PK emergency seed pod, and left-click menu swaps).

---

## Why Standard `Rs2Inventory.interact` & `Rs2Magic.cast` Fail on the Client Thread

Helper plugins react instantaneously inside `@Subscribe onGameTick`, `onPlayerSpawned`, or `onAnimationChanged` callbacks—all of which execute on RuneLite's **Client Thread**.

- **NEVER** call `Rs2Inventory.interact(...)` or `Rs2Magic.cast(...)` on the client thread: they call `Rs2Tab.switchTo(...)` which invokes `Global.sleepUntil(...)`, causing client-thread blocking errors or freezing the client.
- **Instead**, either invoke the target widget directly via `Microbot.doInvokeQuick(new NewMenuEntry()..., bounds)` with `MenuAction.CC_OP` (which works regardless of which side-panel tab is currently open), or route prayer toggles through [`HelperPrayerDebouncer`](file:///c:/DEV/Microbot/runelite-client/src/main/java/net/runelite/client/plugins/microbot/helpercommon/HelperPrayerDebouncer.java) (which invokes single-argument `Rs2Prayer.toggle(Rs2PrayerEnum)` with per-tick and 650ms cooldown guards).
- **`Microbot.doInvokeQuick(...)` vs. `Microbot.doInvoke(...)`**: `Microbot.doInvoke(...)` calls `VirtualMouse.click(..., quick=false)`, which triggers `VirtualMouse.shouldMoveNaturally(...)` and hijacks the player's real cursor toward the target widget. Always use `Microbot.doInvokeQuick(...)` in helper micro-assists so the player's mouse cursor is never stolen mid-fight.

---

## Pattern 1: Client-Thread-Safe Auto-Prayer Switching

All combat helper plugins route overhead and offensive prayer toggles through [`HelperPrayerDebouncer`](file:///c:/DEV/Microbot/runelite-client/src/main/java/net/runelite/client/plugins/microbot/helpercommon/HelperPrayerDebouncer.java) (including [`BloodMoonRisesPlugin`](file:///c:/DEV/Microbot/runelite-client/src/main/java/net/runelite/client/plugins/microbot/bloodmoonrises/BloodMoonRisesPlugin.java), [`TormentedDemonPlugin`](file:///c:/DEV/Microbot/runelite-client/src/main/java/net/runelite/client/plugins/microbot/tormenteddemons/TormentedDemonPlugin.java), [`SpindelPlugin`](file:///c:/DEV/Microbot/runelite-client/src/main/java/net/runelite/client/plugins/microbot/spindel/SpindelPlugin.java), [`WgsPlugin`](file:///c:/DEV/Microbot/runelite-client/src/main/java/net/runelite/client/plugins/microbot/wgs/WgsPlugin.java), [`VardorvisPlugin`](file:///c:/DEV/Microbot/runelite-client/src/main/java/net/runelite/client/plugins/microbot/vardorvis/VardorvisPlugin.java), [`LeviathanPlugin`](file:///c:/DEV/Microbot/runelite-client/src/main/java/net/runelite/client/plugins/microbot/leviathan/LeviathanPlugin.java), [`DukeSucellusPlugin`](file:///c:/DEV/Microbot/runelite-client/src/main/java/net/runelite/client/plugins/microbot/dukesucellus/DukeSucellusPlugin.java), [`WhispererPlugin`](file:///c:/DEV/Microbot/runelite-client/src/main/java/net/runelite/client/plugins/microbot/whisperer/WhispererPlugin.java), and [`MuspahPlugin`](file:///c:/DEV/Microbot/runelite-client/src/main/java/net/runelite/client/plugins/microbot/muspah/MuspahPlugin.java)):

- **NEVER** call raw `Rs2Prayer.toggle(...)` directly from `onProjectileMoved`, `onAnimationChanged`, or `onGameTick` without debouncing. `ProjectileMoved` fires every client cycle while an actor-targeted projectile is in flight, and `Rs2Prayer.toggle` is an asynchronous blind toggle that cancels itself out and hijacks `Microbot.targetMenu` if queued multiple times before the next server tick.
- Always route prayer toggles (and post-kill `disableActivePrayers`) through [`HelperPrayerDebouncer`](file:///c:/DEV/Microbot/runelite-client/src/main/java/net/runelite/client/plugins/microbot/helpercommon/HelperPrayerDebouncer.java), which enforces per-prayer tick + 650ms cooldowns (`DEFAULT_SAME_PRAYER_COOLDOWN_MS = 650L`) while allowing immediate switches to a *different* prayer or direction (`on` vs `off`).
- Always guard with `HelperPrayerDebouncer.isPlayerAlive(client)` (local player non-null, `!isDead()`, and `Skill.HITPOINTS > 0`), `client.getBoostedSkillLevel(Skill.PRAYER) > 0`, and `client.getRealSkillLevel(Skill.PRAYER) >= targetRs2Prayer.getLevel()`.
- Deduplicate `onProjectileMoved` with [`HelperProjectileTracker`](file:///c:/DEV/Microbot/runelite-client/src/main/java/net/runelite/client/plugins/microbot/helpercommon/HelperProjectileTracker.java) (`IdentityHashMap`-backed): call `projectileTracker.markHandledIfNew(projectile)` (which ignores/removes `remainingCycles <= 0`), call `projectileTracker.clear()` on `reset()` / `GameState.LOADING`, and call `projectileTracker.pruneExpired()` in `onGameTick()`.
- Provide clear config toggles:
  - `autoSwitchPrayers()` (overhead protection)
  - `autoOffensivePrayer()` (e.g., `Rs2Prayer.getBestRangePrayer()`)
  - `autoDisablePrayersOnKill()` (`prayerDebouncer.disableActivePrayers(client, tick)` when boss dies/despawns to stop prayer drain while looting)

```java
// Extract pure static decision helper for unit testing:
if (!HelperPrayerDebouncer.isPlayerAlive(client) || client.getBoostedSkillLevel(Skill.PRAYER) <= 0) {
    return;
}
Prayer targetOverhead = resolveAutoOverheadPrayer(...);
Rs2PrayerEnum targetRs2Prayer = toRs2PrayerEnum(targetOverhead);
if (targetRs2Prayer != null
        && client.getRealSkillLevel(Skill.PRAYER) >= targetRs2Prayer.getLevel()) {
    boolean active = HelperPrayerDebouncer.isPrayerActive(client, targetOverhead, targetRs2Prayer);
    int tick = HelperPrayerDebouncer.resolveTick(client, totalTicks);
    prayerDebouncer.tryToggle(targetRs2Prayer, true, active, tick);
}
```

### Pray-Off / Prayer-Punishing Phase Pattern

Some boss phases punish active prayers with heavy damage or healing (e.g., Wyrd screech / blood pools, Venator roar, Drakan Phase 3 lightning/blood pools):
- **Immediate Shutoff on Trigger**: Call `prayerDebouncer.disableActivePrayers(client, tick)` (or `disableActiveOverheadPrayers(client, tick)` when offensive prayers remain allowed) immediately inside the `onAnimationChanged`, `onGraphicChanged`, `onGameObjectSpawned`, or `onSoundEffectPlayed` handler—do not wait for the next `GameTick`.
- **Suppress Until Live Hazards Clear**: Never release pray-off suppression on a fixed tick timer alone. Keep `isPrayOffPhaseActive()` true as long as any punishing floor `GameObject`, hazard `NPC`, or active spotanim remains in the scene, so prayers stay off for the entire hazard window and re-enable on the first safe tick afterward.

---

## Pattern 2: Client-Thread-Safe Arceuus Thrall Summoning

Used in [`MuspahPlugin`](file:///c:/DEV/Microbot/runelite-client/src/main/java/net/runelite/client/plugins/microbot/muspah/MuspahPlugin.java#L653-L864):

1. Check varbits & gear:
   - `client.getVarbitValue(VarbitID.ARCEUUS_RESURRECTION_ACTIVE) == 0`
   - `client.getVarbitValue(VarbitID.ARCEUUS_RESURRECTION_COOLDOWN) == 0`
   - `client.getVarbitValue(VarbitID.SPELLBOOK) == Rs2Spellbook.ARCEUUS.getValue()`
   - `Rs2Inventory.hasItem(ItemID.BOOK_OF_THE_DEAD) || Rs2Equipment.isWearing(ItemID.BOOK_OF_THE_DEAD)`
   - Enforce a 3-tick recast debounce (`THRALL_RECAST_DEBOUNCE_TICKS = 3`) and skip untargetable boss phases (e.g., `MuspahForm.TELEPORTING`).
2. Resolve the highest unlocked tier (`GREATER` -> `SUPERIOR` -> `LESSER`) checking boosted Magic level, Prayer cost (`6` / `4` / `2`), and `Rs2Magic::hasRequiredRunes`.
3. Cast via `HelperClientInvoker.invokeSpellWidget(client, componentId, targetThrall.getName())` (or `Microbot.doInvokeQuick` with `MenuAction.CC_OP` — no tab switch, no cursor hijack):

```java
int componentId = thrallToComponentId(targetThrall); // e.g., InterfaceID.MagicSpellbook.RESURRECT_GREATER_SKELETON
Rectangle bounds = Rs2UiHelper.getDefaultRectangle();
Widget spellWidget = client.getWidget(componentId);
if (spellWidget != null && spellWidget.getBounds() != null
        && spellWidget.getBounds().width > 0 && spellWidget.getBounds().height > 0) {
    bounds = spellWidget.getBounds();
}

Microbot.doInvokeQuick(
        new NewMenuEntry()
                .option("Cast")
                .target("<col=00ff00>" + targetThrall.getName() + "</col>")
                .identifier(1)
                .opcode(MenuAction.CC_OP.getId())
                .param0(-1)
                .param1(componentId)
                .itemId(-1),
        bounds
);
```

---

## Pattern 3: Anti-PK Detection & Auto Royal Seed Pod (`<= 30` Wildy)

Used in `SpindelPlugin` and [`WildySlayerPlugin`](file:///c:/DEV/Microbot/runelite-client/src/main/java/net/runelite/client/plugins/microbot/wildyslayer/WildySlayerPlugin.java#L157-L540):

1. Subscribe to **both** `@Subscribe onPlayerSpawned(PlayerSpawned)` (same-tick reaction) and `@Subscribe onGameTick(GameTick)`.
2. Check Wilderness status & level (`InterfaceID.PvpIcons.WILDERNESSLEVEL` text with `Rs2Pvp.getWildernessLevelFrom(worldPoint)` fallback) and ensure `!isTeleblocked()` (`client.getVarbitValue(VarbitID.TELEBLOCK_CYCLES) == 0`).
3. Evaluate threat players via combat bracket math (accounting for `localWildernessLevel`, `otherWildernessLevel`, PvP worlds `+15`, and `ignoreFriendsAndClan`).
4. Locate `ItemID.MM2_ROYAL_SEED_POD` in `InventoryID.INV` and invoke `"Commune"` directly on `InterfaceID.Inventory.ITEMS` with a 3-tick cooldown via `HelperClientInvoker.invokeInventoryAction(client, podSlot, ItemID.MM2_ROYAL_SEED_POD, "Commune", "<col=ff9040>Royal seed pod</col>", 2)` (or `Microbot.doInvokeQuick`):

```java
int identifier = 2; // Standard CC_OP identifier for iop1 ("Commune") on InterfaceID.Inventory.ITEMS
Widget invWidget = client.getWidget(InterfaceID.Inventory.ITEMS);
// Optionally scan podWidget.getActions() for "Commune" -> identifier = idx + 1;

Microbot.doInvokeQuick(
        new NewMenuEntry()
                .option("Commune")
                .target("<col=ff9040>Royal seed pod</col>")
                .identifier(identifier)
                .opcode(MenuAction.CC_OP.getId())
                .param0(podSlot)
                .param1(InterfaceID.Inventory.ITEMS)
                .itemId(ItemID.MM2_ROYAL_SEED_POD),
        bounds
);
```

---

## Pattern 4: Left-Click Menu Entry Swapping (`onPostMenuSort`)

Used in [`BarbarianFishingPlugin`](file:///c:/DEV/Microbot/runelite-client/src/main/java/net/runelite/client/plugins/microbot/barbarianfishing/BarbarianFishingPlugin.java#L452-L515):

- Register `@Subscribe(priority = -1)` on `PostMenuSort` so it runs **after** RuneLite's `MenuEntrySwapperPlugin` (priority `0`).
- Always guard against open right-click menus and active spell/item selection (`client.isMenuOpen() || client.isWidgetSelected()`).
- Verify the entry belongs to `InterfaceID.INVENTORY` via `WidgetUtil.componentToInterface(widget.getId()) == InterfaceID.INVENTORY`.
- Swap the matching entry with `menuEntries[menuEntries.length - 1]`, upgrade `MenuAction.CC_OP_LOW_PRIORITY` to `MenuAction.CC_OP` (otherwise low-priority ops like `Drop` do not become left-click), and call `root.setMenuEntries(entries)`.

```java
@Subscribe(priority = -1)
public void onPostMenuSort(PostMenuSort event) {
    if (!config.leftClickDropFish() || client.isMenuOpen() || client.isWidgetSelected()) {
        return;
    }
    swapDropToTopIfTarget(client.getMenu());
}
```

---

## Pattern 5: Weapon-Aware Auto Offensive Prayer

Used in [`WgsPlugin`](file:///c:/DEV/Microbot/runelite-client/src/main/java/net/runelite/client/plugins/microbot/wgs/WgsPlugin.java#L1510-L1524) and [`TormentedDemonPlugin`](file:///c:/DEV/Microbot/runelite-client/src/main/java/net/runelite/client/plugins/microbot/tormenteddemons/TormentedDemonPlugin.java):

- Resolve the player's current attack style from equipped weapon (or manual config override: `AUTO`, `MELEE`, `RANGED`, `MAGIC`).
- Map style to the best unlocked offensive prayer via Microbot's non-blocking helpers:
  - `MELEE` -> `Rs2Prayer.getBestMeleePrayer()` (Piety -> Chivalry -> Ultimate Strength)
  - `RANGED` -> `Rs2Prayer.getBestRangePrayer()` (Rigour -> Eagle Eye)
  - `MAGIC` -> `Rs2Prayer.getBestMagePrayer()` (Augury -> Mystic Might)
- Route offensive prayer toggles through `HelperPrayerDebouncer` only while in active combat, guarding `HelperPrayerDebouncer.isPlayerAlive(client)`, `client.getBoostedSkillLevel(Skill.PRAYER) > 0`, and `client.getRealSkillLevel(Skill.PRAYER) >= targetRs2Prayer.getLevel()`:

```java
if (HelperPrayerDebouncer.isPlayerAlive(client)
        && client.getBoostedSkillLevel(Skill.PRAYER) > 0
        && targetOffensive != null
        && client.getRealSkillLevel(Skill.PRAYER) >= targetOffensive.getLevel()) {
    boolean active = HelperPrayerDebouncer.isPrayerActive(client, targetOffensive);
    int tick = HelperPrayerDebouncer.resolveTick(client, totalTicks);
    prayerDebouncer.tryToggle(targetOffensive, true, active, tick);
}
```

---

## Pattern 6: Shift-Click / Emergency "Walk Here" NPC Menu Swap

Used in [`TormentedDemonPlugin`](file:///c:/DEV/Microbot/runelite-client/src/main/java/net/runelite/client/plugins/microbot/tormenteddemons/TormentedDemonPlugin.java#L787-L830) to prevent misclicking shifting NPC clickboxes during ground hazards:

- Subscribe `@Subscribe(priority = -1) onPostMenuSort(PostMenuSort event)`.
- Guard `!client.isMenuOpen() && !client.isWidgetSelected()`.
- Gate on `client.isKeyPressed(KeyCode.KC_SHIFT)` (or `client.isKeyPressed(KeyCode.KC_CONTROL)` when a floor hazard like a fire bomb is active).
- Inspect `entries = root.getMenuEntries()`; if `entries[entries.length - 1]` targets the boss NPC and is not `MenuAction.WALK`, search downward for `entry.getType() == MenuAction.WALK` and swap/move it to `entries[entries.length - 1]`.

---

## Pattern 7: Instanced Arena Geometry & Pure Safe-Tile Solvers

Used in [`VardorvisArenaSolver`](file:///c:/DEV/Microbot/runelite-client/src/main/java/net/runelite/client/plugins/microbot/vardorvis/VardorvisArenaSolver.java):

- Put all arena bounds, pillar coordinates, hazard lane projection, and safe-tile scoring into a pure, stateless `<Feature>ArenaSolver` class operating strictly in canonical **template `WorldPoint` coordinates**.
- Pass immutable snapshots (e.g. `AxeSnapshot`, spike tile sets, boss SW tile) so the solver is 100% unit-testable without mocking `Client`.
- At runtime on the client thread, convert live instance positions to template coordinates with `WorldPoint.fromLocalInstance(client, localPoint)`, and convert returned safe/danger template tiles back to live scene tiles with `WorldPoint.toLocalInstance(client.getTopLevelWorldView(), templatePoint)` before rendering polygons.

---

## Pattern 8: Unified `WidgetOverlay` Highlighting (Prayer Tab, Spellbook, Boss QTE)

Used in `WgsWidgetOverlay`, `TormentedDemonWidgetOverlay`, and [`VardorvisWidgetOverlay`](file:///c:/DEV/Microbot/runelite-client/src/main/java/net/runelite/client/plugins/microbot/vardorvis/overlays/VardorvisWidgetOverlay.java):

- Use a single `OverlayLayer.ABOVE_WIDGETS` overlay class in `overlays/<Feature>WidgetOverlay.java` and delegate drawing to `HelperOverlayUtils.renderWidgetPolygon(...)`.
- **Prayer Tab Marker**: Check `client.getVarcIntValue(171) == 5`, resolve `HelperOverlayUtils.prayerToComponentId(requiredPrayer)`, and outline red/flashing when inactive or green when active.
- **Spellbook Highlight**: Check `client.getVarcIntValue(171) == 6` and highlight `InterfaceID.MagicSpellbook.*` widgets (e.g., elemental opposite spells or Telegrab/Alch).
- **Inventory Gear Switch Highlight**: Scan `InterfaceID.Inventory.ITEMS` children (never deprecated `ComponentID.INVENTORY_CONTAINER`) when boss overheads demand a weapon switch.
- **Boss QTE Popups**: For interactive QTE overlays (e.g. `InterfaceID.VardorvisQte.QTE_MODEL_1..6`), verify `!widget.isHidden()`, non-empty `getBounds()`, and exclude completed/dying animations (e.g. `spore.getAnimationId() != AnimationID.UI_VARDORVIS_QTE_SPORT_DEATH01`).

---

## Pattern 9: Client-Thread-Safe Auto Gear Switching (`MenuAction.CC_OP`)

Reuse [`HelperGearSwitcher`](file:///c:/DEV/Microbot/runelite-client/src/main/java/net/runelite/client/plugins/microbot/helpercommon/HelperGearSwitcher.java) (and [`HelperMicroAssistDispatcher`](file:///c:/DEV/Microbot/runelite-client/src/main/java/net/runelite/client/plugins/microbot/helpercommon/HelperMicroAssistDispatcher.java) when staggered/scattered humanized clicks are enabled); also seen in [`TormentedDemonPlugin`](file:///c:/DEV/Microbot/runelite-client/src/main/java/net/runelite/client/plugins/microbot/tormenteddemons/TormentedDemonPlugin.java), [`DoomPlugin`](file:///c:/DEV/Microbot/runelite-client/src/main/java/net/runelite/client/plugins/microbot/doom/DoomPlugin.java), [`ToaPlugin`](file:///c:/DEV/Microbot/runelite-client/src/main/java/net/runelite/client/plugins/microbot/toa/ToaPlugin.java), and [`CoxPlugin`](file:///c:/DEV/Microbot/runelite-client/src/main/java/net/runelite/client/plugins/microbot/cox/CoxPlugin.java):

- **NEVER** call `Rs2Inventory.wear(...)`, `Rs2Inventory.wield(...)`, or `Rs2Inventory.interact(...)` on the client thread — they switch tabs and call `sleepUntil(...)`.
- Dispatch directly via `Microbot.doInvokeQuick(...)` (or `HelperMicroAssistDispatcher.scheduleGearSwitch(...)`) with `MenuAction.CC_OP` on `InterfaceID.Inventory.ITEMS` (`param0 = slot`, `param1 = InterfaceID.Inventory.ITEMS`, `itemId = item.getItemId()`).
- Derive the equip verb (`"Wear"`, `"Wield"`, `"Equip"`) and `identifier` dynamically via `HelperGearSwitcher.resolveEquipOptionAndIdentifier(...)` (`widgetActions` -> `idx + 1`, `ItemComposition.getInventoryActions()` -> `idx + 2`) rather than hardcoding `"Wear"` or `"Wield"`.
- Sort offhand items (defenders/shields/wards) **after** main-hand weapons so 1H + offhand switches cleanly out of 2H weapons, omit offhands when a 2H weapon is selected, and block 2H equips (clearing queued offhands and warning on HUD) when `wearingWeapon && wearingOffhand && emptyInventorySlots == 0`.
- Debounce same-style retries (`>= 2` ticks and `>= 1000ms`) while allowing immediate dispatches when the boss switches to a different style, and defer switching when holding an active Punish or Special Attack weapon during Shield-Down / 100% accuracy windows.
- **Equip-Cancels-Interaction Sub-Target Role Lock (Prevents Weapon Thrashing)**: In OSRS, equipping a weapon cancels the player's current combat interaction, causing `onInteractingChanged` to fire with a `null` target. If a sub-target switch (such as switching to Slayer's staff for Doom Magic larvae) relies only on `localPlayer.getInteracting()`, the plugin immediately snaps back to the primary weapon before the player can attack the add. Lock the role via `gearSwitcher.lockRole(roleKey, currentTick, minHoldTicks)` (`minHoldTicks >= 2`), ignore `null` interaction drops and auto-retaliate ticks while matching sub-targets remain alive, and release the lock only when all sub-targets die, a higher-priority mechanic interrupts (e.g., Melee Punish), or the player explicitly clicks Attack on another target or equips their main weapon.
- **Dynamic Worn-Armor Snapshot Fallback**: When a player's worn base armor stays shared across styles (e.g., melee and ranged) or uploaded gear screenshots have ambiguous armor slots, call `HelperGearSwitcher.captureBaseArmour(eligibleStyleWorn, wornSnapshot, excludedSwitchEntries)` only when no switch-exclusive armor is worn, then merge it with `HelperGearSwitcher.withBaseArmour(...)` when returning from the switch style.
- **Manual Weapon Style-Color Highlights**: When Auto Gear Switching is disabled, call `HelperGearSwitcher.buildManualWeaponStyleMap(...)` on the client thread to classify inventory weapons into `RANGED` (green), `MAGIC` (blue), `MELEE` (dark red), and `MELEE_SPEC` (light red) and render outlines in `WidgetOverlay` so the player can click switches quickly by color.

---

## Pattern 10: Hover-Gated Semi-Auto Skilling & Humanized Click Profiles

Used in [`ArdyKnightPlugin`](file:///c:/DEV/Microbot/runelite-client/src/main/java/net/runelite/client/plugins/microbot/ardyknight/ArdyKnightPlugin.java), [`ArdyKnightHumanizer`](file:///c:/DEV/Microbot/runelite-client/src/main/java/net/runelite/client/plugins/microbot/ardyknight/ArdyKnightHumanizer.java), and [`ArdyKnightDecisionEngine`](file:///c:/DEV/Microbot/runelite-client/src/main/java/net/runelite/client/plugins/microbot/ardyknight/ArdyKnightDecisionEngine.java) when the user explicitly asks for hover-activated mass clicking and maintenance assists:

- **Real Mouse Hover Tracking**: Never read `client.getMouseCanvasPosition()` for hover gating, because synthetic clicks overwrite the client's tracked mouse coordinates. Attach AWT `MouseListener` / `MouseMotionListener` / `FocusListener` directly on `client.getCanvas()`, ignore any event where `BotEventGuard.isSynthetic()` is true, and convert coordinates via `StretchMapper.toCanvas(event.getX(), event.getY())`.
- **Strict Pause Gates**: Immediately halt mass clicking and call `humanizedInput.cancelPending(false)` when the real cursor leaves the target's clickbox/bounds, leaves the canvas, loses window focus, or when a blocking UI (Bank, Grand Exchange, Chatbox dialog, right-click menu, or spell/item target cursor) is open.
- **Stun & Humanized Maintenance Separation**: Detect stun via `localPlayer.hasSpotAnim(SpotanimID.STUNNED_THIEVING)` (`245`). Allow optional 0–3 stun overshoot clicks and post-stun recovery latency, and execute configured maintenance actions (opening coin pouches, eating food, equipping a Dodgy necklace, or recasting Shadow Veil) off the client thread via [`HelperHumanizedInput`](file:///c:/DEV/Microbot/runelite-client/src/main/java/net/runelite/client/plugins/microbot/helpercommon/HelperHumanizedInput.java) with F-key/stone tab switching, `NaturalMouse` return onto the target hull, notice latency, fuzzy thresholds, and `HelperHumanizationProfile.OFF` fallback (see [`humanized-automation.md`](file:///c:/DEV/Microbot/.agents/skills/create-helper-plugin/references/humanized-automation.md)).
- **Humanized Click Timing & Scatter**: Avoid fixed uniform timers and identical-pixel loops. Route inter-click delays and intra-hull micro-drift through [`HelperHumanizer`](file:///c:/DEV/Microbot/runelite-client/src/main/java/net/runelite/client/plugins/microbot/helpercommon/HelperHumanizer.java) (`sampleLogNormalAroundTargetMs`, reflective rhythm drift, lapses/hand-rest micro-pauses, session fatigue with rest recovery, and `sampleMicroDriftPointInShape`). Skip camera nudges and off-canvas drift so stationary hover targeting is never broken.

---

## Pattern 11: Client-Thread-Safe Special Attack Orb Activation (`MenuAction.CC_OP`)

Used in [`DoomPlugin`](file:///c:/DEV/Microbot/runelite-client/src/main/java/net/runelite/client/plugins/microbot/doom/DoomPlugin.java) and [`HelperMicroAssistDispatcher`](file:///c:/DEV/Microbot/runelite-client/src/main/java/net/runelite/client/plugins/microbot/helpercommon/HelperMicroAssistDispatcher.java) for automatic spec activation when equipping spec weapons (e.g., Crystal halberd, Dragon claws, Dragon dagger):

- **Exact Varp Checks**: Read special attack energy from `client.getVarpValue(VarPlayerID.SA_ENERGY)` on OSRS's `0..1000` scale (`250` = 25%, `300` = 30%, `500` = 50%), and check that special attack is currently off via `client.getVarpValue(VarPlayerID.SA_ATTACK) == 0`. Never toggle if `SA_ENERGY` is below the equipped spec weapon's exact cost.
- **Dynamic Spec Orb Widget Resolution**: Resolve the active orb widget via `HelperMicroAssistDispatcher.resolveSpecOrbComponentId(client)`, which checks visible non-empty actions on `InterfaceID.Orbs.SPECBUTTON`, then `InterfaceID.OrbsNomap.SPECBUTTON`, falling back to `InterfaceID.Orbs.SPECENERGY_BACKING`.
- **Same-Tick + Debounced Activation**: Trigger the check on both `onItemContainerChanged` (`InventoryID.WORN`) for same-tick activation when equipping the spec weapon and `onGameTick`, guarded by a 2-tick debounce so the orb is never double-toggled.
- **Dispatch via `CC_OP`**: Use `HelperMicroAssistDispatcher.scheduleSpecOrbClick(...)` (with a client-thread recheck supplier) or invoke `MenuAction.CC_OP` directly with `option = "Use"`, `target = "<col=00ff00>Special Attack</col>"`, `identifier = 1`, `param0 = -1`, `param1 = specOrbId`, `itemId = -1`.

---

## Pattern 12: Client-Thread-Safe Auto-Consumables (`HelperConsumableManager`)

Reuse [`HelperConsumableManager`](file:///c:/DEV/Microbot/runelite-client/src/main/java/net/runelite/client/plugins/microbot/helpercommon/HelperConsumableManager.java) instead of duplicating food/brew/restore/prayer/anti-venom/stamina planners across combat plugins:

- **Tick Cooldowns & Combo-Eat**: Enforce OSRS tick windows (`HARD_FOOD_COOLDOWN_TICKS = 3`, `KARAMBWAN_COOLDOWN_TICKS = 2`, `POTION_COOLDOWN_TICKS = 3`). At or below `comboEatAtHp`, plan up to 1 Hard Food + 1 Saradomin Brew + 1 Karambwan in a single tick; at normal `eatAtHp`, respect `preferBrewsFirst` vs solid-food-first.
- **Hazardous Food Exclusion**: Always filter noted items and `HAZARDOUS_EAT_ITEM_IDS` (Dwarven rock cakes, Locator orb, Cave nightshade, Poorly cooked karambwan), even if configured as a preferred item.
- **Brew-to-Restore Pairing**: Track `brewSipsSinceRestore` and trigger lowest-dose `STAT_RESTORE` (Super restore / Sanfew) when sip count reaches `brewSipsPerRestore`, when `maxCombatStatDrain >= statDrainRestoreThreshold` after brewing, or when prayer runs low after brewing.
- **Lowest-Dose Priority & Safety Gates**: Drink lowest-dose potions first (`1 -> 2 -> 3 -> 4`), suppress Anti-Venom (`VarPlayerID.POISON > 0`) while HP is at or below critical `comboEatAtHp` so healing takes the potion slot, and pass raid-specific priority arrays (`extraHealPotionIds`, `extraStatRestoreIds`, `extraPrayerRestoreIds`, `extraPoisonCureIds`) for raids like ToA or CoX.
- **Dispatch**: Route synchronous ticks through `HelperConsumableManager.tryConsumeTick(client, clientInvoker, input)`, or feed `planTickActions(input)` into `HelperMicroAssistDispatcher.scheduleInventoryAction(...)` / `invokeImmediateScatteredInventoryAction(...)` for humanized click scatter.
