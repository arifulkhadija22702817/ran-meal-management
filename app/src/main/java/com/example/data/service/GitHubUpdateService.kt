package com.example.data.service

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.StringReader
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import javax.xml.parsers.DocumentBuilderFactory
import org.xml.sax.InputSource

sealed interface InstallSessionEvent {
    data class PendingUserAction(val eventId: Long, val confirmIntent: Intent) : InstallSessionEvent
    data class Success(val eventId: Long) : InstallSessionEvent
    data class Failure(
        val eventId: Long,
        val status: Int,
        val message: String,
        val isSignatureConflict: Boolean = false,
        val isCancelled: Boolean = false
    ) : InstallSessionEvent
}

sealed interface ApkInstallCheck {
    data object Ready : ApkInstallCheck
    data object StaleOrInvalid : ApkInstallCheck
    data object SignatureMismatch : ApkInstallCheck
}

sealed interface ApkLaunchResult {
    data object SessionStarted : ApkLaunchResult
    data object OpenedFallbackInstaller : ApkLaunchResult
    data object SignatureMismatch : ApkLaunchResult
    data object InvalidOrStaleApk : ApkLaunchResult
    data class Error(val message: String) : ApkLaunchResult
}

data class GitHubReleaseInfo(
    val tagName: String,
    val versionName: String,
    val versionCode: Int,
    val releaseTitle: String,
    val releaseNotes: String,
    val htmlUrl: String,
    val publishedAt: String,
    val apkDownloadUrl: String?,
    val apkFileName: String?,
    val apkSizeBytes: Long,
    val commitSha: String = "",
    val apkApiAssetUrl: String? = null
)

sealed interface UpdateCheckResult {
    data class UpToDate(val latestVersionName: String = BuildConfig.VERSION_NAME) : UpdateCheckResult
    data class UpdateRequired(val release: GitHubReleaseInfo) : UpdateCheckResult
    data class NoReleasePublishedYet(val shortCommitSha: String, val commitMessage: String) : UpdateCheckResult
    data class CheckFailed(
        val message: String,
        val isRepoPrivateOrMissing: Boolean = false
    ) : UpdateCheckResult
}

data class GitHubCommitSummary(
    val sha: String,
    val message: String,
    val htmlUrl: String,
    val date: String
)

data class GitHubLiveDiagnostics(
    val checkedAtMs: Long,
    val repo: String,
    val installedVersionName: String,
    val installedVersionCode: Int,
    val installedCommitSha: String,
    val latestRelease: GitHubReleaseInfo?,
    val latestCommit: GitHubCommitSummary?,
    val releasesHttpCode: Int,
    val commitsHttpCode: Int,
    val hasTokenConfigured: Boolean,
    val isUpdateRequired: Boolean,
    val statusTitleBn: String,
    val statusTitleEn: String,
    val statusDetailBn: String,
    val statusDetailEn: String
)

object GitHubUpdateService {
    private const val TAG = "GitHubUpdateService"
    private const val PREFS_NAME = "messmate_update_prefs"
    private const val KEY_REQUIRED_VERSION_CODE = "required_version_code"
    private const val KEY_REQUIRED_VERSION_NAME = "required_version_name"
    private const val KEY_REQUIRED_TAG = "required_tag"
    private const val KEY_REQUIRED_TITLE = "required_title"
    private const val KEY_REQUIRED_NOTES = "required_notes"
    private const val KEY_REQUIRED_HTML_URL = "required_html_url"
    private const val KEY_REQUIRED_PUBLISHED_AT = "required_published_at"
    private const val KEY_REQUIRED_APK_URL = "required_apk_url"
    private const val KEY_REQUIRED_APK_NAME = "required_apk_name"
    private const val KEY_REQUIRED_APK_SIZE = "required_apk_size"
    private const val KEY_REQUIRED_COMMIT_SHA = "required_commit_sha"
    private const val KEY_REQUIRED_APK_API_URL = "required_apk_api_url"
    private const val KEY_GITHUB_TOKEN = "github_api_token"
    private const val KEY_BASELINE_COMMIT_SHA = "baseline_commit_sha"
    private const val KEY_BASELINE_VERSION_CODE = "baseline_version_code"
    private const val KEY_LAST_SEEN_VERSION_CODE = "last_seen_version_code"
    private const val TOKEN_PLACEHOLDER = "YOUR_GITHUB_READONLY_TOKEN"

    private val _installEvents = MutableStateFlow<InstallSessionEvent?>(null)
    val installEvents: StateFlow<InstallSessionEvent?> = _installEvents.asStateFlow()

    private val apiClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    private val downloadClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    fun extractVersionName(tagName: String): String {
        return tagName.trim().removePrefix("v").removePrefix("V").ifBlank { "1.0" }
    }

    fun extractVersionCodeFromTag(tagName: String): Int {
        val clean = extractVersionName(tagName)
        val parts = clean.split(".")
        if (parts.size >= 3) {
            val patch = parts[2].takeWhile { it.isDigit() }.toIntOrNull()
            if (patch != null && patch > 0) return patch
        }
        val single = clean.takeWhile { it.isDigit() }.toIntOrNull()
        return if (parts.size == 1 && single != null && single > 0) single else 0
    }

    fun compareSemanticVersions(remoteVersion: String, currentVersion: String): Int {
        val remoteParts = remoteVersion.trim()
            .removePrefix("v")
            .removePrefix("V")
            .split(Regex("[^0-9]+"))
            .filter { it.isNotBlank() }
            .map { it.toIntOrNull() ?: 0 }

        val currentParts = currentVersion.trim()
            .removePrefix("v")
            .removePrefix("V")
            .split(Regex("[^0-9]+"))
            .filter { it.isNotBlank() }
            .map { it.toIntOrNull() ?: 0 }

        val maxLen = maxOf(remoteParts.size, currentParts.size)
        for (i in 0 until maxLen) {
            val r = remoteParts.getOrElse(i) { 0 }
            val c = currentParts.getOrElse(i) { 0 }
            if (r != c) return r.compareTo(c)
        }
        return 0
    }

    fun isRemoteVersionNewer(
        currentVersionCode: Int,
        currentVersionName: String,
        remoteVersionCode: Int,
        remoteVersionName: String
    ): Boolean {
        if (remoteVersionCode > 0 && currentVersionCode > 0) {
            if (remoteVersionCode > currentVersionCode) return true
            if (remoteVersionCode < currentVersionCode) {
                return compareSemanticVersions(remoteVersionName, currentVersionName) > 0
            }
        }
        return compareSemanticVersions(remoteVersionName, currentVersionName) > 0
    }

