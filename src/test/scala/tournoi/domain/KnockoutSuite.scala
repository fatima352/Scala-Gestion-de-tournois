package tournoi.domain

import tournoi.model.*

class KnockoutSuite extends munit.FunSuite:
  private val quarters = (1 to 4).map { position =>
    Match(position, Phase.QuarterFinal, position, position * 2 - 1, position * 2, Some(Score(4, 1)))
  }.toList
  private val group = Match(20, Phase.Group, 1, 1, 2, Some(Score(1, 2)))
  private val semi1 = Match(21, Phase.SemiFinal, 1, 1, 3, Some(Score(2, 1)))
  private val semi2 = Match(22, Phase.SemiFinal, 2, 5, 7, Some(Score(0, 4)))
  private val finalGame = Match(23, Phase.Final, 1, 1, 7, Some(Score(5, 2)))

  private def makeTeams(count: Int): List[Team] =
    (1 to count).map(id => Team(id, s"Équipe $id", Nil)).toList

  private def fullGroupMatches(teams: List[Team]): List[Match] =
    teams
      .combinations(2)
      .zipWithIndex
      .collect { case (List(a, b), idx) =>
        Match(idx + 1, Phase.Group, 1, a.id, b.id, Some(Score(3, 1)))
      }
      .toList

  private def tournament(
      games: List[Match],
      stage: Stage = Stage.Knockout,
      teamCount: Int = 12
  ): Tournament =
    Tournament("Test", stage, makeTeams(teamCount), games)

  test("génère les demi-finales avec 4 équipes et une graine fixe") {
    val teams = makeTeams(4)
    val t = Tournament("Test", Stage.GroupStage, teams, fullGroupMatches(teams))
    val res1 = Knockout.generateKnockout(t, Some(42L))
    val res2 = Knockout.generateKnockout(t, Some(42L))

    assert(res1.isRight)
    assertEquals(res1, res2)
    val drawn = res1.toOption.get
    assertEquals(drawn.stage, Stage.Knockout)
    val semis = drawn.matches.filter(_.phase == Phase.SemiFinal)
    assertEquals(semis.size, 2)
    assert(semis.forall(_.score.isEmpty))
    val ids = semis.flatMap(m => List(m.team1, m.team2))
    assertEquals(ids.distinct.size, 4)
    assert(ids.forall(id => teams.exists(_.id == id)))
  }

  test("génère les quarts de finale avec 10 et 12 équipes sans qualifier les éliminés") {
    List(10, 12).foreach { count =>
      val teams = makeTeams(count)
      val t = Tournament("Test", Stage.GroupStage, teams, fullGroupMatches(teams))
      val drawn = Knockout.generateKnockout(t, Some(100L)).toOption.get
      val qfs = drawn.matches.filter(_.phase == Phase.QuarterFinal)
      assertEquals(qfs.size, 4)
      val qualifiedIds = qfs.flatMap(m => List(m.team1, m.team2))
      assertEquals(qualifiedIds.distinct.size, 8)
    }
  }

  test("refuse de générer le tableau hors étape poule") {
    val t = tournament(Nil, Stage.Registration, 6)
    assertEquals(
      Knockout.generateKnockout(t, Some(1L)).left.map(_.kind),
      Left(ErrorKind.WrongStage)
    )
  }

  test("refuse de générer le tableau s'il reste des matchs de poule sans score") {
    val teams = makeTeams(6)
    val matches =
      fullGroupMatches(teams).updated(0, fullGroupMatches(teams).head.copy(score = None))
    val t = Tournament("Test", Stage.GroupStage, teams, matches)
    assertEquals(
      Knockout.generateKnockout(t, Some(1L)).left.map(_.kind),
      Left(ErrorKind.GroupMatchesRemaining)
    )
  }

  test("annule le tableau et revient à la poule si aucun match du tableau n'a de score") {
    val matches = group :: quarters.map(_.copy(score = None))
    val t = tournament(matches, Stage.Knockout, 12)
    val res = Knockout.cancelKnockout(t)
    assert(res.isRight)
    val updated = res.toOption.get
    assertEquals(updated.stage, Stage.GroupStage)
    assertEquals(updated.matches, List(group))
  }

  test("refuse d'annuler le tableau si un match du tableau a un score ou hors phases finales") {
    val scored = tournament(group :: quarters, Stage.Knockout, 12)
    assertEquals(Knockout.cancelKnockout(scored).left.map(_.kind), Left(ErrorKind.Locked))

    val wrong = tournament(group :: quarters, Stage.GroupStage, 12)
    assertEquals(Knockout.cancelKnockout(wrong).left.map(_.kind), Left(ErrorKind.WrongStage))
  }

  test("renvoie le champion quand la finale est jouée et None sinon") {
    val finished = tournament(List(semi1, semi2, finalGame), Stage.Finished, 6)
    assertEquals(Knockout.champion(finished).map(_.id), Some(1))

    val unfinished = tournament(List(semi1, semi2, finalGame.copy(score = None)), Stage.Knockout, 6)
    assertEquals(Knockout.champion(unfinished), None)
  }

  test("les quatre quarts créent les demi-finales dans l’ordre des positions") {
    val updated = Knockout.advance(tournament(group :: quarters.reverse))
    val semis = updated.matches.filter(_.phase == Phase.SemiFinal)
    assertEquals(
      semis.map(m => (m.id, m.round, m.team1, m.team2, m.score)),
      List((21, 1, 1, 3, None), (22, 2, 5, 7, None))
    )
    assertEquals(updated.matches.head, group)
    assertEquals(updated.stage, Stage.Knockout)
  }

  test("les demi-finales sont créées indépendamment sans déplacer une paire incomplète") {
    val partial = quarters.map(m => if m.id == 1 then m.copy(score = None) else m)
    val updated = Knockout.advance(tournament(partial))
    assertEquals(updated.matches.filter(_.phase == Phase.SemiFinal).map(_.round), List(2))
    assert(!updated.matches.exists(_.phase == Phase.Final))
  }

  test("une position manquante ne rapproche pas deux matchs qui ne sont pas une paire") {
    val updated = Knockout.advance(tournament(quarters.filterNot(_.round == 2)))
    val semis = updated.matches.filter(_.phase == Phase.SemiFinal)
    assertEquals(semis.map(m => (m.round, m.team1, m.team2)), List((2, 5, 7)))
  }

  test("un tableau à quatre qualifiés crée la finale depuis les demi-finales") {
    val updated = Knockout.advance(tournament(List(semi1, semi2)))
    assertEquals(updated.matches.filter(_.phase == Phase.Final), List(finalGame.copy(score = None)))
  }

  test("un tableau complet inchangé préserve identifiants et scores et termine le tournoi") {
    val games = group :: quarters ::: List(semi1, semi2, finalGame)
    val updated = Knockout.advance(tournament(games))
    assertEquals(updated.matches, games)
    assertEquals(updated.stage, Stage.Finished)
    assertEquals(Knockout.advance(updated), updated)
  }

  test("un vainqueur différent recrée le match suivant sans score et supprime ses descendants") {
    val changed = quarters.map(m => if m.id == 1 then m.copy(score = Some(Score(0, 4))) else m)
    val updated = Knockout.advance(
      tournament(group :: changed ::: List(semi1, semi2, finalGame), Stage.Finished)
    )
    assertEquals(updated.matches.find(_.id == 21), Some(semi1.copy(team1 = 2, score = None)))
    assertEquals(updated.matches.find(_.id == 22), Some(semi2))
    assert(!updated.matches.exists(_.phase == Phase.Final))
    assertEquals(updated.stage, Stage.Knockout)
  }

  test("un score corrigé avec le même vainqueur conserve les tours suivants") {
    val changed = quarters.map(m => if m.id == 1 then m.copy(score = Some(Score(9, 0))) else m)
    val updated = Knockout.advance(tournament(changed ::: List(semi1, semi2, finalGame)))
    assertEquals(
      updated.matches.filterNot(_.phase == Phase.QuarterFinal),
      List(semi1, semi2, finalGame)
    )
  }

  test("un score effacé supprime seulement les matchs qui en dépendent") {
    val partial = quarters.map(m => if m.id == 1 then m.copy(score = None) else m)
    val updated =
      Knockout.advance(tournament(partial ::: List(semi1, semi2, finalGame), Stage.Finished))
    assertEquals(updated.matches.filter(_.phase == Phase.SemiFinal), List(semi2))
    assert(!updated.matches.exists(_.phase == Phase.Final))
    assertEquals(updated.stage, Stage.Knockout)
  }

  test("sans finale jouée le tournoi est rouvert et les identifiants sont uniques") {
    val updated = Knockout.advance(
      tournament(quarters ::: List(semi1, semi2, finalGame.copy(score = None)), Stage.Finished)
    )
    assertEquals(updated.stage, Stage.Knockout)
    assertEquals(updated.matches.map(_.id).distinct.size, updated.matches.size)
  }

  test("hors phases finales ou sans match du tableau le tournoi reste inchangé") {
    List(Stage.Registration, Stage.GroupStage).foreach { stage =>
      val initial = tournament(group :: quarters, stage)
      assertEquals(Knockout.advance(initial), initial)
    }
    val empty = tournament(List(group))
    assertEquals(Knockout.advance(empty), empty)
  }
