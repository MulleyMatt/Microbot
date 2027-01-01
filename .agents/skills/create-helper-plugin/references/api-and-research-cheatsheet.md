# API & Research Cheatsheet (Windows + RuneLite + Microbot)

Fast reference to prevent repeated shell-tool errors, vague web queries, and compile-breaking RuneLite API guesses during helper plugin creation.

---

## 1. Windows Workspace Search Commands (PowerShell 5.1)

- **`rg` (ripgrep) is NOT installed** on this machine. Never call `rg` — it always exits with code 1.
- **PowerShell 5.1 Command Chaining**: Never use `&&` or `||` — PowerShell 5.1 throws a parser error. Separate commands with `;` and check `$LASTEXITCODE`.
- **Use `git grep` with ALL Flags Before Pattern & Paths**: Placing `-A`, `-B`, `-C`, or `-E` after the pattern fails with `fatal: option '-A' must come before non-option arguments`. Always copy this exact order, and target the entire `gameval/` directory (never only `ObjectID1.java`, because RuneLite splits object IDs across both `ObjectID.java` and `ObjectID1.java`):
  ```powershell
  git grep -n -E -A 20 "PATTERN_A|PATTERN_B" runelite-api/src/main/java/net/runelite/api/gameval/
  ```
- **Quote Hyphenated PowerShell Hashtable Keys**: Unquoted `@{ User-Agent = ... }` throws a PowerShell `ParserError`. Always quote hyphenated keys:
  ```powershell
  $headers = @{"User-Agent"="MicrobotHelperResearch/1.0"}
  ```
- **Do Not Pipe Truncated Step Output Files Directly into `ConvertFrom-Json`**: Saved tool output files under `.system_generated/steps/*/output.txt` begin with `Command exited with code 0.` header lines. Write JSON directly to a scratch file or strip header lines before calling `ConvertFrom-Json`.
- **Avoid Linux multi-path `ls`**: In PowerShell, `ls path1 path2` fails with a positional parameter error. Use `Get-ChildItem path1, path2` (comma-separated).
- **Avoid `Select-String -Recurse`**: PowerShell's `Select-String` has no `-Recurse` parameter. Pipe `Get-ChildItem -Recurse -Filter *.java | Select-String -Pattern "..."` or use `git grep`.

---

## 2. Microbot-Hub Community Prior Art Lookup

