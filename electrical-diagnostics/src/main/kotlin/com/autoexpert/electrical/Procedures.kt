package com.autoexpert.electrical

import com.autoexpert.engine.Txt

enum class Severity { OK, INFO, WARNING, FAULT }

/** A value range leading to a verdict. Bounds are inclusive; null = open. */
data class Range(
    val min: Double?,
    val max: Double?,
    val verdict: Txt,
    val severity: Severity,
    val next: String?,
    /** Finding sent to the diagnostic engine as `meas:<finding>`. */
    val finding: String? = null,
) {
    fun contains(v: Double) = (min == null || v >= min) && (max == null || v <= max)
}

data class Option(val label: Txt, val next: String?, val finding: String? = null, val severity: Severity = Severity.INFO)

sealed class Step {
    abstract val id: String
    abstract val title: Txt
    abstract val instruction: Txt
    abstract val safety: Txt?

    data class Measure(
        override val id: String,
        override val title: Txt,
        override val instruction: Txt,
        val unit: String,
        val ranges: List<Range>,
        /** Voltage thresholds scale ×2 on 24 V systems (trucks); documented on screen. */
        val scalesWithSystemVoltage: Boolean = false,
        override val safety: Txt? = null,
    ) : Step()

    data class Choice(
        override val id: String,
        override val title: Txt,
        override val instruction: Txt,
        val options: List<Option>,
        override val safety: Txt? = null,
    ) : Step()

    data class Conclusion(
        override val id: String,
        override val title: Txt,
        override val instruction: Txt,
        val severity: Severity,
        override val safety: Txt? = null,
    ) : Step()
}

data class Procedure(
    val id: String,
    val title: Txt,
    val description: Txt,
    val system: String,
    val tools: List<Txt>,
    val start: String,
    val steps: Map<String, Step>,
    val warning: Txt? = null,
)

private fun t(fr: String, en: String = "", ar: String = "") = Txt(fr, en, ar)

/** Builder keeping procedure definitions readable. */
private class PB(val id: String) {
    val steps = LinkedHashMap<String, Step>()
    fun measure(id: String, title: Txt, instruction: Txt, unit: String, scale: Boolean = false, safety: Txt? = null, vararg ranges: Range) {
        steps[id] = Step.Measure(id, title, instruction, unit, ranges.toList(), scale, safety)
    }
    fun choice(id: String, title: Txt, instruction: Txt, vararg options: Option, safety: Txt? = null) {
        steps[id] = Step.Choice(id, title, instruction, options.toList(), safety)
    }
    fun end(id: String, title: Txt, text: Txt, severity: Severity) {
        steps[id] = Step.Conclusion(id, title, text, severity)
    }
}

private val YES = t("Oui", "Yes", "نعم")
private val NO = t("Non", "No", "لا")
private val NO_BRIDGE = t(
    "Ne jamais ponter un circuit, injecter une tension ou remplacer un fusible par un calibre supérieur sans procédure validée par le constructeur.",
    "Never bridge a circuit, inject voltage or fit a higher rated fuse without a validated manufacturer procedure.",
    "لا تقم أبداً بتوصيل دارة أو حقن جهد دون إجراء معتمد.",
)

object ElectricalProcedures {

