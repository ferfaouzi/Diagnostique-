package com.autoexpert.reports

import com.autoexpert.engine.Confidence
import com.autoexpert.engine.DiagnosticCase
import com.autoexpert.engine.DiagnosticResult
import com.autoexpert.engine.KnowledgeBase
import com.autoexpert.engine.SafetyLevel
import com.autoexpert.engine.Txt
import com.autoexpert.engine.VehicleProfile
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class LineStyle { TITLE, HEADING, TEXT, BULLET, SMALL, ALERT, OK }

data class ReportLine(val text: String, val style: LineStyle = LineStyle.TEXT)

data class ReportSection(val title: String, val lines: List<ReportLine>)

data class ReportDocument(val title: String, val subtitle: String, val sections: List<ReportSection>, val footer: String, val rtl: Boolean)

/** Live value shown in the report, only for data actually read from the vehicle. */
data class ReportLiveValue(val label: String, val value: String)

/** Builds the language-specific content of a diagnostic sheet (section 13 of the spec). */
class ReportBuilder(private val kb: KnowledgeBase, private val lang: String) {

    private fun t(fr: String, en: String, ar: String) = Txt(fr, en, ar).get(lang)
    private fun Txt.l() = get(lang)

    fun build(
        vehicle: VehicleProfile,
        vehicleLabel: String,
        case: DiagnosticCase,
        result: DiagnosticResult,
        liveValues: List<ReportLiveValue>,
        appVersion: String,
        createdAt: Long,
        aiExplanation: String? = null,
    ): ReportDocument {
        val date = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.FRANCE).format(Date(createdAt))
        val sections = mutableListOf<ReportSection>()

        sections += ReportSection(t("Véhicule", "Vehicle", "المركبة"), buildList {
            add(ReportLine(vehicleLabel.ifBlank { "${vehicle.make} ${vehicle.model}".trim().ifBlank { t("Non renseigné", "Not specified", "غير محدد") } }, LineStyle.HEADING))
            fun kv(k: String, v: Any?) { if (v != null && v.toString().isNotBlank()) add(ReportLine("$k : $v")) }
            kv(t("Marque", "Make", "الماركة"), vehicle.make)
            kv(t("Modèle", "Model", "الطراز"), vehicle.model)
            kv(t("Année", "Year", "السنة"), vehicle.year)
            kv(t("Carburant", "Fuel", "الوقود"), vehicle.fuel?.name)
            kv(t("Suralimentation", "Aspiration", "الشحن"), vehicle.aspiration?.name)
            kv(t("Injection", "Injection", "الحقن"), vehicle.injection.name.takeIf { it != "UNKNOWN" })
            kv(t("Code moteur", "Engine code", "رمز المحرك"), vehicle.engineCode)
            kv(t("Cylindrée (cm³)", "Displacement (cc)", "السعة"), vehicle.displacementCc)
            kv(t("Puissance (kW)", "Power (kW)", "القوة"), vehicle.powerKw)
            kv("VIN", vehicle.vin)
            kv(t("Kilométrage", "Mileage", "المسافة"), vehicle.mileageKm?.let { "$it km" })
        })

        sections += ReportSection(t("Symptômes déclarés", "Reported symptoms", "الأعراض المبلغ عنها"),
            case.symptoms.map { ReportLine(kb.symptoms[it]?.name?.l() ?: it, LineStyle.BULLET) } +
                case.answers.mapNotNull { (q, a) ->
                    val question = kb.questions[q] ?: return@mapNotNull null
                    val answer = question.answers.firstOrNull { it.id == a } ?: return@mapNotNull null
                    ReportLine("${question.text.l()} → ${answer.text.l()}", LineStyle.BULLET)
                }.ifEmpty { if (case.symptoms.isEmpty()) listOf(ReportLine(t("Aucun", "None", "لا يوجد"))) else emptyList() })

        sections += ReportSection(t("Codes défauts", "Trouble codes", "رموز الأعطال"),
            case.dtcs.map { c -> ReportLine("$c – ${kb.dtcs[c.uppercase()]?.description?.l() ?: t("description non disponible (code constructeur ou absent de la base)", "description not available", "الوصف غير متوفر")}", LineStyle.BULLET) }
                .ifEmpty { listOf(ReportLine(t("Aucun code saisi ou lu", "No code entered or read", "لا توجد رموز"))) })

        sections += ReportSection(t("Données OBD2 disponibles", "Available OBD2 data", "بيانات OBD2 المتوفرة"),
            liveValues.map { ReportLine("${it.label} : ${it.value}", LineStyle.BULLET) }.ifEmpty { listOf(ReportLine(t("Aucune donnée OBD2 lue pour ce diagnostic", "No OBD2 data read", "لم تُقرأ بيانات OBD2"))) } +
                result.liveFindings.map { ReportLine("⚠ " + it.rule.finding.l(), LineStyle.SMALL) })

        if (result.safetyAlerts.isNotEmpty()) {
            sections += ReportSection(t("Alertes de sécurité", "Safety alerts", "تنبيهات السلامة"),
                result.safetyAlerts.map { ReportLine((if (it.level == SafetyLevel.DO_NOT_DRIVE) "⛔ " else "⚠ ") + it.message.l(), LineStyle.ALERT) })
        }

