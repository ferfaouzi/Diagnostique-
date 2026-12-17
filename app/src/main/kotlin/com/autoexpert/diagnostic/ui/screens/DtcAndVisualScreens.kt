package com.autoexpert.diagnostic.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.autoexpert.ai.Classification
import com.autoexpert.ai.LocalModels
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
import com.autoexpert.dtc.DtcCode
import com.autoexpert.dtc.DtcScope
import com.autoexpert.dtc.DtcSystem
import com.autoexpert.dtc.PowertrainSubsystem
import com.autoexpert.engine.SafetyLevel
import com.autoexpert.engine.Txt
import kotlinx.coroutines.launch
import java.io.File

private fun systemLabel(s: DtcSystem) = when (s) {
    DtcSystem.POWERTRAIN -> Txt("Groupe motopropulseur (P)", "Powertrain (P)", "مجموعة الدفع (P)")
    DtcSystem.CHASSIS -> Txt("Châssis (C)", "Chassis (C)", "الهيكل (C)")
    DtcSystem.BODY -> Txt("Carrosserie / habitacle (B)", "Body (B)", "الهيكل الداخلي (B)")
    DtcSystem.NETWORK -> Txt("Réseau / communication (U)", "Network (U)", "الشبكة (U)")
}

private fun subsystemLabel(s: PowertrainSubsystem) = when (s) {
    PowertrainSubsystem.FUEL_AIR_AUX_EMISSION -> Txt("Mesure air/carburant et antipollution auxiliaire", "Fuel/air metering and auxiliary emission", "قياس الهواء/الوقود")
    PowertrainSubsystem.FUEL_AIR_METERING -> Txt("Mesure air/carburant", "Fuel and air metering", "قياس الهواء والوقود")
    PowertrainSubsystem.IGNITION_MISFIRE -> Txt("Allumage / ratés", "Ignition / misfire", "الإشعال / الاحتراق غير المكتمل")
    PowertrainSubsystem.AUX_EMISSION -> Txt("Antipollution auxiliaire", "Auxiliary emission controls", "التحكم الإضافي بالانبعاثات")
    PowertrainSubsystem.SPEED_IDLE_CONTROL -> Txt("Vitesse et régulation du ralenti", "Vehicle speed and idle control", "السرعة والدوران البطيء")
    PowertrainSubsystem.COMPUTER_OUTPUT -> Txt("Calculateur et circuits de sortie", "Computer and output circuits", "الحاسوب ودوائر الخرج")
    PowertrainSubsystem.TRANSMISSION -> Txt("Transmission", "Transmission", "النقل")
    PowertrainSubsystem.HYBRID_PROPULSION -> Txt("Propulsion hybride", "Hybrid propulsion", "الدفع الهجين")
}

