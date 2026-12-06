# État du projet TripFlow

Dernière mise à jour le 6 décembre 2026.

## Version actuelle

**V1.0 — Validation en cours.** L’APK de validation est installé et lancé sur le Vivo V2413. Les 31 tests unitaires et les 7 tests Android ont réussi. Les essais d’usage et la signature de diffusion restent à terminer. L’utilisateur a approuvé le comportement prévu des notifications avec son et vibrations Android, sans annonces vocales.

La version de développement suit la [feuille de route](docs/ROADMAP.md). Les métadonnées Android indiquent `versionName = "1.0"` et `versionCode = 1` dans [app/build.gradle.kts](app/build.gradle.kts).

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
