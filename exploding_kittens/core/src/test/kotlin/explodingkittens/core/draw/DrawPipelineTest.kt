package explodingkittens.core.draw

import explodingkittens.core.GameContext
import explodingkittens.core.cards.Card
import explodingkittens.core.cards.Deck
import explodingkittens.core.fakes.RecordingHandler
import explodingkittens.core.fakes.TestCard.A
import explodingkittens.core.fakes.TestCard.B
import explodingkittens.core.fakes.TestContext
import explodingkittens.core.state.GameState
import explodingkittens.core.state.Player
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class DrawPipelineTest {

    private val player = Player(0)
    private val state = GameState(listOf(player, Player(1)), Deck(), firstPlayer = 0)

    @Test
    fun `a card no handler takes goes into the hand`() = runTest {
        val handler = RecordingHandler(takes = B)
        val context = TestContext(state, listOf(handler))

        context.draws.onDraw(A, player, context)

        assertEquals(listOf(A), player.hand.toList())
        assertEquals(emptyList<Card>(), handler.handled)
    }

    @Test
    fun `a card a handler takes goes to that handler, not into the hand`() = runTest {
        val handler = RecordingHandler(takes = A)
        val context = TestContext(state, listOf(handler))

        context.draws.onDraw(A, player, context)

        assertEquals(listOf(A), handler.handled)
        assertEquals(emptyList<Card>(), player.hand.toList())
    }

    @Test
    fun `when two handlers take the same card, the later one in the list runs first and can keep it`() = runTest {
        val base = RecordingHandler(takes = A)
        val expansion = RecordingHandler(takes = A)
        val context = TestContext(state, listOf(base, expansion))

        context.draws.onDraw(A, player, context)

        assertEquals(listOf(A), expansion.handled)
        assertEquals(emptyList<Card>(), base.handled)
    }

    @Test
    fun `a handler can leave the card to the handler below it`() = runTest {
        val base = RecordingHandler(takes = A)
        val expansion = RecordingHandler(takes = A, passesOn = true)
        val context = TestContext(state, listOf(base, expansion))

        context.draws.onDraw(A, player, context)

        assertEquals(listOf(A), expansion.handled)
        assertEquals(listOf(A), base.handled)
        assertEquals(emptyList<Card>(), player.hand.toList())
    }

    @Test
    fun `a card passed on by every handler goes into the hand`() = runTest {
        val handler = RecordingHandler(takes = A, passesOn = true)
        val context = TestContext(state, listOf(handler))

        context.draws.onDraw(A, player, context)

        assertEquals(listOf(A), handler.handled)
        assertEquals(listOf(A), player.hand.toList())
    }

    @Test
    fun `a handler that passes a card on twice is stopped, so the handlers below never run twice`() = runTest {
        val base = RecordingHandler(takes = A)
        val faulty = object : DrawHandler {
            override fun handles(card: Card) = card == A

            override suspend fun handle(card: Card, player: Player, context: GameContext, next: suspend () -> Unit) {
                next()
                next()
            }
        }
        val context = TestContext(state, listOf(base, faulty))

        val error = assertThrows<IllegalStateException> { context.draws.onDraw(A, player, context) }

        assertEquals(listOf(A), base.handled)
        assertTrue("A" in error.message!!)
    }

    @Test
    fun `a handler below that takes other cards is skipped when the card is passed on`() = runTest {
        val other = RecordingHandler(takes = B)
        val base = RecordingHandler(takes = A)
        val expansion = RecordingHandler(takes = A, passesOn = true)
        val context = TestContext(state, listOf(base, other, expansion))

        context.draws.onDraw(A, player, context)

        assertEquals(listOf(A), base.handled)
        assertEquals(emptyList<Card>(), other.handled)
    }
}
