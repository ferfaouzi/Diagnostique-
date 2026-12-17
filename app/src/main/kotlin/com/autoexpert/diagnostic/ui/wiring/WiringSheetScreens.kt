package com.autoexpert.diagnostic.ui.wiring

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.autoexpert.diagnostic.AppContainer
import com.autoexpert.diagnostic.core.AppSettings
import com.autoexpert.diagnostic.ui.LocalLang
import com.autoexpert.diagnostic.ui.Routes
import com.autoexpert.diagnostic.ui.components.AppScaffold
import com.autoexpert.diagnostic.ui.components.Banner
import com.autoexpert.diagnostic.ui.components.BannerKind
import com.autoexpert.diagnostic.ui.components.EmptyState
import com.autoexpert.diagnostic.ui.components.IllustrationCard
import com.autoexpert.diagnostic.ui.components.Illustrations
import com.autoexpert.diagnostic.ui.components.KeyValue
import com.autoexpert.diagnostic.ui.components.ScreenColumn
import com.autoexpert.diagnostic.ui.components.SectionCard
import com.autoexpert.diagnostic.ui.t
import com.autoexpert.diagnostic.ui.tr
import com.autoexpert.wiring.ComponentCategory
import com.autoexpert.wiring.EndpointKind
import com.autoexpert.wiring.GearboxType

@Composable
fun categoryLabel(c: ComponentCategory): String = when (c) {
    ComponentCategory.ENGINE -> tr("Gestion moteur", "Engine management", "إدارة المحرك")
    ComponentCategory.ELECTRICAL -> tr("Système électrique", "Electrical system", "النظام الكهربائي")
    ComponentCategory.TRANSMISSION -> tr("Transmission", "Transmission", "ناقل الحركة")
    ComponentCategory.CHASSIS -> tr("Châssis et sécurité", "Chassis and safety", "الهيكل والسلامة")
    ComponentCategory.BODY -> tr("Habitacle et carrosserie", "Cabin and body", "المقصورة")
    ComponentCategory.CLIMATE -> tr("Climatisation et refroidissement", "Climate and cooling", "التكييف والتبريد")
}

@Composable
fun gearboxTypeLabel(t: GearboxType): String = when (t) {
    GearboxType.MANUAL -> tr("Manuelle", "Manual", "يدوية")
    GearboxType.AUTOMATIC -> tr("Automatique à convertisseur", "Torque-converter automatic", "أوتوماتيكية")
    GearboxType.DCT -> tr("Double embrayage", "Dual clutch", "قابض مزدوج")
    GearboxType.CVT -> tr("Variation continue (CVT)", "Continuously variable (CVT)", "CVT")
    GearboxType.AMT -> tr("Manuelle robotisée", "Automated manual", "يدوية مؤتمتة")
}

