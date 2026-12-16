package com.autoexpert.wiring

import com.autoexpert.engine.Txt

enum class MeasurementMode { DC_VOLTAGE, RESISTANCE, CONTINUITY, VOLTAGE_DROP, GROUND_SEARCH, SUPPLY_CHECK, SENSOR_SIGNAL }

/** What is being measured: a pin of a connector, with its documented role when known. */
data class MeasurementTarget(
    val role: PinRole? = null,
    val pinLabel: String = "",
    val componentName: String = "",
    val noResistance: Boolean = false,
    val isEcuConnector: Boolean = false,
    val systemVoltage: Int = 12,
    /** Documented expected value for this pin and vehicle, if any. */
    val documented: Txt? = null,
)

data class MeasurementGuide(
    val mode: MeasurementMode,
    val preconditions: List<Txt>,
    val red: Txt,
    val black: Txt,
    val range: Txt,
    val expected: Txt,
    /** Expected value comes from vehicle documentation (true) or generic practice (false). */
    val expectedDocumented: Boolean,
    val interpretation: List<Pair<Txt, Txt>>,
    val faultsToLookFor: List<Txt>,
    val safety: List<Txt>,
)

sealed class MeasurementAdvice {
    data class Guide(val guide: MeasurementGuide) : MeasurementAdvice()
    data class Refused(val reason: Txt) : MeasurementAdvice()
}

object MeasurementAssistant {
    private fun t(fr: String, en: String, ar: String = "") = Txt(fr, en, ar)

    private val POWER_OFF = t("Contact coupé, connecteur débranché : jamais de mesure de résistance sur un circuit alimenté.",
        "Ignition off, connector unplugged: never measure resistance on a powered circuit.",
        "المفتاح مغلق والموصل مفصول: لا تقس المقاومة على دائرة متصلة بالتيار.")
    private val BACKPROBE = t("Piquer par l'arrière du connecteur avec une pointe fine ou un adaptateur ; ne pas écarter les contacts femelles.",
        "Back-probe the connector with a thin probe or adapter; do not spread female terminals.",
        "قِس من خلف الموصل بسن رفيع دون توسيع الأطراف.")

