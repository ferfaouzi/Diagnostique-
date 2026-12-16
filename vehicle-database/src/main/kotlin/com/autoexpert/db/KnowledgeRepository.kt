package com.autoexpert.db

import com.autoexpert.engine.FaultKind
import com.autoexpert.engine.KnowledgeBase
import com.autoexpert.engine.KnowledgeJson
import com.autoexpert.engine.KnowledgePack
import com.autoexpert.io.PackImportResult
import com.autoexpert.io.PackValidator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json

/**
 * Installs knowledge packs (bundled and imported) into SQLite and exposes the merged
 * [KnowledgeBase] used by the diagnostic engine. Works fully offline.
 */
class KnowledgeRepository(private val db: AppDatabase, private val clock: () -> Long = System::currentTimeMillis) {

    private val _kb = MutableStateFlow(KnowledgeBase.EMPTY)
    val knowledgeBase: StateFlow<KnowledgeBase> = _kb
    private val mutex = Mutex()
    private val json = Json { encodeDefaults = false }

    /** Installs or upgrades the bundled pack, then loads every pack. */
    suspend fun initialize(bundledPackJson: () -> String) = mutex.withLock {
        val dao = db.knowledge()
        val bundled = KnowledgeJson.decodePack(bundledPackJson())
        val installed = dao.pack(bundled.packId)
        if (installed == null || installed.version < bundled.version || dao.dtcCount() == 0) {
            install(bundled, KnowledgeJson.encodePack(bundled), "bundled")
        }
        if (db.vehicles().manufacturers().isEmpty()) {
            db.vehicles().insertManufacturers(DEFAULT_MANUFACTURERS.map { ManufacturerEntity(name = it.first, country = it.second) })
        }
        reload()
    }

    suspend fun reload() {
        val packs = db.knowledge().packs().mapNotNull { runCatching { KnowledgeJson.decodePack(it.json) }.getOrNull() }
        _kb.value = KnowledgeBase(packs)
    }

    /** Validates then installs a pack chosen by the user. Nothing is written if validation fails. */
    suspend fun importPack(text: String): PackImportResult = mutex.withLock {
        val result = PackValidator.parse(text, _kb.value)
        val pack = result.pack
        if (result.ok && pack != null) {
            val existing = db.knowledge().pack(pack.packId)
            if (existing?.source == "bundled") {
                return@withLock PackImportResult(null, result.issues + com.autoexpert.io.PackIssue(com.autoexpert.io.PackIssue.Level.ERROR, "Ce packId est réservé à la base intégrée"))
            }
            install(pack, text, "imported")
            reload()
        }
        result
    }

    suspend fun deletePack(packId: String) = mutex.withLock {
        val p = db.knowledge().pack(packId) ?: return@withLock
        if (p.source == "bundled") return@withLock
        db.knowledge().clearPackIndex(packId)
        db.knowledge().deletePack(packId)
        reload()
    }

    suspend fun importedPackJsons(): List<String> = db.knowledge().packs().filter { it.source == "imported" }.map { it.json }

    private suspend fun install(pack: KnowledgePack, raw: String, source: String) {
        val dao = db.knowledge()
        val id = pack.packId
        dao.upsertPack(KnowledgePackEntity(id, pack.version, pack.title.fr.ifBlank { pack.title.en }, source, clock(), raw))
        dao.replacePackIndex(
            packId = id,
            dtcs = pack.dtcs.map { DtcCodeEntity(it.code.uppercase(), it.description.fr, it.description.en, it.description.ar, it.system, it.scope.name, id) },
            causes = pack.faults.flatMap { f -> f.evidence.filter { it.evidence.startsWith("dtc:") && it.strength.lr > 1.0 }.map { DtcCauseEntity(it.evidence.removePrefix("dtc:"), f.id, it.strength.name, id) } },
            symptoms = pack.symptoms.map { SymptomEntity(it.id, it.name.fr, it.name.en, it.name.ar, it.category, id) },
            tests = pack.tests.map { DiagnosticTestEntity(it.id, it.name.fr, it.system, it.cost, id, json.encodeToString(com.autoexpert.engine.DiagnosticTest.serializer(), it)) },
            repairs = pack.repairs.map { RepairProcedureEntity(it.id, it.name.fr, it.difficulty, id, json.encodeToString(com.autoexpert.engine.RepairProcedure.serializer(), it)) },
            refs = pack.referenceValues.map { ReferenceValueEntity(it.id, it.name.fr, it.unit, it.min, it.max, it.scope.name, id, json.encodeToString(com.autoexpert.engine.ReferenceValue.serializer(), it)) },
            electrical = pack.faults.filter { it.kind == FaultKind.ELECTRICAL || it.kind == FaultKind.ELECTRONIC }
                .map { ElectricalFaultEntity(it.id, it.name.fr, it.system, it.frequency.name, id, json.encodeToString(com.autoexpert.engine.Fault.serializer(), it)) },
            mechanical = pack.faults.filter { it.kind == FaultKind.MECHANICAL || it.kind == FaultKind.HYDRAULIC }
                .map { MechanicalFaultEntity(it.id, it.name.fr, it.system, it.frequency.name, id, json.encodeToString(com.autoexpert.engine.Fault.serializer(), it)) },
            parts = pack.parts.map { PartEntity(it.id, it.name.fr, it.system, id) },
            rules = pack.liveRules.map { KnowledgeRuleEntity("live:" + it.id, "live", it.finding.fr, id, json.encodeToString(com.autoexpert.engine.LiveDataRule.serializer(), it)) } +
                pack.questions.map { KnowledgeRuleEntity("question:" + it.id, "question", it.text.fr, id, json.encodeToString(com.autoexpert.engine.Question.serializer(), it)) },
        )
    }

    companion object {
        /** Brand names only: no model or engine data is invented. */
        val DEFAULT_MANUFACTURERS = listOf(
            "Volkswagen" to "DE", "Audi" to "DE", "Seat" to "ES", "Skoda" to "CZ", "Peugeot" to "FR", "Citroën" to "FR", "DS" to "FR",
            "Renault" to "FR", "Dacia" to "RO", "Mercedes-Benz" to "DE", "BMW" to "DE", "Mini" to "GB", "Opel" to "DE", "Toyota" to "JP",
            "Nissan" to "JP", "Honda" to "JP", "Mazda" to "JP", "Mitsubishi" to "JP", "Suzuki" to "JP", "Hyundai" to "KR", "Kia" to "KR",
            "Ford" to "US", "Fiat" to "IT", "Alfa Romeo" to "IT", "Lancia" to "IT", "Volvo" to "SE", "Land Rover" to "GB", "Jeep" to "US",
            "Chevrolet" to "US", "Isuzu" to "JP", "Iveco" to "IT", "MAN" to "DE", "Porsche" to "DE", "Subaru" to "JP", "Tesla" to "US",
        )
    }
}
