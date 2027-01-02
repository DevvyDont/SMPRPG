# Recipe engine

For developers. [`recipes.md`](recipes.md) explains how to write recipe files.

All recipes are data. None are defined in item classes, and adding one needs no code.

## Flow

1. On startup, `RecipeService` copies new and changed recipe files from the jar to `plugins/SMPRPG/recipes/`. It leaves files
   that an admin edited or deleted alone, using `bundled-recipe-versions.properties` to recognise them.
2. `RecipeLoader` reads every file and turns it into `CustomRecipe`s. A broken file is skipped with a warning that says why, and
   the rest still load.
3. `RecipeRegistry` keeps them, indexed by station and result. A reload builds a new registry and then swaps it in.

## Main classes (`recipe/core`)

| Class | Purpose |
|---|---|
| `ItemIdentifier` | An item id such as `smprpg:steel_ingot` or `minecraft:gold_ingot` |
| `Ingredient` | An item id and amount. It matches by item type, so enchanted and reforged items count too |
| `RecipeOutput` | An item id, amount and chance |
| `CustomRecipe` | One subclass per type: shaped, shapeless, smelting, cooking pot, cutting board, freezer, compression, enchanting |
| `RecipeRequirements`, `RecipeRewards` | Skill levels needed to craft, and the coins and experience given |

## Who uses the recipes

- **Crafting table:** `MenuCraftingTable` replaces the vanilla menu. `CraftingRecipeMatcher` tries our recipes first, then
  CraftEngine's, then vanilla ones.
- **2x2 grid, recipe book and furnaces:** `RecipeService` also registers recipes with Bukkit for these. Recipes that need more
  than one item per slot only work in our menu.
- **Cooking pot, cutting board and freezer:** their block controllers in `block/entity` read the registry.
- **Compression:** `CompressionGraph` links the tiers. Item prices, item descriptions and the bazaar use it too.
- **Recipe browser:** `MenuRecipeViewer`.

## Adding a recipe type

Add a `CustomRecipe` subclass and a `RecipeStationType`, a case in `RecipeLoader.parse`, the station that uses it, and a page in
`MenuRecipeViewer`.
