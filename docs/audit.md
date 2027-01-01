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

There are no unit tests, only the [smoke test](testing.md), and about 155 compiler warnings against a stated goal of zero.

## The main structural problems

1. **Content is code.** One ore touches 8-9 places, and 14 metal gear sets take 219 nearly identical files. Mob numbers live in
   at least seven places and 31 items have sell prices in both code and YAML, where the YAML price is ignored. This slows new
   content, blocks balance tools and blocks the wiki. It is also why there is so much Java.
2. **Menus allow normal clicks unless told otherwise.** Double-clicks, drags and offhand swaps are now blocked for every menu,
   but each one must still remember to block clicks on its own buttons and to return items.
3. **Damage has no single path.** About a dozen listeners change it at different priorities, some after the damage popup has been
   shown. The boss damage cap runs before crits and enchantments, so they bypass it.
4. **Nothing owns startup and cleanup.** There are at least five ways to register a listener. Some listeners are never
   removed.
5. **Loading a mob is treated like spawning it.** Every chunk load heals it, and resets custom mobs to their default level.

## Item and money bugs

| Problem | Where | Confidence | Fix |
|---|---|---|---|
| Buying from a well-stocked bazaar and using `/sell` makes a profit | `market/bazaar` | Traced | M5 |
| Market trades ignore failed payments, and can half-complete in a crash | `market/auction/AuctionManager.kt:107` and others | Traced | M5 |
| Old auctions are never removed, and the whole file is rewritten every minute | `market` | Traced | M5 |
| Removing a drill part throws an error and may duplicate it | `gui/items/MenuModularToolModify.java:57` | Suspected | M4 |

## Gameplay bugs

| Problem | Where | Confidence | Fix |
|---|---|---|---|
| Custom mob goals run at half speed | Paper's goal wrapper updates every second tick | Checked | M6 |
| Chunk loads heal mobs, and reset the level of custom ones | `entity/base/LeveledEntity.java:156` | Checked | M2 |
| Low-level players can use any sword at full strength | `services/ItemService.kt:1687` | Checked | M4 |
| Loot chests never include loot added in code | `services/LootService.kt:189` | Checked | M5 |
| Damage Aura and Sonic Smash use other abilities' damage numbers | `DamageAuraAbilityHandler.kt:106` | Checked (Damage Aura) | M4 |
| The cutting board ignores a recipe's required tool | `block/entity` | Traced | M3 |
| Unloading the ender dragon forces its dying phase | `LeveledDragon.java:116` | Traced | M6 |
| 17 enchantments are unfinished and have no recipe | `recipes/enchanting` | Traced | Any time |
| Slayer quests get stuck if the boss disappears | `services/SlayerService.kt:166` | Traced | M6 |
| Warlock spells aim using map position, and mix up degrees and radians | `IllagerWarlockSpellGoal.kt:306` | Traced | M6 |
| Mana may reset when changing dimension | `LeveledPlayer.java` | Suspected | M2 |

## Access, crashes and cost

| Problem | Where | Confidence | Fix |
|---|---|---|---|
| Any player can use `/wardrobe <player>` on someone else | `commands` | Traced | Decide |
| Mob setup runs twice for some spawns | `services/EntityService.kt:654` | Checked | M2 |
| Vanilla spawns are canceled even when the custom mob limit is reached | `services/EntityService.kt:645` | Checked | M6 |
| Renaming a mob breaks saved spawners that use it | `SpawnableEntity:77` | Traced | M6 |
| Furnaces and campfires search every recipe each tick | `listeners/crafting/CustomFurnaceController.kt` | Traced | M5 |
| Item data is fully rebuilt on every click, block break and hit | `services/ItemService.kt:1366` | Checked | M4 |
| Every custom attribute read decodes the entity's whole attribute store | `services/AttributeService.kt:122` | Checked | M2 |
| Mob deaths build every possible drop before rolling any | `services/DropsService.kt:576` | Checked | M5 |

The cost of the slow paths hasn't been measured. Profile with spark before optimising beyond the fixes above.

## Seen in test logs, cause unknown

- A chest placed during world generation was replaced by grimstone ore rock (`craftengine:custom_4`), logging an error.
- A few `unsafe terrain read during worldgen` errors appeared in some new worlds.

## Unused code and files

- `pom.xml`, `gui/sample`, `functions/SMPRPGFunctions.kt`, `SMPRPGBlockEntityTypes.kt`, `ShamblingNMSEntity`, `SlayerCreature`,
  `LeveledWaterAnimal`, `BlockSpawnCondition`, several `util` helpers and a handful of items.
- About 70 resource pack entries that point to missing models, and up to 231 textures that look unused.
- 23 CraftEngine files in git that are unmodified copies from its jar.

Not unused: the drill system (25 part and fuel classes, no drill yet) is unfinished content that we plan to complete.

Scripts can't see ids built at runtime, so check each one before deleting.

## Worth keeping and copying

- `recipe/core`: loads data files, explains what is wrong with each, and reloads live. The model for items, blocks and mobs.
- `BalanceStore` and `MarketDataStore`: safe saving.
- `CustomFurnaceController`: one central driver instead of a listener per block.
- The anvil operations: pure logic separate from the menu.
- Fishing requirements: each one both checks itself and describes itself, which suits data-driven loot and a wiki.
- `ItemBrowserCache` and the search package: a good base for the wiki.
- `BossSidebar`, and the single stat curve in `EntityConfiguration`.
