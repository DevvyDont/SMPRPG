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
- [ ] **Cutting board:** items show on it and can be cut and taken off. Recipes now need their own tool: a knife, an axe (or
      hatchet) or a shovel. A knife used to cut everything.
- [ ] **Metal spears:** rose gold, platinum, palladium and aetherium spears used to have an attack speed of zero. Check that they
      feel right now, both jabbing and charging.
- [ ] **Cooking pot and freezer menus** open with the right title, flame and arrow, and close when you walk away.
- [ ] **Hoppers** now work on both: ingredients from above, fuel or bowls from the sides, results out below.
- [ ] **Reforge table** starts hammering when you walk up to it and stops when you leave.
- [ ] **Illager Warlock** can't be hurt while it revives, then fights on.
- [ ] **Explosions** in a WorldGuard region drop nothing. Lumbering doesn't chop logs inside one.

## Changed by the new damage system

Normal hits deal the same damage as before. These are different on purpose:

- [ ] **Bosses** (not slayers) take less from strong melee hits. Their damage cap now counts critical hits, enchantments and
      item bonuses, which used to go around it. Check that fights still fit in the time limit. Arrows still have no cap.
- [ ] **Density** adds its damage for every block fallen, as it says. It used to add it once. Level 4 was weaker than level 3.
- [ ] **Warlock armor:** every piece now protects against the Illager Warlock. Only the shoes did.
- [ ] **Abominable Halberd** now protects its holder from abominations.
- [ ] **Forsaken Cutlass** withers enemies 20% of the time, as it says. It was 80%.
- [ ] **Angler tridents** deal 5x damage to sea creatures when thrown, as they say. It was 10x.
- [ ] **Blessing of Mercy** saves you from a fatal hit, and the absorption it gives stays.
- [ ] **Dodging** with Sirenic armor shows no damage number and doesn't heal the attacker.
- [ ] **Damage numbers** match the health lost, including while shrouded or with Reaver armor. With absorption, only the
      absorption number shows.
- [ ] **Magic weapons** only use mana when they really deal damage.
- [ ] **Ender pearls** ignore difficulty and armor.
- [ ] **Dragon summoning crystals** deal 1000 damage on Normal when they explode. Difficulty now changes that.
- [ ] **Shields** block attacks, but not falling, fire or poison.
- [ ] **Fishing** in water, lava and the void still catches the right things.

## Changed by the new startup and shutdown

- [ ] **Restarting with an effect active** (such as Hollowed or Disintegrating) gives you back your normal health and speed.
- [ ] **Zero gravity blocks:** you can move in every direction, jump and sneak inside one.
- [ ] **Restart the server** with items on the market and money changing hands just before. Everything is still there.

## Changed by mobs keeping their state

- [ ] **Hurt mobs stay hurt** when you leave and come back. This includes bosses, which used to heal. Check that leaving a boss
      fight to recover doesn't make it too easy.
- [ ] **Pets** keep their level while their owner is offline, and follow the owner's level when both are around. Where they are
      no longer matters: a pet in the Nether used to be at least as strong as the mobs there.
- [ ] **Changing a mob's level**, such as by taming it, keeps its share of health instead of healing it.

## Changed by stats living in memory

- [ ] **Stats after a reload:** note your stats in the stats menu, then die, go to the Nether and rejoin. After each one they
      are the same with the same gear on, and taking gear off removes exactly its bonuses.
- [ ] **Mana** starts at a fifth of your maximum when you join or respawn, and stays the same when you change dimension.

## Changed by the stats menus using snapshots

- [ ] **Stats menus** show the right numbers, gear and skin for you, another player and a mob. They show the moment you opened
      them, and going back to the first one refreshes it.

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

## Changed by the new menu base

Try normal clicks, shift-clicks, right-clicks and dragging in each of these, then close the menu and check that nothing is missing.

- [ ] **Item menus:** crafting table, anvil, reforging, enchanting table and creating an auction.
- [ ] **Storage:** backpacks with several pages, tomes and the wardrobe. The opened backpack or tome can't be moved.
- [ ] **Selling and trash:** enchanted or reforged items still ask you to drag them in by hand.
- [ ] **Enchant twice in a row** without closing the table. The button should update after each one.

## Changed by moving reforging and enchanting out of their menus

- [ ] **Reforge twice in a row.** The button should show your new balance each time. Items without stats say they can't be reforged.
- [ ] **Enchant with the reagents missing,** then pick them up with the table still open. The button should unlock.
- [ ] **Runes:** place some under the table and check that they show in the menu with the right effect.

## Changed by moving slayer quests out of their menus

- [ ] **Start a slayer quest** through the confirmation. The boss bar should show your progress, and you should be charged once.
- [ ] **Auto-Slayer:** turn it on and kill a slayer boss. The next quest should start and charge you, unless you can't afford it.

## Changed by shared paging

- [ ] **Page buttons** are now arrows with a page number in every list: the item browser, enchantments, reforges, fishing loot,
      auctions, the bazaar, recipes, backpacks and the wardrobe. They disappear when everything fits on one page. Check that they
      look right on each menu's background.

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