    fun advise(mode: MeasurementMode, target: MeasurementTarget): MeasurementAdvice {
        val ohmic = mode == MeasurementMode.RESISTANCE || mode == MeasurementMode.CONTINUITY
        if (ohmic && target.noResistance) return MeasurementAdvice.Refused(t(
            "Mesure de résistance refusée sur ce composant (airbag, pyrotechnie, haute tension ou calculateur) : le courant de l'ohmmètre peut déclencher ou endommager. Utilisez l'outil de diagnostic constructeur et la procédure de sécurité (batterie débranchée, délai d'attente).",
            "Resistance measurement refused on this component (airbag, pyrotechnics, high voltage or ECU): ohmmeter current can trigger or damage it. Use the manufacturer tool and safety procedure.",
            "قياس المقاومة مرفوض على هذا المكوّن (وسادة هوائية، جهد عالٍ أو حاسوب)."))
        if (ohmic && target.isEcuConnector) return MeasurementAdvice.Refused(t(
            "Ne pas mesurer de résistance sur les broches du calculateur. Débranchez le calculateur et mesurez la continuité du faisceau côté faisceau, entre le connecteur du calculateur débranché et le composant débranché.",
            "Do not measure resistance on ECU pins. Unplug the ECU and measure harness continuity on the harness side, between the unplugged ECU connector and the unplugged component.",
            "لا تقس المقاومة على أطراف الحاسوب. افصل الحاسوب وقِس استمرارية الحزمة من جهة الحزمة."))

        val v = target.systemVoltage
        val vb = if (v == 24) "24–28" else "12–14,5"
        val pin = target.pinLabel.ifBlank { "la broche" }
        val doc = target.documented
        return MeasurementAdvice.Guide(when (mode) {
            MeasurementMode.DC_VOLTAGE -> guide(mode,
                listOf(t("Connecteur branché, contact mis (ou moteur tournant selon le cas).", "Connector plugged in, ignition on (or engine running).", "الموصل موصول والمفتاح مفتوح."), BACKPROBE),
                t("Pointe rouge sur $pin.", "Red probe on $pin.", "المسبار الأحمر على $pin."),
                t("Pointe noire sur la borne négative de la batterie (ou une masse moteur propre).", "Black probe on battery negative (or a clean engine ground).", "المسبار الأسود على القطب السالب للبطارية."),
                t("Calibre V continu (V⎓), 20 V (ou automatique).", "DC volts (V⎓), 20 V range (or auto).", "جهد مستمر، مدى 20 فولت."),
                doc ?: expectedForRole(target.role, v), doc != null,
                listOf(
                    t("Valeur conforme", "As expected", "مطابق") to t("Alimentation / signal présents jusqu'au connecteur : contrôler le composant.", "Supply/signal present at the connector: check the component.", "التغذية موجودة: افحص المكون."),
                    t("0 V", "0 V", "0 فولت") to t("Circuit coupé en amont : fusible, relais, fil coupé, connecteur oxydé, ou sortie du calculateur absente.", "Open upstream: fuse, relay, broken wire, corroded connector or missing ECU output.", "انقطاع في الدائرة."),
                    t("Tension plus basse que prévu", "Lower than expected", "أقل من المتوقع") to t("Résistance parasite : faire un test de chute de tension sur l'alimentation et la masse.", "Unwanted resistance: perform voltage-drop tests on supply and ground.", "مقاومة غير مرغوبة: اختبر هبوط الجهد."),
                    t("Tension batterie sur un fil de signal ou de référence 5 V", "Battery voltage on a signal or 5 V reference wire", "جهد البطارية على سلك الإشارة") to t("Court-circuit au positif : rechercher le contact entre fils dans le faisceau.", "Short to positive: look for wires touching in the harness.", "قصر مع الموجب."),
                ),
                listOf(t("Fusible / relais", "Fuse / relay", "منصهر / مرحل"), t("Fil coupé ou connecteur oxydé", "Broken wire or corroded terminal", "سلك مقطوع"), t("Court-circuit au positif ou à la masse", "Short to positive or ground", "قصر")),
                listOf())
            MeasurementMode.RESISTANCE -> guide(mode, listOf(POWER_OFF),
                t("Pointe rouge sur une broche du composant ($pin).", "Red probe on one component pin ($pin).", "المسبار الأحمر على طرف المكوّن."),
                t("Pointe noire sur l'autre broche de l'élément mesuré (bobinage, sonde).", "Black probe on the other pin of the measured element.", "المسبار الأسود على الطرف الآخر."),
                t("Calibre Ω : commencer à 200 Ω pour un bobinage, 20 kΩ pour une thermistance. Mesurer d'abord les pointes court-circuitées et retrancher cette valeur.", "Ω range: 200 Ω for coils, 20 kΩ for thermistors. Measure shorted leads first and subtract.", "مدى الأوم: 200 أوم للملفات."),
                doc ?: t("Valeur constructeur du composant (voir fiche du véhicule). Sans donnée : comparer avec un composant identique ou les autres cylindres.", "Manufacturer value for the component. Without data: compare with an identical part or other cylinders.", "قيمة الصانع."),
                doc != null,
                listOf(
                    t("OL / infini", "OL / infinite", "لانهائي") to t("Élément coupé (bobinage interrompu).", "Open element (broken winding).", "عنصر مقطوع."),
                    t("≈ 0 Ω sur un bobinage", "≈ 0 Ω on a winding", "≈ 0 أوم") to t("Court-circuit entre spires.", "Shorted turns.", "قصر بين اللفات."),
                    t("Dans la plage", "Within range", "ضمن المدى") to t("Élément électriquement correct ; défaut mécanique ou d'alimentation possible.", "Element electrically OK; mechanical or supply fault possible.", "العنصر سليم كهربائيا."),
                ),
                listOf(t("Bobinage coupé ou en court-circuit", "Open or shorted winding", "ملف مقطوع أو مقصور")),
                listOf(t("Ne pas mesurer sur un airbag, un circuit haute tension ou les broches d'un calculateur.", "Do not measure on airbags, HV circuits or ECU pins.", "لا تقس على الوسائد أو الجهد العالي أو الحاسوب.")))
            MeasurementMode.CONTINUITY -> guide(mode, listOf(POWER_OFF, t("Débrancher les deux extrémités du fil (composant et calculateur).", "Unplug both ends of the wire (component and ECU).", "افصل طرفي السلك.")),
                t("Pointe rouge sur $pin côté faisceau.", "Red probe on $pin, harness side.", "الأحمر على $pin من جهة الحزمة."),
                t("Pointe noire sur la broche correspondante à l'autre extrémité du fil (connecteur calculateur débranché).", "Black probe on the matching pin at the other end (unplugged ECU connector).", "الأسود على الطرف المقابل."),
                t("Calibre Ω 200 Ω ou fonction continuité (bip).", "200 Ω range or continuity (beep).", "مدى 200 أوم أو وضع الاستمرارية."),
                t("< 1 Ω (fil sain). Puis, entre ce fil et la masse : OL (pas de court-circuit).", "< 1 Ω (good wire). Then between the wire and ground: OL (no short).", "أقل من 1 أوم ثم لانهائي مع الأرضي."),
                false,
                listOf(
                    t("OL", "OL", "لانهائي") to t("Fil coupé ou connecteur intermédiaire défectueux : utiliser « Suivre le fil » pour tester tronçon par tronçon.", "Broken wire or faulty inline connector: use 'Follow the wire' to test section by section.", "سلك مقطوع: تتبع السلك قسما بقسم."),
                    t("Quelques ohms", "A few ohms", "بضعة أوم") to t("Contact oxydé ou fil partiellement rompu.", "Corroded contact or partly broken wire.", "تأكسد أو انقطاع جزئي."),
                    t("Continuité avec la masse", "Continuity to ground", "استمرارية مع الأرضي") to t("Court-circuit à la masse (isolant abîmé).", "Short to ground (damaged insulation).", "قصر مع الأرضي."),
                ),
                listOf(t("Fil coupé, frotté ou écrasé", "Broken, chafed or crushed wire", "سلك مقطوع أو محتك"), t("Connecteur intermédiaire oxydé", "Corroded inline connector", "موصل وسيط متأكسد")),
                listOf())
            MeasurementMode.VOLTAGE_DROP -> guide(mode,
                listOf(t("Circuit EN FONCTIONNEMENT (consommateur alimenté, ou démarreur en action pour le circuit de démarrage).", "Circuit OPERATING (load on, or cranking for the starter circuit).", "الدائرة في حالة تشغيل.")),
                t("Côté alimentation : pointe rouge sur la borne + de la batterie. Côté masse : pointe rouge sur la masse du composant.", "Supply side: red on battery +. Ground side: red on the component ground.", "جهة التغذية: الأحمر على موجب البطارية."),
                t("Côté alimentation : pointe noire sur la broche d'alimentation du composant. Côté masse : pointe noire sur la borne − de la batterie.", "Supply side: black on the component supply pin. Ground side: black on battery −.", "الأسود على طرف التغذية للمكون."),
                t("Calibre V continu 2 V (ou 20 V).", "DC volts, 2 V (or 20 V) range.", "جهد مستمر 2 فولت."),
                t("Valeurs d'atelier usuelles : < 0,2 V pour une masse, < 0,5 V pour une alimentation de puissance (démarreur, alternateur). À comparer avec la donnée constructeur si disponible.", "Usual workshop values: < 0.2 V for a ground, < 0.5 V for a power supply (starter, alternator). Compare with manufacturer data if available.", "أقل من 0.2 فولت للأرضي و0.5 فولت للتغذية."),
                false,
                listOf(t("Chute supérieure", "Higher drop", "هبوط أكبر") to t("Résistance dans ce tronçon : déplacer la pointe point par point pour localiser le contact défectueux.", "Resistance in this section: move the probe point by point to locate the bad contact.", "مقاومة في هذا القسم.")),
                listOf(t("Masse oxydée ou desserrée", "Corroded or loose ground", "أرضي متأكسد"), t("Cosse sertie défectueuse", "Faulty crimp", "طرف تالف")),
                listOf())
            MeasurementMode.GROUND_SEARCH -> guide(mode,
                listOf(t("Connecteur branché, contact mis, consommateur en fonctionnement si possible.", "Connector plugged, ignition on, load operating if possible.", "الموصل موصول والمفتاح مفتوح.")),
                t("Pointe rouge sur la borne + de la batterie.", "Red probe on battery +.", "الأحمر على موجب البطارية."),
                t("Pointe noire sur la broche de masse ($pin).", "Black probe on the ground pin ($pin).", "الأسود على طرف الأرضي."),
                t("Calibre V continu 20 V.", "DC volts 20 V.", "جهد مستمر 20 فولت."),
                t("Tension batterie (masse présente). Confirmer ensuite par une chute de tension < 0,2 V entre la broche de masse et la borne − batterie.", "Battery voltage (ground present). Then confirm with a drop < 0.2 V between ground pin and battery −.", "جهد البطارية ثم هبوط أقل من 0.2 فولت."),
                false,
                listOf(t("0 V ou tension faible", "0 V or low", "0 فولت") to t("Masse absente ou résistive : suivre le fil jusqu'au point de masse, nettoyer et resserrer.", "Ground missing or resistive: follow the wire to the ground point, clean and tighten.", "أرضي مفقود.")),
                listOf(t("Point de masse oxydé", "Corroded ground point", "نقطة أرضي متأكسدة"), t("Tresse de masse moteur", "Engine ground strap", "شريط أرضي المحرك")),
                listOf())
            MeasurementMode.SUPPLY_CHECK -> guide(mode,
                listOf(t("Connecteur branché (mesure sous charge), contact mis.", "Connector plugged (under load), ignition on.", "الموصل موصول."), BACKPROBE),
                t("Pointe rouge sur la broche d'alimentation ($pin).", "Red probe on the supply pin ($pin).", "الأحمر على طرف التغذية."),
                t("Pointe noire sur la borne − de la batterie.", "Black probe on battery −.", "الأسود على سالب البطارية."),
                t("Calibre V continu 20 V (50 V en 24 V).", "DC volts 20 V (50 V on 24 V).", "جهد مستمر 20 فولت."),
                doc ?: t("Alimentation +30/+15/+87 : tension batterie ($vb V selon moteur arrêté/tournant). Référence capteur : environ 5 V (4,8–5,2 V en pratique courante).", "Supply 30/15/87: battery voltage ($vb V engine off/running). Sensor reference: about 5 V (4.8–5.2 V typical).", "جهد البطارية أو حوالي 5 فولت للمرجع."),
                doc != null,
                listOf(
                    t("Absente", "Missing", "غائب") to t("Contrôler fusible et relais associés (voir schéma), puis la continuité du fil.", "Check the associated fuse and relay (see diagram), then wire continuity.", "افحص المنصهر والمرحل."),
                    t("Référence 5 V absente sur plusieurs capteurs", "5 V reference missing on several sensors", "غياب 5 فولت في عدة حساسات") to t("Un capteur en court-circuit peut écrouler la référence commune : débrancher les capteurs un par un.", "A shorted sensor can pull down the shared reference: unplug sensors one by one.", "حساس مقصور قد يسقط المرجع."),
                ),
                listOf(t("Fusible, relais", "Fuse, relay", "منصهر، مرحل"), t("Capteur en court-circuit sur la référence", "Sensor shorting the reference", "حساس مقصور")),
                listOf())
            MeasurementMode.SENSOR_SIGNAL -> guide(mode,
                listOf(t("Connecteur branché, alimentation et masse du capteur déjà contrôlées.", "Connector plugged, sensor supply and ground already checked.", "تم فحص التغذية والأرضي."), BACKPROBE),
                t("Pointe rouge sur la broche de signal ($pin).", "Red probe on the signal pin ($pin).", "الأحمر على طرف الإشارة."),
                t("Pointe noire sur la masse capteur du même connecteur (ou − batterie).", "Black probe on the sensor ground of the same connector (or battery −).", "الأسود على أرضي الحساس."),
                t(when (target.role) {
                    PinRole.SIGNAL_FREQUENCY, PinRole.SIGNAL_PWM -> "Fréquence (Hz) ou rapport cyclique ; l'oscilloscope est préférable."
                    else -> "Calibre V continu 20 V ; faire varier la grandeur mesurée (régime, température, position)."
                }, when (target.role) {
                    PinRole.SIGNAL_FREQUENCY, PinRole.SIGNAL_PWM -> "Frequency (Hz) or duty cycle; an oscilloscope is preferable."
                    else -> "DC volts 20 V; vary the measured quantity (speed, temperature, position)."
                }, "جهد مستمر أو تردد."),
                doc ?: t("Signal analogique 5 V : variation progressive entre ~0,2 et ~4,8 V, sans coupure ni saut. Signal fréquence : fréquence qui augmente avec la grandeur. Valeurs exactes : donnée constructeur.", "5 V analog signal: smooth change between ~0.2 and ~4.8 V without drop-outs. Frequency signal: frequency rises with the quantity. Exact values: manufacturer data.", "تغير تدريجي بين 0.2 و4.8 فولت."),
                doc != null,
                listOf(
                    t("Bloqué à ~0 V", "Stuck at ~0 V", "ثابت عند 0") to t("Signal à la masse ou capteur HS.", "Signal shorted to ground or sensor faulty.", "إشارة مقصورة أو حساس معطل."),
                    t("Bloqué à ~5 V", "Stuck at ~5 V", "ثابت عند 5") to t("Fil de signal coupé (le calculateur tire à 5 V) ou court-circuit avec la référence.", "Open signal wire (ECU pulls up to 5 V) or short to reference.", "سلك إشارة مقطوع."),
                    t("Variation irrégulière", "Erratic variation", "تغير غير منتظم") to t("Piste résistive usée, mauvais contact : secouer le faisceau pendant la mesure.", "Worn track, poor contact: wiggle the harness while measuring.", "اتصال ضعيف."),
                ),
                listOf(t("Capteur", "Sensor", "حساس"), t("Fil de signal coupé ou en court-circuit", "Open or shorted signal wire", "سلك الإشارة")),
                listOf())
        })
    }

