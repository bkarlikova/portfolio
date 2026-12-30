package explodingkittens.core.play

import explodingkittens.core.fakes.TestCard.A
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Test

class PlayOptionTest {

    @Test
    fun `options with the same play are equal, so an answer rebuilt from a message matches the offer`() {
        assertEquals(PlayOption(listOf(A, A), "Two A", target = 1), PlayOption(listOf(A, A), "Two A", target = 1))
    }

    @Test
    fun `the same cards on another target are a different option`() {
        assertNotEquals(PlayOption(listOf(A, A), "Two A", target = 1), PlayOption(listOf(A, A), "Two A", target = 2))
    }
}