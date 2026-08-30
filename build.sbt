
ThisBuild / scalaVersion := "3.3.8"

lazy val root = (project in file("."))
  .settings(
    name := "Project_24108151",
    scalacOptions += "-Wunused:imports,privates,locals,explicits,implicits,params,linted",

    libraryDependencies ++= {
      val osName = System.getProperty("os.name") match {
        case n if n.startsWith("Linux")   => "linux"
        case n if n.startsWith("Mac")     => "mac"
        case n if n.startsWith("Windows") => "win"
        case _                            => "win"
      }
      Seq("base", "controls", "fxml", "graphics", "media", "swing", "web").map(m =>
        "org.openjfx" % s"javafx-$m" % "21" classifier osName
      )
    },

    libraryDependencies ++= Seq(
      "org.scalafx" %% "scalafx" % "21.0.0-R32",
      "org.scalikejdbc" %% "scalikejdbc" % "4.3.0",
      "org.scalikejdbc" %% "scalikejdbc-config" % "4.3.0",
      "org.apache.derby" % "derby" % "10.16.1.1",
      "org.apache.derby" % "derbyshared" % "10.16.1.1",
      "org.apache.derby" % "derbytools" % "10.16.1.1",
      "ch.qos.logback" % "logback-classic" % "1.5.6",
      "com.github.tototoshi" %% "scala-csv" % "2.0.0"
    ),

    run / fork := true,

    assembly / assemblyMergeStrategy := {
      case PathList("module-info.class") => MergeStrategy.discard
      case PathList("META-INF", xs @ _*) => MergeStrategy.discard
      case x => MergeStrategy.first
    }
  )
