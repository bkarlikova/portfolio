package explodingkittens.network.client

import explodingkittens.core.cards.Card
import explodingkittens.core.nope.NopeRequest
import explodingkittens.core.play.PlayOption
import explodingkittens.core.players.OpponentInfo
import explodingkittens.core.players.PlayerView
import explodingkittens.network.protocol.NopeData
import explodingkittens.network.protocol.OptionData
import explodingkittens.network.protocol.ViewData

// The client rebuilds the game objects its PlayerController expects from a message, so the same console
// player (or a bot) works on a client as in a local game.

/** A card known only by its id and note: the client needs no card pack to show it. */
data class RemoteCard(override val id: String, override val note: String? = null) : Card

// Every card of the view gets its note, so a card in an option still equals the same card in the hand.
fun ViewData.toView(): PlayerView {
    val card = { id: String -> RemoteCard(id, notes[id]) }
    return PlayerView(
        playerId = playerId,
        hand = hand.map(card),
        opponents = opponents.map { OpponentInfo(it.playerId, it.handSize) },
        deckSize = deckSize,
        turnsLeft = turnsLeft,
        options = options.map { it.toOption(card) },
    )
}

fun OptionData.toOption(card: (String) -> RemoteCard = ::RemoteCard) =
    PlayOption(cards.map(card), description, target, namedCard?.let(card))

fun NopeData.toRequest() = NopeRequest(play.toOption(), nopedBy)