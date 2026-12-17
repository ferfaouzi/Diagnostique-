package com.autoexpert.diagnostic

import android.app.Application
import com.autoexpert.ai.LlmExplainer
import com.autoexpert.ai.LocalModels
import com.autoexpert.ai.VisionAnalyzer
import com.autoexpert.db.AppDatabase
import com.autoexpert.db.KnowledgeRepository
import com.autoexpert.db.wiring.WiringDatabase
import com.autoexpert.db.wiring.WiringRepository
import com.autoexpert.diagnostic.core.WiringDocuments
import com.autoexpert.diagnostic.core.DiagnosisController
import com.autoexpert.diagnostic.core.SettingsStore
import com.autoexpert.diagnostic.obd.ObdManager
import com.autoexpert.electrical.ProcedureRunner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

/** Manual dependency container: everything is local, nothing talks to a server. */
class AppContainer(app: Application) {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val db = AppDatabase.build(app)
    val knowledge = KnowledgeRepository(db)
    val settings = SettingsStore(app)
    val obd = ObdManager(app, db, scope)
    val diagnosis = DiagnosisController(knowledge.knowledgeBase, db, scope, ProcedureRunner.FINDING_LABELS.mapKeys { "meas:${it.key}" })
    val backup = com.autoexpert.diagnostic.core.BackupService(db, knowledge)
    val models = LocalModels(app)
    val llm = LlmExplainer(app)
    val vision = VisionAnalyzer(app)
    val ready = MutableStateFlow(false)
    val initError = MutableStateFlow<String?>(null)

    // "Schémas & câblage" module: separate database, loaded independently of the diagnostic base.
    val wiringDb = WiringDatabase.build(app)
    val wiring = WiringRepository(wiringDb)
    val wiringDocs = WiringDocuments(app, wiring)
    val wiringReady = MutableStateFlow(false)
    val wiringError = MutableStateFlow<String?>(null)
    /** Version and ECU type typed in the wiring module, used for exact vehicle matching. */
    val wiringVersion = MutableStateFlow("")
    val wiringEcuType = MutableStateFlow("")

    /** Virtual workshop: current training work order (simulation only, never real data). */
    val workOrder = MutableStateFlow<com.autoexpert.sim.WorkOrder?>(null)

    init {
        scope.launch {
            try {
                knowledge.initialize { app.assets.open("knowledge/base_pack.json").bufferedReader().use { it.readText() } }
            } catch (e: Exception) {
                initError.value = e.message ?: e.toString()
            }
            ready.value = true
        }
        scope.launch {
            try {
                wiring.initialize { app.assets.open("wiring/generic_wiring.json").bufferedReader().use { it.readText() } }
            } catch (e: Exception) {
                wiringError.value = e.message ?: e.toString()
            }
            wiringReady.value = true
        }
    }
}

class AutoExpertApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