        sections += ReportSection(t("Causes possibles classées", "Ranked possible causes", "الأسباب المحتملة مرتبة"), buildList {
            if (result.provisional) add(ReportLine(t("Diagnostic provisoire – mesures supplémentaires nécessaires", "Provisional diagnosis – further measurements needed", "تشخيص مؤقت – يلزم إجراء قياسات إضافية"), LineStyle.ALERT))
            add(ReportLine(t("Probabilités estimées à partir des indices saisis (poids d'expert) : ce ne sont pas des certitudes.", "Probabilities are estimates from the evidence entered (expert weights), not certainties.", "الاحتمالات تقديرية وليست مؤكدة."), LineStyle.SMALL))
            result.causes.forEachIndexed { i, c ->
                add(ReportLine("${i + 1}. ${c.fault.name.l()} – ${pct(c.probability)} – ${t("confiance", "confidence", "الثقة")} ${conf(c.confidence)}", LineStyle.HEADING))
                c.supporting.take(4).forEach { add(ReportLine("+ ${it.label.l()}", LineStyle.SMALL)) }
                c.contradicting.take(3).forEach { add(ReportLine("− ${it.label.l()}", LineStyle.SMALL)) }
                c.tests.forEach { tr ->
                    val status = when (tr.result) {
                        null -> t("à faire", "to do", "للتنفيذ")
                        true -> t("conforme", "pass", "مطابق")
                        false -> t("non conforme", "fail", "غير مطابق")
                    }
                    add(ReportLine("${t("Test", "Test", "اختبار")} : ${tr.test.name.l()} [$status]", LineStyle.BULLET))
                    add(ReportLine("${t("Attendu", "Expected", "المتوقع")} : ${tr.test.expected.l()}", LineStyle.SMALL))
                    tr.conclusion?.let { add(ReportLine("${t("Conclusion", "Conclusion", "الخلاصة")} : ${it.l()}", LineStyle.SMALL)) }
                }
            }
            add(ReportLine("${t("Cause non répertoriée", "Uncovered cause", "سبب غير مدرج")} : ${pct(result.residualProbability)}", LineStyle.SMALL))
        })

        val top = result.causes.firstOrNull()
        sections += ReportSection(t("Réparation recommandée", "Recommended repair", "الإصلاح الموصى به"), buildList {
            val repair = top?.fault?.repair?.let { kb.repairs[it] }
            if (top == null) add(ReportLine(t("Aucune cause identifiée avec les éléments fournis.", "No cause identified.", "لم يتم تحديد سبب.")))
            else if (result.provisional || !top.confirmed) add(ReportLine(t("Ne pas remplacer de pièce avant d'avoir confirmé la cause par les tests ci-dessus.", "Do not replace parts before confirming the cause with the tests above.", "لا تستبدل القطع قبل تأكيد السبب."), LineStyle.ALERT))
            if (repair != null) {
                add(ReportLine(repair.name.l(), LineStyle.HEADING))
                repair.steps.forEach { add(ReportLine(it.l(), LineStyle.BULLET)) }
                repair.verification.forEach { add(ReportLine(it.l(), LineStyle.SMALL)) }
            }
        })

        val precautions = (top?.fault?.repair?.let { kb.repairs[it]?.safety }.orEmpty() + listOfNotNull(top?.fault?.safetyNote)).map { it.l() } +
            t("Aucune réparation n'est garantie sans vérification. Respecter les procédures constructeur.", "No repair is guaranteed without verification. Follow manufacturer procedures.", "لا يوجد إصلاح مضمون دون تحقق.")
        sections += ReportSection(t("Précautions de sécurité", "Safety precautions", "احتياطات السلامة"), precautions.map { ReportLine(it, LineStyle.BULLET) })

        aiExplanation?.takeIf { it.isNotBlank() }?.let {
            sections += ReportSection(t("Explication du modèle IA local (indicative)", "Local AI model explanation (indicative)", "شرح نموذج الذكاء الاصطناعي المحلي"),
                listOf(ReportLine(it, LineStyle.TEXT)))
        }

        return ReportDocument(
            title = t("Fiche de diagnostic", "Diagnostic report", "تقرير التشخيص"),
            subtitle = "Auto Expert Diagnostic AI – $date",
            sections = sections,
            footer = t("Rapport généré hors ligne par Auto Expert Diagnostic AI v$appVersion. Estimations à confirmer par des mesures.",
                "Generated offline by Auto Expert Diagnostic AI v$appVersion. Estimates to be confirmed by measurements.",
                "تم إنشاؤه دون اتصال بواسطة Auto Expert Diagnostic AI v$appVersion."),
            rtl = lang == "ar",
        )
    }

    private fun pct(p: Double) = "%.0f %%".format(Locale.US, p * 100)
    private fun conf(c: Confidence) = when (c) {
        Confidence.HIGH -> t("élevée", "high", "عالية")
        Confidence.MEDIUM -> t("moyenne", "medium", "متوسطة")
        Confidence.LOW -> t("faible", "low", "منخفضة")
    }
}
