// Calendrier de poule (CAL-01 à CAL-04) : méthode du cercle et collections immuables.
package tournoi.domain

import tournoi.model.{ErrorKind, Match, Phase, Stage, Team, Tournament, TournamentError}

object Schedule:
  private val wrongStage =
    TournamentError(ErrorKind.WrongStage, "Cette action n’est pas disponible à cette étape.")
  private val teamCount = TournamentError(
    ErrorKind.TeamCount,
    "Il faut entre 4 et 12 équipes pour générer le calendrier."
  )
  private val locked = TournamentError(ErrorKind.Locked, "Des scores sont déjà saisis.")

  private def rotate(teams: List[Option[Int]]): List[Option[Int]] =
    teams match
      case first :: rest => first :: (rest.takeRight(1) ++ rest.dropRight(1))
      case Nil           => Nil

  private def rounds(teams: List[Option[Int]], remaining: Int): List[List[Option[Int]]] =
    if remaining == 0 then Nil
    else teams :: rounds(rotate(teams), remaining - 1)

  private def pairs(teams: List[Option[Int]]): List[(Int, Int)] =
    val half = teams.size / 2
    for
      index <- (0 until half).toList
      first <- teams(index).toList
      second <- teams(teams.size - 1 - index).toList
      if first != second
    yield (first, second)

  /** Génère une poule déterministe ou renvoie WrongStage ou TeamCount (CAL-01, CAL-02). */
  def generateSchedule(tournament: Tournament): Either[TournamentError, Tournament] =
    for
      _ <- Either.cond(tournament.stage == Stage.Registration, (), wrongStage)
      _ <- Either.cond(
        tournament.teams.size >= Teams.minTeams && tournament.teams.size <= Teams.maxTeams,
        (),
        teamCount
      )
    yield
      val ids = tournament.teams.map(team => Some(team.id))
      val participants = if ids.size % 2 == 0 then ids else ids :+ None
      val games = rounds(participants, participants.size - 1).zipWithIndex.flatMap { (day, index) =>
        pairs(day).map { (first, second) => (index + 1, first, second) }
      }
      val matches = games.zipWithIndex.map { case ((day, first, second), index) =>
        Match(index + 1, Phase.Group, day, first, second, None)
      }
      tournament.copy(stage = Stage.GroupStage, matches = matches)

  /** Annule la poule sans score ou renvoie WrongStage ou Locked (CAL-03). */
  def cancelSchedule(tournament: Tournament): Either[TournamentError, Tournament] =
    for
      _ <- Either.cond(tournament.stage == Stage.GroupStage, (), wrongStage)
      _ <- Either.cond(
        !tournament.matches.exists(m => m.phase == Phase.Group && m.score.isDefined),
        (),
        locked
      )
    yield tournament.copy(
      stage = Stage.Registration,
      matches = tournament.matches.filterNot(_.phase == Phase.Group)
    )

  /** Sépare les matchs de poule joués et à jouer (CAL-04, CAL-05). */
  def partitionMatches(tournament: Tournament): (List[Match], List[Match]) =
    tournament.matches.filter(_.phase == Phase.Group).partition(_.score.isDefined)

  /** Renvoie les équipes au repos pour une journée de poule (CAL-04). */
  def restingTeams(tournament: Tournament, day: Int): List[Team] =
    val playing = tournament.matches
      .filter(m => m.phase == Phase.Group && m.round == day)
      .flatMap(m => List(m.team1, m.team2))
      .toSet
    tournament.teams.filterNot(team => playing.contains(team.id))
