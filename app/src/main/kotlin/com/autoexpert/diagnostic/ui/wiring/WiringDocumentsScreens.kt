package com.autoexpert.diagnostic.ui.wiring

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.webkit.WebView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.autoexpert.diagnostic.AppContainer
import com.autoexpert.diagnostic.core.AppSettings
import com.autoexpert.diagnostic.core.WiringDocuments
import com.autoexpert.diagnostic.ui.LocalLang
import com.autoexpert.diagnostic.ui.Routes
import com.autoexpert.diagnostic.ui.components.AppScaffold
import com.autoexpert.diagnostic.ui.components.Banner
import com.autoexpert.diagnostic.ui.components.BannerKind
import com.autoexpert.diagnostic.ui.components.ConfirmDialog
import com.autoexpert.diagnostic.ui.components.Dropdown
import com.autoexpert.diagnostic.ui.components.EmptyState
import com.autoexpert.diagnostic.ui.components.KeyValue
import com.autoexpert.diagnostic.ui.components.ScreenColumn
import com.autoexpert.diagnostic.ui.components.SectionCard
import com.autoexpert.diagnostic.ui.tr
import com.autoexpert.wiring.Component
import com.autoexpert.wiring.ImageKind
import com.autoexpert.wiring.VehicleImage
import com.autoexpert.wiring.VehicleScope
import com.autoexpert.wiring.WiringImportResult
import com.autoexpert.wiring.WiringIssue
import com.autoexpert.wiring.WiringUserData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

fun imageKindLabel(k: ImageKind): com.autoexpert.engine.Txt = when (k) {
    ImageKind.PHOTO -> com.autoexpert.engine.Txt("Photo", "Photo", "صورة")
    ImageKind.ILLUSTRATION -> com.autoexpert.engine.Txt("Illustration", "Illustration", "رسم توضيحي")
    ImageKind.CONNECTOR_VIEW -> com.autoexpert.engine.Txt("Vue de connecteur", "Connector view", "عرض الموصل")
    ImageKind.LOCATION -> com.autoexpert.engine.Txt("Emplacement", "Location", "الموقع")
    ImageKind.EXPLODED -> com.autoexpert.engine.Txt("Vue éclatée", "Exploded view", "عرض مفكك")
    ImageKind.SCHEMATIC_DOCUMENT -> com.autoexpert.engine.Txt("Schéma / document technique", "Diagram / technical document", "مخطط / وثيقة")
}