    val battery: Procedure = PB("battery").run {
        measure("rest", t("Tension au repos", "Rest voltage", "الجهد في الراحة"),
            t("Moteur arrêté depuis au moins 1 h, consommateurs coupés. Mesurer directement sur les bornes de la batterie."),
            "V", true, t("Pas d'étincelle près de la batterie (hydrogène). Lunettes de protection."),
            Range(12.5, null, t("Batterie chargée (plomb-acide)."), Severity.OK, "crank", "battery_ok"),
            Range(12.2, 12.49, t("Batterie partiellement chargée : recharger avant de conclure."), Severity.WARNING, "crank", "battery_discharged"),
            Range(11.8, 12.19, t("Batterie déchargée : recharger puis retester ; vérifier la charge et la consommation au repos."), Severity.FAULT, "end_discharged", "battery_discharged"),
            Range(null, 11.79, t("Batterie profondément déchargée ou élément en court-circuit."), Severity.FAULT, "end_dead", "battery_discharged"),
        )
        measure("crank", t("Tension pendant le démarrage", "Voltage while cranking", "الجهد أثناء التشغيل"),
            t("Mesurer aux bornes pendant 5 s d'action du démarreur (diesel : empêcher le démarrage selon procédure)."), "V", true, null,
            Range(9.6, null, t("La batterie tient la charge du démarreur."), Severity.OK, "end_ok", "battery_ok"),
            Range(null, 9.59, t("Chute excessive : batterie faible ou démarreur qui consomme trop. Tester la batterie au testeur de conductance et mesurer les chutes de tension."), Severity.FAULT, "end_weak", "battery_weak_cranking"),
        )
        end("end_ok", t("Batterie correcte", "Battery OK"), t("Tension au repos et au démarrage correctes. Si le problème persiste : contrôler la charge et le circuit de démarrage."), Severity.OK)
        end("end_discharged", t("Batterie déchargée", "Battery discharged"), t("Recharger complètement, laisser reposer, retester. Contrôler ensuite la charge (alternateur) et la consommation au repos."), Severity.FAULT)
        end("end_dead", t("Batterie hors service probable", "Battery likely dead"), t("Recharge lente puis test de conductance. Une batterie restée longtemps sous 11,8 V est souvent sulfatée et à remplacer."), Severity.FAULT)
        end("end_weak", t("Batterie faible au démarrage", "Weak under cranking"), t("Remplacer la batterie si le test de conductance le confirme ; sinon contrôler les chutes de tension du démarreur."), Severity.FAULT)
        Procedure(id, t("Diagnostic batterie", "Battery diagnosis", "تشخيص البطارية"),
            t("Contrôle de l'état de charge et de la tenue au démarrage."), "electrical.battery",
            listOf(t("Multimètre"), t("Testeur de conductance (recommandé)")), "rest", steps)
    }

    val charging: Procedure = PB("charging").run {
        measure("idle", t("Tension de charge à ~2000 tr/min", "Charging voltage at ~2000 rpm", "جهد الشحن"),
            t("Moteur tournant ~2000 tr/min, consommateurs coupés, mesure aux bornes batterie."), "V", true,
            t("Attention au ventilateur et à la courroie moteur tournant."),
            Range(15.01, null, t("Surcharge : régulateur défectueux (risque pour la batterie et l'électronique)."), Severity.FAULT, "end_high", "charging_high"),
            Range(13.5, 15.0, t("Charge dans la plage habituelle."), Severity.OK, "load", "charging_ok"),
            Range(12.6, 13.49, t("Tension basse. Possible sur charge pilotée (alternateur géré par le calculateur) : vérifier en charge."), Severity.WARNING, "smart", null),
            Range(null, 12.59, t("Pas de charge : alternateur, courroie, fusible B+, câblage ou commande."), Severity.FAULT, "belt", "charging_low"),
        )
        choice("smart", t("Charge pilotée ?", "Smart charging?"), t("Le véhicule dispose-t-il d'une gestion intelligente de charge (Start&Stop, capteur sur la borne – de la batterie) ?"),
            Option(YES, "load"), Option(NO, "belt", "charging_low", Severity.FAULT))
        measure("load", t("Tension avec consommateurs", "Voltage under load", "الجهد مع الأحمال"),
            t("Allumer phares, ventilation maximale, dégivrage arrière. Moteur ~2000 tr/min."), "V", true, null,
            Range(13.0, null, t("L'alternateur tient la charge."), Severity.OK, "end_ok", "charging_ok"),
            Range(null, 12.99, t("La tension s'effondre en charge : alternateur faible (diodes, balais) ou courroie qui patine."), Severity.FAULT, "belt", "charging_low"),
        )
        choice("belt", t("Courroie et connexions", "Belt and connections"), t("La courroie d'accessoires est-elle en bon état et correctement tendue, et la connexion B+ de l'alternateur serrée et propre ?"),
            Option(YES, "end_alt", "charging_low", Severity.FAULT), Option(NO, "end_belt", "charging_low", Severity.FAULT))
        end("end_ok", t("Charge correcte"), t("Le circuit de charge fonctionne. Si la batterie se décharge : mesurer la consommation au repos."), Severity.OK)
        end("end_high", t("Surcharge"), t("Remplacer le régulateur/alternateur après contrôle de la masse de l'alternateur et de la commande (charge pilotée)."), Severity.FAULT)
        end("end_alt", t("Alternateur suspect"), t("Câblage et courroie corrects : alternateur ou régulateur défaillant (ou commande LIN/calculateur sur charge pilotée)."), Severity.FAULT)
        end("end_belt", t("Entraînement / connexion à réparer"), t("Remplacer ou tendre la courroie, réparer la connexion B+, puis refaire la mesure."), Severity.FAULT)
        Procedure(id, t("Alternateur et charge", "Alternator and charging", "المولد والشحن"),
            t("Contrôle de la tension de charge, à vide et en charge."), "electrical.charging", listOf(t("Multimètre")), "idle", steps)
    }

