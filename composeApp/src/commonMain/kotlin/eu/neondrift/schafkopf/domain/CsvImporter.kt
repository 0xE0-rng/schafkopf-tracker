package eu.neondrift.schafkopf.domain

import eu.neondrift.schafkopf.domain.model.RoundResult
import kotlinx.datetime.LocalDate

object CsvImporter {

    data class ParsedRound(
        val gameTypeName: String,
        val declarerName: String,
        val partnerName: String,
        val result: RoundResult,
        val valuePts: Int,
        val payments: Map<String, Int>,
        val date: LocalDate? = null,
    )

    data class ParsedSession(
        val playerNames: List<String>,
        val rounds: List<ParsedRound>,
    )

    fun parse(csv: String): ParsedSession? {
        val lines = csv.lines().filter { it.isNotBlank() }
        if (lines.size < 2) return null

        val header = parseCsvLine(lines[0])
        // Expected: Runde,Datum,Spieltyp,Ansager,Partner,Ergebnis,Wert,Player1,Player2,...
        if (header.size < 8) return null

        val playerNames = header.drop(7)
        val rounds = mutableListOf<ParsedRound>()

        for (line in lines.drop(1)) {
            val cols = parseCsvLine(line)
            if (cols.size < 7 + playerNames.size) continue

            val date = parseGermanDate(cols[1])
            val gameTypeName = cols[2]
            val declarerName = cols[3]
            val partnerName = cols[4]
            val resultStr = cols[5]
            val valuePts = cols[6].toIntOrNull() ?: continue
            val result = runCatching { RoundResult.valueOf(resultStr) }.getOrNull() ?: continue

            val payments = playerNames.mapIndexed { i, name ->
                val raw = cols.getOrElse(7 + i) { "0" }.replace("+", "")
                name to (raw.toIntOrNull() ?: 0)
            }.toMap()

            rounds.add(ParsedRound(gameTypeName, declarerName, partnerName, result, valuePts, payments, date))
        }

        if (playerNames.isEmpty() || rounds.isEmpty()) return null
        return ParsedSession(playerNames, rounds)
    }

    // Export writes dates as "d.M.yyyy"
    private fun parseGermanDate(raw: String): LocalDate? {
        val parts = raw.trim().split('.')
        if (parts.size != 3) return null
        val day = parts[0].toIntOrNull() ?: return null
        val month = parts[1].toIntOrNull() ?: return null
        val year = parts[2].toIntOrNull() ?: return null
        return runCatching { LocalDate(year, month, day) }.getOrNull()
    }

    private fun parseCsvLine(line: String): List<String> {
        val result = mutableListOf<String>()
        var inQuotes = false
        val current = StringBuilder()
        for (c in line) {
            when {
                c == '"' -> inQuotes = !inQuotes
                c == ',' && !inQuotes -> {
                    result.add(current.toString().trim())
                    current.clear()
                }
                else -> current.append(c)
            }
        }
        result.add(current.toString().trim())
        return result
    }
}
