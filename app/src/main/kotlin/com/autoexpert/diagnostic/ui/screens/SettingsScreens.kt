package com.autoexpert.diagnostic.ui.screens

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.autoexpert.ai.LocalModels
import com.autoexpert.diagnostic.AppContainer
import com.autoexpert.diagnostic.core.AppSettings
import com.autoexpert.diagnostic.core.ThemeMode
import com.autoexpert.diagnostic.ui.L
import com.autoexpert.diagnostic.ui.Routes
import com.autoexpert.diagnostic.ui.components.AppScaffold
import com.autoexpert.diagnostic.ui.components.Banner
import com.autoexpert.diagnostic.ui.components.BannerKind
import com.autoexpert.diagnostic.ui.components.ConfirmDialog
import com.autoexpert.diagnostic.ui.components.EmptyState
import com.autoexpert.diagnostic.ui.components.KeyValue
import com.autoexpert.diagnostic.ui.components.Pill
import com.autoexpert.diagnostic.ui.components.ScreenColumn
import com.autoexpert.diagnostic.ui.components.SectionCard
import com.autoexpert.diagnostic.ui.lang
import com.autoexpert.diagnostic.ui.theme.Palette
import com.autoexpert.diagnostic.ui.tr
import com.autoexpert.engine.Txt
import com.autoexpert.io.PackIssue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private fun displayName(context: Context, uri: Uri): String =
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
        if (c.moveToFirst()) c.getString(0) else null
    } ?: uri.lastPathSegment ?: "file"

private suspend fun readText(context: Context, uri: Uri): String = withContext(Dispatchers.IO) {
    context.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() } ?: error("Fichier illisible")
}

