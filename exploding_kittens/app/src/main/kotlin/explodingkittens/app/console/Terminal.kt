package explodingkittens.app.console

import kotlinx.coroutines.channels.Channel
import java.io.Console
import java.io.IOException
import java.io.InputStream
import java.io.PrintStream
import kotlin.concurrent.thread

/** Where the console player reads and writes. Tests use a fake one, so the console needs no real keyboard. */
interface Terminal {
    fun print(line: String, style: TextStyle = TextStyle.Plain)

    /** Waits for the next line typed. The wait can be cancelled, which is how the Nope window ends a question. */
    suspend fun readLine(): String

    /** Throws away lines typed before the current question, such as an Enter pressed too late for a Nope. */
    fun discardPendingInput()
}

/** How a line looks. A terminal that cannot show a style prints the line plain. */
enum class TextStyle { Plain, Bold }

/** The keyboard was closed (end of input), so the player can no longer answer. */
class InputClosed : RuntimeException("The input was closed")

/**
 * The real keyboard and screen. [bold] is on only for a real terminal: output sent to a file stays readable
 * text, and the classic Windows console would show the codes instead of bold (Windows Terminal sets
 * WT_SESSION and shows them fine).
 */
class SystemTerminal(
    input: InputStream = System.`in`,
    private val output: PrintStream = System.out,
    private val bold: Boolean = isRealTerminal() &&
        (!System.getProperty("os.name").startsWith("Windows") || System.getenv("WT_SESSION") != null),
) : Terminal {
    private val lines = Channel<String>(Channel.UNLIMITED)

    init {
        // A blocking read cannot be cancelled: after the Nope window closed it would still take the next line,
        // which belongs to another question. So only this thread reads, and questions wait on the channel.
        thread(isDaemon = true, name = "keyboard") {
            try {
                input.bufferedReader().lineSequence().forEach { lines.trySend(it) }
            } catch (e: IOException) {
                // The keyboard can no longer be read; closing the channel below makes readLine report InputClosed.
            } finally {
                lines.close()
            }
        }
    }

    override fun print(line: String, style: TextStyle) =
        output.println(if (style == TextStyle.Bold && bold) "$BOLD$line$RESET" else line)

    override suspend fun readLine(): String = lines.receiveCatching().getOrNull() ?: throw InputClosed()

    override fun discardPendingInput() {
        while (lines.tryReceive().isSuccess) continue
    }

    private companion object {
        const val BOLD = "\u001B[1m"
        const val RESET = "\u001B[0m"

        /**
         * Up to JDK 21 there is a console only for a real terminal. From JDK 22 there is always one, and
         * Console.isTerminal (new in 22, so called by name: the project builds against 21) tells them apart.
         */
        fun isRealTerminal(): Boolean {
            val console = System.console() ?: return false
            return try {
                Console::class.java.getMethod("isTerminal").invoke(console) as Boolean
            } catch (e: NoSuchMethodException) {
                true
            }
        }
    }
}