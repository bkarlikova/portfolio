package explodingkittens.core.players

/**
 * A question a card asks a player, such as which card to give for a Favor.
 *
 * [text] is for people and may change, or depend on the game, like the deck size in "0 is the top, 27 the
 * bottom". [key] names the question for programs, such as a bot that never gives away a Defuse: it is
 * `<pack id>.<card>.<question>`, unique among the loaded packs, and never changes once released.
 */
data class CardQuestion(val key: String, val text: String)