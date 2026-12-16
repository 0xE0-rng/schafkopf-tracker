package eu.neondrift.schafkopf.data.repository

import eu.neondrift.schafkopf.db.SchafkopfDatabase
import eu.neondrift.schafkopf.domain.model.AppliedModifier
import eu.neondrift.schafkopf.domain.model.Modifier
import eu.neondrift.schafkopf.domain.model.ModifierDisplayLocation
import eu.neondrift.schafkopf.domain.model.ModifierEffectType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class ModifierRepository(private val db: SchafkopfDatabase) {

    suspend fun getByConfig(configId: Long): List<Modifier> = withContext(Dispatchers.IO) {
        db.schafkopfQueries.selectModifiersByConfig(configId).executeAsList().map { it.toModifier() }
    }

    suspend fun insert(modifier: Modifier): Long = withContext(Dispatchers.IO) {
        db.transactionWithResult {
            db.schafkopfQueries.insertModifier(
                config_id = modifier.configId,
                name = modifier.name,
                effect_type = modifier.effectType.name,
                effect_value = modifier.effectValue.toLong(),
                display_location = modifier.displayLocation.name,
                is_enabled = if (modifier.isEnabled) 1L else 0L,
                sort_order = modifier.sortOrder.toLong(),
                requires_modifier_id = modifier.requiresModifierId,
                icon = modifier.icon,
                trigger_result = modifier.triggerResult,
            )
            db.schafkopfQueries.lastInsertRowId().executeAsOne()
        }
    }

    suspend fun update(modifier: Modifier) = withContext(Dispatchers.IO) {
        db.schafkopfQueries.updateModifier(
            name = modifier.name,
            effect_type = modifier.effectType.name,
            effect_value = modifier.effectValue.toLong(),
            display_location = modifier.displayLocation.name,
            is_enabled = if (modifier.isEnabled) 1L else 0L,
            sort_order = modifier.sortOrder.toLong(),
            requires_modifier_id = modifier.requiresModifierId,
            icon = modifier.icon,
            trigger_result = modifier.triggerResult,
            id = modifier.id,
        )
    }

    suspend fun delete(id: Long) = withContext(Dispatchers.IO) {
        db.transaction {
            db.schafkopfQueries.clearModifierRequirement(id)
            db.schafkopfQueries.deleteModifier(id)
        }
    }

    suspend fun insertRoundModifiers(roundId: Long, modifiers: List<AppliedModifier>) = withContext(Dispatchers.IO) {
        for (m in modifiers) {
            db.schafkopfQueries.insertRoundModifier(
                round_id = roundId,
                modifier_id = m.modifierId,
                modifier_name = m.modifierName,
                effect_type = m.effectType.name,
                effect_value = m.effectValue.toLong(),
                icon = m.modifierIcon,
            )
        }
    }

    suspend fun getRoundModifiers(roundId: Long): List<AppliedModifier> = withContext(Dispatchers.IO) {
        db.schafkopfQueries.selectRoundModifiersByRound(roundId).executeAsList().map {
            AppliedModifier(
                modifierId = it.modifier_id,
                modifierName = it.modifier_name,
                effectType = runCatching { ModifierEffectType.valueOf(it.effect_type) }.getOrDefault(ModifierEffectType.MULTIPLY),
                effectValue = it.effect_value.toInt(),
                modifierIcon = it.icon,
            )
        }
    }

    private fun eu.neondrift.schafkopf.db.Modifier.toModifier() = Modifier(
        id = id,
        configId = config_id,
        name = name,
        effectType = runCatching { ModifierEffectType.valueOf(effect_type) }.getOrDefault(ModifierEffectType.MULTIPLY),
        effectValue = effect_value.toInt(),
        displayLocation = runCatching { ModifierDisplayLocation.valueOf(display_location) }.getOrDefault(ModifierDisplayLocation.ALWAYS),
        isEnabled = is_enabled != 0L,
        sortOrder = sort_order.toInt(),
        requiresModifierId = requires_modifier_id,
        icon = icon,
        triggerResult = trigger_result,
    )
}
