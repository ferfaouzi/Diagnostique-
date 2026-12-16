#!/usr/bin/env python3
"""Builds the GENERIC wiring library (no vehicle-specific data, no wire colours).

Everything here is general automotive engineering knowledge and is tagged status GENERIC.
Vehicle-specific schematics (colours, pin numbers, sections) must come from documentation the
user is entitled to use, imported as a JSON pack (see docs/FORMAT_CABLAGE.md).
"""
import json, os, sys

OUT = os.path.join(os.path.dirname(__file__), "..", "..", "app", "src", "main", "assets", "wiring", "generic_wiring.json")

def T(fr, en="", ar=""):
    return {"fr": fr, "en": en, "ar": ar}

GEN = {"status": "GENERIC"}

components, connectors, pins, wires, fuses, relays, grounds, splices, diagrams, gearboxes, specs = [], [], [], [], [], [], [], [], [], [], []

def comp(id, fr, en, ar, cat, menus, desc, loc="", op="", diag=(), dtcs=(), typical=(), safety=None, nores=False, desc_en=""):
    c = {"id": id, "name": T(fr, en, ar), "category": cat, "menus": list(menus), "description": T(desc, desc_en),
         "location": T(loc), "operation": T(op), "diagnosis": [T(d) for d in diag], "relatedDtcs": list(dtcs),
         "typicalConnectors": list(typical), "provenance": GEN}
    if safety: c["safety"] = T(safety)
    if nores: c["noResistanceMeasurement"] = True
    components.append(c)

def tconn(id, fr, comp_id, roles, note="", rows=1):
    """Typical (generic) connector: pins are labelled by letter, NOT by real pin number."""
    letters = [chr(ord("A") + i) for i in range(len(roles))]
    connectors.append({"id": id, "name": T(fr), "kind": "COMPONENT", "componentId": comp_id, "pinCount": len(roles), "rows": rows,
                       "pinOrder": letters,
                       "viewNote": T("Configuration type – les lettres désignent des fonctions, pas les numéros réels des broches. "
                                     "Numérotation, ordre et couleurs : selon la référence et le véhicule. " + note,
                                     "Typical layout – letters are functions, not real pin numbers. Numbering, order and colours depend on part number and vehicle."),
                       "provenance": GEN})
    for l, (role, fn, exp) in zip(letters, roles):
        p = {"connectorId": id, "pin": l, "role": role, "function": T(fn), "provenance": GEN}
        if exp: p["expected"] = T(exp)
        pins.append(p)

def spec(id, comp_id, param, mn, mx, unit, cond):
    specs.append({"id": id, "componentId": comp_id, "parameter": T(param), "min": mn, "max": mx, "unit": unit,
                  "conditions": T(cond + " Ordre de grandeur générique : la valeur du constructeur pour la référence exacte prime."), "provenance": GEN})

V5 = "≈ 5 V contact mis (référence du calculateur)."
VB = "Tension batterie (contact mis / relais commandé)."
GND = "≈ 0 V ; chute < 0,2 V en charge."

# ---------------- A. Gestion moteur ----------------
comp("maf", "Débitmètre d'air (MAF)", "Mass air flow sensor (MAF)", "حساس تدفق الهواء", "ENGINE", ["engine", "sensors", "maf"],
     "Mesure la masse d'air aspirée (film ou fil chaud). Le calculateur en déduit la quantité de carburant (essence) ou pilote l'EGR et limite la fumée (diesel).",
     "Sur le conduit d'admission, entre le boîtier de filtre à air et le turbo ou le papillon.",
     "Un élément chauffé est refroidi par le flux d'air ; l'électronique intégrée convertit le courant de chauffe en tension analogique ou en fréquence. Certaines versions intègrent la sonde de température d'air.",
     ["Lire les codes et la valeur MAF en direct (g/s) : comparer ralenti et accélération.", "Contrôler alimentation, masse et référence au connecteur branché.",
      "Contrôler la variation du signal en accélérant ; débrancher pour comparer le comportement moteur.", "Rechercher une prise d'air entre débitmètre et moteur (valeur trop basse)."],
     ["P0100", "P0101", "P0102", "P0103", "P0104", "P0110", "P0112", "P0113"], ["gc_maf_3", "gc_maf_4", "gc_maf_5", "gc_maf_freq"])
tconn("gc_maf_3", "Débitmètre analogique 3 fils (type)", "maf", [("SUPPLY_RELAY", "Alimentation +12 V", VB), ("GROUND", "Masse", GND), ("SIGNAL_ANALOG", "Signal débit d'air", "Tension variable croissante avec le débit (≈ 1 V ralenti, jusqu'à ≈ 4,5 V pleine charge selon référence).")])
tconn("gc_maf_4", "Débitmètre analogique 4 fils (type)", "maf", [("SUPPLY_RELAY", "Alimentation +12 V", VB), ("GROUND", "Masse puissance", GND), ("SENSOR_GROUND", "Masse capteur (retour calculateur)", GND), ("SIGNAL_ANALOG", "Signal débit d'air", "Tension variable avec le débit.")])
tconn("gc_maf_5", "Débitmètre 5 fils avec température d'air (type)", "maf", [("SUPPLY_RELAY", "Alimentation +12 V", VB), ("GROUND", "Masse", GND), ("SIGNAL_ANALOG", "Signal débit d'air", "Tension variable avec le débit."), ("SENSOR_REFERENCE", "Référence 5 V ou masse capteur (selon référence)", "Selon référence : ≈ 5 V ou ≈ 0 V."), ("SIGNAL_ANALOG", "Signal température d'air (CTN)", "Tension décroissante quand l'air se réchauffe.")],
      "Sur certains débitmètres à 5 broches, une broche n'est pas utilisée et la température d'air est absente.")
tconn("gc_maf_freq", "Débitmètre numérique à fréquence (type)", "maf", [("SUPPLY_RELAY", "Alimentation +12 V", VB), ("GROUND", "Masse", GND), ("SIGNAL_FREQUENCY", "Signal fréquence débit d'air", "Signal carré 0–5 V, fréquence croissante avec le débit (ordre de grandeur : quelques kHz).")])

comp("map", "Capteur de pression d'admission (MAP)", "Manifold absolute pressure sensor", "حساس ضغط السحب", "ENGINE", ["engine", "sensors", "turbo_egr"],
     "Mesure la pression absolue dans le collecteur d'admission (et souvent la température d'air).", "Sur le collecteur d'admission ou la tubulure après le turbo.",
     "Pont piézorésistif alimenté en 5 V ; tension de sortie proportionnelle à la pression.",
     ["Contact mis moteur arrêté : la valeur doit être proche de la pression atmosphérique (≈ 100 kPa au niveau de la mer).", "Comparer avec le capteur de pression atmosphérique.", "Vérifier le tuyau de prise de pression s'il existe."],
     ["P0105", "P0106", "P0107", "P0108", "P0235", "P0236", "P0237", "P0238"], ["gc_sensor_3", "gc_map_4"])
tconn("gc_sensor_3", "Capteur actif 3 fils (type)", None, [("SENSOR_REFERENCE", "Référence 5 V", V5), ("SENSOR_GROUND", "Masse capteur", GND), ("SIGNAL_ANALOG", "Signal", "Tension variable entre ≈ 0,2 et ≈ 4,8 V.")])
tconn("gc_map_4", "Capteur pression + température 4 fils (type)", "map", [("SENSOR_REFERENCE", "Référence 5 V", V5), ("SENSOR_GROUND", "Masse capteur", GND), ("SIGNAL_ANALOG", "Signal pression", "Tension croissante avec la pression."), ("SIGNAL_ANALOG", "Signal température d'air (CTN)", "Tension décroissante quand la température augmente.")])
comp("boost_sensor", "Capteur de pression de suralimentation", "Boost pressure sensor", "حساس ضغط التوربو", "ENGINE", ["engine", "sensors", "turbo_egr"],
     "Mesure la pression après le turbocompresseur pour la régulation de suralimentation.", "Sur la tubulure d'admission après l'échangeur.", "", ["Comparer consigne et pression mesurée en données en direct.", "Contrôler les durites et l'échangeur (fuites)."],
     ["P0235", "P0236", "P0237", "P0238", "P0299", "P0234"], ["gc_sensor_3", "gc_map_4"])
