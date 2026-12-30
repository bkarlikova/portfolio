package explodingkittens.network.protocol

import explodingkittens.core.nope.NopeRequest
import explodingkittens.core.play.PlayOption
import explodingkittens.core.players.PlayerView

// The server turns game objects into messages. An answer is the number of the option chosen, which the
// server maps back to its own option.

/** What [playerId] may see, with each card's note sent along, since the client may not have the card's pack. */
fun PlayerView.toData() = ViewData(
    playerId = playerId,
    hand = hand.map { it.id },
    opponents = opponents.map { OpponentData(it.playerId, it.handSize) },
    deckSize = deckSize,
    turnsLeft = turnsLeft,
    options = options.map { it.toData() },
    notes = hand.mapNotNull { card -> card.note?.let { card.id to it } }.toMap(),
)

/** A play for the client to show. Only its position in the list comes back, never the play itself. */
fun PlayOption.toData() = OptionData(cards.map { it.id }, description, target, namedCard?.id)

/** The play that can be Noped and who Noped it so far, so the client can ask its player. */
fun NopeRequest.toData() = NopeData(play.toData(), nopedBy)