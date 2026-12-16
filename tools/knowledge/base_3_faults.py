from kb import *

def repairs(p: Pack):
    r = p.repair
    VERIF = [T("Effacer les codes défauts après réparation (avec confirmation)."), T("Essai routier dans les conditions où le défaut apparaissait."),
             T("Relire les codes, y compris en attente, et comparer les données en direct avant/après.")]
    r("r_battery", T("Recharge / remplacement de la batterie", "Battery charge / replacement"),
      [T("Recharger avec un chargeur adapté à la technologie (plomb, EFB, AGM)."), T("Retester sous charge ; remplacer si défaillante, par une batterie de même technologie et capacité."),
       T("Véhicules avec gestion de batterie : déclarer la nouvelle batterie avec l'outil constructeur si nécessaire (non disponible dans cette application).")],
      VERIF, [T("Protéger les yeux, pas d'étincelle près de la batterie (hydrogène). Débrancher le négatif en premier, le rebrancher en dernier.")], ["battery"], 1)
    r("r_alternator", T("Réparation du circuit de charge", "Charging circuit repair"),
      [T("Contrôler courroie et tendeur, connexions B+ et masse de l'alternateur."), T("Remplacer l'alternateur ou le régulateur si la tension reste hors plage avec un câblage sain.")],
      VERIF, [T("Débrancher la batterie avant de déposer l'alternateur (B+ permanent).")], ["alternator", "aux_belt"], 2)
    r("r_starter", T("Réparation du circuit de démarrage", "Starting circuit repair"),
      [T("Nettoyer et resserrer les connexions batterie, démarreur et masses."), T("Remplacer le démarreur si commande et puissance sont présentes sans entraînement correct.")],
      VERIF, [T("Batterie débranchée avant intervention sur le démarreur.")], ["starter"], 2)
    r("r_wiring", T("Réparation de faisceau", "Wiring repair"),
      [T("Localiser précisément la coupure / le court-circuit."), T("Réparer avec des connecteurs et manchons étanches conformes, sans dérivation sauvage."),
       T("Ne jamais réparer un faisceau airbag : remplacer selon le constructeur.")], VERIF, [T("Batterie débranchée pendant la réparation.")], [], 2)
    r("r_sensor_replace", T("Remplacement d'un capteur", "Sensor replacement"),
      [T("Confirmer d'abord alimentation, masse et câblage (un capteur neuf ne répare pas un faisceau)."), T("Remplacer par une pièce de référence identique, contrôler le connecteur."),
       T("Effectuer l'apprentissage éventuel prévu par le constructeur (si non disponible ici, l'indiquer au client).")], VERIF, [], [], 1)
    r("r_ignition", T("Remplacement bobine / bougies", "Coil / spark plug replacement"),
      [T("Remplacer la pièce défectueuse ; bougies par jeu complet, au couple et à l'écartement constructeur."), T("Vérifier les puits de bougies (huile, eau).")],
      VERIF, [T("Moteur froid ; contact coupé (haute tension d'allumage).")], ["coil", "spark_plug"], 1)
    r("r_fuel_pump", T("Remplacement pompe / filtre à essence", "Fuel pump / filter replacement"),
      [T("Décompresser le circuit, déposer la pompe selon procédure, remplacer joint et filtre/crépine.")], VERIF,
      [T("Carburant : zone ventilée, aucune source d'ignition, extincteur à portée, récupérer le carburant.")], ["fuel_pump", "fuel_filter"], 2)
    r("r_injectors_petrol", T("Nettoyage / remplacement d'injecteurs essence", "Petrol injector cleaning / replacement"),
      [T("Remplacer l'injecteur défectueux et ses joints ; sur injection directe, respecter la procédure et le codage éventuel.")], VERIF,
      [T("Circuit haute pression en injection directe : décompresser avant ouverture.")], ["injector"], 2)
    r("r_intake_leak", T("Réparation de prise d'air / fuite de suralimentation", "Intake / boost leak repair"),
      [T("Remplacer la durite, le joint ou le collier en cause ; contrôler l'échangeur."), T("Refaire un test fumigène après réparation.")], VERIF, [], ["boost_hose"], 1)
    r("r_maf", T("Remplacement du débitmètre", "MAF replacement"),
      [T("Vérifier filtre à air et étanchéité en aval avant remplacement."), T("Remplacer par une pièce de qualité d'origine ; certains calculateurs nécessitent une réinitialisation des adaptations (outil constructeur).")],
      VERIF, [], ["maf"], 1)
    r("r_turbo", T("Remise en état du circuit de suralimentation / turbo", "Boost circuit / turbo repair"),
      [T("Traiter la cause (lubrification, filtre à air, corps étranger, commande VGT) avant tout remplacement."),
       T("Remplacer le turbo avec ses joints, remplacer les conduits d'huile si nécessaire, amorcer la lubrification avant le premier démarrage.")],
      VERIF, [T("Turbo et échappement brûlants : intervenir moteur froid.")], ["turbo"], 3)
    r("r_egr", T("Nettoyage / remplacement vanne EGR", "EGR valve cleaning / replacement"),
      [T("Déposer et nettoyer la vanne et le conduit, ou remplacer si l'actionneur est défectueux."), T("Faire l'apprentissage de la position si requis.")],
      VERIF + [T("Ne jamais désactiver ou obturer l'EGR : interdit et source d'autres défauts.")], [], ["egr_valve"], 2)
    r("r_dpf", T("Traitement du FAP", "DPF treatment"),
      [T("Corriger la cause du colmatage (capteur, EGR, injecteurs, trajets)."), T("Régénération assistée par outil constructeur, nettoyage ou remplacement du FAP saturé en cendres.")],
      VERIF + [T("La suppression du FAP est illégale et n'est pas proposée.")], [T("Températures d'échappement très élevées en régénération.")], ["dpf"], 3)
    r("r_glow", T("Remplacement des bougies de préchauffage / boîtier", "Glow plug / module replacement"),
      [T("Déposer les bougies au couple prescrit, moteur tiède, en dégrippant si nécessaire."), T("Remplacer le boîtier si la commande est absente.")],
      VERIF, [T("Risque de casse de bougie dans la culasse : outillage spécifique et procédure.")], ["glow_plug", "glow_module"], 2)
    r("r_injectors_diesel", T("Remplacement / révision d'injecteur diesel", "Diesel injector replacement"),
      [T("Remplacer l'injecteur défectueux, joints et rondelle neufs, tube HP neuf si prescrit."), T("Coder l'injecteur (IMA/C2I/QR) avec l'outil constructeur : non disponible dans cette application.")],
      VERIF, [T("Attendre la chute de pression rail avant ouverture ; propreté absolue du circuit.")], ["injector"], 3)
    r("r_fuel_supply_diesel", T("Réparation de l'alimentation gasoil", "Diesel fuel supply repair"),
      [T("Remplacer le filtre, éliminer la prise d'air (raccords, joints, durites), purger selon procédure.")], VERIF, [], ["fuel_filter"], 1)
    r("r_hp_pump", T("Remplacement de la pompe haute pression", "High pressure pump replacement"),
      [T("Rechercher une pollution (limaille) du circuit ; si présente, remplacer pompe, rail, injecteurs, tuyaux et nettoyer le réservoir selon constructeur.")],
      VERIF, [T("Circuit haute pression : dépressurisation et propreté absolue.")], ["hp_pump"], 3)
    r("r_cooling", T("Réparation du circuit de refroidissement", "Cooling system repair"),
      [T("Remplacer la pièce défectueuse (thermostat, pompe à eau, durite, radiateur, ventilateur, bouchon)."), T("Remplir et purger le circuit selon la procédure constructeur.")],
      VERIF, [T("Moteur froid, ne jamais ouvrir le circuit chaud ; liquide toxique à récupérer.")], ["thermostat", "water_pump"], 2)
    r("r_head_gasket", T("Remplacement du joint de culasse", "Head gasket replacement"),
      [T("Déposer la culasse, contrôler sa planéité et l'absence de fissure, remplacer joint et vis selon constructeur.")],
      VERIF, [T("Intervention lourde réservée à un atelier équipé.")], ["head_gasket"], 3)
    r("r_timing", T("Remplacement de la distribution", "Timing belt / chain replacement"),
      [T("Remplacer le kit complet (courroie/chaîne, galets, tendeur, pompe à eau si entraînée) avec outils de calage."), T("Contrôler le calage après deux tours moteur à la main.")],
      VERIF, [T("Ne jamais tourner le moteur à l'envers sauf procédure ; risque de casse moteur si erreur de calage.")], ["timing_kit"], 3)
    r("r_clutch", T("Remplacement de l'embrayage", "Clutch replacement"),
      [T("Remplacer disque, mécanisme et butée ; contrôler le volant moteur (bi-masse) et la commande.")], VERIF, [], ["clutch_kit"], 3)
    r("r_brakes", T("Réparation du freinage", "Brake repair"),
      [T("Remplacer les pièces défectueuses, purger le circuit avec le liquide préconisé, contrôler l'efficacité.")], VERIF,
      [T("Organe de sécurité : contrôle final obligatoire.")], ["brake_pads"], 2)
    r("r_srs", T("Intervention sur le système airbag", "Airbag system work"),
      [T("Réservé à un technicien formé : couper le contact, débrancher la batterie, attendre le délai constructeur, manipuler les modules face active vers le haut."),
       T("Remplacer les composants défectueux (contacteur tournant, connecteurs) ; ne jamais réparer un faisceau SRS."),
       T("Effacer les codes avec un outil compatible SRS.")], [], [T("Risque de déclenchement et de blessures graves.")], [], 3)

    for id, fr, en, sys in [("battery", "Batterie", "Battery", "electrical.battery"), ("alternator", "Alternateur", "Alternator", "electrical.charging"),
                            ("starter", "Démarreur", "Starter", "electrical.starting"), ("aux_belt", "Courroie d'accessoires", "Auxiliary belt", "engine.cooling"),
                            ("coil", "Bobine d'allumage", "Ignition coil", "petrol.ignition"), ("spark_plug", "Bougie d'allumage", "Spark plug", "petrol.spark_plugs"),
                            ("fuel_pump", "Pompe à carburant", "Fuel pump", "petrol.fuel_pump"), ("fuel_filter", "Filtre à carburant", "Fuel filter", "diesel.fuel_supply"),
                            ("injector", "Injecteur", "Injector", "diesel.injectors"), ("boost_hose", "Durite de suralimentation", "Boost hose", "diesel.intake"),
                            ("maf", "Débitmètre d'air", "MAF sensor", "air.maf"), ("turbo", "Turbocompresseur", "Turbocharger", "diesel.turbo"),
                            ("egr_valve", "Vanne EGR", "EGR valve", "diesel.egr"), ("dpf", "Filtre à particules", "DPF", "diesel.dpf"),
                            ("glow_plug", "Bougie de préchauffage", "Glow plug", "diesel.glow_plugs"), ("glow_module", "Boîtier de préchauffage", "Glow module", "diesel.glow_relay"),
                            ("hp_pump", "Pompe haute pression", "HP pump", "diesel.hp_pump"), ("thermostat", "Thermostat", "Thermostat", "engine.cooling"),
                            ("water_pump", "Pompe à eau", "Water pump", "engine.cooling"), ("head_gasket", "Joint de culasse", "Head gasket", "engine.compression"),
                            ("timing_kit", "Kit de distribution", "Timing kit", "engine.timing"), ("clutch_kit", "Kit d'embrayage", "Clutch kit", "transmission.clutch"),
                            ("brake_pads", "Plaquettes de frein", "Brake pads", "chassis.brakes"), ("ckp_sensor", "Capteur PMH", "Crank sensor", "engine.ckp"),
                            ("cmp_sensor", "Capteur arbre à cames", "Cam sensor", "engine.cmp"), ("o2_sensor", "Sonde lambda", "O2 sensor", "petrol.lambda"),
                            ("map_sensor", "Capteur MAP", "MAP sensor", "air.map"), ("rail_sensor", "Capteur pression rail", "Rail pressure sensor", "diesel.rail_sensor"),
                            ("catalyst", "Catalyseur", "Catalytic converter", "petrol.catalyst"), ("throttle_body", "Boîtier papillon", "Throttle body", "petrol.throttle"),
                            ("wheel_sensor", "Capteur de roue", "Wheel speed sensor", "chassis.wheel_sensors")]:
        p.part(id, T(fr, en), sys)


