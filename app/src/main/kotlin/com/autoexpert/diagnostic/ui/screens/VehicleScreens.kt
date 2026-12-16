package com.autoexpert.diagnostic.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.autoexpert.db.VehicleEntity
import com.autoexpert.db.toEntity
import com.autoexpert.db.toProfile
import com.autoexpert.diagnostic.AppContainer
import com.autoexpert.diagnostic.core.AppSettings
import com.autoexpert.diagnostic.ui.L
import com.autoexpert.diagnostic.ui.Routes
import com.autoexpert.diagnostic.ui.components.AppScaffold
import com.autoexpert.diagnostic.ui.components.Banner
import com.autoexpert.diagnostic.ui.components.BannerKind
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
import com.autoexpert.dtc.VinDecoder
import com.autoexpert.engine.Aspiration
import com.autoexpert.engine.FuelType
import com.autoexpert.engine.InjectionType
import com.autoexpert.engine.VehicleProfile
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@Composable
fun VehiclesScreen(container: AppContainer, settings: AppSettings, go: (String) -> Unit, back: () -> Unit) {
    val vehicles by container.db.vehicles().observeAll().collectAsState(initial = null)
    val scope = rememberCoroutineScope()
    val l = lang()
    AppScaffold(tr("Véhicules", "Vehicles", "المركبات"), back) { pad ->
        ScreenColumn(pad) {
            Button(onClick = { go(Routes.vehicleEdit(0)) }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.Add, null); Text(" " + tr("Nouveau véhicule", "New vehicle", "مركبة جديدة"))
            }
            val list = vehicles
            if (list != null && list.isEmpty()) EmptyState(tr("Aucun véhicule enregistré.", "No vehicle saved.", "لا توجد مركبات مسجلة."))
            list.orEmpty().forEach { v ->
                val active = settings.activeVehicleId == v.id
                SectionCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(v.label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text(L.vehicleSummary(v.toProfile(), l), style = MaterialTheme.typography.bodySmall)
                            if (v.vin.isNotBlank()) Text("VIN ${v.vin}", style = MaterialTheme.typography.bodySmall)
                        }
                        if (active) Pill(tr("Actif", "Active", "نشطة"), Palette.Ok)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!active) OutlinedButton(onClick = { scope.launch { container.settings.setActiveVehicle(v.id) } }) { Text(tr("Activer", "Set active", "تفعيل")) }
                        OutlinedButton(onClick = { go(Routes.vehicleEdit(v.id)) }) { Text(tr("Modifier", "Edit", "تعديل")) }
                        OutlinedButton(onClick = { go(Routes.vehicleHistory(v.id)) }) { Text(tr("Historique", "History", "السجل")) }
                    }
                }
            }
        }
    }
}

