package explodingkittens.basegame.combos

import explodingkittens.basegame.BaseGamePack
import explodingkittens.basegame.cards.BaseCard.Attack
import explodingkittens.basegame.cards.BaseCard.Defuse
import explodingkittens.basegame.cards.BaseCard.Favor
import explodingkittens.basegame.cards.BaseCard.SeeTheFuture
import explodingkittens.basegame.cards.BaseCard.Skip
import explodingkittens.basegame.cards.BaseCard.TacoCat
import explodingkittens.basegame.events.CardTaken
import explodingkittens.basegame.events.NamedCardMissing
import explodingkittens.basegame.events.YouLost
import explodingkittens.basegame.events.YouReceived
import explodingkittens.core.cards.Card
import explodingkittens.core.fakes.ScenarioBuilder
import explodingkittens.core.fakes.ScenarioResult
import explodingkittens.core.fakes.scenario
import explodingkittens.core.play.PlayOption
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class CombosTest {

    private fun baseGame(setup: ScenarioBuilder.() -> Unit) = scenario {
        pack(BaseGamePack())
        setup()
    }

    // The options a player would be offered, read from the state a scenario ends in.
    private fun ScenarioResult.optionsOf(name: String): List<PlayOption> {
        val player = state.player(id(name))
        return BaseGamePack().playRules.flatMap { it.optionsFor(player, state) }
    }

    @Test
    fun `R11f two of a kind steal the target's only card`() = runTest {
        val result = baseGame {
            player("Alice", hand = listOf(TacoCat, TacoCat)) { play(TacoCat, TacoCat, target = "Bob") }
            player("Bob", hand = listOf(Skip))
        }.run()

        assertEquals(listOf(Skip), result.hand("Alice"))
        assertEquals(emptyList<Card>(), result.hand("Bob"))
        assertTrue(CardTaken(result.id("Bob"), result.id("Alice")) in result.seenBy("Bob"))
        assertTrue(YouReceived(result.id("Alice"), Skip) in result.seenBy("Alice"))
        // Bob did not choose the card, so Bob is told it was taken, not given.
        assertTrue(YouLost(result.id("Bob"), Skip) in result.seenBy("Bob"))
    }

    @Test
    fun `R11f every card in the target's hand can be stolen, including the last one`() = runTest {
        val stolen = (0 until 30).map { seed ->
            baseGame {
                this.seed = seed
                player("Alice", hand = listOf(TacoCat, TacoCat)) { play(TacoCat, TacoCat, target = "Bob") }
                player("Bob", hand = listOf(Skip, Attack, Favor))
            }.run().hand("Alice").single()
        }.toSet()

        assertEquals(setOf(Skip, Attack, Favor), stolen)
    }

    @Test
    fun `R11f a pair can be of any kind, not only cats`() = runTest {
        val result = baseGame {
            player("Alice", hand = listOf(Defuse, Defuse))
            player("Bob", hand = listOf(Skip))
        }.run()

        assertTrue(result.optionsOf("Alice").any { it.cards == listOf(Defuse, Defuse) })
    }

    @Test
    fun `R11f R11g combos are offered against every other player, never against yourself`() = runTest {
        val result = baseGame {
            player("Alice", hand = listOf(TacoCat, TacoCat, TacoCat))
            player("Bob", hand = listOf(Skip))
            player("Carol", hand = listOf(Skip))
        }.run()

        val targets = result.optionsOf("Alice").filter { it.cards.size >= 2 }.map { it.target }.toSet()
        assertEquals(setOf(result.id("Bob"), result.id("Carol")), targets)
    }

    @Test
    fun `R11f R11g a player with no cards is not offered as a target`() = runTest {
        val result = baseGame {
            player("Alice", hand = listOf(TacoCat, TacoCat, TacoCat))
            player("Bob", hand = listOf(Skip))
            player("Carol")
        }.run()

        val targets = result.optionsOf("Alice").filter { it.cards.size >= 2 }.map { it.target }.toSet()
        assertEquals(setOf(result.id("Bob")), targets)
    }

    @Test
    fun `R11g three of a kind take the named card when the target holds it`() = runTest {
        val result = baseGame {
            player("Alice", hand = listOf(TacoCat, TacoCat, TacoCat)) {
                play(TacoCat, TacoCat, TacoCat, target = "Bob", naming = Defuse)
            }
            player("Bob", hand = listOf(Skip, Defuse))
        }.run()

        assertEquals(listOf(Defuse), result.hand("Alice"))
        assertEquals(listOf(Skip), result.hand("Bob"))
    }

    @Test
    fun `R11g naming a card the target does not hold gets nothing, and everyone hears it`() = runTest {
        val result = baseGame {
            deck(Defuse)
            player("Alice", hand = listOf(TacoCat, TacoCat, TacoCat)) {
                play(TacoCat, TacoCat, TacoCat, target = "Bob", naming = Defuse)
            }
            player("Bob", hand = listOf(Skip))
        }.run()

        assertEquals(emptyList<Card>(), result.hand("Alice"))
        assertEquals(listOf(Skip), result.hand("Bob"))
        assertEquals(listOf<Card>(TacoCat, TacoCat, TacoCat), result.discardPile)
        assertTrue(NamedCardMissing(result.id("Bob"), Defuse) in result.seenBy("Bob"))
    }

    @Test
    fun `R11g any card in the game can be named, also one that is only in the deck`() = runTest {
        val result = baseGame {
            deck(SeeTheFuture)
            player("Alice", hand = listOf(TacoCat, TacoCat, TacoCat))
            player("Bob", hand = listOf(Skip))
        }.run()

        val named = result.optionsOf("Alice").mapNotNull { it.namedCard }.toSet()
        assertTrue(SeeTheFuture in named)
        assertFalse(Favor in named)
    }

    @Test
    fun `three of a kind can also be played as a pair`() = runTest {
        val result = baseGame {
            player("Alice", hand = listOf(TacoCat, TacoCat, TacoCat))
            player("Bob", hand = listOf(Skip))
        }.run()

        val sizes = result.optionsOf("Alice").map { it.cards.size }.toSet()
        assertEquals(setOf(2, 3), sizes)
    }
}
