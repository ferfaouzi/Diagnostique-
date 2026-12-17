package com.autoexpert.diagnostic

import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.autoexpert.wiring.DataStatus
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Emulator test of the "Schémas & câblage" module: loading, the 12 submenus, MAF sheet, viewer, multimeter, search. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class WiringSmokeTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    private val app get() = ApplicationProvider.getApplicationContext<AutoExpertApp>()

    @Before fun setUp() = runBlocking {
        app.container.settings.setLanguage("fr")
        rule.waitUntil(30_000) { app.container.ready.value && app.container.wiringReady.value }
        rule.waitForIdle()
    }

    private fun waitText(text: String, timeout: Long = 15_000) {
        try {
            rule.waitUntil(timeout) { rule.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty() }
        } catch (e: androidx.compose.ui.test.ComposeTimeoutException) {
            val visible = rule.onAllNodes(androidx.compose.ui.test.isRoot()).fetchSemanticsNodes().joinToString(" | ") { root -> collect(root).take(60).joinToString(" / ") }
            throw AssertionError("Text not found: '$text'. Screen shows: $visible", e)
        }
    }

    private fun collect(n: androidx.compose.ui.semantics.SemanticsNode): List<String> =
        (n.config.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.Text)?.map { it.text } ?: emptyList()) + n.children.flatMap { collect(it) }

    private fun waitTag(tag: String, timeout: Long = 15_000) {
        rule.waitUntil(timeout) { rule.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun back() {
        rule.onNodeWithContentDescription("Retour").performClick()
        rule.waitForIdle()
    }

    private fun openHub() {
        waitTag("home_grid")
        rule.onNode(hasTestTag("home_grid")).performScrollToNode(hasText("SCHÉMAS & CÂBLAGE"))
        rule.onNodeWithText("SCHÉMAS & CÂBLAGE").performClick()
        waitText("Rubriques")
    }

    private fun openMenu(id: String) {
        waitTag("wiring_menu_$id")
        rule.onNodeWithTag("wiring_menu_$id").performScrollTo().performClick()
        rule.waitForIdle()
    }

    @Test fun wiringLibraryLoadsInItsOwnDatabase() {
        assert(app.container.wiringError.value == null) { "wiring init error: ${app.container.wiringError.value}" }
        val lib = app.container.wiring.library.value
        assert(lib.components.size >= 50) { "components: ${lib.components.size}" }
        assert(lib.gearboxes.size >= 7) { "gearboxes: ${lib.gearboxes.size}" }
        // Nothing shipped is presented as manufacturer data.
        assert(lib.connectors.values.none { it.provenance.status == DataStatus.CONFIRMED })
        assert(lib.pins.values.all { it.color == null })
        val counts = runBlocking { app.container.wiring.tableCounts() }
        assert(counts.size == 18 && counts.getValue("Components") >= 50) { "counts: $counts" }
        // The diagnostic knowledge base is still there (no regression).
        assert(app.container.knowledge.knowledgeBase.value.dtcs.size >= 250)
    }

    @Test fun everySubmenuOpens() {
        openHub()
        val expected = mapOf(
            "engine" to "Schémas", "sensors" to "Composants", "injectors" to "Composants", "maf" to "Débitmètre d'air",
            "turbo_egr" to "Composants", "gearbox" to "DQ200", "ecu" to "Composants", "fuses" to "Composants",
            "abs" to "Composants", "cabin" to "Composants", "connectors" to "Codes couleur des fils", "measures" to "Pointe ROUGE",
        )
        for ((menu, text) in expected) {
            openMenu(menu)
            waitText(text)
            back()
            waitText("Rubriques")
        }
    }

    @Test fun mafSheetShowsTypicalConnectorsAndNoManufacturerClaim() {
        openHub()
        openMenu("maf")
        waitTag("component_maf")
        rule.onNodeWithTag("component_maf").performScrollTo().performClick()
        waitText("Brochage type")
        waitTag("illustration")
        waitText("ce n'est pas une photo")
        // Several typical layouts (3, 4, 5 wires, frequency): the MAF is not forced to one pin count.
        waitTag("pin_gc_maf_3_A")
        waitTag("pin_gc_maf_5_E")
        // Bring the connector panel into view in the page, then touch the pin on the front view.
        rule.onNodeWithTag("connector_panel_gc_maf_3").performScrollTo()
        rule.onNodeWithTag("pin_gc_maf_3_A").performClick()
        waitText("PIN A")
        rule.onNodeWithText("Mesurer cette broche").performScrollTo().performClick()
        waitText("Pointe ROUGE")
        waitText("Pointe NOIRE")
    }

    @Test fun diagramViewerAndMultimeterRefusals() {
        openHub()
        openMenu("maf")
        waitText("Principe : débitmètre 5 fils")
        rule.onAllNodesWithText("Principe : débitmètre 5 fils", substring = true).onFirst().performScrollTo().performClick()
        waitTag("diagram_canvas")
        waitTag("follow_wire")
        waitText("Schéma de principe générique")
        back()
        back()
        openMenu("measures")
        waitTag("mode_RESISTANCE")
        rule.onNodeWithTag("mode_RESISTANCE").performClick()
        waitText("Contact coupé")
        rule.onNodeWithText("Broche de calculateur (ECU)").performScrollTo()
    }

    @Test fun searchForAVehicleWithoutImportedDataSaysSo() {
        openHub()
        rule.onNodeWithText("Recherche intelligente").performScrollTo().performClick()
        waitTag("wiring_search_field")
        rule.onNodeWithTag("wiring_search_field").performTextInput("Golf 4 1.9 TDI 90 CV")
        waitTag("no_manufacturer_diagram")
    }

    @Test fun dtcLookupLinksToWiringSheet() {
        waitTag("home_grid")
        rule.onNode(hasTestTag("home_grid")).performScrollToNode(hasText("Recherche DTC"))
        rule.onNodeWithText("Recherche DTC").performClick()
        rule.onNodeWithText("Code (P0301) ou mot-clé (lambda)").performTextInput("P0101")
        waitText("Composants à contrôler")
        rule.onAllNodesWithText("Débitmètre d'air", substring = true).onFirst().performScrollTo().performClick()
        waitText("Brochage type")
    }
}
