package eu.neondrift.schafkopf.domain

import eu.neondrift.schafkopf.domain.model.GameCategory
import eu.neondrift.schafkopf.domain.model.GameConfig
import eu.neondrift.schafkopf.domain.model.GameType
import eu.neondrift.schafkopf.domain.model.Modifier
import eu.neondrift.schafkopf.domain.model.ModifierDisplayLocation
import eu.neondrift.schafkopf.domain.model.ModifierEffectType
import eu.neondrift.schafkopf.domain.model.RamschContraType

data class YamlParseResult(
    val config: GameConfig,
    val gameTypes: List<GameType>,
    val modifiers: List<Modifier>,
)

fun parseRulesetYaml(yaml: String, configId: Long): YamlParseResult? =
    runCatching { doParse(yaml, configId) }.getOrNull()

private fun doParse(yaml: String, configId: Long): YamlParseResult? {
    val lines = yaml.lines()

    var name = ""
    var laufendeUnitPts = 10
    var ramschEnabled = false
    var ramschContraType = RamschContraType.NONE
    var ramschContraBonusPts = 0
    var ramschDurchmarschThreshold = 120
    var ramschJungfrauEnabled = false
    var ramschJungfrauStacks = false

    val gameTypes = mutableListOf<GameType>()
    val modifiers = mutableListOf<Modifier>()

    var gtName = ""; var gtCategory = GameCategory.SAUSPIEL; var gtBaseValue = 0
    var gtMinLaufende = 0; var gtIsSie = false; var gtEnabled = true; var gtSortOrder = 0
    var gtRamschContraType = RamschContraType.NONE; var gtRamschContraBonusPts = 0
    var gtRamschDurchmarschThreshold = 120; var gtRamschJungfrauEnabled = false; var gtRamschJungfrauStacks = false
    var mName = ""; var mIcon = ""; var mEffectType = ModifierEffectType.MULTIPLY
    var mEffectValue = 2; var mDisplay = ModifierDisplayLocation.ALWAYS
    var mEnabled = true; var mTrigger = ""; var mSortOrder = 0

    var section = "TOP"
    var inModifierItem = false
    var inGameTypeItem = false

    fun commitModifier() {
        if (inModifierItem) {
            modifiers.add(
                Modifier(
                    configId = configId, name = mName, icon = mIcon,
                    effectType = mEffectType, effectValue = mEffectValue,
                    displayLocation = mDisplay, isEnabled = mEnabled,
                    triggerResult = mTrigger, sortOrder = mSortOrder,
                )
            )
            mSortOrder++
        }
        mName = ""; mIcon = ""; mEffectType = ModifierEffectType.MULTIPLY
        mEffectValue = 2; mDisplay = ModifierDisplayLocation.ALWAYS
        mEnabled = true; mTrigger = ""
        inModifierItem = false
    }

    fun commitGameType() {
        if (inGameTypeItem) {
            gameTypes.add(
                GameType(
                    configId = configId, name = gtName, category = gtCategory,
                    baseValuePts = gtBaseValue, minLaufende = gtMinLaufende,
                    isSie = gtIsSie, isEnabled = gtEnabled, sortOrder = gtSortOrder,
                    ramschContraType = gtRamschContraType,
                    ramschContraBonusPts = gtRamschContraBonusPts,
                    ramschDurchmarschThreshold = gtRamschDurchmarschThreshold,
                    ramschJungfrauEnabled = gtRamschJungfrauEnabled,
                    ramschJungfrauStacks = gtRamschJungfrauStacks,
                )
            )
            gtSortOrder++
        }
        gtName = ""; gtCategory = GameCategory.SAUSPIEL; gtBaseValue = 0
        gtMinLaufende = 0; gtIsSie = false; gtEnabled = true
        gtRamschContraType = RamschContraType.NONE; gtRamschContraBonusPts = 0
        gtRamschDurchmarschThreshold = 120; gtRamschJungfrauEnabled = false; gtRamschJungfrauStacks = false
        inGameTypeItem = false
    }

    fun parseEffect(value: String) {
        val lower = value.lowercase().trim()
        val numStr = lower.substringAfter("(").trimEnd(')')
        mEffectValue = numStr.toIntOrNull() ?: 2
        mEffectType = when {
            lower.startsWith("multiply") -> ModifierEffectType.MULTIPLY
            lower.startsWith("add_laufende") -> ModifierEffectType.ADD_LAUFENDE
            else -> ModifierEffectType.ADD_FLAT
        }
    }

    for (rawLine in lines) {
        val trimmed = rawLine.trimStart()
        if (trimmed.isEmpty()) continue

        val indent = rawLine.length - trimmed.length
        val colonIdx = trimmed.indexOf(':')
        if (colonIdx < 0) continue

        val key = trimmed.substring(0, colonIdx).trim()
        val value = trimmed.substring(colonIdx + 1).trim()

        when {
            indent == 0 -> when (key) {
                "name" -> { section = "TOP"; name = value }
                "laufende_unit_pts" -> laufendeUnitPts = value.toIntOrNull() ?: 10
                "ramsch" -> section = "RAMSCH"
                "modifiers" -> { commitModifier(); commitGameType(); section = "MODIFIERS" }
                "game_types" -> { commitModifier(); commitGameType(); section = "GAME_TYPES" }
            }
            indent == 2 && section == "RAMSCH" -> when (key) {
                "enabled" -> ramschEnabled = value == "true"
                "contra_type" -> ramschContraType =
                    runCatching { RamschContraType.valueOf(value) }.getOrDefault(RamschContraType.NONE)
                "contra_bonus_pts" -> ramschContraBonusPts = value.toIntOrNull() ?: 0
                "durchmarsch_threshold" -> ramschDurchmarschThreshold = value.toIntOrNull() ?: 120
                "jungfrau_enabled" -> ramschJungfrauEnabled = value == "true"
                "jungfrau_stacks" -> ramschJungfrauStacks = value == "true"
            }
            indent == 2 && section == "MODIFIERS" -> if (key == "- name") {
                commitModifier()
                mName = value
                inModifierItem = true
            }
            indent == 4 && section == "MODIFIERS" -> when (key) {
                "icon" -> mIcon = value
                "effect" -> parseEffect(value)
                "display" -> mDisplay = if (value.lowercase() == "overflow")
                    ModifierDisplayLocation.OVERFLOW else ModifierDisplayLocation.ALWAYS
                "trigger" -> mTrigger = value
                "enabled" -> mEnabled = value == "true"
            }
            indent == 2 && section == "GAME_TYPES" -> if (key == "- name") {
                commitGameType()
                gtName = value
                inGameTypeItem = true
            }
            indent == 4 && section == "GAME_TYPES" -> when (key) {
                "category" -> gtCategory =
                    runCatching { GameCategory.valueOf(value) }.getOrDefault(GameCategory.CUSTOM)
                "base_value_pts" -> gtBaseValue = value.toIntOrNull() ?: 0
                "min_laufende" -> gtMinLaufende = value.toIntOrNull() ?: 0
                "sie" -> gtIsSie = value == "true"
                "enabled" -> gtEnabled = value == "true"
                "ramsch_contra_type" -> gtRamschContraType = runCatching { RamschContraType.valueOf(value) }.getOrDefault(RamschContraType.NONE)
                "ramsch_contra_bonus_pts" -> gtRamschContraBonusPts = value.toIntOrNull() ?: 0
                "ramsch_durchmarsch_threshold" -> gtRamschDurchmarschThreshold = value.toIntOrNull() ?: 120
                "ramsch_jungfrau_enabled" -> gtRamschJungfrauEnabled = value == "true"
                "ramsch_jungfrau_stacks" -> gtRamschJungfrauStacks = value == "true"
            }
        }
    }

    commitModifier()
    commitGameType()

    if (name.isEmpty() || gameTypes.isEmpty()) return null

    val config = GameConfig(
        id = configId,
        name = name,
        laufendeUnitPts = laufendeUnitPts,
        ramschEnabled = ramschEnabled,
        ramschContraType = ramschContraType,
        ramschContraBonusPts = ramschContraBonusPts,
        ramschDurchmarschThreshold = ramschDurchmarschThreshold,
        ramschJungfrauEnabled = ramschJungfrauEnabled,
        ramschJungfrauStacks = ramschJungfrauStacks,
    )

    return YamlParseResult(config = config, gameTypes = gameTypes, modifiers = modifiers)
}
