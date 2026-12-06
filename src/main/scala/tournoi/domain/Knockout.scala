// Gestion des phases finales : tirage au sort, génération du tableau, avancement automatique,
// annulation et détermination du champion (FIN-01 à FIN-05, Personne 5).
// Fonctions pures, immuabilité, récursion terminale (@tailrec) et erreurs par valeurs.
package tournoi.domain

import scala.annotation.tailrec
import scala.util.Random
import tournoi.model.{ErrorKind, Match, Phase, Score, Stage, Team, Tournament, TournamentError}

object Knockout:
  private val wrongStageDraw = TournamentError(
    ErrorKind.WrongStage,
    "Le tirage au sort n’est possible qu’à l’étape Poule."
  )
  private val groupMatchesRemaining = TournamentError(
    ErrorKind.GroupMatchesRemaining,
    "Des matchs de poule n’ont pas encore un score."
  )
  private val wrongStageCancel = TournamentError(
    ErrorKind.WrongStage,
    "L’annulation du tableau n’est possible qu’à l’étape Phases finales."
  )
  private val knockoutLocked = TournamentError(
    ErrorKind.Locked,
    "Impossible d’annuler le tableau : des matchs des phases finales ont déjà un score."
  )

  private def nextPhase(phase: Phase): Option[Phase] = phase match
    case Phase.QuarterFinal => Some(Phase.SemiFinal)
    case Phase.SemiFinal    => Some(Phase.Final)
    case _                  => None

  private def firstRoundPhase(qualifiedCount: Int): Phase =
    if qualifiedCount >= 8 then Phase.QuarterFinal else Phase.SemiFinal

  private def winner(game: Match): Option[Int] =
    game.score.map(score => if score.goals1 > score.goals2 then game.team1 else game.team2)

  private def firstPhase(matches: List[Match]): Option[Phase] =
    List(Phase.QuarterFinal, Phase.SemiFinal, Phase.Final)
      .find(phase => matches.exists(_.phase == phase))

  private def shuffleQualifiers(qualified: List[Team], seed: Option[Long]): List[Team] =
    val rng = seed.map(new Random(_)).getOrElse(new Random())
    rng.shuffle(qualified)

  // Associe les équipes tirées au sort deux par deux pour composer le premier tour.
  private def buildFirstRound(
      drawOrder: List[Team],
      phase: Phase,
      startId: Int
  ): List[Match] =
    @tailrec
    def pairs(
        remaining: List[Team],
        roundNumber: Int,
        nextId: Int,
        acc: List[Match]
    ): List[Match] =
      remaining match
        case first :: second :: rest =>
          val game = Match(nextId, phase, roundNumber, first.id, second.id, None)
          pairs(rest, roundNumber + 1, nextId + 1, game :: acc)
        case _ => acc.reverse

    pairs(drawOrder, 1, startId, Nil)

  // On conserve l’identifiant d’une position existante. Son score n’est conservé que si les
  // participants n’ont pas changé ; aucune nouvelle rencontre ne récupère un ancien score.
  private def followingRound(
      games: List[Match],
      phase: Phase,
      existing: List[Match],
      nextId: Int
  ): (List[Match], Int) =
    @tailrec
    def pair(remaining: List[Match], result: List[Match], freshId: Int): (List[Match], Int) =
      remaining match
        case a :: b :: rest =>
          val participants = for
            first <- winner(a)
            second <- winner(b)
            if a.round % 2 == 1 && b.round == a.round + 1
          yield (first, second)
          participants match
            case Some((first, second)) =>
              val position = (a.round + 1) / 2
              val previous = existing.find(m => m.phase == phase && m.round == position)
              val game = previous match
                case Some(old) if old.team1 == first && old.team2 == second => old
                case Some(old) => old.copy(team1 = first, team2 = second, score = None)
                case None      => Match(freshId, phase, position, first, second, None)
              pair(rest, game :: result, if previous.isEmpty then freshId + 1 else freshId)
            case None =>
              // Une position absente ne doit pas décaler les paires suivantes.
              if a.round % 2 == 1 && b.round == a.round + 1 then pair(rest, result, freshId)
              else pair(b :: rest, result, freshId)
        case _ => (result.reverse, freshId)
    pair(games.sortBy(_.round), Nil, nextId)

  /** Tire au sort les équipes qualifiées selon le classement de la poule et crée le premier tour du
    * tableau (demi-finales ou quarts de finale). Passe l’étape à Phases finales. Erreurs :
    * WrongStage ou GroupMatchesRemaining (FIN-01, FIN-02).
    */
  def generateKnockout(
      tournament: Tournament,
      seed: Option[Long] = None
  ): Either[TournamentError, Tournament] =
    val groupMatches = tournament.matches.filter(_.phase == Phase.Group)
    val allGroupPlayed = groupMatches.nonEmpty && groupMatches.forall(_.score.isDefined)
    for
      _ <- Either.cond(tournament.stage == Stage.GroupStage, (), wrongStageDraw)
      _ <- Either.cond(allGroupPlayed, (), groupMatchesRemaining)
    yield
      val count = Standings.qualifiedCount(tournament.teams.size)
      val qualifiers = Standings.standings(tournament).take(count).map(_.team)
      val drawn = shuffleQualifiers(qualifiers, seed)
      val phase = firstRoundPhase(count)
      val nextId = tournament.matches.map(_.id).maxOption.getOrElse(0) + 1
      val firstRound = buildFirstRound(drawn, phase, nextId)
      tournament.copy(
        stage = Stage.Knockout,
        matches = tournament.matches ++ firstRound
      )

  /** Reconstruit les tours dépendants depuis le premier tour tiré au sort. Conserve les matchs
    * inchangés, recrée sans score ceux dont un vainqueur change et supprime les descendants d’un
    * match sans score. Une finale jouée termine le tournoi, son effacement le rouvre. Fonction
    * pure, sans erreur, sans nouveau tirage ; hors tableau, renvoie l’état inchangé (FIN-03).
    */
  def advance(tournament: Tournament): Tournament =
    if tournament.stage != Stage.Knockout && tournament.stage != Stage.Finished then tournament
    else
      val existing = tournament.matches.filterNot(_.phase == Phase.Group)
      firstPhase(existing) match
        case None => tournament
        case Some(start) =>
          @tailrec
          def rounds(
              phase: Phase,
              games: List[Match],
              built: List[Match],
              freshId: Int
          ): List[Match] =
            nextPhase(phase) match
              case None => built
              case Some(next) =>
                val (following, id) = followingRound(games, next, existing, freshId)
                rounds(next, following, built ++ following, id)

          val initial = existing.filter(_.phase == start).sortBy(_.round)
          val nextId = tournament.matches.map(_.id).maxOption.getOrElse(0) + 1
          val bracket = rounds(start, initial, initial, nextId)
          val finished = bracket.exists(m => m.phase == Phase.Final && m.score.isDefined)
          tournament.copy(
            stage = if finished then Stage.Finished else Stage.Knockout,
            matches = tournament.matches.filter(_.phase == Phase.Group) ++ bracket
          )

  /** Supprime les matchs des phases finales et revient à l’étape Poule si aucun match du tableau
    * n’a de score. Erreurs : WrongStage ou Locked (FIN-04).
    */
  def cancelKnockout(tournament: Tournament): Either[TournamentError, Tournament] =
    val knockoutMatches = tournament.matches.filterNot(_.phase == Phase.Group)
    val anyKnockoutScored = knockoutMatches.exists(_.score.isDefined)
    for
      _ <- Either.cond(tournament.stage == Stage.Knockout, (), wrongStageCancel)
      _ <- Either.cond(!anyKnockoutScored, (), knockoutLocked)
    yield tournament.copy(
      stage = Stage.GroupStage,
      matches = tournament.matches.filter(_.phase == Phase.Group)
    )

  /** Renvoie l’équipe championne si la finale a un score, sinon None (FIN-05). */
  def champion(tournament: Tournament): Option[Team] =
    val byId = tournament.teams.map(team => team.id -> team).toMap
    tournament.matches
      .find(_.phase == Phase.Final)
      .flatMap(winner)
      .flatMap(byId.get)
