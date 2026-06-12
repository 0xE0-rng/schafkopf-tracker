package eu.neondrift.schafkopf.data

import eu.neondrift.schafkopf.data.repository.PlayerRepository
import eu.neondrift.schafkopf.data.repository.RoundRepository
import eu.neondrift.schafkopf.data.repository.RulesetRepository
import eu.neondrift.schafkopf.data.repository.SessionRepository
import eu.neondrift.schafkopf.domain.CsvImporter
import eu.neondrift.schafkopf.domain.model.Round
import kotlinx.coroutines.flow.first
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlin.time.Duration.Companion.milliseconds

/**
 * Creates a finished session from a parsed CSV export. Players are matched by
 * name (created if missing). Round dates from the Datum column are preserved;
 * an index offset keeps same-day rounds in their original order.
 */
class SessionImportService(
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

        val gameTypes = rulesetRepository.getEnabledGameTypes(config.id)
        val fallbackGameType = gameTypes.firstOrNull() ?: return null

        val sessionId = sessionRepository.create(
            name = sessionName,
            gameConfigId = config.id,
            startedAt = startedAt,
        )

        val playerIdMap = mutableMapOf<String, Long>()
        parsed.playerNames.forEachIndexed { index, name ->
            val existing = playerRepository.getByNameExact(name)
            val playerId = existing?.id ?: playerRepository.insert(name)
            playerIdMap[name] = playerId
            sessionRepository.addPlayer(sessionId, playerId, name, index)
        }

        val timeZone = TimeZone.currentSystemDefault()
        parsed.rounds.forEachIndexed { index, round ->
            val gt = gameTypes.firstOrNull { it.name.equals(round.gameTypeName, ignoreCase = true) }
                ?: fallbackGameType
            val playedAt = (round.date?.atStartOfDayIn(timeZone) ?: startedAt) + index.milliseconds

            val roundModel = Round(
                sessionId = sessionId,
                gameTypeId = gt.id,
                gameTypeName = round.gameTypeName,
                gameCategory = gt.category,
                declarerId = playerIdMap[round.declarerName],
                partnerId = playerIdMap[round.partnerName].takeIf { round.partnerName.isNotBlank() },
                result = round.result,
                valuePts = round.valuePts,
                playedAt = playedAt,
            )

            val payments = round.payments.mapNotNull { (name, amount) ->
                playerIdMap[name]?.let { it to amount }
            }.toMap()

            // insert applies the payment deltas to session and global balances
            roundRepository.insert(roundModel, payments)
        }

        sessionRepository.finish(sessionId, endedAt)
        return sessionId
    }
}
