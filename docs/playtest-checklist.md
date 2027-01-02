# Playtest checklist

What still needs a real player to check after the Minecraft 26.4.1 upgrade. Automated checks and simulated players cover
the basics, but not visuals, feel, or long sessions. Tick items off as you go, and note anything odd next to them.

## Already confirmed

With a real client: joining, the resource pack, `/search`, command suggestions, entering the Aether, and the toolsmith's
trades. With simulated players: mining, `/pay`, opening villager trades, chat formatting, and killing a zombie.

## High priority

- [ ] **Combat:** damage numbers, critical hits, ability items, bows and staffs.
- [ ] **Bosses and slayers:** start, finish, and lose a fight. Check models, animations and drops.
- [ ] **BetterModel creatures:** sharks, imps, zephyrs and flying cows look and animate correctly.
- [ ] **Market:** list, buy and cancel an auction, use the bazaar, then restart and check that everything is still there.
- [ ] **Economy with two players:** `/pay` and player trades, then restart and check both balances.
- [ ] **Stations:** cook, freeze, cut and reforge something, including taking the result out of the menu.

## Changed by the January 2027 bug fixes

Fixing these changed how strong things are, or couldn't be checked by the smoke test.

- [ ] **Difficulty:** mobs in the Nether, Aether and End, deep underground and far from spawn are now as strong as intended.
      They used to spawn at their lowest level.
- [ ] **Damage:** every critical hit now deals critical damage, and several enchantments for the same stat add up. One For All
      gives 10x strength instead of 11x.
- [ ] **Lumbering** now chops exactly as many extra logs as the stat says. It used to chop several times more.
- [ ] **Haste and Mining Fatigue** are one level stronger: 400 mining speed per level, starting at level I.
- [ ] **Voidstriding boots:** fall into the void and check that you glide and can move sideways.
- [ ] **Portals:** leave the Aether as a player with and without a bed, and push a mob through.
- [ ] **Group kills:** two players kill one mob. Both get combat XP and drops.
- [ ] **Protocol armour** takes less damage in the End, per piece.
- [ ] **Magic XP** from enchanting is higher for high levels and rare enchantments.
- [ ] **Sounds** of custom wood and rune blocks can be heard.
- [ ] **Enchanting table:** sneak and right-click with empty hands. Our menu should open.
- [ ] **Loot chests** fill with loot, and a Luck bonus still helps.
- [ ] **Slimes** hit you at a normal pace when you stand in them.
- [ ] **Cutting board:** items show on it and can be cut and taken off.
- [ ] **Illager Warlock** can't be hurt while it revives, then fights on.
- [ ] **Explosions** in a WorldGuard region drop nothing. Lumbering doesn't chop logs inside one.

## World generation

Use newly generated chunks. Old chunks keep whatever was generated in them.

- [ ] **Aether islands:** the golden oak island, crystal island and small fountain look right. These were saved with
      scrambled blocks before. Example: `/execute in smprpg:the_aether run locate structure smprpg:golden_oak_island`.
- [ ] **Trees:** binary, golden oak, skyroot and crystal trees, and the End's pointer prism spikes. They can now have an
      extra block above their roots, as their configs always intended.
- [ ] **Castle dwelling:** four custom blocks near one end of the structure come from an old numbering, and nobody knows
      what they were meant to be. Structure-local positions: `78 1 61`, `78 1 62`, `81 2 64` and `81 2 66`. Replace them
      with the intended blocks and save the structure again.
- [ ] **Nether and End:** terrain and custom ores look normal.
- [ ] **Loot chests:** open a few in vanilla and custom structures and check for custom items.

## Balance

- [ ] **Titanium tools** cost 15-25 gold at a master toolsmith. This is a first guess: see `TITANIUM_TOOL_PRICE` in
      `VillagerTradePools.kt`. Enchanted iron tools, sold two levels earlier, can cost up to about 20.

## Long sessions

- [ ] Play for an hour or more with several players, then check the log for errors and `/spark` or `/mspt` for lag.
- [ ] Restart while players have items on the market and villagers partway through their trades.

## Unfinished content

- The custom village farms and streets in `smprpg-data/data/smprpg/structure/village/` are not used by any village. They
  also store custom blocks by an old numbering, so save them again before using them. The village pools that listed them
  were removed, and can be found in git history under `template_pool/village_pending`.
