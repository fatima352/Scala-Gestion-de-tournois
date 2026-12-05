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

  test("modifie une équipe en conservant son identifiant et sa place dans la liste") {
    val lions = Team(5, "Lions", Nil)
    val tournament = registered.copy(teams = registered.teams :+ lions)
    val expected = tournament.copy(teams = List(Team(4, "TIGRES", List("Ana")), lions))

    assertEquals(
      Teams.updateTeam(tournament, 4, "  TIGRES  ", List("Ana")),
      Right(expected)
    )
  }

  test("refuse un nom invalide ou déjà pris par une autre équipe") {
    val tournament = registered.copy(teams = registered.teams :+ Team(5, "Lions", Nil))

    assertEquals(
      Teams.updateTeam(tournament, 4, " L ", Nil).left.map(_.kind),
      Left(ErrorKind.InvalidName)
    )
    assertEquals(
      Teams.updateTeam(tournament, 4, " LIONS ", Nil).left.map(_.kind),
      Left(ErrorKind.DuplicateName)
    )
  }

  test("signale une équipe introuvable avant de valider le nom") {
    assertEquals(
      Teams.updateTeam(registered, 999, "", Nil).left.map(_.kind),
      Left(ErrorKind.TeamNotFound)
    )
  }

  test("refuse la modification après la fermeture des inscriptions") {
    val started = registered.copy(stage = Stage.GroupStage)

    assertEquals(
      Teams.updateTeam(started, 4, "Lions", Nil).left.map(_.kind),
      Left(ErrorKind.WrongStage)
    )
  }

  test("supprime uniquement l’équipe demandée et conserve l’ordre des autres") {
    val lions = Team(5, "Lions", Nil)
    val lynx = Team(6, "Lynx", Nil)
    val tournament = registered.copy(teams = registered.teams ++ List(lions, lynx))
    val expected = tournament.copy(teams = List(registered.teams.head, lynx))

    assertEquals(Teams.removeTeam(tournament, 5), Right(expected))
  }

  test("renvoie une erreur si l’équipe à supprimer est introuvable") {
    assertEquals(
      Teams.removeTeam(registered, 999).left.map(_.kind),
      Left(ErrorKind.TeamNotFound)
    )
  }

  test("refuse la suppression après la fermeture des inscriptions") {
    val started = registered.copy(stage = Stage.GroupStage)

    assertEquals(
      Teams.removeTeam(started, 4).left.map(_.kind),
      Left(ErrorKind.WrongStage)
    )
  }

  test("liste les équipes dans l’ordre d’inscription") {
    val teams = List(Team(4, "Tigres", Nil), Team(5, "Lions", Nil))
    val tournament = empty.copy(teams = teams)

    assertEquals(Teams.listTeams(tournament), teams)
  }

  test("compte les équipes inscrites, y compris dans un tournoi vide") {
    assertEquals(Teams.teamCount(empty), 0)
    assertEquals(Teams.teamCount(registered), 1)
  }

  test("permet de démarrer uniquement pendant les inscriptions avec 4 à 12 équipes") {
    def withTeams(count: Int): Tournament =
      empty.copy(teams = (1 to count).toList.map(id => Team(id, s"Équipe $id", Nil)))

    assert(!Teams.canStart(withTeams(3)))
    assert(Teams.canStart(withTeams(4)))
    assert(Teams.canStart(withTeams(12)))
    assert(!Teams.canStart(withTeams(13)))
    assert(!Teams.canStart(withTeams(4).copy(stage = Stage.GroupStage)))
  }
