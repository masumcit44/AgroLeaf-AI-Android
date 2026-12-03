package org.agroleaf.app.export

import org.agroleaf.app.core.contracts.ScanRecord
import org.agroleaf.app.core.contracts.Tier
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** APP-FB-001: CSV escaping, header, UTF-8 + BOM, line endings. */
class HistoryCsvTest {

    private fun record(
        id: Long = 1L,
        label: String? = null,
        note: String? = null,
        feedbackAt: Long? = null,
    ) = ScanRecord(
        id = id, timestampMs = 0L, tier = Tier.HIGH, top1ClassId = "blast", top1Probability = 0.91234f,
        thumbnailPath = "/data/x/thumb.jpg", feedbackLabel = label, feedbackNote = note, feedbackTimestampMs = feedbackAt,
    )

    private fun csv(vararg records: ScanRecord) = String(HistoryCsv.toBytes(records.toList()), Charsets.UTF_8)

    @Test
    fun escape_quotesOnlyWhenNeeded() {
        assertEquals("plain", HistoryCsv.escape("plain"))
        assertEquals("", HistoryCsv.escape(""))
        assertEquals("\"a,b\"", HistoryCsv.escape("a,b"))
        assertEquals("\"say \"\"hi\"\"\"", HistoryCsv.escape("say \"hi\""))
        assertEquals("\"line1\nline2\"", HistoryCsv.escape("line1\nline2"))
        assertEquals("\"a\r\nb\"", HistoryCsv.escape("a\r\nb"))
        assertEquals("ধান", HistoryCsv.escape("ধান"))
    }

    @Test
    fun escapeText_neutralisesFormulas() {
        assertEquals("'=1+1", HistoryCsv.escapeText("=1+1"))
        assertEquals("'+880", HistoryCsv.escapeText("+880"))
        assertEquals("'-x", HistoryCsv.escapeText("-x"))
        assertEquals("'@cmd", HistoryCsv.escapeText("@cmd"))
        assertEquals("\"'=A1,B1\"", HistoryCsv.escapeText("=A1,B1"))
        assertEquals("a=b", HistoryCsv.escapeText("a=b"))
    }

    @Test
    fun output_startsWithBom_thenHeader_crlf() {
        val bytes = HistoryCsv.toBytes(emptyList())
        assertArrayEquals(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()), bytes.copyOfRange(0, 3))
        val text = String(bytes, Charsets.UTF_8)
        assertEquals(
            "\uFEFFscan_id,scanned_at_utc,predicted_class,predicted_score,tier," +
                "feedback_label,feedback_note,feedback_at_utc\r\n",
            text,
        )
        assertEquals(8, HistoryCsv.HEADER.size)
    }

    @Test
    fun row_withoutFeedback_hasEmptyFeedbackColumns_andNoPhotoPath() {
        val lines = csv(record()).removePrefix("\uFEFF").split("\r\n")
        assertEquals("1,1970-01-01T00:00:00Z,blast,0.9123,HIGH,,,", lines[1])
        assertEquals("", lines.last())
        assertFalse(csv(record()).contains("thumb.jpg"))
    }

    @Test
    fun row_withBanglaNote_commasQuotesNewlines_roundTripsAsUtf8() {
        val note = "পাতায় \"বাদামি\" দাগ, হলুদ\nমাঠ ২"
        val text = csv(record(id = 7L, label = "brown_spot", note = note, feedbackAt = 86_400_000L))
        assertTrue(text.contains("7,1970-01-01T00:00:00Z,blast,0.9123,HIGH,brown_spot,"))
        assertTrue(text.contains("\"পাতায় \"\"বাদামি\"\" দাগ, হলুদ\nমাঠ ২\""))
        assertTrue(text.endsWith(",1970-01-02T00:00:00Z\r\n"))
    }

    @Test
    fun score_usesDotDecimalRegardlessOfDefaultLocale() {
        val saved = java.util.Locale.getDefault()
        try {
            java.util.Locale.setDefault(java.util.Locale.GERMANY)
            assertTrue(csv(record()).contains(",0.9123,"))
        } finally {
            java.util.Locale.setDefault(saved)
        }
    }

    @Test
    fun recordsKeepGivenOrder() {
        val lines = csv(record(id = 3L), record(id = 1L), record(id = 2L)).split("\r\n")
        assertEquals(listOf("3", "1", "2"), lines.subList(1, 4).map { it.substringBefore(',') })
    }
}
