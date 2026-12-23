---
name: create-helper-plugin
description: >-
  Guides the creation of interactive helper and overlay plugins in Microbot (for PvM, raids, skilling, supply prep, visual HUD, navigation, economic/sidebar utilities, Grand Exchange quick-filters, Bank filtering, and optional client-thread-safe micro-assists like debounced auto-prayer, auto gear switching, auto-eat/prayer-restore, special attack orb activation, auto-thrall, anti-PK seed pod, left-click menu swaps, humanized micro-assist click scatter, and explicitly requested hover-gated skilling assists) where the player retains manual control over movement, combat, and core actions. Use whenever asked to create a helper, guide, or overlay plugin.
---

# Create Helper Plugin Skill (Interactive Guide & Micro-Assists)

This skill provides the architectural framework, design patterns, and code templates for creating **interactive helper plugins** in Microbot.

These plugins eliminate cognitive load—guiding the player on what supplies to withdraw, what to buy at the GE, what teleports to take, and where to click on screen—while keeping movement, positioning, target selection, eating, and banking in the player's hands, optionally paired with **opt-in, client-thread-safe micro-assists** when requested.

---

## 1. Non-Negotiable Core Rules

1. **Manual Core Control + Opt-In Micro-Assists**:
   - **NEVER** build unrequested full-script botting loops: no `Rs2Walker.walkTo(...)`, no automated `Rs2GameObject.interact(...)` / `Rs2Npc.interact(...)` loops, and no automated GE offers (`Rs2GrandExchange.buyItem(...)`).
   - **Opt-In Micro-Assist Toggles (Allowed when requested)**: Plugins may include configurable toggles for **Auto-Switch Prayers** (always routed through `HelperPrayerDebouncer` — never call raw `Rs2Prayer.toggle(...)` directly without debouncing), **Auto Gear Switching** (`MenuAction.CC_OP` via `Microbot.doInvokeQuick(...)`), **Auto Special Attack Orb** (`MenuAction.CC_OP` gated on exact varp spec energy threshold), **Auto-Eat Food & Auto-Prayer Restore / Brew-Restore / Anti-Venom** (`MenuAction.CC_OP` on `InterfaceID.Inventory.ITEMS`), **Auto-Cast Thralls** (`MenuAction.CC_OP` via `Microbot.doInvokeQuick(...)`), **Anti-PK Auto Royal Seed Pod** (`MenuAction.CC_OP` on `InterfaceID.Inventory.ITEMS` via `Microbot.doInvokeQuick(...)`), **Left-Click Menu Entry Swaps** (`@Subscribe(priority = -1) onPostMenuSort`), and explicitly user-requested **Hover-Gated Semi-Auto Skilling** assists (strictly gated on real mouse hover over the target and immediately halting on mouse-leave or focus-loss).
   - **NEVER** call `Rs2Inventory.interact(...)`, `Rs2Inventory.wear(...)`, `Rs2Inventory.wield(...)`, or `Rs2Magic.cast(...)` on the client thread — they switch tabs and call `sleepUntil(...)`, freezing or throwing on the client thread. Use direct `MenuAction.CC_OP` via `Microbot.doInvokeQuick(...)` instead (`Microbot.doInvoke(...)` triggers `VirtualMouse` natural cursor travel and can steal mouse control; see [`micro-assists-and-menu-swaps.md`](file:///c:/DEV/Microbot/.agents/skills/create-helper-plugin/references/micro-assists-and-menu-swaps.md)).
   - **Humanized Automation & Humanized Micro-Assists**: Whenever **full fight automation** or **hover-gated semi-auto automation** is explicitly requested, route automated input dispatch, reaction pacing, session fatigue/attention curves, and click scatter off the client thread through `HelperHumanizationProfile`, `HelperHumanizer`, and `HelperHumanizedInput` (with `HelperHumanizationProfile.OFF` kept as an instant fallback) rather than raw instant `doInvokeQuick(...)` loops (see [`references/humanized-automation.md`](file:///c:/DEV/Microbot/.agents/skills/create-helper-plugin/references/humanized-automation.md)). When the user asks for **humanized silent micro-assists** (reaction delays and non-repeating widget click scatter on auto-prayer, auto gear switching, or auto-consumables without hijacking the real mouse cursor), schedule off the client thread using `HelperHumanizer` + cached widget bounds + `Microbot.doInvokeQuick(...)` rather than stealing the cursor with `NaturalMouse`.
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

Use the shared utilities in `net.runelite.client.plugins.microbot.helpercommon` (`HelperBankFilterBar`, `HelperGrandExchangeFilterBar`, `HelperButtonSlotAllocator`, `HelperRunePouchUtil`, `HelperOverlayUtils`, `HelperPrayerDebouncer`, `HelperProjectileTracker`, `HelperClientInvoker`, `HelperGearSwitcher`, `HelperConsumableManager`, `HelperMicroAssistDispatcher`, `HelperHumanizationProfile`, `HelperHumanizer`, `HelperHumanizedInput`) instead of duplicating Bank/GE/drawing/rune-pouch/prayer-debounce/projectile-dedup/CC_OP/gear-switch/consumable/humanization boilerplate in every new plugin.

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

### Modularization & Phased Delivery Guideline
- **1,500-Line Cap for All Plugins**: Keep `<Feature>Plugin.java` under **~1,500 lines** for **every** plugin (single-encounter bosses, skilling routes, utilities, and multi-room raids alike) — keep it as a thin RuneLite event router.
  - For multi-boss, quest, or raid helpers (3+ encounters), split room/boss state into package-private handlers (e.g., `<Boss>Handler.java`, `<Room>Handler.java`).
  - For complex single-encounter or skilling helpers, extract focused collaborators (`<Feature>PrayerEngine.java`, `<Feature>CombatTracker.java`, `<Feature>MenuSwapper.java`, `<Feature>RouteSolver.java`) and reuse `HelperGearSwitcher`, `HelperConsumableManager`, and `HelperMicroAssistDispatcher` from `helpercommon`.
- **Phased Milestones for Large Builds**: Whenever an estimated plugin will exceed roughly **15 files or 6,000 lines** (such as full raids or 12-wave minigames), propose an explicit phased delivery plan upfront (e.g., Phase 1 core encounters/waves, Phase 2 final boss or advanced overlays) so each phase compiles, tests, and deploys cleanly without stalling mid-turn.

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
- [API & Research Cheatsheet](file:///c:/DEV/Microbot/.agents/skills/create-helper-plugin/references/api-and-research-cheatsheet.md): Windows search commands (`git grep` flags first, quoted hashtable keys, no `rg`), Microbot-Hub lookup, OSRS Wiki Parse API, verified repo/test paths, and RuneLite/Microbot API gotchas (`ObjectID`/`ObjectID1`, `invokeLater` `BooleanSupplier` trap, older Gson, `Staticons2`, `Runes.getId()`, `hasBankMirrorSnapshot()`, `fromLocalInstance`).
- [Micro-Assists & Menu Swaps Guide](file:///c:/DEV/Microbot/.agents/skills/create-helper-plugin/references/micro-assists-and-menu-swaps.md): Client-thread-safe auto-prayer, offensive prayers, thralls, seed pod, left-click/Shift-click swaps, pure arena solvers, and unified `WidgetOverlay` patterns.
- [Humanized Full & Semi-Auto Automation Guide](file:///c:/DEV/Microbot/.agents/skills/create-helper-plugin/references/humanized-automation.md): Shared `HelperHumanizationProfile`, `HelperHumanizer`, and `HelperHumanizedInput` architecture with Vardorvis (full combat automation) and Ardy Knight (hover-gated semi-auto skilling) reference implementations.
- [Grand Exchange CS2 Search Guide](file:///c:/DEV/Microbot/.agents/skills/create-helper-plugin/references/grand-exchange-search.md): Script 750/752 lifecycle, pre-computation, CS2 reentrancy rules, and button slot registry.
- [Utility, Sidebar Panel, Map & External-API Helpers](file:///c:/DEV/Microbot/.agents/skills/create-helper-plugin/references/utility-and-ui-helpers.md): `PluginPanel`/`ClientToolbar` lifecycle, `OkHttpClient` + older Gson polling, chatbox numeric quick-fill hotkey suppression, World Map/Minimap widgets, side-effect-free `shortestpath` reuse, and chunk-safe tile locking.
- [Bank Filtering Guide](file:///c:/DEV/Microbot/.agents/skills/create-helper-plugin/references/bank-filtering.md): Scripts 276, 277, 279, `ScriptCallbackEvent` priority `-1`, live refresh, and button slot registry.
- [Alerts & Sound Guide](file:///c:/DEV/Microbot/.agents/skills/create-helper-plugin/references/alerts-and-sound.md): `Rs2SoundAlert` utility, sound debouncing, boss alert restraint, and sinusoidal screen pulse formulas.
- [State Machines & Step Tracking](file:///c:/DEV/Microbot/.agents/skills/create-helper-plugin/references/state-machines.md): Multi-signal transitions, animation flicker debouncing, optional consumables, and region checks vs cached widgets.
- [Game Entities & Domain Gotchas](file:///c:/DEV/Microbot/.agents/skills/create-helper-plugin/references/game-entities-and-gotchas.md): Routing index to domain-scoped verified ID catalogs under `references/entities/` (`bosses-dt2.md`, `bosses-quests-and-wildy.md`, `raids-waves-and-delve.md`, `skilling-and-sailing.md`, `ui-ge-and-navigation.md`).

---

## 5. Plugin Creation Workflow

### Custom Subagents (`.agents/agents/`)

Delegate isolated heavy steps to the workspace custom subagents via `invoke_subagent`:

| Subagent | Workflow Step | Purpose |
|---|---|---|
| [`osrs-encounter-researcher`](file:///c:/DEV/Microbot/.agents/agents/osrs-encounter-researcher.md) | Step 2 | Hub/Wiki encounter research & local `gameval` ID verification (read-only; launch one per boss in parallel for multi-boss raids) |
| [`microbot-plugin-auditor`](file:///c:/DEV/Microbot/.agents/agents/microbot-plugin-auditor.md) | Step 5 | Independent read-only P0/P1 safety, client-thread, and API audit (run in parallel with `microbot-test-writer`) |
| [`microbot-test-writer`](file:///c:/DEV/Microbot/.agents/agents/microbot-test-writer.md) | Step 5 | Headless unit test authoring and single-process Gradle test loop |
| [`helper-docs-maintainer`](file:///c:/DEV/Microbot/.agents/agents/helper-docs-maintainer.md) | Step 7 | Reference/entity catalog updates and 25 KB file splits (run in parallel with Step 6 `deploy.ps1`) |
| [`microbot-slice-scaffolder`](file:///c:/DEV/Microbot/.agents/agents/microbot-slice-scaffolder.md) | Step 3 (Conditional, >15 files) | Parallel scaffolding of non-overlapping slices (overlays, supply/Bank/GE filters, room handlers) after the parent freezes the shared contract; prefer `/swarm` if workers must coordinate on shared files |
| [`microbot-media-triager`](file:///c:/DEV/Microbot/.agents/agents/microbot-media-triager.md) | Intake / Bug Triage (Conditional) | Read-only quick triage for gear/inventory screenshots, click-timing logs, and short `<30s` bug clips (writes crops only to scratch) |
| [`boss-video-analyst`](file:///c:/DEV/Microbot/.agents/agents/boss-video-analyst.md) | Video Review / Upgrade | Deep read-only boss, raid, and wave-minigame MP4 analysis via `video_prep.py` (with game audio), source correlation, and `DOSSIER DELTA` output |
| [`activity-video-analyst`](file:///c:/DEV/Microbot/.agents/agents/activity-video-analyst.md) | Video Review / Upgrade | Deep read-only trial, minigame, and skilling MP4 analysis via `video_prep.py` (splits, waypoints, boosts, HUD overlap), and `DOSSIER DELTA` output |
| [`encounter-dossier-curator`](file:///c:/DEV/Microbot/.agents/agents/encounter-dossier-curator.md) | Post-Video Memory | Merges `DOSSIER DELTA` payloads into persistent dossiers under `.agents/skills/analyze-gameplay-video/references/` (dedupes Drive IDs, tracks fix status, keeps `<25 KB`) |

Keep Step 0 (upstream sync), Step 1 (`ask_question` intake), and Step 6 (`deploy.ps1` shell execution) in the main conversation. For tiny 1-2 file tweaks, skipping subagents saves quota. Never run two Gradle builds concurrently in the same workspace.

0. **Sync Upstream `main` First**: Before planning or writing code for any new plugin or update, run the [`sync-upstream-main`](file:///c:/DEV/Microbot/.agents/skills/sync-upstream-main/SKILL.md) workflow locally (`git fetch upstream main`, update local `main`, merge into `boss-helper-plugin`). Do NOT run `git push` automatically unless the user explicitly asks to push.
1. **Archetype-Aware Mandatory Intake Checklist (`ask_question`)**: Before finalizing a plan, determine which archetype applies and check whether the user already answered all items for that path. Ask only what is missing via `ask_question`:
   - **Path A — Boss / Raid / PvM Helper**:
     - **Prior Video Dossier Check**: Before planning fixes or upgrades for an existing boss, check [`analyze-gameplay-video/references/INDEX.md`](file:///c:/DEV/Microbot/.agents/skills/analyze-gameplay-video/references/INDEX.md) and read the matching boss dossier so accumulated multi-video observations, recurring failure patterns, and `DECLINED (Manual Preferred)` decisions inform the design.
     - **Scope / Variants**: Standalone plugin vs combined multi-boss plugin; quest-only vs post-quest vs Awakened or raid invocation tiers.
     - **Opt-In Micro-Assist & Automation Defaults**: Specific assist toggles wanted:
       - **Prayers**: Auto-Switch Overhead Prayers, Auto Offensive Prayer, Auto-Disable Prayers on Kill / room clear.
       - **Gear & Spec**: Auto Gear Switching, Auto Special Attack Orb activation when equipping spec weapons (guarded by exact spec energy cost), and style-colored Manual Weapon Inventory Highlights when Auto Gear Switching is off (e.g., Ranged green, Magic blue, Melee dark red, Melee Spec light red).
       - **Consumables & Combat Utility**: Auto-Eat Food, Auto-Prayer Restore, Saradomin Brew + Super Restore stat-drain pairing, Auto Anti-Venom/Anti-Poison, Auto-Cast Thralls, Anti-PK Seed Pod, Left-Click / Shift-Click Menu Swaps.
       - **Humanization**: Ask whether the user wants humanized reaction timing and non-repeating click scatter on silent micro-assists (keeping real cursor control intact). If full fight automation is requested, also confirm `HelperHumanizationProfile` defaults and opt-in safe minor mistakes / ambient camera & hover life.
       - Keep *"Overlay and alerts only (no micro-assists)"* as a single-select choice or separate question — **NEVER** mix it inside a multi-select checkbox list alongside micro-assist toggles.
     - **Supply Prep Filters**: Whether to include 1-click Bank and Grand Exchange filters.
     - **Planned Gear & Inventory (Screenshot Fallback)**: Invite the user to share screenshots or list their planned gear switches and inventory whenever Bank/GE supply filters, auto gear switching, or inventory highlights are included. When an uploaded screenshot has visually ambiguous worn armor pieces, do NOT guess item IDs — ask only for ambiguous swap items and snapshot worn non-switch armor dynamically at runtime (recording base melee/ranged armor when no switch-exclusive armor is worn) so returning from a switch re-equips the player's worn gear accurately.
   - **Path B — Hover-Gated Semi-Auto Skilling Helper**:
     - **Activation & Pause Gate**: Confirm hover-only mass clicking vs keeping maintenance assists active while near the target, plus immediate stop on mouse-leave, canvas focus-loss, or open bank/chatbox/modal UI.
     - **Stun & Maintenance Assists**: Behavior during stuns (pause clicking vs keep eating/equipping), plus which maintenance assists are wanted (Auto-Eat, Auto-Open Coin Pouches, Auto-Equip consumable jewelry like Dodgy necklaces, Auto-Cast utility spells like Shadow Veil).
     - **Humanized Click Cadence & Profile**: Confirm `HelperHumanizationProfile` defaults, opt-in safe minor mistakes / harmless tab glances, and ask for min/max click delay bounds or a recorded click-timing log so mean, standard deviation, and hesitation spikes match their natural cadence.
     - **Supply Prep Filters**: Whether to include 1-click Bank and Grand Exchange filters.
   - **Path C — Feature Update to Existing Plugin**:
     - **Prior Video Dossier Check**: Check [`analyze-gameplay-video/references/INDEX.md`](file:///c:/DEV/Microbot/.agents/skills/analyze-gameplay-video/references/INDEX.md) and read the matching boss or activity dossier first before debugging or upgrading any helper plugin. Mark completed backlog fixes as `IMPLEMENTED (Pending Verification)` via [`encounter-dossier-curator`](file:///c:/DEV/Microbot/.agents/agents/encounter-dossier-curator.md) so the next recording confirms them.
     - **Target Set & Secondary Items (Screenshot Fallback)**: Confirm exact switch items, including any secondary gear visible in user screenshots (e.g., cape, offhand/defender, ammo/assembler) and whether lists should stay config-editable. Apply the dynamic worn-armor snapshot fallback when screenshot pieces are unclear instead of guessing unverified IDs.
     - **Companion Toggles**: Confirm matching companion assists (e.g., weapon/style-aware Auto Offensive Prayer, style-colored Manual Weapon Inventory Highlights when Auto Gear Switching is off, or Auto Special Attack Orb activation alongside spec weapons).
     - **Safety & Deferral Windows**: Confirm special windows where switches or prayers should defer (e.g., Shield-Down / 100% accuracy punish windows, pray-off phases, or sub-target kill locks).
   - **Path D — General Utility, Visual HUD, Navigation, or Economic Helper**:
     - **Visual-Only vs. Interactive Behavior**: Confirm whether requested "lock", "pin", "filter", or "quick-fill" behaviors are strictly visual overlays or also alter clicks/inputs (menu entry swaps, chatbox quick-fill, GE search filtering, or movement click blocking).
     - **UI Surfaces & Data Sources**: Confirm which surfaces are wanted (3D scene overlay, HUD panel, minimap/world map overlay, RuneLite sidebar `PluginPanel` with `NavigationButton`, GE/Bank filter bar) plus any local/external HTTP API endpoints, cash-stack sizing, or account-unlock teleport scope.
     - **Existing Plugin Replacement & Keybinds**: Ask whether this plugin replaces an existing RuneLite or Microbot plugin (such as Web Walker or Tile Indicators) so it can reuse the same keybinds and right-click menu conventions cleanly, or use distinct non-conflicting bindings when both stay active together.
     - **Clear / Reset Conditions**: Confirm automatic clear triggers (arrival, new click, teleport, plane/instance change, logout, idle timeout) plus any manual clear hotkey or Shift-right-click menu option.
   - **Conditional Media Triage & Video Analysis**:
     - For uploaded gear/inventory screenshots, click-timing logs, or short `<30s` bug clips, invoke [`microbot-media-triager`](file:///c:/DEV/Microbot/.agents/agents/microbot-media-triager.md) via `invoke_subagent` (passing `<Artifact Directory Path>/scratch/` for frame crops).
     - For full boss/raid/wave or minigame/trial/skilling recordings (Google Drive links, Drive folders, or local MP4s), follow [`analyze-gameplay-video/SKILL.md`](file:///c:/DEV/Microbot/.agents/skills/analyze-gameplay-video/SKILL.md): invoke [`boss-video-analyst`](file:///c:/DEV/Microbot/.agents/agents/boss-video-analyst.md) or [`activity-video-analyst`](file:///c:/DEV/Microbot/.agents/agents/activity-video-analyst.md), then merge the returned `DOSSIER DELTA` with [`encounter-dossier-curator`](file:///c:/DEV/Microbot/.agents/agents/encounter-dossier-curator.md).
2. **Search Community Prior Art & Verify IDs**:
   - **Delegate to `osrs-encounter-researcher`**: For OSRS encounters, bosses, raids, minigames, skilling activities, and WorldEntity/Sailing mechanics, invoke [`osrs-encounter-researcher`](file:///c:/DEV/Microbot/.agents/agents/osrs-encounter-researcher.md) via `invoke_subagent` (one per boss/room in parallel for multi-boss raids) to keep bulky Hub/Wiki output out of the main context. Still skip `search-microbot-hub` for pure visual HUDs, local API integrations, or `shortestpath` navigation utilities.
   - **When to run `search-microbot-hub`**: Run [`search-microbot-hub`](file:///c:/DEV/Microbot/.agents/skills/search-microbot-hub/SKILL.md) (`search-hub.ps1`) first for OSRS **encounters, bosses, raids, minigames, skilling activities, and WorldEntity/Sailing mechanics** (and when adding a new boss/skilling mechanic or assist pattern to an existing helper plugin). **Skip `search-microbot-hub`** for pure visual HUD utilities (e.g., true-tile/destination lock), local web-app/API integrations (e.g., custom GE flip server), or navigation utilities built directly on Microbot's in-repo `shortestpath` engine — inspect local codebase APIs and `gameval/*.java` directly instead.
   - **Guardrail**: Treat fetched community code as **reference-only** — **NEVER** copy full automation loops, `Rs2Walker`, automated NPC/object/GE/bank interactions, or static sleeps unless the user explicitly asks to add them.
   - Then follow [`references/api-and-research-cheatsheet.md`](file:///c:/DEV/Microbot/.agents/skills/create-helper-plugin/references/api-and-research-cheatsheet.md) — use the OSRS Wiki Parse API (`action=parse&prop=wikitext`) for encounter mechanics and verify every constant in `runelite-api/src/main/java/net/runelite/api/gameval/*.java` via `git grep`.
3. **Scaffold Components**: Reuse `net.runelite.client.plugins.microbot.helpercommon` (`HelperBankFilterBar`, `HelperGrandExchangeFilterBar`, `HelperRunePouchUtil`, `HelperOverlayUtils`, `HelperPrayerDebouncer`, `HelperProjectileTracker`, `HelperClientInvoker`, `HelperGearSwitcher`, `HelperConsumableManager`, `HelperMicroAssistDispatcher`, `HelperHumanizationProfile`, `HelperHumanizer`, `HelperHumanizedInput`) and templates from `templates/`, plus `references/micro-assists-and-menu-swaps.md` for client-thread-safe assists and `references/humanized-automation.md` whenever full or semi-auto automation is included.
   - **Conditional Parallel Scaffolding (>15 files)**: Keep small 3–6 file plugins in the main thread or Orchestrator. For large raids, minigames, or multi-overlay builds exceeding ~15 files, write and freeze the shared contract (`<Feature>Config`, state snapshots, enums, and handler interfaces) in the main thread first, then invoke [`microbot-slice-scaffolder`](file:///c:/DEV/Microbot/.agents/agents/microbot-slice-scaffolder.md) in parallel on strictly non-overlapping files (for example, overlays vs. supply/Bank/GE filters vs. room handlers) with zero concurrent Gradle runs. If workers must coordinate across shared files, recommend `/swarm` instead.
4. **Audio & Registration**:
   - Always use `Rs2SoundAlert.triggerAlert()`. Never use `Toolkit.getDefaultToolkit().beep()`.
   - Always include `"user"` in `@PluginDescriptor(tags = {"user", ...})` so the plugin appears in **"My Plugins"**.
   - For passive background utility plugins that should stay locked on (like `CacheWarningFilterPlugin` and `AgentServerPlugin`), set `enabledByDefault = true, alwaysOn = true`.
5. **Unit Tests & Independent P0/P1 Audit**: Add tests under `runelite-client/src/test/java/...` validating:
   - **Delegate in parallel**: Once production files are scaffolded, invoke [`microbot-test-writer`](file:///c:/DEV/Microbot/.agents/agents/microbot-test-writer.md) and [`microbot-plugin-auditor`](file:///c:/DEV/Microbot/.agents/agents/microbot-plugin-auditor.md) in parallel via `invoke_subagent` (keep only one Gradle process active at a time). Resolve any P0/P1 findings reported by `microbot-plugin-auditor` before running Step 6 deployment.
   - A **lifecycle smoke test** verifying `startUp()` and `shutDown()` defer all `bankInterface.init()/destroy()`, `geInterface.init()/destroy()`, and `client.clearHintArrow()` calls into `clientThread.invokeLater(...)` rather than running synchronously on the Swing EDT.
   - **Widget `init()` / `destroy()` Tests**: Whenever a plugin injects custom widgets (chatbox quick-fill, Bank/GE filter bar extensions, or `helpercommon` UI updates), exercise `init()` and `destroy()` directly against mocked parent/child widgets (including repeated `init()` calls and detached dynamic children) — not only EDT deferral — so NPEs and stale-widget bugs are caught before deployment.
   - Supply math, state progression, arena geometry solvers, and pure micro-assist / menu-swap helpers.
   - When humanization is included, verify `HelperHumanizationProfile.OFF` parity, safety gates, non-repeating click scatter, and `HelperHumanizedInput` / `HelperMicroAssistDispatcher` cancellation and `setSynchronousTestModeForTest(true)` dispatch seams.
6. **Compile, Test & Pre-Approved Local Deploy**:
   - Keep `deploy.ps1` as a direct shell command (no subagent needed); you can launch Step 7 ([`helper-docs-maintainer`](file:///c:/DEV/Microbot/.agents/agents/helper-docs-maintainer.md)) concurrently while `deploy.ps1` builds and deploys.
   - Run compilation, feature tests, and the My Plugins UI regression test (add `--tests "net.runelite.client.plugins.microbot.helpercommon.*"` whenever any file in `helpercommon` is added or edited):
     ```powershell
     .\gradlew.bat :client:compileJava :client:compileTestJava :client:runUnitTests --tests "net.runelite.client.plugins.microbot.<feature>.*" --tests "net.runelite.client.plugins.microbot.ui.MicrobotPluginListPanelModeTest"
     ```
   - **Pre-Approved Local Deploy (`deploy.ps1`)**: Running `.agents/skills/deploy-microbot-jar/scripts/deploy.ps1` locally after compilation and unit tests pass is **explicitly pre-approved by the user** for **new plugins, feature updates, and bugfixes alike** (no extra confirmation prompt needed). First check `Get-Process -Name "RuneLite" -ErrorAction SilentlyContinue`:
     - If `RuneLite` is **not** running, run `powershell -ExecutionPolicy Bypass -File .agents/skills/deploy-microbot-jar/scripts/deploy.ps1` automatically and report the deployed sizes and modified timestamps for both `RuneLite.jar` and `hwid-agent.jar`, plus verified `config.json` launcher wiring (UTF-8 without BOM), in your final reply.
     - If `RuneLite` **is** running, do NOT force-kill it — skip `deploy.ps1` and ask the user to close RuneLite and run `/deploy-microbot-jar`.
   - **Git Push Still Requires Approval**: Do NOT run `git commit` or `git push` automatically; show `git status` / `git diff --stat` and the commit/push commands if the user wants to push.
7. **Update Skill References**: Delegate reference updates to [`helper-docs-maintainer`](file:///c:/DEV/Microbot/.agents/agents/helper-docs-maintainer.md) via `invoke_subagent`, passing the verified `gameval` IDs, encounter quirks, and any new API pitfalls or button slot entries. Before wrapping up, append newly verified NPC/Object/Item/Animation/Spotanim/Varbit/Interface IDs and encounter quirks to the matching domain file under `references/entities/` (listed in [`references/game-entities-and-gotchas.md`](file:///c:/DEV/Microbot/.agents/skills/create-helper-plugin/references/game-entities-and-gotchas.md)). If a domain file grows past ~25 KB, split out a new domain file and add it to the index. Also record any new API pitfalls or button registry entries in `references/`.
