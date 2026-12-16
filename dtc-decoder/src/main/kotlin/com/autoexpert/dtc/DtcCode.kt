package com.autoexpert.dtc

/**
 * A diagnostic trouble code following SAE J2012 / ISO 15031-6 structure: one letter
 * (P, C, B, U) followed by four hexadecimal characters, e.g. P0301 or U0100.
 */
data class DtcCode(val letter: Char, val digits: String) : Comparable<DtcCode> {
    init {
        require(letter in LETTERS) { "Invalid DTC system letter: $letter" }
        require(digits.length == 4 && digits.all { it in HEX }) { "Invalid DTC digits: $digits" }
    }

    val code: String get() = "$letter$digits"

    val system: DtcSystem
        get() = when (letter) {
            'P' -> DtcSystem.POWERTRAIN
            'C' -> DtcSystem.CHASSIS
            'B' -> DtcSystem.BODY
            else -> DtcSystem.NETWORK
        }

    /**
     * Who defines the meaning of the code. Based on SAE J2012 allocation:
     * P0xxx, P2xxx, P34xx-P39xx and U0xxx/U3xxx are SAE controlled (generic);
     * P1xxx, P30xx-P33xx, and the "1"/"2" ranges of B, C, U are manufacturer controlled.
     */
    val scope: DtcScope
        get() {
            val first = digits[0]
            return when (letter) {
                'P' -> when (first) {
                    '0', '2' -> DtcScope.GENERIC
                    '1' -> DtcScope.MANUFACTURER
                    '3' -> if (digits[1] in '4'..'9') DtcScope.GENERIC else DtcScope.MANUFACTURER
                    else -> DtcScope.UNKNOWN
                }
                else -> when (first) {
                    '0', '3' -> DtcScope.GENERIC
                    '1', '2' -> DtcScope.MANUFACTURER
                    else -> DtcScope.UNKNOWN
                }
            }
        }

    /** Powertrain sub-system (third character) for P0, P1 and P2 codes, null otherwise. */
    val powertrainSubsystem: PowertrainSubsystem?
        get() {
            if (letter != 'P' || digits[0] !in "012") return null
            return when (digits[1]) {
                '0' -> PowertrainSubsystem.FUEL_AIR_AUX_EMISSION
                '1', '2' -> PowertrainSubsystem.FUEL_AIR_METERING
                '3' -> PowertrainSubsystem.IGNITION_MISFIRE
                '4' -> PowertrainSubsystem.AUX_EMISSION
                '5' -> PowertrainSubsystem.SPEED_IDLE_CONTROL
                '6' -> PowertrainSubsystem.COMPUTER_OUTPUT
                '7', '8', '9' -> PowertrainSubsystem.TRANSMISSION
                'A', 'B', 'C' -> PowertrainSubsystem.HYBRID_PROPULSION
                else -> null
            }
        }

    /** The two raw bytes as transmitted in OBD2 services 03/07/0A. */
    fun toBytes(): ByteArray {
        val letterBits = LETTERS.indexOf(letter) shl 14
        val d0 = digits[0].digitToInt(16)
        require(d0 <= 3) { "First digit > 3 cannot be encoded in 2 bytes" }
        val value = letterBits or (d0 shl 12) or digits.substring(1).toInt(16)
        return byteArrayOf((value shr 8).toByte(), value.toByte())
    }

    override fun compareTo(other: DtcCode): Int = code.compareTo(other.code)
    override fun toString(): String = code

    companion object {
        private const val LETTERS = "PCBU"
        private const val HEX = "0123456789ABCDEF"
        private val PATTERN = Regex("^[PCBU][0-3][0-9A-F]{3}$")

        /** Parses "p0301", "P0301 ", "P 0301"; returns null if not a valid code. */
        fun parseOrNull(text: String): DtcCode? {
            val cleaned = text.uppercase().filter { !it.isWhitespace() && it != '-' }
            if (!PATTERN.matches(cleaned)) return null
            return DtcCode(cleaned[0], cleaned.substring(1))
        }

        fun parse(text: String): DtcCode =
            parseOrNull(text) ?: throw IllegalArgumentException("Not a valid DTC: '$text'")

        /** Decodes two raw bytes. Returns null for the 0x0000 padding value. */
        fun fromBytes(high: Int, low: Int): DtcCode? {
            val h = high and 0xFF
            val l = low and 0xFF
            if (h == 0 && l == 0) return null
            val letter = LETTERS[(h shr 6) and 0x03]
            val d0 = (h shr 4) and 0x03
            val d1 = h and 0x0F
            val rest = "%X%X%02X".format(d0, d1, l)
            return DtcCode(letter, rest)
        }

        /** Finds every DTC-shaped token in free text (e.g. OCR output of a scan tool screen). */
        fun findAll(text: String): List<DtcCode> {
            val normalized = text.uppercase()
                // common OCR confusions between letters and digits in the numeric part
                .replace(Regex("(?<=[PCBU])O"), "0")
            return Regex("[PCBU]\\s?[0-3][0-9A-F]{3}(?![0-9A-F])")
                .findAll(normalized)
                .mapNotNull { parseOrNull(it.value) }
                .distinct()
                .toList()
        }
    }
}

enum class DtcSystem { POWERTRAIN, CHASSIS, BODY, NETWORK }

enum class DtcScope { GENERIC, MANUFACTURER, UNKNOWN }

enum class PowertrainSubsystem {
    FUEL_AIR_AUX_EMISSION,
    FUEL_AIR_METERING,
    IGNITION_MISFIRE,
    AUX_EMISSION,
    SPEED_IDLE_CONTROL,
    COMPUTER_OUTPUT,
    TRANSMISSION,
    HYBRID_PROPULSION,
}

/** Status of a DTC as reported by the ECU through the OBD2 service used to read it. */
enum class DtcStatus {
    /** Service 03: confirmed / stored. */
    STORED,
    /** Service 07: pending, detected during current or last driving cycle. */
    PENDING,
    /** Service 0A: permanent, cannot be erased by service 04. */
    PERMANENT,
}
