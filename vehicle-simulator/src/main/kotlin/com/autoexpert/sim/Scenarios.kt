package com.autoexpert.sim

import com.autoexpert.engine.Txt

enum class Ignition { OFF, ON, CRANK, RUN }

/** Controls the user changes in the workshop. */
data class SimState(
    val ignition: Ignition = Ignition.OFF,
    val batteryConnected: Boolean = true,
    /** The component connector is unplugged (sensor / injector scenarios). */
    val componentUnplugged: Boolean = false,
    /** Actuator commanded by the ECU (injector driver closed) / lights switched on. */
    val switchOn: Boolean = false,
    /** Physical quantity seen by a sensor, 0..1 (e.g. manifold pressure). */
    val sensorInput: Double = 0.4,
)

enum class Symbol { BATTERY, FUSE, SWITCH, CONTACT, COIL, LAMP, MOTOR, RESISTOR, SENSOR, WIRE, ALTERNATOR, ECU_SUPPLY, ECU_DRIVER, LOAD }

/** A point where the probes can be placed, with its position on the drawing (0..1000 × 0..600). */
data class TestPoint(val node: String, val label: Txt, val x: Float, val y: Float)

/** Drawing of an element between its two nodes. */
data class Part(val elementId: String, val symbol: Symbol, val label: Txt, val a: String, val b: String)

data class FaultDef(val id: String, val name: Txt, val complaint: Txt, val explanation: Txt, val repair: Txt)

/** Which controls make sense for a scenario. */
data class Controls(val ignition: Boolean = true, val unplug: Boolean = false, val switch: Txt? = null, val sensorInput: Txt? = null)

data class Observation(val text: Txt, val ok: Boolean)

abstract class Scenario {
    abstract val id: String
    abstract val title: Txt
    abstract val description: Txt
    abstract val testPoints: List<TestPoint>
    abstract val parts: List<Part>
    abstract val faults: List<FaultDef>
    abstract val controls: Controls
    /** Complaint when there is no fault (exercise "no fault"). */
    open val noFaultComplaint: Txt = Txt("Contrôle du circuit demandé par le client (aucun symptôme précis).", "Customer asks for a circuit check (no clear symptom).", "فحص الدائرة بطلب العميل.")

    abstract fun netlist(state: SimState, fault: String?): Netlist
    abstract fun observations(sol: Solution, state: SimState, fault: String?): List<Observation>

    fun solve(state: SimState, fault: String?): Solution = Solver.solve(netlist(state, fault))
    fun point(node: String) = testPoints.first { it.node == node }
    protected fun nodes() = testPoints.map { it.node }
}

private fun t(fr: String, en: String, ar: String = "") = Txt(fr, en, ar)
private fun r(id: String, a: String, b: String, ohms: Double) = Element.Resistor(id, a, b, ohms)
private const val OPEN = Netlist.OPEN

