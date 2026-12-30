package explodingkittens.core.nope

import explodingkittens.core.cards.Card
import explodingkittens.core.cards.CoreCard.Nope
import explodingkittens.core.cards.Deck
import explodingkittens.core.cards.Hand
import explodingkittens.core.fakes.NopeAnswers
import explodingkittens.core.fakes.TestCard.A
import explodingkittens.core.fakes.TestContext
import explodingkittens.core.play.PlayOption
import explodingkittens.core.players.PlayerController
import explodingkittens.core.state.GameState
import explodingkittens.core.state.Player
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.time.Duration.Companion.seconds

// currentTime reads the virtual clock, which is how these tests check that waiting stops on time.
@OptIn(ExperimentalCoroutinesApi::class)
class NopeWindowTest {

    private val window = NopeWindow(timeout = 5.seconds)
    private val play = PlayOption(listOf(A), "Play A")

    // Alice plays the card; who holds Nopes and how they answer differs per test.
    private fun game(alice: List<Card>, bob: List<Card>, carol: List<Card> = emptyList()): GameState =
        GameState(
            listOf(Player(0, Hand(alice)), Player(1, Hand(bob)), Player(2, Hand(carol))),
            Deck(),
            firstPlayer = 0,
        )

    private fun context(state: GameState, vararg controllers: Pair<Int, PlayerController>) =
        TestContext(state, controllers = controllers.toMap())

    @Test
    fun `R12 the window closes after 5 seconds when nobody plays Nope`() = runTest {
        val state = game(alice = emptyList(), bob = listOf(Nope))
        val bob = NopeAnswers()

        val outcome = window.open(play, state.player(0), context(state, 1 to bob))

        assertFalse(outcome.isCancelled)
        assertEquals(5_000, currentTime)
        assertEquals(1, bob.requests.size)
    }

    @Test
    fun `R12 one Nope cancels the play and goes from the hand to the discard pile`() = runTest {
        val state = game(alice = emptyList(), bob = listOf(Nope))

        val outcome = window.open(play, state.player(0), context(state, 1 to NopeAnswers(1.seconds to true)))

        assertTrue(outcome.isCancelled)
        assertEquals(listOf(1), outcome.nopedBy)
        assertFalse(Nope in state.player(1).hand)
        assertEquals(listOf<Card>(Nope), state.discardPile.toList())
    }

    @Test
    fun `R12a a Yup on top of a Nope lets the play go ahead`() = runTest {
        val state = game(alice = listOf(Nope), bob = listOf(Nope))
        val alice = NopeAnswers(1.seconds to true)
        val bob = NopeAnswers(1.seconds to true)

        val outcome = window.open(play, state.player(0), context(state, 0 to alice, 1 to bob))

        assertEquals(listOf(1, 0), outcome.nopedBy)
        assertFalse(outcome.isCancelled)
    }

    @Test
    fun `R12a three Nopes cancel the play`() = runTest {
        val state = game(alice = listOf(Nope), bob = listOf(Nope, Nope))
        val alice = NopeAnswers(1.seconds to true)
        val bob = NopeAnswers(1.seconds to true, 1.seconds to true)

        val outcome = window.open(play, state.player(0), context(state, 0 to alice, 1 to bob))

        assertEquals(listOf(1, 0, 1), outcome.nopedBy)
        assertTrue(outcome.isCancelled)
        assertEquals(listOf(1, 0), bob.requests.last().nopedBy)
    }

    @Test
    fun `R12 when two players want to Nope, the first to answer plays theirs`() = runTest {
        val state = game(alice = emptyList(), bob = listOf(Nope), carol = listOf(Nope))
        val bob = NopeAnswers(2.seconds to true)
        val carol = NopeAnswers(1.seconds to true)

        val outcome = window.open(play, state.player(0), context(state, 1 to bob, 2 to carol))

        assertEquals(listOf(2), outcome.nopedBy)
        assertTrue(Nope in state.player(1).hand)
    }

    @Test
    fun `R12 a round ends as soon as everyone asked has said no`() = runTest {
        val state = game(alice = emptyList(), bob = listOf(Nope))

        val outcome = window.open(play, state.player(0), context(state, 1 to NopeAnswers(1.seconds to false)))

        assertFalse(outcome.isCancelled)
        assertEquals(1_000, currentTime)
    }

    @Test
    fun `R12 nobody is asked and nothing waits when nobody holds a Nope`() = runTest {
        val state = game(alice = emptyList(), bob = listOf(A))

        val outcome = window.open(play, state.player(0), context(state))

        assertEquals(emptyList<Int>(), outcome.nopedBy)
        assertEquals(0, currentTime)
    }

    @Test
    fun `a player is not asked to Nope their own card`() = runTest {
        val state = game(alice = listOf(Nope), bob = emptyList())
        val alice = NopeAnswers()

        window.open(play, state.player(0), context(state, 0 to alice))

        assertEquals(emptyList<NopeRequest>(), alice.requests)
    }
}
