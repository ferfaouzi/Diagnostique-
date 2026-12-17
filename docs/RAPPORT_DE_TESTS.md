# Rapport de tests – atelier virtuel (17/12/2026)

Tous les tests s'exécutent automatiquement dans GitHub Actions à chaque commit (workflow `Build & test`). Résultat du commit `7bd35f8` : **tous les tests réussis** (74 tests unitaires, 15 tests sur émulateur). Les tests existants n'ont pas été modifiés et passent toujours (aucune régression).

## 1. Tests unitaires (JVM / Robolectric) – 74 tests, 0 échec

| Module | Tests | Ce qui est vérifié |
|---|---|---|
| dtc-decoder | 7 | Analyse P/C/B/U, conversion octets ↔ code (J2012), générique/constructeur, sous-systèmes, extraction de codes dans un texte OCR, VIN (WMI, chiffre de contrôle, années possibles) |
| obd2-communication | 12 | Initialisation ELM327 et détection de protocole, trames CAN 11/29 bits et ISO-TP multi-trames, K-Line/J1850, erreurs (NO DATA, UNABLE TO CONNECT…), PID J1979, codes 03/07/0A, effacement 04, freeze frame, moniteurs, VIN, statistiques de session |
| diagnostic-engine | 14 | Classement des causes, part résiduelle, exclusion/confirmation par test, applicabilité véhicule, diagnostic provisoire, choix de la question et du test par gain d'information, règles de données en direct (uniquement si toutes les valeurs sont reçues), alertes de sécurité / haute tension |
| electrical-diagnostics | 5 | Parcours des 9 procédures, interprétation des mesures, adaptation 24 V, retour arrière |
| data-import-export | 5 | Validation des paquets (doublons, références, clés), sauvegarde/restauration |
| vehicle-database | 3 | Base Room : installation de la base intégrée, import/suppression de paquets, véhicules et sessions |
| diagnostic-reports | 3 | Toutes les sections de la fiche en FR/EN/AR, sens RTL, mention « Diagnostic provisoire » |
| offline-ai | 1 | Contraintes du prompt du modèle local |
| wiring-library | 13 | Couleurs DIN (bicolores, alias), correspondance véhicule exacte (attribut inconnu = pas de correspondance), suivi de fil à travers connecteur intermédiaire et épissure, refus d'une donnée « confirmée » sans source ni véhicule, refus d'une couleur sur un connecteur générique, refus des mesures de résistance sur calculateur / airbag, recherche, paquet générique livré valide et sans aucune couleur ni donnée véhicule, projection vers les 18 tables, saisies manuelles toujours « non vérifié », une illustration pour chaque composant |
| vehicle-database (câblage) | 2 | Base Room séparée `wiring.db` : 18 tables remplies, pas de doublon au redémarrage, paquets invalides ou réservés refusés, fiche manuelle enregistrée « non vérifié » |
| vehicle-simulator | 10 | Solveur de circuit (loi d'Ohm, diviseur, parallèle), chaque circuit sain conforme (≥ 9,6 V au démarrage, 14 V en charge, 5 V de référence…), effet mesurable de chaque panne, refus des ohms sur circuit alimenté, « OL » sur circuit ouvert, signaux d'oscilloscope déterministes et fréquences cohérentes, correction et score des ordres de réparation |

## 2. Tests instrumentés sur émulateur Android 14 (API 34, x86_64) – 15 tests, 0 échec

| Test | Vérifie |
|---|---|
| `knowledgeBaseLoads` | Démarrage de l'app, chargement de la base intégrée dans SQLite (≥ 60 pannes, ≥ 250 codes) |
| `everyHomeTileOpens` | Les 13 tuiles de l'accueil ouvrent leur écran et le retour fonctionne |
| `guidedDiagnosisRanksCauses` | Diagnostic rapide : symptôme → causes probables, question suivante, part non répertoriée, réponse prise en compte, enregistrement dans l'historique |
| `obdSimulatorReadsCodes` | Connexion au simulateur ELM327 via le vrai client OBD2, protocole détecté, lecture P0171/P0302, données en direct (régime moteur) |
| `dtcLookupAndElectricalProcedure` | Recherche P0301 avec causes possibles ; ouverture d'une procédure électrique |
| `PdfReportWriterTest` | Génération d'un PDF multi-pages réel (FR et arabe) |
| `wiringLibraryLoadsInItsOwnDatabase` | Chargement de la bibliothèque câblage dans sa base séparée (18 tables), aucune donnée livrée présentée comme constructeur, base de diagnostic intacte |
| `everySubmenuOpens` | Les 12 rubriques de « Schémas & câblage » s'ouvrent |
| `mafSheetShowsTypicalConnectorsAndNoManufacturerClaim` | Fiche débitmètre : plusieurs connecteurs types (3, 4, 5 fils, fréquence), illustration affichée avec la mention « ce n'est pas une photo », sélection d'une broche sur la vue de face, assistant de mesure (pointes rouge et noire) |
| `diagramViewerAndMultimeterRefusals` | Ouverture de la visionneuse de schéma (bouton « Suivre le fil »), avertissement « schéma de principe générique », mode résistance avec précaution « contact coupé » |
| `dtcLookupLinksToWiringSheet` | Recherche P0101 → « Composants à contrôler » → fiche débitmètre |
| `schematicProbesGiveSimulatedReading` | Atelier virtuel : bandeau « simulation », toucher du schéma pour poser les pointes, affichage du multimètre identique au calcul du simulateur, mesure de résistance refusée sur circuit alimenté |
| `workOrderIsGraded` | Ordre de réparation : plainte affichée, mesure notée, diagnostic donné, correction « Diagnostic exact » |
| `oscilloscopeShowsWaveformAndQuiz` | Oscilloscope virtuel : tracé, fréquence, exercice « signal mystère » corrigé |
| `searchForAVehicleWithoutImportedDataSaysSo` | Recherche « Golf 4 1.9 TDI 90 CV » sans documentation importée → « Schéma constructeur non disponible pour cette version » |

Un défaut a été trouvé et corrigé grâce à ces tests : la visionneuse de schémas plantait à l'ouverture (texte mesuré avec une largeur négative sur les grands schémas).

## 3. Non testé – limites connues

- **Aucun essai sur un adaptateur ELM327 réel ni sur un véhicule.** Les liaisons Bluetooth classique, BLE et Wi-Fi sont implémentées mais n'ont été vérifiées qu'avec le simulateur ; les clones ELM327 peuvent se comporter différemment.
- Protocoles ISO 9141-2, KWP2000 et J1850 : vérifiés sur des trames de test, pas sur véhicule.
- Modèle de langage local et classificateur d'images : code d'intégration compilé, non testé avec un modèle réel (aucun modèle fourni).
- OCR (ML Kit) : non testé sur photos réelles dans la CI.
- Téléphones physiques et tablettes : non testés (émulateur uniquement).
- Module câblage : aucune donnée constructeur livrée (choix validé : fiches génériques + documentation importée). Import de PDF/SVG/PNG/JPG, saisie manuelle et identification photo : compilés et intégrés, non exercés automatiquement dans la CI (ils passent par le sélecteur de fichiers ou l'appareil photo). Le toucher d'un fil dans la visionneuse et « Suivre le fil » sont vérifiés par les tests unitaires de suivi, pas par un toucher simulé sur l'émulateur.
- Atelier virtuel : les valeurs sont celles d'un modèle simplifié (ordres de grandeur pédagogiques), pas d'un véhicule précis ; elles ne remplacent aucune mesure réelle.
- Contenu de la base : complet en français, ~60 % traduit en anglais et ~30 % en arabe (repli automatique sur le français).
