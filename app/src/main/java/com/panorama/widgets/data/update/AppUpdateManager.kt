package com.panorama.widgets.data.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.panorama.widgets.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class AvailableAppUpdate(
    val versionName: String,
    val versionCode: Int,
    val apkUrl: String,
    val releaseNotes: String,
    val source: String
)

sealed class UpdateCheckResult {
    data class UpdateAvailable(val update: AvailableAppUpdate) : UpdateCheckResult()
    data class UpToDate(val currentVersion: String) : UpdateCheckResult()
    data class Error(val message: String) : UpdateCheckResult()
}

sealed class DownloadInstallResult {
    data object InstallerOpened : DownloadInstallResult()
    data class NeedsInstallPermission(val apkFile: File) : DownloadInstallResult()
    data class Error(val message: String) : DownloadInstallResult()
}

/**
 * Busca actualizaciones en GitHub (Releases + version.json de panorama-000),
 * descarga el APK en caché y abre el instalador de Android.
 */
object AppUpdateManager {

    private const val GITHUB_OWNER = "Adrian1-T"
    private const val GITHUB_REPO = "panorama-000"
    private const val RELEASES_LATEST_URL =
        "https://api.github.com/repos/$GITHUB_OWNER/$GITHUB_REPO/releases/latest"
    private const val RAW_VERSION_URL_BASE =
        "https://raw.githubusercontent.com/$GITHUB_OWNER/$GITHUB_REPO/main/version.json"
    private const val DEFAULT_APK_URL =
        "https://github.com/$GITHUB_OWNER/$GITHUB_REPO/raw/main/apk/PanOrama-debug.apk"

    suspend fun checkForUpdate(): UpdateCheckResult = withContext(Dispatchers.IO) {
        val candidates = mutableListOf<AvailableAppUpdate>()
        var anyReachable = false

        // 1) Revisar GitHub Releases (latest)
        runCatching {
            val res = httpGetString(RELEASES_LATEST_URL, accept = "application/vnd.github+json")
            if (res.code in 200..299 && res.body.isNotBlank()) {
                anyReachable = true
                val obj = JSONObject(res.body)
                if (!obj.optBoolean("draft", false)) {
                    val tagName = obj.optString("tag_name").ifBlank { obj.optString("name") }
                    val assets = obj.optJSONArray("assets")
                    var apkAssetUrl: String? = null
                    if (assets != null) {
                        for (i in 0 until assets.length()) {
                            val asset = assets.optJSONObject(i) ?: continue
                            val name = asset.optString("name")
                            val url = asset.optString("browser_download_url")
                            if (name.endsWith(".apk", ignoreCase = true) && url.isNotBlank()) {
                                apkAssetUrl = url
                                break
                            }
                        }
                    }
                    if (!apkAssetUrl.isNullOrBlank() && tagName.isNotBlank()) {
                        candidates += AvailableAppUpdate(
                            versionName = normalizeVersion(tagName),
                            versionCode = parseVersionCodeHint(tagName, obj.optString("body")),
                            apkUrl = apkAssetUrl,
                            releaseNotes = obj.optString("body").trim(),
                            source = "GitHub Release"
                        )
                    }
                }
            } else if (res.code == 404) {
                anyReachable = true
            }
        }

        // 2) Revisar version.json en rama main (ideal cuando se sube APK por git push)
        runCatching {
            val url = "$RAW_VERSION_URL_BASE?t=${System.currentTimeMillis()}"
            val res = httpGetString(url, accept = "application/json")
            if (res.code in 200..299 && res.body.isNotBlank()) {
                anyReachable = true
                val obj = JSONObject(res.body)
                val remoteCode = obj.optInt("versionCode", 0)
                val remoteName = normalizeVersion(obj.optString("versionName", ""))
                val apkUrl = obj.optString("apkUrl").ifBlank { DEFAULT_APK_URL }
                val notes = obj.optString("notes", "").trim()
                if (remoteName.isNotBlank() || remoteCode > 0) {
                    candidates += AvailableAppUpdate(
                        versionName = remoteName.ifBlank { "1.0.$remoteCode" },
                        versionCode = remoteCode,
                        apkUrl = apkUrl,
                        releaseNotes = notes,
                        source = "GitHub"
                    )
                }
            } else if (res.code == 404) {
                anyReachable = true
            }
        }

        if (!anyReachable && candidates.isEmpty()) {
            return@withContext UpdateCheckResult.Error(
                "No se pudo conectar con GitHub. Revisa tu internet e inténtalo de nuevo."
            )
        }

        val newest = candidates
            .filter { isRemoteNewer(it.versionCode, it.versionName) }
            .maxWithOrNull { a, b ->
                val codeCmp = a.versionCode.compareTo(b.versionCode)
                if (codeCmp != 0) codeCmp else compareSemver(a.versionName, b.versionName)
            }

        return@withContext if (newest != null) {
            UpdateCheckResult.UpdateAvailable(newest)
        } else {
            UpdateCheckResult.UpToDate(BuildConfig.VERSION_NAME)
        }
    }