def faults(p: Pack):
    f = p.fault
    # ============ ELECTRICAL / STARTING ============
    f("f_battery_weak", "electrical.battery", T("Batterie faible ou en fin de vie", "Weak / failing battery", "بطارية ضعيفة"),
      T("Capacité insuffisante pour le démarrage, surtout à froid. Fréquent après 5 ans ou après décharges profondes."),
      [("sym:no_start", "WF"), ("sym:hard_cold_start", "MF"), ("sym:battery_drain", "MF"), ("ans:q_cranks=slow", "SF"), ("ans:q_cranks=click", "MF"),
       ("ans:q_cranks=normal", "SA"), ("ans:q_battery_age=yes", "MF"), ("ans:q_battery_age=no", "WA"), ("ans:q_temp=cold", "WF"),
       ("obd:voltage_low_off", "SF"), ("meas:battery_discharged", "SF"), ("meas:battery_ok", "SA"), ("meas:battery_weak_cranking", "SF"), ("dtc:P0562", "WF")],
      ["t_batt_rest", "t_batt_load"], "r_battery", freq="COMMON", kind="ELECTRICAL", parts=["battery"])
    f("f_charging", "electrical.charging", T("Défaut de charge (alternateur / régulateur / courroie)", "Charging fault (alternator / regulator / belt)", "عطل في الشحن"),
      T("L'alternateur ne recharge pas ou surcharge la batterie."),
      [("sym:charging_light", "SF"), ("sym:battery_drain", "MF"), ("ans:q_drain_time=while_driving", "SF"), ("ans:q_charging_light=yes", "SF"), ("ans:q_charging_light=no", "MA"),
       ("obd:charge_low_running", "SF"), ("obd:charge_high_running", "SF"), ("meas:charging_low", "C"), ("meas:charging_high", "C"), ("meas:charging_ok", "SA"),
       ("dtc:P0620", "SF"), ("dtc:P0562", "MF"), ("dtc:P0563", "MF"), ("sym:no_start", "WF")],
      ["t_charging"], "r_alternator", freq="COMMON", kind="ELECTRICAL", parts=["alternator", "aux_belt"])
    f("f_parasitic_drain", "electrical.battery", T("Consommation parasite au repos", "Parasitic drain", "استهلاك طفيلي"),
      T("Un consommateur ou un calculateur reste actif véhicule verrouillé et vide la batterie."),
      [("sym:battery_drain", "SF"), ("ans:q_drain_time=overnight", "MF"), ("ans:q_drain_time=days", "MF"), ("ans:q_drain_time=while_driving", "SA"),
       ("meas:drain_high", "C"), ("meas:drain_ok", "SA")],
      ["t_drain"], "r_wiring", freq="OCCASIONAL", kind="ELECTRICAL")
    f("f_starter", "electrical.starting", T("Démarreur ou solénoïde défectueux", "Faulty starter / solenoid", "عطل المارش"),
      T("Le démarreur n'entraîne pas ou entraîne mal le moteur malgré une batterie correcte."),
      [("sym:no_start", "MF"), ("ans:q_cranks=click", "SF"), ("ans:q_cranks=nothing", "MF"), ("ans:q_cranks=slow", "WF"), ("ans:q_cranks=normal", "EX"),
       ("meas:battery_ok", "WF"), ("meas:vdrop_ok", "MF"), ("meas:starter_signal_ok", "MF")],
      ["t_vdrop_start", "t_starter_signal"], "r_starter", freq="OCCASIONAL", kind="ELECTRICAL", parts=["starter"])
    f("f_start_cables", "electrical.grounds", T("Connexions batterie / masses résistives", "Poor battery terminals / grounds", "توصيلات أو تأريض رديء"),
      T("Cosses oxydées, tresse de masse ou câble endommagé : forte chute de tension au démarrage."),
      [("sym:no_start", "WF"), ("ans:q_cranks=click", "MF"), ("ans:q_cranks=slow", "MF"), ("ans:q_cranks=normal", "SA"), ("meas:vdrop_high", "C"), ("meas:vdrop_ok", "SA"),
       ("ans:q_since=after_work", "WF")],
      ["t_vdrop_start", "t_ground"], "r_wiring", freq="COMMON", kind="ELECTRICAL")
    f("f_start_control", "electrical.starting", T("Défaut de commande du démarreur", "Starter control fault", "عطل في أمر التشغيل"),
      T("Commande absente : relais de démarrage, contacteur, sécurité embrayage/sélecteur, antidémarrage ou calculateur."),
      [("sym:no_start", "WF"), ("ans:q_cranks=nothing", "SF"), ("ans:q_cranks=click", "WA"), ("ans:q_cranks=normal", "EX"), ("meas:starter_signal_missing", "C"),
       ("meas:starter_signal_ok", "SA"), ("dtc:P0615", "SF"), ("dtc:P0616", "SF"), ("dtc:P0617", "SF")],
      ["t_starter_signal", "t_fuse_relay"], "r_wiring", freq="OCCASIONAL", kind="ELECTRICAL")
    f("f_immobilizer", "electrical.immobilizer", T("Antidémarrage actif (clé non reconnue)", "Immobilizer active (key not recognised)", "مانع التشغيل نشط"),
      T("Le calculateur interdit l'injection ou le démarrage : transpondeur, antenne, synchronisation. Programmation de clés non disponible dans cette application."),
      [("sym:no_start", "WF"), ("sym:start_then_stall", "MF"), ("ans:q_immo=yes", "SF"), ("ans:q_immo=no", "MA"), ("dtc:P0513", "C"), ("ans:q_since=after_work", "WF")],
      [], "r_wiring", freq="OCCASIONAL", kind="ELECTRONIC")
    f("f_sensor_supply", "electrical.sensor_supply", T("Alimentation 5 V des capteurs en défaut", "Sensor 5 V reference fault", "عطل تغذية 5 فولت"),
      T("La référence 5 V partagée par plusieurs capteurs est en court-circuit ou absente : nombreux codes simultanés, mode dégradé, démarrage impossible."),
      [("dtc:P0641", "C"), ("dtc:P0651", "C"), ("dtc:P0697", "C"), ("dtc:P0642", "SF"), ("dtc:P0643", "SF"), ("dtc:P0652", "SF"), ("dtc:P0653", "SF"),
       ("dtc:P0698", "SF"), ("dtc:P0699", "SF"), ("sym:limp_mode", "WF"), ("sym:no_start", "WF"), ("meas:vref_missing", "C"), ("meas:vref_ok", "SA")],
      ["t_vref", "t_continuity"], "r_wiring", freq="OCCASIONAL", kind="ELECTRICAL")
    f("f_can_network", "electrical.network", T("Défaut de communication réseau (CAN)", "Network communication fault (CAN)", "عطل اتصال الشبكة"),
      T("Un calculateur ne communique plus : alimentation/masse du module, ligne CAN coupée ou en court-circuit, module défectueux."),
      [("dtc:U0100", "SF"), ("dtc:U0101", "SF"), ("dtc:U0121", "SF"), ("dtc:U0140", "SF"), ("dtc:U0155", "SF"), ("dtc:U0151", "SF"), ("dtc:U0001", "SF"),
       ("dtc:U0073", "SF"), ("dtc:U0*", "MF"), ("sym:no_start", "WF")],
      ["t_can_bus", "t_fuse_relay", "t_ground"], "r_wiring", freq="OCCASIONAL", kind="ELECTRICAL")
    # ============ ENGINE COMMON ============
    f("f_ckp", "engine.ckp", T("Capteur PMH (vilebrequin) défectueux", "Faulty crankshaft position sensor", "عطل حساس عمود المرفق"),
      T("Sans signal vilebrequin, le calculateur n'injecte pas. Panne fréquente : coupure à chaud, démarrage impossible puis possible après refroidissement."),
      [("sym:no_start", "MF"), ("sym:start_then_stall", "MF"), ("sym:stalling", "MF"), ("sym:hard_hot_start", "MF"), ("ans:q_rpm_crank=no", "SF"),
       ("ans:q_rpm_crank=yes", "SA"), ("ans:q_temp=hot", "WF"), ("ans:q_cranks=normal", "WF"), ("dtc:P0335", "C"), ("dtc:P0336", "SF"), ("dtc:P0337", "SF"),
       ("dtc:P0338", "SF"), ("dtc:P0339", "SF"), ("dtc:P0016", "WF")],
      ["t_live_ckp", "t_ckp_sensor"], "r_sensor_replace", freq="COMMON", kind="ELECTRICAL", parts=["ckp_sensor"])
    f("f_cmp", "engine.cmp", T("Capteur arbre à cames défectueux", "Faulty camshaft position sensor", "عطل حساس عمود الكامات"),
      T("Perte de synchronisation : démarrage long, calage, mode dégradé selon moteur."),
      [("sym:hard_cold_start", "WF"), ("sym:no_start", "WF"), ("sym:stalling", "WF"), ("sym:start_then_stall", "WF"), ("dtc:P0340", "C"), ("dtc:P0341", "SF"),
       ("dtc:P0342", "SF"), ("dtc:P0343", "SF"), ("dtc:P0016", "MF"), ("ans:q_rpm_crank=yes", "WF")],
      ["t_cmp_sensor"], "r_sensor_replace", freq="OCCASIONAL", kind="ELECTRICAL", parts=["cmp_sensor"])
    f("f_timing", "engine.timing", T("Distribution décalée, usée ou cassée", "Timing jumped, worn or broken", "خلل في التوزيع"),
      T("Décalage (saut de dent, chaîne allongée) ou rupture : perte de compression, corrélation vilebrequin/arbre à cames hors tolérance."),
      [("sym:no_start", "MF"), ("sym:power_loss", "WF"), ("sym:rough_idle", "WF"), ("sym:abnormal_noise", "WF"), ("ans:q_noise_type=tick", "WF"),
       ("ans:q_cranks=normal", "WF"), ("ans:q_rpm_crank=yes", "WF"), ("dtc:P0016", "SF"), ("dtc:P0017", "SF"), ("dtc:P0008", "SF"), ("dtc:P0018", "SF"),
       ("obd:map_high_idle", "WF"), ("ans:q_since=after_work", "MF")],
      ["t_timing_marks", "t_compression"], "r_timing", freq="OCCASIONAL", safety="CAUTION",
      note=T("Distribution suspectée : ne pas insister au démarreur, risque de casse moteur."), parts=["timing_kit"])
    f("f_low_compression", "engine.compression", T("Compression insuffisante (soupape, segments)", "Low compression (valve, rings)", "انضغاط ضعيف"),
      T("Défaut mécanique interne d'un ou plusieurs cylindres."),
      [("sym:rough_idle", "MF"), ("sym:misfire_felt", "MF"), ("sym:power_loss", "WF"), ("sym:hard_cold_start", "MF"), ("sym:blue_smoke", "WF"),
       ("ans:q_misfire_cyl=one", "WF"), ("ans:q_misfire_moves=stays", "MF"), ("dtc:P030?", "WF"), ("sym:oil_consumption", "WF")],
      ["t_compression"], "r_head_gasket", freq="RARE")
    f("f_head_gasket", "engine.cooling", T("Joint de culasse défectueux", "Blown head gasket", "تلف جوان رأس المحرك"),
      T("Passage de gaz dans le circuit de refroidissement ou de liquide dans les cylindres : surchauffe, fumée blanche sucrée, perte de liquide."),
      [("sym:overheating", "MF"), ("sym:white_smoke", "MF"), ("sym:coolant_loss", "SF"), ("ans:q_white_type=sweet", "SF"), ("ans:q_white_type=vanishes", "SA"),
       ("ans:q_white_type=fuel", "MA"), ("ans:q_heater=yes", "WF"), ("ans:q_coolant_level=yes", "MF"), ("ans:q_coolant_level=no", "MA"), ("sym:misfire_felt", "WF")],
      ["t_combustion_gas", "t_cooling_pressure", "t_compression"], "r_head_gasket", freq="OCCASIONAL", safety="DO_NOT_DRIVE",
      note=T("Rouler avec un joint de culasse défectueux peut détruire le moteur."), parts=["head_gasket"])
    f("f_thermostat_closed", "engine.cooling", T("Thermostat bloqué fermé", "Thermostat stuck closed", "منظم حرارة عالق مغلق"),
      T("Le liquide ne circule pas vers le radiateur : surchauffe rapide, durite radiateur froide."),
      [("sym:overheating", "SF"), ("obd:coolant_overheat", "MF"), ("ans:q_fan=yes", "WF"), ("ans:q_coolant_level=no", "WF"), ("ans:q_heater=no", "WF")],
      ["t_thermostat", "t_cooling_pressure"], "r_cooling", freq="OCCASIONAL", safety="DO_NOT_DRIVE", parts=["thermostat"])
    f("f_thermostat_open", "engine.cooling", T("Thermostat bloqué ouvert", "Thermostat stuck open", "منظم حرارة عالق مفتوح"),
      T("Le moteur n'atteint pas sa température : surconsommation, chauffage faible, code P0128."),
      [("dtc:P0128", "C"), ("obd:coolant_cold_running", "SF"), ("sym:high_consumption", "MF"), ("ans:q_heater=yes", "WF"), ("sym:hard_cold_start", "WA")],
      ["t_thermostat"], "r_cooling", freq="COMMON", parts=["thermostat"])
    f("f_cooling_fan", "engine.cooling", T("Motoventilateur ou sa commande défaillant", "Cooling fan or control failure", "عطل مروحة التبريد"),
      T("Surchauffe surtout à l'arrêt et en circulation lente."),
      [("sym:overheating", "MF"), ("ans:q_fan=no", "SF"), ("ans:q_fan=yes", "SA"), ("dtc:P0480", "C"), ("dtc:P0691", "SF"), ("dtc:P0692", "SF"), ("ans:q_uphill=no", "WF")],
      ["t_fan", "t_fuse_relay"], "r_cooling", freq="OCCASIONAL", safety="DO_NOT_DRIVE", kind="ELECTRICAL")
    f("f_coolant_leak", "engine.cooling", T("Fuite du circuit de refroidissement / pompe à eau", "Coolant leak / water pump", "تسرب سائل التبريد"),
      T("Manque de liquide : surchauffe, poches d'air, chauffage froid."),
      [("sym:overheating", "MF"), ("sym:coolant_loss", "SF"), ("ans:q_coolant_level=yes", "SF"), ("ans:q_coolant_level=no", "SA"), ("ans:q_heater=yes", "MF")],
      ["t_cooling_pressure"], "r_cooling", freq="COMMON", safety="DO_NOT_DRIVE", parts=["water_pump"])
    f("f_ect_sensor", "engine.cooling", T("Sonde de température moteur défectueuse", "Faulty coolant temperature sensor", "عطل حساس حرارة المحرك"),
      T("Information de température fausse : démarrage difficile, ventilateur permanent, surconsommation."),
      [("dtc:P0115", "C"), ("dtc:P0116", "SF"), ("dtc:P0117", "SF"), ("dtc:P0118", "SF"), ("dtc:P0119", "SF"), ("obd:ect_implausible", "SF"),
       ("sym:hard_cold_start", "WF"), ("sym:high_consumption", "WF"), ("sym:black_smoke", "WF")],
      ["t_thermostat", "t_continuity"], "r_sensor_replace", freq="OCCASIONAL", kind="ELECTRICAL")
    f("f_oil_pressure", "engine.lubrication", T("Pression d'huile insuffisante", "Low oil pressure", "ضغط زيت منخفض"),
      T("Manque d'huile, pompe, crépine colmatée, usure : risque de casse imminent."),
      [("sym:oil_pressure_light", "SF"), ("sym:knocking", "WF"), ("ans:q_noise_type=knock", "MF"), ("dtc:P0524", "C"), ("dtc:P0520", "MF"), ("dtc:P0521", "MF"),
       ("ans:q_oil_level=yes", "MF")],
      ["t_oil_pressure"], None, freq="OCCASIONAL", safety="DO_NOT_DRIVE",
      note=T("Arrêter immédiatement le moteur. Ne pas redémarrer avant contrôle du niveau et de la pression."))
    f("f_intake_leak", "air.intake", T("Prise d'air à l'admission", "Intake air leak", "تسرب هواء في السحب"),
      T("Air non mesuré entrant après le débitmètre (essence) : mélange pauvre, ralenti instable. Sur turbo : perte de pression."),
      [("sym:rough_idle", "MF"), ("sym:stalling", "WF"), ("sym:hesitation", "WF"), ("dtc:P0171", "SF"), ("dtc:P0174", "SF"), ("dtc:P2187", "SF"), ("dtc:P2279", "C"),
       ("obd:trim_lean_b1", "MF"), ("obd:trim_lean_b2", "MF"), ("obd:map_high_idle", "MF"), ("ans:q_load=idle", "MF"), ("ans:q_noise_type=whistle", "WF")],
      ["t_smoke_test", "t_fuel_trims"], "r_intake_leak", fuels=P, freq="COMMON")
    f("f_boost_leak", "diesel.intake", T("Fuite du circuit de suralimentation", "Boost leak", "تسرب ضغط الشحن"),
      T("Durite percée/déboîtée, échangeur fissuré, collier : sous-suralimentation, fumée noire, sifflement."),
      [("sym:power_loss", "MF"), ("sym:turbo_no_boost", "SF"), ("sym:black_smoke", "MF"), ("sym:turbo_whistle", "MF"), ("sym:limp_mode", "WF"),
       ("ans:q_load=accel", "MF"), ("ans:q_uphill=yes", "WF"), ("ans:q_turbo=no_boost", "SF"), ("ans:q_turbo=normal", "MA"), ("ans:q_noise_type=whistle", "MF"),
       ("dtc:P0299", "SF"), ("dtc:P2263", "MF"), ("obd:boost_under", "SF"), ("ans:q_since=sudden", "WF")],
      ["t_smoke_test", "t_boost_live"], "r_intake_leak", asp=TURBO, freq="COMMON", parts=["boost_hose"])
    f("f_turbo_failed", "diesel.turbo", T("Turbocompresseur défectueux", "Failed turbocharger", "شاحن توربيني تالف"),
      T("Usure de l'axe, aubes endommagées, fuite d'huile : perte de puissance, fumée bleue, sifflement fort."),
      [("sym:power_loss", "MF"), ("sym:turbo_no_boost", "SF"), ("sym:blue_smoke", "MF"), ("sym:turbo_whistle", "SF"), ("sym:oil_consumption", "MF"),
       ("ans:q_turbo=no_boost", "SF"), ("ans:q_turbo=normal", "SA"), ("ans:q_oil_level=yes", "WF"), ("dtc:P0299", "MF"), ("obd:boost_under", "MF")],
      ["t_turbo_play", "t_boost_live"], "r_turbo", asp=TURBO, freq="OCCASIONAL", safety="CAUTION",
      note=T("Turbo qui fuit de l'huile : risque d'emballement moteur sur diesel. Arrêter le moteur si le régime monte seul."), parts=["turbo"])
    f("f_vgt_stuck", "diesel.vgt", T("Géométrie variable grippée / commande défaillante", "Sticking VGT / actuator fault", "تيربو متغير عالق"),
      T("Calamine dans la géométrie variable ou actionneur défectueux : sous- ou sur-suralimentation, mode dégradé."),
      [("sym:power_loss", "MF"), ("sym:turbo_no_boost", "MF"), ("sym:limp_mode", "MF"), ("ans:q_turbo=intermittent", "SF"), ("ans:q_short_trips=yes", "WF"),
       ("dtc:P0234", "SF"), ("dtc:P0299", "MF"), ("dtc:P2563", "SF"), ("dtc:P0045", "SF"), ("dtc:P0046", "SF"), ("dtc:P2263", "MF"),
       ("obd:boost_over", "SF"), ("obd:boost_under", "MF")],
      ["t_vgt_actuator", "t_boost_live"], "r_turbo", fuels=D, asp=TURBO, freq="COMMON")
    f("f_maf", "air.maf", T("Débitmètre d'air défectueux ou encrassé", "Faulty / dirty MAF sensor", "حساس تدفق هواء معطل"),
      T("Mesure d'air erronée : perte de puissance, fumée noire (diesel), mélange incorrect (essence)."),
      [("sym:power_loss", "MF"), ("sym:black_smoke", "MF"), ("sym:hesitation", "MF"), ("sym:stalling", "WF"), ("sym:rough_idle", "WF"),
       ("dtc:P0100", "SF"), ("dtc:P0101", "SF"), ("dtc:P0102", "SF"), ("dtc:P0103", "SF"), ("dtc:P0104", "MF"), ("dtc:P0171", "MF"), ("dtc:P0174", "MF"),
       ("dtc:P0068", "MF"), ("obd:trim_lean_b1", "WF"), ("ans:q_load=accel", "WF"), ("ans:q_since=progressive", "WF")],
      ["t_maf_live", "t_air_filter"], "r_maf", freq="COMMON", kind="ELECTRICAL", parts=["maf"])
    f("f_map_sensor", "air.map", T("Capteur MAP / suralimentation défectueux", "Faulty MAP / boost sensor", "عطل حساس MAP"),
      T("Information de pression fausse : mode dégradé, perte de puissance, mélange incorrect."),
      [("sym:power_loss", "WF"), ("sym:limp_mode", "MF"), ("sym:black_smoke", "WF"), ("dtc:P0105", "SF"), ("dtc:P0106", "SF"), ("dtc:P0107", "SF"), ("dtc:P0108", "SF"),
       ("dtc:P0235", "SF"), ("dtc:P0236", "SF"), ("dtc:P0237", "SF"), ("dtc:P0238", "SF"), ("dtc:P0069", "SF"), ("obd:map_baro_mismatch_off", "C")],
      ["t_map_live", "t_vref"], "r_sensor_replace", freq="OCCASIONAL", kind="ELECTRICAL", parts=["map_sensor"])
    f("f_egr", "diesel.egr", T("Vanne EGR encrassée ou grippée", "Clogged / sticking EGR valve", "صمام EGR متسخ أو عالق"),
      T("EGR bloquée ouverte : fumée noire, perte de puissance, ralenti instable, calage. Bloquée fermée : codes de débit EGR insuffisant."),
      [("sym:black_smoke", "MF"), ("sym:power_loss", "MF"), ("sym:rough_idle", "MF"), ("sym:stalling", "WF"), ("sym:hesitation", "WF"), ("ans:q_short_trips=yes", "MF"),
       ("ans:q_load=idle", "WF"), ("dtc:P0400", "SF"), ("dtc:P0401", "SF"), ("dtc:P0402", "SF"), ("dtc:P0403", "SF"), ("dtc:P0404", "SF"), ("dtc:P0405", "MF"),
       ("dtc:P0406", "MF"), ("dtc:P0409", "MF"), ("dtc:P2413", "SF"), ("obd:egr_error", "SF")],
      ["t_egr"], "r_egr", freq="COMMON", parts=["egr_valve"])
    # ============ PETROL ============
    f("f_coil", "petrol.ignition", T("Bobine d'allumage défectueuse", "Faulty ignition coil", "ملف إشعال معطل"),
      T("Raté sur un cylindre, souvent à chaud ou en charge ; voyant clignotant si sévère."),
      [("sym:misfire_felt", "SF"), ("sym:rough_idle", "MF"), ("sym:mil_flashing", "MF"), ("sym:hesitation", "MF"), ("sym:vibrations", "WF"), ("ans:q_misfire_cyl=one", "MF"),
       ("ans:q_misfire_cyl=several", "WA"), ("ans:q_misfire_moves=moves", "C"), ("ans:q_misfire_moves=stays", "SA"), ("ans:q_load=accel", "WF"),
       ("dtc:P0301", "MF"), ("dtc:P0302", "MF"), ("dtc:P0303", "MF"), ("dtc:P0304", "MF"), ("dtc:P0305", "MF"), ("dtc:P0306", "MF"),
       ("dtc:P035?", "SF"), ("dtc:P036?", "SF"), ("ans:q_vib_when=idle", "WF")],
      ["t_coil_swap"], "r_ignition", fuels=P, freq="COMMON", kind="ELECTRICAL", parts=["coil"])
    f("f_spark_plugs", "petrol.spark_plugs", T("Bougies d'allumage usées / encrassées", "Worn / fouled spark plugs", "شمعات إشعال بالية"),
      T("Ratés, démarrage difficile, surconsommation."),
      [("sym:misfire_felt", "MF"), ("sym:hard_cold_start", "MF"), ("sym:high_consumption", "WF"), ("sym:rough_idle", "MF"), ("sym:hesitation", "WF"),
       ("ans:q_misfire_cyl=several", "MF"), ("ans:q_since=progressive", "MF"), ("dtc:P0300", "MF"), ("dtc:P030?", "WF")],
      ["t_spark_plugs", "t_coil_swap"], "r_ignition", fuels=P, freq="COMMON", parts=["spark_plug"])
    f("f_fuel_pump_petrol", "petrol.fuel_pump", T("Pompe à essence ou sa commande défaillante", "Fuel pump or control failure", "عطل مضخة البنزين"),
      T("Pas ou peu de débit : non-démarrage, coupure en charge, démarrage difficile à chaud."),
      [("sym:no_start", "MF"), ("sym:start_then_stall", "MF"), ("sym:power_loss", "WF"), ("sym:hard_hot_start", "MF"), ("sym:stalling", "MF"),
       ("ans:q_pump_prime=no", "SF"), ("ans:q_pump_prime=yes", "MA"), ("ans:q_rpm_crank=yes", "WF"), ("ans:q_cranks=normal", "WF"),
       ("dtc:P0087", "MF"), ("dtc:P0230", "SF"), ("dtc:P0627", "SF"), ("dtc:P0628", "SF"), ("dtc:P0629", "SF"), ("dtc:P0171", "WF")],
      ["t_pump_supply", "t_fuel_pressure"], "r_fuel_pump", fuels=P, freq="COMMON", parts=["fuel_pump"])
    f("f_fuel_pressure_low_petrol", "petrol.fuel_pressure", T("Pression d'essence insuffisante (filtre, régulateur)", "Low petrol fuel pressure (filter, regulator)", "ضغط بنزين منخفض"),
      T("Filtre colmaté ou régulateur défectueux : manque de puissance en charge, mélange pauvre."),
      [("sym:power_loss", "MF"), ("sym:hesitation", "MF"), ("ans:q_load=accel", "MF"), ("ans:q_uphill=yes", "MF"), ("dtc:P0171", "MF"), ("dtc:P0174", "MF"),
       ("dtc:P0087", "SF"), ("dtc:P0191", "WF"), ("obd:trim_lean_b1", "MF")],
      ["t_fuel_pressure", "t_fuel_trims"], "r_fuel_pump", fuels=P, freq="OCCASIONAL", parts=["fuel_filter"])
    f("f_injector_petrol", "petrol.injectors", T("Injecteur essence défectueux (bouché, fuyard, coupé)", "Faulty petrol injector", "حاقن بنزين معطل"),
      T("Raté sur un cylindre, démarrage difficile à chaud (fuyard), mélange riche ou pauvre."),
      [("sym:misfire_felt", "MF"), ("sym:rough_idle", "MF"), ("sym:hard_hot_start", "MF"), ("sym:high_consumption", "WF"), ("ans:q_misfire_moves=stays", "MF"),
       ("dtc:P020?", "SF"), ("dtc:P0201", "SF"), ("dtc:P030?", "WF"), ("dtc:P0172", "WF"), ("dtc:P0171", "WF")],
      ["t_injector_balance", "t_fuel_pressure"], "r_injectors_petrol", fuels=P, freq="OCCASIONAL", parts=["injector"])
    f("f_o2_sensor", "petrol.lambda", T("Sonde lambda défectueuse", "Faulty oxygen sensor", "حساس أكسجين معطل"),
      T("Sonde lente, figée ou chauffage HS : surconsommation, régulation incorrecte, codes lambda."),
      [("sym:high_consumption", "MF"), ("sym:mil_on", "WF"), ("dtc:P013?", "SF"), ("dtc:P014?", "SF"), ("dtc:P015?", "SF"), ("dtc:P2195", "SF"), ("dtc:P2196", "SF"),
       ("dtc:P2270", "MF"), ("dtc:P2271", "MF"), ("dtc:P0030", "SF"), ("dtc:P0036", "SF"), ("dtc:P0420", "WF")],
      ["t_o2_sensor"], "r_sensor_replace", fuels=P, freq="COMMON", kind="ELECTRICAL", parts=["o2_sensor"])
    f("f_catalyst", "petrol.catalyst", T("Catalyseur inefficace ou colmaté", "Inefficient / clogged catalyst", "محفز غير فعال"),
      T("Efficacité insuffisante (P0420/P0430). Colmaté : perte de puissance importante. Souvent conséquence de ratés ou de consommation d'huile."),
      [("dtc:P0420", "SF"), ("dtc:P0430", "SF"), ("sym:power_loss", "WF"), ("ans:q_uphill=yes", "WF"), ("sym:mil_flashing", "WF")],
      ["t_o2_sensor", "t_cat_temp"], None, fuels=P, freq="OCCASIONAL", parts=["catalyst"])
    f("f_throttle", "petrol.throttle", T("Boîtier papillon encrassé ou défectueux", "Dirty / faulty throttle body", "خانق متسخ أو معطل"),
      T("Ralenti instable, calage au lever de pied, mode dégradé (papillon motorisé)."),
      [("sym:rough_idle", "MF"), ("sym:stalling", "MF"), ("sym:limp_mode", "MF"), ("ans:q_load=idle", "MF"), ("dtc:P0121", "SF"), ("dtc:P0122", "SF"), ("dtc:P0123", "SF"),
       ("dtc:P2101", "SF"), ("dtc:P2111", "SF"), ("dtc:P2112", "SF"), ("dtc:P2119", "SF"), ("dtc:P2135", "SF"), ("dtc:P0506", "MF"), ("dtc:P0507", "MF"), ("dtc:P0505", "MF")],
      ["t_throttle"], "r_sensor_replace", fuels=P, freq="COMMON", parts=["throttle_body"])
    f("f_evap", "petrol.evap", T("Fuite EVAP / électrovanne de purge", "EVAP leak / purge valve", "تسرب نظام EVAP"),
      T("Bouchon mal serré, fuite de canister, électrovanne de purge bloquée ouverte (démarrage difficile après le plein, ralenti instable)."),
      [("dtc:P0440", "SF"), ("dtc:P0441", "SF"), ("dtc:P0442", "SF"), ("dtc:P0455", "SF"), ("dtc:P0456", "SF"), ("dtc:P0443", "SF"), ("sym:fuel_smell", "MF"),
       ("ans:q_since=after_refuel", "MF"), ("sym:hard_hot_start", "WF")],
      ["t_evap"], None, fuels=P, freq="OCCASIONAL")
    f("f_knock_sensor", "petrol.ignition", T("Capteur de cliquetis / cliquetis réel", "Knock sensor / actual knock", "حساس الطرق"),
      T("Capteur ou câblage défectueux (avance réduite, perte de puissance) ou cliquetis réel (carburant inadapté, calamine, surchauffe)."),
      [("dtc:P0325", "C"), ("dtc:P0327", "SF"), ("dtc:P0328", "SF"), ("dtc:P0330", "SF"), ("sym:knocking", "MF"), ("ans:q_noise_type=rattle", "MF"), ("sym:power_loss", "WF")],
      ["t_continuity"], "r_sensor_replace", fuels=P, freq="RARE", kind="ELECTRICAL")
    f("f_oil_burning_petrol", "engine.lubrication", T("Consommation d'huile (segments / joints de queues de soupapes)", "Oil burning (rings / valve stem seals)", "حرق الزيت"),
      T("Fumée bleue au démarrage ou en décélération, encrassement des bougies, consommation d'huile."),
      [("sym:blue_smoke", "SF"), ("sym:oil_consumption", "SF"), ("ans:q_oil_level=yes", "SF"), ("ans:q_oil_level=no", "MA"), ("ans:q_temp=cold", "WF")],
      ["t_compression", "t_spark_plugs"], None, freq="OCCASIONAL")
    # ============ DIESEL ============
    f("f_glow_plugs", "diesel.glow_plugs", T("Bougies de préchauffage défectueuses", "Faulty glow plugs", "شمعات تسخين معطلة"),
      T("Démarrage difficile à froid, fumée blanche au démarrage, claquements à froid."),
      [("sym:hard_cold_start", "SF"), ("sym:white_smoke", "MF"), ("ans:q_temp=cold", "MF"), ("ans:q_temp=hot", "SA"), ("ans:q_white_type=fuel", "MF"),
       ("ans:q_white_type=sweet", "MA"), ("sym:glow_light_flashing", "MF"), ("ans:q_glow=flashing", "MF"), ("dtc:P0380", "SF"), ("dtc:P067?", "SF"), ("dtc:P0382", "SF")],
      ["t_glow_plugs"], "r_glow", fuels=D, freq="COMMON", kind="ELECTRICAL", parts=["glow_plug"])
    f("f_glow_relay", "diesel.glow_relay", T("Relais / boîtier de préchauffage défaillant", "Glow plug relay / module failure", "مرحل التسخين معطل"),
      T("Aucune bougie alimentée : démarrage très difficile à froid sur toutes les bougies."),
      [("sym:hard_cold_start", "MF"), ("ans:q_temp=cold", "MF"), ("ans:q_glow=no", "MF"), ("ans:q_glow=flashing", "MF"), ("dtc:P0670", "C"), ("dtc:P0683", "SF"), ("dtc:P0381", "WF")],
      ["t_glow_relay", "t_glow_plugs"], "r_glow", fuels=D, freq="OCCASIONAL", kind="ELECTRICAL", parts=["glow_module"])
    f("f_air_in_fuel", "diesel.fuel_supply", T("Prise d'air dans l'alimentation gasoil", "Air ingress in diesel supply", "دخول هواء في تغذية الديزل"),
      T("Bulles dans le circuit : désamorçage, démarrage long le matin, calage."),
      [("sym:no_start", "MF"), ("sym:start_then_stall", "SF"), ("sym:hard_cold_start", "MF"), ("sym:stalling", "MF"), ("ans:q_fuel_air=yes", "C"), ("ans:q_fuel_air=no", "MA"),
       ("ans:q_since=after_work", "MF"), ("dtc:P0087", "MF"), ("obd:rail_low_crank", "MF")],
      ["t_low_pressure"], "r_fuel_supply_diesel", fuels=D, freq="COMMON")
    f("f_fuel_filter_diesel", "diesel.fuel_supply", T("Filtre à gasoil colmaté / eau dans le gasoil", "Clogged diesel filter / water in fuel", "فلتر ديزل مسدود"),
      T("Débit insuffisant en charge, à-coups, perte de puissance ; paraffinage par grand froid."),
      [("sym:power_loss", "MF"), ("sym:hesitation", "MF"), ("sym:stalling", "WF"), ("sym:hard_cold_start", "WF"), ("ans:q_load=accel", "MF"), ("ans:q_uphill=yes", "MF"),
       ("ans:q_since=after_refuel", "MF"), ("ans:q_since=progressive", "WF"), ("dtc:P0087", "MF")],
      ["t_fuel_filter", "t_low_pressure"], "r_fuel_supply_diesel", fuels=D, freq="COMMON", parts=["fuel_filter"])
    f("f_injector_leakoff", "diesel.injector_return", T("Injecteur diesel fuyard (retour excessif)", "Leaking diesel injector (excessive leak-off)", "حاقن ديزل يسرب"),
      T("Fuite interne d'un injecteur : pression rail insuffisante, démarrage difficile à chaud ou impossible."),
      [("sym:no_start", "MF"), ("sym:hard_hot_start", "SF"), ("sym:hard_cold_start", "MF"), ("sym:power_loss", "WF"), ("sym:black_smoke", "WF"),
       ("dtc:P0087", "SF"), ("dtc:P0093", "MF"), ("dtc:P0263", "MF"), ("dtc:P0266", "MF"), ("dtc:P0269", "MF"), ("dtc:P0272", "MF"),
       ("obd:rail_low_crank", "SF"), ("ans:q_temp=hot", "MF")],
      ["t_leakoff", "t_rail_crank"], "r_injectors_diesel", fuels=D, inj=["COMMON_RAIL"], freq="COMMON", parts=["injector"])
    f("f_injector_diesel_spray", "diesel.injectors", T("Injecteur diesel défectueux (pulvérisation, débit)", "Faulty diesel injector (spray, flow)", "حاقن ديزل معطل"),
      T("Mauvaise pulvérisation ou débit : claquement, fumée noire/blanche, ralenti instable, codes d'équilibrage."),
      [("sym:black_smoke", "MF"), ("sym:white_smoke", "MF"), ("sym:rough_idle", "MF"), ("sym:knocking", "MF"), ("ans:q_noise_type=knock", "WF"), ("ans:q_white_type=fuel", "MF"),
       ("dtc:P0263", "SF"), ("dtc:P0266", "SF"), ("dtc:P0269", "SF"), ("dtc:P0272", "SF"), ("dtc:P020?", "SF"), ("sym:high_consumption", "WF")],
      ["t_leakoff"], "r_injectors_diesel", fuels=D, freq="OCCASIONAL", parts=["injector"])
    f("f_rail_sensor", "diesel.rail_sensor", T("Capteur de pression rail défectueux", "Faulty rail pressure sensor", "عطل حساس ضغط السكة"),
      T("Information de pression fausse : non-démarrage, mode dégradé, à-coups."),
      [("dtc:P0190", "C"), ("dtc:P0191", "SF"), ("dtc:P0192", "SF"), ("dtc:P0193", "SF"), ("dtc:P0194", "SF"), ("sym:limp_mode", "WF"), ("sym:no_start", "WF"),
       ("obd:rail_not_zero_off", "C")],
      ["t_rail_sensor", "t_vref"], "r_sensor_replace", fuels=D, inj=["COMMON_RAIL"], freq="OCCASIONAL", kind="ELECTRICAL", parts=["rail_sensor"])
    f("f_pressure_regulator", "diesel.pressure_regulator", T("Régulateur de pression / débit défaillant", "Pressure / volume regulator failure", "منظم ضغط معطل"),
      T("Vanne de régulation grippée (pollution, usure) : pression rail instable, trop basse ou trop haute."),
      [("dtc:P0087", "MF"), ("dtc:P0088", "SF"), ("dtc:P0089", "SF"), ("dtc:P0251", "MF"), ("dtc:P2293", "SF"), ("sym:stalling", "MF"), ("sym:power_loss", "MF"),
       ("sym:limp_mode", "MF"), ("sym:no_start", "WF"), ("obd:rail_low_crank", "MF")],
      ["t_regulator", "t_rail_crank"], "r_hp_pump", fuels=D, inj=["COMMON_RAIL"], freq="OCCASIONAL")
    f("f_hp_pump", "diesel.hp_pump", T("Pompe haute pression usée ou défaillante", "Worn / failed high pressure pump", "مضخة ضغط عالي تالفة"),
      T("Débit insuffisant : pression rail basse, non-démarrage. Vérifier l'absence de limaille (pollution de tout le circuit)."),
      [("sym:no_start", "MF"), ("sym:power_loss", "MF"), ("dtc:P0087", "SF"), ("dtc:P0093", "WF"), ("obd:rail_low_crank", "SF"), ("sym:hard_hot_start", "WF")],
      ["t_rail_crank", "t_low_pressure", "t_leakoff"], "r_hp_pump", fuels=D, inj=["COMMON_RAIL"], freq="RARE", parts=["hp_pump"])
    f("f_dpf_clogged", "diesel.dpf", T("Filtre à particules colmaté", "Clogged particulate filter", "فلتر جسيمات مسدود"),
      T("Régénérations impossibles (trajets courts, défaut EGR/injecteurs/capteurs) : perte de puissance, mode dégradé, voyant FAP."),
      [("sym:dpf_light", "SF"), ("sym:power_loss", "MF"), ("sym:limp_mode", "MF"), ("ans:q_short_trips=yes", "MF"), ("ans:q_short_trips=no", "WA"),
       ("dtc:P2002", "SF"), ("dtc:P2463", "C"), ("dtc:P242F", "SF"), ("dtc:P2458", "MF"), ("dtc:P2459", "MF"), ("obd:map_high_idle", "WA")],
      ["t_dpf_pressure", "t_dpf_regen"], "r_dpf", fuels=D, freq="COMMON", parts=["dpf"])
    f("f_dpf_sensor", "diesel.dpf_sensor", T("Capteur de pression différentielle FAP ou ses durites", "DPF differential pressure sensor / hoses", "حساس الضغط التفاضلي"),
      T("Valeur fausse (durite fendue, bouchée, inversée, capteur HS) : régénérations inutiles ou absentes, voyant FAP."),
      [("dtc:P2452", "C"), ("dtc:P2453", "SF"), ("dtc:P2454", "SF"), ("dtc:P2455", "SF"), ("sym:dpf_light", "MF"), ("dtc:P2002", "WF")],
      ["t_dpf_pressure", "t_vref"], "r_sensor_replace", fuels=D, freq="OCCASIONAL", kind="ELECTRICAL")
    f("f_air_filter", "diesel.intake", T("Filtre à air colmaté / entrée d'air obstruée", "Clogged air filter / intake restriction", "فلتر هواء مسدود"),
      T("Manque d'air : fumée noire, perte de puissance en charge."),
      [("sym:black_smoke", "MF"), ("sym:power_loss", "MF"), ("sym:high_consumption", "WF"), ("ans:q_load=accel", "WF"), ("ans:q_since=progressive", "MF"), ("dtc:P0101", "WF")],
      ["t_air_filter", "t_maf_live"], None, freq="OCCASIONAL")
    f("f_oil_burning_diesel", "diesel.turbo", T("Huile aspirée (reniflard, turbo) / emballement", "Oil ingestion (breather, turbo) / runaway", "سحب الزيت"),
      T("Fumée bleue, consommation d'huile, huile dans l'admission. Danger d'emballement."),
      [("sym:blue_smoke", "SF"), ("sym:oil_consumption", "MF"), ("ans:q_oil_level=yes", "MF"), ("sym:turbo_whistle", "WF")],
      ["t_turbo_play", "t_compression"], "r_turbo", fuels=D, freq="OCCASIONAL", safety="CAUTION",
      note=T("En cas d'emballement (régime qui monte seul), couper l'arrivée d'air si possible en sécurité ; ne pas s'approcher des pièces en mouvement."))
    # ============ TRANSMISSION / CHASSIS ============
    f("f_clutch_worn", "transmission.clutch", T("Embrayage usé", "Worn clutch", "قابض بالٍ"),
      T("Le disque patine : le régime monte sans accélération du véhicule, surtout en charge et en rapport élevé."),
      [("sym:clutch_slip", "SF"), ("ans:q_clutch_pedal=yes", "MF"), ("ans:q_uphill=yes", "MF"), ("sym:power_loss", "WF")],
      ["t_clutch_stall"], "r_clutch", freq="COMMON", parts=["clutch_kit"])
    f("f_clutch_hydraulic", "transmission.clutch", T("Commande d'embrayage défaillante (émetteur/récepteur)", "Clutch hydraulic fault", "عطل هيدروليك القابض"),
      T("Débrayage incomplet : vitesses qui craquent, passage difficile moteur tournant."),
      [("sym:hard_shifting", "SF"), ("ans:q_shift_when=all_gears", "SF"), ("ans:q_shift_when=engine_off_ok", "SF"), ("ans:q_shift_when=one_gear", "MA"), ("ans:q_clutch_pedal=yes", "MF")],
      ["t_clutch_stall"], "r_clutch", freq="OCCASIONAL", kind="HYDRAULIC")
    f("f_gearbox_internal", "transmission.manual", T("Usure interne de boîte manuelle (synchros, roulements)", "Manual gearbox internal wear", "تآكل داخلي لعلبة السرعات"),
      T("Craquement sur un rapport, bruit de roulement, sortie de vitesse."),
      [("sym:hard_shifting", "MF"), ("ans:q_shift_when=one_gear", "SF"), ("ans:q_shift_when=engine_off_ok", "MA"), ("ans:q_noise_type=rumble", "WF")],
      ["t_gear_oil"], None, freq="OCCASIONAL")
    f("f_auto_gearbox", "transmission.automatic", T("Défaut de boîte automatique (niveau ATF, électrovannes, calculateur)", "Automatic gearbox fault", "عطل العلبة الأوتوماتيكية"),
      T("À-coups, patinage, mode secours. Les codes du calculateur de boîte ne sont souvent pas accessibles en OBD2 générique."),
      [("sym:auto_gearbox_fault", "SF"), ("dtc:P0700", "SF"), ("dtc:P07??", "SF"), ("dtc:P0730", "SF"), ("dtc:P0740", "MF"), ("dtc:P075?", "SF"), ("dtc:P0715", "SF"),
       ("sym:limp_mode", "WF")],
      ["t_atf"], None, freq="OCCASIONAL")
    f("f_wheel_sensor", "chassis.wheel_sensors", T("Capteur de roue ABS défectueux / cible endommagée", "Faulty ABS wheel speed sensor / tone ring", "حساس عجلة ABS معطل"),
      T("Voyant ABS/ESP allumé ; nécessite un outil accédant au calculateur ABS pour identifier la roue."),
      [("sym:abs_light", "SF"), ("dtc:C*", "WF"), ("dtc:U0121", "WF")],
      ["t_wheel_sensor"], "r_sensor_replace", freq="COMMON", safety="CAUTION", kind="ELECTRICAL", parts=["wheel_sensor"])
    f("f_brake_hydraulic", "chassis.brakes", T("Défaut hydraulique de freinage (fuite, air, maître-cylindre)", "Brake hydraulic fault", "عطل هيدروليك الفرامل"),
      T("Pédale molle ou qui s'enfonce, voyant de niveau : danger immédiat."),
      [("sym:brake_warning", "SF"), ("ans:q_brake_pedal=yes", "C"), ("ans:q_brake_pedal=no", "MA")],
      ["t_brake_fluid"], "r_brakes", freq="OCCASIONAL", safety="DO_NOT_DRIVE", note=T("Ne pas rouler : faire remorquer le véhicule."), kind="HYDRAULIC")
    f("f_brake_disc", "chassis.brakes", T("Disques voilés / garnitures usées", "Warped discs / worn pads", "أقراص ملتوية"),
      T("Vibrations au freinage, bruit, efficacité réduite."),
      [("sym:vibrations", "WF"), ("ans:q_vib_when=braking", "C"), ("sym:brake_warning", "WF"), ("ans:q_noise_type=squeal", "WF")],
      ["t_brake_fluid"], "r_brakes", freq="COMMON", safety="CAUTION", parts=["brake_pads"])
    f("f_wheel_balance", "chassis.suspension", T("Équilibrage / pneumatiques / jantes", "Wheel balance / tyres / rims", "توازن العجلات"),
      T("Vibrations à une plage de vitesse : équilibrage, pneu déformé, jante voilée."),
      [("sym:vibrations", "MF"), ("ans:q_vib_when=speed", "SF"), ("ans:q_vib_when=idle", "SA")],
      ["t_suspension"], None, freq="COMMON")
    f("f_engine_mounts", "engine.compression", T("Supports moteur usés", "Worn engine mounts", "قواعد محرك بالية"),
      T("Vibrations au ralenti ou à l'accélération, chocs au passage des vitesses."),
      [("sym:vibrations", "MF"), ("ans:q_vib_when=idle", "MF"), ("ans:q_vib_when=accel", "MF"), ("ans:q_vib_when=speed", "WA")],
      ["t_suspension"], None, freq="OCCASIONAL")
    f("f_suspension_wear", "chassis.suspension", T("Usure de trains roulants (rotules, silentblocs, amortisseurs)", "Suspension wear", "تآكل التعليق"),
      T("Bruits sur bosses, flou de direction, usure des pneus."),
      [("sym:noise_suspension", "SF"), ("ans:q_noise_type=rumble", "MF"), ("sym:vibrations", "WF")],
      ["t_suspension"], None, freq="COMMON", safety="CAUTION")
    f("f_wheel_bearing", "transmission.driveline", T("Roulement de roue usé", "Worn wheel bearing", "رولمان عجلة بالٍ"),
      T("Grondement qui augmente avec la vitesse, variable en virage."),
      [("sym:abnormal_noise", "WF"), ("ans:q_noise_type=rumble", "SF"), ("sym:abs_light", "WF")],
      ["t_suspension"], None, freq="COMMON", safety="CAUTION")
    f("f_power_steering", "chassis.steering", T("Défaut d'assistance de direction", "Power steering fault", "عطل التوجيه المعزز"),
      T("Direction dure : niveau/fuite/pompe (hydraulique) ou défaut moteur/capteur/alimentation (électrique)."),
      [("sym:heavy_steering", "SF"), ("ans:q_noise_type=squeal", "WF"), ("dtc:C*", "WF")],
      ["t_power_steering"], None, freq="OCCASIONAL", safety="CAUTION")
    f("f_srs", "chassis.srs", T("Défaut du système airbag (contacteur tournant, connecteurs, modules)", "Airbag system fault", "عطل نظام الوسائد الهوائية"),
      T("Voyant airbag : contacteur tournant sous le volant, connecteurs de sièges, prétensionneurs, calculateur. Outil compatible SRS nécessaire."),
      [("sym:airbag_light", "SF"), ("dtc:B*", "WF"), ("dtc:U0151", "MF")],
      ["t_srs_scan"], "r_srs", freq="COMMON", safety="AIRBAG",
      note=T("Intervention réservée à un technicien formé : batterie débranchée, délai d'attente constructeur, jamais de mesure au multimètre sur un module d'airbag."), kind="ELECTRICAL")


