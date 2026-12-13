# Prompt complet pour générer un voyage TripFlow

Copie le bloc ci-dessous dans ton assistant IA et remplace la section **Données du voyage**. Tu peux aussi joindre le [schéma JSON](../schemas/trip.schema.json), la [référence du format](TRIP_FORMAT.md) et les fichiers à embarquer. Les exemples inclus permettent de démarrer sans ces pièces jointes.

~~~~text
Produis un fichier .trip version 2 importable dans TripFlow Android.

## Données du voyage

[Indique le nom, les dates locales, les lieux, les horaires, le fuseau, les
modes de locomotion, les catégories de lieux utiles et les fichiers disponibles.]

Construis chaque journée dans l’ordre où elle doit apparaître. Tiens compte
des changements de lieu, des temps de trajet et des créneaux réservés. Pour un
vrai voyage, utilise les données fournies ou vérifiées. Omet les coordonnées,
horaires facultatifs, distances et fichiers inconnus. Demande les informations
indispensables manquantes. Pour une démonstration, active demo et identifie
clairement les informations fictives.

## Construction du .trip

Crée un ZIP standard non chiffré portant l’extension .trip. Place manifest.json
et trip.json à la racine en UTF-8. Ajoute, si disponibles, les traces sous
routes/ (.gpx), les photos sous images/ (.jpg, .jpeg, .png, .webp) et les
documents sous documents/ (.pdf, .txt). Tous les chemins sont relatifs, avec
des barres obliques. Évite les liens symboliques, les doublons, les fichiers
annexes du système et les chemins avec « .. ». Limites : 20 Mio par fichier,
100 Mio décompressés et 1 000 entrées au total.

Le manifeste contient exactement {"schemaVersion":2,"tripId":"id-du-voyage"}.
Le champ id de trip.json doit avoir la même valeur. Les identifiants du voyage,
des journées et des tuiles doivent tous être uniques dans le pack. Pour une
mise à jour du même voyage, conserve les identifiants des éléments existants.

## Champs du voyage

- Obligatoires : id, name, country, timezone, type, days, nearbyServices et
  transportModes. Les deux derniers sont des listes de chaînes, éventuellement
  vides. Chaque journée contient id, date, title et activities.
- type accepte planning et roadtrip. Les deux utilisent le même écran
  Programme. Par défaut, les trajets d’un roadtrip utilisent le suivi GPS.
  Les trajets d’un planning le laissent désactivé. Les tuiles waypoint
  sont propres aux packs roadtrip.
- timezone est un identifiant IANA comme Europe/Paris ou Asia/Bangkok. Les dates
  sont des YYYY-MM-DD et les heures locales des HH:mm au format 24 h. Utilise
  l’ordre voulu dans les tableaux days et activities. Scinde à minuit un
  déplacement de nuit que tu veux représenter par des tuiles route.
- Facultatifs : currency (par exemple EUR), language (par exemple fr), demo
  (booléen), coverImage (chemin sous images/), information et nearbyPoints.
  Chaque entrée de information contient title, text et actions, même vide.
  Les contacts, consignes, billets et liens communs peuvent y figurer.

## Message personnalisé à l’import

Si la personne demande un cadeau, une invitation ou un accueil personnalisé,
ajoute welcomeMessage à la racine de trip.json. Utilise son texte et sa
signature. C’est une chaîne de texte brut non vide, de 2 000 caractères
maximum. Utilise \n dans le JSON pour les sauts de ligne. Exemple :

{"welcomeMessage":"Joyeux Noël Papa et Maman !\nDe la part de Guillaume, Romain et Valentin."}

Le texte apparaît après un import réussi, avec une animation de confettis
et le bouton « Accéder au voyage », qui ouvre Programme. L’application gère
le bouton et l’animation. Pour un import ordinaire, omets entièrement
welcomeMessage : TripFlow affiche simplement « Import réussi. ».
## Locomotion et navigation

En roadtrip, roadMode au niveau du voyage indique le moyen par défaut. En
planning, omets le roadMode global. Un trajet, dans l’un ou l’autre mode,
peut définir son propre roadMode. Il prime sur le mode de l’action de
navigation, puis sur celui du voyage.