comp("iat", "Sonde de température d'air", "Intake air temperature sensor", "حساس حرارة الهواء", "ENGINE", ["engine", "sensors"],
     "Thermistance CTN (résistance qui baisse quand la température monte).", "Dans le conduit d'admission, souvent intégrée au débitmètre ou au capteur MAP.", "",
     ["Moteur froid : valeur proche de la température ambiante.", "Mesurer la résistance connecteur débranché et comparer à la courbe constructeur."], ["P0110", "P0111", "P0112", "P0113"], ["gc_ntc_2"])
tconn("gc_ntc_2", "Sonde de température CTN 2 fils (type)", None, [("SIGNAL_ANALOG", "Signal (alimenté par résistance de tirage à 5 V)", "≈ 5 V débranchée ; tension décroissante quand la température monte."), ("SENSOR_GROUND", "Masse capteur", GND)])
comp("ect", "Sonde de température moteur", "Engine coolant temperature sensor", "حساس حرارة المحرك", "ENGINE", ["engine", "sensors"],
     "Thermistance CTN dans le circuit de refroidissement ; sert à l'injection, au ventilateur et à l'affichage.", "Sur le boîtier de sortie d'eau ou la culasse.", "",
     ["Comparer la valeur OBD à un thermomètre.", "Résistance connecteur débranché selon la courbe constructeur.", "Une valeur figée à −40 °C indique souvent un circuit ouvert."], ["P0115", "P0116", "P0117", "P0118", "P0128"], ["gc_ntc_2"])
spec("s_ntc_20", "ect", "Résistance CTN à 20 °C", 2000, 3000, "Ω", "Sonde débranchée, à 20 °C.")
spec("s_ntc_80", "ect", "Résistance CTN à 80 °C", 250, 400, "Ω", "Sonde débranchée, moteur chaud.")
comp("ckp", "Capteur de position vilebrequin (PMH / régime)", "Crankshaft position sensor", "حساس موضع العمود المرفقي", "ENGINE", ["engine", "sensors"],
     "Indique le régime et la position du vilebrequin (cible dentée avec dent(s) manquante(s)). Sans signal, le moteur ne démarre pas.", "Face au volant moteur ou à une cible sur le vilebrequin.",
     "Inductif (2 fils, tension alternative générée) ou à effet Hall / magnétorésistif (3 fils, signal carré).",
     ["Vérifier le régime au démarreur dans les données en direct.", "Inductif : résistance du bobinage et tension alternative au démarreur.", "Hall : alimentation, masse et signal carré à l'oscilloscope.", "Contrôler l'entrefer et la propreté (limaille)."],
     ["P0335", "P0336", "P0337", "P0338", "P0339"], ["gc_ind_2", "gc_hall_3"])
tconn("gc_ind_2", "Capteur inductif 2 fils (+ blindage) (type)", None, [("SIGNAL_ANALOG", "Signal + (bobinage)", "Tension alternative au démarreur (quelques volts crête, augmente avec le régime)."), ("SIGNAL_ANALOG", "Signal − (bobinage)", "Tension alternative.")], "Le blindage, s'il existe, est relié à la masse côté calculateur seulement.")
tconn("gc_hall_3", "Capteur à effet Hall 3 fils (type)", None, [("SENSOR_REFERENCE", "Alimentation (5 V ou 12 V selon capteur)", "5 V ou tension batterie selon conception."), ("SENSOR_GROUND", "Masse", GND), ("SIGNAL_DIGITAL", "Signal carré", "Signal 0 V / 5 V (ou 12 V) qui commute à chaque dent.")])
spec("s_ind_res", "ckp", "Résistance bobinage capteur inductif", 200, 1500, "Ω", "Capteur débranché, à 20 °C.")
comp("cmp", "Capteur d'arbre à cames (AAC)", "Camshaft position sensor", "حساس عمود الكامات", "ENGINE", ["engine", "sensors"],
     "Identifie le cylindre en phase de compression (séquentiel, injecteurs-pompes, déphaseurs).", "Sur la culasse, en bout ou au-dessus de l'arbre à cames.", "",
     ["Contrôle comme un capteur Hall.", "Code de corrélation vilebrequin/arbre : vérifier le calage de distribution."], ["P0340", "P0341", "P0342", "P0343", "P0016", "P0017"], ["gc_hall_3"])
comp("o2", "Sonde lambda", "Oxygen (lambda) sensor", "حساس الأكسجين", "ENGINE", ["engine", "sensors"],
     "Mesure l'oxygène dans les gaz d'échappement. Amont : régulation de richesse ; aval : surveillance du catalyseur.", "Sur la ligne d'échappement, avant et après le catalyseur.",
     "Binaire (zircone, 0,1–0,9 V) ou large bande (courant de pompe, 5 à 6 fils). Chauffage intégré.",
     ["Moteur chaud : sonde binaire amont oscillant entre ≈ 0,1 et ≈ 0,9 V.", "Contrôler le chauffage (alimentation et résistance).", "Corrections de richesse en données en direct."],
     ["P0130", "P0131", "P0132", "P0133", "P0134", "P0135", "P0136", "P0141", "P0171", "P0172"], ["gc_o2_4", "gc_o2_wb"])
tconn("gc_o2_4", "Sonde lambda binaire chauffée 4 fils (type)", "o2", [("SUPPLY_RELAY", "Alimentation chauffage +12 V", VB), ("ACTUATOR_CONTROL", "Commande chauffage (masse pilotée)", "Commuté par le calculateur."), ("SIGNAL_ANALOG", "Signal sonde", "0,1–0,9 V oscillant moteur chaud en boucle fermée."), ("SENSOR_GROUND", "Masse signal", GND)], "Couleurs souvent standardisées par le fabricant de sonde, mais à vérifier pour chaque référence.")
tconn("gc_o2_wb", "Sonde lambda large bande 5–6 fils (type)", "o2", [("SUPPLY_RELAY", "Alimentation chauffage", VB), ("ACTUATOR_CONTROL", "Commande chauffage", "Commuté par le calculateur."), ("SIGNAL_ANALOG", "Courant de pompe Ip", "Mesure par le calculateur – ne pas forcer de tension."), ("SIGNAL_ANALOG", "Tension de Nernst Vs", "≈ 0,45 V régulés."), ("SENSOR_GROUND", "Masse virtuelle", "≈ 2,5 V par rapport à la masse sur de nombreux calculateurs."), ("OTHER", "Résistance de calibrage (si présente)", "Selon fabricant.")])
spec("s_o2_heater", "o2", "Résistance chauffage sonde lambda", 2, 15, "Ω", "Sonde débranchée, à 20 °C ; dépend fortement du type.")
comp("throttle", "Papillon motorisé", "Electronic throttle body", "صمام الخانق الإلكتروني", "ENGINE", ["engine", "sensors"],
     "Moteur électrique commandé en pont en H et deux capteurs de position redondants.", "Entre le conduit d'admission et le collecteur.", "",
     ["Comparer les deux signaux de position (évoluent en sens inverse ou avec un écart constant selon conception).", "Nettoyer et réaliser l'apprentissage selon la procédure constructeur.", "Ne pas forcer le volet à la main contact mis."],
     ["P0120", "P0121", "P0122", "P0123", "P0220", "P0221", "P0222", "P0223", "P2101", "P2135"], ["gc_etb_6"])
