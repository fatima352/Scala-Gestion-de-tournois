// Vue des équipes : liste, ajout, modification et suppression (INS-05).
package tournoi.ui

import scalafx.Includes.*
import scalafx.scene.Node
import scalafx.scene.control.{
  Alert,
  Button,
  ButtonBar,
  ButtonType,
  Dialog,
  DialogPane,
  Label,
  TextField
}
import scalafx.scene.layout.{HBox, Priority, Region, VBox}
import tournoi.app.AppState
import tournoi.domain.Teams
import tournoi.model.{Stage, Team, Tournament, TournamentError}

final class TeamsView(state: AppState):
  private val closedReason = "Les inscriptions sont fermées."
  private val title = new Label("Équipes") { styleClass += "screen-title" }
  private val count = new Label { styleClass += "subtitle" }
  private val nameField = new TextField { promptText = "Nom de l’équipe" }
  private val playersField = new TextField { promptText = "Joueurs séparés par des virgules" }
  private val addButton = new Button("Ajouter")
  private val addControl = new Style.ExplainedButton(addButton)
  private val error = new ErrorBanner

  private def cell(text: String, classes: String*): Label = new Label(text) {
    styleClass ++= classes
  }

  private def line(cssClass: String, cells: Node*): HBox = new HBox {
    styleClass += cssClass
    children = cells.toList
  }

  private val header = line(
    "standings-header",
    cell("Équipe", "col-team", "standings-header-cell"),
    cell("Joueurs", "standings-header-cell")
  )

  private def parsePlayers(text: String): List[String] =
    text.split(",").toList.map(_.strip()).filter(_.nonEmpty)

  private def applyAction(
      action: Tournament => Either[TournamentError, Tournament]
  )(onSuccess: => Unit): Unit =
    state.update(action) match
      case Left(problem) =>
        error.showError(problem.message)
      case Right(_) =>
        error.clear()
        onSuccess

  private def prepareDialog(dialog: javafx.scene.control.Dialog[?]): Unit =
    val scene = content.delegate.getScene
    dialog.initOwner(scene.getWindow)
    dialog.getDialogPane.getStylesheets.addAll(scene.getStylesheets)
    ()

  private def editTeam(team: Team): Unit =
    val name = new TextField { text = team.name }
    val players = new TextField { text = team.players.mkString(", ") }

    val save = new ButtonType("Enregistrer", ButtonBar.ButtonData.OKDone)
    val cancel = new ButtonType("Annuler", ButtonBar.ButtonData.CancelClose)

    val fields = new VBox {
      children = List(
        new Label("Nom de l’équipe"),
        name,
        new Label("Joueurs séparés par des virgules"),
        players
      )
    }

    val pane = new DialogPane {
      this.content = fields
      buttonTypes ++= List(save.delegate, cancel.delegate)
    }

    val dialog = new Dialog[ButtonType] {
      this.title = "Modifier l’équipe"
      dialogPane = pane
      resultConverter = button => button
    }
    prepareDialog(dialog.delegate)

    val confirmed = dialog.delegate.showAndWait().filter(_.delegate == save.delegate).isPresent
    if confirmed then
      val updatedName = name.text.value
      val updatedPlayers = parsePlayers(players.text.value)
      applyAction(tournament => Teams.updateTeam(tournament, team.id, updatedName, updatedPlayers))(
        ()
      )

  private def confirmRemoval(team: Team): Unit =
    val remove = new ButtonType("Supprimer", ButtonBar.ButtonData.OKDone)
    val cancel = new ButtonType("Annuler", ButtonBar.ButtonData.CancelClose)

    val dialog = new Alert(Alert.AlertType.Confirmation) {
      this.title = "Supprimer l’équipe"
      headerText = s"Supprimer « ${team.name} » ?"
      buttonTypes = List(remove, cancel)
    }
    prepareDialog(dialog.delegate)

    if dialog.showAndWait().exists(_.delegate == remove.delegate) then
      applyAction(tournament => Teams.removeTeam(tournament, team.id))(())

  private def teamRow(team: Team, closed: Boolean): HBox =
    val players = if team.players.isEmpty then "—" else team.players.mkString(", ")
    val edit = new Button("Modifier")
    val remove = new Button("Supprimer")
    edit.onAction = _ => editTeam(team)
    remove.onAction = _ => confirmRemoval(team)

    val editControl = new Style.ExplainedButton(edit)
    val removeControl = new Style.ExplainedButton(remove)
    val reason = Option.when(closed)(closedReason)
    editControl.setReason(reason)
    removeControl.setReason(reason)

    val spacer = new Region
    HBox.setHgrow(spacer, Priority.Always)

    line(
      "standings-row",
      cell(team.name, "col-team", "standings-team"),
      cell(players, "standings-cell"),
      spacer,
      editControl,
      removeControl
    )

  private val table = new VBox { styleClass += "standings-table" }

  private val form = new HBox:
    children = List(nameField, playersField, addControl)
    HBox.setHgrow(nameField, Priority.Always)
    HBox.setHgrow(playersField, Priority.Always)

  val content: Node = new VBox:
    styleClass += "card"
    children = List(title, count, form, error, table)
    VBox.setVgrow(table, Priority.Always)

  /** Affiche le tournoi courant sur le thread JavaFX. */
  def refresh(tournament: Tournament): Unit =
    val closed = tournament.stage != Stage.Registration
    val teams = Teams.listTeams(tournament)
    table.children =
      if teams.isEmpty then List(header, cell("Aucune équipe inscrite", "subtitle"))
      else header :: teams.map(team => teamRow(team, closed))

    val total = Teams.teamCount(tournament)
    count.text = s"$total équipes (min ${Teams.minTeams}, max ${Teams.maxTeams})"

    nameField.disable = closed
    playersField.disable = closed

    val reason =
      if closed then Some(closedReason)
      else if total >= Teams.maxTeams then Some("Le nombre maximum d’équipes est atteint.")
      else None

    addControl.setReason(reason)

  addButton.onAction = _ =>
    val name = nameField.text.value
    val players = parsePlayers(playersField.text.value)

    applyAction(tournament => Teams.addTeam(tournament, name, players)) {
      nameField.clear()
      playersField.clear()
    }