@Composable
fun VehicleEditScreen(container: AppContainer, id: Long, back: () -> Unit) {
    val scope = rememberCoroutineScope()
    val l = lang()
    val existing by produceState<VehicleEntity?>(null, id) { value = if (id > 0) container.db.vehicles().get(id) else null }
    val manufacturers by produceState(emptyList<String>()) { value = container.db.vehicles().manufacturers().map { it.name } }
    var loaded by remember { mutableStateOf(id == 0L) }
    var label by remember { mutableStateOf("") }
    var make by remember { mutableStateOf("") }
    var model by remember { mutableStateOf("") }
    var year by remember { mutableStateOf("") }
    var fuel by remember { mutableStateOf<FuelType?>(null) }
    var aspiration by remember { mutableStateOf<Aspiration?>(null) }
    var injection by remember { mutableStateOf(InjectionType.UNKNOWN) }
    var engineCode by remember { mutableStateOf("") }
    var cc by remember { mutableStateOf("") }
    var kw by remember { mutableStateOf("") }
    var vin by remember { mutableStateOf("") }
    var km by remember { mutableStateOf("") }
    var vinResult by remember { mutableStateOf<VinDecoder.Result?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(existing) {
        val e = existing ?: return@LaunchedEffect
        label = e.label; make = e.make; model = e.model; year = e.year?.toString().orEmpty()
        val p = e.toProfile()
        fuel = p.fuel; aspiration = p.aspiration; injection = p.injection
        engineCode = e.engineCode; cc = e.displacementCc?.toString().orEmpty(); kw = e.powerKw?.toString().orEmpty()
        vin = e.vin; km = e.mileageKm?.toString().orEmpty()
        loaded = true
    }

    val title = if (id > 0) tr("Modifier le véhicule", "Edit vehicle", "تعديل المركبة") else tr("Nouveau véhicule", "New vehicle", "مركبة جديدة")
    AppScaffold(title, back, actions = {
        if (id > 0) IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Filled.Delete, tr("Supprimer", "Delete", "حذف")) }
    }) { pad ->
        if (!loaded) return@AppScaffold
        ScreenColumn(pad) {
            SectionCard(tr("Identification", "Identification", "التعريف")) {
                OutlinedTextField(vin, { vin = it.uppercase().take(17) }, label = { Text("VIN") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters))
                OutlinedButton(onClick = {
                    val r = VinDecoder.decode(vin)
                    vinResult = r
                    if (r.valid) {
                        if (make.isBlank() && r.manufacturer != null) make = r.manufacturer!!
                        if (year.isBlank() && r.modelYearCandidates.size == 1) year = r.modelYearCandidates.first().toString()
                    }
                }, enabled = vin.isNotBlank()) { Text(tr("Décoder le VIN", "Decode VIN", "فك رموز VIN")) }
                vinResult?.let { r ->
                    if (!r.valid) Banner(r.errors.joinToString("\n"), BannerKind.WARNING)
                    else {
                        KeyValue("WMI", r.wmi)
                        KeyValue(tr("Constructeur (WMI)", "Manufacturer (WMI)", "الصانع"), r.manufacturer ?: tr("Non répertorié", "Not listed", "غير مدرج"))
                        r.region?.let { KeyValue(tr("Région", "Region", "المنطقة"), it) }
                        KeyValue(tr("Année possible", "Possible year", "السنة المحتملة"), r.modelYearCandidates.joinToString(" / ").ifBlank { "?" })
                        KeyValue(tr("Chiffre de contrôle", "Check digit", "رقم التحقق"), when (r.checkDigitValid) {
                            true -> tr("valide", "valid", "صالح"); false -> tr("invalide (normal hors Amérique du Nord)", "invalid (normal outside North America)", "غير صالح (عادي خارج أمريكا الشمالية)"); null -> "-"
                        })
                        Text(tr("Le VIN ne donne ni le moteur ni l'équipement exact : complétez manuellement.",
                            "The VIN does not give the exact engine or equipment: complete manually.",
                            "رقم VIN لا يحدد المحرك أو التجهيز بدقة: أكمل يدويا."), style = MaterialTheme.typography.bodySmall)
                    }
                }
                OutlinedTextField(label, { label = it }, label = { Text(tr("Nom (ex. Clio client Ben Ali)", "Name (e.g. customer Clio)", "الاسم")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Dropdown(tr("Marque (liste)", "Make (list)", "العلامة (قائمة)"), manufacturers, make.takeIf { it in manufacturers }, { it }, { make = it })
                OutlinedTextField(make, { make = it }, label = { Text(tr("Marque", "Make", "العلامة")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(model, { model = it }, label = { Text(tr("Modèle", "Model", "الطراز")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                NumberField(tr("Année", "Year", "السنة"), year, { year = it.take(4) }, decimal = false)
                NumberField(tr("Kilométrage", "Mileage", "المسافة المقطوعة"), km, { km = it }, decimal = false, suffix = "km")
            }
            SectionCard(tr("Motorisation", "Powertrain", "المحرك")) {
                Dropdown(tr("Énergie", "Fuel", "الوقود"), listOf<FuelType?>(null) + FuelType.entries, fuel, { L.fuel(it).get(l) }, { fuel = it })
                if (fuel == FuelType.HYBRID || fuel == FuelType.ELECTRIC) Banner(tr(
                    "Véhicule haute tension : toute intervention sur le circuit HT (câbles orange) exige une habilitation électrique et la consignation selon la procédure constructeur.",
                    "High-voltage vehicle: any work on the HV circuit (orange cables) requires electrical certification and lock-out per manufacturer procedure.",
                    "مركبة جهد عالٍ: أي تدخل على الدائرة (الكوابل البرتقالية) يتطلب تأهيلا كهربائيا وعزلا وفق إجراء الصانع."), BannerKind.DANGER)
                Dropdown(tr("Admission", "Aspiration", "السحب"), listOf<Aspiration?>(null) + Aspiration.entries, aspiration, { L.aspiration(it).get(l) }, { aspiration = it })
                Dropdown(tr("Injection", "Injection", "الحقن"), InjectionType.entries, injection, { L.injection(it).get(l) }, { injection = it })
                OutlinedTextField(engineCode, { engineCode = it.uppercase() }, label = { Text(tr("Code moteur (ex. K9K, CAYC)", "Engine code (e.g. K9K)", "رمز المحرك")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumberField(tr("Cylindrée", "Displacement", "السعة"), cc, { cc = it }, Modifier.weight(1f), decimal = false, suffix = "cm³")
                    NumberField(tr("Puissance", "Power", "القوة"), kw, { kw = it }, Modifier.weight(1f), decimal = false, suffix = "kW")
                }
            }
            SectionCard(tr("Fonctions accessibles", "Accessible functions", "الوظائف المتاحة")) {
                Text(tr(
                    "Avec un adaptateur ELM327 : uniquement l'OBD2 générique (codes moteur/émissions, données en direct normalisées, freeze frame, moniteurs, VIN). Les calculateurs ABS, airbag, BVA, habitacle et les fonctions de codage, programmation ou calibration ne sont PAS accessibles et ne sont pas implémentés.",
                    "With an ELM327 adapter: generic OBD2 only (engine/emission codes, standard live data, freeze frame, monitors, VIN). ABS, airbag, automatic gearbox and body ECUs and coding, programming or calibration functions are NOT accessible and not implemented.",
                    "مع محول ELM327: فقط OBD2 العام (رموز المحرك والانبعاثات، البيانات الحية القياسية، الإطار المجمد، المراقبات، VIN). حواسيب ABS والوسائد وعلبة السرعات الآلية ووظائف البرمجة والترميز والمعايرة غير متاحة وغير منفذة."),
                    style = MaterialTheme.typography.bodySmall)
            }
            error?.let { Banner(it, BannerKind.DANGER) }
            Button(modifier = Modifier.fillMaxWidth(), onClick = {
                val y = year.toIntOrNull()
                if (y != null && (y < 1980 || y > java.util.Calendar.getInstance().get(java.util.Calendar.YEAR) + 1)) { error = "Année invalide / Invalid year"; return@Button }
                val profile = VehicleProfile(
                    make = make.trim(), model = model.trim(), year = y, fuel = fuel, aspiration = aspiration, injection = injection,
                    engineCode = engineCode.trim(), displacementCc = cc.toIntOrNull(), powerKw = kw.toIntOrNull(),
                    vin = VinDecoder.normalize(vin), mileageKm = km.toIntOrNull(),
                )
                val name = label.trim().ifBlank { "${profile.make} ${profile.model}".trim().ifBlank { "Véhicule" } }
                scope.launch {
                    val entity = profile.toEntity(id = existing?.id ?: 0, label = name, createdAt = existing?.createdAt ?: System.currentTimeMillis())
                    val newId = container.db.vehicles().upsert(entity).let { if (it > 0) it else entity.id }
                    if (id == 0L) container.settings.setActiveVehicle(newId)
                    back()
                }
            }) { Text(tr("Enregistrer", "Save", "حفظ")) }
            if (id == 0L) Text(tr("Le véhicule enregistré devient le véhicule actif.", "The saved vehicle becomes the active vehicle.", "تصبح المركبة المحفوظة هي المركبة النشطة."),
                style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(bottom = 8.dp))
        }
    }
    if (confirmDelete) ConfirmDialog(
        title = tr("Supprimer ce véhicule ?", "Delete this vehicle?", "حذف هذه المركبة؟"),
        text = tr("Le véhicule et son historique de réparations seront supprimés. Les sessions de diagnostic sont conservées sans véhicule.",
            "The vehicle and its repair history will be deleted. Diagnostic sessions are kept without a vehicle.",
            "سيتم حذف المركبة وسجل إصلاحاتها. تبقى جلسات التشخيص دون مركبة."),
        confirm = tr("Supprimer", "Delete", "حذف"), danger = true,
        onConfirm = {
            confirmDelete = false
            scope.launch {
                existing?.let { container.db.vehicles().delete(it) }
                if (container.settings.settings.first().activeVehicleId == existing?.id) container.settings.setActiveVehicle(null)
                back()
            }
        },
        onDismiss = { confirmDelete = false },
    )
}
