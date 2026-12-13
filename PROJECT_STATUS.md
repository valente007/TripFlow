# État du projet TripFlow

Dernière mise à jour le 9 décembre 2026.

## Version actuelle

**V1.0 — Validation en cours.** L’APK de validation est installé et lancé sur le Vivo V2413. Les 31 tests unitaires et les 7 tests Android ont réussi. Les essais d’usage et la signature de diffusion restent à terminer. L’utilisateur a approuvé le comportement prévu des notifications avec son et vibrations Android, sans annonces vocales.

La version de développement suit la [feuille de route](docs/ROADMAP.md). Les métadonnées Android indiquent `versionName = "1.0"` et `versionCode = 1` dans [app/build.gradle.kts](app/build.gradle.kts). Le Programme avec le format `.trip` v2 et le nouveau pack Normandie attend leur validation sur téléphone.

## Fonctionnalités implémentées

- **V0.1 — Fondations.** Interface française, thème Material 3 vert forêt avec mode sombre système, trois onglets (Programme, Autour de moi, Informations), modèles du format v1 et voyage fictif embarqué.
- **V0.2 — Programme.** Sélection du jour et navigation par date, timeline avec horaires facultatifs, compteurs distincts pour les activités terminées et ignorées. L’utilisateur peut démarrer, mettre en pause, reprendre, terminer, ignorer et réactiver une activité. Il peut aussi ajouter une pause, réordonner les activités flexibles et décaler leurs horaires par pas de 15 minutes. Les réservations à horaire fixe sont protégées. La progression et les ajustements sont enregistrés localement.
- **V0.3 — Import.** Le sélecteur Android permet d’importer des archives `.trip` v1. Le programme et les informations textuelles sont consultables hors ligne. La bibliothèque gère plusieurs voyages, la sélection persistante du voyage actif et la suppression confirmée d’un voyage avec ses fichiers et sa progression. Un import valide active le nouveau voyage. Un échec préserve le voyage actif. Un doublon d’identifiant est refusé pour préserver les données existantes.

- **V0.4 — Actions.** Programme et Informations affichent les actions prévues par le voyage. Elles ouvrent un itinéraire, une recherche externe, un lien HTTPS, le composeur téléphonique, une messagerie ou un document PDF ou texte. Elles permettent aussi de copier une adresse et d’ouvrir une trace GPX dans une application compatible, avec le partage Android en repli. Pour un trajet via Grab, Uber ou Bolt, la destination peut être copiée avant l’ouverture de l’application ou du site du service.

- **V0.5 — GPS et proximité.** « Autour de moi » permet d’utiliser une position demandée sur action, de choisir un lieu du programme ou de saisir une ville ou une adresse. Les lieux fournis dans le voyage se filtrent par catégorie hors ligne, avec une distance à vol d’oiseau si le point de départ possède des coordonnées. La recherche de services externes s’ouvre dans une application de cartographie, avec une recherche web en repli.

- **V0.6 — Rappels.** Réglages dans Informations, désactivés par défaut. Notifications Android pour les activités à horaire fixe, la première activité non facultative de la journée et les lieux proches lors d’une demande volontaire de position. Le son et les vibrations suivent les réglages Android, sans annonces vocales. Rayon de 200, 500 ou 1 000 m, délai d’une heure entre deux alertes de proximité et bouton de notification de test. L’état bloqué par Android est signalé.

- **V1.0 — Validation.** Les sections Informations et Autour de moi sont repérables comme titres pour les lecteurs d’écran. Les actions de détail et les boutons de carte annoncent le nom de l’activité ou du lieu concerné. Les tests Android couvrent la migration et la réouverture Room, l’accès aux données GPX importées, les réglages de rappels avec du texte agrandi et les états de permission refusée injectés dans l’interface.

## Décisions techniques

- Un module Android `:app`. Kotlin, Compose Material 3, MVVM, coroutines et `StateFlow`, avec injection manuelle derrière des interfaces de dépôt.
- Gradle 9.6.0 via le wrapper, AGP 9.5.3, plugin compilateur Compose déclaré en 2.2.10. SDK minimum 24, cible et compilation 37.
- Room 2.8.4 avec KSP 2.3.15. La progression est séparée des données importées, avec une migration du schéma Room de 1 vers 2.
- Import via Storage Access Framework, ZIP et JSON UTF-8. Le parseur repose sur Kotlinx Serialization JSON 1.9.0. Les fichiers sont validés avant leur publication dans le stockage privé de l’application.
- L’import vérifie entre autres la version, les identifiants, les dates, les horaires, le fuseau, les URL HTTPS et les références de fichiers. Il refuse les entrées chiffrées, les liens symboliques, les chemins dangereux et les extensions hors liste. Les limites sont de 1 000 entrées, 100 Mio décompressés, 20 Mio par fichier et 1 Mio par fichier JSON.

- Les actions passent par une interface Android testable. Les documents et les GPX restent associés à leur voyage et sont transmis par `FileProvider` avec une permission temporaire de lecture. Les itinéraires omettent l’origine et laissent l’application de cartographie choisir comment la déterminer.

- La localisation Android ponctuelle passe par une interface et utilise les fournisseurs système disponibles, sans ajouter de dépendance Google Play. Une demande dure au maximum 12 secondes et peut être annulée quand l’application quitte le premier plan. La position reste en mémoire et est effacée à la sortie de l’onglet. Elle est incluse dans la requête externe uniquement si l’utilisateur déclenche cette recherche.
- Le champ facultatif `nearbyPoints` ajoute des lieux hors ligne au format `.trip` v1. Les archives déjà importées restent lisibles sans migration Room.

- Les rappels horaires sont calculés dans le fuseau du voyage actif à partir du programme ajusté. Une seule alarme Android inexacte est programmée à la fois. Elle est recalculée après les changements de programme, au redémarrage et à la réouverture. Les réglages et l’historique anti-doublon restent sur le téléphone. La proximité réutilise la position ponctuelle sans suivi GPS en arrière-plan.

## Vérifications et diffusion restantes

| Phase | Périmètre |
| --- | --- |
| Essais d’usage | Parcours avec les utilisateurs prévus, TalkBack réel, mode avion, permissions réellement refusées ou révoquées, et rappel en veille ou en mode économie d’énergie. |
| Diffusion | L’APK debug est installable pour la validation. L’APK release est généré sans signature de production. Une clé de diffusion est nécessaire pour signer et tester cet APK avant distribution. |

## Problèmes connus et limites

- Sur le Vivo, le test instrumenté confirme la préservation de la progression lors de la migration Room 1 vers 2. Le test utilise une base temporaire représentant le schéma V0.2.
- Le transport externe demande une saisie ou un collage de la destination dans le service ouvert. Sur le Vivo, Geovelo affiche « Network error » pour le GPX de démonstration et 68° échoue également. La cause de ces échecs et le résultat de la comparaison avec l’import depuis Téléchargements restent à confirmer. L’ouverture de Grab reste à vérifier.
- Les résultats en ligne s’affichent dans l’application externe. Les deux exemples importables existants ne contiennent pas de lieux hors ligne. Le voyage de démonstration intégré en contient deux. La carte intégrée et le calcul de distance restante sur GPX sont facultatifs et restent à étudier.
- Android peut retarder un rappel horaire, notamment en mode économie d’énergie. Un rappel arrivé après le début de l’activité est ignoré. La météo facultative n’est pas intégrée.
- Depuis PowerShell, le wrapper a été exécuté avec le JDK d’Android Studio indiqué par `JAVA_HOME` pour la session. Sans Java accessible, le wrapper échoue au démarrage.

## Dernières compilations et tests

| Vérification du 6 décembre 2026 | Résultat |
| --- | --- |
| `assembleDebug` | Réussie. |
| `testDebugUnitTest` | Réussie. 31 tests passés, aucun échec ni test ignoré. Les cinq nouveaux tests couvrent le consentement, le fuseau du voyage et les décalages, les rappels dupliqués ou périmés et les limites de proximité. |
| Émulateur | APK installé et écran Programme affiché après des blocages de l’interface système Android. Les interactions avec les applications externes restent à confirmer. |
| Vivo V2413 | APK V0.4 avec le correctif GPX installé et lancé en débogage Wi-Fi. L’utilisateur confirme que le sélecteur d’ouverture GPX propose plusieurs applications de navigation et que le bouton Restaurants ouvre une recherche autour de sa position. Android liste Geovelo parmi les applications compatibles. |
| Déploiement V0.5 | APK installé sur le Vivo V2413 par débogage Wi-Fi. Le passage à la V0.6 a été approuvé. Les scénarios précis exécutés avec le GPS du téléphone n’ont pas été détaillés. |
| Déploiement V0.6 | Correctif des notifications installé par débogage Wi-Fi et démarrage confirmé sur le Vivo. L’autorisation, la réception et le son d’une notification restent à vérifier sur le téléphone. |
| `:app:assembleRelease` | Réussie avec les vérifications Android vitales de la version release. APK généré sans signature de production. |
| `:app:assembleDebugAndroidTest` | Réussie. Le premier lancement des tests d’interface n’a pas trouvé de hiérarchie Compose. La relance avec une activité de test dédiée qui garde l’écran allumé a réussi. |
| Tests Android V1.0 sur le Vivo V2413 | 7 tests réussis, aucun échec. La base et les fichiers des tests sont isolés des voyages utilisateur. TripFlow a été relancé après les tests. |