    val starting: Procedure = PB("starting").run {
        choice("cranks", t("Comportement du démarreur"), t("Que se passe-t-il à l'action sur la clé/le bouton (boîte au point mort ou P) ?"),
            Option(t("Le démarreur tourne lentement"), "vpos"), Option(t("Un clic, rien ne tourne"), "vpos"),
            Option(t("Rien du tout"), "signal"), Option(t("Il tourne normalement"), "end_not_starter", "starter_ok", Severity.INFO))
        measure("vpos", t("Chute de tension côté positif"), t("Pendant l'action du démarreur, mesurer entre la borne + batterie et la borne 30 (gros câble) du démarreur."), "V", true,
            t("Rester à l'écart des pièces en mouvement."),
            Range(null, 0.5, t("Câble positif correct."), Severity.OK, "vneg"),
            Range(0.51, null, t("Résistance excessive côté positif : cosse, câble ou connexion du démarreur."), Severity.FAULT, "end_cable", "vdrop_high"),
        )
        measure("vneg", t("Chute de tension côté masse"), t("Pendant l'action du démarreur, mesurer entre la borne – batterie et le carter du démarreur / bloc moteur."), "V", true, null,
            Range(null, 0.2, t("Masse correcte."), Severity.OK, "signal", "vdrop_ok"),
            Range(0.21, null, t("Masse résistive : tresse de masse, cosse ou point de masse."), Severity.FAULT, "end_cable", "vdrop_high"),
        )
        measure("signal", t("Commande du démarreur (borne 50)"), t("Mesurer la tension sur la borne de commande (50) du démarreur pendant la demande de démarrage."), "V", true, null,
            Range(10.0, null, t("La commande arrive au démarreur."), Severity.OK, "end_starter", "starter_signal_ok"),
            Range(null, 9.99, t("Commande absente ou insuffisante : relais de démarrage, contacteur, sécurité embrayage/sélecteur, antidémarrage ou calculateur."), Severity.FAULT, "end_control", "starter_signal_missing"),
        )
        end("end_not_starter", t("Démarreur hors de cause"), t("Le démarreur entraîne normalement le moteur : rechercher côté carburant, allumage/préchauffage, signal régime ou antidémarrage."), Severity.INFO)
        end("end_cable", t("Câblage de démarrage à réparer"), t("Nettoyer, resserrer ou remplacer le câble/la masse incriminé(e), puis refaire la mesure."), Severity.FAULT)
        end("end_starter", t("Démarreur suspect"), t("Puissance et commande présentes avec batterie correcte : démarreur ou solénoïde défectueux."), Severity.FAULT)
        end("end_control", t("Commande de démarrage à contrôler"), t("Suivre le circuit de commande sur le schéma : fusible, relais, contacteur, sécurités, antidémarrage."), Severity.FAULT)
        Procedure(id, t("Démarreur", "Starter", "المارش"), t("Chutes de tension et commande du démarreur."), "electrical.starting", listOf(t("Multimètre")), "cranks", steps)
    }

    val drain: Procedure = PB("drain").run {
        measure("current", t("Courant au repos", "Rest current", "التيار في الراحة"),
            t("Pince ampèremétrique sur le câble négatif. Véhicule fermé et verrouillé, capot en position 'fermé' sur le contacteur. Attendre la mise en veille (souvent 20 à 60 min)."),
            "mA", false, t("Ne pas débrancher la batterie pendant la mesure sans dispositif de maintien."),
            Range(null, 50.0, t("Consommation au repos normale (valeur générique)."), Severity.OK, "end_ok", "drain_ok"),
            Range(50.01, null, t("Consommation excessive : un circuit reste actif."), Severity.FAULT, "fuses", "drain_high"),
        )
        choice("fuses", t("Localisation par les fusibles"), t("Sans retirer les fusibles, mesurer la chute de tension (mV) aux bornes de chacun. Un fusible présentant une chute de tension indique un circuit actif. Avez-vous trouvé le circuit ?"),
            Option(YES, "end_found", "drain_high", Severity.FAULT), Option(NO, "end_unfused", "drain_high", Severity.FAULT))
        end("end_ok", t("Pas de fuite anormale"), t("Contrôler l'état de la batterie et le circuit de charge."), Severity.OK)
        end("end_found", t("Circuit identifié"), t("Contrôler les consommateurs de ce circuit sur le schéma (éclairage de coffre, module qui ne s'endort pas, accessoire ajouté)."), Severity.FAULT)
        end("end_unfused", t("Circuit non protégé suspect"), t("Contrôler les circuits non fusiblés : alternateur (diode), démarreur, câbles de puissance."), Severity.FAULT)
        Procedure(id, t("Consommation au repos (batterie qui se décharge)", "Parasitic drain", "التسرب في الراحة"),
            t("Mesure et localisation d'une consommation parasite."), "electrical.battery", listOf(t("Pince ampèremétrique"), t("Multimètre")), "current", steps)
    }