// ------------------------------------------------------------------------------------------------
// 1. Starting circuit
// ------------------------------------------------------------------------------------------------
object StartingScenario : Scenario() {
    override val id = "starting"
    override val title = t("Circuit de démarrage", "Starting circuit", "دائرة التشغيل")
    override val description = t("Batterie, câble de puissance, contacteur (borne 50), solénoïde, moteur de démarreur et tresse de masse moteur.",
        "Battery, power cable, ignition switch (terminal 50), solenoid, starter motor and engine ground strap.", "البطارية، الكابل، المفتاح، الملف، المارش، الأرضي.")
    override val controls = Controls()
    override val testPoints = listOf(
        TestPoint("BP", t("Borne + batterie", "Battery +", "موجب البطارية"), 120f, 120f),
        TestPoint(GND, t("Borne − batterie / carrosserie", "Battery − / body", "سالب البطارية"), 120f, 520f),
        TestPoint("F", t("Sortie fusible contacteur", "Ignition fuse output", "مخرج الفيوز"), 360f, 120f),
        TestPoint("K50", t("Sortie contacteur (démarrage)", "Ignition switch start output", "مخرج المفتاح"), 560f, 120f),
        TestPoint("S50", t("Borne 50 du solénoïde", "Solenoid terminal 50", "طرف 50"), 760f, 120f),
        TestPoint("S30", t("Borne 30 du démarreur", "Starter terminal 30", "طرف 30"), 760f, 300f),
        TestPoint("M", t("Entrée moteur de démarreur", "Starter motor input", "مدخل المحرك"), 880f, 300f),
        TestPoint("ENG", t("Carter moteur", "Engine block", "كتلة المحرك"), 880f, 520f),
    )
    override val parts = listOf(
        Part("bat", Symbol.BATTERY, t("Batterie", "Battery", "البطارية"), "BP", GND),
        Part("cable", Symbol.WIRE, t("Câble + (puissance)", "Power cable +", "كابل الموجب"), "BP", "S30"),
        Part("fuse", Symbol.FUSE, t("Fusible", "Fuse", "الفيوز"), "BP", "F"),
        Part("key", Symbol.SWITCH, t("Contacteur (position démarrage)", "Ignition switch (start)", "المفتاح"), "F", "K50"),
        Part("w50", Symbol.WIRE, t("Fil de commande 50", "Control wire 50", "سلك 50"), "K50", "S50"),
        Part("sol", Symbol.COIL, t("Bobine du solénoïde", "Solenoid winding", "ملف السولينويد"), "S50", "ENG"),
        Part("contact", Symbol.CONTACT, t("Contact de puissance du solénoïde", "Solenoid power contact", "تلامس السولينويد"), "S30", "M"),
        Part("motor", Symbol.MOTOR, t("Moteur de démarreur", "Starter motor", "محرك المارش"), "M", "ENG"),
        Part("strap", Symbol.WIRE, t("Tresse de masse moteur", "Engine ground strap", "شريط الأرضي"), "ENG", GND),
    )
    override val faults = listOf(
        FaultDef("weak_battery", t("Batterie faible", "Weak battery", "بطارية ضعيفة"),
            t("Le démarreur tourne lentement puis cliquette, surtout le matin.", "The starter turns slowly then clicks, mainly in the morning.", "المارش يدور ببطء."),
            t("La tension batterie s'effondre sous la charge du démarreur : résistance interne élevée.", "Battery voltage collapses under starter load: high internal resistance.", "انهيار جهد البطارية."),
            t("Recharger et tester la batterie (test de démarrage / conductance), la remplacer si nécessaire.", "Charge and test the battery (cranking / conductance test), replace if needed.", "اشحن وافحص البطارية.")),
        FaultDef("corroded_cable", t("Câble + oxydé (résistance élevée)", "Corroded + cable (high resistance)", "كابل متأكسد"),
            t("Le démarreur tourne lentement alors que la batterie est chargée.", "Starter cranks slowly although the battery is charged.", "المارش بطيء والبطارية مشحونة."),
            t("Chute de tension importante entre la borne + batterie et la borne 30 du démarreur pendant le démarrage.", "Large voltage drop between battery + and starter terminal 30 while cranking.", "هبوط جهد كبير على الكابل."),
            t("Nettoyer / remplacer les cosses ou le câble +, puis refaire la chute de tension (< 0,5 V).", "Clean / replace terminals or + cable, then recheck the voltage drop (< 0.5 V).", "نظف أو استبدل الكابل.")),
        FaultDef("bad_ground", t("Tresse de masse moteur défectueuse", "Faulty engine ground strap", "أرضي معطوب"),
            t("Démarrage lent, parfois clic sans rotation.", "Slow cranking, sometimes click without rotation.", "تشغيل بطيء."),
            t("Chute de tension importante entre le carter moteur et la borne − batterie pendant le démarrage.", "Large voltage drop between engine block and battery − while cranking.", "هبوط جهد على الأرضي."),
            t("Remplacer / nettoyer la tresse de masse, recontrôler la chute de tension côté masse.", "Replace / clean the ground strap, recheck the ground-side voltage drop.", "استبدل شريط الأرضي.")),
        FaultDef("fuse_blown", t("Fusible de commande grillé", "Blown control fuse", "فيوز محروق"),
            t("Rien ne se passe quand on tourne la clé, les voyants s'allument.", "Nothing happens when turning the key, warning lights are on.", "لا شيء يحدث."),
            t("Pas de tension après le fusible : la borne 50 n'est jamais alimentée.", "No voltage after the fuse: terminal 50 is never supplied.", "لا جهد بعد الفيوز."),
            t("Remplacer le fusible par le même calibre et rechercher la cause (court-circuit) s'il grille à nouveau.", "Replace the fuse with the same rating and look for a short if it blows again.", "استبدل الفيوز.")),
        FaultDef("wire50_open", t("Fil de commande 50 coupé", "Open control wire 50", "سلك 50 مقطوع"),
            t("Rien ne se passe au démarrage, aucun clic.", "Nothing happens when cranking, no click.", "لا نقرة."),
            t("Tension présente en sortie de contacteur mais absente à la borne 50 du solénoïde.", "Voltage at the switch output but none at solenoid terminal 50.", "جهد في المفتاح وليس في 50."),
            t("Réparer le fil ou le connecteur entre contacteur et solénoïde.", "Repair the wire or connector between switch and solenoid.", "أصلح السلك.")),
        FaultDef("starter_open", t("Moteur de démarreur coupé (balais usés)", "Starter motor open (worn brushes)", "المارش مقطوع"),
            t("Un clic franc au démarrage mais le moteur ne tourne pas.", "A firm click when cranking but the engine does not turn.", "نقرة دون دوران."),
            t("Tension batterie présente à l'entrée du moteur de démarreur mais aucun courant : circuit interne ouvert.", "Battery voltage at the starter motor input but no current: internal open circuit.", "جهد دون تيار."),
            t("Remplacer ou reconditionner le démarreur.", "Replace or rebuild the starter.", "استبدل المارش.")),
    )