| Locomotion | roadMode du voyage ou d’un trajet | mode de l’action navigation | Rappel de passage par défaut |
| --- | --- | --- | --- |
| Marche et randonnée | walking | walking | 100 m |
| Vélo et vélo électrique | cycling | cycling | 200 m |
| Moto et scooter | motorcycle | two-wheeler | 1 500 m |
| Voiture | driving | driving | 2 000 m |
| Transports en commun | à omettre | transit | aucun mode de rappel dédié |
| Train, avion ou bateau | à omettre | transit si pertinent pour la navigation locale | aucun mode de rappel dédié |

Pour le train, le bus, le bateau, l’avion ou le taxi, utilise une tuile
transfer avec transferMode, les deux lieux, les horaires et les liens ou
documents utiles. La carte ouvre departure. Pour un transfert de nuit,
indique la date et l’heure d’arrivée dans practicalInfo et ajoute un repère
d’arrivée sur la journée suivante. Chaque tuile a des heures de début et
de fin dans la même journée. transportModes décrit les transports du voyage.

## Les six types de tuiles

Toutes les tuiles exigent id, title et actions (liste vide si nécessaire).
Les champs communs sont description, startTime, endTime, location, practicalInfo,
image (chemin sous images/), fixed et optional (booléens). Renseigne fixed pour
un vrai horaire contraint et optional pour une suggestion facultative. Une
location contient name et peut contenir address, localName, latitude et
longitude. Fournis les deux coordonnées ensemble (WGS84, en degrés décimaux).

| Type | Quand l’utiliser | Données et comportement |
| --- | --- | --- |
| activity | Visite, rendez-vous, course ou arrêt où l’on prend du temps | Titre, lieu et créneau selon les données. Un lien de réservation ou un document peut figurer dans actions. |
| route | Déplacement d’un départ vers une destination | Exige departure, location, startTime et endTime avec startTime strictement avant endTime. departure et location sont des lieux. Le titre peut indiquer « Départ → Destination ». roadMode, distanceMeters et gpsTracking sont facultatifs. Le booléen gpsTracking permet d’activer ou de désactiver le suivi par trajet. Par défaut, le suivi est actif en roadtrip et désactivé en planning. |
| waypoint | Repère ou point d’intérêt sur un trajet, avec un arrêt facultatif | Roadtrip uniquement. Exige routeId et location avec latitude et longitude. Aucun horaire obligatoire. alertMeters est un entier facultatif de 1 à 5 000 m et remplace la valeur par défaut du mode. |
| pause | Repas, pause café ou repos | Peut comporter un lieu et un créneau. La tuile propose une recherche à proximité pour les restaurants, boulangeries et supermarchés. |
| transfer | Train, bus, bateau, avion ou taxi | Renseigne transferMode (train, bus, boat, plane ou taxi), departure (embarquement ou prise en charge), location (arrivée), startTime et endTime. Ajoute serviceNumber si connu et les billets ou réservations dans actions. Voir sur la carte ouvre departure. |
| lodging | Hôtel, camping ou autre hébergement | Indique l’adresse, les horaires utiles et les liens ou documents fournis. Pour la dernière tuile, startTime peut représenter l’heure d’arrivée au logement. |

Utilise routeId pour rattacher une activité, une pause, un logement ou un
point de passage à un trajet de la même journée. Une tuile route ne peut pas
être imbriquée dans une autre. Sans routeId, TripFlow peut rattacher une tuile
dont le créneau se trouve intégralement dans un seul trajet. Pour une tuile
autonome, planifie-la dans un créneau distinct ou laisse les horaires absents
si elle n’a pas de créneau.

## GPX, distances, rappels et lieux autour de moi

- gpsTracking est un booléen facultatif réservé aux tuiles route.
  Utilise true pour activer le suivi d’un trajet qui en a besoin, false
  pour une liaison à gérer manuellement, ou omets le champ pour hériter
  du type de voyage. La présence d’un GPX ne décide pas du réglage.
