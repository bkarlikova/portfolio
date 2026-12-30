package explodingkittens.core.nope

import explodingkittens.core.GameContext
import explodingkittens.core.cards.CoreCard
import explodingkittens.core.events.NopePlayed
import explodingkittens.core.play.PlayOption
import explodingkittens.core.players.PlayerView
import explodingkittens.core.state.GameState
import explodingkittens.core.state.Player
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** Who played Nope against a play, in order. An odd number of Nopes cancels it (rule 12a). */
data class NopeOutcome(val nopedBy: List<Int>) {
    val isCancelled: Boolean
        get() = nopedBy.size % 2 == 1
}

/**
 * The time after a card is played in which other players may stop it with a Nope (rule 12).
 *
 * Players are asked in parallel, but only this coroutine changes the game: the questions just answer yes or
 * no, and the window then moves the Nope from the hand to the discard pile. Nothing is changed from two
 * places at once, so no locks are needed.
 */
class NopeWindow(private val timeout: Duration = 5.seconds) {

    /**
     * Runs rounds until one passes without a Nope. Each round asks every player who holds a Nope, except
     * the one who played the card being answered, and the first to say yes plays theirs.
     */
    suspend fun open(play: PlayOption, player: Player, context: GameContext): NopeOutcome {
        val nopedBy = mutableListOf<Int>()
        var lastToPlay = player
        while (true) {
            val request = NopeRequest(play, nopedBy.toList())
            val noper = firstToNope(holdersOfNope(context.state, except = lastToPlay), request, context) ?: break
            noper.hand.remove(CoreCard.Nope)
            context.state.discardPile.add(listOf(CoreCard.Nope))
            context.publish(NopePlayed(noper.id))
            nopedBy.add(noper.id)
            lastToPlay = noper
        }
        return NopeOutcome(nopedBy)
    }

    private fun holdersOfNope(state: GameState, except: Player): List<Player> =
        state.activePlayers.filter { it != except && CoreCard.Nope in it.hand }

    /** The first candidate to say yes within the timeout, or null if nobody does. */
    private suspend fun firstToNope(candidates: List<Player>, request: NopeRequest, context: GameContext): Player? {
        if (candidates.isEmpty()) return null
        // Views are made before the questions start, so the parallel questions never read the game state.
        val questions = candidates.map { it to PlayerView.of(context.state, it) }
        return withTimeoutOrNull(timeout) {
            coroutineScope {
                val yes = Channel<Player>(Channel.UNLIMITED)
                val asking = questions.map { (candidate, view) ->
                    launch {
                        if (context.controllerOf(candidate).wantsToNope(view, request)) yes.send(candidate)
                    }
                }
                val allAnswered = launch { asking.joinAll() }
                // A yes is listed first, so it wins if the last answer and a yes arrive together.
                val first = select<Player?> {
                    yes.onReceive { it }
                    allAnswered.onJoin { null }
                }
                coroutineContext.cancelChildren()
                first
            }
        }
    }
}
