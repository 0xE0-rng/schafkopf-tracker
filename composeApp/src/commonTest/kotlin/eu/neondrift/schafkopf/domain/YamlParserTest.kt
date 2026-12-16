package eu.neondrift.schafkopf.domain

import eu.neondrift.schafkopf.domain.model.GameCategory
import eu.neondrift.schafkopf.domain.model.ModifierDisplayLocation
import eu.neondrift.schafkopf.domain.model.ModifierEffectType
import eu.neondrift.schafkopf.domain.model.RamschContraType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class YamlParserTest {

    @Test
    fun parseMinimalYaml() {
        val yaml = """
            name: Testregeln
            laufende_unit_pts: 10
            ramsch:
              enabled: false
              contra_type: NONE
              durchmarsch_threshold: 120
              jungfrau_enabled: false
            game_types:
              - name: Sauspiel
                category: SAUSPIEL
                base_value_pts: 10
                min_laufende: 3
                enabled: true
        """.trimIndent()

        val result = parseRulesetYaml(yaml, configId = 1L)
        assertNotNull(result)
        assertEquals("Testregeln", result.config.name)
        assertEquals(10, result.config.laufendeUnitPts)
        assertEquals(false, result.config.ramschEnabled)
        assertEquals(1, result.gameTypes.size)
        assertEquals("Sauspiel", result.gameTypes[0].name)
        assertEquals(GameCategory.SAUSPIEL, result.gameTypes[0].category)
        assertEquals(10, result.gameTypes[0].baseValuePts)
        assertEquals(3, result.gameTypes[0].minLaufende)
        assertEquals(0, result.modifiers.size)
    }

    @Test
    fun parseModifiers() {
        val yaml = """
            name: Test
            laufende_unit_pts: 10
            ramsch:
              enabled: false
              contra_type: NONE
              durchmarsch_threshold: 120
              jungfrau_enabled: false
            modifiers:
              - name: Klopfen
                effect: multiply(2)
                display: always
                enabled: true
              - name: Schneider
                icon: ✂️
                effect: add_flat(10)
                trigger: WIN_SCHNEIDER,LOSS_SCHNEIDER
                enabled: false
            game_types:
              - name: Sauspiel
                category: SAUSPIEL
                base_value_pts: 10
                enabled: true
        """.trimIndent()

        val result = parseRulesetYaml(yaml, configId = 2L)
        assertNotNull(result)
        assertEquals(2, result.modifiers.size)

        val klopfen = result.modifiers[0]
        assertEquals("Klopfen", klopfen.name)
        assertEquals(ModifierEffectType.MULTIPLY, klopfen.effectType)
        assertEquals(2, klopfen.effectValue)
        assertEquals(ModifierDisplayLocation.ALWAYS, klopfen.displayLocation)
        assertEquals(true, klopfen.isEnabled)
        assertEquals("", klopfen.icon)
        assertEquals("", klopfen.triggerResult)
        assertEquals(2L, klopfen.configId)

        val schneider = result.modifiers[1]
        assertEquals("Schneider", schneider.name)
        assertEquals(ModifierEffectType.ADD_FLAT, schneider.effectType)
        assertEquals(10, schneider.effectValue)
        assertEquals("✂️", schneider.icon)
        assertEquals("WIN_SCHNEIDER,LOSS_SCHNEIDER", schneider.triggerResult)
        assertEquals(false, schneider.isEnabled)
    }

    @Test
    fun parseRamschPersonalContra() {
        val yaml = """
            name: Test
            laufende_unit_pts: 10
            ramsch:
              enabled: true
              contra_type: PERSONAL
              contra_bonus_pts: 20
              durchmarsch_threshold: 90
              jungfrau_enabled: true
              jungfrau_stacks: true
            game_types:
              - name: Sauspiel
                category: SAUSPIEL
                base_value_pts: 10
                enabled: true
        """.trimIndent()

        val result = parseRulesetYaml(yaml, configId = 3L)
        assertNotNull(result)
        assertEquals(true, result.config.ramschEnabled)
        assertEquals(RamschContraType.PERSONAL, result.config.ramschContraType)
        assertEquals(20, result.config.ramschContraBonusPts)
        assertEquals(90, result.config.ramschDurchmarschThreshold)
        assertEquals(true, result.config.ramschJungfrauEnabled)
        assertEquals(true, result.config.ramschJungfrauStacks)
    }

    @Test
    fun parseSieGameType() {
        val yaml = """
            name: Test
            laufende_unit_pts: 10
            ramsch:
              enabled: false
              contra_type: NONE
              durchmarsch_threshold: 120
              jungfrau_enabled: false
            game_types:
              - name: Sie
                category: SOLO
                base_value_pts: 100
                sie: true
                enabled: true
        """.trimIndent()

        val result = parseRulesetYaml(yaml, configId = 4L)
        assertNotNull(result)
        assertEquals(1, result.gameTypes.size)
        assertEquals(true, result.gameTypes[0].isSie)
    }

    @Test
    fun invalidYamlReturnsNull() {
        val result = parseRulesetYaml("not: valid: yaml: at all: broken", configId = 1L)
        // A minimal parse attempt; just verifies we don't crash and handle errors gracefully
        // An empty / malformed doc with no game_types should return null
        assertNull(result)
    }

    @Test
    fun roundtripConfigId() {
        val yaml = """
            name: Test
            laufende_unit_pts: 5
            ramsch:
              enabled: false
              contra_type: NONE
              durchmarsch_threshold: 120
              jungfrau_enabled: false
            game_types:
              - name: Wenz
                category: WENZ
                base_value_pts: 30
                enabled: true
        """.trimIndent()

        val result = parseRulesetYaml(yaml, configId = 99L)
        assertNotNull(result)
        assertEquals(99L, result.config.id)
        assertEquals(99L, result.gameTypes[0].configId)
    }

    @Test
    fun rejectsInvalidEnumOrEffectInsteadOfCoercing() {
        val badCategory = """
            name: Test
            game_types:
              - name: Sauspiel
                category: sauspiel
                base_value_pts: 10
                enabled: true
        """.trimIndent()
        assertNull(parseRulesetYaml(badCategory, configId = 1L))

        val badEffect = """
            name: Test
            modifiers:
              - name: Kontra
                effect: mult(2)
                enabled: true
            game_types:
              - name: Sauspiel
                category: SAUSPIEL
                base_value_pts: 10
                enabled: true
        """.trimIndent()
        assertNull(parseRulesetYaml(badEffect, configId = 1L))
    }

    @Test
    fun parsesModifierRequiresAndComments() {
        val yaml = """
            # Kommentar
            name: "Standard"
            modifiers:
              - name: Kontra
                effect: multiply(2)
                display: always
                enabled: true
              - name: Re
                effect: multiply(2)
                display: always
                requires: Kontra
                enabled: true
            game_types:
              - name: Sauspiel
                category: SAUSPIEL
                base_value_pts: 10 # Punkte
                enabled: true
        """.trimIndent()
        val parsed = parseRulesetYaml(yaml, configId = 1L)
        assertNotNull(parsed)
        assertEquals("Standard", parsed.config.name)
        assertEquals(10, parsed.gameTypes[0].baseValuePts)
        assertEquals("Kontra", parsed.modifierRequirements["Re"])
    }
}
