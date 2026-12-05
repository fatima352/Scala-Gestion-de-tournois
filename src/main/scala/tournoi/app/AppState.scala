// État atomique partagé et notifications après mise à jour (SOC-03).
package tournoi.app

import java.util.concurrent.atomic.AtomicReference
import scala.annotation.tailrec
import tournoi.model.{Tournament, TournamentError}

final class AppState(
    initial: Tournament,
    onChange: (() => Tournament) => Unit = _ => ()
):
  private val state = new AtomicReference(initial)
  private val listeners = new AtomicReference(List.empty[() => Unit])

  /** Lit le dernier tournoi validé. */
  def current: Tournament = state.get()

  /** Abonne un rappel aux changements du tournoi. */
  def subscribe(listener: () => Unit): Unit =
    listeners.updateAndGet(existing => listener :: existing)
    ()

  /** Applique une action pure et la rejoue si l’état a changé entre-temps. */
  def update(
      action: Tournament => Either[TournamentError, Tournament]
  ): Either[TournamentError, Tournament] =
    @tailrec
    def commit(): Either[TournamentError, Tournament] =
      val before = current
      action(before) match
        case Left(error) => Left(error)
        case Right(after) =>
          if state.compareAndSet(before, after) then Right(after)
          else commit()

    commit().map { updated =>
      onChange(() => current)
      listeners.get().foreach(listener => listener())
      updated
    }
