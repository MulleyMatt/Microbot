# Humanized Full & Semi-Auto Automation Guide

When a user explicitly requests **full automation** (e.g., full boss fight automation or continuous skilling loops) or **hover-gated semi-auto automation** (e.g., hover mass-clicking with maintenance actions), route input dispatch, timing curves, fatigue modeling, and click scatter through the shared classes in `net.runelite.client.plugins.microbot.helpercommon` rather than raw instant `Microbot.doInvokeQuick(...)` loops or ad-hoc `Random.nextGaussian()` clamps.

---

## 1. Decision Matrix: Silent Micro-Assists vs. Humanized Automation

| Mode | Examples | Thread & Dispatcher | Timing & Geometry |
| :--- | :--- | :--- | :--- |
| **Silent Micro-Assists** (player drives core actions) | Auto-prayer toggles, auto gear switching, anti-PK Royal Seed Pod, left-click/Shift-click menu swaps | Client thread via `HelperClientInvoker` (`Microbot.doInvokeQuick`) + `HelperPrayerDebouncer` | Immediate tick response; zero cursor movement so the player's real mouse is never stolen |
| **Humanized Silent Micro-Assists** (reaction delays + click scatter, no cursor hijack) | Staggered auto gear switches, humanized auto-prayer, auto-consumables, auto-spec orb, utility spell casts | Dual-lane off-client-thread via [`HelperMicroAssistDispatcher`](file:///c:/DEV/Microbot/runelite-client/src/main/java/net/runelite/client/plugins/microbot/helpercommon/HelperMicroAssistDispatcher.java) (`Microbot.doInvokeQuick`, cached widget bounds) | [`HelperHumanizer`](file:///c:/DEV/Microbot/runelite-client/src/main/java/net/runelite/client/plugins/microbot/helpercommon/HelperHumanizer.java) log-normal delays + non-repeating anisotropic widget click scatter; zero real cursor hijack |
| **Full Automation** (plugin drives combat, dodging, looting, or skilling loop) | [`VardorvisFightAutomation`](file:///c:/DEV/Microbot/runelite-client/src/main/java/net/runelite/client/plugins/microbot/vardorvis/VardorvisFightAutomation.java) | Off-client-thread via [`HelperHumanizedInput`](file:///c:/DEV/Microbot/runelite-client/src/main/java/net/runelite/client/plugins/microbot/helpercommon/HelperHumanizedInput.java) (`Microbot.doInvoke` + real F-key tab switches) | Full [`HelperHumanizer`](file:///c:/DEV/Microbot/runelite-client/src/main/java/net/runelite/client/plugins/microbot/helpercommon/HelperHumanizer.java) stack + domain wrapper (`<Feature>Humanizer`) + optional camera/hover life |
| **Hover-Gated Semi-Auto Skilling** (real cursor gates mass-clicking + maintenance) | [`ArdyKnightPlugin`](file:///c:/DEV/Microbot/runelite-client/src/main/java/net/runelite/client/plugins/microbot/ardyknight/ArdyKnightPlugin.java) | Dedicated click executor + [`HelperHumanizedInput`](file:///c:/DEV/Microbot/runelite-client/src/main/java/net/runelite/client/plugins/microbot/helpercommon/HelperHumanizedInput.java) for maintenance & tab glances | [`HelperHumanizer`](file:///c:/DEV/Microbot/runelite-client/src/main/java/net/runelite/client/plugins/microbot/helpercommon/HelperHumanizer.java) + `<Feature>Humanizer` (target-centered log-normal cadence, micro-drift, notice latency, fuzzy thresholds); **no camera or off-canvas drift** |

---

## 2. Shared Primitives in `helpercommon`

### [`HelperHumanizationProfile`](file:///c:/DEV/Microbot/runelite-client/src/main/java/net/runelite/client/plugins/microbot/helpercommon/HelperHumanizationProfile.java)
- Enum values: `OFF("Off (Instant)")`, `FAST("Fast")`, `BALANCED("Balanced")`, `CAREFUL("Careful (Relaxed)")`.
- Helper method: `isEnabled()` (`this != OFF`).
- Always keep `OFF` as a clean instant fallback so players and deterministic tests can bypass delays and randomization when needed.

### [`HelperHumanizer`](file:///c:/DEV/Microbot/runelite-client/src/main/java/net/runelite/client/plugins/microbot/helpercommon/HelperHumanizer.java)
Pure, unit-testable engine providing:
- **Per-Account Personality with Weekly Drift**: `ensurePersonalityForAccount(accountName)` hashes the normalized account name (`hash64`) to seed stable traits (`preferredHomeTab`, `inventoryOrderStyle`, `reactionBias`, `aimBiasX/Y`, `cameraInputStyle`, `warmupPeakExtra/Tau`) plus an 18% weekly drift (`MILLIS_PER_WEEK`) on mutable habits (`sigmaMultiplier`, `lapseRateMultiplier`, `doubleClickRateMultiplier`, `habitStickiness`, `yawDirectionBias`, `nonUrgentRangeScale`).
- **Continuous Speed Modulation Stack**:
  - Cosine-interpolated Ornstein-Uhlenbeck attention wave with reflective bounds (`onActivityTick`, `stepAttentionWave`, `reanchorAttention`).
  - `SessionFatigue`-integrated hourly fatigue curve (`getFatigueMultiplier`) with rest recovery (`recordRestRecovery(restDurationMs)`).
  - Cold-start warm-up curve decaying over time and completed cycles (`recordCompletedCycle`, `getWarmupMultiplier`).
  - Period-to-period performance variance (`rollPeriodPerformanceFactor`) combined via `getCombinedSpeedMultiplier(profile)`.
- **Zero-Edge-Pile-Up Timing Curves**:
  - `sampleLogNormalMs(minMs, maxMs, scale)` and `sampleLogNormalAroundTargetMs(minMs, maxMs, targetMedianMs, sigma, scale)` use 24-attempt rejection resampling plus interior triangular fallback so samples never stack on min/max clamps.
  - `sampleLapseMs(profile)` (400–1200 ms) and `sampleMicroPauseMs(profile)` (1.2–5.2 s brief hand-rest pauses).
  - Tick-phase breaking: `sampleRoutineActionDelayMs` (uniform 0–599 ms phase + lapse tail or action delay) and `sampleSafeRoutineDelayMs` (0–599 ms phase without 1200 ms lapse tail).
  - Whole-tick latency & cooldown drift: `sampleNoticeTicks` (geometric 0–8 ticks), `rollCooldownRecastDriftTicks`, `sampleSkewedTicks`, `sampleGeometricTicks`.
- **Natural Choice & Spatial Scatter**:
  - `weightedShuffle(items, weights, profile)` (Efraimidis-Spirakis) to vary non-urgent action priority.
  - `fuzzThreshold(...)` to avoid fixed HP/resource trigger thresholds.
  - `selectNaturalInventorySlot(...)` using account `InventoryOrderStyle` (`NEAREST_CURSOR`, `COLUMN_FIRST`, `BOTTOM_UP`, `ROW_FIRST`).
  - Approach-aligned anisotropic click sampling with account aim bias: `samplePointInShape`, `jitterPointInTile`, `sampleGaussianPointInRect`, and `sampleMicroDriftPointInShape`.
  - `StickyHabit` 2-state Markov chain (`shouldReturnToHomeTab`, `shouldAnticipatoryHover`), safe empty-slot misclick gating (`shouldMisclickEmptyInventorySlot`), harmless tab glances (`shouldGlanceHarmlessTabDuringPause`, `pickHarmlessGlanceTab`), and camera drag/arrow math.

### [`HelperHumanizedInput`](file:///c:/DEV/Microbot/runelite-client/src/main/java/net/runelite/client/plugins/microbot/helpercommon/HelperHumanizedInput.java)
Single-threaded off-client-thread `ScheduledExecutorService` dispatcher providing:
- **Generation-Based Cancellation**: `primaryGeneration`, `escapeGeneration`, `latestMoveSeq`, and `latestHoverSeq` let `cancelPending(preserveEscape)` and `shutdown()` abort queued clicks immediately.
- **Urgent Preemption**: `urgent` tasks increment `pendingUrgentCount` (plus optional `setExtraUrgentSupplier(...)`) so ambient hovers, fidgets, or camera nudges yield immediately when urgent dodges, eats, or QTE sequences are active.
- **Real Tab Switching**: `ensureTabOpen(...)` reads `VarClientID.TOPLEVEL_PANEL`, checks `InterfaceTab.getHotkeyVarbit()` against `forbiddenHotkeyCode` (such as a stop keybind) to avoid collisions, presses the F-key/ESC via `Rs2Keyboard::keyPress` or clicks the tab stone widget (`STONE1/3/4/5/6`) with Gaussian scatter, and waits a log-normal `samplePostTabSettleMs(...)` delay. Never calls `client.runScript(...)`.
- **Action Schedulers**: `scheduleInventoryAction` (with optional empty-slot misclick, Shift-hold drop, `afterClickHook`, and guaranteed `onFinally`), `scheduleSpellCast`, `schedulePrayerToggle`, `scheduleComboEat`, `scheduleOrbClick`, `scheduleQuickPrayerOrbToggle`, `scheduleWalkPoint`, `scheduleNpcAction`, `scheduleGroundLoot`, `scheduleHarmlessTabGlance`, `scheduleHover`, `scheduleOffCanvasDrift`, `scheduleMouseFidget`, `scheduleScrollZoom`, `scheduleCameraMiddleMouseDrag`, and `scheduleCameraArrowNudge`.
- **Unit-Test Seams**: `setSynchronousTestModeForTest(true)` and public `set*ForTest(...)` hooks (`setMenuInvokerForTest`, `setRawPointClickerForTest`, `setKeyPresserForTest`, `setShiftActionsForTest`, `setHoverMoverForTest`, `setTabIndexReaderForTest`, `setCursorPosSupplierForTest`, `setPausedSupplierForTest`, `setSleeperForTest`).

### [`HelperMicroAssistDispatcher`](file:///c:/DEV/Microbot/runelite-client/src/main/java/net/runelite/client/plugins/microbot/helpercommon/HelperMicroAssistDispatcher.java)
Dual-lane off-client-thread dispatcher for **humanized silent micro-assists** (zero real cursor movement, no tab switching):
- **Dual Daemon Lanes**: Separates urgent prayers and spec orb clicks (`prayerExecutor`, `<prefix>-prayer`) from staggered gear switches, consumables, and spells (`actionExecutor`, `<prefix>-action`), each guarded by independent generation counters (`cancelPendingOverheadIfDifferent`, `cancelFightPending`, `cancelAllPending`, `shutdown`).
- **Widget Bounds Cache & Geometric Estimation**: `refreshWidgetBoundsCache(client, extraWidgetIds...)` caches visible inventory slots `0..27`, combat prayers, spec orb widgets, and side-panel containers so closed tabs still resolve realistic bounds (`resolvePrayerBounds`, `resolveInventorySlotBounds`, `resolveWidgetBounds`, `resolveSpecOrbComponentId`).
- **Non-Repeating Click Scatter**: `sampleScatteredClickPoint` and `sampleClickBounds` track recent points (`RECENT_CLICK_HISTORY_LIMIT = 6`) per target key plus the last global point so consecutive clicks inside a widget never repeat, clamping output to `[2, canvasDim - 3]`.
- **Delay Samplers & Schedulers**: `sampleOverheadDelayMs` (capped to incoming projectile safe delay), `sampleOffensiveDelayMs`, `sampleGearItemStaggerMs`, `sampleConsumableDelayMs`, `sampleUtilityDelayMs`, plus `schedulePrayerToggle`, `schedulePostKillPrayerDisable`, `scheduleGearSwitch`, `scheduleInventoryAction`, `scheduleSpellCast`, `scheduleSpecOrbClick`, and synchronous `invokeImmediateScatteredInventoryAction`.
- **Test Seams**: `setSynchronousTestModeForTest(true)`, `setQuickMenuInvokerForTest`, `setSleeperForTest`, `setPausedSupplierForTest`, and `setCursorPosSupplierForTest`.

---

## 3. Reference Example A: Full Combat Automation (Vardorvis)

Use the Vardorvis pattern when automating a full PvM encounter with custom multi-step mechanics, arena movement, combat safety gates, and optional camera/hover life:

- **Config** ([`VardorvisConfig`](file:///c:/DEV/Microbot/runelite-client/src/main/java/net/runelite/client/plugins/microbot/vardorvis/VardorvisConfig.java)): Expose `HumanizationProfile` (mapping cleanly to `HelperHumanizationProfile`), `stopAutomationKeybind()`, `enableCameraAndHover()`, and `allowSafeMinorMistakes()` (disabled by default for high-risk PvM).
- **Domain Humanizer** ([`VardorvisHumanizer`](file:///c:/DEV/Microbot/runelite-client/src/main/java/net/runelite/client/plugins/microbot/vardorvis/VardorvisHumanizer.java)): Wrap `HelperHumanizer` for shared math, fatigue, attention waves, and spatial scatter, while adding boss-specific methods:
  - Encounter reaction curves (e.g., tightening Head Gaze and Strangle delays on Awakened mode).
  - Strictly safety-gated minor mistakes (`shouldDeferFreshTendrilDodge`, `shouldDelayHeadGazeLateMistake`, `shouldMisclickSpore`, `shouldMisclickWalkAdjacentTile` — gated on `!AWAKENED`, high HP, no bleed, and no urgent hazard).
  - Combat thresholds (`FuzzyThresholds`), `BetweenKillPrepOrder`, `ArenaSide` rotation, and mid-fight camera safety gates (`shouldTriggerMidFightCameraNudge`).
- **Domain Input Adapter** ([`VardorvisHumanizedInput`](file:///c:/DEV/Microbot/runelite-client/src/main/java/net/runelite/client/plugins/microbot/vardorvis/VardorvisHumanizedInput.java)): Delegate all generic actions to `HelperHumanizedInput`, register `core.setExtraUrgentSupplier(sporeSequenceInFlight::get)`, pass `resolveStopAutomationKeyCode(config)` as `forbiddenHotkeyCode`, and implement custom multi-step sequences (such as `scheduleStrangleSequence`) using `core.scheduleTask(...)`, `core.runOnClientThread(...)`, and `core.invokeMenu(...)`.
- **Controller & HUD** ([`VardorvisFightAutomation`](file:///c:/DEV/Microbot/runelite-client/src/main/java/net/runelite/client/plugins/microbot/vardorvis/VardorvisFightAutomation.java), [`VardorvisHudOverlay`](file:///c:/DEV/Microbot/runelite-client/src/main/java/net/runelite/client/plugins/microbot/vardorvis/overlays/VardorvisHudOverlay.java)):
  - Call `onEnteredArena` / `onLeftArena` to trigger `recordRestRecovery(...)` during bank/regear trips.
  - Display a `Humanizer:` line in the HUD (`Off (Instant)` or `Balanced (1.03x)`).

---

## 4. Reference Example B: Hover-Gated Semi-Auto Skilling (Ardy Knight)

Use the Ardy Knight pattern for skilling helpers where the player holds the real cursor over a target while the plugin handles mass-clicking and inventory/spell maintenance:

- **Config** ([`ArdyKnightConfig`](file:///c:/DEV/Microbot/runelite-client/src/main/java/net/runelite/client/plugins/microbot/ardyknight/ArdyKnightConfig.java)): Add a `Humanization` section with `HelperHumanizationProfile humanizationProfile()`, `humanizeMaintenanceActions()`, `enableLongerMicroPauses()`, `allowSafeMinorMistakes()`, and `enableHarmlessTabGlances()`.
- **Skilling Humanizer** ([`ArdyKnightHumanizer`](file:///c:/DEV/Microbot/runelite-client/src/main/java/net/runelite/client/plugins/microbot/ardyknight/ArdyKnightHumanizer.java)): Wrap `HelperHumanizer` directly (no custom `HelperHumanizedInput` subclass needed):
  - **Cadence**: `samplePickpocketIntervalMs(...)` combines `getCombinedSpeedMultiplier(profile)`, reflective AR(1) rhythm drift (`stepRhythmDriftMs`), 3-tier rare hand-rest micro-pauses (`sampleMicroPauseMs`), occasional lapses (`sampleLapseMs`), ~4% micro-hesitations, and `sampleLogNormalAroundTargetMs(...)` for zero edge pile-up.
  - **Stun Realism**: `rollStunOvershootClicks(profile)` lets 0–3 harmless overshoot clicks finish at stun onset, and `sampleStunResumeDelayMs(profile)` adds a log-normal reaction delay after the stun clears.
  - **Maintenance Realism**: Fuzzy HP eat threshold (`getOrRollEatHpPercent` / `rerollEatHpPercent`), whole-tick notice latency (`sampleNoticeTicks`), Shadow Veil recast drift (`rollShadowVeilRecastDriftTicks`), weighted priority shuffling across non-urgent actions (`rollMaintenanceActionOrder`), and natural inventory slot selection (`selectNaturalSlot`).
  - **Click Scatter**: `sampleKnightMicroDriftPoint(...)` shifts the virtual click point 1–2.5 px inside the Knight's hull/tile every few clicks, while `sampleKnightReturnPoint(...)` picks a fresh anisotropic hull point after maintenance.
- **Off-Thread Maintenance Round-Trips** ([`ArdyKnightPlugin`](file:///c:/DEV/Microbot/runelite-client/src/main/java/net/runelite/client/plugins/microbot/ardyknight/ArdyKnightPlugin.java)):
  - Instantiate `HelperHumanizedInput` directly (`new HelperHumanizedInput("ArdyKnight-Humanizer")`).
  - Guard concurrency with an `AtomicBoolean maintenanceInFlight` plus a safety watchdog (`MAINTENANCE_IN_FLIGHT_WATCHDOG_MS = 8000L`) and clear it inside `onFinally`.
  - Use `afterClickHook` to optionally return to `InterfaceTab.INVENTORY` after Magic casts, smoothly move `NaturalMouse` (`humanizedInput.moveHover(returnPt)`) back onto `sampleKnightReturnPoint(...)`, update `virtualKnightClickPoint`, and set a variable `samplePostMaintenancePauseMs(profile)`.
  - Because `RealMouseTracker` ignores events where `BotEventGuard.isSynthetic()` is true, `NaturalMouse` maintenance trips do not deactivate hover mode; moving the real mouse > 4 px immediately re-syncs `virtualKnightClickPoint`.
  - Record rest recovery (`onHoverStopped` / `onHoverStarted`) whenever the real cursor leaves the target for >= 5 seconds.
- **Hover-Gated Guardrails (What to Skip)**:
  - **NEVER** run camera yaw/pitch nudges, `scheduleOffCanvasDrift`, or wide `scheduleMouseFidget` moves in hover-gated plugins — shifting the camera or real cursor breaks stationary hover targeting.
  - Always cancel pending humanized tasks (`humanizedInput.cancelPending(false)` + clearing `maintenanceInFlight`) immediately on mouse exit, blocking UI (Bank/GE/Deposit Box), menu open, or window focus loss.

---

## 5. Implementation & Testing Checklist

1. **Config & Hot-Reload**:
   - Subscribe to `@Subscribe onConfigChanged(ConfigChanged)` for the plugin's config group: cancel pending humanized tasks, clear in-flight flags, and re-roll fuzzy thresholds when `humanizationProfile` or threshold settings change.
2. **Lifecycle Cleanup**:
   - In `shutDown()`, call `humanizedInput.shutdown()` and `humanizer.resetSession()`.
3. **Unit Tests**:
   - Verify `HelperHumanizationProfile.OFF` preserves exact config thresholds, zero notice/overshoot/drift delays, and legacy bounds.
   - Verify safety gates (never misclicking at critical HP, never pressing `forbiddenHotkeyCode`, and stopping immediately on `cancelPending` or guard `false`).
   - Verify `sampleLogNormalMs` / `sampleLogNormalAroundTargetMs` have no min/max edge pile-up across large sample runs.
   - Exercise end-to-end plugin dispatch using `humanizedInput.setSynchronousTestModeForTest(true)` and `set*ForTest(...)` seams, checking `onFinally` cleanup and async cancellation (modeled on [`HelperHumanizerTest`](file:///c:/DEV/Microbot/runelite-client/src/test/java/net/runelite/client/plugins/microbot/helpercommon/HelperHumanizerTest.java), [`VardorvisHumanizerTest`](file:///c:/DEV/Microbot/runelite-client/src/test/java/net/runelite/client/plugins/microbot/vardorvis/VardorvisHumanizerTest.java), and [`ArdyKnightHumanizerTest`](file:///c:/DEV/Microbot/runelite-client/src/test/java/net/runelite/client/plugins/microbot/ardyknight/ArdyKnightHumanizerTest.java)).