## Prochaine étape

Terminer les essais d’usage V1.0 sur l’APK debug du Vivo. Après validation, signer l’APK de production avec la clé de diffusion et effectuer un essai d’installation de la version signée.

## Refonte graphique V1.0

### Étape 1 — Socle visuel et navigation

- Palette claire et sombre, typographie, espacements et formes centralisés. Cartes légèrement ombrées et trois pictogrammes de navigation.
- Navigation inférieure unique avec Programme, Autour de moi et Informations. Le thème sombre est activable dans Informations et le choix est conservé localement.
- SDK vérifiés dans la configuration Android. Minimum 24, compilation et cible 37. La version de l’application reste 1.0.
- La maquette oriente les bandeaux photo et les cartes. L’examen des deux archives d’exemple confirme l’absence de photos. Le format v1 accepte le dossier images mais ne définit encore aucune référence d’image pour les écrans.
- Restent à livrer le chargement des photos et leur visuel de remplacement, la timeline Programme, le nouvel écran de proximité et les cartes de voyage d’Informations. Aucun moteur de carte intégré n’est disponible pour l’instant.

### Vérifications exécutées du socle

Le wrapper Gradle a exécuté "assembleDebug" et "testDebugUnitTest" hors ligne avec le JDK d’Android Studio et un cache dans le projet. Les deux tâches ont réussi. Bilan des tests unitaires : 31 exécutés, 0 échec, 0 ignoré. Le premier essai sous sandbox Windows a échoué sur un accès au cache Gradle.

Le 6 décembre 2026, l’APK du socle graphique a été signé avec la clé de débogage d’origine et installé en mise à jour sur le Vivo V2413 via ADB Wi-Fi. Android a confirmé que l’activité principale était au premier plan. Aucune désinstallation ni réinitialisation des données n’a été effectuée.

### Validations restantes

- Contrôle visuel sur Android en clair et sombre, avec texte agrandi et TalkBack.
- Socle validé sur le Vivo par l’utilisateur.

### Étape 2 — Programme

- Bandeau de voyage avec nom et dates, navigation par flèches et liste des jours, anneau de progression et comptage séparé des activités ignorées.
- Timeline compacte avec cinq états nommés, repère coché pour les étapes terminées, activité en cours mise en évidence et pictogrammes choisis selon les données de l’étape. Les actions du pack sont accessibles sans déplier la carte. Les commandes de suivi et d’ajustement restent dans les détails.
- Les champs facultatifs de photo sont lus depuis les fichiers privés du pack. Le chargement est local et le décodage est limité en taille. Le bandeau dispose d’un visuel générique pour les anciens packs. Les références manquantes ou hors du dossier des images sont refusées à l’import. La version d’application et le numéro de format restent inchangés.

### Vérifications exécutées du Programme

- `assembleDebug` et `testDebugUnitTest` réussis. Les deux anciens packs restent importables. Le nouveau test valide les références de couverture et de miniature et vérifie le rejet des références invalides.
- L’APK a été signé avec la clé de débogage d’origine, installé en mise à jour et lancé sur le Vivo V2413. Android a confirmé que l’activité principale était au premier plan.
- Bilan unitaire du Programme. 32 tests exécutés, 0 échec, 0 ignoré.

### Validations restantes après Programme

- Rendu des photos avec un pack illustré, repli à l’affichage avec une image illisible, lisibilité avec texte agrandi et navigation TalkBack.
- Passage à Autour de moi validé par l’utilisateur.

### Étape 3 — Autour de moi

- Bandeau partagé avec Programme et couverture du pack lorsqu’elle est disponible. La carte de départ distingue une position GPS obtenue sur demande, un lieu du programme choisi et l’absence de position. La saisie de ville ou d’adresse conserve son rôle d’origine pour la recherche externe.
- Catégories configurées par le pack, illustrées et filtrables avec « Toutes ». Les cartes affichent le nombre de lieux enregistrés, les informations disponibles et la distance à vol d’oiseau calculable. Les actions de carte et de recherche externe réutilisent les replis existants.
- La carte intégrée reste conditionnée à la présence d’un moteur cartographique. Le calcul de distance et l’accès au GPS à la demande restent ceux de la version 1.0.

### Vérifications exécutées d’Autour de moi

- `assembleDebug`, `testDebugUnitTest` et `assembleDebugAndroidTest` réussis. Bilan unitaire de 32 tests exécutés, 0 échec, 0 ignoré.
- Le test d’interface ciblé a réussi sur le Vivo V2413. Avec un refus de permission injecté, le message, le champ d’adresse et les lieux du voyage de démonstration restent accessibles.
- APK mis à jour avec la clé de débogage d’origine. TripFlow a été relancé et Android a confirmé que l’activité principale est revenue au premier plan.

### Validations restantes après Autour de moi

- Parcours GPS réel, ouverture d’une carte externe et lisibilité avec TalkBack et texte agrandi dans la version actuelle.
- Passage à Informations validé par l’utilisateur.

### Étape 4 — Informations

- Bandeau lié au voyage actif, cartes avec couverture du pack et visuel générique pour les anciens voyages. Le voyage actif a une coche et un libellé. L’import, le changement de voyage et la suppression confirmée restent accessibles.
- Accès dédiés aux activités à horaire fixe, aux documents et billets déclarés dans le pack et aux réglages de rappels. La rubrique hors ligne décrit le contenu disponible sur le téléphone. Les informations textuelles et leurs actions sont conservées.
- La bibliothèque récupère la couverture des voyages actifs et inactifs à partir du JSON déjà stocké. Les versions de l’application, des SDK et du schéma Room restent identiques.

### Vérifications exécutées d’Informations

- `assembleDebug`, `testDebugUnitTest` et `assembleDebugAndroidTest` réussis. 32 tests unitaires exécutés, aucun échec ni test ignoré.
- APK mis à jour avec la clé de débogage d’origine et relancé sur le Vivo V2413.
- Première exécution Android sur le Vivo. 6 tests réussis, dont la réouverture Room avec une couverture PNG d’un voyage inactif. Le test des rappels en texte agrandi a échoué avant interaction, car Compose n’a détecté aucune hiérarchie. Android indiquait que l’écran de verrouillage était affiché.

- Après déverrouillage, le test ciblé des rappels en texte agrandi a réussi, puis la suite Android complète a réussi avec 7 tests sur 7. TripFlow a été relancé au premier plan.

### Validations restantes après Informations

- Valider visuellement les trois écrans avec un pack illustré, puis le parcours complet en mode avion et avec TalkBack sur le Vivo.
- La carte intégrée reste conditionnée à la disponibilité d’un moteur cartographique. La recherche et les itinéraires utilisent les applications externes.

## Packs de voyage réalistes

- Deux nouveaux packs importables dans TripFlow V1.0, sans modification du code de production. Normandie à deux propose 4 jours, 29 activités, 6 photos locales et trois traces GPX officielles. Thaïlande en famille propose 15 jours, 64 activités, 8 photos locales, des adresses en thaï et les actions Grab avec copie. Les réservations restent ouvertes et les dates normandes servent de repères provisoires.
- Les archives, les sources éditables, la commande de régénération et le rapport de provenance et de vérification figurent dans [samples](samples/SOURCES_VOYAGES.md).
- `assembleDebug` et `testDebugUnitTest --rerun` réussis. 34 tests passés, dont deux tests sur les archives finales avec le véritable importeur TripFlow. Les JPEG, les GPX et la correspondance avec les fichiers sources ont été vérifiés.
- Prochaine vérification sur téléphone. Importer les deux packs, parcourir Programme et Informations hors ligne, essayer les actions externes, puis valider les liaisons cyclables et le bac normands ainsi que les vols, quais, déposes et hébergements du voyage thaïlandais.

## POC des modes du Programme — étape 1

- Dans Programme, le choix est enregistré pour chaque journée. Planning est le mode par défaut des voyages existants. Route / moto et Vélo sont les deux variantes du mode itinérant.
- Le planning affiche les créneaux saisis pour les pauses et les trajets et signale les plages qui se chevauchent. Un nouveau créneau horaire est inséré avant le premier créneau commençant plus tard dans le programme, si présent.
- L’appui long sur une tuile permet de changer le nom, les heures, le commentaire et le lieu, ou de supprimer la tuile après confirmation. Les changements d’horaire fixe demandent une confirmation explicite. Une adresse peut ouvrir l’itinéraire via les actions cartographiques existantes. Les commandes de décalage par pas de 15 minutes ont quitté l’écran.
- Les données du pack et ses horaires d’origine restent dans le JSON importé. Room conserve les modes et les ajustements locaux via une migration de 2 vers 3. Le format `.trip` v1 et les versions Gradle et SDK restent identiques.

### Vérifications exécutées

