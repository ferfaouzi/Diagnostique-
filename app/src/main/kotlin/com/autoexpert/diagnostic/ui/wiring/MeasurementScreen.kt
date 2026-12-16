package com.autoexpert.diagnostic.ui.wiring

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.autoexpert.diagnostic.AppContainer
import com.autoexpert.diagnostic.ui.LocalLang
import com.autoexpert.diagnostic.ui.components.AppScaffold
import com.autoexpert.diagnostic.ui.components.Banner
import com.autoexpert.diagnostic.ui.components.BannerKind
import com.autoexpert.diagnostic.ui.components.Dropdown
import com.autoexpert.diagnostic.ui.components.ScreenColumn
import com.autoexpert.diagnostic.ui.components.SectionCard
import com.autoexpert.diagnostic.ui.tr
import com.autoexpert.engine.Txt
import com.autoexpert.wiring.ConnectorKind
import com.autoexpert.wiring.DataStatus
import com.autoexpert.wiring.MeasurementAdvice
import com.autoexpert.wiring.MeasurementAssistant
import com.autoexpert.wiring.MeasurementMode
import com.autoexpert.wiring.MeasurementTarget
import com.autoexpert.wiring.PinRole
import com.autoexpert.wiring.WiringReference

fun modeLabel(m: MeasurementMode): Txt = when (m) {
    MeasurementMode.DC_VOLTAGE -> Txt("Tension continue", "DC voltage", "جهد مستمر")
    MeasurementMode.RESISTANCE -> Txt("Résistance", "Resistance", "المقاومة")
    MeasurementMode.CONTINUITY -> Txt("Continuité", "Continuity", "الاستمرارية")
    MeasurementMode.VOLTAGE_DROP -> Txt("Chute de tension", "Voltage drop", "هبوط الجهد")
    MeasurementMode.GROUND_SEARCH -> Txt("Recherche de masse", "Ground check", "فحص الأرضي")
    MeasurementMode.SUPPLY_CHECK -> Txt("Contrôle d'alimentation", "Supply check", "فحص التغذية")
    MeasurementMode.SENSOR_SIGNAL -> Txt("Signal capteur", "Sensor signal", "إشارة الحساس")
}

