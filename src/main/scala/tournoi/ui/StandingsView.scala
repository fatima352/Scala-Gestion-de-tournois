// Vue Classement (CLA-04). Propriétaire : Personne 4.
// Affiche le classement calculé par le domaine (Standings), sans aucun calcul ici.
// Mise en page et couleurs : maquette Figma « Écran 4 – Classement », palette « Papier et terracotta ».
package tournoi.ui

import scalafx.geometry.{Insets, Pos}
import scalafx.scene.Node
import scalafx.scene.control.Label
import scalafx.scene.layout.{HBox, Region, VBox}
import tournoi.domain.Standings
import tournoi.model.{StandingRow, Tournament}

/** Onglet Classement. `content` est le nœud à placer dans l'onglet ; `refresh` redessine la vue à
  * partir du tournoi courant et doit être appelé à chaque changement du tournoi (thread JavaFX).
  */
class StandingsView:

  // Couleurs de la palette.
  private val ink = "#1F2A2E"
  private val secondary = "#5E6B6F"
  private val fir = "#2F6F62"
  private val firDark = "#1F5248"
  private val firTint = "#E3EFEA"
  private val surface = "#FFFFFF"
  private val strongLine = "#CFC8BB"
  private val thinLine = "#E2DDD3"

  // Largeur de chaque colonne, comme dans la maquette.
  private case class Column(title: String, width: Double, alignment: Pos)

  private val columns = List(
    Column("Rang", 60, Pos.Center),
    Column("Équipe", 430, Pos.CenterLeft),
    Column("J", 60, Pos.Center),
    Column("V", 60, Pos.Center),
    Column("D", 60, Pos.Center),
    Column("BP", 70, Pos.Center),
    Column("BC", 70, Pos.Center),
    Column("Diff", 80, Pos.Center),
    Column("Pts", 68, Pos.Center)
  )

  private def cell(text: String, column: Column, textStyle: String): Label =
    new Label(text):
      minWidth = column.width
      prefWidth = column.width
      alignment = column.alignment
      style = textStyle

  private def textStyle(color: String, size: Int, bold: Boolean): String =
    val weight = if bold then "bold" else "normal"
    s"-fx-text-fill: $color; -fx-font-size: ${size}px; -fx-font-weight: $weight;"

  private def lineStyle(background: String, bottomLine: String): String =
    s"-fx-background-color: $background; -fx-border-color: transparent transparent $bottomLine transparent;"

  private def tableLine(cells: List[Label], lineHeight: Double, lineCss: String): HBox =
    new HBox:
      children = cells
      alignment = Pos.CenterLeft
      padding = Insets(0, 0, 0, 12)
      minHeight = lineHeight
      prefHeight = lineHeight
      style = lineCss

  private def headerLine: HBox =
    val cells = columns.map(column => cell(column.title, column, textStyle(secondary, 12, false)))
    tableLine(cells, 32, lineStyle("transparent", strongLine))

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

  // Style de chaque colonne : rang en vert si qualifié, équipe en encre, points en gras.
  private def rowStyles(qualified: Boolean): List[String] =
    val rank = textStyle(if qualified then firDark else secondary, 14, true)
    val team = textStyle(ink, 14, false)
    val stat = textStyle(secondary, 14, false)
    val points = textStyle(ink, 14, true)
    List(rank, team, stat, stat, stat, stat, stat, stat, points)

  private def rowLine(row: StandingRow, qualified: Boolean): HBox =
    val cells = rowTexts(row)
      .zip(rowStyles(qualified))
      .zip(columns)
      .map { case ((text, css), column) => cell(text, column, css) }
    tableLine(cells, 38, lineStyle(if qualified then firTint else "transparent", thinLine))

  private val title = new Label("Classement"):
    style = textStyle(ink, 20, true)

  private val subtitle = new Label:
    style = textStyle(secondary, 13, false)

  private val table = new VBox:
    padding = Insets(16, 0, 0, 0)

  private val legendSquare = new Region:
    minWidth = 14
    minHeight = 14
    maxWidth = 14
    maxHeight = 14
    style =
      s"-fx-background-color: $firTint; -fx-border-color: $fir; -fx-background-radius: 3; -fx-border-radius: 3;"

  private val legendText = new Label:
    style = textStyle(secondary, 12, false)

  private val legend = new HBox:
    spacing = 8
    alignment = Pos.CenterLeft
    padding = Insets(16, 0, 0, 0)
    children = List(legendSquare, legendText)

  /** Carte blanche à placer dans l'onglet Classement. */
  val content: Node = new VBox:
    spacing = 4
    padding = Insets(25)
    style =
      s"-fx-background-color: $surface; -fx-background-radius: 12; -fx-border-color: $thinLine; -fx-border-radius: 12;"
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
