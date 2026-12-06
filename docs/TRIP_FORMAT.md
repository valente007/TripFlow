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

L’import refuse une référence hors de ce dossier ou sans fichier correspondant. Le décodage se fait à l’affichage. Une image illisible ou devenue indisponible déclenche le visuel de remplacement. Les anciens packs sans ces champs restent utilisables. Le numéro de schéma reste 1.