/** Multimeter assistant: where to put the probes, which range, what to expect and how to interpret. */
@Composable
fun MeasurementScreen(container: AppContainer, connectorId: String, pin: String, back: () -> Unit) {
    val lib by container.wiring.library.collectAsState()
    val lang = LocalLang.current
    val connector = lib.connectors[connectorId]
    val pinData = if (connector != null && pin.isNotBlank()) lib.pins["${connector.id}#$pin"] else null
    val component = connector?.componentId?.let { lib.components[it] }

    var mode by rememberSaveable { mutableStateOf(MeasurementMode.DC_VOLTAGE) }
    var role by rememberSaveable { mutableStateOf(pinData?.role) }
    var ecu by rememberSaveable { mutableStateOf(connector?.kind == ConnectorKind.ECU) }
    var sensitive by rememberSaveable { mutableStateOf(component?.noResistanceMeasurement == true) }
    var v24 by rememberSaveable { mutableStateOf(false) }

    val documented = pinData?.takeIf { it.provenance.status == DataStatus.CONFIRMED && connector?.scope?.isUnrestricted == false }?.expected
    val target = MeasurementTarget(
        role = role,
        pinLabel = if (pin.isNotBlank()) "PIN $pin" + (connector?.let { " (${it.name.get(lang)})" } ?: "") else "",
        componentName = component?.name?.get(lang).orEmpty(),
        noResistance = sensitive || component?.noResistanceMeasurement == true,
        isEcuConnector = ecu || connector?.kind == ConnectorKind.ECU,
        systemVoltage = if (v24) 24 else 12,
        documented = documented,
    )
    val advice = MeasurementAssistant.advise(mode, target)

    AppScaffold(tr("Assistant multimètre", "Multimeter assistant", "مساعد المقياس"), back) { pad ->
        ScreenColumn(pad) {
            if (connector != null) SectionCard(tr("Point de mesure", "Measurement point", "نقطة القياس")) {
                Text(connector.name.get(lang) + if (pin.isNotBlank()) " – PIN $pin" else "", fontWeight = FontWeight.SemiBold)
                pinData?.let { PinDetails(it, lang) }
                if (connector.scope.isUnrestricted) Text(tr("Connecteur type générique : identifiez la broche réelle sur la documentation du véhicule avant de mesurer.",
                    "Generic typical connector: identify the real pin from the vehicle documentation before measuring.", "حدد الطرف الحقيقي من وثائق المركبة."),
                    style = MaterialTheme.typography.bodySmall)
            }
            SectionCard(tr("Mode de mesure", "Measurement mode", "وضع القياس")) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MeasurementMode.entries.forEach { m ->
                        FilterChip(selected = mode == m, onClick = { mode = m }, label = { Text(modeLabel(m).get(lang)) }, modifier = Modifier.testTag("mode_${m.name}"))
                    }
                }
                if (pinData == null) Dropdown(
                    tr("Rôle de la broche", "Pin role", "دور الطرف"),
                    WiringReference.ROLES.map { it.role },
                    role,
                    { r: PinRole -> WiringReference.role(r).let { it.abbreviation + " – " + it.name.get(lang) } },
                    { role = it },
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(tr("Broche de calculateur (ECU)", "ECU pin", "طرف الحاسوب"), Modifier.weight(1f))
                    Switch(ecu, { ecu = it })
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(tr("Airbag, pyrotechnie, haute tension ou composant sensible", "Airbag, pyrotechnics, high voltage or sensitive part", "وسادة هوائية أو جهد عالٍ"), Modifier.weight(1f))
                    Switch(sensitive, { sensitive = it })
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(tr("Réseau 24 V (poids lourd)", "24 V system (truck)", "نظام 24 فولت"), Modifier.weight(1f))
                    Switch(v24, { v24 = it })
                }
            }
            when (advice) {
                is MeasurementAdvice.Refused -> Banner(advice.reason.get(lang), BannerKind.DANGER, Modifier.testTag("measure_refused"))
                is MeasurementAdvice.Guide -> {
                    val g = advice.guide
                    SectionCard(tr("Avant de mesurer", "Before measuring", "قبل القياس")) { g.preconditions.forEach { Text("• " + it.get(lang)) } }
                    SectionCard(tr("Placement des pointes", "Probe placement", "وضع المسابير"), Modifier.testTag("measure_guide")) {
                        ProbeLine(Color(0xFFD32F2F), tr("Pointe ROUGE", "RED probe", "المسبار الأحمر"), g.red.get(lang))
                        ProbeLine(Color(0xFF111111), tr("Pointe NOIRE", "BLACK probe", "المسبار الأسود"), g.black.get(lang))
                        HorizontalDivider()
                        Text(tr("Calibre : ", "Range: ", "المدى: ") + g.range.get(lang))
                    }
                    SectionCard(tr("Valeur attendue", "Expected value", "القيمة المتوقعة")) {
                        Text(g.expected.get(lang), fontWeight = FontWeight.SemiBold)
                        Text(
                            if (g.expectedDocumented) tr("Valeur issue de la documentation du véhicule.", "Value from the vehicle documentation.", "قيمة من وثائق المركبة.")
                            else tr("Valeur typique générique, pas une valeur constructeur : à confirmer avec la documentation du véhicule.",
                                "Typical generic value, not a manufacturer value: confirm with the vehicle documentation.", "قيمة نموذجية عامة وليست قيمة الصانع."),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (g.expectedDocumented) MaterialTheme.colorScheme.onSurfaceVariant else Color(0xFF8A5A00),
                        )
                    }
                    SectionCard(tr("Interprétation", "Interpretation", "التفسير")) {
                        g.interpretation.forEach { (reading, meaning) ->
                            Text(reading.get(lang), fontWeight = FontWeight.SemiBold)
                            Text(meaning.get(lang), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    SectionCard(tr("Défauts à rechercher", "Faults to look for", "الأعطال المحتملة")) { g.faultsToLookFor.forEach { Text("• " + it.get(lang)) } }
                    if (g.safety.isNotEmpty()) SectionCard(tr("Sécurité", "Safety", "السلامة")) { g.safety.forEach { Banner(it.get(lang), BannerKind.WARNING) } }
                }
            }
        }
    }
}

@Composable
private fun ProbeLine(color: Color, label: String, text: String) {
    Row(verticalAlignment = Alignment.Top) {
        Box(Modifier.size(14.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(8.dp))
        Text("$label : $text")
    }
}
