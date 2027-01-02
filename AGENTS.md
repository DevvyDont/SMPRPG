# AGENTS.md

Canonical guide for AI agents **and** human contributors working in this repository.
`CLAUDE.md` imports this file. Keep it current when build commands, architecture, or
conventions change.

## What this project is

SMPRPG is a **PaperMC plugin** for Minecraft that transforms a vanilla SMP into an
MMO-like experience (skills, custom items/gear, loot, bosses, economy), heavily inspired
by Hypixel Skyblock. It is a mixed **Kotlin + Java** codebase, MIT licensed. Kotlin is the
target language; any remaining Java is **legacy** and is being migrated.

## Tech stack & toolchain

| Area | Value |
|---|---|
| Build | Gradle (wrapper pinned: `9.4.1`) |
| Language | Kotlin `2.3.20` (primary), Java (legacy) |
| Java toolchain | **25** (auto-provisioned by Gradle if your local JDK is older) |
| Server API | Paper via `io.papermc.paperweight.userdev` (Mojang-mapped) |
| Shading | `com.gradleup.shadow` — Kotlin stdlib relocated under `xyz.devvydont.libs` |

You do **not** need JDK 25 installed locally; the Gradle toolchain + foojay resolver
downloads it. The build has been verified green on a local JDK 21.

## Build, run & verify

Run from the repo root (`.\gradlew` in PowerShell on Windows, `./gradlew` elsewhere):

- `./gradlew build` — compiles all Java + Kotlin and produces the shaded jar in
  `build/libs/`. Also runs the unit tests in `src/test/kotlin`. Run it before declaring a change done.
- `./gradlew runServer` — boots a throwaway Paper test server at the Minecraft version set
  in `build.gradle` (`runServer { minecraftVersion(...) }`). It requires the hard-dependency
  plugins to be present: run-paper **cannot** auto-download CraftEngine / BetterModel /
  ProtocolLib, so place those jars manually in the run server's `plugins/` folder.
- `./gradlew smokeTest` — boots a throwaway server twice and checks gameplay, menus and saving on it (about two minutes). Run it
  after changing menus, stations, items or combat, and add a check when you fix a bug. See `docs/testing.md`.
- `./gradlew shadowJar` — the jar only.

## Architecture

Two entry points:

- **`SMPRPG.kt`** (`JavaPlugin`) — `onEnable()` instantiates every **service** and registers
  the general **listeners**; `onDisable()` tears them down; `onLoad()` verifies the bundled
  datapack loaded.
- **`SMPRPGBootstrapper.kt`** (`PluginBootstrap`) — runs earlier: registers **commands**
  (Paper Brigadier lifecycle), discovers the bundled **datapack** (`smprpg-data`, id
  `provided`), and bootstraps **custom enchantments**.

Core patterns:

- **Services** implement `IService` and are singletons. Every service **must** be added in
  `SMPRPG.onEnable()`. Retrieve one anywhere with `SMPRPG.getService(FooService::class.java)`
  — a missing service throws (services are assumed to always exist). A service that implements
  Bukkit's `Listener` is registered automatically.
- **Lifecycle.** `setup(lifecycle)` gives each service a `Lifecycle`. Start listeners with
  `lifecycle.listen(...)` and timers with `lifecycle.every(...)`, and use `lifecycle.onClose { }` for
  other cleanup. Everything stops in reverse order, even if one step fails. Never call `registerEvents`
  or start a permanent timer yourself. Menus and effects still manage their own.
- **Mobs** have a wrapper (`LeveledEntity`) that `EntityService` creates when they spawn and again whenever they load. `setup()`
  runs both times, and `onFirstSpawn()` only once. Mobs that implement `Listener` get their events from `MobEventDispatcher`, so
  never register one with Bukkit.
- **Attributes** go through `AttributeService`. Custom ones only live in memory and changes apply immediately. A permanent bonus must
  save what it is based on (such as a count) and be added again in a `PlayerJoinEvent`, before `MONITOR` priority.
- **Snapshots** (`PlayerSnapshot.of(player)`, `EntitySnapshot.of(entity)`) are what anything that only shows a player or mob should
  read, and the only player data that another thread may read. Take them on the main thread.
