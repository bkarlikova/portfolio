package explodingkittens.core.nope

import explodingkittens.core.play.PlayOption

/**
 * What a player is asked during the Nope window: whether to play a Nope against [play]. The time limit is
 * kept by [NopeWindow] alone, which cancels the question when it runs out.
 */
data class NopeRequest(
    val play: PlayOption,
    /** Who has played Nope so far, in order. An odd number means the play is cancelled at the moment, so a
     * new Nope would act as a Yup (rule 12a). */
    val nopedBy: List<Int>,
)
