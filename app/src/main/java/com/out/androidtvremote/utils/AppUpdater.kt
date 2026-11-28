package com.out.androidtvremote.utils

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.preference.PreferenceManager
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.out.androidtvremote.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import timber.log.Timber
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.TimeUnit

/** A published release on GitHub. */
data class AppRelease(
    val version: String,
    val notes: String,
    val pageUrl: String,
    /** Direct link to the APK, or null if the release has no APK file. */
    val apkUrl: String?
)

sealed interface UpdateCheckResult {
    data class UpdateAvailable(val release: AppRelease) : UpdateCheckResult
    data object UpToDate : UpdateCheckResult
    data object NoRelease : UpdateCheckResult
    data class Failed(val error: Exception) : UpdateCheckResult
}

/** Looks for a newer version in the GitHub releases of this app. */
object AppUpdater {

    private const val REPO = "GayanChinthaka/Android-TV-Remote"
    const val RELEASES_URL = "https://github.com/$REPO/releases"
    private const val LATEST_RELEASE_API = "https://api.github.com/repos/$REPO/releases/latest"

    const val PREF_CHECK_FOR_UPDATES = "check_for_updates"
    const val PREF_AUTO_CHECK = "auto_check_updates"
    private const val PREF_LAST_AUTO_CHECK = "last_auto_update_check"

    private val AUTO_CHECK_INTERVAL_MS = TimeUnit.DAYS.toMillis(1)
    private const val TIMEOUT_MS = 15_000

    /** Compares the latest GitHub release with the installed version. */
    suspend fun check(): UpdateCheckResult = withContext(Dispatchers.IO) {
        try {
            val release = fetchLatestRelease()
            when {
                release == null -> UpdateCheckResult.NoRelease
                isNewer(release.version, BuildConfig.VERSION_NAME) -> UpdateCheckResult.UpdateAvailable(release)
                else -> UpdateCheckResult.UpToDate
            }
        } catch (e: Exception) {
            Timber.w(e, "Update check failed")
            UpdateCheckResult.Failed(e)
        }
    }

    /**
     * Checks at most once a day, when "Check Automatically" is on.
     * Returns the release to offer, or null if there is nothing to show.
     */
    suspend fun autoCheck(context: Context): AppRelease? {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        if (!prefs.getBoolean(PREF_AUTO_CHECK, true)) return null

        val now = System.currentTimeMillis()
        if (now - prefs.getLong(PREF_LAST_AUTO_CHECK, 0L) < AUTO_CHECK_INTERVAL_MS) return null

        val result = check()
        // After a failure (for example, no internet), try again on the next launch.
        if (result !is UpdateCheckResult.Failed) {
            prefs.edit().putLong(PREF_LAST_AUTO_CHECK, now).apply()
        }
        return (result as? UpdateCheckResult.UpdateAvailable)?.release
    }

    fun showUpdateDialog(context: Context, release: AppRelease) {
        val message = buildString {
            append("You have version ${BuildConfig.VERSION_NAME}.")
            if (release.notes.isNotBlank()) {
                append("\n\n")
                append(release.notes.trim())
            }
        }
        MaterialAlertDialogBuilder(context)
            .setTitle("Version ${release.version} is available")
            .setMessage(message)
            .setPositiveButton("Download") { _, _ ->
                openInBrowser(context, release.apkUrl ?: release.pageUrl)
            }
            .setNegativeButton("Later", null)
            .show()
    }

    private fun openInBrowser(context: Context, url: String) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(context, "No browser found to open $url", Toast.LENGTH_LONG).show()
        }
    }

    /** Returns null when the repository has no published release. */
    private fun fetchLatestRelease(): AppRelease? {
        val connection = URL(LATEST_RELEASE_API).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            connection.setRequestProperty("User-Agent", "Android-TV-Remote-Updater")

            when (val code = connection.responseCode) {
                HttpURLConnection.HTTP_OK -> Unit
                HttpURLConnection.HTTP_NOT_FOUND -> return null
                else -> throw IOException("GitHub returned HTTP $code")
            }

            val json = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
            val assets = json.optJSONArray("assets")
            var apkUrl: String? = null
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.getJSONObject(i)
                    if (asset.optString("name").endsWith(".apk", ignoreCase = true)) {
                        apkUrl = asset.optString("browser_download_url").takeIf { it.isNotBlank() }
                        break
                    }
                }
            }

            return AppRelease(
                version = json.getString("tag_name").removePrefix("v"),
                notes = json.optString("body"),
                pageUrl = json.optString("html_url").ifBlank { RELEASES_URL },
                apkUrl = apkUrl
            )
        } finally {
            connection.disconnect()
        }
    }

    /** True if [latest] is a higher version than [current], for example "1.0.10" > "1.0.4". */
    fun isNewer(latest: String, current: String): Boolean {
        val latestParts = versionParts(latest)
        val currentParts = versionParts(current)
        for (i in 0 until maxOf(latestParts.size, currentParts.size)) {
            val l = latestParts.getOrElse(i) { 0 }
            val c = currentParts.getOrElse(i) { 0 }
            if (l != c) return l > c
        }
        return false
    }

    private fun versionParts(version: String): List<Int> =
        version.trim()
            .removePrefix("v")
            .substringBefore('-')
            .substringBefore('+')
            .split('.')
            .map { it.toIntOrNull() ?: 0 }
}