    private fun build(state: SimState, fault: String?, contactClosed: Boolean): Netlist {
        val e = mutableListOf<Element>()
        if (state.batteryConnected) {
            if (fault == "weak_battery") e += Element.Source("bat", "BP", GND, 12.1, 0.09)
            else e += Element.Source("bat", "BP", GND, 12.6, 0.012)
        } else e += r("bat", "BP", GND, OPEN)
        e += r("cable", "BP", "S30", if (fault == "corroded_cable") 0.05 else 0.002)
        e += r("fuse", "BP", "F", if (fault == "fuse_blown") OPEN else 0.01)
        e += r("key", "F", "K50", if (state.ignition == Ignition.CRANK) 0.03 else OPEN)
        e += r("w50", "K50", "S50", if (fault == "wire50_open") OPEN else 0.05)
        e += r("sol", "S50", "ENG", 0.45)
        e += r("contact", "S30", "M", if (contactClosed) 0.002 else OPEN)
        e += r("motor", "M", "ENG", if (fault == "starter_open") OPEN else 0.055)
        e += r("strap", "ENG", GND, if (fault == "bad_ground") 0.045 else 0.002)
        return Netlist(nodes(), e)
    }

    override fun netlist(state: SimState, fault: String?): Netlist {
        val open = build(state, fault, false)
        val pullIn = Solver.solve(open).current("sol")
        return build(state, fault, pullIn > 8.0)
    }

    override fun observations(sol: Solution, state: SimState, fault: String?): List<Observation> {
        if (state.ignition != Ignition.CRANK) return listOf(Observation(t("Clé hors position démarrage : démarreur au repos.", "Key not in start position: starter at rest.", "المفتاح ليس في وضع التشغيل."), true))
        val iMotor = sol.current("motor")
        val vMotor = sol.v("M") - sol.v("ENG")
        val pulled = sol.current("sol") > 8.0
        return when {
            !pulled -> listOf(Observation(t("Aucun clic : le solénoïde n'est pas excité.", "No click: the solenoid is not energised.", "لا نقرة."), false))
            iMotor < 5 -> listOf(Observation(t("Clic du solénoïde, le moteur ne tourne pas.", "Solenoid clicks, engine does not turn.", "نقرة دون دوران."), false))
            vMotor < 9.0 -> listOf(Observation(t("Le démarreur tourne lentement.", "The starter cranks slowly.", "دوران بطيء."), false),
                Observation(t("Courant de démarrage ≈ ${iMotor.toInt()} A (simulé).", "Cranking current ≈ ${iMotor.toInt()} A (simulated).", "تيار التشغيل."), true))
            else -> listOf(Observation(t("Le démarreur entraîne le moteur normalement.", "The starter cranks the engine normally.", "دوران طبيعي."), true),
                Observation(t("Courant de démarrage ≈ ${iMotor.toInt()} A (simulé).", "Cranking current ≈ ${iMotor.toInt()} A (simulated).", "تيار التشغيل."), true))
        }
    }
}

// ------------------------------------------------------------------------------------------------
// 2. Charging circuit
// ------------------------------------------------------------------------------------------------
object ChargingScenario : Scenario() {
    override val id = "charging"
    override val title = t("Circuit de charge", "Charging circuit", "دائرة الشحن")
    override val description = t("Alternateur, câble B+, batterie, consommateurs et masses. Mettre le moteur en marche (position « Moteur tournant »).",
        "Alternator, B+ cable, battery, consumers and grounds. Start the engine (\"Engine running\").", "المولد والبطارية والمستهلكات.")
    override val controls = Controls(switch = t("Consommateurs allumés (phares, ventilation)", "Consumers on (headlights, blower)", "تشغيل المستهلكات"))
    override val testPoints = listOf(
        TestPoint("BP", t("Borne + batterie", "Battery +", "موجب البطارية"), 140f, 140f),
        TestPoint(GND, t("Borne − batterie / carrosserie", "Battery − / body", "سالب البطارية"), 140f, 520f),
        TestPoint("BPLUS", t("Borne B+ alternateur", "Alternator B+", "طرف B+"), 760f, 140f),
        TestPoint("ENG", t("Carter moteur / alternateur", "Engine / alternator case", "كتلة المحرك"), 760f, 520f),
        TestPoint("LOAD", t("Alimentation des consommateurs", "Consumers supply", "تغذية المستهلكات"), 450f, 300f),
    )
    override val parts = listOf(
        Part("bat", Symbol.BATTERY, t("Batterie", "Battery", "البطارية"), "BP", GND),
        Part("alt", Symbol.ALTERNATOR, t("Alternateur", "Alternator", "المولد"), "BPLUS", "ENG"),
        Part("bplus", Symbol.WIRE, t("Câble B+", "B+ cable", "كابل B+"), "BPLUS", "BP"),
        Part("strap", Symbol.WIRE, t("Masse moteur", "Engine ground", "أرضي المحرك"), "ENG", GND),
        Part("feed", Symbol.WIRE, t("Alimentation habitacle", "Cabin feed", "التغذية"), "BP", "LOAD"),
        Part("loads", Symbol.LOAD, t("Consommateurs", "Consumers", "المستهلكات"), "LOAD", GND),
    )
    override val faults = listOf(
        FaultDef("no_charge", t("Alternateur ne charge pas (régulateur)", "Alternator not charging (regulator)", "المولد لا يشحن"),
            t("Voyant de charge allumé, batterie qui se décharge en roulant.", "Charge light on, battery drains while driving.", "ضوء الشحن مضاء."),
            t("Moteur tournant, la tension batterie reste au niveau de la batterie seule (≈ 12 V) au lieu de 13,5–14,8 V.", "Engine running, battery voltage stays at battery level (≈ 12 V) instead of 13.5–14.8 V.", "الجهد لا يرتفع."),
            t("Contrôler commande et régulateur, remplacer l'alternateur ou le régulateur.", "Check control and regulator, replace alternator or regulator.", "استبدل المنظم.")),
        FaultDef("bplus_resistance", t("Câble B+ résistant (cosse oxydée)", "Resistive B+ cable (corroded terminal)", "كابل B+ متأكسد"),
            t("Batterie souvent faible malgré un alternateur neuf.", "Battery often low despite a new alternator.", "البطارية ضعيفة."),
            t("Chute de tension importante entre la borne B+ de l'alternateur et le + batterie quand les consommateurs sont allumés.", "Large voltage drop between alternator B+ and battery + with consumers on.", "هبوط جهد على B+."),
            t("Nettoyer / resserrer / remplacer le câble B+, recontrôler la chute de tension (< 0,3 V typique).", "Clean / tighten / replace the B+ cable, recheck the drop (< 0.3 V typical).", "أصلح الكابل.")),
        FaultDef("alt_ground", t("Mauvaise masse moteur", "Bad engine ground", "أرضي سيء"),
            t("Charge faible et lumières qui varient.", "Low charge and flickering lights.", "شحن ضعيف."),
            t("Chute de tension entre le carter moteur et le − batterie moteur tournant, consommateurs allumés.", "Voltage drop between engine and battery − with engine running and consumers on.", "هبوط جهد على الأرضي."),
            t("Remplacer / nettoyer la masse moteur.", "Replace / clean the engine ground.", "أصلح الأرضي.")),
    )

