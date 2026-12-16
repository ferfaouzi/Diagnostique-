package com.autoexpert.diagnostic

import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * End-to-end smoke test run on an emulator in CI: the app starts, the bundled knowledge
 * base loads into SQLite, every home tile opens its screen, a guided diagnosis produces
 * ranked causes, and the OBD2 simulator reads codes through the real ELM327 client.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class AppSmokeTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    private val app get() = ApplicationProvider.getApplicationContext<AutoExpertApp>()

    @Before fun setUp() = runBlocking {
        app.container.settings.setLanguage("fr")
        app.container.settings.setSimulator(true)
        rule.waitUntil(30_000) { app.container.ready.value }
        rule.waitForIdle()
    }

    private fun waitText(text: String, timeout: Long = 15_000) {
        try {
            rule.waitUntil(timeout) { rule.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty() }
        } catch (e: androidx.compose.ui.test.ComposeTimeoutException) {
            val visible = rule.onAllNodes(androidx.compose.ui.test.isRoot()).fetchSemanticsNodes().joinToString(" | ") { root ->
                root.children.flatMap { collect(it) }.take(40).joinToString(" / ")
            }
            throw AssertionError("Text not found: '$text'. Screen shows: $visible", e)
        }
    }

    private fun collect(n: androidx.compose.ui.semantics.SemanticsNode): List<String> =
        n.config.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.Text).orEmpty().map { it.text } + n.children.flatMap { collect(it) }

    private fun openTile(title: String) {
        rule.waitUntil(15_000) { rule.onAllNodes(hasTestTag("home_grid")).fetchSemanticsNodes().isNotEmpty() }
        rule.onNode(hasTestTag("home_grid")).performScrollToNode(hasText(title))
        rule.onNodeWithText(title).performClick()
        rule.waitForIdle()
    }

    private fun back() {
        rule.onNodeWithContentDescription("Retour").performClick()
        rule.waitForIdle()
    }

    @Test fun knowledgeBaseLoads() {
        assert(app.container.initError.value == null) { "init error: ${app.container.initError.value}" }
        val kb = app.container.knowledge.knowledgeBase.value
        assert(kb.faults.size >= 60 && kb.dtcs.size >= 250) { "kb too small: ${kb.faults.size} faults, ${kb.dtcs.size} dtcs" }
    }

    @Test fun everyHomeTileOpens() {
        val tiles = listOf(
            "Diagnostic rapide" to "Symptômes",
            "Nouveau véhicule" to "Identification",
            "Scanner OBD2" to "Connexion",
            "Diagnostic manuel" to "Symptômes",
            "Recherche DTC" to "Base",
            "Moteur essence" to "Lancer un diagnostic moteur essence",
            "Moteur diesel" to "Lancer un diagnostic moteur diesel",
            "Électricité automobile" to "Tension du réseau de bord",
            "Boîte de vitesses" to "Diagnostic guidé par symptômes",
            "Historique" to "Par véhicule",
            "Base technique" to "Rechercher une panne",
            "Paramètres" to "Langue",
            "Diagnostic visuel" to "Catalogue des voyants",
        )
        for ((tile, expected) in tiles) {
            openTile(tile)
            waitText(expected)
            back()
        }
    }

    @Test fun guidedDiagnosisRanksCauses() {
        openTile("Diagnostic rapide")
        waitText("Le moteur ne démarre pas")
        rule.onNodeWithText("Le moteur ne démarre pas").performScrollTo().performClick()
        rule.onNodeWithText("Lancer le diagnostic").performScrollTo().performClick()
        waitText("Causes probables")
        waitText("Question suivante")
        waitText("Cause non répertoriée dans la base")
        // Answer the first proposed question with its first answer: the case must update.
        val before = app.container.diagnosis.state.value.case.answers.size
        val q = app.container.diagnosis.state.value.result!!.nextQuestions.first()
        rule.onAllNodesWithText(q.answers.first().text.fr).onFirst().performScrollTo().performClick()
        rule.waitUntil(10_000) { app.container.diagnosis.state.value.case.answers.size == before + 1 }
        rule.onNodeWithText("Enregistrer").performScrollTo().performClick()
        rule.waitUntil(10_000) { app.container.diagnosis.state.value.savedSessionId != null }
    }

    @Test fun obdSimulatorReadsCodes() {
        openTile("Scanner OBD2")
        rule.onNodeWithText("Essence").performScrollTo().performClick()
        waitText("Connecté", 30_000)
        waitText("Protocole détecté")
        rule.onNodeWithText("Codes").performClick()
        rule.onNodeWithText("Lire les codes", substring = true).performClick()
        waitText("P0171", 30_000)
        waitText("P0302")
        rule.onNodeWithText("En direct").performClick()
        rule.onNodeWithText("Démarrer").performClick()
        waitText("Régime moteur", 30_000)
        rule.onNodeWithText("Arrêter").performClick()
    }

    @Test fun dtcLookupAndElectricalProcedure() {
        openTile("Recherche DTC")
        rule.onNodeWithText("Code (P0301) ou mot-clé (lambda)").performTextInput("P0301")
        waitText("Causes possibles")
        back()
        openTile("Électricité automobile")
        val first = com.autoexpert.electrical.ElectricalProcedures.all.first()
        rule.onNodeWithText(first.title.fr).performScrollTo().performClick()
        waitText("Outillage")
    }
}
