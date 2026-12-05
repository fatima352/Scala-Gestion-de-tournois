// Validation générique par fonctions d’ordre supérieur (SOC-08).
package tournoi.domain

import tournoi.model.TournamentError

object Rules:
  type Rule[A] = A => Option[TournamentError]

  /** Renvoie la première erreur dans l’ordre des règles, ou la valeur validée. */
  def validate[A](rules: List[Rule[A]])(value: A): Either[TournamentError, A] =
    rules.iterator
      .map(rule => rule(value))
      .collectFirst { case Some(error) => error }
      .toLeft(value)
