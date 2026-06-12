package eu.neondrift.schafkopf.domain

data class SessionPlayerStats(
    val roundsPlayed: Int,
    val wins: Int,
    val losses: Int,
    val bestGamePts: Int?,
    val worstGamePts: Int?,
)

/**
 * Builds the chronological cumulative score from a newest-first round list
 * (the order the session detail screen holds rounds in). null = the player
 * was not involved in that round.
 */
fun cumulativePointsNewestFirst(paymentsNewestFirst: List<Int?>): List<Int> {
    var sum = 0
    return paymentsNewestFirst.asReversed().mapNotNull { amount ->
        amount?.let { sum += it; sum }
    }
}

fun computeSessionPlayerStats(playerAmounts: List<Int>): SessionPlayerStats {
    if (playerAmounts.isEmpty()) return SessionPlayerStats(0, 0, 0, null, null)
    return SessionPlayerStats(
        roundsPlayed = playerAmounts.size,
        wins = playerAmounts.count { it > 0 },
        losses = playerAmounts.count { it < 0 },
        bestGamePts = playerAmounts.max(),
        worstGamePts = playerAmounts.min(),
    )
}
