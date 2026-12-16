package com.autoexpert.wiring

import com.autoexpert.engine.Txt
import kotlinx.serialization.Serializable

/**
 * Reference data that does not depend on a vehicle: pin roles (DIN 72552 terminals where they
 * apply) and standard wire sections. Shown as such, never as manufacturer data for a vehicle.
 */
object WiringReference {
    @Serializable
    data class RoleInfo(val role: PinRole, val name: Txt, val din: String = "", val abbreviation: String)

    val ROLES: List<RoleInfo> = listOf(
        RoleInfo(PinRole.SUPPLY_PERMANENT, Txt("+ permanent (batterie)", "Permanent + (battery)", "موجب دائم"), "30", "+30"),
        RoleInfo(PinRole.SUPPLY_IGNITION, Txt("+ après contact", "Ignition-switched +", "موجب بعد المفتاح"), "15", "+15"),
        RoleInfo(PinRole.SUPPLY_RELAY, Txt("+ via relais", "Relay-switched +", "موجب عبر المرحل"), "87", "+87"),
        RoleInfo(PinRole.GROUND, Txt("Masse", "Ground", "أرضي"), "31", "GND"),
        RoleInfo(PinRole.SENSOR_REFERENCE, Txt("Alimentation de référence capteur", "Sensor reference supply", "تغذية مرجعية للحساس"), "", "REF"),
        RoleInfo(PinRole.SENSOR_GROUND, Txt("Masse capteur (via calculateur)", "Sensor ground (via ECU)", "أرضي الحساس"), "", "SGND"),
        RoleInfo(PinRole.SIGNAL_ANALOG, Txt("Signal analogique", "Analogue signal", "إشارة تناظرية"), "", "SIG"),
        RoleInfo(PinRole.SIGNAL_FREQUENCY, Txt("Signal en fréquence", "Frequency signal", "إشارة ترددية"), "", "FREQ"),
        RoleInfo(PinRole.SIGNAL_PWM, Txt("Signal PWM", "PWM signal", "إشارة PWM"), "", "PWM"),
        RoleInfo(PinRole.SIGNAL_DIGITAL, Txt("Signal numérique / tout ou rien", "Digital / on-off signal", "إشارة رقمية"), "", "DIG"),
        RoleInfo(PinRole.ACTUATOR_CONTROL, Txt("Commande actionneur (calculateur)", "Actuator control (ECU)", "تحكم المشغل"), "", "CMD"),
        RoleInfo(PinRole.ACTUATOR_SUPPLY, Txt("Alimentation actionneur", "Actuator supply", "تغذية المشغل"), "", "+ACT"),
        RoleInfo(PinRole.CAN_HIGH, Txt("CAN High", "CAN High", "CAN High"), "", "CAN-H"),
        RoleInfo(PinRole.CAN_LOW, Txt("CAN Low", "CAN Low", "CAN Low"), "", "CAN-L"),
        RoleInfo(PinRole.LIN, Txt("Bus LIN", "LIN bus", "ناقل LIN"), "", "LIN"),
        RoleInfo(PinRole.K_LINE, Txt("Ligne K (diagnostic)", "K-line (diagnostics)", "خط K"), "", "K"),
        RoleInfo(PinRole.SHIELD, Txt("Blindage", "Shield", "تدريع"), "", "SH"),
        RoleInfo(PinRole.NOT_USED, Txt("Non utilisée", "Not used", "غير مستخدم"), "", "—"),
        RoleInfo(PinRole.OTHER, Txt("Autre", "Other", "أخرى"), "", "?"),
    )

    fun role(r: PinRole): RoleInfo = ROLES.first { it.role == r }

    /**
     * Standard metric sections with their nearest AWG gauge (approximate equivalence) and typical
     * uses. No current rating is given: it depends on length, bundle, insulation and temperature.
     */
    @Serializable
    data class Section(val mm2: Double, val awgApprox: String, val typicalUse: Txt)

    val SECTIONS: List<Section> = listOf(
        Section(0.35, "≈ 22", Txt("Signaux capteurs, bus de données", "Sensor signals, data buses", "إشارات الحساسات")),
        Section(0.5, "≈ 20", Txt("Signaux, commandes de faible puissance", "Signals, low-power controls", "إشارات وتحكم منخفض")),
        Section(0.75, "≈ 18", Txt("Commandes, éclairage de faible puissance", "Controls, low-power lighting", "تحكم وإضاءة")),
        Section(1.0, "≈ 17–18", Txt("Alimentations de capteurs et actionneurs", "Sensor and actuator supplies", "تغذية الحساسات والمشغلات")),
        Section(1.5, "≈ 16", Txt("Alimentations d'actionneurs, éclairage", "Actuator supplies, lighting", "تغذية المشغلات")),
        Section(2.5, "≈ 13–14", Txt("Alimentations de puissance moyenne, masses", "Medium-power supplies, grounds", "تغذية متوسطة")),
        Section(4.0, "≈ 11–12", Txt("Ventilateurs, bougies de préchauffage (alimentation)", "Fans, glow plug supply", "المراوح")),
        Section(6.0, "≈ 10", Txt("Fortes intensités, alimentations principales", "High currents, main supplies", "تيارات عالية")),
        Section(10.0, "≈ 7–8", Txt("Alimentations principales", "Main supplies", "تغذية رئيسية")),
        Section(16.0, "≈ 5–6", Txt("Alternateur, alimentation de boîtier", "Alternator, fuse box supply", "المولد")),
        Section(25.0, "≈ 3–4", Txt("Alternateur forte puissance, masse moteur", "High-output alternator, engine ground", "أرضي المحرك")),
        Section(35.0, "≈ 2", Txt("Câble de démarreur, masse batterie", "Starter cable, battery ground", "كابل المارش")),
        Section(50.0, "≈ 1–0", Txt("Câble de démarreur (gros moteurs)", "Starter cable (large engines)", "كابل المارش الكبير")),
    )
}