@Composable
fun DtcSearchScreen(container: AppContainer, settings: AppSettings, code: String, go: (String) -> Unit, back: () -> Unit) {
    val kb by container.knowledge.knowledgeBase.collectAsState()
    var query by rememberSaveable { mutableStateOf(code) }
    val l = lang()
    val parsed = DtcCode.parseOrNull(query)
    AppScaffold(tr("Recherche DTC", "DTC lookup", "بحث عن رمز"), back) { pad ->
        ScreenColumn(pad) {
            OutlinedTextField(query, { query = it }, label = { Text(tr("Code (P0301) ou mot-clé (lambda)", "Code (P0301) or keyword", "رمز أو كلمة")) }, singleLine = true,
                modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters))
            OutlinedButton(onClick = { go(Routes.VISUAL) }) { Text(tr("Lire un code sur une photo", "Read a code from a photo", "قراءة رمز من صورة")) }
            if (parsed != null) {
                val def = kb.dtcs[parsed.code]
                SectionCard(parsed.code) {
                    KeyValue(tr("Système", "System", "النظام"), systemLabel(parsed.system).t())
                    KeyValue(tr("Type", "Type", "النوع"), when (parsed.scope) {
                        DtcScope.GENERIC -> tr("Générique SAE/ISO", "Generic SAE/ISO", "عام SAE/ISO")
                        DtcScope.MANUFACTURER -> tr("Spécifique constructeur", "Manufacturer-specific", "خاص بالصانع")
                        DtcScope.UNKNOWN -> "?"
                    })
                    parsed.powertrainSubsystem?.let { KeyValue(tr("Sous-système", "Subsystem", "النظام الفرعي"), subsystemLabel(it).t()) }
                    if (def != null) {
                        Text(def.description.t(), style = MaterialTheme.typography.titleSmall)
                        if (def.safety != SafetyLevel.NONE) Banner(L.safety(def.safety).t(), BannerKind.DANGER)
                    } else Banner(
                        if (parsed.scope == DtcScope.MANUFACTURER) tr("Code constructeur : sa signification dépend de la marque. Elle n'est pas inventée ici – consultez la documentation constructeur.",
                            "Manufacturer code: meaning depends on the make. It is not invented here – check manufacturer documentation.",
                            "رمز خاص بالصانع: معناه يختلف حسب العلامة. راجع وثائق الصانع.")
                        else tr("Code absent de la base actuelle.", "Code not in the current base.", "الرمز غير موجود في القاعدة."), BannerKind.WARNING)
                    val faults = kb.faultsForDtc(parsed.code)
                    if (faults.isNotEmpty()) {
                        Text(tr("Causes possibles (à départager par les tests)", "Possible causes (to be separated by tests)", "أسباب محتملة"), fontWeight = FontWeight.SemiBold)
                        faults.sortedByDescending { it.frequency.prior }.forEach { f ->
                            TextButton(onClick = { go(Routes.fault(f.id)) }) { Text("• " + f.name.t()) }
                        }
                    }
                    val wiringLib by container.wiring.library.collectAsState()
                    val wiringComponents = wiringLib.components.values.filter { parsed.code in it.relatedDtcs }
                    if (wiringComponents.isNotEmpty()) {
                        Text(tr("Composants à contrôler (câblage, brochage type, mesures)", "Components to check (wiring, typical pinout, measurements)", "مكونات للفحص"), fontWeight = FontWeight.SemiBold)
                        wiringComponents.forEach { c ->
                            Row(Modifier.fillMaxWidth().clickable { go(Routes.wiringComponent(c.id)) }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                com.autoexpert.diagnostic.ui.components.IllustrationThumb(c.id, 44.dp)
                                Spacer(Modifier.width(8.dp))
                                Text(c.name.get(l), color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                    Button(onClick = {
                        val ctl = container.diagnosis
                        val st = ctl.state.value
                        if (st.case.symptoms.isEmpty() && st.case.dtcs.isEmpty()) ctl.start(st.case.vehicle, st.vehicleId, st.vehicleLabel.ifBlank { Txt("Sans véhicule", "No vehicle", "بدون مركبة").get(l) }, "MANUAL")
                        ctl.addDtc(parsed.code)
                        go(Routes.WORKSPACE)
                    }) { Text(tr("Diagnostiquer avec ce code", "Diagnose with this code", "تشخيص بهذا الرمز")) }
                }
            } else if (query.length >= 3) {
                val hits = kb.dtcs.values.filter { it.code.contains(query, true) || it.description.get(l).contains(query, true) || it.description.fr.contains(query, true) }.take(80)
                if (hits.isEmpty()) EmptyState(tr("Aucun résultat.", "No result.", "لا نتائج."))
                hits.forEach { d ->
                    SectionCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(d.code, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.25f))
                            Text(d.description.t(), Modifier.weight(0.75f), style = MaterialTheme.typography.bodySmall)
                        }
                        TextButton(onClick = { query = d.code }) { Text(tr("Ouvrir", "Open", "فتح")) }
                    }
                }
            } else Text(tr("Base : ", "Base: ", "القاعدة: ") + kb.dtcs.size + tr(" codes génériques décrits.", " generic codes described.", " رمز عام موصوف."), style = MaterialTheme.typography.bodySmall)
        }
    }
}

/** Generic meaning of common dashboard warning lights (ISO 2575 colour logic). */
private data class WarningLight(val name: Txt, val meaning: Txt, val color: Color, val severity: SafetyLevel)

