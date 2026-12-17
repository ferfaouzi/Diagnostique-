package com.autoexpert.diagnostic.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.autoexpert.diagnostic.AppContainer
import com.autoexpert.diagnostic.core.AppSettings
import com.autoexpert.diagnostic.ui.L
import com.autoexpert.diagnostic.ui.Routes
import com.autoexpert.diagnostic.ui.components.AppScaffold
import com.autoexpert.diagnostic.ui.components.Banner
import com.autoexpert.diagnostic.ui.components.BannerKind
import com.autoexpert.diagnostic.ui.components.EmptyState
import com.autoexpert.diagnostic.ui.components.KeyValue
import com.autoexpert.diagnostic.ui.components.Pill
import com.autoexpert.diagnostic.ui.components.ScreenColumn
import com.autoexpert.diagnostic.ui.components.SectionCard
import com.autoexpert.diagnostic.ui.lang
import com.autoexpert.diagnostic.ui.t
import com.autoexpert.diagnostic.ui.theme.Palette
import com.autoexpert.diagnostic.ui.tr
import com.autoexpert.engine.Applicability
import com.autoexpert.engine.DataScope
import com.autoexpert.engine.DiagnosticCase
import com.autoexpert.engine.EvidenceLabeler
import com.autoexpert.engine.FaultKind
import com.autoexpert.engine.Frequency
import com.autoexpert.engine.SafetyLevel
import com.autoexpert.engine.Txt

private fun groupTitle(g: String) = when (g) {
    "petrol" -> Txt("Moteur essence", "Petrol engine", "محرك البنزين")
    "diesel" -> Txt("Moteur diesel", "Diesel engine", "محرك الديزل")
    "electrical" -> Txt("Électricité", "Electrics", "الكهرباء")
    "transmission" -> Txt("Boîte de vitesses, transmission et châssis", "Gearbox, driveline and chassis", "علبة السرعات والنقل والهيكل")
    "chassis" -> Txt("Châssis", "Chassis", "الهيكل")
    else -> Txt("Base technique", "Technical library", "المكتبة التقنية")
}

private fun frequencyLabel(f: Frequency) = when (f) {
    Frequency.COMMON -> Txt("Fréquente", "Common", "شائع")
    Frequency.OCCASIONAL -> Txt("Occasionnelle", "Occasional", "عرضي")
    Frequency.RARE -> Txt("Rare", "Rare", "نادر")
}

private fun kindLabel(k: FaultKind) = when (k) {
    FaultKind.MECHANICAL -> Txt("Mécanique", "Mechanical", "ميكانيكي")
    FaultKind.ELECTRICAL -> Txt("Électrique", "Electrical", "كهربائي")
    FaultKind.HYDRAULIC -> Txt("Hydraulique", "Hydraulic", "هيدروليكي")
    FaultKind.ELECTRONIC -> Txt("Électronique", "Electronic", "إلكتروني")
}

@Composable
private fun applicabilityText(a: Applicability): String {
    val l = lang()
    if (a == Applicability.ANY) return tr("Tous véhicules", "All vehicles", "كل المركبات")
    return listOfNotNull(
        a.fuels.takeIf { it.isNotEmpty() }?.joinToString("/") { L.fuel(it).get(l) },
        a.aspirations.takeIf { it.isNotEmpty() }?.joinToString("/") { L.aspiration(it).get(l) },
        a.injections.takeIf { it.isNotEmpty() }?.joinToString("/") { L.injection(it).get(l) },
        a.makes.takeIf { it.isNotEmpty() }?.joinToString("/"),
        a.engineCodes.takeIf { it.isNotEmpty() }?.joinToString("/"),
    ).joinToString(" • ")
}

