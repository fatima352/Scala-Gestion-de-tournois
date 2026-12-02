// Définitions communes à tout le projet : tournoi, étape, équipe, match, score,
// ligne de classement et erreurs (SOC-02). Conforme à la section « Modèle de données commun »
// de la spec. Aucune logique ici : seulement des données immuables.
// Un changement de ce fichier se décide à cinq.
package tournoi.model

import upickle.default.ReadWriter

// Étapes du tournoi, dans l'ordre : Inscriptions, Poule, Phases finales, Terminé.
enum Stage derives ReadWriter:
  case Registration, GroupStage, Knockout, Finished

// Phase d'un match : poule, quart de finale, demi-finale, finale.
enum Phase derives ReadWriter:
  case Group, QuarterFinal, SemiFinal, Final

// players : liste facultative, vide si aucun joueur n'est saisi.
case class Team(id: Int, name: String, players: List[String]) derives ReadWriter

// goals1 : buts de team1, goals2 : buts de team2.
case class Score(goals1: Int, goals2: Int) derives ReadWriter

// round : numéro de journée pour la poule, position dans le tour pour le tableau.
// team1 et team2 : identifiants des équipes. score vide = match pas encore joué.
case class Match(
    id: Int,
    phase: Phase,
    round: Int,
    team1: Int,
    team2: Int,
    score: Option[Score]
) derives ReadWriter

case class Tournament(name: String, stage: Stage, teams: List[Team], matches: List[Match])
    derives ReadWriter

// Jamais sauvegardée : le classement est recalculé à la demande.
// La différence de buts se calcule (goalsFor - goalsAgainst), elle n'est pas stockée.
case class StandingRow(
    rank: Int,
    team: Team,
    played: Int,
    wins: Int,
    losses: Int,
    goalsFor: Int,
    goalsAgainst: Int,
    points: Int
)

// Types d'erreur métier listés dans la spec.
enum ErrorKind:
  case InvalidName, DuplicateName, TeamNotFound, MatchNotFound, InvalidScore, TeamCount,
    WrongStage, GroupMatchesRemaining, Locked

// Erreur renvoyée par les actions du domaine : un type et un message en français.
case class TournamentError(kind: ErrorKind, message: String)