tconn("gc_etb_6", "Papillon motorisé 6 fils (type)", "throttle", [("ACTUATOR_CONTROL", "Moteur +", "Commande PWM en pont en H."), ("ACTUATOR_CONTROL", "Moteur −", "Commande PWM en pont en H."), ("SENSOR_REFERENCE", "Référence 5 V capteurs", V5), ("SENSOR_GROUND", "Masse capteurs", GND), ("SIGNAL_ANALOG", "Position 1", "Tension variable avec l'ouverture."), ("SIGNAL_ANALOG", "Position 2", "Tension variable, redondante.")])
comp("egr", "Vanne EGR", "EGR valve", "صمام إعادة تدوير غازات العادم", "ENGINE", ["engine", "turbo_egr"],
     "Réintroduit une partie des gaz d'échappement à l'admission pour réduire les NOx. Ne jamais la supprimer ni la désactiver (illégal).",
     "Entre collecteur d'échappement et admission.", "Pneumatique (pilotée par électrovanne de dépression) ou électrique avec capteur de position.",
     ["Comparer consigne et position en données en direct.", "Contrôler l'encrassement et la commande.", "Pneumatique : contrôler l'électrovanne et la dépression."],
     ["P0400", "P0401", "P0402", "P0403", "P0404", "P0405", "P0406"], ["gc_egr_5", "gc_solenoid_2"])
tconn("gc_egr_5", "Vanne EGR électrique avec recopie 5 fils (type)", "egr", [("ACTUATOR_CONTROL", "Moteur +", "Commande PWM."), ("ACTUATOR_CONTROL", "Moteur −", "Commande PWM."), ("SENSOR_REFERENCE", "Référence 5 V", V5), ("SENSOR_GROUND", "Masse capteur", GND), ("SIGNAL_ANALOG", "Position", "Tension variable avec l'ouverture.")])
tconn("gc_solenoid_2", "Électrovanne / actionneur 2 fils (type)", None, [("ACTUATOR_SUPPLY", "Alimentation +12 V", VB), ("ACTUATOR_CONTROL", "Commande (masse pilotée par le calculateur)", "Signal PWM ou tout-ou-rien vers la masse.")])
comp("inj_petrol", "Injecteurs essence", "Petrol injectors", "حاقنات البنزين", "ENGINE", ["engine", "injectors"],
     "Électrovannes alimentées en +12 V et commandées à la masse par le calculateur (injection indirecte). L'injection directe utilise des tensions de commande élevées.",
     "Sur la rampe d'injection.", "", ["Comparer la résistance des injecteurs entre eux.", "Lampe témoin LED ou oscilloscope sur la commande au démarreur.", "Injection directe : commande haute tension, ne pas utiliser de lampe témoin."],
     ["P0200", "P0201", "P0202", "P0203", "P0204", "P0261", "P0262", "P0264", "P0265", "P0267", "P0268", "P0270", "P0271"], ["gc_solenoid_2"],
     safety="Injection directe essence : tension de commande de plusieurs dizaines de volts – ne pas toucher les broches moteur tournant.")
spec("s_inj_hi", "inj_petrol", "Résistance injecteur haute impédance", 11, 17, "Ω", "Injecteur débranché, à 20 °C (injection indirecte).")
comp("inj_diesel", "Injecteurs diesel", "Diesel injectors", "حاقنات الديزل", "ENGINE", ["engine", "injectors"],
     "Common rail (électromagnétiques ou piézoélectriques), injecteurs-pompes ou injecteurs mécaniques sur pompe distributrice.",
     "Dans la culasse.", "", ["Test de retour (débit de fuite) moteur tournant.", "Corrections de débit par cylindre en données constructeur.", "Piézo : tension de commande élevée."],
     ["P0200", "P0201", "P0202", "P0203", "P0204", "P0263", "P0266", "P0269", "P0272"], ["gc_solenoid_2"],
     safety="Haute pression carburant (jusqu'à plus de 2000 bar) et tension de commande élevée (jusqu'à environ 200 V pour les piézo) : ne jamais intervenir moteur tournant, attendre la chute de pression.")
comp("coil", "Bobines d'allumage", "Ignition coils", "ملفات الإشعال", "ENGINE", ["engine"],
     "Transforment le 12 V en haute tension pour les bougies. Bobine crayon avec module intégré (3–4 fils) ou bloc bobines.", "Sur la culasse, au-dessus des bougies.", "",
     ["Permuter les bobines pour voir si le raté suit.", "Bobine avec module : alimentation, masse, signal de commande à l'oscilloscope.", "Bobine sans module : résistance primaire et secondaire."],
     ["P0300", "P0301", "P0302", "P0303", "P0304", "P0351", "P0352", "P0353", "P0354"], ["gc_coil_4"],
     safety="Haute tension secondaire : ne pas toucher bobine ni fils moteur tournant.")
tconn("gc_coil_4", "Bobine crayon avec module 4 fils (type)", "coil", [("SUPPLY_IGNITION", "Alimentation +12 V", VB), ("GROUND", "Masse puissance", GND), ("SIGNAL_DIGITAL", "Commande calculateur", "Impulsions 0–5 V à chaque allumage."), ("SENSOR_GROUND", "Masse signal", GND)])
spec("s_coil_prim", "coil", "Résistance primaire bobine (sans module)", 0.3, 1.5, "Ω", "Bobine débranchée, à 20 °C.")
comp("glow", "Bougies de préchauffage", "Glow plugs", "شمعات التسخين", "ENGINE", ["engine"],
     "Chauffent la chambre de combustion au démarrage à froid (diesel). Pilotées par un relais ou un boîtier de préchauffage.", "Dans la culasse, une par cylindre.", "",
     ["Mesurer le courant de chaque bougie (pince ampèremétrique) ou la résistance bougie débranchée.", "Contrôler le relais / boîtier et son fusible de puissance."],
     ["P0380", "P0381", "P0382", "P0670", "P0671", "P0672", "P0673", "P0674"], [], safety="Courant élevé et bougies très chaudes après fonctionnement.")
spec("s_glow", "glow", "Résistance bougie de préchauffage métallique", 0.3, 2.0, "Ω", "Bougie démontée ou fil débranché, à froid ; les bougies céramiques diffèrent.")
comp("fuel_reg", "Régulateur de pression carburant", "Fuel pressure regulator", "منظم ضغط الوقود", "ENGINE", ["engine", "injectors"],
     "Régule la pression d'alimentation ou la pression du rail (électrovanne de régulation de débit/pression sur common rail).", "Sur la pompe haute pression ou le rail.", "",
     ["Comparer consigne et pression rail en données en direct.", "Contrôler la commande PWM et la résistance de l'électrovanne."], ["P0087", "P0088", "P0089", "P0090", "P0091", "P0092"], ["gc_solenoid_2"])
comp("fuel_pump", "Pompe à carburant", "Fuel pump", "مضخة الوقود", "ENGINE", ["engine"],
     "Pompe électrique de gavage dans le réservoir, commandée par relais ou module de commande (vitesse variable).", "Dans le réservoir (sous la banquette ou le plancher).", "",
     ["Écouter l'amorçage contact mis.", "Mesurer la tension à la pompe en fonctionnement et la chute de tension sur la masse.", "Mesurer pression et débit."], ["P0230", "P0231", "P0232", "P0087"], ["gc_pump_2"],
     safety="Risque d'incendie : pas d'étincelle près du réservoir ; débrancher la batterie avant intervention.")
tconn("gc_pump_2", "Pompe à carburant 2 fils (type)", "fuel_pump", [("SUPPLY_RELAY", "Alimentation (relais de pompe)", "Tension batterie pendant l'amorçage et moteur tournant."), ("GROUND", "Masse", GND)], "Souvent dans un connecteur commun avec la jauge (4 à 6 broches).")
comp("rail_sensor", "Capteur de pression rail", "Fuel rail pressure sensor", "حساس ضغط السكة", "ENGINE", ["engine", "sensors", "injectors"],
     "Mesure la pression dans le rail common rail ou d'injection directe.", "Sur le rail.", "", ["Contact mis moteur arrêté : pression proche de 0 après chute.", "Comparer consigne et mesure."],
     ["P0190", "P0191", "P0192", "P0193", "P0087", "P0088"], ["gc_sensor_3"], safety="Ne jamais desserrer le capteur ou un raccord sous pression.")
