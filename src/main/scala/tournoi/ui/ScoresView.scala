// Vue Scores (SCO-06, Personne 3) : affichage et actions via AppState uniquement.
// Maquettes : « Écran 3 – Scores » et « Fenêtre – Saisir un score ».
package tournoi.ui

import scalafx.Includes.*
import scalafx.scene.Node
import scalafx.scene.control.ScrollPane
import scalafx.scene.layout.{HBox, Priority, VBox}
import tournoi.app.AppState
import tournoi.domain.Scores
import tournoi.domain.Scores.MatchDetails
import tournoi.model.{ErrorKind, Phase, Tournament}

final class ScoresView(state: AppState, popup: Popup, messages: MessageBar):

  // Titre du bandeau d'un groupe de matchs : « Journée 2 » en poule, nom de la phase ensuite.
  private def groupTitle(details: MatchDetails): String =
    if details.game.phase == Phase.Group then s"Journée ${details.game.round}"
    else Style.phaseName(details.game.phase)

  private def teamClass(details: MatchDetails, teamId: Int): String =
    Style.highlightedTeam(details.game) match
      case Some(winner) if winner == teamId => "cell-strong"
      case Some(_)                          => "cell-secondary"
      case None                             => "cell-text"

  private def badge(details: MatchDetails): Node =
    details.game.score match
      case Some(score) => Style.label(Style.scoreText(score), "score-badge")
      case None        => Style.label("à jouer", "todo-badge")

  // Ligne du popup : nom de l'équipe à gauche, champ du score à droite.
  private def scoreLine(teamName: String, input: Node): HBox =
    new HBox:
      styleClass += "score-popup-line"
      children = List(Style.label(teamName, "cell-text"), Style.spacer(), input)

  private def openScoreForm(details: MatchDetails): Unit =
    val game = details.game
    val first = Style.field("", game.score.map(_.goals1.toString).getOrElse(""))
    val second = Style.field("", game.score.map(_.goals2.toString).getOrElse(""))
    List(first, second).foreach(_.styleClass += "score-field")
    val hint = Style.label("Scores entre 0 et 99, pas de match nul.", "popup-hint")
    val error = Style.label("", "field-error")
    Style.showFieldError(error, List(first, second), None)

    def showProblem(kind: ErrorKind, message: String): Unit =
      val fields = if kind == ErrorKind.InvalidScore then List(first, second) else Nil
      Style.showFieldError(error, fields, Some(message))

    def validate(): Unit =
      val result = Scores.parseScore(first.text.value, second.text.value).flatMap { score =>
        state.update(tournament => Scores.recordScore(tournament, game.id, score))
      }
      result match
        case Left(problem) => showProblem(problem.kind, problem.message)
        case Right(_) =>
          popup.close()
          messages.showInfo(
            s"Score enregistré : ${details.team1Name} ${first.text.value.strip()} – " +
              s"${second.text.value.strip()} ${details.team2Name}."
          )

    def clear(): Unit =
      state.update(tournament => Scores.clearScore(tournament, game.id)) match
        case Left(problem) => showProblem(problem.kind, problem.message)
        case Right(_) =>
          popup.close()
          messages.showInfo(s"Score effacé : match ${game.id}.")

    first.onAction = _ => validate()
    second.onAction = _ => validate()
    // « Effacer le score » n'apparaît que si le match a déjà un score (SCO-03).
    val clearButton = game.score.map(_ => Style.dangerLinkButton("Effacer le score")(() => clear()))
    val buttons =
      clearButton.toList ++ List(
        Style.spacer(),
        Style.secondaryButton("Annuler")(() => popup.close()),
        Style.primaryButton("Valider")(() => validate())
      )
    val title = if game.score.isDefined then "Corriger le score" else "Saisir le score"
    popup.open(
      Style.popupCard(
        title,
        List(
          Style.label(s"Match ${game.id} · ${groupTitle(details)}", "subtitle"),
          new VBox(12):
            styleClass += "score-popup-lines"
            children =
              List(scoreLine(details.team1Name, first), scoreLine(details.team2Name, second))
          ,
          hint,
          error,
          Style.popupButtons(buttons*)
        )
      )
    )
    first.requestFocus()

  private def action(details: MatchDetails): Node =
    val button =
      if details.game.score.isDefined then
        Style.linkButton("Corriger")(() => openScoreForm(details))
      else Style.secondaryButton("Saisir le score")(() => openScoreForm(details))
    val control = new Style.ExplainedButton(button)
    control.setReason(details.lockReason)
    control

  private def matchRow(details: MatchDetails): HBox =
    val game = details.game
    new HBox:
      styleClass ++= List("table-row", "scores-row")
      children = List(
        Style.label(s"Match ${game.id}", "cell-secondary", "scores-col-number"),
        Style.label(details.team1Name, teamClass(details, game.team1), "scores-col-team"),
        new HBox:
          styleClass += "scores-col-badge"
          children = List(badge(details))
        ,
        Style.label(details.team2Name, teamClass(details, game.team2), "scores-col-team2"),
        new HBox:
          styleClass += "scores-col-action"
          children = List(action(details))
      )

  private def matchGroup(title: String, rows: List[MatchDetails]): VBox =
    new VBox:
      styleClass += "day-group"
      children = Style.band(title) :: rows.sortBy(_.game.id).map(matchRow)

  private val counter = Style.label("", "subtitle")
  private val groups = new VBox:
    styleClass += "day-list"
  private val scroll = new ScrollPane:
    styleClass += "plain-scroll"
    this.content = groups
    fitToWidth = true

  /** Carte de saisie à placer dans la fenêtre (SCO-06). */
  val content: Node = new VBox:
    styleClass += "card"
    children = List(Style.cardHeader(Style.label("Scores", "screen-title"), counter, Nil), scroll)
    VBox.setVgrow(scroll, Priority.Always)

  /** Rafraîchit les matchs et leurs verrouillages depuis le domaine, sur le thread JavaFX. Groupe
    * l’affichage par phase puis par journée sans recalculer les règles métier (SCO-06).
    */
  def refresh(tournament: Tournament): Unit =
    val details = Scores.listMatches(tournament)
    counter.text = s"${Scores.playedMatches(tournament).size} / ${details.size} matchs joués"
    val ordered =
      details.groupBy(d => (d.game.phase.ordinal, roundKey(d))).toList.sortBy(_._1).map(_._2)
    groups.children =
      if ordered.isEmpty then
        List(
          Style.label(
            "Aucun match. Générez d’abord le calendrier depuis l’écran Calendrier.",
            "empty-text"
          )
        )
      else
        ordered.flatMap(rows => rows.headOption.map(first => matchGroup(groupTitle(first), rows)))

  // En poule, un groupe par journée ; dans le tableau, un seul groupe par phase.
  private def roundKey(details: MatchDetails): Int =
    if details.game.phase == Phase.Group then details.game.round else 0
