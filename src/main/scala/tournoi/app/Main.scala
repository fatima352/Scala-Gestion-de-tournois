// Chargement au démarrage et fermeture de la sauvegarde (SOC-04).
package tournoi.app

import java.util.concurrent.atomic.AtomicReference
import scalafx.application.{JFXApp3, Platform}
import scalafx.scene.Scene
import scalafx.scene.control.Alert
import tournoi.model.Tournament

object Main extends JFXApp3:
  private val writer = new AtomicReference(Option.empty[Storage.Writer])

  private def showSaveError(message: String): Unit =
    val alert = new Alert(Alert.AlertType.Error):
      title = "Erreur de sauvegarde"
      headerText = "Le tournoi n’a pas pu être sauvegardé."
      contentText = message
    alert.showAndWait()
    ()

  private def open(tournament: Tournament): Unit =
    val storage = new Storage.Writer(
      Storage.defaultPath,
      message =>
        Platform.runLater(new Runnable:
          override def run(): Unit = showSaveError(message)
        )
    )
    writer.set(Some(storage))

    val state = new AppState(tournament, storage.enqueue)

    stage = new JFXApp3.PrimaryStage:
      title = state.current.name
      scene = new Scene(800, 600)

  /** Charge le tournoi avant d’ouvrir la fenêtre (SOC-04). */
  override def start(): Unit =
    Storage.load() match
      case Right(tournament) => open(tournament)
      case Left(message) =>
        val alert = new Alert(Alert.AlertType.Error):
          title = "Démarrage impossible"
          headerText = "Le tournoi n’a pas pu être chargé."
          contentText = message
        alert.showAndWait()
        Platform.exit()

  /** Attend les sauvegardes déjà demandées à la fermeture (SOC-04). */
  override def stopApp(): Unit =
    writer.getAndSet(None).foreach(_.close())