    override fun netlist(state: SimState, fault: String?): Netlist {
        val e = mutableListOf<Element>()
        val running = state.ignition == Ignition.RUN
        // Simplified battery: while being charged its apparent resistance is higher (charge acceptance),
        // so a healthy regulated alternator holds the system around 14 V.
        e += if (state.batteryConnected) Element.Source("bat", "BP", GND, 12.4, if (running) 0.15 else 0.02) else r("bat", "BP", GND, OPEN)
        e += when {
            !running -> r("alt", "BPLUS", "ENG", OPEN)
            fault == "no_charge" -> Element.Source("alt", "BPLUS", "ENG", 12.0, 5.0)
            else -> Element.Source("alt", "BPLUS", "ENG", 14.4, 0.005)
        }
        e += r("bplus", "BPLUS", "BP", if (fault == "bplus_resistance") 0.08 else 0.003)
        e += r("strap", "ENG", GND, if (fault == "alt_ground") 0.06 else 0.002)
        e += r("feed", "BP", "LOAD", 0.005)
        val on = state.ignition == Ignition.ON || running
        e += r("loads", "LOAD", GND, if (!on) OPEN else if (state.switchOn) 0.45 else 3.0)
        return Netlist(nodes(), e)
    }

    override fun observations(sol: Solution, state: SimState, fault: String?): List<Observation> {
        val vb = sol.v("BP")
        val running = state.ignition == Ignition.RUN
        return listOf(
            Observation(t("Tension réseau (simulée) : %.1f V".format(vb), "System voltage (simulated): %.1f V".format(vb), "جهد الشبكة"), !running || vb in 13.5..14.8),
            if (!running) Observation(t("Moteur arrêté : l'alternateur ne débite pas.", "Engine stopped: the alternator does not charge.", "المحرك متوقف."), true)
            else if (vb < 13.2) Observation(t("Voyant de charge allumé.", "Charge warning light on.", "ضوء الشحن مضاء."), false)
            else Observation(t("Voyant de charge éteint.", "Charge warning light off.", "ضوء الشحن مطفأ."), true),
        )
    }
}

