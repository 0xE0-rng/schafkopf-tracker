package eu.neondrift.schafkopf.data

import eu.neondrift.schafkopf.data.repository.PlayerRepository
import eu.neondrift.schafkopf.data.repository.RoundRepository
import eu.neondrift.schafkopf.data.repository.RulesetRepository
import eu.neondrift.schafkopf.data.repository.SessionRepository
import eu.neondrift.schafkopf.db.SchafkopfDatabase
import eu.neondrift.schafkopf.domain.CsvImporter
import eu.neondrift.schafkopf.domain.model.GameCategory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlin.time.Duration.Companion.milliseconds

/**
 * Creates a finished session from a parsed CSV export atomically in a single DB transaction.
 * Players are matched by name (created if missing). Round dates from the Datum column are
 * preserved; an index offset keeps same-day rounds in their original order.
 */
class SessionImportService(
    private val db: SchafkopfDatabase,
    private val sessionRepository: SessionRepository,
    private val playerRepository: PlayerRepository,
    private val rulesetRepository: RulesetRepository,
    private val roundRepository: RoundRepository,
) {

    suspend fun import(
        parsed: CsvImporter.ParsedSession,
        sessionName: String,
        startedAt: Instant = Clock.System.now(),
        endedAt: Instant = Clock.System.now(),
    ): Long? {
        val config = rulesetRepository.getDefault()
            ?: rulesetRepository.observeAll().first().firstOrNull()
            ?: return null

        // Include disabled game types (e.g. Geier) so imported rounds keep their true category
        val gameTypes = rulesetRepository.getGameTypes(config.id)
        val fallbackGameType = gameTypes.firstOrNull() ?: return null
        val timeZone = TimeZone.currentSystemDefault()

        return withContext(Dispatchers.IO) {
            db.transactionWithResult {
                val now = startedAt.toEpochMilliseconds()
                db.schafkopfQueries.insertSession(
                    name = sessionName,
                    game_config_id = config.id,
                    point_value_numerator = 1L,
                    point_value_denominator = 1L,
                    started_at = now,
                )
                val sessionId = db.schafkopfQueries.lastInsertRowId().executeAsOne()

                val playerIdMap = mutableMapOf<String, Long>()
                val addedPlayerIds = mutableSetOf<Long>()
                var seat = 0
                for (name in parsed.playerNames) {
                    val existing = db.schafkopfQueries.selectByName(name).executeAsList().firstOrNull()
                    val playerId = existing?.id ?: run {
                        db.schafkopfQueries.insertPlayer(name, Clock.System.now().toEpochMilliseconds())
                        db.schafkopfQueries.lastInsertRowId().executeAsOne()
                    }
                    playerIdMap[name] = playerId
                    if (addedPlayerIds.add(playerId)) {
                        db.schafkopfQueries.addPlayerToSession(
                            session_id = sessionId,
                            player_id = playerId,
                            player_name = existing?.name ?: name,
                            seat_order = seat.toLong(),
                            joined_at = now,
                        )
                        seat++
                    }
                }

                parsed.rounds.forEachIndexed { index, round ->
                    val gt = gameTypes.firstOrNull { it.name.equals(round.gameTypeName, ignoreCase = true) }
                        ?: fallbackGameType
                    val playedAt = (round.date?.atStartOfDayIn(timeZone) ?: startedAt) + index.milliseconds
                    val declarerId = playerIdMap[round.declarerName]
                    val partnerId = playerIdMap[round.partnerName].takeIf { round.partnerName.isNotBlank() }

                    val payments = round.payments.mapNotNull { (name, amount) ->
                        playerIdMap[name]?.let { it to amount }
                    }.toMap()

                    // Infer Durchmarsch for Ramsch rounds where the declarer won points (> 0)
                    val isDurchmarsch = gt.category == GameCategory.RAMSCH &&
                        declarerId != null &&
                        (payments[declarerId] ?: 0) > 0

                    db.schafkopfQueries.insertRound(
                        session_id = sessionId,
                        game_type_id = gt.id,
                        game_type_name = round.gameTypeName,
                        game_category = gt.category.name,
                        declarer_id = declarerId,
                        partner_id = partnerId,
                        sitting_out_player_id = null,
                        result = round.result.name,
                        is_durchmarsch = if (isDurchmarsch) 1L else 0L,
                        laufende = 0L,
                        value_pts = round.valuePts.toLong(),
                        note = "",
                        played_at = playedAt.toEpochMilliseconds(),
                        dealer_seat = 0L,
                    )
                    val roundId = db.schafkopfQueries.lastInsertRowId().executeAsOne()

                    for ((playerId, amount) in payments) {
                        db.schafkopfQueries.insertPayment(roundId, playerId, amount.toLong())
                        db.schafkopfQueries.updateSessionPlayerBalance(amount.toLong(), sessionId, playerId)
                        db.schafkopfQueries.updatePlayerBalance(amount.toLong(), playerId)
                    }
                }

                db.schafkopfQueries.finishSession(endedAt.toEpochMilliseconds(), sessionId)
                sessionId
            }
        }
    }
}