    /** Spec example: "5 V supply missing". */
    val sensorReference: Procedure = PB("vref").run {
        measure("at_sensor", t("Référence au connecteur capteur"), t("Contact mis, connecteur débranché : mesurer entre la broche d'alimentation (+5 V) et la masse capteur (voir schéma)."), "V", false, NO_BRIDGE,
            Range(4.8, 5.2, t("Référence correcte : contrôler la masse capteur et le signal."), Severity.OK, "ground", "vref_ok"),
            Range(5.21, 5.99, t("Légèrement haute : vérifier la masse capteur et l'étalonnage du multimètre."), Severity.WARNING, "ground"),
            Range(6.0, null, t("Tension trop haute : court-circuit avec un +12 V probable."), Severity.FAULT, "end_short12", "vref_missing"),
            Range(0.5, 4.79, t("Référence basse : charge excessive (capteur ou fil en court-circuit partiel vers la masse)."), Severity.FAULT, "unplug", "vref_missing"),
            Range(null, 0.49, t("Référence absente."), Severity.FAULT, "fuse", "vref_missing"),
        )
        choice("fuse", t("Fusible et alimentation calculateur"), t("Les fusibles et l'alimentation/masses du calculateur sont-ils corrects (mesure sous charge) ?"),
            Option(YES, "unplug"), Option(NO, "end_supply", "vref_missing", Severity.FAULT))
        choice("unplug", t("Isolation des capteurs"), t("Débranchez un à un les autres capteurs partageant la même référence (selon le schéma et la procédure constructeur). La référence revient-elle après avoir débranché l'un d'eux ?"),
            Option(YES, "end_sensor", "vref_missing", Severity.FAULT), Option(NO, "at_ecu"))
        measure("at_ecu", t("Référence à la sortie du calculateur"), t("Mesurer la référence directement à la broche du calculateur (connecteur branché, sonde arrière adaptée)."), "V", false, null,
            Range(4.8, 5.2, t("Présente au calculateur mais absente au capteur : fil coupé ou connecteur."), Severity.FAULT, "end_wire", "vref_missing"),
            Range(null, 4.79, t("Absente au calculateur alors que capteurs débranchés : rechercher un court-circuit du faisceau vers la masse."), Severity.FAULT, "harness"),
        )
        choice("harness", t("Isolement du faisceau"), t("Contact coupé, connecteur calculateur débranché : le fil de référence est-il isolé de la masse (OL à l'ohmmètre) ?"),
            Option(YES, "end_ecu", "vref_missing", Severity.FAULT), Option(NO, "end_wire_short", "vref_missing", Severity.FAULT))
        measure("ground", t("Masse capteur"), t("Mesurer la chute de tension entre la masse capteur et la borne – batterie, contact mis."), "V", false, null,
            Range(null, 0.1, t("Masse capteur correcte : contrôler le signal et le capteur."), Severity.OK, "end_ok"),
            Range(0.11, null, t("Masse capteur résistive."), Severity.FAULT, "end_wire", "vref_missing"),
        )
        end("end_ok", t("Alimentation et masse correctes"), t("Contrôler le signal du capteur (valeur/oscilloscope) puis le capteur lui-même."), Severity.OK)
        end("end_short12", t("Court-circuit au +12 V"), t("Rechercher le frottement du faisceau contre un fil d'alimentation. Ne pas laisser le contact mis longtemps (risque pour le calculateur)."), Severity.FAULT)
        end("end_supply", t("Alimentation du calculateur"), t("Réparer l'alimentation ou la masse du calculateur avant tout autre contrôle."), Severity.FAULT)
        end("end_sensor", t("Capteur en court-circuit"), t("Le dernier capteur débranché tirait la référence vers la masse : contrôler son connecteur puis le remplacer."), Severity.FAULT)
        end("end_wire", t("Fil ou connecteur défectueux"), t("Réparer le fil/le connecteur entre calculateur et capteur selon les règles constructeur."), Severity.FAULT)
        end("end_wire_short", t("Faisceau en court-circuit à la masse"), t("Localiser le court-circuit (zones de frottement, connecteurs intermédiaires) et réparer."), Severity.FAULT)
        end("end_ecu", t("Calculateur suspect"), t("Faisceau sain, capteurs débranchés, alimentation correcte : sortie de référence du calculateur suspecte. Confirmer avec la documentation avant remplacement (codage/programmation non disponibles ici)."), Severity.FAULT)
        Procedure(id, t("Alimentation 5 V capteur absente", "Missing 5 V sensor supply", "غياب تغذية 5 فولت"),
            t("Recherche méthodique d'une référence 5 V absente ou anormale."), "electrical.sensor_supply", listOf(t("Multimètre"), t("Schéma électrique"), t("Sondes arrière")),
            "at_sensor", steps, NO_BRIDGE)
    }

