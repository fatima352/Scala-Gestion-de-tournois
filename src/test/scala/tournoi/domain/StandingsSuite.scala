package tournoi.domain

import tournoi.domain.Standings.{goalDifference, standings}
import tournoi.model.{Match, Phase, Score, Stage, StandingRow, Team, Tournament}

class StandingsSuite extends munit.FunSuite:

  val alpha = Team(1, "Alpha", Nil)
  val bravo = Team(2, "Bravo", Nil)
  val charlie = Team(3, "Charlie", Nil)
  val delta = Team(4, "Delta", Nil)
  val fourTeams = List(alpha, bravo, charlie, delta)

  def played(id: Int, team1: Team, team2: Team, goals1: Int, goals2: Int): Match =
    Match(id, Phase.Group, 1, team1.id, team2.id, Some(Score(goals1, goals2)))

  def tournament(teams: List[Team], matches: List[Match]): Tournament =
    Tournament("Test", Stage.GroupStage, teams, matches)

  def statsOf(t: Tournament, team: Team): Option[StandingRow] =
    standings(t).find(_.team == team).map(_.copy(rank = 0))

  def row(team: Team, played: Int, wins: Int, losses: Int, gf: Int, ga: Int, pts: Int) =
    Some(StandingRow(0, team, played, wins, losses, gf, ga, pts))

  val twoMatches =
    tournament(fourTeams, List(played(1, alpha, bravo, 3, 1), played(2, charlie, alpha, 2, 0)))

  test("compte victoires, défaites, buts et points d'une équipe qui a joué deux matchs") {
    assertEquals(statsOf(twoMatches, alpha), row(alpha, 2, 1, 1, 3, 3, 3))
  }

  test("compte une défaite sans point pour le perdant") {
    assertEquals(statsOf(twoMatches, bravo), row(bravo, 1, 0, 1, 1, 3, 0))
  }

  test("compte 3 points pour une victoire de la seconde équipe du match") {
    assertEquals(statsOf(twoMatches, charlie), row(charlie, 1, 1, 0, 2, 0, 3))
  }

  test("une équipe sans match apparaît avec des statistiques à zéro") {
    assertEquals(statsOf(twoMatches, delta), row(delta, 0, 0, 0, 0, 0, 0))
  }

  test("aucun match joué : toutes les équipes sont à zéro") {
    val rows = standings(tournament(fourTeams, Nil))
    assertEquals(
      rows.map(_.copy(rank = 0)),
      fourTeams.map(team => StandingRow(0, team, 0, 0, 0, 0, 0, 0))
    )
  }

  test("ignore les matchs de poule sans score") {
    val notPlayed = Match(1, Phase.Group, 1, alpha.id, bravo.id, None)
    assertEquals(
      statsOf(tournament(fourTeams, List(notPlayed)), alpha),
      row(alpha, 0, 0, 0, 0, 0, 0)
    )
  }

  test("ignore les matchs du tableau même avec un score") {
    val semiFinal = Match(1, Phase.SemiFinal, 1, alpha.id, bravo.id, Some(Score(5, 0)))
    assertEquals(
      statsOf(tournament(fourTeams, List(semiFinal)), alpha),
      row(alpha, 0, 0, 0, 0, 0, 0)
    )
  }

  test("12 équipes : une ligne par équipe, rangs de 1 à 12") {
    val twelveTeams = (1 to 12).toList.map(id => Team(id, s"Equipe $id", Nil))
    assertEquals(standings(tournament(twelveTeams, Nil)).map(_.rank), (1 to 12).toList)
  }

  test("tournoi sans équipe : classement vide") {
    assertEquals(standings(tournament(Nil, Nil)), Nil)
  }

  test("différence de buts positive") {
    assertEquals(statsOf(twoMatches, charlie).map(goalDifference), Some(2))
  }

  test("différence de buts négative") {
    assertEquals(statsOf(twoMatches, bravo).map(goalDifference), Some(-2))
  }
