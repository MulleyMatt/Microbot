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
- **Slayer Helm Right-Click Menu & Spawn Catalog (`RouteSlayerTaskState`, `RouteSlayerCatalog`)**:
  - `ItemVariationMapping.map(itemId) == ItemID.SLAYER_HELM` (`11864`) covers all 60 wearable/inventory Slayer helmet variants in `item_variations.json` (base, imbued, recolored, Araxyte, and hooded).
  - For worn equipment (`InterfaceID.WORNITEMS`), `entry.getWidget().getItemId()` is `-1`; read `entry.getWidget().getChild(1).getItemId()` instead (matches RuneLite `MenuEntrySwapperPlugin` / `ExaminePlugin`).
  - Read active Slayer task directly from client vars/DB tables without requiring `SlayerPlugin` to be enabled: `VarPlayerID.SLAYER_COUNT`, `VarPlayerID.SLAYER_TARGET` (`98` = boss task resolved via `VarbitID.SLAYER_TARGET_BOSSID` + `DBTableID.SlayerTaskSublist`), `VarPlayerID.SLAYER_AREA` (`DBTableID.SlayerArea`), `VarbitID.SLAYER_MASTER` (`7` = Krystilia), and `DBTableID.SlayerTask.COL_NAME_UPPERCASE` (fallback `COL_NAME_LOWERCASE`).
  - RuneLite `Menu` renders entries bottom-to-top: insert submenu entries in forward sorted order using `submenu.createMenuEntry(0)` inside `try/catch (IllegalStateException)`, and remove the parent entry with `client.getMenu().removeMenuEntry(parent)` if zero submenu items fit.
  - `npcs_locations.json` data quirks: Slayer Tower Basement (`3392..3455, 9920..9983`) is exported with plane `0` instead of actual plane `3` (`transports.tsv:2386`); several dungeon interiors (`Smoke Devil Dungeon`, `Kraken Cove`, `Morytania Spider Cave`, `Ancient Guthixian Temple`, `Poison Waste Dungeon`, `Sourhog Cave`, `Ruins of Tapoyauik`, `Evil Chicken's Lair`, and DK boss sub-coords in `Waterbirth Island Dungeon`) have 0 entrance edges in `shortestpath/*.tsv` and must be remapped to their connected entrance coordinates.

---

## 23. Mortimer Slayer Master & Task Choice UI

- **NPC & Slayer Master ID (`NpcID`, `VarbitID`, `SlayerPlugin`)**:
  - NPCs: `NpcID.SLAYER_MASTER_MORTIMER` (`4462`), `NpcID.SLAYER_MASTER_MORTIMER_VIS` (`16175`), `NpcID.MORTIMER_CUTSCENE` (`16294`).
  - Active master value in `VarbitID.SLAYER_MASTER` (`4067`): `MORTIMER_SLAYER_MASTER = 10` (defined in `SlayerPlugin.java`).
- **Task Choice Interface (`InterfaceID`)**:
  - Root group: `InterfaceID.SLAYER_TASK_CHOICE` (`236`).
  - Components (`InterfaceID.SlayerTaskChoice`): `INFINITY` (`0x00ec_0000`), `UNIVERSE` (`0x00ec_0001`), `FRAME` (`0x00ec_0002`), `CONTENT` (`0x00ec_0003`), `CLOSE_BUTTON` (`0x00ec_0004`).
- **VarPlayers (`VarPlayerID`)**:
  - `VarPlayerID.SLAYER_MODIFIERS` (`5719`)
  - `VarPlayerID.SLAYER_MORTIMER_TASKS_COMPLETED` (`5720`) — Mortimer's task streak/completed count.
- **Varbits (`VarbitID`) & Contiguous-Range Gotcha**:
  - Active modifier: `SLAYER_MODIFIER_ID` (`15776`), `SLAYER_MODIFIER_VALUE` (`15777`), `SLAYER_MODIFIER_NEGATIVE` (`15778`).
  - Stored modifier: `SLAYER_MODIFIER_ID_STORED` (`15780`), `SLAYER_MODIFIER_VALUE_STORED` (`15781`), `SLAYER_MODIFIER_NEGATIVE_STORED` (`15782`).
  - Mortimer block slots (2 slots only): `SLAYER_BLOCKED_MORTIMER_1` (`15783`), `SLAYER_BLOCKED_MORTIMER_2` (`15784`).
  - Task choice offer slots: `SLAYER_CHOOSE_ROLLED_MASTER` (`15786`), `SLAYER_CHOOSE_TASK_1` (`15799`), `SLAYER_CHOOSE_TASK_2` (`15801`), `SLAYER_CHOOSE_TASK_3` (`15802`), `SLAYER_CHOOSE_TASK_1_BOSS_ID` (`15803`), `SLAYER_CHOOSE_TASK_2_BOSS_ID` (`15787`), `SLAYER_CHOOSE_TASK_3_BOSS_ID` (`15788`).
  - Task choice modifiers: `SLAYER_CHOOSE_TASK_1_MODIFIER_ID` (`15789`), `SLAYER_CHOOSE_TASK_2_MODIFIER_ID` (`15790`), `SLAYER_CHOOSE_TASK_3_MODIFIER_ID` (`15791`), `SLAYER_CHOOSE_TASK_1_MODIFIER_VALUE` (`15792`), `SLAYER_CHOOSE_TASK_1_MODIFIER_NEGATIVE` (`15793`), `SLAYER_CHOOSE_TASK_2_MODIFIER_VALUE` (`15794`), `SLAYER_CHOOSE_TASK_2_MODIFIER_NEGATIVE` (`15795`), `SLAYER_CHOOSE_TASK_3_MODIFIER_VALUE` (`15797`), `SLAYER_CHOOSE_TASK_3_MODIFIER_NEGATIVE` (`15798`), `SLAYER_TASK_CHOICE_ROLLED_BY_PARTNER` (`15824`).
  - **Gotcha**: `VarbitID.XMAS24_INVITE_CHARLIE` (`15796`) and `VarbitID.XMAS24_INVITES` (`15800`) sit inside the `15789..15803` ID span — never iterate or check a contiguous varbit ID range; always reference explicit `VarbitID` constants.
- **DBTables (`DBTableID`)**:
  - `DBTableID.SlayerModifiers` (`ID = 131`, `COL_ID = 0`): `Row.SLAYER_MODIFIER_NONE = 7202`, `Row.SLAYER_MODIFIER_POINTS = 7203`, `Row.SLAYER_MODIFIER_QUANTITY = 7204`, `Row.SLAYER_MODIFIER_CLUES = 7205`, `Row.SLAYER_MODIFIER_SUPERIOR_CHANCE = 7206`, `Row.SLAYER_MODIFIER_XP_BOOST = 7207`.
  - `DBTableID.SlayerMasterTask.Row.MORTIMER_*` (`7172..7200`, 29 tasks from `MORTIMER_CRAWLINGHANDS` to `MORTIMER_HYDRAS`).
  - Newer `DBTableID.SlayerTask.Row` constants: `SLAYER_TARGET_CUSTODIANS` (`6340`), `SLAYER_TARGET_VENATORS` (`7201`), `SLAYER_TARGET_GRYPHONS` (`9414`), `SLAYER_TARGET_AQUANITES` (`9415`).
- **Milestones (by Mortimer tasks completed)**:
  - `0` tasks: Points & Quantity modifiers.
  - `15` tasks: Clues modifier.
  - `25` tasks: Superior unique drop rate modifier.
  - `40` tasks: Slayer XP% modifier.
  - `50` tasks: 3rd task choice slot.
