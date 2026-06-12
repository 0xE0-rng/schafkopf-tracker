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
    val schneiderIcon: String = "✂️",
    val schwarzIcon: String = "☠️",
    val ramschEnabled: Boolean = true,
    val ramschContraType: RamschContraType = RamschContraType.NONE,
    val ramschContraBonusPts: Int = 0,
    val ramschDurchmarschThreshold: Int = 120,
    val ramschJungfrauEnabled: Boolean = false,
    val ramschJungfrauStacks: Boolean = false,
)

enum class RamschContraType { NONE, GLOBAL, PERSONAL }

enum class ModifierEffectType { MULTIPLY, ADD_FLAT, ADD_LAUFENDE }

enum class ModifierDisplayLocation { ALWAYS, OVERFLOW }

data class Modifier(
    val id: Long = 0,
    val configId: Long,
    val name: String,
    val effectType: ModifierEffectType = ModifierEffectType.MULTIPLY,
    val effectValue: Int = 2,
    val displayLocation: ModifierDisplayLocation = ModifierDisplayLocation.ALWAYS,
    val isEnabled: Boolean = true,
    val sortOrder: Int = 0,
    val requiresModifierId: Long? = null,
    val icon: String = "",
    val triggerResult: String = "",
) {
    fun triggeredByResults(): Set<RoundResult> =
        if (triggerResult.isEmpty()) emptySet()
        else triggerResult.split(",").mapNotNull { runCatching { RoundResult.valueOf(it.trim()) }.getOrNull() }.toSet()
}

/**
 * How a modifier behaves on the record-game page. Derived from the data —
 * the single source of truth for the grouping done in state and UI:
 * - LAUFENDE: no chip; applies automatically from the laufende count
 * - RESULT_TRIGGERED: rendered as a Schneider/Schwarz result chip; applies automatically from the result
 * - TOGGLE: user-toggleable chip (inline or behind the ··· row per displayLocation)
 */
enum class ModifierKind { TOGGLE, RESULT_TRIGGERED, LAUFENDE }

val Modifier.kind: ModifierKind
    get() = when {
        effectType == ModifierEffectType.ADD_LAUFENDE -> ModifierKind.LAUFENDE
        triggerResult.isNotEmpty() -> ModifierKind.RESULT_TRIGGERED
        else -> ModifierKind.TOGGLE
    }

fun Modifier.triggersOnSchneider(): Boolean = triggeredByResults().any {
    it == RoundResult.WIN_SCHNEIDER || it == RoundResult.LOSS_SCHNEIDER
}

fun Modifier.triggersOnSchwarz(): Boolean = triggeredByResults().any {
    it == RoundResult.WIN_SCHWARZ || it == RoundResult.LOSS_SCHWARZ
}

data class AppliedModifier(
    val modifierId: Long,
    val modifierName: String,
    val effectType: ModifierEffectType,
    val effectValue: Int,
    val modifierIcon: String = "",
)

data class GameType(
    val id: Long = 0,
    val configId: Long,
    val name: String,
    val category: GameCategory,
    val baseValuePts: Int,
    val minLaufende: Int = 3,
    val isSie: Boolean = false,
    val isEnabled: Boolean = true,
    val sortOrder: Int = 0,
    val ramschContraType: RamschContraType = RamschContraType.NONE,
    val ramschContraBonusPts: Int = 0,
    val ramschDurchmarschThreshold: Int = 120,
    val ramschJungfrauEnabled: Boolean = false,
    val ramschJungfrauStacks: Boolean = false,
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
    val appliedModifiers: List<AppliedModifier> = emptyList(),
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
