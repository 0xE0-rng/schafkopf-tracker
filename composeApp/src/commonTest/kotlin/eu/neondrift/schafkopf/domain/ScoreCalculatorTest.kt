package eu.neondrift.schafkopf.domain

import eu.neondrift.schafkopf.domain.model.AppliedModifier
import eu.neondrift.schafkopf.domain.model.GameCategory
import eu.neondrift.schafkopf.domain.model.GameConfig
import eu.neondrift.schafkopf.domain.model.GameType
import eu.neondrift.schafkopf.domain.model.ModifierEffectType
import eu.neondrift.schafkopf.domain.model.RamschContraType
import eu.neondrift.schafkopf.domain.model.RoundResult
import kotlin.test.Test
import kotlin.test.assertEquals

class ScoreCalculatorTest {

    private val config = GameConfig(
        id = 1L,
        name = "Test",
        isDefault = false,
        laufendeUnitPts = 10,
        schneiderBonusPts = 10,
        schwarzBonusPts = 10,
        ramschEnabled = true,
        ramschContraType = RamschContraType.NONE,
        ramschContraBonusPts = 0,
        ramschDurchmarschThreshold = 120,
        ramschJungfrauEnabled = false,
        ramschJungfrauStacks = false,
    )

    private fun sauspielType(baseValuePts: Int = 10) = GameType(
        id = 1L, configId = 1L, name = "Sauspiel",
        category = GameCategory.SAUSPIEL, baseValuePts = baseValuePts,
        minLaufende = 3,
    )

    private fun soloType(baseValuePts: Int = 50) = GameType(
        id = 2L, configId = 1L, name = "Farbsolo",
        category = GameCategory.SOLO, baseValuePts = baseValuePts,
        minLaufende = 3,
    )

    private fun wenzType(baseValuePts: Int = 50) = GameType(
        id = 3L, configId = 1L, name = "Wenz",
        category = GameCategory.WENZ, baseValuePts = baseValuePts,
        minLaufende = 2,
    )

    private fun ramschType(baseValuePts: Int = 10) = GameType(
        id = 4L, configId = 1L, name = "Ramsch",
        category = GameCategory.RAMSCH, baseValuePts = baseValuePts,
        minLaufende = 0,
    )

    private fun multiplyModifier(name: String, value: Int = 2) = AppliedModifier(
        modifierId = 0L, modifierName = name,
        effectType = ModifierEffectType.MULTIPLY, effectValue = value,
    )

    private fun addFlatModifier(name: String, value: Int) = AppliedModifier(
        modifierId = 0L, modifierName = name,
        effectType = ModifierEffectType.ADD_FLAT, effectValue = value,
    )

    private fun laufendeModifier(unitPts: Int = 10) = AppliedModifier(
        modifierId = 0L, modifierName = "Laufende",
        effectType = ModifierEffectType.ADD_LAUFENDE, effectValue = unitPts,
    )

    @Test
    fun sauspielWin() {
        val input = RoundInput.Normal(
            gameType = sauspielType(baseValuePts = 10),
            config = config.copy(laufendeUnitPts = 10, schneiderBonusPts = 10),
            declarerId = 1L,
            partnerId = 3L,
            playerIds = listOf(1L, 2L, 3L, 4L),
            result = RoundResult.WIN,
            laufende = 0,
        )
        val calc = ScoreCalculator.calculate(input)
        assertEquals(10, calc.valuePts)
        assertEquals(+10, calc.payments[1L])
        assertEquals(-10, calc.payments[2L])
        assertEquals(+10, calc.payments[3L])
        assertEquals(-10, calc.payments[4L])
    }

    @Test
    fun sauspielLoss() {
        val input = RoundInput.Normal(
            gameType = sauspielType(baseValuePts = 10),
            config = config.copy(laufendeUnitPts = 10, schneiderBonusPts = 10),
            declarerId = 1L,
            partnerId = 3L,
            playerIds = listOf(1L, 2L, 3L, 4L),
            result = RoundResult.LOSS,
            laufende = 0,
        )
        val calc = ScoreCalculator.calculate(input)
        assertEquals(-10, calc.payments[1L])
        assertEquals(+10, calc.payments[2L])
        assertEquals(-10, calc.payments[3L])
        assertEquals(+10, calc.payments[4L])
    }

