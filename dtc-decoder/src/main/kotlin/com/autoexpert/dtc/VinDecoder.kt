package com.autoexpert.dtc

/**
 * Decodes the parts of a 17-character VIN (ISO 3779) that are standardised.
 *
 * Only the WMI (manufacturer identifier) is universally meaningful. The model-year
 * character is mandatory in North America but optional in Europe, and the check
 * digit is only mandatory in North America and China: the result says so explicitly
 * rather than presenting a guess as a fact.
 */
object VinDecoder {

    data class Result(
        val vin: String,
        val valid: Boolean,
        val errors: List<String>,
        val wmi: String,
        val manufacturer: String?,
        val region: String?,
        val modelYearCandidates: List<Int>,
        val checkDigitValid: Boolean?,
        val serial: String,
    )

    private val TRANSLITERATION = mapOf(
        'A' to 1, 'B' to 2, 'C' to 3, 'D' to 4, 'E' to 5, 'F' to 6, 'G' to 7, 'H' to 8,
        'J' to 1, 'K' to 2, 'L' to 3, 'M' to 4, 'N' to 5, 'P' to 7, 'R' to 9,
        'S' to 2, 'T' to 3, 'U' to 4, 'V' to 5, 'W' to 6, 'X' to 7, 'Y' to 8, 'Z' to 9,
    )
    private val WEIGHTS = intArrayOf(8, 7, 6, 5, 4, 3, 2, 10, 0, 9, 8, 7, 6, 5, 4, 3, 2)
    private const val YEAR_CODES = "ABCDEFGHJKLMNPRSTVWXY123456789"

    /**
     * Well-known World Manufacturer Identifiers. Not exhaustive; unknown WMIs
     * are reported as unknown instead of guessed.
     */
    val WMI: Map<String, String> = mapOf(
        "WVW" to "Volkswagen", "WVG" to "Volkswagen", "WV1" to "Volkswagen Commercial", "WV2" to "Volkswagen Commercial",
        "WAU" to "Audi", "WUA" to "Audi Sport", "TRU" to "Audi (Hungary)",
        "VSS" to "Seat", "TMB" to "Skoda",
        "VF3" to "Peugeot", "VR3" to "Peugeot", "VF7" to "Citroën", "VR7" to "Citroën", "VXK" to "Opel/DS (Stellantis)",
        "VF1" to "Renault", "VF6" to "Renault Trucks", "UU1" to "Dacia",
        "WDB" to "Mercedes-Benz", "WDD" to "Mercedes-Benz", "WDC" to "Mercedes-Benz (SUV)", "W1K" to "Mercedes-Benz", "W1N" to "Mercedes-Benz (SUV)", "WDF" to "Mercedes-Benz (Van)",
        "WBA" to "BMW", "WBS" to "BMW M", "WBX" to "BMW (SUV)", "WMW" to "MINI",
        "W0L" to "Opel", "W0V" to "Opel",
        "JTD" to "Toyota", "JTE" to "Toyota", "JTN" to "Toyota", "JT1" to "Toyota", "SB1" to "Toyota (UK)", "VNK" to "Toyota (France)", "NMT" to "Toyota (Turkey)",
        "JN1" to "Nissan", "JN8" to "Nissan (SUV)", "SJN" to "Nissan (UK)", "VSK" to "Nissan (Spain)", "VWA" to "Nissan (Spain)",
        "JHM" to "Honda", "SHH" to "Honda (UK)", "SHS" to "Honda (UK)",
        "KMH" to "Hyundai", "TMA" to "Hyundai (Czechia)", "NLH" to "Hyundai (Turkey)",
        "KNA" to "Kia", "KNE" to "Kia (Europe)", "U5Y" to "Kia (Slovakia)", "U6Y" to "Kia (Slovakia)",
        "WF0" to "Ford (Germany)", "1FA" to "Ford (USA)", "1FT" to "Ford Trucks (USA)", "NM0" to "Ford (Turkey)",
        "ZFA" to "Fiat", "ZFF" to "Ferrari", "ZAR" to "Alfa Romeo", "ZLA" to "Lancia",
        "YV1" to "Volvo", "YV4" to "Volvo (SUV)", "LYV" to "Volvo (China)",
        "VSE" to "Suzuki (Spain)", "JS1" to "Suzuki", "TSM" to "Suzuki (Hungary)",
        "JMZ" to "Mazda", "JM1" to "Mazda",
        "JMB" to "Mitsubishi", "JA3" to "Mitsubishi",
        "JF1" to "Subaru", "SAL" to "Land Rover", "SAJ" to "Jaguar",
        "WP0" to "Porsche", "WP1" to "Porsche (SUV)",
        "KPT" to "SsangYong", "LSV" to "SAIC Volkswagen", "LFV" to "FAW-Volkswagen",
    )

    fun normalize(vin: String): String = vin.uppercase().filter { it.isLetterOrDigit() }

    fun decode(raw: String): Result {
        val vin = normalize(raw)
        val errors = mutableListOf<String>()
        if (vin.length != 17) errors += "length:${vin.length}"
        if (vin.any { it == 'I' || it == 'O' || it == 'Q' }) errors += "forbidden_letters_IOQ"
        val wmi = vin.take(3)
        val manufacturer = WMI[wmi]
        val region = regionOf(vin.firstOrNull())
        val years = if (vin.length == 17) modelYearCandidates(vin[9]) else emptyList()
        val check = if (vin.length == 17 && errors.isEmpty()) checkDigitValid(vin) else null
        return Result(
            vin = vin,
            valid = errors.isEmpty(),
            errors = errors,
            wmi = wmi,
            manufacturer = manufacturer,
            region = region,
            modelYearCandidates = years,
            checkDigitValid = check,
            serial = if (vin.length == 17) vin.substring(11) else "",
        )
    }

    fun checkDigitValid(vin: String): Boolean {
        if (vin.length != 17) return false
        var sum = 0
        for (i in vin.indices) {
            val c = vin[i]
            val v = when {
                c.isDigit() -> c.digitToInt()
                else -> TRANSLITERATION[c] ?: return false
            }
            sum += v * WEIGHTS[i]
        }
        val rem = sum % 11
        val expected = if (rem == 10) 'X' else ('0' + rem)
        return vin[8] == expected
    }

    /** The year character repeats every 30 years; both candidates since 1980 are returned. */
    fun modelYearCandidates(c: Char, currentYear: Int = java.time.Year.now().value): List<Int> {
        val idx = YEAR_CODES.indexOf(c)
        if (idx < 0) return emptyList()
        return listOf(1980 + idx, 2010 + idx).filter { it <= currentYear + 1 }
    }

    private fun regionOf(c: Char?): String? = when (c) {
        null -> null
        in 'A'..'H' -> "Africa"
        in 'J'..'R' -> "Asia"
        in 'S'..'Z' -> "Europe"
        in '1'..'5' -> "North America"
        '6', '7' -> "Oceania"
        '8', '9', '0' -> "South America"
        else -> null
    }
}
