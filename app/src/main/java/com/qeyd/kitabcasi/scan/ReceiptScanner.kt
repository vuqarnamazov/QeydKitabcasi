package com.qeyd.kitabcasi.scan

import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.qeyd.kitabcasi.domain.OcrLine
import com.qeyd.kitabcasi.domain.ReceiptParser
import com.qeyd.kitabcasi.domain.ReceiptTotal
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Qəbz şəklindəki mətni telefonun özündə oxuyur: internet lazım deyil, şəkil heç yerə göndərilmir. */
object ReceiptScanner {
    suspend fun scan(bitmap: Bitmap): ReceiptTotal? {
        val lines = suspendCancellableCoroutine { cont ->
            val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            recognizer.process(InputImage.fromBitmap(bitmap, 0))
                .addOnSuccessListener { text ->
                    cont.resume(
                        text.textBlocks.flatMap { it.lines }.mapNotNull { line ->
                            line.boundingBox?.let { OcrLine(line.text, it.left, it.top, it.bottom) }
                        },
                    )
                }
                .addOnFailureListener { cont.resumeWithException(it) }
                .addOnCompleteListener { recognizer.close() }
        }
        return ReceiptParser.findTotal(lines)
    }
}
