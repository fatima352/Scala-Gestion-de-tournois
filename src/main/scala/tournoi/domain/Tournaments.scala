// Création d'un tournoi vide et remise à zéro (SOC-04, SOC-10).
// Fonctions pures : elles ne lisent ni n'écrivent aucun fichier.
package tournoi.domain

import tournoi.model.{Stage, Tournament}

object Tournaments:
  /** Nom du tournoi créé quand aucun fichier n'existe (SOC-04). */
  val defaultName = "Tournoi de baby-foot"

  /** Tournoi vide à l'étape Inscriptions, sans équipe ni match (SOC-04). */
  def empty(name: String): Tournament =
    Tournament(name, Stage.Registration, Nil, Nil)

  /** Nouveau tournoi : garde le nom, efface équipes et matchs, revient aux Inscriptions. Possible à
    * toutes les étapes, ne peut pas échouer (SOC-10).
    */
  def newTournament(tournament: Tournament): Tournament =
    empty(tournament.name)
