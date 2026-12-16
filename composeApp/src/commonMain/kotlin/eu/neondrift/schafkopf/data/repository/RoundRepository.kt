package eu.neondrift.schafkopf.data.repository

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import eu.neondrift.schafkopf.db.SchafkopfDatabase
import eu.neondrift.schafkopf.domain.model.AppliedModifier
import eu.neondrift.schafkopf.domain.model.GameCategory
import eu.neondrift.schafkopf.domain.model.ModifierEffectType
import eu.neondrift.schafkopf.domain.model.Round
import eu.neondrift.schafkopf.domain.model.RoundPayment
import eu.neondrift.schafkopf.domain.model.RoundResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.datetime.Instant

class RoundRepository(private val db: SchafkopfDatabase) {

    fun observeBySession(sessionId: Long): Flow<List<Round>> =
        db.schafkopfQueries.selectRoundsBySession(sessionId)
            .asFlow()
            .mapToList(Dispatchers.IO)
            .map { rows -> rows.map { it.toRound() } }

    suspend fun getById(id: Long): Round? = withContext(Dispatchers.IO) {
        val row = db.schafkopfQueries.selectRoundById(id).executeAsOneOrNull() ?: return@withContext null
        row.toRound(getModifiers(id))
    }

    suspend fun getModifiers(roundId: Long): List<AppliedModifier> = withContext(Dispatchers.IO) {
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

    suspend fun getPayments(roundId: Long): List<RoundPayment> = withContext(Dispatchers.IO) {
        db.schafkopfQueries.selectPaymentsByRound(roundId).executeAsList().map {
            RoundPayment(
                roundId = it.round_id,
                playerId = it.player_id,
                amountPts = it.amount_pts.toInt(),
            )
        }
    }

    /**
     * Inserts the round, its payments/modifiers, and applies the payment deltas to the
     * session and global player balances — atomically, so a crash can never leave
     * balances out of sync with the recorded rounds.
     */
    suspend fun insert(
        round: Round,
        payments: Map<Long, Int>,
        appliedModifiers: List<AppliedModifier> = emptyList(),
        ramschContraPlayerIds: Set<Long> = emptySet(),
        ramschJungfrauPlayerIds: Set<Long> = emptySet(),
        ramschKlopfenPlayerIds: Set<Long> = emptySet(),
        nextDealerSeat: Int? = null,
    ): Long = withContext(Dispatchers.IO) {
        db.transactionWithResult {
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
                value_pts = round.valuePts.toLong(),
                note = round.note,
                played_at = round.playedAt.toEpochMilliseconds(),
                dealer_seat = round.dealerSeat.toLong(),
            )
            val roundId = db.schafkopfQueries.lastInsertRowId().executeAsOne()

            for (m in appliedModifiers) {
                db.schafkopfQueries.insertRoundModifier(
                    round_id = roundId,
                    modifier_id = m.modifierId,
                    modifier_name = m.modifierName,
                    effect_type = m.effectType.name,
                    effect_value = m.effectValue.toLong(),
                    icon = m.modifierIcon,
                )
            }

            for ((playerId, amount) in payments) {
                db.schafkopfQueries.insertPayment(roundId, playerId, amount.toLong())
                db.schafkopfQueries.updateSessionPlayerBalance(amount.toLong(), round.sessionId, playerId)
                db.schafkopfQueries.updatePlayerBalance(amount.toLong(), playerId)
            }

            for (playerId in ramschContraPlayerIds) {
                db.schafkopfQueries.insertRamschContraPlayer(roundId, playerId)
            }

            for (playerId in ramschJungfrauPlayerIds) {
                db.schafkopfQueries.insertRamschJungfrauPlayer(roundId, playerId)
            }

            for (playerId in ramschKlopfenPlayerIds) {
                db.schafkopfQueries.insertRamschKlopfenPlayer(roundId, playerId)
            }

            if (nextDealerSeat != null) {
                db.schafkopfQueries.updateDealerSeat(nextDealerSeat.toLong(), round.sessionId)
            }

            roundId
        }
    }

    /**
     * Deletes the round and atomically reverses its payments on session and global
     * balances (via updateSessionPlayerBalanceAny, so it also works for players who
     * left the session). If the round is the newest of its session, the dealer seat
     * is rolled back to the seat stored on the round.
     */
    suspend fun delete(roundId: Long) = withContext(Dispatchers.IO) {
        db.transaction {
            val round = db.schafkopfQueries.selectRoundById(roundId).executeAsOneOrNull()
                ?: return@transaction
            val payments = db.schafkopfQueries.selectPaymentsByRound(roundId).executeAsList()
            for (p in payments) {
                db.schafkopfQueries.updateSessionPlayerBalanceAny(-p.amount_pts, round.session_id, p.player_id)
                db.schafkopfQueries.updatePlayerBalance(-p.amount_pts, p.player_id)
            }

            val newestId = db.schafkopfQueries.selectRoundsBySession(round.session_id)
                .executeAsList().firstOrNull()?.id
            if (newestId == roundId) {
                db.schafkopfQueries.updateDealerSeat(round.dealer_seat, round.session_id)
            }

            db.schafkopfQueries.deletePaymentsByRound(roundId)
            db.schafkopfQueries.deleteRoundModifiersByRound(roundId)
            db.schafkopfQueries.deleteRamschContraPlayersByRound(roundId)
            db.schafkopfQueries.deleteRamschJungfrauPlayersByRound(roundId)
            db.schafkopfQueries.deleteRamschKlopfenPlayersByRound(roundId)
            db.schafkopfQueries.deleteRound(roundId)
        }
    }

    suspend fun getByPlayer(playerId: Long): List<Round> = withContext(Dispatchers.IO) {
        db.schafkopfQueries.selectRoundsByPlayer(playerId).executeAsList().map { it.toRound() }
    }

    private fun eu.neondrift.schafkopf.db.Round.toRound(modifiers: List<AppliedModifier> = emptyList()) = Round(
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
        appliedModifiers = modifiers,
        valuePts = value_pts.toInt(),
        note = note,
        playedAt = Instant.fromEpochMilliseconds(played_at),
        dealerSeat = dealer_seat.toInt(),
    )
}
