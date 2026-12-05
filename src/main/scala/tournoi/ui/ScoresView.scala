// Vue Scores (SCO-06, Personne 3) : affichage et actions via AppState uniquement.
package tournoi.ui

import scalafx.Includes.*
import scalafx.beans.property.ObjectProperty
import scalafx.geometry.Pos
import scalafx.scene.Node
import scalafx.scene.control.{Button, Label, ScrollPane, TextField}
import scalafx.scene.layout.{HBox, Priority, VBox}
import tournoi.app.AppState
import tournoi.domain.Scores
import tournoi.domain.Scores.MatchDetails
import tournoi.model.{ErrorKind, Phase, Tournament, TournamentError}

final class ScoresView(state: AppState):
  private def label(value: String, cssClass: String): Label = new Label(value):
    styleClass += cssClass
    wrapText = true

  private def phaseName(phase: Phase): String = phase match
    case Phase.Group        => "Poule"
    case Phase.QuarterFinal => "Quarts de finale"
    case Phase.SemiFinal    => "Demi-finales"
    case Phase.Final        => "Finale"

  private final class ScoreRow(details: MatchDetails):
    private val savedScore = ObjectProperty(details.game.score)
    private val first = new TextField:
      promptText = "0–99"
      text = details.game.score.map(_.goals1.toString).getOrElse("")
      styleClass += "scores-input"
    private val second = new TextField:
      promptText = "0–99"
      text = details.game.score.map(_.goals2.toString).getOrElse("")
      styleClass += "scores-input"
    private val save = new Button("Enregistrer"):
      styleClass += "scores-save"
    private val clear = new Button("Effacer"):
      styleClass += "scores-clear"
    private val saveControl = new Style.ExplainedButton(save)
    private val clearControl = new Style.ExplainedButton(clear)
    private val error = new ErrorBanner
    error.styleClass += "scores-error"
    private val reason = label("", "scores-lock-reason")
    private val status = label("", "scores-status")
    private val team1 = label(details.team1Name, "scores-team")
    private val team2 = label(details.team2Name, "scores-team")
    private val line = new HBox:
      styleClass += "scores-line"
      alignment = Pos.CenterLeft
      children = List(
        label(s"#${details.game.id}", "scores-number"),
        team1,
        first,
        label("–", "subtitle"),
        second,
        team2,
        saveControl,
        clearControl
      )
      HBox.setHgrow(team1, Priority.Always)
      HBox.setHgrow(team2, Priority.Always)

    val content: VBox = new VBox:
      styleClass += "scores-match"
      children = List(line, status, reason, error)

    private def showResult(result: Either[TournamentError, Tournament]): Unit =
      List(first, second).foreach(_.styleClass -= "scores-input-invalid")
      result match
        case Left(problem) =>
          error.showError(problem.message)
          if problem.kind == ErrorKind.InvalidScore then
            List(first, second).foreach(_.styleClass += "scores-input-invalid")
        case Right(_) => error.clear()

    private def record(): Unit =
      val result = Scores.parseScore(first.text.value, second.text.value).flatMap { score =>
        state.update(tournament => Scores.recordScore(tournament, details.game.id, score))
      }
      showResult(result)

    save.onAction = _ => record()
    first.onAction = _ => record()
    second.onAction = _ => record()
    clear.onAction = _ =>
      showResult(state.update(tournament => Scores.clearScore(tournament, details.game.id)))

    // Les brouillons restent intacts si un autre match change. Un changement du score enregistré
    // (y compris depuis une autre vue) met à jour les deux champs ensemble.
    def refresh(current: MatchDetails): Unit =
      if savedScore.value != current.game.score then
        savedScore.value = current.game.score
        first.text = current.game.score.map(_.goals1.toString).getOrElse("")
        second.text = current.game.score.map(_.goals2.toString).getOrElse("")
      team1.text = current.team1Name
      team2.text = current.team2Name
      first.disable = current.lockReason.isDefined
      second.disable = current.lockReason.isDefined
      saveControl.setReason(current.lockReason)
      clearControl.setReason(
        current.lockReason.orElse(Option.when(current.game.score.isEmpty)("Aucun score à effacer."))
      )
      reason.text = current.lockReason.getOrElse("")
      reason.visible = current.lockReason.isDefined
      reason.managed = current.lockReason.isDefined
      status.text = current.game.score match
        case Some(score) => s"Score enregistré : ${score.goals1} – ${score.goals2}"
        case None        => "À jouer"
      content.styleClass -= "scores-match-locked"
      if current.lockReason.isDefined then content.styleClass += "scores-match-locked"

  private val counter = label("", "subtitle")
  private val matches = new VBox:
    styleClass += "scores-groups"
  private val scroll = new ScrollPane:
    this.content = matches
    fitToWidth = true
    styleClass += "scores-scroll"
  // Propriété JavaFX : les nœuds sont réutilisés pour préserver focus, brouillons et erreurs.
  private val rows = ObjectProperty(Map.empty[(Int, Int, Int), ScoreRow])

  /** Carte de saisie à placer dans l’onglet Scores (SCO-06). */
  val content: Node = new VBox:
    styleClass ++= List("card", "scores-card")
    children = List(label("Scores", "screen-title"), counter, scroll)
    VBox.setVgrow(scroll, Priority.Always)

  /** Rafraîchit les matchs et leurs verrouillages depuis le domaine, sur le thread JavaFX. Groupe
    * l’affichage par phase puis par journée sans recalculer les règles métier (SCO-06).
    */
  def refresh(tournament: Tournament): Unit =
    val details = Scores.listMatches(tournament)
    counter.text = s"${Scores.playedMatches(tournament).size} / ${details.size} matchs joués"
    val updated = details.map { current =>
      val game = current.game
      val key = (game.id, game.team1, game.team2)
      val row = rows.value.getOrElse(key, new ScoreRow(current))
      row.refresh(current)
      key -> row
    }.toMap
    rows.value = updated
    val groups =
      details.groupBy(_.game.phase).toList.sortBy(_._1.ordinal).map { case (phase, phaseMatches) =>
        val days =
          phaseMatches.groupBy(_.game.round).toList.sortBy(_._1).flatMap { case (day, dayMatches) =>
            val lines = dayMatches.sortBy(_.game.id).map { current =>
              val game = current.game
              updated((game.id, game.team1, game.team2)).content
            }
            if phase == Phase.Group then label(s"Journée $day", "scores-day") :: lines
            else lines
          }
        new VBox:
          styleClass += "scores-phase"
          children = label(phaseName(phase), "scores-phase-title") :: days
      }
    matches.children =
      if groups.isEmpty then
        List(
          label(
            "Aucun match. Générez d’abord le calendrier depuis l’onglet Calendrier.",
            "subtitle"
          )
        )
      else groups
