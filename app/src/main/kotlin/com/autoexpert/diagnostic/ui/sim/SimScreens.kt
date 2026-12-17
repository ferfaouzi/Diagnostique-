package com.autoexpert.diagnostic.ui.sim

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.autoexpert.diagnostic.AppContainer
import com.autoexpert.diagnostic.ui.LocalLang
import com.autoexpert.diagnostic.ui.Routes
import com.autoexpert.diagnostic.ui.components.AppScaffold
import com.autoexpert.diagnostic.ui.components.Banner
import com.autoexpert.diagnostic.ui.components.BannerKind
import com.autoexpert.diagnostic.ui.components.Dropdown
import com.autoexpert.diagnostic.ui.components.EmptyState
import com.autoexpert.diagnostic.ui.components.ScreenColumn
import com.autoexpert.diagnostic.ui.components.SectionCard
import com.autoexpert.diagnostic.ui.tr
import com.autoexpert.engine.Txt
import com.autoexpert.sim.GND
import com.autoexpert.sim.Ignition
import com.autoexpert.sim.MeterMode
import com.autoexpert.sim.Scenario
import com.autoexpert.sim.Scenarios
import com.autoexpert.sim.SimState
import com.autoexpert.sim.Symbol
import com.autoexpert.sim.VirtualMultimeter
import com.autoexpert.sim.WorkOrder
import kotlin.math.abs
import kotlin.math.hypot

@Composable
fun SimulationBanner() = Banner(
    tr("Simulation pédagogique : les valeurs affichées sont calculées sur un véhicule virtuel, ce ne sont pas des mesures réelles. Pour un vrai véhicule, utilisez un adaptateur OBD2 ou un multimètre réel.",
        "Training simulation: values are computed on a virtual vehicle, they are not real measurements. For a real vehicle, use an OBD2 adapter or a real multimeter.",
        "محاكاة تعليمية: القيم محسوبة على مركبة افتراضية وليست قياسات حقيقية."),
    BannerKind.WARNING, Modifier.testTag("simulation_banner"),
)

/** Hub of the virtual workshop. */
@Composable
fun SimHubScreen(container: AppContainer, go: (String) -> Unit, back: () -> Unit) {
    val lang = LocalLang.current
    val order by container.workOrder.collectAsState()
    AppScaffold(tr("Atelier virtuel", "Virtual workshop", "الورشة الافتراضية"), back) { pad ->
        ScreenColumn(pad) {
            SimulationBanner()
            SectionCard(tr("Ordre de réparation (panne cachée)", "Work order (hidden fault)", "أمر إصلاح (عطل مخفي)")) {
                Text(tr("Un véhicule virtuel arrive avec une plainte client. Mesurez avec le multimètre, interprétez, puis donnez votre diagnostic : l'application corrige et explique.",
                    "A virtual vehicle arrives with a customer complaint. Measure with the multimeter, interpret, then give your diagnosis: the app grades and explains.", "مركبة افتراضية بشكوى عميل. قِس ثم شخّص."),
                    style = MaterialTheme.typography.bodySmall)
                val o = order
                if (o != null && !o.finished) OutlinedButton(onClick = { go(Routes.simCircuit(o.scenarioId, true)) }) { Text(tr("Reprendre l'ordre en cours", "Resume current order", "متابعة الأمر الحالي")) }
                Button(onClick = {
                    val w = WorkOrder.random()
                    container.workOrder.value = w
                    go(Routes.simCircuit(w.scenarioId, true))
                }, modifier = Modifier.testTag("new_work_order")) { Text(tr("Nouvel ordre de réparation", "New work order", "أمر إصلاح جديد")) }
            }
            SectionCard(tr("Circuits (mode libre)", "Circuits (free mode)", "الدوائر (وضع حر)")) {
                Text(tr("Choisissez un circuit et injectez vous-même une panne pour voir son effet sur les mesures.", "Pick a circuit and inject a fault yourself to see its effect on measurements.", "اختر دائرة وأدخل عطلا."), style = MaterialTheme.typography.bodySmall)
                Scenarios.all.forEach { s ->
                    TextButton(onClick = { go(Routes.simCircuit(s.id, false)) }, modifier = Modifier.testTag("scenario_${s.id}")) { Text(s.title.get(lang)) }
                }
            }
            SectionCard(tr("Oscilloscope virtuel", "Virtual oscilloscope", "راسم الإشارة الافتراضي")) {
                Text(tr("Signaux typiques de capteurs et d'actionneurs, normaux ou en panne, avec mesure de fréquence et d'amplitude.", "Typical sensor and actuator signals, normal or faulty, with frequency and amplitude readings.", "إشارات نموذجية."), style = MaterialTheme.typography.bodySmall)
                Button(onClick = { go(Routes.SIM_SCOPE) }, modifier = Modifier.testTag("open_scope")) { Text(tr("Ouvrir l'oscilloscope", "Open the oscilloscope", "فتح راسم الإشارة")) }
            }
        }
    }
}

