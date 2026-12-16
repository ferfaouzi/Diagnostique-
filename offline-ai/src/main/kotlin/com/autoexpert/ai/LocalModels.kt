package com.autoexpert.ai

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Optional on-device models imported by the user (never downloaded by the app):
 * - LLM: a MediaPipe LLM Inference compatible quantized model (.task / .bin), e.g. a small Gemma build;
 * - Vision: a TensorFlow Lite image classifier with label metadata (.tflite) for warning lights / parts.
 * The rule-based diagnostic engine never depends on them.
 */
class LocalModels(private val context: Context) {

    enum class Kind(val dir: String, val extensions: Set<String>) {
        LLM("models/llm", setOf("task", "bin", "litertlm")),
        VISION("models/vision", setOf("tflite")),
    }

    private fun dir(kind: Kind) = File(context.filesDir, kind.dir).apply { mkdirs() }

    fun installed(kind: Kind): File? = dir(kind).listFiles()?.filter { it.isFile }?.maxByOrNull { it.lastModified() }

    /** Copies a user-selected file into private storage, replacing the previous model. */
    suspend fun import(kind: Kind, uri: Uri, displayName: String): File = withContext(Dispatchers.IO) {
        val ext = displayName.substringAfterLast('.', "").lowercase()
        require(ext in kind.extensions) { "Extension .$ext non prise en charge (attendu : ${kind.extensions.joinToString()})" }
        val target = File(dir(kind), displayName.replace(Regex("[^A-Za-z0-9._-]"), "_"))
        val tmp = File(target.parentFile, target.name + ".part")
        context.contentResolver.openInputStream(uri).use { input ->
            requireNotNull(input) { "Fichier illisible" }
            tmp.outputStream().use { input.copyTo(it, 1 shl 16) }
        }
        dir(kind).listFiles()?.filter { it != tmp }?.forEach { it.delete() }
        check(tmp.renameTo(target)) { "Copie impossible" }
        target
    }

    fun remove(kind: Kind) { dir(kind).listFiles()?.forEach { it.delete() } }
}
