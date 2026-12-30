package explodingkittens.basegame.plays

import explodingkittens.basegame.BaseGamePack
import explodingkittens.basegame.cards.BaseCard.Attack
import explodingkittens.basegame.cards.BaseCard.Cattermelon
import explodingkittens.basegame.cards.BaseCard.Favor
import explodingkittens.basegame.cards.BaseCard.HairyPotatoCat
import explodingkittens.basegame.cards.BaseCard.SeeTheFuture
import explodingkittens.basegame.cards.BaseCard.Shuffle
import explodingkittens.basegame.cards.BaseCard.Skip
import explodingkittens.basegame.cards.BaseCard.TacoCat
import explodingkittens.basegame.events.CardTaken
import explodingkittens.basegame.events.FutureSeen
import explodingkittens.basegame.events.NothingToGive
import explodingkittens.basegame.events.YouGave
import explodingkittens.basegame.events.YouReceived
import explodingkittens.core.cards.Card
import explodingkittens.core.cards.CoreCard.Nope
import explodingkittens.core.events.InvalidChoice
import explodingkittens.core.fakes.Asked
import explodingkittens.core.fakes.ScenarioBuilder
import explodingkittens.core.fakes.scenario
import explodingkittens.core.players.CardQuestion
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SingleCardsTest {

    private fun baseGame(setup: ScenarioBuilder.() -> Unit) = scenario {
        pack(BaseGamePack())
        setup()
    }

    @Test
    fun `R11a Attack ends the turn without drawing and the next player takes 2 turns`() = runTest {
        val result = baseGame {
            deck(TacoCat, Cattermelon)
            player("Alice", hand = listOf(Attack)) { play(Attack) }
            player("Bob") { pass() }
        }.run()

        assertEquals(listOf("Alice" to 1, "Bob" to 2, "Bob" to 1), result.turnsStarted)
        assertEquals(emptyList<Card>(), result.hand("Alice"))
    }

    @Test
    fun `R11a an attacked player who attacks back gives the next player 4 turns`() = runTest {
        val result = baseGame {
            deck(TacoCat)
            player("Alice", hand = listOf(Attack)) { play(Attack) }
            player("Bob", hand = listOf(Attack)) { play(Attack) }
        }.run()

        assertEquals(listOf("Alice" to 1, "Bob" to 2, "Alice" to 4), result.turnsStarted)
    }

    @Test
    fun `R11d Skip on the last of two attacked turns gives the next player a single turn`() = runTest {
        val result = baseGame {
            deck(TacoCat)
            player("Alice", hand = listOf(Attack)) { play(Attack) }
            player("Bob", hand = listOf(Skip, Skip)) { play(Skip); play(Skip) }
        }.run()

        assertEquals(listOf("Alice" to 1, "Bob" to 2, "Bob" to 1, "Alice" to 1), result.turnsStarted)
        assertEquals(listOf(TacoCat), result.deck)
    }

    @Test
    fun `R11c Shuffle shuffles the deck`() = runTest {
        val deck = List(10) { TacoCat } + List(10) { Cattermelon }

        val result = baseGame {
            deck(*deck.toTypedArray())
            player("Alice", hand = listOf(Shuffle)) { play(Shuffle) }
            player("Bob")
        }.run()

        assertNotEquals(deck, result.deck)
        assertEquals(deck.sortedBy { it.id }, result.deck.sortedBy { it.id })
    }

    @Test
    fun `R11e SeeTheFuture shows the top 3 cards to the player only`() = runTest {
        val result = baseGame {
            deck(TacoCat, Cattermelon, HairyPotatoCat, Attack)
            player("Alice", hand = listOf(SeeTheFuture)) { play(SeeTheFuture) }
            player("Bob")
        }.run()

        val seen = FutureSeen(result.id("Alice"), listOf(TacoCat, Cattermelon, HairyPotatoCat))
        assertTrue(seen in result.seenBy("Alice"))
        assertFalse(result.seenBy("Bob").any { it is FutureSeen })
    }

    @Test
    fun `R11e SeeTheFuture with fewer than 3 cards shows what is left instead of crashing`() = runTest {
        val result = baseGame {
            deck(TacoCat)
            player("Alice", hand = listOf(SeeTheFuture)) { play(SeeTheFuture) }
            player("Bob")
        }.run()

        assertTrue(FutureSeen(result.id("Alice"), listOf(TacoCat)) in result.events)
    }

    @Test
    fun `R11b Favor is offered against every other player, never against yourself`() = runTest {
        val result = baseGame {
            player("Alice", hand = listOf(Favor))
            player("Bob", hand = listOf(Skip))
            player("Carol", hand = listOf(Skip))
        }.run()

        val alice = result.state.player(result.id("Alice"))
        val targets = BaseGamePack().playRules.flatMap { it.optionsFor(alice, result.state) }.map { it.target }
        assertEquals(listOf(result.id("Bob"), result.id("Carol")), targets)
    }

    @Test
    fun `R11b Favor is not offered against a player with no cards`() = runTest {
        val result = baseGame {
            player("Alice", hand = listOf(Favor))
            player("Bob", hand = listOf(Skip))
            player("Carol")
        }.run()

        val alice = result.state.player(result.id("Alice"))
        val targets = BaseGamePack().playRules.flatMap { it.optionsFor(alice, result.state) }.map { it.target }
        assertEquals(listOf(result.id("Bob")), targets)
    }

    @Test
    fun `R11b with Favor the target gives a card of their choice`() = runTest {
        val result = baseGame {
            player("Alice", hand = listOf(Favor)) { play(Favor, target = "Bob") }
            player("Bob", hand = listOf(TacoCat, Skip)) { picks(TacoCat) }
        }.run()

        assertEquals(listOf(TacoCat), result.hand("Alice"))
        assertEquals(listOf(Skip), result.hand("Bob"))
        assertTrue(CardTaken(result.id("Bob"), result.id("Alice")) in result.seenBy("Bob"))
        assertTrue(YouReceived(result.id("Alice"), TacoCat) in result.seenBy("Alice"))
        assertTrue(YouGave(result.id("Bob"), TacoCat) in result.seenBy("Bob"))
    }

    @Test
    fun `R11b each kind of card in the target's hand is offered once to give`() = runTest {
        val result = baseGame {
            player("Alice", hand = listOf(Favor)) { play(Favor, target = "Bob") }
            player("Bob", hand = listOf(TacoCat, Skip, TacoCat)) { picks(Skip) }
        }.run()

        val question = CardQuestion("base.favor.give", "Which card do you give?")
        assertEquals(listOf(Asked(question, choices = listOf("TacoCat", "Skip"))), result.questionsTo("Bob"))
        assertEquals(listOf(Skip), result.hand("Alice"))
    }

    @Test
    fun `R11b a card the target does not hold is refused and the target is asked again`() = runTest {
        val result = baseGame {
            player("Alice", hand = listOf(Favor)) { play(Favor, target = "Bob") }
            player("Bob", hand = listOf(TacoCat, Skip)) { picks(Attack); picks(TacoCat) }
        }.run()

        assertTrue(InvalidChoice(result.id("Bob")) in result.seenBy("Bob"))
        assertEquals(listOf(TacoCat), result.hand("Alice"))
    }

    @Test
    fun `R11b a target with only one kind of card gives it without being asked`() = runTest {
        val result = baseGame {
            player("Alice", hand = listOf(Favor)) { play(Favor, target = "Bob") }
            player("Bob", hand = listOf(TacoCat, TacoCat))
        }.run()

        assertEquals(emptyList<Asked>(), result.questionsTo("Bob"))
        assertEquals(listOf(TacoCat), result.hand("Alice"))
    }

    @Test
    fun `R11b a target who spent their last card on a Nope has nothing to give`() = runTest {
        // Bob Nopes the Favor with his only card, and Alice answers with a Yup, so the Favor goes ahead.
        val result = baseGame {
            player("Alice", hand = listOf(Favor, Nope)) { play(Favor, target = "Bob"); nopes() }
            player("Bob", hand = listOf(Nope)) { nopes() }
        }.run()

        assertTrue(NothingToGive(result.id("Bob")) in result.events)
        assertEquals(emptyList<Card>(), result.hand("Alice"))
    }
}
