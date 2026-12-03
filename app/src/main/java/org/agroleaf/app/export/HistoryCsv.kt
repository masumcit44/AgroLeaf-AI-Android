package org.agroleaf.app.export

import org.agroleaf.app.core.contracts.ScanRecord
import java.io.OutputStream
import java.io.OutputStreamWriter
import java.io.Writer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * APP-FB-001: scan history + feedback as CSV (RFC 4180). Photos and thumbnails are never exported.
 *
 * Columns, in order:
 * - `scan_id`           history record id
 * - `scanned_at_utc`    scan time, ISO-8601 UTC (e.g. 2026-12-03T08:15:00Z)
 * - `predicted_class`   model top-1 class id (healthy, blast, brown_spot, leaf_smut, tungro, sheath_blight, not_rice)
 * - `predicted_score`   model top-1 probability, 0..1, 4 decimals, '.' decimal separator
 * - `tier`              HIGH | MEDIUM | LOW | NOT_RICE
 * - `feedback_label`    what the user says it really was: a class id, `not_rice`, `unsure`; empty = no feedback
 * - `feedback_note`     user's free-text note (may contain Bangla, commas, quotes, line breaks); empty = none
 * - `feedback_at_utc`   feedback time, ISO-8601 UTC; empty = no feedback
 *
 * Encoding: UTF-8 with a byte-order mark (so Excel shows Bangla correctly), CRLF line ends.
 * Fields with a comma, quote, CR or LF are quoted and inner quotes doubled. Free-text fields that
 * start with `= + - @` (or tab / CR) get a leading `'` so spreadsheets do not run them as formulas.
 */
object HistoryCsv {

    val HEADER: List<String> = listOf(
        "scan_id", "scanned_at_utc", "predicted_class", "predicted_score", "tier",
        "feedback_label", "feedback_note", "feedback_at_utc",
    )

    /** Byte-order mark code point U+FEFF (UTF-8 bytes EF BB BF). */
    const val BOM: Int = 0xFEFF
    const val LINE_END: String = "\r\n"
    const val MIME_TYPE: String = "text/csv"

    /** Quotes [field] only when needed (comma, quote, CR, LF), doubling inner quotes. */
    fun escape(field: String): String =
        if (field.any { it == ',' || it == '"' || it == '\r' || it == '\n' }) {
            "\"" + field.replace("\"", "\"\"") + "\""
        } else {
            field
        }

    /** Neutralises spreadsheet formula injection in user-typed text, then [escape]s it. */
    fun escapeText(field: String): String =
        escape(if (field.isNotEmpty() && field[0] in FORMULA_STARTS) "'$field" else field)

    private val FORMULA_STARTS = setOf('=', '+', '-', '@', '\t', '\r')

    fun row(record: ScanRecord): List<String> = listOf(
        record.id.toString(),
        isoUtc(record.timestampMs),
        escapeText(record.top1ClassId),
        String.format(Locale.ROOT, "%.4f", record.top1Probability),
        record.tier.name,
        escapeText(record.feedbackLabel.orEmpty()),
        escapeText(record.feedbackNote.orEmpty()),
        record.feedbackTimestampMs?.let(::isoUtc).orEmpty(),
    )

    /** ISO-8601 UTC to the second. SimpleDateFormat (not java.time) because minSdk is 24. */
    fun isoUtc(epochMs: Long): String =
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.ROOT)
            .apply { timeZone = TimeZone.getTimeZone("UTC") }
            .format(Date(epochMs))

    /** Writes BOM, header and one line per record (in the given order). Does not close [writer]. */
    fun write(records: List<ScanRecord>, writer: Writer) {
        writer.write(BOM)
        writer.write(HEADER.joinToString(","))
        writer.write(LINE_END)
        records.forEach {
            writer.write(row(it).joinToString(","))
            writer.write(LINE_END)
        }
        writer.flush()
    }

    /** UTF-8 variant of [write]. Does not close [out]. */
    fun write(records: List<ScanRecord>, out: OutputStream) = write(records, OutputStreamWriter(out, Charsets.UTF_8))

    fun toBytes(records: List<ScanRecord>): ByteArray =
        java.io.ByteArrayOutputStream().also { write(records, it) }.toByteArray()
}
