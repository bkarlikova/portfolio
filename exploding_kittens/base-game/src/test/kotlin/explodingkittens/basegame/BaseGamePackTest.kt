package explodingkittens.basegame

import explodingkittens.basegame.cards.BaseCard
import explodingkittens.basegame.cards.BaseCard.Defuse
import explodingkittens.basegame.cards.BaseCard.ExplodingKitten
import explodingkittens.core.CardPack
import explodingkittens.core.GameConfig
import explodingkittens.core.GameSetup
import explodingkittens.core.cards.CoreCard
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.ValueSource
import java.util.ServiceLoader
import kotlin.random.Random

class BaseGamePackTest {

    @Test
    fun `only the cat cards say they have no effect, the others are explained by their name`() {
        val cats = setOf(
            BaseCard.HairyPotatoCat, BaseCard.Cattermelon, BaseCard.RainbowRalphingCat,
            BaseCard.TacoCat, BaseCard.OverweightBikiniCat,
        )
        BaseCard.entries.forEach { card ->
            assertEquals(if (card in cats) "no effect" else null, card.note, card.id)
        }
    }

    private val pack = BaseGamePack()

    @ParameterizedTest(name = "R3a: {0} players → {1} Defuse in the deck")
    @CsvSource("2, 2", "3, 2", "4, 2", "5, 1")
    fun `R3a the deck has 2 Defuse for 2-4 players and 1 for 5`(players: Int, defuses: Int) {
        assertEquals(defuses, pack.deckBeforeDeal(players).count { it == Defuse })
    }

    @ParameterizedTest(name = "R3: {1} × {0}")
    @CsvSource(
        "Attack, 4", "Favor, 4", "Shuffle, 4", "Skip, 4", "SeeTheFuture, 5",
        "HairyPotatoCat, 4", "Cattermelon, 4", "RainbowRalphingCat, 4", "TacoCat, 4", "OverweightBikiniCat, 4",
    )
    fun `R3b-l the deck has the right number of each card`(card: BaseCard, count: Int) {
        assertEquals(count, pack.deckBeforeDeal(3).count { it == card })
    }

    @Test
    fun `R3d the deck has 5 Nope cards`() {
        assertEquals(5, pack.deckBeforeDeal(3).count { it == CoreCard.Nope })
    }

    @Test
    fun `R3 no Exploding Kitten is in the deck before dealing`() {
        assertTrue(ExplodingKitten !in pack.deckBeforeDeal(5))
    }

    @Test
    fun `R2 every player starts with one Defuse`() {
        assertEquals(listOf(Defuse), pack.startingCards())
    }

    @ParameterizedTest(name = "R6: {0} players")
    @ValueSource(ints = [2, 3, 4, 5])
    fun `R6 one Exploding Kitten fewer than players is added after dealing`(players: Int) {
        assertEquals(List(players - 1) { ExplodingKitten }, pack.deckAfterDeal(players))
    }

    @ParameterizedTest(name = "{0} players")
    @ValueSource(ints = [2, 3, 4, 5])
    fun `R2-R6 a full setup deals 8 cards each and leaves the kittens in the deck`(players: Int) {
        val state = GameSetup(Random(0)).create(GameConfig(playerCount = players, packIds = listOf("base")), listOf(pack)).state

        assertTrue(state.players.all { it.hand.size == 8 && it.hand.count(Defuse) >= 1 })
        assertEquals(players - 1, state.deck.toList().count { it == ExplodingKitten })
    }

    @Test
    fun `the base game is found through ServiceLoader, like any card pack`() {
        val found = ServiceLoader.load(CardPack::class.java).map { it.id }

        assertEquals(listOf("base"), found)
    }

    @Test
    fun `R15 the base pack says it is the base game, so it is always played and the menu offers only expansions`() {
        assertTrue(pack.isBaseGame)
    }
}