- **Listeners** that aren't core enough to be services are added to `listeners.listen(...)` in
  `onEnable()`. One that also needs a timer implements `LifecycleListener`.
- **Menus** extend `MenuBase`, which blocks every click except on buttons. To accept items, override `itemSlots`, `canPlace` and
  `handleItemsChanged()`. Items go back to the player on close unless you override `handleItemsOnClose()`, which menus that
  save or use their items must do. Never cancel or allow clicks yourself. Show long lists with a `Pager` and `showPage`.
- **Stations** (cooking pot, freezer) extend `StationBlockEntityController` and `StationBlockBehavior`. A `StationLayout` lists the
  slots, and the base handles clicks, hoppers, saving, drops and progress. Change items with `inventory.setItem`, because the
  station doesn't notice changes made to an `ItemStack` it returned.
- **Commands** are registered in `SMPRPGBootstrapper.bootstrapCommands()` as `ICommand` /
  `LegacyCommand` instances.
- **Reforging and enchanting rules** are in `Reforging` and `Enchanter`. Their menus only draw the result and call them.
- **Custom enchantments** live in `EnchantmentService.CUSTOM_ENCHANTMENTS` and are
  registered via `SMPRPGBootstrapper.bootstrapEnchantments()`.

Data & assets:

- **`src/main/resources/smprpg-data/`** — the bundled datapack (`pack.mcmeta` + `data/`).
  Includes **vanilla overrides** under `data/minecraft/` (loot tables, enchantments,
  `dimension_type`, recipes). ⚠️ These formats are **Minecraft-version-specific** and the
  compiler will not catch breakage — re-validate them on every MC upgrade.
- **`src/main/resources/items/`** — tools, weapons and armor as data, read by `ItemFiles` into `EquipmentBlueprint`. Prefer this to
  a new blueprint class. Other items are still classes in `items/blueprints`, and move here during M4.
- **`src/main/resources/recipes/`** — custom recipe JSON (compression, cooking_pot, furnace,
  cutting_board, enchanting, freezer, …).
- **`run/plugins/CraftEngine/cache/custom_block_states.json`** — tracked on purpose. Structure `.nbt` files store custom
  blocks as `craftengine:custom_<number>`, and CraftEngine assigns those numbers from this file. Never delete or regenerate
  it: every structure would silently generate with the wrong blocks. Save new structures on a server that uses this file.
- **`docs/adding-content.md`** — how to add an item, block, mob or recipe, and how to change damage.
- **`docs/playtest-checklist.md`** — what still needs checking by a real player.
- **`docs/roadmap.md`** and **`docs/audit.md`** — the plan for refactoring, and the known problems behind it. Update both as
  work lands.
- **`resourcepack/`** — the shipped resource pack; zipped into the jar at build time and
  merged at runtime via CraftEngine.

## External dependencies (and their roles)

Declared in `build.gradle` and `paper-plugin.yml`:

- **CraftEngine** (`required`) — custom blocks, items, block behaviors, recipes. The deepest
  integration in the codebase. ⚠️ CraftEngine uses its **own calendar versioning**
  (e.g. `26.12.x`) that does **not** equal the Minecraft version.
- **BetterModel** (`required`) — custom entity models & animations.
- **ProtocolLib** (`required`) — packet manipulation (suppressing particle spam on high-damage
  hits, block-break animations). Small surface (~3 files).
- **Vault / VaultUnlocked** (`required`) — permission & chat bridge. SMPRPG owns the economy itself
  (`EconomyService`, stored in `plugins/SMPRPG/economy.db`) and registers it as the Vault economy provider,
  so do not install another economy plugin.
- **WorldGuard** (optional) — region hooks (e.g. block-break prevention in protected regions).

## Source layout & the one big gotcha

⚠️ **Kotlin sources live under `src/main/java/`** (a single combined source root), **not**
`src/main/kotlin`. Do not "fix" this. New files go alongside existing ones in the relevant
package.

