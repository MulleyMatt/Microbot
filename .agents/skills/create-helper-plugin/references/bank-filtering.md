# Bank Filtering & Search Callback System

This guide explains how to inject custom item filters directly into the RuneLite bank interface using native CS2 callbacks without having to manually reposition or reconstruct bank widgets.

---

## 1. The 3 Native CS2 Callbacks

RuneLite exposes three callbacks via `ScriptCallbackEvent` that drive the bank's internal layout engine:

| Event Name | Script Source | Role & Implementation |
|---|---|---|
| `"bankBuildTab"` | Script 277 (`BankMainBuild.rs2asm`) | When filtering is active, set `intStack[intStackSize - 1] = 1`. This puts the bank into single-tab filter mode (`iload 42 = 1`). |
| `"getSearchingTagTab"` | Script 276 (`TriggerBankLayout.rs2asm`) | When filtering is active, set `intStack[intStackSize - 1] = 1`. This signals that custom tag search is active and tells the bank to evaluate all items across tabs. |
| `"bankSearchFilter"` | Script 279 (`BankSearchFilter.rs2asm`) | Fired for each bank slot. Item ID is at `intStack[intStackSize - 1]`. Set `intStack[intStackSize - 2] = 1` to show the item, or `0` to hide it (`cc_sethide 1`). |

When an item is hidden with `0`, the client automatically packs all remaining matching items into clean contiguous rows with proper scrollbar height.

---

## 2. EventBus Priority

Always register `ScriptCallbackEvent` with priority `-1`:
```java
@Subscribe(priority = -1)
public void onScriptCallbackEvent(ScriptCallbackEvent event) {
    ...
}
```
Priority `-1` ensures your filter runs after default-priority plugins (such as BankTags), guaranteeing that your filter state takes precedence.

---

## 3. Dynamic Bank Layout & Widget Injection

### Triggering Layout Updates
Whenever items are withdrawn or deposited, call `bankSearch.layoutBank()` on the `ClientThread`:
```java
clientThread.invokeLater(bankSearch::layoutBank);
```

### Bank Universe Button Injection & Dynamic Slot Allocation
To avoid overlapping other active helper plugins on `InterfaceID.Bankmain.UNIVERSE` (`y = 5`, `25x25`):
- **Preferred Default**: Use `HelperBankFilterBar` (`net.runelite.client.plugins.microbot.helpercommon`), which calls `HelperButtonSlotAllocator.findBankButtonX(parent, buttonBackgroundWidget, iconWidget)` at runtime to automatically pick the rightmost unoccupied `25x25` slot (`380`, `350`, `320`, `290`, ...) without colliding with Quest Helper (`408`) or any other loaded helper plugin.
- **Sprites**: `SpriteID.Miscgraphics3.UNKNOWN_BUTTON_SQUARE_SMALL` and `UNKNOWN_BUTTON_SQUARE_SMALL_SELECTED`.

#### Bank Header Button Allocation (`y = 5`, `25x25`)
| X Position | Plugin / Owner | Notes |
|---|---|---|
| `408` | Quest Helper | Built-in RuneLite/Microbot plugin |
| Dynamic (`380, 350, 320, ...`) | Herb Run, MTA, Spindel, WGS, Tormented Demons, Vardorvis, and all new plugins | All custom helpers now use `HelperBankFilterBar` + `HelperButtonSlotAllocator` to scan `parent.getDynamicChildren()` and claim the rightmost free slot at runtime |

### Title Bar Customization & Live Refresh
On `ScriptPreFired`:
- `ScriptID.BANKMAIN_FINISHBUILDING`: set `InterfaceID.Bankmain.TITLE` text while active.
- `ScriptID.BANKMAIN_SEARCH_TOGGLE`: close filter when the user clicks the native search button.
On `ScriptPostFired` (`ScriptID.BANKMAIN_SEARCHING`): set `intStack[intStackSize - 1] = 1` when active.
On `MenuOptionClicked`: close filter when the user clicks `"View tab"`, `"View all items"`, `"View tag tab"`, or `"Potion store"`.
On `ItemContainerChanged` (`InventoryID.INV` / `InventoryID.BANK`): recompute missing IDs, auto-close if empty, or call `clientThread.invokeLater(bankSearch::layoutBank)`.
