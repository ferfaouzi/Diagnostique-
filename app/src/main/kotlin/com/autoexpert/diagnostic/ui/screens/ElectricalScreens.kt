package com.autoexpert.diagnostic.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import com.autoexpert.diagnostic.AppContainer
import com.autoexpert.diagnostic.core.AppSettings
import com.autoexpert.diagnostic.ui.L
import com.autoexpert.diagnostic.ui.Routes
import com.autoexpert.diagnostic.ui.components.AppScaffold
import com.autoexpert.diagnostic.ui.components.Banner
import com.autoexpert.diagnostic.ui.components.BannerKind
import com.autoexpert.diagnostic.ui.components.NumberField
import com.autoexpert.diagnostic.ui.components.ScreenColumn
import com.autoexpert.diagnostic.ui.components.SectionCard
import com.autoexpert.diagnostic.ui.lang
import com.autoexpert.diagnostic.ui.t
import com.autoexpert.diagnostic.ui.theme.Palette
import com.autoexpert.diagnostic.ui.tr
import com.autoexpert.electrical.ElectricalProcedures
import com.autoexpert.electrical.ProcedureRunner
import com.autoexpert.electrical.Severity
import com.autoexpert.electrical.Step
import com.autoexpert.engine.Txt
import kotlinx.coroutines.launch

private fun severityColor(s: Severity): Color = when (s) {
    Severity.OK -> Palette.Ok
    Severity.INFO -> Palette.BlueLight
    Severity.WARNING -> Palette.Warn
    Severity.FAULT -> Palette.Danger
}

