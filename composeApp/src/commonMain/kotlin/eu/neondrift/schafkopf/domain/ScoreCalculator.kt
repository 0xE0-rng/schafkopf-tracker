package eu.neondrift.schafkopf.domain

import eu.neondrift.schafkopf.domain.model.GameCategory
import eu.neondrift.schafkopf.domain.model.GameConfig
import eu.neondrift.schafkopf.domain.model.GameType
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
        val kontra: Boolean,
        val re: Boolean,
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
        val config = input.config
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
        val config = input.config
        val gameType = input.gameType

        var value = gameType.baseValuePts

        // Laufende bonus
        if (input.laufende >= gameType.minLaufende) {
            value += input.laufende * config.laufendeUnitPts
        }

        // Schneider/Schwarz bonus
        when (input.result) {
            RoundResult.WIN_SCHNEIDER, RoundResult.LOSS_SCHNEIDER -> {
                value += config.schneiderBonusPts
            }
            RoundResult.WIN_SCHWARZ, RoundResult.LOSS_SCHWARZ -> {
                value += config.schneiderBonusPts + config.schwarzBonusPts
            }
            else -> {}
        }

        // Kontra/Re multipliers
        if (input.kontra) value *= 2
        if (input.re) value *= 2

        val isWin = input.result == RoundResult.WIN ||
            input.result == RoundResult.WIN_SCHNEIDER ||
            input.result == RoundResult.WIN_SCHWARZ

        val payments = mutableMapOf<Long, Int>()

        when (gameType.category) {
            GameCategory.SAUSPIEL -> {
                // 2v2 jeder-gegen-jeden: each declarer exchanges value with each defender
                val declarers = listOfNotNull(input.declarerId, input.partnerId)
                val defenders = input.playerIds.filter { it !in declarers }
                for (d in declarers) {
                    for (def in defenders) {
                        if (isWin) {
                            payments[d] = (payments[d] ?: 0) + value
                            payments[def] = (payments[def] ?: 0) - value
                        } else {
                            payments[d] = (payments[d] ?: 0) - value
                            payments[def] = (payments[def] ?: 0) + value
                        }
                    }
                }
            }
            GameCategory.WENZ, GameCategory.GEIER, GameCategory.SOLO, GameCategory.CUSTOM -> {
                // 1v3: soloist gets/pays value from/to each opponent
                val opponents = input.playerIds.filter { it != input.declarerId }
                if (isWin) {
                    payments[input.declarerId] = value * opponents.size
                    for (opp in opponents) payments[opp] = -value
                } else {
                    payments[input.declarerId] = -value * opponents.size
                    for (opp in opponents) payments[opp] = value
                }
            }
            GameCategory.RAMSCH -> {
                // Should not happen in Normal input
            }
        }

        return RoundCalculation(value, payments)
    }

    private fun calculateRamsch(input: RoundInput.Ramsch): RoundCalculation {
        val config = input.config
        val gameType = input.gameType
        var value = gameType.baseValuePts

        val others = input.playerIds.filter { it != input.loserId }

        // Jungfrau multiplier
        if (config.ramschJungfrauEnabled && input.jungfrauPlayerIds.isNotEmpty()) {
            if (config.ramschJungfrauStacks) {
                // 2^n per jungfrau player
                val n = input.jungfrauPlayerIds.size
                value *= (1 shl n)
            } else {
                // ×2 regardless of count
                value *= 2
            }
        }

        val payments = mutableMapOf<Long, Int>()

        if (input.isDurchmarsch) {
            // Durchmarsch: winner is loserId, others pay them
            val winner = input.loserId
            var winnerTotal = 0

            when (config.ramschContraType) {
                RamschContraType.NONE -> {
                    for (other in others) {
                        payments[other] = (payments[other] ?: 0) - value
                        winnerTotal += value
                    }
                }
                RamschContraType.GLOBAL -> {
                    var globalValue = value
                    // Each contra doubles game value for all
                    val contraCount = input.contraPlayerIds.size
                    repeat(contraCount) { globalValue *= 2 }
                    for (other in others) {
                        payments[other] = (payments[other] ?: 0) - globalValue
                        winnerTotal += globalValue
                    }
                }
                RamschContraType.PERSONAL -> {
                    // payment(opponent→winner) = value + (winnerContra) + (opponentContra)
                    val winnerContraBonus = if (winner in input.contraPlayerIds) config.ramschContraBonusPts else 0
                    for (other in others) {
                        val otherContraBonus = if (other in input.contraPlayerIds) config.ramschContraBonusPts else 0
                        val payment = value + winnerContraBonus + otherContraBonus
                        payments[other] = (payments[other] ?: 0) - payment
                        winnerTotal += payment
                    }
                }
            }
            payments[winner] = winnerTotal
        } else {
            // Normal Ramsch: loser pays all others
            when (config.ramschContraType) {
                RamschContraType.NONE -> {
                    var loserTotal = 0
                    for (other in others) {
                        payments[other] = (payments[other] ?: 0) + value
                        loserTotal += value
                    }
                    payments[input.loserId] = -loserTotal
                }
                RamschContraType.GLOBAL -> {
                    var globalValue = value
                    val contraCount = input.contraPlayerIds.size
                    repeat(contraCount) { globalValue *= 2 }
                    var loserTotal = 0
                    for (other in others) {
                        payments[other] = (payments[other] ?: 0) + globalValue
                        loserTotal += globalValue
                    }
                    payments[input.loserId] = -loserTotal
                }
                RamschContraType.PERSONAL -> {
                    // payment(loser→winner) = value + (loserContra) + (winnerContra)
                    val loserContraBonus = if (input.loserId in input.contraPlayerIds) config.ramschContraBonusPts else 0
                    var loserPays = 0
                    for (other in others) {
                        val winnerContraBonus = if (other in input.contraPlayerIds) config.ramschContraBonusPts else 0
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
        // Greedy algorithm: minimize number of transfers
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

    fun Int.toCentsDisplay(numerator: Int, denominator: Int): String {
        return if (numerator == 1 && denominator == 1) {
            "${this}pt"
        } else {
            val cents = this * numerator / denominator
            "${cents}ct"
        }
    }
}
