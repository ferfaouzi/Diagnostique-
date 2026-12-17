package com.autoexpert.diagnostic.ui.wiring

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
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
import com.autoexpert.diagnostic.ui.components.EmptyState
import com.autoexpert.diagnostic.ui.components.KeyValue
import com.autoexpert.diagnostic.ui.components.ScreenColumn
import com.autoexpert.diagnostic.ui.components.SectionCard
import com.autoexpert.diagnostic.ui.t
import com.autoexpert.diagnostic.ui.tr
import com.autoexpert.wiring.DataStatus
import com.autoexpert.wiring.WiringReference

@Composable
fun ListRow(title: String, subtitle: String, status: DataStatus?, onClick: () -> Unit, modifier: Modifier = Modifier, illustration: String? = null) {
    Row(modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (illustration != null) {
            com.autoexpert.diagnostic.ui.components.IllustrationThumb(illustration)
            Spacer(Modifier.width(10.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            if (subtitle.isNotBlank()) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
        }
        if (status != null) StatusPill(status)
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null)
    }
}

/** Main "SCHÉMAS & CÂBLAGE" tab: vehicle context, the 12 submenus and the tools. */
@Composable
fun WiringHubScreen(container: AppContainer, settings: AppSettings, go: (String) -> Unit, back: () -> Unit) {
    val lib by container.wiring.library.collectAsState()
    val ready by container.wiringReady.collectAsState()
    val error by container.wiringError.collectAsState()
    val version by container.wiringVersion.collectAsState()
    val ecu by container.wiringEcuType.collectAsState()
    val vehicle = activeVehicle(container, settings)
    val profile = activeProfile(container, settings)
    AppScaffold(tr("Schémas & câblage", "Wiring & diagrams", "المخططات والأسلاك"), back) { pad ->
        ScreenColumn(pad) {
            if (error != null) Banner(tr("Erreur de chargement du module câblage : ", "Wiring module load error: ", "خطأ في تحميل وحدة الأسلاك: ") + error, BannerKind.DANGER)
            else if (!ready) Banner(tr("Chargement de la bibliothèque de câblage…", "Loading the wiring library…", "جارٍ التحميل…"))
            Banner(
                tr("Les fiches intégrées sont génériques (principes, rôles des broches, méthodes de mesure). Elles ne remplacent pas le schéma du constructeur : couleurs, sections et numéros de broches réels proviennent uniquement de votre documentation importée.",
                    "Built-in sheets are generic (principles, pin roles, test methods). They do not replace the manufacturer diagram: real colours, sections and pin numbers only come from your imported documentation.",
                    "البطاقات المدمجة عامة ولا تغني عن مخطط الصانع."),
                BannerKind.INFO,
            )
            SectionCard(tr("Véhicule", "Vehicle", "المركبة")) {
                if (vehicle == null) {
                    Text(tr("Aucun véhicule actif.", "No active vehicle.", "لا توجد مركبة نشطة."))
                    OutlinedButton(onClick = { go(Routes.VEHICLES) }) { Text(tr("Choisir un véhicule", "Choose a vehicle", "اختر مركبة")) }
                } else {
                    Text(vehicle.label, fontWeight = FontWeight.SemiBold)
                    Text(listOfNotNull(vehicle.make, vehicle.model, vehicle.year?.toString(), vehicle.engineCode.ifBlank { null },
                        vehicle.displacementCc?.let { "$it cm³" }, vehicle.powerKw?.let { "$it kW" }).joinToString(" • "),
                        style = MaterialTheme.typography.bodySmall)
                    VersionFields(container)
                    val match = profile?.let { lib.forVehicle(it, version, ecu) }
                    if (match == null || !match.hasVehicleData) NoManufacturerDiagram()
                    else Banner(
                        tr("Données propres à ce véhicule : ", "Data for this vehicle: ", "بيانات هذه المركبة: ") +
                            "${match.diagrams.size} " + tr("schéma(s)", "diagram(s)", "مخطط") + ", ${match.connectors.size} " + tr("connecteur(s)", "connector(s)", "موصل") +
                            ", ${match.references.size} " + tr("référence(s)", "reference(s)", "مرجع"),
                        BannerKind.OK,
                    )
                }
            }
            SectionCard(tr("Rubriques", "Sections", "الأقسام"), Modifier.testTag("wiring_menus")) {
                WIRING_MENUS.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { m ->
                            Card(
                                onClick = { go(if (m.id == "measures") Routes.wiringMeasure() else Routes.wiringMenu(m.id)) },
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                                modifier = Modifier.weight(1f).height(64.dp).testTag("wiring_menu_${m.id}"),
                            ) {
                                Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.Center) {
                                    Text(m.name.t(), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onPrimaryContainer, maxLines = 2)
                                }
                            }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
            SectionCard(tr("Outils", "Tools", "الأدوات")) {
                ListRow(tr("Recherche intelligente", "Smart search", "بحث ذكي"), tr("Marque, modèle, moteur, composant, référence, DTC, connecteur, PIN", "Make, model, engine, component, part number, DTC, connector, pin", "ماركة، طراز، محرك، مكون، مرجع"), null, { go(Routes.WIRING_SEARCH) })
                HorizontalDivider()
                ListRow(tr("Documents et import", "Documents and import", "الوثائق والاستيراد"), tr("PDF, SVG, PNG, JPG, paquets JSON de câblage", "PDF, SVG, PNG, JPG, JSON wiring packs", "PDF وSVG وPNG وJPG وJSON"), null, { go(Routes.WIRING_DOCS) })
                HorizontalDivider()
                ListRow(tr("Saisie manuelle d'une fiche", "Enter a sheet manually", "إدخال بطاقة يدويا"), tr("Connecteur relevé sur votre documentation (non vérifié)", "Connector from your documentation (unverified)", "موصل من وثائقك"), null, { go(Routes.wiringEditor()) })
                HorizontalDivider()
                ListRow(tr("Identification par photo", "Identify from a photo", "التعرف بالصورة"), tr("Lecture de la référence sur l'étiquette", "Reads the part number on the label", "قراءة المرجع"), null, { go(Routes.WIRING_PHOTO) })
                HorizontalDivider()
                ListRow(tr("Multimètre : assistant de mesure", "Multimeter: measurement assistant", "مساعد القياس"), tr("7 modes, pointes rouge et noire, valeurs attendues", "7 modes, red and black probes, expected values", "7 أوضاع"), null, { go(Routes.wiringMeasure()) })
            }
            SectionCard(tr("Contenu de la bibliothèque", "Library content", "محتوى المكتبة")) {
                KeyValue(tr("Fiches composants", "Component sheets", "بطاقات المكونات"), lib.components.size.toString())
                KeyValue(tr("Connecteurs", "Connectors", "الموصلات"), lib.connectors.size.toString())
                KeyValue(tr("Schémas", "Diagrams", "المخططات"), lib.diagrams.size.toString())
                KeyValue(tr("Boîtes de vitesses", "Gearboxes", "علب السرعات"), lib.gearboxes.size.toString())
                KeyValue(tr("Documents importés", "Imported documents", "الوثائق المستوردة"), lib.images.values.count { it.kind != com.autoexpert.wiring.ImageKind.ILLUSTRATION }.toString())
                KeyValue(tr("Illustrations de pièces types", "Typical part illustrations", "رسوم القطع"), lib.components.size.toString())
                KeyValue(tr("Éléments confirmés", "Confirmed items", "عناصر مؤكدة"),
                    (lib.connectors.values.count { it.provenance.status == DataStatus.CONFIRMED } + lib.diagrams.values.count { it.provenance.status == DataStatus.CONFIRMED }).toString())
            }
        }
    }
}

/** One submenu: diagrams, components, gearboxes or connectors of the rubric. */
@Composable
fun WiringMenuScreen(container: AppContainer, settings: AppSettings, menu: String, go: (String) -> Unit, back: () -> Unit) {
    val lib by container.wiring.library.collectAsState()
    val lang = LocalLang.current
    val profile = activeProfile(container, settings)
    val version by container.wiringVersion.collectAsState()
    val ecu by container.wiringEcuType.collectAsState()
    val title = WIRING_MENUS.firstOrNull { it.id == menu }?.name?.t() ?: menu
    AppScaffold(title, back) { pad ->
        ScreenColumn(pad) {
            val match = profile?.let { lib.forVehicle(it, version, ecu) }
            val specificDiagrams = match?.diagrams.orEmpty().filter { menu in it.menus }
            if (profile != null && specificDiagrams.isEmpty() && menu != "connectors") NoManufacturerDiagram()

            val diagrams = specificDiagrams + lib.diagrams.values.filter { menu in it.menus && it.scope.isUnrestricted }
            if (diagrams.isNotEmpty()) SectionCard(tr("Schémas", "Diagrams", "المخططات")) {
                diagrams.forEach { d ->
                    ListRow(d.title.get(lang), d.scope.describe().ifBlank { tr("Schéma de principe générique", "Generic principle diagram", "مخطط مبدئي عام") }, d.provenance.status, { go(Routes.wiringDiagram(d.id)) })
                }
            }
            if (menu == "gearbox") SectionCard(tr("Familles de boîtes", "Gearbox families", "عائلات العلب")) {
                Banner(tr("Deux boîtes d'une même famille ne sont pas électriquement identiques : brochage et capteurs selon la référence exacte et le véhicule.",
                    "Two gearboxes of the same family are not electrically identical: pinout and sensors depend on the exact reference and vehicle.",
                    "علبتان من نفس العائلة ليستا متطابقتين كهربائيا."), BannerKind.WARNING)
                lib.gearboxes.values.forEach { g -> ListRow(g.name, g.family + if (g.gears.isNotBlank()) " • ${g.gears}" else "", g.provenance.status, { go(Routes.wiringGearbox(g.id)) }, illustration = com.autoexpert.diagnostic.ui.components.Illustrations.forGearbox(g.type.name)) }
            }
            val components = lib.components.values.filter { menu in it.menus }
            if (components.isNotEmpty()) SectionCard(tr("Composants", "Components", "المكونات")) {
                components.forEach { c -> ListRow(c.name.get(lang), c.description.get(lang).take(90), c.provenance.status, { go(Routes.wiringComponent(c.id)) }, Modifier.testTag("component_${c.id}"), illustration = c.id) }
            }
            if (menu == "connectors") {
                SectionCard(tr("Connecteurs", "Connectors", "الموصلات")) {
                    lib.connectors.values.sortedBy { it.scope.isUnrestricted }.forEach { c ->
                        ListRow(c.name.get(lang), "${c.pinCount} " + tr("broches", "pins", "أطراف") + " • " + c.scope.describe().ifBlank { tr("type générique", "generic type", "نوع عام") }, c.provenance.status, { go(Routes.wiringConnector(c.id)) })
                    }
                }
                SectionCard(tr("Codes couleur des fils (DIN IEC 60757)", "Wire colour codes (DIN IEC 60757)", "رموز ألوان الأسلاك")) { ColorLegend() }
                SectionCard(tr("Fonctions des broches", "Pin functions", "وظائف الأطراف")) {
                    WiringReference.ROLES.forEach { r -> KeyValue(r.abbreviation + if (r.din.isNotBlank()) " (${r.din})" else "", r.name.get(lang)) }
                }
                SectionCard(tr("Sections de fil", "Wire sections", "مقاطع الأسلاك")) {
                    Text(tr("Équivalence AWG approximative. Aucune intensité admissible n'est donnée : elle dépend de la longueur, du faisceau et de la température.",
                        "Approximate AWG equivalence. No current rating is given: it depends on length, bundle and temperature.", "مقابل AWG تقريبي."),
                        style = MaterialTheme.typography.bodySmall)
                    WiringReference.SECTIONS.forEach { s -> KeyValue("${s.mm2} mm² (AWG ${s.awgApprox})", s.typicalUse.get(lang)) }
                }
            }
            if (diagrams.isEmpty() && components.isEmpty() && menu != "gearbox" && menu != "connectors") EmptyState(tr("Aucune fiche dans cette rubrique.", "No sheet in this section.", "لا توجد بطاقات."))
            Spacer(Modifier.width(1.dp))
        }
    }
}