comp("boost_valve", "Électrovanne de commande turbo", "Turbo control solenoid", "صمام التحكم بالتوربو", "ENGINE", ["engine", "turbo_egr"],
     "Module la dépression (ou la pression) appliquée à l'actionneur de géométrie variable ou à la wastegate.", "Près du turbo ou sur la tôle d'auvent.", "",
     ["Contrôler la commande PWM et la résistance.", "Vérifier les durites de dépression et l'étanchéité de la pompe à vide."], ["P0243", "P0244", "P0245", "P0246", "P0299", "P0234"], ["gc_solenoid_2"])
comp("turbo_actuator", "Actionneur de turbo", "Turbo actuator", "مشغل التوربو", "ENGINE", ["engine", "turbo_egr"],
     "Pneumatique (membrane) ou électrique avec capteur de position (géométrie variable ou wastegate).", "Sur le carter du turbocompresseur.", "",
     ["Vérifier la course de la tige (pneumatique) avec une pompe à vide.", "Électrique : comparer consigne et position, apprentissage constructeur."], ["P0299", "P0234", "P2563", "P0045"], ["gc_egr_5"])

# ---------------- B. Système électrique ----------------
comp("alternator", "Alternateur", "Alternator", "المولد", "ELECTRICAL", ["cabin", "measures"],
     "Produit le courant de charge ; régulateur intégré, commandé parfois par le calculateur (LIN, borne DFM).", "Entraîné par la courroie d'accessoires.", "",
     ["Tension de charge moteur tournant (≈ 13,5–14,8 V selon gestion).", "Chute de tension sur le câble B+ et la masse sous forte charge.", "Ondulation (diodes) à l'oscilloscope ou au calibre V alternatif."],
     ["P0560", "P0562", "P0563", "P0620", "P0622"], [], safety="Ne jamais débrancher la batterie moteur tournant.")
comp("starter", "Démarreur", "Starter motor", "المارش", "ELECTRICAL", ["cabin", "measures"],
     "Moteur électrique de forte puissance avec solénoïde (borne 50 de commande, borne 30 de puissance).", "Contre le carter d'embrayage / convertisseur.", "",
     ["Tension borne 50 pendant l'action démarreur.", "Chute de tension sur le câble + et la masse au démarreur (< 0,5 V chacun, ordre de grandeur).", "Tension batterie au démarreur ≥ 9,6 V."],
     [], [], safety="Courant de plusieurs centaines d'ampères : protéger la borne 30, débrancher la batterie avant dépose.")
comp("battery", "Batterie", "Battery", "البطارية", "ELECTRICAL", ["cabin", "fuses", "measures"],
     "Batterie plomb (standard, EFB, AGM). Les véhicules start-stop ont un capteur de batterie (IBS) sur la borne négative.", "Compartiment moteur, coffre ou sous un siège.", "",
     ["Tension au repos après 1 h : ≈ 12,6 V chargée.", "Test de démarrage (≥ 9,6 V).", "Contrôle au testeur de conductance.", "Remplacement AGM/EFB : codage du type de batterie selon constructeur."],
     ["P0560", "P0562", "P0563"], [], safety="Hydrogène explosif : pas d'étincelle ; débrancher le − en premier, rebrancher en dernier.")
comp("fusebox", "Boîte à fusibles", "Fuse box", "علبة المنصهرات", "ELECTRICAL", ["fuses"],
     "Répartit et protège les alimentations. Emplacements et calibres : selon le véhicule (couvercle et notice).", "Compartiment moteur, planche de bord, coffre.", "",
     ["Contrôler un fusible en place : tension des deux côtés (pas de chute).", "Remplacer uniquement par le même calibre.", "Un fusible qui grille de nouveau = court-circuit à rechercher."], [], [],
     safety="Ne jamais remplacer un fusible par un calibre supérieur ni le ponter.")
comp("relay", "Relais", "Relay", "المرحل", "ELECTRICAL", ["fuses"],
     "Interrupteur commandé : bobine 85–86, contact de puissance 30–87 (87a au repos sur les inverseurs), numérotation DIN 72552.", "Boîte à fusibles/relais.", "",
     ["Écouter/sentir le claquement à la commande.", "Tension sur 87 relais commandé.", "Bobine : 50–120 Ω environ (ordre de grandeur), relais déposé."], [], ["gc_relay_4"])
connectors.append({"id": "gc_relay_4", "name": T("Relais ISO 4 broches (numérotation DIN 72552)"), "kind": "RELAY_SOCKET", "componentId": "relay", "pinCount": 4, "rows": 2,
                   "pinOrder": ["30", "85", "86", "87"], "viewNote": T("Numéros de bornes normalisés DIN 72552, imprimés sur le relais. Disposition physique selon le relais."), "provenance": GEN})
for p, role, fn, exp in [("30", "SUPPLY_PERMANENT", "Entrée de puissance (+ batterie, via fusible)", "Tension batterie."), ("85", "GROUND", "Bobine (souvent côté masse / commande calculateur)", "≈ 0 V relais commandé."),
                         ("86", "SUPPLY_IGNITION", "Bobine (souvent côté + commande)", "Tension batterie relais commandé."), ("87", "SUPPLY_RELAY", "Sortie de puissance", "Tension batterie relais commandé, 0 V au repos.")]:
    pins.append({"connectorId": "gc_relay_4", "pin": p, "role": role, "function": T(fn), "expected": T(exp), "provenance": GEN})
spec("s_relay_coil", "relay", "Résistance bobine relais 12 V", 50, 120, "Ω", "Relais déposé.")
comp("ecu", "Calculateur moteur (ECU)", "Engine control unit", "حاسوب المحرك", "ELECTRICAL", ["ecu", "engine"],
     "Reçoit les capteurs et pilote les actionneurs. Alimentations permanente (30), après contact (15), relais principal (87) et plusieurs masses.",
     "Compartiment moteur ou sous la planche de bord.", "",
     ["Contrôler toutes les alimentations et masses au connecteur branché avant de suspecter le calculateur.", "Une référence 5 V écroulée peut venir d'un capteur en court-circuit.", "Codage, programmation et échange : outil constructeur (non disponible dans l'application)."],
     ["P0600", "P0601", "P0602", "P0603", "P0604", "P0605", "P0606", "P0641", "P0651"], [], nores=True,
     safety="Ne pas mesurer de résistance sur les broches du calculateur ; débrancher la batterie avant de débrancher le calculateur ; précautions antistatiques.")
comp("bcm", "Boîtier de servitude (BCM)", "Body control module", "وحدة التحكم بالهيكل", "BODY", ["cabin", "ecu"],
     "Gère éclairage, essuyage, verrouillage, vitres, alarme selon le véhicule. Communique sur CAN/LIN.", "Planche de bord ou boîte à fusibles habitacle.", "",
     ["Contrôler alimentations, masses et réseau CAN.", "Lecture des défauts : outil constructeur (non accessible en OBD2 générique)."], ["U0140"], [], nores=True)
comp("cabin_unit", "Boîtier habitacle / combiné", "Cabin unit / instrument cluster", "وحدة المقصورة", "BODY", ["cabin"],
     "Boîtier fusibles/relais intelligent ou combiné d'instruments selon architecture.", "Sous la planche de bord.", "", ["Contrôler alimentations, masses et communication."], ["U0155"], [], nores=True)