/** Form used to file a document (or a photo) by vehicle and component. */
@Composable
fun DocumentMetaForm(
    container: AppContainer,
    settings: AppSettings,
    initialKind: ImageKind,
    presetComponent: String?,
    onSubmit: (WiringDocuments.Meta) -> Unit,
    onCancel: () -> Unit,
) {
    val lib by container.wiring.library.collectAsState()
    val lang = LocalLang.current
    val v = activeVehicle(container, settings)
    var caption by remember { mutableStateOf("") }
    var make by remember(v) { mutableStateOf(v?.make.orEmpty()) }
    var model by remember(v) { mutableStateOf(v?.model.orEmpty()) }
    var year by remember(v) { mutableStateOf(v?.year?.toString().orEmpty()) }
    var engine by remember(v) { mutableStateOf(v?.engineCode.orEmpty()) }
    var version by remember { mutableStateOf(container.wiringVersion.value) }
    var kind by remember { mutableStateOf(initialKind) }
    var component by remember { mutableStateOf<Component?>(presetComponent?.let { lib.components[it] }) }
    var exact by remember { mutableStateOf(false) }
    var source by remember { mutableStateOf("") }
    var license by remember { mutableStateOf("") }
    var rights by remember { mutableStateOf(false) }
    val noneLabel = tr("— aucun —", "— none —", "— لا شيء —")
    SectionCard(tr("Classer le document", "File the document", "تصنيف الوثيقة")) {
        OutlinedTextField(caption, { caption = it }, label = { Text(tr("Titre / légende", "Title / caption", "العنوان")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Dropdown(tr("Type", "Type", "النوع"), ImageKind.entries.toList(), kind, { k: ImageKind -> imageKindLabel(k).get(lang) }, { kind = it })
        Dropdown(tr("Composant", "Component", "المكون"), listOf<Component?>(null) + lib.components.values.sortedBy { it.name.get(lang) }, component,
            { c: Component? -> c?.name?.get(lang) ?: noneLabel }, { component = it })
        Text(tr("Véhicule concerné", "Vehicle", "المركبة"), fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(make, { make = it }, label = { Text(tr("Marque", "Make", "الماركة")) }, singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(model, { model = it }, label = { Text(tr("Modèle", "Model", "الطراز")) }, singleLine = true, modifier = Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(year, { year = it.filter(Char::isDigit).take(4) }, label = { Text(tr("Année", "Year", "السنة")) }, singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(engine, { engine = it }, label = { Text(tr("Code moteur", "Engine code", "رمز المحرك")) }, singleLine = true, modifier = Modifier.weight(1f))
        }
        OutlinedTextField(version, { version = it }, label = { Text(tr("Version (facultatif)", "Version (optional)", "النسخة")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        val scope = VehicleScope(
            makes = setOfNotNull(make.trim().ifBlank { null }),
            models = setOfNotNull(model.trim().ifBlank { null }),
            yearFrom = year.toIntOrNull(), yearTo = year.toIntOrNull(),
            engineCodes = setOfNotNull(engine.trim().ifBlank { null }),
            versions = setOfNotNull(version.trim().ifBlank { null }),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(exact && !scope.isUnrestricted, { exact = it }, enabled = !scope.isUnrestricted)
            Text(tr("Montre la pièce exacte de ce véhicule (pas une illustration)", "Shows the exact part of this vehicle (not an illustration)", "يظهر القطعة الدقيقة"), style = MaterialTheme.typography.bodySmall)
        }
        OutlinedTextField(source, { source = it }, label = { Text(tr("Source (ex. ELSA, Autodata, manuel atelier…)", "Source (e.g. workshop manual…)", "المصدر")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(license, { license = it }, label = { Text(tr("Droits d'usage / licence", "Usage rights / licence", "حقوق الاستخدام")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(rights, { rights = it })
            Text(tr("Je dispose du droit d'utiliser ce document (licence ou abonnement). Il reste privé sur cet appareil.",
                "I am entitled to use this document (licence or subscription). It stays private on this device.", "لدي حق استخدام هذه الوثيقة."), style = MaterialTheme.typography.bodySmall)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { onSubmit(WiringDocuments.Meta(caption, kind, component?.id, scope, exact && !scope.isUnrestricted, source.trim(), license.trim())) }, enabled = rights) {
                Text(tr("Enregistrer", "Save", "حفظ"))
            }
            TextButton(onClick = onCancel) { Text(tr("Annuler", "Cancel", "إلغاء")) }
        }
    }
}

@Composable
fun IssuesList(issues: List<WiringIssue>) {
    issues.take(30).forEach { Text((if (it.error) "✖ " else "⚠ ") + it.message, style = MaterialTheme.typography.bodySmall, color = if (it.error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant) }
    if (issues.size > 30) Text("… +${issues.size - 30}", style = MaterialTheme.typography.bodySmall)
}

/** Import of wiring packs (JSON) and technical documents, list of packs and documents, table statistics. */
@Composable
fun WiringDocumentsScreen(container: AppContainer, settings: AppSettings, go: (String) -> Unit, back: () -> Unit) {
    val lib by container.wiring.library.collectAsState()
    val lang = LocalLang.current
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var pendingDoc by remember { mutableStateOf<Uri?>(null) }
    var packResult by remember { mutableStateOf<WiringImportResult?>(null) }
    var message by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
    var toDelete by remember { mutableStateOf<VehicleImage?>(null) }
    var packToRemove by remember { mutableStateOf<String?>(null) }
    var refresh by remember { mutableIntStateOf(0) }
    val packs by produceState(emptyList<com.autoexpert.db.wiring.WiringRepository.PackInfo>(), lib, refresh) { value = container.wiring.packs() }
    val counts by produceState(emptyMap<String, Int>(), lib, refresh) { value = container.wiring.tableCounts() }

    val pickPack = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val text = withContext(Dispatchers.IO) { runCatching { context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } }.getOrNull() }
            packResult = if (text == null) WiringImportResult(null, listOf(WiringIssue(true, "Fichier illisible"))) else container.wiring.importPack(text)
            refresh++
        }
    }
    val filedMsg = tr("Document classé (non vérifié).", "Document filed (unverified).", "تم تصنيف الوثيقة.")
    val pickDoc = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> pendingDoc = uri }

    AppScaffold(tr("Documents et import", "Documents and import", "الوثائق والاستيراد"), back) { pad ->
        ScreenColumn(pad) {
            Banner(tr("Tout reste sur l'appareil, sans serveur. Les documents importés sont marqués « non vérifié » : l'application ne peut pas garantir leur exactitude. Respectez les licences de vos sources.",
                "Everything stays on the device, no server. Imported documents are marked \"unverified\": the app cannot guarantee their accuracy. Respect your sources' licences.",
                "كل شيء يبقى على الجهاز. الوثائق المستوردة غير موثقة."), BannerKind.INFO)
            message?.let { (m, ok) -> Banner(m, if (ok) BannerKind.OK else BannerKind.DANGER) }
            val doc = pendingDoc
            if (doc != null) {
                Text(tr("Fichier : ", "File: ", "الملف: ") + container.wiringDocs.displayName(doc), style = MaterialTheme.typography.bodySmall)
                DocumentMetaForm(container, settings, ImageKind.SCHEMATIC_DOCUMENT, null, onSubmit = { meta ->
                    scope.launch {
                        container.wiringDocs.import(doc, meta)
                            .onSuccess { issues ->
                                message = if (issues.any { it.error }) issues.filter { it.error }.joinToString { it.message } to false
                                else filedMsg to true
                            }
                            .onFailure { message = (it.message ?: it.toString()) to false }
                        pendingDoc = null
                        refresh++
                    }
                }, onCancel = { pendingDoc = null })
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { pickDoc.launch(WiringDocuments.SUPPORTED.keys.toTypedArray()) }) { Text(tr("Importer un document", "Import a document", "استيراد وثيقة")) }
                    OutlinedButton(onClick = { pickPack.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }) { Text(tr("Paquet JSON", "JSON pack", "حزمة JSON")) }
                }
                Text(tr("Documents : PDF, SVG, PNG, JPG. Paquet JSON : format décrit dans docs/FORMAT_CABLAGE.md (validé avant installation).",
                    "Documents: PDF, SVG, PNG, JPG. JSON pack: format in docs/FORMAT_CABLAGE.md (validated before install).", "PDF وSVG وPNG وJPG."), style = MaterialTheme.typography.bodySmall)
            }
            packResult?.let { r ->
                SectionCard(tr("Résultat de l'import", "Import result", "نتيجة الاستيراد")) {
                    val installed = r.pack
                    if (r.issues.any { it.error } || installed == null) Banner(tr("Paquet refusé : rien n'a été installé.", "Pack refused: nothing was installed.", "رفضت الحزمة."), BannerKind.DANGER)
                    else Banner(tr("Paquet installé : ", "Pack installed: ", "تم التثبيت: ") + installed.title.get(lang), BannerKind.OK)
                    IssuesList(r.issues)
                }
            }
            val docs = lib.images.values.toList()
            SectionCard(tr("Mes documents", "My documents", "وثائقي") + " (${docs.size})") {
                if (docs.isEmpty()) Text(tr("Aucun document importé.", "No imported document.", "لا توجد وثائق."), style = MaterialTheme.typography.bodySmall)
                docs.forEach { d ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            ListRow(d.caption.get(lang), imageKindLabel(d.kind).get(lang) + " • " + d.scope.describe().ifBlank { tr("véhicule non précisé", "vehicle not specified", "غير محدد") } +
                                (d.componentId?.let { lib.components[it]?.name?.get(lang) }?.let { " • $it" } ?: ""), d.provenance.status, { go(Routes.wiringDoc(d.id)) })
                        }
                        if (lib.packs.any { it.packId == WiringUserData.USER_PACK_ID && it.images.any { i -> i.id == d.id } }) TextButton(onClick = { toDelete = d }) { Text(tr("Suppr.", "Delete", "حذف")) }
                    }
                    HorizontalDivider()
                }
            }
            SectionCard(tr("Paquets installés", "Installed packs", "الحزم المثبتة")) {
                packs.forEach { p ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(p.title, fontWeight = FontWeight.SemiBold)
                            Text("${p.packId} • v${p.version}" + if (p.builtIn) tr(" • intégré", " • built-in", " • مدمج") else "", style = MaterialTheme.typography.bodySmall)
                        }
                        if (!p.builtIn && p.packId != WiringUserData.USER_PACK_ID) TextButton(onClick = { packToRemove = p.packId }) { Text(tr("Retirer", "Remove", "إزالة")) }
                    }
                }
            }
            SectionCard(tr("Tables de la base câblage", "Wiring database tables", "جداول قاعدة الأسلاك")) {
                counts.forEach { (t, n) -> KeyValue(t, n.toString()) }
            }
        }
    }
    toDelete?.let { d ->
        ConfirmDialog(tr("Supprimer le document ?", "Delete the document?", "حذف الوثيقة؟"), d.caption.get(lang), tr("Supprimer", "Delete", "حذف"),
            onConfirm = { scope.launch { container.wiringDocs.delete(d); refresh++ } }, onDismiss = { toDelete = null }, danger = true)
    }
    packToRemove?.let { id ->
        ConfirmDialog(tr("Retirer le paquet ?", "Remove the pack?", "إزالة الحزمة؟"), id, tr("Retirer", "Remove", "إزالة"),
            onConfirm = { scope.launch { container.wiring.removePack(id); refresh++ } }, onDismiss = { packToRemove = null }, danger = true)
    }
}

/** Viewer for a filed document: images (zoom), PDF pages (PdfRenderer), SVG (local WebView, JavaScript off). */
@Composable
fun WiringDocumentScreen(container: AppContainer, id: String, go: (String) -> Unit, back: () -> Unit) {
    val lib by container.wiring.library.collectAsState()
    val lang = LocalLang.current
    val d = lib.images[id]
    AppScaffold(d?.caption?.get(lang) ?: tr("Document", "Document", "وثيقة"), back) { pad ->
        if (d == null) { Box(Modifier.padding(pad)) { EmptyState(tr("Document introuvable.", "Document not found.", "الوثيقة غير موجودة.")) }; return@AppScaffold }
        val file = container.wiringDocs.fileOf(d)
        Column(Modifier.fillMaxSize().padding(pad)) {
            Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Banner(
                    if (d.exactVehicle) tr("Document indiqué comme propre à ce véhicule par l'utilisateur (non vérifié par l'application).", "Marked by the user as specific to this vehicle (not checked by the app).", "حدده المستخدم كخاص بهذه المركبة.")
                    else tr("Illustration ou document non rattaché à une pièce exacte : ne pas le considérer comme une photo du véhicule.", "Illustration or document not tied to an exact part: do not treat it as a photo of the vehicle.", "صورة توضيحية وليست صورة المركبة."),
                    BannerKind.WARNING,
                )
                ProvenanceBlock(d.provenance, d.scope, lib)
                d.componentId?.let { cid -> TextButton(onClick = { go(Routes.wiringComponent(cid)) }) { Text(tr("Fiche composant", "Component sheet", "بطاقة المكون")) } }
            }
            Box(Modifier.fillMaxWidth().weight(1f).background(Color(0xFFF5F5F5))) {
                if (!file.exists()) EmptyState(tr("Fichier absent.", "File missing.", "الملف مفقود."))
                else when (d.mime) {
                    "application/pdf" -> PdfView(file)
                    "image/svg+xml" -> SvgView(file)
                    else -> ImageView(file)
                }
            }
        }
    }
}

@Composable
private fun ZoomableBitmap(bitmap: Bitmap) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    Image(
        bitmap.asImageBitmap(), null, contentScale = ContentScale.Fit,
        modifier = Modifier.fillMaxSize()
            .pointerInput(Unit) { detectTransformGestures { _, pan, zoom, _ -> scale = (scale * zoom).coerceIn(1f, 8f); offset += pan } }
            .graphicsLayer(scaleX = scale, scaleY = scale, translationX = offset.x, translationY = offset.y),
    )
}

@Composable
private fun ImageView(file: File) {
    val bmp by produceState<Bitmap?>(null, file) {
        value = withContext(Dispatchers.IO) {
            val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.path, o)
            var sample = 1
            while (o.outWidth / sample > 4096 || o.outHeight / sample > 4096) sample *= 2
            BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })
        }
    }
    bmp?.let { ZoomableBitmap(it) } ?: EmptyState(tr("Image illisible.", "Unreadable image.", "صورة غير مقروءة."))
}

