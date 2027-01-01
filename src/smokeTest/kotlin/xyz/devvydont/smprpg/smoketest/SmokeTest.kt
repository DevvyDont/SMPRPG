package xyz.devvydont.smprpg.smoketest

import java.io.File
import java.util.logging.Level
import java.util.logging.Logger

/**
 * One check. The script runs on the main thread and can `yield` a number of ticks to let the server carry on before the
 * next line runs.
 */
class SmokeTest(val name: String, val script: suspend SequenceScope<Long>.() -> Unit)

fun expect(condition: Boolean, message: () -> String) {
    if (!condition)
        throw AssertionError(message())
}

fun <T> expectEquals(expected: T, actual: T, what: String) =
    expect(expected == actual) { "$what should be $expected but was $actual" }

/** Collects results in a file, one line each. The last line is only written if every test got to run. */
class TestResults(private val file: File, private val logger: Logger) {

    init {
        file.writeText("")
    }

    fun passed(name: String) = write("PASS $name")

    fun failed(name: String, failure: Throwable) {
        logger.log(Level.SEVERE, "Test failed: $name", failure)
        write("FAIL $name: ${failure.message ?: failure}")
    }

    fun finish() = write(FINISHED)

    private fun write(line: String) {
        logger.info(line)
        file.appendText(line + "\n")
    }

    private companion object {
        /** Also checked in build.gradle. */
        const val FINISHED = "FINISHED"
    }
}
