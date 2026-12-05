package tournoi.domain

import tournoi.app.AppState
import tournoi.model.*

class ScoresSuite extends munit.FunSuite:
  private val teams = (1 to 12).map(id => Team(id, s"Équipe $id", Nil)).toList
  private val group = Match(1, Phase.Group, 1, 1, 2, None)
  private val semi1 = Match(10, Phase.SemiFinal, 1, 1, 2, Some(Score(5, 1)))
  private val semi2 = Match(11, Phase.SemiFinal, 2, 3, 4, Some(Score(4, 2)))
  private val finalGame = Match(12, Phase.Final, 1, 1, 3, None)

  private def tournament(stage: Stage, games: Match*): Tournament =
    Tournament("Test", stage, teams, games.toList)

  private def success(result: Either[TournamentError, Tournament]): Tournament =
    result.fold(error => fail(error.message), identity)

  private def scoreOf(t: Tournament, id: Int): Option[Score] =
    t.matches.find(_.id == id).flatMap(_.score)

  private def errorKind[A](result: Either[TournamentError, A]): ErrorKind =
    result.swap.toOption.map(_.kind).getOrElse(fail("Une erreur était attendue"))

  test("enregistre les bornes 0 et 99 sans modifier le tournoi initial") {
    val initial = tournament(Stage.GroupStage, group)
    val updated = success(Scores.recordScore(initial, 1, Score(0, 99)))
    assertEquals(scoreOf(updated, 1), Some(Score(0, 99)))
    assertEquals(initial.matches, List(group))
    assertEquals(updated.stage, Stage.GroupStage)
    assertEquals(updated.teams, initial.teams)
  }

  test("corrige un score de poule et conserve les autres matchs") {
    val other = group.copy(id = 2, team1 = 3, team2 = 4, score = Some(Score(2, 3)))
    val initial = tournament(Stage.GroupStage, group.copy(score = Some(Score(1, 2))), other)
    val updated = success(Scores.recordScore(initial, 1, Score(99, 0)))
    assertEquals(scoreOf(updated, 1), Some(Score(99, 0)))
    assertEquals(updated.matches.find(_.id == 2), Some(other))
  }

  test("refuse chaque borne dépassée et les scores nuls") {
    val initial = tournament(Stage.GroupStage, group)
    List(Score(-1, 2), Score(1, -2), Score(100, 2), Score(1, 100), Score(0, 0), Score(99, 99))
      .foreach(score =>
        assertEquals(errorKind(Scores.recordScore(initial, 1, score)), ErrorKind.InvalidScore)
      )
  }

  test("signale explicitement que le match nul est interdit") {
    val error = Scores
      .recordScore(tournament(Stage.GroupStage, group), 1, Score(5, 5))
      .swap
      .toOption
      .getOrElse(fail("Une erreur était attendue"))
    assert(error.message.contains("match nul"))
  }

  test("vérifie l’étape avant l’identifiant et le score") {
    assertEquals(
      errorKind(Scores.recordScore(tournament(Stage.Registration), 999, Score(-1, -1))),
      ErrorKind.WrongStage
    )
    assertEquals(
      errorKind(Scores.clearScore(tournament(Stage.Registration), 999)),
      ErrorKind.WrongStage
    )
  }

  test("vérifie l’existence du match avant la validation du score") {
    val initial = tournament(Stage.GroupStage, group)
    assertEquals(
      errorKind(Scores.recordScore(initial, 999, Score(-1, -1))),
      ErrorKind.MatchNotFound
    )
    assertEquals(errorKind(Scores.clearScore(initial, 999)), ErrorKind.MatchNotFound)
  }

  test("vérifie le score avant le verrouillage") {
    assertEquals(
      errorKind(Scores.recordScore(tournament(Stage.Knockout, group), 1, Score(-1, 2))),
      ErrorKind.InvalidScore
    )
  }

  test("verrouille les scores de poule après génération du tableau et après la finale") {
    List(Stage.Knockout, Stage.Finished).foreach { stage =>
      val initial = tournament(stage, group)
      assertEquals(errorKind(Scores.recordScore(initial, 1, Score(1, 2))), ErrorKind.Locked)
      assertEquals(errorKind(Scores.clearScore(initial, 1)), ErrorKind.Locked)
      assert(Scores.listMatches(initial).forall(_.lockReason.isDefined))
    }
  }

  test("refuse un match du tableau pendant la poule") {
    val initial = tournament(Stage.GroupStage, semi1)
    assertEquals(errorKind(Scores.recordScore(initial, 10, Score(1, 2))), ErrorKind.WrongStage)
    assertEquals(errorKind(Scores.clearScore(initial, 10)), ErrorKind.WrongStage)
  }

  test("efface un score de poule sans toucher aux autres données") {
    val initial = tournament(Stage.GroupStage, group.copy(score = Some(Score(7, 1))))
    assertEquals(success(Scores.clearScore(initial, 1)), initial.copy(matches = List(group)))
  }

  test("effacer un score absent est autorisé") {
    val initial = tournament(Stage.GroupStage, group)
    assertEquals(success(Scores.clearScore(initial, 1)), initial)
  }

  test("la saisie de la seconde demi-finale crée la finale avec les deux vainqueurs") {
    val initial = tournament(Stage.Knockout, semi1, semi2.copy(score = None))
    val updated = success(Scores.recordScore(initial, 11, Score(0, 5)))
    val game = updated.matches.find(_.phase == Phase.Final).getOrElse(fail("Finale absente"))
    assertEquals((game.team1, game.team2, game.score), (1, 4, None))
    assertEquals(updated.stage, Stage.Knockout)
  }

  test("corriger un vainqueur remplace les participants de la finale non jouée") {
    val initial = tournament(Stage.Knockout, semi1, semi2, finalGame)
    val updated = success(Scores.recordScore(initial, 10, Score(0, 9)))
    assertEquals(updated.matches.find(_.id == 12), Some(finalGame.copy(team1 = 2)))
  }

  test("effacer une demi-finale supprime la finale dépendante") {
    val updated =
      success(Scores.clearScore(tournament(Stage.Knockout, semi1, semi2, finalGame), 10))
    assertEquals(scoreOf(updated, 10), None)
    assert(!updated.matches.exists(_.phase == Phase.Final))
  }

  test("un score dans le match suivant bloque correction et effacement") {
    val initial =
      tournament(Stage.Finished, semi1, semi2, finalGame.copy(score = Some(Score(5, 2))))
    assertEquals(errorKind(Scores.recordScore(initial, 10, Score(0, 1))), ErrorKind.Locked)
    assertEquals(errorKind(Scores.clearScore(initial, 10)), ErrorKind.Locked)
    val details = Scores.listMatches(initial).find(_.game.id == 10).getOrElse(fail("Match absent"))
    assert(details.lockReason.exists(_.contains("tour suivant")))
  }

  test("un score dans une autre branche ne verrouille pas le quart concerné") {
    val quarters = (1 to 4).map { position =>
      Match(
        position,
        Phase.QuarterFinal,
        position,
        position * 2 - 1,
        position * 2,
        Some(Score(3, 1))
      )
    }.toList
    val semis = List(
      Match(5, Phase.SemiFinal, 1, 1, 3, None),
      Match(6, Phase.SemiFinal, 2, 5, 7, Some(Score(2, 4)))
    )
    val initial = Tournament("Test", Stage.Knockout, teams, quarters ++ semis)
    val updated = success(Scores.recordScore(initial, 1, Score(0, 2)))
    assertEquals(scoreOf(updated, 1), Some(Score(0, 2)))
    assertEquals(scoreOf(updated, 6), Some(Score(2, 4)))
    assertEquals(errorKind(Scores.clearScore(initial, 3)), ErrorKind.Locked)
  }

  test("la finale jouée termine le tournoi, reste corrigeable et peut être effacée") {
    val initial = tournament(Stage.Knockout, semi1, semi2, finalGame)
    val finished = success(Scores.recordScore(initial, 12, Score(4, 1)))
    assertEquals(finished.stage, Stage.Finished)
    val corrected = success(Scores.recordScore(finished, 12, Score(0, 4)))
    assertEquals(corrected.stage, Stage.Finished)
    assertEquals(scoreOf(corrected, 12), Some(Score(0, 4)))
    val reopened = success(Scores.clearScore(corrected, 12))
    assertEquals(reopened.stage, Stage.Knockout)
    assertEquals(scoreOf(reopened, 12), None)
    assert(Scores.recordScore(reopened, 10, Score(0, 4)).isRight)
  }

  test("liste tous les matchs avec leurs noms, scores et raisons de verrouillage") {
    val initial = tournament(Stage.Knockout, group, semi1, semi2, finalGame)
    val details = Scores.listMatches(initial)
    assertEquals(details.map(_.game), initial.matches)
    assertEquals(details.head.team1Name, "Équipe 1")
    assertEquals(details.head.team2Name, "Équipe 2")
    assert(details.head.lockReason.isDefined)
    assert(details.tail.forall(_.lockReason.isEmpty))
    assertEquals(Scores.playedMatches(initial), List(semi1, semi2))
  }

  test("un tournoi vide donne des listes vides et une équipe absente reste lisible") {
    val empty = tournament(Stage.GroupStage)
    assertEquals(Scores.listMatches(empty), Nil)
    assertEquals(Scores.playedMatches(empty), Nil)
    val details = Scores.listMatches(empty.copy(matches = List(group.copy(team1 = 99))))
    assertEquals(details.map(_.team1Name), List("Équipe #99"))
  }

  test("les champs acceptent les bornes et les espaces autour d’un entier") {
    assertEquals(Scores.parseScore(" 0 ", "99"), Right(Score(0, 99)))
    assertEquals(Scores.parseScore("99", "0"), Right(Score(99, 0)))
  }

  test("les champs refusent vide, texte, décimales, dépassement et égalité") {
    List("", " ", "abc", "1.5", "1e1", "99999999999999999999", "100", "-1")
      .foreach { invalid =>
        assertEquals(errorKind(Scores.parseScore(invalid, "2")), ErrorKind.InvalidScore)
        assertEquals(errorKind(Scores.parseScore("2", invalid)), ErrorKind.InvalidScore)
      }
    assertEquals(errorKind(Scores.parseScore("2", "2")), ErrorKind.InvalidScore)
  }

  test("AppState publie le score et le classement ensemble, un refus conserve l’état") {
    val state = new AppState(tournament(Stage.GroupStage, group))
    assert(state.update(t => Scores.recordScore(t, 1, Score(2, 0))).isRight)
    assertEquals(Standings.standings(state.current).head.team.id, 1)
    assertEquals(Standings.standings(state.current).head.points, 3)
    val before = state.current
    assert(state.update(t => Scores.recordScore(t, 1, Score(1, 1))).isLeft)
    assertEquals(state.current, before)
  }
