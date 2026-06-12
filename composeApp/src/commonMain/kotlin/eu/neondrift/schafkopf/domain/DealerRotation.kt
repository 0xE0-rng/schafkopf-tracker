package eu.neondrift.schafkopf.domain

/**
 * Seat numbers are assigned max+1 on join and are never reused, so the set of
 * active seats can have gaps (players left) and exceed the player count.
 * All rotation must therefore walk the sorted seat list instead of doing
 * modulo arithmetic on the seat number.
 */

/** The seat that currently has dealer duty; if its player left, duty falls to the next occupied seat (wrapping). */
fun resolveDealerSeat(activeSeats: List<Int>, currentDealerSeat: Int): Int? {
    if (activeSeats.isEmpty()) return null
    val sorted = activeSeats.sorted()
    if (currentDealerSeat in sorted) return currentDealerSeat
    return sorted.firstOrNull { it > currentDealerSeat } ?: sorted.first()
}

/** The seat that deals after the current dealer (resolved against the occupied seats) has dealt. */
fun nextDealerSeat(activeSeats: List<Int>, currentDealerSeat: Int): Int {
    val current = resolveDealerSeat(activeSeats, currentDealerSeat) ?: return currentDealerSeat
    val sorted = activeSeats.sorted()
    return sorted.firstOrNull { it > current } ?: sorted.first()
}
