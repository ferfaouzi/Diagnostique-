from kb import *

GEN = T("Valeur générique d'atelier, à confirmer avec la documentation constructeur du véhicule.",
        "Generic workshop value, confirm with the vehicle manufacturer's documentation.",
        "قيمة عامة، يجب التأكد منها من وثائق الشركة المصنعة.")

def refs(p: Pack):
    r = p.ref
    r("ref_batt_rest", T("Tension batterie au repos (plomb-acide, chargée)", "Battery rest voltage (lead-acid, charged)"), "V",
      T("Moteur arrêté depuis au moins 1 h, consommateurs coupés, 20 °C. AGM : légèrement plus élevé.", "Engine off ≥1 h, loads off, 20 °C. AGM slightly higher."),
      GEN, min=12.5, max=12.9)
    r("ref_batt_crank", T("Tension minimale pendant le démarrage", "Minimum voltage while cranking"), "V",
      T("Mesurée aux bornes batterie pendant l'action du démarreur, moteur à température ambiante.", "Measured at battery posts while cranking."),
      GEN, min=9.6)
    r("ref_charge", T("Tension de charge", "Charging voltage"), "V",
      T("Moteur tournant ~2000 tr/min, consommateurs coupés. Les alternateurs pilotés (gestion intelligente) peuvent descendre vers 12,5 V ou monter à 15 V selon la stratégie.",
        "Engine ~2000 rpm, loads off. Smart charging systems may vary between ~12.5 and 15 V."), GEN, min=13.5, max=14.8)
    r("ref_drain", T("Courant de fuite au repos", "Parasitic drain at rest"), "mA",
      T("Véhicule verrouillé, calculateurs en veille (attendre souvent 20 à 60 min selon le véhicule).", "Vehicle locked, modules asleep (often 20–60 min)."),
      GEN, max=50)
    r("ref_vdrop_ground", T("Chute de tension côté masse (sous charge)", "Ground side voltage drop (under load)"), "V",
      T("Mesurée entre borne négative batterie et bloc moteur pendant le démarrage.", "Battery negative to engine block while cranking."), GEN, max=0.2)
    r("ref_vdrop_pos", T("Chute de tension câble positif démarreur", "Starter positive cable voltage drop"), "V",
      T("Entre borne positive batterie et borne 30 du démarreur pendant le démarrage.", "Battery positive to starter terminal while cranking."), GEN, max=0.5)
    r("ref_vref5", T("Tension de référence capteurs", "Sensor reference voltage"), "V",
      T("Contact mis, connecteur capteur branché ou débranché selon procédure, mesuré par rapport à la masse capteur.", "Key on, measured against sensor ground."),
      GEN, min=4.8, max=5.2)
    r("ref_relay_coil", T("Résistance bobine de relais ISO 12V", "ISO 12V relay coil resistance"), "Ω",
      T("Relais déposé, à 20 °C. Varie selon le modèle de relais.", "Relay removed, 20 °C. Varies by relay."), GEN, min=50, max=120)
    r("ref_wire_res", T("Résistance d'un fil (continuité)", "Wire resistance (continuity)"), "Ω",
      T("Fil débranché aux deux extrémités, contact coupé.", "Wire disconnected at both ends, ignition off."), GEN, max=1.0)
    r("ref_coolant_temp", T("Température de fonctionnement du liquide", "Coolant operating temperature"), "°C",
      T("Moteur chaud, après ouverture du thermostat. Certains moteurs régulent plus haut (thermostat piloté).", "Warm engine after thermostat opens."), GEN, min=80, max=105)
    r("ref_fuel_trim", T("Corrections carburant totales (court + long terme)", "Total fuel trims (short + long term)"), "%",
      T("Moteur chaud, boucle fermée, au ralenti et à 2500 tr/min.", "Warm engine, closed loop, idle and 2500 rpm."), GEN, min=-10, max=10, fuels=P)
    r("ref_map_idle", T("Pression collecteur au ralenti (essence atmosphérique)", "Manifold pressure at idle (NA petrol)"), "kPa abs",
      T("Moteur chaud au ralenti, au niveau de la mer. Diminue avec l'altitude.", "Warm idle at sea level."), GEN, min=25, max=45, fuels=P)
    r("ref_map_key_on", T("Pression MAP moteur arrêté", "MAP with engine off"), "kPa abs",
      T("Contact mis moteur arrêté : doit être proche de la pression atmosphérique (PID BARO).", "Key on engine off: close to barometric pressure."), GEN, min=95, max=103)
    r("ref_lambda_nb", T("Sonde lambda à bande étroite – oscillation", "Narrow band O2 sensor switching"), "V",
      T("Moteur chaud boucle fermée à ~2500 tr/min : oscillation rapide entre ~0,1 et ~0,9 V.", "Warm closed loop ~2500 rpm: switching ~0.1–0.9 V."), GEN, min=0.1, max=0.9, fuels=P)
    r("ref_injector_pi", T("Résistance injecteur essence haute impédance", "High impedance petrol injector resistance"), "Ω",
      T("Injecteur débranché, 20 °C. Les injecteurs basse impédance et piézo sont différents.", "Injector unplugged, 20 °C."), GEN, min=11, max=18, fuels=P)
    r("ref_glow_res", T("Résistance bougie de préchauffage métallique", "Metal glow plug resistance"), "Ω",
      T("Bougie débranchée, à froid. Les bougies céramiques et pilotées ont d'autres valeurs : documentation constructeur.", "Unplugged, cold. Ceramic plugs differ."),
      GEN, min=0.4, max=2.0, fuels=D)
    r("ref_compression_spread", T("Écart de compression entre cylindres", "Compression spread between cylinders"), "%",
      T("Moteur chaud, tous cylindres mesurés dans les mêmes conditions, papillon ouvert (essence). Valeur absolue : documentation constructeur.", "Warm engine, same conditions."),
      GEN, max=10)
    r("ref_rail_start", T("Pression rail minimale pour l'injection au démarrage (common rail)", "Minimum rail pressure for start (common rail)"), "bar",
      T("Pendant l'action du démarreur. Ordre de grandeur générique ; le seuil exact dépend du système (consulter les données constructeur).", "While cranking; system dependent."),
      GEN, min=150, fuels=D)
    r("ref_ckp_res", T("Résistance capteur PMH inductif", "Inductive crank sensor resistance"), "Ω",
      T("Capteur débranché à 20 °C. Ne s'applique pas aux capteurs à effet Hall (3 fils).", "Unplugged at 20 °C; not for Hall sensors."), GEN, min=200, max=1500)
    r("ref_oil_pressure", T("Pression d'huile", "Oil pressure"), "bar",
      T("Mesurée au manomètre mécanique à la place du mano-contact. Valeurs par régime : documentation constructeur.", "Mechanical gauge; values per rpm from manufacturer."),
      GEN, scope="ENGINE_SPECIFIC")
    r("ref_vacuum_diesel_boost", T("Pression de suralimentation", "Boost pressure"), "mbar",
      T("Valeur de consigne et valeur réelle à comparer avec un outil de diagnostic ; consigne propre à chaque moteur.", "Compare commanded and actual; engine-specific."),
      GEN, scope="ENGINE_SPECIFIC")
    r("ref_wheel_sensor_res", T("Résistance capteur de roue passif", "Passive wheel speed sensor resistance"), "Ω",
      T("Capteur inductif débranché. Les capteurs actifs (2 fils, alimentés) ne se contrôlent pas à l'ohmmètre.", "Inductive only; active sensors are not ohm-tested."),
      GEN, min=800, max=2500)


