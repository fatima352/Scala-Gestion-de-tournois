package tournoi.app

import tournoi.model.{Match, Phase, Score, Stage, Team, Tournament}

class NavigationSuite extends munit.FunSuite:

  val teams = (1 to 6).toList.map(id => Team(id, s"Equipe $id", Nil))

  def groupMatch(id: Int, played: Boolean): Match =
    Match(id, Phase.Group, 1, 1, 2, Option.when(played)(Score(10, 5)))

  def tournament(stage: Stage, matches: List[Match]): Tournament =
    Tournament("Test", stage, teams, matches)

  val registration = tournament(Stage.Registration, Nil)
  val groupInProgress =
    tournament(Stage.GroupStage, List(groupMatch(1, true), groupMatch(2, false)))
  val groupDone = tournament(Stage.GroupStage, List(groupMatch(1, true), groupMatch(2, true)))

  test("l'écran affiché est toujours l'étape en cours") {
    assertEquals(
      Navigation.stepState(registration, Screen.Teams, Screen.Teams),
      StepState.Current
    )
  }

  test("inscriptions : le calendrier est disponible, les scores sont verrouillés") {
    assertEquals(
      Navigation.stepState(registration, Screen.Schedule, Screen.Teams),
      StepState.Available
    )
    assertEquals(
      Navigation.stepState(registration, Screen.Scores, Screen.Teams),
      StepState.Locked
    )
  }

  test("poule : les équipes sont faites et le classement disponible") {
    assertEquals(
      Navigation.stepState(groupInProgress, Screen.Teams, Screen.Scores),
      StepState.Done
    )
    assertEquals(
      Navigation.stepState(groupInProgress, Screen.Standings, Screen.Scores),
      StepState.Available
    )
  }

  test("poule en cours : les phases finales sont verrouillées") {
    assertEquals(
      Navigation.stepState(groupInProgress, Screen.Knockout, Screen.Scores),
      StepState.Locked
    )
  }

  test("poule terminée : les phases finales sont disponibles") {
    assertEquals(
      Navigation.stepState(groupDone, Screen.Knockout, Screen.Scores),
      StepState.Available
    )
  }

  test("phases finales : calendrier et scores sont faits") {
    val knockout = tournament(Stage.Knockout, Nil)
    assertEquals(
      Navigation.stepState(knockout, Screen.Schedule, Screen.Knockout),
      StepState.Done
    )
    assertEquals(Navigation.stepState(knockout, Screen.Scores, Screen.Knockout), StepState.Done)
  }

  test("tournoi terminé : les phases finales sont faites") {
    assertEquals(
      Navigation.stepState(tournament(Stage.Finished, Nil), Screen.Knockout, Screen.Teams),
      StepState.Done
    )
  }

  test("écran de démarrage selon l'étape du tournoi") {
    assertEquals(Navigation.defaultScreen(Stage.Registration), Screen.Teams)
    assertEquals(Navigation.defaultScreen(Stage.GroupStage), Screen.Scores)
    assertEquals(Navigation.defaultScreen(Stage.Knockout), Screen.Knockout)
    assertEquals(Navigation.defaultScreen(Stage.Finished), Screen.Knockout)
  }

  test("nom affiché de chaque étape du tournoi") {
    assertEquals(
      Stage.values.toList.map(Navigation.stageLabel),
      List("Inscriptions", "Poule", "Phases finales", "Terminé")
    )
  }

  test("aide des inscriptions quand on peut démarrer") {
    assertEquals(
      Navigation.hint(registration),
      "Prêt : 6 équipes inscrites, vous pouvez générer le calendrier."
    )
  }

  test("aide des inscriptions avec trop peu d'équipes") {
    val few = registration.copy(teams = teams.take(2))
    assertEquals(
      Navigation.hint(few),
      "2 équipe(s) inscrite(s) : il en faut au moins 4 pour démarrer."
    )
  }

  test("aide de la poule en cours avec le compteur de matchs") {
    assertEquals(Navigation.hint(groupInProgress), "Poule en cours : 1 / 2 matchs joués.")
  }

  test("aide de la poule terminée avec les qualifiés") {
    assertEquals(
      Navigation.hint(groupDone),
      "Poule terminée : 4 équipes qualifiées pour les demi-finales."
    )
  }

  test("aide du tournoi terminé") {
    assertEquals(Navigation.hint(tournament(Stage.Finished, Nil)), "Tournoi terminé.")
  }