comp("abs_ecu", "Calculateur ABS / ESP", "ABS / ESP control unit", "حاسوب ABS", "CHASSIS", ["abs", "ecu"],
     "Bloc hydraulique et calculateur : capteurs de roue, pompe, électrovannes, capteur d'embardée.", "Compartiment moteur, près du maître-cylindre.", "",
     ["Codes non lisibles avec l'OBD2 générique (outil multimarque ou constructeur nécessaire).", "Contrôler fusibles de forte intensité (pompe, électrovannes) et masses.", "Purge et calibrations : outil constructeur."],
     ["C0035", "C0040", "C0045", "C0050", "U0121"], [], nores=True, safety="Système de freinage : toute intervention doit être suivie d'un essai et d'une purge conforme.")
comp("airbag_ecu", "Calculateur airbag", "Airbag control unit", "حاسوب الوسائد الهوائية", "CHASSIS", ["abs", "cabin"],
     "Commande les déclencheurs pyrotechniques (airbags, prétensionneurs).", "Tunnel central.", "",
     ["Diagnostic uniquement avec l'outil adapté.", "Débrancher la batterie et attendre le délai constructeur avant toute intervention.", "Aucune mesure ohmique sur les déclencheurs ni les connecteurs (jaunes)."],
     ["B0001", "B0002", "U0151"], [], nores=True, safety="Pyrotechnie : risque de déclenchement. Aucune mesure de résistance ; connecteurs jaunes ; procédure constructeur obligatoire.")
comp("eps", "Direction assistée électrique", "Electric power steering", "التوجيه المعزز الكهربائي", "CHASSIS", ["abs"],
     "Moteur électrique d'assistance, capteur de couple et d'angle, calculateur dédié.", "Sur la colonne ou la crémaillère.", "",
     ["Contrôler l'alimentation de puissance (fusible forte intensité) et la masse.", "Calibration du capteur d'angle : outil constructeur."], ["C0545", "U0131"], [], nores=True)

# ---------------- C. Transmission ----------------
for id, fr, en, ar, desc, dtcs in [
    ("tcu", "Calculateur de boîte (TCU)", "Transmission control unit", "حاسوب علبة السرعات", "Pilote les électrovannes et embrayages ; souvent intégré à la mécatronique sur les boîtes à double embrayage.", ["P0700", "P0715", "P0720", "P0705", "U0101"]),
    ("speed_sensor", "Capteurs de vitesse de boîte", "Transmission speed sensors", "حساسات سرعة العلبة", "Vitesse d'entrée (turbine), d'arbres intermédiaires et de sortie ; inductifs ou à effet Hall.", ["P0715", "P0716", "P0717", "P0720", "P0721", "P0722"]),
    ("range_sensor", "Capteur de position du sélecteur", "Range / selector position sensor", "حساس موضع ذراع التبديل", "Indique P, R, N, D au calculateur ; autorise le démarrage en P/N.", ["P0705", "P0706", "P0707", "P0708"]),
    ("tcc", "Convertisseur de couple", "Torque converter", "محول العزم", "Couplage hydraulique avec embrayage de pontage piloté par électrovanne.", ["P0740", "P0741", "P0742", "P0743"]),
    ("gear_solenoids", "Électrovannes de boîte", "Transmission solenoids", "صمامات علبة السرعات", "Électrovannes tout-ou-rien ou proportionnelles (pression) commandées par le TCU.", ["P0750", "P0755", "P0760", "P0765", "P0770", "P0960", "P0962", "P0963"]),
    ("trans_temp", "Capteur de température d'huile de boîte", "Transmission fluid temperature sensor", "حساس حرارة زيت العلبة", "Thermistance CTN dans le carter ou la mécatronique.", ["P0710", "P0711", "P0712", "P0713"]),
    ("trans_actuator", "Actionneurs de transmission", "Transmission actuators", "مشغلات النقل", "Moteurs ou vérins de sélection/passage et d'embrayage (boîtes robotisées et à double embrayage).", ["P0900", "P0901", "P0902", "P0903"]),
]:
    comp(id, fr, en, ar, "TRANSMISSION", ["gearbox"], desc, "Sur ou dans la boîte de vitesses.", "",
         ["Lecture des codes boîte : souvent non accessible en OBD2 générique (calculateur séparé).", "Vérifier niveau et état d'huile selon procédure constructeur (température imposée).", "Contrôler alimentation, masse et connecteur (huile dans le connecteur)."],
         dtcs, ["gc_ntc_2"] if id == "trans_temp" else (["gc_ind_2", "gc_hall_3"] if id == "speed_sensor" else (["gc_solenoid_2"] if id == "gear_solenoids" else [])),
         nores=id == "tcu")
comp("gearbox_manual", "Boîte manuelle", "Manual gearbox", "علبة يدوية", "TRANSMISSION", ["gearbox"], "Électricité limitée : contacteur de feux de recul, capteur de vitesse, parfois capteur de point mort (start-stop).", "", "",
     ["Contacteur de recul : continuité marche arrière engagée (contact coupé, connecteur débranché)."], ["P0500", "P0501", "P0850"], [])
comp("gearbox_auto", "Boîte automatique", "Automatic gearbox", "علبة آلية", "TRANSMISSION", ["gearbox"], "Boîte à convertisseur et trains épicycloïdaux pilotée par TCU et électrovannes.", "", "",
     ["Niveau d'huile à température prescrite.", "Codes TCU avec outil adapté."], ["P0700", "P0730", "P0731", "P0732"], [])
comp("gearbox_dct", "Boîte à double embrayage (DSG/DCT)", "Dual-clutch gearbox", "علبة ثنائية القابض", "TRANSMISSION", ["gearbox"], "Deux embrayages (secs ou humides) et une mécatronique (calculateur + bloc hydraulique ou électromécanique).", "", "",
     ["Codes mécatronique avec outil adapté.", "Apprentissages et adaptations après intervention : outil constructeur."], ["P0700", "P0900", "P17BF"], [])

# ---------------- D. Autres systèmes ----------------
for id, fr, en, ar, cat, menus, desc, diag in [
    ("ac", "Climatisation", "Air conditioning", "التكييف", "CLIMATE", ["cabin"], "Compresseur (embrayage électromagnétique ou valve de régulation), capteur de pression, ventilateurs, commande.", ["Lire la pression du circuit (capteur 3 fils).", "Contrôler la commande d'embrayage du compresseur.", "Intervention fluide : personnel habilité, récupération obligatoire."]),
    ("fan", "Ventilateur moteur", "Engine cooling fan", "مروحة المحرك", "ENGINE", ["engine", "cabin"], "Groupe motoventilateur à relais, résistance ou module PWM.", ["Contrôler fusible de puissance, relais/module et masse.", "Commande PWM du module à l'oscilloscope."]),
    ("cooling", "Système de refroidissement", "Cooling system", "نظام التبريد", "ENGINE", ["engine"], "Sonde(s) de température, thermostat (parfois piloté), pompe à eau (parfois électrique), ventilateurs.", ["Comparer température OBD et réelle.", "Thermostat piloté : résistance de chauffage et commande."]),
    ("abs_esp", "ABS / ESP (système)", "ABS / ESP system", "نظام ABS / ESP", "CHASSIS", ["abs"], "Capteurs de roue actifs (2 fils, signal courant) ou passifs (inductifs), calculateur et bloc hydraulique.", ["Capteur actif : ne pas mesurer la résistance ; vérifier l'alimentation et le signal avec l'outil.", "Contrôler la cible (bague magnétique) et le jeu."]),
    ("airbag", "Airbag (système)", "Airbag system", "نظام الوسائد", "CHASSIS", ["abs", "cabin"], "Déclencheurs, capteurs de choc, contacteur tournant sous volant, prétensionneurs.", ["Outil adapté uniquement.", "Batterie débranchée + délai d'attente avant intervention."]),
    ("park_radar", "Radar de recul", "Reversing radar", "رادار الرجوع", "BODY", ["cabin"], "Capteurs à ultrasons reliés à un calculateur d'aide au stationnement.", ["Contrôler alimentation et masse des capteurs.", "Comparer avec un capteur voisin (permutation)."]),
    ("park_sensors", "Capteurs de stationnement", "Parking sensors", "حساسات الركن", "BODY", ["cabin"], "Capteurs ultrasons 3 fils (alimentation, masse, signal/communication).", ["Écouter/sentir la vibration du capteur en fonctionnement.", "Vérifier le connecteur (humidité)."]),
    ("windows", "Vitres électriques", "Power windows", "النوافذ الكهربائية", "BODY", ["cabin"], "Moteurs à inversion de polarité ou modules de porte (LIN/CAN) avec anti-pincement.", ["Tension aux bornes du moteur dans les deux sens.", "Initialisation de l'anti-pincement selon constructeur."]),
    ("locking", "Verrouillage centralisé", "Central locking", "القفل المركزي", "BODY", ["cabin"], "Moteurs de serrure, contacteurs de porte, BCM et télécommande.", ["Contrôler la commande au moteur de serrure.", "Faisceau de porte (passage charnière) : rechercher les fils coupés."]),
    ("lighting", "Éclairage", "Lighting", "الإضاءة", "BODY", ["cabin"], "Lampes, LED et xénon ; commande directe, par relais ou par BCM (surveillance de lampes).", ["Chute de tension sur l'alimentation et la masse du feu.", "Xénon : haute tension, débrancher avant intervention."]),
    ("dashboard", "Tableau de bord", "Instrument cluster", "لوحة العدادات", "BODY", ["cabin"], "Combiné d'instruments relié au réseau CAN ; voyants et jauges.", ["Contrôler alimentations, masses et réseau CAN.", "Un voyant ou une jauge erronée peut venir du calculateur émetteur."]),
]:
    comp(id, fr, en, ar, cat, menus, desc, "", "", diag, [], [], nores=id in ("airbag",),
         safety="Pyrotechnie : aucune mesure de résistance, outil adapté et procédure constructeur." if id == "airbag" else None)

