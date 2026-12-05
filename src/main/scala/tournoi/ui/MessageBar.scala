// Barre de message commune (SOC-06) : confirmation d'une action ou erreur, en bas de la fenêtre.
package tournoi.ui

import scalafx.beans.property.BooleanProperty
import scalafx.scene.layout.HBox

/** `content` va en bas de la fenêtre. Un message d'action (`showInfo`, `showError`) reste affiché
  * jusqu'au changement suivant du tournoi ; sinon la barre montre l'aide de l'étape (`refresh`).
  */
final class MessageBar:
  private val text = Style.label("")
  // Vrai juste après une action : le rafraîchissement qui suit ne doit pas effacer son message.
  private val justAnnounced = BooleanProperty(false)

  val content: HBox = new HBox:
    styleClass += "message-bar"
    children = List(text)

  private def show(message: String, isError: Boolean): Unit =
    text.text = message
    content.styleClass -= "message-bar-error"
    if isError then content.styleClass += "message-bar-error"

  /** Confirme une action réussie (barre verte). */
  def showInfo(message: String): Unit =
    show(message, false)
    justAnnounced.value = true

  /** Affiche une erreur renvoyée par le domaine (barre rouge). Une erreur ne change pas le tournoi
    * : elle reste affichée jusqu'au prochain changement.
    */
  def showError(message: String): Unit =
    show(message, true)

  /** Après un changement du tournoi : garde le message d'action qui vient d'être affiché, sinon
    * montre l'aide de l'étape.
    */
  def refresh(hint: String): Unit =
    if justAnnounced.value then justAnnounced.value = false
    else show(hint, false)
