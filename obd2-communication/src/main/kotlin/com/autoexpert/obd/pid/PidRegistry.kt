package com.autoexpert.obd.pid

/**
 * SAE J1979 / ISO 15031-5 service 01 parameter definitions with the standard scaling.
 * Each PID may produce one or more named channels (e.g. an O2 sensor PID gives a
 * voltage and a short-term trim). Keys are stable identifiers used by the diagnostic
 * rules ("RPM", "ECT", "LTFT1"...).
 */
data class Channel(val key: String, val nameFr: String, val nameEn: String, val nameAr: String, val unit: String, val min: Double, val max: Double)

data class ChannelValue(val channel: Channel, val value: Double)

class PidDefinition(
    val pid: Int,
    val bytes: Int,
    val channels: List<Channel>,
    private val decoder: (IntArray) -> List<Double?>,
) {
    /** Decodes raw data bytes (A, B, ...). Values that the PID marks as unused are dropped. */
    fun decode(data: IntArray): List<ChannelValue> {
        if (data.size < bytes) return emptyList()
        val values = decoder(data)
        return channels.zip(values).mapNotNull { (c, v) -> v?.let { ChannelValue(c, it) } }
    }
}

object PidRegistry {
    private fun ch(key: String, fr: String, en: String, ar: String, unit: String, min: Double, max: Double) =
        Channel(key, fr, en, ar, unit, min, max)

    private fun ab(d: IntArray) = d[0] * 256 + d[1]
    private fun cd(d: IntArray) = d[2] * 256 + d[3]
    private fun trim(x: Int) = (x - 128) * 100.0 / 128.0
    private fun pct(x: Int) = x * 100.0 / 255.0

    private val list = mutableListOf<PidDefinition>()
    private fun def(pid: Int, bytes: Int, vararg channels: Channel, decoder: (IntArray) -> List<Double?>) {
        list += PidDefinition(pid, bytes, channels.toList(), decoder)
    }

