package com.autoexpert.diagnostic.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.autoexpert.db.DiagnosticSessionEntity
import com.autoexpert.db.RepairEntity
import com.autoexpert.db.VehicleEntity
import com.autoexpert.db.toProfile
import com.autoexpert.diagnostic.AppContainer
import com.autoexpert.diagnostic.core.DiagnosisController
import com.autoexpert.diagnostic.ui.L
import com.autoexpert.diagnostic.ui.Routes
import com.autoexpert.diagnostic.ui.components.AppScaffold
import com.autoexpert.diagnostic.ui.components.ConfirmDialog
import com.autoexpert.diagnostic.ui.components.Dropdown
import com.autoexpert.diagnostic.ui.components.EmptyState
import com.autoexpert.diagnostic.ui.components.KeyValue
import com.autoexpert.diagnostic.ui.components.NumberField
import com.autoexpert.diagnostic.ui.components.Pill
import com.autoexpert.diagnostic.ui.components.ScreenColumn
import com.autoexpert.diagnostic.ui.components.SectionCard
import com.autoexpert.diagnostic.ui.lang
import com.autoexpert.diagnostic.ui.theme.Palette
import com.autoexpert.diagnostic.ui.tr
import com.autoexpert.obd.analysis.Sample
import com.autoexpert.obd.analysis.SessionStats
import com.autoexpert.obd.pid.PidRegistry
import com.autoexpert.engine.Txt
import kotlinx.coroutines.launch
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

private fun originLabel(o: String) = when (o) {
    "QUICK" -> Txt("Rapide", "Quick", "سريع")
    "OBD" -> Txt("OBD2", "OBD2", "OBD2")
    else -> Txt("Manuel", "Manual", "يدوي")
}

@Composable
private fun DiagnosticRow(d: DiagnosticSessionEntity, checked: Boolean?, onCheck: (Boolean) -> Unit, onOpen: () -> Unit, onDelete: () -> Unit) {
    val l = lang()
    val causes = remember(d.causesJson) { DiagnosisController.decodeCauses(d.causesJson) }
    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (checked != null) Checkbox(checked, onCheck)
            Column(Modifier.weight(1f)) {
                Text(L.date(d.createdAt) + (d.mileageKm?.let { " • $it km" } ?: ""), fontWeight = FontWeight.SemiBold)
                Text(causes.firstOrNull()?.let { it.name + " (" + L.pct(it.probability) + ")" } ?: tr("Aucune cause retenue", "No cause retained", "لا يوجد سبب"), style = MaterialTheme.typography.bodySmall)
            }
            Pill(originLabel(d.origin).get(l), Palette.BlueLight)
            if (d.provisional) Pill(tr("provisoire", "provisional", "مؤقت"), Palette.Warn)
        }
        Row {
            TextButton(onClick = onOpen) { Text(tr("Ouvrir", "Open", "فتح")) }
            TextButton(onClick = onDelete) { Text(tr("Supprimer", "Delete", "حذف"), color = Palette.Danger) }
        }
    }
}

