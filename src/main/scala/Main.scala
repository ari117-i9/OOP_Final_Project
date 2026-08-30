import java.sql.{DriverManager, SQLException}
import javafx.fxml.FXMLLoader
import javafx.scene.Parent
import scalikejdbc.ConnectionPool
import scalafx.application.{JFXApp3, Platform}
import scalafx.application.JFXApp3.PrimaryStage
import scalafx.scene.Scene
import scalafx.scene.control.Alert
import scalafx.scene.control.Alert.AlertType
import scalafx.Includes.*

import model.{DatabaseInitializer,SampleLoader}
//ai-assisted: entry 8, 14
object Main extends JFXApp3:

  private val DerbyShutdownUrl = "jdbc:derby:pantrydb;shutdown=true"
  private val MainShellFxml = "/fxml/MainShell.fxml"

  override def start(): Unit =
    try
      initializeDatabase()
      loadSample()
      registerConnectionPoolShutdownHook()

      val root: Parent = loadMainShell()

      stage = new PrimaryStage:
        title = "Food Pantry Inventory & Demand"
        scene = new Scene(root)
        minWidth = 1000
        minHeight = 600

    catch
      case ex: Exception =>
        showFatalStartupError(ex)
        Platform.exit()
        
  private def initializeDatabase(): Unit =
    DatabaseInitializer.initialize()

  private def loadSample(): Unit =
    SampleLoader.loadAll()

  // 2. Register connection pool shutdown hook
  private def registerConnectionPoolShutdownHook(): Unit =
    sys.addShutdownHook {
      ConnectionPool.closeAll()
      shutdownDerby()
    }

  private def shutdownDerby(): Unit =
    try
      DriverManager.getConnection(DerbyShutdownUrl)
    catch
      case e: SQLException if e.getSQLState == "08006" => ()
      case _: SQLException                             => ()

  private def loadMainShell(): Parent =
    val fxmlUrl = Option(getClass.getResource(MainShellFxml))
      .getOrElse(throw new IllegalStateException(s"Could not find $MainShellFxml on the classpath."))
    new FXMLLoader(fxmlUrl).load()

  private def showFatalStartupError(ex: Exception): Unit =
    val alert = new Alert(AlertType.Error):
      title = "Startup failed"
      headerText = "The application could not start."
      contentText = Option(ex.getMessage).getOrElse(ex.toString)
    alert.showAndWait()
