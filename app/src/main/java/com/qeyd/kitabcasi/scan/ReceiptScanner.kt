package com.qeyd.kitabcasi.scan

import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.qeyd.kitabcasi.domain.OcrLine
import com.qeyd.kitabcasi.domain.ReceiptParser
import com.qeyd.kitabcasi.domain.ReceiptTotal
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** Qəbz şəklindəki mətni telefonun özündə oxuyur. Şəkil heç yerə göndərilmir. */
object ReceiptScanner {
    suspend fun scan(bitmap: Bitmap): ReceiptTotal? {
        val lines = suspendCancellableCoroutine { cont ->
            val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            recognizer.process(InputImage.fromBitmap(bitmap, 0))
                .addOnSuccessListener { text ->
                    cont.resume(straighten(text.textBlocks.flatMap { it.lines }))
                }
                .addOnFailureListener { cont.resumeWithException(it) }
                .addOnCompleteListener { recognizer.close() }
        }
        return ReceiptParser.findTotal(lines)
    }

    /**
     * Şəkil əyri çəkiləndə soldakı söz və sağdakı məbləğ fərqli hündürlükdə görünür.
     * Sətirlərin orta bucağı qədər geri fırladırıq ki, eyni sətir yenə yan-yana düşsün.
     */
    private fun straighten(lines: List<Text.Line>): List<OcrLine> {
        val angles = lines.map { it.angle }.sorted()
        val rad = Math.toRadians((angles.getOrNull(angles.size / 2) ?: 0f).toDouble())
        val sin = sin(rad)
        val cos = cos(rad)
        return lines.mapNotNull { line ->
            val box = line.boundingBox ?: return@mapNotNull null
            val cx = box.exactCenterX().toDouble()
            val cy = box.exactCenterY().toDouble()
            val x = cx * cos + cy * sin
            val y = -cx * sin + cy * cos
            // Fırlanmış qutunun hündürlüyü təxminən sətir hündürlüyüdür
            val half = line.cornerPoints?.let { p -> hypot((p[3].x - p[0].x).toDouble(), (p[3].y - p[0].y).toDouble()) / 2 }
                ?: (box.height() / 2.0)
            OcrLine(line.text, (x - box.width() / 2.0).toInt(), (y - half).toInt(), (y + half).toInt())
        }
    }
}
