package explodingkittens.app.console

import kotlinx.coroutines.awaitCancellation

/**
 * A terminal with scripted answers: each [answers] line is typed once a question is waiting for it.
 * When they run out, reading waits like a person who does not type, until it is cancelled.
 */
class FakeTerminal(vararg answers: String) : Terminal {
    val printed = mutableListOf<String>()

    /** The lines of [printed] that were printed in bold. */
    val bold = mutableListOf<String>()
    private val answers = ArrayDeque(answers.toList())
    private val typedEarly = ArrayDeque<String>()

    /** A line typed before the next question was asked, such as an Enter pressed too late for a Nope. */
    fun typeEarly(line: String) = typedEarly.addLast(line)

    override fun print(line: String, style: TextStyle) {
        printed += line
        if (style == TextStyle.Bold) bold += line
    }

    override suspend fun readLine(): String =
        typedEarly.removeFirstOrNull() ?: answers.removeFirstOrNull() ?: awaitCancellation()

    override fun discardPendingInput() = typedEarly.clear()
}