package com.autoexpert.diagnostic.ui.screens

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.autoexpert.ai.LocalModels
import com.autoexpert.db.VehicleEntity
import com.autoexpert.db.toProfile
import com.autoexpert.diagnostic.AppContainer
import com.autoexpert.diagnostic.core.AppSettings
import com.autoexpert.diagnostic.core.DiagnosisController
import com.autoexpert.diagnostic.ui.L
import com.autoexpert.diagnostic.ui.Routes
import com.autoexpert.diagnostic.ui.components.AppScaffold
import com.autoexpert.diagnostic.ui.components.Banner
import com.autoexpert.diagnostic.ui.components.BannerKind
import com.autoexpert.diagnostic.ui.components.Dropdown
import com.autoexpert.diagnostic.ui.components.EmptyState
import com.autoexpert.diagnostic.ui.components.Pill
import com.autoexpert.diagnostic.ui.components.ProbabilityBar
import com.autoexpert.diagnostic.ui.components.ScreenColumn
import com.autoexpert.diagnostic.ui.components.SectionCard
import com.autoexpert.diagnostic.ui.lang
import com.autoexpert.diagnostic.ui.t
import com.autoexpert.diagnostic.ui.theme.Palette
import com.autoexpert.diagnostic.ui.tr
import com.autoexpert.dtc.DtcCode
import com.autoexpert.engine.CauseAssessment
import com.autoexpert.engine.DataScope
import com.autoexpert.engine.FuelType
import com.autoexpert.engine.KnowledgeBase
import com.autoexpert.engine.SafetyLevel
import com.autoexpert.engine.Txt
import com.autoexpert.engine.VehicleProfile
import com.autoexpert.reports.PdfReportWriter
import com.autoexpert.reports.ReportBuilder
import com.autoexpert.reports.ReportLiveValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val CATEGORY_LABELS = mapOf(
    "start" to Txt("Démarrage", "Starting", "التشغيل"),
    "idle" to Txt("Ralenti", "Idle", "الدوران البطيء"),
    "performance" to Txt("Performances", "Performance", "الأداء"),
    "smoke" to Txt("Fumées", "Smoke", "الدخان"),
    "noise" to Txt("Bruits", "Noises", "الأصوات"),
    "warning" to Txt("Voyants", "Warning lights", "أضواء التحذير"),
    "consumption" to Txt("Consommation", "Consumption", "الاستهلاك"),
    "cooling" to Txt("Refroidissement", "Cooling", "التبريد"),
    "electrical" to Txt("Électricité", "Electrics", "الكهرباء"),
    "transmission" to Txt("Transmission", "Transmission", "النقل"),
    "chassis" to Txt("Châssis", "Chassis", "الهيكل"),
    "safety" to Txt("Sécurité", "Safety", "السلامة"),
)

private fun categoryLabel(c: String) = CATEGORY_LABELS[c] ?: Txt(c)

