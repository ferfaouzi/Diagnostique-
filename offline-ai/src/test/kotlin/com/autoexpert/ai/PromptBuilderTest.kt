package com.autoexpert.ai

import com.autoexpert.engine.DiagnosticCase
import com.autoexpert.engine.DiagnosticEngine
import com.autoexpert.engine.KnowledgeBase
import com.autoexpert.engine.KnowledgeJson
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class PromptBuilderTest {
    @Test fun `prompt constrains the model to the rule engine output`() {
        val kb = KnowledgeBase(listOf(KnowledgeJson.decodePack(
            generateSequence(File("").absoluteFile) { it.parentFile }.map { File(it, "app/src/main/assets/knowledge/base_pack.json") }.first { it.exists() }.readText())))
        val r = DiagnosticEngine(kb).evaluate(DiagnosticCase(symptoms = listOf("no_start")))
        val p = PromptBuilder.build(kb, r, "fr")
        assertTrue(p.contains("French"))
        assertTrue(p.contains("Do NOT add causes"))
        assertTrue(p.contains("Never suggest disabling emission systems"))
        assertTrue(p.contains(r.causes.first().fault.name.fr))
    }
}