@Composable
fun HistoryScreen(container: AppContainer, go: (String) -> Unit, back: () -> Unit) {
    val vehicles by container.db.vehicles().observeAll().collectAsState(initial = emptyList())
    val unassigned by container.db.sessions().observeUnassignedDiagnostics().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var toDelete by remember { mutableStateOf<Long?>(null) }
    val l = lang()
    AppScaffold(tr("Historique", "History", "السجل"), back) { pad ->
        ScreenColumn(pad) {
            Text(tr("Par véhicule", "By vehicle", "حسب المركبة"), style = MaterialTheme.typography.titleMedium)
            if (vehicles.isEmpty()) EmptyState(tr("Aucun véhicule.", "No vehicle.", "لا توجد مركبات."))
            vehicles.forEach { v ->
                Card(onClick = { go(Routes.vehicleHistory(v.id)) }, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp)) {
                        Text(v.label, fontWeight = FontWeight.SemiBold)
                        Text(L.vehicleSummary(v.toProfile(), l), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            if (unassigned.isNotEmpty()) {
                Text(tr("Diagnostics sans véhicule", "Diagnoses without vehicle", "تشخيصات بدون مركبة"), style = MaterialTheme.typography.titleMedium)
                unassigned.forEach { d ->
                    DiagnosticRow(d, null, {}, {
                        container.diagnosis.load(d, Txt("Sans véhicule", "No vehicle", "بدون مركبة").get(l)); go(Routes.WORKSPACE)
                    }, { toDelete = d.id })
                }
            }
        }
    }
    toDelete?.let { id ->
        ConfirmDialog(tr("Supprimer ce diagnostic ?", "Delete this diagnosis?", "حذف هذا التشخيص؟"), tr("Cette action est définitive.", "This cannot be undone.", "لا يمكن التراجع."),
            tr("Supprimer", "Delete", "حذف"), { scope.launch { container.db.sessions().deleteDiagnostic(id) } }, { toDelete = null }, danger = true)
    }
}

@Composable
fun VehicleHistoryScreen(container: AppContainer, id: Long, go: (String) -> Unit, back: () -> Unit) {
    val vehicle by produceState<VehicleEntity?>(null, id) { value = container.db.vehicles().get(id) }
    val diags by container.db.sessions().observeDiagnostics(id).collectAsState(initial = emptyList())
    val repairs by container.db.sessions().observeRepairs(id).collectAsState(initial = emptyList())
    val obd by container.db.sessions().observeObdForVehicle(id).collectAsState(initial = emptyList())
    val selected = remember { mutableStateListOf<Long>() }
    val scope = rememberCoroutineScope()
    var addRepair by remember { mutableStateOf(false) }
    var deleteDiag by remember { mutableStateOf<Long?>(null) }
    var deleteRepair by remember { mutableStateOf<Long?>(null) }
    val l = lang()
    AppScaffold(vehicle?.label ?: tr("Historique", "History", "السجل"), back) { pad ->
        ScreenColumn(pad) {
            vehicle?.let { Text(L.vehicleSummary(it.toProfile(), l) + (it.mileageKm?.let { km -> " • $km km" } ?: ""), style = MaterialTheme.typography.bodySmall) }
            Text(tr("Diagnostics", "Diagnoses", "التشخيصات"), style = MaterialTheme.typography.titleMedium)
            if (selected.size == 2) Button(onClick = { go(Routes.compare("diag", selected[0], selected[1])) }, modifier = Modifier.fillMaxWidth()) {
                Text(tr("Comparer avant / après", "Compare before / after", "مقارنة قبل / بعد"))
            }
            if (diags.isEmpty()) EmptyState(tr("Aucun diagnostic enregistré.", "No saved diagnosis.", "لا توجد تشخيصات."))
            diags.forEach { d ->
                DiagnosticRow(d, d.id in selected, { c -> if (c) { if (selected.size >= 2) selected.removeAt(0); selected.add(d.id) } else selected.remove(d.id) },
                    { container.diagnosis.load(d, vehicle?.label ?: ""); go(Routes.WORKSPACE) }, { deleteDiag = d.id })
            }
            HorizontalDivider()
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Réparations", "Repairs", "الإصلاحات"), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                OutlinedButton(onClick = { addRepair = true }) { Text(tr("+ Ajouter", "+ Add", "+ إضافة")) }
            }
            if (repairs.isEmpty()) EmptyState(tr("Aucune réparation enregistrée.", "No recorded repair.", "لا توجد إصلاحات."))
            repairs.forEach { r ->
                val parts = remember(r.partsJson) { runCatching { Json.decodeFromString(ListSerializer(String.serializer()), r.partsJson) }.getOrDefault(emptyList()) }
                SectionCard {
                    Text(L.date(r.date) + (r.mileageKm?.let { " • $it km" } ?: ""), fontWeight = FontWeight.SemiBold)
                    Text(r.description)
                    if (parts.isNotEmpty()) Text(tr("Pièces : ", "Parts: ", "القطع: ") + parts.joinToString(), style = MaterialTheme.typography.bodySmall)
                    if (r.result.isNotBlank()) Text(tr("Résultat : ", "Result: ", "النتيجة: ") + r.result, style = MaterialTheme.typography.bodySmall)
                    Row {
                        if (r.beforeSessionId != null && r.afterSessionId != null) TextButton(onClick = { go(Routes.compare("diag", r.beforeSessionId!!, r.afterSessionId!!)) }) { Text(tr("Avant / après", "Before / after", "قبل / بعد")) }
                        TextButton(onClick = { deleteRepair = r.id }) { Text(tr("Supprimer", "Delete", "حذف"), color = Palette.Danger) }
                    }
                }
            }
            if (obd.isNotEmpty()) {
                HorizontalDivider()
                Text(tr("Enregistrements OBD2", "OBD2 recordings", "تسجيلات OBD2"), style = MaterialTheme.typography.titleMedium)
                obd.forEach { o -> Text(L.date(o.startedAt) + " • " + o.protocol + if (o.simulated) " • SIMULATION" else "", style = MaterialTheme.typography.bodySmall) }
                Text(tr("Comparaison des enregistrements : Scanner OBD2 > Sessions.", "Compare recordings in OBD2 scanner > Sessions.", "المقارنة في: ماسح OBD2 > الجلسات."), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
    if (addRepair) RepairDialog(diags, vehicle?.mileageKm, onDismiss = { addRepair = false }) { desc, km, parts, result, before, after ->
        scope.launch {
            container.db.sessions().upsertRepair(
                RepairEntity(vehicleId = id, date = System.currentTimeMillis(), mileageKm = km, description = desc,
                    partsJson = Json.encodeToString(ListSerializer(String.serializer()), parts), result = result, beforeSessionId = before, afterSessionId = after),
            )
        }
        addRepair = false
    }
    deleteDiag?.let { did ->
        ConfirmDialog(tr("Supprimer ce diagnostic ?", "Delete this diagnosis?", "حذف هذا التشخيص؟"), tr("Cette action est définitive.", "This cannot be undone.", "لا يمكن التراجع."),
            tr("Supprimer", "Delete", "حذف"), { scope.launch { container.db.sessions().deleteDiagnostic(did); selected.remove(did) } }, { deleteDiag = null }, danger = true)
    }
    deleteRepair?.let { rid ->
        ConfirmDialog(tr("Supprimer cette réparation ?", "Delete this repair?", "حذف هذا الإصلاح؟"), tr("Cette action est définitive.", "This cannot be undone.", "لا يمكن التراجع."),
            tr("Supprimer", "Delete", "حذف"), { scope.launch { container.db.sessions().deleteRepair(rid) } }, { deleteRepair = null }, danger = true)
    }
}

@Composable
private fun RepairDialog(
    diags: List<DiagnosticSessionEntity>,
    mileage: Int?,
    onDismiss: () -> Unit,
    onSave: (String, Int?, List<String>, String, Long?, Long?) -> Unit,
) {
    var desc by remember { mutableStateOf("") }
    var km by remember { mutableStateOf(mileage?.toString().orEmpty()) }
    var parts by remember { mutableStateOf("") }
    var result by remember { mutableStateOf("") }
    var before by remember { mutableStateOf<DiagnosticSessionEntity?>(null) }
    var after by remember { mutableStateOf<DiagnosticSessionEntity?>(null) }
    val options = listOf<DiagnosticSessionEntity?>(null) + diags
    val none = tr("Aucun", "None", "لا شيء")
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Nouvelle réparation", "New repair", "إصلاح جديد")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(desc, { desc = it }, label = { Text(tr("Travaux effectués", "Work done", "الأعمال المنجزة")) }, modifier = Modifier.fillMaxWidth())
                NumberField(tr("Kilométrage", "Mileage", "المسافة"), km, { km = it }, decimal = false, suffix = "km")
                OutlinedTextField(parts, { parts = it }, label = { Text(tr("Pièces remplacées (séparées par ,)", "Replaced parts (comma separated)", "القطع المستبدلة")) }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(result, { result = it }, label = { Text(tr("Résultat / vérification", "Result / verification", "النتيجة / التحقق")) }, modifier = Modifier.fillMaxWidth())
                Dropdown(tr("Diagnostic avant", "Diagnosis before", "التشخيص قبل"), options, before, { it?.let { d -> L.date(d.createdAt) } ?: none }, { before = it })
                Dropdown(tr("Diagnostic après", "Diagnosis after", "التشخيص بعد"), options, after, { it?.let { d -> L.date(d.createdAt) } ?: none }, { after = it })
            }
        },
        confirmButton = {
            TextButton(enabled = desc.isNotBlank(), onClick = {
                onSave(desc.trim(), km.toIntOrNull(), parts.split(',').map { it.trim() }.filter { it.isNotEmpty() }, result.trim(), before?.id, after?.id)
            }) { Text(tr("Enregistrer", "Save", "حفظ")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Annuler", "Cancel", "إلغاء")) } },
    )
}

@Composable
fun CompareScreen(container: AppContainer, kind: String, a: Long, b: Long, back: () -> Unit) {
    val kb by container.knowledge.knowledgeBase.collectAsState()
    val l = lang()
    AppScaffold(tr("Comparaison", "Comparison", "مقارنة"), back) { pad ->
        ScreenColumn(pad) {
            if (kind == "obd") {
                val data by produceState<Triple<String, String, List<com.autoexpert.obd.analysis.ChannelComparison>>?>(null, a, b) {
                    val dao = container.db.sessions()
                    val all = dao.allObd().associateBy { it.id }
                    val (first, second) = listOf(a, b).sortedBy { all[it]?.startedAt ?: 0 }
                    val sa = dao.samples(first).map { Sample(it.key, it.value, it.t) }
                    val sb = dao.samples(second).map { Sample(it.key, it.value, it.t) }
                    value = Triple(all[first]?.let { L.date(it.startedAt) } ?: "?", all[second]?.let { L.date(it.startedAt) } ?: "?", SessionStats.compare(sa, sb))
                }
                val d = data
                if (d == null) EmptyState("…") else {
                    Text(tr("Avant : ", "Before: ", "قبل: ") + d.first + "\n" + tr("Après : ", "After: ", "بعد: ") + d.second, style = MaterialTheme.typography.bodySmall)
                    d.third.forEach { c ->
                        val ch = PidRegistry.channel(c.key)
                        SectionCard(ch?.let { Txt(it.nameFr, it.nameEn, it.nameAr).get(l) + " (" + it.unit + ")" } ?: c.key) {
                            KeyValue(tr("Moyenne avant", "Mean before", "المتوسط قبل"), c.before?.let { L.num(it.mean) + "  [" + L.num(it.min) + " – " + L.num(it.max) + "]" } ?: "-")
                            KeyValue(tr("Moyenne après", "Mean after", "المتوسط بعد"), c.after?.let { L.num(it.mean) + "  [" + L.num(it.min) + " – " + L.num(it.max) + "]" } ?: "-")
                            c.meanDelta?.let { KeyValue("Δ", (if (it >= 0) "+" else "") + L.num(it)) }
                        }
                    }
                    Text(tr("Comparer uniquement des enregistrements faits dans les mêmes conditions (moteur chaud, même régime).", "Only compare recordings made in the same conditions (warm engine, same speed).", "قارن فقط التسجيلات في نفس الظروف."), style = MaterialTheme.typography.bodySmall, color = Palette.Warn)
                }
            } else {
                val pair by produceState<Pair<DiagnosticSessionEntity?, DiagnosticSessionEntity?>?>(null, a, b) {
                    val x = container.db.sessions().diagnostic(a); val y = container.db.sessions().diagnostic(b)
                    value = listOf(x, y).sortedBy { it?.createdAt ?: 0 }.let { it[0] to it[1] }
                }
                val p = pair
                if (p == null) EmptyState("…") else {
                    val (before, after) = p
                    val ca = before?.let { DiagnosisController.decodeCase(it.caseJson) }
                    val cb = after?.let { DiagnosisController.decodeCase(it.caseJson) }
                    val causesA = before?.let { DiagnosisController.decodeCauses(it.causesJson) }.orEmpty()
                    val causesB = after?.let { DiagnosisController.decodeCauses(it.causesJson) }.orEmpty()
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(tr("Avant\n", "Before\n", "قبل\n") + (before?.let { L.date(it.createdAt) } ?: "?"), Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                        Text(tr("Après\n", "After\n", "بعد\n") + (after?.let { L.date(it.createdAt) } ?: "?"), Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                    }
                    SectionCard(tr("Codes défaut", "Fault codes", "رموز الأعطال")) {
                        val da = ca?.dtcs.orEmpty().toSet(); val db = cb?.dtcs.orEmpty().toSet()
                        (da + db).sorted().forEach { c ->
                            val status = when { c in da && c !in db -> tr("disparu ✓", "gone ✓", "اختفى ✓"); c !in da -> tr("nouveau", "new", "جديد"); else -> tr("toujours présent", "still present", "ما زال موجودا") }
                            KeyValue(c, status)
                        }
                        if (da.isEmpty() && db.isEmpty()) Text("-")
                    }
                    SectionCard(tr("Symptômes", "Symptoms", "الأعراض")) {
                        val sa = ca?.symptoms.orEmpty().toSet(); val sb = cb?.symptoms.orEmpty().toSet()
                        (sa + sb).forEach { s ->
                            val name = kb.symptoms[s]?.name?.get(l) ?: s
                            KeyValue(name, when { s in sa && s !in sb -> tr("disparu ✓", "gone ✓", "اختفى ✓"); s !in sa -> tr("nouveau", "new", "جديد"); else -> tr("persiste", "persists", "مستمر") })
                        }
                    }
                    SectionCard(tr("Causes principales", "Main causes", "الأسباب الرئيسية")) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Column(Modifier.weight(1f)) { causesA.take(5).forEach { Text(it.name + " " + L.pct(it.probability), style = MaterialTheme.typography.bodySmall) } }
                            Column(Modifier.weight(1f)) { causesB.take(5).forEach { Text(it.name + " " + L.pct(it.probability), style = MaterialTheme.typography.bodySmall) } }
                        }
                    }
                    val la = ca?.liveData.orEmpty(); val lb = cb?.liveData.orEmpty()
                    if (la.isNotEmpty() || lb.isNotEmpty()) SectionCard(tr("Données OBD2 jointes", "Attached OBD2 data", "بيانات OBD2")) {
                        (la.keys + lb.keys).sorted().forEach { k ->
                            KeyValue(PidRegistry.channel(k)?.let { Txt(it.nameFr, it.nameEn, it.nameAr).get(l) } ?: k,
                                (la[k]?.let(L::num) ?: "-") + " → " + (lb[k]?.let(L::num) ?: "-"))
                        }
                    }
                }
            }
        }
    }
}