- `assembleDebug` et `assembleDebugAndroidTest` réussis. `testDebugUnitTest` réussi avec 36 tests, aucun échec ni test ignoré. Les nouveaux tests couvrent les ajustements et suppressions visibles et la détection des chevauchements.
- Le premier lancement a rencontré un refus d’accès au SDK Android local. La compilation et les tests hors ligne ont réussi avec le JDK d’Android Studio dans un nouveau processus Gradle autorisé à lire le SDK.
- Le POC a été signé avec la clé de débogage d’origine et installé en mise à jour sur le Vivo V2413 par ADB Wi-Fi. Android a confirmé que TripFlow était au premier plan après le lancement.

### Validation et suite

- Vérifier sur le Vivo l’appui long, la saisie avec texte agrandi, l’ouverture d’une adresse et la migration d’une installation existante. Les tests instrumentés ont été compilés.
- Les modes itinérants affichent « Distance indisponible » dans ce POC. Après validation, définir le rattachement des points de passage aux trajets et ajouter la progression GPS sur trace, les kilomètres restants et l’estimation vélo avec vitesse réglable à partir de 18 km/h par défaut.

## Programme avec trajets et points de passage — étape 2

- Le format `.trip` v2 déclare le type de voyage et, pour un itinérant, la locomotion (vélo, moto, voiture ou randonnée). Les packs v1 s’affichent en mode Planning. Le réglage de mode par journée du POC a été retiré de l’interface. Le schéma Room reste en version 3 pour préserver la compatibilité avec le POC installé.
- Le Programme distingue les trajets, les activités et les points de passage. Un trajet englobe les activités qui lui sont rattachées ou dont le créneau est contenu dans son intervalle. Les points de passage utilisent un identifiant de trajet explicite. L’appui simple propose la navigation et l’appui long conserve l’édition. Les trajets avec GPX proposent la trace, les autres ouvrent la destination dans une application cartographique. Un bouton de carte ouvre le repère d’une activité ou d’un point de passage.
- « Lancer la journée » démarre le premier trajet. Avec une trace et une position précise, le suivi local affiche la distance restante vers les points de passage du trajet actif. Le total de journée est calculable quand tous les trajets ont une trace. L’estimation à vélo utilise une vitesse réglable, avec 18 km/h par défaut. Les alertes suivent les réglages Android et nécessitent l’activation des rappels.
- Le pack Normandie contient quatre journées, huit trajets et huit points de passage avec un seuil d’alerte de 300 m. Quatre trajets disposent d’une trace. La dernière journée permet d’essayer le total journalier avec deux traces. Deux nouvelles photos sous licence CC BY-SA 4.0 illustrent Étretat et Honfleur. Le nouvel identifiant du pack permet de l’importer à côté du précédent.
- L’utilisateur a validé le logo B, une carte pliée en T sur fond bleu pétrole avec un repère jaune. Il est intégré aux icônes Android classiques, rondes, adaptatives et thématiques.

### Vérifications exécutées

- `assembleDebug`, `testDebugUnitTest` et `assembleDebugAndroidTest` réussis. 37 tests unitaires exécutés, aucun échec ni test ignoré. Le véritable importeur a contrôlé le pack Normandie v2, le pack Thaïlande v1, les références locales et le regroupement des tuiles.
- Après intégration du logo, `assembleDebug` et `testDebugUnitTest` ont réussi. L’aperçu a été rendu à partir de la ressource vectorielle classique. Le rendu dans le lanceur du Vivo reste à vérifier.
- L’APK avec le logo B a été installé en mise à jour sur le Vivo V2413. Android a confirmé le lancement de TripFlow derrière l’écran verrouillé. Le fichier `Normandie-velo-v2.trip` a été copié dans Téléchargements et son empreinte SHA-256 correspond au pack source.

### Validations restantes

- Importer le pack sur le Vivo. Vérifier la lisibilité des tuiles, les actions de carte et de GPX, puis les distances et alertes avec une position réelle sur un trajet.
- Le suivi et les alertes GPX fonctionnent uniquement lorsque TripFlow est au premier plan sur Programme. Sans trace exploitable, la navigation externe reste accessible. Les accès réels aux liaisons et au bac restent à confirmer avant le voyage.

### Ajustement des tuiles et du choix d’itinéraire

- Les trajets sont les cartes principales. Leur chevron replie les détails, activités et points de passage associés. Les activités imbriquées sont en retrait. Un point de passage affiche seulement son titre dans le programme, avec sa distance et son estimation dans la fenêtre ouverte au toucher lorsqu’elles sont disponibles. Les activités indépendantes restent visibles dans la journée.
- « Ouvrir l’itinéraire » utilise le sélecteur Android. Il présente les applications capables de recevoir le lieu et, si disponible, le lien d’itinéraire avec le mode de déplacement. Certaines applications ouvrent le repère et calculent l’itinéraire depuis leur propre interface.
- `assembleDebug` et `testDebugUnitTest` réussis. Vérifier sur le Vivo le repli avec un pack importé et les applications réellement proposées par Android.
- L’APK de cet ajustement a été installé sans désinstallation sur le Vivo V2413 par ADB Wi-Fi. TripFlow a été lancé et la fenêtre de l’application était au premier plan sur le téléphone déverrouillé.
- Les points de passage compacts affichent désormais un pictogramme de repère, un fond contrasté et un contour. `assembleDebug` et `testDebugUnitTest` ont réussi avec 37 tests. Le Vivo est détecté sur le réseau, mais la connexion ADB expire. Le déploiement et le contrôle visuel de cet ajustement restent à faire.
- Le Vivo s’est reconnecté par ADB Wi-Fi. L’ajustement des points de passage a été installé en mise à jour et TripFlow a été vérifié au premier plan sur le téléphone déverrouillé. Le contrôle visuel des tuiles dans le pack reste à faire.

### Gestes, pictogrammes et liens du Programme

- Les points de passage reprennent le style des activités avec des jumelles. Les activités affichent une grande roue et les trajets un pictogramme selon la locomotion. Les mentions « Trajet » et « Activité » et les commandes Monter et Descendre ont été retirées des tuiles.
- Un toucher replie ou déplie la tuile. Les activités et points de passage ouvrent le repère avec « Voir sur la carte ». Un trajet conserve ses boutons d’itinéraire et de GPX. La description est accessible dans la tuile dépliée, avec une fenêtre « Liens utiles » pour les sites et les documents.
- « Ignorer » est dans le menu d’appui long. L’état ignoré atténue la tuile et se propage aux étapes non terminées du trajet. « Terminer » est accessible pendant l’exécution.
- `assembleDebug` et `testDebugUnitTest` réussis, avec 38 tests. Le test ajouté vérifie la propagation de l’état ignoré et la préservation des étapes achevées ou indépendantes. Le contrôle visuel de cette version sur téléphone reste à faire.
- Cette version a été installée en mise à jour par ADB Wi-Fi sur le Vivo V2413. TripFlow a été lancé et sa fenêtre était au premier plan sur le téléphone déverrouillé.

### Détection des visites et points de passage

- Les activités et points de passage n’affichent plus « Commencer ». Lorsqu’une visite est détectée, l’activité affiche « Fait » et le point de passage « Passé ». La tuile et le texte sont atténués et le titre est barré. Les trajets conservent leurs commandes de suivi.
- Le suivi volontaire dans Programme utilise la position précise tant que l’écran reste au premier plan. La détection prend deux relevés à 100 m ou moins puis deux à 200 m ou plus. Elle concerne les étapes avec coordonnées de la journée sélectionnée, indépendantes ou rattachées au trajet actif. Les détections sont enregistrées localement. Un point dépassé sur le GPX seul ne suffit plus à changer son état.
- `assembleDebug` et `testDebugUnitTest` réussis. 40 tests unitaires couvrent notamment les relevés intermédiaires et les étapes non admissibles. Vérifier les seuils et le rendu sur le Vivo lors d’un déplacement réel.

### Lancement des trajets

- « Lancer » passe le trajet en cours et propose le GPX et l’itinéraire vers la destination selon les données disponibles. « Ouvrir l’itinéraire » ouvre la même fenêtre sans changer le suivi du trajet. Les choix réutilisent les sélecteurs Android.
- Si Android a déjà accordé la localisation précise, le suivi démarre avec un trajet itinérant. Sinon, le bouton d’activation GPS permet de demander cette autorisation séparément.
- `assembleDebug` et `testDebugUnitTest` réussis. Le menu et le passage en cours restent à vérifier sur le Vivo.
- La version avec « Lancer » et « Ouvrir l’itinéraire » a été installée en mise à jour par ADB Wi-Fi sur le Vivo V2413 et TripFlow a été vérifié au premier plan.

### Repères et titres du Programme

- Les tuiles ignorées gardent leur état « Ignorée » et affichent leur titre grisé et barré. Les activités utilisent des repères ronds et les points de passage des losanges sur la ligne de progression, y compris dans les trajets dépliés.
- `assembleDebug` et `testDebugUnitTest` réussis. Le contrôle visuel des repères sur le Vivo reste à faire.
- Cette version a été installée en mise à jour sur le Vivo V2413 par ADB Wi-Fi. TripFlow a été lancé et sa fenêtre était au premier plan sur le téléphone déverrouillé.

