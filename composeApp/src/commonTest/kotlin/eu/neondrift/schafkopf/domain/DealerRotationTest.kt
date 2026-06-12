package eu.neondrift.schafkopf.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DealerRotationTest {

    @Test
    fun contiguousSeatsRotateInOrder() {
        val seats = listOf(0, 1, 2, 3, 4)
        assertEquals(2, resolveDealerSeat(seats, 2))
        assertEquals(3, nextDealerSeat(seats, 2))
        assertEquals(0, nextDealerSeat(seats, 4))
    }

    @Test
    fun gapSeatIsSkippedWhenAdvancing() {
        // player at seat 2 left; a 6th player joined at seat 5
        val seats = listOf(0, 1, 3, 4, 5)
        assertEquals(3, nextDealerSeat(seats, 1))
        assertEquals(5, nextDealerSeat(seats, 4))
        assertEquals(0, nextDealerSeat(seats, 5))
    }

    @Test
    fun missingCurrentSeatResolvesToNextOccupiedSeat() {
        val seats = listOf(0, 1, 3, 4, 5)
        // the dealer at seat 2 left: their duty falls to the next occupied seat
        assertEquals(3, resolveDealerSeat(seats, 2))
        // and after that player dealt, rotation continues past them
        assertEquals(4, nextDealerSeat(seats, 2))
    }

    @Test
    fun missingCurrentSeatPastEndWrapsAround() {
        val seats = listOf(1, 2, 3)
        assertEquals(1, resolveDealerSeat(seats, 7))
        assertEquals(2, nextDealerSeat(seats, 7))
    }

    @Test
    fun emptySeatsResolveToNull() {
        assertNull(resolveDealerSeat(emptyList(), 0))
        assertEquals(0, nextDealerSeat(emptyList(), 0))
    }

    @Test
    fun singleSeatAlwaysDeals() {
        assertEquals(3, resolveDealerSeat(listOf(3), 0))
        assertEquals(3, nextDealerSeat(listOf(3), 3))
    }
}
