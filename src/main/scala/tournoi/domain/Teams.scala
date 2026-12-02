// Ajout d’une équipe et validation du nom (INS-01).
package tournoi.domain

import java.util.Locale
import tournoi.model.{ErrorKind, Stage, Team, Tournament, TournamentError}

object Teams:
  private val maxTeams = 12

  private val wrongStage = TournamentError(ErrorKind.WrongStage, "Les inscriptions sont fermées.")
  private val invalidName = TournamentError(ErrorKind.InvalidName, "Le nom doit contenir de 2 à 30 caractères.")
  private val duplicateName = TournamentError(ErrorKind.DuplicateName, "Ce nom d’équipe est déjà utilisé.")
  private val tooManyTeams = TournamentError(ErrorKind.TeamCount, s"Le tournoi accepte au maximum $maxTeams équipes.")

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