Top-level packages under `xyz.devvydont.smprpg`:
`ability`, `attribute`, `block`, `blockbreaking`, `commands`, `damage`, `economy`, `effects`, `enchantments`,
`entity`, `events`, `extensions`, `fishing`, `functions`, `gui`, `hooks`, `items`,
`lifecycle`, `listeners`, `loot`, `market`, `recipe`, `reforge`, `services`, `skills`, `slayer`, `snapshot`, `trading`,
`unstable`, `util`.

The version-brittle surface for MC upgrades is small: ~16 files import `net.minecraft` /
`org.bukkit.craftbukkit` (NMS/internals). Expect those — plus the datapack vanilla overrides
— to need attention when bumping Minecraft.

## Coding conventions

Authoritative; reconciles `CLAUDE.md` and `CONTRIBUTING.md`. Compiler warnings fail the build. Code must also produce **zero IDE
warnings** on default IntelliJ inspections — no unused imports/vars/params, no unresolved
references, no name shadowing.

- **No magic values.** Named constants for non-obvious literals; enums for finite sets of
  related constants; no raw string keys — use enums/constants/config. No string-keyed map
  lookups for structured data.
- **OOP / SRP.** One clear purpose per class. Composition over inheritance unless the
  framework forces it. Keep APIs small (prefer `private` / `protected`).
- **Clarity.** Descriptive names, short focused functions, early returns over deep nesting
  (if it looks like a staircase, refactor). No abbreviations except universal ones
  (`db`, `ctx`, `msg`).
- **Comments & docs (reconciled rule).** Write **self-documenting code**; do **not** leave
  commented-out / dead code, or inline comments that merely explain a block (extract the
  block instead). **Do** write KDoc/Javadoc on non-trivial public classes and methods —
  especially anywhere the code fights vanilla Minecraft mechanics, so the "why" is obvious.
- **No bare `catch`** — always catch specific exception types.
- **Kotlin.** Follow the official Kotlin conventions, with one house exception: never collapse
  a guard clause / nested operation onto one line (`if (!valid) return` spans two lines).
- **Event handlers.** Annotate `@EventHandler`, make them `private`, add `@Suppress("unused")`,
  and prefix the name with `on` (Kotlin, e.g. `onPlayerJoin`) or `__on` (Java). If a subclass
  must register a handler declared in a parent, it may be non-private — but treat that as a
  design smell.

## Commit & PR conventions

- Commit messages: `topic: imperative summary` — read as "When applied, this commit will
  <message>". Examples: `items: buff stone sword damage`, `bosses: fix doom 1hp hang`.
- Prefer Kotlin for new code; touch Java only when modifying existing legacy files.

## When bumping the Minecraft version

These values are **not yet centralized** — update them together:

1. `build.gradle` — `paperweight.paperDevBundle(...)` **and** `runServer { minecraftVersion(...) }`.
2. `paper-plugin.yml` — `api-version`.
3. `pack.mcmeta` (×2) — the datapack (`smprpg-data/pack.mcmeta`) and `resourcepack/pack.mcmeta`
   `pack_format` values.
4. Bump CraftEngine / BetterModel / ProtocolLib to builds that support the target MC version
   (check their Modrinth / Hangar / GitHub pages — their version numbers are independent of the
   Minecraft version).
5. Re-validate the `data/minecraft/` vanilla overrides and recompile the NMS files.
   Loot tables silently ignore renamed keys: a clean log does not prove they work, so roll one in-game
   (`/minecraft:loot insert ...`) and check that the items carry `smprpg:item-type`.
6. Migrate the worldgen features in `run/plugins/CraftEngine/resources/smprpg/configuration/blocks/`.
   They use Minecraft's feature format but live outside the jar; CraftEngine logs
   `Invalid configured feature` / `Invalid placement modifier` at boot for broken ones.
7. Join with a real client once. Outdated ProtocolLib and LuckPerms builds start cleanly, then kick players or break the
   command list.
8. Check the boot log for ProtocolLib's `tried to register listener for unknown packet`. The listener is silently dead
   when this appears; prefer a Paper event over a packet listener where one exists.
9. Join with a player (or simulate one) and watch the log: Paper keeps adding main-thread checks, and code that runs per
   player, such as the action bar, only fails once someone is online.

Then `./gradlew build` and a `runServer` smoke test.
