// Parcours de la fenêtre principale (SOC-05) : 5 pastilles numérotées reliées par un trait.
// L'état de chaque étape vient de Navigation ; ce fichier ne fait que l'afficher.
package tournoi.ui

import scalafx.Includes.*
import scalafx.scene.control.Button
import scalafx.scene.layout.{HBox, Region}
import tournoi.app.{Navigation, Screen, StepState}
import tournoi.model.Tournament

/** `content` va sous l'en-tête. Un clic sur une étape non verrouillée appelle `onSelect`. */
final class StepBar(onSelect: Screen => Unit):

  private def title(screen: Screen): String = screen match
    case Screen.Teams     => "Équipes"
    case Screen.Schedule  => "Calendrier"
    case Screen.Scores    => "Scores"
    case Screen.Standings => "Classement"
    case Screen.Knockout  => "Phases finales"

  private def stateClass(state: StepState): String = state match
    case StepState.Done      => "step-done"
    case StepState.Current   => "step-current"
    case StepState.Available => "step-available"
    case StepState.Locked    => "step-locked"

  private def step(screen: Screen, state: StepState): Button =
    new Button(title(screen)):
      styleClass ++= List("step", stateClass(state))
      graphic = Style.label((screen.ordinal + 1).toString, "step-number")
      disable = state == StepState.Locked
      onAction = _ => onSelect(screen)

  private def link(): Region =
    new Region:
      styleClass += "step-link"

  val content: HBox = new HBox:
    styleClass += "steps"

  /** Redessine les 5 étapes selon le tournoi et l'écran affiché. */
  def refresh(tournament: Tournament, selected: Screen): Unit =
    val steps =
      Screen.values.toList.map(screen =>
        step(screen, Navigation.stepState(tournament, screen, selected))
      )
    // Un trait entre deux étapes : avant chaque étape sauf la première.
    content.children = steps match
      case first :: rest => first :: rest.flatMap(s => List(link(), s))
      case Nil           => Nil
