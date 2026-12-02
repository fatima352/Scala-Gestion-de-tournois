# Gestionnaire de tournois de baby-foot

Application de bureau 100 % Scala 3 et ScalaFX. Elle gère un tournoi de bout en bout : inscrire les équipes, générer le calendrier, saisir les scores, calculer le classement et jouer les phases finales.

Projet de 5e année, premier projet Scala, fait en équipe de 5. Rendu le 7 décembre 2026.

## Outils requis

| Outil | Version |
| --- | --- |
| JDK | Temurin 25 |
| sbt | 2.0.9 |
| Scala | 3.10.0 (téléchargé par sbt) |
| ScalaFX | 27.0.0-R39 |
| upickle | 4.4.3 |
| munit | 1.3.6 |

Toute l'équipe utilise les mêmes versions.

## Installation et commandes

```bash
git clone git@github.com:fatima352/Scala-Gestion-de-tournois.git
cd Scala-Gestion-de-tournois
```

| Commande | Rôle |
| --- | --- |
| `sbt run` | Lance l'application (ouvre la fenêtre) |
| `sbt test` | Lance les tests munit |
| `sbt scalafmtCheckAll` | Vérifie le formatage |
| `sbt scalafmtAll` | Reformate le code |

Le tournoi est sauvegardé dans `data/tournoi.json` (créé à l'exécution, ignoré par Git).

## Règles du tournoi

- 4 à 12 équipes. Nom de 2 à 30 caractères, unique (sans tenir compte de la casse ni des espaces autour).
- Étapes dans l'ordre : Inscriptions, Poule, Phases finales, Terminé.
- Poule unique : chaque équipe rencontre toutes les autres une fois (méthode du cercle).
- Score : deux entiers de 0 à 99. Le match nul est interdit.
- Victoire = 3 points, défaite = 0 point.
- Départage dans l'ordre : points, différence de buts, buts marqués, confrontation directe (seulement si 2 équipes restent à égalité), ordre alphabétique.
- Qualifiés : 4 pour 4 à 9 équipes (demi-finales), 8 pour 10 à 12 équipes (quarts de finale).
- Les qualifiés sont tirés au sort pour le tableau. Le tirage est enregistré, il ne change pas à la réouverture.
- Élimination directe, pas de match pour la 3e place. Le vainqueur de la finale est le champion.

## Structure du projet

```
src/
├── main/scala/tournoi/
│   ├── model/    Model.scala : définitions communes (tournoi, équipe, match, score, erreurs)
│   ├── domain/   Règles métier : fonctions pures, un fichier par module
│   │             Rules, Teams, Schedule, Scores, Standings, Knockout
│   ├── app/      AppState (état atomique), Storage (sauvegarde JSON), Main (démarrage)
│   └── ui/       Vues ScalaFX, une par module, et composants communs (ErrorBanner, Style)
└── test/scala/tournoi/   Tests munit, mêmes paquets, une suite par fichier de domain
```

Règle d'imports :

| Paquet | Peut importer |
| --- | --- |
| `model` | upickle |
| `domain` | `model` et la bibliothèque standard uniquement |
| `app` | `model`, `domain`, upickle, `java.util.concurrent`, `java.nio` |
| `ui` | `model`, `app`, ScalaFX ; `domain` seulement pour passer une fonction à `AppState` ou lire un calcul |

## Répartition de l'équipe

| Personne | Module | Fichiers |
| --- | --- | --- |
| 1 | Socle et Inscriptions | `Model`, `AppState`, `Storage`, `Main`, `Rules`, `Teams`, `TeamsView`, `ErrorBanner`, `Style` |
| 2 | Calendrier | `Schedule`, `ScheduleView` |
| 3 | Saisie des scores | `Scores`, `ScoresView` |
| 4 | Classement | `Standings`, `StandingsView` |
| 5 | Phases finales | `Knockout`, `KnockoutView` |

Chaque suite de tests porte le nom du fichier testé (`TeamsSuite`, `StandingsSuite`…). Chacun ne modifie que ses fichiers. Un changement dans un fichier partagé se demande à la Personne 1. Un changement du modèle ou d'une règle se décide à cinq.

## Choix de conception

- **Approche fonctionnelle** : petites fonctions pures composées entre elles (`map`, `filter`, `foldLeft`, `sortBy`), données immuables (`case class`, `copy`).
- **Interdit dans `model` et `domain`** : `var`, `while`, `return`, collections mutables, `null`, effets de bord.
- **Erreurs par valeurs** : `Either` et `Option`, jamais d'exception pour une erreur métier.
- **Un seul objet d'état** : le tournoi est immuable. Chaque action reçoit un tournoi et renvoie un nouveau tournoi ou une erreur.
- **Classement jamais stocké** : il est recalculé à la demande.
- **Vues sans règle métier** : elles lisent l'état, l'affichent et passent une fonction du domaine à `AppState.update`.
- **Langue** : identifiants en anglais. Commentaires, messages d'erreur, textes de l'interface et noms de tests en français.

## Concurrence

Sans bibliothèque externe (bibliothèque standard Scala et Java) :

1. **État atomique** : le tournoi courant est dans une `AtomicReference`. La mise à jour lit l'état, applique la fonction métier, remplace l'état seulement si personne ne l'a changé, sinon recommence. C'est une récursion `@tailrec`, pas une boucle.
2. **Fonctions métier pures** : elles peuvent être rejouées sans danger.
3. **Sauvegarde par une seule tâche** d'arrière-plan : elle écrit dans un fichier temporaire puis renomme.
4. **Interface** : les composants ScalaFX ne sont modifiés que depuis le thread JavaFX (`Platform.runLater`).
5. **Tests** (`AppStateSuite`) : 66 scores enregistrés en parallèle, deux modifications simultanées du même match, action refusée sans perte des autres modifications.

## Travail avec Git

- Une branche par fonctionnalité : `feature/CAL-01-generation`. Pas de commit direct sur `main`.
- Message de commit qui commence par l'identifiant : `CLA-02 : départage par confrontation directe`.
- Une pull request par fonctionnalité, relue par au moins une autre personne.
- `main` compile et `sbt test` passe en permanence.
