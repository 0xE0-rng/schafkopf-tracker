package eu.neondrift.schafkopf.data.repository

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import eu.neondrift.schafkopf.data.DefaultRuleset
import eu.neondrift.schafkopf.db.SchafkopfDatabase
import eu.neondrift.schafkopf.domain.model.GameCategory
import eu.neondrift.schafkopf.domain.model.GameConfig
import eu.neondrift.schafkopf.domain.model.GameType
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
        db.schafkopfQueries.lastInsertRowId().executeAsOne()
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

    suspend fun delete(id: Long) = withContext(Dispatchers.IO) {
        db.schafkopfQueries.deleteConfig(id)
    }

    suspend fun getGameTypes(configId: Long): List<GameType> = withContext(Dispatchers.IO) {
        db.schafkopfQueries.selectGameTypesByConfig(configId).executeAsList().map { it.toGameType() }
    }

    suspend fun getEnabledGameTypes(configId: Long): List<GameType> = withContext(Dispatchers.IO) {
        db.schafkopfQueries.selectEnabledGameTypesByConfig(configId).executeAsList().map { it.toGameType() }
    }

    suspend fun insertGameType(gameType: GameType): Long = withContext(Dispatchers.IO) {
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
        db.schafkopfQueries.lastInsertRowId().executeAsOne()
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

    suspend fun deleteGameType(id: Long) = withContext(Dispatchers.IO) {
        db.schafkopfQueries.deleteGameType(id)
    }

    suspend fun setAsDefault(id: Long) = withContext(Dispatchers.IO) {
        db.schafkopfQueries.clearDefaultConfigs()
        db.schafkopfQueries.setDefaultConfig(id)
    }

    suspend fun seedDefaultIfEmpty() = withContext(Dispatchers.IO) {
        val count = db.schafkopfQueries.configCount().executeAsOne()
        if (count == 0L) {
            val configId = insert(DefaultRuleset.config)
            DefaultRuleset.gameTypes(configId).forEach { insertGameType(it) }
            DefaultRuleset.modifiers(configId).forEach { modifierRepository.insert(it) }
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