private val WARNING_LIGHTS = listOf(
    WarningLight(Txt("Pression d'huile (burette rouge)", "Oil pressure (red oil can)", "ضغط الزيت (أحمر)"), Txt("Arrêter le moteur immédiatement et vérifier le niveau / la pression d'huile.", "Stop the engine immediately and check oil level / pressure.", "أوقف المحرك فورا وتحقق من الزيت."), Palette.Danger, SafetyLevel.DO_NOT_DRIVE),
    WarningLight(Txt("Température moteur (rouge)", "Engine temperature (red)", "حرارة المحرك (أحمر)"), Txt("Surchauffe : s'arrêter, ne pas ouvrir le vase chaud.", "Overheating: stop, do not open the hot reservoir.", "ارتفاع الحرارة: توقف ولا تفتح الخزان ساخنا."), Palette.Danger, SafetyLevel.DO_NOT_DRIVE),
    WarningLight(Txt("Freinage (rouge, « ! » ou BRAKE)", "Brake (red, '!' or BRAKE)", "الفرامل (أحمر)"), Txt("Niveau de liquide ou défaut du circuit de freinage : ne pas rouler avant contrôle.", "Fluid level or brake circuit fault: do not drive before checking.", "خلل في الفرامل: لا تقد قبل الفحص."), Palette.Danger, SafetyLevel.DO_NOT_DRIVE),
    WarningLight(Txt("Charge batterie (rouge)", "Battery charge (red)", "شحن البطارية (أحمر)"), Txt("Alternateur ne charge pas ou courroie cassée.", "Alternator not charging or broken belt.", "المولد لا يشحن أو السير مقطوع."), Palette.Danger, SafetyLevel.CAUTION),
    WarningLight(Txt("Airbag (rouge)", "Airbag (red)", "الوسادة الهوائية (أحمر)"), Txt("Défaut du système de retenue : diagnostic avec outil constructeur, pas de mesure sur les connecteurs d'airbag.", "Restraint system fault: diagnose with manufacturer tool, no measurement on airbag connectors.", "خلل في نظام الوسائد: يتطلب أداة الصانع."), Palette.Danger, SafetyLevel.AIRBAG),
    WarningLight(Txt("Moteur / MIL (orange)", "Check engine / MIL (amber)", "المحرك (برتقالي)"), Txt("Défaut moteur ou antipollution : lire les codes OBD2. Clignotant = ratés graves, réduire la charge.", "Engine or emission fault: read OBD2 codes. Flashing = severe misfire, reduce load.", "خلل في المحرك: اقرأ رموز OBD2. وميض = احتراق غير مكتمل خطير."), Palette.Warn, SafetyLevel.CAUTION),
    WarningLight(Txt("Préchauffage (orange, spirale)", "Glow plug (amber, coil)", "التسخين المسبق (برتقالي)"), Txt("Allumé fixe : attendre l'extinction. Clignotant en roulant : défaut moteur diesel.", "Steady: wait until off. Flashing while driving: diesel engine fault.", "ثابت: انتظر. وامض أثناء السير: خلل ديزل."), Palette.Warn, SafetyLevel.CAUTION),
    WarningLight(Txt("FAP / filtre à particules (orange)", "DPF (amber)", "فلتر الجسيمات (برتقالي)"), Txt("Filtre chargé : régénération nécessaire selon la procédure constructeur. Ne jamais supprimer le FAP.", "Filter loaded: regeneration needed per manufacturer procedure. Never remove the DPF.", "الفلتر ممتلئ: يلزم التجديد وفق الصانع. لا تزل الفلتر."), Palette.Warn, SafetyLevel.CAUTION),
    WarningLight(Txt("ABS (orange)", "ABS (amber)", "ABS (برتقالي)"), Txt("ABS désactivé, freinage de base conservé. Lecture du calculateur ABS hors OBD2 générique.", "ABS disabled, base braking kept. ABS ECU not readable with generic OBD2.", "ABS معطل، الفرملة الأساسية متاحة."), Palette.Warn, SafetyLevel.CAUTION),
    WarningLight(Txt("ESP / contrôle de stabilité (orange)", "ESP / stability (amber)", "التحكم بالثبات (برتقالي)"), Txt("Clignotant = régulation en cours. Fixe = système en défaut ou désactivé.", "Flashing = active. Steady = fault or disabled.", "وامض = يعمل. ثابت = خلل."), Palette.Warn, SafetyLevel.CAUTION),
    WarningLight(Txt("Pression des pneus (orange)", "Tyre pressure (amber)", "ضغط الإطارات (برتقالي)"), Txt("Contrôler les pressions à froid.", "Check pressures when cold.", "افحص الضغط والإطارات باردة."), Palette.Warn, SafetyLevel.CAUTION),
    WarningLight(Txt("Système hybride / HT (rouge ou orange)", "Hybrid / HV system (red or amber)", "النظام الهجين (أحمر/برتقالي)"), Txt("Défaut haute tension : intervention uniquement par personnel habilité.", "High-voltage fault: certified personnel only.", "خلل جهد عالٍ: للفنيين المؤهلين فقط."), Palette.Danger, SafetyLevel.HIGH_VOLTAGE),
)

