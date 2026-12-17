package com.autoexpert.diagnostic

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.autoexpert.sim.GND
import com.autoexpert.sim.MeterMode
import com.autoexpert.sim.Scenarios
import com.autoexpert.sim.SimState
import com.autoexpert.sim.VirtualMultimeter
import com.autoexpert.sim.WorkOrder
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Emulator test of the "Atelier virtuel": hub, clickable schematic + multimeter, work order grading, oscilloscope. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class SimSmokeTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    private val app get() = ApplicationProvider.getApplicationContext<AutoExpertApp>()

    @Before fun setUp() = runBlocking {
        app.container.settings.setLanguage("fr")
        rule.waitUntil(30_000) { app.container.ready.value }
        rule.waitForIdle()
    }

    private fun waitTag(tag: String, timeout: Long = 15_000) {
        rule.waitUntil(timeout) { rule.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun openHub() {
        waitTag("home_grid")
        rule.onNode(hasTestTag("home_grid")).performScrollToNode(hasText("ATELIER VIRTUEL"))
        rule.onNodeWithText("ATELIER VIRTUEL").performClick()
        waitTag("new_work_order")
        rule.onNodeWithTag("simulation_banner").assertExists()
    }

    @Test fun schematicProbesGiveSimulatedReading() {
        openHub()
        rule.onNodeWithTag("scenario_starting").performScrollTo().performClick()
        waitTag("circuit_canvas")
        val s = Scenarios.byId("starting")!!
        val bp = s.point("BP"); val gnd = s.point(GND)
        rule.onNodeWithTag("circuit_canvas").performScrollTo().performTouchInput {
            val k = width / 1000f
            click(Offset(bp.x * k, bp.y * k))
        }
        rule.waitForIdle()
        rule.onNodeWithTag("circuit_canvas").performTouchInput {
            val k = width / 1000f
            click(Offset(gnd.x * k, gnd.y * k))
        }
        rule.waitForIdle()
        val expected = VirtualMultimeter.measure(s, SimState(), null, MeterMode.DC_VOLTS, "BP", GND).display
        rule.onNodeWithTag("meter_display").performScrollTo().assertTextEquals(expected)
        // Ohms on a powered circuit must be refused, never a fake value.
        rule.onNodeWithTag("meter_OHMS").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Mesure refusée", substring = true).assertExists()
    }

    @Test fun workOrderIsGraded() {
        val order = WorkOrder.random(seed = 42L, scenarioId = "starting")
        app.container.workOrder.value = order
        openHub()
        rule.onNodeWithText("Reprendre l'ordre en cours").performClick()
        waitTag("complaint")
        rule.onNodeWithTag("note_measure").performScrollTo().performClick()
        rule.waitForIdle()
        assert(app.container.workOrder.value!!.log.size == 1)
        rule.onNodeWithTag("give_diagnosis").performScrollTo().performClick()
        val answer = order.faultId ?: WorkOrder.NO_FAULT
        waitTag("answer_$answer")
        rule.onNodeWithTag("answer_$answer").performScrollTo().performClick()
        waitTag("order_result")
        rule.onNodeWithTag("order_result").performScrollTo()
        rule.onNodeWithText("Diagnostic exact", substring = true).assertExists()
        assert(app.container.workOrder.value!!.correct)
    }

    @Test fun oscilloscopeShowsWaveformAndQuiz() {
        openHub()
        rule.onNodeWithTag("open_scope").performScrollTo().performClick()
        waitTag("scope_canvas")
        rule.onNodeWithTag("scope_freq").performScrollTo().assertExists()
        rule.onNodeWithTag("scope_quiz").performScrollTo().performClick()
        waitTag("scope_answer_none")
        rule.onNodeWithTag("scope_answer_none").performScrollTo().performClick()
        waitTag("scope_quiz_result")
    }
}
