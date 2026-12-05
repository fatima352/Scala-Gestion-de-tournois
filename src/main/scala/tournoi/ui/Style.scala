// Composants communs des vues (SOC-06) : textes, boutons, champs et cartes de popup.
// Chaque composant ne fait que poser des classes CSS : le style est dans style.css.
package tournoi.ui

import scalafx.Includes.*
import scalafx.scene.Node
import scalafx.scene.control.{Button, Label, TextField, Tooltip}
import scalafx.scene.layout.{HBox, Priority, Region, StackPane, VBox}
import tournoi.model.{Match, Phase, Score}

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

  /** Texte avec ses classes CSS. */
  def label(text: String, cssClasses: String*): Label =
    new Label(text):
      styleClass ++= cssClasses

  /** Bandeau « Journée 1 », « Demi-finales » : occupe toute la largeur de la liste. */
  def band(text: String): Label =
    new Label(text):
      styleClass += "day-band"
      maxWidth = Double.MaxValue

  private def button(text: String, cssClass: String, action: () => Unit): Button =
    new Button(text):
      styleClass += cssClass
      onAction = _ => action()

  /** Bouton principal (fond terracotta). */
  def primaryButton(text: String)(action: () => Unit): Button =
    button(text, "button-primary", action)

  /** Bouton secondaire (fond blanc, bordure). */
  def secondaryButton(text: String)(action: () => Unit): Button =
    button(text, "button-secondary", action)

  /** Bouton présenté comme un lien terracotta. */
  def linkButton(text: String)(action: () => Unit): Button =
    button(text, "button-link", action)

  /** Bouton présenté comme un lien rouge, pour une action destructrice. */
  def dangerLinkButton(text: String)(action: () => Unit): Button =
    button(text, "button-link-danger", action)

  /** Champ de saisie avec un texte d'aide. */
  def field(prompt: String, value: String): TextField =
    new TextField:
      styleClass += "field"
      promptText = prompt
      text = value

  /** Espace extensible qui pousse les éléments suivants à droite. */
  def spacer(): Region =
    new Region:
      hgrow = Priority.Always

  /** En-tête de carte : titre et sous-titre à gauche, actions à droite. */
  def cardHeader(title: Node, subtitle: Node, actions: List[Node]): HBox =
    new HBox:
      styleClass += "card-header"
      children = new VBox(4, title, subtitle) :: spacer() :: actions

  /** Rangée de boutons en bas d'une popup, alignée à droite. */
  def popupButtons(buttons: Node*): HBox =
    new HBox:
      styleClass += "popup-buttons"
      children = buttons.toList

  /** Carte blanche d'une popup : titre puis contenu. */
  def popupCard(title: String, body: List[Node]): VBox =
    new VBox:
      styleClass += "popup"
      maxHeight = Region.USE_PREF_SIZE
      children = label(title, "popup-title") :: body

  /** Nom affiché d'une phase : « Poule », « Demi-finales »… */
  def phaseName(phase: Phase): String = phase match
    case Phase.Group        => "Poule"
    case Phase.QuarterFinal => "Quarts de finale"
    case Phase.SemiFinal    => "Demi-finales"
    case Phase.Final        => "Finale"

  /** Équipe à mettre en évidence (gras) pour un match joué. Affichage seulement : le match nul est
    * interdit par le domaine, donc le plus grand score désigne l'équipe gagnante.
    */
  def highlightedTeam(game: Match): Option[Int] =
    game.score.map(score => if score.goals1 > score.goals2 then game.team1 else game.team2)

  /** Score affiché : « 10 – 6 ». */
  def scoreText(score: Score): String =
    s"${score.goals1} – ${score.goals2}"

  /** Message d'erreur sous un champ : affiché ou masqué selon le résultat. */
  def showFieldError(error: Label, fields: List[TextField], message: Option[String]): Unit =
    error.text = message.getOrElse("")
    error.visible = message.isDefined
    error.managed = message.isDefined
    fields.foreach(_.styleClass -= "field-invalid")
    if message.isDefined then fields.foreach(_.styleClass += "field-invalid")
