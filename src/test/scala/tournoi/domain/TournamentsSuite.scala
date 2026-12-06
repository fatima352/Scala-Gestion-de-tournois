package tournoi.domain

import munit.FunSuite
import tournoi.model.{Match, Phase, Score, Stage, Team, Tournament}

class TournamentsSuite extends FunSuite:
  private val teams = (1 to 4).toList.map(id => Team(id, s"Équipe $id", List("Ana")))
  private val finalMatch = Match(7, Phase.Final, 1, 1, 2, Some(Score(10, 8)))

  private def tournamentAt(stage: Stage): Tournament =
    Tournament("Coupe du labo", stage, teams, List(finalMatch))

  test("le tournoi vide est aux inscriptions, sans équipe ni match") {
    assertEquals(
      Tournaments.empty(Tournaments.defaultName),
      Tournament("Tournoi de baby-foot", Stage.Registration, Nil, Nil)
    )
  }

  test("un nouveau tournoi depuis n'importe quelle étape repart vide aux inscriptions") {
    Stage.values.toList.foreach { stage =>
      assertEquals(
        Tournaments.newTournament(tournamentAt(stage)),
        Tournament("Coupe du labo", Stage.Registration, Nil, Nil)
      )
    }
  }

  test("un nouveau tournoi garde le nom du tournoi") {
    assertEquals(Tournaments.newTournament(tournamentAt(Stage.Finished)).name, "Coupe du labo")
  }

  test("un nouveau tournoi sur un tournoi déjà vide ne change rien") {
    val empty = Tournaments.empty("Coupe du labo")
    assertEquals(Tournaments.newTournament(empty), empty)
  }
