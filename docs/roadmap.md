# Development roadmap

The goal is a codebase where adding content means writing data, changing balance is quick and safe, and as little Java as possible
remains. The evidence is in [`audit.md`](audit.md).

**Ground rules**

- No production server exists, so saved data and APIs can change freely.
- Milestones are in dependency order. Each should leave the game playable.
- Redesign, then convert. Don't translate Java that a later milestone replaces.
- Fix a bug where it stands only if that code will survive. Otherwise the redesign fixes it.

Size: **S** is about one working session, **M** a few, **L** many.

| Milestone | Size | Unblocks |
|---|---|---|
| M0. Safety net | M | Everything |
| M1. Bug fixes and cleanup | M | A fair playtest |
| M2. Core foundations | L | Mob goals, website, balance |
| M3. Menus and stations | L | Wiki, market |
| M4. Items as data | L | Balance tools, wiki, most of the Kotlin migration |
| M5. Blocks, loot and market | L | Map tools, wiki |
| M6. Mobs and the goal API | L | Custom mobs, dungeons |
| M7. Finish the Kotlin migration | M | |
| M8. Stretch goals | L each | |

## M0. Safety net

Large refactors without tests would be guesswork.

- [x] Unit tests for logic that needs no server: balances, skill curve, stat curve, search.
- [x] Data checks as tests: every id resolves, no two recipes share a pattern, every item's model exists.
- [x] A smoke test in the repo that boots a real server, joins a simulated player, checks the basics and returns pass or fail.
      See [`testing.md`](testing.md).
- [ ] Move the remaining [`tools/prototypes`](../tools/prototypes/README.md) into it: mining, `/pay`, trades and world generation.
- [x] Run the smoke test in CI. ProtocolLib's dev build can't be pinned to a version, so its checksum is verified.
- [ ] Move our server files out of the ignored `run/` folder into a tracked `server/` folder that is copied in.
- [x] Ship only the `-all` jar in releases.

**Done when:** one command says whether the plugin still works, and CI runs it on every PR.

## M1. Bug fixes and cleanup

- [x] Fix everything marked M1 in the audit, starting with the duplication and item loss problems. What the smoke test can't
      check is in the [playtest checklist](playtest-checklist.md).
- [x] Delete unused code and files, `pom.xml`, and broken resource pack entries. What looks unused but stays is in the audit.
- [x] Get compiler warnings to zero, except the 21 about `DamageModifier`, which M2 removes.
- [x] Update the recipe and permission docs. Add "how to add an item, block, mob and recipe": see
      [`adding-content.md`](adding-content.md).

**Done when:** no M1 rows remain in the audit and only the `DamageModifier` warnings are left.

## M2. Core foundations

- [x] **Lifecycle.** Each service owns its listeners and timers through a `Lifecycle`, which stops them in reverse order. See
      the architecture section of `AGENTS.md`. About 440 static `getService` calls remain, mostly in items, mobs and menus. They
      go away as M3, M4 and M6 rebuild that content, so they aren't worth converting on their own.