/** Vehicle used when the user starts a quick diagnosis without a saved vehicle. */
private fun quickProfile(fuel: FuelType?) = VehicleProfile(fuel = fuel)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DiagnosisSetupScreen(container: AppContainer, settings: AppSettings, mode: String, go: (String) -> Unit, back: () -> Unit) {
    val kb by container.knowledge.knowledgeBase.collectAsState()
    val current by container.diagnosis.state.collectAsState()
    val l = lang()
    val vehicles by container.db.vehicles().observeAll().collectAsState(initial = emptyList())
    var vehicle by remember { mutableStateOf<VehicleEntity?>(null) }
    var vehicleChosen by remember { mutableStateOf(false) }
    val active by produceState<VehicleEntity?>(null, settings.activeVehicleId) { value = settings.activeVehicleId?.let { container.db.vehicles().get(it) } }
    if (!vehicleChosen && active != null && vehicle == null) { vehicle = active; vehicleChosen = true }
    val defaultFuel = when (mode) { "petrol" -> FuelType.PETROL; "diesel" -> FuelType.DIESEL; else -> null }
    var fuel by remember { mutableStateOf(defaultFuel) }
    val selected = remember { mutableStateListOf<String>() }
    val dtcs = remember { mutableStateListOf<String>() }
    var dtcInput by remember { mutableStateOf("") }
    var dtcError by remember { mutableStateOf(false) }
    var category by rememberSaveable { mutableStateOf<String?>(null) }
    var query by rememberSaveable { mutableStateOf("") }

    val profile = vehicle?.toProfile() ?: quickProfile(fuel)
    val symptoms = kb.symptoms.values.filter { it.applicability.matches(profile) }
    val categories = symptoms.map { it.category }.distinct()
    val visible = symptoms.filter { (category == null || it.category == category) && (query.isBlank() || it.name.get(l).contains(query, ignoreCase = true)) }

    val title = when (mode) {
        "quick" -> tr("Diagnostic rapide", "Quick diagnosis", "تشخيص سريع")
        "petrol" -> tr("Diagnostic moteur essence", "Petrol engine diagnosis", "تشخيص محرك البنزين")
        "diesel" -> tr("Diagnostic moteur diesel", "Diesel engine diagnosis", "تشخيص محرك الديزل")
        else -> tr("Diagnostic manuel", "Manual diagnosis", "تشخيص يدوي")
    }
    AppScaffold(title, back) { pad ->
        ScreenColumn(pad) {
            if (current.case.symptoms.isNotEmpty() || current.case.dtcs.isNotEmpty()) {
                Banner(tr("Un diagnostic est en cours : ", "A diagnosis is in progress: ", "يوجد تشخيص جارٍ: ") + current.vehicleLabel.ifBlank { "-" })
                OutlinedButton(onClick = { go(Routes.WORKSPACE) }, modifier = Modifier.fillMaxWidth()) { Text(tr("Reprendre le diagnostic en cours", "Resume current diagnosis", "استئناف التشخيص الجاري")) }
            }
            SectionCard(tr("1. Véhicule", "1. Vehicle", "1. المركبة")) {
                val noVehicle = tr("Aucun (diagnostic sans véhicule)", "None (no vehicle)", "بدون مركبة")
                Dropdown(tr("Véhicule enregistré", "Saved vehicle", "مركبة محفوظة"), listOf<VehicleEntity?>(null) + vehicles, vehicle,
                    { it?.label ?: noVehicle }, { vehicle = it; vehicleChosen = true })
                if (vehicle == null) {
                    Dropdown(tr("Énergie", "Fuel", "الوقود"), listOf<FuelType?>(null) + FuelType.entries, fuel, { L.fuel(it).get(l) }, { fuel = it })
                    Text(tr("Sans véhicule précis, seules les causes génériques sont proposées.", "Without a specific vehicle only generic causes are proposed.", "بدون مركبة محددة تقترح الأسباب العامة فقط."),
                        style = MaterialTheme.typography.bodySmall)
                } else Text(L.vehicleSummary(profile, l), style = MaterialTheme.typography.bodySmall)
            }
            SectionCard(tr("2. Symptômes (le premier choisi = principal)", "2. Symptoms (first chosen = main)", "2. الأعراض (الأول = الرئيسي)")) {
                OutlinedTextField(query, { query = it }, label = { Text(tr("Rechercher un symptôme", "Search a symptom", "ابحث عن عرض")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(category == null, { category = null }, label = { Text(tr("Tous", "All", "الكل")) })
                    categories.forEach { c -> FilterChip(category == c, { category = if (category == c) null else c }, label = { Text(categoryLabel(c).t()) }) }
                }
                visible.forEach { s ->
                    val idx = selected.indexOf(s.id)
                    Row(Modifier.fillMaxWidth().clickable { if (idx >= 0) selected.remove(s.id) else selected.add(s.id) }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        androidx.compose.material3.Checkbox(idx >= 0, { if (idx >= 0) selected.remove(s.id) else selected.add(s.id) })
                        Text(s.name.t(), Modifier.weight(1f))
                        if (idx == 0) Pill(tr("principal", "main", "رئيسي"), Palette.Blue)
                        if (s.safety != SafetyLevel.NONE) Pill(L.safety(s.safety).t(), Palette.Danger)
                    }
                }
                if (visible.isEmpty()) EmptyState(tr("Aucun symptôme ne correspond.", "No matching symptom.", "لا يوجد عرض مطابق."))
            }
            SectionCard(tr("3. Codes défaut connus (facultatif)", "3. Known fault codes (optional)", "3. رموز الأعطال المعروفة (اختياري)")) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(dtcInput, { dtcInput = it.uppercase().take(6); dtcError = false }, label = { Text("P0171…") }, singleLine = true, isError = dtcError,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters), modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(8.dp))
                    Button(onClick = {
                        val c = DtcCode.parseOrNull(dtcInput)
                        if (c == null) dtcError = true else { if (c.code !in dtcs) dtcs.add(c.code); dtcInput = "" }
                    }) { Text("+") }
                }
                if (dtcError) Text(tr("Format attendu : lettre P/C/B/U + 4 caractères", "Expected: letter P/C/B/U + 4 characters", "الصيغة: حرف P/C/B/U + 4 خانات"), color = Palette.Danger, style = MaterialTheme.typography.bodySmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    dtcs.forEach { c -> InputChip(true, { dtcs.remove(c) }, label = { Text(c) }, trailingIcon = { Icon(Icons.Filled.Close, null) }) }
                }
            }
            Button(
                enabled = selected.isNotEmpty() || dtcs.isNotEmpty(),
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    val v = vehicle
                    container.diagnosis.start(profile, v?.id, v?.label ?: tr2(l, "Sans véhicule", "No vehicle", "بدون مركبة"), if (mode == "quick") "QUICK" else "MANUAL")
                    selected.forEach { container.diagnosis.toggleSymptom(it) }
                    dtcs.forEach { container.diagnosis.addDtc(it) }
                    go(Routes.WORKSPACE)
                },
            ) { Text(tr("Lancer le diagnostic", "Start diagnosis", "بدء التشخيص")) }
            if (selected.isEmpty() && dtcs.isEmpty()) Text(tr("Choisissez au moins un symptôme ou un code.", "Choose at least one symptom or code.", "اختر عرضا أو رمزا واحدا على الأقل."), style = MaterialTheme.typography.bodySmall)
        }
    }
}

