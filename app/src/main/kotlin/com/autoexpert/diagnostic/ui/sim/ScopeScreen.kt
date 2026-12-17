package com.autoexpert.diagnostic.ui.sim

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.autoexpert.diagnostic.ui.LocalLang
import com.autoexpert.diagnostic.ui.components.AppScaffold
import com.autoexpert.diagnostic.ui.components.Banner
import com.autoexpert.diagnostic.ui.components.BannerKind
import com.autoexpert.diagnostic.ui.components.Dropdown
import com.autoexpert.diagnostic.ui.components.KeyValue
import com.autoexpert.diagnostic.ui.components.ScreenColumn
import com.autoexpert.diagnostic.ui.components.SectionCard
import com.autoexpert.diagnostic.ui.tr
import com.autoexpert.sim.ScopeFault
import com.autoexpert.sim.ScopeSignal
import com.autoexpert.sim.VirtualScope
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.random.Random

private val SCREEN = Color(0xFF0B1A12)
private val GRID = Color(0xFF24432F)
private val TRACE_COLORS = listOf(Color(0xFFFFEB3B), Color(0xFF4DD0E1))
private val SCALE_TEXT = Color(0xFFB0BEC5)

/** Mystery signal exercise: a random signal with a hidden state (normal or one fault). */
private data class ScopeQuiz(val signal: ScopeSignal, val faultId: String?, var answer: String? = null)

