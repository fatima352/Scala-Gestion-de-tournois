// Chargement et sauvegarde du tournoi au format JSON (SOC-04).
package tournoi.app

import java.nio.file.{Files, Path, StandardCopyOption}
import java.util.concurrent.{Executors, TimeUnit}
import scala.util.Try
import tournoi.domain.Tournaments
import tournoi.model.Tournament
import upickle.default.{read, write}

object Storage:
  val defaultPath: Path = Path.of("data", "tournoi.json")

  private val emptyTournament = Tournaments.empty(Tournaments.defaultName)

  /** Charge le tournoi ou renvoie un message d’erreur si le fichier est illisible. */
  def load(path: Path = defaultPath): Either[String, Tournament] =
    Try {
      if Files.notExists(path) then emptyTournament
      else read[Tournament](Files.readString(path))
    }.toEither.left.map { error =>
      s"Impossible de charger le tournoi ($path) : ${error.getMessage}"
    }

  private def save(path: Path, tournament: Tournament): Unit =
    val target = path.toAbsolutePath
    val directory = Files.createDirectories(target.getParent)
    val temporary = Files.createTempFile(directory, ".tournoi-", ".tmp")
    try
      Files.writeString(temporary, write(tournament, indent = 2))
      Files.move(
        temporary,
        target,
        StandardCopyOption.ATOMIC_MOVE,
        StandardCopyOption.REPLACE_EXISTING
      )
      ()
    finally Files.deleteIfExists(temporary)

  final class Writer(path: Path, reportError: String => Unit) extends AutoCloseable:
    private val worker = Executors.newSingleThreadExecutor()

    /** Programme une sauvegarde et lit le tournoi courant au moment d’écrire. */
    def enqueue(latest: () => Tournament): Unit =
      worker.execute(() =>
        Try(save(path, latest())).failed.foreach { error =>
          reportError(s"Impossible de sauvegarder le tournoi ($path) : ${error.getMessage}")
        }
      )

    /** Attend la fin des écritures déjà programmées avant la fermeture. */
    override def close(): Unit =
      worker.shutdown()
      worker.awaitTermination(Long.MaxValue, TimeUnit.NANOSECONDS)
      ()
