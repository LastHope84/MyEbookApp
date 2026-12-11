package com.example.myebookapp

import android.content.Context
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * The version check reads a small update.json committed to the repository
 * itself (raw.githubusercontent.com), because that host is awake around the
 * clock. The project server is not — it sleeps when idle — so asking it meant
 * most checks timed out and reported an error that looked like a broken update
 * path rather than a sleeping machine. It still serves the APK as a mirror.
 * Nothing about the library, the reader or the user leaves the device; the
 * request only fetches that one file.
 */
object UpdateChecker {
    const val INDEX_URL = "https://raw.githubusercontent.com/LastHope84/MyEbookApp/main/update.json"

    data class Release(val versionName: String, val url: String?)

    data class State(
        val checking: Boolean = false,
        val current: String = "",
        val latest: String? = null,
        val url: String? = null,
        val newer: Boolean = false,
        val error: String? = null
    )

    private val mutableState = MutableStateFlow(State())
    val state: StateFlow<State> = mutableState

    fun currentVersion(context: Context): String = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
    }.getOrDefault("")

    suspend fun check(context: Context): State {
        val current = currentVersion(context)
        mutableState.value = mutableState.value.copy(checking = true, current = current, error = null)
        val outcome = fetch()
        val next = outcome.fold(
            onSuccess = { release ->
                State(
                    checking = false,
                    current = current,
                    latest = release.versionName,
                    url = release.url,
                    newer = isNewer(release.versionName, current)
                )
            },
            onFailure = { error ->
                State(
                    checking = false,
                    current = current,
                    error = error.localizedMessage ?: "The update server could not be reached."
                )
            }
        )
        mutableState.value = next
        return next
    }

    /** Splits "v1.19.7" into numbers so 1.19.10 sorts after 1.19.9. */
    fun versionParts(raw: String): List<Int> =
        raw.trim().removePrefix("v").split('.', '-', '+')
            .mapNotNull { part -> part.takeWhile { it.isDigit() }.toIntOrNull() }

    fun isNewer(latest: String, current: String): Boolean {
        val a = versionParts(latest)
        val b = versionParts(current)
        if (a.isEmpty() || b.isEmpty()) return false
        for (i in 0 until maxOf(a.size, b.size)) {
            val left = a.getOrElse(i) { 0 }
            val right = b.getOrElse(i) { 0 }
            if (left != right) return left > right
        }
        return false
    }

    suspend fun fetch(): Result<Release> = withContext(Dispatchers.IO) {
        runCatching {
            val connection = (URL(INDEX_URL).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8000
                readTimeout = 8000
                requestMethod = "GET"
                setRequestProperty("Accept", "application/json")
            }
            try {
                if (connection.responseCode !in 200..299) {
                    error("The update server answered ${connection.responseCode}.")
                }
                val body = connection.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(body)
                val version = json.optString("versionName", "").trim()
                if (version.isBlank()) error("The update file has no version.")
                Release(version, json.optString("url").takeIf { it.isNotBlank() })
            } finally {
                connection.disconnect()
            }
        }
    }
}
