from kb import *

def structure(p: Pack):
    # ---------------- Sections of the technical library ----------------
    sec = [
        # petrol
        ("petrol.injection", T("Injection essence", "Petrol injection", "حقن البنزين"), ["petrol"]),
        ("petrol.ignition", T("Bobines d'allumage", "Ignition coils", "ملفات الإشعال"), ["petrol"]),
        ("petrol.spark_plugs", T("Bougies d'allumage", "Spark plugs", "شمعات الإشعال"), ["petrol"]),
        ("petrol.fuel_pump", T("Pompe à carburant", "Fuel pump", "مضخة الوقود"), ["petrol"]),
        ("petrol.fuel_pressure", T("Pression carburant", "Fuel pressure", "ضغط الوقود"), ["petrol"]),
        ("petrol.injectors", T("Injecteurs essence", "Petrol injectors", "حاقنات البنزين"), ["petrol"]),
        ("petrol.lambda", T("Sonde lambda", "Oxygen sensor", "حساس الأكسجين"), ["petrol"]),
        ("petrol.throttle", T("Papillon motorisé", "Electronic throttle", "الخانق الإلكتروني"), ["petrol"]),
        ("petrol.turbo", T("Turbo essence", "Petrol turbo", "تيربو البنزين"), ["petrol"]),
        ("petrol.evap", T("Canister / EVAP", "Evaporative system", "نظام EVAP"), ["petrol"]),
        ("petrol.catalyst", T("Catalyseur", "Catalytic converter", "المحفز"), ["petrol"]),
        # diesel
        ("diesel.common_rail", T("Injection Common Rail", "Common rail injection", "حقن السكة المشتركة"), ["diesel"]),
        ("diesel.hp_pump", T("Pompe haute pression", "High pressure pump", "مضخة الضغط العالي"), ["diesel"]),
        ("diesel.injectors", T("Injecteurs diesel", "Diesel injectors", "حاقنات الديزل"), ["diesel"]),
        ("diesel.pressure_regulator", T("Régulateur de pression / débit", "Pressure / volume regulator", "منظم الضغط"), ["diesel"]),
        ("diesel.rail_sensor", T("Capteur de pression rail", "Rail pressure sensor", "حساس ضغط السكة"), ["diesel"]),
        ("diesel.injector_return", T("Retour injecteurs", "Injector leak-off", "راجع الحاقنات"), ["diesel"]),
        ("diesel.egr", T("Vanne EGR", "EGR valve", "صمام EGR"), ["diesel", "petrol"]),
        ("diesel.dpf", T("FAP / DPF", "Diesel particulate filter", "فلتر الجسيمات"), ["diesel"]),
        ("diesel.dpf_sensor", T("Capteur de pression différentielle", "Differential pressure sensor", "حساس الضغط التفاضلي"), ["diesel"]),
        ("diesel.turbo", T("Turbocompresseur", "Turbocharger", "الشاحن التوربيني"), ["diesel"]),
        ("diesel.vgt", T("Géométrie variable", "Variable geometry turbo", "التيربو متغير الهندسة"), ["diesel"]),
        ("diesel.glow_plugs", T("Bougies de préchauffage", "Glow plugs", "شمعات التسخين"), ["diesel"]),
        ("diesel.glow_relay", T("Relais / boîtier de préchauffage", "Glow plug relay / module", "مرحل التسخين"), ["diesel"]),
        ("diesel.intake", T("Circuit d'admission", "Intake circuit", "دائرة السحب"), ["diesel"]),
        ("diesel.fuel_supply", T("Prise d'air et alimentation gasoil", "Air ingress and fuel supply", "تسرب الهواء وتغذية الديزل"), ["diesel"]),
        # shared engine
        ("air.intake", T("Admission d'air / prises d'air", "Air intake / leaks", "سحب الهواء / التسربات"), ["petrol", "diesel"]),
        ("air.maf", T("Débitmètre d'air", "Mass air flow sensor", "حساس تدفق الهواء"), ["petrol", "diesel"]),
        ("air.map", T("Capteur MAP / suralimentation", "MAP / boost sensor", "حساس ضغط المشعب"), ["petrol", "diesel"]),
        ("engine.ckp", T("Capteur PMH (vilebrequin)", "Crankshaft position sensor", "حساس عمود المرفق"), ["petrol", "diesel"]),
        ("engine.cmp", T("Capteur AAC (arbre à cames)", "Camshaft position sensor", "حساس عمود الكامات"), ["petrol", "diesel"]),
        ("engine.timing", T("Distribution", "Timing belt / chain", "التوزيع"), ["petrol", "diesel"]),
        ("engine.compression", T("Compression / mécanique moteur", "Compression / engine mechanics", "الانضغاط / ميكانيك المحرك"), ["petrol", "diesel"]),
        ("engine.cooling", T("Circuit de refroidissement", "Cooling system", "دائرة التبريد"), ["petrol", "diesel"]),
        ("engine.lubrication", T("Lubrification", "Lubrication", "التزييت"), ["petrol", "diesel"]),
        ("engine.ecu", T("Calculateur moteur", "Engine control unit", "حاسوب المحرك"), ["petrol", "diesel", "electrical"]),
        # electrical
        ("electrical.battery", T("Batterie", "Battery", "البطارية"), ["electrical"]),
        ("electrical.charging", T("Alternateur / charge", "Alternator / charging", "المولد / الشحن"), ["electrical"]),
        ("electrical.starting", T("Démarreur", "Starter", "المارش"), ["electrical"]),
        ("electrical.fuses_relays", T("Fusibles et relais", "Fuses and relays", "المصهرات والمرحلات"), ["electrical"]),
        ("electrical.grounds", T("Masses", "Grounds", "التأريض"), ["electrical"]),
        ("electrical.sensor_supply", T("Alimentations capteurs 5V/12V", "Sensor supplies 5V/12V", "تغذية الحساسات"), ["electrical"]),
        ("electrical.wiring", T("Faisceaux, continuité, courts-circuits", "Wiring, continuity, shorts", "الأسلاك والدارات القصيرة"), ["electrical"]),
        ("electrical.actuators", T("Actionneurs", "Actuators", "المشغلات"), ["electrical"]),
        ("electrical.network", T("Réseau CAN / multiplexage", "CAN network", "شبكة CAN"), ["electrical"]),
        ("electrical.immobilizer", T("Antidémarrage", "Immobilizer", "مانع التشغيل"), ["electrical"]),
        # transmission & chassis
        ("transmission.clutch", T("Embrayage", "Clutch", "القابض"), ["transmission"]),
        ("transmission.manual", T("Boîte manuelle", "Manual gearbox", "علبة السرعات اليدوية"), ["transmission"]),
        ("transmission.automatic", T("Boîte automatique", "Automatic gearbox", "علبة السرعات الأوتوماتيكية"), ["transmission"]),
        ("transmission.driveline", T("Transmission et différentiel", "Driveline and differential", "نقل الحركة والفرق"), ["transmission"]),
        ("chassis.abs_esp", T("ABS / ESP", "ABS / ESP", "ABS / ESP"), ["transmission", "chassis"]),
        ("chassis.wheel_sensors", T("Capteurs de roues", "Wheel speed sensors", "حساسات العجلات"), ["transmission", "chassis"]),
        ("chassis.brakes", T("Freinage", "Brakes", "الفرامل"), ["transmission", "chassis"]),
        ("chassis.steering", T("Direction assistée", "Power steering", "التوجيه المعزز"), ["transmission", "chassis"]),
        ("chassis.suspension", T("Suspension", "Suspension", "التعليق"), ["transmission", "chassis"]),
        ("chassis.srs", T("Airbag / SRS", "Airbag / SRS", "الوسائد الهوائية"), ["transmission", "chassis"]),
        ("hybrid.hv", T("Hybride / électrique (haute tension)", "Hybrid / EV (high voltage)", "هجين / كهربائي (جهد عالٍ)"), ["electrical"]),
    ]
    for id, name, groups in sec:
        p.section(id, name, groups)

    # ---------------- Symptoms ----------------
    DND = "DO_NOT_DRIVE"
    sy = [
        ("no_start", T("Le moteur ne démarre pas", "Engine does not start", "المحرك لا يشتغل"), "start"),
        ("start_then_stall", T("Le moteur démarre puis s'arrête", "Engine starts then dies", "المحرك يشتغل ثم يتوقف"), "start"),
        ("hard_cold_start", T("Difficulté au démarrage à froid", "Hard cold start", "صعوبة التشغيل على البارد"), "start"),
        ("hard_hot_start", T("Difficulté au démarrage à chaud", "Hard hot start", "صعوبة التشغيل على الساخن"), "start"),
        ("power_loss", T("Perte de puissance", "Loss of power", "فقدان القوة"), "performance"),
        ("turbo_no_boost", T("Turbo sans pression", "Turbo not boosting", "التيربو بدون ضغط"), "performance"),
        ("hesitation", T("Trou / à-coups à l'accélération", "Hesitation / jerking on acceleration", "تردد عند التسارع"), "performance"),
        ("limp_mode", T("Mode dégradé (régime limité)", "Limp mode (limited rpm)", "وضع الطوارئ"), "performance"),
        ("stalling", T("Le moteur cale", "Engine stalls", "المحرك ينطفئ"), "idle"),
        ("rough_idle", T("Ralenti instable", "Rough / unstable idle", "دوران غير مستقر"), "idle"),
        ("misfire_felt", T("Ratés / moteur qui tousse", "Misfire felt", "تقطيع في المحرك"), "performance"),
        ("black_smoke", T("Fumée noire", "Black smoke", "دخان أسود"), "smoke"),
        ("white_smoke", T("Fumée blanche", "White smoke", "دخان أبيض"), "smoke"),
        ("blue_smoke", T("Fumée bleue", "Blue smoke", "دخان أزرق"), "smoke"),
        ("high_consumption", T("Consommation excessive", "Excessive fuel consumption", "استهلاك وقود مفرط"), "consumption"),
        ("oil_consumption", T("Consommation d'huile", "Oil consumption", "استهلاك الزيت"), "consumption", False),
        ("overheating", T("Surchauffe moteur", "Engine overheating", "ارتفاع حرارة المحرك"), "cooling", True, DND,
         T("Surchauffe : arrêter le moteur dès que possible. Ne jamais ouvrir le bouchon du vase d'expansion à chaud (risque de brûlure grave).",
           "Overheating: stop the engine as soon as possible. Never open the coolant cap when hot (severe burn risk).",
           "ارتفاع الحرارة: أوقف المحرك في أقرب وقت. لا تفتح غطاء خزان التبريد والمحرك ساخن.")),
        ("coolant_loss", T("Perte de liquide de refroidissement", "Coolant loss", "نقص سائل التبريد"), "cooling", False),
        ("abnormal_noise", T("Bruit anormal", "Abnormal noise", "صوت غير طبيعي"), "noise"),
        ("knocking", T("Cliquetis / claquement métallique", "Knocking / metallic tapping", "طرق معدني"), "noise", False),
        ("turbo_whistle", T("Sifflement anormal (turbo / admission)", "Abnormal whistle (turbo / intake)", "صفير غير طبيعي"), "noise", False),
        ("vibrations", T("Vibrations", "Vibrations", "اهتزازات"), "noise"),
        ("mil_on", T("Voyant moteur allumé", "Check engine light on", "ضوء المحرك مضاء"), "warning"),
        ("mil_flashing", T("Voyant moteur clignotant", "Check engine light flashing", "ضوء المحرك يومض"), "warning", False, "CAUTION",
         T("Voyant moteur clignotant : ratés importants, risque de destruction du catalyseur. Réduire la charge et faire contrôler rapidement.",
           "Flashing MIL: severe misfire, catalyst damage risk. Reduce load and have it checked promptly.",
           "ضوء المحرك يومض: تقطيع شديد وخطر تلف المحفز.")),
        ("oil_pressure_light", T("Voyant pression d'huile allumé", "Oil pressure warning light", "ضوء ضغط الزيت"), "warning", True, DND,
         T("Voyant de pression d'huile allumé moteur tournant : arrêter immédiatement le moteur. Risque de casse moteur.",
           "Oil pressure light on with engine running: stop the engine immediately. Risk of engine failure.",
           "ضوء ضغط الزيت مضاء: أوقف المحرك فوراً لتجنب تلفه.")),
        ("charging_light", T("Voyant batterie allumé moteur tournant", "Battery/charge light on while running", "ضوء البطارية مضاء أثناء الدوران"), "electrical"),
        ("battery_drain", T("La batterie se décharge", "Battery drains", "البطارية تفرغ"), "electrical"),
        ("glow_light_flashing", T("Voyant de préchauffage clignote en roulant", "Glow plug light flashing while driving", "ضوء التسخين يومض"), "warning", False, None, None, app(D)),
        ("dpf_light", T("Voyant FAP allumé", "DPF warning light on", "ضوء فلتر الجسيمات"), "warning", False, None, None, app(D)),
        ("fuel_smell", T("Odeur de carburant", "Fuel smell", "رائحة وقود"), "safety", False, DND,
         T("Odeur de carburant : risque d'incendie. Ne pas démarrer, rechercher une fuite, pas de flamme ni d'étincelle.",
           "Fuel smell: fire hazard. Do not start, look for a leak, no flames or sparks.",
           "رائحة الوقود: خطر حريق. لا تشغل المحرك وابحث عن التسرب.")),
        ("brake_warning", T("Voyant de freinage / pédale molle", "Brake warning / soft pedal", "ضوء الفرامل / دواسة رخوة"), "chassis", True, DND,
         T("Défaut de freinage : ne pas rouler. Contrôler le niveau et l'étanchéité du circuit avant tout déplacement.",
           "Brake fault: do not drive. Check fluid level and leaks before moving the vehicle.",
           "عطل في الفرامل: لا تقد السيارة.")),
        ("abs_light", T("Voyant ABS / ESP allumé", "ABS / ESP light on", "ضوء ABS / ESP"), "chassis", True, "CAUTION",
         T("ABS/ESP inactif : le freinage de base reste en principe disponible, mais l'antiblocage et la stabilité ne sont plus assurés. Prudence.",
           "ABS/ESP inactive: base braking normally remains, but anti-lock and stability control are lost. Drive carefully.",
           "ABS/ESP غير فعال: القيادة بحذر.")),
        ("airbag_light", T("Voyant airbag allumé", "Airbag light on", "ضوء الوسادة الهوائية"), "chassis", True, "AIRBAG",
         T("Voyant airbag : le système de retenue peut être inactif. Toute intervention suit la procédure de sécurité SRS (batterie débranchée, temps d'attente constructeur).",
           "Airbag light: restraint system may be inactive. Any work follows the SRS safety procedure (battery disconnected, manufacturer waiting time).",
           "ضوء الوسادة الهوائية: قد يكون النظام غير فعال.")),
        ("clutch_slip", T("Embrayage qui patine", "Clutch slipping", "انزلاق القابض"), "transmission"),
        ("hard_shifting", T("Passage des vitesses difficile", "Hard gear shifting", "صعوبة تبديل السرعات"), "transmission"),
        ("auto_gearbox_fault", T("Boîte automatique : à-coups / patinage / mode secours", "Automatic gearbox: harsh shifts / slipping / limp", "علبة أوتوماتيك: صدمات / انزلاق"), "transmission"),
        ("heavy_steering", T("Direction dure", "Heavy steering", "توجيه ثقيل"), "chassis", True, "CAUTION",
         T("Direction dure : l'assistance peut être perdue, effort important au volant. Prudence.",
           "Heavy steering: assistance may be lost, high steering effort. Drive carefully.", "توجيه ثقيل: احذر.")),
        ("noise_suspension", T("Bruit de suspension / train avant", "Suspension / front axle noise", "صوت في التعليق"), "chassis"),
    ]
    for row in sy:
        id, name, cat = row[0], row[1], row[2]
        primary = row[3] if len(row) > 3 else True
        safety = row[4] if len(row) > 4 else None
        note = row[5] if len(row) > 5 else None
        applic = row[6] if len(row) > 6 else None
        p.symptom(id, name, cat, primary, applic, safety, note)

    # ---------------- Adaptive questions ----------------
    YES = ("yes", T("Oui", "Yes", "نعم")); NO = ("no", T("Non", "No", "لا")); UNK = ("unknown", T("Je ne sais pas", "Don't know", "لا أعرف"))
    q = p.question
    q("q_cranks", T("Le démarreur entraîne-t-il le moteur ?", "Does the starter crank the engine?", "هل يدير المارش المحرك؟"),
      [("normal", T("Oui, à vitesse normale", "Yes, normal speed", "نعم، بسرعة عادية")),
       ("slow", T("Oui, mais lentement", "Yes, but slowly", "نعم، لكن ببطء")),
       ("click", T("Non, seulement un clic", "No, only a click", "لا، فقط نقرة")),
       ("nothing", T("Non, rien ne se passe", "No, nothing happens", "لا، لا شيء"))],
      askIf=["sym:no_start", "sym:hard_cold_start", "sym:hard_hot_start"], priority=10)
    q("q_rpm_crank", T("Le compte-tours bouge-t-il pendant l'action du démarreur ?", "Does the rev counter move while cranking?", "هل يتحرك عداد الدورات أثناء التشغيل؟"),
      [YES, NO, UNK], askIf=["sym:no_start", "sym:start_then_stall", "sym:stalling"], priority=6)
    q("q_pump_prime", T("Entend-on la pompe à carburant 2-3 s à la mise du contact ?", "Can you hear the fuel pump run for 2-3 s at key-on?", "هل تسمع مضخة الوقود عند فتح المفتاح؟"),
      [YES, NO, UNK], askIf=["sym:no_start", "sym:start_then_stall", "sym:hard_hot_start"], applicability=app(P), priority=5)
    q("q_immo", T("Le voyant antidémarrage clignote-t-il ou reste-t-il allumé ?", "Is the immobilizer light flashing or staying on?", "هل يومض ضوء مانع التشغيل؟"),
      [YES, NO, UNK], askIf=["sym:no_start", "sym:start_then_stall"], priority=4)
    q("q_temp", T("Le problème apparaît :", "The problem occurs:", "تظهر المشكلة:"),
      [("cold", T("Surtout à froid", "Mostly when cold", "خاصة على البارد")),
       ("hot", T("Surtout à chaud", "Mostly when hot", "خاصة على الساخن")),
       ("always", T("À froid comme à chaud", "Both cold and hot", "على البارد والساخن"))], priority=3)
    q("q_load", T("Quand le problème se manifeste-t-il ?", "When does the problem show?", "متى تظهر المشكلة؟"),
      [("accel", T("En accélération / en charge", "Under acceleration / load", "عند التسارع / الحمل")),
       ("permanent", T("En permanence", "All the time", "بشكل دائم")),
       ("idle", T("Surtout au ralenti", "Mostly at idle", "خاصة في الدوران البطيء"))],
      askIf=["sym:power_loss", "sym:hesitation", "sym:black_smoke", "sym:misfire_felt", "sym:vibrations", "sym:turbo_no_boost"], priority=3)
    q("q_smoke", T("Y a-t-il de la fumée à l'échappement ?", "Is there smoke from the exhaust?", "هل يوجد دخان من العادم؟"),
      [("none", T("Non", "No", "لا")), ("black", T("Noire", "Black", "أسود"), ["sym:black_smoke"]),
       ("white", T("Blanche", "White", "أبيض"), ["sym:white_smoke"]), ("blue", T("Bleue", "Blue", "أزرق"), ["sym:blue_smoke"])],
      askIf=["sym:power_loss", "sym:hard_cold_start", "sym:misfire_felt", "sym:high_consumption", "sym:turbo_no_boost", "sym:rough_idle"], priority=2)
    q("q_mil", T("Le voyant moteur est-il allumé ?", "Is the check engine light on?", "هل ضوء المحرك مضاء؟"),
      [("off", T("Non", "No", "لا")), ("on", T("Oui, fixe", "Yes, steady", "نعم، ثابت"), ["sym:mil_on"]),
       ("flashing", T("Oui, clignotant", "Yes, flashing", "نعم، يومض"), ["sym:mil_on", "sym:mil_flashing"])], priority=2)
    q("q_turbo", T("Le turbo semble-t-il fonctionner (poussée ressentie) ?", "Does the turbo seem to work (boost felt)?", "هل يبدو التيربو يعمل؟"),
      [("normal", T("Oui, normalement", "Yes, normally", "نعم")), ("no_boost", T("Non, pas de poussée", "No boost", "لا يوجد دفع"), ["sym:turbo_no_boost"]),
       ("intermittent", T("Par intermittence", "Intermittently", "بشكل متقطع")), UNK],
      askIf=["sym:power_loss", "sym:black_smoke", "sym:limp_mode", "sym:turbo_whistle"], applicability=app(asp=TURBO), priority=3)
    q("q_since", T("Depuis quand le problème existe-t-il ?", "Since when does the problem exist?", "منذ متى توجد المشكلة؟"),
      [("sudden", T("Apparu brusquement", "Appeared suddenly", "ظهر فجأة")),
       ("progressive", T("Apparu progressivement", "Appeared gradually", "ظهر تدريجياً")),
       ("after_work", T("Après une intervention / réparation", "After some work / repair", "بعد إصلاح")),
       ("after_refuel", T("Après un plein de carburant", "After refuelling", "بعد التزود بالوقود"))], priority=1)
    q("q_uphill", T("Le problème est-il plus marqué en montée ou chargé ?", "Is it worse uphill or loaded?", "هل المشكلة أسوأ في الصعود أو مع الحمولة؟"),
      [YES, NO], askIf=["sym:power_loss", "sym:overheating", "sym:clutch_slip"], priority=1)
    q("q_limp", T("Le régime est-il limité (mode dégradé, souvent vers 3000 tr/min) ?", "Is rpm limited (limp mode)?", "هل الدوران محدود (وضع الطوارئ)؟"),
      [("yes", T("Oui", "Yes", "نعم"), ["sym:limp_mode"]), NO], askIf=["sym:power_loss", "sym:turbo_no_boost"], priority=2)
    q("q_white_type", T("La fumée blanche :", "The white smoke:", "الدخان الأبيض:"),
      [("sweet", T("Odeur sucrée, persiste moteur chaud", "Sweet smell, persists when warm", "رائحة حلوة، يستمر والمحرك ساخن")),
       ("fuel", T("Odeur de gasoil/essence imbrûlé, surtout à froid", "Raw fuel smell, mostly cold", "رائحة وقود غير محترق")),
       ("vanishes", T("Disparaît après quelques minutes (condensation)", "Vanishes after a few minutes (condensation)", "يختفي بعد دقائق"))],
      askIf=["sym:white_smoke"], priority=8)
    q("q_coolant_level", T("Le niveau de liquide de refroidissement baisse-t-il ?", "Does the coolant level drop?", "هل ينخفض مستوى سائل التبريد؟"),
      [("yes", T("Oui", "Yes", "نعم"), ["sym:coolant_loss"]), NO, UNK],
      askIf=["sym:overheating", "sym:white_smoke"], priority=6)
    q("q_oil_level", T("Le niveau d'huile baisse-t-il entre deux vidanges ?", "Does the oil level drop between services?", "هل ينخفض مستوى الزيت؟"),
      [("yes", T("Oui", "Yes", "نعم"), ["sym:oil_consumption"]), NO, UNK], askIf=["sym:blue_smoke", "sym:turbo_whistle", "sym:power_loss"], priority=4)
    q("q_fan", T("Le motoventilateur se déclenche-t-il quand le moteur chauffe ?", "Does the cooling fan switch on when hot?", "هل تشتغل مروحة التبريد؟"),
      [YES, NO, UNK], askIf=["sym:overheating"], priority=7)
    q("q_heater", T("Le chauffage habitacle souffle-t-il froid moteur chaud ?", "Does the cabin heater blow cold when the engine is hot?", "هل التدفئة تنفخ هواء بارداً؟"),
      [YES, NO], askIf=["sym:overheating", "sym:coolant_loss"], priority=4)
    q("q_noise_type", T("Quel type de bruit ?", "Which kind of noise?", "ما نوع الصوت؟"),
      [("tick", T("Claquement rapide (tic-tic) qui suit le régime", "Fast ticking following rpm", "طقطقة سريعة")),
       ("knock", T("Cognement sourd moteur", "Deep engine knock", "طرق عميق")),
       ("whistle", T("Sifflement", "Whistle", "صفير"), ["sym:turbo_whistle"]),
       ("squeal", T("Couinement de courroie", "Belt squeal", "صرير الحزام")),
       ("rattle", T("Cliquetis à l'accélération", "Pinging under acceleration", "رنين عند التسارع"), ["sym:knocking"]),
       ("rumble", T("Grondement en roulant (vitesse)", "Rumble while driving (speed related)", "هدير أثناء السير"))],
      askIf=["sym:abnormal_noise"], priority=9)
    q("q_vib_when", T("Les vibrations apparaissent :", "Vibrations appear:", "تظهر الاهتزازات:"),
      [("idle", T("Au ralenti", "At idle", "في الدوران البطيء")), ("speed", T("À une certaine vitesse", "At a certain speed", "عند سرعة معينة")),
       ("braking", T("Au freinage", "When braking", "عند الفرملة")), ("accel", T("À l'accélération", "Under acceleration", "عند التسارع"))],
      askIf=["sym:vibrations"], priority=9)
    q("q_battery_age", T("La batterie a-t-elle plus de 5 ans ?", "Is the battery older than 5 years?", "هل عمر البطارية أكثر من 5 سنوات؟"),
      [YES, NO, UNK], askIf=["sym:battery_drain", "sym:no_start", "sym:hard_cold_start"], priority=3)
    q("q_drain_time", T("En combien de temps la batterie se vide-t-elle ?", "How fast does the battery go flat?", "خلال كم من الوقت تفرغ البطارية؟"),
      [("overnight", T("En une nuit", "Overnight", "في ليلة")), ("days", T("En plusieurs jours", "In several days", "في عدة أيام")),
       ("while_driving", T("Même en roulant", "Even while driving", "حتى أثناء القيادة"))], askIf=["sym:battery_drain"], priority=8)
    q("q_charging_light", T("Le voyant de charge s'allume-t-il moteur tournant ?", "Does the charge light come on with engine running?", "هل يضيء ضوء الشحن والمحرك يعمل؟"),
      [("yes", T("Oui", "Yes", "نعم"), ["sym:charging_light"]), NO], askIf=["sym:battery_drain", "sym:no_start"], priority=6)
    q("q_short_trips", T("Le véhicule fait-il surtout des trajets courts / urbains ?", "Mostly short / city trips?", "هل الرحلات قصيرة غالباً؟"),
      [YES, NO], askIf=["sym:dpf_light", "sym:power_loss", "sym:battery_drain", "sym:limp_mode"], priority=2)
    q("q_glow", T("Le voyant de préchauffage s'allume-t-il normalement au contact ?", "Does the glow plug light come on normally at key-on?", "هل يضيء ضوء التسخين عند فتح المفتاح؟"),
      [("normal", T("Oui, puis s'éteint", "Yes, then goes off", "نعم ثم ينطفئ")), ("no", T("Non", "No", "لا")),
       ("flashing", T("Il clignote", "It flashes", "يومض"), ["sym:glow_light_flashing"])],
      askIf=["sym:hard_cold_start", "sym:no_start", "sym:white_smoke"], applicability=app(D), priority=6)
    q("q_misfire_cyl", T("Les ratés concernent-ils un seul cylindre ?", "Is the misfire on a single cylinder?", "هل التقطيع في أسطوانة واحدة؟"),
      [("one", T("Un seul cylindre", "One cylinder", "أسطوانة واحدة")), ("several", T("Plusieurs / aléatoire", "Several / random", "عدة أسطوانات")), UNK],
      askIf=["sym:misfire_felt", "sym:mil_flashing", "dtc:P030?"], priority=7)
    q("q_misfire_moves", T("Après inversion de la bobine avec un cylindre voisin, le raté se déplace-t-il ?", "After swapping the coil with a neighbour cylinder, does the misfire move?", "بعد تبديل الملف، هل ينتقل التقطيع؟"),
      [("moves", T("Oui, le raté suit la bobine", "Yes, it follows the coil", "نعم يتبع الملف")),
       ("stays", T("Non, il reste sur le même cylindre", "No, it stays on the same cylinder", "لا يبقى في نفس الأسطوانة")), ("not_done", T("Pas encore fait", "Not done yet", "لم يتم بعد"))],
      askIf=["dtc:P030?", "ans:q_misfire_cyl=one"], applicability=app(P), priority=5)
    q("q_fuel_air", T("Des bulles d'air sont-elles visibles dans la durite transparente / le filtre à gasoil ?", "Are air bubbles visible in the fuel line / filter?", "هل توجد فقاعات هواء في خط الوقود؟"),
      [YES, NO, ("not_checked", T("Non vérifié", "Not checked", "لم يتم التحقق"))],
      askIf=["sym:no_start", "sym:start_then_stall", "sym:hard_cold_start", "sym:stalling"], applicability=app(D), priority=4)
    q("q_clutch_pedal", T("La pédale d'embrayage a-t-elle changé (point de patinage haut, pédale dure) ?", "Has the clutch pedal changed (high bite point, hard)?", "هل تغير إحساس دواسة القابض؟"),
      [YES, NO], askIf=["sym:clutch_slip", "sym:hard_shifting"], priority=6)
    q("q_shift_when", T("Le passage difficile se produit :", "Hard shifting happens:", "صعوبة التبديل تحدث:"),
      [("all_gears", T("Sur toutes les vitesses, moteur tournant", "All gears, engine running", "في كل السرعات")),
       ("one_gear", T("Sur une vitesse précise", "On one gear", "في سرعة واحدة")),
       ("engine_off_ok", T("Ça passe bien moteur arrêté", "Shifts fine with engine off", "يدخل جيداً والمحرك متوقف"))],
      askIf=["sym:hard_shifting"], priority=6)
    q("q_brake_pedal", T("La pédale de frein est-elle molle ou s'enfonce-t-elle ?", "Is the brake pedal soft or sinking?", "هل دواسة الفرامل رخوة؟"),
      [YES, NO], askIf=["sym:brake_warning", "sym:abs_light"], priority=9)
