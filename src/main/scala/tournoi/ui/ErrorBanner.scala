// Composant commun d’affichage des erreurs (SOC-06).
package tournoi.ui

import scalafx.scene.control.Label

final class ErrorBanner extends Label:
  styleClass += "subtitle"
  wrapText = true
  clear()

  /** Affiche un message d’erreur dans la vue. */
  def showError(message: String): Unit =
    text = message
    managed = true
    visible = true

  /** Masque le message et libère sa place dans la mise en page. */
  def clear(): Unit =
    text = ""
    managed = false
    visible = false