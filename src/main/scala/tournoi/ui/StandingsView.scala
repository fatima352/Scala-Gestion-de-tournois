// Vue Classement (CLA-04). Propriétaire : Personne 4.
// Affiche le classement calculé par le domaine (Standings), sans aucun calcul ici.
// Mise en page : maquette Figma « Écran 4 – Classement ». Tout le style est dans style.css
// (section « Classement ») : ce fichier ne fait que poser des classes CSS.
package tournoi.ui

import scalafx.scene.Node
import scalafx.scene.control.Label
import scalafx.scene.layout.{HBox, Region, VBox}
import tournoi.domain.Standings
import tournoi.model.{StandingRow, Tournament}

/** Onglet Classement. `content` est le nœud à placer dans l'onglet ; `refresh` redessine la vue à
  * partir du tournoi courant et doit être appelé à chaque changement du tournoi (thread JavaFX).
  */
class StandingsView:

  // Une colonne : son titre et sa classe CSS (largeur et alignement).
  private case class Column(title: String, cssClass: String)

  private val columns = List(
    Column("Rang", "col-rank"),
    Column("Équipe", "col-team"),
    Column("J", "col-stat"),
    Column("V", "col-stat"),
    Column("D", "col-stat"),
    Column("BP", "col-goals"),
    Column("BC", "col-goals"),
    Column("Diff", "col-diff"),
    Column("Pts", "col-points")
  )

  // Classe CSS du texte de chaque colonne dans une ligne d'équipe.
  private val rowTextClasses = List(
    "standings-rank",
    "standings-team",
    "standings-cell",
    "standings-cell",
    "standings-cell",
    "standings-cell",
    "standings-cell",
    "standings-cell",
    "standings-points"
  )

  private def label(text: String, cssClasses: List[String]): Label =
    new Label(text):
      styleClass ++= cssClasses

  private def tableLine(cells: List[Label], cssClasses: List[String]): HBox =
    new HBox:
      children = cells
      styleClass ++= cssClasses

  private def headerLine: HBox =
    val cells =
      columns.map(column => label(column.title, List(column.cssClass, "standings-header-cell")))
    tableLine(cells, List("standings-header"))

  // Affichage du signe pour une différence positive, comme « +29 » dans la maquette.
  private def signed(value: Int): String =
    if value > 0 then s"+$value" else value.toString

  private def rowTexts(row: StandingRow): List[String] =
    List(
      row.rank.toString,
      row.team.name,
      row.played.toString,
      row.wins.toString,
      row.losses.toString,
      row.goalsFor.toString,
      row.goalsAgainst.toString,
      signed(Standings.goalDifference(row)),
      row.points.toString
    )

  private def rowLine(row: StandingRow, qualified: Boolean): HBox =
    val cells = rowTexts(row)
      .zip(columns.zip(rowTextClasses))
      .map { case (text, (column, textClass)) => label(text, List(column.cssClass, textClass)) }
    val lineClasses =
      if qualified then List("standings-row", "standings-row-qualified")
      else List("standings-row")
    tableLine(cells, lineClasses)

  private val title = label("Classement", List("screen-title"))

  private val subtitle = label("", List("subtitle"))

  private val table = new VBox:
    styleClass += "standings-table"

  private val legendSquare = new Region:
    styleClass += "standings-legend-square"

  private val legendText = label("", List("standings-legend-text"))

  private val legend = new HBox:
    styleClass += "standings-legend"
    children = List(legendSquare, legendText)

  /** Carte blanche à placer dans l'onglet Classement. */
  val content: Node = new VBox:
    styleClass ++= List("card", "standings-card")
    children = List(title, subtitle, table, legend)

  /** Redessine la vue à partir du tournoi : sous-titre, lignes du classement, surlignage des
    * qualifiés et légende. À appeler sur le thread JavaFX. CLA-04.
    */
  def refresh(tournament: Tournament): Unit =
    val teamCount = tournament.teams.size
    val qualified = Standings.qualifiedCount(teamCount)
    val rows = Standings.standings(tournament).map(row => rowLine(row, row.rank <= qualified))
    subtitle.text = s"$qualified qualifiés sur $teamCount équipes"
    table.children = headerLine :: rows
    legendText.text =
      s"Qualifié pour les ${Standings.qualificationRound(teamCount)} (tirage au sort ensuite)"
