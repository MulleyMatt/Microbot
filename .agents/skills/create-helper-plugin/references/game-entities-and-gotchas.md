# Game Entities & Domain Gotchas (Routing Index)

Verified NPC, Object, Item, Animation, Spotanim, Varbit, VarPlayer, and Interface IDs are split into domain-scoped files under `references/entities/` so each file stays fast to load and well below single-read truncation limits.

| Domain File | Encounters & Topics |
|---|---|
| [`entities/bosses-dt2.md`](file:///c:/DEV/Microbot/.agents/skills/create-helper-plugin/references/entities/bosses-dt2.md) | Desert Treasure II bosses: Vardorvis, The Leviathan, Duke Sucellus, The Whisperer |
| [`entities/bosses-quests-and-wildy.md`](file:///c:/DEV/Microbot/.agents/skills/create-helper-plugin/references/entities/bosses-quests-and-wildy.md) | Phantom Muspah, Spindel & Venenatis, Wilderness Slayer & Anti-PK, While Guthix Sleeps / Tormented Demons, Mad Angel (Wyrmscraig / Ardeaglais) |
| [`entities/bosses-vampyrium.md`](file:///c:/DEV/Microbot/.agents/skills/create-helper-plugin/references/entities/bosses-vampyrium.md) | The Blood Moon Rises (MYQ6), Maggot King, Aranei Scout Rescue & Sangvesti Bank Chest |
| [`entities/raids-waves-and-delve.md`](file:///c:/DEV/Microbot/.agents/skills/create-helper-plugin/references/entities/raids-waves-and-delve.md) | Fortis Colosseum, Tombs of Amascut, Doom of Mokhaiotl, Chambers of Xeric & Great Olm |
| [`entities/skilling-and-sailing.md`](file:///c:/DEV/Microbot/.agents/skills/create-helper-plugin/references/entities/skilling-and-sailing.md) | Woodcutting & Redwoods, Farming & Herb Patches, Mage Training Arena & Lumbridge Hard Diary, Barbarian Fishing, Ardy Knight Thieving, Sailing 1-62 Helper |
| [`entities/ui-ge-and-navigation.md`](file:///c:/DEV/Microbot/.agents/skills/create-helper-plugin/references/entities/ui-ge-and-navigation.md) | Chat Filtering via CS2 & Logback, Grand Exchange Offer Setup & Numeric Prompt, Route Pathfinder / World Map / Minimap, Mortimer Slayer Master & Task Choice UI |

## Maintenance Rules

- Append newly verified IDs and encounter quirks to the matching domain file under `references/entities/` (always cross-verify against `runelite-api/src/main/java/net/runelite/api/gameval/*.java` first).
- When any domain file approaches ~25 KB, split out a new domain file under `references/entities/` and add it to the table above.
- Keep this root index short — do not append raw ID tables directly here.