private val INK = Color(0xFF263238)
private val CURRENT = Color(0xFFFF8F00)
private val PAPER = Color(0xFFFAFAF7)
private val PROBE_RED = Color(0xFFD32F2F)
private val PROBE_BLACK = Color(0xFF111111)

/** Circuit workbench: clickable schematic, controls, multimeter, observations; work-order mode when [order] is true. */
@Composable
fun CircuitScreen(container: AppContainer, scenarioId: String, orderMode: Boolean, go: (String) -> Unit, back: () -> Unit) {
    val lang = LocalLang.current
    val s = Scenarios.byId(scenarioId)
    val orderState by container.workOrder.collectAsState()
    AppScaffold(s?.title?.get(lang) ?: "?", back) { pad ->
        ScreenColumn(pad) {
            if (s == null) { EmptyState(tr("Circuit introuvable.", "Circuit not found.", "غير موجود.")); return@ScreenColumn }
            val order = if (orderMode) orderState?.takeIf { it.scenarioId == s.id } else null
            var freeFault by remember(s.id) { mutableStateOf<String?>(null) }
            val fault = if (orderMode) order?.faultId else freeFault
            var state by remember(s.id) { mutableStateOf(SimState()) }
            var mode by remember { mutableStateOf(MeterMode.DC_VOLTS) }
            var red by remember(s.id) { mutableStateOf<String?>(null) }
            var black by remember(s.id) { mutableStateOf<String?>(null) }
            var redActive by remember { mutableStateOf(true) }
            var clamp by remember(s.id) { mutableStateOf<String?>(null) }
            var selectedPart by remember(s.id) { mutableStateOf<String?>(null) }
            var answering by remember { mutableStateOf(false) }

            val sol = remember(s, state, fault) { s.solve(state, fault) }
            val reading = VirtualMultimeter.measure(s, state, fault, mode, red, black, clamp)

            SimulationBanner()
            if (orderMode) {
                if (order == null) { EmptyState(tr("Aucun ordre en cours.", "No current order.", "لا يوجد أمر.")); return@ScreenColumn }
                SectionCard(tr("Ordre de réparation", "Work order", "أمر الإصلاح")) {
                    Text(tr("Plainte du client :", "Customer complaint:", "شكوى العميل:"), fontWeight = FontWeight.SemiBold)
                    Text("« " + order.complaint.get(lang) + " »", Modifier.testTag("complaint"))
                    Text(s.description.get(lang), style = MaterialTheme.typography.bodySmall)
                }
            } else SectionCard(tr("Panne injectée (mode libre)", "Injected fault (free mode)", "العطل المحقون")) {
                Text(s.description.get(lang), style = MaterialTheme.typography.bodySmall)
                Dropdown(tr("Panne", "Fault", "العطل"), listOf<String?>(null) + s.faults.map { it.id }, freeFault,
                    { id: String? -> id?.let { f -> s.faults.first { it.id == f }.name.get(lang) } ?: Txt("Aucune panne", "No fault", "بدون عطل").get(lang) }, { freeFault = it })
            }

            SectionCard(tr("Commandes du véhicule", "Vehicle controls", "التحكم")) {
                if (s.controls.ignition) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Ignition.entries.forEach { ig ->
                        FilterChip(state.ignition == ig, { state = state.copy(ignition = ig) }, label = { Text(ignitionLabel(ig).get(lang)) }, modifier = Modifier.testTag("ign_${ig.name}"))
                    }
                }
                SwitchRow(tr("Batterie branchée", "Battery connected", "البطارية موصولة"), state.batteryConnected, "battery_switch") { state = state.copy(batteryConnected = it) }
                if (s.controls.unplug) SwitchRow(tr("Connecteur du composant débranché", "Component connector unplugged", "الموصل مفصول"), state.componentUnplugged, "unplug_switch") { state = state.copy(componentUnplugged = it) }
                s.controls.switch?.let { label -> SwitchRow(label.get(lang), state.switchOn, "load_switch") { state = state.copy(switchOn = it) } }
                s.controls.sensorInput?.let { label ->
                    Text(label.get(lang) + " : ${(state.sensorInput * 100).toInt()} %", style = MaterialTheme.typography.bodySmall)
                    Slider(state.sensorInput.toFloat(), { state = state.copy(sensorInput = it.toDouble()) })
                }
            }

            // Schematic
            val measurer = rememberTextMeasurer()
            Box(
                Modifier.fillMaxWidth().aspectRatio(1000f / 620f).clip(RoundedCornerShape(12.dp)).background(PAPER)
                    .border(1.dp, Color(0xFFB0BEC5), RoundedCornerShape(12.dp)).testTag("circuit_canvas")
                    .pointerInput(s.id, mode, redActive) {
                        detectTapGestures { p ->
                            val k = size.width / 1000f
                            val tp = s.testPoints.minByOrNull { hypot(it.x * k - p.x, it.y * k - p.y) }
                            val part = s.parts.minByOrNull { pt -> val m = mid(s, pt); hypot(m.x * k - p.x, m.y * k - p.y) }
                            val dTp = tp?.let { hypot(it.x * k - p.x, it.y * k - p.y) } ?: Float.MAX_VALUE
                            val dPart = part?.let { val m = mid(s, it); hypot(m.x * k - p.x, m.y * k - p.y) } ?: Float.MAX_VALUE
                            if (tp != null && dTp < 40 * k && dTp <= dPart) {
                                if (mode == MeterMode.AMPS_CLAMP) return@detectTapGestures
                                if (redActive) { red = tp.node; redActive = false } else { black = tp.node; redActive = true }
                            } else if (part != null && dPart < 60 * k) {
                                selectedPart = part.elementId
                                if (mode == MeterMode.AMPS_CLAMP) clamp = part.elementId
                            }
                        }
                    },
            ) {
                Canvas(Modifier.fillMaxWidth().aspectRatio(1000f / 620f)) {
                    val k = size.width / 1000f
                    s.parts.forEach { part ->
                        val i = abs(sol.current(part.elementId))
                        val a = s.point(part.a); val b = s.point(part.b)
                        val color = if (i > 0.05) CURRENT else INK
                        val w = if (i > 0.05) 5f else 3f
                        val corner = Offset(b.x * k, a.y * k)
                        drawLine(color, Offset(a.x * k, a.y * k), corner, w)
                        drawLine(color, corner, Offset(b.x * k, b.y * k), w)
                        drawSymbol(part.symbol, mid(s, part).let { Offset(it.x * k, it.y * k) }, k, i, part.elementId == selectedPart || part.elementId == clamp)
                    }
                    s.testPoints.forEach { tp ->
                        val c = Offset(tp.x * k, tp.y * k)
                        val isRed = tp.node == red; val isBlack = tp.node == black
                        drawCircle(if (isRed) PROBE_RED else if (isBlack) PROBE_BLACK else Color.White, 11f * k * 1.4f, c)
                        drawCircle(INK, 11f * k * 1.4f, c, style = Stroke(2.5f))
                        if (tp.node == GND) {
                            drawLine(INK, Offset(c.x - 14 * k, c.y + 20 * k), Offset(c.x + 14 * k, c.y + 20 * k), 3f)
                            drawLine(INK, Offset(c.x - 8 * k, c.y + 27 * k), Offset(c.x + 8 * k, c.y + 27 * k), 3f)
                        }
                        val lbl = measurer.measure(shortLabel(tp.node), TextStyle(color = INK, fontSize = 10.sp, fontWeight = FontWeight.Bold))
                        drawText(lbl, topLeft = Offset(c.x + 14 * k, c.y - 26 * k))
                    }
                }
            }
            Text(tr("Touchez un point pour y poser la pointe ", "Tap a point to place the ", "المس نقطة لوضع المسبار ") +
                (if (redActive) tr("ROUGE", "RED probe", "الأحمر") else tr("NOIRE", "BLACK probe", "الأسود")) +
                tr(". En mode pince, touchez un élément.", ". In clamp mode, tap an element.", "."), style = MaterialTheme.typography.bodySmall)
            selectedPart?.let { id -> s.parts.firstOrNull { it.elementId == id } }?.let { Text(tr("Élément : ", "Element: ", "العنصر: ") + it.label.get(lang), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold) }

            // Multimeter
            SectionCard(tr("Multimètre virtuel", "Virtual multimeter", "المقياس الافتراضي")) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MeterMode.entries.forEach { m -> FilterChip(mode == m, { mode = m }, label = { Text(meterLabel(m).get(lang)) }, modifier = Modifier.testTag("meter_${m.name}")) }
                }
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color(0xFF9EB39A)).padding(12.dp), contentAlignment = Alignment.CenterEnd) {
                    Text(reading.display, fontFamily = FontFamily.Monospace, fontSize = 34.sp, fontWeight = FontWeight.Bold, color = Color(0xFF102010), modifier = Modifier.testTag("meter_display"))
                }
                if (reading.beep) Text("🔊 " + tr("Bip de continuité", "Continuity beep", "صفارة"), style = MaterialTheme.typography.bodySmall)
                reading.note?.let { Banner(it.get(lang), BannerKind.WARNING) }
                if (mode != MeterMode.AMPS_CLAMP) {
                    ProbeLine(PROBE_RED, tr("Pointe rouge", "Red probe", "المسبار الأحمر"), red?.let { s.point(it).label.get(lang) }, redActive) { redActive = true }
                    ProbeLine(PROBE_BLACK, tr("Pointe noire", "Black probe", "المسبار الأسود"), black?.let { s.point(it).label.get(lang) }, !redActive) { redActive = false }
                } else Text(tr("Pince sur : ", "Clamp on: ", "الملقط على: ") + (clamp?.let { c -> s.parts.firstOrNull { it.elementId == c }?.label?.get(lang) } ?: "—"), style = MaterialTheme.typography.bodySmall)
                if (orderMode && order != null && !order.finished) OutlinedButton(onClick = {
                    val where = if (mode == MeterMode.AMPS_CLAMP) (clamp?.let { c -> s.parts.firstOrNull { it.elementId == c }?.label?.get(lang) } ?: "?")
                    else "${red?.let { s.point(it).label.get(lang) } ?: "?"} → ${black?.let { s.point(it).label.get(lang) } ?: "?"}"
                    container.workOrder.value = order.record("${meterLabel(mode).get(lang)} | $where | ${ignitionLabel(state.ignition).get(lang)} | ${reading.display}")
                }, modifier = Modifier.testTag("note_measure")) { Text(tr("Noter cette mesure", "Record this measurement", "سجل القياس")) }
            }

            SectionCard(tr("Constat sur le véhicule", "What you observe", "الملاحظات")) {
                s.observations(sol, state, fault).forEach { o -> Text((if (o.ok) "✓ " else "✗ ") + o.text.get(lang), color = if (o.ok) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error) }
            }

            if (orderMode && order != null) {
                if (order.log.isNotEmpty()) SectionCard(tr("Mesures notées", "Recorded measurements", "القياسات المسجلة") + " (${order.log.size})") {
                    order.log.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                }
                if (!order.finished) {
                    if (!answering) Button(onClick = { answering = true }, modifier = Modifier.testTag("give_diagnosis")) { Text(tr("Donner mon diagnostic", "Give my diagnosis", "قدم تشخيصي")) }
                    else SectionCard(tr("Votre diagnostic", "Your diagnosis", "تشخيصك")) {
                        (s.faults.map { it.id to it.name.get(lang) } + (WorkOrder.NO_FAULT to Txt("Aucune panne", "No fault", "لا عطل").get(lang))).forEach { (id, name) ->
                            val choose = { container.workOrder.value = order.copy(answer = id); answering = false }
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable(onClick = choose).testTag("answer_$id")) {
                                RadioButton(false, choose)
                                Text(name)
                            }
                        }
                    }
                } else WorkOrderResult(order, s, lang, onNew = {
                    val w = WorkOrder.random()
                    container.workOrder.value = w
                    go(Routes.simCircuit(w.scenarioId, true))
                })
            }
        }
    }
}

