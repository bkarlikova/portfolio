package explodingkittens.app.players

import explodingkittens.core.fakes.TestCard.A
import explodingkittens.core.nope.NopeRequest
import explodingkittens.core.play.PlayOption
import explodingkittens.core.players.CardQuestion
import explodingkittens.core.players.PlayerController
import explodingkittens.core.players.PlayerView
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

// currentTime reads the virtual clock, so the pause is checked without waiting for real.
@OptIn(ExperimentalCoroutinesApi::class)
class PacedControllerTest {

    private val option = PlayOption(listOf(A), "A")
    private val view = PlayerView(0, listOf(A), emptyList(), deckSize = 3, turnsLeft = 1, options = listOf(option))

    // Answers at once, so any time that passes is the pause.
    private val instant = object : PlayerController {
        override suspend fun chooseTurnAction(view: PlayerView) = option

        override suspend fun chooseOne(view: PlayerView, question: CardQuestion, choices: List<String>) = 1

        override suspend fun chooseNumber(view: PlayerView, question: CardQuestion, range: IntRange) = 2

        override suspend fun wantsToNope(view: PlayerView, request: NopeRequest) = true
    }

    private val paced = PacedController(instant)

    private suspend fun <T> TestScope.afterOneSecond(expected: T, answer: suspend () -> T) {
        val start = currentTime
        assertEquals(expected, answer())
        assertEquals(1000, currentTime - start)
    }

    @Test
    fun `every answer is passed on unchanged after one second`() = runTest {
        afterOneSecond(option) { paced.chooseTurnAction(view) }
        afterOneSecond(1) { paced.chooseOne(view, CardQuestion("test.question", "Which?"), listOf("A", "B")) }
        afterOneSecond(2) { paced.chooseNumber(view, CardQuestion("test.question", "Where?"), 0..3) }
        afterOneSecond(true) { paced.wantsToNope(view, NopeRequest(option, emptyList())) }
    }
}