    val fuseRelay: Procedure = PB("fuse_relay").run {
        measure("fuse_in", t("Tension en entrée de fusible"), t("Circuit activé : mesurer la tension côté alimentation du fusible par rapport à la masse."), "V", true, NO_BRIDGE,
            Range(11.5, null, t("Alimentation présente en amont."), Severity.OK, "fuse_out"),
            Range(null, 11.49, t("Pas d'alimentation en amont du fusible : remonter le circuit (relais principal, contacteur, câble)."), Severity.FAULT, "end_upstream"),
        )
        measure("fuse_out", t("Tension en sortie de fusible"), t("Mesurer côté utilisation du fusible, circuit activé."), "V", true, null,
            Range(11.5, null, t("Fusible correct."), Severity.OK, "relay_coil"),
            Range(null, 11.49, t("Fusible coupé ou mauvais contact : rechercher la cause (court-circuit) avant de le remplacer par un calibre identique."), Severity.FAULT, "end_fuse"),
        )
        choice("relay_coil", t("Commande du relais"), t("Relais : la bobine reçoit-elle son alimentation (+) et sa masse/commande quand le circuit est demandé ?"),
            Option(YES, "relay_contact"), Option(NO, "end_command"))
        measure("relay_contact", t("Chute de tension des contacts"), t("Circuit en fonctionnement, mesurer la chute de tension entre les bornes 30 et 87 du relais."), "V", false, null,
            Range(null, 0.2, t("Contacts du relais corrects."), Severity.OK, "end_ok"),
            Range(0.21, null, t("Contacts résistifs ou relais qui ne colle pas : remplacer le relais."), Severity.FAULT, "end_relay"),
        )
        end("end_ok", t("Fusible et relais corrects"), t("Contrôler la suite du circuit : connecteurs, actionneur, masse."), Severity.OK)
        end("end_upstream", t("Alimentation amont absente"), t("Contrôler le relais principal, le contacteur et les câbles d'alimentation."), Severity.FAULT)
        end("end_fuse", t("Fusible en défaut"), t("Rechercher un court-circuit avec le multimètre avant de remplacer le fusible par un calibre identique."), Severity.FAULT)
        end("end_command", t("Commande du relais absente"), t("Contrôler le circuit de commande (calculateur, interrupteur, câblage) sur le schéma."), Severity.FAULT)
        end("end_relay", t("Relais défectueux"), t("Remplacer le relais par une référence identique."), Severity.FAULT)
        Procedure(id, t("Fusibles et relais", "Fuses and relays", "المصهرات والمرحلات"), t("Contrôle d'un circuit protégé et commandé par relais."),
            "electrical.fuses_relays", listOf(t("Multimètre"), t("Schéma électrique")), "fuse_in", steps, NO_BRIDGE)
    }

