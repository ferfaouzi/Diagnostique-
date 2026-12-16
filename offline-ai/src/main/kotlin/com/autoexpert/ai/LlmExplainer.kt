package com.autoexpert.ai

import android.content.Context
import com.autoexpert.engine.DiagnosticResult
import com.autoexpert.engine.KnowledgeBase
import com.google.mediapipe.tasks.genai.llminference.LlmInference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Turns the rule engine result into a plain-language explanation with a local LLM.
 * The model only rephrases: probabilities, causes and tests come from the rule engine,
 * and the prompt forbids adding new causes or certainties.
 */
class LlmExplainer(private val context: Context) {
    private var engine: LlmInference? = null
    private var loadedPath: String? = null
    private val mutex = Mutex()

    suspend fun load(model: File) = mutex.withLock {
        if (loadedPath == model.absolutePath && engine != null) return@withLock
        withContext(Dispatchers.Default) {
            engine?.close()
            val options = LlmInference.LlmInferenceOptions.builder()
                .setModelPath(model.absolutePath)
                .setMaxTokens(1024)
                .build()
            engine = LlmInference.createFromOptions(context, options)
            loadedPath = model.absolutePath
        }
    }

    val isLoaded: Boolean get() = engine != null

    suspend fun explain(kb: KnowledgeBase, result: DiagnosticResult, lang: String): String = mutex.withLock {
        val e = engine ?: error("Aucun modèle chargé")
        withContext(Dispatchers.Default) { e.generateResponse(PromptBuilder.build(kb, result, lang)) }
    }

    fun close() {
        engine?.close()
        engine = null
        loadedPath = null
    }
}

object PromptBuilder {
    fun build(kb: KnowledgeBase, result: DiagnosticResult, lang: String): String {
        val language = when (lang) { "ar" -> "Arabic"; "en" -> "English"; else -> "French" }
        val causes = result.causes.take(5).joinToString("\n") { c ->
            "- ${c.fault.name.get(lang)} (${"%.0f".format(c.probability * 100)}% estimated, confidence ${c.confidence}); " +
                "supporting: ${c.supporting.take(3).joinToString("; ") { it.label.get(lang) }}; " +
                "next test: ${c.tests.firstOrNull { it.result == null }?.test?.name?.get(lang) ?: "none"}"
        }
        val alerts = result.safetyAlerts.joinToString("\n") { "- " + it.message.get(lang) }
        return """
            You are an assistant for car mechanics. Write in $language, at most 180 words.
            Explain the following diagnostic result produced by a rule engine. Do NOT add causes, do NOT change
            the percentages, do NOT present anything as certain, and remind that tests must confirm the cause.
            Never suggest disabling emission systems (EGR, DPF, catalyst) or bypassing safety systems.
            Provisional: ${result.provisional}
            Causes:
            $causes
            Safety alerts:
            ${alerts.ifBlank { "none" }}
        """.trimIndent()
    }
}
