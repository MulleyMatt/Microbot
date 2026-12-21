# Chat, Grand Exchange, World Map & Navigation Entities

## 3. Chat Filtering via CS2 & Logback

- **ScriptCallbackEvent `"chatFilterCheck"`**:
  - Stack state:
    - `intStack[intStackSize - 3]`: Display flag (1 = show, 0 = hide).
    - `intStack[intStackSize - 2]`: `ChatMessageType` ordinal.
    - `intStack[intStackSize - 1]`: Unique `MessageNode` ID.
    - `objectStack[objectStackSize - 1]`: Message string.
  - Set `intStack[intStackSize - 3] = 0;` to hide.
- **Immediate Chat Refresh**:
  - Call `clientThread.invokeLater(client::refreshChat)` when filter settings change.
- **Logback Appender Filter**:
  - Pair CS2 filter with `GameChatAppender.addCustomFilter(Predicate<ILoggingEvent>)` to prevent blocked engine messages from filling the 100-message chat history ring buffer.

---

## 21. Grand Exchange Offer Setup & Numeric Prompt (`gefliphelper`)

- **Offer Setup & Overview Widgets (`net.runelite.api.gameval.InterfaceID`)**:
  - GE offers group: `InterfaceID.GE_OFFERS = 465`. Frame visibility check: `client.getWidget(InterfaceID.GE_OFFERS, 1)`.
  - Overview slots: `InterfaceID.GeOffers.INDEX_0` through `INDEX_7`.
  - Offer setup screen: `InterfaceID.GeOffers.SETUP`, confirm button `InterfaceID.GeOffers.SETUP_CONFIRM`.
  - Setup child buttons: child `7` = custom quantity (`...`), child `12` = custom price (`...`).
  - Item search results container: `InterfaceID.Chatbox.MES_LAYER_SCROLLCONTENTS` (dynamic children grouped in triples: `[i * 3]` container, `[i * 3 + 1]` name text widget, `[i * 3 + 2]` item icon widget with `getItemId()`).
- **GE VarPlayers, Varbits & Scripts**:
  - Selected item ID: `VarPlayerID.TRADINGPOST_SEARCH = 1151`.
  - Offer price: `VarPlayerID.GE_NEWOFFER_PRICE = 5753` (prefer `client.getVarpLongValue(...)` with fallback to `getVarpValue(...)`).
  - Offer quantity: `VarbitID.GE_NEWOFFER_QUANTITY = 4396`.
  - Offer type: `VarbitID.GE_NEWOFFER_TYPE = 4397` (`0` = Buy, `1` = Sell).
  - Setup build script: `ScriptID.GE_OFFERS_SETUP_BUILD = 779`; search script: `ScriptID.GE_ITEM_SEARCH = 752`; searchbox loaded script: `750`.
- **Numeric Chatbox Prompt Quick-Fill (`VarClientID` / `InterfaceID.Chatbox`)**:
  - Active numeric input mode: `client.getVarcIntValue(VarClientID.MESLAYERMODE) == 7`.
  - Prompt label: `InterfaceID.Chatbox.MES_TEXT` (contains `"price"` for price entry, `"how many"` / `"quantity"` for quantity entry).
  - Editable numeric field: `InterfaceID.Chatbox.MES_TEXT2` (update `VarClientID.MESLAYERINPUT` to digits string and `setText(digits + "*")` without pressing Enter).
  - When binding an AWT letter hotkey (such as `E`) to fill numeric input, read only a `volatile` state snapshot on the AWT thread and suppress both `keyPressed` and the immediately following `keyTyped` event so the hotkey letter never leaks into the chatbox.

---

## 22. Route Pathfinder, World Map & Minimap (`routepathfinder`)

- **Verified World Map & Minimap `InterfaceID` Constants (`net.runelite.api.gameval.InterfaceID`)**:
  - World Map root interface: `InterfaceID.WORLDMAP` (`595`).
  - Map viewport container (replaces legacy `ComponentID.WORLD_MAP_MAPVIEW`): `InterfaceID.Worldmap.MAP_CONTAINER` (`0x0253_0007`).
  - Overview inset (replaces `ComponentID.WORLD_MAP_OVERVIEW_MAP`): `InterfaceID.Worldmap.OVERVIEW_CONTAINER` (`0x0253_000a`).
  - Surface selector box (replaces `ComponentID.WORLD_MAP_SURFACE_SELECTOR`): `InterfaceID.Worldmap.MAPLIST_BOX_GRAPHIC0` (`0x0253_0022`).
  - Map list display (used to resolve viewed `WorldMapArea` via child `4`): `InterfaceID.Worldmap.MAPLIST_DISPLAY` (`0x0253_001a`).
  - Minimap draw widgets: Fixed `InterfaceID.Toplevel.MINIMAP` (`0x0224_0016`), Resizable classic `InterfaceID.ToplevelOsrsStretch.MINIMAP` (`0x00a1_001e`), Resizable modern `InterfaceID.ToplevelPreEoc.MINIMAP` (`0x00a4_001e`), toggled by `VarbitID.RESIZABLE_STONE_ARRANGEMENT` (`4607`).
- **Diary & Account Varbit/VarPlayer Gotchas**:
  - Karamja Hard diary completion varbit is `VarbitID.ATJUN_HARD_DONE` (`3611`), NOT `KARAMJA_DIARY_HARD_COMPLETE`. Karamja Elite is `VarbitID.KARAMJA_DIARY_ELITE_COMPLETE` (`4566`).
  - Quest Points varplayer is `VarPlayerID.QP` (`101`).
  - `net.runelite.api.Skill` includes `SAILING` (24 enum constants total); check `Skill.values()` dynamically for Max cape checks. `Skill.OVERALL` is a `@Deprecated public static final Skill OVERALL = null;` field, not an enum constant.
- **Side-Effect & Threading Pitfalls in `shortestpath`**:
  - `PathfinderConfig.hasChronicleCharges()` calls `Rs2Inventory.interact(ItemID.CHRONICLE, "Check charges")` / `Rs2Equipment.interact(...)` when Chronicle charges are unknown. Read `ItemChargeConfig.KEY_CHRONICLE` directly instead of calling `PathfinderConfig.refresh()` in draw-only helpers.
  - `PohPanel.createTransportsToPoh(...)` uses `.findFirst()` on `transportsMap`, which only connects the first origin tile entry for POH Fairy Ring / Spirit Tree networks. Iterate all unique destinations across `baseTransports` instead.
  - Always construct a fresh `PathfinderConfig` subclass per `Pathfinder.run()` because `Pathfinder` calls `config.refreshTeleports(start, ...)` which mutates `transports` / `transportsPacked` in-place.
