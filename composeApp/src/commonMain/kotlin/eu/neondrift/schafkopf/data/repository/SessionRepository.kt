package eu.neondrift.schafkopf.data.repository

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import eu.neondrift.schafkopf.db.SchafkopfDatabase
import eu.neondrift.schafkopf.domain.model.Session
import eu.neondrift.schafkopf.domain.model.SessionPlayer
import eu.neondrift.schafkopf.domain.model.SessionStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant

class SessionRepository(private val db: SchafkopfDatabase) {

    fun observeAll(): Flow<List<Session>> =
        db.schafkopfQueries.selectAllSessions()
            .asFlow()
            .mapToList(Dispatchers.IO)
            .map { rows -> rows.map { it.toSession() } }

    fun observeActive(): Flow<List<Session>> =
        db.schafkopfQueries.selectActiveSessions()
            .asFlow()
            .mapToList(Dispatchers.IO)
            .map { rows -> rows.map { it.toSession() } }

    suspend fun getById(id: Long): Session? = withContext(Dispatchers.IO) {
        db.schafkopfQueries.selectSessionById(id).executeAsOneOrNull()?.toSession()
    }

    suspend fun create(
        name: String,
        gameConfigId: Long,
        pointValueNumerator: Int = 1,
        pointValueDenominator: Int = 1,
        startedAt: Instant = Clock.System.now(),
    ): Long = withContext(Dispatchers.IO) {
        db.transactionWithResult {
            db.schafkopfQueries.insertSession(
                name = name,
                game_config_id = gameConfigId,
                point_value_numerator = pointValueNumerator.toLong(),
                point_value_denominator = pointValueDenominator.toLong(),
                started_at = startedAt.toEpochMilliseconds(),
            )
            db.schafkopfQueries.lastInsertRowId().executeAsOne()
        }
    }

    suspend fun createWithPlayers(
        name: String,
        gameConfigId: Long,
        players: List<Pair<Long, String>>,
        pointValueNumerator: Int = 1,
        pointValueDenominator: Int = 1,
        startedAt: Instant = Clock.System.now(),
    ): Long = withContext(Dispatchers.IO) {
        val now = startedAt.toEpochMilliseconds()
        db.transactionWithResult {
            db.schafkopfQueries.insertSession(
                name = name,
                game_config_id = gameConfigId,
                point_value_numerator = pointValueNumerator.toLong(),
                point_value_denominator = pointValueDenominator.toLong(),
                started_at = now,
            )
            val sessionId = db.schafkopfQueries.lastInsertRowId().executeAsOne()
            players.distinctBy { it.first }.forEachIndexed { index, (playerId, playerName) ->
                db.schafkopfQueries.addPlayerToSession(
                    session_id = sessionId,
                    player_id = playerId,
                    player_name = playerName,
                    seat_order = index.toLong(),
                    joined_at = now,
                )
            }
            sessionId
        }
    }

    suspend fun finish(sessionId: Long, endedAt: Instant = Clock.System.now()) = withContext(Dispatchers.IO) {
        db.schafkopfQueries.finishSession(endedAt.toEpochMilliseconds(), sessionId)
    }

    suspend fun getAll(): List<Session> = withContext(Dispatchers.IO) {
        db.schafkopfQueries.selectAllSessions().executeAsList().map { it.toSession() }
    }

    suspend fun getActivePlayers(sessionId: Long): List<SessionPlayer> = withContext(Dispatchers.IO) {
        db.schafkopfQueries.selectActiveSessionPlayers(sessionId).executeAsList().map { it.toSessionPlayer() }
    }

    suspend fun getAllPlayers(sessionId: Long): List<SessionPlayer> = withContext(Dispatchers.IO) {
        db.schafkopfQueries.selectAllSessionPlayers(sessionId).executeAsList().map { it.toSessionPlayer() }
    }

    fun observeActivePlayers(sessionId: Long): Flow<List<SessionPlayer>> =
        db.schafkopfQueries.selectActiveSessionPlayers(sessionId)
            .asFlow()
            .mapToList(Dispatchers.IO)
            .map { rows -> rows.map { it.toSessionPlayer() } }

    fun observeAllPlayers(sessionId: Long): Flow<List<SessionPlayer>> =
        db.schafkopfQueries.selectAllSessionPlayers(sessionId)
            .asFlow()
            .mapToList(Dispatchers.IO)
            .map { rows -> rows.map { it.toSessionPlayer() } }

    fun observeAllActivePlayersBySession(): Flow<Map<Long, List<SessionPlayer>>> =
        db.schafkopfQueries.selectAllActiveSessionPlayers()
            .asFlow()
            .mapToList(Dispatchers.IO)
            .map { rows -> rows.map { it.toSessionPlayer() }.groupBy { it.sessionId } }