@Composable
fun VisualScreen(container: AppContainer, settings: AppSettings, go: (String) -> Unit, back: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val l = lang()
    var busy by remember { mutableStateOf(false) }
    var codes by remember { mutableStateOf<List<DtcCode>?>(null) }
    var rawText by remember { mutableStateOf("") }
    var classes by remember { mutableStateOf<List<Classification>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val visionModel = remember { container.models.installed(LocalModels.Kind.VISION) }

    fun analyse(uri: Uri) {
        busy = true; error = null; codes = null; classes = null
        scope.launch {
            runCatching { container.vision.readCodes(uri) }.onSuccess { (c, t) -> codes = c; rawText = t }.onFailure { error = it.message }
            if (visionModel != null) runCatching { container.vision.classify(visionModel, uri) }.onSuccess { classes = it }.onFailure { error = (error ?: "") + "\n" + it.message }
            busy = false
        }
    }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri -> uri?.let(::analyse) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bmp: Bitmap? ->
        if (bmp != null) {
            val f = File(context.cacheDir, "capture.jpg")
            f.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 95, it) }
            analyse(Uri.fromFile(f))
        }
    }

    AppScaffold(tr("Diagnostic visuel", "Visual diagnosis", "تشخيص بالصورة"), back) { pad ->
        ScreenColumn(pad) {
            Banner(tr("Lecture de texte hors ligne (ML Kit) pour repérer les codes défaut sur une photo d'écran ou de ticket. La reconnaissance des voyants nécessite un modèle de classification importé ; sinon utilisez le catalogue manuel ci-dessous.",
                "Offline text recognition (ML Kit) finds fault codes on a photo of a screen or printout. Warning light recognition requires an imported classification model; otherwise use the manual catalogue below.",
                "التعرف على النص دون اتصال لاكتشاف الرموز في صورة. التعرف على الأضواء يتطلب نموذجا مستوردا؛ وإلا استخدم الدليل اليدوي."))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { camera.launch(null) }, enabled = !busy) { Text(tr("Prendre une photo", "Take a photo", "التقاط صورة")) }
                OutlinedButton(onClick = { pick.launch("image/*") }, enabled = !busy) { Text(tr("Choisir une image", "Pick an image", "اختيار صورة")) }
            }
            if (busy) CircularProgressIndicator()
            error?.let { Banner(it.trim(), BannerKind.DANGER) }
            codes?.let { list ->
                SectionCard(tr("Codes détectés", "Detected codes", "الرموز المكتشفة")) {
                    if (list.isEmpty()) Text(tr("Aucun code au format P/C/B/U0000 détecté. Vérifiez la netteté ou saisissez le code.", "No P/C/B/U0000 code detected. Check focus or type the code.", "لم يكتشف أي رمز."))
                    list.forEach { c ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(c.code, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            TextButton(onClick = { go(Routes.dtc(c.code)) }) { Text(tr("Détail", "Detail", "تفاصيل")) }
                        }
                    }
                    if (list.isNotEmpty()) Button(onClick = {
                        val ctl = container.diagnosis
                        val st = ctl.state.value
                        if (st.case.symptoms.isEmpty() && st.case.dtcs.isEmpty()) ctl.start(st.case.vehicle, st.vehicleId, st.vehicleLabel.ifBlank { Txt("Sans véhicule", "No vehicle", "بدون مركبة").get(l) }, "MANUAL")
                        list.forEach { ctl.addDtc(it.code) }
                        go(Routes.WORKSPACE)
                    }) { Text(tr("Vérifier puis envoyer au diagnostic", "Check then send to diagnosis", "تحقق ثم أرسل إلى التشخيص")) }
                    Text(tr("Contrôlez chaque code : la lecture optique peut confondre 0/O, 1/I, 8/B.", "Check each code: OCR may confuse 0/O, 1/I, 8/B.", "تحقق من كل رمز: قد يخلط التعرف بين 0/O و1/I."), style = MaterialTheme.typography.bodySmall, color = Palette.Warn)
                    if (rawText.isNotBlank()) Text(rawText.take(400), style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
                }
            }
            classes?.let { list ->
                SectionCard(tr("Classification (modèle importé : ", "Classification (imported model: ", "التصنيف (النموذج: ") + (visionModel?.name ?: "") + ")") {
                    if (list.isEmpty()) Text(tr("Aucun résultat.", "No result.", "لا نتائج."))
                    list.forEach { KeyValue(it.label, L.pct(it.score.toDouble())) }
                    Text(tr("Indication à confirmer visuellement ; ce n'est pas un diagnostic.", "Indication to be confirmed visually; not a diagnosis.", "مؤشر يجب تأكيده؛ ليس تشخيصا."), style = MaterialTheme.typography.bodySmall, color = Palette.Warn)
                }
            }
            SectionCard(tr("Catalogue des voyants (signification générique)", "Warning light catalogue (generic meaning)", "دليل أضواء التحذير")) {
                Text(tr("Rouge = arrêt / danger ; orange = défaut à contrôler rapidement ; vert/bleu = information.", "Red = stop / danger; amber = fault to check soon; green/blue = information.", "أحمر = توقف؛ برتقالي = خلل؛ أخضر/أزرق = معلومة."), style = MaterialTheme.typography.bodySmall)
                WARNING_LIGHTS.forEach { w ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Pill("●", w.color)
                        Text("  " + w.name.t(), fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    }
                    Text(w.meaning.t(), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
