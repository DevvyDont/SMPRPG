package xyz.devvydont.smprpg.smoketest

import org.bukkit.Bukkit
import org.bukkit.plugin.java.JavaPlugin
import java.io.File

/**
 * Runs every [SmokeTest] one after another, writes the results to a file that the build reads, and stops the server.
 * The build boots the server twice on the same world, so the second boot can check what the first one left behind.
 */
class SmokeTestPlugin : JavaPlugin() {

    override fun onEnable() {
        val isRestart = File(FIRST_BOOT_RESULTS).exists()
        val results = TestResults(File(if (isRestart) RESTART_RESULTS else FIRST_BOOT_RESULTS), logger)
        val tests = if (isRestart) RestartTests().all() + MobTests().afterRestart() + ItemFileTests().afterRestart() else DataTests().all() + ItemFileTests().all() + MenuTests().all() + MenuItemSlotTests().all() + ReforgeAndEnchantTests().all() + SlayerTests().all() + StationTests().all() + GameplayTests().all() + DamageTests().all() + MobTests().all() + StatTests().all() + SnapshotTests().all() + MobTests().preparation() + ItemFileTests().preparation() + RestartTests().preparation()
        Bukkit.getScheduler().runTaskLater(this, Runnable { runNext(ArrayDeque(tests), results) }, STARTUP_TICKS)
    }

    private fun runNext(remaining: ArrayDeque<SmokeTest>, results: TestResults) {
        val test = remaining.removeFirstOrNull()
        if (test == null) {
            results.finish()
            Bukkit.shutdown()
            return
        }

        runStep(test, iterator { test.script(this) }, results) { runNext(remaining, results) }
    }

    /** Runs a test until it next waits, then schedules the rest of it. */
    private fun runStep(test: SmokeTest, steps: Iterator<Long>, results: TestResults, onFinished: () -> Unit) {
        val waitTicks = try {
            if (steps.hasNext()) steps.next() else null
        } catch (failure: Throwable) { // A broken test or plugin can throw anything, and must not stop the other tests.
            results.failed(test.name, failure)
            onFinished()
            return
        }

        if (waitTicks == null) {
            results.passed(test.name)
            onFinished()
            return
        }

        Bukkit.getScheduler().runTaskLater(this, Runnable { runStep(test, steps, results, onFinished) }, waitTicks)
    }

    private companion object {
        /** Relative to the server folder, and also named in build.gradle. */
        const val FIRST_BOOT_RESULTS = "smoke-first-boot.txt"
        const val RESTART_RESULTS = "smoke-restart.txt"

        /** CraftEngine reloads its blocks and recipes shortly after startup. */
        const val STARTUP_TICKS = 200L
    }
}
