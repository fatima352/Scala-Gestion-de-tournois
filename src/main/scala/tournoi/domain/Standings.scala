// Classement de la poule (Personne 4).
// Fonctionnalités : CLA-01 (statistiques), CLA-02 (tri et rang), CLA-03 (nombre de qualifiés).
// Notions du cours : Map et Option, flatMap, foldLeft.
package tournoi.domain

import tournoi.model.{Match, Phase, StandingRow, Team, Tournament}

object Standings:

  private val pointsPerWin = 3

  // Le résultat d'un match vu par une seule équipe.
  private case class TeamResult(teamId: Int, goalsFor: Int, goalsAgainst: Int)

  private def emptyRow(team: Team): StandingRow =
    StandingRow(0, team, 0, 0, 0, 0, 0, 0)

  private def isGroupMatch(m: Match): Boolean =
    m.phase == Phase.Group

  // Un match sans score ne donne aucun résultat : la liste vide disparaît dans le flatMap.
  private def resultsOf(m: Match): List[TeamResult] =
    m.score match
      case Some(s) =>
        List(TeamResult(m.team1, s.goals1, s.goals2), TeamResult(m.team2, s.goals2, s.goals1))
      case None => Nil

  // Le match nul est interdit : une équipe qui ne gagne pas a perdu.
  private def winsOf(result: TeamResult): Int =
    if result.goalsFor > result.goalsAgainst then 1 else 0

  private def addResult(row: StandingRow, result: TeamResult): StandingRow =
    val win = winsOf(result)
    row.copy(
      played = row.played + 1,
      wins = row.wins + win,
      losses = row.losses + 1 - win,
      goalsFor = row.goalsFor + result.goalsFor,
      goalsAgainst = row.goalsAgainst + result.goalsAgainst,
      points = row.points + win * pointsPerWin
    )

  // On part de toutes les équipes à 0 pour que celles sans match apparaissent aussi.
  private def statsByTeam(tournament: Tournament): Map[Int, StandingRow] =
    val initial = tournament.teams.map(team => team.id -> emptyRow(team)).toMap
    tournament.matches
      .filter(isGroupMatch)
      .flatMap(resultsOf)
      .foldLeft(initial) { (stats, result) =>
        stats.get(result.teamId) match
          case Some(row) => stats.updated(result.teamId, addResult(row, result))
          case None      => stats
      }

  /** Différence de buts d'une ligne : buts pour moins buts contre. Aucune erreur possible. CLA-01.
    */
  def goalDifference(row: StandingRow): Int =
    row.goalsFor - row.goalsAgainst

  /** Classement de la poule, recalculé à chaque appel à partir des matchs de poule qui ont un
    * score. Renvoie une ligne par équipe inscrite. Aucune erreur possible. CLA-01.
    */
  def standings(tournament: Tournament): List[StandingRow] =
    val stats = statsByTeam(tournament)
    // Ordre d'inscription en attendant le tri par critères (CLA-02).
    tournament.teams
      .flatMap(team => stats.get(team.id))
      .zipWithIndex
      .map((row, index) => row.copy(rank = index + 1))
