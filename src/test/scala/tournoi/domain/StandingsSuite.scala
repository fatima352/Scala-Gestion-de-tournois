package tournoi.domain

import tournoi.domain.Standings.{goalDifference, qualificationRound, qualifiedCount, standings}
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

  def ranking(t: Tournament): List[String] =
    standings(t).map(_.team.name)

  test("aucun match joué : ordre alphabétique sans tenir compte de la casse") {
    val teams = List(
      Team(1, "delta", Nil),
      Team(2, "Alpha", Nil),
      Team(3, "charlie", Nil),
      Team(4, "Bravo", Nil)
    )
    assertEquals(ranking(tournament(teams, Nil)), List("Alpha", "Bravo", "charlie", "delta"))
  }

  test("les points passent avant tout") {
    val matches = List(played(1, delta, alpha, 1, 0), played(2, charlie, bravo, 1, 0))
    assertEquals(
      ranking(tournament(fourTeams, matches)),
      List("Charlie", "Delta", "Alpha", "Bravo")
    )
  }

  test("à points égaux, départage par différence de buts") {
    val matches = List(played(1, alpha, charlie, 1, 0), played(2, bravo, delta, 5, 0))
    assertEquals(
      ranking(tournament(fourTeams, matches)),
      List("Bravo", "Alpha", "Charlie", "Delta")
    )
  }

  test("à points et différence égaux, départage par buts marqués") {
    val matches = List(played(1, alpha, charlie, 1, 0), played(2, bravo, delta, 3, 2))
    assertEquals(
      ranking(tournament(fourTeams, matches)),
      List("Bravo", "Alpha", "Delta", "Charlie")
    )
  }

  test("2 équipes à égalité parfaite : le vainqueur de la confrontation directe passe devant") {
    val matches = List(
      played(1, bravo, alpha, 2, 1),
      played(2, alpha, charlie, 3, 0),
      played(3, alpha, delta, 2, 0),
      played(4, bravo, charlie, 4, 0),
      played(5, delta, bravo, 1, 0),
      played(6, charlie, delta, 1, 0)
    )
    assertEquals(
      ranking(tournament(fourTeams, matches)),
      List("Bravo", "Alpha", "Delta", "Charlie")
    )
  }

  test("2 équipes à égalité sans confrontation jouée : ordre alphabétique") {
    val matches = List(played(1, alpha, charlie, 1, 0), played(2, bravo, delta, 1, 0))
    assertEquals(
      ranking(tournament(fourTeams, matches)),
      List("Alpha", "Bravo", "Charlie", "Delta")
    )
  }

  test("la confrontation directe ignore les matchs du tableau") {
    val matches = List(
      played(1, alpha, charlie, 1, 0),
      played(2, bravo, delta, 1, 0),
      Match(3, Phase.SemiFinal, 1, bravo.id, alpha.id, Some(Score(3, 0)))
    )
    assertEquals(
      ranking(tournament(fourTeams, matches)),
      List("Alpha", "Bravo", "Charlie", "Delta")
    )
  }

  test("3 équipes à égalité parfaite : ordre alphabétique malgré les confrontations") {
    val matches = List(
      played(1, charlie, alpha, 1, 0),
      played(2, alpha, bravo, 1, 0),
      played(3, bravo, charlie, 1, 0)
    )
    assertEquals(
      ranking(tournament(fourTeams.reverse, matches)),
      List("Alpha", "Bravo", "Charlie", "Delta")
    )
  }

  test("les rangs vont de 1 à n dans l'ordre du classement") {
    val matches = List(played(1, delta, alpha, 1, 0), played(2, charlie, bravo, 1, 0))
    assertEquals(
      standings(tournament(fourTeams, matches)).map(r => (r.rank, r.team.name)),
      List((1, "Charlie"), (2, "Delta"), (3, "Alpha"), (4, "Bravo"))
    )
  }

  test("4 équipes : 4 qualifiés, tout le monde se qualifie") {
    assertEquals(qualifiedCount(4), 4)
  }

  test("9 équipes : 4 qualifiés") {
    assertEquals(qualifiedCount(9), 4)
  }

  test("10 équipes : 8 qualifiés") {
    assertEquals(qualifiedCount(10), 8)
  }

  test("12 équipes : 8 qualifiés") {
    assertEquals(qualifiedCount(12), 8)
  }

  test("4 équipes : les qualifiés vont en demi-finales") {
    assertEquals(qualificationRound(4), "demi-finales")
  }

  test("9 équipes : les qualifiés vont en demi-finales") {
    assertEquals(qualificationRound(9), "demi-finales")
  }

  test("10 équipes : les qualifiés vont en quarts de finale") {
    assertEquals(qualificationRound(10), "quarts de finale")
  }

  test("12 équipes : les qualifiés vont en quarts de finale") {
    assertEquals(qualificationRound(12), "quarts de finale")
  }
