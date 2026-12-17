# Manuel utilisateur – Auto Expert Diagnostic AI

## 1. Installation

1. Téléchargez l'APK depuis la page *Releases* du dépôt GitHub : `app-arm64-v8a-release.apk` (la plupart des téléphones) ou `app-universal-release.apk` (tous les téléphones).
2. Sur le téléphone : autorisez l'installation depuis la source utilisée (Paramètres Android → Applications → Accès spécial → Installer des applis inconnues).
3. Ouvrez l'APK. Android 8.0 minimum. Aucune connexion Internet n'est nécessaire ensuite.

Au premier lancement, la base technique intégrée est chargée dans la base locale (quelques secondes).

## 2. Écran d'accueil

| Tuile | Fonction |
|---|---|
| Diagnostic rapide | Symptômes → causes probables, sans fiche véhicule obligatoire |
| Nouveau véhicule | Création de fiche, décodage VIN |
| Scanner OBD2 | Connexion ELM327, codes, données en direct, freeze frame, moniteurs |
| Diagnostic manuel | Diagnostic complet guidé par questions |
| Recherche DTC | Signification d'un code, causes possibles |
| Moteur essence / diesel | Systèmes, pannes et tests par système ; lancement d'un diagnostic dédié |
| Électricité automobile | Procédures de mesure guidées au multimètre |
| Boîte de vitesses | Transmission, embrayage, châssis, ABS/ESP, airbag (informations et diagnostic par symptômes) |
| Historique | Diagnostics, réparations et enregistrements par véhicule |
| Base technique | Recherche dans toutes les pannes et tous les tests |
| Paramètres | Langue, thème, simulateur, sauvegarde, modèles IA, paquets |
| Diagnostic visuel | Lecture de codes sur photo, catalogue des voyants |

Le bandeau du haut indique le véhicule actif (touchez-le pour en changer) et l'état de la connexion OBD2.

## 3. Fiche véhicule

Saisissez le VIN puis **Décoder le VIN** : l'application indique le constructeur (code WMI), la région, l'année possible et la validité du chiffre de contrôle. Le VIN ne donne pas le moteur exact : complétez énergie, suralimentation, type d'injection, code moteur, cylindrée, puissance et kilométrage. Plus la fiche est précise, plus les causes proposées sont adaptées (une donnée inconnue n'exclut jamais une cause).

Le cadre **Fonctions accessibles** rappelle ce qu'un ELM327 permet réellement.

## 4. Diagnostic guidé

1. Choisissez le véhicule (ou « Aucun » + énergie), puis un ou plusieurs symptômes. Le premier coché est le symptôme principal.
2. Ajoutez éventuellement des codes défaut connus.
3. **Lancer le diagnostic**.

L'écran de diagnostic affiche :
- **Alertes de sécurité** (ne pas rouler, haute tension, airbag…) en rouge.
- **« Diagnostic provisoire – mesures supplémentaires nécessaires »** tant que les éléments objectifs (codes, mesures, tests) sont insuffisants.
- **Question suivante** : la question qui départage le mieux les causes restantes. « Je ne sais pas / passer » est toujours possible. Les réponses données sont modifiables.
- **Test le plus discriminant** : le contrôle qui apporte le plus d'information.
- **Causes probables** (10 au maximum) : probabilité estimée, niveau de confiance, éléments pour et contre, tests de confirmation avec résultat attendu. Notez chaque test **Conforme / Non conforme** : le classement est recalculé immédiatement et la conclusion du test s'affiche.
- **Cause non répertoriée dans la base** : part d'incertitude toujours réservée.

Les probabilités sont des **estimations** issues de règles génériques ; une cause n'est « confirmée » que par un test. Ne remplacez pas de pièce avant confirmation.

