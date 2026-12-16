package com.autoexpert.diagnostic.ui.wiring

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.autoexpert.db.VehicleEntity
import com.autoexpert.db.toProfile
import com.autoexpert.diagnostic.AppContainer
import com.autoexpert.diagnostic.core.AppSettings
import com.autoexpert.diagnostic.ui.LocalLang
import com.autoexpert.diagnostic.ui.components.Banner
import com.autoexpert.diagnostic.ui.components.BannerKind
import com.autoexpert.diagnostic.ui.components.Pill
import com.autoexpert.diagnostic.ui.t
import com.autoexpert.diagnostic.ui.theme.Palette
import com.autoexpert.diagnostic.ui.tr
import com.autoexpert.engine.Txt
import com.autoexpert.engine.VehicleProfile
import com.autoexpert.wiring.Connector
import com.autoexpert.wiring.ConnectorPin
import com.autoexpert.wiring.DataStatus
import com.autoexpert.wiring.MeasurementAssistant
import com.autoexpert.wiring.PinRole
import com.autoexpert.wiring.Provenance
import com.autoexpert.wiring.VehicleScope
import com.autoexpert.wiring.WireColors
import com.autoexpert.wiring.WiringLibrary
import com.autoexpert.wiring.WiringReference

/** The 12 submenus of the "Schémas & câblage" tab. */
data class WiringMenu(val id: String, val name: Txt)

val WIRING_MENUS = listOf(
    WiringMenu("engine", Txt("Schémas moteur", "Engine diagrams", "مخططات المحرك")),
    WiringMenu("sensors", Txt("Capteurs", "Sensors", "الحساسات")),
    WiringMenu("injectors", Txt("Injecteurs", "Injectors", "البخاخات")),
    WiringMenu("maf", Txt("Débitmètre", "Mass air flow", "حساس تدفق الهواء")),
    WiringMenu("turbo_egr", Txt("Turbo et EGR", "Turbo and EGR", "التوربو وEGR")),
    WiringMenu("gearbox", Txt("Boîte de vitesses", "Gearbox", "علبة السرعات")),
    WiringMenu("ecu", Txt("Calculateur ECU", "ECU", "الحاسوب ECU")),
    WiringMenu("fuses", Txt("Fusibles et relais", "Fuses and relays", "الفيوزات والمرحلات")),
    WiringMenu("abs", Txt("ABS et ESP", "ABS and ESP", "ABS وESP")),
    WiringMenu("cabin", Txt("Électricité habitacle", "Cabin electrics", "كهرباء المقصورة")),
    WiringMenu("connectors", Txt("Connecteurs et PIN", "Connectors and pins", "الموصلات والأطراف")),
    WiringMenu("measures", Txt("Mesures électriques", "Electrical measurements", "القياسات الكهربائية")),
)

/** Neutral colour for wires whose colour is not documented (generic diagrams). */
val UNDOCUMENTED_WIRE = Color(0xFF9E9E9E)

fun wireColor(code: String?): Color? = WireColors.parse(code)?.let { Color(it.base.argb) }

/** Active vehicle of the app (null if none). */
@Composable
fun activeVehicle(container: AppContainer, settings: AppSettings): VehicleEntity? {
    val v by produceState<VehicleEntity?>(null, settings.activeVehicleId) {
        value = settings.activeVehicleId?.let { container.db.vehicles().get(it) }
    }
    return v
}

@Composable
fun activeProfile(container: AppContainer, settings: AppSettings): VehicleProfile? = activeVehicle(container, settings)?.toProfile()

@Composable
fun statusLabel(s: DataStatus): String = when (s) {
    DataStatus.CONFIRMED -> tr("Confirmé", "Confirmed", "مؤكد")
    DataStatus.GENERIC -> tr("Générique", "Generic", "عام")
    DataStatus.UNVERIFIED -> tr("Non vérifié", "Unverified", "غير موثق")
}

