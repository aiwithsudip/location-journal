package app.locationjournal.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class RemoteUpdate(
    val versionCode: Int,
    val versionName: String,
    val apkUrl: String,
    val notes: String,
)

object UpdateCatalog {
    const val URL = "https://raw.githubusercontent.com/aiwithsudip/location-journal/main/update.json"

    fun parse(text: String): RemoteUpdate? {
        val json = runCatching { JSONObject(text) }.getOrNull() ?: return null
        val code = json.optInt("versionCode", -1)
        val name = json.optString("versionName")
        val apk = json.optString("apkUrl")
        if (code <= 0 || name.isBlank() || !isTrustedApkUrl(apk)) return null
        return RemoteUpdate(code, name, apk, json.optString("notes"))
    }

    fun isTrustedApkUrl(url: String): Boolean {
        val parsed = runCatching { URL(url) }.getOrNull() ?: return false
        if (!parsed.protocol.equals("https", ignoreCase = true)) return false
        val host = parsed.host?.lowercase() ?: return false
        return host == "github.com" || host.endsWith(".githubusercontent.com")
    }

    fun isNewer(remoteCode: Int, installedCode: Long): Boolean = remoteCode > installedCode
}

class AppUpdateClient(private val context: Context) {
    fun installedVersionCode(): Long {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            info.versionCode.toLong()
        }
    }

    fun fetchLatest(): RemoteUpdate? {
        val connection = open(UpdateCatalog.URL)
        return try {
            if (connection.responseCode !in 200..299) null
            else UpdateCatalog.parse(connection.inputStream.bufferedReader().use { it.readText() })
        } finally {
            connection.disconnect()
        }
    }

    fun download(update: RemoteUpdate, onProgress: (Float) -> Unit): File {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        val file = File(dir, "location-journal-${update.versionName}.apk")
        val connection = open(update.apkUrl)
        try {
            if (connection.responseCode !in 200..299) {
                error("The update could not be downloaded (${connection.responseCode}).")
            }
            val total = connection.contentLengthLong.takeIf { it > 0 } ?: -1L
            connection.inputStream.use { input ->
                file.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var readTotal = 0L
                    var lastPercent = -1
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        output.write(buffer, 0, count)
                        readTotal += count
                        if (total > 0) {
                            val percent = ((readTotal * 100) / total).toInt()
                            if (percent != lastPercent) {
                                lastPercent = percent
                                onProgress(readTotal.toFloat() / total.toFloat())
                            }
                        }
                    }
                }
            }
            if (file.length() < 100_000L) error("The download was incomplete.")
            onProgress(1f)
            return file
        } catch (error: Exception) {
            file.delete()
            throw error
        } finally {
            connection.disconnect()
        }
    }

    /** Opens the system installer. Returns a message when the user must allow installs first. */
    fun beginInstall(file: File): String? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            val settings = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(settings)
            return "Allow Location journal to install updates, then tap Download and install again."
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        return null
    }

    private fun open(url: String): HttpURLConnection {
        if (!UpdateCatalog.isTrustedApkUrl(url) && url != UpdateCatalog.URL) error("That update link is not from GitHub.")
        return (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 60_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "LocationJournal")
            setRequestProperty("Accept", "application/json, application/vnd.android.package-archive")
        }
    }
}
