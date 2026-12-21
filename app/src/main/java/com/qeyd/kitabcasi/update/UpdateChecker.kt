package com.qeyd.kitabcasi.update

import android.content.Context
import android.content.Intent
import com.qeyd.kitabcasi.BuildConfig
import com.qeyd.kitabcasi.app
import com.qeyd.kitabcasi.domain.isNewerVersion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** Yeniləmələrin yoxlandığı GitHub reposu. */
const val GITHUB_REPO = "vuqarnamazov/QeydKitabcasi"

data class Release(val version: String, val notes: String, val apkUrl: String)

/** GitHub Releases-dən yeni versiyanı tapır, endirir və quraşdırıcını açır. */
class UpdateChecker(private val context: Context) {

    /** Yeni versiya yoxdursa null; internet və ya server xətasında istisna atır. */
    suspend fun check(): Release? = withContext(Dispatchers.IO) {
        val conn = open("https://api.github.com/repos/$GITHUB_REPO/releases/latest")
        try {
            if (conn.responseCode == 404) return@withContext null // hələ heç bir Release yoxdur
            val json = JSONObject(conn.inputStream.bufferedReader().readText())
            val tag = json.getString("tag_name")
            val assets = json.getJSONArray("assets")
            val apk = (0 until assets.length()).map { assets.getJSONObject(it) }
                .firstOrNull { it.getString("name").endsWith(".apk") }
            if (apk == null || !isNewerVersion(tag, BuildConfig.VERSION_NAME)) null
            else Release(tag.trimStart('v'), json.optString("body"), apk.getString("browser_download_url"))
        } finally {
            conn.disconnect()
        }
    }

    /** APK-nı endirir; [onProgress] 0..1 arası dəyər alır. */
    suspend fun download(release: Release, onProgress: (Float) -> Unit): File = withContext(Dispatchers.IO) {
        val file = File(File(context.cacheDir, "updates").apply { mkdirs() }, "update.apk")
        val conn = open(release.apkUrl)
        try {
            val total = conn.contentLength.toLong()
            conn.inputStream.use { input ->
                file.outputStream().use { out ->
                    val buffer = ByteArray(64 * 1024)
                    var done = 0L
                    while (true) {
                        ensureActive()
                        val n = input.read(buffer)
                        if (n < 0) break
                        out.write(buffer, 0, n)
                        done += n
                        if (total > 0) onProgress(done.toFloat() / total)
                    }
                    check(total <= 0 || done == total) { "Fayl yarımçıq endirildi" }
                }
            }
        } finally {
            conn.disconnect()
        }
        file
    }

    /** Android-in öz quraşdırma pəncərəsini açır. İmzanı sistem özü yoxlayır. */
    fun install(file: File) {
        context.startActivity(
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(context.app.files.providerUri(file), "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }

    private fun open(url: String) = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 15_000
        readTimeout = 20_000
        setRequestProperty("User-Agent", "QeydKitabcasi")
    }
}
