package com.autoexpert.diagnostic.ui.wiring

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.autoexpert.diagnostic.AppContainer
import com.autoexpert.diagnostic.core.AppSettings
import com.autoexpert.diagnostic.ui.LocalLang
import com.autoexpert.diagnostic.ui.Routes
import com.autoexpert.diagnostic.ui.components.AppScaffold
import com.autoexpert.diagnostic.ui.components.Banner
import com.autoexpert.diagnostic.ui.components.BannerKind
import com.autoexpert.diagnostic.ui.components.Dropdown
import com.autoexpert.diagnostic.ui.components.ScreenColumn
import com.autoexpert.diagnostic.ui.components.SectionCard
import com.autoexpert.diagnostic.ui.tr
import com.autoexpert.engine.Txt
import com.autoexpert.wiring.Component
import com.autoexpert.wiring.ComponentReference
import com.autoexpert.wiring.Connector
import com.autoexpert.wiring.ConnectorKind
import com.autoexpert.wiring.ConnectorPin
import com.autoexpert.wiring.DataStatus
import com.autoexpert.wiring.ImageKind
import com.autoexpert.wiring.PinRole
import com.autoexpert.wiring.Provenance
import com.autoexpert.wiring.TechnicalSource
import com.autoexpert.wiring.VehicleScope
import com.autoexpert.wiring.WireColors
import com.autoexpert.wiring.WiringIssue
import com.autoexpert.wiring.WiringReference
import com.autoexpert.wiring.WiringSearch
import com.autoexpert.wiring.WiringUserData
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private class PinDraft(pin: String, role: PinRole, function: String, color: String, section: String, expected: String) {
    var pin by mutableStateOf(pin)
    var role by mutableStateOf(role)
    var function by mutableStateOf(function)
    var color by mutableStateOf(color)
    var section by mutableStateOf(section)
    var expected by mutableStateOf(expected)
}

private fun today() = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

/**
 * Manual sheet: a connector read from the user's own documentation, with its pins. Always saved as
 * "non vérifié" and tied to a vehicle; colours must be valid DIN codes.
 */