### Rail principal, types de tuiles et journée en cours

- Les repères ronds des activités et les losanges des points de passage sont alignés sur le rail principal avec ceux des trajets. Les tuiles imbriquées restent légèrement en retrait et se replient avec le trajet.
- Le format `.trip` v2 accepte les types `pause` et `lodging` et leur associe des pictogrammes dédiés. Le pack Normandie contient neuf pauses et trois hébergements. Son nouvel identifiant permet l’import à côté du pack précédent.
- Le démarrage d’un trajet met en pause le trajet précédent, y compris si un autre jour ou voyage était en cours. Room enregistre ce changement dans une transaction. La journée du trajet actif est signalée. À l’ouverture et au premier retour au premier plan après un changement de date, la journée correspondant à la date locale du voyage est sélectionnée si elle existe.
- Le suivi GPS démarre pour le trajet en cours dans Programme lorsque la localisation précise est autorisée. Il suit toujours le trajet actif lorsqu’on consulte une autre journée et s’arrête quand aucun trajet n’est en cours. Android conserve la gestion de l’autorisation. Le suivi reste limité au premier plan.
- Le bouton « Réinitialiser la journée », en bas de Programme, remet les étapes à venir après confirmation et conserve les ajouts, modifications et suppressions des tuiles.
- `assembleDebug`, `testDebugUnitTest` et `assembleDebugAndroidTest` réussis. 40 tests unitaires sont passés, dont l’import du pack enrichi. Le test instrumenté de la transaction a été compilé. Son exécution et le contrôle visuel sur le Vivo restent à faire.
- L’APK a été installé en mise à jour par ADB Wi-Fi sur le Vivo V2413. TripFlow s’est affiché au premier plan sur le téléphone déverrouillé.

### Regroupement visuel des trajets

- Le fond du trajet déplié englobe à nouveau les activités et points de passage qui lui sont associés. Leurs tuiles sont en retrait dans ce cadre et leurs repères ronds ou en losange restent alignés sur le rail principal.
- `assembleDebug` et `testDebugUnitTest` réussis. Le contrôle visuel de ce correctif sur le Vivo reste à faire.
- Le correctif a été installé en mise à jour sur le Vivo V2413 par ADB Wi-Fi. TripFlow a été vérifié au premier plan sur le téléphone déverrouillé.
- À la suite du retour visuel, l’en-tête du trajet déplié perd son fond et son ombre propres. Une seule carte à contour entoure l’en-tête et les étapes en retrait, avec les repères sur le rail à gauche. `assembleDebug` et `testDebugUnitTest` réussis avec 40 tests. Le correctif a été installé après le choix « Lancer sur mon téléphone » dans le chat. TripFlow était au premier plan sur le Vivo. Le contrôle visuel dans le pack reste à faire.
- Trois propositions de refonte et de transitions entre journées ont été présentées pour validation avant leur mise en œuvre.

### Carnet côtier dans Programme

- Le visuel A a été retenu. Programme affiche un bandeau photo plus haut pour les voyages illustrés, des titres de trajet à empattements et des cadres vert côtier. Les tuiles, commandes, données du voyage et états de progression existants sont conservés. Le chevron et le toucher de la carte utilisent la même commande de repli.
- `assembleDebug` et `testDebugUnitTest` réussis. Vérifier le contraste et le rendu sur le Vivo, avec et sans photo. Les transitions entre journées restent au stade de proposition.
- Le visuel A a été installé en mise à jour par ADB Wi-Fi. TripFlow a été vérifié au premier plan sur le Vivo V2413 déverrouillé. Le bouton proposé dans le chat n’était pas visible sur le mobile.
- Après le retour sur la maquette, Programme affiche la photo pleine largeur derrière le titre, le sélecteur et la commande de démarrage. Le résumé est compact et les photos des étapes passent à gauche du titre si la largeur et la taille de texte le permettent. Un fondu avec léger déplacement de 300 ms se joue à l’entrée dans Programme et au changement de journée.
- Lancer un trajet termine l’ancien trajet actif au lieu de le mettre en pause. Le changement est atomique entre journées ou voyages et préserve le statut des étapes enfants. Les anciennes activités lancées, quand elles existent, restent gérées séparément.
- `assembleDebug`, `testDebugUnitTest` et `assembleDebugAndroidTest` réussis. 41 tests unitaires sont passés. Le test instrumenté d’enchaînement entre voyages a été compilé. Le visuel, le fondu et le scénario instrumenté restent à vérifier sur appareil.
- La version avec le bandeau pleine largeur, le fondu et la fin automatique du trajet précédent a été installée par ADB Wi-Fi. TripFlow a été vérifié au premier plan sur le Vivo V2413 déverrouillé.

### Édition détaillée, cascade et bilan séparé

- « Modifier » présente les champs de la tuile selon son type. Le formulaire gère notamment les lieux et coordonnées, le départ et la destination, le rattachement au trajet, le seuil d’alerte, la photo du pack et les actions, liens et documents. « Annuler » abandonne le brouillon. Une entrée invalide bloque la validation et une erreur d’enregistrement laisse le formulaire ouvert. Les références aux fichiers sont vérifiées dans le pack.
- Les données du formulaire restent locales. Les anciens enregistrements restent lisibles. Le plugin de sérialisation Kotlin a été activé à la version Kotlin déjà utilisée pour générer les sérialiseurs absents dans la version précédente.
- Les tuiles apparaissent successivement à l’ouverture de Programme et en changeant de jour. Le fondu a été retiré. Le bilan distingue les activités et points de passage faits des trajets terminés.
- `assembleDebug` et `testDebugUnitTest` réussis. 42 tests unitaires sont passés, dont la lecture des anciennes modifications, la persistance des nouveaux champs et la validation des chemins et des coordonnées. Le formulaire et l’animation restent à vérifier sur le Vivo.
- La version a été installée en mise à jour par ADB Wi-Fi sur le Vivo V2413. TripFlow a été vérifié au premier plan sur le téléphone déverrouillé.

### Photo de couverture et recherche depuis les pauses

- Programme affiche les tuiles sans animation. La photo de couverture est décodée et conservée au niveau du voyage affiché, hors de la composition qui change avec la journée.
- Les tuiles Pause proposent « À proximité », avec les recherches Restaurant, Boulangerie et Supermarché via le service cartographique existant. Le lieu de la pause est utilisé lorsqu’il est renseigné.
- `assembleDebug` et `testDebugUnitTest` réussis. 42 tests unitaires sont passés.
- Essai sur PC autorisé. Le profil Android existant échouait au démarrage sur le fournisseur de réglages Android. Un profil de test API 37 isolé dans le projet a démarré. L’APK y a été installé et le pack Normandie importé via le sélecteur. Le passage du jour 1 au jour 2 a été vérifié. La zone échantillonnée de la couverture est identique sur les deux captures. Le menu de la pause en pays de Caux affiche les trois choix. Le contenu des résultats cartographiques externes reste à vérifier.
- Le même APK a ensuite été installé en mise à jour sur le Vivo V2413 après le choix dans le chat. TripFlow a été vérifié au premier plan sur le téléphone déverrouillé.

### Glissement court entre les journées

- L’utilisateur a choisi la première proposition. Les tuiles glissent de 20 dp pendant 210 ms dans le sens du changement de journée. La photo, le sélecteur et le résumé restent fixes. La première ouverture affiche les tuiles directement.
- `assembleDebug` et `testDebugUnitTest` réussis. L’APK a été installé dans l’émulateur API 37 déjà ouvert. Le passage du jour 1 au jour 2 et le retour ont été vérifiés avec le pack Normandie, avec une capture vidéo de l’aller-retour. L’essai sur le Vivo reste à faire.
- Le même APK a été installé en mise à jour sur le Vivo V2413. TripFlow a été vérifié au premier plan sur le téléphone déverrouillé.

### Carnet éditorial pour Programme

- La direction A a été intégrée. La photo du pack se fond dans le fond de l’écran, le titre est en italique à empattements, le bilan tient en deux compteurs et les cartes sont allégées. « Lancer la journée » se trouve après le bilan. Les trajets continuent d’englober leurs étapes avec des repères sur le rail principal. Leurs notes se déplient depuis « Détails du trajet ».
- `assembleDebug` et `testDebugUnitTest` réussis, avec 42 tests. L’APK a été installé sur l’émulateur API 37 déjà ouvert. Le rendu avec le pack Normandie, l’affichage des étapes et l’ouverture des détails du trajet ont été vérifiés. Deux captures réelles de Programme ont été conservées. Le rendu sur le Vivo reste à vérifier.
- Le même APK a été installé en mise à jour sur le Vivo V2413. TripFlow a été vérifié au premier plan sur le téléphone déverrouillé.

### Tuiles et bilan du Carnet éditorial

