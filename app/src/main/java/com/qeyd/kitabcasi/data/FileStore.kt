package com.qeyd.kitabcasi.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.io.InputStream
import java.util.UUID

/**
 * Qəbz şəkilləri və səs faylları tətbiqin öz qovluğuna kopyalanır.
 * Beləcə istifadəçi orijinal faylı silsə belə, tətbiqdə hər şey işləyir.
 */
class FileStore(private val context: Context) {
    private val receipts = File(context.filesDir, "receipts").apply { mkdirs() }
    private val sounds = File(context.filesDir, "sounds").apply { mkdirs() }

    /** Bazadakı dəyər: ya fayl adı (yeni), ya da content:// ünvanı (1.x-dən qalan). */
    private fun resolve(dir: File, value: String): Uri =
        if (value.contains("://")) Uri.parse(value) else Uri.fromFile(File(dir, File(value).name))

    fun soundUri(value: String): Uri = resolve(sounds, value)
    fun receiptFile(name: String) = File(receipts, File(name).name)

    /** Kamera üçün boş müvəqqəti fayl. */
    fun newCameraUri(): Uri {
        val dir = File(context.cacheDir, "camera").apply { mkdirs() }
        return providerUri(File(dir, "photo.jpg"))
    }

    fun providerUri(file: File): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.files", file)

    /** Səsi kopyalayır; (fayl adı, istifadəçiyə görünən ad) qaytarır. */
    fun importSound(uri: Uri): Pair<String, String> {
        val display = context.contentResolver
            .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { if (it.moveToFirst()) it.getString(0) else null } ?: "audio"
        val name = UUID.randomUUID().toString()
        open(uri).use { input -> File(sounds, name).outputStream().use { input.copyTo(it) } }
        return name to display
    }

    /** Şəkli kiçildib (ən çox 1600 px) JPEG kimi saxlayır və fayl adını qaytarır. */
    fun importReceipt(uri: Uri): String {
        val bitmap = requireNotNull(decode(uri, 1600)) { "Şəkil oxunmadı" }
        val name = "${UUID.randomUUID()}.jpg"
        File(receipts, name).outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 82, it) }
        return name
    }

    /** Skan üçün daha iri şəkil: xırda yazılar da oxunsun. */
    fun loadForScan(uri: Uri): Bitmap = requireNotNull(decode(uri, 2800)) { "Şəkil oxunmadı" }

    fun loadReceipt(value: String, maxSize: Int): Bitmap? =
        runCatching { decode(resolve(receipts, value), maxSize) }.getOrNull()

    /** Bazada istifadə olunmayan, bir gündən köhnə faylları silir. */
    fun cleanup(usedReceipts: Set<String>, usedSounds: Set<String>) {
        val limit = System.currentTimeMillis() - 86_400_000L
        fun clean(dir: File, used: Set<String>) = dir.listFiles().orEmpty()
            .filter { it.name !in used && it.lastModified() < limit }.forEach { it.delete() }
        clean(receipts, usedReceipts)
        clean(sounds, usedSounds)
    }

    private fun open(uri: Uri): InputStream =
        requireNotNull(context.contentResolver.openInputStream(uri)) { "Fayl açılmadı: $uri" }

    /** Böyük şəkil yaddaşı doldurmasın deyə əvvəl ölçü oxunur, sonra kiçildilmiş açılır. */
    private fun decode(uri: Uri, maxSize: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        open(uri).use { BitmapFactory.decodeStream(it, null, bounds) }
        val longest = maxOf(bounds.outWidth, bounds.outHeight)
        if (longest <= 0) return null
        var sample = 1
        while (longest / (sample * 2) >= maxSize) sample *= 2
        val raw = open(uri).use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: return null
        val rotation = open(uri).use { ExifInterface(it).rotationDegrees }
        val scale = minOf(1f, maxSize.toFloat() / maxOf(raw.width, raw.height))
        if (scale == 1f && rotation == 0) return raw
        val matrix = Matrix().apply { postScale(scale, scale); postRotate(rotation.toFloat()) }
        return Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
    }
}
