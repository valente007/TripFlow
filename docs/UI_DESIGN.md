# Interface
Identité TripFlow: vert forêt, fond clair, Material 3, contraste accessible, mode sombre optionnel. Trois onglets: Programme, Autour de moi, Informations. En-tête voyage, jour X/Y, date, sélection de jour. Barre progression et timeline verticale: coche terminée, marqueur activité en cours, gris à venir, libellé ignorée. Ne pas utiliser la couleur seule. Carte activité courante déployée avec description, gros bouton action principale, actions secondaires, terminer/passer. Autres cartes dépliables. Boutons 48dp minimum, texte adaptable à la taille système, labels explicites, éviter jargon. Aucune annonce vocale. Exemple vélo: départ hôtel, parcours GPX, déjeuner, arrivée hôtel. Exemple Thaïlande: départ, Grab, visite, Maps, billet, retour. Écran proximité: catégories contextuelles, liste distance, carte optionnelle, recherche depuis position ou lieu. Informations: hébergement, documents, contacts. États vides, chargement, erreur, hors ligne et permissions refusées. Confirmation pour suppression et modification réservation fixe. Les exemples graphiques sont des orientations, non des maquettes pixel-perfect.

## Refonte graphique

La maquette de l’escapade vélo sert de référence pour les bandeaux photo, les cartes claires, les pictogrammes et la hiérarchie des écrans. La barre de navigation inférieure réunit Programme, Autour de moi et Informations.

### Socle mis en place

- Clair par défaut. Vert forêt `#245744` pour les actions, vert sauge `#739C83` pour les contours, fond crème `#F5F2EB` et texte anthracite `#202C28`. Informations propose un interrupteur de thème sombre dont le choix est conservé sur le téléphone. Ce réglage remplace le suivi automatique du thème système.
- La typographie Material 3 réserve une police à empattements aux grands titres et garde une police système pour les libellés et les textes. Les composants partagent les espacements de 8, 12, 16 et 20 dp, des formes arrondies et une cible tactile d’au moins 48 dp.
- Les trois onglets partagent un bandeau photo fondu, un titre à empattements en italique et un filet sous le titre. Autour de moi et Informations reprennent les cartes sans ombre, aux coins de 12 dp et au contour fin, avec un fond teinté pour les cartes principales.

### Programme

- Le bandeau affiche le nom du voyage, ses dates et la mention de démonstration le cas échéant. Les flèches changent de journée. Un appui sur la date ouvre la liste des jours lorsqu’il y en a plusieurs.
- La carte de progression présente un anneau, le nombre d’activités terminées et le nombre d’activités ignorées. La timeline nomme les cinq états. Une coche marque les activités terminées. Un fond vert clair met en évidence l’activité en cours.
- Les icônes sont choisies d’après les actions et les données de l’étape, avec un pictogramme de visite par défaut. Les actions du pack restent accessibles sur chaque carte. La flèche de détail révèle la description, le lieu et les commandes de progression et d’ajustement.
- Le bandeau utilise la photo du voyage. Une miniature s’affiche lorsque l’activité référence une image. Le chargement se fait depuis les fichiers privés du voyage, hors ligne et à taille limitée. Une illustration générique s’affiche pour une couverture absente ou une image illisible. Une activité sans référence d’image conserve une carte compacte.

- Pour une tuile pause, « À proximité » ouvre le choix Restaurants, Boulangeries et Supermarchés. Les raccourcis Boulangeries et Restaurants hérités des packs sont masqués dans ces tuiles.

### Autour de moi

- Le bandeau réutilise la couverture du voyage et son visuel générique hors ligne. La carte de départ distingue la position GPS obtenue sur demande, le lieu du programme choisi et l’absence de position. Les états de recherche, de refus de permission et d’indisponibilité sont affichés dans cette carte.
- Un champ avec loupe permet de saisir une ville ou une adresse comme origine de la recherche externe. Les filtres illustrés affichent les catégories déclarées dans le voyage ou présentes dans ses lieux hors ligne. Le filtre « Toutes » rétablit la liste complète.
- Les cartes des lieux regroupent catégorie, adresse éventuelle et distance à vol d’oiseau lorsque l’origine et le lieu ont des coordonnées. Les résultats restent consultables hors ligne. Les boutons « Voir sur la carte » et de recherche par catégorie ouvrent une application externe selon les replis existants. L’affichage d’une carte interactive intégrée dépendra de la disponibilité d’un moteur cartographique.

### Informations

- Le bandeau utilise la couverture du voyage actif. La bibliothèque propose un bouton d’importation de fichier `.trip` et une carte illustrée par voyage. Un fond vert et un libellé avec coche marquent le voyage actif. Les autres cartes permettent de changer de voyage. La suppression conserve sa confirmation.
- Chaque carte lit la couverture associée à son propre pack, y compris si le voyage est inactif. Le visuel générique prend le relais pour les packs sans couverture. Les références sont relues depuis les données déjà enregistrées, sans migration Room.
- Les accès rapides regroupent les activités à horaire fixe, les documents et billets déclarés dans le pack et les réglages de rappels. Les informations textuelles et leurs actions restent accessibles sous ces accès. Les états vides indiquent si le voyage ne fournit aucun document ou horaire fixe.
- La rubrique « Données hors ligne » précise ce que le pack permet de consulter sur le téléphone et distingue les liens et services externes qui peuvent nécessiter une connexion.