    private fun guide(mode: MeasurementMode, pre: List<Txt>, red: Txt, black: Txt, range: Txt, expected: Txt, documented: Boolean, interp: List<Pair<Txt, Txt>>, faults: List<Txt>, safety: List<Txt>) =
        MeasurementGuide(mode, pre, red, black, range, expected, documented, interp, faults, safety)

    /** Generic expectation by pin role (clearly not a manufacturer value). */
    fun expectedForRole(role: PinRole?, systemVoltage: Int): Txt {
        val vb = if (systemVoltage == 24) "24–28 V" else "12–14,5 V"
        return when (role) {
            PinRole.SUPPLY_PERMANENT -> t("Tension batterie en permanence ($vb).", "Battery voltage at all times ($vb).", "جهد البطارية دائما.")
            PinRole.SUPPLY_IGNITION -> t("Tension batterie contact mis, 0 V contact coupé.", "Battery voltage with ignition on, 0 V off.", "جهد البطارية مع فتح المفتاح.")
            PinRole.SUPPLY_RELAY, PinRole.ACTUATOR_SUPPLY -> t("Tension batterie lorsque le relais est commandé.", "Battery voltage when the relay is energised.", "جهد البطارية عند تشغيل المرحل.")
            PinRole.GROUND, PinRole.SENSOR_GROUND -> t("≈ 0 V par rapport au − batterie (chute < 0,2 V en charge).", "≈ 0 V to battery − (drop < 0.2 V under load).", "حوالي 0 فولت.")
            PinRole.SENSOR_REFERENCE -> t("≈ 5 V (4,8–5,2 V en pratique courante).", "≈ 5 V (4.8–5.2 V typical).", "حوالي 5 فولت.")
            PinRole.SIGNAL_ANALOG -> t("Tension variable avec la grandeur mesurée, généralement entre 0 et 5 V.", "Voltage varying with the measured quantity, usually 0–5 V.", "جهد متغير بين 0 و5 فولت.")
            PinRole.SIGNAL_FREQUENCY -> t("Signal carré dont la fréquence varie (mesure en Hz ou à l'oscilloscope).", "Square wave with varying frequency (Hz or oscilloscope).", "إشارة مربعة متغيرة التردد.")
            PinRole.SIGNAL_PWM, PinRole.ACTUATOR_CONTROL -> t("Signal commuté par le calculateur (rapport cyclique) : tension moyenne variable, oscilloscope recommandé.", "Signal switched by the ECU (duty cycle): varying average voltage, oscilloscope recommended.", "إشارة مقطعة من الحاسوب.")
            PinRole.CAN_HIGH -> t("≈ 2,5–3,5 V (au repos ≈ 2,5 V).", "≈ 2.5–3.5 V (idle ≈ 2.5 V).", "حوالي 2.5–3.5 فولت.")
            PinRole.CAN_LOW -> t("≈ 1,5–2,5 V (au repos ≈ 2,5 V).", "≈ 1.5–2.5 V (idle ≈ 2.5 V).", "حوالي 1.5–2.5 فولت.")
            else -> t("Selon la documentation du véhicule.", "Per vehicle documentation.", "حسب وثائق المركبة.")
        }
    }
}