- Pour fournir un GPX, joins un vrai fichier routes/etape.gpx et ajoute
  {"type":"gpx_navigation","label":"Ouvrir le GPX","file":"routes/etape.gpx"}
  aux actions du trajet. Si des points de passage doivent être pris en compte
  pour la progression, vérifie qu’ils correspondent au parcours du GPX.
  Pour un voyage réel, un tracé doit provenir d’un fichier fourni ou d’un
  itinéraire vérifié. Une ligne entre deux coordonnées est insuffisante.
- Sans GPX, renseigne les coordonnées des deux extrémités si tu les connais.
  TripFlow dessine alors un pointillé à vol d’oiseau. Tu peux ajouter
  distanceMeters, un entier positif représentant la distance prévue en mètres.
  Le cumul tient compte des trajets configurés pour le suivi. Il utilise
  la longueur du GPX lorsqu’il est disponible, puis la distance prévue.
  Une distance prévue est comptée une fois le trajet terminé.
- Le rappel d’arrivée concerne la dernière tuile principale non ignorée. Pour
  un trajet, renseigne endTime. Pour un lieu, renseigne startTime si c’est
  l’heure d’arrivée prévue ; TripFlow peut se rabattre sur endTime. Les
  notifications et le suivi GPS sont contrôlés par l’utilisateur dans l’appli.
- nearbyServices déclare les catégories (par exemple Boulangeries, Restaurants,
  Toilettes publiques, Réparation de vélos, Pharmacies ou Carburant).
  nearbyPoints contient les lieux préenregistrés par catégorie, par exemple
  {"category":"Boulangeries","location":{"name":"Boulangerie exemple","latitude":49.7,"longitude":0.2}}.
  Chaque lieu préenregistré exige ses deux coordonnées et reste consultable
  hors ligne. Réutilise les mêmes libellés de catégorie partout.
- Le pack embarque les fichiers inclus et les lieux préenregistrés. Les fonds
  de carte, les sites et les recherches en ligne dépendent du réseau ou du
  cache disponible. Ne promets pas qu’une réservation a été effectuée.

## Actions prises en charge

Chaque action contient type et label. Mets primary à true pour au plus une
action par tuile. N’ajoute que les champs pertinents parmi provider, primary,
file, url, category, mode et value. Pour toute URL, utilise HTTPS et une
adresse vérifiée. Les exemples ci-dessous montrent les champs spécifiques.

| type | Usage et champs |
| --- | --- |
| navigation | Ouvrir un itinéraire vers le lieu de la tuile. mode est facultatif. value peut fournir une destination si le lieu est absent. |
| map_point | Afficher un point sur une carte. Utilise location sur la tuile ou une destination dans value. |
| gpx_navigation | Ouvrir une vraie trace. file est obligatoire, sous routes/. |
| website | Ouvrir un site, un billet en ligne ou une réservation. Fournis url. |
| document | Ouvrir un PDF ou TXT par file sous documents/, ou une ressource HTTPS par url. |
| nearby_search | Lancer une recherche de proximité. Fournis category, ou value si nécessaire. |
| ride_hailing | Préparer une course. provider accepte grab, uber ou bolt. Une url HTTPS et une destination value peuvent compléter l’action. |
| phone | Ouvrir le composeur. Fournis le numéro dans value, de préférence au format international. |
| message | Ouvrir un message vers value. Pour WhatsApp, utilise provider: "whatsapp" avec un numéro international. Une url HTTPS peut aussi être utilisée. |
| copy_address | Copier l’adresse du lieu ou le texte explicite dans value. |

## Deux exemples autonomes

Les exemples n’utilisent aucun fichier annexe. Chacun correspond à une archive
distincte, avec son propre manifest.json et son propre trip.json.

### Roadtrip avec un accueil personnalisé

manifest.json
{"schemaVersion":2,"tripId":"escapade-demo"}

