package com.example.myebookapp

import java.io.File

/**
 * A backup stores the app's own file paths, which begin with the package
 * directory that produced it. Restoring into a renamed app must move those
 * paths to the current package, or its covers and imported books are lost.
 * Paths that do not belong to the app (SAF content URIs, other folders) are
 * returned unchanged.
 */
object BackupPaths {
    private const val MARKER = "/files/"

    fun rebase(path: String?, filesDir: String): String? {
        if (path.isNullOrBlank()) return path
        val rest = tail(path) ?: return path
        return File(filesDir, rest).path
    }

    fun rebaseUri(uri: String, filesDir: String): String {
        val rest = tail(uri) ?: return uri
        val rebased = File(filesDir, rest).path
        return if (uri.startsWith("file:")) "file://$rebased" else rebased
    }

    private fun tail(path: String): String? {
        val index = path.indexOf(MARKER)
        if (index < 0) return null
        val rest = path.substring(index + MARKER.length)
        if (rest.isEmpty() || rest.startsWith("..") || rest.startsWith("/")) return null
        return rest
    }
}
