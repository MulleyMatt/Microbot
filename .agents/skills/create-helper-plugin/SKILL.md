---
name: create-helper-plugin
description: >-
  Guides the creation of interactive helper and overlay plugins in Microbot (for PvM, skilling, supply prep, Grand Exchange quick-filters, Bank filtering, and optional client-thread-safe micro-assists like debounced auto-prayer, auto gear switching, auto-thrall, anti-PK seed pod, left-click menu swaps, and explicitly requested hover-gated skilling assists) where the player retains manual control over movement, combat, and core actions. Use whenever asked to create a helper, guide, or overlay plugin.
---

# Create Helper Plugin Skill (Interactive Guide & Micro-Assists)

This skill provides the architectural framework, design patterns, and code templates for creating **interactive helper plugins** in Microbot.

These plugins eliminate cognitive load—guiding the player on what supplies to withdraw, what to buy at the GE, what teleports to take, and where to click on screen—while keeping movement, positioning, target selection, eating, and banking in the player's hands, optionally paired with **opt-in, client-thread-safe micro-assists** when requested.

---

## 1. Non-Negotiable Core Rules

1. **Manual Core Control + Opt-In Micro-Assists**:
   - **NEVER** build unrequested full-script botting loops: no `Rs2Walker.walkTo(...)`, no automated `Rs2GameObject.interact(...)` / `Rs2Npc.interact(...)` loops, and no automated GE offers (`Rs2GrandExchange.buyItem(...)`).
   - **Opt-In Micro-Assist Toggles (Allowed when requested)**: Plugins may include configurable toggles for **Auto-Switch Prayers** (always routed through `HelperPrayerDebouncer` — never call raw `Rs2Prayer.toggle(...)` directly without debouncing), **Auto Gear Switching** (`MenuAction.CC_OP` via `Microbot.doInvokeQuick(...)`), **Auto-Cast Thralls** (`MenuAction.CC_OP` via `Microbot.doInvokeQuick(...)`), **Anti-PK Auto Royal Seed Pod** (`MenuAction.CC_OP` on `InterfaceID.Inventory.ITEMS` via `Microbot.doInvokeQuick(...)`), **Left-Click Menu Entry Swaps** (`@Subscribe(priority = -1) onPostMenuSort`), and explicitly user-requested **Hover-Gated Semi-Auto Skilling** assists (strictly gated on real mouse hover over the target and immediately halting on mouse-leave or focus-loss).
   - **NEVER** call `Rs2Inventory.interact(...)`, `Rs2Inventory.wear(...)`, `Rs2Inventory.wield(...)`, or `Rs2Magic.cast(...)` on the client thread — they switch tabs and call `sleepUntil(...)`, freezing or throwing on the client thread. Use direct `MenuAction.CC_OP` via `Microbot.doInvokeQuick(...)` instead (`Microbot.doInvoke(...)` triggers `VirtualMouse` natural cursor travel and can steal mouse control; see [`micro-assists-and-menu-swaps.md`](file:///c:/DEV/Microbot/.agents/skills/create-helper-plugin/references/micro-assists-and-menu-swaps.md)).
   - **Humanized Full & Semi-Auto Automation**: Whenever **full fight automation** or **hover-gated semi-auto automation** is explicitly requested, route automated input dispatch, reaction pacing, session fatigue/attention curves, and click scatter off the client thread through `HelperHumanizationProfile`, `HelperHumanizer`, and `HelperHumanizedInput` (with `HelperHumanizationProfile.OFF` kept as an instant fallback) rather than raw instant `doInvokeQuick(...)` loops (see [`references/humanized-automation.md`](file:///c:/DEV/Microbot/.agents/skills/create-helper-plugin/references/humanized-automation.md)).
2. **Microbot Code Standards**:
   - Never instantiate caches or queryables directly — always use `Microbot.getRs2XxxCache().query()` or `.getStream()`.
   - Never block or sleep on the client thread.
   - Never use static sleeps — helper plugins rely purely on RuneLite event callbacks (`GameTick`, `ItemContainerChanged`, `ScriptCallbackEvent`, etc.).
   - Target Java 11 bytecode compatibility.
3. **Verification Before Deployment**:
   - Include unit tests verifying supply math, state logic, and item ID mappings.
   - Validate compilation via `./gradlew :client:compileJava` and run unit tests via `./gradlew :client:runUnitTests --tests <TestClass>`.
4. **Knowledge Maintenance**:
   - When new widget IDs, CS2 quirks, or entity patterns are discovered during development, document them in the appropriate modular file in `references/` (do NOT append large narratives to this root `SKILL.md`).

---

## 2. Standard Architecture & Shared `helpercommon`

Use the shared utilities in `net.runelite.client.plugins.microbot.helpercommon` (`HelperBankFilterBar`, `HelperGrandExchangeFilterBar`, `HelperButtonSlotAllocator`, `HelperRunePouchUtil`, `HelperOverlayUtils`, `HelperPrayerDebouncer`, `HelperProjectileTracker`, `HelperClientInvoker`, `HelperHumanizationProfile`, `HelperHumanizer`, `HelperHumanizedInput`) instead of duplicating Bank/GE/drawing/rune-pouch/prayer-debounce/projectile-dedup/CC_OP/humanization boilerplate in every new plugin.

### Boss & Multi-Overlay Plugin Layout (Recommended for PvM Helpers)
```
net.runelite.client.plugins.microbot.<feature>/
├── <Feature>Plugin.java                  # Lifecycle, RuneLite event subscriptions, state tracking, micro-assists
├── <Feature>Config.java                  # User settings (micro-assists, overlay toggles, supply prep, audio volume)
├── <Feature>Step.java / Variant / State  # Phase / boss variant / state snapshot classes
├── <Feature>ArenaSolver.java             # Pure template-coordinate geometry & safe-tile solver (unit-testable)
├── <Feature>Humanizer.java               # Optional domain humanization wrapper over HelperHumanizer (for full/semi-auto automation)
├── <Feature>SupplyCalculator.java        # Missing supplies across Inventory, Equipment, HelperRunePouchUtil, Bank
├── <Feature>GrandExchangeInterface.java  # Thin wrapper delegating to HelperGrandExchangeFilterBar
├── <Feature>BankInterface.java           # Thin wrapper delegating to HelperBankFilterBar
└── overlays/
    ├── <Feature>HudOverlay.java          # HUD status panel (OverlayPanel)
    ├── <Feature>SceneOverlay.java        # 3D clickboxes, true tiles, hazard lanes, outlines (ABOVE_SCENE)
    ├── <Feature>PrayerHelperOverlay.java # Floating ABOVE_CHATBOX_RIGHT prayer box with tick countdown
    ├── <Feature>WidgetOverlay.java       # Prayer tab marker, spellbook/inventory highlights, QTE widgets (ABOVE_WIDGETS)
    └── <Feature>FlashOverlay.java        # Sinusoidal pulsing screen alerts (ALWAYS_ON_TOP)
```

### Simple Skilling / Prep Helper Layout
For smaller skilling helpers without boss prayer boxes or arena solvers, place `<Feature>Overlay.java`, `<Feature>SceneOverlay.java`, `<Feature>InventoryOverlay.java`, and `<Feature>FlashOverlay.java` directly under `net.runelite.client.plugins.microbot.<feature>/`.

### Multi-Encounter Modularization Guideline
When a quest or multi-boss helper covers **3 or more distinct boss encounters** or the main `<Feature>Plugin.java` file exceeds **~1,500 lines**, split encounter-specific state, projectile/spotanim tracking, and safe-tile calculation into package-private per-encounter handler classes (e.g., `<Boss>Handler.java`) rather than packing every encounter into one monolith `<Feature>Plugin.java` file. Keep `<Feature>Plugin.java` as a thin RuneLite event router delegating to the active encounter handler.

---

## 3. Reusable Templates

Production-ready templates are located in `templates/`:

- [`PluginSkeletonTemplate.java`](file:///c:/DEV/Microbot/.agents/skills/create-helper-plugin/templates/PluginSkeletonTemplate.java): Safe main plugin skeleton with `"user"` tag, `clientThread.invokeLater` lifecycle deferral in `startUp()`/`shutDown()`, `HelperPrayerDebouncer` wiring, and client-thread equipment caching.
- [`GrandExchangeSearchFilterTemplate.java`](file:///c:/DEV/Microbot/.agents/skills/create-helper-plugin/templates/GrandExchangeSearchFilterTemplate.java): Thin wrapper over `HelperGrandExchangeFilterBar` (CS2-safe + dynamic non-overlapping button slot).
- [`BankFilterTemplate.java`](file:///c:/DEV/Microbot/.agents/skills/create-helper-plugin/templates/BankFilterTemplate.java): Thin wrapper over `HelperBankFilterBar` (native CS2 filtering, canonicalization, live refresh, dynamic button slot).
- [`SupplyCalculatorTemplate.java`](file:///c:/DEV/Microbot/.agents/skills/create-helper-plugin/templates/SupplyCalculatorTemplate.java): Missing item math across Inventory, Equipment, `HelperRunePouchUtil`, and `Rs2Bank.hasBankMirrorSnapshot()`.
- [`PrayerHelperOverlayTemplate.java`](file:///c:/DEV/Microbot/.agents/skills/create-helper-plugin/templates/PrayerHelperOverlayTemplate.java): Floating `ABOVE_CHATBOX_RIGHT` overhead prayer box with active tint and tick countdown.
- [`OverlayUtilsTemplate.java`](file:///c:/DEV/Microbot/.agents/skills/create-helper-plugin/templates/OverlayUtilsTemplate.java): Shared `HelperOverlayUtils` drawing primitives (`renderPolygon`, `renderTextLocation`, `renderWidgetPolygon`, prayer sprite/widget helpers).
- [`ScreenFlashOverlayTemplate.java`](file:///c:/DEV/Microbot/.agents/skills/create-helper-plugin/templates/ScreenFlashOverlayTemplate.java): Sinusoidal alpha pulsing full-screen alert paired with `Rs2SoundAlert`.
- [`OverlayPanelTemplate.java`](file:///c:/DEV/Microbot/.agents/skills/create-helper-plugin/templates/OverlayPanelTemplate.java): Clean HUD status panel.
- [`SceneOverlayTemplate.java`](file:///c:/DEV/Microbot/.agents/skills/create-helper-plugin/templates/SceneOverlayTemplate.java): 3D clickboxes and model outlines.
- [`InventoryOverlayTemplate.java`](file:///c:/DEV/Microbot/.agents/skills/create-helper-plugin/templates/InventoryOverlayTemplate.java): `ABOVE_WIDGETS` inventory (`InterfaceID.Inventory.ITEMS`) and Prayer tab highlighting.

---

## 4. Specialized Reference Guides

When implementing advanced features, consult the dedicated guides in `references/` instead of re-reading large source files:

- [Search Microbot Hub (Community Prior Art)](file:///c:/DEV/Microbot/.agents/skills/search-microbot-hub/SKILL.md): Remote GitHub tree lookup and raw file fetches against `chsami/Microbot-Hub` for OSRS IDs, timings, and event hooks (strictly reference-only — never copy full automation code).
- [API & Research Cheatsheet](file:///c:/DEV/Microbot/.agents/skills/create-helper-plugin/references/api-and-research-cheatsheet.md): Windows search commands (`git grep`, no `rg`), Microbot-Hub lookup, OSRS Wiki Parse API, and verified RuneLite/Microbot API gotchas (`Staticons2`, `Runes.getId()`, `hasBankMirrorSnapshot()`, `fromLocalInstance`).
- [Micro-Assists & Menu Swaps Guide](file:///c:/DEV/Microbot/.agents/skills/create-helper-plugin/references/micro-assists-and-menu-swaps.md): Client-thread-safe auto-prayer, offensive prayers, thralls, seed pod, left-click/Shift-click swaps, pure arena solvers, and unified `WidgetOverlay` patterns.
- [Humanized Full & Semi-Auto Automation Guide](file:///c:/DEV/Microbot/.agents/skills/create-helper-plugin/references/humanized-automation.md): Shared `HelperHumanizationProfile`, `HelperHumanizer`, and `HelperHumanizedInput` architecture with Vardorvis (full combat automation) and Ardy Knight (hover-gated semi-auto skilling) reference implementations.
- [Grand Exchange CS2 Search Guide](file:///c:/DEV/Microbot/.agents/skills/create-helper-plugin/references/grand-exchange-search.md): Script 750/752 lifecycle, pre-computation, CS2 reentrancy rules, and button slot registry.
- [Bank Filtering Guide](file:///c:/DEV/Microbot/.agents/skills/create-helper-plugin/references/bank-filtering.md): Scripts 276, 277, 279, `ScriptCallbackEvent` priority `-1`, live refresh, and button slot registry.
- [Alerts & Sound Guide](file:///c:/DEV/Microbot/.agents/skills/create-helper-plugin/references/alerts-and-sound.md): `Rs2SoundAlert` utility, sound debouncing, boss alert restraint, and sinusoidal screen pulse formulas.
- [State Machines & Step Tracking](file:///c:/DEV/Microbot/.agents/skills/create-helper-plugin/references/state-machines.md): Multi-signal transitions, animation flicker debouncing, optional consumables, and region checks vs cached widgets.
- [Game Entities & Domain Gotchas](file:///c:/DEV/Microbot/.agents/skills/create-helper-plugin/references/game-entities-and-gotchas.md): Verified object/NPC/item/animation/spotanim IDs (Redwoods, Farming, Muspah, MTA, Spindel, Barbarian Fishing, Wildy Slayer, WGS, Vardorvis, Leviathan, Duke Sucellus, Whisperer, Blood Moon Rises, Ardy Knight) and chat filtering.

---

## 5. Plugin Creation Workflow

0. **Sync Upstream `main` First**: Before planning or writing code for any new plugin or update, run the [`sync-upstream-main`](file:///c:/DEV/Microbot/.agents/skills/sync-upstream-main/SKILL.md) workflow locally (`git fetch upstream main`, update local `main`, merge into `boss-helper-plugin`). Do NOT run `git push` automatically unless the user explicitly asks to push.
1. **Archetype-Aware Mandatory Intake Checklist (`ask_question`)**: Before finalizing a plan, determine which archetype applies and check whether the user already answered all items for that path. Ask only what is missing via `ask_question`:
   - **Path A — Boss / PvM Helper**:
     - **Scope / Variants**: Standalone plugin vs combined multi-boss plugin; quest-only vs post-quest vs Awakened variants.
     - **Opt-In Micro-Assist & Automation Defaults**: Specific assist toggles wanted (Auto-Switch Overhead Prayers, Auto Offensive Prayer, Auto-Disable Prayers on Kill, Auto Gear Switching, Auto-Cast Thralls, Anti-PK Seed Pod, Left-Click / Shift-Click Menu Swaps). If full fight automation is requested, confirm `HelperHumanizationProfile` defaults and opt-in safe minor mistakes / ambient camera & hover life. Keep *"Overlay and alerts only (no micro-assists)"* as a single-select choice or separate question — **NEVER** mix it inside a multi-select checkbox list alongside micro-assist toggles.
     - **Supply Prep Filters**: Whether to include 1-click Bank and Grand Exchange filters.
     - **Planned Gear & Inventory**: Invite the user to share screenshots or list their planned gear switches and inventory whenever Bank/GE supply filters, auto gear switching, or inventory highlights are included.
   - **Path B — Hover-Gated Semi-Auto Skilling Helper**:
     - **Activation & Pause Gate**: Confirm hover-only mass clicking vs keeping maintenance assists active while near the target, plus immediate stop on mouse-leave, canvas focus-loss, or open bank/chatbox/modal UI.
     - **Stun & Maintenance Assists**: Behavior during stuns (pause clicking vs keep eating/equipping), plus which maintenance assists are wanted (Auto-Eat, Auto-Open Coin Pouches, Auto-Equip consumable jewelry like Dodgy necklaces, Auto-Cast utility spells like Shadow Veil).
     - **Humanized Click Cadence & Profile**: Confirm `HelperHumanizationProfile` defaults, opt-in safe minor mistakes / harmless tab glances, and ask for min/max click delay bounds or a recorded click-timing log so mean, standard deviation, and hesitation spikes match their natural cadence.
     - **Supply Prep Filters**: Whether to include 1-click Bank and Grand Exchange filters.
   - **Path C — Feature Update to Existing Plugin**:
     - **Target Set & Secondary Items**: Confirm exact switch items, including any secondary gear visible in user screenshots (e.g., cape, offhand/defender, ammo/assembler) and whether lists should stay config-editable.
     - **Companion Toggles**: Confirm matching companion assists (e.g., weapon/style-aware Auto Offensive Prayer alongside Auto Gear Switching).
     - **Safety & Deferral Windows**: Confirm special windows where switches or prayers should defer (e.g., Shield-Down / 100% accuracy punish windows or pray-off phases).
2. **Search Community Prior Art & Verify IDs**:
   - First run the [`search-microbot-hub`](file:///c:/DEV/Microbot/.agents/skills/search-microbot-hub/SKILL.md) skill (`search-hub.ps1`) to inspect existing community plugins in `chsami/Microbot-Hub` for encounter mechanics, projectile/animation/spotanim IDs, tick delays, region geometry, and proven `@Subscribe` hooks (also run this when adding a new mechanic or assist pattern to an existing helper plugin). **Guardrail**: Treat fetched community code as **reference-only** — **NEVER** copy full automation loops, `Rs2Walker`, automated NPC/object/GE/bank interactions, or static sleeps unless the user explicitly asks to add them.
   - Then follow [`references/api-and-research-cheatsheet.md`](file:///c:/DEV/Microbot/.agents/skills/create-helper-plugin/references/api-and-research-cheatsheet.md) — use the OSRS Wiki Parse API (`action=parse&prop=wikitext`) for encounter mechanics and verify every constant in `runelite-api/src/main/java/net/runelite/api/gameval/*.java` via `git grep`.
3. **Scaffold Components**: Reuse `net.runelite.client.plugins.microbot.helpercommon` (`HelperBankFilterBar`, `HelperGrandExchangeFilterBar`, `HelperRunePouchUtil`, `HelperOverlayUtils`, `HelperPrayerDebouncer`, `HelperProjectileTracker`, `HelperClientInvoker`, `HelperHumanizationProfile`, `HelperHumanizer`, `HelperHumanizedInput`) and templates from `templates/`, plus `references/micro-assists-and-menu-swaps.md` for client-thread-safe assists and `references/humanized-automation.md` whenever full or semi-auto automation is included.
4. **Audio & Registration**:
   - Always use `Rs2SoundAlert.triggerAlert()`. Never use `Toolkit.getDefaultToolkit().beep()`.
   - Always include `"user"` in `@PluginDescriptor(tags = {"user", ...})` so the plugin appears in **"My Plugins"**.
   - For passive background utility plugins that should stay locked on (like `CacheWarningFilterPlugin` and `AgentServerPlugin`), set `enabledByDefault = true, alwaysOn = true`.
5. **Unit Tests**: Add tests under `runelite-client/src/test/java/...` validating:
   - A **lifecycle smoke test** verifying `startUp()` and `shutDown()` defer all `bankInterface.init()/destroy()`, `geInterface.init()/destroy()`, and `client.clearHintArrow()` calls into `clientThread.invokeLater(...)` rather than running synchronously on the Swing EDT.
   - Supply math, state progression, arena geometry solvers, and pure micro-assist / menu-swap helpers.
   - When humanization is included, verify `HelperHumanizationProfile.OFF` parity, safety gates, and `HelperHumanizedInput` cancellation and `setSynchronousTestModeForTest(true)` dispatch seams.
6. **Compile, Test & Pre-Approved Local Deploy**:
   - Run `./gradlew :client:compileJava :client:compileTestJava :client:runUnitTests --tests ...`.
   - **Pre-Approved Local Deploy (`deploy.ps1`)**: Running `.agents/skills/deploy-microbot-jar/scripts/deploy.ps1` locally after compilation and unit tests pass is **explicitly pre-approved by the user** for **new plugins, feature updates, and bugfixes alike** (no extra confirmation prompt needed). First check `Get-Process -Name "RuneLite" -ErrorAction SilentlyContinue`:
     - If `RuneLite` is **not** running, run `powershell -ExecutionPolicy Bypass -File .agents/skills/deploy-microbot-jar/scripts/deploy.ps1` automatically and report the deployed `RuneLite.jar` size and modified timestamp in your final reply.
     - If `RuneLite` **is** running, do NOT force-kill it — skip `deploy.ps1` and ask the user to close RuneLite and run `/deploy-microbot-jar`.
   - **Git Push Still Requires Approval**: Do NOT run `git commit` or `git push` automatically; show `git status` / `git diff --stat` and the commit/push commands if the user wants to push.
7. **Update Skill References**: Before wrapping up, append newly verified NPC/Object/Item/Animation/Spotanim/Varbit/Interface IDs and encounter quirks to [`references/game-entities-and-gotchas.md`](file:///c:/DEV/Microbot/.agents/skills/create-helper-plugin/references/game-entities-and-gotchas.md), and record any new API pitfalls or button registry entries in `references/`.