    @Test
    fun soloWin() {
        val input = RoundInput.Normal(
            gameType = soloType(baseValuePts = 50),
            config = config,
            declarerId = 1L,
            partnerId = null,
            playerIds = listOf(1L, 2L, 3L, 4L),
            result = RoundResult.WIN,
            laufende = 0,
        )
        val calc = ScoreCalculator.calculate(input)
        assertEquals(50, calc.valuePts)
        assertEquals(+150, calc.payments[1L])
        assertEquals(-50, calc.payments[2L])
        assertEquals(-50, calc.payments[3L])
        assertEquals(-50, calc.payments[4L])
    }

    @Test
    fun soloLoss() {
        val input = RoundInput.Normal(
            gameType = soloType(baseValuePts = 50),
            config = config,
            declarerId = 1L,
            partnerId = null,
            playerIds = listOf(1L, 2L, 3L, 4L),
            result = RoundResult.LOSS,
            laufende = 0,
        )
        val calc = ScoreCalculator.calculate(input)
        assertEquals(-150, calc.payments[1L])
        assertEquals(+50, calc.payments[2L])
        assertEquals(+50, calc.payments[3L])
        assertEquals(+50, calc.payments[4L])
    }

    @Test
    fun wenzWin() {
        val input = RoundInput.Normal(
            gameType = wenzType(baseValuePts = 50),
            config = config,
            declarerId = 1L,
            partnerId = null,
            playerIds = listOf(1L, 2L, 3L, 4L),
            result = RoundResult.WIN,
            laufende = 0,
        )
        val calc = ScoreCalculator.calculate(input)
        assertEquals(+150, calc.payments[1L])
        assertEquals(-50, calc.payments[2L])
    }

    @Test
    fun schneiderBonus() {
        // Schneider bonus is now an ADD_FLAT result-triggered modifier passed via appliedModifiers
        val input = RoundInput.Normal(
            gameType = soloType(baseValuePts = 50),
            config = config,
            declarerId = 1L,
            partnerId = null,
            playerIds = listOf(1L, 2L, 3L, 4L),
            result = RoundResult.WIN_SCHNEIDER,
            laufende = 0,
            appliedModifiers = listOf(addFlatModifier("Schneider", 10)),
        )
        val calc = ScoreCalculator.calculate(input)
        assertEquals(60, calc.valuePts)
        assertEquals(+180, calc.payments[1L])
    }

    @Test
    fun schwarzBonus() {
        // Schwarz bonus stacks on Schneider: both ADD_FLAT modifiers are applied
        val input = RoundInput.Normal(
            gameType = soloType(baseValuePts = 50),
            config = config,
            declarerId = 1L,
            partnerId = null,
            playerIds = listOf(1L, 2L, 3L, 4L),
            result = RoundResult.WIN_SCHWARZ,
            laufende = 0,
            appliedModifiers = listOf(addFlatModifier("Schneider", 10), addFlatModifier("Schwarz", 10)),
        )
        val calc = ScoreCalculator.calculate(input)
        assertEquals(70, calc.valuePts)
        assertEquals(+210, calc.payments[1L])
    }

    @Test
    fun laufendeBonus() {
        // Laufende applied via ADD_LAUFENDE modifier — 50 + 10*3 = 80
        val input = RoundInput.Normal(
            gameType = soloType(baseValuePts = 50).copy(minLaufende = 3),
            config = config,
            declarerId = 1L,
            partnerId = null,
            playerIds = listOf(1L, 2L, 3L, 4L),
            result = RoundResult.WIN,
            laufende = 3,
            appliedModifiers = listOf(laufendeModifier(unitPts = 10)),
        )
        val calc = ScoreCalculator.calculate(input)
        assertEquals(80, calc.valuePts)
        assertEquals(+240, calc.payments[1L])
    }

    @Test
    fun laufendeBelowMin() {
        // Modifier is not included in appliedModifiers when count is below minimum
        val input = RoundInput.Normal(
            gameType = soloType(baseValuePts = 50).copy(minLaufende = 3),
            config = config,
            declarerId = 1L,
            partnerId = null,
            playerIds = listOf(1L, 2L, 3L, 4L),
            result = RoundResult.WIN,
            laufende = 2,
            appliedModifiers = emptyList(),
        )
        val calc = ScoreCalculator.calculate(input)
        assertEquals(50, calc.valuePts)
        assertEquals(+150, calc.payments[1L])
    }

