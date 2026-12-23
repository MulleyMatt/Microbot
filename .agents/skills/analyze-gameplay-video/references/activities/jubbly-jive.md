# Jubbly Jive (Barracuda Trial) — Video Evidence Dossier

| Field | Value |
|---|---|
| Activity | Jubbly Jive Barracuda Trial (`Sailing 1-62 Helper`) |
| Modes / Ranks Covered | Marlin (Wiki Alternate 5:10 route) |
| Plugin Package | `net.runelite.client.plugins.microbot.sailinghelper` |
| Key Plugin Files | `SailingHelperPlugin.java`, `SailingHelperConfig.java`, `SailingTrialRoutes.java`, `SailingTrialTracker.java`, `SailingWindMoteController.java`, `SailingFetidPoolDetector.java`, `SailingJubblyJiveAutoClicker.java`, `overlays/SailingSceneOverlay.java`, `overlays/SailingHudOverlay.java` |
| Static Entity Ref | [`entities/skilling-and-sailing.md`](file:///c:/DEV/Microbot/.agents/skills/create-helper-plugin/references/entities/skilling-and-sailing.md) §16 |
| Drive Folder ID | Unset |
| Videos Analyzed | 1 |
| Last Updated | 2026-12-23 |

> Keep verified `gameval` ID tables inside `create-helper-plugin/references/entities/`. This dossier stores compounding split benchmarks, route/timing evidence, overlay defects, and upgrade history across recorded runs. Never record RSNs, private messages, or clan chat.

## 1. Video Run Log

| Run # | Date | Drive ID / File | Rank / Mode | Time / Rate / Par Delta | Key Takeaway |
|---|---|---|---|---|---|
| 1 | 2026-12-23 | `1a4Hvhn3R4ON7x-PhnsxqPuTsCNAHysOH` (`Screen Recording 2026-12-23 132820.mp4`, 5m28s, 1704x1388@30fps, 396.8 MB) | Marlin (Wiki Alternate, `Route Hotspots Only`) | 5:20 PB (Gurtob's fabric roll; +10s vs 5:10 target) | All 6 Wind Mote hotspots fired cleanly; hit 0:45 and 3:15 par splits; 6 upgrades found (15–25s potential save) |

## 2. Observed Setup, Config Modes & Player Preferences

- **Config Modes & Toggles**: `Wind Mote Timing` = `Route Hotspots Only` with `Auto-Release Wind Mote` enabled [Run #1].
- **Manual vs Auto Preferences**: Player prefers **manual toad throwing** right now (`Auto-Click Jubbly Flags and Toads` off) [Run #1]. Support manual throws with visual cues instead of forcing auto-click.

## 3. Split & Efficiency Benchmarks

| Split / Checkpoint | Par / Target | Best Observed | Run # | Notes |
|---|---|---|---|---|
| Lap 1 Supply | 0:45 | 0:45 (0s) | #1 | Hit par cleanly despite early North boost expiry |
| Lap 2 Supply | 3:15 | 3:15 (0s) | #1 | Arrived with 2/2 stored motes; wide northern shoreline loop cost ~5s after |
| Lap 2 Yellow -> Lap 3 Start | ~4:05 | 4:13 (+8s) | #1 | Lost 8s between 3:15 and 4:13 on wide loop + Yellow pillar rock swing |
| All 56 Crates + Final White Toad | 5:02–5:05 | 5:11 | #1 | Finished with 2/2 stored motes still in orb |
| Trial Finish (Bird Arrival) | 5:10 | 5:20 PB | #1 | 9s wait (5:11 to 5:20) for 3rd bird to reach Gurtob |

## 4. Route, Timing, Resource & Overlay Findings

- **All 6 configured hotspots fired cleanly** in `Route Hotspots Only` mode [Run #1].
- **Lap 3 unused motes**: Finished trial with 2/2 Wind Motes stored; sailed through green Fetid Pool at 4:55 trial time holding 1 unused mote because boosting stopped after `2383, 2950` [Run #1].
- **4 route waypoints pulled into hazards/rocks** [Run #1]:
  - Lap 1 North boost (`0:35` trial time) expired before clearing far side of northern Fetid Pool (`0:37`).
  - Lap 1 central stretch (`1:39` and `1:51`) clipped Fetid Pools before Rapid 1 and sailing north.
  - Lap 2 Orange beside Teal (`2:19`) routed over a 3x3 Fetid Pool east of Teal pillar while holding 1 mote.
  - Lap 2 Yellow around Yellow pillar (`3:31`) hugged pillar rock too closely, forcing a wider swing.
- **Top-left HUD collision**: `SailingHudOverlay` overlapped the native OSRS Jubbly Jive tracker in every frame [Run #1].
- **Misleading pool box**: `AUTO MOTE` magenta box drew over Fetid Pools (`1:39`, `2:19`, `4:55`) even though `Route Hotspots Only` disables Fetid Pool auto-release [Run #1].
- **Late final throw**: Final White toad thrown at `5:11` caused 9s bird arrival delay; throwing immediately at 14-tile max range saves ~5–8s [Run #1].

## 5. Prioritized Plugin Upgrade & Bugfix Backlog

Status tags: `OPEN (P0/P1/P2)`, `IMPLEMENTED (Pending Verification)`, `VERIFIED FIXED (Run #N)`, `DECLINED (Manual Preferred)`.

| ID | Priority | Status | Upgrade / Bugfix | Evidence & Target File |
|---|---|---|---|---|
| JJ-1 | P1 | IMPLEMENTED (Pending Verification) | Draw dashed 14-tile throw range ring around highlighted next pillar when auto-click is off, turning green in range | Run #1 (`5:11` -> `5:20`); commit `63247a2a63` (`SailingSceneOverlay.java`) |
| JJ-2 | P1 | IMPLEMENTED (Pending Verification) | Auto-dump remaining Wind Motes throughout Lap 3 final sprint zone after `2383, 2950` | Run #1 (`4:55`, 2/2 leftover motes; ~5–8s save); commit `126ade4d9c` (`SailingWindMoteController.java`, `SailingTrialRoutes.java`) |
| JJ-3 | P1 | IMPLEMENTED (Pending Verification) | Shift Lap 1 North boost west and nudge 4 central/Orange/Yellow waypoints away from Fetid Pools and pillar rock | Run #1 (`0:35`/`0:37`, `1:39`, `1:51`, `2:19`, `3:31`); commit `126ade4d9c` (`SailingTrialRoutes.java`) |
| JJ-4 | P2 | IMPLEMENTED (Pending Verification) | Optional `jubblyLap2SupplyShortcut` config toggle (default `false`) for direct boost shortcut from `(2274, 3005)` to Supply Boat | Run #1 (`3:15` with 2/2 motes; ~5s save); commit `126ade4d9c` (`SailingHelperConfig.java`, `SailingTrialRoutes.java`) |
| JJ-5 | P1 | IMPLEMENTED (Pending Verification) | `compactTrialHud` toggle (default `true`) showing racing-only HUD during trials without overlapping native tracker | Run #1 (all frames); commit `126ade4d9c` (`SailingHelperConfig.java`, `SailingHudOverlay.java`) |
| JJ-6 | P2 | IMPLEMENTED (Pending Verification) | Relabel/recolor Fetid Pool box to orange `DODGE POOL` when auto-release does not cover pools | Run #1 (`1:39`, `2:19`, `4:55`); commit `126ade4d9c` (`SailingSceneOverlay.java`) |
| JJ-7 | P2 | DECLINED (Manual Preferred) | Enable `Auto-Click Jubbly Flags and Toads` for instant max-range throws | Run #1 — user explicitly preferred manual throwing with JJ-1 range ring |

## 6. Watchlist for Next Video

- Verify JJ-1: 14-tile dashed range ring turns green cleanly in range and reduces final bird travel wait below 9s.
- Verify JJ-2: Lap 3 final sprint drains stored Wind Motes past `2383, 2950` (0 motes wasted at finish, `4:55` pool cleared boosted).
- Verify JJ-3: Nudged waypoints cleanly bypass the `0:37`, `1:39`, `1:51`, `2:19`, and `3:31` Fetid Pools and Yellow pillar rock.
- Verify JJ-4 (if toggled on): Lap 2 shortcut from `(2274, 3005)` works reliably with 2 motes and trims the `3:15 -> 4:13` split.
- Verify JJ-5 & JJ-6: Compact trial HUD leaves native OSRS tracker readable, and pools show orange `DODGE POOL` in `Route Hotspots Only` mode.
