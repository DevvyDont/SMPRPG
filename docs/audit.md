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

There are no tests, and 155 compiler warnings against a stated goal of zero.

## The main structural problems

1. **Content is code.** One ore touches 8-9 places, and 14 metal gear sets take 219 nearly identical files. Mob numbers live in
   at least seven places and 31 items have sell prices in both code and YAML, where the YAML price is ignored. This slows new
   content, blocks balance tools and blocks the wiki. It is also why there is so much Java.
2. **Menus allow every click unless told otherwise.** Each menu must remember to block double-clicks, drags and offhand swaps,
   and to return items. Most miss at least one.
3. **Damage has no single path.** About a dozen listeners change it at different priorities, some after the damage popup has been
   shown. The boss damage cap runs before crits and enchantments, so they bypass it.
4. **Nothing owns startup and cleanup.** There are at least five ways to register a listener. Some listeners are registered
   twice and others never removed.
5. **Loading a mob is treated like spawning it.** Every chunk load resets its level and heals it.

## Item and money bugs

| Problem | Where | Confidence | Fix |
|---|---|---|---|
| Double-clicking in the crafting table copies the result without using ingredients | `gui/crafting/MenuCraftingTable.kt:211` | Ran | M1 |
| The compressor menu has the same flaw | `gui/**/MenuCompressor.kt:34` | Traced | M1 |
| Shift-clicking scrolls in the enchanting table duplicates them | `gui/enchantments/MenuEnchantingTable.kt:536` | Checked | M1 |
| Freezers never save their contents | `block/entity/FreezerBlockEntityController.kt:113` | Checked | M1 |
| A freezer adds to whatever is in the output slot, even a different item | `FreezerBlockEntityController.kt:351` | Checked | M1 |
| Items in open menus are lost on server stop, and on death | `SMPRPG.kt:185`, `gui/base/MenuBase.kt` | Traced | M3 |
| Dragging items into most menus loses them, including armour in the wardrobe | `gui/player/InterfaceWardrobe.kt:381` | Traced | M3 |
| Offhand swap skips checks, so a backpack can go inside itself | `MenuContainer:110` | Traced | M3 |
| An item being listed for auction is lost on disconnect | `MenuAuctionCreate:145` | Traced | M3 |
| Coins can be sold on the bazaar for more than face value | `market/bazaar/BazaarManager.kt:153` | Traced | M1 |
| Buying from a well-stocked bazaar and using `/sell` makes a profit | `market/bazaar` | Traced | M5 |
| Depositing 22 or more Enchanted Coins overflows and destroys them | `MenuDeposit:82`, `CustomItemCoin.java:50` | Checked | M1 |
| `/bz reload` also reloads auctions, so an open listing can be bought twice | `BazaarManager.kt:225` | Checked | M1 |
| Market trades ignore failed payments, and can half-complete in a crash | `market/auction/AuctionManager.kt:107` and others | Traced | M5 |
| Canceled explosions still drop loot, leaving both the block and its drops | `BlockLootOverrideListener.kt:49` | Traced | M1 |
| Shift-clicking a second item into a full enchanting table can wipe it | `MenuEnchantingTable.kt:395` | Traced | M3 |
| Reforging and slayer quests throw an error above about 2.1 billion coins | `MenuReforge:50`, `services/SlayerService.kt:107` | Checked | M1 |
| Auctions: buying skips the expiry check, and bidding skips the auction type check | `AuctionManager.kt` | Traced | M1 |
| Old auctions are never removed, and the whole file is rewritten every minute | `market` | Traced | M5 |
| Removing a drill part throws an error and may duplicate it | `gui/items/MenuModularToolModify.java:57` | Suspected | Decide |
| The cooking pot may not save its contents | `CookingPotBlockEntityController.kt:173` | Suspected | M3 |
| Cooking pot, freezer and reforge table change inventories off the main thread | `block/entity` | Traced | M3 |

## Gameplay bugs

