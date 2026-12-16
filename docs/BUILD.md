# Compilation

## Option 1 – GitHub Actions (aucune installation)

Le workflow `.github/workflows/android.yml` s'exécute à chaque `push` :

1. Job `build` : `./gradlew --continue test assembleDebug assembleRelease` (tests unitaires de tous les modules + APK).
2. Job `emulator-tests` : démarre un émulateur Android 14 (API 34) et exécute les tests instrumentés (`connectedDebugAndroidTest`).
3. Artefacts : `auto-expert-diagnostic-apk`, `test-results`, `android-test-results`.
4. Un tag `vX.Y.Z` crée une Release GitHub avec l'APK.

## Option 2 – Android Studio

1. Android Studio Ladybug (2024.2) ou plus récent, JDK 17.
2. *File → Open* sur le dossier du dépôt ; laisser Gradle synchroniser (SDK 35 installé automatiquement).
3. *Run ▶* sur un téléphone en mode développeur (Android 8.0 / API 26 minimum).

## Option 3 – Ligne de commande

```bash
./gradlew test                    # tests unitaires
./gradlew assembleRelease         # APK : app/build/outputs/apk/release/app-release.apk
./gradlew connectedDebugAndroidTest   # tests sur appareil/émulateur branché
```

Les modules Kotlin purs peuvent être compilés sans SDK Android : `gradle -PjvmOnly=true test`.

## Signature

L'APK est signé avec `debug-shared.keystore` (mot de passe `android`) inclus dans le dépôt pour que chaque build puisse mettre à jour la précédente. **Pour une diffusion publique (Play Store), créez votre propre clé** et remplacez `signingConfigs` dans `app/build.gradle.kts`.

## Régénérer la base de connaissances

```bash
cd tools/knowledge && python3 build_packs.py   # vérifie l'intégrité et écrit base_pack.json
```
