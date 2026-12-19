# Bloc Infini

Le OneBlock complet en français : un seul bloc qui se régénère à l'infini, 12 phases, des gardiens à vaincre,
des coffres, des quêtes, des améliorations et un prestige.
Plugin **Paper 1.20.6**, **Java 21**. Gratuit, sans licence à activer.

[![Build](https://github.com/alexis85160/BlocInfini/actions/workflows/build.yml/badge.svg)](https://github.com/alexis85160/BlocInfini/actions/workflows/build.yml)

**[Télécharger la dernière version](https://github.com/alexis85160/BlocInfini/releases/latest)**

## Fonctionnalités

- **12 phases prêtes à l'emploi** : Plaines, Cavernes, Forêt Ancienne, Abysses, Toundra Gelée, Désert Brûlant,
  Jungle Sauvage, Marais Maudit, Profondeurs Sombres, Terres Infernales, Citadelle Dorée, Néant.
  Chaque phase a ses blocs, ses mobs, ses coffres, son biome et sa récompense. Une phase par fichier.
- **Gardiens** : à la fin de chaque phase, un boss scelle le bloc. Barre de vie, équipement, effets, renforts.
  Il faut le vaincre pour passer à la suite. Il survit aux redémarrages sans se dédoubler.
- **Coffres** : 8 tables (commun, rare, épique, légendaire, océan, nether, néant, trésor du gardien).
  Le joueur reçoit le contenu, pas le coffre lui-même (réglable).
- **Quêtes** :
  - 23 quêtes d'histoire et 9 quêtes du jour tirées au sort ;
  - rappel à la connexion avec un bouton **[Réclamer]** ;
  - bouton « Tout réclamer » dans le menu et `/ob reclamer`.
- **8 améliorations** : chance de coffre, double butin, argent, XP, coffre béni, aimant du vide, sérénité,
  vision du futur.
- **Prestige** (jusqu'à 100) : retour en phase 1 avec des bonus permanents, des récompenses et des commandes
  pour chaque membre de l'île.
- **Paliers** de blocs cassés (1 000 à 250 000) et **boosters** automatiques (heure dorée, pluie de coffres…).
- **Jeu en équipe** : toute l'île partage la progression. Les blocs cassés par chaque joueur sont comptés
  et les meilleurs casseurs sont affichés dans le menu.
- **Affichage** : hologramme au-dessus du bloc, barre de progression, barre d'action, particules, feux d'artifice,
  annonce des changements de phase. Menus pour tout : phases, quêtes, améliorations, prestige, classement.
- **Bloc protégé** : seuls les membres de l'île le cassent ; le mode créatif ne rapporte rien ; explosions,
  pistons, eau, lave, sable, endermen, seaux et blocs posés ne peuvent pas le remplacer ; barrière anti-chute
  sous le sable et le gravier ; `/ob deplacer` refuse les coffres et les blocs incassables.
- **Données en sécurité** : sauvegarde atomique hors du thread principal, une copie zip par jour (7 jours gardés),
  migration automatique depuis la 1.0.0.
- **Intégrations**, toutes optionnelles :
  - SuperiorSkyblock2 (le bloc apparaît au centre de chaque île), sinon mode autonome avec son propre monde vide ;
  - Vault (XConomy ou autre économie) ;
  - PlaceholderAPI ;
  - ItemsAdder (blocs et items personnalisés dans les phases et les coffres) ;
  - Dynmap (les blocs sur la carte, avec phase, blocs et prestige).
- **Administration** : rapport de démarrage clair, configuration vérifiée au démarrage et à chaque `/oba reload`
  (les erreurs sont listées), `/oba version`, vérification des mises à jour sur GitHub.
- **API** pour les autres plugins (voir plus bas).

## Installation

1. Télécharge `BlocInfini-x.y.z.jar` dans les [releases](https://github.com/alexis85160/BlocInfini/releases).
2. Mets-le dans `plugins/` et redémarre le serveur.
3. Recommandé : [SuperiorSkyblock2](https://www.spigotmc.org/resources/superiorskyblock2.87411/) pour les îles,
   [Vault](https://www.spigotmc.org/resources/vault.34315/) et un plugin d'économie pour l'argent.

Avec SuperiorSkyblock2, le Bloc Infini apparaît au centre de l'île à sa création (`/is create`).
Sans lui, `/ob go` donne à chaque joueur son propre bloc dans le monde `blocinfini`.

**Mise à jour depuis la 1.0.0** : remplace le jar et redémarre. Les données et `messages.yml` sont migrés tout seuls,
et une copie zip des données est faite au démarrage.

## Configuration

Tout est créé dans `plugins/BlocInfini/`. Le fichier `LISEZMOI.txt` explique chaque dossier et chaque champ.

| Dossier / fichier | Contenu |
|---|---|
| `config.yml` | réglages généraux : mode, sécurité, argent et XP par bloc, hologramme, gardiens, prestige, paliers, boosters, Dynmap, sauvegardes |
| `messages.yml` | tous les textes (les textes manquants s'y ajoutent tout seuls) |
| `ameliorations.yml` | les améliorations achetables |
| `phases/` | une phase par fichier : blocs, mobs, coffres, biome, gardien, récompenses |
| `coffres/` | les tables de coffres |
| `quetes/` | `histoire.yml` (une fois par île) et `quotidiennes.yml` (tirées au sort chaque jour) |
| `donnees/` | progression des îles, à ne pas modifier serveur allumé |
| `donnees/sauvegardes/` | une copie zip par jour |

Les objets s'écrivent `{objet: DIAMOND, min: 1, max: 3}` et les blocs `{STONE: 50}`.
Pour ItemsAdder : `itemsadder:pack:id`.

Après une modification : `/oba reload`.

## Commandes

| Commande | Rôle |
|---|---|
| `/ob` | menu principal |
| `/ob go` | aller à son bloc |
| `/ob info` | progression de l'île |
| `/ob phases` | toutes les phases |
| `/ob quetes` · `/ob quotidiennes` | quêtes, quêtes du jour |
| `/ob reclamer` | réclamer toutes les quêtes terminées |
| `/ob ameliorations` · `/ob prestige` · `/ob top` | améliorations, prestige, classement |
| `/ob deplacer` | déplacer le bloc là où on regarde (chef de l'île) |
| `/ob barre` | afficher ou masquer la barre de progression |
| `/ob inviter` · `/ob rejoindre` · `/ob exclure` · `/ob quitter` | équipe, en mode autonome seulement |
| `/ob version` · `/ob aide` | version, aide cliquable |
| `/oba reload` | recharger et vérifier la configuration |
| `/oba info <joueur>` · `/oba voir <joueur>` | progression d'une île, ouvrir son menu |
| `/oba phase <joueur> <numéro>` · `/oba blocs <joueur> <nombre>` | changer la phase, ajouter des blocs |
| `/oba prestige <joueur> <niveau>` · `/oba reset <joueur>` | fixer le prestige, remettre l'île à zéro |
| `/oba gardien <joueur> <tuer\|apparaitre>` | gérer le gardien |
| `/oba coffre <table> [joueur]` | donner le contenu d'un coffre |
| `/oba booster <ARGENT\|COFFRE\|XP\|BUTIN\|BLOCS> <multi> <minutes>` · `/oba booster stop` | boosters |
| `/oba sauvegarder` · `/oba version` | sauvegarder maintenant, version et intégrations |

`info`, `voir`, `phase`, `blocs`, `prestige`, `reset` et `gardien` marchent aussi sur un joueur hors ligne.
Alias : `/oneblock`, `/blocinfini`, `/bloc` pour `/ob` ; `/oneblockadmin`, `/blocinfiniadmin` pour `/oba`.

## Permissions

| Permission | Par défaut | Rôle |
|---|---|---|
| `blocinfini.joueur` | tout le monde | jouer : donne toutes les `blocinfini.commande.*` |
| `blocinfini.commande.<sous-commande>` | tout le monde | une seule commande `/ob`, par exemple pour retirer `deplacer` à un groupe |
| `blocinfini.admin` | op | `/oba`, casser le bloc des autres îles, alertes de mise à jour |

## Placeholders (PlaceholderAPI)

- `%blocinfini_a_ile%` : `oui` ou `non` ;
- `%blocinfini_ile%`, `%blocinfini_rang%` : nom et rang de l'île ;
- `%blocinfini_phase%`, `%blocinfini_phase_brut%`, `%blocinfini_phase_numero%`, `%blocinfini_phases_total%` : phase ;
- `%blocinfini_blocs%`, `%blocinfini_blocs_requis%`, `%blocinfini_blocs_restants%` : progression de la phase ;
- `%blocinfini_blocs_total%`, `%blocinfini_blocs_total_brut%` : blocs cassés au total ;
- `%blocinfini_progression%`, `%blocinfini_barre%` : pourcentage et barre ;
- `%blocinfini_prestige%`, `%blocinfini_prestige_romain%`, `%blocinfini_multiplicateur_argent%` : prestige ;
- `%blocinfini_gardien%`, `%blocinfini_termine%` : `oui` ou `non` ;
- `%blocinfini_coffres%`, `%blocinfini_mobs%`, `%blocinfini_gardiens%` : statistiques ;
- `%blocinfini_contribution%`, `%blocinfini_contribution_brut%` : blocs cassés par le joueur ;
- `%blocinfini_top_<n>_nom%`, `_blocs`, `_prestige`, `_phase` : classement ;
- `%blocinfini_booster_<argent|coffre|xp|butin|blocs>%` : multiplicateur actuel.

## API

Ajoute le jar en dépendance `provided` (Maven) ou `compileOnly` (Gradle), et `softdepend: [BlocInfini]` dans ton
`plugin.yml`.

```java
import fr.blocinfini.api.BlocInfiniAPI;
import fr.blocinfini.api.OneBlockIsland;

BlocInfiniAPI.getIslandOf(player).ifPresent(ile ->
        player.sendMessage(ile.getPhaseName() + " : " + ile.getBlocksInPhase() + "/" + ile.getBlocksRequired()));

boolean magique = BlocInfiniAPI.isMagicBlock(block);
List<OneBlockIsland> top = BlocInfiniAPI.getTop(10);
```

Événements (package `fr.blocinfini.api`) :

| Événement | Quand | Annulable |
|---|---|---|
| `BlocInfiniBreakEvent` | un joueur casse un Bloc Infini | oui |
| `PhaseChangeEvent` | une île change de phase (ou fait un prestige) | non |
| `GuardianSpawnEvent` · `GuardianDefeatEvent` | un gardien apparaît, est vaincu | non |
| `QuestClaimEvent` | une quête est réclamée | non |
| `PrestigeEvent` | un joueur lance un prestige | oui |

## Compiler

```
mvn package
```

Le jar sort dans `target/`. Les dépendances optionnelles (Vault, SuperiorSkyblock2, PlaceholderAPI) viennent de leurs
dépôts Maven publics et ne sont pas incluses dans le jar. ItemsAdder et Dynmap sont utilisés sans dépendance de
compilation.

## Licence

Plugin écrit de zéro, sous licence [MIT](LICENSE).