| Problem | Where | Confidence | Fix |
|---|---|---|---|
| 53 of 57 CraftEngine crafting recipes can't be crafted, because they use custom ingredients: planks, doors, slabs, rope, torches | `recipe/CraftingRecipeMatcher.kt:168` | Checked | M1 |
| Crit chance is rolled twice. At 20%, 80% of crits do no extra damage | `listeners/damage/CriticalDamageListener.kt:203` | Checked | M1 |
| Custom mob goals run at half speed | Paper's goal wrapper updates every second tick | Checked | M6 |
| Location-based mob levels are wiped as the mob spawns | `services/EntityService.kt:428` | Checked | M1 |
| Nether, Aether and End minimum levels never apply | `EntityGlobals.java:202` | Checked | M1 |
| Chunk loads reset mob level and health | `entity/base/LeveledEntity.java:156` | Checked | M2 |
| Low-level players can use any sword at full strength | `services/ItemService.kt:1687` | Checked | M4 |
| Two enchantments that change the same stat overwrite each other | `util/attributes/AttributeUtil.java:191` | Checked | M1 |
| Later contributors to a kill get less combat XP than they earned | `skills/listeners/CombatExperienceListener.kt` | Checked | M1 |
| Full drop credit for the killer is overwritten by their damage share | `services/DropsService.kt:585` | Checked | M1 |
| Loot chests never include loot added in code | `services/LootService.kt:189` | Checked | M5 |
| Haste I and Mining Fatigue I do nothing | `blockbreaking/BlockDamage.kt:291` | Checked | M1 |
| Blocks placed by players give XP again after a restart | `util/world/ChunkUtil.java` | Checked | M1 |
| Cobalt and orichalcum hoes both use the tungsten recipe | `recipes/**/cobalt_hoe.yml` | Checked | M1 |
| Voidstriding does nothing for players | `VoidstridingBlessing.kt:78` | Traced | M1 |
| The Protocol set's End damage reduction never runs | `ProtocolArmorSet.java:29` | Checked | M1 |
| One For All multiplies strength by 11 instead of 10 | `OneForAllArtificeEnchantment.kt:54` | Checked | M1 |
| Damage Aura and Sonic Smash use other abilities' damage numbers | `DamageAuraAbilityHandler.kt:106` | Checked (Damage Aura) | M4 |
| Magic XP ignores the level it is given, and one listener changes a shared enchantment | `CustomEnchantment.kt:217`, `MagicExperienceListener.kt:129` | Checked, Traced | M1 |
| Fully charged bow shots aren't marked critical, because the check looks at the shooter | `CriticalDamageListener.kt:49` | Checked | M1 |
| Some block sounds are silent, because they use the removed `audio:` namespace | `block/BlockSound.java:63` | Checked | M1 |
| Mobs without item drops give coins to only one player | `services/DropsService.kt:619` | Checked | M1 |
| Cooking pots can only be plated with shift-click | `CookingPotBlockEntityController.kt:576` | Traced | M3 |
| Freezer progress never goes down when it runs out of fuel | `FreezerBlockEntityController.kt:345` | Checked | M3 |
| The cutting board ignores a recipe's required tool | `block/entity` | Traced | M3 |
| Slayer bosses from `/summon` or a spawner throw an error when they die | `SlayerBossInstance.kt:36` | Traced | M1 |
| One slayer type throws an error in the quest menu | `MenuSlayerQuest.kt:225` | Traced | M1 |
| Unloading the ender dragon forces its dying phase | `LeveledDragon.java:116` | Traced | M6 |
| 17 enchantments have no recipe | `recipes/enchanting` | Traced | Decide |
| Slayer quests get stuck if the boss disappears | `services/SlayerService.kt:166` | Traced | M6 |
| An error during the slayer explosion can delete the boss | `ImplodeGoal:103` | Traced | M1 |
| Warlock spells aim using map position, and mix up degrees and radians | `IllagerWarlockSpellGoal.kt:306` | Traced | M6 |
| Sneak-clicking an enchanting table may open the old vanilla menu | `services/EnchantmentService.kt:154` | Suspected | M1 |
| Mana may reset when changing dimension | `LeveledPlayer.java` | Suspected | M2 |