- Les trajets ont un cadre teinté qui englobe leurs étapes. Les étapes sont en retrait dans leurs propres tuiles bordées et leurs repères restent sur la ligne principale. Les tuiles s’ouvrent repliées par défaut, sauf le trajet en cours.
- Le bilan encadré rassemble la distance, les commandes de suivi et des barres séparées pour les étapes et les trajets. Si la première tuile est un trajet, « Lancer la journée » démarre ce trajet et affiche les mêmes choix d’itinéraire que son bouton « Lancer ».
- Version 1.0 (build 1) debug compilée avec `assembleDebug`. Les 42 tests de `testDebugUnitTest` passent. Sur l’émulateur API 37 avec le pack Normandie, le bilan, le dialogue d’itinéraire à destination, l’état en cours et le dépliage au retour sur la journée ont été vérifiés. La variante GPX du dialogue et l’essai sur le Vivo restent à vérifier.
- Après confirmation, cette version a été installée sur le Vivo V2413 et TripFlow a été vérifié au premier plan.

### Cadence adaptative du suivi GPS

- Version 1.0 (build 1). Programme attend 12 secondes entre deux demandes de position lorsque les lieux à détecter et les zones d’alerte GPX sont éloignés. L’attente revient à 3 secondes à 1,5 km ou moins d’un lieu à détecter ou de l’entrée de la zone d’alerte, ainsi qu’en cas de position indisponible. Le suivi reste lié à l’écran Programme au premier plan.
- `assembleDebug` et `testDebugUnitTest` réussis. 44 tests unitaires passent, dont deux nouveaux tests de cadence couvrant le seuil, les alertes proches, l’absence d’étape et la perte de position. Le gain de batterie et la ponctualité des alertes restent à mesurer sur un trajet réel avec le Vivo.

### Rappels de passage selon le moyen de locomotion

- Version 1.0 (build 1). Sur un trajet GPX en cours, les distances par défaut des rappels sont de 100 m à pied, 200 m à vélo, 1 500 m à moto et 2 000 m en voiture. Un seuil explicite dans le pack reste prioritaire. La distance effective s’affiche dans les détails du point de passage et la cadence GPS accélère à l’approche de la zone de rappel.
- `assembleDebug` et `testDebugUnitTest` réussis. 46 tests passent, dont deux nouveaux tests couvrant les quatre modes, les seuils explicites et l’absence de rappel par défaut hors point de passage. Un essai réel du rappel sur le Vivo reste à faire.

### Harmonisation des onglets et recherches des pauses

- Version 1.0 (build 1). Programme, Autour de moi et Informations partagent le bandeau photo et sa typographie. Autour de moi et Informations reprennent les cartes claires à contour fin, avec un fond teinté pour le point de départ et le voyage actif.
- Les tuiles pause masquent les anciens raccourcis Boulangeries et Restaurants. Le menu « À proximité » propose Restaurant, Boulangerie et Supermarché, et les liens utiles restent accessibles.
- `assembleDebug` et `testDebugUnitTest` réussis, avec 46 tests. Sur l’émulateur API 37, les deux onglets ont été ouverts et leurs captures inspectées. Sur la pause du pack Normandie, l’absence des raccourcis redondants, le bouton Liens utiles et les trois choix du menu À proximité ont été vérifiés. La version a été installée sur le Vivo V2413 et TripFlow a été vérifié au premier plan.

### Modification de la journée

- Version 1.0 (build 1). « Modifier la journée » remplace les deux raccourcis d’ajout de Programme. En mode modification, toucher une tuile la sélectionne et affiche les flèches. Un trajet sélectionné se replie et se déplace avec toutes ses étapes. Une étape peut changer de rang, entrer dans un trajet ou en sortir à la limite du groupe, y compris entre deux trajets consécutifs.
- « Ajouter une tuile » demande le type et le titre, puis place la tuile en fin de journée. « Fin des modifications » rétablit Programme. L’ordre et les rattachements sont enregistrés au fil des actions avec les modifications locales existantes. Aucun changement de schéma Room. Le rattachement automatique par horaire reste utilisé tant qu’une étape n’a pas été détachée explicitement.
- `assembleDebug` et `testDebugUnitTest` réussis, avec 51 tests. Les tests couvrent les trajets consécutifs, la permutation et le déplacement en groupe, la restauration d’un détachement et la création par type. Sur l’émulateur API 37, la sortie d’une étape de son trajet, la création d’une activité, la sortie du mode édition et la présence de l’activité après redémarrage ont été vérifiées. La version a été installée sur le Vivo V2413 et TripFlow a été vérifié au premier plan.

### Export du pack depuis Informations

- Version 1.0 (build 1). Le bouton « Exporter un fichier .trip », à fond sauge clair et bordure verte, se trouve sous « Importer un fichier .trip ». Il enregistre le pack importé actif dans un emplacement choisi via Android. Les fichiers d’origine sont conservés dans le ZIP, y compris les images, les documents et les GPX. Les retouches locales et la progression ne font pas partie de cette exportation. Le voyage de démonstration intégré ne fournit pas de pack exportable.
- `assembleDebug` et `testDebugUnitTest` réussis, avec 52 tests. Le test d’aller-retour vérifie que le pack exporté se réimporte et restitue tous ses fichiers à l’identique. Sur l’émulateur API 37, le bouton, le nom avec extension .trip, l’enregistrement du pack Normandie et le contenu du fichier produit ont été vérifiés. L’installation sur le Vivo reste à faire.

### Onglets Informations et Paramètres

- Version 1.0 (build 1). Les quatre onglets sont Programme, Autour de moi, Informations et Paramètres. Paramètres utilise une roue dentée. La bibliothèque affiche les voyages importés avant le voyage de démonstration. La suppression est à droite et la réinitialisation du voyage actif à gauche, avec confirmation.
- La réinitialisation remet à venir toutes les journées du voyage actif par une opération Room transactionnelle. Elle conserve les tuiles, leur ordre et leurs modifications et ne touche pas aux autres voyages. La gestion des notifications reprend les réglages de rappels. Les thèmes clair, sombre et système sont mémorisés, avec conservation du choix précédent si présent.
- Informations présente un résumé consultable dans l’application hors ligne pour chaque journée, les GPX et les liens et documents des tuiles de tout le voyage. Les données reflètent les modifications locales et les informations complémentaires du pack restent accessibles. Les sites externes peuvent nécessiter une connexion.
- `assembleDebug`, `testDebugUnitTest` et `assembleDebugAndroidTest` réussis. 52 tests unitaires et 3 tests Room sur l’émulateur réussis. Le résumé Normandie, les listes de GPX et de liens, les actions de la bibliothèque, la confirmation et la sélection du thème sombre ont été vérifiés sur l’émulateur API 37. Cette version a été installée sur le Vivo V2413 et TripFlow a été vérifié au premier plan.

### Boutons des tuiles pause

- Version 1.0 (build 1). « Voir sur la carte » et « À proximité » sont sur la même ligne dans les tuiles pause lorsque la largeur disponible le permet. Les boutons reviennent à la ligne si nécessaire pour rester lisibles.
- `assembleDebug` et `testDebugUnitTest` réussis, avec 52 tests. L’alignement a été vérifié sur la tuile « Déjeuner et pause » du pack Normandie, sur l’émulateur API 37. Installation sur le Vivo en attente.

### Couverture partagée entre les onglets

- Version 1.0 (build 1). La couverture du voyage actif est décodée au niveau de l’application et partagée entre Programme, Autour de moi, Informations et Paramètres. Changer d’onglet ou de journée conserve la même image. Changer de voyage charge sa propre couverture, avec le visuel de remplacement habituel si nécessaire.
- `assembleDebug` et `testDebugUnitTest` réussis, avec 52 tests. La couverture du pack Normandie a été comparée sur des captures prises 180 ms après chaque changement d’onglet et au retour dans Programme. La région testée est identique sur les cinq captures. La version a été installée sur le Vivo V2413 et TripFlow a été vérifié au premier plan.

### Contraste de l’onglet actif

- Version 1.0 (build 1). Dans la barre de navigation, la pastille de l’onglet actif utilise la couleur des icônes inactives. Son pictogramme reprend la couleur de fond de la barre. Les couleurs du thème clair ou sombre sont utilisées.
- `assembleDebug` et `testDebugUnitTest` réussis, avec 52 tests. Les couleurs de l’onglet actif ont été vérifiées sur une capture en thème clair dans l’émulateur API 37. La version a été installée sur le Vivo V2413 et TripFlow a été vérifié au premier plan.

### Pictogrammes Pause et Activité

- Version 1.0 (build 1). Les tuiles Pause utilisent la tasse A et les tuiles Activité le fanion C. Les deux pictogrammes reprennent le trait et la couleur des autres icônes de Programme.
- `assembleDebug` et `testDebugUnitTest` réussis, avec 52 tests. Les deux pictogrammes ont été contrôlés dans les tuiles de Programme sur l’émulateur API 37. La version a été installée sur le Vivo V2413 et TripFlow a été vérifié au premier plan.

### Refonte Autour de moi, choix du point de départ

