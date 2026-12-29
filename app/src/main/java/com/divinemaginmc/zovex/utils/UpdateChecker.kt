package com.divinemaginmc.zovex.utils

import android.app.DownloadManager
import android.content.Context
import android.os.Environment
import android.widget.Toast
import androidx.core.net.toUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import com.divinemaginmc.common.http.await
import com.divinemaginmc.zovex.AppScope
import com.divinemaginmc.zovex.BuildConfig
import com.divinemaginmc.zovex.R
import com.divinemaginmc.zovex.reliability.GitHubReleaseChecker
import okhttp3.OkHttpClient
import okhttp3.Request

class UpdateChecker(
    private val client: OkHttpClient,
    appScope: AppScope,
    private val apiUrl: String = BuildConfig.UPDATE_API_URL,
    private val currentVersionName: String = BuildConfig.VERSION_NAME,
    // Fallback source used when no self-hosted [apiUrl] is configured — this fork feeds the
    // card straight off GitHub Releases. Null keeps the pre-existing "report current version"
    // behaviour (card stays hidden); tests construct it that way.
    private val githubReleases: GitHubReleaseChecker? = null,
) {
    private val json = Json { ignoreUnknownKeys = true }

    val updateState: StateFlow<UiState<UpdateInfo>> = checkUpdate().stateIn(
        scope = appScope,
        started = SharingStarted.Lazily,
        initialValue = UiState.Loading,
    )

    private fun checkUpdate(): Flow<UiState<UpdateInfo>> = flow {
        emit(UiState.Loading)
        emit(UiState.Success(data = fetchUpdateInfo()))
    }.catch {
        emit(UiState.Error(it))
    }.flowOn(Dispatchers.IO)

    /**
     * Preferred source is a self-hosted endpoint speaking upstream's [UpdateInfo] contract
     * (`BuildConfig.UPDATE_API_URL`). This fork ships that field blank, so we fall back to
     * GitHub Releases — where the APKs are actually published — and synthesise the same
     * shape (see [GitHubReleaseChecker.fetchUpdateInfo]). With neither available we report
     * the installed version, which keeps the card hidden.
     */
    private suspend fun fetchUpdateInfo(): UpdateInfo {
        if (apiUrl.isNotBlank()) {
            val response = client.newCall(
                Request.Builder()
                    .url(apiUrl)
                    .get()
                    .addHeader(
                        "User-Agent",
                        "Zovex $currentVersionName #${BuildConfig.VERSION_CODE}"
                    )
                    .build()
            ).await()
            if (!response.isSuccessful) {
                throw Exception("Failed to fetch update info")
            }
            return try {
                json.decodeFromString<UpdateInfo>(response.body.string())
            } catch (e: Exception) {
                throw Exception("Failed to fetch update info", e)
            }
        }
        githubReleases?.let { return it.fetchUpdateInfo() }
        return UpdateInfo(
            version = currentVersionName,
            publishedAt = "",
            changelog = "",
            downloads = emptyList()
        )
    }

    fun downloadUpdate(context: Context, download: UpdateDownload) {
        runCatching {
            val request = DownloadManager.Request(download.url.toUri()).apply {
                // Set the download notification's title and description
                setTitle(download.name)
                setDescription(context.getString(R.string.update_download_description))
                // Notification visible once the download completes
                setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                // Allow downloads over mobile and WiFi
                setAllowedNetworkTypes(DownloadManager.Request.NETWORK_WIFI or DownloadManager.Request.NETWORK_MOBILE)
                // Set the file destination
                setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, download.name)
                // Allowed file types
                setMimeType("application/vnd.android.package-archive")
            }
            // Get the system DownloadManager
            val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            dm.enqueue(request)
            // The returned downloadId can be stored to query progress/status later
        }.onFailure {
            Toast.makeText(context, "Failed to update", Toast.LENGTH_SHORT).show()
            context.openUrl(download.url) // open the download page
        }
    }
}

@Serializable
data class UpdateDownload(
    val name: String,
    val url: String,
    val size: String
)

@Serializable
data class UpdateInfo(
    val version: String,
    val publishedAt: String,
    val changelog: String,
    val downloads: List<UpdateDownload>
)

/**
 * Version value type wrapping a version string with comparison support
 *
 * Full SemVer: MAJOR.MINOR.PATCH[-prerelease][+build]
 * - Prereleases rank below releases: 1.0.0-alpha < 1.0.0
 * - Prerelease identifiers compare segment by segment: numerics numerically, strings lexically
 * - Prerelease precedence alpha < beta < rc falls out of lexical order
 * - Build metadata (after +) never affects precedence
 */
@JvmInline
value class Version(val value: String) : Comparable<Version> {

    private fun parse(): ParsedVersion {
        // Strip build metadata (the part after +)
        val withoutBuild = value.split("+").first()
        // Split release core from prerelease identifiers
        val hyphenIndex = withoutBuild.indexOf('-')
        val (coreStr, prereleaseStr) = if (hyphenIndex >= 0) {
            withoutBuild.substring(0, hyphenIndex) to withoutBuild.substring(hyphenIndex + 1)
        } else {
            withoutBuild to null
        }
        val core = coreStr.split(".").map { it.toIntOrNull() ?: 0 }
        val prerelease = prereleaseStr?.split(".")
        return ParsedVersion(core, prerelease)
    }

    override fun compareTo(other: Version): Int {
        val a = this.parse()
        val b = other.parse()

        // Compare the release core first
        val maxLen = maxOf(a.core.size, b.core.size)
        for (i in 0 until maxLen) {
            val ap = if (i < a.core.size) a.core[i] else 0
            val bp = if (i < b.core.size) b.core[i] else 0
            if (ap != bp) return ap.compareTo(bp)
        }

        // Same core: compare prerelease identifiers
        // Any prerelease ranks below none: 1.0.0-alpha < 1.0.0
        return when {
            a.prerelease == null && b.prerelease == null -> 0
            a.prerelease != null && b.prerelease == null -> -1
            a.prerelease == null && b.prerelease != null -> 1
            else -> comparePrerelease(a.prerelease!!, b.prerelease!!)
        }
    }

    companion object {
        fun compare(version1: String, version2: String): Int {
            return Version(version1).compareTo(Version(version2))
        }

        private fun comparePrerelease(a: List<String>, b: List<String>): Int {
            val maxLen = maxOf(a.size, b.size)
            for (i in 0 until maxLen) {
                // Fewer identifiers rank lower: 1.0.0-alpha < 1.0.0-alpha.1
                if (i >= a.size) return -1
                if (i >= b.size) return 1

                val aNum = a[i].toIntOrNull()
                val bNum = b[i].toIntOrNull()

                val cmp = when {
                    // both numeric: compare numerically
                    aNum != null && bNum != null -> aNum.compareTo(bNum)
                    // numerics rank below strings
                    aNum != null -> -1
                    bNum != null -> 1
                    // both strings: compare lexically
                    else -> a[i].compareTo(b[i])
                }
                if (cmp != 0) return cmp
            }
            return 0
        }
    }
}

private data class ParsedVersion(
    val core: List<Int>,
    val prerelease: List<String>?,
)

// Operator extensions so comparisons read naturally
operator fun String.compareTo(other: Version): Int = Version(this).compareTo(other)
operator fun Version.compareTo(other: String): Int = this.compareTo(Version(other))