# ---------------- Generic illustrative schematics (topology only, no colours) ----------------
def node(kind, ref, x, y, w=150, h=80, label=""):
    return {"kind": kind, "ref": ref, "x": x, "y": y, "w": w, "h": h, "label": label}

def wire(id, a, b, circuit, label=""):
    w = {"id": id, "from": a, "to": b, "circuit": circuit, "provenance": GEN}
    if label: w["label"] = T(label)
    wires.append(w)
    return id

def P(c, p): return {"kind": "PIN", "ref": c, "pin": p}
def E(kind, ref, pin=""): return {"kind": kind, "ref": ref, "pin": pin}

def gconn(id, fr, kind, comp_id, pinroles):
    connectors.append({"id": id, "name": T(fr), "kind": kind, "componentId": comp_id, "pinCount": len(pinroles),
                       "pinOrder": [p for p, _, _ in pinroles], "viewNote": T("Schéma de principe générique : repères et couleurs selon véhicule."), "provenance": GEN})
    for p, role, fn in pinroles:
        pins.append({"connectorId": id, "pin": p, "role": role, "function": T(fn), "provenance": GEN})

# 1. Sensor 3-wire circuit
gconn("gx_ecu_a", "Calculateur (extrait)", "ECU", "ecu", [("REF", "SENSOR_REFERENCE", "Sortie référence 5 V"), ("SIG", "SIGNAL_ANALOG", "Entrée signal"), ("GND", "SENSOR_GROUND", "Masse capteurs")])
gconn("gx_inline_a", "Connecteur intermédiaire", "INLINE", None, [("1", "OTHER", "Passage"), ("2", "OTHER", "Passage"), ("3", "OTHER", "Passage")])
gconn("gx_sensor_a", "Capteur 3 fils", "COMPONENT", "map", [("+", "SENSOR_REFERENCE", "Référence 5 V"), ("S", "SIGNAL_ANALOG", "Signal"), ("−", "SENSOR_GROUND", "Masse")])
w1 = [wire("gw_a1", P("gx_ecu_a", "REF"), P("gx_inline_a", "1"), "ref", "Référence 5 V"), wire("gw_a2", P("gx_inline_a", "1"), P("gx_sensor_a", "+"), "ref"),
      wire("gw_a3", P("gx_ecu_a", "SIG"), P("gx_inline_a", "2"), "sig", "Signal"), wire("gw_a4", P("gx_inline_a", "2"), P("gx_sensor_a", "S"), "sig"),
      wire("gw_a5", P("gx_ecu_a", "GND"), P("gx_inline_a", "3"), "gnd", "Masse capteur"), wire("gw_a6", P("gx_inline_a", "3"), P("gx_sensor_a", "−"), "gnd")]
diagrams.append({"id": "gd_sensor3", "title": T("Principe : capteur actif 3 fils", "Principle: 3-wire active sensor"), "menus": ["sensors", "engine", "connectors"],
                 "description": T("Topologie type : référence 5 V, signal et masse capteur fournis par le calculateur, via un connecteur intermédiaire. Pour tester : suivre chaque fil et mesurer tronçon par tronçon."),
                 "nodes": [node("PIN", "gx_ecu_a", 20, 60, 160, 150, "ECU"), node("PIN", "gx_inline_a", 330, 60, 80, 150, "T"), node("PIN", "gx_sensor_a", 560, 60, 150, 150, "Capteur")],
                 "wires": w1, "circuits": [{"id": "ref", "name": T("Référence 5 V")}, {"id": "sig", "name": T("Signal")}, {"id": "gnd", "name": T("Masse capteur")}], "provenance": GEN})

# 2. MAF 5-wire with main relay
fuses.append({"id": "gf_main", "name": "F (fusible relais principal)", "feeds": T("Alimentation des capteurs et actionneurs moteur"), "provenance": GEN})
relays.append({"id": "gr_main", "name": "Relais principal", "terminals": {"30": T("+ batterie via fusible"), "87": T("Sortie +12 V"), "85": T("Commande calculateur"), "86": T("+ bobine")}, "provenance": GEN})
grounds.append({"id": "gg_engine", "name": "Masse moteur", "location": T("Sur le bloc ou la culasse"), "provenance": GEN})
splices.append({"id": "gs_87", "name": "Épissure +87", "provenance": GEN})
gconn("gx_ecu_b", "Calculateur (extrait)", "ECU", "ecu", [("MAF", "SIGNAL_ANALOG", "Entrée débit d'air"), ("REF", "SENSOR_REFERENCE", "Référence / masse capteur"), ("IAT", "SIGNAL_ANALOG", "Entrée température air"), ("REL", "ACTUATOR_CONTROL", "Commande relais principal")])
gconn("gx_maf_b", "Débitmètre 5 fils (principe)", "COMPONENT", "maf", [("+12", "SUPPLY_RELAY", "Alimentation"), ("GND", "GROUND", "Masse"), ("SIG", "SIGNAL_ANALOG", "Signal débit"), ("REF", "SENSOR_REFERENCE", "Référence"), ("IAT", "SIGNAL_ANALOG", "Température air")])
w2 = [wire("gw_b1", E("FUSE", "gf_main"), E("RELAY", "gr_main", "30"), "supply", "+30 via fusible"),
      wire("gw_b2", E("RELAY", "gr_main", "87"), E("SPLICE", "gs_87"), "supply", "+87"),
      wire("gw_b3", E("SPLICE", "gs_87"), P("gx_maf_b", "+12"), "supply"),
      wire("gw_b4", P("gx_maf_b", "GND"), E("GROUND", "gg_engine"), "ground", "Masse"),
      wire("gw_b5", P("gx_maf_b", "SIG"), P("gx_ecu_b", "MAF"), "signal", "Signal débit"),
      wire("gw_b6", P("gx_maf_b", "REF"), P("gx_ecu_b", "REF"), "signal", "Référence"),
      wire("gw_b7", P("gx_maf_b", "IAT"), P("gx_ecu_b", "IAT"), "signal", "Température air"),
      wire("gw_b8", E("RELAY", "gr_main", "85"), P("gx_ecu_b", "REL"), "control", "Commande relais")]
