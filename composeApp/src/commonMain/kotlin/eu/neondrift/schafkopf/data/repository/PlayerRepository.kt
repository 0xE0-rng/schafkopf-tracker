package eu.neondrift.schafkopf.data.repository

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import eu.neondrift.schafkopf.db.SchafkopfDatabase
import eu.neondrift.schafkopf.domain.model.Player
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant

class PlayerRepository(private val db: SchafkopfDatabase) {

    fun observeAll(): Flow<List<Player>> =
        db.schafkopfQueries.selectAll()
            .asFlow()
            .mapToList(Dispatchers.IO)
            .map { rows -> rows.map { it.toPlayer() } }

    suspend fun getById(id: Long): Player? = withContext(Dispatchers.IO) {
        db.schafkopfQueries.selectById(id).executeAsOneOrNull()?.toPlayer()
    }

    suspend fun insert(name: String): Long = withContext(Dispatchers.IO) {
        db.schafkopfQueries.insertPlayer(name, Clock.System.now().toEpochMilliseconds())
        db.schafkopfQueries.lastInsertRowId().executeAsOne()
    }

    suspend fun rename(playerId: Long, name: String) = withContext(Dispatchers.IO) {
        db.schafkopfQueries.updatePlayerName(name, playerId)
    }

    suspend fun getSessionCount(playerId: Long): Long = withContext(Dispatchers.IO) {
        db.schafkopfQueries.selectSessionCountByPlayer(playerId).executeAsOne()
    }

    suspend fun getRoundCount(playerId: Long): Long = withContext(Dispatchers.IO) {
        db.schafkopfQueries.selectRoundCountByPlayer(playerId).executeAsOne()
    }

    suspend fun updateBalance(playerId: Long, deltaPts: Int) = withContext(Dispatchers.IO) {
        db.schafkopfQueries.updatePlayerBalance(deltaPts.toLong(), playerId)
    }

    private fun eu.neondrift.schafkopf.db.Player.toPlayer() = Player(
        id = id,
        name = name,
        totalBalancePts = total_balance_pts.toInt(),
        createdAt = Instant.fromEpochMilliseconds(created_at),
    )
}