- Version 1.0 (build 1). Sélecteur Ma position, Un lieu de la journée ou Une adresse. L’adresse de la position est résolue via le géocodeur Android et affichée dans un champ désactivé, avec les coordonnées comme repli. La liste de lieux utilise la journée en cours ou, si aucune n’est lancée, la journée affichée dans Programme. La saisie manuelle permet une résolution et conserve le texte pour la recherche externe si le géocodeur ne répond pas.
- Les modes Préenregistrés et Recherche partagent les catégories du pack. Préenregistrés conserve sa liste hors ligne. Recherche utilise pour cette version le sélecteur d’application cartographique existant. La carte et la recherche Google intégrées attendent la validation du budget et un projet Google Cloud configuré.
- `assembleDebug` et `testDebugUnitTest` réussis, avec 52 tests. Sur l’émulateur API 37, le champ GPS désactivé, la liste des lieux de la journée Normandie, les sélecteurs et le champ manuel ont été contrôlés. L’obtention d’une adresse GPS réelle et la navigation externe à partir d’une adresse saisie restent à vérifier sur un téléphone.

### Google Maps et Places dans Autour de moi

- Version 1.0 (build 1). Google Maps est intégré dans Autour de moi et se centre sur l’origine géolocalisée. Les repères préenregistrés ouvrent une fiche locale. En mode Recherche, un appui déclenche la recherche Google pour l’origine et la catégorie choisies, puis les repères ouvrent une fiche Places UI Kit. Pour les résultats Places, seules les coordonnées et les identifiants sont utilisés sur la carte.
- La clé est lue depuis `TRIPFLOW_GOOGLE_MAPS_KEY` dans `local.properties`, ignoré par Git. Sans clé, les lieux préenregistrés et la recherche externe restent accessibles. Places 5.3.0 a été retenu après échec de Places 6.1.0 avec le compilateur Kotlin existant. Les versions Kotlin, minSdk et targetSdk ont été conservées.
- `assembleDebug` et `testDebugUnitTest` réussis, avec 52 tests. Le repli sans clé a été vérifié sur l’émulateur API 37. D8 signale un avertissement dans le composant de consultation de photos du SDK Places. Le chargement de la carte, les résultats Google et les fiches restent à valider avec la clé réelle après configuration locale.
- La version sans clé a été installée sur le Vivo V2413 et TripFlow a été vérifié au premier plan.

### Corrections terrain du suivi de trajet

- Les intents GPX de lecture et de partage demandent une tâche externe distincte. Un trajet peut définir son propre mode de locomotion dans l’éditeur ou avec `roadMode` dans le pack. Le mode explicite du trajet prime sur celui de l’action de navigation, puis sur celui du voyage.
- Les distances automatiques restent de 100 m à pied, 200 m à vélo, 1 500 m à moto et 2 000 m en voiture, avec priorité à la distance explicitement définie sur un point de passage. Un nouveau réglage global permet d’imposer une distance pour les alertes sur trajet et réévalue le dernier point GPS exploitable immédiatement. Le rayon des lieux à proximité conserve son propre réglage.
- Le suivi partagé alimente le marqueur de timeline et le kilométrage à partir de la distance projetée sur le GPX. Le marqueur suit l’icône du trajet et s’adapte aux groupes repliés ou dépliés. Environ 60 secondes de positions stables déclenchent un arrêt temporaire. Deux mesures éloignées du point d’arrêt permettent la reprise. Un arrêt proche d’une étape est identifié séparément. Les positions GPS imprécises ou dupliquées sont écartées pour la détection.
- La destination est confirmée avec deux positions fiables dans les 60 m et, si une trace existe, à la fin de son parcours. Le service Android de localisation démarre depuis l’application visible et maintient environ 12 secondes entre demandes, y compris derrière une autre application. Il s’arrête à la fin du trajet ou à la fermeture de TripFlow. Un refus de démarrer le service laisse le suivi fonctionner à l’écran.
- Compilation finale et 56 tests unitaires réussis. L’émulateur API 37 a confirmé le service actif derrière Paramètres Android et la fin d’un trajet à Fécamp avec des positions simulées sur une compilation intermédiaire. Restent à valider sur le Vivo, le retour depuis les récents après ouverture dans 68 Degrés, les alertes et les arrêts réels, la lisibilité du marqueur et l’autonomie.

### Paramètres par voyage et aperçus hors ligne

- Version 1.0 (build 1). Les réglages de rappel sont maintenant distincts par mode de locomotion et s’appliquent au suivi en cours. Les dates peuvent être modifiées pour une journée seule ou décalées pour les journées suivantes. Deux journées peuvent partager une date et conservent chacune leur avancement.
- Le nom et la couverture sont personnalisables dans Paramètres du voyage actif. Le nom, la couverture et les dates modifiés sont stockés sur l’appareil. L’export reprend le contenu du pack d’origine.
- Informations montre le tracé de la journée en cours et un aperçu de chaque GPX. Le résumé hors ligne s’ouvre sur une page dédiée, avec un aperçu des trajets de la journée consultée. Les GPX sont dessinés localement. Un trait pointillé relie le départ et l’arrivée lorsque les deux sont connus et qu’aucune trace n’est disponible.
- Retour ferme le résumé et retrouve la liste dans Informations. Depuis les autres onglets, Retour ouvre Programme. Un double appui rapproché dans Programme déclenche une confirmation de sortie.
- Le pack TripFlow-demonstration-complete.trip couvre quatre journées et huit trajets, avec les quatre modes de locomotion et des liaisons avec ou sans GPX.
- La compilation assembleDebug et les 59 tests de testDebugUnitTest ont réussi. L’émulateur a confirmé l’import, le doublon de date, le renommage, la copie locale de la couverture, les aperçus dans Informations et le résumé, et la navigation Retour. La version finale reste à essayer sur le Vivo, ainsi que les rappels et le suivi en conditions réelles.
- La version finale a été installée avec mise à jour sur le Vivo V2413 et TripFlow a été vérifié au premier plan. Les essais terrain restent à faire.

### Fonds de carte des aperçus de trajet

- Version 1.0 (build 1). OpenStreetMap est disponible à la demande dans le parcours de la journée, le résumé hors ligne, les miniatures GPX et les détails des tuiles trajet dans Programme. La projection Web Mercator aligne la trace ou la liaison pointillée sur la carte, y compris au passage de l’antiméridien.
- Les requêtes servent uniquement l’aperçu ouvert et respectent le cache HTTP. Le fond de carte comporte son attribution. Sans fond disponible, le dessin du parcours reste consultable. Le téléchargement de cartes hors ligne n’est pas proposé.
- `assembleDebug` et `testDebugUnitTest` réussis, avec 61 tests. Sur l’émulateur API 37, le fond OpenStreetMap s’est chargé dans Informations et dans les détails d’une tuile de Programme. Le résumé a affiché le repli et le bouton Réessayer lorsque le réseau était coupé. La présentation sur le Vivo reste à valider.

### Carte interactive en tête d’Autour de moi

- Version 1.0 (build 1). Carte OpenStreetMap sous le bandeau, déplaçable au doigt avec boutons de zoom, repère GPS bleu et recentrage. La localisation est demandée à l’entrée si l’autorisation était déjà accordée, ou via le bouton de la carte. Le chargement des nouvelles tuiles attend la fin du geste et utilise le cache HTTP.
- L’organisation du choix d’origine, du mode de recherche et des catégories reste en attente de validation de la proposition.
- `assembleDebug` et `testDebugUnitTest` réussis, avec 61 tests. Le chargement, le repère à partir d’une position simulée, le déplacement de la carte et le recentrage ont été contrôlés sur l’émulateur API 37. Le GPS et la manipulation sur le Vivo restent à vérifier.

### Suivi GPS et calcul ponctuel dans Programme

- Version 1.0 (build 1). Le récapitulatif des journées avec trajet affiche le statut GPS et un interrupteur dont le choix est conservé sur l’appareil. Désactiver le suivi arrête le service de localisation et les alertes GPS sur trajet, avec conservation du dernier avancement affiché.
- Quand le suivi automatique est coupé, le calcul ponctuel demande une position précise et la projette sur le GPX du trajet en cours. Il actualise le kilométrage et le marqueur, sans terminer le trajet ni valider une étape. Si le kilométrage global est indisponible, la distance du trajet est affichée. Les cas sans GPX, hors trace et sans position ont un message dédié.
- Le README GitHub présente les fonctionnalités, les packs d’exemple, les limites hors ligne et la compilation locale.
- `assembleDebug` et les 61 tests de `testDebugUnitTest` ont réussi. L’émulateur API 37 a confirmé le passage de 0 à 13,9 km sur une journée de 48 km sans service GPS, puis le démarrage et l’arrêt du service par l’interrupteur. L’APK a été installé et ouvert au premier plan sur le Vivo V2413. Le calcul à partir du GPS réel reste à vérifier.

### Chargement et cache des fonds de carte

