// Démarrage de l'application et fenêtre principale (SOC-05). Propriétaire : Personne 1.
package tournoi.app

import scalafx.application.JFXApp3
import scalafx.scene.Scene

object Main extends JFXApp3:
  override def start(): Unit =
    stage = new JFXApp3.PrimaryStage:
      title = "Tournoi de baby-foot"
      scene = new Scene(800, 600)