def tests(p: Pack):
    t = p.test
    MM = T("Multimètre", "Multimeter", "مقياس متعدد")
    SCAN = T("Outil de diagnostic OBD2 / données en direct", "OBD2 scan tool / live data", "جهاز تشخيص OBD2")
    # ---- Electrical / starting
    t("t_batt_rest", "electrical.battery", T("Tension batterie au repos", "Battery rest voltage", "جهد البطارية في الراحة"),
      [T("Couper le contact et tous les consommateurs, attendre au moins 1 h (ou allumer les phares 1 min pour effacer la charge de surface)."),
       T("Mesurer au multimètre directement sur les bornes de la batterie (pas sur les cosses).")],
      T("12,5 à 12,9 V pour une batterie plomb chargée."), T("Batterie chargée : chercher ailleurs ou tester sous charge."),
      T("Batterie déchargée ou défectueuse : recharger puis tester sous charge / testeur de conductance."), [MM], ["ref_batt_rest"], cost=1)
    t("t_batt_load", "electrical.battery", T("Test de batterie sous charge (démarrage)", "Battery load test (cranking)", "اختبار البطارية تحت الحمل"),
      [T("Batterie chargée. Mesurer la tension aux bornes pendant 5 s de démarrage (diesel : empêcher le démarrage selon procédure, ex. fusible pompe/injection).")],
      T("La tension ne descend pas sous ~9,6 V."), T("Batterie apte au démarrage."), T("Batterie faible ou démarreur qui consomme trop : contrôler les chutes de tension."),
      [MM, T("Testeur de batterie à conductance (recommandé)")], ["ref_batt_crank"], cost=1)
    t("t_charging", "electrical.charging", T("Contrôle de la tension de charge", "Charging voltage check", "فحص جهد الشحن"),
      [T("Moteur tournant ~2000 tr/min, mesurer aux bornes de la batterie."),
       T("Allumer phares, ventilation au maximum, dégivrage : la tension doit rester stable.")],
      T("13,5 à 14,8 V (sauf stratégie de charge pilotée)."), T("Charge correcte."), T("Défaut de charge : alternateur, régulateur, courroie, câblage ou commande (LIN/charge pilotée)."),
      [MM], ["ref_charge"], cost=1)
    t("t_drain", "electrical.battery", T("Mesure du courant de fuite", "Parasitic drain test", "قياس تيار التسرب"),
      [T("Brancher la pince ampèremétrique (ou ampèremètre en série avec un dispositif de maintien) sur le câble négatif."),
       T("Fermer et verrouiller le véhicule, attendre la mise en veille des calculateurs (souvent 20 à 60 min)."),
       T("Si le courant est élevé, mesurer la chute de tension (mV) aux bornes de chaque fusible sans les retirer pour localiser le circuit.")],
      T("Moins de ~50 mA après mise en veille (variable selon équipements)."), T("Pas de fuite anormale : contrôler l'état de la batterie et la charge."),
      T("Consommateur qui reste actif : identifier le circuit par la chute de tension aux fusibles."),
      [T("Pince ampèremétrique ou ampèremètre"), MM], ["ref_drain"], cost=2,
      note=T("Ne pas ouvrir le circuit batterie pendant la mesure sans dispositif de maintien : réveil des calculateurs et perte de codes radio possible."))
    t("t_vdrop_start", "electrical.starting", T("Chutes de tension du circuit de démarrage", "Starting circuit voltage drops", "انخفاض الجهد في دارة التشغيل"),
      [T("Pendant le démarrage, mesurer entre borne + batterie et borne 30 démarreur."),
       T("Puis entre borne – batterie et carter du démarreur / bloc moteur.")],
      T("Positif < 0,5 V ; masse < 0,2 V."), T("Câblage et masses corrects : démarreur suspect si la batterie est bonne."),
      T("Résistance excessive : nettoyer/serrer/remplacer câble ou tresse de masse."), [MM], ["ref_vdrop_pos", "ref_vdrop_ground"], cost=1)
    t("t_starter_signal", "electrical.starting", T("Commande du démarreur (borne 50)", "Starter control signal (terminal 50)", "إشارة تشغيل المارش"),
      [T("Débrancher la commande (borne 50) ou mesurer en parallèle pendant l'action sur la clé/bouton."),
       T("Vérifier la présence de la tension batterie pendant la demande de démarrage (boîte auto : position P/N ; pédale d'embrayage selon véhicule).")],
      T("Tension proche de la tension batterie pendant la demande."), T("Commande présente : démarreur ou solénoïde défectueux si la puissance arrive aussi."),
      T("Commande absente : relais de démarrage, contacteur, sécurité d'embrayage/de position, antidémarrage ou calculateur."), [MM], cost=2,
      note=T("Rester à l'écart des pièces en mouvement ; boîte au point mort, frein à main serré."))
    t("t_fuse_relay", "electrical.fuses_relays", T("Contrôle fusible et relais du circuit", "Circuit fuse and relay check", "فحص المصهر والمرحل"),
      [T("Identifier le fusible et le relais sur le schéma du véhicule."),
       T("Circuit activé, mesurer la tension de chaque côté du fusible par rapport à la masse."),
       T("Relais : vérifier la commande bobine (+ et masse) puis la chute de tension contacts 30-87 sous charge.")],
      T("Tension batterie des deux côtés du fusible ; chute contacts relais < 0,2 V."), T("Fusible et relais corrects."),
      T("Fusible coupé (rechercher la cause avant remplacement) ou relais défectueux."), [MM, T("Schéma électrique du véhicule")], ["ref_relay_coil"], cost=1,
      note=T("Ne jamais remplacer un fusible par un calibre supérieur ni ponter un relais sans procédure validée."))
    t("t_ground", "electrical.grounds", T("Contrôle de masse sous charge", "Ground check under load", "فحص التأريض"),
      [T("Circuit en fonctionnement, mesurer la tension entre la masse du composant et la borne – batterie.")],
      T("Moins de 0,1 à 0,2 V selon le courant."), T("Masse correcte."), T("Masse résistive : nettoyer, resserrer ou réparer le point de masse."),
      [MM], ["ref_vdrop_ground"], cost=1)
    t("t_vref", "electrical.sensor_supply", T("Contrôle alimentation 5 V capteur", "Sensor 5 V supply check", "فحص تغذية 5 فولت"),
      [T("Contact mis, mesurer la tension entre la broche d'alimentation et la masse capteur au connecteur (voir schéma)."),
       T("Si absente : débrancher un à un les capteurs partageant la même référence (procédure constructeur) et observer si elle revient."),
       T("Mesurer la référence au connecteur du calculateur pour isoler faisceau / calculateur.")],
      T("4,8 à 5,2 V."), T("Alimentation correcte : contrôler le signal et la masse."),
      T("Référence absente ou basse : court-circuit d'un capteur, faisceau coupé/en court-circuit ou calculateur."), [MM, T("Schéma électrique")], ["ref_vref5"], cost=2,
      note=T("Ne jamais injecter de tension externe sur une ligne de référence ou de signal calculateur."))
    t("t_continuity", "electrical.wiring", T("Continuité et isolement du faisceau", "Harness continuity and insulation", "استمرارية الأسلاك والعزل"),
      [T("Couper le contact, débrancher les deux extrémités du fil."),
       T("Mesurer la résistance bout à bout, puis la résistance de chaque fil par rapport à la masse et aux fils voisins.")],
      T("Bout à bout < 1 Ω ; vers masse et autres fils : circuit ouvert (OL)."), T("Faisceau sain."),
      T("Coupure ou court-circuit : localiser (bouger le faisceau, contrôler les zones de frottement) et réparer selon les règles constructeur."),
      [MM], ["ref_wire_res"], cost=2)
    t("t_can_bus", "electrical.network", T("Contrôle de la ligne CAN", "CAN bus check", "فحص شبكة CAN"),
      [T("Batterie débranchée, mesurer la résistance entre CAN-H et CAN-L sur la prise OBD (broches 6 et 14)."),
       T("Batterie branchée, contact mis : mesurer CAN-H et CAN-L par rapport à la masse.")],
      T("Environ 60 Ω (deux résistances de terminaison de 120 Ω) ; tensions ~2,5 V au repos (CAN-H un peu plus haut, CAN-L un peu plus bas)."),
      T("Ligne physiquement correcte : défaut de calculateur ou d'alimentation d'un module."),
      T("Terminaison absente (~120 Ω), court-circuit ou coupure : rechercher le module/faisceau en cause."), [MM], cost=2)
    # ---- Engine common
    t("t_live_ckp", "engine.ckp", T("Signal régime au démarreur", "RPM signal while cranking", "إشارة الدوران عند التشغيل"),
      [T("Avec l'outil de diagnostic, afficher le régime moteur pendant l'action du démarreur.")],
      T("Régime affiché ~150 à 300 tr/min au démarreur."), T("Le calculateur reçoit le signal vilebrequin."),
      T("Pas de régime : capteur PMH, cible, câblage ou alimentation du capteur."), [SCAN], cost=1)
    t("t_ckp_sensor", "engine.ckp", T("Contrôle du capteur PMH", "Crankshaft sensor check", "فحص حساس عمود المرفق"),
      [T("Inspecter le connecteur et l'entrefer, la propreté (limaille)."),
       T("Capteur inductif : mesurer la résistance et la tension alternative au démarreur. Capteur Hall : alimentation, masse et signal carré (oscilloscope).")],
      T("Signal régulier sans dent manquante anormale ; valeurs conformes au type de capteur."), T("Capteur et câblage corrects."), T("Capteur ou câblage défectueux."),
      [MM, T("Oscilloscope (recommandé)")], ["ref_ckp_res"], cost=2)
    t("t_cmp_sensor", "engine.cmp", T("Contrôle du capteur arbre à cames", "Camshaft sensor check", "فحص حساس عمود الكامات"),
      [T("Contrôler alimentation, masse et signal (oscilloscope) ; comparer la corrélation vilebrequin/arbre à cames si l'outil le permet.")],
      T("Signal présent et synchronisé avec le vilebrequin."), T("Capteur AAC correct."), T("Capteur, câblage, cible ou calage en cause."), [MM, T("Oscilloscope")], cost=2)
    t("t_timing_marks", "engine.timing", T("Contrôle du calage de la distribution", "Timing check", "فحص ضبط التوزيع"),
      [T("Suivre la procédure constructeur : piges/repères, état et tension de la courroie ou de la chaîne, tendeur et guides."),
       T("Avec un outil adapté, comparer la corrélation vilebrequin/arbre à cames.")],
      T("Repères alignés, tension correcte, pas de saut de dent ni d'allongement de chaîne."), T("Calage correct."),
      T("Distribution décalée, usée ou chaîne allongée : réparation de la distribution."), [T("Outils de calage spécifiques"), SCAN], cost=3,
      note=T("Ne pas faire tourner le moteur si la distribution est suspectée cassée : risque de contact soupapes/pistons."))
    t("t_compression", "engine.compression", T("Test de compression", "Compression test", "اختبار الانضغاط"),
      [T("Moteur chaud, batterie chargée. Neutraliser injection et allumage selon procédure."),
       T("Mesurer chaque cylindre avec le même nombre de compressions ; diesel : compressiomètre adapté aux pressions diesel."),
       T("Si un cylindre est bas : test d'étanchéité (fuite) pour distinguer soupapes, segments, joint de culasse.")],
      T("Valeurs homogènes (écart < ~10 %) et conformes aux données constructeur."), T("Mécanique interne correcte."),
      T("Défaut mécanique : soupape, segmentation ou joint de culasse."), [T("Compressiomètre"), T("Testeur de fuite")], ["ref_compression_spread"], cost=3)
    t("t_cooling_pressure", "engine.cooling", T("Test de pression du circuit de refroidissement", "Cooling system pressure test", "اختبار ضغط دائرة التبريد"),
      [T("Moteur FROID. Monter la pompe de pression sur le vase et pressuriser à la valeur du bouchon."),
       T("Observer la tenue de pression 10 à 15 min et rechercher les fuites ; tester aussi le bouchon.")],
      T("Pression stable, aucune fuite."), T("Circuit étanche."), T("Fuite externe ou interne (joint de culasse, échangeur)."),
      [T("Pompe de test de refroidissement")], cost=2, note=T("Ne jamais ouvrir le circuit chaud."))
    t("t_combustion_gas", "engine.cooling", T("Test de gaz de combustion dans le liquide", "Combustion gas in coolant test", "اختبار غازات الاحتراق في سائل التبريد"),
      [T("Avec un testeur à réactif (bloc test) sur le vase d'expansion, moteur tournant, aspirer l'air au-dessus du liquide.")],
      T("Le réactif ne change pas de couleur."), T("Pas de gaz de combustion : joint de culasse peu probable."),
      T("Présence de gaz : joint de culasse ou culasse fissurée probable."), [T("Testeur CO2 / bloc test")], cost=2)
    t("t_thermostat", "engine.cooling", T("Contrôle du thermostat et de la température", "Thermostat / temperature check", "فحص منظم الحرارة"),
      [T("Suivre la montée en température (donnée ECT en direct) et la température de la durite supérieure."),
       T("La durite radiateur doit chauffer brusquement à l'ouverture du thermostat.")],
      T("Montée régulière jusqu'à ~80–105 °C puis régulation stable."), T("Thermostat fonctionnel."),
      T("Montée trop lente (bloqué ouvert) ou surchauffe avec durite froide (bloqué fermé)."), [SCAN, T("Thermomètre infrarouge")], ["ref_coolant_temp"], cost=1)
    t("t_fan", "engine.cooling", T("Contrôle du motoventilateur", "Cooling fan check", "فحص مروحة التبريد"),
      [T("Moteur chaud : vérifier le déclenchement du ventilateur à la température de consigne."),
       T("Si absent : fusibles, relais/module, alimentation et masse au moteur du ventilateur ; test actionneur si l'outil le permet.")],
      T("Le ventilateur se déclenche à la température prévue."), T("Ventilation fonctionnelle."), T("Défaut ventilateur ou commande."), [MM, SCAN], cost=1)
    t("t_oil_pressure", "engine.lubrication", T("Mesure de la pression d'huile", "Oil pressure measurement", "قياس ضغط الزيت"),
      [T("Vérifier le niveau et la qualité de l'huile."), T("Remplacer le mano-contact par un manomètre mécanique et mesurer au ralenti chaud et à 2000-3000 tr/min.")],
      T("Pressions conformes aux données constructeur."), T("Lubrification correcte : contrôler le mano-contact et son câblage."),
      T("Pression insuffisante : pompe, crépine, usure paliers, huile inadaptée."), [T("Manomètre de pression d'huile")], ["ref_oil_pressure"], cost=3,
      note=T("Ne pas laisser tourner un moteur sans pression d'huile."))
    t("t_smoke_test", "air.intake", T("Recherche de fuite d'admission (fumigène)", "Intake leak smoke test", "اختبار تسرب السحب بالدخان"),
      [T("Obturer l'entrée d'air, injecter de la fumée basse pression dans l'admission (circuit de suralimentation compris)."),
       T("Observer les fuites : durites, échangeur, joints de collecteur, reniflard, servo-frein.")],
      T("Aucune fumée ne s'échappe."), T("Circuit d'admission étanche."), T("Prise d'air ou fuite de suralimentation localisée."),
      [T("Générateur de fumée"), T("Obturateurs")], cost=2)
    t("t_maf_live", "air.maf", T("Contrôle du débitmètre en données en direct", "MAF live data check", "فحص حساس تدفق الهواء"),
      [T("Moteur chaud : relever le débit au ralenti et en montée en régime (pleine charge sur route si sûr)."),
       T("Comparer au débit attendu (données constructeur ou valeur de consigne si disponible) ; débrancher le débitmètre doit faire passer le calculateur en valeur de secours.")],
      T("Débit cohérent avec la cylindrée et le régime, augmentant de façon régulière."), T("Débitmètre plausible."),
      T("Débit faible ou incohérent : débitmètre encrassé/défectueux ou fuite en amont."), [SCAN], cost=1)
    t("t_map_live", "air.map", T("Contrôle du capteur MAP", "MAP sensor check", "فحص حساس MAP"),
      [T("Contact mis moteur arrêté : comparer MAP et pression atmosphérique."),
       T("Moteur tournant : vérifier la réaction à l'accélération ; contrôler la prise de pression et la durite.")],
      T("Moteur arrêté : MAP ≈ BARO (±3 kPa)."), T("Capteur MAP plausible."), T("Capteur MAP, sa prise de pression ou son câblage défectueux."),
      [SCAN, MM], ["ref_map_key_on"], cost=1)
    t("t_boost_live", "diesel.turbo", T("Comparaison suralimentation consigne/réelle", "Boost commanded vs actual", "مقارنة ضغط الشحن المطلوب والفعلي"),
      [T("En charge (essai routier sécurisé, 3e rapport en reprise), enregistrer consigne et pression réelle de suralimentation."),
       T("La valeur réelle doit suivre la consigne sans retard important ni dépassement.")],
      T("Écart faible et temporaire entre consigne et réel."), T("Régulation de suralimentation correcte."),
      T("Sous-suralimentation (fuite, turbo, commande VGT, électrovanne) ou sur-suralimentation (géométrie bloquée)."), [SCAN], ["ref_vacuum_diesel_boost"], cost=2,
      note=T("Réaliser l'essai routier dans des conditions sûres, avec un accompagnateur pour lire l'outil."))
    t("t_vgt_actuator", "diesel.vgt", T("Contrôle de la commande de géométrie variable", "VGT actuator check", "فحص مشغل التيربو المتغير"),
      [T("Moteur arrêté : vérifier la liberté de mouvement de la tringlerie (sans forcer)."),
       T("Commande pneumatique : vérifier dépression et électrovanne. Commande électrique : test actionneur et retour de position avec l'outil.")],
      T("Mouvement libre sur toute la course, réponse à la commande."), T("Commande VGT fonctionnelle."), T("Géométrie grippée (calamine) ou actionneur/électrovanne défaillant."),
      [T("Pompe à dépression"), SCAN], cost=2)
    t("t_turbo_play", "diesel.turbo", T("Inspection du turbocompresseur", "Turbocharger inspection", "فحص الشاحن التوربيني"),
      [T("Moteur arrêté et froid, déposer la durite d'entrée : vérifier le jeu de l'axe, l'état des aubes, la présence d'huile."),
       T("Contrôler l'arrivée et le retour d'huile du turbo.")],
      T("Aucun contact des aubes avec le carter, pas d'huile excessive, jeu dans la tolérance."), T("Turbo mécaniquement sain."),
      T("Turbo endommagé : rechercher la cause (lubrification, corps étranger) avant remplacement."), [T("Lampe"), T("Comparateur (optionnel)")], cost=2)
    # ---- Petrol
    t("t_fuel_pressure", "petrol.fuel_pressure", T("Mesure de pression d'alimentation essence", "Petrol fuel pressure test", "قياس ضغط البنزين"),
      [T("Brancher un manomètre sur la valve de rampe ou en dérivation selon procédure."),
       T("Mesurer à la mise du contact, au ralenti, et la tenue en pression moteur arrêté.")],
      T("Pression et maintien conformes aux données constructeur (basse pression)."), T("Alimentation correcte."),
      T("Pression faible : pompe, filtre, régulateur ; chute rapide après arrêt : clapet ou injecteur fuyard."), [T("Manomètre carburant")], cost=2,
      safety="CAUTION", note=T("Carburant sous pression : décompresser, protéger les yeux, aucune source d'ignition, extincteur à proximité."), fuels=P)
    t("t_pump_supply", "petrol.fuel_pump", T("Alimentation électrique de la pompe à carburant", "Fuel pump electrical supply", "تغذية مضخة الوقود"),
      [T("Au connecteur de pompe : mesurer la tension à la mise du contact (temporisation) ou au démarreur, et la masse."),
       T("Contrôler le fusible, le relais ou le module de commande de pompe.")],
      T("Tension batterie pendant la commande, masse < 0,2 V."), T("Alimentation présente : pompe suspecte si elle ne tourne pas."),
      T("Alimentation absente : fusible, relais, inertie/coupure crash, câblage, calculateur ou antidémarrage."), [MM], cost=2, fuels=P)
    t("t_coil_swap", "petrol.ignition", T("Inversion de bobine / bougie", "Coil / plug swap test", "تبديل الملف / الشمعة"),
      [T("Moteur froid, noter le cylindre en raté (code P030x)."), T("Inverser la bobine avec celle d'un cylindre voisin, effacer les codes, rouler."),
       T("Si le raté suit la bobine : bobine. Sinon, inverser la bougie de la même façon.")],
      T("Le raté se déplace avec la pièce suspecte."), T("Le raté ne se déplace pas : la bobine (ou la bougie) n'est pas en cause."),
      T("Le raté suit la pièce : elle est défectueuse."), [T("Outillage courant")], cost=1, fuels=P)
    t("t_spark_plugs", "petrol.spark_plugs", T("Inspection des bougies d'allumage", "Spark plug inspection", "فحص شمعات الإشعال"),
      [T("Déposer les bougies moteur froid ; vérifier écartement, usure des électrodes, dépôts, fissures de l'isolant."),
       T("Comparer l'aspect entre cylindres (huile, carbone, humidité de liquide de refroidissement).")],
      T("Bougies conformes, aspect homogène."), T("Bougies en bon état."), T("Bougies usées ou encrassées : remplacer et rechercher la cause d'encrassement."),
      [T("Clé à bougie, jauge d'épaisseur")], cost=1, fuels=P)
    t("t_injector_balance", "petrol.injectors", T("Contrôle des injecteurs essence", "Petrol injector check", "فحص حاقنات البنزين"),
      [T("Mesurer la résistance de chaque injecteur (si haute impédance) et vérifier la commande (lampe témoin ou oscilloscope)."),
       T("Test d'équilibrage par chute de pression si l'outil le permet.")],
      T("Valeurs homogènes et commande présente sur tous les injecteurs."), T("Injecteurs électriquement corrects."),
      T("Injecteur coupé, bouché ou fuyard."), [MM, T("Oscilloscope / lampe témoin")], ["ref_injector_pi"], cost=2, fuels=P)
    t("t_fuel_trims", "petrol.lambda", T("Analyse des corrections carburant", "Fuel trim analysis", "تحليل تصحيحات الوقود"),
      [T("Moteur chaud en boucle fermée : relever STFT et LTFT au ralenti puis à 2500 tr/min stabilisé."),
       T("Correction positive surtout au ralenti : prise d'air probable ; positive partout : débit d'air sous-évalué ou manque de carburant.")],
      T("Somme STFT + LTFT entre −10 % et +10 %."), T("Mélange correct."), T("Mélange pauvre (correction positive) ou riche (négative) : rechercher la cause."),
      [SCAN], ["ref_fuel_trim"], cost=1, fuels=P)
    t("t_o2_sensor", "petrol.lambda", T("Contrôle de la sonde lambda amont", "Upstream O2 sensor check", "فحص حساس الأكسجين الأمامي"),
      [T("Moteur chaud ~2500 tr/min : observer la tension de la sonde (bande étroite) ou lambda (large bande)."),
       T("Provoquer un enrichissement (accélération) et un appauvrissement (lever de pied) : la sonde doit réagir rapidement.")],
      T("Bande étroite : oscillation rapide ~0,1–0,9 V. Large bande : lambda ≈ 1 en régulation."), T("Sonde réactive."),
      T("Sonde lente, figée ou chauffage défectueux."), [SCAN], ["ref_lambda_nb"], cost=1, fuels=P)
    t("t_throttle", "petrol.throttle", T("Contrôle du boîtier papillon motorisé", "Electronic throttle body check", "فحص الخانق الإلكتروني"),
      [T("Inspecter l'encrassement du papillon (moteur arrêté, contact coupé, batterie débranchée si procédure)."),
       T("Comparer les deux pistes de position (TPS A/B) et pédale (D/E) en données en direct ; réaliser l'apprentissage si nécessaire.")],
      T("Papillon propre, pistes cohérentes, réponse fluide."), T("Boîtier papillon correct."), T("Encrassement, capteur de position ou moteur de papillon défectueux."),
      [SCAN], cost=2, note=T("Ne jamais mettre les doigts dans le papillon contact mis : fermeture brutale possible."), fuels=P)
    t("t_cat_temp", "petrol.catalyst", T("Contrôle du catalyseur", "Catalyst check", "فحص المحفز"),
      [T("Vérifier d'abord l'absence de ratés, de fuites d'échappement et le bon fonctionnement des sondes."),
       T("Comparer l'activité des sondes amont/aval : la sonde aval doit rester stable en régulation.")],
      T("Sonde aval stable, catalyseur efficace."), T("Catalyseur efficace : vérifier la sonde aval."), T("Catalyseur inefficace (après avoir éliminé les causes amont)."),
      [SCAN], cost=2, fuels=P)
    t("t_evap", "petrol.evap", T("Contrôle du circuit EVAP", "EVAP system check", "فحص نظام EVAP"),
      [T("Vérifier le bouchon de réservoir (joint, serrage)."), T("Test fumigène du circuit EVAP, contrôle de l'électrovanne de purge (étanchéité moteur arrêté).")],
      T("Circuit étanche, électrovanne fermée au repos."), T("EVAP étanche."), T("Fuite EVAP ou électrovanne de purge défectueuse."),
      [T("Générateur de fumée")], cost=2, fuels=P)
    # ---- Diesel
    t("t_rail_crank", "diesel.common_rail", T("Pression rail au démarreur", "Rail pressure while cranking", "ضغط السكة عند التشغيل"),
      [T("Afficher la pression rail réelle (et la consigne si disponible) pendant l'action du démarreur.")],
      T("La pression monte au-delà du seuil de démarrage du système (ordre de grandeur générique : ~150 à 250 bar)."),
      T("Pression suffisante : rechercher côté calage/commande injecteurs/compression."),
      T("Pression insuffisante : alimentation basse pression, fuite par les injecteurs (retour), régulateur ou pompe HP."), [SCAN], ["ref_rail_start"], cost=1, fuels=D)
    t("t_leakoff", "diesel.injector_return", T("Test de débit de retour injecteurs", "Injector leak-off test", "اختبار راجع الحاقنات"),
      [T("Brancher des éprouvettes sur les retours de chaque injecteur (kit de test)."),
       T("Faire tourner au ralenti ou au démarreur selon la procédure, pendant la durée prévue, puis comparer les volumes.")],
      T("Volumes faibles et homogènes entre injecteurs, dans les limites constructeur."), T("Retours conformes."),
      T("Un injecteur retourne beaucoup plus : injecteur à remplacer/réviser (perte de pression rail)."), [T("Kit éprouvettes de retour")], cost=2,
      safety="CAUTION", note=T("Circuit haute pression : ne jamais desserrer un raccord moteur tournant. Le gasoil sous pression peut pénétrer la peau."), fuels=D)
    t("t_low_pressure", "diesel.fuel_supply", T("Contrôle de l'alimentation basse pression gasoil", "Diesel low pressure supply check", "فحص تغذية الديزل منخفضة الضغط"),
      [T("Installer une durite transparente ou un manomètre/vacuomètre entre filtre et pompe HP."),
       T("Rechercher les bulles d'air, mesurer pression (pompe de gavage électrique) ou dépression (aspiration par la pompe HP).")],
      T("Pas de bulles, pression/dépression conformes."), T("Alimentation correcte."),
      T("Prise d'air, filtre colmaté, pompe de gavage défaillante ou réservoir/crépine obstrués."),
      [T("Durite transparente"), T("Manomètre / vacuomètre")], cost=2, fuels=D)
    t("t_rail_sensor", "diesel.rail_sensor", T("Contrôle du capteur de pression rail", "Rail pressure sensor check", "فحص حساس ضغط السكة"),
      [T("Contact mis moteur arrêté (rail dépressurisé) : la valeur doit être proche de 0 bar."),
       T("Vérifier alimentation 5 V, masse et signal au connecteur.")],
      T("≈ 0 bar moteur arrêté ; alimentation 4,8–5,2 V."), T("Capteur plausible."), T("Capteur ou câblage défectueux."), [SCAN, MM], ["ref_vref5"], cost=1, fuels=D)
    t("t_regulator", "diesel.pressure_regulator", T("Contrôle du régulateur de pression / débit", "Pressure / volume regulator check", "فحص منظم الضغط"),
      [T("Contrôler résistance et commande (RCO) de la vanne de régulation, état du connecteur."),
       T("Comparer consigne et pression réelle ; observer le rapport cyclique de commande.")],
      T("Commande présente, pression réelle suit la consigne."), T("Régulation correcte."), T("Régulateur grippé/défectueux ou commande absente."),
      [MM, SCAN], cost=2, fuels=D)
    t("t_glow_plugs", "diesel.glow_plugs", T("Contrôle des bougies de préchauffage", "Glow plug test", "فحص شمعات التسخين"),
      [T("Débrancher les bougies, mesurer la résistance de chacune (bougies métalliques) ou utiliser un testeur adapté."),
       T("Comparer les valeurs ; vérifier le serrage et l'état des connexions.")],
      T("Résistances faibles et homogènes (bougies métalliques : ~0,4–2 Ω)."), T("Bougies correctes : contrôler la commande."),
      T("Bougie coupée ou en court-circuit : remplacer (attention au risque de casse au démontage)."), [MM], ["ref_glow_res"], cost=2,
      note=T("Déposer les bougies moteur chaud, au couple, avec l'outillage adapté : risque de rupture dans la culasse."), fuels=D)
    t("t_glow_relay", "diesel.glow_relay", T("Contrôle du relais / module de préchauffage", "Glow plug relay / module check", "فحص مرحل التسخين"),
      [T("Contact mis (phase de préchauffage) : mesurer la tension sur le fil d'alimentation des bougies."),
       T("Contrôler alimentation, masse et commande du boîtier.")],
      T("Tension batterie (ou modulée PWM selon système) sur les bougies pendant le préchauffage."), T("Boîtier de préchauffage fonctionnel."),
      T("Boîtier, fusible de puissance ou commande défectueux."), [MM], cost=1, fuels=D)
    t("t_egr", "diesel.egr", T("Contrôle de la vanne EGR", "EGR valve check", "فحص صمام EGR"),
      [T("Contrôler l'encrassement visuel de la vanne et du conduit."),
       T("Test actionneur et recopie de position avec l'outil ; vanne pneumatique : dépression et électrovanne.")],
      T("La vanne s'ouvre et se ferme complètement, recopie cohérente."), T("EGR fonctionnelle."),
      T("EGR grippée ouverte/fermée, encrassée, ou recopie défectueuse."), [SCAN, T("Pompe à dépression")], cost=2)
    t("t_dpf_pressure", "diesel.dpf", T("Contrôle de la pression différentielle FAP", "DPF differential pressure check", "فحص الضغط التفاضلي لفلتر الجسيمات"),
      [T("Contact mis moteur arrêté : la pression différentielle doit être proche de 0."),
       T("Moteur chaud au ralenti puis en montée en régime : comparer à la plage constructeur ; contrôler les durites du capteur (inversion, fissure, bouchage).")],
      T("≈ 0 mbar moteur arrêté ; augmentation modérée avec le débit."), T("Capteur et FAP cohérents."),
      T("Valeur élevée : FAP colmaté ; valeur nulle en charge : durite déconnectée ou capteur défectueux."), [SCAN], cost=1, fuels=D)
    t("t_dpf_regen", "diesel.dpf", T("Conditions de régénération FAP", "DPF regeneration conditions", "شروط تجديد فلتر الجسيمات"),
      [T("Vérifier : niveau d'additif (systèmes avec additif), absence d'autres défauts bloquants, température d'échappement, taux de suie estimé."),
       T("Régénération forcée uniquement via l'outil constructeur et dans les conditions de sécurité prévues.")],
      T("Conditions réunies et régénération possible."), T("Le FAP peut être régénéré."),
      T("Régénération impossible : traiter d'abord la cause (capteur, EGR, injecteurs, additif) ; FAP saturé en cendres à remplacer."),
      [T("Outil de diagnostic constructeur")], cost=2,
      safety="CAUTION", note=T("Températures d'échappement très élevées pendant la régénération : véhicule à l'extérieur, loin de toute matière inflammable. La suppression du FAP est illégale."), fuels=D)
    t("t_air_filter", "diesel.intake", T("Contrôle du filtre à air et de l'admission", "Air filter and intake check", "فحص فلتر الهواء والسحب"),
      [T("Inspecter le filtre à air, l'entrée d'air, les durites et l'échangeur (huile, fissures, colliers).")],
      T("Filtre propre, conduits intacts."), T("Admission correcte."), T("Filtre colmaté ou conduit endommagé."), [T("Inspection visuelle")], cost=1)
    t("t_fuel_filter", "diesel.fuel_supply", T("Contrôle du filtre à gasoil", "Diesel fuel filter check", "فحص فلتر الديزل"),
      [T("Vérifier la date de remplacement, purger l'eau, contrôler la dépression en amont de la pompe HP.")],
      T("Filtre récent, pas d'eau, dépression normale."), T("Filtre correct."), T("Filtre colmaté ou présence d'eau : remplacer et purger le circuit."),
      [T("Vacuomètre (optionnel)")], cost=1, fuels=D)
    # ---- Transmission / chassis
    t("t_clutch_stall", "transmission.clutch", T("Contrôle du patinage d'embrayage", "Clutch slip test", "اختبار انزلاق القابض"),
      [T("Sur route sûre, en rapport élevé à bas régime, accélérer franchement : le régime ne doit pas monter sans que la vitesse suive."),
       T("Vérifier la commande (hydraulique : niveau, purge ; câble : réglage).")],
      T("Le régime et la vitesse augmentent ensemble."), T("Embrayage non patinant."), T("Embrayage usé ou commande déréglée."), [T("Essai routier")], cost=1)
    t("t_gear_oil", "transmission.manual", T("Contrôle de l'huile de boîte", "Gearbox oil check", "فحص زيت علبة السرعات"),
      [T("Contrôler le niveau et l'état de l'huile (limaille, odeur de brûlé) selon la procédure constructeur.")],
      T("Niveau correct, huile saine."), T("Lubrification de boîte correcte."), T("Niveau bas ou huile dégradée : rechercher la fuite / usure interne."),
      [T("Outillage de niveau")], cost=2)
    t("t_atf", "transmission.automatic", T("Contrôle du niveau et de l'état de l'ATF", "ATF level and condition check", "فحص زيت العلبة الأوتوماتيكية"),
      [T("Suivre strictement la procédure constructeur (température d'huile, moteur tournant, position du sélecteur)."),
       T("Lire les codes du calculateur de boîte avec un outil compatible (souvent inaccessible en OBD2 générique).")],
      T("Niveau et température conformes, huile non brûlée."), T("Niveau correct."), T("Niveau incorrect ou huile dégradée."),
      [T("Outil de diagnostic compatible boîte"), T("Thermomètre / outil")], cost=2)
    t("t_wheel_sensor", "chassis.wheel_sensors", T("Contrôle d'un capteur de roue", "Wheel speed sensor check", "فحص حساس سرعة العجلة"),
      [T("Lire les vitesses de roues en données en direct avec un outil accédant au calculateur ABS."),
       T("Inspecter capteur, cible (roulement magnétique), câblage ; capteur passif : résistance.")],
      T("Les 4 vitesses sont identiques en ligne droite."), T("Capteur de roue correct."), T("Capteur, cible ou câblage défectueux."),
      [T("Outil compatible ABS"), MM], ["ref_wheel_sensor_res"], cost=2)
    t("t_brake_fluid", "chassis.brakes", T("Contrôle du circuit de freinage", "Brake system inspection", "فحص دائرة الفرامل"),
      [T("Niveau et état du liquide, fuites aux étriers/flexibles/maître-cylindre, usure des plaquettes et disques.")],
      T("Niveau correct, aucune fuite, garnitures dans les cotes."), T("Freinage de base conforme."), T("Fuite, liquide dégradé ou usure : réparation immédiate."),
      [T("Inspection visuelle"), T("Testeur de liquide de frein")], cost=1, safety="DO_NOT_DRIVE", note=T("Ne pas rouler en cas de fuite de liquide de frein."))
    t("t_srs_scan", "chassis.srs", T("Lecture du calculateur airbag", "Airbag module scan", "قراءة حاسوب الوسائد الهوائية"),
      [T("Lire les codes du calculateur SRS avec un outil compatible constructeur (non accessible en OBD2 générique sur la plupart des véhicules)."),
       T("Toute intervention : contact coupé, batterie débranchée, respect du temps d'attente constructeur, ne jamais mesurer la résistance d'un module d'airbag au multimètre.")],
      T("Aucun code présent."), T("Système SRS sans défaut mémorisé."), T("Défaut SRS : intervention réservée à un technicien formé."),
      [T("Outil de diagnostic compatible SRS")], cost=2, safety="AIRBAG",
      note=T("Risque de déclenchement intempestif : ne jamais mesurer un module d'airbag ni un prétensionneur au multimètre."))
    t("t_power_steering", "chassis.steering", T("Contrôle de la direction assistée", "Power steering check", "فحص التوجيه المعزز"),
      [T("Hydraulique : niveau, fuites, courroie, bruit de pompe. Électrique : codes du calculateur de direction (outil compatible), alimentation et masse.")],
      T("Assistance présente et régulière."), T("Assistance correcte."), T("Défaut hydraulique ou électrique de l'assistance."),
      [T("Inspection visuelle"), T("Outil compatible")], cost=2)
    t("t_suspension", "chassis.suspension", T("Contrôle des trains roulants", "Suspension and steering linkage check", "فحص أجزاء التعليق"),
      [T("Véhicule levé : jeux des rotules, biellettes, silentblocs, roulements ; amortisseurs (fuites) ; ressorts (casse).")],
      T("Aucun jeu anormal, aucune fuite."), T("Trains roulants corrects."), T("Pièce usée ou cassée à remplacer."), [T("Pont élévateur"), T("Levier")], cost=2)
