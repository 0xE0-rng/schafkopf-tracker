package eu.neondrift.schafkopf.ui.viewmodel

import eu.neondrift.schafkopf.domain.model.Modifier
import eu.neondrift.schafkopf.domain.model.ModifierDisplayLocation
import eu.neondrift.schafkopf.domain.model.ModifierEffectType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.assertFalse

class RecordRoundStateTest {

    private fun laufendeModifier() = Modifier(
        id = 1, configId = 1, name = "Laufende",
        effectType = ModifierEffectType.ADD_LAUFENDE, effectValue = 10,
    )

    @Test
    fun durchmarschSurvivesWinnerSelection() {
        val state = RecordRoundState()
            .withDurchmarschToggled()
            .withRamschLoser(5L)
        assertTrue(state.isDurchmarsch, "selecting the winner must not clear the Durchmarsch flag")
        assertEquals(5L, state.ramschLoserId)
    }

    @Test
    fun loserSelectionSurvivesDurchmarschToggle() {
        val state = RecordRoundState()
            .withRamschLoser(5L)
            .withDurchmarschToggled()
        assertTrue(state.isDurchmarsch)
        assertEquals(5L, state.ramschLoserId, "toggling Durchmarsch must keep the selected player")
    }

    @Test
    fun durchmarschToggleIsReversible() {
        val state = RecordRoundState()
            .withRamschLoser(5L)
            .withDurchmarschToggled()
            .withDurchmarschToggled()
        assertFalse(state.isDurchmarsch)
        assertEquals(5L, state.ramschLoserId)
    }

    @Test
    fun clearedKeepsAllModifiers() {
        val state = RecordRoundState(
            allModifiers = listOf(
                laufendeModifier(),
                laufendeModifier().copy(id = 2, name = "Kontra", effectType = ModifierEffectType.MULTIPLY),
                laufendeModifier().copy(id = 3, name = "Schneider", effectType = ModifierEffectType.ADD_FLAT, triggerResult = "WIN_SCHNEIDER"),
            ),
            laufende = 4,
            ramschLoserId = 7L,
            isDurchmarsch = true,
        ).cleared()

        assertEquals(3, state.allModifiers.size, "cleared() must keep the modifier list")
        assertEquals(0, state.laufende)
        assertNull(state.ramschLoserId)
        assertFalse(state.isDurchmarsch)
    }

    @Test
    fun modifierGroupsAreDerivedFromKind() {
        val laufende = laufendeModifier()
        val kontra = laufendeModifier().copy(id = 2, name = "Kontra", effectType = ModifierEffectType.MULTIPLY)
        val tout = laufendeModifier().copy(
            id = 3, name = "Tout", effectType = ModifierEffectType.MULTIPLY,
            displayLocation = ModifierDisplayLocation.OVERFLOW,
        )
        val schneider = laufendeModifier().copy(
            id = 4, name = "Schneider", effectType = ModifierEffectType.ADD_FLAT,
            triggerResult = "WIN_SCHNEIDER,LOSS_SCHNEIDER,WIN_SCHWARZ,LOSS_SCHWARZ",
        )
        val schwarz = laufendeModifier().copy(
            id = 5, name = "Schwarz", effectType = ModifierEffectType.ADD_FLAT,
            triggerResult = "WIN_SCHWARZ,LOSS_SCHWARZ",
        )
        val state = RecordRoundState(allModifiers = listOf(laufende, kontra, tout, schneider, schwarz))

        assertEquals(listOf(laufende), state.laufendeModifiers)
        assertEquals(listOf(kontra, tout), state.toggleModifiers)
        assertEquals(listOf(kontra), state.inlineToggleModifiers)
        assertEquals(listOf(tout), state.overflowToggleModifiers)
        assertEquals(listOf(schneider, schwarz), state.resultModifiers)
        assertEquals(schneider, state.schneiderModifier)
        assertEquals(schwarz, state.schwarzModifier)
    }
}
