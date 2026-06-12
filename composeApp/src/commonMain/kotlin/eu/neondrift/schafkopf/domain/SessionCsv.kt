package eu.neondrift.schafkopf.domain

import eu.neondrift.schafkopf.domain.model.Round
import eu.neondrift.schafkopf.domain.model.RoundPayment
import eu.neondrift.schafkopf.domain.model.SessionPlayer
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/**
 * Builds the CSV export of a session: `Spiel,Datum,Spieltyp,Ansager,Partner,
 * Ergebnis,Wert,Player1,...` with rounds in chronological order (oldest = row 1).
 * [roundsNewestFirst] matches the order the session detail state holds rounds in.
 */
fun buildSessionCsv(
    players: List<SessionPlayer>,
    roundsNewestFirst: List<Pair<Round, List<RoundPayment>>>,
): String {
    val sb = StringBuilder()

    val header = (listOf("Spiel", "Datum", "Spieltyp", "Ansager", "Partner", "Ergebnis", "Wert") +
        players.map { "\"${it.playerName}\"" }).joinToString(",")
    sb.appendLine(header)

    roundsNewestFirst.reversed().forEachIndexed { index, (round, payments) ->
        val dt = round.playedAt.toLocalDateTime(TimeZone.currentSystemDefault())
        val date = "${dt.dayOfMonth}.${dt.monthNumber}.${dt.year}"
        val declarer = players.find { it.playerId == round.declarerId }?.playerName ?: ""
        val partner = players.find { it.playerId == round.partnerId }?.playerName ?: ""
        val paymentCols = players.map { player ->
            payments.find { it.playerId == player.playerId }?.amountPts?.let {
                if (it >= 0) "+$it" else "$it"
            } ?: "0"
        }
        val row = listOf(
            "${index + 1}", date,
            "\"${round.gameTypeName}\"",
            "\"$declarer\"", "\"$partner\"",
            round.result.name, "${round.valuePts}",
        ) + paymentCols
        sb.appendLine(row.joinToString(","))
    }
    return sb.toString().trimEnd()
}