- Version 1.0 (build 1). Les fonds OpenStreetMap se chargent automatiquement quand l’aperçu est visible. Le cache HTTP local partagé de 24 Mio réutilise les tuiles valides, y compris sans réseau si elles sont encore présentes. Seules les tuiles des aperçus visibles sont demandées. Le tracé reste affiché en cas de tuiles manquantes.
- `assembleDebug` et les 61 tests de `testDebugUnitTest` ont réussi. L’émulateur API 37 a confirmé le chargement automatique dans Informations puis la réutilisation de la carte après redémarrage de TripFlow en mode avion. Le contrôle sur le Vivo reste à faire.
- La version avec chargement automatique des fonds de carte a été installée sur le Vivo V2413 et TripFlow a été vérifié au premier plan.

### Filtres compacts dans Autour de moi

- Version 1.0 (build 1). Sous la carte, le menu Autour de choisit la position GPS, un lieu de la journée ou une adresse. L’adresse GPS est affichée comme texte, le lieu se choisit dans la liste de la journée et le champ apparaît en mode Adresse. Le bouton de recentrage sur la carte reste disponible.
- Le sélecteur Lieux du voyage / Rechercher précède le filtre Catégorie. Le panneau affiche Toutes en premier, puis les catégories du pack par ordre alphabétique, avec pictogrammes et coche sur la sélection. La recherche reste sous les filtres.
- `assembleDebug` et les 61 tests de `testDebugUnitTest` ont réussi. L’émulateur API 37 a confirmé le choix Boulangeries, le panneau trié, la sélection d’un lieu de la journée, l’apparition du champ d’adresse et le repli de recherche vers une application externe. La recherche Google avec clé et le rendu sur le Vivo restent à vérifier.
- La version avec les filtres compacts a été installée sur le Vivo V2413 et TripFlow a été vérifié au premier plan.

### Rayon de proximité et recherche externe

- Version 1.0 (build 1). Le mode Lieux du voyage devient Préenregistrés. Sans Google configuré, le mode Rechercher affiche un bouton tonal pleine largeur « Recherche dans une autre application » directement sous les filtres.
- Le rayon de recherche est réglable sur place à 1, 2, 5, 10 ou 20 km, avec 5 km par défaut. Le réglage est conservé sur l’appareil. Il filtre les lieux géolocalisés préenregistrés et la recherche Google intégrée. Une application externe garde ses propres réglages de distance.
- `assembleDebug` et les 61 tests de `testDebugUnitTest` ont réussi. L’émulateur API 37 a confirmé le rayon initial de 5 km, le passage de deux lieux à 20 km à zéro lieu à 1 km et l’affichage du seul bouton de recherche externe. Le rendu sur le Vivo et la recherche Google avec clé restent à vérifier.

### Fin de journée au GPS et couverture fixe au défilement

- Version 1.0 (build 1). La dernière tuile principale non ignorée fixe la fin de journée. Un trajet final réutilise la détection d’arrivée existante. Si une activité, une pause ou un logement géolocalisé suit les trajets, le GPS attend son arrivée après le dernier trajet terminé. Deux positions fiables dans les 60 m valident l’arrivée. Les autres étapes gardent leur avancement. Le suivi automatique et les coordonnées sont nécessaires pour une fin GPS.
- Le réglage de vitesse moyenne et les heures estimées associées ont été retirés. Les horaires du voyage et les distances existantes restent affichés. La nouvelle présentation du récapitulatif et la méthode de distance sans GPX restent à valider.
- La photo reste ancrée pendant que le contenu remonte et la recouvre progressivement dans les quatre onglets qui partagent le bandeau.
- `assembleDebug` et les 62 tests de `testDebugUnitTest` ont réussi. L’émulateur API 37 a confirmé qu’un trajet sans GPX se termine et que le GPS attend le logement qui suit, puis que le statut devient Journée terminée et que le service s’arrête à l’arrivée au logement. Sur Programme, les captures avant et après un défilement de 89 px ont confirmé que les détails de la photo restent à la même position. Le rendu sur le Vivo et l’arrivée en conditions réelles restent à vérifier.

### Bandeau de journée et cumul des distances

- Version 1.0 (build 1). Programme affiche un bandeau vert pâle pour la journée en cours ou terminée. En cours de trajet, le bandeau indique le nom et le pictogramme du trajet actif. Les compteurs Étapes et Trajets restent côte à côte, et les commandes GPS se trouvent en bas du récapitulatif.
- Le cumul utilise les distances des trajets terminés et l’avancement GPS sur la trace active. La longueur GPX est prioritaire. Sans GPX, une distance prévue peut être renseignée dans l’éditeur en kilomètres ou dans le pack avec `distanceMeters`. Les trajets ignorés sont exclus du cumul et les distances manquantes sont comptées séparément. Les anciens packs restent importables.
- `assembleDebug` et les 64 tests de `testDebugUnitTest` ont réussi. L’émulateur API 37 a confirmé l’import du pack de test, le nom du trajet actif dans le bandeau et le passage de 0 à 2,5 km comptabilisés après avoir terminé le trajet sans GPX avec suivi coupé. Le second trajet est resté signalé sans distance. Le rendu sur le Vivo et le cumul en déplacement réel restent à vérifier.
- La version avec le bandeau de journée et le cumul des distances a été installée sur le Vivo V2413 et TripFlow a été vérifié au premier plan.

### Commandes de journée et fin manuelle d’une tuile

- Version 1.0 (build 1). Le bouton Lancer la journée occupe la place du statut dans le récapitulatif. Le statut Journée en cours ouvre les actions Mettre en pause et Terminer. Le statut Journée en pause ouvre une confirmation de reprise. La pause suspend le suivi GPS et conserve l’avancement. La fin manuelle clôt la journée et conserve les étapes déjà réalisées.
- Pour démarrer une autre journée du même voyage, TripFlow demande de terminer ou de réinitialiser celle qui est ouverte. La résolution et le lancement sont enregistrés dans la même transaction Room. Le menu d’appui long permet aussi de terminer manuellement une tuile à venir, en cours ou en pause.
- `assembleDebug` et les 66 tests de `testDebugUnitTest` ont réussi. L’émulateur API 37 a confirmé la pause et la reprise avec maintien du cumul, les deux choix de changement de journée et la validation manuelle d’une tuile à venir. Le rendu et le suivi pendant une pause réelle restent à vérifier sur le Vivo.
- La version avec les commandes de journée et la fin manuelle de tuile a été installée sur le Vivo V2413 et TripFlow a été vérifié au premier plan.

### Clôture de toutes les tuiles et bandeau de pause

- Version 1.0 (build 1). La clôture manuelle ou automatique passe toutes les tuiles visibles, y compris les tuiles ignorées, à Terminé. Les anciennes journées clôturées sont mises à niveau à leur chargement. Le statut de journée et les tuiles sont enregistrés ensemble dans Room. Le bandeau Journée en pause utilise la palette jaune orangé du thème.
- `assembleDebug` et les 67 tests de `testDebugUnitTest` ont réussi. L’émulateur API 37 a confirmé la mise à niveau d’une journée clôturée, la couleur de pause et le passage à 9 étapes sur 9 et 2 trajets sur 2 après une clôture manuelle. Le rendu sur le Vivo reste à vérifier.
- La version avec la clôture de toutes les tuiles et le bandeau de pause jaune orangé a été installée sur le Vivo V2413 et TripFlow a été vérifié au premier plan.

### Rappel à l’heure d’arrivée et guide de création des packs

- Version 1.0 (build 1). Pour la journée en cours, TripFlow propose de terminer la journée à l’heure locale de la dernière tuile non ignorée. L’heure de fin est utilisée pour un trajet et l’heure de début pour un lieu, avec un repli sur sa fin. Le rappel utilise le planificateur Android et s’affiche si les notifications sont activées et autorisées. Toucher la notification ouvre une confirmation. Les rappels pour une journée en pause ou terminée sont écartés.
- Le README décrit la gestion des journées et les rappels. Le prompt de génération explique le format v2, donne un exemple autonome et liste les vérifications à faire avant de livrer un pack.
- `assembleDebug` et les 69 tests de `testDebugUnitTest` ont réussi. L’émulateur API 37 a confirmé l’affichage du rappel pour une heure d’arrivée déjà atteinte, l’ouverture du dialogue depuis le volet Android et la clôture après confirmation. Le déclenchement avec l’écran éteint sur le Vivo reste à vérifier.

### Prompt de génération détaillé

- Le guide de création des packs v2 détaille les champs du voyage, les modes de locomotion et de navigation, les cinq types de tuiles, les dix actions, les pièces jointes, le GPX, les rappels et les lieux préenregistrés. Il contient deux exemples autonomes, Roadtrip et Planning.
- L’importeur compilé a accepté les deux archives reconstruites directement depuis le prompt. `assembleDebug` et `testDebugUnitTest` sont passés avec les tâches à jour. La modification concerne la documentation.

### Premier lancement et accueil personnalisé

