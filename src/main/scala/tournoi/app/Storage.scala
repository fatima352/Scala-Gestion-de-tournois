// Chargement du tournoi depuis le fichier JSON (SOC-04).
package tournoi.app

import java.nio.file.{Files, Path}
import scala.util.Try
import tournoi.model.{Stage, Tournament}
import upickle.default.read

object Storage:
  val defaultPath: Path = Path.of("data", "tournoi.json")

  private val emptyTournament = Tournament("Tournoi de baby-foot", Stage.Registration, Nil, Nil)

  /** Charge le tournoi ou renvoie un message d’erreur si le fichier est illisible. */
  def load(path: Path = defaultPath): Either[String, Tournament] =
    Try {
      if Files.notExists(path) then emptyTournament
      else read[Tournament](Files.readString(path))
    }.toEither.left.map { error =>
      s"Impossible de charger le tournoi ($path) : ${error.getMessage}"
    }