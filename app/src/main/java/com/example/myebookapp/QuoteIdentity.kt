package com.example.myebookapp

import org.json.JSONObject
import kotlin.math.abs

/**
 * Deciding whether two saved passages are the same one.
 *
 * The stored locator is not byte-stable: selecting the same sentence twice can
 * produce a different `before`/`after` context and a slightly different
 * progression. Comparing the raw JSON therefore let the same passage be saved
 * again and again. What does identify a passage is the resource it lives in, the
 * text that was selected, and roughly where in the resource it sits.
 */
internal object QuoteIdentity {
    private const val PROGRESSION_TOLERANCE = 0.02

    fun samePassage(a: String?, b: String?): Boolean {
        if (a.isNullOrBlank() || b.isNullOrBlank()) return false
        if (a == b) return true
        val first = runCatching { JSONObject(a) }.getOrNull() ?: return false
        val second = runCatching { JSONObject(b) }.getOrNull() ?: return false

        // PDF quotes carry a page and word range instead of a resource href.
        val pageA = first.optInt("page", -1)
        val pageB = second.optInt("page", -1)
        if (pageA >= 0 || pageB >= 0) {
            return pageA == pageB &&
                first.optInt("start", -1) == second.optInt("start", -2) &&
                first.optInt("end", -1) == second.optInt("end", -2)
        }

        if (first.optString("href", "") != second.optString("href", "")) return false
        val textA = first.optJSONObject("text")?.optString("highlight", "").orEmpty().trim()
        val textB = second.optJSONObject("text")?.optString("highlight", "").orEmpty().trim()
        if (textA != textB) return false

        val progressionA = first.optJSONObject("locations")?.optDouble("progression", Double.NaN) ?: Double.NaN
        val progressionB = second.optJSONObject("locations")?.optDouble("progression", Double.NaN) ?: Double.NaN
        if (progressionA.isNaN() || progressionB.isNaN()) return true
        return abs(progressionA - progressionB) < PROGRESSION_TOLERANCE
    }

    /** True when the two quotes say the same thing, used to clean up past duplicates. */
    fun duplicatesOf(quotes: List<QuoteEntity>, bookId: Long): List<QuoteEntity> {
        val kept = mutableListOf<QuoteEntity>()
        val duplicates = mutableListOf<QuoteEntity>()
        // Keep the richest copy: one with a note or a chosen colour beats a plain one.
        val ordered = quotes.filter { it.bookId == bookId }.sortedWith(
            compareByDescending<QuoteEntity> { it.note != null || it.highlightColor != null }
                .thenByDescending { it.createdAt }
        )
        for (quote in ordered) {
            val existing = kept.firstOrNull { samePassage(it.locatorJson, quote.locatorJson) && it.text == quote.text }
            if (existing == null) kept.add(quote) else duplicates.add(quote)
        }
        return duplicates
    }
}
