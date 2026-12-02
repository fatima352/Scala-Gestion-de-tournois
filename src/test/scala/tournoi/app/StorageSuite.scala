package tournoi.app

import java.nio.file.{Files, Path}
import java.util.concurrent.ConcurrentLinkedQueue
import munit.FunSuite
import scala.util.Using
import tournoi.model.{Stage, Team, Tournament}

class StorageSuite extends FunSuite:
  private val emptyTournament = Tournament("Tournoi de baby-foot", Stage.Registration, Nil, Nil)

  private def withSavePath(test: Path => Unit): Unit =
    val directory = Files.createTempDirectory("tournoi-test-")
    try test(directory.resolve("tournoi.json"))
    finally
      Using.resource(Files.list(directory)) { files =>
        files.forEach(path => Files.delete(path))
      }
      Files.delete(directory)

  test("un fichier absent laisse démarrer un tournoi vide") {
    withSavePath { path =>
      assertEquals(Storage.load(path), Right(emptyTournament))
      assert(Files.notExists(path))
    }
  }

  test("un fichier illisible est refusé et son contenu est préservé") {
    withSavePath { path =>
      val invalidJson = "{invalide"
      Files.writeString(path, invalidJson)

      assert(Storage.load(path).left.exists(_.contains("Impossible de charger le tournoi")))
      assertEquals(Files.readString(path), invalidJson)
    }
  }

  test("la fermeture attend les sauvegardes et le dernier état est rechargé") {
    withSavePath { path =>
      val errors = new ConcurrentLinkedQueue[String]()
      val first = Team(1, "Tigres", Nil)
      val second = Team(2, "Lions", List("Ana"))
      val expected = emptyTournament.copy(teams = List(first, second))

      Using.resource(new Storage.Writer(path, message => { errors.add(message); () })) { writer =>
        val state = new AppState(emptyTournament, writer.enqueue)
        assert(state.update(t => Right(t.copy(teams = t.teams :+ first))).isRight)
        assert(state.update(t => Right(t.copy(teams = t.teams :+ second))).isRight)
      }

      assert(errors.isEmpty, errors.toString)
      assertEquals(Storage.load(path), Right(expected))
      Using.resource(Files.list(path.getParent)) { files =>
        assertEquals(files.count(), 1L)
      }
    }
  }