/** Component sheet: description, location, operation, diagnosis, connectors with pinout, values, references, documents. */
@Composable
fun ComponentSheetScreen(container: AppContainer, settings: AppSettings, id: String, go: (String) -> Unit, back: () -> Unit) {
    val lib by container.wiring.library.collectAsState()
    val lang = LocalLang.current
    val profile = activeProfile(container, settings)
    val c = lib.components[id]
    AppScaffold(c?.name?.get(lang) ?: tr("Fiche composant", "Component sheet", "بطاقة المكون"), back) { pad ->
        ScreenColumn(pad) {
            if (c == null) { EmptyState(tr("Fiche introuvable.", "Sheet not found.", "البطاقة غير موجودة.")); return@ScreenColumn }
            val (specific, generic) = lib.connectorsForComponent(c.id, profile)
            IllustrationCard(Illustrations.forComponent(c.id))
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(categoryLabel(c.category), style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                    StatusPill(c.provenance.status)
                }
                if (c.description.fr.isNotBlank()) Text(c.description.get(lang))
                ProvenanceBlock(c.provenance, c.scope, lib)
            }
            if (specific.isEmpty()) {
                NoManufacturerDiagram()
                Text(tr("Les informations ci-dessous sont génériques et doivent être confirmées avec la documentation du véhicule.",
                    "The information below is generic and must be confirmed with the vehicle documentation.", "المعلومات أدناه عامة ويجب تأكيدها."),
                    style = MaterialTheme.typography.bodySmall)
            }
            c.safety?.let { Banner(it.get(lang), BannerKind.DANGER) }
            if (c.noResistanceMeasurement) Banner(
                tr("Mesure de résistance ou de continuité interdite directement sur ce composant sans procédure constructeur.",
                    "Resistance or continuity measurement forbidden directly on this component without a manufacturer procedure.",
                    "يمنع قياس المقاومة مباشرة على هذا المكون."), BannerKind.DANGER)
            if (c.location.fr.isNotBlank() || c.operation.fr.isNotBlank()) SectionCard(tr("Emplacement et fonctionnement", "Location and operation", "الموقع والعمل")) {
                if (c.location.fr.isNotBlank()) KeyValue(tr("Emplacement typique", "Typical location", "الموقع النموذجي"), "")
                if (c.location.fr.isNotBlank()) Text(c.location.get(lang), style = MaterialTheme.typography.bodyMedium)
                if (c.operation.fr.isNotBlank()) Text(c.operation.get(lang), style = MaterialTheme.typography.bodyMedium)
            }
            if (c.diagnosis.isNotEmpty()) SectionCard(tr("Diagnostic", "Diagnosis", "التشخيص")) {
                c.diagnosis.forEach { Text("• " + it.get(lang), style = MaterialTheme.typography.bodyMedium) }
            }
            if (c.relatedDtcs.isNotEmpty()) SectionCard(tr("Codes défaut associés", "Related trouble codes", "رموز الأعطال")) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    c.relatedDtcs.take(6).forEach { code -> TextButton(onClick = { go(Routes.dtc(code)) }) { Text(code) } }
                }
                if (c.relatedDtcs.size > 6) Text(c.relatedDtcs.drop(6).joinToString("  "), style = MaterialTheme.typography.bodySmall)
            }
            (specific + generic).forEach { conn ->
                SectionCard(if (conn.scope.isUnrestricted) tr("Connecteur type", "Typical connector", "موصل نموذجي") else tr("Connecteur du véhicule", "Vehicle connector", "موصل المركبة")) {
                    ConnectorPanel(lib, conn, onMeasure = { cn, pin -> go(Routes.wiringMeasure(cn.id, pin)) })
                    if (!conn.scope.isUnrestricted) ProvenanceBlock(conn.provenance, conn.scope, lib)
                }
            }
            val specs = lib.specifications.values.filter { it.componentId == c.id }
            if (specs.isNotEmpty()) SectionCard(tr("Valeurs électriques", "Electrical values", "القيم الكهربائية")) {
                specs.forEach { s ->
                    val range = listOfNotNull(s.min?.let { "≥ $it" }, s.max?.let { "≤ $it" }).joinToString("  ").ifBlank { "—" }
                    Text(s.parameter.get(lang), fontWeight = FontWeight.SemiBold)
                    Text("$range ${s.unit} • ${s.conditions.get(lang)}", style = MaterialTheme.typography.bodySmall)
                    ProvenanceBlock(s.provenance, s.scope, lib)
                    HorizontalDivider()
                }
            }
            val refs = lib.references.values.filter { it.componentId == c.id }
            SectionCard(tr("Références pièce", "Part numbers", "مراجع القطع")) {
                if (refs.isEmpty()) Text(tr("Aucune référence enregistrée. L'application n'invente aucune référence : ajoutez celle lue sur la pièce ou dans votre documentation.",
                    "No part number recorded. The app never invents one: add the one read on the part or in your documentation.", "لا توجد مراجع."), style = MaterialTheme.typography.bodySmall)
                refs.forEach { r ->
                    Text("${r.supplier} ${r.partNumber}".trim(), fontWeight = FontWeight.SemiBold)
                    ProvenanceBlock(r.provenance, r.scope, lib)
                    HorizontalDivider()
                }
            }
            val docs = lib.images.values.filter { it.componentId == c.id }
            SectionCard(tr("Documents et photos", "Documents and photos", "الوثائق والصور")) {
                if (docs.isEmpty()) Text(tr("Aucun document classé pour ce composant.", "No document filed for this component.", "لا توجد وثائق."), style = MaterialTheme.typography.bodySmall)
                docs.forEach { d ->
                    ListRow(d.caption.get(lang), d.scope.describe().ifBlank { tr("véhicule non précisé", "vehicle not specified", "مركبة غير محددة") } +
                        if (d.exactVehicle) "" else tr(" • illustration, pas forcément la pièce exacte", " • illustration, not necessarily the exact part", " • صورة توضيحية"),
                        d.provenance.status, { go(Routes.wiringDoc(d.id)) })
                }
            }
            val inDiagrams = lib.diagrams.values.filter { d -> d.nodes.any { n -> n.kind == EndpointKind.PIN && lib.connectors[n.ref]?.componentId == c.id } }
            if (inDiagrams.isNotEmpty()) SectionCard(tr("Schémas", "Diagrams", "المخططات")) {
                inDiagrams.forEach { d -> ListRow(d.title.get(lang), "", d.provenance.status, { go(Routes.wiringDiagram(d.id)) }) }
            }
            Row {
                OutlinedButton(onClick = { go(Routes.wiringEditor(c.id)) }) { Text(tr("Saisir le connecteur de mon véhicule", "Enter my vehicle's connector", "إدخال موصل مركبتي")) }
                Spacer(Modifier.width(8.dp))
                OutlinedButton(onClick = { go(Routes.WIRING_DOCS) }) { Text(tr("Importer un document", "Import a document", "استيراد وثيقة")) }
            }
        }
    }
}

