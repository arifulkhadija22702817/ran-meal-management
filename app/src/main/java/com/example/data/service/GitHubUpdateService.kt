package com.example.data.service

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.core.content.FileProvider
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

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
    val apkSizeBytes: Long
)

sealed interface UpdateCheckResult {
    data object UpToDate : UpdateCheckResult
    data class UpdateRequired(val release: GitHubReleaseInfo) : UpdateCheckResult
    data class CheckFailed(val message: String) : UpdateCheckResult
}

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
        // Matches CI tag format like 1.0.42 -> 42
        val parts = clean.split(".")
        if (parts.size >= 3) {
            val patch = parts[2].takeWhile { it.isDigit() }.toIntOrNull()
            if (patch != null && patch > 0) return patch
        }
        // Matches single-integer tags like v42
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

    internal fun findVersionJsonAssetUrl(releaseJson: String): String? {
        return try {
            val json = JSONObject(releaseJson)
            val assets = json.optJSONArray("assets") ?: return null
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val name = asset.optString("name", "")
                if (name.equals("version.json", ignoreCase = true)) {
                    val url = asset.optString("browser_download_url", "")
                    if (url.isNotBlank()) return url
                }
            }
            null
        } catch (_: Exception) {
            null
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
            var apkName: String? = null
            var apkSize = 0L

            val assets = json.optJSONArray("assets")
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val name = asset.optString("name", "")
                    val url = asset.optString("browser_download_url", "")
                    if (name.endsWith(".apk", ignoreCase = true) && url.isNotBlank()) {
                        // Prefer release APK if multiple APKs are attached
                        if (apkUrl == null || name.contains("release", ignoreCase = true)) {
                            apkUrl = url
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
                apkSizeBytes = apkSize
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to parse GitHub release JSON", e)
            null
        }
    }

    fun getCachedRequiredUpdate(context: Context): GitHubReleaseInfo? {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val cachedTag = prefs.getString(KEY_REQUIRED_TAG, null) ?: return null
        val cachedVersionCode = prefs.getInt(KEY_REQUIRED_VERSION_CODE, 0)
        val cachedVersionName = prefs.getString(KEY_REQUIRED_VERSION_NAME, "") ?: ""

        val stillNeedsUpdate = isRemoteVersionNewer(
            currentVersionCode = BuildConfig.VERSION_CODE,
            currentVersionName = BuildConfig.VERSION_NAME,
            remoteVersionCode = cachedVersionCode,
            remoteVersionName = cachedVersionName
        )
        if (!stillNeedsUpdate) {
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
            apkSizeBytes = prefs.getLong(KEY_REQUIRED_APK_SIZE, 0L)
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
            .apply()
    }

    fun clearCachedUpdate(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().clear().apply()
    }

    suspend fun checkForUpdate(context: Context): UpdateCheckResult = withContext(Dispatchers.IO) {
        val repo = BuildConfig.GITHUB_REPO.trim()
        if (repo.isBlank()) {
            return@withContext UpdateCheckResult.UpToDate
        }

        val url = "https://api.github.com/repos/$repo/releases/latest"
        try {
            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "MessMate-Android/${BuildConfig.VERSION_NAME}")
                .header("Cache-Control", "no-cache")
                .build()

            apiClient.newCall(request).execute().use { response ->
                if (response.code == 404) {
                    // No releases published yet on GitHub
                    clearCachedUpdate(context)
                    return@withContext UpdateCheckResult.UpToDate
                }
                if (!response.isSuccessful) {
                    val cached = getCachedRequiredUpdate(context)
                    return@withContext if (cached != null) {
                        UpdateCheckResult.UpdateRequired(cached)
                    } else {
                        UpdateCheckResult.CheckFailed("GitHub HTTP ${response.code}")
                    }
                }

                val body = response.body?.string().orEmpty()
                val versionJsonUrl = findVersionJsonAssetUrl(body)
                val versionJsonText = if (!versionJsonUrl.isNullOrBlank()) {
                    fetchSmallText(versionJsonUrl)
                } else null

                val release = parseReleaseJson(body, versionJsonText)
                if (release == null) {
                    clearCachedUpdate(context)
                    return@withContext UpdateCheckResult.UpToDate
                }

                val needsUpdate = isRemoteVersionNewer(
                    currentVersionCode = BuildConfig.VERSION_CODE,
                    currentVersionName = BuildConfig.VERSION_NAME,
                    remoteVersionCode = release.versionCode,
                    remoteVersionName = release.versionName
                )

                if (needsUpdate) {
                    saveCachedUpdate(context, release)
                    UpdateCheckResult.UpdateRequired(release)
                } else {
                    clearCachedUpdate(context)
                    UpdateCheckResult.UpToDate
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "GitHub update check failed: ${e.message}")
            val cached = getCachedRequiredUpdate(context)
            if (cached != null) {
                UpdateCheckResult.UpdateRequired(cached)
            } else {
                UpdateCheckResult.CheckFailed(e.localizedMessage ?: "Network error")
            }
        }
    }

    private fun fetchSmallText(url: String): String? {
        return try {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "MessMate-Android/${BuildConfig.VERSION_NAME}")
                .build()
            apiClient.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) resp.body?.string() else null
            }
        } catch (_: Exception) {
            null
        }
    }

    fun getDownloadedApkIfReady(context: Context, release: GitHubReleaseInfo): File? {
        val updatesDir = File(context.cacheDir, "updates")
        val target = File(updatesDir, "messmate-${release.versionName}.apk")
        return if (target.exists() && target.length() > 1024 && isValidApkHeader(target)) {
            if (release.apkSizeBytes <= 0L || target.length() == release.apkSizeBytes) target else null
        } else {
            null
        }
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
        val downloadUrl = release.apkDownloadUrl
            ?: return@withContext Result.failure(IllegalStateException("APK asset missing in release"))

        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        // Clean previous update APK files
        updatesDir.listFiles()?.forEach { file ->
            if (file.name.endsWith(".apk") || file.name.endsWith(".tmp")) {
                file.delete()
            }
        }

        val tempFile = File(updatesDir, "messmate-${release.versionName}.apk.tmp")
        val finalFile = File(updatesDir, "messmate-${release.versionName}.apk")

        try {
            val request = Request.Builder()
                .url(downloadUrl)
                .header("User-Agent", "MessMate-Android/${BuildConfig.VERSION_NAME}")
                .build()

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
