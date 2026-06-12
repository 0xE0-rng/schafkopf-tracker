package eu.neondrift.schafkopf.domain

import eu.neondrift.schafkopf.domain.model.RoundResult
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class CsvImporterTest {

    private val csv = """
        Spiel,Datum,Spieltyp,Ansager,Partner,Ergebnis,Wert,"Anna","Bert","Carl","Dora"
        1,5.3.2026,"Sauspiel","Anna","Bert",WIN,20,+20,+20,-20,-20
        2,5.3.2026,"Wenz","Carl","",LOSS_SCHNEIDER,60,+60,+60,-180,+60
    """.trimIndent()

    @Test
    fun parsesPlayersRoundsAndPayments() {
        val parsed = CsvImporter.parse(csv)
        assertNotNull(parsed)
        assertEquals(listOf("Anna", "Bert", "Carl", "Dora"), parsed.playerNames)
        assertEquals(2, parsed.rounds.size)
        val first = parsed.rounds[0]
        assertEquals("Sauspiel", first.gameTypeName)
        assertEquals(RoundResult.WIN, first.result)
        assertEquals(20, first.payments["Anna"])
        assertEquals(-20, first.payments["Carl"])
    }

    @Test
    fun parsesGermanDateColumn() {
        val parsed = CsvImporter.parse(csv)
        assertNotNull(parsed)
        assertEquals(LocalDate(2026, 3, 5), parsed.rounds[0].date)
        assertEquals(LocalDate(2026, 3, 5), parsed.rounds[1].date)
    }

    @Test
    fun invalidDateYieldsNullInsteadOfFailing() {
        val brokenDate = csv.replace("5.3.2026", "kein-datum")
        val parsed = CsvImporter.parse(brokenDate)
        assertNotNull(parsed)
        assertEquals(2, parsed.rounds.size)
        assertNull(parsed.rounds[0].date)
    }
}
