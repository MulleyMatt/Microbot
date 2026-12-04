# API & Research Cheatsheet (Windows + RuneLite + Microbot)

Fast reference to prevent repeated shell-tool errors, vague web queries, and compile-breaking RuneLite API guesses during helper plugin creation.

---

## 1. Windows Workspace Search Commands

- **`rg` (ripgrep) is NOT installed** on this machine. Never call `rg` — it always exits with code 1.
- **Use `git grep`** for fast, cross-platform code and GameVal lookups:
  ```powershell
  git grep -n -E "VARDORVIS|STRANGLE" runelite-api/src/main/java/net/runelite/api/gameval/
  ```
- **Avoid Linux multi-path `ls`**: In PowerShell, `ls path1 path2` fails with a positional parameter error. Use `Get-ChildItem path1, path2` (comma-separated).
- **Avoid `Select-String -Recurse`**: PowerShell's `Select-String` has no `-Recurse` parameter. Pipe `Get-ChildItem -Recurse -Filter *.java | Select-String -Pattern "..."` or use `git grep`.

---

## 2. Microbot-Hub Community Prior Art Lookup

Before building a new plugin from scratch, search `chsami/Microbot-Hub` using the [`search-microbot-hub`](file:///c:/DEV/Microbot/.agents/skills/search-microbot-hub/SKILL.md) skill for verified mechanics, entity/projectile/animation IDs, tick timings, and event hooks:

```powershell
powershell -ExecutionPolicy Bypass -File .agents/skills/search-microbot-hub/scripts/search-hub.ps1 -Action search -Query "<boss or skill keywords>"
powershell -ExecutionPolicy Bypass -File .agents/skills/search-microbot-hub/scripts/search-hub.ps1 -Action files -Package "<PackageName>"
powershell -ExecutionPolicy Bypass -File .agents/skills/search-microbot-hub/scripts/search-hub.ps1 -Action fetch -Path "<repo/file/path.java>" -Pattern "@Subscribe|Projectile|Animation|SpotAnim|Varbit|ID" -ContextLines 2
```

- **Reference-Only Guardrail**: Never copy full automation loops (`Script`, `Rs2Walker`, automated `Rs2Npc.interact` / `Rs2GameObject.interact` / `Rs2Bank` / `Rs2GrandExchange`, or static sleeps) unless the user explicitly requests them.
- **No Blind Trust**: Always cross-verify extracted IDs against local `runelite-api/src/main/java/net/runelite/api/gameval/*.java` and replace deprecated community API calls with Section 4 below.

---

## 3. OSRS Wiki Structured Research

General web searches often return vague summaries that omit tick timings, tile dimensions, or variant HP caps. Query the OSRS Wiki MediaWiki Parse API directly with a custom `User-Agent`:

```powershell
Invoke-RestMethod -Headers @{"User-Agent"="MicrobotHelperResearch/1.0"} "https://oldschool.runescape.wiki/api.php?action=parse&page=Vardorvis/Strategies&prop=wikitext&format=json"
```

Always cross-verify every NPC, Object, Item, Animation, Spotanim, Varbit, and Interface ID against local files in `runelite-api/src/main/java/net/runelite/api/gameval/*.java` before writing Java code.

---

## 4. Verified RuneLite & Microbot API Gotchas

| Topic | Do NOT Use (Fails / Deprecated) | Use Instead (Verified Current API) |
|---|---|---|
| Skill sprites | Assuming everything is in `SpriteID.Staticons` (`SLAYER`, `HUNTER`, `FARMING`, `CONSTRUCTION` fail to compile) | Check `SpriteID.java` via `git grep` — newer/member skills are in `SpriteID.Staticons2` (e.g. `SpriteID.Staticons2.SLAYER`) |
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