private fun tr2(lang: String, fr: String, en: String, ar: String) = Txt(fr, en, ar).get(lang)

private fun appVersion(context: Context): String = runCatching {
    context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "?"
}.getOrDefault("?")

private suspend fun writePdf(context: Context, kb: KnowledgeBase, s: DiagnosisController.State, lang: String, uri: Uri) = withContext(Dispatchers.IO) {
    val result = s.result ?: error("Pas de résultat")
    val live = s.case.liveData.map { (k, v) -> ReportLiveValue(s.liveLabels[k] ?: k, L.num(v)) }
    val doc = ReportBuilder(kb, lang).build(s.case.vehicle, s.vehicleLabel, s.case, result, live, appVersion(context), System.currentTimeMillis(), s.aiExplanation)
    context.contentResolver.openOutputStream(uri)?.use { PdfReportWriter.write(doc, it) } ?: error("Impossible d'écrire le fichier")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DiagnosisWorkspaceScreen(container: AppContainer, go: (String) -> Unit, back: () -> Unit) {
    val kb by container.knowledge.knowledgeBase.collectAsState()
    val s by container.diagnosis.state.collectAsState()
    val ctl = container.diagnosis
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val l = lang()
    val skipped = remember { mutableStateListOf<String>() }
    var addSymptom by remember { mutableStateOf(false) }
    var dtcInput by remember { mutableStateOf("") }
    var aiBusy by remember { mutableStateOf(false) }
    var showExcluded by remember { mutableStateOf(false) }
    val r = s.result

    val pdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) scope.launch {
            val msg = runCatching { writePdf(context, kb, s, l, uri) }.fold({ tr2(l, "Rapport PDF enregistré", "PDF report saved", "تم حفظ التقرير") }, { "PDF : ${it.message}" })
            snackbar.showSnackbar(msg)
        }
    }

    AppScaffold(tr("Diagnostic en cours", "Diagnosis in progress", "التشخيص الجاري"), back, snackbar) { pad ->
        ScreenColumn(pad) {
            Text(s.vehicleLabel + (L.vehicleSummary(s.case.vehicle, l).takeIf { it.isNotBlank() }?.let { " – $it" } ?: ""), style = MaterialTheme.typography.bodySmall)
            if (r == null) { CircularProgressIndicator(); return@ScreenColumn }

            r.safetyAlerts.forEach { a ->
                Banner(L.safety(a.level).t() + " : " + a.message.t(), if (a.level == SafetyLevel.CAUTION) BannerKind.WARNING else BannerKind.DANGER)
            }
            if (r.provisional) Banner(tr("Diagnostic provisoire – mesures supplémentaires nécessaires", "Provisional diagnosis – further measurements needed", "تشخيص مؤقت – يلزم إجراء قياسات إضافية"), BannerKind.WARNING)
            else Banner(L.confidence(r.confidence).t() + tr(" – à confirmer par vérification avant réparation.", " – confirm by checking before repair.", " – يجب التأكيد بالفحص قبل الإصلاح."), BannerKind.INFO)

            // Observations
            SectionCard(tr("Observations", "Observations", "الملاحظات")) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    s.case.symptoms.forEach { id ->
                        InputChip(true, { ctl.toggleSymptom(id) }, label = { Text(kb.symptoms[id]?.name?.t() ?: id) }, trailingIcon = { Icon(Icons.Filled.Close, null) })
                    }
                    s.case.dtcs.forEach { c -> InputChip(true, { ctl.removeDtc(c) }, label = { Text(c) }, trailingIcon = { Icon(Icons.Filled.Close, null) }) }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { addSymptom = true }) { Text(tr("+ Symptôme", "+ Symptom", "+ عرض")) }
                    OutlinedTextField(dtcInput, { dtcInput = it.uppercase().take(6) }, label = { Text("DTC") }, singleLine = true, modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters))
                    TextButton(onClick = { DtcCode.parseOrNull(dtcInput)?.let { ctl.addDtc(it.code); dtcInput = "" } }, enabled = DtcCode.parseOrNull(dtcInput) != null) { Text("+") }
                }
                if (r.unknownDtcs.isNotEmpty()) Text(
                    tr("Codes absents de la base (probablement constructeur, non interprétés) : ", "Codes not in the base (probably manufacturer, not interpreted): ", "رموز غير موجودة في القاعدة (غالبا خاصة بالصانع): ") + r.unknownDtcs.joinToString(),
                    style = MaterialTheme.typography.bodySmall, color = Palette.Warn,
                )
                if (s.case.liveData.isNotEmpty()) Text(tr("Données OBD2 jointes : ", "Attached OBD2 data: ", "بيانات OBD2 مرفقة: ") + s.case.liveData.size, style = MaterialTheme.typography.bodySmall)
                if (s.case.measurements.isNotEmpty()) Text(tr("Mesures électriques jointes : ", "Attached electrical measurements: ", "قياسات كهربائية مرفقة: ") + s.case.measurements.size, style = MaterialTheme.typography.bodySmall)
                r.liveFindings.forEach { f -> Text("• " + f.rule.finding.t(), style = MaterialTheme.typography.bodySmall, color = Palette.BlueLight) }
            }

            // Next question
            val q = r.nextQuestions.firstOrNull { it.id !in skipped }
            if (q != null) SectionCard(tr("Question suivante", "Next question", "السؤال التالي")) {
                Text(q.text.t(), style = MaterialTheme.typography.titleSmall)
                q.answers.forEach { a ->
                    OutlinedButton(onClick = { ctl.answer(q.id, a.id) }, modifier = Modifier.fillMaxWidth()) { Text(a.text.t()) }
                }
                TextButton(onClick = { skipped.add(q.id) }) { Text(tr("Je ne sais pas / passer", "Don't know / skip", "لا أعرف / تخطي")) }
            }
            if (s.case.answers.isNotEmpty()) SectionCard(tr("Réponses données", "Answers given", "الإجابات")) {
                s.case.answers.forEach { (qid, aid) ->
                    val question = kb.questions[qid]
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(question?.text?.t() ?: qid, style = MaterialTheme.typography.bodySmall)
                            Text(question?.answers?.firstOrNull { it.id == aid }?.text?.t() ?: aid, fontWeight = FontWeight.SemiBold)
                        }
                        TextButton(onClick = { ctl.answer(qid, null); skipped.remove(qid) }) { Text(tr("Modifier", "Change", "تعديل")) }
                    }
                }
            }

            // Suggested test
            r.suggestedTest?.let { st ->
                SectionCard(tr("Test le plus discriminant", "Most discriminating test", "الاختبار الأكثر تمييزا")) {
                    Text(st.test.name.t(), fontWeight = FontWeight.SemiBold)
                    Text(tr("Résultat attendu : ", "Expected result: ", "النتيجة المتوقعة: ") + st.test.expected.t(), style = MaterialTheme.typography.bodySmall)
                    TestButtons(s.case.testResults[st.test.id]) { ctl.setTestResult(st.test.id, it) }
                    TextButton(onClick = { go(Routes.test(st.test.id)) }) { Text(tr("Voir la procédure", "See procedure", "عرض الإجراء")) }
                }
            }

            // Causes
            Text(tr("Causes probables", "Probable causes", "الأسباب المحتملة"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (r.causes.isEmpty()) EmptyState(tr("Aucune cause répertoriée ne correspond aux observations. Ajoutez des symptômes, codes ou mesures.",
                "No listed cause matches the observations. Add symptoms, codes or measurements.", "لا يوجد سبب مطابق. أضف أعراضا أو رموزا أو قياسات."))
            r.causes.forEachIndexed { i, c -> CauseCard(i + 1, c, s.case.testResults, ctl, go) }
            SectionCard {
                Text(tr("Cause non répertoriée dans la base", "Cause not listed in the base", "سبب غير مدرج في القاعدة"), fontWeight = FontWeight.SemiBold)
                ProbabilityBar(r.residualProbability)
                Text(L.pct(r.residualProbability) + tr(" – part d'incertitude toujours réservée.", " – uncertainty always reserved.", " – نسبة عدم اليقين المحجوزة دائما."), style = MaterialTheme.typography.bodySmall)
            }
            if (r.excluded.isNotEmpty()) {
                TextButton(onClick = { showExcluded = !showExcluded }) {
                    Text(tr("Causes écartées par un test (", "Causes ruled out by a test (", "أسباب مستبعدة بالاختبار (") + r.excluded.size + ")")
                }
                AnimatedVisibility(showExcluded) {
                    Column { r.excluded.forEach { c -> Text("✕ " + c.fault.name.t() + " – " + c.contradicting.joinToString { it.label.get(l) }, style = MaterialTheme.typography.bodySmall) } }
                }
            }

            // AI explanation
            val llmFile = remember(aiBusy) { container.models.installed(LocalModels.Kind.LLM) }
            SectionCard(tr("Explication par IA locale (facultatif)", "Local AI explanation (optional)", "شرح بالذكاء الاصطناعي المحلي (اختياري)")) {
                if (llmFile == null) Text(tr("Aucun modèle installé. Le diagnostic ci-dessus est produit par le moteur de règles et ne dépend pas d'un modèle. Paramètres > Modèles IA pour en importer un.",
                    "No model installed. The diagnosis above comes from the rule engine and does not need a model. Settings > AI models to import one.",
                    "لا يوجد نموذج مثبت. التشخيص أعلاه من محرك القواعد ولا يحتاج إلى نموذج. الإعدادات > نماذج الذكاء الاصطناعي."), style = MaterialTheme.typography.bodySmall)
                else {
                    s.aiExplanation?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                    Text(tr("Texte généré automatiquement : il reformule les résultats et peut contenir des erreurs.", "Generated text: rephrases the results and may contain errors.", "نص مولد آليا: قد يحتوي على أخطاء."), style = MaterialTheme.typography.bodySmall, color = Palette.Warn)
                    Button(enabled = !aiBusy && r.causes.isNotEmpty(), onClick = {
                        aiBusy = true
                        scope.launch {
                            val text = runCatching {
                                container.llm.load(llmFile)
                                container.llm.explain(kb, r, l)
                            }.getOrElse { "Erreur : ${it.message}" }
                            ctl.setAiExplanation(text)
                            aiBusy = false
                        }
                    }) { Text(if (aiBusy) tr("Génération…", "Generating…", "جارٍ التوليد…") else tr("Générer l'explication", "Generate explanation", "توليد الشرح")) }
                }
            }

            HorizontalDivider()
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(modifier = Modifier.weight(1f), onClick = {
                    scope.launch { ctl.save(); snackbar.showSnackbar(tr2(l, "Session enregistrée dans l'historique", "Session saved to history", "تم حفظ الجلسة")) }
                }) { Text(if (s.savedSessionId != null) tr("Enregistré ✓", "Saved ✓", "محفوظ ✓") else tr("Enregistrer", "Save", "حفظ")) }
                OutlinedButton(modifier = Modifier.weight(1f), onClick = {
                    pdfLauncher.launch("diagnostic_${System.currentTimeMillis() / 1000}.pdf")
                }) { Text(tr("Rapport PDF", "PDF report", "تقرير PDF")) }
            }
            OutlinedButton(modifier = Modifier.fillMaxWidth(), onClick = { go(Routes.OBD) }) { Text(tr("Ajouter des données OBD2", "Add OBD2 data", "إضافة بيانات OBD2")) }
            OutlinedButton(modifier = Modifier.fillMaxWidth(), onClick = { go(Routes.ELECTRICAL) }) { Text(tr("Ajouter des mesures électriques", "Add electrical measurements", "إضافة قياسات كهربائية")) }
        }
    }

    if (addSymptom) {
        val available = kb.symptoms.values.filter { it.applicability.matches(s.case.vehicle) && it.id !in s.case.symptoms }
        AlertDialog(
            onDismissRequest = { addSymptom = false },
            title = { Text(tr("Ajouter un symptôme", "Add a symptom", "إضافة عرض")) },
            text = {
                androidx.compose.foundation.lazy.LazyColumn(Modifier.heightIn(max = 420.dp)) {
                    items(available.size) { i ->
                        val sym = available[i]
                        Text(sym.name.t(), Modifier.fillMaxWidth().clickable { ctl.toggleSymptom(sym.id); addSymptom = false }.padding(vertical = 10.dp))
                    }
                }
            },
            confirmButton = { TextButton(onClick = { addSymptom = false }) { Text(tr("Fermer", "Close", "إغلاق")) } },
        )
    }
}

