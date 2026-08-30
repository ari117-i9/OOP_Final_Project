package controller

import javafx.event.ActionEvent
import javafx.fxml.FXML
import javafx.scene.control.{Tab, TabPane}
import scalafx.Includes.*
import scalafx.application.Platform
import scalafx.scene.control.Alert
import scalafx.scene.control.Alert.AlertType

import scala.annotation.nowarn

//ai-assisted: entry 8, 15
@nowarn("msg=unset private variable")
@nowarn("msg=unused private member")
@nowarn("msg=unused explicit parameter")
class MainController:

  @FXML private var mainTabPane: TabPane = _

  @FXML private var requestsTab: Tab = _
  @FXML private var distributionOrdersTab: Tab = _

  @FXML private var requestsIncludeController: RequestsController = _
  @FXML private var distributionOrdersIncludeController: DistributionOrdersController = _

  @FXML
  def initialize(): Unit =
    mainTabPane.selectionModel().selectedItemProperty().onChange { (_, _, selectedTab) =>
      if selectedTab == requestsTab then
        requestsIncludeController.refreshLookups()
      else if selectedTab == distributionOrdersTab then
        distributionOrdersIncludeController.refreshLookups()
    }

  @FXML
  private def onClose(event: ActionEvent): Unit =
    Platform.exit()

  @FXML
  private def onAbout(event: ActionEvent): Unit =
    val alert = new Alert(AlertType.Information):
      title = "About"
      headerText = "Pantry Manager"
      contentText = "A ScalaFX + FXML pantry & beneficiary management application.\nVersion 1.0"
    alert.showAndWait()