@Composable
private fun WorkOrderResult(order: WorkOrder, s: Scenario, lang: String, onNew: () -> Unit) {
    val f = order.faultId?.let { id -> s.faults.first { it.id == id } }
    SectionCard(tr("Correction", "Result", "النتيجة"), Modifier.testTag("order_result")) {
        if (order.correct) Banner(tr("Diagnostic exact ! Score : ", "Correct diagnosis! Score: ", "تشخيص صحيح! النتيجة: ") + order.score + "/100", BannerKind.OK)
        else Banner(tr("Diagnostic incorrect.", "Incorrect diagnosis.", "تشخيص خاطئ."), BannerKind.DANGER)
        Text(tr("Panne réelle : ", "Actual fault: ", "العطل الحقيقي: ") + (f?.name?.get(lang) ?: Txt("aucune panne", "no fault", "لا عطل").get(lang)), fontWeight = FontWeight.SemiBold)
        f?.let {
            Text(tr("Comment la trouver : ", "How to find it: ", "كيف تجده: ") + it.explanation.get(lang))
            Text(tr("Réparation : ", "Repair: ", "الإصلاح: ") + it.repair.get(lang))
        }
        Text(tr("Mesures notées : ", "Measurements recorded: ", "القياسات: ") + order.log.size, style = MaterialTheme.typography.bodySmall)
        Button(onClick = onNew) { Text(tr("Ordre suivant", "Next order", "الأمر التالي")) }
    }
}

