# Format .trip v1

`nearbyPoints` est une liste facultative de lieux consultables hors ligne. Chaque élément contient une `category` et un objet `location` avec `name`, `latitude` et `longitude` obligatoires, ainsi que `localName` et `address` facultatifs. Les archives existantes sans cette liste restent compatibles. Exemple minimal d’un élément `nearbyPoints` avec des données fictives.

```json
{"category":"Boulangeries","location":{"name":"Boulangerie de démonstration","latitude":49.701,"longitude":0.201}}
```

Archive ZIP UTF-8 contenant manifest.json et trip.json à la racine; assets facultatifs routes/, images/, documents/. manifest: {"schemaVersion":1,"tripId":"..."}. trip.json conforme à schemas/trip.schema.json. Identifiants uniques dans le voyage, dates ISO, heures locales HH:mm, fuseau IANA. Action destination implicite = lieu de l'activité; recherche locale peut utiliser position actuelle. primary true au maximum une fois par activité. Fichier GPX relatif à archive, coordonnées WGS84. Documents et images référencés par chemin relatif. Importer via SAF, refuser chemins absolus, .., doublons, liens symboliques, fichiers non autorisés, archives chiffrées, version inconnue; limiter 100 Mo décompressés, 1000 entrées, 20 Mo par fichier (limites initiales proposées). Vérifier taille réelle en streaming et références, unicité IDs, dates/heures et fuseau, pas seulement JSON Schema. URL externes HTTPS uniquement; téléphone et copie via types dédiés. Ne jamais exécuter le contenu d'un pack. Exemples synthétiques non utilisables comme guide réel. Évolution versionnée et migration explicite.

Les champs facultatifs `coverImage` à la racine de `trip.json` et `image` dans une activité référencent des fichiers présents sous `images/`. Les formats autorisés sont JPG, JPEG, PNG et WebP. Exemple de couverture et d’image d’activité avec leurs chemins respectifs.

```json
{"coverImage":"images/couverture.jpg"}
```

```json
{"image":"images/etape.webp"}
```

L’import refuse une référence hors de ce dossier ou sans fichier correspondant. Le décodage se fait à l’affichage. Une image illisible ou devenue indisponible déclenche le visuel de remplacement. Les anciens packs sans ces champs restent utilisables.

## Version 2

Le manifeste utilise `schemaVersion: 2`. Le champ `type` du voyage vaut `planning` ou `roadtrip`. Un roadtrip précise obligatoirement `roadMode` parmi `cycling`, `motorcycle`, `driving` et `walking`. Un planning n’a pas de locomotion globale.

La liste `days[].activities` accepte six types de tuiles.

| Champ `type` | Contenu |
| --- | --- |
| `activity` (par défaut) | Activité. `location` indique le lieu, `startTime` et `endTime` son créneau, `practicalInfo` les informations pratiques, et `actions` les liens ou documents. |
| `pause` | Pause, repas ou arrêt de repos, avec les mêmes champs qu’une activité. |
| `lodging` | Hôtel ou autre hébergement, avec les mêmes champs qu’une activité. |
| `route` | Trajet avec départ `departure`, destination `location` et heures de départ et d’arrivée. Une action `gpx_navigation` fournit éventuellement la trace. L’application peut ouvrir un itinéraire externe vers la destination. |
| `waypoint` | Point de passage du roadtrip avec coordonnées et `routeId` obligatoire. Les heures sont facultatives. `alertMeters` accepte un seuil de 1 à 5 000 m sur la trace. |
| `transfer` | Train, bus, bateau, avion ou taxi. `transferMode` vaut `train`, `bus`, `boat`, `plane` ou `taxi`. `departure`, `location`, `startTime` et `endTime` sont obligatoires. `serviceNumber` est facultatif. « Voir sur la carte » ouvre le lieu de départ. |

`routeId` désigne un trajet de la même journée. Une activité sans rattachement explicite est affichée dans le trajet qui contient son créneau si ce trajet est unique. Une activité ou un trajet accepte les liens existants dans `actions`.

Sans `alertMeters`, le rappel sur la trace utilise 100 m à pied, 200 m à vélo, 1 500 m à moto ou 2 000 m en voiture. Une valeur explicite du fichier est prioritaire.

Les archives v1 restent importables et s’affichent en mode Planning. Les packs de v2 nécessitent la version de TripFlow qui comprend les nouveaux champs.

Un trajet de version 2 accepte un champ facultatif `roadMode` valant `walking`, `cycling`, `motorcycle` ou `driving`. Ce mode prime sur le mode de l’action de navigation et sur le mode général du voyage.

Le booléen facultatif `gpsTracking` configure le suivi par trajet. Sans ce champ, le suivi est activé pour un `roadtrip` et désactivé pour un `planning`. Il peut être coupé dans Programme pour une journée. Seules les tuiles `route` acceptent ce champ. Les trajets configurés avec suivi contribuent au kilométrage lorsqu’une longueur de trace ou une distance déclarée est disponible.

Un trajet de version 2 peut aussi définir `distanceMeters`, une distance prévue en mètres sous forme d’entier positif, par exemple `"distanceMeters": 12500` pour 12,5 km. TripFlow utilise la longueur du GPX si la trace est disponible, puis cette distance déclarée. Un trajet terminé contribue au cumul de la journée. L’avancement GPS d’un trajet en cours peut s’y ajouter si le trajet a une trace.

## Message personnalisé à l’import

Le champ facultatif `welcomeMessage` se place à la racine de `trip.json` dans un pack v2. Il contient du texte brut, avec un maximum de 2 000 caractères. Utilise `\n` dans le JSON pour un saut de ligne. Lors de l’import, TripFlow affiche le message avec des confettis et le bouton **Accéder au voyage**. Le message reste dans le pack lors de l’export.

```json
{"welcomeMessage":"Joyeux Noël Papa et Maman !\nDe la part de Guillaume, Romain et Valentin."}
```
