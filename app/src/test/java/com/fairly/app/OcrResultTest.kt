package com.fairly.app

import com.fairly.app.core.ocr.OcrLine
import com.fairly.app.core.ocr.OcrResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OcrResultTest {

    private fun line(text: String, left: Int, top: Int, height: Int = 20, width: Int = 100) =
        OcrLine(text, left, top, left + width, top + height)

    @Test fun `name and price on the same printed row are grouped left to right`() {
        val ocr = OcrResult(
            listOf(
                line("2.15", left = 400, top = 102), // price slightly lower, listed first
                line("MILK 2L", left = 10, top = 100),
            ),
            imageWidth = 500, imageHeight = 800,
        )
        assertEquals(listOf(listOf("MILK 2L", "2.15")), ocr.rows().map { r -> r.map { it.text } })
    }

    @Test fun `separate rows stay separate and come back top to bottom`() {
        val ocr = OcrResult(
            listOf(
                line("TOTAL", 10, 300), line("17.42", 400, 301),
                line("MILK 2L", 10, 100), line("2.15", 400, 99),
                line("BREAD", 10, 130), line("3.49", 400, 131),
            ),
            500, 800,
        )
        assertEquals("MILK 2L   2.15\nBREAD   3.49\nTOTAL   17.42", ocr.rowsAsText())
    }

    @Test fun `empty result has no rows`() {
        val ocr = OcrResult(emptyList(), 100, 100)
        assertTrue(ocr.isEmpty)
        assertTrue(ocr.rows().isEmpty())
    }
}
