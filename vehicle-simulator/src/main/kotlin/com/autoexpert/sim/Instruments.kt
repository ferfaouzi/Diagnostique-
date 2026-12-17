package com.autoexpert.sim

import com.autoexpert.engine.Txt
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.sin

enum class MeterMode { DC_VOLTS, OHMS, CONTINUITY, AMPS_CLAMP }

/** Reading of the virtual multimeter. `display` is what the screen shows; `value` is null for OL / refused. */
data class MeterReading(val display: String, val value: Double?, val unit: String, val note: Txt? = null, val beep: Boolean = false)

/** Pedagogical multimeter: it only measures the SIMULATED circuit. */
object VirtualMultimeter {
    private val POWERED = Txt(
        "Mesure refusée : on ne mesure jamais une résistance sur un circuit alimenté. Débranchez la batterie (ou le connecteur) puis recommencez.",
        "Measurement refused: never measure resistance on a powered circuit. Disconnect the battery (or the connector) and retry.",
        "مرفوض: لا تقس المقاومة على دائرة متصلة بالتيار.",
    )

    fun measure(s: Scenario, state: SimState, fault: String?, mode: MeterMode, red: String?, black: String?, clampOn: String? = null): MeterReading {
        when (mode) {
            MeterMode.AMPS_CLAMP -> {
                val id = clampOn ?: return MeterReading("----", null, "A", Txt("Placez la pince autour d'un fil ou d'un élément.", "Clamp a wire or element.", "ضع الملقط."))
                val i = abs(s.solve(state, fault).current(id))
                return MeterReading(fmt(i, if (i < 10) 2 else 0) + " A", i, "A")
            }
            else -> Unit
        }
        if (red == null || black == null) return MeterReading("----", null, unitOf(mode), Txt("Placez la pointe rouge et la pointe noire.", "Place the red and the black probe.", "ضع المسبارين."))
        return when (mode) {
            MeterMode.DC_VOLTS -> {
                val sol = s.solve(state, fault)
                val v = sol.v(red) - sol.v(black)
                MeterReading(fmt(v, if (abs(v) < 1) 3 else 2) + " V", v, "V")
            }
            MeterMode.OHMS, MeterMode.CONTINUITY -> {
                if (state.batteryConnected && isPowered(s, state, fault)) return MeterReading("----", null, unitOf(mode), POWERED)
                val ohms = Solver.resistance(s.netlist(state, fault), red, black)
                if (ohms > 40e6) return MeterReading("OL", null, "Ω")
                val beep = mode == MeterMode.CONTINUITY && ohms < 30
                MeterReading(
                    when {
                        ohms >= 1e6 -> fmt(ohms / 1e6, 2) + " MΩ"
                        ohms >= 1e3 -> fmt(ohms / 1e3, 2) + " kΩ"
                        else -> fmt(ohms, if (ohms < 10) 2 else 1) + " Ω"
                    }, ohms, "Ω", beep = beep,
                )
            }
            MeterMode.AMPS_CLAMP -> error("handled above")
        }
    }

    /** True when any source of the simulated circuit is active. */
    fun isPowered(s: Scenario, state: SimState, fault: String?): Boolean =
        s.netlist(state, fault).elements.any { it is Element.Source }

    private fun unitOf(m: MeterMode) = when (m) { MeterMode.DC_VOLTS -> "V"; MeterMode.AMPS_CLAMP -> "A"; else -> "Ω" }
    private fun fmt(v: Double, d: Int) = "%.${d}f".format(v)
}

// ------------------------------------------------------------------------------------------------
// Oscilloscope
// ------------------------------------------------------------------------------------------------

