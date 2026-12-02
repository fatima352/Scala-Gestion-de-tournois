// Gestion et consultation des équipes inscrites (INS-01 à INS-04).
package tournoi.domain

import java.util.Locale
import tournoi.model.{ErrorKind, Stage, Team, Tournament, TournamentError}

object Teams:
  val minTeams = 4
  val maxTeams = 12

  private val wrongStage = TournamentError(ErrorKind.WrongStage, "Les inscriptions sont fermées.")
  private val invalidName =
    TournamentError(ErrorKind.InvalidName, "Le nom doit contenir de 2 à 30 caractères.")
  private val duplicateName =
    TournamentError(ErrorKind.DuplicateName, "Ce nom d’équipe est déjà utilisé.")
  private val tooManyTeams =
    TournamentError(ErrorKind.TeamCount, s"Le tournoi accepte au maximum $maxTeams équipes.")
  private val unknownTeam = TournamentError(ErrorKind.TeamNotFound, "Équipe introuvable.")

  private def normalize(name: String): String = name.strip().toLowerCase(Locale.ROOT)

  private def nameRules(takenNames: Set[String]): List[Rules.Rule[String]] =
    List(
      name => Option.when(name.length < 2 || name.length > 30)(invalidName),
      name => Option.when(takenNames.contains(normalize(name)))(duplicateName)
    )

  private def validateName(teams: List[Team], name: String): Either[TournamentError, String] =
    val takenNames = teams.map(team => normalize(team.name)).toSet
    Rules.validate(nameRules(takenNames))(name.strip())

  /** Ajoute une équipe en fin de liste ou renvoie une erreur d’étape, de nom ou de capacité. */
  def addTeam(
      tournament: Tournament,
      name: String,
      players: List[String] = Nil
  ): Either[TournamentError, Tournament] =
    for
      _ <- Either.cond(tournament.stage == Stage.Registration, (), wrongStage)
      validName <- validateName(tournament.teams, name)
      _ <- Either.cond(tournament.teams.size < maxTeams, (), tooManyTeams)
    yield
      val nextId = tournament.teams.map(_.id).maxOption.getOrElse(0) + 1
      tournament.copy(teams = tournament.teams :+ Team(nextId, validName, players))

  /** Modifie le nom et les joueurs d’une équipe en conservant son identifiant et sa place. Renvoie
    * une erreur si les inscriptions sont fermées, si l’équipe est introuvable ou si le nom est
    * invalide ou déjà pris (INS-02).
    */
  def updateTeam(
      tournament: Tournament,
      id: Int,
      name: String,
      players: List[String]
  ): Either[TournamentError, Tournament] =
    for
      _ <- Either.cond(tournament.stage == Stage.Registration, (), wrongStage)
      team <- tournament.teams.find(_.id == id).toRight(unknownTeam)
      validName <- validateName(tournament.teams.filterNot(_.id == id), name)
    yield
      val updatedTeam = team.copy(name = validName, players = players)
      val updatedTeams = tournament.teams.map { current =>
        if current.id == id then updatedTeam else current
      }
      tournament.copy(teams = updatedTeams)

  /** Supprime l’équipe pendant les inscriptions (INS-03). Renvoie une erreur si les inscriptions
    * sont fermées ou si l’équipe est introuvable.
    */
  def removeTeam(tournament: Tournament, id: Int): Either[TournamentError, Tournament] =
    for
      _ <- Either.cond(tournament.stage == Stage.Registration, (), wrongStage)
      _ <- tournament.teams.find(_.id == id).toRight(unknownTeam)
    yield tournament.copy(teams = tournament.teams.filterNot(_.id == id))

  /** Renvoie les équipes dans l’ordre d’inscription (INS-04). */
  def listTeams(tournament: Tournament): List[Team] =
    tournament.teams

  /** Renvoie le nombre d’équipes inscrites (INS-04). */
  def teamCount(tournament: Tournament): Int =
    listTeams(tournament).size

  /** Indique si la poule peut démarrer avec l’étape et l’effectif actuels (INS-04). */
  def canStart(tournament: Tournament): Boolean =
    val count = teamCount(tournament)
    tournament.stage == Stage.Registration && count >= minTeams && count <= maxTeams