// ------------------------------------------------------------------------------------------------
// 3. Three-wire sensor (MAP type)
// ------------------------------------------------------------------------------------------------
object SensorScenario : Scenario() {
    override val id = "sensor"
    override val title = t("Capteur 3 fils (pression d'admission)", "3-wire sensor (manifold pressure)", "حساس 3 أسلاك")
    override val description = t("Le calculateur alimente le capteur en 5 V de référence et fournit sa masse ; le capteur renvoie un signal de 0,5 à 4,5 V environ selon la pression.",
        "The ECU supplies a 5 V reference and the sensor ground; the sensor returns roughly 0.5–4.5 V depending on pressure.", "الحاسوب يغذي الحساس بـ 5 فولت.")
    override val controls = Controls(unplug = true, sensorInput = t("Pression d'admission", "Manifold pressure", "ضغط السحب"))
    override val testPoints = listOf(
        TestPoint("REF_E", t("Calculateur : sortie 5 V", "ECU: 5 V output", "الحاسوب: 5 فولت"), 140f, 120f),
        TestPoint("SIG_E", t("Calculateur : entrée signal", "ECU: signal input", "الحاسوب: إشارة"), 140f, 300f),
        TestPoint("SG_E", t("Calculateur : masse capteur", "ECU: sensor ground", "الحاسوب: أرضي"), 140f, 480f),
        TestPoint("REF_S", t("Capteur : broche alimentation", "Sensor: supply pin", "الحساس: تغذية"), 760f, 120f),
        TestPoint("SIG_S", t("Capteur : broche signal", "Sensor: signal pin", "الحساس: إشارة"), 760f, 300f),
        TestPoint("GND_S", t("Capteur : broche masse", "Sensor: ground pin", "الحساس: أرضي"), 760f, 480f),
        TestPoint(GND, t("Masse carrosserie (− batterie)", "Body ground (battery −)", "أرضي الهيكل"), 450f, 560f),
    )
    override val parts = listOf(
        Part("ref", Symbol.ECU_SUPPLY, t("Régulateur 5 V du calculateur", "ECU 5 V regulator", "منظم 5 فولت"), "REF_E", "SG_E"),
        Part("wref", Symbol.WIRE, t("Fil alimentation 5 V", "5 V supply wire", "سلك 5 فولت"), "REF_E", "REF_S"),
        Part("wsig", Symbol.WIRE, t("Fil signal", "Signal wire", "سلك الإشارة"), "SIG_S", "SIG_E"),
        Part("wgnd", Symbol.WIRE, t("Fil masse capteur", "Sensor ground wire", "سلك الأرضي"), "GND_S", "SG_E"),
        Part("r1", Symbol.SENSOR, t("Élément sensible (haut)", "Sensing element (upper)", "العنصر الحساس"), "REF_S", "SIG_S"),
        Part("r2", Symbol.SENSOR, t("Élément sensible (bas)", "Sensing element (lower)", "العنصر الحساس"), "SIG_S", "GND_S"),
        Part("pull", Symbol.RESISTOR, t("Résistance d'entrée du calculateur", "ECU input resistance", "مقاومة الإدخال"), "SIG_E", "SG_E"),
        Part("ecugnd", Symbol.WIRE, t("Masse calculateur", "ECU ground", "أرضي الحاسوب"), "SG_E", GND),
    )
    override val faults = listOf(
        FaultDef("ref_open", t("Fil d'alimentation 5 V coupé", "Open 5 V supply wire", "سلك 5 فولت مقطوع"),
            t("Voyant moteur allumé, manque de puissance (mode dégradé).", "Engine light on, lack of power (limp mode).", "ضوء المحرك مضاء."),
            t("5 V présent à la sortie du calculateur mais 0 V à la broche alimentation du capteur ; signal à 0 V (code tension basse type P0107).", "5 V at the ECU output but 0 V at the sensor supply pin; signal at 0 V (low-voltage code such as P0107).", "5 فولت في الحاسوب و0 في الحساس."),
            t("Réparer le fil ou le connecteur d'alimentation, effacer les codes après contrôle.", "Repair the supply wire or connector, clear codes after checking.", "أصلح السلك.")),
        FaultDef("sig_short", t("Fil signal en court-circuit à la masse", "Signal wire shorted to ground", "سلك الإشارة في قصر"),
            t("Voyant moteur allumé, à-coups.", "Engine light on, hesitation.", "ضوء المحرك مضاء."),
            t("Signal à 0 V quelle que soit la pression, même capteur débranché : le fil touche la masse (code tension basse).", "Signal at 0 V whatever the pressure, even with the sensor unplugged: the wire touches ground (low-voltage code).", "الإشارة صفر دائما."),
            t("Rechercher le frottement du faisceau, réparer l'isolant.", "Find the chafed harness, repair the insulation.", "أصلح العزل.")),
        FaultDef("gnd_resistance", t("Masse capteur résistante (connecteur oxydé)", "Resistive sensor ground (corroded connector)", "أرضي متأكسد"),
            t("Consommation élevée, fumée noire, valeur de pression trop haute.", "High consumption, black smoke, pressure reading too high.", "استهلاك مرتفع."),
            t("Tension mesurable entre la broche masse du capteur et la masse calculateur : le signal est décalé vers le haut.", "Voltage between the sensor ground pin and the ECU ground: the signal is offset upwards.", "إزاحة الإشارة."),
            t("Nettoyer / réparer le connecteur et le fil de masse capteur.", "Clean / repair the connector and sensor ground wire.", "نظف الموصل.")),
        FaultDef("sensor_open", t("Capteur défectueux (élément coupé)", "Faulty sensor (open element)", "حساس معطوب"),
            t("Voyant moteur allumé, valeur de pression figée.", "Engine light on, frozen pressure value.", "قيمة ثابتة."),
            t("Alimentation et masse correctes au capteur mais signal anormal ; résistance de l'élément infinie capteur débranché.", "Correct supply and ground at the sensor but abnormal signal; infinite element resistance with the sensor unplugged.", "الحساس مفتوح."),
            t("Remplacer le capteur et vérifier la valeur en données en direct.", "Replace the sensor and check live data.", "استبدل الحساس.")),
    )

