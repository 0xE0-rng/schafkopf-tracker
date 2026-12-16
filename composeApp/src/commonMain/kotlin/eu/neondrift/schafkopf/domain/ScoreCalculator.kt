package eu.neondrift.schafkopf.domain

import eu.neondrift.schafkopf.domain.model.AppliedModifier
import eu.neondrift.schafkopf.domain.model.GameCategory
import eu.neondrift.schafkopf.domain.model.GameConfig
import eu.neondrift.schafkopf.domain.model.GameType
import eu.neondrift.schafkopf.domain.model.ModifierEffectType
import eu.neondrift.schafkopf.domain.model.RamschContraType
import eu.neondrift.schafkopf.domain.model.RoundResult
import eu.neondrift.schafkopf.domain.model.Transfer

sealed class RoundInput {
    data class Normal(
        val gameType: GameType,
        val config: GameConfig,
        val declarerId: Long,
        val partnerId: Long?,
        val playerIds: List<Long>,
        val result: RoundResult,
        val laufende: Int,
        val appliedModifiers: List<AppliedModifier> = emptyList(),
    ) : RoundInput()

    data class Sie(
        val gameType: GameType,
        val config: GameConfig,
        val declarerId: Long,
        val playerIds: List<Long>,
    ) : RoundInput()

    data class Ramsch(
        val gameType: GameType,
        val config: GameConfig,
        val playerIds: List<Long>,
        val loserId: Long,
        val isDurchmarsch: Boolean,
        val contraPlayerIds: Set<Long>,
        val jungfrauPlayerIds: Set<Long>,
        val klopfenPlayerIds: Set<Long> = emptySet(),
    ) : RoundInput()
}

data class RoundCalculation(
    val valuePts: Int,
    val payments: Map<Long, Int>,
)

object ScoreCalculator {

    fun calculate(input: RoundInput): RoundCalculation {
        return when (input) {
            is RoundInput.Sie -> calculateSie(input)
            is RoundInput.Normal -> calculateNormal(input)
            is RoundInput.Ramsch -> calculateRamsch(input)
        }
    }

    private fun calculateSie(input: RoundInput.Sie): RoundCalculation {
        val gameType = input.gameType
        val baseValue = gameType.baseValuePts
        val opponents = input.playerIds.filter { it != input.declarerId }
        val totalGain = baseValue * opponents.size
        val payments = mutableMapOf<Long, Int>()
        payments[input.declarerId] = totalGain
        for (opp in opponents) {
            payments[opp] = -baseValue
        }
        return RoundCalculation(baseValue, payments)
    }

    private fun calculateNormal(input: RoundInput.Normal): RoundCalculation {
        val gameType = input.gameType
        val playerIds = input.playerIds.distinct()
        require(input.declarerId in playerIds) { "Declarer must be among playing players" }

        var value = gameType.baseValuePts

        // Apply all modifiers in list order — ordering is determined by the caller (sortOrder from ruleset)
        // ADD_LAUFENDE: unitPts × laufendeCount, only when the modifier is included (i.e. count >= minLaufende)
        for (modifier in input.appliedModifiers) {
            when (modifier.effectType) {
                ModifierEffectType.MULTIPLY -> value *= modifier.effectValue
                ModifierEffectType.ADD_FLAT -> value += modifier.effectValue
                ModifierEffectType.ADD_LAUFENDE -> value += modifier.effectValue * input.laufende
            }
        }

        val isWin = input.result == RoundResult.WIN ||
            input.result == RoundResult.WIN_SCHNEIDER ||
            input.result == RoundResult.WIN_SCHWARZ

        val payments = mutableMapOf<Long, Int>()

        when (gameType.category) {
            GameCategory.SAUSPIEL -> {
                require(playerIds.size == 4) { "Sauspiel requires exactly 4 playing players, got ${playerIds.size}" }
                val partnerId = requireNotNull(input.partnerId) { "Sauspiel requires a partner" }
                require(partnerId in playerIds && partnerId != input.declarerId) {
                    "Sauspiel partner must be a distinct playing player"
                }
                val declarers = listOf(input.declarerId, partnerId)
                val defenders = playerIds.filter { it !in declarers }
                for (d in declarers) {
                    payments[d] = if (isWin) value else -value
                }
                for (def in defenders) {
                    payments[def] = if (isWin) -value else value
                }
            }
            GameCategory.WENZ, GameCategory.GEIER, GameCategory.SOLO, GameCategory.CUSTOM -> {
                val opponents = playerIds.filter { it != input.declarerId }
                if (isWin) {
                    payments[input.declarerId] = value * opponents.size
                    for (opp in opponents) payments[opp] = -value
                } else {
                    payments[input.declarerId] = -value * opponents.size
                    for (opp in opponents) payments[opp] = value
                }
            }
            GameCategory.RAMSCH -> {}
        }

        return RoundCalculation(value, payments)
    }

