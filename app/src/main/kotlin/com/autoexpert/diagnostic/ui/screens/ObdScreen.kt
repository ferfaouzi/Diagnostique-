package com.autoexpert.diagnostic.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.autoexpert.diagnostic.AppContainer
import com.autoexpert.diagnostic.core.AppSettings
import com.autoexpert.diagnostic.obd.ObdManager
import com.autoexpert.diagnostic.ui.L
import com.autoexpert.diagnostic.ui.Routes
import com.autoexpert.diagnostic.ui.components.AppScaffold
import com.autoexpert.diagnostic.ui.components.Banner
import com.autoexpert.diagnostic.ui.components.BannerKind
import com.autoexpert.diagnostic.ui.components.ConfirmDialog
import com.autoexpert.diagnostic.ui.components.EmptyState
import com.autoexpert.diagnostic.ui.components.KeyValue
import com.autoexpert.diagnostic.ui.components.LineChart
import com.autoexpert.diagnostic.ui.components.Pill
import com.autoexpert.diagnostic.ui.components.ScreenColumn
import com.autoexpert.diagnostic.ui.components.SectionCard
import com.autoexpert.diagnostic.ui.lang
import com.autoexpert.diagnostic.ui.t
import com.autoexpert.diagnostic.ui.theme.Palette
import com.autoexpert.diagnostic.ui.tr
import com.autoexpert.dtc.DtcStatus
import com.autoexpert.engine.Txt
import com.autoexpert.obd.pid.Channel
import com.autoexpert.obd.pid.PidRegistry
import com.autoexpert.obd.service.ecuLabel
import kotlinx.coroutines.launch

private fun channelName(c: Channel, lang: String) = Txt(c.nameFr, c.nameEn, c.nameAr).get(lang)

private fun statusLabel(s: DtcStatus) = when (s) {
    DtcStatus.STORED -> Txt("Mémorisé (confirmé)", "Stored (confirmed)", "مخزن (مؤكد)")
    DtcStatus.PENDING -> Txt("En attente", "Pending", "معلق")
    DtcStatus.PERMANENT -> Txt("Permanent", "Permanent", "دائم")
}

private fun btPermissions(): Array<String> =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN)
    else arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)

@Composable
fun ObdScreen(container: AppContainer, settings: AppSettings, go: (String) -> Unit, back: () -> Unit) {
    val s by container.obd.state.collectAsState()
    var tab by remember { mutableIntStateOf(0) }
    val snackbar = remember { SnackbarHostState() }
    val tabs = listOf(
        tr("Connexion", "Connection", "الاتصال"), tr("Codes", "Codes", "الرموز"), tr("En direct", "Live", "مباشر"),
        tr("Freeze frame", "Freeze frame", "الإطار المجمد"), tr("Moniteurs", "Monitors", "المراقبات"), tr("Infos", "Info", "معلومات"),
        tr("Sessions", "Sessions", "الجلسات"), tr("Journal", "Log", "السجل"),
    )
    AppScaffold(tr("Scanner OBD2", "OBD2 scanner", "ماسح OBD2"), back, snackbar) { pad ->
        Column(Modifier.padding(pad)) {
            ScrollableTabRow(selectedTabIndex = tab, edgePadding = 8.dp) {
                tabs.forEachIndexed { i, t -> Tab(selected = tab == i, onClick = { tab = i }, text = { Text(t) }) }
            }
            s.busy?.let { Column { LinearProgressIndicator(Modifier.fillMaxWidth()); Text(it, Modifier.padding(horizontal = 14.dp), style = MaterialTheme.typography.bodySmall) } }
            val inner = androidx.compose.foundation.layout.PaddingValues(0.dp)
            val connected = s.status == ObdManager.Status.CONNECTED
            if (tab != 0 && tab != 6 && tab != 7 && !connected) {
                ScreenColumn(inner) { Banner(tr("Connectez d'abord un adaptateur (onglet Connexion).", "Connect an adapter first (Connection tab).", "قم بتوصيل محول أولا."), BannerKind.WARNING) }
                return@Column
            }
            when (tab) {
                0 -> ConnectionTab(container, settings, s)
                1 -> CodesTab(container, s, go, snackbar)
                2 -> LiveTab(container, settings, s, go, snackbar)
                3 -> FreezeTab(container, s)
                4 -> MonitorsTab(container, s)
                5 -> InfoTab(container, s)
                6 -> SessionsTab(container, settings, go)
                7 -> LogTab(s)
            }
        }
    }
}

