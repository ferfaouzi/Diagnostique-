# Documentation technique

## 1. Architecture

```
app (Compose UI, navigation, Bluetooth/Wi-Fi, DataStore)
 ├─ vehicle-database (Room/SQLite) ──┐
 ├─ diagnostic-reports (PDF)         │
 ├─ offline-ai (MediaPipe, ML Kit)   │
 ├─ diagnostic-engine ◄──────────────┘   (Kotlin pur)
 ├─ obd2-communication ◄─ dtc-decoder    (Kotlin pur)
 ├─ electrical-diagnostics               (Kotlin pur)
 └─ data-import-export                   (Kotlin pur)
```

Les 5 modules Kotlin purs n'ont aucune dépendance Android : ils sont testables sur JVM et réutilisables. L'application suit un MVVM léger : `AppContainer` (injection manuelle) expose des contrôleurs à `StateFlow` (`DiagnosisController`, `ObdManager`, `SettingsStore`, `KnowledgeRepository`) observés par les écrans Compose. Toutes les opérations longues tournent en coroutines (`Dispatchers.Default`/`IO`).

Aucune requête réseau n'est émise. La permission `INTERNET` sert uniquement au socket TCP vers l'adaptateur Wi-Fi local (lié explicitement au réseau Wi-Fi). `allowBackup=false` : les données du véhicule ne partent pas dans la sauvegarde cloud Android.

## 2. Moteur de diagnostic (`diagnostic-engine`)

### Modèle
`KnowledgePack` → `KnowledgeBase` (fusion indexée de plusieurs paquets). Éléments : sections, symptômes, questions, pannes (`Fault`), tests, valeurs de référence, réparations, pièces, DTC, règles de données en direct. Chaque élément porte une `Applicability` et un `DataScope` (générique / spécifique moteur / constructeur).

### Raisonnement
Bayésien naïf par rapports de vraisemblance :

- Observations : `sym:`, `ans:q=a` (+ symptômes impliqués par les réponses), `dtc:` (motifs `?`/`*`), `obd:` (constats des règles), `test:id=PASS|FAIL`, `meas:` (assistant électrique).
- Score d'une panne = a priori (`Frequency` : 3 / 1,5 / 0,5) × Π LR des indices présents (`Strength` : 0,02 … 15).
- Une panne n'est candidate que si au moins un indice favorable non issu d'une réponse est présent (ancrage), et si elle est applicable au véhicule.
- Normalisation sur les 10 meilleures + un poids résiduel 1,0 = « cause non répertoriée » : la somme n'atteint jamais 100 % pour une cause non confirmée.
- `EXCLUDES` retire la panne (affichée dans « causes écartées ») ; `CONFIRMS` sur un test marque la cause confirmée.
- Confiance par cause : élevée si confirmée ou ≥ 3 indices dont un objectif et p ≥ 0,4 ; moyenne si ≥ 2 indices et p ≥ 0,15 ; sinon faible.
- **Provisoire** tant qu'aucune cause n'est confirmée et que : meilleure p < 0,5, ou aucune observation objective, ou moins de 3 observations.

### Choix de la question et du test
Pour chaque question applicable non répondue (et dont les conditions `askIf` sont remplies), on calcule le gain d'information attendu : entropie actuelle − entropie moyenne après chaque réponse, avec des vraisemblances par réponse normalisées par cause. Score × (1 + 0,05 × priorité). Même principe pour les tests recommandés des causes actives.

### Données en direct
`LiveDataAnalyzer` ajoute des grandeurs dérivées (TRIM1/2 = STFT+LTFT, BOOST_REL, BOOST_DEV, FRP_MPA), déduit l'état moteur (lancement, ralenti chaud, roulage…) et n'évalue une règle que si **toutes** ses grandeurs ont été reçues et que l'état moteur requis est atteint.

### Sécurité
Alertes issues des symptômes, pannes candidates et DTC (`SafetyLevel`), plus alerte haute tension systématique pour les véhicules hybrides/électriques.

