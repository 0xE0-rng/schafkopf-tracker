package eu.neondrift.schafkopf.domain.model

import kotlinx.datetime.Clock
import kotlinx.datetime.Instant

data class Player(
    val id: Long = 0,
    val name: String,
    val totalBalancePts: Int = 0,
    val createdAt: Instant = Clock.System.now(),
)

data class Session(
    val id: Long = 0,
    val name: String,
    val gameConfigId: Long,
    val status: SessionStatus = SessionStatus.ACTIVE,
    val pointValueNumerator: Int = 1,
    val pointValueDenominator: Int = 1,
    val currentDealerSeat: Int = 0,
    val startedAt: Instant = Clock.System.now(),
    val endedAt: Instant? = null,
)

enum class SessionStatus { ACTIVE, FINISHED }

data class SessionPlayer(
    val id: Long = 0,
    val sessionId: Long,
    val playerId: Long,
    val playerName: String,
    val seatOrder: Int = 0,
    val joinedAt: Instant = Clock.System.now(),
    val leftAt: Instant? = null,
    val balancePts: Int = 0,
)

data class GameConfig(
    val id: Long = 0,
    val name: String,
    val isDefault: Boolean = false,
    val laufendeUnitPts: Int = 10,
    val schneiderBonusPts: Int = 10,
    val schwarzBonusPts: Int = 10,
    val kontraEnabled: Boolean = true,
    val reEnabled: Boolean = true,
    val ramschEnabled: Boolean = true,
    val ramschContraType: RamschContraType = RamschContraType.NONE,
    val ramschContraBonusPts: Int = 0,
    val ramschDurchmarschThreshold: Int = 120,
    val ramschJungfrauEnabled: Boolean = false,
    val ramschJungfrauStacks: Boolean = false,
)

enum class RamschContraType { NONE, GLOBAL, PERSONAL }

data class GameType(
    val id: Long = 0,
    val configId: Long,
    val name: String,
    val category: GameCategory,
    val baseValuePts: Int,
    val minLaufende: Int = 3,
    val isTout: Boolean = false,
    val isSie: Boolean = false,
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
    val gameCategory: GameCategory,
    val declarerId: Long? = null,
    val partnerId: Long? = null,
    val sittingOutPlayerId: Long? = null,
    val result: RoundResult,
    val isDurchmarsch: Boolean = false,
    val laufende: Int = 0,
    val kontra: Boolean = false,
    val re: Boolean = false,
    val valuePts: Int,
    val note: String = "",
    val playedAt: Instant = Clock.System.now(),
    val dealerSeat: Int = 0,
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
    val amountPts: Int,
)

data class Transfer(
    val fromPlayerId: Long,
    val toPlayerId: Long,
    val amountPts: Int,
)
