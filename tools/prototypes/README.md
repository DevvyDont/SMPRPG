# Test prototypes

Rough starting points for the tests planned in milestone M0 of the [roadmap](../../docs/roadmap.md). Nothing here is part of the
build. Delete each one when a real test replaces it.

**`server/`**: small plugins that run inside a test server and log what happened.

- `Probe.java`: a simulated player checks balances, mining, `/pay`, trades and chat.
- `Isle.java`: grows each tree and counts blocks in newly generated terrain.
- `Dupe.java`: repeats the crafting table duplication bug. Once that is fixed, the cursor should stay at 4 planks.

Simulated players skip the normal login, so saved player data doesn't load. Set a difficulty before they join, or the difficulty
menu stays open and blocks every other menu.

**`data/`**: scripts that cross-check ids in recipes, the datapack, the resource pack and structures. They match text, so ids built
while the server runs can look unused.