    suspend fun downloadAndInstall(
        context: Context,
        update: AvailableAppUpdate,
        onProgress: (Int) -> Unit
    ): DownloadInstallResult = withContext(Dispatchers.IO) {
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        updatesDir.listFiles()?.forEach { old -> runCatching { old.delete() } }
        val targetFile = File(updatesDir, "PanOrama-update.apk")

        val downloadResult = runCatching {
            downloadFileWithRedirects(update.apkUrl, targetFile, onProgress)
        }
        if (downloadResult.isFailure || !targetFile.exists() || targetFile.length() < 300_000L) {
            val err = downloadResult.exceptionOrNull()?.localizedMessage ?: "Archivo inválido"
            return@withContext DownloadInstallResult.Error("Error descargando actualización: $err")
        }

        withContext(Dispatchers.Main) {
            launchInstallerOrAskPermission(context, targetFile)
        }
    }

    fun launchInstallerOrAskPermission(context: Context, apkFile: File): DownloadInstallResult {
        if (!apkFile.exists()) {
            return DownloadInstallResult.Error("El archivo descargado ya no existe.")
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            return DownloadInstallResult.NeedsInstallPermission(apkFile)
        }

        return try {
            val uri: Uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            DownloadInstallResult.InstallerOpened
        } catch (e: Exception) {
            DownloadInstallResult.Error(e.localizedMessage ?: "No se pudo abrir el instalador.")
        }
    }

    fun openInstallPermissionSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }
    }

    private fun isRemoteNewer(remoteCode: Int, remoteName: String): Boolean {
        if (remoteCode > 0 && remoteCode > BuildConfig.VERSION_CODE) return true
        return compareSemver(remoteName, BuildConfig.VERSION_NAME) > 0
    }

    private fun normalizeVersion(raw: String): String =
        raw.trim().removePrefix("v").removePrefix("V")

    private fun parseVersionCodeHint(tagName: String, body: String): Int {
        val m = Regex("versionCode\\s*[:=]\\s*(\\d+)", RegexOption.IGNORE_CASE).find(body)
        if (m != null) return m.groupValues[1].toIntOrNull() ?: 0
        val b = Regex("build[-_ ]?(\\d+)", RegexOption.IGNORE_CASE).find(tagName)
        return b?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
    }

    private fun compareSemver(a: String, b: String): Int {
        val pa = normalizeVersion(a).split(Regex("[^0-9]+")).filter { it.isNotBlank() }.map { it.toIntOrNull() ?: 0 }
        val pb = normalizeVersion(b).split(Regex("[^0-9]+")).filter { it.isNotBlank() }.map { it.toIntOrNull() ?: 0 }
        val maxLen = maxOf(pa.size, pb.size)
        for (i in 0 until maxLen) {
            val va = pa.getOrElse(i) { 0 }
            val vb = pb.getOrElse(i) { 0 }
            if (va != vb) return va.compareTo(vb)
        }
        return 0
    }

    private data class HttpStringResponse(val code: Int, val body: String)

    private fun httpGetString(urlStr: String, accept: String): HttpStringResponse {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8000
            readTimeout = 8000
            setRequestProperty("User-Agent", "PanOrama-Android/${BuildConfig.VERSION_NAME}")
            setRequestProperty("Accept", accept)
            setRequestProperty("Cache-Control", "no-cache")
        }
        return try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            HttpStringResponse(code, body)
        } finally {
            conn.disconnect()
        }
    }

    private fun downloadFileWithRedirects(
        startUrl: String,
        targetFile: File,
        onProgress: (Int) -> Unit
    ) {
        var currentUrl = startUrl
        var conn: HttpURLConnection? = null
        try {
            for (hop in 0..6) {
                conn?.disconnect()
                conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = false
                    requestMethod = "GET"
                    connectTimeout = 15000
                    readTimeout = 30000
                    setRequestProperty("User-Agent", "PanOrama-Android/${BuildConfig.VERSION_NAME}")
                }
                val code = conn.responseCode
                if (code in listOf(301, 302, 303, 307, 308)) {
                    val loc = conn.getHeaderField("Location") ?: break
                    currentUrl = URL(URL(currentUrl), loc).toString()
                    continue
                }
                if (code !in 200..299) {
                    throw IllegalStateException("HTTP $code")
                }
                val totalBytes = conn.contentLengthLong
                var downloaded = 0L
                val buffer = ByteArray(16 * 1024)
                conn.inputStream.use { input ->
                    FileOutputStream(targetFile).use { output ->
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            if (totalBytes > 0L) {
                                val pct = ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 100)
                                onProgress(pct)
                            }
                        }
                        output.flush()
                    }
                }
                onProgress(100)
                return
            }
            throw IllegalStateException("Demasiadas redirecciones")
        } finally {
            conn?.disconnect()
        }
    }
}
