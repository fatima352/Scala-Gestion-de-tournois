// Fenêtre principale et cycle de vie de la sauvegarde (SOC-04, SOC-05).
package tournoi.app

import java.util.concurrent.atomic.AtomicReference
import scalafx.Includes.*
import scalafx.application.{JFXApp3, Platform}
import scalafx.scene.{Node, Scene}
import scalafx.scene.control.{Alert, Label, Tab, TabPane}
import scalafx.scene.layout.{Priority, VBox}
import tournoi.model.{Stage, Tournament}
import tournoi.ui.{ScoresView, StandingsView, TeamsView}

object Main extends JFXApp3:
  private val writer = new AtomicReference(Option.empty[Storage.Writer])

  private def showSaveError(message: String): Unit =
    val alert = new Alert(Alert.AlertType.Error):
      title = "Erreur de sauvegarde"
      headerText = "Le tournoi n’a pas pu être sauvegardé."
      contentText = message
    alert.showAndWait()
    ()

  private def stageLabel(stage: Stage): String = stage match
    case Stage.Registration => "Inscriptions"
    case Stage.GroupStage   => "Poule"
    case Stage.Knockout     => "Phases finales"
    case Stage.Finished     => "Terminé"

  private def screenTab(name: String, view: Node): Tab = new Tab:
    text = name
    closable = false
    content = view

  private def open(tournament: Tournament): Unit =
    val storage = new Storage.Writer(
      Storage.defaultPath,
      message =>
        Platform.runLater(
          new Runnable:
            override def run(): Unit = showSaveError(message)
        )
    )
    writer.set(Some(storage))

    val state = new AppState(tournament, storage.enqueue)
    val teams = new TeamsView(state)
    val standings = new StandingsView
    val scores = new ScoresView(state)

    val heading = new Label:
      styleClass += "screen-title"

    val step = new Label:
      styleClass += "subtitle"

    val navigation = new TabPane:
      tabs ++= List(
        screenTab("Équipes", teams.content),
        screenTab("Calendrier", new Label("Calendrier en cours de développement.")),
        screenTab("Scores", scores.content),
        screenTab("Classement", standings.content),
        screenTab("Phases finales", new Label("Phases finales en cours de développement."))
      )

    stage = new JFXApp3.PrimaryStage:
      resizable = true
      scene = new Scene:
        stylesheets = Option(Main.getClass.getResource("/style.css"))
          .map(_.toExternalForm)
          .toList
        root = new VBox:
          children = List(heading, step, navigation)
          VBox.setVgrow(navigation, Priority.Always)

    def refresh(): Unit =
      val current = state.current
      stage.title = current.name
      heading.text = current.name
      step.text = s"Étape : ${stageLabel(current.stage)}"
      teams.refresh(current)
      standings.refresh(current)
      scores.refresh(current)

    state.subscribe(() =>
      Platform.runLater(
        new Runnable:
          override def run(): Unit = refresh()
      )
    )
    refresh()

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
