package eu.neondrift.schafkopf.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SessionPlayerStatsTest {

    @Test
    fun emptyPaymentsYieldsZeroStats() {
        val stats = computeSessionPlayerStats(emptyList())
        assertEquals(0, stats.roundsPlayed)
        assertEquals(0, stats.wins)
        assertEquals(0, stats.losses)
        assertNull(stats.bestGamePts)
        assertNull(stats.worstGamePts)
    }

    @Test
    fun singleWinCounted() {
        val stats = computeSessionPlayerStats(listOf(10))
        assertEquals(1, stats.roundsPlayed)
        assertEquals(1, stats.wins)
        assertEquals(0, stats.losses)
        assertEquals(10, stats.bestGamePts)
        assertEquals(10, stats.worstGamePts)
    }

    @Test
    fun singleLossCounted() {
        val stats = computeSessionPlayerStats(listOf(-30))
        assertEquals(1, stats.roundsPlayed)
        assertEquals(0, stats.wins)
        assertEquals(1, stats.losses)
        assertEquals(-30, stats.bestGamePts)
        assertEquals(-30, stats.worstGamePts)
    }

    @Test
    fun mixedRoundsCountedCorrectly() {
        val stats = computeSessionPlayerStats(listOf(10, -30, 20, -10, 50))
        assertEquals(5, stats.roundsPlayed)
        assertEquals(3, stats.wins)
        assertEquals(2, stats.losses)
        assertEquals(50, stats.bestGamePts)
        assertEquals(-30, stats.worstGamePts)
    }

    @Test
    fun zeroPaymentsNotCountedAsWinOrLoss() {
        val stats = computeSessionPlayerStats(listOf(0, 10, -5))
        assertEquals(3, stats.roundsPlayed)
        assertEquals(1, stats.wins)
        assertEquals(1, stats.losses)
    }
}