    @Test
    fun laufendeBeforeMultiply() {
        // Standard: laufende added before Klopfen — (50 + 10*3) * 2 = 160
        val input = RoundInput.Normal(
            gameType = soloType(baseValuePts = 50).copy(minLaufende = 3),
            config = config,
            declarerId = 1L,
            partnerId = null,
            playerIds = listOf(1L, 2L, 3L, 4L),
            result = RoundResult.WIN,
            laufende = 3,
            appliedModifiers = listOf(laufendeModifier(10), multiplyModifier("Klopfen")),
        )
        val calc = ScoreCalculator.calculate(input)
        assertEquals(160, calc.valuePts)
    }

    @Test
    fun laufendeAfterMultiply() {
        // Custom: laufende added after Klopfen — 50 * 2 + 10*3 = 130
        val input = RoundInput.Normal(
            gameType = soloType(baseValuePts = 50).copy(minLaufende = 3),
            config = config,
            declarerId = 1L,
            partnerId = null,
            playerIds = listOf(1L, 2L, 3L, 4L),
            result = RoundResult.WIN,
            laufende = 3,
            appliedModifiers = listOf(multiplyModifier("Klopfen"), laufendeModifier(10)),
        )
        val calc = ScoreCalculator.calculate(input)
        assertEquals(130, calc.valuePts)
    }

    @Test
    fun kontraDoubles() {
        val input = RoundInput.Normal(
            gameType = soloType(baseValuePts = 50),
            config = config,
            declarerId = 1L,
            partnerId = null,
            playerIds = listOf(1L, 2L, 3L, 4L),
            result = RoundResult.WIN,
            laufende = 0,
            appliedModifiers = listOf(multiplyModifier("Kontra")),
        )
        val calc = ScoreCalculator.calculate(input)
        assertEquals(100, calc.valuePts)
        assertEquals(+300, calc.payments[1L])
    }

    @Test
    fun reDoubles() {
        val input = RoundInput.Normal(
            gameType = soloType(baseValuePts = 50),
            config = config,
            declarerId = 1L,
            partnerId = null,
            playerIds = listOf(1L, 2L, 3L, 4L),
            result = RoundResult.WIN,
            laufende = 0,
            appliedModifiers = listOf(multiplyModifier("Kontra"), multiplyModifier("Re")),
        )
        val calc = ScoreCalculator.calculate(input)
        assertEquals(200, calc.valuePts)
        assertEquals(+600, calc.payments[1L])
    }

    @Test
    fun klopfenDoubles() {
        val input = RoundInput.Normal(
            gameType = soloType(baseValuePts = 50),
            config = config,
            declarerId = 1L,
            partnerId = null,
            playerIds = listOf(1L, 2L, 3L, 4L),
            result = RoundResult.WIN,
            laufende = 0,
            appliedModifiers = listOf(multiplyModifier("Klopfen")),
        )
        val calc = ScoreCalculator.calculate(input)
        assertEquals(100, calc.valuePts)
        assertEquals(+300, calc.payments[1L])
    }

    @Test
    fun toutDoubles() {
        val input = RoundInput.Normal(
            gameType = soloType(baseValuePts = 50),
            config = config,
            declarerId = 1L,
            partnerId = null,
            playerIds = listOf(1L, 2L, 3L, 4L),
            result = RoundResult.WIN,
            laufende = 0,
            appliedModifiers = listOf(multiplyModifier("Tout")),
        )
        val calc = ScoreCalculator.calculate(input)
        assertEquals(100, calc.valuePts)
        assertEquals(+300, calc.payments[1L])
    }

    @Test
    fun ramschNormal() {
        val input = RoundInput.Ramsch(
            gameType = ramschType(baseValuePts = 10),
            config = config,
            playerIds = listOf(1L, 2L, 3L, 4L),
            loserId = 2L,
            isDurchmarsch = false,
            contraPlayerIds = emptySet(),
            jungfrauPlayerIds = emptySet(),
        )
        val calc = ScoreCalculator.calculate(input)
        assertEquals(+10, calc.payments[1L])
        assertEquals(-30, calc.payments[2L])
        assertEquals(+10, calc.payments[3L])
        assertEquals(+10, calc.payments[4L])
    }