/** Typical waveforms for training. Shapes and amplitudes are typical orders of magnitude, NOT manufacturer values. */
enum class ScopeSignal(val title: Txt, val unitHint: String) {
    CKP_INDUCTIVE(Txt("Capteur vilebrequin inductif", "Inductive crankshaft sensor", "حساس العمود المرفقي الحثي"), "V"),
    CMP_HALL(Txt("Capteur arbre à cames à effet Hall", "Hall-effect camshaft sensor", "حساس الكامات هول"), "V"),
    INJECTOR(Txt("Commande d'injecteur (côté masse)", "Injector control (ground side)", "أمر الحاقن"), "V"),
    LAMBDA(Txt("Sonde lambda binaire amont", "Upstream switching O2 sensor", "حساس الأكسجين"), "V"),
    IGNITION_PRIMARY(Txt("Primaire de bobine d'allumage", "Ignition coil primary", "ابتدائي الملف"), "V"),
    ALTERNATOR_RIPPLE(Txt("Ondulation de l'alternateur (couplage AC)", "Alternator ripple (AC coupling)", "تموج المولد"), "V"),
    CAN_BUS(Txt("Bus CAN (CAN-H et CAN-L)", "CAN bus (CAN-H and CAN-L)", "ناقل CAN"), "V"),
}

data class ScopeFault(val id: String, val name: Txt, val explanation: Txt)

data class Trace(val name: Txt, val samples: FloatArray)

data class Capture(
    val signal: ScopeSignal,
    val traces: List<Trace>,
    val durationMs: Double,
    val vMin: Double,
    val vMax: Double,
    val frequencyHz: Double?,
    val comment: Txt,
)

object VirtualScope {
    private fun t(fr: String, en: String, ar: String = "") = Txt(fr, en, ar)

    val FAULTS: Map<ScopeSignal, List<ScopeFault>> = mapOf(
        ScopeSignal.CKP_INDUCTIVE to listOf(
            ScopeFault("air_gap", t("Entrefer trop grand / cible encrassée", "Excessive air gap / dirty target", "فجوة كبيرة"), t("Amplitude très faible : le calculateur peut perdre le régime au démarrage.", "Very low amplitude: the ECU may lose the engine speed when cranking.", "سعة ضعيفة.")),
            ScopeFault("damaged_tooth", t("Dent de cible endommagée", "Damaged target tooth", "سن تالف"), t("Une impulsion manque ou est déformée en plus de la référence : synchronisation perturbée.", "One pulse is missing or distorted besides the reference gap: synchronisation disturbed.", "نبضة مفقودة.")),
        ),
        ScopeSignal.CMP_HALL to listOf(
            ScopeFault("no_signal", t("Pas de signal (alimentation ou capteur)", "No signal (supply or sensor)", "لا إشارة"), t("Ligne plate : vérifier alimentation, masse et signal au connecteur.", "Flat line: check supply, ground and signal at the connector.", "خط مستقيم.")),
            ScopeFault("low_high", t("Niveau haut insuffisant (masse résistante)", "Insufficient high level (resistive ground)", "مستوى منخفض"), t("Le niveau bas ne descend pas à 0 V : masse du capteur résistante.", "The low level does not reach 0 V: resistive sensor ground.", "المستوى لا يصل للصفر.")),
        ),
        ScopeSignal.INJECTOR to listOf(
            ScopeFault("open_coil", t("Bobine coupée", "Open winding", "ملف مقطوع"), t("La tension reste à + batterie : pas de courant, donc ni chute ni pic de coupure.", "Voltage stays at battery +: no current, so no drop and no turn-off spike.", "لا ذروة.")),
            ScopeFault("shorted_turns", t("Spires en court-circuit", "Shorted turns", "لفات في قصر"), t("Pic de coupure nettement plus faible que sur les autres injecteurs.", "Turn-off spike much lower than on the other injectors.", "ذروة ضعيفة.")),
        ),
        ScopeSignal.LAMBDA to listOf(
            ScopeFault("lean", t("Mélange pauvre / prise d'air", "Lean mixture / air leak", "خليط فقير"), t("Signal bloqué en bas (≈ 0,1 V) : le calculateur ne parvient pas à enrichir.", "Signal stuck low (≈ 0.1 V): the ECU cannot enrich enough.", "إشارة منخفضة.")),
            ScopeFault("lazy", t("Sonde paresseuse (vieillie)", "Lazy (aged) sensor", "حساس بطيء"), t("Basculements lents et amplitude réduite.", "Slow switching and reduced amplitude.", "تبديل بطيء.")),
        ),
        ScopeSignal.IGNITION_PRIMARY to listOf(
            ScopeFault("high_secondary", t("Résistance secondaire élevée (bougie/fil)", "High secondary resistance (plug/lead)", "مقاومة ثانوية"), t("Pic d'allumage plus haut et durée d'étincelle plus courte.", "Higher firing spike and shorter spark duration.", "ذروة أعلى.")),
        ),
        ScopeSignal.ALTERNATOR_RIPPLE to listOf(
            ScopeFault("diode", t("Diode du pont redresseur défectueuse", "Faulty rectifier diode", "ديود معطوب"), t("Une bosse sur trois manque ou s'affaisse régulièrement, ondulation plus forte.", "One hump out of three regularly missing or sagging, larger ripple.", "تموج أكبر.")),
        ),
        ScopeSignal.CAN_BUS to listOf(
            ScopeFault("h_short_gnd", t("CAN-H en court-circuit à la masse", "CAN-H shorted to ground", "CAN-H في قصر"), t("CAN-H reste à 0 V : communication impossible.", "CAN-H stays at 0 V: no communication.", "CAN-H صفر.")),
        ),
    )