- Version 1.0 (build 1). Le voyage de démonstration intégré a été retiré. Sans voyage importé, TripFlow ouvre Paramètres, grise les autres onglets et demande d’importer un voyage si l’on touche un onglet bloqué. S’il reste un voyage après une suppression, la bibliothèque en active un.
- Le champ `welcomeMessage` d’un pack v2 accepte jusqu’à 2 000 caractères. À l’import, il affiche une fenêtre de bienvenue avec confettis et un bouton Accéder au voyage qui ouvre Programme. Un pack ordinaire affiche simplement Import réussi dans Paramètres. Le schéma, le README et le prompt de génération expliquent ce champ.
- `assembleDebug` et les 70 tests de `testDebugUnitTest` ont réussi. L’émulateur API 37 a confirmé l’écran sans voyage, le message lors d’un appui sur Programme, l’affichage du texte de Noël à deux lignes, l’accès à Programme et l’import ordinaire sans fenêtre. Le rendu de l’animation sur le Vivo reste à vérifier.
- La version avec accueil personnalisé à l’import a été installée sur le Vivo V2413 et TripFlow a été vérifié au premier plan.
- Le prompt de génération montre un Roadtrip avec le message de Noël et un Planning sans accueil personnalisé. Les deux exemples reconstruits ont été acceptés par l’importeur, et les tâches Gradle sont à jour.

### Bandeau photo plus visible

- Version 1.0 (build 1). Le bandeau avec couverture passe de 202 à 246 dp, conserve la photo claire plus bas et réduit le chevauchement du titre. Le bandeau partagé applique ce cadrage aux quatre onglets. Les propositions de typographie restent à valider.
- `assembleDebug` et les 70 tests de `testDebugUnitTest` ont réussi. L’APK a été installé sur l’émulateur. Le cadrage sur le Vivo, avec la photo des cyclistes, reste à contrôler.

### Logo TripFlow et grands titres en Fraunces

- Version 1.0 (build 1). Le bandeau reprend le pictogramme de la carte pliée et du repère jaune, avec Trip droit et Flow en italique. Les grands titres partagés utilisent Fraunces dans le style I. Les libellés, horaires et textes courants conservent la police sans empattement. La police et sa licence sont embarquées pour le fonctionnement hors ligne.
- `assembleDebug` et les 70 tests de `testDebugUnitTest` ont réussi. L’APK a été installé et Programme a été ouvert sur l’émulateur API 37 avec le nouveau bandeau. Le rendu avec la couverture des cyclistes et sur le Vivo reste à contrôler.
- La version avec le logo de bandeau et les titres Fraunces a été installée sur le Vivo V2413 et TripFlow a été vérifié au premier plan.

### Version dans Paramètres et tuiles simplifiées

- Version 1.0.1 (build 2). Suppression du trait en bas des tuiles de Programme. Paramètres affiche le nom de version et le numéro de build du paquet installé. Les valeurs sont définies par versionName et versionCode dans Gradle.
- `assembleDebug` et les 70 tests de `testDebugUnitTest` ont réussi. L’émulateur API 37 a confirmé les métadonnées Android et l’affichage « TripFlow 1.0.1 · build 2 » en bas de Paramètres. Le nouveau rendu des tuiles reste à vérifier sur le Vivo.
- TripFlow 1.0.1 (build 2) a été installé sur le Vivo V2413 et vérifié au premier plan.

### Titres longs des tuiles dans Programme

- Version 1.0.1 (build 2). Le chevron est sur la ligne de l’horaire pour libérer la largeur du titre. Dans les titres de trajet, les traits d’union permettent le retour à la ligne et la flèche reste liée au début de la destination.
- assembleDebug réussi. Sur 71 tests exécutés, les 70 tests du dépôt passent. Le test local non suivi RennesPackCheck échoue toujours sur son assertion concernant le pack Rennes.
- Prochaine validation sur le Vivo avec le trajet Arromanches-les-Bains → Port-en-Bessin-Huppain de la capture.

### Bouton Terminer sur les étapes

- Version 1.0.1 (build 2). Les activités, pauses, hébergements et points de passage à terminer ont une commande visible à côté de la carte lorsqu’un lieu est disponible, y compris dans les trajets. La commande réutilise la même action de progression que l’ancien raccourci du menu. Les trajets conservent leurs commandes.
- assembleDebug réussi. Les 70 tests du dépôt passent. Le test local non suivi RennesPackCheck échoue toujours sur son assertion concernant le pack Rennes.
- Vérification sur téléphone en attente. L’intégration des photos fera l’objet d’une validation graphique avant modification.

### Bandeaux photo dans les tuiles Programme

- Version 1.0.1 (build 2). Les photos occupent la largeur utile entre le statut et les actions, avec des coins arrondis. Bandeau de 120 dp pour les trajets et de 88 dp pour les autres tuiles, imbriquées ou autonomes. Le rendu réutilise le chargement local et le visuel de remplacement existants. Les tuiles sans photo ne réservent aucun espace pour le bandeau.
- assembleDebug réussi. Les 70 tests du dépôt passent. Le test local non suivi RennesPackCheck échoue toujours sur son assertion concernant le pack Rennes.
- Prochaine étape sur le Vivo, comparer les tuiles avec photo dans un trajet déplié et hors trajet.

### Réactivation d’un hébergement terminé

- Version 1.0.1 (build 2). Réactiver apparaît directement sur la tuile d’hébergement terminée et remet cette étape à venir. Une journée terminée peut rouvrir si aucune autre journée n’est en cours ou en pause. Elle repasse en cours si le logement est la destination finale, et en pause dans les autres cas. Les autres étapes gardent leur avancement.
- assembleDebug réussi. Les 70 tests du dépôt passent. Le test local non suivi RennesPackCheck échoue toujours sur son assertion concernant le pack Rennes.
- Vérification sur le Vivo en attente. Le rendu des bandeaux photo de la phase précédente a été validé.

### Récapitulatif des trajets repliés

- Version 1.0.1 (build 2). Les trajets repliés affichent sous leur statut le nombre d’étapes et le nombre de points de passage à partir des tuiles qu’ils contiennent. Le récapitulatif disparaît quand les tuiles sont dépliées et reste absent si le trajet est vide.
- assembleDebug réussi. Les 70 tests du dépôt passent. Le test local non suivi RennesPackCheck échoue toujours sur son assertion concernant le pack Rennes.
- Vérification visuelle sur le Vivo en attente.

### Réactivation de toutes les étapes terminées

- Version 1.0.1 (build 2). Sur les activités, pauses, hébergements et points de passage terminés, Réactiver remplace Terminer au même emplacement. La réouverture d’une journée conserve la règle d’une seule journée ouverte.
- assembleDebug réussi. Les 70 tests du dépôt passent. Le test local non suivi RennesPackCheck échoue toujours. Vérification sur le Vivo en attente.

### Tuiles de transfert

- Version 1.1.0 (build 3). Programme et le format .trip v2 prennent en charge le train, le bus, le bateau, l’avion et le taxi. Le transfert réunit les horaires de la journée, les lieux de départ et d’arrivée, le numéro de service facultatif et les liens utiles. La carte ouvre le départ. La progression manuelle de l’étape utilise Terminer et Réactiver, sans suivi GPS propre au transfert.
- Schéma et documentation du format mis à jour. assembleDebug réussi. Le nouveau test valide l’import des cinq modes et le rejet des transferts incomplets. 71 tests passent. Seul le test local non suivi RennesPackCheck échoue toujours.
- Prochaine étape, vérifier le rendu et l’ouverture de la carte sur téléphone. Version validée et confirmée dans les métadonnées APK.

### Suivi GPS par trajet et voyage Thaïlande

- Version de développement 1.1.0 (build 3). Les trajets acceptent le réglage GPS par défaut, activé ou désactivé. Les packs sans valeur utilisent leur type de voyage. Programme mémorise le coupe-circuit GPS par jour et masque le suivi et le kilométrage sur les journées sans trajet configuré. Le compteur kilométrique se limite aux trajets suivis. La fréquence existante de 12 secondes reste en place.
- Schéma, documentation et prompt .trip mis à jour. Le pack suivi-gps-test.trip contient un vélo suivi, une marche sans suivi et un train, puis une journée sans suivi. Le pack thailande-fevrier-2027.trip couvre le 15 février au 1er mars, avec 52 tuiles, huit photos et leurs crédits.
- assembleDebug réussi. Les 71 tests du dépôt passent et seul le test local non suivi RennesPackCheck échoue. Import réel des deux archives vérifié avec TripArchive et filtre GPS testé sur le scénario mixte. L’activation du service et le rendu sur téléphone restent à contrôler.

### Commandes des tuiles trajet

- Version 1.1.0 (build 3). Mettre en pause et Terminer occupent le même bloc sous le bandeau que Lancer et Reprendre. Ces commandes restent accessibles quand la tuile est repliée. Le libellé Suivi GPS est à côté des horaires et peut revenir à la ligne sur une largeur réduite.
- assembleDebug réussi. Les 71 tests du dépôt passent. Le test local non suivi RennesPackCheck échoue toujours. Vérification du rendu sur Vivo en attente.

- Version avec les commandes regroupées installée et ouverte sur le Vivo. README et prompt mis à jour avec les transferts, le GPS et les deux nouveaux packs. Liens locaux du README et syntaxe des deux exemples JSON vérifiés.
