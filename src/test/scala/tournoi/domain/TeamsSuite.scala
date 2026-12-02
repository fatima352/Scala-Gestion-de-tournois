package tournoi.domain

import munit.FunSuite
import tournoi.model.{ErrorKind, Stage, Team, Tournament}

class TeamsSuite extends FunSuite:
  private val empty = Tournament("Tournoi de baby-foot", Stage.Registration, Nil, Nil)
  private val registered = empty.copy(teams = List(Team(4, "Tigres", Nil)))

  test("ajoute l’équipe en fin de liste avec le prochain identifiant et ses joueurs") {
    val expected = registered.copy(
      teams = registered.teams :+ Team(5, "Lions", List("Ana", "Léo"))
    )

    assertEquals(Teams.addTeam(registered, "  Lions  ", List("Ana", "Léo")), Right(expected))
  }

  test("la première équipe reçoit l’identifiant 1 et les joueurs sont facultatifs") {
    val expected = empty.copy(teams = List(Team(1, "AB", Nil)))

    assertEquals(Teams.addTeam(empty, "AB"), Right(expected))
  }

  test("accepte 30 caractères et refuse les noms en dehors des limites") {
    assert(Teams.addTeam(empty, "a" * 30).isRight)

    List("  ", " a ", "a" * 31).foreach { name =>
      assertEquals(Teams.addTeam(empty, name).left.map(_.kind), Left(ErrorKind.InvalidName))
    }
  }

  test("refuse un doublon malgré les différences de casse et d’espaces") {
    val result = Teams.addTeam(registered, "  TIGRES  ")

    assertEquals(result.left.map(_.kind), Left(ErrorKind.DuplicateName))
  }

  test("accepte la douzième équipe et refuse la treizième") {
    val eleven = empty.copy(teams = (1 to 11).toList.map(id => Team(id, s"Équipe $id", Nil)))
    val twelve = eleven.copy(teams = eleven.teams :+ Team(12, "Lions", Nil))

    assertEquals(Teams.addTeam(eleven, "Lions"), Right(twelve))
    assertEquals(Teams.addTeam(twelve, "Lynx").left.map(_.kind), Left(ErrorKind.TeamCount))
  }

  test("refuse un ajout après la fermeture des inscriptions") {
    val started = registered.copy(stage = Stage.GroupStage)

    assertEquals(Teams.addTeam(started, "Lions").left.map(_.kind), Left(ErrorKind.WrongStage))
  }
