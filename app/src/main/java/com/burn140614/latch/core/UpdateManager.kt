package com.burn140614.latch.core

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import com.burn140614.latch.BuildConfig
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

data class UpdateInfo(
    val versionName: String,
    val releaseUrl: String,
    val apkName: String,
    val apkUrl: String,
    val sizeBytes: Long,
    val sha256: String?
)

sealed interface UpdateCheckResult {
    data object UpToDate : UpdateCheckResult
    data class Available(val update: UpdateInfo) : UpdateCheckResult
    data class Failed(val message: String) : UpdateCheckResult
}

object UpdateManager {
    private const val REPO = "burn140614/Latch"
    private const val LATEST_URL = "https://api.github.com/repos/$REPO/releases/latest"
    private const val CONNECT_TIMEOUT_MS = 10_000
    private const val READ_TIMEOUT_MS = 10_000

    fun checkForUpdate(currentVersion: String = BuildConfig.VERSION_NAME): UpdateCheckResult {
        return try {
            val json = JSONObject(httpGet(LATEST_URL, "application/vnd.github+json"))
            if (json.optBoolean("draft", false) || json.optBoolean("prerelease", false)) {
                return UpdateCheckResult.UpToDate
            }
            val remoteVersion = normalizeVersion(json.optString("tag_name"))
            if (remoteVersion.isEmpty()) {
                return UpdateCheckResult.Failed("GitHub returned a release without a version.")
            }
            if (compareVersions(remoteVersion, currentVersion) <= 0) {
                return UpdateCheckResult.UpToDate
            }
            val assets = json.optJSONArray("assets")
            val preferred = "latch-$remoteVersion.apk"
            var apkName: String? = null
            var apkUrl: String? = null
            var size = 0L
            var sha256: String? = null
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val name = asset.optString("name")
                    if (name == preferred || (apkName == null && name.endsWith(".apk", ignoreCase = true))) {
                        apkName = name
                        apkUrl = asset.optString("browser_download_url")
                        size = asset.optLong("size", 0L)
                        sha256 = asset.optString("digest")
                            .takeIf { it.startsWith("sha256:") }
                            ?.removePrefix("sha256:")
                            ?.takeIf { it.length == 64 }
                        if (name == preferred) break
                    }
                }
            }
            val assetName = apkName
            val assetUrl = apkUrl
            if (assetName.isNullOrBlank() || assetUrl.isNullOrBlank()) {
                return UpdateCheckResult.Failed("The latest release has no APK file.")
            }
            UpdateCheckResult.Available(
                UpdateInfo(
                    versionName = remoteVersion,
                    releaseUrl = json.optString("html_url"),
                    apkName = assetName,
                    apkUrl = assetUrl,
                    sizeBytes = size,
                    sha256 = sha256
                )
            )
        } catch (t: Throwable) {
            UpdateCheckResult.Failed("Could not check for updates. Check your internet connection and try again.")
        }
    }

    fun normalizeVersion(raw: String): String {
        var value = raw.trim()
        if (value.startsWith("v", ignoreCase = true)) value = value.substring(1)
        val end = value.indexOfFirst { !(it.isDigit() || it == '.') }
        if (end >= 0) value = value.substring(0, end)
        return value.trim('.')
    }

    fun compareVersions(a: String, b: String): Int {
        val left = normalizeVersion(a).split('.').map { it.toIntOrNull() ?: 0 }
        val right = normalizeVersion(b).split('.').map { it.toIntOrNull() ?: 0 }
        val length = maxOf(left.size, right.size)
        for (i in 0 until length) {
            val x = left.getOrElse(i) { 0 }
            val y = right.getOrElse(i) { 0 }
            if (x != y) return x.compareTo(y)
        }
        return 0
    }

    private fun httpGet(url: String, accept: String): String {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            setRequestProperty("Accept", accept)
            setRequestProperty("User-Agent", "Latch/${BuildConfig.VERSION_NAME}")
            instanceFollowRedirects = true
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) throw IllegalStateException("HTTP $code")
            return conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    fun updateFile(context: Context, update: UpdateInfo): File {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        return File(dir, update.apkName)
    }

    /** Downloads the release APK into the app cache and returns the saved file. */
    fun downloadApk(context: Context, update: UpdateInfo, onProgress: (Int) -> Unit): File {
        val target = updateFile(context, update)
        if (target.exists() && matches(target, update)) {
            onProgress(100)
            return target
        }
        val temp = File(target.parentFile, target.name + ".part")
        if (temp.exists()) temp.delete()
        var conn: HttpURLConnection? = null
        try {
            var url = update.apkUrl
            var redirects = 0
            while (true) {
                conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = CONNECT_TIMEOUT_MS
                    readTimeout = 30_000
                    setRequestProperty("User-Agent", "Latch/${BuildConfig.VERSION_NAME}")
                    setRequestProperty("Accept", "application/octet-stream")
                    instanceFollowRedirects = false
                }
                val code = conn.responseCode
                if (code in 300..399) {
                    val location = conn.getHeaderField("Location")
                    conn.disconnect()
                    if (location.isNullOrBlank() || redirects >= 5) {
                        throw IllegalStateException("Download redirect failed")
                    }
                    url = URL(URL(url), location).toString()
                    redirects++
                    continue
                }
                if (code !in 200..299) throw IllegalStateException("Download failed (HTTP $code)")
                break
            }
            val total = conn!!.contentLengthLong.takeIf { it > 0 } ?: update.sizeBytes
            conn!!.inputStream.use { input ->
                temp.outputStream().use { output ->
                    val buffer = ByteArray(16 * 1024)
                    var copied = 0L
                    var lastPercent = -1
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        copied += read
                        if (total > 0) {
                            val percent = ((copied * 100L) / total).toInt().coerceIn(0, 100)
                            if (percent != lastPercent) {
                                lastPercent = percent
                                onProgress(percent)
                            }
                        }
                    }
                    output.flush()
                }
            }
            if (!update.sha256.isNullOrBlank() && !sha256(temp).equals(update.sha256, ignoreCase = true)) {
                throw IllegalStateException("Checksum mismatch")
            }
            if (target.exists()) target.delete()
            if (!temp.renameTo(target)) throw IllegalStateException("Could not save the update file")
            onProgress(100)
            return target
        } catch (t: Throwable) {
            temp.delete()
            throw t
        } finally {
            conn?.disconnect()
        }
    }

    private fun matches(file: File, update: UpdateInfo): Boolean {
        if (update.sizeBytes > 0 && file.length() != update.sizeBytes) return false
        val expected = update.sha256
        if (!expected.isNullOrBlank()) return sha256(file).equals(expected, ignoreCase = true)
        return update.sizeBytes > 0
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(16 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    fun canInstallPackages(context: Context): Boolean =
        context.packageManager.canRequestPackageInstalls()

    fun openInstallPermissionSettings(context: Context) {
        runCatching {
            context.startActivity(
                Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    fun installApk(context: Context, file: File): Boolean {
        return try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            context.startActivity(intent)
            true
        } catch (t: Throwable) {
            false
        }
    }
}
