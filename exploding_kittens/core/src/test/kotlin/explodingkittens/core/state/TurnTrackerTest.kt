package explodingkittens.core.state

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class TurnTrackerTest {

    private fun threePlayers(firstPlayer: Int = 0) = TurnTracker(listOf(0, 1, 2), firstPlayer)

    @Test
    fun `the first player starts with one turn, clockwise`() {
        val turns = threePlayers(firstPlayer = 1)

        assertEquals(1, turns.current)
        assertEquals(1, turns.turnsLeft)
        assertEquals(Direction.CLOCKWISE, turns.direction)
    }

    @Test
    fun `endTurn passes play clockwise and wraps around`() {
        val turns = threePlayers(firstPlayer = 1)

        turns.endTurn()
        assertEquals(2, turns.current)
        turns.endTurn()
        assertEquals(0, turns.current)
    }

    @Test
    fun `seating must be non-empty, unique and contain the first player`() {
        assertThrows<IllegalArgumentException> { TurnTracker(emptyList(), 0) }
        assertThrows<IllegalArgumentException> { TurnTracker(listOf(0, 0), 0) }
        assertThrows<IllegalArgumentException> { TurnTracker(listOf(0, 1), 5) }
    }

    @Test
    fun `R11a attack ends the turn and the next player takes 2 turns`() {
        val turns = threePlayers()

        turns.attack(extraTurns = 2)

        assertEquals(1, turns.current)
        assertEquals(2, turns.turnsLeft)
    }

    @Test
    fun `R11a an attacked player keeps playing until both turns are taken`() {
        val turns = threePlayers()
        turns.attack(extraTurns = 2)

        turns.endTurn()
        assertEquals(1, turns.current)
        assertEquals(1, turns.turnsLeft)

        turns.endTurn()
        assertEquals(2, turns.current)
        assertEquals(1, turns.turnsLeft)
    }

    @Test
    fun `R11a attacking back on the first attacked turn gives the next player 4 turns`() {
        val turns = threePlayers()
        turns.attack(extraTurns = 2)

        turns.attack(extraTurns = 2)

        assertEquals(2, turns.current)
        assertEquals(4, turns.turnsLeft)
    }

    @Test
    fun `R11a attacking back on the second attacked turn gives the next player 3 turns`() {
        val turns = threePlayers()
        turns.attack(extraTurns = 2)
        turns.endTurn()

        turns.attack(extraTurns = 2)

        assertEquals(2, turns.current)
        assertEquals(3, turns.turnsLeft)
    }

    @Test
    fun `R11a an attack from an earlier round does not stack with a new one`() {
        val turns = threePlayers()
        turns.attack(extraTurns = 2)
        turns.endTurn()
        turns.endTurn()

        turns.attack(extraTurns = 2)

        assertEquals(0, turns.current)
        assertEquals(2, turns.turnsLeft)
    }

    @Test
    fun `R11d skip on the last attacked turn gives the next player a single turn`() {
        val turns = threePlayers()
        turns.attack(extraTurns = 2)
        turns.endTurn()

        turns.endTurn() // Skip

        assertEquals(2, turns.current)
        assertEquals(1, turns.turnsLeft)
    }

    @Test
    fun `reverse makes play go counterclockwise and back`() {
        val turns = threePlayers()

        turns.reverse()
        turns.endTurn()
        assertEquals(Direction.COUNTERCLOCKWISE, turns.direction)
        assertEquals(2, turns.current)

        turns.reverse()
        turns.endTurn()
        assertEquals(0, turns.current)
    }

    @Test
    fun `R10b an exploded attacked player takes no more turns and the next player gets one turn`() {
        val turns = threePlayers()
        turns.attack(extraTurns = 2)

        turns.eliminate(1)

        assertEquals(2, turns.current)
        assertEquals(1, turns.turnsLeft)
        assertFalse(turns.isActive(1))
    }

    @Test
    fun `R10b eliminating the current player counterclockwise passes to the previous seat`() {
        val turns = threePlayers(firstPlayer = 1)
        turns.reverse()

        turns.eliminate(1)

        assertEquals(0, turns.current)
    }

    @Test
    fun `R10b eliminating the last seat clockwise wraps to the first seat`() {
        val turns = threePlayers(firstPlayer = 2)

        turns.eliminate(2)

        assertEquals(0, turns.current)
    }

    @Test
    fun `eliminating another player keeps the current turn and skips them later`() {
        val turns = threePlayers(firstPlayer = 2)
        turns.attack(extraTurns = 2)

        turns.eliminate(1)

        assertEquals(0, turns.current)
        assertEquals(2, turns.turnsLeft)
        assertEquals(listOf(0, 2), turns.activePlayers)
        turns.endTurn()
        turns.endTurn()
        assertEquals(2, turns.current)
    }

    @Test
    fun `eliminating an unknown or the last player is an error`() {
        val turns = TurnTracker(listOf(0, 1), 0)

        assertThrows<IllegalArgumentException> { turns.eliminate(7) }
        turns.eliminate(1)
        assertThrows<IllegalStateException> { turns.eliminate(0) }
    }

    @Test
    fun `turnNumber goes up whenever a turn ends, also when the same player goes again`() {
        val turns = threePlayers()

        turns.attack(extraTurns = 2)
        assertEquals(1, turns.turnNumber)
        turns.endTurn()
        assertEquals(2, turns.turnNumber)
        assertEquals(1, turns.current)
        turns.eliminate(1)
        assertEquals(3, turns.turnNumber)
    }

    @Test
    fun `eliminating a player whose turn it is not leaves turnNumber alone`() {
        val turns = threePlayers()

        turns.eliminate(2)

        assertEquals(0, turns.turnNumber)
    }

    @Test
    fun `an attack must give at least one turn`() {
        assertThrows<IllegalArgumentException> { threePlayers().attack(extraTurns = 0) }
    }
}