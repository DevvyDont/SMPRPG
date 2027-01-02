# Testing

There are two kinds of tests, and CI runs both on every pull request.

- **Unit tests** check logic that needs no server, such as formulas, balances and search. They are in `src/test/kotlin`, take seconds,
  and run as part of `./gradlew build`.
- **The smoke test** checks everything else on a real server.

## Smoke test

`./gradlew smokeTest` boots a throwaway Paper server with the plugin, plays through a list of checks with a simulated player, restarts
the server on the same world, and checks what survived. It takes about two minutes.

- **Plugins are downloaded** in the versions listed in `build.gradle`, and checked against a checksum. Nothing in `run/` needs setting
  up. Update the list when you upgrade a plugin on the real server.
- **If the ProtocolLib download "changed"**, a newer dev build replaced the one we use. Try the new one, then update its checksum.
- **It runs in `build/smoke-server`** on port 25599 with a new world each time, so it never touches `run/`, and a server started with
  `runServer` can keep running.
- **When something fails**, the build fails and names the check. The full log is `build/smoke-server/logs/latest.log`. Use the first
  boot's log in the same folder if the restart ran too.

## Adding a check

Tests are in `src/smokeTest/kotlin`. Each `SmokeTest` is a name and a script. `yield(5)` lets the server run for 5 ticks before the
next line.

```kotlin
SmokeTest("dragging in the crafting grid still works") {
    val player = TestPlayer.fresh()
    MenuCraftingTable(player.bukkit).openMenu()
    yield(MENU_TICKS)
    player.bukkit.setItemOnCursor(item(Material.OAK_LOG, 4))
    player.drag(10, 11)
    yield(MENU_TICKS)
    expectEquals(2, player.menu.getItem(10)?.amount, "logs in the first slot")
}
```

Add new tests to the `all()` list of their class. To check something after a restart, set it up in `RestartTests.preparation` and
check it in `RestartTests.all`.

**Make sure a new test can fail.** Run it once without the fix. Two checks looked fine here while proving nothing: one read old
results, and one dragged over a single slot, which the server treats as a normal click.

## What it can't check

The simulated player has no client and skips the login. `TestPlayer.join` does load the data saved when a player with that name last
left. Anything visual, and the login itself, still needs a person. See [`playtest-checklist.md`](playtest-checklist.md).
