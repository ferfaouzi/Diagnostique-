package com.autoexpert.diagnostic.core

import com.autoexpert.db.AppDatabase
import com.autoexpert.db.DiagnosticSessionEntity
import com.autoexpert.engine.DiagnosticCase
import com.autoexpert.engine.DiagnosticEngine
import com.autoexpert.engine.DiagnosticResult
import com.autoexpert.engine.KnowledgeBase
import com.autoexpert.engine.Txt
import com.autoexpert.engine.VehicleProfile
import com.autoexpert.io.BackupCause
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/** The diagnosis in progress, shared by the manual, quick, OBD and electrical screens. */
class DiagnosisController(
    private val kbFlow: StateFlow<KnowledgeBase>,
    private val db: AppDatabase,
    scope: CoroutineScope,
    private val extraLabels: Map<String, Txt>,
) {
    data class State(
        val case: DiagnosticCase = DiagnosticCase(),
        val vehicleId: Long? = null,
        val vehicleLabel: String = "",
        val origin: String = "MANUAL",
        val result: DiagnosticResult? = null,
        val savedSessionId: Long? = null,
        val liveLabels: Map<String, String> = emptyMap(),
        val aiExplanation: String? = null,
    )

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()
    private val json = Json { encodeDefaults = false }

    init {
        combine(kbFlow, _state.map { it.case }.distinctUntilChanged()) { kb, case -> case to DiagnosticEngine(kb, extraLabels).evaluate(case) }
            .flowOn(Dispatchers.Default)
            .onEach { (case, r) -> _state.update { if (it.case == case) it.copy(result = r) else it } }
            .launchIn(scope)
    }

    private fun mutate(f: (DiagnosticCase) -> DiagnosticCase) = _state.update { it.copy(case = f(it.case), savedSessionId = null, aiExplanation = null) }

    fun start(vehicle: VehicleProfile, vehicleId: Long?, label: String, origin: String) {
        _state.value = State(case = DiagnosticCase(vehicle = vehicle), vehicleId = vehicleId, vehicleLabel = label, origin = origin)
    }

    fun setVehicle(vehicle: VehicleProfile, vehicleId: Long?, label: String) = _state.update { it.copy(case = it.case.copy(vehicle = vehicle), vehicleId = vehicleId, vehicleLabel = label) }
    fun toggleSymptom(id: String) = mutate { c -> c.copy(symptoms = if (id in c.symptoms) c.symptoms - id else c.symptoms + id) }
    fun setPrimarySymptom(id: String) = mutate { c -> c.copy(symptoms = listOf(id) + (c.symptoms - id)) }
    fun answer(questionId: String, answerId: String?) = mutate { c -> c.copy(answers = if (answerId == null) c.answers - questionId else c.answers + (questionId to answerId)) }
    fun addDtc(code: String) = mutate { c -> if (code.uppercase() in c.dtcs) c else c.copy(dtcs = c.dtcs + code.uppercase()) }
    fun removeDtc(code: String) = mutate { c -> c.copy(dtcs = c.dtcs - code) }
    fun setTestResult(testId: String, passed: Boolean?) = mutate { c -> c.copy(testResults = if (passed == null) c.testResults - testId else c.testResults + (testId to passed)) }
    fun addMeasurements(findings: Set<String>) = mutate { c -> c.copy(measurements = c.measurements + findings) }
    fun setLiveData(values: Map<String, Double>, labels: Map<String, String>) {
        _state.update { it.copy(case = it.case.copy(liveData = values), liveLabels = labels, savedSessionId = null) }
    }
    fun setAiExplanation(text: String?) = _state.update { it.copy(aiExplanation = text) }

    suspend fun save(notes: String = ""): Long {
        val s = _state.value
        val r = s.result ?: DiagnosticEngine(kbFlow.value, extraLabels).evaluate(s.case)
        val causes = r.causes.map { BackupCause(it.fault.id, it.fault.name.fr, it.probability, it.confidence.name) }
        val entity = DiagnosticSessionEntity(
            id = s.savedSessionId ?: 0,
            vehicleId = s.vehicleId,
            createdAt = System.currentTimeMillis(),
            mileageKm = s.case.vehicle.mileageKm,
            caseJson = json.encodeToString(DiagnosticCase.serializer(), s.case),
            causesJson = json.encodeToString(ListSerializer(BackupCause.serializer()), causes),
            provisional = r.provisional,
            origin = s.origin,
            notes = notes,
        )
        val id = db.sessions().upsertDiagnostic(entity).let { if (it > 0) it else entity.id }
        _state.update { it.copy(savedSessionId = id) }
        return id
    }

    fun load(entity: DiagnosticSessionEntity, label: String) {
        val case = runCatching { json.decodeFromString(DiagnosticCase.serializer(), entity.caseJson) }.getOrDefault(DiagnosticCase())
        _state.value = State(case = case, vehicleId = entity.vehicleId, vehicleLabel = label, origin = entity.origin, savedSessionId = entity.id)
    }

    companion object {
        val JSON = Json { ignoreUnknownKeys = true; encodeDefaults = false }
        fun decodeCase(text: String): DiagnosticCase? = runCatching { JSON.decodeFromString(DiagnosticCase.serializer(), text) }.getOrNull()
        fun decodeCauses(text: String): List<BackupCause> = runCatching { JSON.decodeFromString(ListSerializer(BackupCause.serializer()), text) }.getOrDefault(emptyList())
    }
}
