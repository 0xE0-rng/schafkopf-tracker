package eu.neondrift.schafkopf.domain.model

import java.time.Instant

data class Player(
    val id: Long = 0,
    val name: String,
    val totalBalanceCents: Int = 0,
    val createdAt: Instant = Instant.now(),
)

data class Session(
    val id: Long = 0,
    val name: String,
    val gameConfigId: Long,
    val status: SessionStatus = SessionStatus.ACTIVE,
    val startedAt: Instant = Instant.now(),
    val endedAt: Instant? = null,
)

enum class SessionStatus { ACTIVE, FINISHED }

data class SessionPlayer(
    val sessionId: Long,
    val playerId: Long,
    val playerName: String,
    val joinedAt: Instant = Instant.now(),
    val leftAt: Instant? = null,
    val balanceCents: Int = 0,
)

data class GameConfig(
    val id: Long = 0,
    val name: String,
    val isDefault: Boolean = false,
    val gameTypes: List<GameType> = emptyList(),
    val laufendeValueCents: Int = 10,
    val schneiderBonusCents: Int = 10,
    val schwarzBonusCents: Int = 10,
)

data class GameType(
    val id: Long = 0,
    val configId: Long,
    val name: String,
    val category: GameCategory,
    val baseValueCents: Int,
    val minLaufende: Int,
    val isTout: Boolean = false,
    val isSie: Boolean = false,
    val playerCount: Int = 4,
    val isEnabled: Boolean = true,
    val sortOrder: Int = 0,
)

enum class GameCategory {
    SAUSPIEL,
    WENZ,
    GEIER,
    SOLO,
    RAMSCH,
    CUSTOM,
}

data class Round(
    val id: Long = 0,
    val sessionId: Long,
    val gameTypeId: Long,
    val gameTypeName: String,
    val declarerId: Long,
    val partnerId: Long? = null,
    val result: RoundResult,
    val laufende: Int = 0,
    val kontra: Boolean = false,
    val re: Boolean = false,
    val valueCents: Int,
    val payments: List<RoundPayment> = emptyList(),
    val playedAt: Instant = Instant.now(),
    val note: String = "",
)

enum class RoundResult {
    WIN,
    WIN_SCHNEIDER,
    WIN_SCHWARZ,
    LOSS,
    LOSS_SCHNEIDER,
    LOSS_SCHWARZ,
}

data class RoundPayment(
    val roundId: Long,
    val playerId: Long,
    val amountCents: Int,
)
