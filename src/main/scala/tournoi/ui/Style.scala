// Style commun des vues.
package tournoi.ui

import scalafx.Includes.*
import scalafx.scene.control.{Button, Tooltip}
import scalafx.scene.layout.StackPane

object Style:
  /** Entoure un bouton pour que son explication reste accessible au survol. */
  final class ExplainedButton(button: Button) extends StackPane:
    children = List(button)
    private val explanation = new Tooltip

    /** Désactive le bouton avec une raison, ou le réactive si elle est absente. */
    def setReason(reason: Option[String]): Unit =
      button.disable = reason.isDefined
      reason match
        case Some(message) =>
          explanation.text = message
          Tooltip.install(this, explanation)
        case None =>
          Tooltip.uninstall(this, explanation)