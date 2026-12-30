package explodingkittens.app.console

/**
 * Asks for a number and asks again until an allowed one is typed. A typo is not a choice, so it costs the
 * player nothing; the menu and the console player share this so both treat typos the same way.
 */
class Questions(private val terminal: Terminal) {

    /**
     * Lists [labels] from 1, with [zeroLabel] as choice 0 when given (such as "Back"), and returns the number
     * typed.
     */
    suspend fun chooseFrom(question: String, labels: List<String>, zeroLabel: String? = null): Int {
        terminal.discardPendingInput()
        terminal.print(question)
        if (zeroLabel != null) terminal.print("  0. $zeroLabel")
        labels.forEachIndexed { index, label -> terminal.print("  ${index + 1}. $label") }
        return readNumber(if (zeroLabel != null) 0..labels.size else 1..labels.size)
    }

    /** Asks for a number in [allowed] that is typed directly, not picked from a list. */
    suspend fun askNumber(question: String, allowed: IntRange): Int {
        terminal.discardPendingInput()
        terminal.print(question)
        return readNumber(allowed)
    }

    /** Asks for a line of text, such as an address, and returns it without surrounding spaces. */
    suspend fun askText(question: String): String {
        terminal.discardPendingInput()
        terminal.print(question)
        return terminal.readLine().trim()
    }

    private suspend fun readNumber(allowed: IntRange): Int {
        while (true) {
            val number = terminal.readLine().trim().toIntOrNull()
            if (number != null && number in allowed) return number
            terminal.print("Please enter a number from ${allowed.first} to ${allowed.last}")
        }
    }
}