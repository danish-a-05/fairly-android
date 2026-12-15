package com.fairly.app.core.ocr

/** One word fragment as the recogniser saw it, with its horizontal extent in pixels. */
data class OcrWord(val text: String, val left: Int, val right: Int) {
    val width: Int get() = right - left
}

/**
 * Rebuilds a line of text from word fragments, removing false spaces.
 *
 * Receipt printers use fixed-width fonts, so narrow letters like "i", "l" and "1" sit in
 * a full-width cell with blank space either side. Text recognition sometimes reads that
 * blank as a word break: "MILK" becomes "M ILK", "Chicken" becomes "Ch icken".
 *
 * A real space is roughly one character wide; a false break is much narrower. So we
 * estimate the line's character width from the fragments themselves and only keep a
 * space where the gap is at least [SPACE_RATIO] of a character. Works for any language,
 * upper or lower case, without a dictionary.
 */
object WordJoiner {

    /** Gaps narrower than this fraction of one character are treated as false breaks. */
    const val SPACE_RATIO = 0.55f

    fun join(words: List<OcrWord>): String {
        val sorted = words.filter { it.text.isNotBlank() }.sortedBy { it.left }
        if (sorted.size <= 1) return sorted.firstOrNull()?.text?.trim().orEmpty()

        val chars = sorted.sumOf { it.text.length }
        val charWidth = sorted.sumOf { it.width }.toFloat() / chars.coerceAtLeast(1)
        val minSpace = charWidth * SPACE_RATIO

        val out = StringBuilder(sorted.first().text)
        for (i in 1 until sorted.size) {
            val gap = sorted[i].left - sorted[i - 1].right
            if (gap >= minSpace) out.append(' ')
            out.append(sorted[i].text)
        }
        return out.toString()
    }
}