diagrams.append({"id": "gd_maf5", "title": T("Principe : débitmètre 5 fils alimenté par le relais principal", "Principle: 5-wire MAF fed by the main relay"), "menus": ["maf", "engine", "fuses"],
                 "description": T("Topologie type. Sur un véhicule réel, l'affectation des broches, le fusible et les couleurs sont donnés par le schéma constructeur."),
                 "nodes": [node("FUSE", "gf_main", 20, 20, 110, 50, "F"), node("RELAY", "gr_main", 200, 10, 130, 130, "Relais"), node("SPLICE", "gs_87", 420, 40, 30, 30, "E"),
                           node("PIN", "gx_maf_b", 520, 120, 160, 220, "MAF"), node("GROUND", "gg_engine", 560, 400, 80, 40, "Masse"), node("PIN", "gx_ecu_b", 180, 250, 170, 200, "ECU")],
                 "wires": w2, "circuits": [{"id": "supply", "name": T("Alimentation")}, {"id": "ground", "name": T("Masse")}, {"id": "signal", "name": T("Signaux")}, {"id": "control", "name": T("Commande relais")}], "provenance": GEN})

# 3. Actuator via relay and ECU low-side driver
fuses.append({"id": "gf_act", "name": "F (fusible actionneurs)", "provenance": GEN})
gconn("gx_inj", "Actionneur 2 fils (principe)", "COMPONENT", "inj_petrol", [("+", "ACTUATOR_SUPPLY", "Alimentation +12 V"), ("−", "ACTUATOR_CONTROL", "Commande à la masse")])
gconn("gx_ecu_c", "Calculateur (étage de puissance)", "ECU", "ecu", [("INJ", "ACTUATOR_CONTROL", "Commande actionneur (low side)")])
w3 = [wire("gw_c1", E("FUSE", "gf_act"), P("gx_inj", "+"), "supply", "+12 V (après relais/fusible)"), wire("gw_c2", P("gx_inj", "−"), P("gx_ecu_c", "INJ"), "control", "Commande")]
diagrams.append({"id": "gd_actuator", "title": T("Principe : actionneur commandé à la masse par le calculateur", "Principle: low-side driven actuator"), "menus": ["injectors", "turbo_egr", "engine"],
                 "description": T("L'actionneur reçoit le +12 V en permanence (contact mis) ; le calculateur ferme le circuit à la masse. Une lampe témoin LED entre + et commande clignote quand le calculateur pilote."),
                 "nodes": [node("FUSE", "gf_act", 20, 40, 110, 50, "F"), node("PIN", "gx_inj", 250, 20, 140, 110, "Actionneur"), node("PIN", "gx_ecu_c", 500, 20, 150, 110, "ECU")],
                 "wires": w3, "circuits": [{"id": "supply", "name": T("Alimentation")}, {"id": "control", "name": T("Commande")}], "provenance": GEN})

# 4. CAN bus
gconn("gx_ecu_can", "Calculateur moteur (CAN)", "ECU", "ecu", [("CH", "CAN_HIGH", "CAN High"), ("CL", "CAN_LOW", "CAN Low")])
gconn("gx_abs_can", "Calculateur ABS (CAN)", "ECU", "abs_ecu", [("CH", "CAN_HIGH", "CAN High"), ("CL", "CAN_LOW", "CAN Low")])
gconn("gx_obd", "Prise diagnostic OBD (SAE J1962)", "DIAGNOSTIC", None, [("6", "CAN_HIGH", "CAN High (norme J1962)"), ("14", "CAN_LOW", "CAN Low (norme J1962)"), ("4", "GROUND", "Masse châssis"), ("5", "SENSOR_GROUND", "Masse signal"), ("16", "SUPPLY_PERMANENT", "+ batterie")])
splices.append({"id": "gs_ch", "name": "Nœud CAN H", "provenance": GEN}); splices.append({"id": "gs_cl", "name": "Nœud CAN L", "provenance": GEN})
w4 = [wire("gw_d1", P("gx_ecu_can", "CH"), E("SPLICE", "gs_ch"), "canh", "CAN H"), wire("gw_d2", E("SPLICE", "gs_ch"), P("gx_abs_can", "CH"), "canh"), wire("gw_d3", E("SPLICE", "gs_ch"), P("gx_obd", "6"), "canh"),
      wire("gw_d4", P("gx_ecu_can", "CL"), E("SPLICE", "gs_cl"), "canl", "CAN L"), wire("gw_d5", E("SPLICE", "gs_cl"), P("gx_abs_can", "CL"), "canl"), wire("gw_d6", E("SPLICE", "gs_cl"), P("gx_obd", "14"), "canl")]
diagrams.append({"id": "gd_can", "title": T("Principe : réseau CAN et prise diagnostic", "Principle: CAN network and diagnostic socket"), "menus": ["ecu", "abs", "connectors"],
                 "description": T("Paire torsadée CAN H / CAN L. Contact coupé, batterie débranchée : ≈ 60 Ω entre broches 6 et 14 de la prise OBD (deux résistances de 120 Ω en parallèle) sur la plupart des réseaux CAN haute vitesse. Les broches 4, 5, 6, 14 et 16 de la prise sont normalisées (SAE J1962)."),
                 "nodes": [node("PIN", "gx_ecu_can", 20, 20, 160, 100, "ECU"), node("SPLICE", "gs_ch", 300, 30, 30, 30, "H"), node("SPLICE", "gs_cl", 300, 110, 30, 30, "L"),
                           node("PIN", "gx_abs_can", 470, 20, 160, 100, "ABS"), node("PIN", "gx_obd", 260, 240, 170, 170, "OBD")],
                 "wires": w4, "circuits": [{"id": "canh", "name": T("CAN High")}, {"id": "canl", "name": T("CAN Low")}], "provenance": GEN})
specs.append({"id": "s_can_term", "componentId": "ecu", "parameter": T("Résistance entre CAN H et CAN L (prise OBD broches 6–14)"), "min": 55, "max": 65, "unit": "Ω",
              "conditions": T("Batterie débranchée, réseau CAN haute vitesse à deux terminaisons de 120 Ω. Valeur générique."), "provenance": GEN})

# 5. Starting / charging
grounds.append({"id": "gg_body", "name": "Masse caisse", "provenance": GEN})
gconn("gx_batt", "Batterie", "COMPONENT", "battery", [("+", "SUPPLY_PERMANENT", "Borne +"), ("−", "GROUND", "Borne −")])
gconn("gx_starter", "Démarreur", "COMPONENT", "starter", [("30", "SUPPLY_PERMANENT", "Borne de puissance 30"), ("50", "SUPPLY_IGNITION", "Commande solénoïde 50")])
gconn("gx_alt", "Alternateur", "COMPONENT", "alternator", [("B+", "SUPPLY_PERMANENT", "Sortie de charge B+"), ("D+/L", "SIGNAL_DIGITAL", "Témoin / commande (selon type)")])
w5 = [wire("gw_e1", P("gx_batt", "+"), P("gx_starter", "30"), "power", "Câble de démarreur"), wire("gw_e2", P("gx_alt", "B+"), P("gx_starter", "30"), "power", "Câble de charge"),
      wire("gw_e3", P("gx_batt", "−"), E("GROUND", "gg_body"), "ground", "Tresse batterie–caisse"), wire("gw_e4", E("GROUND", "gg_body"), E("GROUND", "gg_engine"), "ground", "Tresse caisse–moteur")]