@Composable
private fun SwitchRow(label: String, value: Boolean, tag: String, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(value, onChange, modifier = Modifier.testTag(tag))
    }
}

@Composable
private fun ProbeLine(color: Color, label: String, where: String?, active: Boolean, onSelect: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Box(Modifier.size(14.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(8.dp))
        Text("$label : " + (where ?: "—"), Modifier.weight(1f), fontWeight = if (active) FontWeight.Bold else FontWeight.Normal, style = MaterialTheme.typography.bodySmall)
        TextButton(onClick = onSelect) { Text(if (active) "●" else "○") }
    }
}

fun ignitionLabel(i: Ignition): Txt = when (i) {
    Ignition.OFF -> Txt("Contact coupé", "Ignition off", "مغلق")
    Ignition.ON -> Txt("Contact mis", "Ignition on", "مفتوح")
    Ignition.CRANK -> Txt("Démarrage", "Cranking", "تشغيل")
    Ignition.RUN -> Txt("Moteur tournant", "Engine running", "المحرك يعمل")
}

fun meterLabel(m: MeterMode): Txt = when (m) {
    MeterMode.DC_VOLTS -> Txt("V ⎓", "V ⎓", "فولت")
    MeterMode.OHMS -> Txt("Ω", "Ω", "أوم")
    MeterMode.CONTINUITY -> Txt("Continuité", "Continuity", "استمرارية")
    MeterMode.AMPS_CLAMP -> Txt("Pince A", "Clamp A", "ملقط أمبير")
}