trip.json
{
  "id":"escapade-demo",
  "name":"Escapade fictive",
  "welcomeMessage":"Joyeux Noël Papa et Maman !\nDe la part de Guillaume, Romain et Valentin.",
  "country":"FR",
  "timezone":"Europe/Paris",
  "type":"roadtrip",
  "roadMode":"cycling",
  "demo":true,
  "nearbyServices":["Boulangeries"],
  "nearbyPoints":[
    {"category":"Boulangeries","location":{"name":"Boulangerie fictive","latitude":49.70,"longitude":0.21}}
  ],
  "transportModes":["Vélo","Marche"],
  "days":[{
    "id":"jour-1",
    "date":"2027-06-07",
    "title":"Vélo et promenade",
    "activities":[
      {"id":"velo-1","type":"route","title":"Gare → Parc",
       "departure":{"name":"Gare fictive","latitude":49.70,"longitude":0.20},
       "location":{"name":"Parc fictif","latitude":49.71,"longitude":0.22},
       "startTime":"09:00","endTime":"10:30","distanceMeters":4200,"actions":[]},
      {"id":"passage-1","type":"waypoint","title":"Belvédère fictif","routeId":"velo-1",
       "location":{"name":"Belvédère fictif","latitude":49.705,"longitude":0.21},"actions":[]},
      {"id":"visite-1","type":"activity","title":"Visiter le jardin","routeId":"velo-1",
       "location":{"name":"Jardin fictif"},"startTime":"09:45","endTime":"10:00","actions":[]},
      {"id":"pause-1","type":"pause","title":"Pique-nique au parc",
       "location":{"name":"Parc fictif"},"startTime":"11:30","endTime":"12:30","actions":[]},
      {"id":"marche-1","type":"route","roadMode":"walking","title":"Parc → Hébergement",
       "departure":{"name":"Parc fictif"},"location":{"name":"Hébergement fictif"},
       "startTime":"14:00","endTime":"14:40","distanceMeters":2300,
       "actions":[{"type":"navigation","label":"Itinéraire à pied","mode":"walking"}]},
      {"id":"nuit-1","type":"lodging","title":"Nuit à l’hébergement",
       "location":{"name":"Hébergement fictif","latitude":49.72,"longitude":0.23},
       "startTime":"15:00","actions":[]}
    ]
  }]
}

### Planning sans message personnalisé

manifest.json
{"schemaVersion":2,"tripId":"sejour-demo"}

trip.json
{
  "id":"sejour-demo",
  "name":"Séjour fictif",
  "country":"TH",
  "timezone":"Asia/Bangkok",
  "type":"planning",
  "demo":true,
  "nearbyServices":["Pharmacies"],
  "transportModes":["Train","Marche"],
  "information":[{"title":"Documents","text":"Les billets seront ajoutés lorsqu’ils seront fournis.","actions":[]}],
  "days":[{
    "id":"sejour-jour-1",
    "date":"2027-07-08",
    "title":"Train et musée",
    "activities":[
      {"id":"train-1","type":"transfer","transferMode":"train","title":"Gare de départ → Gare d’arrivée",
       "departure":{"name":"Gare de départ fictive"},"location":{"name":"Gare d’arrivée fictive"},
       "startTime":"09:00","endTime":"10:15","actions":[]},
      {"id":"musee-1","type":"activity","title":"Visite du musée",
       "location":{"name":"Musée fictif"},"startTime":"11:00","endTime":"12:00",
       "fixed":true,"actions":[]},
      {"id":"repas-1","type":"pause","title":"Déjeuner",
       "startTime":"12:30","endTime":"13:30","actions":[]}
    ]
  }]
}

## Vérification et livraison

Valide trip.json avec schemas/trip.schema.json si tu as accès au schéma.
Vérifie aussi l’égalité des identifiants du manifeste et du voyage, les
identifiants uniques, les dates et heures, les liens routeId de la même journée
et chaque fichier référencé. Toutes les valeurs et clés doivent appartenir
au format TripFlow. Rouvre le ZIP et contrôle les deux JSON à sa racine.
Si tu as accès à TripFlow, importe le fichier. Indique les contrôles réellement
effectués. Si tu ne peux pas fournir une archive binaire, livre les deux JSON
complets et un script Python 3 exécutable qui emballe les fichiers.
~~~~
