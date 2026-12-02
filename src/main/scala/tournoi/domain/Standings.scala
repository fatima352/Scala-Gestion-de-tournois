// Classement de la poule (Personne 4).
// Fonctionnalités : CLA-01 (statistiques), CLA-02 (tri et rang), CLA-03 (nombre de qualifiés).
// Notions du cours : Map et Option, flatMap, foldLeft, groupBy, sortBy,
// liste de fonctions comme critères de tri, fonction à deux listes de paramètres.
package tournoi.domain

// Permet de trier avec une clé de type List[Int] (comparaison élément par élément).
import scala.math.Ordering.Implicits.seqOrdering
import tournoi.model.{Match, Phase, StandingRow, Team, Tournament}

object Standings:

  private val pointsPerWin = 3

  // Seuils du tableau de qualification de la spec : 4 à 9 équipes -> 4, 10 à 12 équipes -> 8.
  private val minTeamsForQuarterFinals = 10
  private val qualifiedForSemiFinals = 4
  private val qualifiedForQuarterFinals = 8

  // Le résultat d'un match vu par une seule équipe.
  private case class TeamResult(teamId: Int, goalsFor: Int, goalsAgainst: Int)

  private def emptyRow(team: Team): StandingRow =
    StandingRow(0, team, 0, 0, 0, 0, 0, 0)

  private def isGroupMatch(m: Match): Boolean =
    m.phase == Phase.Group

  private def groupMatches(tournament: Tournament): List[Match] =
    tournament.matches.filter(isGroupMatch)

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
    groupMatches(tournament)
      .flatMap(resultsOf)
      .foldLeft(initial) { (stats, result) =>
        stats.get(result.teamId) match
          case Some(row) => stats.updated(result.teamId, addResult(row, result))
          case None      => stats
      }

  // Critères 1 à 3 du départage, dans l'ordre de la spec : points, différence de buts, buts marqués.
  private val criteria: List[StandingRow => Int] =
    List(_.points, goalDifference, _.goalsFor)

  // Valeurs négatives : le tri croissant met ainsi les plus grandes valeurs en premier.
  private def sortKey(criteria: List[StandingRow => Int])(row: StandingRow): List[Int] =
    criteria.map(criterion => -criterion(row))

  // Groupes d'équipes à égalité sur les 3 critères, du meilleur groupe au moins bon.
  private def tieGroups(rows: List[StandingRow]): List[List[StandingRow]] =
    rows.groupBy(sortKey(criteria)).toList.sortBy(_._1).map(_._2)

  private def byName(rows: List[StandingRow]): List[StandingRow] =
    rows.sortBy(_.team.name.toLowerCase)

  private def winnerOf(m: Match): Option[Int] =
    m.score.map(s => if s.goals1 > s.goals2 then m.team1 else m.team2)

  private def headToHeadWinner(matches: List[Match], id1: Int, id2: Int): Option[Int] =
    matches
      .filter(m => Set(m.team1, m.team2) == Set(id1, id2))
      .flatMap(winnerOf)
      .headOption

  // Critère 4 seulement si exactement 2 équipes sont à égalité, sinon critère 5 : le nom.
  private def breakTie(matches: List[Match])(group: List[StandingRow]): List[StandingRow] =
    group match
      case List(a, b) =>
        headToHeadWinner(matches, a.team.id, b.team.id) match
          case Some(id) if id == b.team.id => List(b, a)
          case Some(_)                     => List(a, b)
          case None                        => byName(group)
      case _ => byName(group)

  /** Différence de buts d'une ligne : buts pour moins buts contre. Aucune erreur possible. CLA-01.
    */
  def goalDifference(row: StandingRow): Int =
    row.goalsFor - row.goalsAgainst

  /** Classement de la poule, recalculé à chaque appel à partir des matchs de poule qui ont un
    * score. Renvoie une ligne par équipe inscrite, triée selon le départage de la spec, avec des
    * rangs de 1 à n sans ex æquo. Aucune erreur possible. CLA-01, CLA-02.
    */
  def standings(tournament: Tournament): List[StandingRow] =
    tieGroups(statsByTeam(tournament).values.toList)
      .flatMap(breakTie(groupMatches(tournament)))
      .zipWithIndex
      .map((row, index) => row.copy(rank = index + 1))

  /** Nombre d'équipes qualifiées pour le tableau selon le nombre d'équipes inscrites : 4 jusqu'à 9
    * équipes (demi-finales), 8 à partir de 10 équipes (quarts de finale). Aucune erreur possible :
    * le nombre d'équipes (4 à 12) est vérifié par les inscriptions. CLA-03.
    */
  def qualifiedCount(teamCount: Int): Int =
    if teamCount >= minTeamsForQuarterFinals then qualifiedForQuarterFinals
    else qualifiedForSemiFinals

  /** Nom du premier tour du tableau atteint par les qualifiés, pour l'affichage : « demi-finales »
    * avec 4 qualifiés, « quarts de finale » avec 8. Aucune erreur possible. CLA-03, CLA-04.
    */
  def qualificationRound(teamCount: Int): String =
    if qualifiedCount(teamCount) == qualifiedForQuarterFinals then "quarts de finale"
    else "demi-finales"