@Composable
fun ConnectorScreen(container: AppContainer, id: String, go: (String) -> Unit, back: () -> Unit) {
    val lib by container.wiring.library.collectAsState()
    val lang = LocalLang.current
    val c = lib.connectors[id]
    AppScaffold(c?.name?.get(lang) ?: tr("Connecteur", "Connector", "موصل"), back) { pad ->
        ScreenColumn(pad) {
            if (c == null) { EmptyState(tr("Connecteur introuvable.", "Connector not found.", "غير موجود.")); return@ScreenColumn }
            if (c.scope.isUnrestricted) NoManufacturerDiagram()
            SectionCard {
                ConnectorPanel(lib, c, onMeasure = { cn, pin -> go(Routes.wiringMeasure(cn.id, pin)) })
                ProvenanceBlock(c.provenance, c.scope, lib)
            }
            c.componentId?.let { cid -> lib.components[cid] }?.let { comp ->
                SectionCard(tr("Composant", "Component", "المكون")) { ListRow(comp.name.get(lang), "", comp.provenance.status, { go(Routes.wiringComponent(comp.id)) }) }
            }
            val usedIn = lib.diagrams.values.filter { d -> d.nodes.any { it.kind == EndpointKind.PIN && it.ref == c.id } }
            if (usedIn.isNotEmpty()) SectionCard(tr("Schémas", "Diagrams", "المخططات")) {
                usedIn.forEach { d -> ListRow(d.title.get(lang), "", d.provenance.status, { go(Routes.wiringDiagram(d.id)) }) }
            }
            if (lib.packs.any { p -> p.packId == com.autoexpert.wiring.WiringUserData.USER_PACK_ID && p.connectors.any { it.id == c.id } }) {
                OutlinedButton(onClick = { go(Routes.wiringEditor(c.componentId.orEmpty(), c.id)) }) { Text(tr("Modifier ma fiche", "Edit my sheet", "تعديل بطاقتي")) }
            }
        }
    }
}