@Composable
fun ScopeScreen(back: () -> Unit) {
    val lang = LocalLang.current
    var signal by remember { mutableStateOf(ScopeSignal.CKP_INDUCTIVE) }
    var fault by remember { mutableStateOf<ScopeFault?>(null) }
    var rpm by remember { mutableStateOf(800f) }
    var timebase by remember { mutableStateOf(40.0) }
    var quiz by remember { mutableStateOf<ScopeQuiz?>(null) }
    var answered by remember { mutableStateOf<String?>(null) }

    val q = quiz
    val shownSignal = q?.signal ?: signal
    val shownFault = if (q != null) q.faultId else fault?.id
    val capture = remember(shownSignal, shownFault, rpm.toInt(), timebase) {
        VirtualScope.capture(shownSignal, rpm.toInt(), shownFault, timebase)
    }
    val normalLabel = tr("Fonctionnement normal", "Normal operation", "تشغيل عادي")

    AppScaffold(tr("Oscilloscope virtuel", "Virtual oscilloscope", "راسم الإشارة الافتراضي"), back) { pad ->
        ScreenColumn(pad) {
            SimulationBanner()
            if (q == null) {
                Dropdown(tr("Signal", "Signal", "الإشارة"), ScopeSignal.entries.toList(), signal, { s: ScopeSignal -> s.title.get(lang) }, {
                    signal = it; fault = null
                }, Modifier.fillMaxWidth().testTag("scope_signal"))
                Dropdown(tr("État simulé", "Simulated state", "الحالة المحاكاة"), listOf<ScopeFault?>(null) + VirtualScope.FAULTS[signal].orEmpty(), fault,
                    { f: ScopeFault? -> f?.name?.get(lang) ?: normalLabel }, { fault = it }, Modifier.fillMaxWidth().testTag("scope_fault"))
            } else {
                Banner(tr("Signal mystère : ", "Mystery signal: ", "إشارة مجهولة: ") + q.signal.title.get(lang) +
                    tr(". Observez la forme d'onde puis choisissez votre interprétation.", ". Look at the waveform, then choose your interpretation.", ". لاحظ الشكل ثم اختر."), BannerKind.INFO)
            }

            Text(tr("Régime moteur : ", "Engine speed: ", "دوران المحرك: ") + "${rpm.toInt()} tr/min", style = MaterialTheme.typography.bodyMedium)
            Slider(rpm, { rpm = it }, valueRange = 300f..4000f, modifier = Modifier.testTag("scope_rpm"))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(10.0, 20.0, 40.0, 100.0).forEach { ms ->
                    FilterChip(timebase == ms, { timebase = ms }, { Text("${ms.toInt()} ms") }, modifier = Modifier.testTag("tb_${ms.toInt()}"))
                }
            }

            ScopeCanvas(capture.traces.map { it.samples }, capture.vMin, capture.vMax, capture.durationMs)
            capture.traces.forEachIndexed { i, t ->
                Text("● " + t.name.get(lang), color = if (i == 0) Color(0xFFB59A00) else Color(0xFF00838F), style = MaterialTheme.typography.labelMedium)
            }

            SectionCard(tr("Mesures automatiques (simulées)", "Automatic readings (simulated)", "قياسات تلقائية (محاكاة)")) {
                KeyValue("Vmin", "%.2f V".format(capture.vMin))
                KeyValue("Vmax", "%.2f V".format(capture.vMax))
                KeyValue(tr("Crête à crête", "Peak to peak", "من القمة للقمة"), "%.2f V".format(capture.vMax - capture.vMin))
                KeyValue(tr("Fréquence", "Frequency", "التردد"), capture.frequencyHz?.let { "%.1f Hz".format(it) } ?: "—", Modifier.testTag("scope_freq"))
                if (q == null) Text(capture.comment.get(lang), style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("scope_comment"))
                if (q == null) fault?.let { Text(it.explanation.get(lang), style = MaterialTheme.typography.bodySmall) }
            }

            SectionCard(tr("Exercice : signal mystère", "Exercise: mystery signal", "تمرين: إشارة مجهولة")) {
                if (q == null) {
                    Text(tr("L'application tire un signal au hasard, normal ou en panne. À vous de l'interpréter.", "The app picks a random signal, normal or faulty. Your job is to interpret it.", "إشارة عشوائية، فسّرها."), style = MaterialTheme.typography.bodySmall)
                    Button(onClick = {
                        val r = Random(System.nanoTime())
                        val s = ScopeSignal.entries.random(r)
                        val faults = VirtualScope.FAULTS[s].orEmpty()
                        val f = if (faults.isEmpty() || r.nextInt(4) == 0) null else faults.random(r).id
                        quiz = ScopeQuiz(s, f); answered = null
                    }, modifier = Modifier.testTag("scope_quiz")) { Text(tr("Tirer un signal mystère", "Draw a mystery signal", "سحب إشارة")) }
                } else {
                    val options = listOf<ScopeFault?>(null) + VirtualScope.FAULTS[q.signal].orEmpty()
                    options.forEach { opt ->
                        val id = opt?.id ?: "none"
                        OutlinedButton(onClick = { if (answered == null) answered = id }, enabled = answered == null,
                            modifier = Modifier.fillMaxWidth().testTag("scope_answer_$id")) { Text(opt?.name?.get(lang) ?: normalLabel) }
                    }
                    answered?.let { a ->
                        val correct = a == (q.faultId ?: "none")
                        val truth = VirtualScope.FAULTS[q.signal].orEmpty().firstOrNull { it.id == q.faultId }
                        Banner(
                            (if (correct) tr("Bonne interprétation. ", "Correct interpretation. ", "تفسير صحيح. ") else tr("Ce n'est pas ça. ", "Not quite. ", "ليس صحيحا. ")) +
                                tr("Réponse : ", "Answer: ", "الجواب: ") + (truth?.name?.get(lang) ?: normalLabel) + ". " + (truth?.explanation?.get(lang) ?: capture.comment.get(lang)),
                            if (correct) BannerKind.OK else BannerKind.WARNING, Modifier.testTag("scope_quiz_result"),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { quiz = null; answered = null }) { Text(tr("Quitter l'exercice", "Leave exercise", "خروج")) }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScopeCanvas(traces: List<FloatArray>, vMin: Double, vMax: Double, durationMs: Double) {
    val measurer = rememberTextMeasurer()
    // Round the vertical range to a readable volts/div (8 divisions).
    val span = (vMax - vMin).coerceAtLeast(0.2)
    val steps = listOf(0.05, 0.1, 0.2, 0.5, 1.0, 2.0, 5.0, 10.0, 20.0, 50.0, 100.0)
    val vdiv = steps.firstOrNull { it * 7 >= span } ?: 100.0
    val lo = floor(vMin / vdiv) * vdiv
    val hi = maxOf(lo + 8 * vdiv, ceil(vMax / vdiv) * vdiv)
    val style = TextStyle(color = SCALE_TEXT, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
    Canvas(
        Modifier.fillMaxWidth().aspectRatio(1.4f).clip(RoundedCornerShape(10.dp)).testTag("scope_canvas"),
    ) {
        drawRect(SCREEN)
        val w = size.width; val h = size.height
        for (i in 0..10) { val x = w * i / 10f; drawLine(GRID, Offset(x, 0f), Offset(x, h), if (i == 5) 2f else 1f) }
        for (j in 0..8) { val y = h * j / 8f; drawLine(GRID, Offset(0f, y), Offset(w, y), if (j == 4) 2f else 1f) }
        fun yOf(v: Float) = (h - (v - lo) / (hi - lo) * h).toFloat()
        if (lo < 0 && hi > 0) drawLine(GRID.copy(alpha = 1f), Offset(0f, yOf(0f)), Offset(w, yOf(0f)), 3f)
        traces.forEachIndexed { k, s ->
            if (s.isEmpty()) return@forEachIndexed
            val path = Path()
            s.forEachIndexed { i, v ->
                val x = w * i / (s.size - 1).coerceAtLeast(1)
                if (i == 0) path.moveTo(x, yOf(v)) else path.lineTo(x, yOf(v))
            }
            drawPath(path, TRACE_COLORS[k % TRACE_COLORS.size], style = Stroke(width = 3f))
        }
        val top = measurer.measure("%.0f ms (%.1f ms/div)   %s V/div".format(durationMs, durationMs / 10, if (vdiv < 1) "%.2f".format(vdiv) else "%.0f".format(vdiv)), style)
        drawText(top, topLeft = Offset(8f, 6f))
        val hiT = measurer.measure("%.1f V".format(hi), style)
        drawText(hiT, topLeft = Offset(w - hiT.size.width - 8f, 6f))
        val loT = measurer.measure("%.1f V".format(lo), style)
        drawText(loT, topLeft = Offset(w - loT.size.width - 8f, h - loT.size.height - 6f))
    }
}