fun statusColor(s: DataStatus): Color = when (s) {
    DataStatus.CONFIRMED -> Palette.Ok
    DataStatus.GENERIC -> Palette.Blue
    DataStatus.UNVERIFIED -> Palette.Warn
}

@Composable
fun StatusPill(s: DataStatus, modifier: Modifier = Modifier) = Pill(statusLabel(s), statusColor(s), modifier)

/** Source, verification date, reliability and vehicle of an item. */
@Composable
fun ProvenanceBlock(p: Provenance, scope: VehicleScope?, lib: WiringLibrary) {
    val src = p.sourceId?.let { lib.sources[it] }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            StatusPill(p.status)
            Spacer(Modifier.width(8.dp))
            if (p.reliability > 0) Text(tr("Fiabilité ", "Reliability ", "الموثوقية ") + "${p.reliability}/5", style = MaterialTheme.typography.labelMedium)
        }
        val unknown = tr("non renseigné", "not specified", "غير محدد")
        Text(tr("Source : ", "Source: ", "المصدر: ") + (src?.let { listOf(it.title, it.publisher, it.reference).filter(String::isNotBlank).joinToString(" – ") } ?: if (p.status == DataStatus.GENERIC) tr("connaissances techniques générales (pas une donnée constructeur)", "general technical knowledge (not manufacturer data)", "معرفة تقنية عامة") else unknown),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (src != null && src.license.isNotBlank()) Text(tr("Droits d'usage : ", "Usage rights: ", "حقوق الاستخدام: ") + src.license, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (p.verifiedOn != null) Text(tr("Vérifié le : ", "Checked on: ", "تاريخ التحقق: ") + p.verifiedOn, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (scope != null) Text(tr("Véhicule : ", "Vehicle: ", "المركبة: ") + scope.describe().ifBlank { tr("aucun (fiche générique)", "none (generic sheet)", "لا يوجد (عام)") },
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun NoManufacturerDiagram() = Banner(
    tr("Schéma constructeur non disponible pour cette version", "Manufacturer diagram not available for this version", "مخطط الصانع غير متوفر لهذه النسخة"),
    BannerKind.WARNING,
    Modifier.testTag("no_manufacturer_diagram"),
)

/** Wire colour sample: base colour with its stripe(s). Fixed colours, independent of the app theme. */
@Composable
fun WireSwatch(code: String?, modifier: Modifier = Modifier) {
    val spec = WireColors.parse(code)
    Canvas(modifier.size(width = 34.dp, height = 14.dp).clip(RoundedCornerShape(3.dp)).border(1.dp, Color(0xFF444444), RoundedCornerShape(3.dp))) {
        if (spec == null) {
            drawRect(Color(0xFFE0E0E0))
            drawLine(UNDOCUMENTED_WIRE, Offset(0f, size.height), Offset(size.width, 0f), strokeWidth = 2f)
            return@Canvas
        }
        drawRect(Color(spec.base.argb))
        spec.stripes.forEachIndexed { i, s ->
            val x = size.width * (i + 1) / (spec.stripes.size + 1)
            drawLine(Color(s.argb), Offset(x - 5f, size.height), Offset(x + 5f, 0f), strokeWidth = size.height / 3f)
        }
    }
}

@Composable
fun WireColorText(code: String?) {
    val lang = LocalLang.current
    val spec = WireColors.parse(code)
    Row(verticalAlignment = Alignment.CenterVertically) {
        WireSwatch(code)
        Spacer(Modifier.width(6.dp))
        Text(if (spec != null) "${spec.raw} – ${spec.name(lang)}" else tr("Selon véhicule", "Depends on vehicle", "حسب المركبة"), style = MaterialTheme.typography.bodySmall)
    }
}

/** Front view of a connector with selectable pins, then the pin table. */
@Composable
fun ConnectorPanel(
    lib: WiringLibrary,
    connector: Connector,
    onMeasure: (Connector, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val lang = LocalLang.current
    val pins = lib.pinsOf(connector.id).associateBy { it.pin }
    var selected by rememberSaveable(connector.id) { mutableStateOf<String?>(null) }
    val generic = connector.scope.isUnrestricted
    Column(modifier.fillMaxWidth().testTag("connector_panel_${connector.id}"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(connector.name.t(), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            StatusPill(connector.provenance.status)
        }
        Text(
            listOfNotNull(connector.code.ifBlank { null }, "${connector.pinCount} " + tr("broches", "pins", "أطراف"), connector.location.t().ifBlank { null }).joinToString(" • "),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (generic) Banner(
            tr("Brochage type : l'affectation réelle, la numérotation et les couleurs dépendent de la référence et du véhicule. Les lettres A, B, C… ne sont pas des numéros constructeur.",
                "Typical layout: real assignment, numbering and colours depend on the part number and vehicle. Letters A, B, C… are not manufacturer pin numbers.",
                "توزيع نموذجي: الترقيم والألوان الحقيقية حسب المرجع والمركبة."),
            BannerKind.INFO,
        )
        if (connector.viewNote.fr.isNotBlank()) Text(connector.viewNote.t(), style = MaterialTheme.typography.bodySmall)

        // Front view: pins drawn on `rows` rows. Fill = documented wire colour, else neutral.
        val ordered = connector.orderedPins
        val rows = connector.rows.coerceIn(1, 12)
        val perRow = (ordered.size + rows - 1) / rows
        Box(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0xFF2B2F36)).padding(10.dp)
                .horizontalScroll(rememberScrollState()).testTag("connector_view"),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ordered.chunked(perRow.coerceAtLeast(1)).forEach { line ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        line.forEach { pin ->
                            val p = pins[pin]
                            val fill = wireColor(p?.color) ?: Color(0xFFB0B4BA)
                            val isSel = selected == pin
                            Box(
                                Modifier.size(34.dp).clip(CircleShape).background(fill)
                                    .border(if (isSel) 3.dp else 1.dp, if (isSel) Color(0xFFFFD54F) else Color(0xFF111111), CircleShape)
                                    .clickable { selected = if (isSel) null else pin }
                                    .testTag("pin_${connector.id}_$pin"),
                                contentAlignment = Alignment.Center,
                            ) {
                                val light = (fill.red * 0.3f + fill.green * 0.59f + fill.blue * 0.11f) > 0.55f
                                Text(pin, color = if (light) Color.Black else Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }

        selected?.let { pin ->
            val p = pins[pin]
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.primaryContainer).padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text("PIN $pin", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                if (p == null) {
                    Text(tr("Affectation non documentée pour ce connecteur.", "Assignment not documented for this connector.", "التوزيع غير موثق."), style = MaterialTheme.typography.bodySmall)
                } else {
                    PinDetails(p, lang)
                    ProvenanceBlock(p.provenance, connector.scope, lib)
                }
                OutlinedButton(onClick = { onMeasure(connector, pin) }) { Text(tr("Mesurer cette broche", "Measure this pin", "قياس هذا الطرف")) }
            }
        }

        // Pin table
        Column(Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp)).padding(6.dp)) {
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Text("PIN", Modifier.width(44.dp), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                Text(tr("Fonction", "Function", "الوظيفة"), Modifier.weight(1.2f), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                Text(tr("Couleur", "Colour", "اللون"), Modifier.weight(1f), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                Text(tr("Mesure attendue", "Expected", "القيمة المتوقعة"), Modifier.weight(1.2f), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
            }
            HorizontalDivider()
            ordered.forEach { pin ->
                val p = pins[pin]
                Row(Modifier.fillMaxWidth().clickable { selected = pin }.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(pin, Modifier.width(44.dp), fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
                    Text(p?.function?.get(lang) ?: tr("Non documentée", "Not documented", "غير موثق"), Modifier.weight(1.2f), style = MaterialTheme.typography.bodySmall)
                    Box(Modifier.weight(1f)) {
                        if (p?.color != null) WireColorText(p.color) else Text(tr("Selon véhicule", "Depends on vehicle", "حسب المركبة"), style = MaterialTheme.typography.bodySmall)
                    }
                    Text(expectedText(p, lang), Modifier.weight(1.2f), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

/** Expected value: documented value if any, else a generic expectation clearly labelled as such. */
fun expectedText(p: ConnectorPin?, lang: String): String {
    if (p == null) return Txt("Selon documentation", "Per documentation", "حسب الوثائق").get(lang)
    p.expected?.let { return it.get(lang) }
    p.nominalVoltage?.let { return it }
    if (p.role == PinRole.NOT_USED || p.role == PinRole.OTHER) return Txt("Selon documentation", "Per documentation", "حسب الوثائق").get(lang)
    return MeasurementAssistant.expectedForRole(p.role, 12).get(lang) + Txt(" (typique, générique)", " (typical, generic)", " (نموذجي)").get(lang)
}

@Composable
fun PinDetails(p: ConnectorPin, lang: String) {
    val role = WiringReference.role(p.role)
    Text(p.function.get(lang), style = MaterialTheme.typography.bodyMedium)
    Text(tr("Rôle : ", "Role: ", "الدور: ") + role.name.get(lang) + (if (role.din.isNotBlank()) " (DIN ${role.din})" else ""), style = MaterialTheme.typography.bodySmall)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(tr("Couleur : ", "Colour: ", "اللون: "), style = MaterialTheme.typography.bodySmall)
        WireColorText(p.color)
    }
    Text(tr("Section : ", "Section: ", "المقطع: ") + (p.sectionMm2?.let { "$it mm²" } ?: tr("selon véhicule", "depends on vehicle", "حسب المركبة")), style = MaterialTheme.typography.bodySmall)
    p.signal?.let { Text(tr("Signal : ", "Signal: ", "الإشارة: ") + it.get(lang), style = MaterialTheme.typography.bodySmall) }
    p.currentA?.let { Text(tr("Courant : ", "Current: ", "التيار: ") + it, style = MaterialTheme.typography.bodySmall) }
    Text(tr("Mesure attendue : ", "Expected: ", "المتوقع: ") + expectedText(p, lang), style = MaterialTheme.typography.bodySmall)
}

/** Colour legend (DIN IEC 60757 codes). */
@Composable
fun ColorLegend(codes: List<String>? = null) {
    val lang = LocalLang.current
    val list = codes?.mapNotNull { WireColors.parse(it) }?.distinctBy { it.raw } ?: WireColors.ALL.map { WireColors.parse(it.code)!! }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        list.forEach { s ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                WireSwatch(s.raw)
                Spacer(Modifier.width(8.dp))
                Text("${s.raw}  ${s.name(lang)}", style = MaterialTheme.typography.bodySmall)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            WireSwatch(null)
            Spacer(Modifier.width(8.dp))
            Text(tr("Couleur non documentée (selon véhicule)", "Colour not documented (depends on vehicle)", "لون غير موثق"), style = MaterialTheme.typography.bodySmall)
        }
        Text(tr("Fil bicolore : couleur de base / couleur de la trace (ex. RD/BK = rouge à trace noire).", "Two-colour wire: base / stripe (e.g. RD/BK = red with black stripe).", "سلك بلونين: الأساس / الخط."),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun VersionFields(container: AppContainer) {
    val version by container.wiringVersion.collectAsState()
    val ecu by container.wiringEcuType.collectAsState()
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        androidx.compose.material3.OutlinedTextField(version, { container.wiringVersion.value = it }, label = { Text(tr("Version / finition", "Version / trim", "النسخة")) }, singleLine = true, modifier = Modifier.weight(1f))
        androidx.compose.material3.OutlinedTextField(ecu, { container.wiringEcuType.value = it }, label = { Text(tr("Type calculateur", "ECU type", "نوع الحاسوب")) }, singleLine = true, modifier = Modifier.weight(1f))
    }
}

@Composable
fun SmallHeight() = Spacer(Modifier.height(4.dp))