@Composable
fun GearboxScreen(container: AppContainer, settings: AppSettings, id: String, go: (String) -> Unit, back: () -> Unit) {
    val lib by container.wiring.library.collectAsState()
    val lang = LocalLang.current
    val profile = activeProfile(container, settings)
    val g = lib.gearboxes[id]
    AppScaffold(g?.name ?: tr("Boîte de vitesses", "Gearbox", "علبة السرعات"), back) { pad ->
        ScreenColumn(pad) {
            if (g == null) { EmptyState(tr("Fiche introuvable.", "Sheet not found.", "غير موجودة.")); return@ScreenColumn }
            IllustrationCard(Illustrations.forGearbox(g.type.name))
            g.warning?.let { Banner(it.get(lang), BannerKind.WARNING) }
            val exact = profile != null && !g.scope.isUnrestricted && g.scope.matchesExactly(profile)
            if (!exact) NoManufacturerDiagram()
            SectionCard {
                KeyValue(tr("Famille", "Family", "العائلة"), g.family)
                KeyValue(tr("Type", "Type", "النوع"), gearboxTypeLabel(g.type))
                if (g.gears.isNotBlank()) KeyValue(tr("Rapports", "Gears", "السرعات"), g.gears)
                if (g.manufacturerRef.isNotBlank()) KeyValue(tr("Référence", "Reference", "المرجع"), g.manufacturerRef)
                if (g.description.fr.isNotBlank()) Text(g.description.get(lang))
                ProvenanceBlock(g.provenance, g.scope, lib)
            }
            if (g.controlUnit.fr.isNotBlank()) SectionCard(tr("Calculateur / mécatronique", "Control unit / mechatronics", "وحدة التحكم")) { Text(g.controlUnit.get(lang)) }
            if (g.sensors.isNotEmpty()) SectionCard(tr("Capteurs", "Sensors", "الحساسات")) {
                g.sensors.forEach { s ->
                    Text(s.name.get(lang) + " (${s.kind})", fontWeight = FontWeight.SemiBold)
                    if (s.signal.fr.isNotBlank()) Text(tr("Signal : ", "Signal: ", "الإشارة: ") + s.signal.get(lang), style = MaterialTheme.typography.bodySmall)
                    if (s.check.fr.isNotBlank()) Text(tr("Contrôle : ", "Check: ", "الفحص: ") + s.check.get(lang), style = MaterialTheme.typography.bodySmall)
                    HorizontalDivider()
                }
            }
            if (g.actuators.isNotEmpty()) SectionCard(tr("Actionneurs", "Actuators", "المشغلات")) {
                g.actuators.forEach { s ->
                    Text(s.name.get(lang) + " (${s.kind})", fontWeight = FontWeight.SemiBold)
                    if (s.signal.fr.isNotBlank()) Text(s.signal.get(lang), style = MaterialTheme.typography.bodySmall)
                    if (s.check.fr.isNotBlank()) Text(tr("Contrôle : ", "Check: ", "الفحص: ") + s.check.get(lang), style = MaterialTheme.typography.bodySmall)
                    HorizontalDivider()
                }
            }
            if (g.oilTemperature.fr.isNotBlank()) SectionCard(tr("Température d'huile", "Oil temperature", "حرارة الزيت")) { Text(g.oilTemperature.get(lang)) }
            if (g.diagnosis.isNotEmpty()) SectionCard(tr("Diagnostic", "Diagnosis", "التشخيص")) { g.diagnosis.forEach { Text("• " + it.get(lang)) } }
            SectionCard(tr("Connecteurs", "Connectors", "الموصلات")) {
                val conns = g.connectorIds.mapNotNull { lib.connectors[it] }
                if (conns.isEmpty()) Text(tr("Aucun brochage générique n'est donné pour une boîte : importez la documentation de la référence exacte.",
                    "No generic pinout is given for a gearbox: import the documentation of the exact reference.", "لا يوجد توزيع عام للعلبة."), style = MaterialTheme.typography.bodySmall)
                conns.forEach { ConnectorPanel(lib, it, onMeasure = { cn, pin -> go(Routes.wiringMeasure(cn.id, pin)) }) }
            }
        }
    }
}
