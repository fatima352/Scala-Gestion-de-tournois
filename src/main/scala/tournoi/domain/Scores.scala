// Saisie, correction et effacement des scores (SCO-01 à SCO-05, Personne 3).
// Fonctions pures : règles comme valeurs, Either, Option, map, collect et composition.
package tournoi.domain

import tournoi.model.{ErrorKind, Match, Phase, Score, Stage, Tournament, TournamentError}

object Scores:
  case class MatchDetails(
      game: Match,
      team1Name: String,
      team2Name: String,
      lockReason: Option[String]
  )

  private val invalidScore = TournamentError(
    ErrorKind.InvalidScore,
    "Saisissez deux entiers entre 0 et 99."
  )
  private val unknownMatch = TournamentError(ErrorKind.MatchNotFound, "Match introuvable.")
  private val wrongStage = TournamentError(
    ErrorKind.WrongStage,
    "La saisie des scores est disponible pendant la poule et les phases finales."
  )

  private def nextPhase(phase: Phase): Option[Phase] = phase match
    case Phase.QuarterFinal => Some(Phase.SemiFinal)
    case Phase.SemiFinal    => Some(Phase.Final)
    case _                  => None

  private def stageError(tournament: Tournament): Option[TournamentError] =
    Option.when(tournament.stage == Stage.Registration)(wrongStage)

  private def modificationError(tournament: Tournament, game: Match): Option[TournamentError] =
    if game.phase == Phase.Group then
      Option.when(tournament.stage != Stage.GroupStage)(
        TournamentError(
          ErrorKind.Locked,
          "Annulez d’abord le tableau des phases finales pour modifier un score de poule."
        )
      )
    else if tournament.stage == Stage.GroupStage then Some(wrongStage)
    else
      val successorHasScore = nextPhase(game.phase).exists { phase =>
        tournament.matches.exists(m =>
          m.phase == phase && m.round == (game.round + 1) / 2 && m.score.isDefined
        )
      }
      Option.when(successorHasScore)(
        TournamentError(
          ErrorKind.Locked,
          "Effacez d’abord le score du match du tour suivant pour modifier ce match."
        )
      )

  private def findMatch(tournament: Tournament, matchId: Int): Either[TournamentError, Match] =
    tournament.matches.find(_.id == matchId).toRight(unknownMatch)

  private def replaceScore(tournament: Tournament, game: Match, score: Option[Score]): Tournament =
    val updated = tournament.copy(matches = tournament.matches.map { current =>
      if current.id == game.id then current.copy(score = score) else current
    })
    if game.phase == Phase.Group then updated else Knockout.advance(updated)

  private val scoreRules: List[Rules.Rule[Score]] = List(
    score =>
      Option.when(
        score.goals1 < 0 || score.goals1 > 99 || score.goals2 < 0 || score.goals2 > 99
      )(invalidScore),
    score =>
      Option.when(score.goals1 == score.goals2)(
        TournamentError(ErrorKind.InvalidScore, "Le match nul n’est pas autorisé.")
      )
  )

  /** Convertit les champs de saisie et valide le score avec les mêmes règles que recordScore.
    * Renvoie InvalidScore si un entier est absent, hors limites ou si le match est nul (SCO-06).
    */
  def parseScore(goals1: String, goals2: String): Either[TournamentError, Score] =
    for
      first <- goals1.strip().toIntOption.toRight(invalidScore)
      second <- goals2.strip().toIntOption.toRight(invalidScore)
      score <- Rules.validate(scoreRules)(Score(first, second))
    yield score

  /** Enregistre ou corrige un score puis délègue la propagation du tableau à Knockout.advance.
    * Vérifie étape, identifiant, score puis verrouillage. Erreurs : WrongStage, MatchNotFound,
    * InvalidScore ou Locked. Le tournoi initial reste inchangé (SCO-01, SCO-02, SCO-04).
    */
  def recordScore(
      tournament: Tournament,
      matchId: Int,
      score: Score
  ): Either[TournamentError, Tournament] =
    for
      _ <- stageError(tournament).toLeft(())
      game <- findMatch(tournament, matchId)
      valid <- Rules.validate(scoreRules)(score)
      _ <- modificationError(tournament, game).toLeft(())
    yield replaceScore(tournament, game, Some(valid))

  /** Efface un score et délègue la suppression des tours dépendants à Knockout.advance. Effacer un
    * score déjà absent est permis. Erreurs : WrongStage, MatchNotFound ou Locked avec les mêmes
    * restrictions que recordScore (SCO-02 à SCO-04).
    */
  def clearScore(tournament: Tournament, matchId: Int): Either[TournamentError, Tournament] =
    for
      _ <- stageError(tournament).toLeft(())
      game <- findMatch(tournament, matchId)
      _ <- modificationError(tournament, game).toLeft(())
    yield replaceScore(tournament, game, None)

  /** Liste les matchs avec leurs noms d’équipes et la raison éventuelle du verrouillage. Aucun
    * effet ni erreur ; un identifiant d’équipe absent reste lisible (SCO-05, SCO-06).
    */
  def listMatches(tournament: Tournament): List[MatchDetails] =
    val names = tournament.teams.map(team => team.id -> team.name).toMap
    tournament.matches.map { game =>
      MatchDetails(
        game,
        names.getOrElse(game.team1, s"Équipe #${game.team1}"),
        names.getOrElse(game.team2, s"Équipe #${game.team2}"),
        stageError(tournament).orElse(modificationError(tournament, game)).map(_.message)
      )
    }

  /** Renvoie uniquement les matchs ayant un score, pour le compteur de la vue. Aucun effet ni
    * erreur (SCO-05).
    */
  def playedMatches(tournament: Tournament): List[Match] =
    tournament.matches.collect { case game if game.score.isDefined => game }
