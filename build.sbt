ThisBuild / scalaVersion := "3.10.0"
ThisBuild / version      := "0.1.0"

lazy val root = (project in file("."))
  .settings(
    name := "gestion-de-tournois",
    libraryDependencies ++= Seq(
      "org.scalafx"  %% "scalafx" % "27.0.0-R39",
      "com.lihaoyi"  %% "upickle" % "4.4.3",
      "org.scalameta" %% "munit"  % "1.3.6" % Test
    ),
    fork := true
  )
