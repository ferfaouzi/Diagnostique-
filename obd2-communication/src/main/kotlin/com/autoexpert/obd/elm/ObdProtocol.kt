package com.autoexpert.obd.elm

/** OBD2 protocols as numbered by the ELM327 (ATSPn / ATDPN). */
enum class ObdProtocol(val elmCode: Char, val label: String, val isCan: Boolean, val canHeaderBits: Int) {
    AUTO('0', "Automatique", false, 0),
    SAE_J1850_PWM('1', "SAE J1850 PWM (41,6 kbaud)", false, 0),
    SAE_J1850_VPW('2', "SAE J1850 VPW (10,4 kbaud)", false, 0),
    ISO_9141_2('3', "ISO 9141-2 (5 baud init)", false, 0),
    ISO_14230_4_KWP_5BAUD('4', "ISO 14230-4 KWP2000 (5 baud init)", false, 0),
    ISO_14230_4_KWP_FAST('5', "ISO 14230-4 KWP2000 (fast init)", false, 0),
    ISO_15765_4_CAN_11_500('6', "ISO 15765-4 CAN (11 bit, 500 kbaud)", true, 11),
    ISO_15765_4_CAN_29_500('7', "ISO 15765-4 CAN (29 bit, 500 kbaud)", true, 29),
    ISO_15765_4_CAN_11_250('8', "ISO 15765-4 CAN (11 bit, 250 kbaud)", true, 11),
    ISO_15765_4_CAN_29_250('9', "ISO 15765-4 CAN (29 bit, 250 kbaud)", true, 29),
    SAE_J1939('A', "SAE J1939 CAN (29 bit, 250 kbaud)", true, 29),
    USER1_CAN('B', "USER1 CAN", true, 11),
    USER2_CAN('C', "USER2 CAN", true, 11);

    companion object {
        /** Parses an ATDPN answer such as "A6" (auto, found protocol 6) or "6". */
        fun fromDpn(answer: String): ObdProtocol? {
            val c = answer.trim().uppercase().removePrefix("A").firstOrNull() ?: return null
            return entries.firstOrNull { it.elmCode == c && it != AUTO }
        }
    }
}