    val ground: Procedure = PB("ground").run {
        measure("drop", t("Chute de tension de masse"), t("Circuit en fonctionnement : mesurer entre la masse du composant et la borne – batterie."), "V", false, null,
            Range(null, 0.1, t("Masse excellente."), Severity.OK, "end_ok"),
            Range(0.11, 0.2, t("Masse acceptable pour un circuit de puissance, limite pour un capteur."), Severity.WARNING, "end_ok"),
            Range(0.21, null, t("Masse résistive."), Severity.FAULT, "end_bad"),
        )
        end("end_ok", t("Masse correcte"), t("Rechercher le défaut côté alimentation ou composant."), Severity.OK)
        end("end_bad", t("Masse à réparer"), t("Démonter, nettoyer, resserrer le point de masse ; remplacer la tresse ou réparer le fil."), Severity.FAULT)
        Procedure(id, t("Contrôle des masses", "Ground check", "فحص التأريض"), t("Mesure de chute de tension sous charge, plus fiable qu'une mesure de résistance."),
            "electrical.grounds", listOf(t("Multimètre")), "drop", steps)
    }

    val continuity: Procedure = PB("continuity").run {
        measure("end_to_end", t("Résistance bout à bout"), t("Contact coupé, fil débranché aux deux extrémités : mesurer la résistance du fil."), "Ω", false, null,
            Range(null, 1.0, t("Continuité correcte."), Severity.OK, "to_ground"),
            Range(1.01, null, t("Fil coupé ou résistif."), Severity.FAULT, "end_open"),
        )
        measure("to_ground", t("Isolement par rapport à la masse"), t("Mesurer la résistance entre le fil et la masse (saisir 999999 si le multimètre affiche OL)."), "Ω", false, null,
            Range(100000.0, null, t("Fil isolé de la masse."), Severity.OK, "end_ok"),
            Range(null, 99999.0, t("Court-circuit (franc ou partiel) vers la masse."), Severity.FAULT, "end_short"),
        )
        end("end_ok", t("Faisceau sain"), t("Fil continu et isolé. Contrôler aussi l'isolement vis-à-vis des fils voisins si le défaut est intermittent (bouger le faisceau pendant la mesure)."), Severity.OK)
        end("end_open", t("Coupure"), t("Localiser la coupure (connecteurs intermédiaires, zones de pliage) et réparer avec des manchons étanches."), Severity.FAULT)
        end("end_short", t("Court-circuit à la masse"), t("Débrancher les connecteurs intermédiaires pour isoler le tronçon en défaut, puis réparer."), Severity.FAULT)
        Procedure(id, t("Continuité et court-circuit", "Continuity and short circuit", "الاستمرارية والدارة القصيرة"),
            t("Recherche de coupure et de court-circuit sur un fil."), "electrical.wiring", listOf(t("Multimètre"), t("Schéma électrique")), "end_to_end", steps)
    }

    val actuator: Procedure = PB("actuator").run {
        measure("supply", t("Alimentation de l'actionneur"), t("Connecteur branché (sonde arrière), actionneur commandé : mesurer l'alimentation par rapport à la masse."), "V", true, NO_BRIDGE,
            Range(11.0, null, t("Alimentation présente."), Severity.OK, "command"),
            Range(null, 10.99, t("Alimentation absente ou faible : fusible, relais, câble."), Severity.FAULT, "end_supply"),
        )
        choice("command", t("Commande"), t("La commande (masse pilotée / signal PWM) est-elle présente quand l'actionneur est sollicité (lampe témoin LED, oscilloscope ou test actionneur de l'outil) ?"),
            Option(YES, "end_actuator"), Option(NO, "end_command"))
        end("end_supply", t("Alimentation à réparer"), t("Suivre la procédure Fusibles et relais."), Severity.FAULT)
        end("end_actuator", t("Actionneur suspect"), t("Alimentation et commande présentes : contrôler la résistance de l'actionneur (valeur constructeur) et son fonctionnement mécanique."), Severity.FAULT)
        end("end_command", t("Commande absente"), t("Contrôler le fil de commande jusqu'au calculateur ; calculateur suspect seulement après contrôle du faisceau, des alimentations et des masses."), Severity.FAULT)
        Procedure(id, t("Actionneur (électrovanne, moteur, relais)", "Actuator", "المشغل"), t("Alimentation et commande d'un actionneur."),
            "electrical.actuators", listOf(t("Multimètre"), t("Lampe témoin LED"), t("Oscilloscope (option)")), "supply", steps, NO_BRIDGE)
    }

    val all: List<Procedure> = listOf(battery, charging, starting, drain, sensorReference, fuseRelay, ground, continuity, actuator)

    fun byId(id: String): Procedure? = all.firstOrNull { it.id == id }
}
