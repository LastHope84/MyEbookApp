package com.example.myebookapp

import java.util.Locale

/**
 * The colours a saved passage can be drawn in. The name is what gets stored, so
 * the palette can be adjusted later without rewriting anyone's library.
 */
enum class HighlightColor(val label: String, val tint: Int) {
    YELLOW("Yellow", 0x66FFD54F),
    GREEN("Green", 0x664CAF50),
    BLUE("Blue", 0x663F51B5),
    PINK("Pink", 0x66E91E63),
    ORANGE("Orange", 0x66FF7043);

    companion object {
        fun from(name: String?): HighlightColor =
            if (name.isNullOrBlank()) YELLOW
            else entries.firstOrNull { it.name.lowercase(Locale.ROOT) == name.lowercase(Locale.ROOT) } ?: YELLOW

        fun tintOf(name: String?): Int = from(name).tint
    }
}