@SuppressLint("MissingPermission")
@Composable
private fun ConnectionTab(container: AppContainer, settings: AppSettings, s: ObdManager.State) {
    val context = LocalContext.current
    val obd = container.obd
    val scope = rememberCoroutineScope()
    var granted by remember { mutableStateOf(btPermissions().all { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }) }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r -> granted = r.values.all { it } }
    var bonded by remember { mutableStateOf<List<BluetoothDevice>>(emptyList()) }
    val bleFound = remember { mutableStateListOf<BluetoothDevice>() }
    var stopScan by remember { mutableStateOf<(() -> Unit)?>(null) }
    var host by remember { mutableStateOf(settings.wifiHost) }
    var port by remember { mutableStateOf(settings.wifiPort.toString()) }
    DisposableEffect(Unit) { onDispose { stopScan?.invoke() } }
    fun name(d: BluetoothDevice) = runCatching { d.name }.getOrNull() ?: d.address

    ScreenColumn(androidx.compose.foundation.layout.PaddingValues(0.dp)) {
        SectionCard(tr("État", "Status", "الحالة")) {
            val (txt, color) = when (s.status) {
                ObdManager.Status.DISCONNECTED -> tr("Déconnecté", "Disconnected", "غير متصل") to Palette.Warn
                ObdManager.Status.CONNECTING -> tr("Connexion…", "Connecting…", "جارٍ الاتصال…") to Palette.BlueLight
                ObdManager.Status.CONNECTED -> tr("Connecté", "Connected", "متصل") to Palette.Ok
                ObdManager.Status.ERROR -> tr("Erreur", "Error", "خطأ") to Palette.Danger
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill(txt, color)
                if (s.simulated) Pill(tr("SIMULATION – données fictives", "SIMULATION – fake data", "محاكاة – بيانات وهمية"), Palette.Warn)
            }
            if (s.transport.isNotBlank()) KeyValue(tr("Liaison", "Link", "الوصلة"), s.transport)
            s.adapter?.let { a ->
                KeyValue(tr("Adaptateur", "Adapter", "المحول"), listOfNotNull(a.elmVersion, a.description).joinToString(" – ").ifBlank { "?" })
                KeyValue(tr("Protocole détecté", "Detected protocol", "البروتوكول"), a.protocol.label)
            }
            s.adapterVoltage?.let { KeyValue(tr("Tension prise OBD", "OBD socket voltage", "جهد المقبس"), "%.1f V".format(it)) }
            if (s.supported.isNotEmpty()) KeyValue(tr("Calculateurs OBD répondant", "Responding OBD ECUs", "الحواسيب المستجيبة"), s.supported.keys.joinToString { ecuLabel(it) })
            s.error?.let { Banner(it, BannerKind.DANGER) }
            if (s.status == ObdManager.Status.CONNECTED || s.status == ObdManager.Status.CONNECTING) OutlinedButton(onClick = { obd.disconnect() }) { Text(tr("Déconnecter", "Disconnect", "قطع الاتصال")) }
        }
        Banner(tr(
            "Un ELM327 n'accède qu'à l'OBD2 générique (moteur/émissions). ABS, airbag, BVA, habitacle, codage et programmation ne sont pas accessibles. Les clones ELM327 bon marché peuvent être instables.",
            "An ELM327 only reaches generic OBD2 (engine/emissions). ABS, airbag, automatic gearbox, body, coding and programming are not accessible. Cheap ELM327 clones may be unstable.",
            "محول ELM327 يصل فقط إلى OBD2 العام (المحرك والانبعاثات). ABS والوسائد والعلبة الآلية والبرمجة غير متاحة. النسخ الرخيصة قد تكون غير مستقرة."), BannerKind.INFO)

        SectionCard(tr("Bluetooth classique (ELM327 v1.5/v2.1)", "Classic Bluetooth (ELM327)", "بلوتوث كلاسيكي")) {
            if (!obd.bluetoothAvailable()) Text(tr("Bluetooth absent sur cet appareil.", "No Bluetooth on this device.", "لا يوجد بلوتوث."))
            else if (!granted) Button(onClick = { permLauncher.launch(btPermissions()) }) { Text(tr("Autoriser le Bluetooth", "Allow Bluetooth", "السماح بالبلوتوث")) }
            else if (!obd.bluetoothEnabled()) Text(tr("Activez le Bluetooth dans les réglages Android.", "Turn Bluetooth on in Android settings.", "فعّل البلوتوث من إعدادات أندرويد."))
            else {
                Text(tr("Appairez d'abord l'adaptateur dans les réglages Android (code souvent 1234 ou 0000).", "Pair the adapter first in Android settings (PIN often 1234 or 0000).", "قم بإقران المحول أولا (الرمز غالبا 1234 أو 0000)."), style = MaterialTheme.typography.bodySmall)
                OutlinedButton(onClick = { bonded = obd.bondedDevices() }) { Text(tr("Lister les appareils appairés", "List paired devices", "عرض الأجهزة المقترنة")) }
                bonded.forEach { d ->
                    Text(name(d) + "  (" + d.address + ")", Modifier.fillMaxWidth().clickable { obd.connectBluetooth(d) }.padding(vertical = 10.dp), color = MaterialTheme.colorScheme.primary)
                }
            }
        }
        SectionCard(tr("Bluetooth basse énergie (BLE)", "Bluetooth Low Energy (BLE)", "بلوتوث منخفض الطاقة")) {
            if (granted && obd.bluetoothEnabled()) {
                OutlinedButton(onClick = {
                    bleFound.clear()
                    stopScan?.invoke()
                    stopScan = obd.scanBle { list -> bleFound.clear(); bleFound.addAll(list) }
                }) { Text(tr("Rechercher (12 s)", "Scan (12 s)", "بحث (12 ث)")) }
                bleFound.forEach { d ->
                    Text(name(d) + "  (" + d.address + ")", Modifier.fillMaxWidth().clickable { stopScan?.invoke(); obd.connectBle(d) }.padding(vertical = 10.dp), color = MaterialTheme.colorScheme.primary)
                }
                Text(tr("Compatibilité BLE : adaptateurs exposant un service série générique (notify + write). Non testé sur tous les modèles.",
                    "BLE compatibility: adapters exposing a generic serial service (notify + write). Not tested on every model.",
                    "التوافق: محولات بخدمة تسلسلية عامة. لم يختبر على كل الطرازات."), style = MaterialTheme.typography.bodySmall)
            } else Text(tr("Bluetooth requis (voir ci-dessus).", "Bluetooth required (see above).", "البلوتوث مطلوب."), style = MaterialTheme.typography.bodySmall)
        }
        SectionCard(tr("Wi-Fi", "Wi-Fi", "واي فاي")) {
            Text(tr("Connectez le téléphone au réseau Wi-Fi de l'adaptateur (ex. WiFi_OBDII), puis :", "Join the adapter's Wi-Fi network (e.g. WiFi_OBDII), then:", "اتصل بشبكة المحول ثم:"), style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(host, { host = it.trim() }, label = { Text(tr("Adresse IP", "IP address", "عنوان IP")) }, singleLine = true, modifier = Modifier.weight(2f))
                OutlinedTextField(port, { port = it.filter(Char::isDigit).take(5) }, label = { Text("Port") }, singleLine = true, modifier = Modifier.weight(1f))
            }
            Button(onClick = {
                val p = port.toIntOrNull() ?: 35000
                scope.launch { container.settings.setWifi(host, p) }
                obd.connectWifi(host, p)
            }, enabled = host.isNotBlank()) { Text(tr("Se connecter", "Connect", "اتصال")) }
        }
        if (settings.simulatorEnabled) SectionCard(tr("Simulateur (démonstration / formation)", "Simulator (demo / training)", "المحاكي (تدريب)")) {
            Text(tr("Les données du simulateur sont FICTIVES et toujours signalées comme telles.", "Simulator data is FAKE and always labelled as such.", "بيانات المحاكي وهمية ودائما موسومة."), style = MaterialTheme.typography.bodySmall, color = Palette.Warn)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { obd.connectSimulator(false) }) { Text(tr("Essence", "Petrol", "بنزين")) }
                OutlinedButton(onClick = { obd.connectSimulator(true) }) { Text(tr("Diesel", "Diesel", "ديزل")) }
            }
        }
    }
}

