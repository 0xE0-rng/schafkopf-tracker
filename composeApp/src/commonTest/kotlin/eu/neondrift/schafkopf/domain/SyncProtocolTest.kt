package eu.neondrift.schafkopf.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SyncProtocolTest {

    private val session = SyncProtocol.SyncSession(
        name = "Stammtisch, \"Adlerwirt\"\nRunde 2",
        startedAtMillis = 1_770_000_000_000,
        endedAtMillis = 1_770_003_600_000,
        csv = "Spiel,Datum,Spieltyp\n1,5.3.2026,\"Sauspiel\"\numlauts: äöüß",
    )

    @Test
    fun roundTripPreservesEverything() {
        val active = session.copy(name = "Aktiv", endedAtMillis = null)
        val decoded = SyncProtocol.decode(SyncProtocol.encode(listOf(session, active)))
        assertEquals(listOf(session, active), decoded)
    }

    @Test
    fun emptySessionListRoundTrips() {
        assertEquals(emptyList(), SyncProtocol.decode(SyncProtocol.encode(emptyList())))
    }

    @Test
    fun garbageInputIsRejected() {
        assertNull(SyncProtocol.decode("not a sync payload"))
        assertNull(SyncProtocol.decode(""))
        assertNull(SyncProtocol.decode("SCHAFKOPF_SYNC v99\n1"))
    }

    @Test
    fun truncatedPayloadIsRejected() {
        val full = SyncProtocol.encode(listOf(session))
        assertNull(SyncProtocol.decode(full.substring(0, full.length / 2)))
    }
}
