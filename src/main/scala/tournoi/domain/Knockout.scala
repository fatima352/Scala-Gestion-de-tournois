// Avancement automatique du tableau (FIN-03), dépendance de la saisie des scores (SCO-04).
// Les autres fonctionnalités des phases finales restent à la charge de la Personne 5.
// Récursion terminale, pattern matching sur les listes et données immuables.
package tournoi.domain

import scala.annotation.tailrec
import tournoi.model.{Match, Phase, Stage, Tournament}

object Knockout:
  private def nextPhase(phase: Phase): Option[Phase] = phase match
    case Phase.QuarterFinal => Some(Phase.SemiFinal)
    case Phase.SemiFinal    => Some(Phase.Final)
    case _                  => None

  private def winner(game: Match): Option[Int] =
    game.score.map(score => if score.goals1 > score.goals2 then game.team1 else game.team2)

  private def firstPhase(matches: List[Match]): Option[Phase] =
    List(Phase.QuarterFinal, Phase.SemiFinal, Phase.Final)
      .find(phase => matches.exists(_.phase == phase))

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