    @Test
    fun ramschDurchmarsch() {
        val input = RoundInput.Ramsch(
            gameType = ramschType(baseValuePts = 10),
            config = config,
            playerIds = listOf(1L, 2L, 3L, 4L),
            loserId = 1L,
            isDurchmarsch = true,
            contraPlayerIds = emptySet(),
            jungfrauPlayerIds = emptySet(),
        )
        val calc = ScoreCalculator.calculate(input)
        assertEquals(+30, calc.payments[1L])
        assertEquals(-10, calc.payments[2L])
        assertEquals(-10, calc.payments[3L])
        assertEquals(-10, calc.payments[4L])
    }

    @Test
    fun ramschJungfrau() {
        val input = RoundInput.Ramsch(
            gameType = ramschType(baseValuePts = 10).copy(
                ramschJungfrauEnabled = true,
                ramschJungfrauStacks = false,
            ),
            config = config,
            playerIds = listOf(1L, 2L, 3L, 4L),
            loserId = 2L,
            isDurchmarsch = false,
            contraPlayerIds = emptySet(),
            jungfrauPlayerIds = setOf(3L),
        )
        val calc = ScoreCalculator.calculate(input)
        assertEquals(20, calc.valuePts)
        assertEquals(+20, calc.payments[1L])
        assertEquals(-60, calc.payments[2L])
        assertEquals(+20, calc.payments[3L])
        assertEquals(+20, calc.payments[4L])
    }

    @Test
    fun ramschGlobalContraReturnsDoubledValuePts() {
        val input = RoundInput.Ramsch(
            gameType = ramschType(baseValuePts = 10).copy(
                ramschContraType = RamschContraType.GLOBAL,
            ),
            config = config,
            playerIds = listOf(1L, 2L, 3L, 4L),
            loserId = 2L,
            isDurchmarsch = false,
            contraPlayerIds = setOf(1L),
            jungfrauPlayerIds = emptySet(),
        )
        val calc = ScoreCalculator.calculate(input)
        assertEquals(20, calc.valuePts)
        assertEquals(+20, calc.payments[1L])
        assertEquals(-60, calc.payments[2L])
        assertEquals(0, calc.payments.values.sum())
    }

    @Test
    fun ramschIgnoresLoserAndSittingOutInJungfrauAndKlopfen() {
        val input = RoundInput.Ramsch(
            gameType = ramschType(baseValuePts = 10).copy(
                ramschJungfrauEnabled = true,
                ramschJungfrauStacks = true,
            ),
            config = config,
            playerIds = listOf(1L, 2L, 3L, 4L),
            loserId = 2L,
            isDurchmarsch = false,
            contraPlayerIds = emptySet(),
            // Loser (2L) and sitting-out player (5L) must not multiply the stake
            jungfrauPlayerIds = setOf(2L, 5L),
            klopfenPlayerIds = setOf(5L),
        )
        val calc = ScoreCalculator.calculate(input)
        assertEquals(10, calc.valuePts)
        assertEquals(-30, calc.payments[2L])
        assertEquals(0, calc.payments.values.sum())
    }

    @Test
    fun sauspielRejectsNonFourPlayerRoundToPreserveZeroSum() {
        val ex = runCatching {
            ScoreCalculator.calculate(
                RoundInput.Normal(
                    gameType = sauspielType(baseValuePts = 10),
                    config = config,
                    declarerId = 1L,
                    partnerId = 2L,
                    playerIds = listOf(1L, 2L, 3L, 4L, 5L),
                    result = RoundResult.WIN,
                    laufende = 0,
                )
            )
        }.exceptionOrNull()
        assertEquals(IllegalArgumentException::class, ex?.let { it::class })
    }

    @Test
    fun settlementSimple() {
        val balances = mapOf(1L to 30, 2L to -10, 3L to -20)
        val transfers = ScoreCalculator.calculateSettlement(balances)
        val toPlayer1 = transfers.filter { it.toPlayerId == 1L }.sumOf { it.amountPts }
        assertEquals(30, toPlayer1)
        val from2 = transfers.filter { it.fromPlayerId == 2L }.sumOf { it.amountPts }
        assertEquals(10, from2)
        val from3 = transfers.filter { it.fromPlayerId == 3L }.sumOf { it.amountPts }
        assertEquals(20, from3)
    }
}
