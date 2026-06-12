package eu.neondrift.schafkopf.domain

import kotlin.test.Test
import kotlin.test.assertEquals

class CumulativePointsTest {

    @Test
    fun newestFirstPaymentsAreAccumulatedChronologically() {
        // UI provides rounds newest-first: round 3 = +20, round 2 = -10, round 1 = +5
        val result = cumulativePointsNewestFirst(listOf(20, -10, 5))
        assertEquals(listOf(5, -5, 15), result)
    }

    @Test
    fun roundsWithoutParticipationAreSkipped() {
        // null = player sat out / not involved in that round
        val result = cumulativePointsNewestFirst(listOf(null, 20, null, -10))
        assertEquals(listOf(-10, 10), result)
    }

    @Test
    fun emptyInputYieldsEmptyOutput() {
        assertEquals(emptyList(), cumulativePointsNewestFirst(emptyList()))
    }
}
