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
    }
}
