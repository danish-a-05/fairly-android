package com.fairly.app.data.ocr

import android.content.Context
import android.net.Uri
import com.fairly.app.core.ocr.OcrLine
import com.fairly.app.core.ocr.OcrResult
import com.fairly.app.core.ocr.OcrWord
import com.fairly.app.core.ocr.WordJoiner
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/**
 * Reads the text on a scanned receipt with ML Kit Text Recognition (Latin script).
 *
 * Uses the bundled model, so it works offline and on the very first scan, with no
 * download wait. Everything happens on the phone: the photo is never uploaded.
 */
class ReceiptTextReader(private val context: Context) {

    /** @throws java.io.IOException if the image can't be opened. */
    suspend fun read(imageUri: Uri): OcrResult = withContext(Dispatchers.IO) {
        val image = InputImage.fromFilePath(context, imageUri)
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        try {
            val text = recognizer.process(image).await()
            val lines = text.textBlocks
                .flatMap { it.lines }
                .mapNotNull { line ->
                    val box = line.boundingBox ?: return@mapNotNull null
                    // Rebuild the text from its word fragments to drop false spaces
                    // ("M ILK" -> "MILK"). Falls back to ML Kit's own text if a
                    // fragment has no position.
                    val words = line.elements.map { el ->
                        val b = el.boundingBox ?: return@mapNotNull OcrLine(line.text.trim(), box.left, box.top, box.right, box.bottom)
                        OcrWord(el.text, b.left, b.right)
                    }
                    OcrLine(WordJoiner.join(words), box.left, box.top, box.right, box.bottom)
                }
                .filter { it.text.isNotBlank() }
            OcrResult(lines, image.width, image.height)
        } finally {
            recognizer.close()
        }
    }
}