## Access, crashes and cost

| Problem | Where | Confidence | Fix |
|---|---|---|---|
| Any player can use `/peek` to see another player's inventory and ender chest | `commands/inventory/CommandPeek.java` | Checked | M1 |
| Non-player entities entering an Aether portal outside the overworld throw an error | `block/behaviors/PortalBlockBehavior.kt:94` | Checked | M1 |
| Lumbering breaks logs inside protected regions | `listeners/block/MultiBlockBreakListener.kt:116` | Traced | M1 |
| Every fireball cast leaves a timer running forever | `items/listeners/AbilityCastingListener.kt:77` | Checked | M1 |
| Crop critter and loot services are registered twice | `services/CropCritterService.kt:40`, `LootService.kt:64` | Checked | M1 |
| Any player can use `/wardrobe <player>` on someone else | `commands` | Traced | M1 |
| Distance checks across worlds throw errors | `CropCritterService.kt:55`, `SeaCreature.java:120` | Checked, Traced | M1 |
| Item drop tasks read items and share queues off the main thread | `services/DropsService.kt:310` | Checked | M1 |
| Mob setup runs twice for some spawns | `services/EntityService.kt:654` | Checked | M2 |
| Vanilla spawns are canceled even when the custom mob limit is reached | `services/EntityService.kt:645` | Checked | M6 |
| A blank health score is written for every entity, including items and arrows | `services/EntityService.kt:460` | Traced | M1 |
| Warlock shields are left behind when the server stops | `IllagerWarlockParent.kt:119` | Traced | M1 |
| Renaming a mob breaks saved spawners that use it | `SpawnableEntity:77` | Traced | M6 |
| Furnaces and campfires search every recipe each tick | `listeners/crafting/CustomFurnaceController.kt` | Traced | M5 |
| Startup errors can be hidden, because the logger isn't ready yet | `SMPRPGBootstrapper.kt:137` | Checked | M1 |
| Station listeners leak on every chunk load | `block/entity` | Traced | M3 |
| Item data is fully rebuilt on every click, block break and hit | `services/ItemService.kt:1366` | Checked | M4 |
| Every custom attribute read decodes the entity's whole attribute store | `services/AttributeService.kt:122` | Checked | M2 |
| Mob deaths build every possible drop before rolling any | `services/DropsService.kt:576` | Checked | M5 |
| Block cracking packets are resent every tick | `blockbreaking/BlockDamage.kt:129` | Traced | M1 |
| Recipe changes never reach a server that already has a recipes folder | `services/RecipeService.kt:339` | Checked | M1 |

The cost of the slow paths hasn't been measured. Profile with spark before optimising beyond the fixes above.

## Seen in test logs, cause unknown

- A chest placed during world generation was replaced by grimstone ore rock (`craftengine:custom_4`), logging an error.
- A few `unsafe terrain read during worldgen` errors appeared in some new worlds.

## Unused code and files

- `pom.xml`, `gui/sample`, `functions/SMPRPGFunctions.kt`, `SMPRPGBlockEntityTypes.kt`, `ShamblingNMSEntity`, `SlayerCreature`,
  `LeveledWaterAnimal`, `BlockSpawnCondition`, several `util` helpers and a handful of items.
- The drill system: 25 part and fuel classes with no drill registered.
- About 70 resource pack entries that point to missing models, and up to 231 textures that look unused.
- 23 CraftEngine files in git that are unmodified copies from its jar.

Scripts can't see ids built at runtime, so check each one before deleting.

## Worth keeping and copying

- `recipe/core`: loads data files, explains what is wrong with each, and reloads live. The model for items, blocks and mobs.
- `BalanceStore` and `MarketDataStore`: safe saving.
- `CustomFurnaceController`: one central driver instead of a listener per block.
- The anvil operations: pure logic separate from the menu.
- Fishing requirements: each one both checks itself and describes itself, which suits data-driven loot and a wiki.
- `ItemBrowserCache` and the search package: a good base for the wiki.
- `BossSidebar`, and the single stat curve in `EntityConfiguration`.
