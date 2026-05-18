package eu.neondrift.schafkopf.domain

data class SessionPlayerStats(
    val roundsPlayed: Int,
    val wins: Int,
    val losses: Int,
    val bestGamePts: Int?,
    val worstGamePts: Int?,
)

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
