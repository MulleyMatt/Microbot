# Client-Thread-Safe Micro-Assists & Menu Swaps

Helper plugins keep movement, positioning, target selection, eating, and banking in the player's hands while offering **opt-in, configurable micro-assist toggles** (auto-prayers, auto-thralls, anti-PK emergency seed pod, and left-click menu swaps).

---

## Why Standard `Rs2Inventory.interact` & `Rs2Magic.cast` Fail on the Client Thread

Helper plugins react instantaneously inside `@Subscribe onGameTick`, `onPlayerSpawned`, or `onAnimationChanged` callbacks—all of which execute on RuneLite's **Client Thread**.

- **NEVER** call `Rs2Inventory.interact(...)` or `Rs2Magic.cast(...)` on the client thread: they call `Rs2Tab.switchTo(...)` which invokes `Global.sleepUntil(...)`, causing client-thread blocking errors or freezing the client.
- **Instead**, either invoke the target widget directly via `Microbot.doInvoke(new NewMenuEntry()..., bounds)` with `MenuAction.CC_OP` (which works regardless of which side-panel tab is currently open), or call the non-blocking single-argument `Rs2Prayer.toggle(Rs2PrayerEnum)`.

---

## Pattern 1: Client-Thread-Safe Auto-Prayer Switching

Used in [`BloodMoonRisesPlugin`](file:///c:/DEV/Microbot/runelite-client/src/main/java/net/runelite/client/plugins/microbot/bloodmoonrises/BloodMoonRisesPlugin.java#L3019-L3041), [`TormentedDemonPlugin`](file:///c:/DEV/Microbot/runelite-client/src/main/java/net/runelite/client/plugins/microbot/tormenteddemons/TormentedDemonPlugin.java), [`SpindelPlugin`](file:///c:/DEV/Microbot/runelite-client/src/main/java/net/runelite/client/plugins/microbot/spindel/SpindelPlugin.java), and [`WgsPlugin`](file:///c:/DEV/Microbot/runelite-client/src/main/java/net/runelite/client/plugins/microbot/wgs/WgsPlugin.java):

- **NEVER** call raw `Rs2Prayer.toggle(...)` directly from `onProjectileMoved`, `onAnimationChanged`, or `onGameTick` without debouncing. `ProjectileMoved` fires every client cycle while an actor-targeted projectile is in flight, and `Rs2Prayer.toggle` is an asynchronous blind toggle that cancels itself out and hijacks `Microbot.targetMenu` if queued multiple times before the next server tick.
- Always route prayer toggles (and post-kill `disableActivePrayers`) through [`HelperPrayerDebouncer`](file:///c:/DEV/Microbot/runelite-client/src/main/java/net/runelite/client/plugins/microbot/helpercommon/HelperPrayerDebouncer.java), which enforces per-prayer tick + 650ms cooldowns (`DEFAULT_SAME_PRAYER_COOLDOWN_MS = 650L`) while allowing immediate switches to a *different* prayer or direction (`on` vs `off`).
- Always guard with `HelperPrayerDebouncer.isPlayerAlive(client)` (local player non-null, `!isDead()`, and `Skill.HITPOINTS > 0`), `client.getBoostedSkillLevel(Skill.PRAYER) > 0`, and `client.getRealSkillLevel(Skill.PRAYER) >= targetRs2Prayer.getLevel()`.
- Deduplicate `onProjectileMoved` with an `IdentityHashMap`-backed `handledProjectiles` set: remove/ignore projectiles with `getRemainingCycles() <= 0`, return early if `!handledProjectiles.add(projectile)`, clear on `reset()` / `GameState.LOADING`, and prune `p == null || p.getRemainingCycles() <= 0` in `onGameTick()`.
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
3. Cast via `Microbot.doInvoke` with `MenuAction.CC_OP` (no tab switch):

```java
int componentId = thrallToComponentId(targetThrall); // e.g., InterfaceID.MagicSpellbook.RESURRECT_GREATER_SKELETON
Rectangle bounds = Rs2UiHelper.getDefaultRectangle();
Widget spellWidget = client.getWidget(componentId);
if (spellWidget != null && spellWidget.getBounds() != null
        && spellWidget.getBounds().width > 0 && spellWidget.getBounds().height > 0) {
    bounds = spellWidget.getBounds();
}

Microbot.doInvoke(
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
4. Locate `ItemID.MM2_ROYAL_SEED_POD` in `InventoryID.INVENTORY` and invoke `"Commune"` directly on `InterfaceID.Inventory.ITEMS` with a 3-tick cooldown:

```java
int identifier = 2; // Standard CC_OP identifier for iop1 ("Commune") on InterfaceID.Inventory.ITEMS
Widget invWidget = client.getWidget(InterfaceID.Inventory.ITEMS);
// Optionally scan podWidget.getActions() for "Commune" -> identifier = idx + 1;

Microbot.doInvoke(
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
- Toggle using single-argument `Rs2Prayer.toggle(targetRs2Prayer)` only while in active combat, guarding `client.getBoostedSkillLevel(Skill.PRAYER) > 0`, `client.getRealSkillLevel(Skill.PRAYER) >= target.getLevel()`, and `!client.isPrayerActive(prayer)`.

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

Used in [`TormentedDemonPlugin`](file:///c:/DEV/Microbot/runelite-client/src/main/java/net/runelite/client/plugins/microbot/tormenteddemons/TormentedDemonPlugin.java) and [`TormentedDemonGearSwitcher`](file:///c:/DEV/Microbot/runelite-client/src/main/java/net/runelite/client/plugins/microbot/tormenteddemons/TormentedDemonGearSwitcher.java):

- **NEVER** call `Rs2Inventory.wear(...)`, `Rs2Inventory.wield(...)`, or `Rs2Inventory.interact(...)` on the client thread — they switch tabs and call `sleepUntil(...)`.
- Dispatch directly via `Microbot.doInvokeQuick(...)` with `MenuAction.CC_OP` on `InterfaceID.Inventory.ITEMS` (`param0 = slot`, `param1 = InterfaceID.Inventory.ITEMS`, `itemId = item.getItemId()`).
- Derive the equip verb (`"Wear"`, `"Wield"`, `"Equip"`) and `identifier` dynamically from `widgetActions` (`idx + 1`) or `ItemComposition.getInventoryActions()` (`idx + 2`) rather than hardcoding `"Wear"` or `"Wield"`.
- Sort offhand items (defenders/shields/wards) **after** main-hand weapons so 1H + offhand switches cleanly out of 2H weapons, and block 2H equips with a HUD warning when `wearingWeapon && wearingOffhand && emptyInventorySlots == 0`.
- Debounce same-style retries (`>= 2` ticks and `>= 1000ms`) while allowing immediate dispatches when the boss switches to a different style, and defer switching when holding an active Punish or Special Attack weapon during Shield-Down / 100% accuracy windows.
