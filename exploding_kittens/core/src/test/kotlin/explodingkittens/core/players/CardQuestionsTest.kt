package explodingkittens.core.players

import explodingkittens.core.cards.Deck
import explodingkittens.core.events.InvalidChoice
import explodingkittens.core.fakes.TestContext
import explodingkittens.core.nope.NopeRequest
import explodingkittens.core.play.PlayOption
import explodingkittens.core.state.GameState
import explodingkittens.core.state.Player
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class CardQuestionsTest {

    /** Answers a card's questions with [answers] in order, and remembers what it was asked. */
    private class Answers(vararg answers: Int) : PlayerController {
        private val left = ArrayDeque(answers.toList())
        val asked = mutableListOf<CardQuestion>()

        override suspend fun chooseOne(view: PlayerView, question: CardQuestion, choices: List<String>): Int {
            asked += question
            return left.removeFirst()
        }

        override suspend fun chooseNumber(view: PlayerView, question: CardQuestion, range: IntRange): Int {
            asked += question
            return left.removeFirst()
        }

        override suspend fun chooseTurnAction(view: PlayerView): PlayOption = error("Only a card's questions are asked here")

        override suspend fun wantsToNope(view: PlayerView, request: NopeRequest): Boolean = error("Only a card's questions are asked here")
    }

    private val alice = Player(0)
    private val state = GameState(listOf(alice, Player(1)), Deck(), firstPlayer = 0)

    private fun context(answers: Answers) = TestContext(state, controllers = mapOf(alice.id to answers))

    @Test
    fun `the answer to a list question is the index of the choice, and an unlisted one is asked again`() = runTest {
        val answers = Answers(5, 1)
        val context = context(answers)

        val chosen = context.askToChoose(alice, CardQuestion("test.question", "Which?"), listOf("A", "B"))

        assertEquals(1, chosen)
        assertEquals(listOf(InvalidChoice(alice.id)), context.events)
    }

    @Test
    fun `with a single choice there is nothing to decide, so nobody is asked`() = runTest {
        val answers = Answers()

        assertEquals(0, context(answers).askToChoose(alice, CardQuestion("test.question", "Which?"), listOf("A")))
        assertEquals(emptyList<CardQuestion>(), answers.asked)
    }

    @Test
    fun `a list question without choices is a card pack's mistake, named instead of asked forever`() = runTest {
        val discard = CardQuestion("test.garbage.discard", "Which card do you discard?")

        val error = assertThrows<IllegalArgumentException> { context(Answers()).askToChoose(alice, discard, emptyList()) }

        assertTrue("Which card do you discard?" in error.message!! && "test.garbage.discard" in error.message!!)
    }

    @Test
    fun `a number outside the range is asked again`() = runTest {
        val answers = Answers(9, -1, 2)
        val context = context(answers)

        assertEquals(2, context.askForNumber(alice, CardQuestion("test.question", "Where?"), 0..3))
        assertEquals(2, context.events.count { it == InvalidChoice(alice.id) })
    }

    @Test
    fun `R10a with a single possible number, such as an empty deck, nobody is asked`() = runTest {
        val answers = Answers()

        assertEquals(0, context(answers).askForNumber(alice, CardQuestion("test.question", "Where?"), 0..0))
        assertEquals(emptyList<CardQuestion>(), answers.asked)
    }

    @Test
    fun `a number question with an empty range is a card pack's mistake`() = runTest {
        assertThrows<IllegalArgumentException> { context(Answers()).askForNumber(alice, CardQuestion("test.question", "Where?"), 3..2) }
    }
}