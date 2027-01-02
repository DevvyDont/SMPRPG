# Adding content

How to add an item, block, mob or recipe today. M3 to M5 of the [roadmap](roadmap.md) move more of this into data files.

An id is the lowercase name of its enum entry: `BEEF_STEW` becomes `smprpg:beef_stew`. Run `./gradlew smokeTest` when you are
done: it finds missing models and recipes with unknown ids.

## Item

Example to copy: `BeefStew`.

1. **Blueprint.** Add a class in `items/blueprints/` that extends `CustomItemBlueprint`, or `CustomAttributeItem` for gear with
   stats. Add behavior through interfaces from `items/interfaces`, such as `ISellable` (sell price), `IEdible` and
   `IModelOverridden` (custom look). Many simple materials share one blueprint class, so look for a fitting one first.
2. **Register it** in `items/CustomItemType.java` with its name, base material, rarity and blueprint class.
3. **Look.** With `IModelOverridden`, return `IModelOverridden.ofItemTypeInDirectory(customItemType, "consumables")` and add
   three files under `resourcepack/assets/smprpg/`:
   - `items/consumables/beef_stew.json` points to the model
   - `models/item/consumables/beef_stew.json` points to the texture
   - `textures/item/consumables/beef_stew.png`
4. **Source.** Give players a way to get it: a recipe, a mob drop, a block drop or a shop.

## Block

Example to copy: `smoky_quartz_ore`.

1. **CraftEngine.** In `run/plugins/CraftEngine/resources/smprpg/configuration/blocks/`, add an entry under `items` (name,
   `smprpg:item-type`, sell value, model and block) and one under `blocks` (state, model and settings). The
   `smprpg:data/breaking_power_...` template sets how strong a pickaxe must be.
2. **Textures** go in `resourcepack/assets/smprpg/textures/block/`.
3. **Item.** Add it to `items/CustomItemType.java` with `CraftEngineBlueprint`. If CraftEngine has no item with that id, players
   silently get the plain base material.
4. **Block id.** Add it to `block/CraftEngineBlockEnums.kt`.
5. **Drops.** Register them in `block/BlockLootRegistry.kt` for the right tool, silk touch and auto smelt.
6. **Experience.** Ores need an amount in `skills/listeners/MiningExperienceListener.kt`.
7. **World generation**, if it generates, goes under `placed-features` in the same CraftEngine file. Mistakes only show up as
   `Invalid configured feature` in the log when the server starts.
8. **Commit `custom_block_states.json`** if CraftEngine changed it. It must only gain lines. See [`AGENTS.md`](../AGENTS.md).

## Mob

Example to copy: `PhantomThief`.

1. **Class.** Extend `CustomEntityInstance` in `entity/`. In `setup()`, add its `mobTypes` (enchantments such as Smite use them)
   and then its equipment. Return its loot from `getItemDrops()`. `setup()` also runs every time the mob loads, so anything
   random goes in `onFirstSpawn()`. To react to events, implement `Listener` and add `@EventHandler` methods. They get events
   about every entity, so check that the event is about this mob.
2. **Register it** in `entity/CustomEntityType.java` with its vanilla base, name, level, health, damage and constructor.
3. **Spawning.** Add an `EntitySpawnCondition` there, such as a structure or biome with a chance. It replaces that share of the
   vanilla mobs of the same type. Without one, the mob only appears through a command, a spawner or your own code.
4. **Icon.** Add a case to the icon `switch` at the end of that file, or menus show a skeleton skull.
5. Try it with `/summon`.

A vanilla mob needs a class in `entity/vanilla` **and** a line in the list in `EntityService`. Without the line, the class does
nothing.

## Damage

Every hit goes through `DamageListener`, which replaces vanilla damage with ours:

`(base + flat) * (1 + bonuses) * every stage`, then the boss cap, then any limit.

To change damage, listen to `DamageCalculationEvent`. It fires for attacks and for the environment, where `dealer` is null.
Return early on a null `dealer` if your change is only about attacks.

```kotlin
@EventHandler
@Suppress("unused")
private fun onHitSeaCreature(event: DamageCalculationEvent) {
    if (isSeaCreature(event.damaged))
        event.multiplyDamage(DamageStage.ITEMS, 1.5)
}
```

- **The order of handlers doesn't matter.** Only use `HIGHEST` to read `finalDamage` and limit it, like the Mercy blessing.
- **To react to a hit**, listen to `DamageDealtEvent`. It only fires once the hit is certain, so a dodge can't heal the attacker.
- **Never call `setDamage` on a Bukkit event.** It brings vanilla's armor and enchantments back.
- **Weapon enchantments** have helpers in `WeaponEnchantments.kt`, which also check broken items and skill requirements.
- **Formulas** go in `DamageFormulas`, with a unit test in `DamageTest`. Checks on real entities go in `DamageTests`.

## Recipe

Add a file to `src/main/resources/recipes/<station>/`. The file name is the recipe's id and must be unique across all
folders. [`recipes.md`](recipes.md) explains every type and field.

Two recipes can't use the same pattern, and the smoke test checks for it. To try changes without a restart, edit the copy
in `plugins/SMPRPG/recipes/` and run `/smprpg recipes reload`. Then copy your change back to the source file.
