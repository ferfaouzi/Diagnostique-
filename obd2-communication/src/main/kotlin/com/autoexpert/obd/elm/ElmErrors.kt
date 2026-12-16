package com.autoexpert.obd.elm

class ObdTimeoutException(command: String) : Exception("Pas de réponse de l'adaptateur à '$command'")

/** The adapter answered, but with an error token instead of data. */
class ObdResponseException(val command: String, val error: ElmError, raw: String) :
    Exception("Erreur '${error.token}' pour '$command' ($raw)")

enum class ElmError(val token: String) {
    NO_DATA("NO DATA"),
    UNABLE_TO_CONNECT("UNABLE TO CONNECT"),
    CAN_ERROR("CAN ERROR"),
    BUS_ERROR("BUS ERROR"),
    BUS_BUSY("BUS BUSY"),
    BUS_INIT_ERROR("BUS INIT: ...ERROR"),
    DATA_ERROR("DATA ERROR"),
    RX_ERROR("<RX ERROR"),
    FB_ERROR("FB ERROR"),
    BUFFER_FULL("BUFFER FULL"),
    STOPPED("STOPPED"),
    UNKNOWN_COMMAND("?"),
    LOW_VOLTAGE_RESET("LV RESET"),
    ACT_ALERT("ACT ALERT");

    companion object {
        fun detect(text: String): ElmError? {
            val t = text.uppercase()
            if (t.contains("BUS INIT") && t.contains("ERROR")) return BUS_INIT_ERROR
            entries.filter { it != UNKNOWN_COMMAND && it != BUS_INIT_ERROR }.forEach { if (t.contains(it.token)) return it }
            if (t.lines().any { it.trim() == "?" }) return UNKNOWN_COMMAND
            return null
        }
    }
}
