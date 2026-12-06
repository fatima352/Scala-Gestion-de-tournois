// Vue Calendrier (CAL-04, CAL-05). Propriétaire : Personne 2.
// Maquette « Écran 2 – Calendrier » : matchs de poule groupés par journée.
package tournoi.ui

import scalafx.Includes.*
import scalafx.scene.Node
import scalafx.scene.control.{Alert, ButtonType, ScrollPane}
import scalafx.scene.layout.{HBox, Priority, VBox}
import tournoi.app.AppState
import tournoi.domain.{Schedule, Scores, Teams}
import tournoi.domain.Scores.MatchDetails
import tournoi.model.{Phase, Stage, Tournament}

final class ScheduleView(state: AppState, messages: MessageBar):
  private def run(
      action: Tournament => Either[tournoi.model.TournamentError, Tournament],
      success: String
  ): Unit =
    state.update(action) match
      case Left(problem) => messages.showError(problem.message)
      case Right(_)      => messages.showInfo(success)

  private def confirmCancel(): Unit =
    val alert = new Alert(Alert.AlertType.Confirmation):
      title = "Annuler le calendrier"
      headerText = "Annuler le calendrier de poule ?"
      contentText = "Les matchs de poule seront supprimés."
    if alert.showAndWait().contains(ButtonType.OK) then
      run(Schedule.cancelSchedule, "Calendrier annulé.")

  private val generateControl = new Style.ExplainedButton(
    Style.primaryButton("Générer le calendrier")(() =>
      run(Schedule.generateSchedule, "Calendrier généré.")
    )
  )
  private val cancelControl = new Style.ExplainedButton(
    Style.secondaryButton("Annuler le calendrier")(() => confirmCancel())
  )

  private def status(details: MatchDetails): Node =
    details.game.score match
      case Some(score) => Style.label(Style.scoreText(score), "cell-text", "schedule-col-status")
      case None        => Style.label("à jouer", "cell-muted", "schedule-col-status")

  private def matchRow(details: MatchDetails): HBox =
    new HBox:
      styleClass ++= List("table-row", "schedule-row")
      children = List(
        Style.label(s"Match ${details.game.id}", "cell-secondary", "schedule-col-number"),
        Style.label(details.team1Name, "cell-text", "schedule-col-team"),
        Style.label("contre", "cell-muted", "schedule-col-versus"),
        Style.label(details.team2Name, "cell-text", "schedule-col-team"),
        status(details)
      )

  private def dayGroup(tournament: Tournament, day: Int, rows: List[MatchDetails]): VBox =
    new VBox:
      styleClass += "day-group"
      val resting = Schedule.restingTeams(tournament, day)
      val restLabel = Option
        .when(resting.nonEmpty)(
          Style.label(s"Au repos : ${resting.map(_.name).mkString(", ")}", "cell-secondary")
        )
        .toList
      children =
        List(Style.band(s"Journée $day")) ++ rows.sortBy(_.game.id).map(matchRow) ++ restLabel

  private val subtitle = Style.label("", "subtitle")
  private val actions = new HBox
  private val days = new VBox:
    styleClass += "day-list"
  private val scroll = new ScrollPane:
    styleClass += "plain-scroll"
    this.content = days
    fitToWidth = true

  /** Carte de l'écran Calendrier à placer dans la fenêtre (CAL-05). */
  val content: Node = new VBox:
    styleClass += "card"
    children = List(
      Style.cardHeader(Style.label("Calendrier", "screen-title"), subtitle, List(actions)),
      scroll
    )
    VBox.setVgrow(scroll, Priority.Always)

  /** Affiche les matchs de poule par journée et le compteur « x / y matchs joués » (CAL-04). */
  def refresh(tournament: Tournament): Unit =
    val groupMatches = Scores.listMatches(tournament).filter(_.game.phase == Phase.Group)
    val byDay = groupMatches.groupBy(_.game.round).toList.sortBy(_._1)
    val (played, unplayed) = Schedule.partitionMatches(tournament)
    subtitle.text =
      if groupMatches.isEmpty then "Aucun calendrier généré"
      else s"${played.size} / ${played.size + unplayed.size} matchs joués · ${byDay.size} journées"
    val generateReason =
      if tournament.stage != Stage.Registration then Some("Les inscriptions sont fermées.")
      else if !Teams.canStart(tournament) then Some("Il faut entre 4 et 12 équipes.")
      else None
    val cancelReason =
      if tournament.stage != Stage.GroupStage then
        Some("L’annulation est disponible pendant la poule.")
      else if played.nonEmpty then Some("Des scores sont déjà saisis.")
      else None
    generateControl.setReason(generateReason)
    cancelControl.setReason(cancelReason)
    actions.children = List(if groupMatches.isEmpty then generateControl else cancelControl)
    days.children =
      if groupMatches.isEmpty then
        List(
          Style.label(
            "Le calendrier sera généré quand au moins 4 équipes seront inscrites.",
            "empty-text"
          )
        )
      else byDay.map((day, rows) => dayGroup(tournament, day, rows))