    override fun netlist(state: SimState, fault: String?): Netlist {
        val e = mutableListOf<Element>()
        val powered = state.batteryConnected && state.ignition != Ignition.OFF
        e += if (powered) Element.Source("ref", "REF_E", "SG_E", 5.0, 20.0) else r("ref", "REF_E", "SG_E", OPEN)
        e += r("wref", "REF_E", "REF_S", if (fault == "ref_open") OPEN else 0.05)
        e += r("wsig", "SIG_S", "SIG_E", 0.05)
        e += r("wgnd", "GND_S", "SG_E", if (fault == "gnd_resistance") 1500.0 else 0.05)
        val total = 5000.0
        val k = state.sensorInput.coerceIn(0.0, 1.0) * 0.8 + 0.1 // output 0.5..4.5 V
        val plugged = !state.componentUnplugged
        e += r("r1", "REF_S", "SIG_S", if (!plugged) OPEN else if (fault == "sensor_open") OPEN else total * (1 - k))
        e += r("r2", "SIG_S", "GND_S", if (!plugged) OPEN else total * k)
        e += r("pull", "SIG_E", "SG_E", 100_000.0)
        e += r("ecugnd", "SG_E", GND, 0.02)
        if (fault == "sig_short") e += r("short", "SIG_E", GND, 0.2)
        return Netlist(nodes(), e)
    }

    override fun observations(sol: Solution, state: SimState, fault: String?): List<Observation> {
        if (!state.batteryConnected || state.ignition == Ignition.OFF) return listOf(Observation(t("Contact coupé : capteur non alimenté.", "Ignition off: sensor not supplied.", "المفتاح مغلق."), true))
        val sig = sol.v("SIG_E") - sol.v("SG_E")
        val out = mutableListOf(Observation(t("Signal lu par le calculateur (simulé) : %.2f V".format(sig), "Signal read by the ECU (simulated): %.2f V".format(sig), "الإشارة"), sig in 0.3..4.7))
        if (sig < 0.2) out += Observation(t("Code mémorisé : P0107 – entrée basse du circuit de pression absolue.", "Stored code: P0107 – manifold absolute pressure circuit low input.", "P0107"), false)
        if (sig > 4.8) out += Observation(t("Code mémorisé : P0108 – entrée haute du circuit de pression absolue.", "Stored code: P0108 – manifold absolute pressure circuit high input.", "P0108"), false)
        return out
    }
}

// ------------------------------------------------------------------------------------------------
// 4. Injector (actuator switched to ground by the ECU)
// ------------------------------------------------------------------------------------------------
object InjectorScenario : Scenario() {
    override val id = "injector"
    override val title = t("Injecteur commandé à la masse", "Injector switched to ground", "حاقن")
    override val description = t("Le relais principal alimente l'injecteur en + 12 V ; le calculateur ferme le circuit à la masse pour injecter.",
        "The main relay supplies +12 V to the injector; the ECU closes the circuit to ground to inject.", "المرحل يغذي الحاقن والحاسوب يغلق الأرضي.")
    override val controls = Controls(unplug = true, switch = t("Commande calculateur active (injection)", "ECU command active (injecting)", "أمر الحقن"))
    override val testPoints = listOf(
        TestPoint("BP", t("Borne + batterie", "Battery +", "موجب البطارية"), 100f, 120f),
        TestPoint("R87", t("Sortie relais principal (87)", "Main relay output (87)", "مخرج المرحل"), 380f, 120f),
        TestPoint("INJ_A", t("Injecteur : broche alimentation", "Injector: supply pin", "الحاقن: تغذية"), 700f, 120f),
        TestPoint("INJ_B", t("Injecteur : broche commande", "Injector: control pin", "الحاقن: أمر"), 700f, 380f),
        TestPoint("DRV", t("Calculateur : sortie commande", "ECU: driver output", "الحاسوب: أمر"), 380f, 380f),
        TestPoint(GND, t("Masse (− batterie)", "Ground (battery −)", "الأرضي"), 100f, 520f),
    )
    override val parts = listOf(
        Part("bat", Symbol.BATTERY, t("Batterie", "Battery", "البطارية"), "BP", GND),
        Part("relay", Symbol.CONTACT, t("Fusible + relais principal", "Fuse + main relay", "المرحل الرئيسي"), "BP", "R87"),
        Part("wsup", Symbol.WIRE, t("Fil alimentation injecteur", "Injector supply wire", "سلك التغذية"), "R87", "INJ_A"),
        Part("coil", Symbol.COIL, t("Bobine de l'injecteur", "Injector winding", "ملف الحاقن"), "INJ_A", "INJ_B"),
        Part("wcmd", Symbol.WIRE, t("Fil de commande", "Control wire", "سلك الأمر"), "INJ_B", "DRV"),
        Part("drv", Symbol.ECU_DRIVER, t("Transistor de commande du calculateur", "ECU driver transistor", "ترانزستور الحاسوب"), "DRV", GND),
    )
    override val faults = listOf(
        FaultDef("coil_open", t("Bobine d'injecteur coupée", "Open injector winding", "ملف مقطوع"),
            t("Raté permanent sur un cylindre, voyant moteur.", "Permanent misfire on one cylinder, engine light.", "تقطيع دائم."),
            t("+12 V présent sur les deux broches côté faisceau mais aucun courant ; résistance infinie injecteur débranché.", "+12 V on both harness-side pins but no current; infinite resistance with the injector unplugged.", "مقاومة لانهائية."),
            t("Remplacer l'injecteur (et respecter le codage/apprentissage constructeur si nécessaire).", "Replace the injector (and follow manufacturer coding/learning if required).", "استبدل الحاقن.")),
        FaultDef("supply_resistance", t("Alimentation résistante (connecteur oxydé)", "Resistive supply (corroded connector)", "تغذية ضعيفة"),
            t("Raté intermittent, surtout à froid.", "Intermittent misfire, mainly when cold.", "تقطيع متقطع."),
            t("Pendant la commande, la tension à la broche alimentation de l'injecteur chute fortement par rapport à la sortie du relais.", "While commanded, the injector supply pin voltage drops sharply compared with the relay output.", "هبوط الجهد."),
            t("Nettoyer / réparer le connecteur et le fil d'alimentation.", "Clean / repair the connector and supply wire.", "أصلح الموصل.")),
        FaultDef("cmd_short", t("Fil de commande en court-circuit à la masse", "Control wire shorted to ground", "سلك الأمر في قصر"),
            t("Injecteur qui injecte en permanence : noyage, fumée, odeur de carburant.", "Injector stuck injecting: flooding, smoke, fuel smell.", "حقن دائم."),
            t("La broche commande est à ≈ 0 V même sans commande du calculateur : le courant passe en permanence.", "The control pin is ≈ 0 V even without ECU command: current flows permanently.", "الجهد صفر دائما."),
            t("Couper le contact, rechercher le court-circuit dans le faisceau, réparer. Contrôler l'huile (dilution).", "Switch off, find the short in the harness, repair. Check oil (fuel dilution).", "أصلح القصر.")),
    )

