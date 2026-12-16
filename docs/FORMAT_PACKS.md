# Format des paquets de connaissances (JSON)

Un paquet ajoute ou remplace des éléments de la base (les identifiants d'un paquet importé remplacent ceux des paquets précédents). Import : **Paramètres → Paquets de connaissances → Importer**. Chaque paquet est validé (`PackValidator`) avant installation : identifiants en double, références vers des tests/réparations/pièces inexistants, clés d'indices mal formées, valeurs min > max… Les erreurs bloquent l'import, les avertissements sont affichés.

Le `packId` `base-generic` est réservé à la base intégrée.

## Structure

```json
{
  "packId": "atelier-k9k",
  "version": 1,
  "title": {"fr": "Spécificités K9K", "en": "K9K specifics", "ar": ""},
  "author": "Atelier X",
  "sections": [], "symptoms": [], "questions": [], "faults": [], "tests": [],
  "referenceValues": [], "repairs": [], "parts": [], "dtcs": [], "liveRules": []
}
```

Tous les textes sont des objets `{"fr": "...", "en": "...", "ar": "..."}` ; `fr` est obligatoire, les autres langues retombent sur le français si vides.

## Applicabilité

```json
"applicability": {"fuels": ["DIESEL"], "aspirations": ["TURBO"], "injections": ["COMMON_RAIL"], "makes": ["Renault"], "engineCodes": ["K9K"]}
```
Ensembles vides = tous. Un champ inconnu du véhicule n'exclut jamais un élément.
Valeurs : `fuels` PETROL, DIESEL, HYBRID, ELECTRIC, LPG ; `aspirations` NATURAL, TURBO ; `injections` INDIRECT, DIRECT, COMMON_RAIL, UNIT_INJECTOR, DISTRIBUTOR_PUMP, CARBURETOR.

## Panne (`faults`)

```json
{
  "id": "f_k9k_injector_seal", "system": "diesel.injectors",
  "name": {"fr": "Joint d'injecteur K9K fuyard"}, "description": {"fr": "..."},
  "applicability": {"engineCodes": ["K9K"]},
  "frequency": "COMMON", "kind": "MECHANICAL", "scope": "ENGINE_SPECIFIC",
  "safety": "NONE",
  "evidence": [
    {"evidence": "sym:smoke_black", "strength": "WEAK_FOR"},
    {"evidence": "dtc:P020?", "strength": "MODERATE_FOR"},
    {"evidence": "test:t_injector_leakoff=FAIL", "strength": "CONFIRMS"},
    {"evidence": "test:t_injector_leakoff=PASS", "strength": "EXCLUDES"}
  ],
  "tests": ["t_injector_leakoff"], "repair": "r_injector_replace", "parts": ["p_injector"]
}
```

- `frequency` (probabilité a priori) : COMMON (3), OCCASIONAL (1,5), RARE (0,5).
- `strength` (rapport de vraisemblance) : EXCLUDES 0,02 · STRONG_AGAINST 0,2 · MODERATE_AGAINST 0,45 · WEAK_AGAINST 0,75 · WEAK_FOR 1,5 · MODERATE_FOR 2,5 · STRONG_FOR 5 · CONFIRMS 15.
- `scope` : GENERIC, ENGINE_SPECIFIC, MANUFACTURER (affiché « à vérifier »).
- `safety` : NONE, CAUTION, DO_NOT_DRIVE, HIGH_VOLTAGE, AIRBAG (+ `safetyNote`).

### Clés d'indices
| Préfixe | Exemple | Signification |
|---|---|---|
| `sym:` | `sym:no_start` | symptôme déclaré |
| `ans:` | `ans:q_cranks=slow` | réponse à une question |
| `dtc:` | `dtc:P030?`, `dtc:P00*` | code lu/saisi (`?` = 1 caractère, `*` = suffixe) |
| `obd:` | `obd:lean_trim` | constat d'une règle de données en direct |
| `test:` | `test:t_fuel_pressure=FAIL` | résultat d'un test |
| `meas:` | `meas:battery_discharged` | constat de l'assistant électrique |

Une panne n'apparaît que si au moins un indice favorable autre qu'une réponse est présent.

## Question

```json
{"id": "q_smoke_color", "text": {"fr": "Couleur de la fumée ?"}, "priority": 2,
 "askIf": ["sym:smoke"], "answers": [{"id": "black", "text": {"fr": "Noire"}, "implies": ["sym:smoke_black"]}]}
```

## Test

```json
{"id": "t_injector_leakoff", "system": "diesel.injectors", "name": {"fr": "Test de retour injecteurs"},
 "tools": [{"fr": "Kit éprouvettes"}], "steps": [{"fr": "..."}],
 "expected": {"fr": "Retours homogènes"}, "passConclusion": {"fr": "..."}, "failConclusion": {"fr": "..."},
 "referenceValues": ["ref_leakoff"], "cost": 2, "safety": "CAUTION", "safetyNote": {"fr": "Haute pression"}}
```

## Valeur de référence

```json
{"id": "ref_leakoff", "name": {"fr": "Retour injecteur"}, "min": 0, "max": 20, "unit": "ml/min",
 "conditions": {"fr": "Ralenti, moteur chaud"}, "scope": "ENGINE_SPECIFIC", "source": {"fr": "Doc constructeur réf. ..."}}
```
Indiquez toujours la **source** ; ne jamais saisir de valeur constructeur non vérifiée.

## Code défaut

```json
{"code": "P1234", "description": {"fr": "..."}, "system": "fuel", "scope": "MANUFACTURER", "makes": ["Renault"], "safety": "NONE"}
```

## Règle de données en direct

```json
{"id": "lean_trim", "finding": {"fr": "Correction de richesse très positive"},
 "conditions": [{"param": "TRIM1", "op": "gt", "value": 20}], "state": "RUNNING_WARM"}
```
`op` : gt, lt, between, outside (`value`, `value2`). `state` : ANY, CRANKING, RUNNING, RUNNING_WARM, IDLE_WARM, OFF. Paramètres : clés des PID (RPM, ECT, STFT1, LTFT1, MAF, MAP, FRP…) et dérivés TRIM1/TRIM2 (STFT+LTFT), BOOST_REL, BOOST_DEV, FRP_MPA. Une règle n'est évaluée que si toutes ses valeurs ont été reçues.

## Réparation, pièce, section

```json
{"id": "r_injector_replace", "name": {"fr": "..."}, "steps": [{"fr": "..."}], "verification": [{"fr": "..."}], "safety": [{"fr": "..."}], "parts": ["p_injector"], "difficulty": 3}
{"id": "p_injector", "name": {"fr": "Injecteur"}, "system": "diesel.injectors"}
{"id": "diesel.injectors", "name": {"fr": "Injecteurs diesel"}, "groups": ["diesel"]}
```