- [x] **Damage pipeline.** One pure calculation with named stages, connected to Bukkit in one place. See
      [`adding-content.md`](adding-content.md#damage). The power rating stage arrives with the rebalance, as one more `DamageStage`.
- [x] **Power rating numbers.** Checked with simulated fights. Combat skill will give less damage, so that weapons matter. See
      [`power-rating.md`](power-rating.md). Nothing changes in the game until the rebalance after M4.
- [x] **Warnings.** Any compiler warning in Kotlin, or use of something deprecated in Java, fails the build.
- [x] **Attributes.** Custom attributes only live in memory. Mobs, skills, difficulty, food and gear add theirs again when needed.
- [x] **Entities.** Loading a mob keeps its level, health and random gear, and only spawning sets them. One event dispatcher
      replaces the listener per mob. See [`adding-content.md`](adding-content.md#mob).
- [x] **Player snapshot.** `PlayerSnapshot` is a read-only copy of stats, skills, gear, inventory and balance, taken on the main
      thread. The stats menus use it, and the website will later. Mobs have the smaller `EntitySnapshot`.

**Done when:** damage is covered by tests, a mob keeps its level and health across a chunk reload, and stats menus read snapshots.

## M3. Menus and stations

- [x] New menu base that denies every click by default, with declared item slots and automatic item return. See the
      architecture section of `AGENTS.md`.
- [x] Built-in paging. One tested `Pager` replaces 12 versions of it.
- [x] Close menus safely on server stop, death and disconnect.
- [x] Move game logic out of the reforge and enchanting menus, into `Reforging` and `Enchanter`.
- [x] Move game logic out of the slayer and stats menus. `SlayerService.startQuest` is the only way to start a quest.
- [x] One shared base for the cooking pot and freezer. The cutting board and reforge table have no inventory to share, so they
      were only cleaned up.

**Done when:** the simulated player can't duplicate or lose an item in any menu with double-click, drag, swap, death or restart.

## M4. Items as data

The biggest step for both the migration and balance. An estimated 12-13k of the 19.6k lines of Java in this area become data.

- [x] One item file format, copied and edited the same way as recipes: name, rarity, power rating, stats, requirements, durability and
      model. It covers tools, weapons and armor. See [`adding-content.md`](adding-content.md#tool-weapon-or-armor). Resources and food
      add their own fields, such as the price.
- [ ] A generic item class, with named behaviours for the roughly 70 items that have real logic.
- [ ] Move the 14 metal sets first, then resources and food, then the rest. Delete each old class as its data lands. Cobalt is done.
      The other 13 fit the same format, except for the oddities in the [audit](audit.md#gameplay-bugs).
- [ ] Turn `CustomItemType` from a list in code into whatever the files contain. Until then, each new item also needs a line there.
- [ ] Generate resource pack entries from the same files, including 924 armour trim models.
- [ ] Split `ItemService` (1,998 lines) into a registry, updater, tooltip renderer and listeners.
- [ ] Skip item updates when nothing changed. Check skill requirements in one place.
- [ ] Ability damage, cooldowns and descriptions from one definition.
- [ ] Finish drills on top of the new item files: the drill itself, and swapping its parts.
- [ ] Power rating rebalance: generate gear stats from content level and rarity, then switch on the new curve. Item files get a
      `content_level` then, and `power_rating` is calculated from it.
- [ ] **Any time:** recipes for the 17 unfinished enchantments.

**Done when:** adding a sword takes one data file, a recipe and a texture, and changing its damage needs no rebuild.

## M5. Blocks, loot and market

- [ ] One file per block for hardness, tools, drops and XP. Replaces `BlockPropertiesRegistry.java` (7,265 lines),
      `BlockLootRegistry.kt` (1,369 lines) and the XP tables.
- [ ] One loot system for blocks, mobs, chests and fishing, using item references instead of finished items.
- [ ] CraftEngine templates for wood and ore sets, which are mostly copies today.
- [ ] Move the market into the economy database, with money and items changing hands in one transaction.
- [ ] Use item data for bazaar prices and categories, so new items appear on their own.

**Done when:** each drop and price is defined once, and a crash during a trade can't create or destroy anything.

## M6. Mobs and the goal API

- [ ] Mob definitions as data: level, health, damage, gear, drops, model and spawn rules. About 67 of the 85 vanilla mob classes
      only set a type and disappear.
- [ ] **Goal API.** One "brain" per mob that runs several abilities, built from parts:
  - Targeting: closest, highest damage, everyone involved.
  - Ability steps: cast, warn, strike, cancelled if the mob dies.
  - Phases by health or time, and weighted ability choice.
  - Shapes such as circles, lines and rings, with model animations.
  - Cooldowns in real ticks.
- [ ] Rebuild the 13 custom goals on it. Five melee goals become one. Retune them, since they run at half speed today.
- [ ] Split `BossInstance` (1,078 lines) into timer, sidebar, ranking and damage cap. Give slayer quests one clear end.

**Done when:** a mob with a warned area attack and two phases takes one data file and about a page of Kotlin.

## M7. Finish the Kotlin migration

Roughly half of the 46k Java lines become data or are deleted in M1-M6, so they never need translating. This is an estimate.

- [ ] **Any time:** fishing logic (about 3,500 lines). It is self-contained, so it also makes a good break between larger milestones.
- [ ] **Any time:** small helpers such as `ComponentUtils`, `KeyStore`, `ParticleUtil` and the data adapters.
- [ ] **After M4:** remaining items with real behaviour, and item interfaces.
- [ ] **After M6:** player, sea creature and boss classes.
- [ ] Port the last six legacy commands, with one permission list.

**Done when:** no Java remains in `src/main/java`, or each file left has a stated reason.

## M8. Stretch goals

| Goal | Needs | First version |
|---|---|---|
| **Balance tools** | M2, M4, M6 | Live reload, plus an in-game editor and a report comparing gear and mobs by level. |
| **Wiki** | M4, M5, M6 | Export items, recipes, drops and mobs to one data set. Show it in the in-game browser and as web pages. |
| **Website** | M2 snapshot | Read-only pages for online players, updated live. Offline profiles and leaderboards need a player database, so come later. |
| **Map tools** | M5, M6 | Named spawner templates, spawn points, activation range and waves, saved to files. Then rooms, doors, triggers and dungeons. |
| **Custom mobs** | M6 | The goal API is the feature. Add examples and a guide. |

The website is the one stretch goal that can start early: it needs only the player snapshot from M2.

## Open decisions

1. **`push-resources.yml`:** still needed, now that CraftEngine sends the pack?
2. **Website hosting:** on the same machine as the server, or separate? This decides how data is shared.
