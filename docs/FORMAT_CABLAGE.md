# Format des paquets de câblage (JSON)

Un paquet de câblage ajoute des schémas, connecteurs, brochages, références et documents au module
**Schémas & câblage**. Il est validé avant installation : s'il contient la moindre erreur, rien n'est installé.

Le modèle complet est défini dans `wiring-library/src/main/kotlin/com/autoexpert/wiring/WiringModel.kt`.

## Règles de fiabilité

Chaque élément porte une `provenance` :

| Champ | Rôle |
|---|---|
| `status` | `CONFIRMED` (vérifié sur un document constructeur pour le véhicule), `GENERIC` (connaissance générale, pas liée à un véhicule), `UNVERIFIED` (saisi ou importé sans vérification) |
| `sourceId` | identifiant d'une entrée de `sources` (titre, éditeur, référence, licence) |
| `verifiedOn` | date de vérification `AAAA-MM-JJ` |
| `reliability` | 0 (non évalué) à 5 (document constructeur vérifié sur le véhicule) |

Le validateur refuse :
- un élément `CONFIRMED` sans source, sans date ou sans véhicule précis (`scope` vide) ;
- une couleur de fil sur un connecteur générique (une couleur n'a de sens que pour un véhicule précis) ;
- une couleur qui n'est pas un code DIN IEC 60757 (BK, BN, RD, OG, YE, GN, BU, VT, GY, WH, PK, TQ, GD, SR, GNYE ; bicolore `RD/BK`, alias allemands acceptés : SW, RT, GE, BL, WS…) ;
- une broche absente du connecteur, un fil dont une extrémité n'existe pas, un schéma « confirmé » dont un fil ne l'est pas ;
- une image marquée « véhicule exact » sans véhicule ;
- les identifiants réservés `wiring-generic`, `wiring-user`, `wiring-reference`.

## Véhicule (`scope`)

```json
"scope": { "makes": ["Volkswagen"], "models": ["Golf IV"], "yearFrom": 1998, "yearTo": 2004,
           "engineCodes": ["ALH"], "fuels": ["DIESEL"], "displacementsCc": [1896], "powersKw": [66],
           "versions": [], "ecuTypes": [] }
```

Correspondance **exacte** : chaque champ renseigné doit être connu sur la fiche véhicule et correspondre.
Un attribut inconnu du véhicule ne correspond pas : un schéma n'est jamais attribué à un véhicule dont la
version n'a pas pu être établie. Sans correspondance, l'application affiche
« Schéma constructeur non disponible pour cette version ».

## Exemple minimal (valeurs fictives)

```json
{
  "packId": "atelier-exemple", "version": 1, "title": { "fr": "Exemple" },
  "sources": [ { "id": "doc1", "title": "Manuel atelier", "license": "abonnement atelier" } ],
  "connectors": [ {
    "id": "x_maf", "name": { "fr": "Connecteur débitmètre" }, "componentId": "maf",
    "code": "T5", "pinCount": 5,
    "scope": { "makes": ["MarqueX"], "models": ["ModèleY"], "engineCodes": ["ABC"] },
    "provenance": { "status": "CONFIRMED", "sourceId": "doc1", "verifiedOn": "2026-12-01", "reliability": 5 }
  } ],
  "pins": [ {
    "connectorId": "x_maf", "pin": "3", "role": "GROUND", "function": { "fr": "Masse" },
    "color": "BN", "sectionMm2": 0.5,
    "provenance": { "status": "CONFIRMED", "sourceId": "doc1", "verifiedOn": "2026-12-01", "reliability": 5 }
  } ]
}
```

Les composants (`components`) du paquet générique (`maf`, `map`, `ecu`, `tcu`…) peuvent être référencés
par `componentId`. Autres listes : `references`, `wires` (extrémités `PIN`, `SPLICE`, `GROUND`, `FUSE`, `RELAY`),
`fuses`, `relays`, `grounds`, `splices`, `diagrams` (nœuds positionnés + liste de fils + circuits),
`gearboxes`, `specifications`, `images`, `ecuConnections`.

## Base de données

Les paquets sont stockés dans une base séparée `wiring.db` (la base de diagnostic n'est pas modifiée).
Le JSON de chaque paquet est la source de vérité ; il est projeté dans 18 tables indexées :
WiringDiagrams, WireColors, WireSections, Connectors, ConnectorPins, PinFunctions, ElectricalSpecifications,
Components, ComponentReferences, Gearboxes, GearboxSensors, ECUConnections, Fuses, Relays, GroundPoints,
CircuitPaths, VehicleImages, TechnicalSources. Chaque ligne porte : source, référence véhicule, version,
années, date de vérification, niveau de fiabilité, statut.

## Contenu livré

Le paquet intégré `wiring-generic` (généré par `tools/wiring/build_generic.py`) ne contient **que** des
données génériques : 51 fiches composants, 30 connecteurs types (lettres A, B, C… et non numéros
constructeur, aucune couleur), 5 schémas de principe, 7 familles de boîtes (sans brochage), 9 valeurs
électriques génériques. Aucune donnée constructeur n'est livrée : les schémas exacts viennent de la
documentation importée par l'utilisateur.
