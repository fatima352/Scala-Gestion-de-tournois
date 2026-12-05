// Vue Phases finales (FIN-06). Propriétaire : Personne 5.
// Maquette « Écran 5 – Phases finales » : tableau en colonnes (quarts, demi-finales, finale) et
// carte du champion. Les boutons de tirage et d'annulation restent désactivés tant que le domaine
// Knockout (Personne 5) ne fournit pas generateKnockout, cancelKnockout et champion.
package tournoi.ui

import scalafx.Includes.*
import scalafx.scene.Node
import scalafx.scene.control.ScrollPane
import scalafx.scene.layout.{HBox, Priority, Region, VBox}
import tournoi.app.AppState
import tournoi.model.{Match, Phase, Tournament}

final class KnockoutView(state: AppState, messages: MessageBar):
  private val pendingReason = "Le module Phases finales (Personne 5) n’est pas encore disponible."

  private val drawControl = new Style.ExplainedButton(
    Style.primaryButton("Tirer au sort et générer le tableau")(() => ())
  )
  private val cancelControl = new Style.ExplainedButton(
    Style.secondaryButton("Annuler le tableau")(() => ())
  )
  drawControl.setReason(Some(pendingReason))
  cancelControl.setReason(Some(pendingReason))

  // Nombre de matchs de chaque tour d'un tableau complet.
  private def slots(phase: Phase): Int = phase match
    case Phase.QuarterFinal => 4
    case Phase.SemiFinal    => 2
    case _                  => 1

  private def boxTitle(phase: Phase, position: Int): String = phase match
    case Phase.QuarterFinal => s"Quart de finale $position"
    case Phase.SemiFinal    => s"Demi-finale $position"
    case _                  => "Finale"

  private def teamName(tournament: Tournament, id: Int): String =
    tournament.teams.find(_.id == id).map(_.name).getOrElse(s"Équipe #$id")

  // Ligne d'une équipe dans une case du tableau : surlignée si elle a gagné le match.
  private def teamLine(name: String, goals: Option[Int], winner: Boolean): HBox =
    new HBox:
      styleClass ++= (if winner then List("bracket-team", "bracket-team-winner")
                      else List("bracket-team"))
      children = List(
        Style.label(name, "bracket-team-name"),
        Style.spacer(),
        Style.label(goals.map(_.toString).getOrElse("–"), "bracket-team-score")
      )

  private def matchBox(tournament: Tournament, phase: Phase, position: Int): VBox =
    val game = tournament.matches.find(m => m.phase == phase && m.round == position)
    val lines = game match
      case Some(m) =>
        val winner = Style.highlightedTeam(m)
        List(
          teamLine(teamName(tournament, m.team1), m.score.map(_.goals1), winner.contains(m.team1)),
          teamLine(teamName(tournament, m.team2), m.score.map(_.goals2), winner.contains(m.team2))
        )
      case None =>
        List(teamLine("À déterminer", None, false), teamLine("À déterminer", None, false))
    new VBox:
      styleClass += "bracket-box"
      children = Style.label(boxTitle(phase, position), "bracket-box-title") :: lines

  private def column(tournament: Tournament, phase: Phase): VBox =
    new VBox:
      styleClass += "bracket-column"
      children = Style.label(Style.phaseName(phase), "bracket-column-title") ::
        (1 to slots(phase)).toList.map(position => matchBox(tournament, phase, position))

  private def link(): Region =
    new Region:
      styleClass += "bracket-link"

  // Le vainqueur de la finale jouée, sinon « À déterminer » (à remplacer par Knockout.champion).
  private def championCard(tournament: Tournament): VBox =
    val name = tournament.matches
      .find(_.phase == Phase.Final)
      .flatMap(Style.highlightedTeam)
      .map(id => teamName(tournament, id))
      .getOrElse("À déterminer")
    new VBox:
      styleClass += "bracket-column"
      children = List(
        Style.label("Vainqueur", "bracket-column-title"),
        new VBox:
          styleClass += "champion-card"
          children =
            List(Style.label("Champion", "champion-caption"), Style.label(name, "champion-name"))
      )

  private def phasesFrom(start: Phase): List[Phase] =
    List(Phase.QuarterFinal, Phase.SemiFinal, Phase.Final).dropWhile(_ != start)

  private def bracket(tournament: Tournament, start: Phase): HBox =
    val columns =
      phasesFrom(start).map(phase => column(tournament, phase)) :+ championCard(tournament)
    new HBox:
      styleClass += "bracket"
      children = columns match
        case first :: rest => first :: rest.flatMap(c => List(link(), c))
        case Nil           => Nil

  private val subtitle = Style.label("", "subtitle")
  private val actions = new HBox
  private val body = new VBox
  private val scroll = new ScrollPane:
    styleClass += "plain-scroll"
    this.content = body

  /** Carte de l'écran Phases finales à placer dans la fenêtre (FIN-06). */
  val content: Node = new VBox:
    styleClass += "card"
    children = List(
      Style.cardHeader(Style.label("Phases finales", "screen-title"), subtitle, List(actions)),
      scroll
    )
    VBox.setVgrow(scroll, Priority.Always)

  private def firstPhase(matches: List[Match]): Option[Phase] =
    List(Phase.QuarterFinal, Phase.SemiFinal, Phase.Final).find(p => matches.exists(_.phase == p))

  /** Affiche le tableau s'il existe, sinon le nombre de matchs de poule restants (FIN-06). */
  def refresh(tournament: Tournament): Unit =
    firstPhase(tournament.matches) match
      case Some(start) =>
        val qualified = slots(start) * 2
        subtitle.text = s"Tirage au sort des $qualified qualifiés effectué"
        actions.children = List(cancelControl)
        body.children = List(bracket(tournament, start))
      case None =>
        val remaining = tournament.matches.count(m => m.phase == Phase.Group && m.score.isEmpty)
        subtitle.text =
          if remaining == 0 then "Poule terminée : le tirage au sort peut être fait"
          else s"$remaining matchs de poule restants"
        actions.children = List(drawControl)
        body.children = List(
          Style.label("Le tableau apparaîtra ici après le tirage au sort.", "empty-text")
        )
