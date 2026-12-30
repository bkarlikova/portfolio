package explodingkittens.core.state

enum class Direction { CLOCKWISE, COUNTERCLOCKWISE }

/**
 * Whose turn it is, how many turns they have left and which way play goes. Players are known only by id:
 * turn order does not depend on cards, so a change to Player or Hand cannot reach this class.
 *
 * It is also the one place that knows who is still in the game, so the seating and an "eliminated"
 * flag cannot disagree.
 *
 * Skip has no method of its own: it ends one turn (rule 11d), which is [endTurn]. Not drawing a card is
 * decided by the game, not by the turn rules.
 */
class TurnTracker(seating: List<Int>, firstPlayer: Int) {
    private val players: MutableList<Int> = seating.toMutableList()
    private var currentIndex: Int

    var turnsLeft: Int = 1
        private set

    var direction: Direction = Direction.CLOCKWISE
        private set

    /**
     * Goes up each time a turn ends, so the game can tell a turn is over even when the same player takes the
     * next one, as an attacked player does.
     */
    var turnNumber: Int = 0
        private set

    // Only turns forced by an Attack carry over to the next player when the victim attacks back (rule 11a).
    // A normal turn does not, so an Attack after one gives 2 turns, not 3.
    private var turnsComeFromAttack = false

    init {
        require(seating.isNotEmpty()) { "Cannot track turns without players" }
        require(seating.toSet().size == seating.size) { "Player ids must be unique: $seating" }
        require(firstPlayer in seating) { "First player $firstPlayer is not seated: $seating" }
        currentIndex = seating.indexOf(firstPlayer)
    }

    val current: Int
        get() = players[currentIndex]

    /** The players still in the game, in seating order. */
    val activePlayers: List<Int>
        get() = players.toList()

    fun isActive(player: Int): Boolean = player in players

    /** Uses up one turn; when none are left, play passes to the next player. */
    fun endTurn() {
        turnNumber++
        turnsLeft--
        if (turnsLeft == 0) {
            moveToNextPlayer()
            startNormalTurn()
        }
    }

    /** Ends the current player's turns; the next player takes [extraTurns] plus any turns the attacker still owed. */
    fun attack(extraTurns: Int) {
        require(extraTurns > 0) { "An attack must give at least one turn, not $extraTurns" }
        val carriedOver = if (turnsComeFromAttack) turnsLeft else 0
        turnNumber++
        moveToNextPlayer()
        turnsLeft = carriedOver + extraTurns
        turnsComeFromAttack = true
    }

    fun reverse() {
        direction = when (direction) {
            Direction.CLOCKWISE -> Direction.COUNTERCLOCKWISE
            Direction.COUNTERCLOCKWISE -> Direction.CLOCKWISE
        }
    }

    /**
     * Removes [player] from the game. If it was their turn, any turns they still owed are dropped and the
     * next player starts a normal turn (rule 10b).
     */
    fun eliminate(player: Int) {
        val index = players.indexOf(player)
        require(index >= 0) { "Player $player is not in the game" }
        check(players.size > 1) { "Cannot eliminate the last player" }

        players.removeAt(index)
        when {
            index == currentIndex -> {
                // After the removal, the clockwise neighbour has moved into the eliminated player's index.
                currentIndex = when (direction) {
                    Direction.CLOCKWISE -> index.mod(players.size)
                    Direction.COUNTERCLOCKWISE -> (index - 1).mod(players.size)
                }
                turnNumber++
                startNormalTurn()
            }
            index < currentIndex -> currentIndex--
        }
    }

    private fun moveToNextPlayer() {
        val step = when (direction) {
            Direction.CLOCKWISE -> 1
            Direction.COUNTERCLOCKWISE -> -1
        }
        currentIndex = (currentIndex + step).mod(players.size)
    }

    private fun startNormalTurn() {
        turnsLeft = 1
        turnsComeFromAttack = false
    }
}