    private fun calculateRamsch(input: RoundInput.Ramsch): RoundCalculation {
        val gameType = input.gameType
        val playerIds = input.playerIds.distinct()
        val playerSet = playerIds.toSet()
        require(input.loserId in playerSet) { "Ramsch loser/winner must be among playing players" }

        val validKlopfen = input.klopfenPlayerIds.intersect(playerSet)
        val validContra = input.contraPlayerIds.intersect(playerSet)
        val validJungfrau = if (input.isDurchmarsch) {
            emptySet()
        } else {
            input.jungfrauPlayerIds.intersect(playerSet) - input.loserId
        }

        var value = gameType.baseValuePts

        // Each player who knocked doubles the stake
        if (validKlopfen.isNotEmpty()) {
            value = value shl validKlopfen.size
        }

        val others = playerIds.filter { it != input.loserId }

        if (gameType.ramschJungfrauEnabled && validJungfrau.isNotEmpty()) {
            if (gameType.ramschJungfrauStacks) {
                value *= (1 shl validJungfrau.size)
            } else {
                value *= 2
            }
        }

        if (gameType.ramschContraType == RamschContraType.GLOBAL && validContra.isNotEmpty()) {
            repeat(validContra.size) { value *= 2 }
        }

        val payments = mutableMapOf<Long, Int>()

        if (input.isDurchmarsch) {
            val winner = input.loserId
            var winnerTotal = 0

            when (gameType.ramschContraType) {
                RamschContraType.NONE, RamschContraType.GLOBAL -> {
                    for (other in others) {
                        payments[other] = (payments[other] ?: 0) - value
                        winnerTotal += value
                    }
                }
                RamschContraType.PERSONAL -> {
                    val winnerContraBonus = if (winner in validContra) gameType.ramschContraBonusPts else 0
                    for (other in others) {
                        val otherContraBonus = if (other in validContra) gameType.ramschContraBonusPts else 0
                        val payment = value + winnerContraBonus + otherContraBonus
                        payments[other] = (payments[other] ?: 0) - payment
                        winnerTotal += payment
                    }
                }
            }
            payments[winner] = winnerTotal
        } else {
            when (gameType.ramschContraType) {
                RamschContraType.NONE, RamschContraType.GLOBAL -> {
                    var loserTotal = 0
                    for (other in others) {
                        payments[other] = (payments[other] ?: 0) + value
                        loserTotal += value
                    }
                    payments[input.loserId] = -loserTotal
                }
                RamschContraType.PERSONAL -> {
                    val loserContraBonus = if (input.loserId in validContra) gameType.ramschContraBonusPts else 0
                    var loserPays = 0
                    for (other in others) {
                        val winnerContraBonus = if (other in validContra) gameType.ramschContraBonusPts else 0
                        val payment = value + loserContraBonus + winnerContraBonus
                        payments[other] = (payments[other] ?: 0) + payment
                        loserPays += payment
                    }
                    payments[input.loserId] = -loserPays
                }
            }
        }

        return RoundCalculation(value, payments)
    }

    fun calculateSettlement(balances: Map<Long, Int>): List<Transfer> {
        val debtors = balances.filter { it.value < 0 }
            .map { Pair(it.key, -it.value) }
            .sortedByDescending { it.second }
            .toMutableList()
        val creditors = balances.filter { it.value > 0 }
            .map { Pair(it.key, it.value) }
            .sortedByDescending { it.second }
            .toMutableList()

        val transfers = mutableListOf<Transfer>()
        var di = 0
        var ci = 0

        while (di < debtors.size && ci < creditors.size) {
            val (debtorId, debtAmount) = debtors[di]
            val (creditorId, creditAmount) = creditors[ci]

            val amount = minOf(debtAmount, creditAmount)
            transfers.add(Transfer(debtorId, creditorId, amount))

            val newDebt = debtAmount - amount
            val newCredit = creditAmount - amount

            if (newDebt == 0) di++
            else debtors[di] = Pair(debtorId, newDebt)

            if (newCredit == 0) ci++
            else creditors[ci] = Pair(creditorId, newCredit)
        }

        return transfers
    }

}
