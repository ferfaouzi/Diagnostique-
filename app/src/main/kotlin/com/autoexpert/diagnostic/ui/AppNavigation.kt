package com.autoexpert.diagnostic.ui

import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.autoexpert.diagnostic.AppContainer
import com.autoexpert.diagnostic.core.AppSettings
import com.autoexpert.diagnostic.ui.screens.CompareScreen
import com.autoexpert.diagnostic.ui.screens.DiagnosisSetupScreen
import com.autoexpert.diagnostic.ui.screens.DiagnosisWorkspaceScreen
import com.autoexpert.diagnostic.ui.screens.DtcSearchScreen
import com.autoexpert.diagnostic.ui.screens.ElectricalScreen
import com.autoexpert.diagnostic.ui.screens.FaultDetailScreen
import com.autoexpert.diagnostic.ui.screens.HistoryScreen
import com.autoexpert.diagnostic.ui.screens.HomeScreen
import com.autoexpert.diagnostic.ui.screens.LibraryScreen
import com.autoexpert.diagnostic.ui.screens.ObdScreen
import com.autoexpert.diagnostic.ui.screens.PacksScreen
import com.autoexpert.diagnostic.ui.screens.ProcedureScreen
import com.autoexpert.diagnostic.ui.screens.SectionScreen
import com.autoexpert.diagnostic.ui.screens.SettingsScreen
import com.autoexpert.diagnostic.ui.screens.TestDetailScreen
import com.autoexpert.diagnostic.ui.screens.VehicleEditScreen
import com.autoexpert.diagnostic.ui.screens.VehicleHistoryScreen
import com.autoexpert.diagnostic.ui.screens.VehiclesScreen
import com.autoexpert.diagnostic.ui.screens.VisualScreen
import com.autoexpert.diagnostic.ui.wiring.ComponentSheetScreen
import com.autoexpert.diagnostic.ui.wiring.ConnectorEditorScreen
import com.autoexpert.diagnostic.ui.wiring.ConnectorScreen
import com.autoexpert.diagnostic.ui.wiring.DiagramViewerScreen
import com.autoexpert.diagnostic.ui.wiring.GearboxScreen
import com.autoexpert.diagnostic.ui.wiring.MeasurementScreen
import com.autoexpert.diagnostic.ui.wiring.PhotoIdentifyScreen
import com.autoexpert.diagnostic.ui.wiring.WiringDocumentScreen
import com.autoexpert.diagnostic.ui.wiring.WiringDocumentsScreen
import com.autoexpert.diagnostic.ui.wiring.WiringHubScreen
import com.autoexpert.diagnostic.ui.wiring.WiringMenuScreen
import com.autoexpert.diagnostic.ui.wiring.WiringSearchScreen

object Routes {
    const val HOME = "home"
    const val VEHICLES = "vehicles"
    fun vehicleEdit(id: Long) = "vehicle_edit/$id"
    fun setup(mode: String) = "setup/$mode"
    const val WORKSPACE = "workspace"
    const val OBD = "obd"
    fun dtc(code: String = "") = "dtc?code=$code"
    const val ELECTRICAL = "electrical"
    fun procedure(id: String) = "procedure/$id"
    fun library(group: String) = "library/$group"
    fun section(id: String) = "section/$id"
    fun fault(id: String) = "fault/$id"
    fun test(id: String) = "test/$id"
    const val HISTORY = "history"
    fun vehicleHistory(id: Long) = "vehicle_history/$id"
    fun compare(kind: String, a: Long, b: Long) = "compare/$kind/$a/$b"
    const val SETTINGS = "settings"
    const val VISUAL = "visual"
    const val PACKS = "packs"

    // "Schémas & câblage" module
    const val WIRING = "wiring"
    private fun enc(s: String) = android.net.Uri.encode(s)
    fun wiringMenu(menu: String) = "wiring_menu/${enc(menu)}"
    fun wiringComponent(id: String) = "wiring_component/${enc(id)}"
    fun wiringConnector(id: String) = "wiring_connector/${enc(id)}"
    fun wiringDiagram(id: String) = "wiring_diagram/${enc(id)}"
    fun wiringGearbox(id: String) = "wiring_gearbox/${enc(id)}"
    fun wiringMeasure(connector: String = "", pin: String = "") = "wiring_measure?c=${enc(connector)}&p=${enc(pin)}"
    fun wiringDoc(id: String) = "wiring_doc/${enc(id)}"
    fun wiringEditor(component: String = "", connector: String = "") = "wiring_editor?component=${enc(component)}&connector=${enc(connector)}"
    const val WIRING_SEARCH = "wiring_search"
    const val WIRING_DOCS = "wiring_docs"
    const val WIRING_PHOTO = "wiring_photo"

    // Atelier virtuel (simulation)
    const val SIM = "sim"
    fun simCircuit(id: String, order: Boolean) = "sim_circuit/${enc(id)}?order=$order"
    const val SIM_SCOPE = "sim_scope"
}

