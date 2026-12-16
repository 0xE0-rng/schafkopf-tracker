package eu.neondrift.schafkopf.data.repository

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import eu.neondrift.schafkopf.data.DefaultRuleset
import eu.neondrift.schafkopf.db.SchafkopfDatabase
import eu.neondrift.schafkopf.domain.YamlParseResult
import eu.neondrift.schafkopf.domain.model.GameCategory
import eu.neondrift.schafkopf.domain.model.GameConfig
import eu.neondrift.schafkopf.domain.model.GameType
import eu.neondrift.schafkopf.domain.model.Modifier
import eu.neondrift.schafkopf.domain.model.RamschContraType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class RulesetRepository(
    private val db: SchafkopfDatabase,
    private val modifierRepository: ModifierRepository,
) {

    fun observeAll(): Flow<List<GameConfig>> =
        db.schafkopfQueries.selectAllConfigs()
            .asFlow()
            .mapToList(Dispatchers.IO)
            .map { rows -> rows.map { it.toGameConfig() } }

    suspend fun getById(id: Long): GameConfig? = withContext(Dispatchers.IO) {
        db.schafkopfQueries.selectConfigById(id).executeAsOneOrNull()?.toGameConfig()
    }

    suspend fun getDefault(): GameConfig? = withContext(Dispatchers.IO) {
        db.schafkopfQueries.selectDefaultConfig().executeAsOneOrNull()?.toGameConfig()
    }

    suspend fun insert(config: GameConfig): Long = withContext(Dispatchers.IO) {
        db.transactionWithResult {
            insertConfigInternal(config)
        }
    }

    private suspend fun insertConfigInternal(config: GameConfig): Long {
        db.schafkopfQueries.insertConfig(
            name = config.name,
            is_default = if (config.isDefault) 1L else 0L,
            laufende_unit_pts = config.laufendeUnitPts.toLong(),
            schneider_bonus_pts = config.schneiderBonusPts.toLong(),
            schwarz_bonus_pts = config.schwarzBonusPts.toLong(),
            schneider_icon = config.schneiderIcon,
            schwarz_icon = config.schwarzIcon,
            ramsch_enabled = if (config.ramschEnabled) 1L else 0L,
            ramsch_contra_type = config.ramschContraType.name,
            ramsch_contra_bonus_pts = config.ramschContraBonusPts.toLong(),
            ramsch_durchmarsch_threshold = config.ramschDurchmarschThreshold.toLong(),
            ramsch_jungfrau_enabled = if (config.ramschJungfrauEnabled) 1L else 0L,
            ramsch_jungfrau_stacks = if (config.ramschJungfrauStacks) 1L else 0L,
        )
        return db.schafkopfQueries.lastInsertRowId().executeAsOne()
    }

    private suspend fun insertGameTypeInternal(gameType: GameType): Long {
        db.schafkopfQueries.insertGameType(
            config_id = gameType.configId,
            name = gameType.name,
            category = gameType.category.name,
            base_value_pts = gameType.baseValuePts.toLong(),
            min_laufende = gameType.minLaufende.toLong(),
            is_sie = if (gameType.isSie) 1L else 0L,
            is_enabled = if (gameType.isEnabled) 1L else 0L,
            sort_order = gameType.sortOrder.toLong(),
            ramsch_contra_type = gameType.ramschContraType.name,
            ramsch_contra_bonus_pts = gameType.ramschContraBonusPts.toLong(),
            ramsch_durchmarsch_threshold = gameType.ramschDurchmarschThreshold.toLong(),
            ramsch_jungfrau_enabled = if (gameType.ramschJungfrauEnabled) 1L else 0L,
            ramsch_jungfrau_stacks = if (gameType.ramschJungfrauStacks) 1L else 0L,
        )
        return db.schafkopfQueries.lastInsertRowId().executeAsOne()
    }

    private suspend fun insertModifierInternal(modifier: Modifier): Long {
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
        return db.schafkopfQueries.lastInsertRowId().executeAsOne()
    }

    private suspend fun insertDefaultModifiersWithLinks(configId: Long) {
        val insertedIds = mutableMapOf<String, Long>()
        for (mod in DefaultRuleset.modifiers(configId)) {
            val reqId = if (mod.name == "Re") insertedIds["Kontra"] else mod.requiresModifierId
            val id = insertModifierInternal(mod.copy(requiresModifierId = reqId))
            insertedIds[mod.name] = id
        }
    }

    suspend fun update(config: GameConfig) = withContext(Dispatchers.IO) {
        db.schafkopfQueries.updateConfig(
            name = config.name,
            is_default = if (config.isDefault) 1L else 0L,
            laufende_unit_pts = config.laufendeUnitPts.toLong(),
            schneider_bonus_pts = config.schneiderBonusPts.toLong(),
            schwarz_bonus_pts = config.schwarzBonusPts.toLong(),
            schneider_icon = config.schneiderIcon,
            schwarz_icon = config.schwarzIcon,
            ramsch_enabled = if (config.ramschEnabled) 1L else 0L,
            ramsch_contra_type = config.ramschContraType.name,
            ramsch_contra_bonus_pts = config.ramschContraBonusPts.toLong(),
            ramsch_durchmarsch_threshold = config.ramschDurchmarschThreshold.toLong(),
            ramsch_jungfrau_enabled = if (config.ramschJungfrauEnabled) 1L else 0L,
            ramsch_jungfrau_stacks = if (config.ramschJungfrauStacks) 1L else 0L,
            id = config.id,
        )
    }

    suspend fun delete(id: Long): Boolean = withContext(Dispatchers.IO) {
        db.transactionWithResult {
            val usedCount = db.schafkopfQueries.countSessionsByConfig(id).executeAsOne()
            if (usedCount > 0L) return@transactionWithResult false
            db.schafkopfQueries.clearModifierRequirementsByConfig(id)
            db.schafkopfQueries.deleteConfig(id)
            true
        }
    }

    suspend fun isUsedBySessions(id: Long): Boolean = withContext(Dispatchers.IO) {
        db.schafkopfQueries.countSessionsByConfig(id).executeAsOne() > 0L
    }

    suspend fun getGameTypes(configId: Long): List<GameType> = withContext(Dispatchers.IO) {
        db.schafkopfQueries.selectGameTypesByConfig(configId).executeAsList().map { it.toGameType() }
    }

    suspend fun getEnabledGameTypes(configId: Long): List<GameType> = withContext(Dispatchers.IO) {
        db.schafkopfQueries.selectEnabledGameTypesByConfig(configId).executeAsList().map { it.toGameType() }
    }

    suspend fun insertGameType(gameType: GameType): Long = withContext(Dispatchers.IO) {
        db.transactionWithResult {
            insertGameTypeInternal(gameType)
        }
    }

    suspend fun updateGameType(gameType: GameType) = withContext(Dispatchers.IO) {
        db.schafkopfQueries.updateGameType(
            name = gameType.name,
            category = gameType.category.name,
            base_value_pts = gameType.baseValuePts.toLong(),
            min_laufende = gameType.minLaufende.toLong(),
            is_sie = if (gameType.isSie) 1L else 0L,
            is_enabled = if (gameType.isEnabled) 1L else 0L,
            sort_order = gameType.sortOrder.toLong(),
            ramsch_contra_type = gameType.ramschContraType.name,
            ramsch_contra_bonus_pts = gameType.ramschContraBonusPts.toLong(),
            ramsch_durchmarsch_threshold = gameType.ramschDurchmarschThreshold.toLong(),
            ramsch_jungfrau_enabled = if (gameType.ramschJungfrauEnabled) 1L else 0L,
            ramsch_jungfrau_stacks = if (gameType.ramschJungfrauStacks) 1L else 0L,
            id = gameType.id,
        )
    }

    /**
     * Deletes the game type if no rounds reference it; otherwise disables it so historical rounds
     * keep their foreign-key integrity. Returns true if deleted, false if soft-disabled.
     */
    suspend fun deleteGameType(id: Long): Boolean = withContext(Dispatchers.IO) {
        db.transactionWithResult {
            val usedCount = db.schafkopfQueries.countRoundsByGameType(id).executeAsOne()
            if (usedCount > 0L) {
                return@transactionWithResult false
            }
            db.schafkopfQueries.deleteGameType(id)
            true
        }
    }

    suspend fun setAsDefault(id: Long) = withContext(Dispatchers.IO) {
        db.transaction {
            db.schafkopfQueries.clearDefaultConfigs()
            db.schafkopfQueries.setDefaultConfig(id)
        }
    }

    suspend fun cloneRuleset(sourceConfig: GameConfig?, name: String): Long = withContext(Dispatchers.IO) {
        db.transactionWithResult {
            val base = (sourceConfig ?: DefaultRuleset.config).copy(
                id = 0,
                name = name,
                isDefault = false,
            )
            val newId = insertConfigInternal(base)
            val sourceId = sourceConfig?.id
            if (sourceId != null) {
                val sourceTypes = db.schafkopfQueries.selectGameTypesByConfig(sourceId).executeAsList()
                for (gt in sourceTypes) {
                    insertGameTypeInternal(gt.toGameType().copy(id = 0, configId = newId))
                }
                val sourceMods = db.schafkopfQueries.selectModifiersByConfig(sourceId).executeAsList()
                val idMap = mutableMapOf<Long, Long>()
                // First insert without requires_modifier_id so any ordering works, then link remapped IDs
                for (m in sourceMods) {
                    val insertedId = insertModifierInternal(
                        Modifier(
                            configId = newId,
                            name = m.name,
                            effectType = runCatching { eu.neondrift.schafkopf.domain.model.ModifierEffectType.valueOf(m.effect_type) }
                                .getOrDefault(eu.neondrift.schafkopf.domain.model.ModifierEffectType.MULTIPLY),
                            effectValue = m.effect_value.toInt(),
                            displayLocation = runCatching { eu.neondrift.schafkopf.domain.model.ModifierDisplayLocation.valueOf(m.display_location) }
                                .getOrDefault(eu.neondrift.schafkopf.domain.model.ModifierDisplayLocation.ALWAYS),
                            isEnabled = m.is_enabled != 0L,
                            sortOrder = m.sort_order.toInt(),
                            requiresModifierId = null,
                            icon = m.icon,
                            triggerResult = m.trigger_result,
                        )
                    )
                    idMap[m.id] = insertedId
                }
                for (m in sourceMods) {
                    val oldReq = m.requires_modifier_id ?: continue
                    val newModId = idMap[m.id] ?: continue
                    val newReqId = idMap[oldReq] ?: continue
                    db.schafkopfQueries.updateModifier(
                        name = m.name,
                        effect_type = m.effect_type,
                        effect_value = m.effect_value,
                        display_location = m.display_location,
                        is_enabled = m.is_enabled,
                        sort_order = m.sort_order,
                        requires_modifier_id = newReqId,
                        icon = m.icon,
                        trigger_result = m.trigger_result,
                        id = newModId,
                    )
                }
            } else {
                DefaultRuleset.gameTypes(newId).forEach { insertGameTypeInternal(it) }
                insertDefaultModifiersWithLinks(newId)
            }
            newId
        }
    }

    suspend fun applyYaml(configId: Long, parsed: YamlParseResult): GameConfig = withContext(Dispatchers.IO) {
        db.transactionWithResult {
            val existingConfig = db.schafkopfQueries.selectConfigById(configId).executeAsOneOrNull()?.toGameConfig()
            val updatedConfig = parsed.config.copy(
                id = configId,
                isDefault = existingConfig?.isDefault ?: parsed.config.isDefault,
                schneiderBonusPts = existingConfig?.schneiderBonusPts ?: parsed.config.schneiderBonusPts,
                schwarzBonusPts = existingConfig?.schwarzBonusPts ?: parsed.config.schwarzBonusPts,
                schneiderIcon = existingConfig?.schneiderIcon ?: parsed.config.schneiderIcon,
                schwarzIcon = existingConfig?.schwarzIcon ?: parsed.config.schwarzIcon,
            )
            db.schafkopfQueries.updateConfig(
                name = updatedConfig.name,
                is_default = if (updatedConfig.isDefault) 1L else 0L,
                laufende_unit_pts = updatedConfig.laufendeUnitPts.toLong(),
                schneider_bonus_pts = updatedConfig.schneiderBonusPts.toLong(),
                schwarz_bonus_pts = updatedConfig.schwarzBonusPts.toLong(),
                schneider_icon = updatedConfig.schneiderIcon,
                schwarz_icon = updatedConfig.schwarzIcon,
                ramsch_enabled = if (updatedConfig.ramschEnabled) 1L else 0L,
                ramsch_contra_type = updatedConfig.ramschContraType.name,
                ramsch_contra_bonus_pts = updatedConfig.ramschContraBonusPts.toLong(),
                ramsch_durchmarsch_threshold = updatedConfig.ramschDurchmarschThreshold.toLong(),
                ramsch_jungfrau_enabled = if (updatedConfig.ramschJungfrauEnabled) 1L else 0L,
                ramsch_jungfrau_stacks = if (updatedConfig.ramschJungfrauStacks) 1L else 0L,
                id = configId,
            )

            // Replace modifiers safely by clearing self-referential FKs first
            db.schafkopfQueries.clearModifierRequirementsByConfig(configId)
            for (existing in db.schafkopfQueries.selectModifiersByConfig(configId).executeAsList()) {
                db.schafkopfQueries.deleteModifier(existing.id)
            }
            val modNameToId = mutableMapOf<String, Long>()
            val insertedMods = mutableListOf<Pair<Long, Modifier>>()
            for (mod in parsed.modifiers) {
                val id = insertModifierInternal(mod.copy(configId = configId, requiresModifierId = null))
                modNameToId[mod.name] = id
                insertedMods.add(id to mod)
            }
            for ((modId, mod) in insertedMods) {
                val reqName = parsed.modifierRequirements[mod.name] ?: continue
                val reqId = modNameToId[reqName] ?: continue
                if (reqId != modId) {
                    db.schafkopfQueries.updateModifier(
                        name = mod.name,
                        effect_type = mod.effectType.name,
                        effect_value = mod.effectValue.toLong(),
                        display_location = mod.displayLocation.name,
                        is_enabled = if (mod.isEnabled) 1L else 0L,
                        sort_order = mod.sortOrder.toLong(),
                        requires_modifier_id = reqId,
                        icon = mod.icon,
                        trigger_result = mod.triggerResult,
                        id = modId,
                    )
                }
            }

            // Reconcile game types in-place so existing rounds referencing game_type.id never violate FKs
            val existingTypes = db.schafkopfQueries.selectGameTypesByConfig(configId)
                .executeAsList()
                .map { it.toGameType() }
                .toMutableList()
            val matchedExistingIds = mutableSetOf<Long>()
            for (gt in parsed.gameTypes) {
                val match = existingTypes.firstOrNull {
                    it.id !in matchedExistingIds && it.name.equals(gt.name, ignoreCase = true)
                }
                if (match != null) {
                    matchedExistingIds.add(match.id)
                    db.schafkopfQueries.updateGameType(
                        name = gt.name,
                        category = gt.category.name,
                        base_value_pts = gt.baseValuePts.toLong(),
                        min_laufende = gt.minLaufende.toLong(),
                        is_sie = if (gt.isSie) 1L else 0L,
                        is_enabled = if (gt.isEnabled) 1L else 0L,
                        sort_order = gt.sortOrder.toLong(),
                        ramsch_contra_type = gt.ramschContraType.name,
                        ramsch_contra_bonus_pts = gt.ramschContraBonusPts.toLong(),
                        ramsch_durchmarsch_threshold = gt.ramschDurchmarschThreshold.toLong(),
                        ramsch_jungfrau_enabled = if (gt.ramschJungfrauEnabled) 1L else 0L,
                        ramsch_jungfrau_stacks = if (gt.ramschJungfrauStacks) 1L else 0L,
                        id = match.id,
                    )
                } else {
                    insertGameTypeInternal(gt.copy(configId = configId))
                }
            }
            for (existing in existingTypes) {
                if (existing.id in matchedExistingIds) continue
                val refCount = db.schafkopfQueries.countRoundsByGameType(existing.id).executeAsOne()
                if (refCount == 0L) {
                    db.schafkopfQueries.deleteGameType(existing.id)
                } else {
                    db.schafkopfQueries.updateGameType(
                        name = existing.name,
                        category = existing.category.name,
                        base_value_pts = existing.baseValuePts.toLong(),
                        min_laufende = existing.minLaufende.toLong(),
                        is_sie = if (existing.isSie) 1L else 0L,
                        is_enabled = 0L,
                        sort_order = existing.sortOrder.toLong(),
                        ramsch_contra_type = existing.ramschContraType.name,
                        ramsch_contra_bonus_pts = existing.ramschContraBonusPts.toLong(),
                        ramsch_durchmarsch_threshold = existing.ramschDurchmarschThreshold.toLong(),
                        ramsch_jungfrau_enabled = if (existing.ramschJungfrauEnabled) 1L else 0L,
                        ramsch_jungfrau_stacks = if (existing.ramschJungfrauStacks) 1L else 0L,
                        id = existing.id,
                    )
                }
            }

            updatedConfig
        }
    }

    suspend fun seedDefaultIfEmpty() = withContext(Dispatchers.IO) {
        db.transaction {
            val count = db.schafkopfQueries.configCount().executeAsOne()
            if (count == 0L) {
                val configId = insertConfigInternal(DefaultRuleset.config)
                DefaultRuleset.gameTypes(configId).forEach { insertGameTypeInternal(it) }
                insertDefaultModifiersWithLinks(configId)
            }
        }
    }

    private fun eu.neondrift.schafkopf.db.Game_config.toGameConfig() = GameConfig(
        id = id,
        name = name,
        isDefault = is_default != 0L,
        laufendeUnitPts = laufende_unit_pts.toInt(),
        schneiderBonusPts = schneider_bonus_pts.toInt(),
        schwarzBonusPts = schwarz_bonus_pts.toInt(),
        schneiderIcon = schneider_icon,
        schwarzIcon = schwarz_icon,
        ramschEnabled = ramsch_enabled != 0L,
        ramschContraType = runCatching { RamschContraType.valueOf(ramsch_contra_type) }.getOrDefault(RamschContraType.NONE),
        ramschContraBonusPts = ramsch_contra_bonus_pts.toInt(),
        ramschDurchmarschThreshold = ramsch_durchmarsch_threshold.toInt(),
        ramschJungfrauEnabled = ramsch_jungfrau_enabled != 0L,
        ramschJungfrauStacks = ramsch_jungfrau_stacks != 0L,
    )

    private fun eu.neondrift.schafkopf.db.Game_type.toGameType() = GameType(
        id = id,
        configId = config_id,
        name = name,
        category = runCatching { GameCategory.valueOf(category) }.getOrDefault(GameCategory.CUSTOM),
        baseValuePts = base_value_pts.toInt(),
        minLaufende = min_laufende.toInt(),
        isSie = is_sie != 0L,
        isEnabled = is_enabled != 0L,
        sortOrder = sort_order.toInt(),
        ramschContraType = runCatching { RamschContraType.valueOf(ramsch_contra_type) }.getOrDefault(RamschContraType.NONE),
        ramschContraBonusPts = ramsch_contra_bonus_pts.toInt(),
        ramschDurchmarschThreshold = ramsch_durchmarsch_threshold.toInt(),
        ramschJungfrauEnabled = ramsch_jungfrau_enabled != 0L,
        ramschJungfrauStacks = ramsch_jungfrau_stacks != 0L,
    )
}