def live_rules(p: Pack):
    r = p.rule
    r("coolant_overheat", T("Température moteur excessive", "Excessive coolant temperature", "حرارة محرك مفرطة"), [("ECT", "gt", 110)], "RUNNING")
    r("coolant_cold_running", T("Moteur qui ne monte pas en température (>15 min de fonctionnement)", "Engine not reaching temperature", "المحرك لا يصل لحرارة التشغيل"),
      [("ECT", "lt", 70), ("RUNTIME", "gt", 900)], "RUNNING")
    r("ect_implausible", T("Température moteur implausible (-40 °C : circuit ouvert probable)", "Implausible coolant temperature", "حرارة غير منطقية"), [("ECT", "lt", -35)])
    r("trim_lean_b1", T("Mélange pauvre banc 1 (corrections > +15 %)", "Lean mixture bank 1 (trims > +15%)", "خليط فقير البنك 1"), [("TRIM1", "gt", 15)], "RUNNING_WARM", fuels=P)
    r("trim_rich_b1", T("Mélange riche banc 1 (corrections < −15 %)", "Rich mixture bank 1 (trims < −15%)", "خليط غني البنك 1"), [("TRIM1", "lt", -15)], "RUNNING_WARM", fuels=P)
    r("trim_lean_b2", T("Mélange pauvre banc 2 (corrections > +15 %)", "Lean mixture bank 2", "خليط فقير البنك 2"), [("TRIM2", "gt", 15)], "RUNNING_WARM", fuels=P)
    r("trim_rich_b2", T("Mélange riche banc 2 (corrections < −15 %)", "Rich mixture bank 2", "خليط غني البنك 2"), [("TRIM2", "lt", -15)], "RUNNING_WARM", fuels=P)
    r("map_high_idle", T("Dépression collecteur faible au ralenti (MAP > 45 kPa)", "Weak manifold vacuum at idle (MAP > 45 kPa)", "تفريغ ضعيف في المشعب"),
      [("MAP", "gt", 45)], "IDLE_WARM", fuels=P)
    r("map_baro_mismatch_off", T("MAP différente de la pression atmosphérique moteur arrêté", "MAP differs from barometric with engine off", "MAP لا يساوي الضغط الجوي"),
      [("BOOST_REL", "outside", -5, 5)], "OFF")
    r("charge_low_running", T("Tension calculateur basse moteur tournant (< 12,8 V)", "Low module voltage with engine running (< 12.8 V)", "جهد منخفض والمحرك يعمل"),
      [("CTRL_V", "lt", 12.8)], "RUNNING")
    r("charge_high_running", T("Tension calculateur élevée moteur tournant (> 15,0 V)", "High module voltage with engine running (> 15.0 V)", "جهد مرتفع والمحرك يعمل"),
      [("CTRL_V", "gt", 15.0)], "RUNNING")
    r("voltage_low_off", T("Tension batterie basse moteur arrêté (< 12,2 V)", "Low battery voltage engine off (< 12.2 V)", "جهد بطارية منخفض"), [("CTRL_V", "lt", 12.2)], "OFF")
    r("boost_under", T("Suralimentation réelle inférieure à la consigne (> 20 kPa)", "Actual boost below commanded (> 20 kPa)", "ضغط شحن أقل من المطلوب"),
      [("BOOST_DEV", "lt", -20)], "RUNNING")
    r("boost_over", T("Suralimentation réelle supérieure à la consigne (> 20 kPa)", "Actual boost above commanded (> 20 kPa)", "ضغط شحن أعلى من المطلوب"),
      [("BOOST_DEV", "gt", 20)], "RUNNING")
    r("rail_low_crank", T("Pression rail faible au démarreur (< 150 bar)", "Low rail pressure while cranking (< 150 bar)", "ضغط سكة منخفض عند التشغيل"),
      [("FRP_MPA", "lt", 15)], "CRANKING", fuels=D)
    r("rail_not_zero_off", T("Pression rail > 50 bar moteur arrêté (mesurer après quelques minutes d'arrêt)", "Rail pressure > 50 bar with engine off (measure after a few minutes)", "ضغط السكة ليس صفراً"),
      [("FRP_MPA", "gt", 5)], "OFF", fuels=D)
    r("egr_error", T("La vanne EGR ne suit pas la consigne (erreur > 20 %)", "EGR not following command (error > 20%)", "EGR لا يتبع الأمر"),
      [("EGR_CMD", "gt", 10), ("EGR_ERR", "outside", -20, 20)], "RUNNING_WARM")
