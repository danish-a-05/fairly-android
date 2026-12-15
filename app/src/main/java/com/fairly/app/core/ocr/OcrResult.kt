package com.fairly.app.core.ocr

import kotlin.math.abs

/**
 * One line of text the recogniser found, with its position on the photo (pixels).
 * Plain Kotlin on purpose: the receipt parser (2.3) works on these, so it can be
 * unit-tested on a laptop without a phone or ML Kit.
 */
data class OcrLine(
    val text: String,
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
) {
    val height: Int get() = bottom - top
    val centerY: Float get() = (top + bottom) / 2f
}

data class OcrResult(
    val lines: List<OcrLine>,
    val imageWidth: Int,
    val imageHeight: Int,
) {
    val isEmpty: Boolean get() = lines.isEmpty()

    /**
     * Groups lines that sit on the same printed row. On a receipt the item name is on the
     * left and its price on the far right, and the recogniser often returns them as two
     * separate lines. Rows come back top to bottom, each row left to right.
     *
     * Two lines share a row when their vertical centres are within half a typical line
     * height of each other (the median height, so one big heading doesn't skew it).
     */
    fun rows(): List<List<OcrLine>> {
        if (lines.isEmpty()) return emptyList()
        val typicalHeight = lines.map { it.height }.sorted()[lines.size / 2].coerceAtLeast(1)
        val tolerance = typicalHeight * 0.5f

        val rows = mutableListOf<MutableList<OcrLine>>()
        for (line in lines.sortedBy { it.centerY }) {
            val current = rows.lastOrNull()
            val rowCenter = current?.map { it.centerY }?.average()?.toFloat()
            if (current != null && rowCenter != null && abs(line.centerY - rowCenter) <= tolerance) {
                current += line
            } else {
                rows += mutableListOf(line)
            }
        }
        return rows.map { row -> row.sortedBy { it.left } }
    }

    /** The receipt as plain text, one printed row per line. Handy for debugging and display. */
    fun rowsAsText(): String = rows().joinToString("\n") { row -> row.joinToString("   ") { it.text } }
}
