# Changelog

## 1.1.0

- **Bloc protégé** : le mode créatif régénère le bloc sans rien rapporter ; eau, lave, sable, endermen, seaux
  et blocs posés ne peuvent plus le remplacer ; `/ob deplacer` refuse les coffres et les blocs incassables
  et retire la barrière anti-chute de l'ancien emplacement.
- **Gardiens** : un seul gardien après un redémarrage (on attend que les entités soient chargées), nettoyage des
  anciens gardiens et des hologrammes orphelins.
- **Quêtes** : rappel à la connexion avec un bouton « [Réclamer] », bouton « Tout réclamer » dans le menu,
  `/ob reclamer`, message cliquable quand une quête est terminée.
- **Contributions** : blocs cassés par chaque joueur, « meilleurs casseurs » dans le menu de l'île.
- **Coffres** : le joueur reçoit le contenu sans le coffre lui-même (`coffres.donner-le-conteneur`).
- **Sauvegardes** : écriture atomique hors du thread principal, une copie zip par jour
  (`sauvegardes-quotidiennes`), migration automatique des données et des textes de la 1.0.0.
  La phase est enregistrée par son nom : ajouter ou retirer une phase ne décale plus les îles.
- **Commandes** : une permission par commande (`blocinfini.commande.<sous-commande>`), aide cliquable,
  alias (`/ob tp`, `/ob claim`, `/ob upgrades`, `/ob classement`…), `/ob version`.
- **Administration** : rapport de démarrage, `/oba version`, `/oba coffre <table> [joueur]`, commandes admin
  sur les joueurs hors ligne, `/oba reload` liste les erreurs de configuration.
- **ItemsAdder** : les blocs et items sont chargés quand ItemsAdder a fini de charger les siens ; message clair
  quand ItemsAdder est installé mais en panne ; les items des coffres sont vérifiés.
- **Dynmap** : fiche de l'île sur le marqueur (phase, blocs, prestige, gardien), marqueur retiré quand l'île
  est dissoute.
- **PlaceholderAPI** : `a_ile`, `contribution`, `contribution_brut` ; classement mis en cache ; valeurs
  propres pour les joueurs sans île.
- **API** : `BlocInfiniAPI`, `OneBlockIsland`, événements `BlocInfiniBreakEvent`, `GuardianSpawnEvent`,
  `GuardianDefeatEvent` et `PrestigeEvent`.
- Vérification des mises à jour sur GitHub (désactivable : `verifier-mises-a-jour`).
- Tests automatiques et compilation sur GitHub Actions.
- Corrections : argent et prestige sans plugin d'économie, hologrammes et barres affichés selon l'île où se
  trouve le joueur, limite de mobs autour du bloc (seuls les mobs comptent), placeholders qui créaient des
  données.

## 1.0.0

- Première version : 12 phases, gardiens, coffres, quêtes d'histoire et du jour, améliorations, prestige,
  paliers, boosters, hologramme, barre de progression, menus, SuperiorSkyblock2 ou mode autonome, Vault,
  PlaceholderAPI, ItemsAdder, Dynmap.
