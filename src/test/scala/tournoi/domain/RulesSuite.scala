package tournoi.domain

import munit.FunSuite
import tournoi.model.{ErrorKind, TournamentError}

class RulesSuite extends FunSuite:
  private val invalidName = TournamentError(ErrorKind.InvalidName, "Nom invalide.")
  private val duplicateName = TournamentError(ErrorKind.DuplicateName, "Nom en double.")

  test("une liste vide accepte la valeur") {
    assertEquals(Rules.validate[String](Nil)("Tigres"), Right("Tigres"))
  }

  test("une règle qui échoue renvoie son erreur") {
    val rules: List[Rules.Rule[String]] = List(_ => Some(invalidName))
    assertEquals(Rules.validate(rules)("T"), Left(invalidName))
  }

  test("seule la première erreur est renvoyée quand plusieurs règles échouent") {
    val rules: List[Rules.Rule[String]] = List(
      _ => None,
      _ => Some(invalidName),
      _ => Some(duplicateName)
    )

    assertEquals(Rules.validate(rules)("T"), Left(invalidName))
  }