    override fun netlist(state: SimState, fault: String?): Netlist {
        val e = mutableListOf<Element>()
        e += if (state.batteryConnected) Element.Source("bat", "BP", GND, 12.6, 0.012) else r("bat", "BP", GND, OPEN)
        val on = state.ignition == Ignition.ON || state.ignition == Ignition.RUN || state.ignition == Ignition.CRANK
        e += r("relay", "BP", "R87", if (on) 0.02 else OPEN)
        e += r("wsup", "R87", "INJ_A", if (fault == "supply_resistance") 25.0 else 0.05)
        e += r("coil", "INJ_A", "INJ_B", if (state.componentUnplugged || fault == "coil_open") OPEN else 14.0)
        e += r("wcmd", "INJ_B", "DRV", 0.05)
        e += r("drv", "DRV", GND, if (state.switchOn && on) 0.1 else OPEN)
        if (fault == "cmd_short") e += r("short", "INJ_B", GND, 0.3)
        return Netlist(nodes(), e)
    }

    override fun observations(sol: Solution, state: SimState, fault: String?): List<Observation> {
        val i = sol.current("coil")
        return listOf(
            if (i > 0.4) Observation(t("Injecteur ouvert (courant ≈ %.2f A, simulé).".format(i), "Injector open (current ≈ %.2f A, simulated).".format(i), "الحاقن مفتوح"), state.switchOn)
            else Observation(t("Injecteur fermé (pas de courant).", "Injector closed (no current).", "الحاقن مغلق."), !state.switchOn || state.ignition == Ignition.OFF),
        )
    }
}

