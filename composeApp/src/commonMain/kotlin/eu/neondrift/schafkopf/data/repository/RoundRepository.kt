package eu.neondrift.schafkopf.data.repository

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import eu.neondrift.schafkopf.db.SchafkopfDatabase
import eu.neondrift.schafkopf.domain.model.GameCategory
import eu.neondrift.schafkopf.domain.model.Round
import eu.neondrift.schafkopf.domain.model.RoundPayment
import eu.neondrift.schafkopf.domain.model.RoundResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant

class RoundRepository(private val db: SchafkopfDatabase) {

    fun observeBySession(sessionId: Long): Flow<List<Round>> =
        db.schafkopfQueries.selectRoundsBySession(sessionId)
            .asFlow()
            .mapToList(Dispatchers.IO)
            .map { rows -> rows.map { it.toRound() } }

    suspend fun getById(id: Long): Round? = withContext(Dispatchers.IO) {
        db.schafkopfQueries.selectRoundById(id).executeAsOneOrNull()?.toRound()
    }

    suspend fun getPayments(roundId: Long): List<RoundPayment> = withContext(Dispatchers.IO) {
        db.schafkopfQueries.selectPaymentsByRound(roundId).executeAsList().map {
            RoundPayment(
                roundId = it.round_id,
                playerId = it.player_id,
                amountPts = it.amount_pts.toInt(),
            )
        }
    }

    suspend fun insert(
        round: Round,
        payments: Map<Long, Int>,
        ramschContraPlayerIds: Set<Long> = emptySet(),
        ramschJungfrauPlayerIds: Set<Long> = emptySet(),
    ): Long = withContext(Dispatchers.IO) {
        db.schafkopfQueries.insertRound(
            session_id = round.sessionId,
            game_type_id = round.gameTypeId,
            game_type_name = round.gameTypeName,
            game_category = round.gameCategory.name,
            declarer_id = round.declarerId,
            partner_id = round.partnerId,
            sitting_out_player_id = round.sittingOutPlayerId,
            result = round.result.name,
            is_durchmarsch = if (round.isDurchmarsch) 1L else 0L,
            laufende = round.laufende.toLong(),
            kontra = if (round.kontra) 1L else 0L,
            re = if (round.re) 1L else 0L,
            value_pts = round.valuePts.toLong(),
            note = round.note,
            played_at = Clock.System.now().toEpochMilliseconds(),
            dealer_seat = round.dealerSeat.toLong(),
        )
        val roundId = db.schafkopfQueries.lastInsertRowId().executeAsOne()

        for ((playerId, amount) in payments) {
            db.schafkopfQueries.insertPayment(roundId, playerId, amount.toLong())
        }

        for (playerId in ramschContraPlayerIds) {
            db.schafkopfQueries.insertRamschContraPlayer(roundId, playerId)
        }

        for (playerId in ramschJungfrauPlayerIds) {
            db.schafkopfQueries.insertRamschJungfrauPlayer(roundId, playerId)
        }

        roundId
    }

    suspend fun delete(roundId: Long) = withContext(Dispatchers.IO) {
        db.schafkopfQueries.deleteRound(roundId)
    }

    private fun eu.neondrift.schafkopf.db.Round.toRound() = Round(
        id = id,
        sessionId = session_id,
        gameTypeId = game_type_id,
        gameTypeName = game_type_name,
        gameCategory = runCatching { GameCategory.valueOf(game_category) }.getOrDefault(GameCategory.CUSTOM),
        declarerId = declarer_id,
        partnerId = partner_id,
        sittingOutPlayerId = sitting_out_player_id,
        result = runCatching { RoundResult.valueOf(result) }.getOrDefault(RoundResult.WIN),
        isDurchmarsch = is_durchmarsch != 0L,
        laufende = laufende.toInt(),
        kontra = kontra != 0L,
        re = re != 0L,
        valuePts = value_pts.toInt(),
        note = note,
        playedAt = Instant.fromEpochMilliseconds(played_at),
        dealerSeat = dealer_seat.toInt(),
    )
}
