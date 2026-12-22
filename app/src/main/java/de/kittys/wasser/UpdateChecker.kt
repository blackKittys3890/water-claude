// Version 0.1.2
package de.kittys.wasser

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.content.FileProvider
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

data class UpdateInfo(val versionCode: Int, val tagName: String, val apkUrl: String)

/**
 * Prüft die neueste GitHub-Release des Projekts. Jede Release hat den Tag "v<Build-Nummer>"
 * und die APK als Anhang. Ist die Nummer größer als die installierte Version, gibt es ein Update.
 */
object UpdateChecker {

    private const val LATEST_RELEASE_URL =
        "https://api.github.com/repos/blackKittys3890/water-claude/releases/latest"

    /** Null, wenn es kein neueres Release gibt. Wirft bei Netzwerkfehlern eine Exception. */
    fun check(): UpdateInfo? {
        val json = JSONObject(httpGet(LATEST_RELEASE_URL))
        val tag = json.getString("tag_name")
        val remoteCode = tag.removePrefix("v").toIntOrNull() ?: return null
        if (remoteCode <= BuildConfig.VERSION_CODE) return null

        val assets = json.getJSONArray("assets")
        for (i in 0 until assets.length()) {
            val asset = assets.getJSONObject(i)
            if (asset.getString("name").endsWith(".apk")) {
                return UpdateInfo(remoteCode, tag, asset.getString("browser_download_url"))
            }
        }
        return null
    }

    /** Lädt die APK in den Cache-Ordner der App. */
    fun download(context: Context, info: UpdateInfo): File {
        val target = File(context.cacheDir, "update.apk")
        val connection = (URL(info.apkUrl).openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "wasser-app")
            connectTimeout = 15_000
            readTimeout = 60_000
        }
        connection.inputStream.use { input ->
            target.outputStream().use { output -> input.copyTo(output) }
        }
        return target
    }

    /** Ab Android 8 muss der Nutzer dieser App einmal das Installieren erlauben. */
    fun canInstall(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O || context.packageManager.canRequestPackageInstalls()

    /** Öffnet den Android-Installer mit der heruntergeladenen APK. */
    fun install(context: Context, apk: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apk)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    private fun httpGet(url: String): String {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "wasser-app")
            connectTimeout = 10_000
            readTimeout = 10_000
        }
        try {
            return connection.inputStream.bufferedReader().use { it.readText() }
        } catch (e: IOException) {
            // Mit Statuscode, damit man bei einem Fehler sieht, was passiert ist (404, 403 = Limit, ...)
            val code = runCatching { connection.responseCode }.getOrDefault(-1)
            throw IOException("GitHub HTTP $code (${e.javaClass.simpleName}): ${e.message ?: "keine Details"}", e)
        }
    }
}
// Version 0.1.2
