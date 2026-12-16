package com.autoexpert.diagnostic.ui.wiring

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.autoexpert.diagnostic.AppContainer
import com.autoexpert.diagnostic.ui.LocalLang
import com.autoexpert.diagnostic.ui.Routes
import com.autoexpert.diagnostic.ui.components.AppScaffold
import com.autoexpert.diagnostic.ui.components.Banner
import com.autoexpert.diagnostic.ui.components.BannerKind
import com.autoexpert.diagnostic.ui.components.EmptyState
import com.autoexpert.diagnostic.ui.components.ScreenColumn
import com.autoexpert.diagnostic.ui.components.SectionCard
import com.autoexpert.diagnostic.ui.tr
import com.autoexpert.wiring.DataStatus
import com.autoexpert.wiring.WiringSearch

@Composable
fun WiringSearchScreen(container: AppContainer, go: (String) -> Unit, back: () -> Unit) {
    val lib by container.wiring.library.collectAsState()
    val lang = LocalLang.current
    var q by rememberSaveable { mutableStateOf("") }
    val hits = remember(lib, q, lang) { WiringSearch.search(lib, q, lang) }
    AppScaffold(tr("Recherche câblage", "Wiring search", "بحث الأسلاك"), back) { pad ->
        ScreenColumn(pad) {
            OutlinedTextField(
                q, { q = it }, singleLine = true,
                label = { Text(tr("Ex. : Golf 4 1.9 TDI 90 CV, débitmètre, P0100, T5/3, DQ200", "E.g. Golf 4 1.9 TDI 90 hp, MAF, P0100, T5/3, DQ200", "مثال: Golf 4 1.9 TDI")) },
                modifier = Modifier.fillMaxWidth().testTag("wiring_search_field"),
            )
            if (q.isBlank()) {
                Text(tr("Recherche par marque, modèle, année, code moteur, cylindrée, puissance (kW ou ch), type de boîte, composant, référence, code défaut, connecteur ou broche (« pin 3 », « broche 3 », « T5/3 »).",
                    "Search by make, model, year, engine code, displacement, power (kW or hp), gearbox type, component, part number, DTC, connector or pin (\"pin 3\", \"T5/3\").",
                    "ابحث بالماركة، الطراز، المحرك، المكون، المرجع، الرمز، الموصل أو الطرف."), style = MaterialTheme.typography.bodySmall)
                return@ScreenColumn
            }
            if (hits.isEmpty()) { EmptyState(tr("Aucun résultat.", "No result.", "لا نتائج.")); NoManufacturerDiagram(); return@ScreenColumn }
            if (hits.all { it.status == DataStatus.GENERIC }) {
                Banner(tr("Résultats génériques uniquement : aucune donnée constructeur importée ne correspond à cette recherche.",
                    "Generic results only: no imported manufacturer data matches this search.", "نتائج عامة فقط."), BannerKind.WARNING)
                NoManufacturerDiagram()
            }
            SectionCard(tr("Résultats", "Results", "النتائج") + " (${hits.size})") {
                hits.forEach { h ->
                    val kind = when (h.kind) {
                        WiringSearch.Kind.COMPONENT -> tr("Composant", "Component", "مكون")
                        WiringSearch.Kind.REFERENCE -> tr("Référence", "Part number", "مرجع")
                        WiringSearch.Kind.CONNECTOR -> tr("Connecteur", "Connector", "موصل")
                        WiringSearch.Kind.PIN -> "PIN"
                        WiringSearch.Kind.DIAGRAM -> tr("Schéma", "Diagram", "مخطط")
                        WiringSearch.Kind.GEARBOX -> tr("Boîte", "Gearbox", "علبة")
                    }
                    ListRow(h.title, "$kind • ${h.detail}", h.status, {
                        when (h.kind) {
                            WiringSearch.Kind.COMPONENT -> go(Routes.wiringComponent(h.id))
                            WiringSearch.Kind.REFERENCE -> lib.references[h.id]?.let { go(Routes.wiringComponent(it.componentId)) }
                            WiringSearch.Kind.CONNECTOR -> go(Routes.wiringConnector(h.id))
                            WiringSearch.Kind.PIN -> go(Routes.wiringMeasure(h.id.substringBefore('#'), h.id.substringAfter('#')))
                            WiringSearch.Kind.DIAGRAM -> go(Routes.wiringDiagram(h.id))
                            WiringSearch.Kind.GEARBOX -> go(Routes.wiringGearbox(h.id))
                        }
                    })
                    HorizontalDivider()
                }
            }
        }
    }
}