Before building a new plugin from scratch—or when adding a **new boss mechanic or micro-assist pattern** to an existing plugin—search `chsami/Microbot-Hub` using the [`search-microbot-hub`](file:///c:/DEV/Microbot/.agents/skills/search-microbot-hub/SKILL.md) skill for verified mechanics, entity/projectile/animation IDs, tick timings, and event hooks:

```powershell
powershell -ExecutionPolicy Bypass -File .agents/skills/search-microbot-hub/scripts/search-hub.ps1 -Action search -Query "<boss or skill keywords>"
powershell -ExecutionPolicy Bypass -File .agents/skills/search-microbot-hub/scripts/search-hub.ps1 -Action files -Package "<PackageName>"
powershell -ExecutionPolicy Bypass -File .agents/skills/search-microbot-hub/scripts/search-hub.ps1 -Action fetch -Path "<repo/file/path.java>" -Pattern "@Subscribe|Projectile|Animation|SpotAnim|Varbit|ID" -ContextLines 2
```

- **Reference-Only Guardrail**: Never copy full automation loops (`Script`, `Rs2Walker`, automated `Rs2Npc.interact` / `Rs2GameObject.interact` / `Rs2Bank` / `Rs2GrandExchange`, or static sleeps) unless the user explicitly requests them.
- **No Blind Trust**: Always cross-verify extracted IDs against local `runelite-api/src/main/java/net/runelite/api/gameval/*.java` and replace deprecated community API calls with Section 4 below.

---

## 3. OSRS Wiki Structured Research

General web searches often return vague summaries that omit tick timings, tile dimensions, or variant HP caps. **ALWAYS** send a custom `User-Agent` header on every request to `oldschool.runescape.wiki` (both MediaWiki API queries and wiki image/file downloads — requests without a custom `User-Agent`, such as default `WebClient`, return HTTP `403 Forbidden`):

```powershell
Invoke-RestMethod -Headers @{"User-Agent"="MicrobotHelperResearch/1.0"} "https://oldschool.runescape.wiki/api.php?action=parse&page=Vardorvis/Strategies&prop=wikitext&format=json"
```

Always cross-verify every NPC, Object, Item, Animation, Spotanim, Varbit, and Interface ID against local files in `runelite-api/src/main/java/net/runelite/api/gameval/*.java` before writing Java code.

---

## 4. Verified RuneLite & Microbot API Gotchas

| Topic | Do NOT Use (Fails / Deprecated) | Use Instead (Verified Current API) |
|---|---|---|
| Skill sprites | Assuming everything is in `SpriteID.Staticons` (`SLAYER`, `HUNTER`, `FARMING`, `CONSTRUCTION` fail to compile) | Check `SpriteID.java` via `git grep` — newer/member skills are in `SpriteID.Staticons2` (e.g. `SpriteID.Staticons2.SLAYER`) |
| Boss 25x25 sprites | Guessing `SpriteID.IconBoss.<BOSS>` (does not exist) | Use `SpriteID.IconBoss25x25.<BOSS>` (e.g. `SpriteID.IconBoss25x25.MAD_ANGEL = 8359`) |
| Death Charge & Thralls | Assuming Death Charge is Magic 50 or guessing thrall runes | `MagicAction.DEATH_CHARGE` requires Magic `80`; Superior Thrall (`57`) uses Earth/Death/Cosmic, Lesser Thrall (`38`) uses Air/Mind/Cosmic (see `Rs2Thrall.java`) |
| `Runes` varbit ID | `Runes.FIRE.getVarbitId()` (does not exist) | `Runes.FIRE.getId()`, `Runes.FIRE.getItemId()`, `Runes.byVarbitId(int)`, `Runes.getComboRunes(Runes)`, `rune.providesRune(target)` |
| Rune Pouch varbits | Guessing names | `net.runelite.api.gameval.VarbitID.RUNE_POUCH_TYPE_1..4` (`29, 1622, 1623, 14285`) and `RUNE_POUCH_QUANTITY_1..4` (`1624, 1625, 1626, 14286`) — or call `HelperRunePouchUtil` |
| Bank mirror check | `Rs2Bank.getBankItemCache() != null` (removed) | `Rs2Bank.hasBankMirrorSnapshot()` |
| Item containers | `net.runelite.api.InventoryID.INVENTORY` / `EQUIPMENT` (deprecated) | `net.runelite.api.gameval.InventoryID.INV` (`93`), `InventoryID.WORN` (`94`), `InventoryID.BANK` (`95`) with `client.getItemContainer(int)` |
| Inventory widget | `ComponentID.INVENTORY_CONTAINER` (deprecated) | `InterfaceID.Inventory.ITEMS` |
| Actor spotanims | `actor.getGraphic()` (deprecated; misses secondary spotanims) | `actor.hasSpotAnim(int spotAnimId)` |
| Instanced arenas | Raw `npc.getWorldLocation()` / `player.getWorldLocation()` | Convert instance -> template via `WorldPoint.fromLocalInstance(client, localPoint)`; convert template -> active instance via `WorldPoint.toLocalInstance(client.getTopLevelWorldView(), templatePoint)` |
| Boss overheads | Deprecated `getHeadIcon()` | `npc.getOverheadSpriteIds()` (handle combined `HeadIcon` ordinals like `RANGE_MAGE` and multi-entry arrays) |
| Modifier keys | Guessing AWT constants | `client.isKeyPressed(KeyCode.KC_SHIFT)` / `KeyCode.KC_CONTROL` inside `onPostMenuSort` |
| Offensive prayers | Hardcoding `PIETY` / `RIGOUR` / `AUGURY` | `Rs2Prayer.getBestMeleePrayer()`, `Rs2Prayer.getBestRangePrayer()`, `Rs2Prayer.getBestMagePrayer()` |
| Bank / GE filter lifecycle | Calling `bankInterface.init()/destroy()` or `geInterface.init()/destroy()` directly inside `startUp()`/`shutDown()` (runs on Swing EDT and throws `IllegalStateException: must be called on client thread`) | Defer inside `clientThread.invokeLater(() -> { ... })` and guard `init()` with `bankInterface.isBankOpen()` / `geInterface.isAtGrandExchange()` |
| Overlay item lookups | Calling `client.getItemDefinition(itemId)` inside `Overlay.render(...)` | Cache weapon names and inventory item IDs on the client thread (`onItemContainerChanged` / `onGameTick`) and read cached sets/strings in overlays |
| `ObjectID` two-file split | Searching only `ObjectID1.java` (misses objects in `ObjectID.java`, such as Linen sails `29506`) | Always `git grep` across the entire `runelite-api/src/main/java/net/runelite/api/gameval/` directory (or both `ObjectID.java` and `ObjectID1.java`) |
| `ClientThread.invokeLater` overload trap | Passing a single-expression lambda returning `boolean` (`clientThread.invokeLater(() -> applyQuickFill(v))`), which binds to `BooleanSupplier` and retries every client tick forever when `false` | Wrap `boolean`-returning calls in a block lambda so Java binds to `Runnable`: `clientThread.invokeLater(() -> { applyQuickFill(v); })` |
| Detached dynamic child widgets | Checking only `widget.getParent() != null` after OSRS clears a chatbox or interface container | Verify the widget is still an element of `parent.getDynamicChildren()` before reusing or mutating it |
| Bundled Gson parsing | `JsonParser.parseString(json)` (fails to compile on RuneLite's older Gson dependency) | Use `new JsonParser().parse(json)` or `Gson.fromJson(...)` |
| GE offer prices | Assigning `GrandExchangeOffer.getPrice()` directly to `int` (lossy conversion from `long`) | Store prices as `long` and read `VarPlayerID.GE_NEWOFFER_PRICE` with `client.getVarpLongValue(...)` |
| Graphics objects deque | Importing `java.util.Deque` for `worldView.getGraphicsObjects()` | Use `net.runelite.api.Deque<GraphicsObject>` |
| `NewMenuEntry` opcode in tests | Calling `entry.getOpcode()` (does not exist) | Call `entry.getType()` and compare against `MenuAction` (e.g., `assertEquals(MenuAction.CC_OP, entry.getType())`) |
| Non-obvious `ItemID` / `VarbitID` names | Guessing `ItemID.FIRE_CAPE`, `ItemID.RUNE_POUCH`, `ItemID.BANDOS_TASSETS`, `ItemID.BURNING_CLAWS`, `ItemID.ANCIENT_MACE`, or `VarbitID.KARAMJA_DIARY_HARD_COMPLETE` | Verify via `git grep` in `gameval/`: `ItemID.TZHAAR_CAPE_FIRE`, `ItemID.BH_RUNE_POUCH`, `ItemID.BANDOS_SKIRT` (`11834`), `ItemID.BONE_CLAWS` (`29577`), `ItemID.ANCIENT_GOBLIN_MACE` (`11061`), `VarbitID.ATJUN_HARD_DONE` (`3611`) |

### Verified Repo Paths & Test Classes (Do Not Guess)

- **`Rs2SoundAlert`**: `runelite-client/src/main/java/net/runelite/client/plugins/microbot/util/sound/Rs2SoundAlert.java` (NOT `util/misc/`).
- **`MagicAction` (spell level/XP catalog)**: `runelite-client/src/main/java/net/runelite/client/plugins/skillcalculator/skills/MagicAction.java` (NOT `microbot/util/magic/`).
- **My Plugins UI regression test**: `net.runelite.client.plugins.microbot.ui.MicrobotPluginListPanelModeTest` (NOT `net.runelite.client.plugins.microbot.MicrobotPluginListPanelModeTest`).
- **Shared `helpercommon` tests**: `net.runelite.client.plugins.microbot.helpercommon.*`.

---

## 5. Live-Game Bug Triage & Media Analysis (Video & Screenshots)

When the user uploads gameplay `.mp4` clips, gear/inventory screenshots, or click-timing logs:

- **Direct Video Frame Extraction**: Local `python` has `cv2` (OpenCV) and `PIL` (Pillow) installed (no need to probe for `imageio`). Extract frames and zoomed UI crops directly into `<Artifact Directory Path>/scratch/` (never write scratch images inside `c:\DEV\Microbot`), then inspect them with `read_file`:
  ```powershell
  python -c "import cv2, os; from PIL import Image; cap = cv2.VideoCapture(r'PATH_TO_MP4'); out = r'ARTIFACT_DIR\scratch'; os.makedirs(out, exist_ok=True); [Image.fromarray(cv2.cvtColor(cap.read()[1], cv2.COLOR_BGR2RGB)).save(f'{out}/f_{i:04d}.png') for i in range(0, int(cap.get(cv2.CAP_PROP_FRAME_COUNT))) if cap.set(cv2.CAP_PROP_POS_FRAMES, i) and i % 10 == 0]"
  ```
- **Check Compass Orientation on Tile/Directional Bugs**: Always crop and inspect the minimap compass alongside the arena tiles when diagnosing safe-tile or directional dodge bugs — camera rotation easily hides inverted East/West or Left/Right boss-relative assumptions.
- **Crop HUD, Prayer Tab, and Config Panels**: Crop the helper HUD box and prayer tab across consecutive frames (`0.3-0.4s` spacing) to catch rapid prayer flicker, stuck phases, or stale target indicators.
- **Inspect Uploaded Screenshots Carefully**: Check gear screenshots for secondary switch items (capes, offhands/defenders, Ava's assembler) and check click-recorder screenshots for mean, standard deviation, min/max bounds, and outlier hesitation pauses.
