package explodingkittens.basegame.kitten

import explodingkittens.basegame.BaseGamePack
import explodingkittens.basegame.cards.BaseCard.Cattermelon
import explodingkittens.basegame.cards.BaseCard.Defuse
import explodingkittens.basegame.cards.BaseCard.ExplodingKitten
import explodingkittens.basegame.cards.BaseCard.TacoCat
import explodingkittens.basegame.events.KittenDefused
import explodingkittens.basegame.events.PlayerExploded
import explodingkittens.basegame.events.SavedByDefuse
import explodingkittens.core.GameContext
import explodingkittens.core.cards.Card
import explodingkittens.core.draw.DrawHandler
import explodingkittens.core.events.InvalidChoice
import explodingkittens.core.fakes.Asked
import explodingkittens.core.fakes.ScenarioBuilder
import explodingkittens.core.fakes.scenario
import explodingkittens.core.players.CardQuestion
import explodingkittens.core.state.Player
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ExplodingKittenHandlerTest {

    private fun baseGame(setup: ScenarioBuilder.() -> Unit) = scenario {
        pack(BaseGamePack())
        setup()
    }

    @Test
    fun `R10 a player with a Defuse uses it and stays in the game`() = runTest {
        val result = baseGame {
            deck(ExplodingKitten, TacoCat)
            player("Alice", hand = listOf(Defuse)) { pass(); picksNumber(0) }
            player("Bob")
        }.run()

        assertFalse(result.isOut("Alice"))
        assertEquals(emptyList<Card>(), result.hand("Alice"))
        assertEquals(listOf<Card>(Defuse), result.discardPile)
        assertTrue(KittenDefused(result.id("Alice")) in result.events)
    }

    @Test
    fun `R10 only the player who drew the kitten is told their Defuse saves them, before it is defused`() = runTest {
        val result = baseGame {
            deck(ExplodingKitten, TacoCat)
            player("Alice", hand = listOf(Defuse)) { pass(); picksNumber(0) }
            player("Bob")
        }.run()

        val alice = result.id("Alice")
        val seenByAlice = result.seenBy("Alice")
        assertTrue(seenByAlice.indexOf(SavedByDefuse(alice)) in 0 until seenByAlice.indexOf(KittenDefused(alice)))
        assertFalse(result.seenBy("Bob").any { it is SavedByDefuse })
    }

    @Test
    fun `R10a the defused kitten goes back where the player chose`() = runTest {
        val result = baseGame {
            deck(ExplodingKitten, TacoCat, Cattermelon)
            player("Alice", hand = listOf(Defuse)) { pass(); picksNumber(1) }
            player("Bob")
        }.run()

        assertEquals(listOf(TacoCat, ExplodingKitten, Cattermelon), result.deck)
    }

    @Test
    fun `R10a the player is asked for a place from the top to the bottom of the deck`() = runTest {
        val result = baseGame {
            deck(ExplodingKitten, TacoCat, Cattermelon)
            player("Alice", hand = listOf(Defuse)) { pass(); picksNumber(0) }
            player("Bob")
        }.run()

        val question = CardQuestion("base.defuse.place", "Where do you put the Exploding Kitten back? 0 is the top, 2 the bottom")
        val asked = Asked(question, range = 0..2)
        assertEquals(listOf(asked), result.questionsTo("Alice"))
    }

    @Test
    fun `R10a when the deck is empty, the kitten goes back as its only card without a question`() = runTest {
        val result = baseGame {
            deck(ExplodingKitten)
            player("Alice", hand = listOf(Defuse)) { pass() }
            player("Bob")
        }.run()

        assertEquals(emptyList<Asked>(), result.questionsTo("Alice"))
        assertEquals(listOf<Card>(ExplodingKitten), result.deck)
    }

    @Test
    fun `R10a a place outside the deck is refused and asked again instead of crashing`() = runTest {
        val result = baseGame {
            deck(ExplodingKitten, TacoCat)
            player("Alice", hand = listOf(Defuse)) { pass(); picksNumber(9); picksNumber(-1); picksNumber(1) }
            player("Bob")
        }.run()

        assertEquals(2, result.seenBy("Alice").count { it == InvalidChoice(result.id("Alice")) })
        assertEquals(listOf(TacoCat, ExplodingKitten), result.deck)
    }

    // Works like the Streaking Kitten expansion card: whoever holds [keeper] keeps a drawn Exploding Kitten
    // in their hand, and anyone else gets the base game's Defuse or explosion.
    private class KeepsKittenWith(private val keeper: Card) : DrawHandler {
        override fun handles(card: Card): Boolean = card == ExplodingKitten

        override suspend fun handle(card: Card, player: Player, context: GameContext, next: suspend () -> Unit) {
            if (keeper in player.hand) player.hand.add(card) else next()
        }
    }

    @Test
    fun `R14 an expansion's handler sees the kitten before the base game and can keep it`() = runTest {
        val result = baseGame {
            handlers(KeepsKittenWith(Cattermelon))
            deck(ExplodingKitten, TacoCat)
            player("Alice", hand = listOf(Cattermelon)) { pass() }
            player("Bob")
        }.run()

        assertFalse(result.isOut("Alice"))
        assertEquals(listOf(Cattermelon, ExplodingKitten), result.hand("Alice"))
    }

    @Test
    fun `R14 an expansion's handler leaves the kitten to the base game when its card is not held`() = runTest {
        val result = baseGame {
            handlers(KeepsKittenWith(Cattermelon))
            deck(ExplodingKitten, TacoCat)
            player("Alice", hand = listOf(Defuse)) { pass(); picksNumber(0) }
            player("Bob")
        }.run()

        assertTrue(KittenDefused(result.id("Alice")) in result.events)
        assertEquals(listOf(ExplodingKitten, TacoCat), result.deck)
    }

    @Test
    fun `R10b a player without a Defuse explodes and discards their hand and the kitten`() = runTest {
        val result = baseGame {
            deck(ExplodingKitten)
            player("Alice", hand = listOf(TacoCat)) { pass() }
            player("Bob")
            player("Carol")
        }.run()

        assertTrue(result.isOut("Alice"))
        assertEquals(listOf<Card>(TacoCat, ExplodingKitten).sortedBy { it.id }, result.discardPile.sortedBy { it.id })
        assertTrue(PlayerExploded(result.id("Alice")) in result.seenBy("Bob"))
    }

    @Test
    fun `R10b R13 when the second-to-last player explodes, the other one wins`() = runTest {
        val result = baseGame {
            deck(ExplodingKitten)
            player("Alice") { pass() }
            player("Bob")
        }.run()

        assertEquals("Bob", result.winner)
    }
}