@Composable
fun ElectricalScreen(container: AppContainer, settings: AppSettings, go: (String) -> Unit, back: () -> Unit) {
    val scope = rememberCoroutineScope()
    AppScaffold(tr("Électricité automobile", "Automotive electrics", "كهرباء السيارات"), back) { pad ->
        ScreenColumn(pad) {
            SectionCard(tr("Tension du réseau de bord", "Vehicle system voltage", "جهد الشبكة")) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(12, 24).forEach { v ->
                        FilterChip(settings.systemVoltage == v, { scope.launch { container.settings.setSystemVoltage(v) } }, label = { Text("$v V") })
                    }
                }
                Text(tr("Les seuils de tension sont adaptés automatiquement (×2 en 24 V).", "Voltage thresholds adapt automatically (×2 on 24 V).", "تتكيف العتبات تلقائيا."), style = MaterialTheme.typography.bodySmall)
            }
            Banner(tr("Ne jamais ponter un circuit, alimenter directement un calculateur ou mesurer sur un airbag ou un circuit haute tension. Suivez uniquement les procédures ci-dessous ou celles du constructeur.",
                "Never bridge a circuit, feed an ECU directly or measure on an airbag or high-voltage circuit. Follow only the procedures below or the manufacturer's.",
                "لا تقم أبدا بتوصيل دائرة مباشرة أو تغذية حاسوب أو القياس على الوسائد أو دائرة الجهد العالي."), BannerKind.DANGER)
            ElectricalProcedures.all.forEach { p ->
                Card(onClick = { go(Routes.procedure(p.id)) }, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp)) {
                        Text(p.title.t(), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(p.description.t(), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            OutlinedButton(onClick = { go(Routes.library("electrical")) }, modifier = Modifier.fillMaxWidth()) { Text(tr("Pannes électriques de la base", "Electrical faults in the base", "الأعطال الكهربائية")) }
        }
    }
}

@Composable
fun ProcedureScreen(container: AppContainer, settings: AppSettings, id: String, go: (String) -> Unit, back: () -> Unit) {
    val procedure = remember(id) { ElectricalProcedures.byId(id) }
    val l = lang()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    if (procedure == null) { AppScaffold("?", back) { ScreenColumn(it) { Text("Procédure inconnue") } }; return }
    var runner by remember(id, settings.systemVoltage) { mutableStateOf(ProcedureRunner(procedure, settings.systemVoltage)) }
    var value by remember { mutableStateOf("") }
    var sent by remember { mutableStateOf(false) }

    AppScaffold(procedure.title.t(), back, snackbar) { pad ->
        ScreenColumn(pad) {
            procedure.warning?.let { Banner(it.t(), BannerKind.DANGER) }
            if (runner.history.isEmpty()) com.autoexpert.diagnostic.ui.components.IllustrationCard(com.autoexpert.diagnostic.ui.components.Illustrations.forProcedure(procedure.id))
            if (runner.history.isEmpty()) SectionCard(tr("Outillage", "Tools", "الأدوات")) {
                procedure.tools.forEach { Text("• " + it.t(), style = MaterialTheme.typography.bodySmall) }
                Text(tr("Réseau : ", "System: ", "الشبكة: ") + settings.systemVoltage + " V", style = MaterialTheme.typography.bodySmall)
            }
            // History
            runner.history.forEach { h ->
                val step = procedure.steps[h.stepId]
                Column {
                    Text((step?.title?.t() ?: h.stepId) + " : " + h.input.let { inp -> if (step is Step.Choice) step.options.firstOrNull { it.label.fr == inp }?.label?.get(l) ?: inp else inp },
                        style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                    h.verdict?.let { Text(it.t(), style = MaterialTheme.typography.bodySmall, color = severityColor(h.severity)) }
                }
            }
            if (runner.history.isNotEmpty()) HorizontalDivider()

            when (val step = runner.current) {
                is Step.Measure -> SectionCard(step.title.t()) {
                    Text(step.instruction.t())
                    step.safety?.let { Banner(it.t(), BannerKind.WARNING) }
                    Text(tr("Plages d'interprétation : ", "Interpretation ranges: ", "نطاقات التفسير: "), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    runner.scaledRanges(step).forEach { r ->
                        val range = when {
                            r.min != null && r.max != null -> "${L.num(r.min!!)} – ${L.num(r.max!!)}"
                            r.min != null -> "≥ ${L.num(r.min!!)}"
                            r.max != null -> "≤ ${L.num(r.max!!)}"
                            else -> "*"
                        }
                        Text("$range ${step.unit} : " + r.verdict.t(), style = MaterialTheme.typography.bodySmall, color = severityColor(r.severity))
                    }
                    NumberField(tr("Valeur mesurée", "Measured value", "القيمة المقاسة"), value, { value = it }, suffix = step.unit)
                    Button(enabled = value.replace(',', '.').toDoubleOrNull() != null, onClick = {
                        runner = runner.answerMeasure(value.replace(',', '.').toDouble()); value = ""
                    }) { Text(tr("Valider", "Confirm", "تأكيد")) }
                }
                is Step.Choice -> SectionCard(step.title.t()) {
                    Text(step.instruction.t())
                    step.safety?.let { Banner(it.t(), BannerKind.WARNING) }
                    step.options.forEachIndexed { i, o ->
                        OutlinedButton(onClick = { runner = runner.answerChoice(i) }, modifier = Modifier.fillMaxWidth()) { Text(o.label.t()) }
                    }
                }
                is Step.Conclusion -> SectionCard(step.title.t()) {
                    Text(step.instruction.t(), color = severityColor(step.severity), fontWeight = FontWeight.Medium)
                    step.safety?.let { Banner(it.t(), BannerKind.WARNING) }
                }
                null -> SectionCard { Text(tr("Procédure terminée.", "Procedure finished.", "انتهى الإجراء.")) }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (runner.history.isNotEmpty()) TextButton(onClick = { runner = runner.back(); sent = false }) { Text(tr("Étape précédente", "Previous step", "الخطوة السابقة")) }
                if (runner.history.isNotEmpty()) TextButton(onClick = { runner = ProcedureRunner(procedure, settings.systemVoltage); sent = false }) { Text(tr("Recommencer", "Restart", "إعادة")) }
            }
            if (runner.finished && runner.findings.isNotEmpty()) {
                Button(enabled = !sent, modifier = Modifier.fillMaxWidth(), onClick = {
                    val ctl = container.diagnosis
                    val st = ctl.state.value
                    if (st.case.symptoms.isEmpty() && st.case.dtcs.isEmpty() && st.case.measurements.isEmpty()) {
                        ctl.start(st.case.vehicle, st.vehicleId, st.vehicleLabel.ifBlank { Txt("Sans véhicule", "No vehicle", "بدون مركبة").get(l) }, "MANUAL")
                    }
                    ctl.addMeasurements(runner.findings)
                    sent = true
                    scope.launch { snackbar.showSnackbar(Txt("Mesures ajoutées au diagnostic", "Measurements added to diagnosis", "أضيفت القياسات").get(l)) }
                }) { Text(if (sent) tr("Ajouté ✓", "Added ✓", "أضيف ✓") else tr("Ajouter les constats au diagnostic", "Add findings to the diagnosis", "إضافة النتائج إلى التشخيص")) }
                if (sent) OutlinedButton(onClick = { go(Routes.WORKSPACE) }, modifier = Modifier.fillMaxWidth()) { Text(tr("Ouvrir le diagnostic", "Open diagnosis", "فتح التشخيص")) }
            }
        }
    }
}
