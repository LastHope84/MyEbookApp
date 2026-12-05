package com.example.myebookapp

import android.graphics.Bitmap
import android.graphics.Matrix

/**
 * Turning a page a quarter at a time, for scans that arrived sideways.
 *
 * The picture and the words have to turn together: selection, highlights and
 * the search marks are all placed from [PdfPageText]'s word rectangles, so a
 * bitmap rotated without its text would put every one of them in the wrong
 * place. Turning the text is therefore not a display trick — it is what keeps
 * the two in step.
 */
internal object PdfRotate {

    /** [quarterTurns] clockwise: 1 is 90°, 2 is 180°, 3 is 270°. */
    fun text(text: PdfPageText, quarterTurns: Int): PdfPageText {
        val turns = ((quarterTurns % 4) + 4) % 4
        if (turns == 0) return text
        val width = text.pageWidth
        val height = text.pageHeight
        val words = text.words.map { word ->
            when (turns) {
                1 -> PdfWord(
                    word.text,
                    height - (word.y + word.height), word.x,
                    word.height, word.width,
                    word.debug
                )
                2 -> PdfWord(
                    word.text,
                    width - (word.x + word.width), height - (word.y + word.height),
                    word.width, word.height,
                    word.debug
                )
                else -> PdfWord(
                    word.text,
                    word.y, width - (word.x + word.width),
                    word.height, word.width,
                    word.debug
                )
            }
        }
        return if (turns % 2 == 1) PdfPageText(height, width, words) else PdfPageText(width, height, words)
    }

    fun bitmap(source: Bitmap, quarterTurns: Int): Bitmap {
        val turns = ((quarterTurns % 4) + 4) % 4
        if (turns == 0) return source
        val matrix = Matrix().apply { postRotate(turns * 90f) }
        return runCatching {
            Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
        }.getOrDefault(source)
    }
}