    init {
        def(0x04, 1, ch("LOAD", "Charge moteur calculée", "Calculated engine load", "حمل المحرك المحسوب", "%", 0.0, 100.0)) { listOf(pct(it[0])) }
        def(0x05, 1, ch("ECT", "Température liquide de refroidissement", "Coolant temperature", "حرارة سائل التبريد", "°C", -40.0, 215.0)) { listOf(it[0] - 40.0) }
        def(0x06, 1, ch("STFT1", "Correction court terme banc 1", "Short term fuel trim bank 1", "تصحيح الوقود القصير - البنك 1", "%", -100.0, 99.2)) { listOf(trim(it[0])) }
        def(0x07, 1, ch("LTFT1", "Correction long terme banc 1", "Long term fuel trim bank 1", "تصحيح الوقود الطويل - البنك 1", "%", -100.0, 99.2)) { listOf(trim(it[0])) }
        def(0x08, 1, ch("STFT2", "Correction court terme banc 2", "Short term fuel trim bank 2", "تصحيح الوقود القصير - البنك 2", "%", -100.0, 99.2)) { listOf(trim(it[0])) }
        def(0x09, 1, ch("LTFT2", "Correction long terme banc 2", "Long term fuel trim bank 2", "تصحيح الوقود الطويل - البنك 2", "%", -100.0, 99.2)) { listOf(trim(it[0])) }
        def(0x0A, 1, ch("FUEL_PRESSURE", "Pression carburant (relative)", "Fuel pressure (gauge)", "ضغط الوقود", "kPa", 0.0, 765.0)) { listOf(it[0] * 3.0) }
        def(0x0B, 1, ch("MAP", "Pression collecteur (absolue)", "Intake manifold absolute pressure", "ضغط مشعب السحب", "kPa", 0.0, 255.0)) { listOf(it[0].toDouble()) }
        def(0x0C, 2, ch("RPM", "Régime moteur", "Engine speed", "سرعة دوران المحرك", "tr/min", 0.0, 16383.75)) { listOf(ab(it) / 4.0) }
        def(0x0D, 1, ch("SPEED", "Vitesse véhicule", "Vehicle speed", "سرعة المركبة", "km/h", 0.0, 255.0)) { listOf(it[0].toDouble()) }
        def(0x0E, 1, ch("TIMING", "Avance à l'allumage", "Timing advance", "تقديم الإشعال", "°", -64.0, 63.5)) { listOf(it[0] / 2.0 - 64.0) }
        def(0x0F, 1, ch("IAT", "Température air admission", "Intake air temperature", "حرارة هواء السحب", "°C", -40.0, 215.0)) { listOf(it[0] - 40.0) }
        def(0x10, 2, ch("MAF", "Débit d'air (MAF)", "Mass air flow", "تدفق الهواء", "g/s", 0.0, 655.35)) { listOf(ab(it) / 100.0) }
        def(0x11, 1, ch("TPS", "Position papillon (absolue)", "Throttle position", "موضع الخانق", "%", 0.0, 100.0)) { listOf(pct(it[0])) }
        // O2 sensors (narrow band): A = voltage, B = STFT (0xFF = sensor not used for trim)
        val o2Names = listOf("B1S1", "B1S2", "B1S3", "B1S4", "B2S1", "B2S2", "B2S3", "B2S4")
        o2Names.forEachIndexed { i, n ->
            def(0x14 + i, 2,
                ch("O2_${n}_V", "Sonde lambda $n (tension)", "O2 sensor $n voltage", "حساس الأكسجين $n (جهد)", "V", 0.0, 1.275),
                ch("O2_${n}_STFT", "Sonde lambda $n correction", "O2 sensor $n trim", "تصحيح حساس الأكسجين $n", "%", -100.0, 99.2),
            ) { listOf(it[0] / 200.0, if (it[1] == 0xFF) null else trim(it[1])) }
        }
        def(0x1F, 2, ch("RUNTIME", "Temps depuis démarrage", "Run time since start", "الوقت منذ التشغيل", "s", 0.0, 65535.0)) { listOf(ab(it).toDouble()) }
        def(0x21, 2, ch("DIST_MIL", "Distance avec voyant allumé", "Distance with MIL on", "المسافة مع ضوء العطل", "km", 0.0, 65535.0)) { listOf(ab(it).toDouble()) }
        def(0x22, 2, ch("FRP_REL", "Pression rail (relative collecteur)", "Fuel rail pressure (rel. manifold)", "ضغط سكة الوقود (نسبي)", "kPa", 0.0, 5177.27)) { listOf(ab(it) * 0.079) }
        def(0x23, 2, ch("FRP", "Pression rail carburant", "Fuel rail gauge pressure", "ضغط سكة الوقود", "kPa", 0.0, 655350.0)) { listOf(ab(it) * 10.0) }
        listOf("B1S1", "B1S2", "B1S3", "B1S4", "B2S1", "B2S2", "B2S3", "B2S4").forEachIndexed { i, n ->
            def(0x24 + i, 4,
                ch("LAMBDA_${n}", "Sonde large bande $n (lambda)", "Wide-band O2 $n equivalence ratio", "حساس عريض النطاق $n (لامدا)", "λ", 0.0, 2.0),
                ch("LAMBDA_${n}_V", "Sonde large bande $n (tension)", "Wide-band O2 $n voltage", "حساس عريض النطاق $n (جهد)", "V", 0.0, 8.0),
            ) { listOf(ab(it) * 2.0 / 65536.0, cd(it) * 8.0 / 65536.0) }
        }
        def(0x2C, 1, ch("EGR_CMD", "EGR commandée", "Commanded EGR", "EGR المطلوب", "%", 0.0, 100.0)) { listOf(pct(it[0])) }
        def(0x2D, 1, ch("EGR_ERR", "Erreur EGR", "EGR error", "خطأ EGR", "%", -100.0, 99.2)) { listOf(trim(it[0])) }
        def(0x2E, 1, ch("EVAP_PURGE", "Purge canister commandée", "Commanded evaporative purge", "تطهير EVAP المطلوب", "%", 0.0, 100.0)) { listOf(pct(it[0])) }
        def(0x2F, 1, ch("FUEL_LEVEL", "Niveau carburant", "Fuel tank level", "مستوى الوقود", "%", 0.0, 100.0)) { listOf(pct(it[0])) }
        def(0x30, 1, ch("WARMUPS", "Montées en température depuis effacement", "Warm-ups since codes cleared", "مرات التسخين منذ المسح", "", 0.0, 255.0)) { listOf(it[0].toDouble()) }
        def(0x31, 2, ch("DIST_CLR", "Distance depuis effacement codes", "Distance since codes cleared", "المسافة منذ مسح الأعطال", "km", 0.0, 65535.0)) { listOf(ab(it).toDouble()) }
        def(0x33, 1, ch("BARO", "Pression atmosphérique", "Barometric pressure", "الضغط الجوي", "kPa", 0.0, 255.0)) { listOf(it[0].toDouble()) }
        listOf("B1S1", "B1S2", "B1S3", "B1S4", "B2S1", "B2S2", "B2S3", "B2S4").forEachIndexed { i, n ->
            def(0x34 + i, 4,
                ch("LAMBDA_${n}_EQ", "Sonde large bande $n (lambda, courant)", "Wide-band O2 $n ratio (current)", "حساس عريض النطاق $n (تيار)", "λ", 0.0, 2.0),
                ch("LAMBDA_${n}_MA", "Sonde large bande $n (courant)", "Wide-band O2 $n current", "تيار حساس عريض النطاق $n", "mA", -128.0, 128.0),
            ) { listOf(ab(it) * 2.0 / 65536.0, cd(it) / 256.0 - 128.0) }
        }
        def(0x3C, 2, ch("CAT_TEMP_B1S1", "Température catalyseur B1S1", "Catalyst temperature B1S1", "حرارة المحفز B1S1", "°C", -40.0, 6513.5)) { listOf(ab(it) / 10.0 - 40.0) }
        def(0x3E, 2, ch("CAT_TEMP_B1S2", "Température catalyseur B1S2", "Catalyst temperature B1S2", "حرارة المحفز B1S2", "°C", -40.0, 6513.5)) { listOf(ab(it) / 10.0 - 40.0) }
        def(0x42, 2, ch("CTRL_V", "Tension calculateur", "Control module voltage", "جهد وحدة التحكم", "V", 0.0, 65.535)) { listOf(ab(it) / 1000.0) }
        def(0x43, 2, ch("ABS_LOAD", "Charge absolue", "Absolute load value", "الحمل المطلق", "%", 0.0, 25700.0)) { listOf(ab(it) * 100.0 / 255.0) }
        def(0x44, 2, ch("LAMBDA_CMD", "Richesse commandée (lambda)", "Commanded equivalence ratio", "نسبة الخليط المطلوبة", "λ", 0.0, 2.0)) { listOf(ab(it) * 2.0 / 65536.0) }
        def(0x45, 1, ch("REL_TPS", "Position papillon relative", "Relative throttle position", "موضع الخانق النسبي", "%", 0.0, 100.0)) { listOf(pct(it[0])) }
        def(0x46, 1, ch("AMBIENT", "Température ambiante", "Ambient air temperature", "حرارة الجو", "°C", -40.0, 215.0)) { listOf(it[0] - 40.0) }
        def(0x47, 1, ch("TPS_B", "Position papillon B", "Absolute throttle position B", "موضع الخانق B", "%", 0.0, 100.0)) { listOf(pct(it[0])) }
        def(0x49, 1, ch("PEDAL_D", "Position pédale D", "Accelerator pedal position D", "موضع الدواسة D", "%", 0.0, 100.0)) { listOf(pct(it[0])) }
        def(0x4A, 1, ch("PEDAL_E", "Position pédale E", "Accelerator pedal position E", "موضع الدواسة E", "%", 0.0, 100.0)) { listOf(pct(it[0])) }
        def(0x4C, 1, ch("THROTTLE_CMD", "Papillon commandé", "Commanded throttle actuator", "الخانق المطلوب", "%", 0.0, 100.0)) { listOf(pct(it[0])) }
        def(0x4D, 2, ch("TIME_MIL", "Temps avec voyant allumé", "Time run with MIL on", "الوقت مع ضوء العطل", "min", 0.0, 65535.0)) { listOf(ab(it).toDouble()) }
        def(0x4E, 2, ch("TIME_CLR", "Temps depuis effacement codes", "Time since codes cleared", "الوقت منذ مسح الأعطال", "min", 0.0, 65535.0)) { listOf(ab(it).toDouble()) }
        def(0x51, 1, ch("FUEL_TYPE", "Type de carburant (code)", "Fuel type (code)", "نوع الوقود (رمز)", "", 0.0, 255.0)) { listOf(it[0].toDouble()) }
        def(0x52, 1, ch("ETHANOL", "Taux d'éthanol", "Ethanol fuel %", "نسبة الإيثانول", "%", 0.0, 100.0)) { listOf(pct(it[0])) }
        def(0x5C, 1, ch("OIL_TEMP", "Température huile", "Engine oil temperature", "حرارة الزيت", "°C", -40.0, 210.0)) { listOf(it[0] - 40.0) }
        def(0x5E, 2, ch("FUEL_RATE", "Débit carburant", "Engine fuel rate", "معدل استهلاك الوقود", "L/h", 0.0, 3276.75)) { listOf(ab(it) / 20.0) }
        def(0x61, 1, ch("TORQUE_DEMAND", "Couple demandé", "Driver's demand torque", "العزم المطلوب", "%", -125.0, 130.0)) { listOf(it[0] - 125.0) }
        def(0x62, 1, ch("TORQUE_ACTUAL", "Couple réel", "Actual engine torque", "العزم الفعلي", "%", -125.0, 130.0)) { listOf(it[0] - 125.0) }
        // PID 70: boost pressure control. A = support bits, B-C commanded A, D-E actual A (0.03125 kPa/bit, absolute)
        def(0x70, 10,
            ch("BOOST_CMD", "Pression suralimentation commandée (abs.)", "Commanded boost pressure A (abs.)", "ضغط الشحن المطلوب", "kPa", 0.0, 2048.0),
            ch("BOOST_ACT", "Pression suralimentation mesurée (abs.)", "Actual boost pressure A (abs.)", "ضغط الشحن الفعلي", "kPa", 0.0, 2048.0),
        ) {
            val a = it[0]
            listOf(
                if (a and 0x01 != 0) ((it[1] * 256 + it[2]) * 0.03125) else null,
                if (a and 0x02 != 0) ((it[3] * 256 + it[4]) * 0.03125) else null,
            )
        }
    }

