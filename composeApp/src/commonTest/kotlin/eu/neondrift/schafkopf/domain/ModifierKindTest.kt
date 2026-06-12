package eu.neondrift.schafkopf.domain

import eu.neondrift.schafkopf.domain.model.Modifier
import eu.neondrift.schafkopf.domain.model.ModifierEffectType
import eu.neondrift.schafkopf.domain.model.ModifierKind
import eu.neondrift.schafkopf.domain.model.kind
import eu.neondrift.schafkopf.domain.model.triggersOnSchneider
import eu.neondrift.schafkopf.domain.model.triggersOnSchwarz
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ModifierKindTest {

    private fun modifier(
        effectType: ModifierEffectType = ModifierEffectType.MULTIPLY,
        triggerResult: String = "",
    ) = Modifier(configId = 1, name = "Test", effectType = effectType, triggerResult = triggerResult)

    @Test
    fun laufendeEffectIsLaufendeKind() {
        assertEquals(ModifierKind.LAUFENDE, modifier(effectType = ModifierEffectType.ADD_LAUFENDE).kind)
    }

    @Test
    fun triggerResultMakesResultTriggeredKind() {
        assertEquals(
            ModifierKind.RESULT_TRIGGERED,
            modifier(effectType = ModifierEffectType.ADD_FLAT, triggerResult = "WIN_SCHNEIDER,LOSS_SCHNEIDER").kind,
        )
    }

    @Test
    fun plainMultiplierIsToggleKind() {
        assertEquals(ModifierKind.TOGGLE, modifier().kind)
    }

    @Test
    fun laufendeWinsOverTriggerResult() {
        // editor clears triggers for laufende modifiers, but stale data must not break classification
        assertEquals(
            ModifierKind.LAUFENDE,
            modifier(effectType = ModifierEffectType.ADD_LAUFENDE, triggerResult = "WIN_SCHNEIDER").kind,
        )
    }

    @Test
    fun schneiderModifierTriggersOnSchneiderLevel() {
        val schneider = modifier(triggerResult = "WIN_SCHNEIDER,LOSS_SCHNEIDER,WIN_SCHWARZ,LOSS_SCHWARZ")
        assertTrue(schneider.triggersOnSchneider())
        assertTrue(schneider.triggersOnSchwarz())
    }

    @Test
    fun schwarzOnlyModifierDoesNotTriggerOnSchneider() {
        val schwarz = modifier(triggerResult = "WIN_SCHWARZ,LOSS_SCHWARZ")
        assertFalse(schwarz.triggersOnSchneider())
        assertTrue(schwarz.triggersOnSchwarz())
    }
}
