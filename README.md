# Auto Expert Diagnostic AI

Application Android de diagnostic automobile professionnel, **100 % hors ligne** : diagnostic guidé par symptômes avec classement probabiliste des causes, scanner OBD2 ELM327 (Bluetooth classique, BLE, Wi-Fi), assistant de mesures électriques, base technique, historique par véhicule, rapport PDF, IA locale facultative. Interface en français, anglais et arabe (RTL).

> Priorités : fiabilité, précision, sécurité, fonctionnement hors ligne. L'application n'affiche jamais une estimation comme une certitude et signale toujours les données génériques, simulées ou non disponibles.

## Télécharger l'APK

Page **Releases** du dépôt → « Auto Expert Diagnostic AI – dernière version » : `app-arm64-v8a-release.apk` (la plupart des téléphones) ou `app-universal-release.apk`. Elle est mise à jour automatiquement après chaque build de `main` qui passe tous les tests.

## Modules

| Module | Type | Rôle |
|---|---|---|
| `dtc-decoder` | Kotlin JVM | Décodage des codes défaut SAE J2012 (P/C/B/U), statut, VIN (WMI, année, chiffre de contrôle) |
| `obd2-communication` | Kotlin JVM | Client ELM327, détection de protocole, parsing CAN/ISO-TP/K-Line/J1850, services OBD 01–0A, PID J1979, simulateur, statistiques de session |
| `diagnostic-engine` | Kotlin JVM | Moteur de règles probabiliste, sélection de questions et de tests par gain d'information, analyse des données en direct, alertes de sécurité |
| `electrical-diagnostics` | Kotlin JVM | 9 procédures guidées multimètre (12/24 V) |
| `data-import-export` | Kotlin JVM | Validation des paquets de connaissances, format de sauvegarde |
| `vehicle-database` | Android | Base SQLite (Room) : toutes les tables du cahier des charges |
| `diagnostic-reports` | Android | Fiche de diagnostic et export PDF (FR/EN/AR) |
| `offline-ai` | Android | Modèles locaux remplaçables : LLM MediaPipe, OCR ML Kit, classificateur TFLite |
| `app` | Android | Interface Jetpack Compose (MVVM léger, coroutines), navigation, Bluetooth/Wi-Fi |

La base de connaissances est générée par `tools/knowledge/*.py` dans `app/src/main/assets/knowledge/base_pack.json`.

## Documentation

- [Manuel utilisateur (FR)](docs/MANUEL_UTILISATEUR.md)
- [Documentation technique](docs/DOCUMENTATION_TECHNIQUE.md)
- [Format des paquets de connaissances](docs/FORMAT_PACKS.md)
- [Instructions de compilation](docs/BUILD.md)
- [Rapport de tests](docs/RAPPORT_DE_TESTS.md)

## Limites importantes

- Un ELM327 n'accède qu'à l'OBD2 **générique** (moteur/émissions). ABS, airbag, boîte automatique, habitacle, codage, programmation et calibration ne sont **pas** accessibles et ne sont pas implémentés.
- Les valeurs de référence sont génériques sauf mention contraire ; la donnée constructeur prime toujours.
- Aucune fonction de suppression/désactivation d'un système antipollution n'est proposée.