@Composable
private fun CodesTab(container: AppContainer, s: ObdManager.State, go: (String) -> Unit, snackbar: SnackbarHostState) {
    val kb by container.knowledge.knowledgeBase.collectAsState()
    val scope = rememberCoroutineScope()
    var confirm by remember { mutableStateOf(false) }
    var confirm2 by remember { mutableStateOf(false) }
    val l = lang()
    ScreenColumn(androidx.compose.foundation.layout.PaddingValues(0.dp)) {
        Button(onClick = { container.obd.readDtcs() }, enabled = s.busy == null, modifier = Modifier.fillMaxWidth()) {
            Text(tr("Lire les codes (mémorisés, en attente, permanents)", "Read codes (stored, pending, permanent)", "قراءة الرموز"))
        }
        val dtcs = s.dtcs
        if (dtcs == null) EmptyState(tr("Codes non lus.", "Codes not read yet.", "لم تتم القراءة بعد."))
        else if (dtcs.isEmpty()) Banner(tr("Aucun code défaut OBD2 générique signalé par les calculateurs qui répondent.", "No generic OBD2 fault code reported by the responding ECUs.", "لا توجد رموز أعطال."), BannerKind.OK)
        else {
            dtcs.forEach { d ->
                val def = kb.dtcs[d.code.code]
                SectionCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(d.code.code, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, modifier = Modifier.weight(1f))
                        Pill(statusLabel(d.status).t(), if (d.status == DtcStatus.PENDING) Palette.Warn else Palette.Danger)
                    }
                    Text(def?.description?.t() ?: tr("Code non décrit dans la base (souvent spécifique constructeur).", "Code not described in the base (often manufacturer-specific).", "رمز غير موصوف (غالبا خاص بالصانع)."),
                        style = MaterialTheme.typography.bodyMedium)
                    Text(ecuLabel(d.ecu), style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = { go(Routes.dtc(d.code.code)) }) { Text(tr("Causes et tests", "Causes and tests", "الأسباب والاختبارات")) }
                }
            }
            Button(modifier = Modifier.fillMaxWidth(), onClick = {
                val ctl = container.diagnosis
                val st = ctl.state.value
                if (st.case.symptoms.isEmpty() && st.case.dtcs.isEmpty()) {
                    val label = if (s.simulated) "SIMULATION" else s.vehicleInfo?.vin ?: Txt("Véhicule OBD", "OBD vehicle", "مركبة OBD").get(l)
                    ctl.start(st.case.vehicle, st.vehicleId, label, "OBD")
                }
                dtcs.map { it.code.code }.distinct().forEach { ctl.addDtc(it) }
                go(Routes.WORKSPACE)
            }) { Text(tr("Envoyer les codes au diagnostic", "Send codes to diagnosis", "إرسال الرموز إلى التشخيص")) }
            OutlinedButton(onClick = { confirm = true }, enabled = s.busy == null, modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Palette.Danger)) { Text(tr("Effacer les codes…", "Clear codes…", "مسح الرموز…")) }
            Text(tr("Les codes permanents ne s'effacent pas : ils disparaissent seuls après réparation et cycles de conduite.",
                "Permanent codes cannot be cleared: they disappear by themselves after repair and drive cycles.",
                "الرموز الدائمة لا تمسح: تختفي بعد الإصلاح ودورات القيادة."), style = MaterialTheme.typography.bodySmall)
        }
    }
    if (confirm) ConfirmDialog(
        title = tr("Effacer les codes défaut ?", "Clear fault codes?", "مسح رموز الأعطال؟"),
        text = tr("Cette action efface aussi le freeze frame et remet à zéro les moniteurs de préparation (contrôle technique impossible tant qu'ils ne sont pas prêts). Notez les codes avant. Moteur arrêté, contact mis.",
            "This also erases freeze frame data and resets readiness monitors (emission test impossible until they are ready). Write the codes down first. Engine off, ignition on.",
            "يمسح هذا أيضا الإطار المجمد ويعيد ضبط المراقبات. دوّن الرموز أولا. المحرك متوقف والمفتاح مفتوح."),
        confirm = tr("Continuer", "Continue", "متابعة"), danger = true,
        onConfirm = { confirm2 = true }, onDismiss = { confirm = false },
    )
    if (confirm2) ConfirmDialog(
        title = tr("Confirmer l'effacement", "Confirm clearing", "تأكيد المسح"),
        text = tr("Dernière confirmation : envoyer la commande d'effacement (mode 04) au véhicule ?", "Final confirmation: send the clear command (mode 04) to the vehicle?", "تأكيد نهائي: إرسال أمر المسح (الوضع 04)؟"),
        confirm = tr("Effacer", "Clear", "مسح"), danger = true,
        onConfirm = {
            container.obd.clearDtcsConfirmed { ok ->
                scope.launch { snackbar.showSnackbar(if (ok) "OK – codes effacés / cleared" else "Le véhicule a refusé l'effacement / Refused") }
            }
        },
        onDismiss = { confirm2 = false },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LiveTab(container: AppContainer, settings: AppSettings, s: ObdManager.State, go: (String) -> Unit, snackbar: SnackbarHostState) {
    val l = lang()
    val scope = rememberCoroutineScope()
    var choose by remember { mutableStateOf(false) }
    var chart by remember { mutableStateOf<String?>(null) }
    val obd = container.obd
    ScreenColumn(androidx.compose.foundation.layout.PaddingValues(0.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!s.polling) Button(onClick = { obd.startPolling() }, enabled = s.busy == null) { Text(tr("Démarrer", "Start", "بدء")) }
            else OutlinedButton(onClick = { obd.stopPolling() }) { Text(tr("Arrêter", "Stop", "إيقاف")) }
            OutlinedButton(onClick = { choose = true }) { Text(tr("Paramètres (", "Parameters (", "المعلمات (") + s.selectedPids.size + ")") }
            if (!s.recording) OutlinedButton(onClick = { obd.startRecording() }, enabled = s.polling) { Text(tr("● Enregistrer", "● Record", "● تسجيل")) }
            else Button(onClick = {
                scope.launch {
                    val id = obd.stopRecording(settings.activeVehicleId)
                    snackbar.showSnackbar(if (id != null) Txt("Session enregistrée", "Session saved", "تم حفظ الجلسة").get(l) else Txt("Aucune donnée enregistrée", "No data recorded", "لا بيانات").get(l))
                }
            }, colors = ButtonDefaults.buttonColors(containerColor = Palette.Danger)) { Text(tr("■ Stop enregistrement", "■ Stop recording", "■ إيقاف التسجيل")) }
        }
        if (s.simulated) Banner(tr("Données SIMULÉES", "SIMULATED data", "بيانات محاكاة"), BannerKind.WARNING)
        s.error?.let { Banner(it, BannerKind.WARNING) }
        if (s.live.isEmpty()) EmptyState(tr("Aucune valeur reçue. Seuls les paramètres pris en charge par le véhicule sont affichés.", "No value received. Only parameters supported by the vehicle are shown.", "لم تستقبل أي قيمة."))
        s.live.keys.sorted().forEach { key ->
            val ch = PidRegistry.channel(key)
            val v = s.live.getValue(key)
            SectionCard {
                Row(Modifier.fillMaxWidth().clickable { chart = if (chart == key) null else key }, verticalAlignment = Alignment.CenterVertically) {
                    Text(ch?.let { channelName(it, l) } ?: key, Modifier.weight(1f))
                    Text(L.num(v) + " " + (ch?.unit ?: ""), fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                }
                if (chart == key) LineChart(s.history[key].orEmpty(), Modifier.fillMaxWidth().height(140.dp))
            }
        }
        if (s.live.isNotEmpty()) Button(modifier = Modifier.fillMaxWidth(), onClick = {
            val ctl = container.diagnosis
            val labels = s.live.keys.associateWith { k -> PidRegistry.channel(k)?.let { channelName(it, l) + " (" + it.unit + ")" } ?: k }
            if (ctl.state.value.case.symptoms.isEmpty() && ctl.state.value.case.dtcs.isEmpty()) {
                ctl.start(ctl.state.value.case.vehicle, ctl.state.value.vehicleId, if (s.simulated) "SIMULATION" else Txt("Véhicule OBD", "OBD vehicle", "مركبة OBD").get(l), "OBD")
            }
            ctl.setLiveData(s.live, labels)
            go(Routes.WORKSPACE)
        }) { Text(tr("Analyser ces valeurs dans le diagnostic", "Analyse these values in the diagnosis", "تحليل هذه القيم في التشخيص")) }
        Text(tr("Les règles d'analyse ne s'appliquent que si toutes les valeurs nécessaires ont été reçues et dans l'état moteur requis.",
            "Analysis rules only apply when every required value was received and in the required engine state.",
            "تطبق القواعد فقط عند توفر كل القيم المطلوبة."), style = MaterialTheme.typography.bodySmall)
    }
    if (choose) {
        val selected = remember { mutableStateListOf<Int>().apply { addAll(s.selectedPids) } }
        val supported = s.supported.values.flatten().toSet()
        AlertDialog(
            onDismissRequest = { choose = false },
            title = { Text(tr("Paramètres à lire", "Parameters to read", "المعلمات")) },
            text = {
                LazyColumn(Modifier.heightIn(max = 440.dp)) {
                    items(PidRegistry.all) { def ->
                        val isSup = supported.isEmpty() || def.pid in supported
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable(enabled = isSup) {
                            if (def.pid in selected) selected.remove(def.pid) else selected.add(def.pid)
                        }) {
                            Checkbox(def.pid in selected, null, enabled = isSup)
                            Text("%02X ".format(def.pid) + def.channels.joinToString { channelName(it, l) } + if (!isSup) " – " + Txt("non pris en charge", "not supported", "غير مدعوم").get(l) else "",
                                style = MaterialTheme.typography.bodySmall, color = if (isSup) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val restart = s.polling
                    obd.stopPolling(); obd.setSelectedPids(selected.toList()); choose = false
                    if (restart) obd.startPolling()
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { choose = false }) { Text(tr("Annuler", "Cancel", "إلغاء")) } },
        )
    }
}

@Composable
private fun FreezeTab(container: AppContainer, s: ObdManager.State) {
    val l = lang()
    ScreenColumn(androidx.compose.foundation.layout.PaddingValues(0.dp)) {
        Button(onClick = { container.obd.readFreezeFrame() }, enabled = s.busy == null, modifier = Modifier.fillMaxWidth()) { Text(tr("Lire le freeze frame", "Read freeze frame", "قراءة الإطار المجمد")) }
        val ff = s.freezeFrames
        if (ff == null) EmptyState(tr("Non lu.", "Not read.", "لم يقرأ."))
        else if (ff.isEmpty()) EmptyState(tr("Aucun freeze frame mémorisé.", "No freeze frame stored.", "لا يوجد إطار مجمد."))
        ff.orEmpty().forEach { f ->
            SectionCard(ecuLabel(f.ecu) + (f.triggerDtc?.let { " – $it" } ?: "")) {
                f.values.forEach { v -> KeyValue(channelName(v.channel, l), L.num(v.value) + " " + v.channel.unit) }
            }
        }
    }
}

@Composable
private fun MonitorsTab(container: AppContainer, s: ObdManager.State) {
    val l = lang()
    ScreenColumn(androidx.compose.foundation.layout.PaddingValues(0.dp)) {
        Button(onClick = { container.obd.readMonitors() }, enabled = s.busy == null, modifier = Modifier.fillMaxWidth()) { Text(tr("Lire l'état des moniteurs", "Read monitor status", "قراءة المراقبات")) }
        s.monitors.orEmpty().forEach { m ->
            SectionCard(ecuLabel(m.ecu)) {
                KeyValue(tr("Voyant moteur (MIL)", "Check engine light (MIL)", "ضوء المحرك"), if (m.milOn) tr("ALLUMÉ", "ON", "مضاء") else tr("éteint", "off", "مطفأ"))
                KeyValue(tr("Nombre de codes confirmés", "Confirmed code count", "عدد الرموز"), m.dtcCount.toString())
                KeyValue(tr("Type d'allumage", "Ignition type", "نوع الإشعال"), if (m.compressionIgnition) "Diesel" else tr("Commandé (essence)", "Spark (petrol)", "شرارة (بنزين)"))
                HorizontalDivider()
                m.monitors.filter { it.available }.forEach { mon ->
                    KeyValue(if (l == "fr" || l == "ar") mon.nameFr else mon.nameEn, if (mon.complete) tr("prêt ✓", "ready ✓", "جاهز ✓") else tr("non prêt", "not ready", "غير جاهز"))
                }
            }
        }
    }
}

@Composable
private fun InfoTab(container: AppContainer, s: ObdManager.State) {
    ScreenColumn(androidx.compose.foundation.layout.PaddingValues(0.dp)) {
        Button(onClick = { container.obd.readVehicleInfo() }, enabled = s.busy == null, modifier = Modifier.fillMaxWidth()) { Text(tr("Lire VIN et identifiants", "Read VIN and IDs", "قراءة VIN والمعرفات")) }
        s.vehicleInfo?.let { i ->
            SectionCard {
                KeyValue("VIN", i.vin ?: tr("non fourni par le véhicule", "not provided by the vehicle", "غير متوفر"))
                i.calibrationIds.forEach { KeyValue("CAL ID", it) }
                i.ecuNames.forEach { (ecu, n) -> KeyValue(ecuLabel(ecu), n) }
            }
        }
        if (s.supported.isNotEmpty()) SectionCard(tr("PID pris en charge", "Supported PIDs", "المعلمات المدعومة")) {
            s.supported.forEach { (ecu, pids) -> Text(ecuLabel(ecu) + " : " + pids.sorted().joinToString(" ") { "%02X".format(it) }, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace) }
        }
    }
}

@Composable
private fun SessionsTab(container: AppContainer, settings: AppSettings, go: (String) -> Unit) {
    val sessions by container.db.sessions().observeObd().collectAsState(initial = emptyList())
    val selected = remember { mutableStateListOf<Long>() }
    val scope = rememberCoroutineScope()
    var toDelete by remember { mutableStateOf<Long?>(null) }
    ScreenColumn(androidx.compose.foundation.layout.PaddingValues(0.dp)) {
        Text(tr("Sélectionnez deux sessions pour les comparer (avant/après réparation).", "Select two sessions to compare them (before/after repair).", "اختر جلستين للمقارنة."), style = MaterialTheme.typography.bodySmall)
        if (selected.size == 2) Button(onClick = { go(Routes.compare("obd", selected[0], selected[1])) }, modifier = Modifier.fillMaxWidth()) { Text(tr("Comparer", "Compare", "مقارنة")) }
        if (sessions.isEmpty()) EmptyState(tr("Aucune session enregistrée.", "No recorded session.", "لا توجد جلسات."))
        sessions.forEach { ses ->
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(ses.id in selected, { c -> if (c) { if (selected.size >= 2) selected.removeAt(0); selected.add(ses.id) } else selected.remove(ses.id) })
                    Column(Modifier.weight(1f)) {
                        Text(L.date(ses.startedAt), fontWeight = FontWeight.SemiBold)
                        Text(ses.adapter + " • " + ses.protocol, style = MaterialTheme.typography.bodySmall)
                    }
                    if (ses.simulated) Pill("SIM", Palette.Warn)
                    TextButton(onClick = { toDelete = ses.id }) { Text(tr("Suppr.", "Del.", "حذف")) }
                }
            }
        }
    }
    toDelete?.let { id ->
        ConfirmDialog(tr("Supprimer la session ?", "Delete session?", "حذف الجلسة؟"), tr("Les mesures enregistrées seront perdues.", "Recorded samples will be lost.", "ستفقد القياسات."),
            tr("Supprimer", "Delete", "حذف"), { scope.launch { container.db.sessions().deleteObd(id); selected.remove(id) } }, { toDelete = null }, danger = true)
    }
}

@Composable
private fun LogTab(s: ObdManager.State) {
    LazyColumn(Modifier.fillMaxWidth().padding(10.dp)) {
        items(s.log.reversed()) { line -> Text(line, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall) }
    }
}