    suspend fun addPlayer(
        sessionId: Long,
        playerId: Long,
        playerName: String,
        seatOrder: Int,
    ) = withContext(Dispatchers.IO) {
        db.transaction {
            val existing = db.schafkopfQueries.selectAllSessionPlayers(sessionId)
                .executeAsList()
                .any { it.player_id == playerId }
            if (!existing) {
                db.schafkopfQueries.addPlayerToSession(
                    session_id = sessionId,
                    player_id = playerId,
                    player_name = playerName,
                    seat_order = seatOrder.toLong(),
                    joined_at = Clock.System.now().toEpochMilliseconds(),
                )
            }
        }
    }

    suspend fun removePlayer(sessionId: Long, playerId: Long) = withContext(Dispatchers.IO) {
        db.schafkopfQueries.removePlayerFromSession(
            left_at = Clock.System.now().toEpochMilliseconds(),
            session_id = sessionId,
            player_id = playerId,
        )
    }

    suspend fun updatePlayerBalance(sessionId: Long, playerId: Long, deltaPts: Int) = withContext(Dispatchers.IO) {
        db.schafkopfQueries.updateSessionPlayerBalance(
            balance_pts = deltaPts.toLong(),
            session_id = sessionId,
            player_id = playerId,
        )
    }

    suspend fun reversePlayerBalance(sessionId: Long, playerId: Long, deltaPts: Int) = withContext(Dispatchers.IO) {
        db.schafkopfQueries.updateSessionPlayerBalanceAny(
            balance_pts = deltaPts.toLong(),
            session_id = sessionId,
            player_id = playerId,
        )
    }

    suspend fun reactivatePlayer(sessionId: Long, playerId: Long) = withContext(Dispatchers.IO) {
        db.schafkopfQueries.reactivatePlayer(session_id = sessionId, player_id = playerId)
    }

    suspend fun delete(sessionId: Long) = withContext(Dispatchers.IO) {
        db.transaction {
            // Reverse global player balances before deletion
            val sessionPlayers = db.schafkopfQueries.selectAllSessionPlayers(sessionId).executeAsList()
            for (sp in sessionPlayers) {
                if (sp.balance_pts != 0L) {
                    db.schafkopfQueries.updatePlayerBalance(-sp.balance_pts, sp.player_id)
                }
            }
            db.schafkopfQueries.deleteSession(sessionId)
        }
    }

    suspend fun rename(sessionId: Long, name: String) = withContext(Dispatchers.IO) {
        db.schafkopfQueries.renameSession(name, sessionId)
    }

    suspend fun updatePointValue(sessionId: Long, numerator: Int, denominator: Int = 1) = withContext(Dispatchers.IO) {
        db.schafkopfQueries.updateSessionPointValue(numerator.toLong(), denominator.toLong(), sessionId)
    }

    suspend fun unfinish(sessionId: Long) = withContext(Dispatchers.IO) {
        db.schafkopfQueries.unfinishSession(sessionId)
    }

    suspend fun countRoundPaymentsForPlayerInSession(sessionId: Long, playerId: Long): Long = withContext(Dispatchers.IO) {
        db.schafkopfQueries.countRoundPaymentsForPlayerInSession(sessionId, playerId).executeAsOne()
    }

    suspend fun updateDealerSeat(sessionId: Long, dealerSeat: Int) = withContext(Dispatchers.IO) {
        db.schafkopfQueries.updateDealerSeat(dealerSeat.toLong(), sessionId)
    }

    private fun eu.neondrift.schafkopf.db.Session.toSession() = Session(
        id = id,
        name = name,
        gameConfigId = game_config_id,
        status = runCatching { SessionStatus.valueOf(status) }.getOrDefault(SessionStatus.ACTIVE),
        pointValueNumerator = point_value_numerator.toInt(),
        pointValueDenominator = point_value_denominator.toInt(),
        currentDealerSeat = current_dealer_seat.toInt(),
        startedAt = Instant.fromEpochMilliseconds(started_at),
        endedAt = ended_at?.let { Instant.fromEpochMilliseconds(it) },
    )

    private fun eu.neondrift.schafkopf.db.Session_player.toSessionPlayer() = SessionPlayer(
        id = id,
        sessionId = session_id,
        playerId = player_id,
        playerName = player_name,
        seatOrder = seat_order.toInt(),
        joinedAt = Instant.fromEpochMilliseconds(joined_at),
        leftAt = left_at?.let { Instant.fromEpochMilliseconds(it) },
        balancePts = balance_pts.toInt(),
    )
}