@Composable
fun LibraryScreen(container: AppContainer, settings: AppSettings, group: String, go: (String) -> Unit, back: () -> Unit) {
    val kb by container.knowledge.knowledgeBase.collectAsState()
    var query by rememberSaveable { mutableStateOf("") }
    val sections = kb.sections.values.filter { group == "all" || group in it.groups }
    AppScaffold(groupTitle(group).t(), back) { pad ->
        ScreenColumn(pad) {
            if (group == "petrol" || group == "diesel") Button(onClick = { go(Routes.setup(group)) }, modifier = Modifier.fillMaxWidth()) {
                Text(if (group == "petrol") tr("Lancer un diagnostic moteur essence", "Start a petrol engine diagnosis", "بدء تشخيص محرك البنزين") else tr("Lancer un diagnostic moteur diesel", "Start a diesel engine diagnosis", "بدء تشخيص محرك الديزل"))
            }
            if (group == "transmission") {
                Button(onClick = { go(Routes.setup("manual")) }, modifier = Modifier.fillMaxWidth()) { Text(tr("Diagnostic guidé par symptômes", "Symptom-guided diagnosis", "تشخيص موجه بالأعراض")) }
                Banner(tr("Les calculateurs de boîte automatique, ABS/ESP et airbag ne sont pas lisibles avec l'OBD2 générique d'un ELM327 (sauf certains codes boîte exposés par le moteur). Airbag : aucune mesure sur les connecteurs, débrancher la batterie et attendre le délai constructeur.",
                    "Automatic gearbox, ABS/ESP and airbag ECUs cannot be read with generic ELM327 OBD2 (except some gearbox codes exposed via the engine ECU). Airbag: no measurement on connectors, disconnect the battery and wait the manufacturer delay.",
                    "حواسيب العلبة الآلية وABS والوسائد غير مقروءة عبر OBD2 العام. الوسائد: لا قياس على الموصلات."), BannerKind.WARNING)
            }
            if (group == "all") {
                OutlinedTextField(query, { query = it }, label = { Text(tr("Rechercher une panne ou un test", "Search a fault or test", "ابحث عن عطل أو اختبار")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (query.length >= 3) {
                    val l = lang()
                    kb.faults.values.filter { it.name.get(l).contains(query, true) || it.name.fr.contains(query, true) }.take(30).forEach { f ->
                        TextButton(onClick = { go(Routes.fault(f.id)) }) { Text("⚙ " + f.name.t()) }
                    }
                    kb.tests.values.filter { it.name.get(l).contains(query, true) || it.name.fr.contains(query, true) }.take(30).forEach { t ->
                        TextButton(onClick = { go(Routes.test(t.id)) }) { Text("✓ " + t.name.t()) }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { go(Routes.dtc()) }) { Text(tr("Codes défaut", "Fault codes", "رموز الأعطال")) }
                    TextButton(onClick = { go(Routes.ELECTRICAL) }) { Text(tr("Procédures électriques", "Electrical procedures", "إجراءات كهربائية")) }
                    TextButton(onClick = { go(Routes.PACKS) }) { Text(tr("Paquets", "Packs", "الحزم")) }
                }
            }
            if (sections.isEmpty()) EmptyState(tr("Base en cours de chargement…", "Base loading…", "جارٍ التحميل…"))
            sections.forEach { s ->
                val faults = kb.faultsInSystem(s.id).size
                val tests = kb.testsInSystem(s.id).size
                Card(onClick = { go(Routes.section(s.id)) }, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp)) {
                        Text(s.name.t(), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        if (s.description.fr.isNotBlank()) Text(s.description.t(), style = MaterialTheme.typography.bodySmall)
                        Text("$faults " + tr("pannes", "faults", "أعطال") + " • $tests " + tr("tests", "tests", "اختبارات"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
fun SectionScreen(container: AppContainer, id: String, go: (String) -> Unit, back: () -> Unit) {
    val kb by container.knowledge.knowledgeBase.collectAsState()
    val s = kb.sections[id]
    AppScaffold(s?.name?.t() ?: id, back) { pad ->
        ScreenColumn(pad) {
            s?.description?.takeIf { it.fr.isNotBlank() }?.let { Text(it.t()) }
            val faults = kb.faultsInSystem(id).sortedByDescending { it.frequency.prior }
            SectionCard(tr("Pannes", "Faults", "الأعطال")) {
                if (faults.isEmpty()) Text(tr("Aucune panne décrite pour ce système dans la base actuelle.", "No fault described for this system in the current base.", "لا توجد أعطال موصوفة."), style = MaterialTheme.typography.bodySmall)
                faults.forEach { f ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { go(Routes.fault(f.id)) }, modifier = Modifier.weight(1f)) { Text(f.name.t()) }
                        Pill(frequencyLabel(f.frequency).t(), Palette.BlueLight)
                    }
                }
            }
            val tests = kb.testsInSystem(id)
            SectionCard(tr("Tests et contrôles", "Tests and checks", "الاختبارات والفحوص")) {
                if (tests.isEmpty()) Text(tr("Aucun test spécifique.", "No specific test.", "لا يوجد اختبار."), style = MaterialTheme.typography.bodySmall)
                tests.forEach { t -> TextButton(onClick = { go(Routes.test(t.id)) }) { Text(t.name.t()) } }
            }
        }
    }
}

@Composable
private fun CodingNotice() = Banner(tr(
    "Codage, programmation, apprentissage et calibration calculateur : NON DISPONIBLES dans cette application (nécessitent l'outil constructeur ou un outil compatible).",
    "ECU coding, programming, adaptation and calibration: NOT AVAILABLE in this application (manufacturer tool or compatible tool required).",
    "الترميز والبرمجة والمعايرة: غير متاحة في هذا التطبيق (تتطلب أداة الصانع)."), BannerKind.INFO)

@Composable
fun FaultDetailScreen(container: AppContainer, id: String, go: (String) -> Unit, back: () -> Unit) {
    val kb by container.knowledge.knowledgeBase.collectAsState()
    val f = kb.faults[id]
    AppScaffold(f?.name?.t() ?: tr("Panne", "Fault", "عطل"), back) { pad ->
        ScreenColumn(pad) {
            if (f == null) { EmptyState(tr("Panne introuvable.", "Fault not found.", "العطل غير موجود.")); return@ScreenColumn }
            Text(f.description.t())
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Pill(kindLabel(f.kind).t(), Palette.Blue)
                Pill(frequencyLabel(f.frequency).t(), Palette.BlueLight)
                Pill(L.scope(f.scope).t(), if (f.scope == DataScope.GENERIC) Palette.Ok else Palette.Warn)
            }
            KeyValue(tr("Système", "System", "النظام"), kb.sections[f.system]?.name?.t() ?: f.system)
            KeyValue(tr("Applicabilité", "Applies to", "ينطبق على"), applicabilityText(f.applicability))
            if (f.safety != SafetyLevel.NONE) Banner(L.safety(f.safety).t() + (f.safetyNote?.let { " : " + it.t() } ?: ""), BannerKind.DANGER)

            val labeler = remember(kb) { EvidenceLabeler(kb, emptyList()) }
            SectionCard(tr("Indices", "Evidence", "المؤشرات")) {
                f.evidence.sortedByDescending { it.strength.lr }.forEach { e ->
                    val sign = if (e.strength.lr > 1) "+" else "−"
                    Text("$sign " + labeler.label(e.evidence, DiagnosticCase()).t() + " (" + L.strength(e.strength).t() + ")", style = MaterialTheme.typography.bodySmall,
                        color = if (e.strength.lr > 1) MaterialTheme.colorScheme.onSurface else Palette.Danger)
                }
            }
            if (f.tests.isNotEmpty()) SectionCard(tr("Tests de confirmation", "Confirmation tests", "اختبارات التأكيد")) {
                f.tests.mapNotNull { kb.tests[it] }.forEach { t -> TextButton(onClick = { go(Routes.test(t.id)) }) { Text(t.name.t()) } }
            }
            f.repair?.let { kb.repairs[it] }?.let { r ->
                SectionCard(tr("Réparation : ", "Repair: ", "الإصلاح: ") + r.name.t()) {
                    r.safety.forEach { Banner(it.t(), BannerKind.WARNING) }
                    r.steps.forEachIndexed { i, s -> Text("${i + 1}. " + s.t(), style = MaterialTheme.typography.bodyMedium) }
                    if (r.verification.isNotEmpty()) {
                        HorizontalDivider()
                        Text(tr("Vérification après réparation", "Post-repair verification", "التحقق بعد الإصلاح"), fontWeight = FontWeight.SemiBold)
                        r.verification.forEach { Text("✓ " + it.t(), style = MaterialTheme.typography.bodySmall) }
                    }
                    KeyValue(tr("Difficulté", "Difficulty", "الصعوبة"), "${r.difficulty}/5")
                    Text(tr("Réparation à valider par un contrôle : aucune garantie sans vérification.", "Repair must be validated by a check: no guarantee without verification.", "يجب التحقق من الإصلاح: لا ضمان دون فحص."), style = MaterialTheme.typography.bodySmall, color = Palette.Warn)
                }
            }
            val parts = (f.parts + (f.repair?.let { kb.repairs[it]?.parts } ?: emptyList())).distinct().mapNotNull { kb.parts[it] }
            if (parts.isNotEmpty()) SectionCard(tr("Pièces concernées", "Parts involved", "القطع المعنية")) {
                parts.forEach { part ->
                    val sheet = com.autoexpert.diagnostic.ui.components.Illustrations.PART_TO_COMPONENT[part.id]
                    Row(
                        Modifier.fillMaxWidth().then(if (sheet != null) Modifier.clickable { go(Routes.wiringComponent(sheet)) } else Modifier),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        com.autoexpert.diagnostic.ui.components.IllustrationThumb(com.autoexpert.diagnostic.ui.components.Illustrations.forPart(part.id))
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(part.name.t(), style = MaterialTheme.typography.bodyMedium)
                            if (sheet != null) Text(tr("Fiche câblage et mesures →", "Wiring sheet and measurements →", "بطاقة الأسلاك والقياس ←"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
                Text(tr("Dessins de pièces types, pas des photos de votre véhicule.", "Drawings of typical parts, not photos of your vehicle.", "رسوم لقطع نموذجية وليست صورا لمركبتك."), style = MaterialTheme.typography.bodySmall)
                Text(tr("Références pièces : selon le catalogue constructeur (non fournies).", "Part numbers: per manufacturer catalogue (not provided).", "أرقام القطع: حسب كتالوج الصانع."), style = MaterialTheme.typography.bodySmall)
            }
            if (f.kind == FaultKind.ELECTRONIC || f.system.startsWith("engine.ecu") || f.system.contains("injectors")) CodingNotice()
        }
    }
}

@Composable
fun TestDetailScreen(container: AppContainer, id: String, back: () -> Unit) {
    val kb by container.knowledge.knowledgeBase.collectAsState()
    val diag by container.diagnosis.state.collectAsState()
    val t = kb.tests[id]
    AppScaffold(t?.name?.t() ?: "Test", back) { pad ->
        ScreenColumn(pad) {
            if (t == null) { EmptyState(tr("Test introuvable.", "Test not found.", "الاختبار غير موجود.")); return@ScreenColumn }
            if (t.safety != SafetyLevel.NONE || t.safetyNote != null) Banner(L.safety(t.safety).t() + (t.safetyNote?.let { " : " + it.t() } ?: ""), BannerKind.DANGER)
            KeyValue(tr("Applicabilité", "Applies to", "ينطبق على"), applicabilityText(t.applicability))
            if (t.tools.isNotEmpty()) SectionCard(tr("Outillage", "Tools", "الأدوات")) { t.tools.forEach { Text("• " + it.t(), style = MaterialTheme.typography.bodySmall) } }
            SectionCard(tr("Procédure", "Procedure", "الإجراء")) { t.steps.forEachIndexed { i, s -> Text("${i + 1}. " + s.t()) } }
            SectionCard(tr("Résultat attendu", "Expected result", "النتيجة المتوقعة")) {
                Text(t.expected.t(), fontWeight = FontWeight.Medium)
                HorizontalDivider()
                Text(tr("Si conforme : ", "If as expected: ", "إذا كان مطابقا: ") + t.passConclusion.t(), style = MaterialTheme.typography.bodySmall, color = Palette.Ok)
                Text(tr("Si non conforme : ", "If not as expected: ", "إذا لم يكن مطابقا: ") + t.failConclusion.t(), style = MaterialTheme.typography.bodySmall, color = Palette.Danger)
            }
            val refs = t.referenceValues.mapNotNull { kb.referenceValues[it] }
            if (refs.isNotEmpty()) SectionCard(tr("Valeurs de référence", "Reference values", "القيم المرجعية")) {
                refs.forEach { r ->
                    Text(r.name.t(), fontWeight = FontWeight.SemiBold)
                    val range = listOfNotNull(r.min?.let { "min ${L.num(it)}" }, r.max?.let { "max ${L.num(it)}" }).joinToString(" / ")
                    Text("$range ${r.unit} – " + r.conditions.t(), style = MaterialTheme.typography.bodySmall)
                    Text(L.scope(r.scope).t() + " • " + tr("Source : ", "Source: ", "المصدر: ") + r.source.t(), style = MaterialTheme.typography.bodySmall,
                        color = if (r.scope == DataScope.GENERIC) MaterialTheme.colorScheme.onSurfaceVariant else Palette.Warn)
                }
                Text(tr("Valeurs génériques indicatives : la valeur constructeur du moteur concerné prime toujours.", "Indicative generic values: the manufacturer value for the engine always prevails.", "قيم عامة إرشادية: قيمة الصانع لها الأولوية دائما."), style = MaterialTheme.typography.bodySmall, color = Palette.Warn)
            }
            if (diag.case.symptoms.isNotEmpty() || diag.case.dtcs.isNotEmpty()) SectionCard(tr("Résultat pour le diagnostic en cours", "Result for the current diagnosis", "النتيجة للتشخيص الجاري")) {
                TestButtons(diag.case.testResults[t.id]) { container.diagnosis.setTestResult(t.id, it) }
            }
        }
    }
}
