package explodingkittens.basegame.events

import explodingkittens.basegame.cards.BaseCard.Defuse
import explodingkittens.basegame.cards.BaseCard.TacoCat
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class BaseGameEventsTest {

    @Test
    fun `everyone sees that a card was taken, and the two players involved read YOU`() {
        val taken = CardTaken(fromId = 0, toId = 2)

        assertEquals("Player 2 took a card from Player 0", taken.text)
        assertEquals("Player 2 took a card from YOU", taken.textFor(0))
        assertEquals("YOU took a card from Player 0", taken.textFor(2))
    }

    @Test
    fun `which card moved is told in short, since the public line already says who`() {
        assertEquals("Lost TacoCat", YouLost(0, TacoCat).text)
        assertEquals("Got TacoCat", YouReceived(2, TacoCat).text)
        assertEquals("Gave TacoCat", YouGave(0, TacoCat).text)
    }

    @Test
    fun `a sentence about the reader keeps its grammar`() {
        assertEquals("YOU have no cards to give", NothingToGive(0).textFor(0))
        assertEquals("Player 0 has no cards to give", NothingToGive(0).textFor(1))
        assertEquals("YOU did not have Defuse", NamedCardMissing(0, Defuse).textFor(0))
    }

    @Test
    fun `the kitten events name the reader as YOU too`() {
        assertEquals("YOU defused an Exploding Kitten and put it back in the deck", KittenDefused(0).textFor(0))
        assertEquals("Player 0 exploded", PlayerExploded(0).textFor(1))
    }

    @Test
    fun `the player who drew the kitten is told why they are asked where it goes`() {
        assertEquals("You drew an Exploding Kitten, your Defuse saves you", SavedByDefuse(0).text)
        assertEquals(0, SavedByDefuse(0).onlyFor)
    }
}