    fun isCommitShaNewer(currentCommitSha: String, remoteCommitSha: String): Boolean {
        val local = currentCommitSha.trim()
        val remote = remoteCommitSha.trim()
        if (local.isBlank() || remote.isBlank()) return false
        return !remote.startsWith(local, ignoreCase = true) && !local.startsWith(remote, ignoreCase = true)
    }

    internal fun findVersionJsonAssetUrls(releaseJson: String): Pair<String?, String?> {
        return try {
            val json = JSONObject(releaseJson)
            val assets = json.optJSONArray("assets") ?: return Pair(null, null)
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val name = asset.optString("name", "")
                if (name.equals("version.json", ignoreCase = true)) {
                    val browserUrl = asset.optString("browser_download_url", "").ifBlank { null }
                    val apiUrl = asset.optString("url", "").ifBlank { null }
                    if (browserUrl != null || apiUrl != null) return Pair(browserUrl, apiUrl)
                }
            }
            Pair(null, null)
        } catch (_: Exception) {
            Pair(null, null)
        }
    }

    fun parseReleaseJson(releaseJson: String, versionJson: String? = null): GitHubReleaseInfo? {
        return try {
            val json = JSONObject(releaseJson)
            if (json.optBoolean("draft", false)) return null

            val tagName = json.optString("tag_name", "").trim()
            if (tagName.isBlank()) return null

            var versionName = extractVersionName(tagName)
            var versionCode = extractVersionCodeFromTag(tagName)

            if (!versionJson.isNullOrBlank()) {
                try {
                    val vObj = JSONObject(versionJson)
                    val jsonCode = vObj.optInt("versionCode", 0)
                    val jsonName = vObj.optString("versionName", "").trim()
                    if (jsonCode > 0) versionCode = jsonCode
                    if (jsonName.isNotBlank()) versionName = jsonName
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to parse version.json: ${e.message}")
                }
            }

            var apkUrl: String? = null
            var apkApiUrl: String? = null
            var apkName: String? = null
            var apkSize = 0L

            val assets = json.optJSONArray("assets")
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val name = asset.optString("name", "")
                    val url = asset.optString("browser_download_url", "")
                    val apiUrl = asset.optString("url", "").ifBlank { null }
                    if (name.endsWith(".apk", ignoreCase = true) && (url.isNotBlank() || apiUrl != null)) {
                        if (apkUrl == null || name.contains("release", ignoreCase = true)) {
                            apkUrl = url.ifBlank { apiUrl }
                            apkApiUrl = apiUrl
                            apkName = name
                            apkSize = asset.optLong("size", 0L)
                        }
                    }
                }
            }

            GitHubReleaseInfo(
                tagName = tagName,
                versionName = versionName,
                versionCode = versionCode,
                releaseTitle = json.optString("name", "").ifBlank { "MessMate $tagName" },
                releaseNotes = json.optString("body", "").trim(),
                htmlUrl = json.optString("html_url", "https://github.com/${BuildConfig.GITHUB_REPO}/releases/latest"),
                publishedAt = json.optString("published_at", ""),
                apkDownloadUrl = apkUrl,
                apkFileName = apkName,
                apkSizeBytes = apkSize,
                apkApiAssetUrl = apkApiUrl
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to parse GitHub release JSON", e)
            null
        }
    }

    fun parseFirstReleaseFromArray(releasesArrayJson: String): String? {
        return try {
            val arr = JSONArray(releasesArrayJson)
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                if (!obj.optBoolean("draft", false)) {
                    return obj.toString()
                }
            }
            null
        } catch (_: Exception) {
            null
        }
    }

    fun parseLatestCommitJson(commitsArrayJson: String): GitHubCommitSummary? {
        return try {
            val arr = JSONArray(commitsArrayJson)
            if (arr.length() == 0) return null
            val first = arr.optJSONObject(0) ?: return null
            val sha = first.optString("sha", "").trim()
            if (sha.isBlank()) return null
            val commitObj = first.optJSONObject("commit")
            val message = commitObj?.optString("message", "")?.lineSequence()?.firstOrNull()?.trim().orEmpty()
            val date = commitObj?.optJSONObject("committer")?.optString("date", "").orEmpty()
            val htmlUrl = first.optString("html_url", "https://github.com/${BuildConfig.GITHUB_REPO}")
            GitHubCommitSummary(
                sha = sha,
                message = message,
                htmlUrl = htmlUrl,
                date = date
            )
        } catch (_: Exception) {
            null
        }
    }

    internal fun parseReleaseAtomXml(atomXml: String, repo: String, versionJson: String? = null): GitHubReleaseInfo? {
        return try {
            val doc = createSafeXmlDocument(atomXml) ?: return null
            val entries = doc.getElementsByTagName("entry")
            if (entries.length == 0) return null
            val entry = entries.item(0) as? org.w3c.dom.Element ?: return null

            var htmlUrl = ""
            val links = entry.getElementsByTagName("link")
            for (i in 0 until links.length) {
                val linkEl = links.item(i) as? org.w3c.dom.Element ?: continue
                val href = linkEl.getAttribute("href").trim()
                if (href.contains("/releases/tag/")) {
                    htmlUrl = href
                    break
                }
            }
            val idText = firstTagText(entry, "id")
            val tagName = when {
                htmlUrl.contains("/releases/tag/") ->
                    htmlUrl.substringAfter("/releases/tag/").substringBefore("?").trim()
                idText.contains("/") ->
                    idText.substringAfterLast("/").trim()
                else -> ""
            }
            if (tagName.isBlank()) return null

            var versionName = extractVersionName(tagName)
            var versionCode = extractVersionCodeFromTag(tagName)
            if (!versionJson.isNullOrBlank()) {
                try {
                    val vObj = JSONObject(versionJson)
                    val jsonCode = vObj.optInt("versionCode", 0)
                    val jsonName = vObj.optString("versionName", "").trim()
                    if (jsonCode > 0) versionCode = jsonCode
                    if (jsonName.isNotBlank()) versionName = jsonName
                } catch (_: Exception) {
                }
            }

            val title = firstTagText(entry, "title").ifBlank { "MessMate $tagName" }
            val updated = firstTagText(entry, "updated")
            val rawContent = firstTagText(entry, "content")
                .replace(Regex("<[^>]+>"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()

            GitHubReleaseInfo(
                tagName = tagName,
                versionName = versionName,
                versionCode = versionCode,
                releaseTitle = title,
                releaseNotes = rawContent,
                htmlUrl = htmlUrl.ifBlank { "https://github.com/$repo/releases/tag/$tagName" },
                publishedAt = updated,
                apkDownloadUrl = "https://github.com/$repo/releases/download/$tagName/app-debug.apk",
                apkFileName = "app-debug.apk",
                apkSizeBytes = 0L
            )
        } catch (e: Exception) {
            Log.w(TAG, "parseReleaseAtomXml failed: ${e.message}")
            null
        }
    }

    internal fun parseCommitAtomXml(atomXml: String, repo: String): GitHubCommitSummary? {
        return try {
            val doc = createSafeXmlDocument(atomXml) ?: return null
            val entries = doc.getElementsByTagName("entry")
            if (entries.length == 0) return null
            val entry = entries.item(0) as? org.w3c.dom.Element ?: return null

            var htmlUrl = ""
            val links = entry.getElementsByTagName("link")
            if (links.length > 0) {
                htmlUrl = (links.item(0) as? org.w3c.dom.Element)?.getAttribute("href")?.trim().orEmpty()
            }
            val idText = firstTagText(entry, "id")
            val sha = when {
                htmlUrl.contains("/commit/") -> htmlUrl.substringAfter("/commit/").substringBefore("?").trim()
                idText.contains("Commit/") -> idText.substringAfter("Commit/").trim()
                else -> ""
            }
            if (sha.isBlank()) return null

            val message = firstTagText(entry, "title").lineSequence().firstOrNull()?.trim().orEmpty()
            val date = firstTagText(entry, "updated")

            GitHubCommitSummary(
                sha = sha,
                message = message,
                htmlUrl = htmlUrl.ifBlank { "https://github.com/$repo/commit/$sha" },
                date = date
            )
        } catch (e: Exception) {
            Log.w(TAG, "parseCommitAtomXml failed: ${e.message}")
            null
        }
    }

    private fun createSafeXmlDocument(xml: String): org.w3c.dom.Document? {
        if (xml.isBlank() || !xml.contains("<entry")) return null
        return try {
            val factory = DocumentBuilderFactory.newInstance().apply {
                try { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) } catch (_: Exception) {}
                try { setFeature("http://xml.org/sax/features/external-general-entities", false) } catch (_: Exception) {}
                try { setFeature("http://xml.org/sax/features/external-parameter-entities", false) } catch (_: Exception) {}
            }
            factory.newDocumentBuilder().parse(InputSource(StringReader(xml)))
        } catch (_: Exception) {
            null
        }
    }

    private fun firstTagText(parent: org.w3c.dom.Element, tag: String): String {
        val list = parent.getElementsByTagName(tag)
        if (list.length == 0) return ""
        return list.item(0)?.textContent?.trim().orEmpty()
    }

    fun getCachedRequiredUpdate(context: Context): GitHubReleaseInfo? {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val cachedTag = prefs.getString(KEY_REQUIRED_TAG, null) ?: return null
        val cachedVersionCode = prefs.getInt(KEY_REQUIRED_VERSION_CODE, 0)
        val cachedVersionName = prefs.getString(KEY_REQUIRED_VERSION_NAME, "") ?: ""
        val cachedCommitSha = prefs.getString(KEY_REQUIRED_COMMIT_SHA, "") ?: ""

        val versionStillNewer = isRemoteVersionNewer(
            currentVersionCode = BuildConfig.VERSION_CODE,
            currentVersionName = BuildConfig.VERSION_NAME,
            remoteVersionCode = cachedVersionCode,
            remoteVersionName = cachedVersionName
        )
        val baselineSha = prefs.getString(KEY_BASELINE_COMMIT_SHA, "")?.trim().orEmpty()
        val baselineVer = prefs.getInt(KEY_BASELINE_VERSION_CODE, -1)
        val commitStillNewer = isCommitShaNewer(BuildConfig.GIT_COMMIT_SHA, cachedCommitSha) ||
            (BuildConfig.GIT_COMMIT_SHA.isBlank() &&
                cachedCommitSha.isNotBlank() &&
                baselineVer == BuildConfig.VERSION_CODE &&
                baselineSha.isNotBlank() &&
                !cachedCommitSha.equals(baselineSha, ignoreCase = true))

        if (!versionStillNewer && !commitStillNewer) {
            clearCachedUpdate(context)
            return null
        }

        return GitHubReleaseInfo(
            tagName = cachedTag,
            versionName = cachedVersionName,
            versionCode = cachedVersionCode,
            releaseTitle = prefs.getString(KEY_REQUIRED_TITLE, "MessMate $cachedTag") ?: "MessMate $cachedTag",
            releaseNotes = prefs.getString(KEY_REQUIRED_NOTES, "") ?: "",
            htmlUrl = prefs.getString(KEY_REQUIRED_HTML_URL, "")
                ?: "https://github.com/${BuildConfig.GITHUB_REPO}/releases/latest",
            publishedAt = prefs.getString(KEY_REQUIRED_PUBLISHED_AT, "") ?: "",
            apkDownloadUrl = prefs.getString(KEY_REQUIRED_APK_URL, null),
            apkFileName = prefs.getString(KEY_REQUIRED_APK_NAME, null),
            apkSizeBytes = prefs.getLong(KEY_REQUIRED_APK_SIZE, 0L),
            commitSha = cachedCommitSha,
            apkApiAssetUrl = prefs.getString(KEY_REQUIRED_APK_API_URL, null)
        )
    }

    private fun saveCachedUpdate(context: Context, release: GitHubReleaseInfo) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putInt(KEY_REQUIRED_VERSION_CODE, release.versionCode)
            .putString(KEY_REQUIRED_VERSION_NAME, release.versionName)
            .putString(KEY_REQUIRED_TAG, release.tagName)
            .putString(KEY_REQUIRED_TITLE, release.releaseTitle)
            .putString(KEY_REQUIRED_NOTES, release.releaseNotes)
            .putString(KEY_REQUIRED_HTML_URL, release.htmlUrl)
            .putString(KEY_REQUIRED_PUBLISHED_AT, release.publishedAt)
            .putString(KEY_REQUIRED_APK_URL, release.apkDownloadUrl)
            .putString(KEY_REQUIRED_APK_NAME, release.apkFileName)
            .putLong(KEY_REQUIRED_APK_SIZE, release.apkSizeBytes)
            .putString(KEY_REQUIRED_COMMIT_SHA, release.commitSha)
            .putString(KEY_REQUIRED_APK_API_URL, release.apkApiAssetUrl)
            .apply()
    }

    fun saveGitHubToken(context: Context, token: String) {
        val clean = token.trim()
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (clean.isBlank()) {
            prefs.edit().remove(KEY_GITHUB_TOKEN).apply()
        } else {
            prefs.edit().putString(KEY_GITHUB_TOKEN, clean).apply()
        }
    }

    fun getGitHubToken(context: Context): String {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val localToken = prefs.getString(KEY_GITHUB_TOKEN, "")?.trim().orEmpty()
        if (localToken.isNotBlank()) return localToken
        val buildToken = BuildConfig.GITHUB_UPDATE_TOKEN.trim()
        return if (buildToken.isNotBlank() && buildToken != TOKEN_PLACEHOLDER) buildToken else ""
    }

    internal fun hasCommitChangedSinceBaseline(context: Context, remoteCommitSha: String): Boolean {
        val cleanRemote = remoteCommitSha.trim()
        if (cleanRemote.isBlank()) return false
        if (BuildConfig.GIT_COMMIT_SHA.isNotBlank()) {
            return isCommitShaNewer(BuildConfig.GIT_COMMIT_SHA, cleanRemote)
        }
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val savedVer = prefs.getInt(KEY_BASELINE_VERSION_CODE, -1)
        val savedSha = prefs.getString(KEY_BASELINE_COMMIT_SHA, "")?.trim().orEmpty()
        if (savedVer != BuildConfig.VERSION_CODE || savedSha.isBlank()) {
            prefs.edit()
                .putInt(KEY_BASELINE_VERSION_CODE, BuildConfig.VERSION_CODE)
                .putString(KEY_BASELINE_COMMIT_SHA, cleanRemote)
                .apply()
            return false
        }
        return !cleanRemote.equals(savedSha, ignoreCase = true)
    }

    fun clearCachedUpdate(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val savedToken = prefs.getString(KEY_GITHUB_TOKEN, null)
        val savedBaselineSha = prefs.getString(KEY_BASELINE_COMMIT_SHA, null)
        val savedBaselineVer = prefs.getInt(KEY_BASELINE_VERSION_CODE, -1)
        val savedLastSeenVer = prefs.getInt(KEY_LAST_SEEN_VERSION_CODE, -1)
        prefs.edit().clear().apply()
        prefs.edit().apply {
            if (!savedToken.isNullOrBlank()) putString(KEY_GITHUB_TOKEN, savedToken)
            if (!savedBaselineSha.isNullOrBlank()) putString(KEY_BASELINE_COMMIT_SHA, savedBaselineSha)
            if (savedBaselineVer >= 0) putInt(KEY_BASELINE_VERSION_CODE, savedBaselineVer)
            if (savedLastSeenVer >= 0) putInt(KEY_LAST_SEEN_VERSION_CODE, savedLastSeenVer)
        }.apply()
    }

    /**
     * Returns true once after the app upgrades to a higher VERSION_CODE,
     * cleaning up leftover downloaded update APKs.
     */
    fun consumeJustUpdatedNotice(context: Context): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val prevVer = prefs.getInt(KEY_LAST_SEEN_VERSION_CODE, -1)
        val currentVer = BuildConfig.VERSION_CODE
        if (prevVer <= 0) {
            prefs.edit().putInt(KEY_LAST_SEEN_VERSION_CODE, currentVer).apply()
            return false
        }
        return if (currentVer > prevVer) {
            prefs.edit().putInt(KEY_LAST_SEEN_VERSION_CODE, currentVer).apply()
            clearDownloadedApks(context)
            clearCachedUpdate(context)
            true
        } else {
            false
        }
    }

    suspend fun fetchLiveDiagnostics(context: Context): Pair<UpdateCheckResult, GitHubLiveDiagnostics> =
        withContext(Dispatchers.IO) {
            val repo = BuildConfig.GITHUB_REPO.trim()
            val token = getGitHubToken(context)
            val now = System.currentTimeMillis()
            if (repo.isBlank()) {
                val diag = GitHubLiveDiagnostics(
                    checkedAtMs = now,
                    repo = repo,
                    installedVersionName = BuildConfig.VERSION_NAME,
                    installedVersionCode = BuildConfig.VERSION_CODE,
                    installedCommitSha = BuildConfig.GIT_COMMIT_SHA,
                    latestRelease = null,
                    latestCommit = null,
                    releasesHttpCode = 0,
                    commitsHttpCode = 0,
                    hasTokenConfigured = token.isNotBlank(),
                    isUpdateRequired = false,
                    statusTitleBn = "GitHub রিপো সেট করা নেই",
                    statusTitleEn = "GitHub Repo Not Configured",
                    statusDetailBn = "BuildConfig.GITHUB_REPO খালি আছে।",
                    statusDetailEn = "BuildConfig.GITHUB_REPO is empty."
                )
                return@withContext Pair(UpdateCheckResult.UpToDate(), diag)
            }

            try {
                var releaseJsonBody: String? = null
                var releasesHttpCode = 0

                executeGitHubGet("https://api.github.com/repos/$repo/releases/latest", token).use { response ->
                    releasesHttpCode = response.code
                    if (response.isSuccessful) {
                        releaseJsonBody = response.body?.string()
                    }
                }

                if (releaseJsonBody == null && (releasesHttpCode == 404 || releasesHttpCode == 401 || releasesHttpCode == 403)) {
                    executeGitHubGet("https://api.github.com/repos/$repo/releases?per_page=1", token).use { response ->
                        if (response.isSuccessful) {
                            val arrBody = response.body?.string().orEmpty()
                            releaseJsonBody = parseFirstReleaseFromArray(arrBody)
                            if (releaseJsonBody != null) releasesHttpCode = response.code
                        }
                    }
                }

                var parsedRelease: GitHubReleaseInfo? = null
                if (!releaseJsonBody.isNullOrBlank()) {
                    val (browserVerUrl, apiVerUrl) = findVersionJsonAssetUrls(releaseJsonBody!!)
                    val targetVerUrl = if (token.isNotBlank() && !apiVerUrl.isNullOrBlank()) apiVerUrl else browserVerUrl
                    val versionJsonText = if (!targetVerUrl.isNullOrBlank()) {
                        fetchSmallText(targetVerUrl, if (targetVerUrl == apiVerUrl) token else "")
                    } else null
                    parsedRelease = parseReleaseJson(releaseJsonBody!!, versionJsonText)
                }

                // Fallback to rate-limit-free GitHub Atom + download endpoints when api.github.com fails (e.g. HTTP 403)
                if (parsedRelease == null && (releasesHttpCode == 403 || releasesHttpCode == 429 || releasesHttpCode == 0)) {
                    val atomFallback = fetchReleaseFromAtomFallback(repo)
                    if (atomFallback != null) {
                        parsedRelease = atomFallback
                        releasesHttpCode = 200
                    }
                }

                val (commitHttpCode, latestCommit) = fetchLatestCommit(repo, token)

                if (parsedRelease != null) {
                    val needsUpdate = isRemoteVersionNewer(
                        currentVersionCode = BuildConfig.VERSION_CODE,
                        currentVersionName = BuildConfig.VERSION_NAME,
                        remoteVersionCode = parsedRelease.versionCode,
                        remoteVersionName = parsedRelease.versionName
                    )
                    if (needsUpdate) {
                        saveCachedUpdate(context, parsedRelease)
                        val diag = GitHubLiveDiagnostics(
                            checkedAtMs = now,
                            repo = repo,
                            installedVersionName = BuildConfig.VERSION_NAME,
                            installedVersionCode = BuildConfig.VERSION_CODE,
                            installedCommitSha = BuildConfig.GIT_COMMIT_SHA,
                            latestRelease = parsedRelease,
                            latestCommit = latestCommit,
                            releasesHttpCode = releasesHttpCode,
                            commitsHttpCode = commitHttpCode,
                            hasTokenConfigured = token.isNotBlank(),
                            isUpdateRequired = true,
                            statusTitleBn = "নতুন আপডেট পাওয়া গেছে!",
                            statusTitleEn = "New GitHub Update Found!",
                            statusDetailBn = "GitHub-এ নতুন ভার্সন ${parsedRelease.tagName} পাওয়া গেছে। অ্যাপ লক করা হবে এবং আপডেট করতে হবে।",
                            statusDetailEn = "New version ${parsedRelease.tagName} is live on GitHub. Access is locked until updated."
                        )
                        return@withContext Pair(UpdateCheckResult.UpdateRequired(parsedRelease), diag)
                    }
                }

                if (latestCommit != null && hasCommitChangedSinceBaseline(context, latestCommit.sha)) {
                    // Never point to an older/equal parsedRelease APK while CI is still building the new commit's APK.
                    val pendingRelease = GitHubReleaseInfo(
                        tagName = "commit-${latestCommit.sha.take(7)}",
                        versionName = "${BuildConfig.VERSION_NAME}+${latestCommit.sha.take(7)}",
                        versionCode = BuildConfig.VERSION_CODE + 1,
                        releaseTitle = "New GitHub Code Update",
                        releaseNotes = latestCommit.message.ifBlank { "New commit pushed to GitHub." },
                        htmlUrl = "https://github.com/$repo/releases",
                        publishedAt = latestCommit.date,
                        apkDownloadUrl = null,
                        apkFileName = null,
                        apkSizeBytes = 0L,
                        commitSha = latestCommit.sha,
                        apkApiAssetUrl = null
                    )
                    saveCachedUpdate(context, pendingRelease)
                    val diag = GitHubLiveDiagnostics(
                        checkedAtMs = now,
                        repo = repo,
                        installedVersionName = BuildConfig.VERSION_NAME,
                        installedVersionCode = BuildConfig.VERSION_CODE,
                        installedCommitSha = BuildConfig.GIT_COMMIT_SHA,
                        latestRelease = pendingRelease,
                        latestCommit = latestCommit,
                        releasesHttpCode = releasesHttpCode,
                        commitsHttpCode = commitHttpCode,
                        hasTokenConfigured = token.isNotBlank(),
                        isUpdateRequired = true,
                        statusTitleBn = "GitHub-এ নতুন Push পাওয়া গেছে!",
                        statusTitleEn = "New GitHub Push Detected!",
                        statusDetailBn = "নতুন commit (${latestCommit.sha.take(7)}) পাওয়া গেছে। আপডেট না করা পর্যন্ত অ্যাপ লক থাকবে।",
                        statusDetailEn = "New commit (${latestCommit.sha.take(7)}) detected on GitHub. Access is locked until updated."
                    )
                    return@withContext Pair(UpdateCheckResult.UpdateRequired(pendingRelease), diag)
                }

                if (latestCommit != null && parsedRelease == null) {
                    val diag = GitHubLiveDiagnostics(
                        checkedAtMs = now,
                        repo = repo,
                        installedVersionName = BuildConfig.VERSION_NAME,
                        installedVersionCode = BuildConfig.VERSION_CODE,
                        installedCommitSha = BuildConfig.GIT_COMMIT_SHA,
                        latestRelease = null,
                        latestCommit = latestCommit,
                        releasesHttpCode = releasesHttpCode,
                        commitsHttpCode = commitHttpCode,
                        hasTokenConfigured = token.isNotBlank(),
                        isUpdateRequired = false,
                        statusTitleBn = "কোড Push হয়েছে, APK Release নেই",
                        statusTitleEn = "Commit Found, No APK Release Yet",
                        statusDetailBn = "GitHub-এ সর্বশেষ commit (${latestCommit.sha.take(7)}) দেখা যাচ্ছে, তবে এখনো কোনো Release APK পাবলিশ হয়নি। GitHub Actions ট্যাবে বিল্ড স্ট্যাটাস দেখুন।",
                        statusDetailEn = "Latest commit (${latestCommit.sha.take(7)}) found on GitHub, but no Release APK is published yet. Check GitHub Actions."
                    )
                    return@withContext Pair(
                        UpdateCheckResult.NoReleasePublishedYet(latestCommit.sha.take(7), latestCommit.message),
                        diag
                    )
                }

                if (releasesHttpCode == 404 && commitHttpCode == 404) {
                    val cached = getCachedRequiredUpdate(context)
                    val diag = GitHubLiveDiagnostics(
                        checkedAtMs = now,
                        repo = repo,
                        installedVersionName = BuildConfig.VERSION_NAME,
                        installedVersionCode = BuildConfig.VERSION_CODE,
                        installedCommitSha = BuildConfig.GIT_COMMIT_SHA,
                        latestRelease = cached,
                        latestCommit = null,
                        releasesHttpCode = releasesHttpCode,
                        commitsHttpCode = commitHttpCode,
                        hasTokenConfigured = token.isNotBlank(),
                        isUpdateRequired = cached != null,
                        statusTitleBn = "GitHub রিপোজিটরি Private বা 404",
                        statusTitleEn = "GitHub Repo Private or 404",
                        statusDetailBn = "GitHub API থেকে 404 এসেছে। আপনার GitHub repo যদি Private হয়, তবে নিচে Read-Only GitHub Token দিন অথবা repo-টি Public করুন।",
                        statusDetailEn = "GitHub API returned 404. If your repo is Private, enter a read-only GitHub Token below or make the repo Public."
                    )
                    val res = if (cached != null) {
                        UpdateCheckResult.UpdateRequired(cached)
                    } else {
                        UpdateCheckResult.CheckFailed("GitHub HTTP 404", isRepoPrivateOrMissing = true)
                    }
                    return@withContext Pair(res, diag)
                }

                if (parsedRelease != null) {
                    clearCachedUpdate(context)
                    val diag = GitHubLiveDiagnostics(
                        checkedAtMs = now,
                        repo = repo,
                        installedVersionName = BuildConfig.VERSION_NAME,
                        installedVersionCode = BuildConfig.VERSION_CODE,
                        installedCommitSha = BuildConfig.GIT_COMMIT_SHA,
                        latestRelease = parsedRelease,
                        latestCommit = latestCommit,
                        releasesHttpCode = releasesHttpCode,
                        commitsHttpCode = commitHttpCode,
                        hasTokenConfigured = token.isNotBlank(),
                        isUpdateRequired = false,
                        statusTitleBn = "অ্যাপটি সর্বশেষ ভার্সনে আছে",
                        statusTitleEn = "App Is Up to Date",
                        statusDetailBn = "বর্তমান ভার্সন v${BuildConfig.VERSION_NAME} (#${BuildConfig.VERSION_CODE}) এবং GitHub সর্বশেষ রিলিজ ${parsedRelease.tagName} সমান বা আপডেটেড।",
                        statusDetailEn = "Installed v${BuildConfig.VERSION_NAME} (#${BuildConfig.VERSION_CODE}) matches GitHub latest release ${parsedRelease.tagName}."
                    )
                    return@withContext Pair(UpdateCheckResult.UpToDate(parsedRelease.versionName), diag)
                }

                val cached = getCachedRequiredUpdate(context)
                val diag = GitHubLiveDiagnostics(
                    checkedAtMs = now,
                    repo = repo,
                    installedVersionName = BuildConfig.VERSION_NAME,
                    installedVersionCode = BuildConfig.VERSION_CODE,
                    installedCommitSha = BuildConfig.GIT_COMMIT_SHA,
                    latestRelease = cached,
                    latestCommit = latestCommit,
                    releasesHttpCode = releasesHttpCode,
                    commitsHttpCode = commitHttpCode,
                    hasTokenConfigured = token.isNotBlank(),
                    isUpdateRequired = cached != null,
                    statusTitleBn = "GitHub যাচাই ব্যর্থ (HTTP $releasesHttpCode)",
                    statusTitleEn = "GitHub Check Failed (HTTP $releasesHttpCode)",
                    statusDetailBn = "সার্ভার থেকে HTTP $releasesHttpCode / $commitHttpCode উত্তর এসেছে।",
                    statusDetailEn = "Received HTTP $releasesHttpCode / $commitHttpCode from GitHub."
                )
                val res = if (cached != null) {
                    UpdateCheckResult.UpdateRequired(cached)
                } else {
                    UpdateCheckResult.CheckFailed("GitHub HTTP $releasesHttpCode")
                }
                Pair(res, diag)
            } catch (e: Exception) {
                Log.w(TAG, "fetchLiveDiagnostics failed: ${e.message}")
                val cached = getCachedRequiredUpdate(context)
                val diag = GitHubLiveDiagnostics(
                    checkedAtMs = now,
                    repo = repo,
                    installedVersionName = BuildConfig.VERSION_NAME,
                    installedVersionCode = BuildConfig.VERSION_CODE,
                    installedCommitSha = BuildConfig.GIT_COMMIT_SHA,
                    latestRelease = cached,
                    latestCommit = null,
                    releasesHttpCode = 0,
                    commitsHttpCode = 0,
                    hasTokenConfigured = token.isNotBlank(),
                    isUpdateRequired = cached != null,
                    statusTitleBn = "ইন্টারনেট বা সংযোগ সমস্যা",
                    statusTitleEn = "Network / Connection Error",
                    statusDetailBn = e.localizedMessage ?: "GitHub-এর সাথে সংযোগ পাওয়া যায়নি।",
                    statusDetailEn = e.localizedMessage ?: "Could not reach GitHub."
                )
                val res = if (cached != null) {
                    UpdateCheckResult.UpdateRequired(cached)
                } else {
                    UpdateCheckResult.CheckFailed(e.localizedMessage ?: "Network error")
                }
                Pair(res, diag)
            }
        }

    suspend fun checkForUpdate(context: Context): UpdateCheckResult {
        return fetchLiveDiagnostics(context).first
    }

    private fun executeGitHubGet(url: String, token: String = ""): okhttp3.Response {
        val builder = Request.Builder()
            .url(url)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "MessMate-Android/${BuildConfig.VERSION_NAME}")
            .header("Cache-Control", "no-cache, no-store")
            .header("Pragma", "no-cache")
        if (token.isNotBlank()) {
            builder.header("Authorization", "Bearer $token")
        }
        return apiClient.newCall(builder.build()).execute()
    }

    private fun fetchLatestCommit(repo: String, token: String = ""): Pair<Int, GitHubCommitSummary?> {
        return try {
            executeGitHubGet("https://api.github.com/repos/$repo/commits?per_page=1", token).use { response ->
                val code = response.code
                val summary = if (response.isSuccessful) {
                    parseLatestCommitJson(response.body?.string().orEmpty())
                } else null
                if (summary != null) {
                    return Pair(code, summary)
                }
                if (code == 403 || code == 429 || code == 0) {
                    val atomXml = fetchSmallText("https://github.com/$repo/commits.atom")
                    val atomCommit = if (!atomXml.isNullOrBlank()) parseCommitAtomXml(atomXml, repo) else null
                    if (atomCommit != null) return Pair(200, atomCommit)
                }
                Pair(code, summary)
            }
        } catch (_: Exception) {
            val atomXml = fetchSmallText("https://github.com/$repo/commits.atom")
            val atomCommit = if (!atomXml.isNullOrBlank()) parseCommitAtomXml(atomXml, repo) else null
            if (atomCommit != null) Pair(200, atomCommit) else Pair(0, null)
        }
    }

    private fun fetchReleaseFromAtomFallback(repo: String): GitHubReleaseInfo? {
        return try {
            val atomXml = fetchSmallText("https://github.com/$repo/releases.atom") ?: return null
            val initial = parseReleaseAtomXml(atomXml, repo) ?: return null
            val versionJson = fetchSmallText("https://github.com/$repo/releases/download/${initial.tagName}/version.json")
            val refined = parseReleaseAtomXml(atomXml, repo, versionJson) ?: initial
            val releaseApkUrl = "https://github.com/$repo/releases/download/${refined.tagName}/app-release.apk"
            val debugApkUrl = "https://github.com/$repo/releases/download/${refined.tagName}/app-debug.apk"
            val resolvedApk = when {
                checkUrlExists(releaseApkUrl) -> Pair(releaseApkUrl, "app-release.apk")
                checkUrlExists(debugApkUrl) -> Pair(debugApkUrl, "app-debug.apk")
                else -> Pair(null, null)
            }
            refined.copy(
                apkDownloadUrl = resolvedApk.first,
                apkFileName = resolvedApk.second
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun checkUrlExists(url: String): Boolean {
        return try {
            val req = Request.Builder()
                .url(url)
                .head()
                .header("User-Agent", "MessMate-Android/${BuildConfig.VERSION_NAME}")
                .header("Cache-Control", "no-cache, no-store")
                .header("Pragma", "no-cache")
                .build()
            apiClient.newCall(req).execute().use { it.isSuccessful }
        } catch (_: Exception) {
            false
        }
    }

    private fun fetchSmallText(url: String, token: String = ""): String? {
        return try {
            val builder = Request.Builder()
                .url(url)
                .header("User-Agent", "MessMate-Android/${BuildConfig.VERSION_NAME}")
                .header("Cache-Control", "no-cache, no-store")
                .header("Pragma", "no-cache")
            if (token.isNotBlank()) {
                builder.header("Authorization", "Bearer $token")
                builder.header("Accept", "application/octet-stream")
            }
            apiClient.newCall(builder.build()).execute().use { resp ->
                if (resp.isSuccessful) resp.body?.string() else null
            }
        } catch (_: Exception) {
            null
        }
    }

    fun getDownloadedApkIfReady(context: Context, release: GitHubReleaseInfo): File? {
        if (release.apkDownloadUrl.isNullOrBlank()) return null
        val updatesDir = File(context.cacheDir, "updates")
        val target = File(updatesDir, "messmate-${release.versionName}.apk")
        if (!target.exists() || target.length() <= 1024 || !isValidApkHeader(target)) {
            return null
        }
        if (release.apkSizeBytes > 0L && target.length() != release.apkSizeBytes) {
            target.delete()
            return null
        }
        return when (verifyApkForInstall(context, target, release)) {
            ApkInstallCheck.Ready -> target
            ApkInstallCheck.StaleOrInvalid,
            ApkInstallCheck.SignatureMismatch -> {
                target.delete()
                null
            }
        }
    }

    fun clearDownloadedApks(context: Context) {
        try {
            val updatesDir = File(context.cacheDir, "updates")
            updatesDir.listFiles()?.forEach { file ->
                if (file.name.endsWith(".apk") || file.name.endsWith(".tmp")) {
                    file.delete()
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to clear downloaded APKs: ${e.message}")
        }
    }

    internal fun isArchiveVersionAcceptable(
        archiveVersionCode: Long,
        installedVersionCode: Long,
        expectedReleaseVersionCode: Int
    ): Boolean {
        if (archiveVersionCode <= 0L) return false
        if (archiveVersionCode < installedVersionCode) return false
        if (expectedReleaseVersionCode > 0 && archiveVersionCode < expectedReleaseVersionCode.toLong()) {
            return false
        }
        return true
    }

    internal fun doSigningDigestsMatch(
        installedDigests: Set<String>,
        archiveDigests: Set<String>
    ): Boolean {
        if (installedDigests.isEmpty() || archiveDigests.isEmpty()) return true
        return installedDigests.any { it in archiveDigests }
    }

    @Suppress("DEPRECATION")
    fun verifyApkForInstall(
        context: Context,
        apkFile: File,
        expectedRelease: GitHubReleaseInfo? = null
    ): ApkInstallCheck {
        if (!apkFile.exists() || apkFile.length() <= 1024 || !isValidApkHeader(apkFile)) {
            return ApkInstallCheck.StaleOrInvalid
        }
        return try {
            val pm = context.packageManager
            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                PackageManager.GET_SIGNING_CERTIFICATES
            } else {
                PackageManager.GET_SIGNATURES
            }
            val archiveInfo = pm.getPackageArchiveInfo(apkFile.absolutePath, flags)
                ?: return ApkInstallCheck.StaleOrInvalid

            if (!archiveInfo.packageName.isNullOrBlank() && archiveInfo.packageName != context.packageName) {
                Log.w(TAG, "Archive package mismatch: ${archiveInfo.packageName} vs ${context.packageName}")
                return ApkInstallCheck.StaleOrInvalid
            }

            val archiveVersionCode = PackageInfoCompat.getLongVersionCode(archiveInfo)
            val installedInfo = pm.getPackageInfo(context.packageName, flags)
            val installedVersionCode = PackageInfoCompat.getLongVersionCode(installedInfo)

            if (!isArchiveVersionAcceptable(
                    archiveVersionCode = archiveVersionCode,
                    installedVersionCode = installedVersionCode,
                    expectedReleaseVersionCode = expectedRelease?.versionCode ?: 0
                )
            ) {
                Log.w(TAG, "Stale APK rejected: archiveVer=$archiveVersionCode installedVer=$installedVersionCode expectedVer=${expectedRelease?.versionCode}")
                return ApkInstallCheck.StaleOrInvalid
            }

            val installedDigests = extractSigningDigests(installedInfo)
            val archiveDigests = extractSigningDigests(archiveInfo)
            if (!doSigningDigestsMatch(installedDigests, archiveDigests)) {
                Log.w(TAG, "APK signature mismatch! installed=$installedDigests archive=$archiveDigests")
                return ApkInstallCheck.SignatureMismatch
            }

            ApkInstallCheck.Ready
        } catch (e: Exception) {
            Log.w(TAG, "verifyApkForInstall error (falling back to Ready): ${e.message}")
            ApkInstallCheck.Ready
        }
    }

    @Suppress("DEPRECATION")
    private fun extractSigningDigests(packageInfo: PackageInfo): Set<String> {
        val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            packageInfo.signingInfo?.let { info ->
                if (info.hasMultipleSigners()) info.apkContentsSigners else info.signingCertificateHistory
            }
        } else {
            packageInfo.signatures
        } ?: return emptySet()

        val md = MessageDigest.getInstance("SHA-256")
        return signatures.mapNotNull { sig ->
            try {
                md.digest(sig.toByteArray()).joinToString(":") { "%02X".format(it) }
            } catch (_: Exception) {
                null
            }
        }.toSet()
    }

    private fun isValidApkHeader(file: File): Boolean {
        return try {
            file.inputStream().use { input ->
                val b0 = input.read()
                val b1 = input.read()
                b0 == 'P'.code && b1 == 'K'.code
            }
        } catch (_: Exception) {
            false
        }
    }

    suspend fun downloadApk(
        context: Context,
        release: GitHubReleaseInfo,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        val token = getGitHubToken(context)
        val useApiAsset = token.isNotBlank() && !release.apkApiAssetUrl.isNullOrBlank()
        val downloadUrl = if (useApiAsset) release.apkApiAssetUrl else release.apkDownloadUrl
        if (downloadUrl.isNullOrBlank()) {
            return@withContext Result.failure(IllegalStateException("APK asset missing in release"))
        }

        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        clearDownloadedApks(context)

        val tempFile = File(updatesDir, "messmate-${release.versionName}.apk.tmp")
        val finalFile = File(updatesDir, "messmate-${release.versionName}.apk")

        try {
            val reqBuilder = Request.Builder()
                .url(downloadUrl)
                .header("User-Agent", "MessMate-Android/${BuildConfig.VERSION_NAME}")
            if (useApiAsset) {
                reqBuilder.header("Authorization", "Bearer $token")
                reqBuilder.header("Accept", "application/octet-stream")
            }
            val request = reqBuilder.build()

            downloadClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("Download failed (HTTP ${response.code})")
                    )
                }

                val body = response.body
                    ?: return@withContext Result.failure(IllegalStateException("Empty download body"))

                val totalBytes = if (body.contentLength() > 0) body.contentLength() else release.apkSizeBytes
                var downloaded = 0L

                body.byteStream().use { input ->
                    FileOutputStream(tempFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            onProgress(downloaded, totalBytes)
                        }
                        output.flush()
                    }
                }

                if (!isValidApkHeader(tempFile)) {
                    tempFile.delete()
                    return@withContext Result.failure(IllegalStateException("Downloaded file is not a valid APK"))
                }

                if (finalFile.exists()) finalFile.delete()
                if (!tempFile.renameTo(finalFile)) {
                    tempFile.copyTo(finalFile, overwrite = true)
                    tempFile.delete()
                }

                Result.success(finalFile)
            }
        } catch (e: Exception) {
            tempFile.delete()
            Log.e(TAG, "APK download error", e)
            Result.failure(e)
        }
    }

    fun canInstallPackages(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun openUnknownSourcesSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    fun onPackageInstallerCallback(
        context: Context,
        status: Int,
        statusMessage: String,
        confirmIntent: Intent?
    ) {
        val eventId = System.nanoTime()
        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                if (confirmIntent != null) {
                    _installEvents.value = InstallSessionEvent.PendingUserAction(eventId, confirmIntent)
                } else {
                    _installEvents.value = InstallSessionEvent.Failure(
                        eventId = eventId,
                        status = status,
                        message = "System installer confirmation intent missing."
                    )
                }
            }
            PackageInstaller.STATUS_SUCCESS -> {
                clearDownloadedApks(context)
                _installEvents.value = InstallSessionEvent.Success(eventId)
            }
            PackageInstaller.STATUS_FAILURE_ABORTED -> {
                _installEvents.value = InstallSessionEvent.Failure(
                    eventId = eventId,
                    status = status,
                    message = statusMessage.ifBlank { "Installation cancelled by user." },
                    isCancelled = true
                )
            }
            PackageInstaller.STATUS_FAILURE_CONFLICT -> {
                clearDownloadedApks(context)
                _installEvents.value = InstallSessionEvent.Failure(
                    eventId = eventId,
                    status = status,
                    message = statusMessage.ifBlank { "Package signature conflict with existing install." },
                    isSignatureConflict = true
                )
            }
            else -> {
                val isSigConflict = statusMessage.contains("INSTALL_FAILED_UPDATE_INCOMPATIBLE", ignoreCase = true) ||
                    statusMessage.contains("signatures", ignoreCase = true) ||
                    statusMessage.contains("conflict", ignoreCase = true)
                clearDownloadedApks(context)
                _installEvents.value = InstallSessionEvent.Failure(
                    eventId = eventId,
                    status = status,
                    message = statusMessage.ifBlank { "Installation failed (code $status)." },
                    isSignatureConflict = isSigConflict
                )
            }
        }
    }

    fun clearInstallEvent() {
        _installEvents.value = null
    }

    suspend fun startPackageInstallerSession(
        context: Context,
        apkFile: File,
        expectedRelease: GitHubReleaseInfo? = null
    ): ApkLaunchResult = withContext(Dispatchers.IO) {
        when (verifyApkForInstall(context, apkFile, expectedRelease)) {
            ApkInstallCheck.SignatureMismatch -> {
                clearDownloadedApks(context)
                return@withContext ApkLaunchResult.SignatureMismatch
            }
            ApkInstallCheck.StaleOrInvalid -> {
                clearDownloadedApks(context)
                return@withContext ApkLaunchResult.InvalidOrStaleApk
            }
            ApkInstallCheck.Ready -> Unit
        }

        _installEvents.value = null
        val appContext = context.applicationContext
        var session: PackageInstaller.Session? = null
        try {
            val packageInstaller = appContext.packageManager.packageInstaller
            val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
                setAppPackageName(appContext.packageName)
                setSize(apkFile.length())
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
                }
            }
            val sessionId = packageInstaller.createSession(params)
            session = packageInstaller.openSession(sessionId)

            session.openWrite("messmate_update.apk", 0, apkFile.length()).use { out ->
                FileInputStream(apkFile).use { input ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        out.write(buffer, 0, read)
                    }
                    session.fsync(out)
                }
            }

            val callbackIntent = Intent(appContext, UpdateInstallReceiver::class.java).apply {
                action = "${appContext.packageName}.ACTION_UPDATE_INSTALL_STATUS"
            }
            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            } else {
                PendingIntent.FLAG_UPDATE_CURRENT
            }
            val pendingIntent = PendingIntent.getBroadcast(appContext, sessionId, callbackIntent, flags)
            session.commit(pendingIntent.intentSender)
            ApkLaunchResult.SessionStarted
        } catch (e: Exception) {
            Log.w(TAG, "PackageInstaller session failed, falling back to ACTION_VIEW: ${e.message}")
            try {
                session?.abandon()
            } catch (_: Exception) {
            }
            val fallbackOk = launchApkInstaller(context, apkFile)
            if (fallbackOk) {
                ApkLaunchResult.OpenedFallbackInstaller
            } else {
                ApkLaunchResult.Error(e.localizedMessage ?: "Failed to launch installer")
            }
        }
    }

    fun launchApkInstaller(context: Context, apkFile: File): Boolean {
        return try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.provider",
                apkFile
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to launch APK installer", e)
            false
        }
    }

    fun openReleaseInBrowser(context: Context, htmlUrl: String) {
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(htmlUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to open browser for release URL", e)
        }
    }
}
