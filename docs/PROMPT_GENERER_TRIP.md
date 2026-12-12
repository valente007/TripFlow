# Prompt pour générer un voyage TripFlow

Copie le bloc ci-dessous dans ton assistant IA. Tu peux aussi joindre le [schéma JSON](../schemas/trip.schema.json), le [format .trip](TRIP_FORMAT.md) et les GPX, photos ou documents à embarquer.

~~~~text
Produis un fichier .trip importable dans TripFlow Android.

Données du voyage
[Nom, pays, fuseau, dates, lieux, horaires, modes de locomotion et fichiers disponibles.]

Livrable
Crée un ZIP standard non chiffré portant l’extension .trip. Place manifest.json
et trip.json à la racine en UTF-8. Les ressources autorisées sont routes/ (GPX),
images/ (JPG, JPEG, PNG, WebP) et documents/ (PDF, TXT). Utilise des chemins
relatifs avec des barres obliques. Évite les liens symboliques, les doublons
et les fichiers annexes du système. Respecte 20 Mio par fichier, 100 Mio
décompressés au total et 1 000 entrées au maximum.

Le manifeste contient exactement {"schemaVersion":2,"tripId":"id-du-voyage"}.
Le champ id de trip.json doit avoir la même valeur. Les identifiants du voyage,
des journées et des tuiles doivent tous être uniques. Conserve l’ordre voulu
dans les tableaux days et activities.

Règles de contenu
- Utilise le mode planning pour un emploi du temps ou roadtrip pour des trajets
  et étapes. En roadtrip, roadMode au niveau du voyage est obligatoire.
  Les valeurs autorisées sont walking, cycling, motorcycle et driving. Un
  trajet peut définir son propre roadMode. En planning, omets le roadMode
  au niveau du voyage.
- Utilise des dates locales YYYY-MM-DD, des horaires HH:mm au format 24 h et
  un fuseau IANA réel, par exemple Europe/Paris. Toute tuile contient id,
  title et actions, même si ce tableau est vide. Types autorisés : activity,
  pause, lodging, route et waypoint.
- Un route exige departure, location, startTime et endTime, avec startTime
  strictement avant endTime. Les lieux comportent un name. Pour une distance
  prévue connue, distanceMeters est un entier positif en mètres. Pour une
  trace fournie, ajoute {"type":"gpx_navigation","label":"Ouvrir le GPX","file":"routes/etape.gpx"}.
  Sans trace, omets cette action. Des coordonnées aux deux extrémités permettent
  à TripFlow de dessiner une liaison pointillée.
- Un waypoint est réservé au mode roadtrip. Il exige location avec latitude
  et longitude et routeId pointant vers un trajet de la même journée.
  Les horaires sont facultatifs. alertMeters est facultatif, de 1 à 5000.
  Pour rattacher une activité, une pause ou un logement à un trajet, indique
  routeId. Sans lien explicite, TripFlow peut rattacher une activité dont
  le créneau se trouve entièrement dans un seul trajet.
- Ajoute address et les coordonnées WGS84 lorsqu’elles sont connues. Ajoute
  latitude et longitude ensemble. Chaque objet nearbyPoints contient category
  et location avec les deux coordonnées. nearbyServices liste les catégories.
- Utilise coverImage pour la couverture, image pour une photo de tuile.
  Pour un site ou une réservation, utilise une action website avec label et url
  HTTPS. Pour un document embarqué, utilise document avec label et file.
  Une action navigation accepte mode parmi walking, cycling, driving,
  transit, two-wheeler. Au maximum une action primary: true par tuile.
  Chaque entrée de information contient title, text et actions.
- Omet les coordonnées, horaires, distances et fichiers facultatifs inconnus.
  Ne fabrique pas un GPX, une réservation, une photo de lieu ou une URL.
  Si l’heure d’arrivée est connue, indique endTime sur le dernier trajet
  ou startTime sur le dernier lieu pour que TripFlow puisse proposer son rappel.

Exemple autonome

manifest.json
{"schemaVersion":2,"tripId":"escapade-demo"}

trip.json
{
  "id":"escapade-demo",
  "name":"Escapade de démonstration",
  "country":"FR",
  "timezone":"Europe/Paris",
  "type":"roadtrip",
  "roadMode":"walking",
  "demo":true,
  "nearbyServices":[],
  "transportModes":["walking"],
  "days":[{
    "id":"jour-1",
    "date":"2027-06-07",
    "title":"Promenade à pied",
    "activities":[{
      "id":"trajet-1",
      "type":"route",
      "title":"Gare → Parc",
      "departure":{"name":"Gare"},
      "location":{"name":"Parc"},
      "startTime":"09:00",
      "endTime":"10:00",
      "distanceMeters":2500,
      "actions":[]
    },{
      "id":"pause-1",
      "type":"pause",
      "title":"Pause au parc",
      "location":{"name":"Parc"},
      "startTime":"10:15",
      "endTime":"10:45",
      "actions":[]
    }]
  }]
}

Vérification
Valide trip.json avec schemas/trip.schema.json si le schéma t’a été fourni.
Vérifie aussi l’égalité des identifiants, les types, les dates et horaires, les
relations routeId, les URL HTTPS et la présence de chaque fichier référencé.
Rouvre ensuite l’archive et vérifie que les deux JSON sont à sa racine.
Si tu as accès à TripFlow, importe le fichier. Indique les contrôles réellement
effectués. Si ton interface ne peut pas joindre un .trip, fournis les deux JSON
complets et un script Python 3 exécutable qui emballe les fichiers.
~~~~
