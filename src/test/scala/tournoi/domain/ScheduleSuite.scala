package tournoi.domain

import tournoi.model.{ErrorKind, Phase, Score, Stage, Team, Tournament}

class ScheduleSuite extends munit.FunSuite:
  private def tournament(n: Int): Tournament =
    Tournament(
      "Tournoi",
      Stage.Registration,
      (1 to n).toList.map(i => Team(i, s"Équipe $i", Nil)),
      Nil
    )

  test("génère toutes les rencontres pour chaque nombre d’équipes autorisé") {
    (4 to 12).foreach { n =>
      val initial = tournament(n)
      val result = Schedule.generateSchedule(initial).toOption.get
      val games = result.matches
      assertEquals(result.stage, Stage.GroupStage)
      assertEquals(games.size, n * (n - 1) / 2)
      assertEquals(games.map(_.id), (1 to games.size).toList)
      assert(games.forall(m => m.phase == Phase.Group && m.score.isEmpty && m.team1 != m.team2))
      assertEquals(games.map(m => Set(m.team1, m.team2)).distinct.size, games.size)
      val days = games.groupBy(_.round)
      assertEquals(days.size, if n % 2 == 0 then n - 1 else n)
      days.foreach { (day, matches) =>
        val participants = matches.flatMap(m => List(m.team1, m.team2))
        assertEquals(participants.distinct.size, participants.size)
        assertEquals(Schedule.restingTeams(result, day).size, n % 2)
      }
      assertEquals(Schedule.generateSchedule(initial), Right(result))
    }
  }

  test("refuse la génération hors inscriptions ou avec un effectif invalide") {
    assertEquals(
      Schedule
        .generateSchedule(tournament(4).copy(stage = Stage.GroupStage))
        .swap
        .toOption
        .map(_.kind),
      Some(ErrorKind.WrongStage)
    )
    List(0, 3, 13).foreach(n =>
      assertEquals(
        Schedule.generateSchedule(tournament(n)).swap.toOption.map(_.kind),
        Some(ErrorKind.TeamCount)
      )
    )
  }

  test("annule une poule sans score et permet de la régénérer") {
    val initial = tournament(5)
    val generated = Schedule.generateSchedule(initial).toOption.get
    assertEquals(Schedule.cancelSchedule(generated), Right(initial))
    assertEquals(
      Schedule.generateSchedule(Schedule.cancelSchedule(generated).toOption.get),
      Right(generated)
    )
    val (played, pending) = Schedule.partitionMatches(generated)
    assertEquals(played.size, 0)
    assertEquals(pending.size, 10)
  }

  test("refuse l’annulation hors poule et lorsque des scores existent") {
    assertEquals(
      Schedule.cancelSchedule(tournament(4)).swap.toOption.map(_.kind),
      Some(ErrorKind.WrongStage)
    )
    val generated = Schedule.generateSchedule(tournament(4)).toOption.get
    val scored = generated.copy(matches =
      generated.matches.updated(0, generated.matches.head.copy(score = Some(Score(1, 0))))
    )
    assertEquals(Schedule.cancelSchedule(scored).swap.toOption.map(_.kind), Some(ErrorKind.Locked))
    assertEquals(Schedule.partitionMatches(scored)._1.size, 1)
  }