@Composable
fun TestButtons(current: Boolean?, onResult: (Boolean?) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            onClick = { onResult(if (current == true) null else true) },
            colors = ButtonDefaults.buttonColors(containerColor = if (current == true) Palette.Ok else MaterialTheme.colorScheme.surfaceVariant,
                contentColor = if (current == true) androidx.compose.ui.graphics.Color.White else MaterialTheme.colorScheme.onSurface),
        ) { Text(tr("Conforme", "As expected", "مطابق")) }
        Button(
            onClick = { onResult(if (current == false) null else false) },
            colors = ButtonDefaults.buttonColors(containerColor = if (current == false) Palette.Danger else MaterialTheme.colorScheme.surfaceVariant,
                contentColor = if (current == false) androidx.compose.ui.graphics.Color.White else MaterialTheme.colorScheme.onSurface),
        ) { Text(tr("Non conforme", "Not as expected", "غير مطابق")) }
    }
}

@Composable
private fun CauseCard(rank: Int, c: CauseAssessment, results: Map<String, Boolean>, ctl: DiagnosisController, go: (String) -> Unit) {
    var open by remember { mutableStateOf(rank == 1) }
    SectionCard {
        Row(Modifier.fillMaxWidth().clickable { open = !open }, verticalAlignment = Alignment.CenterVertically) {
            Text("$rank. ", fontWeight = FontWeight.Bold)
            Text(c.fault.name.t(), Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
            Text(L.pct(c.probability), fontWeight = FontWeight.Bold)
            Icon(if (open) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, null)
        }
        ProbabilityBar(c.probability)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Pill(L.confidence(c.confidence).t(), L.confidenceColor(c.confidence))
            if (c.confirmed) Pill(tr("Confirmé par test", "Confirmed by test", "مؤكد بالاختبار"), Palette.Ok)
            if (c.fault.scope != DataScope.GENERIC) Pill(L.scope(c.fault.scope).t(), Palette.Warn)
            if (c.fault.safety != SafetyLevel.NONE) Pill(L.safety(c.fault.safety).t(), Palette.Danger)
        }
        AnimatedVisibility(open) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(c.fault.description.t(), style = MaterialTheme.typography.bodySmall)
                if (c.supporting.isNotEmpty()) {
                    Text(tr("Éléments en faveur", "Supporting evidence", "عناصر مؤيدة"), fontWeight = FontWeight.SemiBold, color = Palette.Ok)
                    c.supporting.forEach { Text("+ " + it.label.t() + " (" + L.strength(it.strength).t() + ")", style = MaterialTheme.typography.bodySmall) }
                }
                if (c.contradicting.isNotEmpty()) {
                    Text(tr("Éléments contre", "Contradicting evidence", "عناصر معارضة"), fontWeight = FontWeight.SemiBold, color = Palette.Danger)
                    c.contradicting.forEach { Text("− " + it.label.t() + " (" + L.strength(it.strength).t() + ")", style = MaterialTheme.typography.bodySmall) }
                }
                c.fault.safetyNote?.let { Banner(it.t(), BannerKind.DANGER) }
                c.tests.forEach { t ->
                    HorizontalDivider()
                    Text(tr("Test : ", "Test: ", "اختبار: ") + t.test.name.t(), fontWeight = FontWeight.SemiBold)
                    Text(tr("Résultat attendu : ", "Expected result: ", "النتيجة المتوقعة: ") + t.test.expected.t(), style = MaterialTheme.typography.bodySmall)
                    TestButtons(results[t.test.id]) { ctl.setTestResult(t.test.id, it) }
                    t.conclusion?.let { Text(tr("Conclusion : ", "Conclusion: ", "الخلاصة: ") + it.t(), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium) }
                    TextButton(onClick = { go(Routes.test(t.test.id)) }) { Text(tr("Procédure détaillée", "Detailed procedure", "الإجراء المفصل")) }
                }
                TextButton(onClick = { go(Routes.fault(c.fault.id)) }) { Text(tr("Fiche panne et réparation", "Fault and repair sheet", "بطاقة العطل والإصلاح")) }
            }
        }
    }
}