    val all: List<PidDefinition> = list.toList()
    private val byPid = all.associateBy { it.pid }

    fun get(pid: Int): PidDefinition? = byPid[pid]

    fun channel(key: String): Channel? = all.flatMap { it.channels }.firstOrNull { it.key == key }

    /** The default dashboard set, read only when the ECU reports them as supported. */
    val DEFAULT_LIVE = listOf(0x0C, 0x0D, 0x05, 0x0F, 0x0B, 0x10, 0x11, 0x04, 0x06, 0x07, 0x08, 0x09, 0x0A, 0x23, 0x22, 0x33, 0x42, 0x14, 0x15, 0x24, 0x34, 0x2C, 0x70, 0x5C)

    /** Fuel type codes of PID 0x51 (SAE J1979 table). */
    fun fuelTypeLabel(code: Int): String = when (code) {
        1 -> "Gasoline"; 2 -> "Methanol"; 3 -> "Ethanol"; 4 -> "Diesel"; 5 -> "LPG"; 6 -> "CNG"; 7 -> "Propane"
        8 -> "Electric"; 9 -> "Bifuel Gasoline"; 0x0A -> "Bifuel Methanol"; 0x0B -> "Bifuel Ethanol"; 0x0C -> "Bifuel LPG"
        0x0D -> "Bifuel CNG"; 0x0E -> "Bifuel Propane"; 0x0F -> "Bifuel Electricity"; 0x10 -> "Bifuel electric/combustion"
        0x11 -> "Hybrid gasoline"; 0x12 -> "Hybrid Ethanol"; 0x13 -> "Hybrid Diesel"; 0x14 -> "Hybrid Electric"
        0x15 -> "Hybrid electric/combustion"; 0x16 -> "Hybrid Regenerative"; 0x17 -> "Bifuel diesel"
        else -> "Unknown ($code)"
    }
}
