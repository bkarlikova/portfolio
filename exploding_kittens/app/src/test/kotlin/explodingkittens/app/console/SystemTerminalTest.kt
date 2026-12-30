package explodingkittens.app.console

import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.PipedInputStream
import java.io.PipedOutputStream
import java.io.PrintStream
import kotlin.time.Duration.Companion.milliseconds

// Uses real threads and a real clock, because what matters is how the keyboard thread and the questions meet.
class SystemTerminalTest {

    @Test
    fun `a cancelled question does not take the line typed after it`() = runBlocking {
        val keyboard = PipedOutputStream()
        val terminal = SystemTerminal(PipedInputStream(keyboard))

        assertNull(withTimeoutOrNull(50.milliseconds) { terminal.readLine() })
        keyboard.write("2\n".toByteArray())
        keyboard.flush()

        assertEquals("2", terminal.readLine())
        keyboard.close()
    }

    @Test
    fun `bold lines get the terminal's bold code, and stay plain when the output is not a terminal`() {
        val styledOutput = ByteArrayOutputStream()
        val plainOutput = ByteArrayOutputStream()

        SystemTerminal(ByteArrayInputStream(ByteArray(0)), PrintStream(styledOutput), bold = true).print("A", TextStyle.Bold)
        SystemTerminal(ByteArrayInputStream(ByteArray(0)), PrintStream(plainOutput), bold = false).print("A", TextStyle.Bold)

        assertEquals("\u001B[1mA\u001B[0m${System.lineSeparator()}", styledOutput.toString())
        assertEquals("A${System.lineSeparator()}", plainOutput.toString())
    }

    @Test
    fun `reading after the input has ended reports it instead of waiting forever`() = runBlocking {
        val terminal = SystemTerminal(ByteArrayInputStream("1\n".toByteArray()))

        assertEquals("1", terminal.readLine())
        assertThrows<InputClosed> { runBlocking { terminal.readLine() } }
        Unit
    }
}