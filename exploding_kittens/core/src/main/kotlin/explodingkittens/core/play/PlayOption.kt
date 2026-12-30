package explodingkittens.core.play

import explodingkittens.core.cards.Card

/**
 * One complete play a player can choose right now: the cards, plus the target and the named card when the
 * play needs them. Rules offer only legal options, so a player picks from a list instead of typing a play,
 * and cannot choose an illegal one, such as themself or a missing player as the target (rule 11b).
 *
 * It is plain data that every player sees, bots and remote clients too. Which [PlayRule] offered it stays
 * with the game, so a client can rebuild an option from a message without needing any rule.
 */
data class PlayOption(
    val cards: List<Card>,
    /**
     * Written by the rule, so a client can show plays from a new card pack without being changed. It names
     * the cards only, such as "Two TacoCat": the game adds the target and the named card itself, so each
     * player can read their own part as "YOU".
     */
    val description: String,
    val target: Int? = null,
    /** The card asked for with three of a kind (rule 11g). */
    val namedCard: Card? = null,
)
