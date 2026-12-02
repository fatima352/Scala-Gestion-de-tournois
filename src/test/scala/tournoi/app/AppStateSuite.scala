package tournoi.app

import java.util.concurrent.{Callable, CountDownLatch, Executors, TimeUnit}
import munit.FunSuite
import tournoi.model.*

class AppStateSuite extends FunSuite:
  private val teams = (1 to 12).toList.map(id => Team(id, s"Équipe $id", Nil))

  private val matches = teams
    .combinations(2)
    .zipWithIndex
    .map { (pair, index) =>
      Match(index + 1, Phase.Group, 1, pair.head.id, pair(1).id, None)
    }
    .toList

  private val initial = Tournament("Tournoi", Stage.GroupStage, teams, matches)
  private val unknownMatch = TournamentError(ErrorKind.MatchNotFound, "Match introuvable.")

  private def record(id: Int, score: Score)(
      tournament: Tournament
  ): Either[TournamentError, Tournament] =
    tournament.matches.find(_.id == id).toRight(unknownMatch).map { found =>
      val updated = tournament.matches.map { game =>
        if game.id == found.id then game.copy(score = Some(score))
        else game
      }
      tournament.copy(matches = updated)
    }

  private def parallel[A](jobs: List[() => A]): List[A] =
    val pool = Executors.newFixedThreadPool(8)
    val start = new CountDownLatch(1)
    try
      val tasks = jobs.map { job =>
        pool.submit(
          new Callable[A]:
            override def call(): A =
              start.await()
              job()
        )
      }
      start.countDown()
      tasks.map(_.get(10, TimeUnit.SECONDS))
    finally
      pool.shutdownNow()
      ()

  test("conserve les 66 scores enregistrés en parallèle") {
    val state = new AppState(initial)
    val expected = matches.map(game => game.id -> Score(game.id, 0)).toMap
    assertEquals(expected.size, 66)

    val jobs = matches.map(game => () => state.update(record(game.id, expected(game.id))))
    assert(parallel(jobs).forall(_.isRight))

    val actual = state.current.matches.flatMap(game => game.score.map(game.id -> _)).toMap
    assertEquals(actual, expected)
  }

  test("deux écritures concurrentes sur le même match laissent un score entier") {
    val state = new AppState(initial)
    val scores = List(Score(10, 1), Score(2, 9))

    val results = parallel(scores.map(score => () => state.update(record(1, score))))
    assert(results.forall(_.isRight))

    val finalScore = state.current.matches.find(_.id == 1).flatMap(_.score)
    assert(finalScore.exists(scores.contains))
  }

  test("un refus concurrent ne perd aucune action acceptée") {
    val state = new AppState(initial)
    val accepted = matches.take(8)
    val jobs = accepted.map(game => () => state.update(record(game.id, Score(3, 0))))
    val refused = () => state.update(record(999, Score(3, 0)))

    val results = parallel(refused :: jobs)
    assertEquals(results.head, Left(unknownMatch))
    assert(results.tail.forall(_.isRight))
    assertEquals(
      state.current.matches.filter(_.score.nonEmpty).map(_.id),
      accepted.map(_.id)
    )
  }