    /** Generates a capture of [durationMs] at engine [rpm]. Same inputs → same output (pseudo-noise is deterministic). */
    fun capture(signal: ScopeSignal, rpm: Int, fault: String?, durationMs: Double = 40.0, points: Int = 800): Capture {
        val dt = durationMs / 1000.0 / points
        val rev = 60.0 / rpm.coerceIn(100, 8000) // s per crank revolution
        fun noise(i: Int) = (((i * 1103515245L + 12345L) ushr 16) % 1000) / 1000.0 - 0.5
        val traces: List<Trace>
        var comment = t("Forme d'onde typique simulée (valeurs indicatives, non constructeur).", "Simulated typical waveform (indicative values, not manufacturer).", "شكل موجة نموذجي.")
        when (signal) {
            ScopeSignal.CKP_INDUCTIVE -> {
                val teeth = 60
                val amp = (rpm / 1000.0 * 6.0).coerceIn(0.5, 40.0) * if (fault == "air_gap") 0.15 else 1.0
                traces = listOf(Trace(signal.title, FloatArray(points) { i ->
                    val tt = i * dt
                    val pos = (tt / rev * teeth) % teeth
                    val tooth = floor(pos).toInt()
                    val phase = pos - tooth
                    val missing = tooth >= teeth - 2 || (fault == "damaged_tooth" && tooth == 20)
                    (if (missing) 0.0 else amp * sin(2 * PI * phase) + noise(i) * 0.05).toFloat()
                }))
            }
            ScopeSignal.CMP_HALL -> {
                val low = if (fault == "low_high") 1.4 else 0.1
                traces = listOf(Trace(signal.title, FloatArray(points) { i ->
                    if (fault == "no_signal") return@FloatArray 0.02f
                    val pos = (i * dt / (2 * rev)) % 1.0
                    (if (pos < 0.5) 5.0 else low).toFloat()
                }))
            }
            ScopeSignal.INJECTOR -> {
                val period = 2 * rev
                val pulse = 0.0035
                traces = listOf(Trace(signal.title, FloatArray(points) { i ->
                    val tt = (i * dt) % period
                    val v = when {
                        fault == "open_coil" -> 13.8
                        tt < pulse -> 0.3
                        tt < pulse + 0.0012 -> { val k = (tt - pulse) / 0.0012; val peak = if (fault == "shorted_turns") 28.0 else 65.0; 13.8 + (peak - 13.8) * exp(-k * 5) }
                        else -> 13.8
                    }
                    (v + noise(i) * 0.1).toFloat()
                }))
            }
            ScopeSignal.LAMBDA -> {
                traces = listOf(Trace(signal.title, FloatArray(points) { i ->
                    val tt = i * dt
                    val v = when (fault) {
                        "lean" -> 0.08 + noise(i) * 0.02
                        "lazy" -> 0.45 + 0.2 * sin(2 * PI * tt * 0.4)
                        else -> 0.45 + 0.4 * Math.tanh(4 * sin(2 * PI * tt * 1.2))
                    }
                    v.toFloat()
                }))
                comment = t("Signal lent : utilisez une base de temps de plusieurs secondes. Forme typique simulée.", "Slow signal: use a time base of several seconds. Simulated typical shape.", "إشارة بطيئة.")
            }
            ScopeSignal.IGNITION_PRIMARY -> {
                val period = 2 * rev / 4 * 4
                traces = listOf(Trace(signal.title, FloatArray(points) { i ->
                    val tt = (i * dt) % period
                    val dwellStart = period - 0.004
                    val spark = if (fault == "high_secondary") 0.0008 else 0.0015
                    val peak = if (fault == "high_secondary") 420.0 else 320.0
                    val v = when {
                        tt >= dwellStart -> 1.0
                        tt < 0.00005 -> peak
                        tt < spark -> 40.0
                        tt < spark + 0.0006 -> 13.8 + 18 * sin(2 * PI * (tt - spark) * 6000) * exp(-(tt - spark) * 6000)
                        else -> 13.8
                    }
                    v.toFloat()
                }))
            }
            ScopeSignal.ALTERNATOR_RIPPLE -> {
                val f = rpm / 60.0 * 2.5 * 6 * 6 / 6 // ripple frequency, pulley ratio 2.5, 6 pole pairs folded
                traces = listOf(Trace(signal.title, FloatArray(points) { i ->
                    val tt = i * dt
                    val ph = (tt * f) % 3.0
                    val hump = abs(sin(PI * (ph % 1.0)))
                    val v = if (fault == "diode" && ph >= 2.0) hump * 0.05 - 0.25 else hump * 0.15 - 0.05
                    v.toFloat()
                }))
            }
            ScopeSignal.CAN_BUS -> {
                val bit = 2e-6 // 500 kbit/s
                fun dominant(i: Int): Boolean { val b = ((i * dt) / bit).toInt(); return ((b * 7919) % 13) < 6 }
                traces = listOf(
                    Trace(Txt("CAN-H"), FloatArray(points) { i -> if (fault == "h_short_gnd") 0f else (if (dominant(i)) 3.5f else 2.5f) }),
                    Trace(Txt("CAN-L"), FloatArray(points) { i -> if (fault == "h_short_gnd") 0.2f else (if (dominant(i)) 1.5f else 2.5f) }),
                )
            }
        }
        val all = traces.flatMap { tr -> tr.samples.asList() }
        val vMin = all.min().toDouble()
        val vMax = all.max().toDouble()
        return Capture(signal, traces, durationMs, vMin, vMax, frequency(traces.first().samples, dt), comment)
    }

    /** Frequency by counting rising crossings of the mid level. */
    fun frequency(samples: FloatArray, dt: Double): Double? {
        val mn = samples.min(); val mx = samples.max()
        if (mx - mn < 0.2f) return null
        val mid = (mn + mx) / 2
        val crossings = mutableListOf<Int>()
        for (i in 1 until samples.size) if (samples[i - 1] < mid && samples[i] >= mid) crossings += i
        if (crossings.size < 2) return null
        val avg = (crossings.last() - crossings.first()).toDouble() / (crossings.size - 1)
        return 1.0 / (avg * dt)
    }
}
