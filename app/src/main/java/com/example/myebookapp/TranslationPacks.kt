package com.example.myebookapp

import android.content.Context

/**
 * Language packs are device state, not library data: the model files live in
 * app storage and never travel in a backup. A backup therefore records only
 * which pairs were installed, so a restore can say what is missing instead of
 * silently leaving translation broken.
 *
 * The standard build has no engine at all, so every call here must degrade to
 * "none installed" rather than fail the backup or the settings screen.
 */
internal object TranslationPacks {
    /** "en>it" style keys, stable across locales and display names. */
    fun key(source: String, target: String): String = "$source>$target"

    fun pairsOf(keys: List<String>): List<Pair<String, String>> = keys.mapNotNull { key ->
        val parts = key.split('>')
        if (parts.size != 2 || parts[0].isBlank() || parts[1].isBlank()) null
        else parts[0] to parts[1]
    }

    suspend fun installedPairs(context: Context): List<Pair<String, String>> = runCatching {
        TranslationRuntime.routes(context)
            .flatMap { it.packs }
            .filter { it.installedVersions.isNotEmpty() }
            .map { it.source to it.target }
            .distinct()
            .sortedWith(compareBy({ it.first }, { it.second }))
    }.getOrElse { emptyList() }

    suspend fun installedKeys(context: Context): List<String> =
        installedPairs(context).map { key(it.first, it.second) }

    fun label(pair: Pair<String, String>): String =
        "${translationLanguageLabel(pair.first)} → ${translationLanguageLabel(pair.second)}"

    /** Pairs the backup expects that this device does not have installed. */
    suspend fun missingFromBackup(context: Context, recorded: List<String>): List<Pair<String, String>> {
        if (recorded.isEmpty()) return emptyList()
        val installed = installedKeys(context).toSet()
        return pairsOf(recorded).filter { key(it.first, it.second) !in installed }
    }
}