@Composable
fun ConnectorEditorScreen(container: AppContainer, settings: AppSettings, componentId: String, connectorId: String, go: (String) -> Unit, back: () -> Unit) {
    val lib by container.wiring.library.collectAsState()
    val lang = LocalLang.current
    val scope = rememberCoroutineScope()
    val v = activeVehicle(container, settings)
    val existing = connectorId.takeIf { it.isNotBlank() }?.let { id -> container.wiring.userPack().connectors.firstOrNull { it.id == id } }
    val existingPins = existing?.let { c -> container.wiring.userPack().pins.filter { it.connectorId == c.id } }.orEmpty()

    var component by remember { mutableStateOf<Component?>(lib.components[existing?.componentId ?: componentId]) }
    var name by rememberSaveable { mutableStateOf(existing?.name?.fr.orEmpty()) }
    var code by rememberSaveable { mutableStateOf(existing?.code.orEmpty()) }
    var kind by remember { mutableStateOf(existing?.kind ?: ConnectorKind.COMPONENT) }
    var pinCount by remember { mutableStateOf((existing?.pinCount ?: 4).toString()) }
    var rows by rememberSaveable { mutableStateOf((existing?.rows ?: 1).toString()) }
    var make by rememberSaveable(v) { mutableStateOf(existing?.scope?.makes?.firstOrNull() ?: v?.make.orEmpty()) }
    var model by rememberSaveable(v) { mutableStateOf(existing?.scope?.models?.firstOrNull() ?: v?.model.orEmpty()) }
    var yearFrom by rememberSaveable(v) { mutableStateOf((existing?.scope?.yearFrom ?: v?.year)?.toString().orEmpty()) }
    var yearTo by rememberSaveable(v) { mutableStateOf((existing?.scope?.yearTo ?: v?.year)?.toString().orEmpty()) }
    var engine by rememberSaveable(v) { mutableStateOf(existing?.scope?.engineCodes?.firstOrNull() ?: v?.engineCode.orEmpty()) }
    var version by rememberSaveable { mutableStateOf(existing?.scope?.versions?.firstOrNull() ?: container.wiringVersion.value) }
    var source by rememberSaveable { mutableStateOf(existing?.provenance?.sourceId?.let { lib.sources[it]?.title }.orEmpty()) }
    var partNumber by rememberSaveable { mutableStateOf("") }
    var supplier by rememberSaveable { mutableStateOf("") }
    var issues by remember { mutableStateOf<List<WiringIssue>?>(null) }
    var savedId by remember { mutableStateOf<String?>(null) }
    val pins = remember {
        mutableStateListOf<PinDraft>().apply {
            if (existing != null) existing.orderedPins.forEach { p ->
                val e = existingPins.firstOrNull { it.pin == p }
                add(PinDraft(p, e?.role ?: PinRole.OTHER, e?.function?.fr.orEmpty(), e?.color.orEmpty(), e?.sectionMm2?.toString().orEmpty(), e?.expected?.fr.orEmpty()))
            }
            else repeat(4) { add(PinDraft((it + 1).toString(), PinRole.OTHER, "", "", "", "")) }
        }
    }
    fun resize(count: Int) {
        val n = count.coerceIn(1, 250)
        while (pins.size < n) pins.add(PinDraft((pins.size + 1).toString(), PinRole.OTHER, "", "", "", ""))
        while (pins.size > n) pins.removeAt(pins.size - 1)
    }

    val noneLabel = tr("— aucun —", "— none —", "— لا شيء —")
    val vehicleRequired = tr("Indiquez au minimum la marque et le modèle du véhicule.", "Enter at least the vehicle make and model.", "أدخل الماركة والطراز على الأقل.")
    AppScaffold(tr("Saisie d'une fiche connecteur", "Connector sheet entry", "إدخال بطاقة موصل"), back) { pad ->
        ScreenColumn(pad) {
            Banner(tr("Recopiez les informations de votre documentation (ELSA, Autodata, manuel atelier…). La fiche sera marquée « non vérifié » et rattachée au véhicule indiqué.",
                "Copy the information from your documentation. The sheet will be marked \"unverified\" and tied to the vehicle entered.",
                "انسخ المعلومات من وثائقك. ستعتبر البطاقة غير موثقة."), BannerKind.INFO)
            SectionCard(tr("Connecteur", "Connector", "الموصل")) {
                Dropdown(tr("Composant", "Component", "المكون"), listOf<Component?>(null) + lib.components.values.sortedBy { it.name.get(lang) }, component,
                    { c: Component? -> c?.name?.get(lang) ?: noneLabel }, { component = it })
                OutlinedTextField(name, { name = it }, label = { Text(tr("Nom du connecteur", "Connector name", "اسم الموصل")) }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("editor_name"))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(code, { code = it }, label = { Text(tr("Code (ex. T5)", "Code (e.g. T5)", "الرمز")) }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(pinCount, { pinCount = it.filter(Char::isDigit).take(3); pinCount.toIntOrNull()?.let(::resize) }, label = { Text(tr("Broches", "Pins", "الأطراف")) }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(rows, { rows = it.filter(Char::isDigit).take(2) }, label = { Text(tr("Rangées", "Rows", "الصفوف")) }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Dropdown(tr("Type", "Type", "النوع"), listOf(ConnectorKind.COMPONENT, ConnectorKind.ECU, ConnectorKind.INLINE, ConnectorKind.FUSE_BOX, ConnectorKind.RELAY_SOCKET, ConnectorKind.DIAGNOSTIC), kind,
                    { k: ConnectorKind -> k.name }, { kind = it })
            }
            SectionCard(tr("Véhicule", "Vehicle", "المركبة")) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(make, { make = it }, label = { Text(tr("Marque", "Make", "الماركة")) }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(model, { model = it }, label = { Text(tr("Modèle", "Model", "الطراز")) }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(yearFrom, { yearFrom = it.filter(Char::isDigit).take(4) }, label = { Text(tr("Année de", "Year from", "من سنة")) }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(yearTo, { yearTo = it.filter(Char::isDigit).take(4) }, label = { Text(tr("à", "to", "إلى")) }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(engine, { engine = it }, label = { Text(tr("Code moteur", "Engine code", "رمز المحرك")) }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(version, { version = it }, label = { Text(tr("Version", "Version", "النسخة")) }, singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(source, { source = it }, label = { Text(tr("Source (document consulté)", "Source (document used)", "المصدر")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
            SectionCard(tr("Broches", "Pins", "الأطراف")) {
                Text(tr("Couleurs en codes DIN : BK, BN, RD, OG, YE, GN, BU, VT, GY, WH, PK… bicolore : RD/BK. Laissez vide si inconnu.",
                    "Colours as DIN codes: BK, BN, RD, OG, YE, GN, BU, VT, GY, WH, PK… two-colour: RD/BK. Leave blank if unknown.", "الألوان برموز DIN."),
                    style = MaterialTheme.typography.bodySmall)
                pins.forEachIndexed { i, p ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(p.pin, { p.pin = it.trim() }, label = { Text("PIN") }, singleLine = true, modifier = Modifier.width(80.dp))
                            Dropdown(tr("Rôle", "Role", "الدور"), WiringReference.ROLES.map { it.role }, p.role,
                                { r: PinRole -> WiringReference.role(r).let { it.abbreviation + " – " + it.name.get(lang) } }, { p.role = it }, Modifier.weight(1f))
                        }
                        OutlinedTextField(p.function, { p.function = it }, label = { Text(tr("Fonction", "Function", "الوظيفة")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(p.color, { p.color = it.uppercase() }, label = { Text(tr("Couleur", "Colour", "اللون")) }, singleLine = true,
                                isError = p.color.isNotBlank() && WireColors.parse(p.color) == null, modifier = Modifier.weight(1f))
                            WireSwatch(p.color.ifBlank { null })
                            OutlinedTextField(p.section, { p.section = it.replace(',', '.').filter { c -> c.isDigit() || c == '.' } }, label = { Text("mm²") }, singleLine = true, modifier = Modifier.weight(1f))
                        }
                        OutlinedTextField(p.expected, { p.expected = it }, label = { Text(tr("Valeur attendue (selon doc.)", "Expected value (per doc.)", "القيمة المتوقعة")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        if (i < pins.size - 1) HorizontalDivider()
                    }
                }
            }
            SectionCard(tr("Référence de la pièce (facultatif)", "Part number (optional)", "مرجع القطعة")) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(partNumber, { partNumber = it }, label = { Text(tr("Référence", "Part number", "المرجع")) }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(supplier, { supplier = it }, label = { Text(tr("Fabricant", "Supplier", "المصنع")) }, singleLine = true, modifier = Modifier.weight(1f))
                }
            }
            issues?.let { list ->
                if (list.any { it.error }) Banner(tr("Fiche refusée :", "Sheet refused:", "رفضت البطاقة:"), BannerKind.DANGER)
                else Banner(tr("Fiche enregistrée (non vérifiée).", "Sheet saved (unverified).", "تم الحفظ (غير موثق)."), BannerKind.OK)
                IssuesList(list.filter { it.error })
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(modifier = Modifier.testTag("editor_save"), onClick = {
                    val scopeV = VehicleScope(
                        makes = setOfNotNull(make.trim().ifBlank { null }),
                        models = setOfNotNull(model.trim().ifBlank { null }),
                        yearFrom = yearFrom.toIntOrNull(), yearTo = yearTo.toIntOrNull(),
                        engineCodes = setOfNotNull(engine.trim().ifBlank { null }),
                        versions = setOfNotNull(version.trim().ifBlank { null }),
                    )
                    if (scopeV.makes.isEmpty() || scopeV.models.isEmpty()) { issues = listOf(WiringIssue(true, vehicleRequired)); return@Button }
                    val id = existing?.id ?: ("user_c_" + System.currentTimeMillis())
                    val sourceId = source.trim().takeIf { it.isNotBlank() }?.let { "src_$id" }
                    val prov = Provenance(DataStatus.UNVERIFIED, sourceId, today(), 0)
                    val c = Connector(
                        id = id, name = Txt(name.ifBlank { code.ifBlank { id } }), kind = kind, componentId = component?.id, code = code.trim(),
                        pinCount = pins.size, rows = rows.toIntOrNull()?.coerceIn(1, 12) ?: 1, pinOrder = pins.map { it.pin.ifBlank { "?" } },
                        scope = scopeV, provenance = prov,
                    )
                    val pinList = pins.filter { it.function.isNotBlank() || it.color.isNotBlank() || it.role != PinRole.OTHER }.map {
                        ConnectorPin(id, it.pin, it.role, Txt(it.function), it.color.ifBlank { null }, it.section.toDoubleOrNull(), expected = it.expected.ifBlank { null }?.let { e -> Txt(e) }, provenance = prov)
                    }
                    val check = WiringUserData.upsertConnector(container.wiring.userPack(), c, pinList)
                    if (check.isFailure) { issues = listOf(WiringIssue(true, check.exceptionOrNull()?.message ?: "?")); return@Button }
                    scope.launch {
                        issues = container.wiring.updateUserPack { pack ->
                            var p = pack
                            if (sourceId != null) p = WiringUserData.upsertSource(p, TechnicalSource(sourceId, source.trim()))
                            p = WiringUserData.upsertConnector(p, c, pinList).getOrDefault(p)
                            val cid = component?.id
                            if (partNumber.isNotBlank() && cid != null) {
                                p = WiringUserData.upsertReference(p, ComponentReference("ref_$id", cid, partNumber.trim(), supplier.trim(), scopeV, id, prov))
                            }
                            p
                        }
                        if (issues?.none { it.error } == true) savedId = id
                    }
                }) { Text(tr("Enregistrer", "Save", "حفظ")) }
                savedId?.let { id -> OutlinedButton(onClick = { go(Routes.wiringConnector(id)) }) { Text(tr("Voir la fiche", "View the sheet", "عرض البطاقة")) } }
            }
        }
    }
}

/**
 * Identification from a photo: the app reads the text of the label (offline OCR) and looks for a
 * known part number. It never identifies a part from its appearance alone.
 */
@Composable
fun PhotoIdentifyScreen(container: AppContainer, settings: AppSettings, go: (String) -> Unit, back: () -> Unit) {
    val lib by container.wiring.library.collectAsState()
    val lang = LocalLang.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var text by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var uri by remember { mutableStateOf<Uri?>(null) }
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var manual by rememberSaveable { mutableStateOf("") }
    var filing by remember { mutableStateOf(false) }
    var saved by remember { mutableStateOf<String?>(null) }
    val savedMsg = tr("Photo enregistrée dans vos documents (non vérifiée).", "Photo saved to your documents (unverified).", "تم حفظ الصورة.")

    val pick = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { u ->
        if (u != null) {
            uri = u; bitmap = null; busy = true; error = null; saved = null
            scope.launch { runCatching { container.vision.readText(u) }.onSuccess { text = it }.onFailure { error = it.message }; busy = false }
        }
    }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { b: Bitmap? ->
        if (b != null) {
            bitmap = b; uri = null; busy = true; error = null; saved = null
            scope.launch { runCatching { container.vision.readText(b) }.onSuccess { text = it }.onFailure { error = it.message }; busy = false }
        }
    }
    AppScaffold(tr("Identification par photo", "Identify from a photo", "التعرف بالصورة"), back) { pad ->
        ScreenColumn(pad) {
            Banner(tr("Photographiez l'étiquette ou le marquage de la pièce. L'application lit la référence (hors ligne) et la cherche dans votre bibliothèque. Elle n'identifie jamais une pièce à son apparence et n'invente aucune référence.",
                "Photograph the label or marking of the part. The app reads the part number (offline) and looks it up in your library. It never identifies a part from its appearance and never invents a part number.",
                "صوّر ملصق القطعة. يقرأ التطبيق المرجع ويبحث عنه."), BannerKind.INFO)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { camera.launch(null) }, enabled = !busy) { Text(tr("Prendre une photo", "Take a photo", "التقاط صورة")) }
                OutlinedButton(onClick = { pick.launch("image/*") }, enabled = !busy) { Text(tr("Choisir une image", "Pick an image", "اختيار صورة")) }
            }
            if (busy) CircularProgressIndicator()
            error?.let { Banner(it, BannerKind.DANGER) }
            OutlinedTextField(manual, { manual = it }, label = { Text(tr("…ou saisir la référence lue", "…or type the part number", "أو أدخل المرجع")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            val source = listOfNotNull(text, manual.ifBlank { null }).joinToString("\n")
            if (source.isNotBlank()) {
                val refs = WiringSearch.findReferencesInText(lib, source)
                SectionCard(tr("Références reconnues", "Recognised part numbers", "المراجع المعروفة")) {
                    if (refs.isEmpty()) {
                        Text(tr("Aucune référence de votre bibliothèque n'a été trouvée dans ce texte. Ajoutez la référence à une fiche (saisie manuelle) après vérification sur votre documentation.",
                            "No part number of your library was found in this text. Add it to a sheet (manual entry) after checking your documentation.", "لم يعثر على أي مرجع."),
                            style = MaterialTheme.typography.bodySmall)
                        NoManufacturerDiagram()
                    }
                    refs.forEach { r ->
                        val comp = lib.components[r.componentId]
                        ListRow("${r.supplier} ${r.partNumber}".trim(), (comp?.name?.get(lang) ?: r.componentId) + " • " + r.scope.describe(), r.provenance.status, { go(Routes.wiringComponent(r.componentId)) })
                    }
                }
                text?.let { t -> SectionCard(tr("Texte lu", "Text read", "النص المقروء")) { Text(t.take(1200), style = MaterialTheme.typography.bodySmall) } }
            }
            saved?.let { Banner(it, BannerKind.OK) }
            if ((uri != null || bitmap != null) && saved == null) {
                if (!filing) OutlinedButton(onClick = { filing = true }) { Text(tr("Classer cette photo dans mes documents", "File this photo in my documents", "حفظ الصورة في وثائقي")) }
                else DocumentMetaForm(container, settings, ImageKind.PHOTO, null, onSubmit = { meta ->
                    scope.launch {
                        val u = uri
                        val b = bitmap
                        val issues = when {
                            u != null -> container.wiringDocs.import(u, meta).getOrElse { listOf(WiringIssue(true, it.message ?: "?")) }
                            b != null -> container.wiringDocs.importBitmap(b, meta)
                            else -> emptyList()
                        }
                        saved = if (issues.any { it.error }) null else savedMsg
                        if (issues.any { it.error }) error = issues.filter { it.error }.joinToString { it.message }
                        filing = false
                    }
                }, onCancel = { filing = false })
            }
            Text(tr("Résultat de lecture fourni à titre indicatif : comparez toujours la référence avec la pièce.", "Reading result is indicative: always compare the part number with the part.", "النتيجة إرشادية."),
                style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Light)
        }
    }
}
