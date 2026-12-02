package tournoi.model

import upickle.default.{read, write}

class ModelSuite extends munit.FunSuite:

  val tournament = Tournament(
    "Tournoi de baby-foot",
    Stage.GroupStage,
    List(Team(1, "Alpha", List("Ana", "Bob")), Team(2, "Bravo", Nil)),
    List(
      Match(1, Phase.Group, 1, 1, 2, Some(Score(3, 1))),
      Match(2, Phase.Group, 2, 2, 1, None)
    )
  )

  test("un tournoi écrit puis relu en JSON est identique") {
    assertEquals(read[Tournament](write(tournament)), tournament)
  }

  test("un tournoi vide écrit puis relu en JSON est identique") {
    val empty = Tournament("Tournoi de baby-foot", Stage.Registration, Nil, Nil)
    assertEquals(read[Tournament](write(empty)), empty)
  }
