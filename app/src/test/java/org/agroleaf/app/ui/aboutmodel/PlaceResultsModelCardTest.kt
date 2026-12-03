package org.agroleaf.app.ui.aboutmodel

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * APP-DATA-005: pins the hard-coded [PlaceResults] to docs/MODEL_CARD.md by parsing its
 * "Results by place" table. If MODEL_CARD changes, this fails until PlaceResults is updated.
 */
class PlaceResultsModelCardTest {

    private data class Row(val place: String, val n: Int, val metric: String, val values: List<Double>)

    private val rows: List<Row> by lazy {
        val card = File("../docs/MODEL_CARD.md").readText()
        val section = card.substringAfter("## Results by place").substringBefore("\n## ")
        val lines = section.lines().filter { it.trimStart().startsWith("|") }
        val header = cells(lines.first())
        val iPlace = header.indexOf("Place")
        val iN = header.indexOf("n")
        val iMetric = header.indexOf("Metric")
        val iValue = header.indexOf("Value")
        assertTrue("table header changed: $header", listOf(iPlace, iN, iMetric, iValue).all { it >= 0 })
        lines.drop(2).map { line ->
            val c = cells(line)
            Row(c[iPlace], c[iN].replace(",", "").toInt(), c[iMetric], parseValues(c[iValue]))
        }
    }

    private fun cells(line: String): List<String> =
        line.trim().removePrefix("|").removeSuffix("|").split("|").map { it.trim() }

    /** "0.287 / 0.397 (F1: ...)" -> [0.287, 0.397]; "36.5% / 37.7%" -> [0.365, 0.377]. */
    private fun parseValues(cell: String): List<Double> =
        cell.substringBefore(" (").split(" / ").map { part ->
            val p = part.trim()
            if (p.endsWith("%")) p.removeSuffix("%").toDouble() / 100 else p.toDouble()
        }

    @Test
    fun tableIsParsed() {
        assertTrue(rows.size >= 7)
        assertTrue(rows.any { it.place.startsWith("Sirajganj + Pabna") && it.n == 701 })
    }

    @Test
    fun everyHardCodedPlaceResultMatchesModelCard() {
        PlaceResults.ALL.forEach { m ->
            val matches = rows.filter { it.place.startsWith(m.cardPlace) && it.metric.startsWith(m.cardMetric) }
            assertEquals("expected exactly one MODEL_CARD row for ${m.cardPlace} / ${m.cardMetric}", 1, matches.size)
            val row = matches.single()
            assertEquals("n for ${m.label.en} (${m.cardPlace})", row.n, m.n)
            assertEquals("value for ${m.label.en} (${m.cardPlace})", row.values[m.cardValueIndex], m.value, 1e-9)
        }
    }

    @Test
    fun pinnedHeadlineNumbersFromTheTicket() {
        assertEquals(0.371, PlaceResults.SAVAR_MACRO_F1.value, 0.0)
        assertEquals(2_671, PlaceResults.SAVAR_MACRO_F1.n)
        assertEquals(0.287, PlaceResults.SP_ACCURACY.value, 0.0)
        assertEquals(0.397, PlaceResults.SP_MACRO_F1.value, 0.0)
        assertEquals(1_000, PlaceResults.SP_MACRO_F1.n)
        assertEquals(0.673, PlaceResults.SP_UNKNOWN_CONFIDENT_WRONG.value, 0.0)
        assertEquals(701, PlaceResults.SP_UNKNOWN_CONFIDENT_WRONG.n)
    }

    @Test
    fun everyPlaceResultIsLabelledInBothLanguages() {
        PlaceResults.ALL.forEach {
            assertTrue(it.label.en.isNotBlank() && it.label.bn.isNotBlank())
            assertTrue(it.testSet.en.isNotBlank() && it.testSet.bn.isNotBlank())
        }
    }
}