private fun shortLabel(node: String) = if (node == GND) "−" else node

private fun mid(s: Scenario, part: com.autoexpert.sim.Part): Offset {
    val a = s.point(part.a); val b = s.point(part.b)
    // Symbol sits on the longer leg of the L-shaped connection.
    return if (abs(b.x - a.x) >= abs(b.y - a.y)) Offset((a.x + b.x) / 2, a.y) else Offset(b.x, (a.y + b.y) / 2)
}

private fun DrawScope.drawSymbol(sym: Symbol, c: Offset, k: Float, current: Double, selected: Boolean) {
    val r = 22f * k
    val hl = if (selected) Color(0xFFFFC400) else Color.Transparent
    if (selected) drawCircle(hl, r * 1.6f, c)
    when (sym) {
        Symbol.WIRE -> Unit
        Symbol.BATTERY -> {
            drawRect(Color.White, Offset(c.x - r, c.y - r * 0.7f), Size(2 * r, 1.4f * r)); drawRect(INK, Offset(c.x - r, c.y - r * 0.7f), Size(2 * r, 1.4f * r), style = Stroke(3f))
            drawLine(Color(0xFFD32F2F), Offset(c.x - r * 0.6f, c.y - r * 0.3f), Offset(c.x - r * 0.2f, c.y - r * 0.3f), 3f)
            drawLine(INK, Offset(c.x + r * 0.2f, c.y - r * 0.3f), Offset(c.x + r * 0.6f, c.y - r * 0.3f), 3f)
        }
        Symbol.FUSE -> { drawRect(Color.White, Offset(c.x - r, c.y - r / 3), Size(2 * r, 2 * r / 3)); drawRect(INK, Offset(c.x - r, c.y - r / 3), Size(2 * r, 2 * r / 3), style = Stroke(3f)) }
        Symbol.SWITCH, Symbol.CONTACT -> {
            drawCircle(Color.White, r * 0.9f, c); drawCircle(INK, r * 0.9f, c, style = Stroke(3f))
            val closed = current > 0.05
            drawLine(INK, Offset(c.x - r * 0.6f, c.y), if (closed) Offset(c.x + r * 0.6f, c.y) else Offset(c.x + r * 0.4f, c.y - r * 0.6f), 3f)
        }
        Symbol.LAMP -> {
            val glow = (current / 1.8).coerceIn(0.0, 1.0).toFloat()
            drawCircle(Color(1f, 0.85f, 0.2f, glow), r * 1.3f, c)
            drawCircle(Color.White.copy(alpha = 1f - glow * 0.6f), r, c); drawCircle(INK, r, c, style = Stroke(3f))
            drawLine(INK, Offset(c.x - r * 0.7f, c.y - r * 0.7f), Offset(c.x + r * 0.7f, c.y + r * 0.7f), 2.5f)
            drawLine(INK, Offset(c.x - r * 0.7f, c.y + r * 0.7f), Offset(c.x + r * 0.7f, c.y - r * 0.7f), 2.5f)
        }
        Symbol.MOTOR, Symbol.ALTERNATOR -> {
            drawCircle(Color.White, r, c); drawCircle(if (current > 5) CURRENT else INK, r, c, style = Stroke(4f))
        }
        Symbol.COIL -> { drawRect(Color.White, Offset(c.x - r * 0.5f, c.y - r), Size(r, 2 * r)); drawRect(INK, Offset(c.x - r * 0.5f, c.y - r), Size(r, 2 * r), style = Stroke(3f)) }
        Symbol.RESISTOR, Symbol.SENSOR, Symbol.LOAD -> { drawRect(Color.White, Offset(c.x - r * 0.4f, c.y - r), Size(r * 0.8f, 2 * r)); drawRect(INK, Offset(c.x - r * 0.4f, c.y - r), Size(r * 0.8f, 2 * r), style = Stroke(3f)) }
        Symbol.ECU_SUPPLY, Symbol.ECU_DRIVER -> { drawRect(Color(0xFFDCE6F2), Offset(c.x - r, c.y - r), Size(2 * r, 2 * r)); drawRect(INK, Offset(c.x - r, c.y - r), Size(2 * r, 2 * r), style = Stroke(3f)) }
    }
}
