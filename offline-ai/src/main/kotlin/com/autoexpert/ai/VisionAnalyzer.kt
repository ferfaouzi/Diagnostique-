package com.autoexpert.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.autoexpert.dtc.DtcCode
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.imageclassifier.ImageClassifier
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class Classification(val label: String, val score: Float)

/**
 * Local image analysis:
 * - OCR of trouble codes shown on another tool's screen (ML Kit text recognition, model bundled in the APK);
 * - optional classification of warning lights / components with a user-supplied TFLite model.
 */
class VisionAnalyzer(private val context: Context) {

    /** Reads text from a photo and extracts DTC-shaped tokens. Returns (codes, full text). */
    suspend fun readCodes(uri: Uri): Pair<List<DtcCode>, String> {
        val image = InputImage.fromFilePath(context, uri)
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        try {
            val text = suspendCancellableCoroutine<String> { cont ->
                recognizer.process(image)
                    .addOnSuccessListener { cont.resume(it.text) }
                    .addOnFailureListener { cont.resumeWithException(it) }
            }
            return DtcCode.findAll(text) to text
        } finally {
            recognizer.close()
        }
    }

    /** Reads all the text of a photo (e.g. the label of a part). Local OCR, nothing leaves the device. */
    suspend fun readText(uri: Uri): String = recognize(InputImage.fromFilePath(context, uri))

    suspend fun readText(bitmap: Bitmap): String = recognize(InputImage.fromBitmap(bitmap, 0))

    private suspend fun recognize(image: InputImage): String {
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        try {
            return suspendCancellableCoroutine { cont ->
                recognizer.process(image)
                    .addOnSuccessListener { cont.resume(it.text) }
                    .addOnFailureListener { cont.resumeWithException(it) }
            }
        } finally {
            recognizer.close()
        }
    }

    suspend fun classify(model: File, uri: Uri, maxResults: Int = 5): List<Classification> = withContext(Dispatchers.Default) {
        val bytes = model.readBytes()
        val buffer = ByteBuffer.allocateDirect(bytes.size).order(ByteOrder.nativeOrder()).put(bytes).apply { rewind() }
        val options = ImageClassifier.ImageClassifierOptions.builder()
            .setBaseOptions(BaseOptions.builder().setModelAssetBuffer(buffer).build())
            .setMaxResults(maxResults)
            .build()
        val classifier = ImageClassifier.createFromOptions(context, options)
        try {
            val bitmap = decode(uri)
            val result = classifier.classify(BitmapImageBuilder(bitmap).build())
            result.classificationResult().classifications().firstOrNull()?.categories().orEmpty()
                .map { Classification(it.displayName().ifBlank { it.categoryName() }, it.score()) }
        } finally {
            classifier.close()
        }
    }

    private fun decode(uri: Uri): Bitmap {
        val stream = context.contentResolver.openInputStream(uri) ?: error("Image illisible")
        return stream.use { BitmapFactory.decodeStream(it) } ?: error("Format d'image non pris en charge")
    }
}
