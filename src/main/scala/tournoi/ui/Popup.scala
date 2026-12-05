// Popup commune (SOC-06) : une carte centrée sur un fond ardoise, dans la fenêtre principale.
package tournoi.ui

import scalafx.scene.Node
import scalafx.scene.layout.StackPane

/** Couche placée au-dessus de l'écran. `layer` va dans la fenêtre ; `open` affiche une carte de
  * popup, `close` la retire.
  */
final class Popup:
  val layer: StackPane = new StackPane:
    styleClass += "popup-overlay"
    visible = false

  /** Affiche la carte au centre de la fenêtre, sur le fond ardoise. */
  def open(card: Node): Unit =
    layer.children = List(card)
    layer.visible = true

  /** Ferme la popup ouverte. */
  def close(): Unit =
    layer.visible = false
    layer.children.clear()
