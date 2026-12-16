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
        if (playerNames.isEmpty() || playerNames.any { it.isBlank() }) return null
        // Reject duplicate or case-colliding player columns (would collide on COLLATE NOCASE lookup)
        if (playerNames.map { it.lowercase() }.distinct().size != playerNames.size) return null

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

            val payments = mutableMapOf<String, Int>()
            var invalidPayment = false
            for (i in playerNames.indices) {
                val raw = cols.getOrElse(7 + i) { "" }.trim()
                if (raw.isEmpty()) continue // Non-participating player (sat out / inactive)
                val parsedAmount = raw.removePrefix("+").toIntOrNull()
                if (parsedAmount == null) {
                    invalidPayment = true
                    break
                }
                payments[playerNames[i]] = parsedAmount
            }
            if (invalidPayment || payments.isEmpty() || payments.values.sum() != 0) continue

            rounds.add(ParsedRound(gameTypeName, declarerName, partnerName, result, valuePts, payments, date))
        }

        if (rounds.isEmpty()) return null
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
        var i = 0
        while (i < line.length) {
            val c = line[i]
            when {
                c == '"' && inQuotes && i + 1 < line.length && line[i + 1] == '"' -> {
                    current.append('"')
                    i++
                }
                c == '"' -> inQuotes = !inQuotes
                c == ',' && !inQuotes -> {
                    result.add(current.toString().trim())
                    current.clear()
                }
                else -> current.append(c)
            }
            i++
        }
        result.add(current.toString().trim())
        return result
    }
}
