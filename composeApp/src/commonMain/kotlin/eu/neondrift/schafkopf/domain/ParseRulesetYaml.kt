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
    val modifierRequirements: Map<String, String> = emptyMap(),
)

fun parseRulesetYaml(yaml: String, configId: Long): YamlParseResult? =
    runCatching { doParse(yaml, configId) }.getOrNull()

private fun stripCommentAndQuotes(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return ""
    if ((trimmed.startsWith("\"") && trimmed.endsWith("\"") && trimmed.length >= 2) ||
        (trimmed.startsWith("'") && trimmed.endsWith("'") && trimmed.length >= 2)
    ) {
        return trimmed.substring(1, trimmed.length - 1)
    }
    val hashIdx = trimmed.indexOf(" #")
    return if (hashIdx >= 0) trimmed.substring(0, hashIdx).trim() else trimmed
}

private fun parseStrictBool(value: String): Boolean? = when (value.lowercase()) {
    "true" -> true
    "false" -> false
    else -> null
}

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
    val modifierRequirements = mutableMapOf<String, String>()

    var gtName = ""; var gtCategory = GameCategory.SAUSPIEL; var gtBaseValue = 0
    var gtMinLaufende = 0; var gtIsSie = false; var gtEnabled = true; var gtSortOrder = 0
    var gtRamschContraType = RamschContraType.NONE; var gtRamschContraBonusPts = 0
    var gtRamschDurchmarschThreshold = 120; var gtRamschJungfrauEnabled = false; var gtRamschJungfrauStacks = false
    var mName = ""; var mIcon = ""; var mEffectType = ModifierEffectType.MULTIPLY
    var mEffectValue = 2; var mDisplay = ModifierDisplayLocation.ALWAYS
    var mEnabled = true; var mTrigger = ""; var mRequires = ""; var mSortOrder = 0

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
            if (mRequires.isNotBlank()) {
                modifierRequirements[mName] = mRequires
            }
            mSortOrder++
        }
        mName = ""; mIcon = ""; mEffectType = ModifierEffectType.MULTIPLY
        mEffectValue = 2; mDisplay = ModifierDisplayLocation.ALWAYS
        mEnabled = true; mTrigger = ""; mRequires = ""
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

    fun parseEffect(value: String): Boolean {
        val lower = value.lowercase().trim()
        val openIdx = lower.indexOf('(')
        val closeIdx = lower.lastIndexOf(')')
        if (openIdx <= 0 || closeIdx != lower.length - 1) return false
        val fn = lower.substring(0, openIdx).trim()
        val num = lower.substring(openIdx + 1, closeIdx).trim().toIntOrNull() ?: return false
        when (fn) {
            "multiply" -> {
                if (num < 1) return false
                mEffectType = ModifierEffectType.MULTIPLY
                mEffectValue = num
            }
            "add_laufende" -> {
                if (num < 0) return false
                mEffectType = ModifierEffectType.ADD_LAUFENDE
                mEffectValue = num
            }
            "add_flat" -> {
                if (num < 0) return false
                mEffectType = ModifierEffectType.ADD_FLAT
                mEffectValue = num
            }
            else -> return false
        }
        return true
    }

    for (rawLine in lines) {
        val trimmed = rawLine.trimStart()
        if (trimmed.isEmpty() || trimmed.startsWith("#")) continue

        val indent = rawLine.length - trimmed.length
        val colonIdx = trimmed.indexOf(':')
        if (colonIdx < 0) return null

        val key = trimmed.substring(0, colonIdx).trim()
        val value = stripCommentAndQuotes(trimmed.substring(colonIdx + 1))

        when {
            indent == 0 -> when (key) {
                "name" -> { section = "TOP"; name = value }
                "laufende_unit_pts" -> laufendeUnitPts = value.toIntOrNull()?.takeIf { it >= 0 } ?: return null
                "ramsch" -> section = "RAMSCH"
                "modifiers" -> { commitModifier(); commitGameType(); section = "MODIFIERS" }
                "game_types" -> { commitModifier(); commitGameType(); section = "GAME_TYPES" }
                else -> return null
            }
            indent == 2 && section == "RAMSCH" -> when (key) {
                "enabled" -> ramschEnabled = parseStrictBool(value) ?: return null
                "contra_type" -> ramschContraType =
                    runCatching { RamschContraType.valueOf(value) }.getOrNull() ?: return null
                "contra_bonus_pts" -> ramschContraBonusPts = value.toIntOrNull()?.takeIf { it >= 0 } ?: return null
                "durchmarsch_threshold" -> ramschDurchmarschThreshold = value.toIntOrNull()?.takeIf { it >= 0 } ?: return null
                "jungfrau_enabled" -> ramschJungfrauEnabled = parseStrictBool(value) ?: return null
                "jungfrau_stacks" -> ramschJungfrauStacks = parseStrictBool(value) ?: return null
                else -> return null
            }
            indent == 2 && section == "MODIFIERS" -> if (key == "- name") {
                commitModifier()
                if (value.isBlank()) return null
                mName = value
                inModifierItem = true
            } else return null
            indent == 4 && section == "MODIFIERS" && inModifierItem -> when (key) {
                "icon" -> mIcon = value
                "effect" -> if (!parseEffect(value)) return null
                "display" -> mDisplay = when (value.lowercase()) {
                    "overflow" -> ModifierDisplayLocation.OVERFLOW
                    "always" -> ModifierDisplayLocation.ALWAYS
                    else -> return null
                }
                "trigger" -> mTrigger = value
                "requires" -> mRequires = value
                "enabled" -> mEnabled = parseStrictBool(value) ?: return null
                else -> return null
            }
            indent == 2 && section == "GAME_TYPES" -> if (key == "- name") {
                commitGameType()
                if (value.isBlank()) return null
                gtName = value
                inGameTypeItem = true
            } else return null
            indent == 4 && section == "GAME_TYPES" && inGameTypeItem -> when (key) {
                "category" -> gtCategory =
                    runCatching { GameCategory.valueOf(value) }.getOrNull() ?: return null
                "base_value_pts" -> gtBaseValue = value.toIntOrNull()?.takeIf { it >= 0 } ?: return null
                "min_laufende" -> gtMinLaufende = value.toIntOrNull()?.takeIf { it >= 0 } ?: return null
                "sie" -> gtIsSie = parseStrictBool(value) ?: return null
                "enabled" -> gtEnabled = parseStrictBool(value) ?: return null
                "ramsch_contra_type" -> gtRamschContraType =
                    runCatching { RamschContraType.valueOf(value) }.getOrNull() ?: return null
                "ramsch_contra_bonus_pts" -> gtRamschContraBonusPts = value.toIntOrNull()?.takeIf { it >= 0 } ?: return null
                "ramsch_durchmarsch_threshold" -> gtRamschDurchmarschThreshold = value.toIntOrNull()?.takeIf { it >= 0 } ?: return null
                "ramsch_jungfrau_enabled" -> gtRamschJungfrauEnabled = parseStrictBool(value) ?: return null
                "ramsch_jungfrau_stacks" -> gtRamschJungfrauStacks = parseStrictBool(value) ?: return null
                else -> return null
            }
            else -> return null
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

    return YamlParseResult(
        config = config,
        gameTypes = gameTypes,
        modifiers = modifiers,
        modifierRequirements = modifierRequirements,
    )
}
