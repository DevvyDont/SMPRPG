# Permissions

Use these with a permission plugin such as LuckPerms. Operators have all of them, except the ones under
[Must be granted](#must-be-granted-even-to-operators). Commands that aren't listed are open to everyone, including `/peek` and
`/wardrobe <player>`.

## Commands

| Permission | Allows |
|---|---|
| `smprpg.command.admin` | `/smprpg recipes reload` and `export` |
| `smprpg.command.attribute` | `/attribute`: change custom attributes |
| `smprpg.command.bazaar.reload` | `/bz reload`: load the bazaar item list again |
| `smprpg.command.eco` | `/eco`: manage the economy |
| `smprpg.command.enchant` | `/enchant` |
| `smprpg.command.give` | `/give` with custom items |
| `smprpg.command.market` | `/market`: turn the auction house or bazaar on and off |
| `smprpg.command.reforge` | `/reforge` anywhere |
| `smprpg.command.reforge.admin` | `/reforge <reforge>`: apply any reforge |
| `smprpg.command.simulatefishing` | `/simulatefishing` |
| `smprpg.command.skill.admin` | Change skill levels and experience with `/skill` |
| `smprpg.command.steal` | `/steal`: **replaces** your inventory and ender chest with another player's, and empties theirs |
| `smprpg.command.summon` | `/summon` with custom mobs |

## Other

| Permission | Allows |
|---|---|
| `smprpg.difficulty.ignorerestrictions` | Change difficulty at any time |
| `smprpg.items.itemsweep` | Use the item that pulls in all nearby drops |
| `smprpg.items.spawneditor.view` | Open the Spawner Editor Wand's menus |
| `smprpg.items.spawneditor.modify` | Change spawners with it |
| `smprpg.market.bypass` | Use the market while it is closed |
| `smprpg.market.debug` | See demand numbers in the bazaar |
| `smprpg.receiveopmessages` | Get plugin warnings meant for operators |

## Must be granted, even to operators

| Permission | Allows |
|---|---|
| `smprpg.storage.stackbypass` | Move storage items that are stuck inside a backpack |
| `smprpg.wardrobe.admin` | Permanently wipe a player's wardrobe |
