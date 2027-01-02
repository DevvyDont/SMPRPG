# Codebase audit (January 2027)

What a full review of the plugin found, as evidence for [`roadmap.md`](roadmap.md). Delete entries as they are fixed.

**How sure we are**

- **Ran**: reproduced on a test server.
- **Checked**: two separate readings of the code agree.
- **Traced**: one reviewer followed it through the code. Confirm it before fixing.
- **Suspected**: needs a test to settle it.

**Coverage.** Services, menu base classes, combat, market, recipes, stations, mob bases, custom goals and build files were read
closely. Most individual item blueprints, sea creatures, reforges and enchantments were sampled or scanned by script, so more
small bugs are likely there.

Paths are relative to `src/main/java/xyz/devvydont/smprpg/`. The fix column refers to roadmap milestones.

## Size

| | Files | Lines |
|---|---|---|
| Java | 565 | 46,134 |
| Kotlin | 1,038 | 83,324 |

At the time there were no unit tests and about 155 compiler warnings. Now there are both unit tests and a
[smoke test](testing.md), and warnings fail the build.

## The main structural problems

1. **Content is code.** One ore touches 8-9 places, and the metal gear sets took 219 nearly identical files until M4, which is moving them into data. Mob numbers live in
   at least seven places and 31 items have sell prices in both code and YAML, where the YAML price is ignored. This slows new
   content, blocks balance tools and blocks the wiki. It is also why there is so much Java.
2. **Menus allowed normal clicks unless told otherwise.** Fixed in M3: every click is blocked unless a menu lists the slot as
   an item slot, and items go back to the player when the menu closes.
3. **Damage had no single path.** Fixed in M2: see [`adding-content.md`](adding-content.md#damage).
4. **Nothing owned startup and cleanup.** Fixed in M2 with `Lifecycle`.
5. **Loading a mob was treated like spawning it.** Fixed in M2: see [`adding-content.md`](adding-content.md#mob).

## Item and money bugs

| Problem | Where | Confidence | Fix |
|---|---|---|---|
| Buying from a well-stocked bazaar and using `/sell` makes a profit | `market/bazaar` | Traced | M5 |
| Market trades ignore failed payments, and can half-complete in a crash | `market/auction/AuctionManager.kt:107` and others | Traced | M5 |
| Old auctions are never removed, and the whole file is rewritten every minute | `market` | Traced | M5 |

Drill items are disabled, so nobody can open the drill menu yet. It no longer loses or copies parts, but that is untested, and it
still accepts a drill head in the base slot. Both are for M4, which brings drills back.

## Gameplay bugs

| Problem | Where | Confidence | Fix |
|---|---|---|---|
| Custom mob goals run at half speed | Paper's goal wrapper updates every second tick | Checked | M6 |
| Low-level players can use any sword at full strength | `services/ItemService.kt:1687` | Checked | M4 |
| Loot chests never include loot added in code | `services/LootService.kt:189` | Checked | M5 |
| Damage Aura and Sonic Smash use other abilities' damage numbers | `DamageAuraAbilityHandler.kt:106` | Checked (Damage Aura) | M4 |
| Unloading the ender dragon forces its dying phase | `LeveledDragon.java:116` | Traced | M6 |
| Tin and titanium hatchets list woodcutting fortune twice and randomly keep one. The first should be mining speed | `TinHatchet.kt`, `TitaniumHatchet.kt` | Checked | M4 |
| The silver shovel counts as a generic tool instead of a shovel, which changes what enchantments and reforges fit | `SilverShovel.kt` | Checked | M4 |
| The tin bow only works in the main hand, unlike every other bow | `TinBow.kt` | Checked | M4 |
| The cobalt hatchet's 45 damage was copied from the tungsten set. With its own sword's damage it would be 35 | `items/sets/cobalt.yml` | Checked | M4, needs a decision |
| Infinity armor lists knockback resistance twice and randomly keeps one | `sets/infinity` | Checked | M4 |
| 17 enchantments are unfinished and have no recipe | `recipes/enchanting` | Traced | Any time |
| Shulkers, frostbites, sulfur cubes and giants have no mob class, so no mob types or drops of ours | `services/EntityService.kt` | Checked | M6 |
| Slayer quests get stuck if the boss disappears | `services/SlayerService.kt` | Traced | M6 |
| Dying during a slayer quest leaves its timer running, and dying in the countdown still spawns the boss | `services/SlayerService.kt` | Traced | M6 |
| Warlock spells aim using map position, and mix up degrees and radians | `IllagerWarlockSpellGoal.kt:306` | Traced | M6 |

## Access, crashes and cost

| Problem | Where | Confidence | Fix |
|---|---|---|---|
| Vanilla spawns are canceled even when the custom mob limit is reached | `services/EntityService.kt:645` | Checked | M6 |
| Renaming a mob breaks saved spawners that use it | `SpawnableEntity:77` | Traced | M6 |
| Furnaces and campfires search every recipe each tick | `listeners/crafting/CustomFurnaceController.kt` | Traced | M5 |
| Item data is fully rebuilt on every click, block break and hit | `services/ItemService.kt:1366` | Checked | M4 |
| Mob deaths build every possible drop before rolling any | `services/DropsService.kt:576` | Checked | M5 |

The cost of the slow paths hasn't been measured. Profile with spark before optimising beyond the fixes above.

## Seen in test logs, cause unknown

- A chest placed during world generation was replaced by grimstone ore rock (`craftengine:custom_4`), logging an error.
- A few `unsafe terrain read during worldgen` errors appeared in some new worlds.

## Unused code and files

The unused code, `pom.xml` and the resource pack entries that pointed to missing models are gone. Still open:

- Up to 231 textures look unused. Some may belong to planned content, so decide on each one before deleting it.

These look unused but must stay:

- Unfinished content: the drill system (25 part and fuel classes, no drill yet), `ShardStrikeSpellScroll`, and
  `RareItemDropPreventionListener`, which is switched off because it could delete items.
- 22 CraftEngine images in `run/plugins/CraftEngine/resources/internal` that are copies from its jar. CraftEngine doesn't recreate
  them when the rest of that folder exists, so the recipe browser would lose its textures.

## Worth keeping and copying

- `recipe/core`: loads data files, explains what is wrong with each, and reloads live. The model for items, blocks and mobs.
- `BalanceStore` and `MarketDataStore`: safe saving.
- `CustomFurnaceController`: one central driver instead of a listener per block.
- The anvil operations: pure logic separate from the menu.
- Fishing requirements: each one both checks itself and describes itself, which suits data-driven loot and a wiki.
- `ItemBrowserCache` and the search package: a good base for the wiki.
- `BossSidebar`, and the single stat curve in `EntityConfiguration`.
