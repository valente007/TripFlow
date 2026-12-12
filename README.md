# TripFlow

TripFlow est un compagnon de voyage Android en français. Prépare un itinéraire dans un fichier `.trip`, importe-le sur ton téléphone, puis retrouve tes étapes, tes traces GPX et tes documents pendant le voyage. Le programme et les fichiers inclus dans le pack restent consultables hors ligne.

## Ce que tu peux faire

- **Programme** · Organiser une journée heure par heure ou suivre un roadtrip à vélo, à moto, en voiture ou à pied. Chaque trajet peut avoir son propre mode de locomotion et regrouper ses activités, pauses et points de passage.
- **Suivi GPS** · Suivre l’avancement d’un trajet, recevoir des rappels de proximité configurables par mode et couper le suivi automatique à tout moment. Avec un GPX sur le trajet en cours, tu peux aussi actualiser l’avancement ponctuellement.
- **Rappel d’arrivée** · TripFlow te demande à l’heure prévue si tu veux terminer la journée en cours, lorsque les notifications sont autorisées.
- **Autour de moi** · Explorer une carte OpenStreetMap, la recentrer sur ta position et retrouver les lieux enregistrés dans le voyage. La recherche peut partir de ta position, d’une étape de la journée ou d’une adresse.
- **Informations** · Consulter les résumés, les GPX et les liens et documents du voyage. Les aperçus montrent la trace ou une liaison pointillée quand seuls le départ et l’arrivée sont connus.
- **Paramètres** · Importer ou exporter un voyage, adapter les dates et les rappels, modifier le nom et la couverture affichés et choisir un thème.

## Essayer un voyage

1. Lance TripFlow sur un téléphone Android. Au premier lancement, **Paramètres** s’ouvre directement. Les autres onglets deviennent accessibles après l’import d’un voyage.
2. Va dans **Paramètres → Importer** et sélectionne un fichier `.trip`.
3. Si le pack contient un message personnalisé, appuie sur **Accéder au voyage**. Sinon, le message **Import réussi** confirme l’import et tu peux ouvrir **Programme** depuis la barre du bas.
4. Sélectionne une journée et déplie une tuile pour voir ses détails.

| Pack | Pour essayer |
| --- | --- |
| [Démonstration complète](TripFlow-demonstration-complete.trip) | Quatre journées, huit trajets et quatre modes de locomotion, avec et sans GPX. |
| [Normandie à vélo](samples/normandie_velo.trip) | Roadtrip à vélo avec traces et étapes. |
| [Thaïlande en famille](samples/thailande_famille.trip) | Planning avec visites, déplacements et réservations d’exemple. |

Un `.trip` est une archive ZIP avec deux fichiers JSON et, selon le voyage, des photos, des documents et des traces. Les exemples sont des données de démonstration. La structure est décrite dans le [format .trip](docs/TRIP_FORMAT.md).

## Créer son propre voyage

Le [prompt prêt à copier](docs/PROMPT_GENERER_TRIP.md) détaille les modes Planning et Roadtrip, les locomotions, les cinq types de tuiles, les actions et les fichiers à embarquer. Il comprend deux packs d’exemple et une liste de vérifications. Si ton assistant accepte les pièces jointes, joins aussi le [schéma JSON](schemas/trip.schema.json) et tes fichiers.

Pour offrir le voyage, ajoute `welcomeMessage` à la racine de `trip.json`. TripFlow affiche ton texte et des confettis à l’import. Le bouton **Accéder au voyage** ouvre **Programme**. Sans ce champ, seul le message **Import réussi** apparaît. [Référence du format .trip](docs/TRIP_FORMAT.md#message-personnalisé-à-limport)

## Hors ligne et localisation

Le programme, l’avancement, les lieux enregistrés, les fichiers embarqués et les dessins des traces sont consultables sans réseau. Les fonds de carte et la recherche en ligne dépendent de la connexion. L’autorisation de localisation permet de centrer la carte et de suivre un trajet sur l’appareil. Aucun compte TripFlow n’est requis.

## Compiler depuis le dépôt

Ouvre le projet dans Android Studio avec le SDK Android 37 et le JDK prévu par l’installation d’Android Studio. L’application utilise Kotlin, Jetpack Compose Material 3, des ViewModels et des coroutines. Elle prend en charge Android 7.0 (API 24) et versions ultérieures.

Sous Windows, depuis la racine du dépôt.

```powershell
.\gradlew.bat assembleDebug
.\gradlew.bat testDebugUnitTest
```

L’APK de développement est généré dans `app/build/outputs/apk/debug/`. La recherche intégrée Google Maps et Places est facultative. Pour l’activer, configure les API correspondantes dans ton projet Google Cloud et renseigne `TRIPFLOW_GOOGLE_MAPS_KEY` dans le fichier local `local.properties`, ignoré par Git. Sans cette configuration, la carte OpenStreetMap, les lieux enregistrés et les raccourcis vers une application de cartographie restent accessibles.

## Documentation

- [Spécifications](docs/SPECIFICATIONS.md)
- [Architecture](docs/ARCHITECTURE.md)
- [État du projet et validations](PROJECT_STATUS.md)
