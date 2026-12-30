import org.gradle.api.services.BuildService
import org.gradle.api.services.BuildServiceParameters

/**
 * Collects the test results of every module during one build and prints them as one table when the build
 * ends, because Gradle itself prints no totals. Gradle closes a build service once the build is done.
 */
abstract class TestSummary : BuildService<BuildServiceParameters.None>, AutoCloseable {
    data class Counts(val tests: Long, val passed: Long, val failed: Long, val skipped: Long) {
        operator fun plus(other: Counts) =
            Counts(tests + other.tests, passed + other.passed, failed + other.failed, skipped + other.skipped)
    }

    private val byModule = sortedMapOf<String, Counts>()

    // Modules can run their tests in parallel, so they may report at the same time.
    @Synchronized
    fun add(module: String, counts: Counts) {
        byModule[module] = counts
    }

    @Synchronized
    override fun close() {
        if (byModule.isEmpty()) return
        val total = byModule.values.reduce(Counts::plus)
        val width = maxOf("Total".length, byModule.keys.maxOf { it.length })
        println()
        println(row("Module", listOf("Tests", "Passed", "Failed", "Skipped"), width))
        byModule.forEach { (module, counts) -> println(row(module, counts.cells(), width)) }
        println(row("Total", total.cells(), width))
    }

    private fun Counts.cells() = listOf(tests, passed, failed, skipped).map(Long::toString)

    private fun row(name: String, cells: List<String>, width: Int) =
        name.padEnd(width) + cells.joinToString("") { it.padStart(COLUMN) }

    private companion object {
        const val COLUMN = 9
    }
}