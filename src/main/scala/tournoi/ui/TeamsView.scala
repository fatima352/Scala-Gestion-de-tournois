// Vue des équipes inscrites et formulaire d’ajout (INS-05).
package tournoi.ui

import scalafx.Includes.*
import scalafx.scene.Node
import scalafx.scene.control.{Button, Label, TextField}
import scalafx.scene.layout.{HBox, Priority, VBox}
import tournoi.app.AppState
import tournoi.domain.Teams
import tournoi.model.{Stage, Team, Tournament}

final class TeamsView(state: AppState):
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

  private def teamRow(team: Team): HBox =
    val players = if team.players.isEmpty then "—" else team.players.mkString(", ")
    line(
      "standings-row",
      cell(team.name, "col-team", "standings-team"),
      cell(players, "standings-cell")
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
    val teams = Teams.listTeams(tournament)
    table.children =
      if teams.isEmpty then List(header, cell("Aucune équipe inscrite", "subtitle"))
      else header :: teams.map(teamRow)

    val total = Teams.teamCount(tournament)
    count.text = s"$total équipes (min ${Teams.minTeams}, max ${Teams.maxTeams})"

    val closed = tournament.stage != Stage.Registration
    nameField.disable = closed
    playersField.disable = closed

    val reason =
      if closed then Some("Les inscriptions sont fermées.")
      else if total >= Teams.maxTeams then Some("Le nombre maximum d’équipes est atteint.")
      else None

    addControl.setReason(reason)

  addButton.onAction = _ =>
    val name = nameField.text.value
    val players = playersField.text.value.split(",").toList.map(_.strip()).filter(_.nonEmpty)

    state.update(tournament => Teams.addTeam(tournament, name, players)) match
      case Left(problem) =>
        error.showError(problem.message)
      case Right(_) =>
        error.clear()
        nameField.clear()
        playersField.clear()