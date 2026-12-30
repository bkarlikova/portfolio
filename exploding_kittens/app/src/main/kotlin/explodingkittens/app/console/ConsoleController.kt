package explodingkittens.app.console

import explodingkittens.core.nope.NopeRequest
import explodingkittens.core.play.PlayOption
import explodingkittens.core.players.CardQuestion
import explodingkittens.core.players.PlayerController
import explodingkittens.core.players.PlayerView
import kotlinx.coroutines.CancellationException

/**
 * A person at the console. They always type a number from a list, never a card name, so a typo cannot
 * become a different play. A number that is not listed is asked again here; the game never sees it.
 */
class ConsoleController(private val terminal: Terminal) : PlayerController {
    private val questions = Questions(terminal)

    override suspend fun chooseTurnAction(view: PlayerView): PlayOption {
        terminal.print("")
        terminal.print("━━━━━━━━━━ Your turn, player ${view.playerId} (${view.turnsLeft} to take) ━━━━━━━━━━")
        terminal.print("Your hand: ${handLabel(view.hand).ifEmpty { "no cards" }}")
        terminal.print("Opponents: ${view.opponents.joinToString { "player ${it.playerId} (${cardCount(it.handSize)})" }}")
        terminal.print("Cards in the deck: ${view.deckSize}")
        val steps = OptionSteps(view)
        while (true) {
            steps.chosen?.let { return it }
            val step = steps.currentStep()
            val zeroLabel = if (steps.canGoBack) "Back" else null
            val number = questions.chooseFrom(step.question, step.choices.map { it.label }, zeroLabel)
            if (number == BACK) steps.back() else steps.choose(number - 1)
        }
    }

    override suspend fun chooseOne(view: PlayerView, question: CardQuestion, choices: List<String>): Int =
        questions.chooseFrom(question.text, choices) - 1

    override suspend fun chooseNumber(view: PlayerView, question: CardQuestion, range: IntRange): Int =
        questions.askNumber(question.text, range)

    /**
     * Waits for Enter without a timer of its own: the Nope window cancels this question when its time is up,
     * so the time limit is kept in one place.
     *
     * The line just above is the play (or the Nope) being answered, so the question can be short enough to
     * read well within the time limit.
     */
    override suspend fun wantsToNope(view: PlayerView, request: NopeRequest): Boolean {
        terminal.discardPendingInput()
        terminal.print(if (request.nopedBy.size % 2 == 0) "Nope? (press Enter)" else "Nope back? (press Enter)")
        try {
            terminal.readLine()
            return true
        } catch (e: CancellationException) {
            terminal.print("Too late")
            throw e
        }
    }

    private companion object {
        const val BACK = 0
    }
}