// ------------------------------------------------------------------------------------------------
// 5. Lighting circuit
// ------------------------------------------------------------------------------------------------
object LightingScenario : Scenario() {
    override val id = "lighting"
    override val title = t("Circuit d'éclairage (feux arrière)", "Lighting circuit (rear lamps)", "دائرة الإضاءة")
    override val description = t("Batterie, fusible, commutateur, deux lampes en parallèle et point de masse commun.",
        "Battery, fuse, switch, two lamps in parallel and a common ground point.", "بطارية، فيوز، مفتاح، مصباحان.")
    override val controls = Controls(ignition = false, switch = t("Commutateur d'éclairage", "Light switch", "مفتاح الإضاءة"))
    override val testPoints = listOf(
        TestPoint("BP", t("Borne + batterie", "Battery +", "موجب البطارية"), 100f, 100f),
        TestPoint("F", t("Sortie fusible", "Fuse output", "مخرج الفيوز"), 330f, 100f),
        TestPoint("L", t("Sortie commutateur", "Switch output", "مخرج المفتاح"), 560f, 100f),
        TestPoint("LG", t("Lampe gauche (+)", "Left lamp (+)", "المصباح الأيسر"), 760f, 220f),
        TestPoint("LD", t("Lampe droite (+)", "Right lamp (+)", "المصباح الأيمن"), 900f, 220f),
        TestPoint("G", t("Point de masse des lampes", "Lamp ground point", "أرضي المصابيح"), 830f, 440f),
        TestPoint(GND, t("− batterie / carrosserie", "Battery − / body", "سالب البطارية"), 100f, 540f),
    )
    override val parts = listOf(
        Part("bat", Symbol.BATTERY, t("Batterie", "Battery", "البطارية"), "BP", GND),
        Part("fuse", Symbol.FUSE, t("Fusible 10 A", "10 A fuse", "فيوز 10 أمبير"), "BP", "F"),
        Part("sw", Symbol.SWITCH, t("Commutateur", "Switch", "المفتاح"), "F", "L"),
        Part("wl", Symbol.WIRE, t("Fil lampe gauche", "Left lamp wire", "سلك المصباح"), "L", "LG"),
        Part("wr", Symbol.WIRE, t("Fil lampe droite", "Right lamp wire", "سلك المصباح"), "L", "LD"),
        Part("lampL", Symbol.LAMP, t("Lampe gauche 21 W", "Left lamp 21 W", "مصباح أيسر"), "LG", "G"),
        Part("lampR", Symbol.LAMP, t("Lampe droite 21 W", "Right lamp 21 W", "مصباح أيمن"), "LD", "G"),
        Part("gnd", Symbol.WIRE, t("Fil de masse", "Ground wire", "سلك الأرضي"), "G", GND),
    )
    override val faults = listOf(
        FaultDef("bulb_blown", t("Lampe gauche grillée", "Left bulb blown", "مصباح محروق"),
            t("Un feu arrière ne s'allume pas.", "One rear lamp does not light.", "مصباح لا يضيء."),
            t("+12 V présent à la lampe gauche et masse correcte, mais aucun courant : filament coupé.", "+12 V at the left lamp and a good ground, but no current: open filament.", "الفتيل مقطوع."),
            t("Remplacer la lampe (même puissance).", "Replace the bulb (same wattage).", "استبدل المصباح.")),
        FaultDef("bad_ground", t("Masse des lampes oxydée", "Corroded lamp ground", "أرضي متأكسد"),
            t("Les deux feux éclairent faiblement.", "Both lamps are dim.", "إضاءة ضعيفة."),
            t("Tension élevée entre le point de masse des lampes et le − batterie lampes allumées (chute côté masse).", "High voltage between the lamp ground point and battery − with lamps on (ground-side drop).", "هبوط جهد على الأرضي."),
            t("Nettoyer / refaire le point de masse, recontrôler la chute de tension (< 0,1 V typique).", "Clean / redo the ground point, recheck the drop (< 0.1 V typical).", "أصلح الأرضي.")),
        FaultDef("fuse_blown", t("Fusible grillé", "Blown fuse", "فيوز محروق"),
            t("Aucun feu arrière ne s'allume.", "No rear lamp lights.", "لا إضاءة."),
            t("+12 V avant le fusible, 0 V après.", "+12 V before the fuse, 0 V after.", "لا جهد بعد الفيوز."),
            t("Remplacer par le même calibre, rechercher un court-circuit s'il grille de nouveau.", "Replace with the same rating, look for a short if it blows again.", "استبدل الفيوز.")),
    )

    override fun netlist(state: SimState, fault: String?): Netlist {
        val e = mutableListOf<Element>()
        e += if (state.batteryConnected) Element.Source("bat", "BP", GND, 12.6, 0.012) else r("bat", "BP", GND, OPEN)
        e += r("fuse", "BP", "F", if (fault == "fuse_blown") OPEN else 0.01)
        e += r("sw", "F", "L", if (state.switchOn) 0.02 else OPEN)
        e += r("wl", "L", "LG", 0.05)
        e += r("wr", "L", "LD", 0.05)
        e += r("lampL", "LG", "G", if (fault == "bulb_blown") OPEN else 6.9)
        e += r("lampR", "LD", "G", 6.9)
        e += r("gnd", "G", GND, if (fault == "bad_ground") 3.0 else 0.01)
        return Netlist(nodes(), e)
    }

    override fun observations(sol: Solution, state: SimState, fault: String?): List<Observation> {
        fun lamp(id: String, name: Txt): Observation {
            val p = sol.current(id).let { it * it * 6.9 }
            return when {
                p > 17 -> Observation(Txt(name.fr + " : allumée", name.en + ": on", name.ar), true)
                p > 1 -> Observation(Txt(name.fr + " : faible", name.en + ": dim", name.ar), false)
                else -> Observation(Txt(name.fr + " : éteinte", name.en + ": off", name.ar), !state.switchOn)
            }
        }
        return listOf(lamp("lampL", t("Lampe gauche", "Left lamp", "المصباح الأيسر")), lamp("lampR", t("Lampe droite", "Right lamp", "المصباح الأيمن")))
    }
}

object Scenarios {
    val all: List<Scenario> = listOf(StartingScenario, ChargingScenario, SensorScenario, InjectorScenario, LightingScenario)
    fun byId(id: String): Scenario? = all.firstOrNull { it.id == id }
}