@Composable
fun AppNavigation(container: AppContainer, settings: AppSettings) {
    val nav = rememberNavController()
    val back: () -> Unit = { nav.popBackStack() }
    val go: (String) -> Unit = { nav.navigate(it) }
    NavHost(nav, startDestination = Routes.HOME) {
        composable(Routes.HOME) { HomeScreen(container, settings, go) }
        composable(Routes.VEHICLES) { VehiclesScreen(container, settings, go, back) }
        composable("vehicle_edit/{id}", listOf(navArgument("id") { type = NavType.LongType })) {
            VehicleEditScreen(container, it.arguments?.getLong("id") ?: 0L, back)
        }
        composable("setup/{mode}") { DiagnosisSetupScreen(container, settings, it.arguments?.getString("mode") ?: "manual", go, back) }
        composable(Routes.WORKSPACE) { DiagnosisWorkspaceScreen(container, go, back) }
        composable(Routes.OBD) { ObdScreen(container, settings, go, back) }
        composable("dtc?code={code}", listOf(navArgument("code") { type = NavType.StringType; defaultValue = "" })) {
            DtcSearchScreen(container, settings, it.arguments?.getString("code").orEmpty(), go, back)
        }
        composable(Routes.ELECTRICAL) { ElectricalScreen(container, settings, go, back) }
        composable("procedure/{id}") { ProcedureScreen(container, settings, it.arguments?.getString("id").orEmpty(), go, back) }
        composable("library/{group}") { LibraryScreen(container, settings, it.arguments?.getString("group") ?: "all", go, back) }
        composable("section/{id}") { SectionScreen(container, it.arguments?.getString("id").orEmpty(), go, back) }
        composable("fault/{id}") { FaultDetailScreen(container, it.arguments?.getString("id").orEmpty(), go, back) }
        composable("test/{id}") { TestDetailScreen(container, it.arguments?.getString("id").orEmpty(), back) }
        composable(Routes.HISTORY) { HistoryScreen(container, go, back) }
        composable("vehicle_history/{id}", listOf(navArgument("id") { type = NavType.LongType })) {
            VehicleHistoryScreen(container, it.arguments?.getLong("id") ?: 0L, go, back)
        }
        composable(
            "compare/{kind}/{a}/{b}",
            listOf(navArgument("a") { type = NavType.LongType }, navArgument("b") { type = NavType.LongType }),
        ) {
            CompareScreen(container, it.arguments?.getString("kind") ?: "diag", it.arguments?.getLong("a") ?: 0, it.arguments?.getLong("b") ?: 0, back)
        }
        composable(Routes.SETTINGS) { SettingsScreen(container, settings, go, back) }
        composable(Routes.VISUAL) { VisualScreen(container, settings, go, back) }
        composable(Routes.PACKS) { PacksScreen(container, back) }

        // ---- Schémas & câblage ----
        composable(Routes.WIRING) { WiringHubScreen(container, settings, go, back) }
        composable("wiring_menu/{menu}") { WiringMenuScreen(container, settings, it.arguments?.getString("menu").orEmpty(), go, back) }
        composable("wiring_component/{id}") { ComponentSheetScreen(container, settings, it.arguments?.getString("id").orEmpty(), go, back) }
        composable("wiring_connector/{id}") { ConnectorScreen(container, it.arguments?.getString("id").orEmpty(), go, back) }
        composable("wiring_diagram/{id}") { DiagramViewerScreen(container, it.arguments?.getString("id").orEmpty(), go, back) }
        composable("wiring_gearbox/{id}") { GearboxScreen(container, settings, it.arguments?.getString("id").orEmpty(), go, back) }
        composable(
            "wiring_measure?c={c}&p={p}",
            listOf(navArgument("c") { type = NavType.StringType; defaultValue = "" }, navArgument("p") { type = NavType.StringType; defaultValue = "" }),
        ) { MeasurementScreen(container, it.arguments?.getString("c").orEmpty(), it.arguments?.getString("p").orEmpty(), back) }
        composable("wiring_doc/{id}") { WiringDocumentScreen(container, it.arguments?.getString("id").orEmpty(), go, back) }
        composable(
            "wiring_editor?component={component}&connector={connector}",
            listOf(navArgument("component") { type = NavType.StringType; defaultValue = "" }, navArgument("connector") { type = NavType.StringType; defaultValue = "" }),
        ) { ConnectorEditorScreen(container, settings, it.arguments?.getString("component").orEmpty(), it.arguments?.getString("connector").orEmpty(), go, back) }
        composable(Routes.WIRING_SEARCH) { WiringSearchScreen(container, go, back) }
        composable(Routes.WIRING_DOCS) { WiringDocumentsScreen(container, settings, go, back) }
        composable(Routes.WIRING_PHOTO) { PhotoIdentifyScreen(container, settings, go, back) }

        // ---- Atelier virtuel ----
        composable(Routes.SIM) { com.autoexpert.diagnostic.ui.sim.SimHubScreen(container, go, back) }
        composable(
            "sim_circuit/{id}?order={order}",
            listOf(navArgument("order") { type = NavType.BoolType; defaultValue = false }),
        ) { com.autoexpert.diagnostic.ui.sim.CircuitScreen(container, it.arguments?.getString("id").orEmpty(), it.arguments?.getBoolean("order") ?: false, go, back) }
        composable(Routes.SIM_SCOPE) { com.autoexpert.diagnostic.ui.sim.ScopeScreen(back) }
    }
}