Boutons du bas : **Enregistrer** (historique), **Rapport PDF** (choix de l'emplacement du fichier), **Ajouter des données OBD2**, **Ajouter des mesures électriques**.

## 5. Scanner OBD2 (ELM327)

**Connexion**
- *Bluetooth classique* : appairez l'adaptateur dans Android (code 1234 ou 0000), autorisez le Bluetooth dans l'application, **Lister les appareils appairés**, touchez l'adaptateur.
- *BLE* : **Rechercher (12 s)** puis touchez l'adaptateur.
- *Wi-Fi* : connectez le téléphone au réseau de l'adaptateur (souvent 192.168.0.10:35000), saisissez l'adresse, **Se connecter**.
- *Simulateur* (à activer dans Paramètres) : adaptateur virtuel pour la formation ; ses données sont **fictives** et signalées partout.

Contact mis (ou moteur tournant). Le protocole (CAN 11/29 bits 500/250 kbit/s, ISO 9141-2, KWP2000, J1850) est détecté automatiquement et affiché.

**Onglets**
- *Codes* : codes mémorisés, en attente et permanents par calculateur. **Envoyer les codes au diagnostic** les ajoute au diagnostic en cours. **Effacer les codes…** demande deux confirmations : l'effacement supprime aussi le freeze frame et remet les moniteurs à « non prêt ». Les codes permanents ne s'effacent pas par l'outil.
- *En direct* : choisissez les paramètres (seuls ceux pris en charge par le véhicule sont proposés), **Démarrer**. Touchez une valeur pour afficher sa courbe. **● Enregistrer** crée une session sauvegardée. **Analyser ces valeurs dans le diagnostic** applique les règles d'analyse (corrections de richesse, suralimentation, pression rail, température…).
- *Freeze frame*, *Moniteurs* (MIL, état de préparation), *Infos* (VIN, identifiants de calibration, PID pris en charge).
- *Sessions* : cochez deux enregistrements pour les **comparer** (avant/après réparation).
- *Journal* : échanges bruts avec l'adaptateur (utile en cas de problème).

**Limites** : OBD2 générique uniquement. ABS, airbag, boîte automatique, habitacle, codage, programmation et calibration ne sont pas accessibles. Les clones ELM327 bon marché peuvent être instables ; consultez le Journal en cas d'échec.

## 6. Électricité automobile

Choisissez la tension du réseau (12 ou 24 V : les seuils s'adaptent). Procédures : batterie, charge, démarrage, consommation parasite, alimentation capteur (5 V), fusibles et relais, masses (chute de tension), continuité, actionneur. Chaque étape indique quoi mesurer, où, et les plages d'interprétation ; saisissez la valeur, la conclusion s'affiche. En fin de procédure, **Ajouter les constats au diagnostic**.

Règles : ne jamais ponter un circuit, alimenter directement un calculateur, mesurer sur un airbag ou sur un circuit haute tension.

## 7. Recherche DTC et diagnostic visuel

Saisissez un code (P0301) ou un mot-clé. Pour un code : système, type (générique ou constructeur), sous-système, description, causes possibles. Les codes constructeur non décrits ne sont **pas inventés**.

*Diagnostic visuel* : photographiez un écran ou un ticket ; les codes au format P/C/B/U0000 sont détectés hors ligne. Vérifiez chaque code (confusions 0/O, 1/I, 8/B possibles). La reconnaissance de voyants nécessite un modèle importé ; sinon utilisez le catalogue des voyants.

## 8. Historique

Par véhicule : diagnostics (ouvrir, supprimer, cocher deux diagnostics pour **Comparer avant / après** : codes disparus, symptômes résolus, évolution des causes et des valeurs), réparations (**+ Ajouter** : travaux, kilométrage, pièces, résultat, diagnostics avant/après), enregistrements OBD2.

## 9. Paramètres

- Langue (Système, Français, English, العربية – l'arabe passe l'interface de droite à gauche). L'interface est entièrement traduite ; le contenu de la base est complet en français et partiellement traduit en anglais et en arabe (le français s'affiche à défaut).
- Thème clair/sombre.
- Simulateur OBD2.
- Paquets de connaissances (import JSON validé).
- Modèles IA locaux facultatifs : modèle de langage MediaPipe (`.task`/`.litertlm`) pour une explication rédigée des résultats, classificateur d'images `.tflite`. Copiez le fichier sur le téléphone puis **Importer**. Le diagnostic n'en dépend pas.
- Sauvegarde : **Exporter** écrit un fichier JSON (véhicules, diagnostics, enregistrements, réparations, paquets importés) ; **Restaurer** ajoute son contenu aux données existantes.

## 10. Sécurité

- Véhicules hybrides et électriques : toute intervention sur le circuit haute tension (câbles orange) est réservée au personnel habilité.
- Airbag : aucune mesure sur les connecteurs ; débrancher la batterie et respecter le délai constructeur.
- Aucune désactivation ou suppression d'un système antipollution (FAP, EGR, catalyseur…) n'est proposée.
- Une réparation doit toujours être validée par un contrôle.

## 11. Schémas & câblage

Tuile **SCHÉMAS & CÂBLAGE** de l'écran d'accueil.

- **Ce qui est livré** : des fiches **génériques** (principe, emplacement type, diagnostic, rôle des broches, méthodes de mesure) et des schémas de principe. Elles portent le badge « Générique ». Elles ne remplacent pas le schéma du constructeur : aucune couleur de fil, section ou numéro de broche réel n'est livré.
- **Véhicule** : la fiche du véhicule actif est utilisée ; complétez la version et le type de calculateur pour une correspondance exacte. Sans données importées pour ce véhicule, l'application affiche « Schéma constructeur non disponible pour cette version ».
- **12 rubriques** : Schémas moteur, Capteurs, Injecteurs, Débitmètre, Turbo et EGR, Boîte de vitesses, Calculateur ECU, Fusibles et relais, ABS et ESP, Électricité habitacle, Connecteurs et PIN, Mesures électriques.
- **Fiche composant** : vue de face du connecteur (touchez une broche), tableau PIN / Fonction / Couleur / Mesure attendue (« Selon véhicule » si non documenté), codes défaut liés, références, documents classés, bouton « Mesurer cette broche ».
- **Visionneuse** : pincer pour zoomer, glisser pour déplacer, toucher un fil pour voir couleur, section, extrémités et tension attendue, **Suivre le fil** pour surligner tout le parcours (connecteurs intermédiaires, épissures) jusqu'au composant, au calculateur, au fusible, au relais ou à la masse. Les circuits peuvent être masqués. Les couleurs de fil ne changent pas avec le thème.
- **Assistant multimètre** : 7 modes (tension, résistance, continuité, chute de tension, recherche de masse, contrôle d'alimentation, signal capteur). Il indique où placer la pointe rouge et la pointe noire, le calibre, la valeur attendue (documentée ou générique, toujours signalé), l'interprétation et les défauts à rechercher. Il refuse la mesure de résistance sur un calculateur, un airbag, un composant haute tension ou un circuit alimenté.
- **Recherche** : marque, modèle, année, code moteur, cylindrée, puissance, boîte, composant, référence, code défaut, connecteur, broche (« pin 3 », « T5/3 »).
- **Documents et import** : importez vos PDF, SVG, PNG, JPG (classés par véhicule et composant, avec source et droits d'usage) ou un paquet JSON (voir FORMAT_CABLAGE.md). Les documents restent privés sur l'appareil et sont marqués « non vérifié ».
- **Saisie manuelle** : recopiez un connecteur de votre documentation (broches, rôles, couleurs DIN, sections, valeurs). La fiche est rattachée au véhicule et marquée « non vérifié ».
- **Identification par photo** : lecture hors ligne de la référence sur l'étiquette, recherchée dans votre bibliothèque. L'application n'identifie pas une pièce à son apparence et n'invente aucune référence.
- **Illustrations** : chaque fiche composant, boîte de vitesses, procédure électrique et pièce de panne affiche un dessin de pièce type. Ce sont des illustrations génériques, jamais des photos de la pièce de votre véhicule. Vos propres photos s'ajoutent par « Documents et import ».
- **Liens entre modules** : la recherche d'un code défaut propose les composants à contrôler (fiche câblage, brochage type, mesures) ; les pièces d'une panne ouvrent leur fiche câblage.

## 12. Atelier virtuel (simulation pédagogique)

Tuile **ATELIER VIRTUEL** sur l'accueil. Tout ce qui s'affiche ici est **calculé sur un véhicule virtuel** : ce ne sont jamais des mesures réelles, et un bandeau le rappelle sur chaque écran.

- **Ordre de réparation** : l'application choisit un circuit et une panne cachée (ou aucune panne) et affiche la plainte du client. Mettez le contact, démarrez, posez les pointes du multimètre, notez vos mesures, puis donnez votre diagnostic. L'application corrige, explique comment trouver la panne et la réparation, et donne un score (moins de mesures inutiles = meilleur score).
- **Circuits en mode libre** : démarrage, charge, capteur de pression 3 fils, injecteur, éclairage. Choisissez vous-même une panne pour voir son effet.
- **Schéma cliquable** : touchez un point pour y poser la pointe rouge, puis la pointe noire. En mode pince ampèremétrique, touchez un élément. Les fils parcourus par le courant sont en orange.
- **Multimètre virtuel** : tension continue, résistance, continuité (bip), pince ampèremétrique. La mesure de résistance est **refusée tant que le circuit est alimenté** : débranchez la batterie d'abord, comme sur un vrai véhicule.
- **Oscilloscope virtuel** : vilebrequin inductif, arbre à cames Hall, injecteur, sonde lambda, primaire d'allumage, ondulation d'alternateur, bus CAN ; état normal ou en panne ; régime et base de temps réglables ; Vmin, Vmax, crête à crête et fréquence. L'exercice « signal mystère » tire un signal au hasard à interpréter.

Les formes d'onde et valeurs sont des ordres de grandeur typiques, **pas des valeurs constructeur**.