@Composable
private fun PdfView(file: File) {
    var page by remember { mutableIntStateOf(0) }
    var pageCount by remember { mutableIntStateOf(0) }
    var error by remember { mutableStateOf<String?>(null) }
    val bmp by produceState<Bitmap?>(null, file, page) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
                    PdfRenderer(fd).use { r ->
                        pageCount = r.pageCount
                        r.openPage(page.coerceIn(0, r.pageCount - 1)).use { p ->
                            val w = 2000
                            val h = (w.toFloat() * p.height / p.width).toInt().coerceAtLeast(1)
                            Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { b ->
                                b.eraseColor(android.graphics.Color.WHITE)
                                p.render(b, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            }
                        }
                    }
                }
            }.onFailure { error = it.message }.getOrNull()
        }
    }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = { if (page > 0) page-- }, enabled = page > 0) { Text("‹") }
            Text("${page + 1} / ${pageCount.coerceAtLeast(1)}")
            TextButton(onClick = { if (page < pageCount - 1) page++ }, enabled = page < pageCount - 1) { Text("›") }
        }
        Box(Modifier.fillMaxWidth().weight(1f)) {
            error?.let { EmptyState(it) }
            bmp?.let { b -> androidx.compose.runtime.key(page) { ZoomableBitmap(b) } }
        }
    }
}

@Composable
private fun SvgView(file: File) {
    val svg by produceState<String?>(null, file) { value = withContext(Dispatchers.IO) { runCatching { file.readText() }.getOrNull() } }
    val text = svg ?: return
    AndroidView(
        factory = { ctx ->
            WebView(ctx).apply {
                settings.javaScriptEnabled = false
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                settings.builtInZoomControls = true
                settings.displayZoomControls = false
                settings.useWideViewPort = true
                settings.loadWithOverviewMode = true
                setBackgroundColor(android.graphics.Color.WHITE)
                // Local content only: no network is involved.
                loadDataWithBaseURL(null, text, "image/svg+xml", "utf-8", null)
            }
        },
        modifier = Modifier.fillMaxSize(),
    )
}