## 3. Communication OBD2 (`obd2-communication`)

- `ObdTransport` : abstraction (Bluetooth SPP, BLE notify/write, TCP, simulateur).
- `Elm327Client` : initialisation `ATZ, ATE0, ATL0, ATS1, ATH1, ATAT1, ATSP0`, sonde `0100`, lecture du protocole `ATDPN`, version (réponse à `ATZ`), description `AT@1`, tension `ATRV`. Gestion des réponses `NO DATA`, `UNABLE TO CONNECT`, `BUS INIT…ERROR`, `CAN ERROR`, `?`, `STOPPED`, délais.
- `ResponseParser` : trames CAN 11/29 bits avec en-têtes, réassemblage ISO-TP (First/Consecutive Frame), protocoles K-Line/J1850 (en-tête 3 octets + checksum), réponses sans en-tête.
- `ObdService` : services 01 (PID + bitmaps de prise en charge), 02 (freeze frame), 03/07/0A (codes mémorisés/en attente/permanents), 04 (effacement – appelé uniquement après double confirmation dans l'UI), 09 (VIN, CALID, nom ECU), moniteurs (PID 01 01).
- `PidRegistry` : décodage SAE J1979 de ~45 canaux.
- `SimulatedElm327` : émule un ELM327 au niveau des commandes AT/OBD (utilisé par les tests et le mode formation).

## 4. Base de données (`vehicle-database`)

Room, SQLite local. Tables : `Vehicles, Manufacturers, Models, Engines, EngineCodes, DTC_Codes, DTC_Causes, Symptoms, Diagnostic_Tests, Repair_Procedures, Sensor_Reference_Values, Electrical_Faults, Mechanical_Faults, Diagnostic_Sessions, Vehicle_History, Parts, Knowledge_Rules, Knowledge_Packs, Obd_Sessions, Obd_Samples`.

`Knowledge_Packs` contient le JSON source de chaque paquet ; les autres tables de connaissances en sont un index requêtable (recherche DTC, comptages), régénéré à chaque installation. La base intégrée est mise à jour automatiquement si l'APK embarque une version supérieure. Clés étrangères : suppression d'un véhicule → historique de réparations supprimé, diagnostics et enregistrements conservés sans véhicule. Le schéma est exporté à la compilation dans `vehicle-database/schemas/`.

## 5. Rapports (`diagnostic-reports`)

`ReportBuilder` produit un document structuré (véhicule, symptômes, codes, données OBD2, causes avec probabilités et confiance, tests réalisés, réparation recommandée, précautions, conclusion, explication IA éventuelle) en FR/EN/AR. `PdfReportWriter` le rend en A4 avec `PdfDocument` + `StaticLayout` (retour à la ligne, arabe de droite à gauche, pagination, pied de page).

## 6. IA hors ligne (`offline-ai`)

- `LocalModels` : import par l'utilisateur dans le stockage privé (`.task`, `.bin`, `.litertlm` pour le LLM ; `.tflite` pour la vision). Remplaçables à tout moment.
- `LlmExplainer` : MediaPipe LLM Inference ; le prompt (`PromptBuilder`) ne contient que les résultats du moteur de règles et impose de ne rien ajouter, de garder les probabilités comme estimations et de rappeler la vérification. L'explication est facultative et signalée comme texte généré.
- `VisionAnalyzer` : OCR ML Kit embarqué (latin) → `DtcCode.findAll` ; classificateur MediaPipe Image Classifier avec un modèle fourni par l'utilisateur.
- Le diagnostic fonctionne entièrement sans modèle.

## 7. Base de connaissances

Générée par `tools/knowledge/build_packs.py` (contrôles d'intégrité : références, doublons, clés d'indices, cohérence des valeurs). Contenu de la version 1 : 57 sections, 38 symptômes, 30 questions, 64 pannes, 57 tests, 22 valeurs de référence génériques avec source et conditions, 23 réparations, 31 pièces, 292 codes génériques SAE J2012, 17 règles de données en direct. Textes : 100 % FR, ~60 % EN, ~30 % AR (repli sur le français).

## 8. Internationalisation

Interface : textes FR/EN/AR inline (`tr(fr, en, ar)`), langue choisie dans les Paramètres ou celle du système ; l'arabe active la mise en page RTL.

## 9. Sauvegarde

Format JSON `auto-expert-backup` v1 (`data-import-export`), écrit via le sélecteur de fichiers Android. La restauration ajoute les données avec de nouveaux identifiants (pas d'écrasement).

## 10. Module Schémas & câblage (`wiring-library`)

- **Module Kotlin pur** `wiring-library` (testable sur JVM) : modèle (`WiringModel.kt`), couleurs DIN IEC 60757 avec ARGB fixes (`WireColors`), bibliothèque fusionnée et suivi de fil (`WiringLibrary.trace` : parcours en largeur à travers les connecteurs intermédiaires et les épissures, arrêt sur composant, calculateur, masse, fusible, relais), recherche (`WiringSearch`), validation (`WiringPackCodec.validate`), assistant multimètre (`MeasurementAssistant`, refus des mesures ohmiques dangereuses), tables de référence (`WiringReference`), projection vers les tables (`WiringProjection`), données utilisateur toujours « non vérifié » (`WiringUserData`).
- **Persistance** : base Room séparée `wiring.db` (`vehicle-database/.../db/wiring`), 18 tables de projection + `WiringPacks` (JSON source de vérité). La base de diagnostic `auto_expert.db` n'est ni modifiée ni migrée. Ordre de fusion : générique, paquets importés, données utilisateur.
- **Correspondance véhicule** : `VehicleScope.matchesExactly` – un attribut inconnu ne correspond pas à un champ restreint.
- **Interface** : `app/.../ui/wiring` – hub et 12 rubriques, fiches composant/connecteur/boîte, visionneuse Canvas (zoom, déplacement, sélection par distance au segment, surbrillance du parcours, filtres de circuits, légende), assistant multimètre, recherche, import (SAF `OpenDocument`, copie dans le stockage privé), lecteur PDF (`PdfRenderer`), images (`BitmapFactory`), SVG (WebView locale, JavaScript désactivé, aucun accès fichier/réseau), saisie manuelle, identification photo (OCR ML Kit local + `findReferencesInText`).
- **Paquet générique** : `tools/wiring/build_generic.py` → `app/src/main/assets/wiring/generic_wiring.json` (assertions : tout est GENERIC, aucune couleur, aucune broche numérotée réelle).

## 11. Atelier virtuel (`vehicle-simulator`)

- **Module Kotlin pur** `vehicle-simulator` (testable sur JVM, aucune dépendance Android).
- `Circuit.kt` : netlist (résistances, sources avec résistance interne), résolution par analyse nodale (élimination de Gauss, fuite de 1 nS vers la masse pour les nœuds flottants), mesure de résistance par injection de 1 mA sur le circuit sans sources.
- `Scenarios.kt` : 5 circuits pédagogiques (démarrage, charge, capteur MAP 3 fils, injecteur, éclairage) et 19 pannes (résistance de contact, coupure, court-circuit, masse résistante…), commandes (contact, batterie, connecteur, interrupteur, entrée capteur) et constats côté véhicule.
- `Instruments.kt` : `VirtualMultimeter` (V, Ω, continuité, pince ; refus des ohms sur circuit alimenté, « OL » au-delà de 40 MΩ) et `VirtualScope` (7 signaux types, 11 pannes, génération déterministe, mesure de fréquence).
- `Exercise.kt` : `WorkOrder` (panne tirée au hasard, journal des mesures, correction et score).
- UI : `app/.../ui/sim/SimScreens.kt` (accueil, établi de circuit) et `ScopeScreen.kt`. L'ordre en cours est conservé dans `AppContainer.workOrder` (mémoire uniquement). Rien n'est écrit dans les bases de diagnostic.