diagrams.append({"id": "gd_start_charge", "title": T("Principe : circuit de démarrage et de charge", "Principle: starting and charging circuit"), "menus": ["measures", "fuses", "cabin"],
                 "description": T("Les chutes de tension se mesurent sur chaque tronçon pendant le démarrage (puissance) ou sous charge (alternateur). Les tresses de masse sont une cause fréquente de démarrage difficile."),
                 "nodes": [node("PIN", "gx_batt", 20, 30, 120, 100, "Batterie"), node("PIN", "gx_starter", 300, 20, 140, 100, "Démarreur"), node("PIN", "gx_alt", 560, 20, 140, 100, "Alternateur"),
                           node("GROUND", "gg_body", 40, 260, 100, 40, "Caisse"), node("GROUND", "gg_engine", 320, 260, 100, 40, "Moteur")],
                 "wires": w5, "circuits": [{"id": "power", "name": T("Puissance")}, {"id": "ground", "name": T("Masses")}], "provenance": GEN})

# ---------------- Gearbox families (generic; NOT electrically identical between versions) ----------------
WARN = T("Les boîtes d'une même famille ne sont pas électriquement identiques : brochage, capteurs et logiciel varient selon la version, l'année et le véhicule. Aucun brochage générique n'est proposé.",
         "Gearboxes of the same family are not electrically identical: pinout, sensors and software vary with version, year and vehicle. No generic pinout is given.")
def gb(id, name, family, typ, gears, desc, ecu, sensors, actuators, temp, diag):
    gearboxes.append({"id": id, "name": name, "family": family, "type": typ, "gears": gears, "description": T(desc), "controlUnit": T(ecu),
                      "sensors": [{"name": T(n), "kind": k} for n, k in sensors], "actuators": [{"name": T(n), "kind": k} for n, k in actuators],
                      "oilTemperature": T(temp), "diagnosis": [T(d) for d in diag], "warning": WARN, "provenance": GEN})
gb("gb_manual", "Boîte manuelle", "Manuelle", "MANUAL", "5 ou 6", "Commande par câbles ou tringlerie ; électricité limitée.", "Aucun (informations transmises au calculateur moteur).",
   [("Contacteur de feux de recul", "contact"), ("Capteur de vitesse (selon véhicule)", "Hall/inductif"), ("Capteur de point mort (start-stop)", "Hall")], [], "Non surveillée en général.",
   ["Contacteur de recul : continuité marche arrière engagée.", "Vitesse véhicule absente : capteur de boîte ou information ABS selon architecture."])
gb("gb_auto", "Boîte automatique à convertisseur", "Automatique", "AUTOMATIC", "4 à 10", "Trains épicycloïdaux, embrayages et freins hydrauliques, convertisseur avec pontage.", "TCU séparé ou intégré à la boîte.",
   [("Vitesse turbine", "Hall/inductif"), ("Vitesse de sortie", "Hall/inductif"), ("Position du sélecteur", "contacts / Hall"), ("Température d'huile", "CTN")], [("Électrovannes de pression", "proportionnelles"), ("Électrovanne de pontage", "PWM")],
   "Mesurée par CTN ; niveau d'huile à contrôler à la température prescrite.", ["Codes TCU avec outil adapté.", "Niveau et état d'huile.", "Adaptations après vidange ou réparation : outil constructeur."])
gb("gb_dq200", "DQ200 (0AM / 0CW)", "DSG / double embrayage", "DCT", "7", "Double embrayage à sec ; mécatronique avec accumulateur et pompe hydraulique électrique. Groupe Volkswagen, couples modérés.",
   "Mécatronique (calculateur intégré à la boîte).", [("Capteurs de vitesse d'entrée", "Hall"), ("Capteurs de course des fourchettes", "Hall"), ("Pression hydraulique", "pression"), ("Température", "CTN")],
   [("Électrovannes de passage et d'embrayage", "proportionnelles"), ("Moteur de pompe hydraulique", "électrique")], "Surveillée par la mécatronique.",
   ["Codes mécatronique avec outil adapté.", "Réglages de base après intervention : outil constructeur.", "Fuite d'huile hydraulique de mécatronique : contrôler le carter."])
gb("gb_dq250", "DQ250 (02E / 0D9)", "DSG / double embrayage", "DCT", "6", "Double embrayage humide ; mécatronique hydraulique. Groupe Volkswagen.",
   "Mécatronique (calculateur intégré).", [("Capteurs de vitesse", "Hall"), ("Pression d'embrayage", "pression"), ("Température d'huile", "CTN")], [("Électrovannes de pression et de passage", "proportionnelles")],
   "Huile commune embrayages/boîte ; vidange selon périodicité constructeur.", ["Codes mécatronique avec outil adapté.", "Vidange et adaptations selon procédure constructeur."])
gb("gb_dq381", "DQ381 (0GC)", "DSG / double embrayage", "DCT", "7", "Double embrayage humide, version plus récente pour couples élevés. Groupe Volkswagen.",
   "Mécatronique (calculateur intégré).", [("Capteurs de vitesse", "Hall"), ("Pression", "pression"), ("Température", "CTN")], [("Électrovannes", "proportionnelles")], "Surveillée par la mécatronique.",
   ["Codes mécatronique avec outil adapté.", "Vidange et adaptations selon procédure constructeur."])
gb("gb_eat", "EAT6 / EAT8", "Automatique (PSA / Stellantis)", "AUTOMATIC", "6 / 8", "Boîtes automatiques à convertisseur d'origine Aisin utilisées par PSA/Stellantis.",
   "TCU (selon version).", [("Vitesses d'entrée et de sortie", "Hall"), ("Température d'huile", "CTN"), ("Position du sélecteur", "capteur")], [("Électrovannes", "proportionnelles")],
   "Niveau à température prescrite selon procédure constructeur.", ["Codes TCU avec outil adapté.", "Apprentissages après intervention."])
gb("gb_cvt", "CVT (variation continue)", "CVT", "CVT", "Continu", "Courroie ou chaîne métallique entre deux poulies à diamètre variable.", "TCU.",
   [("Vitesses des poulies primaire et secondaire", "Hall"), ("Pression", "pression"), ("Température", "CTN")], [("Électrovannes de pression de poulie", "proportionnelles")],
   "Huile spécifique CVT, très sensible à la qualité.", ["Codes TCU avec outil adapté.", "Huile spécifique uniquement."])

pack = {"packId": "wiring-generic", "version": 1,
        "title": T("Bibliothèque générique de câblage", "Generic wiring library", "مكتبة الأسلاك العامة"),
        "description": T("Fiches composants, connecteurs types et schémas de principe génériques. Aucune couleur de fil ni numéro de broche réel : ces données viennent des paquets véhicule importés."),
        "components": components, "connectors": connectors, "pins": pins, "wires": wires, "fuses": fuses, "relays": relays,
        "grounds": grounds, "splices": splices, "diagrams": diagrams, "gearboxes": gearboxes, "specifications": specs}

# integrity checks
ids = [c["id"] for c in components]; assert len(ids) == len(set(ids)), "dup component"
conn_ids = {c["id"] for c in connectors}
for c in components:
    for t in c["typicalConnectors"]: assert t in conn_ids, (c["id"], t)
for p in pins: assert p["connectorId"] in conn_ids
for w in wires:
    for e in (w["from"], w["to"]):
        if e["kind"] == "PIN":
            c = next(c for c in connectors if c["id"] == e["ref"]); assert e["pin"] in c["pinOrder"], (w["id"], e)
assert not any("color" in p for p in pins) and not any("color" in w for w in wires), "generic pack must not contain wire colours"
os.makedirs(os.path.dirname(OUT), exist_ok=True)
with open(OUT, "w", encoding="utf-8") as f:
    json.dump(pack, f, ensure_ascii=False, separators=(",", ":"))
print(f"{len(components)} composants, {len(connectors)} connecteurs, {len(pins)} broches, {len(diagrams)} schémas, {len(gearboxes)} boîtes, {len(specs)} valeurs -> {os.path.normpath(OUT)}")
