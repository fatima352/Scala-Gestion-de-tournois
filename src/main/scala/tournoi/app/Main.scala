// Fenêtre principale et cycle de vie de la sauvegarde (SOC-04, SOC-05).
// Mise en page de la maquette : en-tête (titre, badge d'étape, bouton « Nouveau tournoi »),
// parcours, écran, barre de message (SOC-10 pour le bouton).
package tournoi.app

import java.util.concurrent.atomic.AtomicReference
import scalafx.Includes.*
import scalafx.application.{JFXApp3, Platform}
import scalafx.beans.property.ObjectProperty
import scalafx.scene.{Node, Scene}
import scalafx.scene.control.Alert
import scalafx.scene.layout.{HBox, Priority, StackPane, VBox}
import tournoi.domain.Tournaments
import tournoi.model.{Tournament, TournamentError}
import tournoi.ui.{
  KnockoutView,
  MessageBar,
  Popup,
  ScheduleView,
  ScoresView,
  StandingsView,
  StepBar,
  Style,
  TeamsView
}

object Main extends JFXApp3:
  private val writer = new AtomicReference(Option.empty[Storage.Writer])

  private def showSaveError(message: String): Unit =
    val alert = new Alert(Alert.AlertType.Error):
      title = "Erreur de sauvegarde"
      headerText = "Le tournoi n’a pas pu être sauvegardé."
      contentText = message
    alert.showAndWait()
    ()

  private def onJavaFxThread(action: () => Unit): Unit =
    Platform.runLater(
      new Runnable:
        override def run(): Unit = action()
    )

  // Nouveau tournoi ne peut pas échouer : on compose la fonction pure avec Right
  // pour obtenir une action au format attendu par AppState.update.
  private val restart: Tournament => Either[TournamentError, Tournament] =
    (Tournaments.newTournament: Tournament => Tournament).andThen(Right(_))

  /** Popup de confirmation puis remise à zéro du tournoi ; `onDone` affiche l'écran Équipes
    * (SOC-10).
    */
  private def confirmNewTournament(
      state: AppState,
      popup: Popup,
      messages: MessageBar,
      onDone: () => Unit
  ): Unit =
    def confirm(): Unit =
      popup.close()
      state.update(restart).foreach { _ =>
        onDone()
        messages.showInfo("Nouveau tournoi : inscrivez les équipes.")
      }

    popup.open(
      Style.popupCard(
        "Commencer un nouveau tournoi ?",
        List(
          Style.label(
            "Toutes les équipes et tous les matchs seront effacés. Cette action est définitive.",
            "popup-text"
          ),
          Style.popupButtons(
            Style.secondaryButton("Annuler")(() => popup.close()),
            Style.primaryButton("Effacer et recommencer")(() => confirm())
          )
        )
      )
    )

  private def open(tournament: Tournament): Unit =
    val storage = new Storage.Writer(
      Storage.defaultPath,
      message => onJavaFxThread(() => showSaveError(message))
    )
    writer.set(Some(storage))

    val state = new AppState(tournament, storage.enqueue)
    val popup = new Popup
    val messages = new MessageBar
    val teams = new TeamsView(state, popup, messages)
    val schedule = new ScheduleView(state, messages)
    val scores = new ScoresView(state, popup, messages)
    val standings = new StandingsView
    val knockout = new KnockoutView(state, messages)

    // Écran affiché : état de l'interface seulement, jamais sauvegardé.
    val selected = ObjectProperty(Navigation.defaultScreen(tournament.stage))

    def screenContent(screen: Screen): Node = screen match
      case Screen.Teams     => teams.content
      case Screen.Schedule  => schedule.content
      case Screen.Scores    => scores.content
      case Screen.Standings => standings.content
      case Screen.Knockout  => knockout.content

    val heading = Style.label("", "app-title")
    val badge = Style.label("", "badge")
    val newTournamentButton = Style.secondaryButton("Nouveau tournoi")(() =>
      confirmNewTournament(state, popup, messages, () => selected.value = Screen.Teams)
    )
    val header = new HBox:
      styleClass += "app-header"
      children = List(heading, Style.spacer(), badge, newTournamentButton)

    val body = new StackPane:
      styleClass += "screen-body"
      vgrow = Priority.Always

    def refresh(): Unit =
      val current = state.current
      stage.title = current.name
      heading.text = current.name
      badge.text = s"Étape : ${Navigation.stageLabel(current.stage)}"
      steps.refresh(current, selected.value)
      body.children = List(screenContent(selected.value))
      messages.refresh(Navigation.hint(current))
      teams.refresh(current)
      schedule.refresh(current)
      scores.refresh(current)
      standings.refresh(current)
      knockout.refresh(current)

    lazy val steps: StepBar = new StepBar(screen =>
      selected.value = screen
      refresh()
    )

    val page = new VBox:
      styleClass += "page"
      children = List(header, steps.content, body, messages.content)

    stage = new JFXApp3.PrimaryStage:
      resizable = true
      width = 1100
      height = 760
      scene = new Scene:
        stylesheets = Option(Main.getClass.getResource("/style.css"))
          .map(_.toExternalForm)
          .toList
        root = new StackPane:
          children = List(page, popup.layer)

    state.subscribe(() => onJavaFxThread(() => refresh()))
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
