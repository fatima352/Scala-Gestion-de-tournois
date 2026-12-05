// Vue des équipes : liste, ajout, modification et suppression (INS-05).
// Maquettes : « Écran 1 – Équipes », « Fenêtre – Ajouter une équipe », « Fenêtre – Supprimer ».
package tournoi.ui

import scalafx.Includes.*
import scalafx.scene.Node
import scalafx.scene.control.{Button, Label, TextField}
import scalafx.scene.layout.{HBox, Priority, VBox}
import tournoi.app.AppState
import tournoi.domain.Teams
import tournoi.model.{Stage, Team, Tournament, TournamentError}

final class TeamsView(state: AppState, popup: Popup, messages: MessageBar):
  private val closedReason = "Les inscriptions sont fermées."

  private val count = Style.label("", "subtitle")
  private val addButton = Style.primaryButton("Ajouter une équipe")(() => openTeamForm(None))
  private val addControl = new Style.ExplainedButton(addButton)
  private val table = new VBox

  private def parsePlayers(text: String): List[String] =
    text.split(",").toList.map(_.strip()).filter(_.nonEmpty)

  private def header: HBox =
    new HBox:
      styleClass += "table-header"
      children = List(
        Style.label("Nom", "table-header-cell", "teams-col-name"),
        Style.label("Joueurs", "table-header-cell", "teams-col-players"),
        Style.label("Actions", "table-header-cell")
      )

  // Champ du formulaire d'équipe : libellé au-dessus du champ.
  private def labelled(title: String, input: TextField, extra: List[Node]): VBox =
    new VBox(6):
      children = Style.label(title, "field-label") :: input :: extra

  // Popup d'ajout (team vide) ou de modification d'une équipe.
  private def openTeamForm(team: Option[Team]): Unit =
    val name = Style.field("Nom de l’équipe", team.map(_.name).getOrElse(""))
    val players = Style.field("Nom 1, Nom 2", team.map(_.players.mkString(", ")).getOrElse(""))
    val error = Style.label("", "field-error")
    Style.showFieldError(error, List(name), None)

    def save(): Unit =
      val playerList = parsePlayers(players.text.value)
      val action: Tournament => Either[TournamentError, Tournament] = team match
        case Some(existing) =>
          tournament => Teams.updateTeam(tournament, existing.id, name.text.value, playerList)
        case None => tournament => Teams.addTeam(tournament, name.text.value, playerList)
      state.update(action) match
        case Left(problem) => Style.showFieldError(error, List(name), Some(problem.message))
        case Right(_) =>
          popup.close()
          val verb = if team.isDefined then "modifiée" else "ajoutée"
          messages.showInfo(s"Équipe $verb : ${name.text.value.strip()}.")

    name.onAction = _ => save()
    players.onAction = _ => save()
    val title = if team.isDefined then "Modifier l’équipe" else "Ajouter une équipe"
    popup.open(
      Style.popupCard(
        title,
        List(
          labelled("Nom de l’équipe", name, List(error)),
          labelled("Joueurs (facultatif)", players, Nil),
          Style.popupButtons(
            Style.secondaryButton("Annuler")(() => popup.close()),
            Style.primaryButton("Enregistrer")(() => save())
          )
        )
      )
    )
    name.requestFocus()

  private def openRemoval(team: Team): Unit =
    def remove(): Unit =
      state.update(tournament => Teams.removeTeam(tournament, team.id)) match
        case Left(problem) =>
          popup.close()
          messages.showError(problem.message)
        case Right(_) =>
          popup.close()
          messages.showInfo(s"Équipe supprimée : ${team.name}.")

    popup.open(
      Style.popupCard(
        s"Supprimer ${team.name} ?",
        List(
          Style
            .label("L’équipe sera retirée du tournoi. Cette action est définitive.", "popup-text"),
          Style.popupButtons(
            Style.secondaryButton("Annuler")(() => popup.close()),
            Style.primaryButton("Supprimer")(() => remove())
          )
        )
      )
    )

  private def action(button: Button, closed: Boolean): Style.ExplainedButton =
    val control = new Style.ExplainedButton(button)
    control.setReason(Option.when(closed)(closedReason))
    control

  private def teamRow(team: Team, closed: Boolean): HBox =
    val players = if team.players.isEmpty then "—" else team.players.mkString(", ")
    new HBox:
      styleClass += "table-row"
      children = List(
        Style.label(team.name, "cell-text", "teams-col-name"),
        Style.label(players, "cell-secondary", "teams-col-players"),
        new HBox(18):
          children = List(
            action(Style.linkButton("Modifier")(() => openTeamForm(Some(team))), closed),
            action(Style.dangerLinkButton("Supprimer")(() => openRemoval(team)), closed)
          )
      )

  private val list = new VBox:
    styleClass += "teams-table"
    children = List(table)

  /** Carte de l'écran Équipes à placer dans la fenêtre (INS-05). */
  val content: Node = new VBox:
    styleClass += "card"
    children = List(
      Style.cardHeader(Style.label("Équipes", "screen-title"), count, List(addControl)),
      list
    )
    VBox.setVgrow(list, Priority.Always)

  /** Affiche le tournoi courant sur le thread JavaFX (INS-04, INS-05). */
  def refresh(tournament: Tournament): Unit =
    val closed = tournament.stage != Stage.Registration
    val teams = Teams.listTeams(tournament)
    table.children =
      if teams.isEmpty then List(header, Style.label("Aucune équipe inscrite.", "empty-text"))
      else header :: teams.map(team => teamRow(team, closed))

    val total = Teams.teamCount(tournament)
    count.text = s"$total équipes (min ${Teams.minTeams}, max ${Teams.maxTeams})"

    val reason =
      if closed then Some(closedReason)
      else if total >= Teams.maxTeams then Some("Le nombre maximum d’équipes est atteint.")
      else None
    addControl.setReason(reason)