private fun versionName(context: Context) = runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "?" }.getOrDefault("?")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(container: AppContainer, settings: AppSettings, go: (String) -> Unit, back: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val l = lang()
    var busy by remember { mutableStateOf(false) }
    var pendingImport by remember { mutableStateOf<Uri?>(null) }
    var modelsVersion by remember { mutableIntStateOf(0) }
    val llm = remember(modelsVersion) { container.models.installed(LocalModels.Kind.LLM) }
    val vision = remember(modelsVersion) { container.models.installed(LocalModels.Kind.VISION) }
    fun say(fr: String, en: String, ar: String) = scope.launch { snackbar.showSnackbar(Txt(fr, en, ar).get(l)) }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            busy = true
            val r = runCatching {
                val text = container.backup.export(versionName(context))
                withContext(Dispatchers.IO) { context.contentResolver.openOutputStream(uri)?.use { it.write(text.encodeToByteArray()) } ?: error("?") }
            }
            busy = false
            r.fold({ say("Sauvegarde enregistrée", "Backup saved", "تم حفظ النسخة") }, { snackbar.showSnackbar("Erreur : ${it.message}") })
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> pendingImport = uri }
    val llmLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            busy = true
            val r = runCatching { container.llm.close(); container.models.import(LocalModels.Kind.LLM, uri, displayName(context, uri)) }
            busy = false; modelsVersion++
            r.fold({ say("Modèle de langage installé", "Language model installed", "تم تثبيت النموذج") }, { snackbar.showSnackbar("Erreur : ${it.message}") })
        }
    }
    val visionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            busy = true
            val r = runCatching { container.models.import(LocalModels.Kind.VISION, uri, displayName(context, uri)) }
            busy = false; modelsVersion++
            r.fold({ say("Modèle de vision installé", "Vision model installed", "تم تثبيت نموذج الرؤية") }, { snackbar.showSnackbar("Erreur : ${it.message}") })
        }
    }

    AppScaffold(tr("Paramètres", "Settings", "الإعدادات"), back, snackbar) { pad ->
        ScreenColumn(pad) {
            if (busy) CircularProgressIndicator()
            SectionCard(tr("Langue", "Language", "اللغة")) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("system" to tr("Système", "System", "النظام"), "fr" to "Français", "en" to "English", "ar" to "العربية").forEach { (k, label) ->
                        FilterChip(settings.language == k, { scope.launch { container.settings.setLanguage(k) } }, label = { Text(label) })
                    }
                }
            }
            SectionCard(tr("Thème", "Theme", "المظهر")) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(ThemeMode.SYSTEM to tr("Système", "System", "النظام"), ThemeMode.LIGHT to tr("Clair", "Light", "فاتح"), ThemeMode.DARK to tr("Sombre", "Dark", "داكن")).forEach { (m, label) ->
                        FilterChip(settings.theme == m, { scope.launch { container.settings.setTheme(m) } }, label = { Text(label) })
                    }
                }
            }
            SectionCard(tr("OBD2", "OBD2", "OBD2")) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(tr("Mode simulateur", "Simulator mode", "وضع المحاكاة"))
                        Text(tr("Adaptateur virtuel pour formation ; données fictives signalées partout.", "Virtual adapter for training; fake data labelled everywhere.", "محول افتراضي للتدريب؛ بيانات وهمية."), style = MaterialTheme.typography.bodySmall)
                    }
                    Switch(settings.simulatorEnabled, { scope.launch { container.settings.setSimulator(it) } })
                }
                KeyValue(tr("Adaptateur Wi-Fi par défaut", "Default Wi-Fi adapter", "محول واي فاي الافتراضي"), "${settings.wifiHost}:${settings.wifiPort}")
            }
            SectionCard(tr("Base technique", "Technical base", "القاعدة التقنية")) {
                OutlinedButton(onClick = { go(Routes.PACKS) }, modifier = Modifier.fillMaxWidth()) { Text(tr("Paquets de connaissances (import JSON)", "Knowledge packs (JSON import)", "حزم المعرفة (استيراد JSON)")) }
            }
            SectionCard(tr("Modèles IA locaux (facultatifs)", "Local AI models (optional)", "نماذج الذكاء الاصطناعي المحلية (اختيارية)")) {
                Text(tr("Le moteur de règles fonctionne sans modèle. Un modèle de langage (.task / .litertlm compatible MediaPipe LLM Inference, ex. Gemma quantifié) peut reformuler les résultats ; un classificateur d'images (.tflite avec métadonnées) peut aider à reconnaître des voyants. Fichiers à copier sur le téléphone puis importer ici ; aucun téléchargement automatique.",
                    "The rule engine works without a model. A language model (.task / .litertlm for MediaPipe LLM Inference, e.g. quantized Gemma) can rephrase results; an image classifier (.tflite with metadata) can help recognise warning lights. Copy files to the phone then import here; nothing is downloaded automatically.",
                    "يعمل محرك القواعد دون نموذج. يمكن لنموذج لغوي إعادة صياغة النتائج، ولمصنف صور التعرف على الأضواء. انسخ الملفات إلى الهاتف ثم استوردها هنا."), style = MaterialTheme.typography.bodySmall)
                KeyValue(tr("Modèle de langage", "Language model", "النموذج اللغوي"), llm?.let { it.name + " (" + (it.length() / 1_000_000) + " Mo)" } ?: tr("aucun", "none", "لا يوجد"))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { llmLauncher.launch(arrayOf("*/*")) }, enabled = !busy) { Text(tr("Importer", "Import", "استيراد")) }
                    if (llm != null) TextButton(onClick = { container.llm.close(); container.models.remove(LocalModels.Kind.LLM); modelsVersion++ }) { Text(tr("Retirer", "Remove", "إزالة"), color = Palette.Danger) }
                }
                KeyValue(tr("Modèle de vision", "Vision model", "نموذج الرؤية"), vision?.name ?: tr("aucun", "none", "لا يوجد"))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { visionLauncher.launch(arrayOf("*/*")) }, enabled = !busy) { Text(tr("Importer", "Import", "استيراد")) }
                    if (vision != null) TextButton(onClick = { container.models.remove(LocalModels.Kind.VISION); modelsVersion++ }) { Text(tr("Retirer", "Remove", "إزالة"), color = Palette.Danger) }
                }
            }
            SectionCard(tr("Sauvegarde locale", "Local backup", "النسخ الاحتياطي المحلي")) {
                Text(tr("Véhicules, diagnostics, enregistrements OBD2, réparations et paquets importés dans un fichier JSON que vous choisissez. Aucune donnée n'est envoyée sur Internet.",
                    "Vehicles, diagnoses, OBD2 recordings, repairs and imported packs in a JSON file you choose. No data is sent over the Internet.",
                    "المركبات والتشخيصات والتسجيلات والإصلاحات في ملف JSON تختاره. لا ترسل أي بيانات عبر الإنترنت."), style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { exportLauncher.launch("auto_expert_sauvegarde_${System.currentTimeMillis() / 1000}.json") }, enabled = !busy) { Text(tr("Exporter", "Export", "تصدير")) }
                    OutlinedButton(onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) }, enabled = !busy) { Text(tr("Restaurer", "Restore", "استعادة")) }
                }
            }
            SectionCard(tr("À propos et limites", "About and limitations", "حول التطبيق والقيود")) {
                KeyValue("Version", versionName(context))
                Text(tr(
                    "• Les probabilités sont des estimations issues d'une base de règles générique ; elles ne remplacent pas une vérification.\n• ELM327 : OBD2 générique uniquement (moteur/émissions). Pas d'accès ABS, airbag, BVA, habitacle ; pas de codage, programmation ni calibration.\n• Les valeurs de référence sont génériques sauf mention contraire ; la donnée constructeur prime.\n• Aucune fonction de suppression ou de désactivation d'un système antipollution n'est proposée.\n• Véhicules hybrides/électriques : intervention HT réservée au personnel habilité.",
                    "• Probabilities are estimates from a generic rule base; they do not replace verification.\n• ELM327: generic OBD2 only (engine/emissions). No access to ABS, airbag, automatic gearbox, body; no coding, programming or calibration.\n• Reference values are generic unless stated; manufacturer data prevails.\n• No function to remove or disable an emission control system is offered.\n• Hybrid/electric vehicles: HV work for certified personnel only.",
                    "• الاحتمالات تقديرات من قاعدة عامة ولا تغني عن التحقق.\n• ELM327: OBD2 عام فقط. لا وصول إلى ABS أو الوسائد أو العلبة الآلية؛ لا برمجة ولا معايرة.\n• القيم المرجعية عامة؛ بيانات الصانع لها الأولوية.\n• لا توجد أي وظيفة لإلغاء أنظمة مكافحة التلوث.\n• المركبات الهجينة والكهربائية: الجهد العالي للمؤهلين فقط."), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
    pendingImport?.let { uri ->
        ConfirmDialog(
            tr("Restaurer cette sauvegarde ?", "Restore this backup?", "استعادة هذه النسخة؟"),
            tr("Le contenu sera AJOUTÉ aux données actuelles (rien n'est effacé). Restaurer deux fois la même sauvegarde crée des doublons.",
                "Content will be ADDED to current data (nothing is erased). Restoring the same backup twice creates duplicates.",
                "ستتم إضافة المحتوى إلى البيانات الحالية. الاستعادة مرتين تنشئ نسخا مكررة."),
            tr("Restaurer", "Restore", "استعادة"),
            onConfirm = {
                scope.launch {
                    busy = true
                    val r = runCatching { container.backup.import(readText(context, uri)) }
                    busy = false
                    r.fold({ s -> snackbar.showSnackbar("OK : ${s.vehicles} véh., ${s.diagnostics} diag., ${s.obdSessions} OBD, ${s.repairs} rép., ${s.packs} paquets" + if (s.packErrors > 0) " (${s.packErrors} paquets refusés)" else "") },
                        { snackbar.showSnackbar("Erreur : ${it.message}") })
                }
            },
            onDismiss = { pendingImport = null },
        )
    }
}

@Composable
fun PacksScreen(container: AppContainer, back: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val packs by container.db.knowledge().observePacks().collectAsState(initial = emptyList())
    val kb by container.knowledge.knowledgeBase.collectAsState()
    var issues by remember { mutableStateOf<List<PackIssue>?>(null) }
    var importedOk by remember { mutableStateOf<Boolean?>(null) }
    var toDelete by remember { mutableStateOf<String?>(null) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val r = runCatching { container.knowledge.importPack(readText(context, uri)) }
            r.onSuccess { issues = it.issues; importedOk = it.ok }.onFailure { issues = listOf(PackIssue(PackIssue.Level.ERROR, it.message ?: "?")); importedOk = false }
        }
    }
    AppScaffold(tr("Paquets de connaissances", "Knowledge packs", "حزم المعرفة"), back) { pad ->
        ScreenColumn(pad) {
            Text(tr("La base intégrée contient des données génériques. Des paquets JSON supplémentaires (format décrit dans docs/FORMAT_PACKS.md) peuvent ajouter des pannes, tests, codes ou valeurs spécifiques. Ils sont validés avant installation.",
                "The bundled base holds generic data. Extra JSON packs (format in docs/FORMAT_PACKS.md) can add faults, tests, codes or specific values. They are validated before installation.",
                "القاعدة المدمجة تحتوي على بيانات عامة. يمكن لحزم JSON إضافية إضافة أعطال واختبارات ورموز. يتم التحقق منها قبل التثبيت."), style = MaterialTheme.typography.bodySmall)
            KeyValue(tr("Total chargé", "Total loaded", "المجموع"), "${kb.faults.size} " + tr("pannes", "faults", "أعطال") + ", ${kb.tests.size} tests, ${kb.dtcs.size} DTC")
            Button(onClick = { launcher.launch(arrayOf("application/json", "text/plain", "*/*")) }, modifier = Modifier.fillMaxWidth()) { Text(tr("Importer un paquet JSON", "Import a JSON pack", "استيراد حزمة JSON")) }
            importedOk?.let { ok ->
                Banner(if (ok) tr("Paquet installé.", "Pack installed.", "تم تثبيت الحزمة.") else tr("Paquet refusé.", "Pack rejected.", "رفضت الحزمة."), if (ok) BannerKind.OK else BannerKind.DANGER)
            }
            issues?.takeIf { it.isNotEmpty() }?.let { list ->
                SectionCard(tr("Rapport de validation", "Validation report", "تقرير التحقق")) {
                    list.take(50).forEach { Text((if (it.severity == PackIssue.Level.ERROR) "✕ " else "⚠ ") + it.message, style = MaterialTheme.typography.bodySmall,
                        color = if (it.severity == PackIssue.Level.ERROR) Palette.Danger else Palette.Warn) }
                    if (list.size > 50) Text("… +${list.size - 50}")
                }
            }
            if (packs.isEmpty()) EmptyState("…")
            packs.forEach { p ->
                SectionCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(p.title, fontWeight = FontWeight.SemiBold)
                            Text("${p.packId} • v${p.version} • " + L.date(p.installedAt), style = MaterialTheme.typography.bodySmall)
                        }
                        if (p.source == "bundled") Pill(tr("intégré", "built-in", "مدمج"), Palette.Blue)
                        else TextButton(onClick = { toDelete = p.packId }) { Text(tr("Retirer", "Remove", "إزالة"), color = Palette.Danger) }
                    }
                }
            }
        }
    }
    toDelete?.let { id ->
        ConfirmDialog(tr("Retirer ce paquet ?", "Remove this pack?", "إزالة هذه الحزمة؟"), id, tr("Retirer", "Remove", "إزالة"),
            { scope.launch { container.knowledge.deletePack(id) } }, { toDelete = null }, danger = true)
    }
}
