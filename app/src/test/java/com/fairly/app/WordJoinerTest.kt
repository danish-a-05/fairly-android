package com.fairly.app

import com.fairly.app.core.ocr.OcrWord
import com.fairly.app.core.ocr.WordJoiner
import org.junit.Assert.assertEquals
import org.junit.Test

class WordJoinerTest {

    // Monospace receipt font: every character cell is 10px wide.
    private fun w(text: String, startCell: Int, startOffset: Int = 0, endTrim: Int = 0) =
        OcrWord(text, startCell * 10 + startOffset, (startCell + text.length) * 10 - endTrim)

    @Test fun `false break before a narrow i is removed`() {
        // "M" in cell 0, "ILK" starts in cell 1 but the I's ink begins 4px into its cell.
        val words = listOf(w("M", 0), w("ILK", 1, startOffset = 4))
        assertEquals("MILK", WordJoiner.join(words))
    }

    @Test fun `false break in lowercase word is removed`() {
        val words = listOf(w("Ch", 0, endTrim = 1), w("icken", 2, startOffset = 3))
        assertEquals("Chicken", WordJoiner.join(words))
    }

    @Test fun `real spaces are kept`() {
        // "OAT MILK 2L": a full empty cell between each word.
        val words = listOf(w("OAT", 0), w("MILK", 4), w("2L", 9))
        assertEquals("OAT MILK 2L", WordJoiner.join(words))
    }

    @Test fun `mixed real and false breaks on one line`() {
        // "WASH I NG UP" -> "WASHING UP"
        val words = listOf(w("WASH", 0), w("I", 4, startOffset = 3, endTrim = 3), w("NG", 5, startOffset = 1), w("UP", 8))
        assertEquals("WASHING UP", WordJoiner.join(words))
    }

    @Test fun `fragments out of order are sorted left to right`() {
        assertEquals("OAT MILK", WordJoiner.join(listOf(w("MILK", 4), w("OAT", 0))))
    }

    @Test fun `single word and empty input`() {
        assertEquals("BREAD", WordJoiner.join(listOf(w("BREAD", 0))))
        assertEquals("", WordJoiner.join(emptyList()))
    }
}
