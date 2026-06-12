package eu.neondrift.schafkopf.domain

import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

/**
 * Wire format for device sync. Sessions travel as their CSV export plus the
 * metadata the CSV cannot carry (exact start/end timestamps used for
 * duplicate detection on the receiving side).
 *
 * Layout (line-based; name and csv are Base64 so they can contain anything):
 *   SCHAFKOPF_SYNC v1
 *   <session count>
 *   <name b64> / <startedAtMillis> / <endedAtMillis or "-"> / <csv b64>   (4 lines per session)
 */
@OptIn(ExperimentalEncodingApi::class)
object SyncProtocol {

    private const val HEADER = "SCHAFKOPF_SYNC v1"

    data class SyncSession(
        val name: String,
        val startedAtMillis: Long,
        val endedAtMillis: Long?,
        val csv: String,
    )

    fun encode(sessions: List<SyncSession>): String = buildString {
        appendLine(HEADER)
        appendLine(sessions.size)
        for (s in sessions) {
            appendLine(Base64.encode(s.name.encodeToByteArray()))
            appendLine(s.startedAtMillis)
            appendLine(s.endedAtMillis?.toString() ?: "-")
            appendLine(Base64.encode(s.csv.encodeToByteArray()))
        }
    }

    fun decode(text: String): List<SyncSession>? {
        val lines = text.lines()
        if (lines.firstOrNull()?.trim() != HEADER) return null
        val count = lines.getOrNull(1)?.trim()?.toIntOrNull() ?: return null
        if (count < 0 || lines.size < 2 + count * 4) return null

        return runCatching {
            (0 until count).map { i ->
                val base = 2 + i * 4
                SyncSession(
                    name = Base64.decode(lines[base].trim()).decodeToString(),
                    startedAtMillis = lines[base + 1].trim().toLong(),
                    endedAtMillis = lines[base + 2].trim().takeIf { it != "-" }?.toLong(),
                    csv = Base64.decode(lines[base + 3].trim()).decodeToString(),
                )
            }
        }.getOrNull()
    }
}
