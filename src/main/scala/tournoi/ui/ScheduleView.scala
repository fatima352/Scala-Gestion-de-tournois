// Vue Calendrier (CAL-04, CAL-05). Propriétaire : Personne 2.
// Maquette « Écran 2 – Calendrier » : matchs de poule groupés par journée.
// Les boutons Générer et Annuler restent désactivés tant que le domaine Schedule (Personne 2)
// ne fournit pas generateSchedule et cancelSchedule : il suffira alors de les brancher ici.
package tournoi.ui

import scalafx.Includes.*
import scalafx.scene.Node
import scalafx.scene.control.ScrollPane
import scalafx.scene.layout.{HBox, Priority, VBox}
import tournoi.app.AppState
import tournoi.domain.Scores
import tournoi.domain.Scores.MatchDetails
import tournoi.model.{Phase, Tournament}

final class ScheduleView(state: AppState, messages: MessageBar):
  private val pendingReason = "Le module Calendrier (Personne 2) n’est pas encore disponible."

  private val generateControl = new Style.ExplainedButton(
    Style.primaryButton("Générer le calendrier")(() => ())
  )
  private val cancelControl = new Style.ExplainedButton(
    Style.secondaryButton("Annuler le calendrier")(() => ())
  )
  generateControl.setReason(Some(pendingReason))
  cancelControl.setReason(Some(pendingReason))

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

  private def dayGroup(day: Int, rows: List[MatchDetails]): VBox =
    new VBox:
      styleClass += "day-group"
      children = Style.band(s"Journée $day") :: rows.sortBy(_.game.id).map(matchRow)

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
    val played = groupMatches.count(_.game.score.isDefined)
    subtitle.text =
      if groupMatches.isEmpty then "Aucun calendrier généré"
      else s"$played / ${groupMatches.size} matchs joués · ${byDay.size} journées"
    actions.children = List(if groupMatches.isEmpty then generateControl else cancelControl)
    days.children =
      if groupMatches.isEmpty then
        List(
          Style.label(
            "Le calendrier sera généré quand au moins 4 équipes seront inscrites.",
            "empty-text"
          )
        )
      else byDay.map((day, rows) => dayGroup(day, rows))
