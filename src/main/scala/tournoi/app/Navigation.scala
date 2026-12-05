// Navigation de la fenêtre principale (SOC-05) : écrans du parcours, état de chaque étape et
// message d'aide selon l'étape du tournoi. Fonctions pures, testées dans NavigationSuite.
package tournoi.app

import tournoi.domain.{Standings, Teams}
import tournoi.model.{Phase, Stage, Tournament}

/** Les 5 écrans du parcours, dans l'ordre. */
enum Screen:
  case Teams, Schedule, Scores, Standings, Knockout

/** État d'une étape du parcours (charte graphique). */
enum StepState:
  case Done, Current, Available, Locked

object Navigation:

  private def groupMatches(tournament: Tournament) =
    tournament.matches.filter(_.phase == Phase.Group)

  // Vrai quand la poule a des matchs et qu'ils ont tous un score.
  private def groupFinished(tournament: Tournament): Boolean =
    val matches = groupMatches(tournament)
    matches.nonEmpty && matches.forall(_.score.isDefined)

  private def baseState(tournament: Tournament, screen: Screen): StepState =
    (screen, tournament.stage) match
      case (Screen.Teams, Stage.Registration)                               => StepState.Available
      case (Screen.Teams, _)                                                => StepState.Done
      case (Screen.Schedule, Stage.Knockout | Stage.Finished)               => StepState.Done
      case (Screen.Schedule, _)                                             => StepState.Available
      case (Screen.Scores, Stage.Registration)                              => StepState.Locked
      case (Screen.Scores, Stage.GroupStage)                                => StepState.Available
      case (Screen.Scores, _)                                               => StepState.Done
      case (Screen.Standings, Stage.Registration)                           => StepState.Locked
      case (Screen.Standings, _)                                            => StepState.Available
      case (Screen.Knockout, Stage.Registration)                            => StepState.Locked
      case (Screen.Knockout, Stage.GroupStage) if groupFinished(tournament) => StepState.Available
      case (Screen.Knockout, Stage.GroupStage)                              => StepState.Locked
      case (Screen.Knockout, Stage.Knockout)                                => StepState.Available
      case (Screen.Knockout, Stage.Finished)                                => StepState.Done

  /** État d'une étape du parcours : en cours si c'est l'écran affiché, sinon fait, disponible ou
    * verrouillé selon l'étape du tournoi. Aucune erreur possible. SOC-05.
    */
  def stepState(tournament: Tournament, screen: Screen, selected: Screen): StepState =
    if screen == selected then StepState.Current else baseState(tournament, screen)

  /** Écran ouvert au démarrage selon l'étape du tournoi. Aucune erreur possible. SOC-05. */
  def defaultScreen(stage: Stage): Screen = stage match
    case Stage.Registration => Screen.Teams
    case Stage.GroupStage   => Screen.Scores
    case _                  => Screen.Knockout

  /** Nom affiché d'une étape du tournoi (badge « Étape : … »). Aucune erreur possible. SOC-05. */
  def stageLabel(stage: Stage): String = stage match
    case Stage.Registration => "Inscriptions"
    case Stage.GroupStage   => "Poule"
    case Stage.Knockout     => "Phases finales"
    case Stage.Finished     => "Terminé"

  private def registrationHint(tournament: Tournament): String =
    val count = Teams.teamCount(tournament)
    if Teams.canStart(tournament) then
      s"Prêt : $count équipes inscrites, vous pouvez générer le calendrier."
    else s"$count équipe(s) inscrite(s) : il en faut au moins ${Teams.minTeams} pour démarrer."

  private def groupHint(tournament: Tournament): String =
    val count = tournament.teams.size
    if groupFinished(tournament) then
      s"Poule terminée : ${Standings.qualifiedCount(count)} équipes qualifiées pour les " +
        s"${Standings.qualificationRound(count)}."
    else
      val matches = groupMatches(tournament)
      s"Poule en cours : ${matches.count(_.score.isDefined)} / ${matches.size} matchs joués."

  /** Message d'aide de la barre du bas selon l'étape du tournoi. Aucune erreur possible. SOC-05.
    */
  def hint(tournament: Tournament): String = tournament.stage match
    case Stage.Registration => registrationHint(tournament)
    case Stage.GroupStage   => groupHint(tournament)
    case Stage.Knockout     => "Saisissez les scores pour faire avancer le tableau."
    case Stage.Finished     => "Tournoi terminé."
