package controller

import java.time.LocalDate
import scala.util.{Failure, Success, Try}
import javafx.fxml.FXML
import javafx.scene.control.{Button, ComboBox, DatePicker, Label, TableColumn, TableView, TextField}
import scalafx.Includes.*
import scalafx.collections.ObservableBuffer
import scalafx.beans.property.StringProperty
import scalafx.scene.control.Alert
import scalafx.scene.control.Alert.AlertType
import scalafx.scene.control.ButtonType
import model.*

import scala.annotation.nowarn

//ai-assisted: entry 13, 15
@nowarn("msg=unset private variable")
class DistributionOrdersController:

  @FXML private var table: TableView[DistributionOrder] = _
  @FXML private var colOrderId: TableColumn[DistributionOrder, String] = _
  @FXML private var colRequestId: TableColumn[DistributionOrder, String] = _
  @FXML private var colBeneficiary: TableColumn[DistributionOrder, String] = _
  @FXML private var colItems: TableColumn[DistributionOrder, String] = _
  @FXML private var colTotalUnits: TableColumn[DistributionOrder, String] = _

  @FXML private var searchField: TextField = _
  @FXML private var searchButton: Button = _
  @FXML private var viewAllButton: Button = _

  @FXML private var planDatePicker: DatePicker = _
  @FXML private var generatePlanButton: Button = _

  @FXML private var orderIdLabel: Label = _
  @FXML private var requestIdLabel: Label = _
  @FXML private var beneficiaryLabel: Label = _

  @FXML private var itemCombo: ComboBox[Item] = _
  @FXML private var quantityField: TextField = _
  @FXML private var addItemButton: Button = _
  @FXML private var itemsTable: TableView[AllocatedItem] = _
  @FXML private var colAllocItemCode: TableColumn[AllocatedItem, String] = _
  @FXML private var colAllocName: TableColumn[AllocatedItem, String] = _
  @FXML private var colAllocQuantity: TableColumn[AllocatedItem, String] = _
  @FXML private var removeItemButton: Button = _

  @FXML private var saveButton: Button = _
  @FXML private var clearButton: Button = _
  @FXML private var deleteButton: Button = _

  @FXML private var statusLabel: Label = _

  private var editingOrder: Option[DistributionOrder] = None
  private var allItems: List[Item] = Nil
  private var itemNameByCode: Map[String, String] = Map.empty
  private var beneficiaryNameById: Map[String, String] = Map.empty
  private val editingItemsBuffer = ObservableBuffer.empty[AllocatedItem]

  private val distributionPlanner =
    new DistributionPlanner(ItemRepository, RequestRepository, BeneficiaryRepository, DistributionOrderRepository)

  @FXML
  def initialize(): Unit =
    wireTableColumns()
    wireItemsTableColumns()
    itemsTable.items = editingItemsBuffer
    wireButtonActions()
    wireSelectionListener()
    loadAll()
    clearForm()

  private def wireTableColumns(): Unit =
    colOrderId.cellValueFactory = data => StringProperty(data.value.orderId)
    colRequestId.cellValueFactory = data => StringProperty(data.value.requestId)
    colBeneficiary.cellValueFactory = data =>
      val id = data.value.beneficiaryId
      StringProperty(s"$id — ${beneficiaryNameById.getOrElse(id, "unknown")}")
    colItems.cellValueFactory = data =>
      StringProperty(data.value.items.map(i => s"${i.itemCode}×${i.quantity}").mkString(", "))
    colTotalUnits.cellValueFactory = data => StringProperty(data.value.totalUnitsAllocated.toString)

  private def wireItemsTableColumns(): Unit =
    colAllocItemCode.cellValueFactory = data => StringProperty(data.value.itemCode)
    colAllocName.cellValueFactory = data => StringProperty(itemNameByCode.getOrElse(data.value.itemCode, "unknown"))
    colAllocQuantity.cellValueFactory = data => StringProperty(data.value.quantity.toString)

  private def listCellShowing[A](render: A => String): javafx.util.Callback[javafx.scene.control.ListView[A], javafx.scene.control.ListCell[A]] =
    _ => new javafx.scene.control.ListCell[A]:
      override def updateItem(value: A, empty: Boolean): Unit =
        super.updateItem(value, empty)
        setText(if empty || value == null then null else render(value))

  private def populateReferenceData(): Unit =
    beneficiaryNameById = BeneficiaryRepository.findAll().map(b => b.beneficiaryId -> b.name).toMap
    allItems = ItemRepository.findAll()
    itemNameByCode = allItems.map(i => i.itemCode -> i.name).toMap
    val cellFactory = listCellShowing[Item](i => s"${i.itemCode} — ${i.name}")
    itemCombo.items = ObservableBuffer(allItems*)
    itemCombo.cellFactory = cellFactory
    itemCombo.buttonCell = cellFactory.call(null)

  private def wireButtonActions(): Unit =
    searchButton.onAction = _ => onSearch()
    viewAllButton.onAction = _ => onViewAll()
    generatePlanButton.onAction = _ => onGeneratePlan()
    addItemButton.onAction = _ => onAddItem()
    removeItemButton.onAction = _ => onRemoveItem()
    saveButton.onAction = _ => onSave()
    clearButton.onAction = _ => clearForm()
    deleteButton.onAction = _ => onDelete()

  private def wireSelectionListener(): Unit =
    table.selectionModel().selectedItemProperty().onChange { (_, _, selected) =>
      Option(selected).foreach(populateForm)
    }

  private def loadAll(): Unit =
    refreshTable(DistributionOrderRepository.findAll())

  private def refreshTable(orders: Seq[DistributionOrder]): Unit =
    table.items = ObservableBuffer(orders*)

  private def onSearch(): Unit =
    runSafely {
      refreshTable(DistributionOrderRepository.search(searchField.text().trim))
      showStatus(s"Found ${table.items().size()} order(s).", error = false)
    }

  private def onViewAll(): Unit =
    runSafely {
      searchField.text = ""
      loadAll()
      showStatus(s"Showing all ${table.items().size()} order(s).", error = false)
    }

  private def onGeneratePlan(): Unit =
    Option(planDatePicker.value()) match
      case None =>
        showStatus("Choose a date to generate a plan for.", error = true)
      case Some(planDate) =>
        runSafely {
          val dailyRequests = RequestRepository.findMatching(_.date == planDate)
          val alreadyPlanned = dailyRequests.exists(r => DistributionOrderRepository.existsForRequestId(r.requestId))

          if dailyRequests.isEmpty then
            table.items = ObservableBuffer.empty[DistributionOrder]
            showStatus(s"No requests found for $planDate — nothing to plan.", error = true)
          else if alreadyPlanned then
            table.items = ObservableBuffer.empty[DistributionOrder]
            showStatus(
              s"A distribution plan for $planDate already exists. Existing orders are still saved — use Search or View All to see them.",
              error = true
            )
          else
            val generated = distributionPlanner.generateDailyPlan(planDate)
            loadAll()
            clearForm()
            showStatus(s"Generated ${generated.size} distribution order(s) for $planDate.", error = false)
        }

  private def onAddItem(): Unit =
    val chosenItem = Option(itemCombo.value())
    val quantityText = quantityField.text().trim

    val validationResult: Either[List[String], AllocatedItem] = for
      item <- chosenItem.toRight(List("Choose an item to add."))
      _ <- Either.cond(
        !editingItemsBuffer.exists(_.itemCode == item.itemCode),
        (),
        List("That item is already on this order — remove it first to change the quantity.")
      )
      quantity <- parseQuantity(quantityText)
    yield AllocatedItem(item.itemCode, quantity)

    validationResult match
      case Left(errors) =>
        showStatus(errors.mkString(" "), error = true)
      case Right(allocated) =>
        editingItemsBuffer += allocated
        itemCombo.value = null
        quantityField.text = ""
        showStatus(s"Added ${allocated.itemCode} × ${allocated.quantity}.", error = false)

  private def parseQuantity(text: String): Either[List[String], Int] =
    if text.isEmpty then
      Left(List("Quantity is required."))
    else
      Try(text.toInt) match
        case Success(q) if q <= 0 => Left(List("Quantity must be a positive whole number."))
        case Success(q) => Right(q)
        case Failure(_) => Left(List("Quantity must be a whole number, e.g. 3."))

  private def onRemoveItem(): Unit =
    Option(itemsTable.selectionModel().getSelectedItem) match
      case None =>
        showStatus("Select an allocated item to remove.", error = true)
      case Some(selected) =>
        editingItemsBuffer -= selected

  private def onSave(): Unit =
    editingOrder match
      case None =>
        showStatus("Select an existing distribution order to edit — new orders can only be made via Generate Daily Plan.", error = true)
      case Some(original) =>
        if editingItemsBuffer.isEmpty then
          showStatus("An order needs at least one allocated item.", error = true)
        else
          runSafely {
            val updated = original.copy(items = editingItemsBuffer.toList)
            DistributionOrderRepository.save(updated)
            loadAll()
            clearForm()
            showStatus(s"Updated order ${updated.orderId}.", error = false)
          }

  private def onDelete(): Unit =
    Option(table.selectionModel().getSelectedItem()) match
      case None =>
        showStatus("Select an order in the table to delete.", error = true)
      case Some(selected) =>
        val confirm = new Alert(AlertType.Confirmation):
          title = "Confirm delete"
          headerText = s"Delete order ${selected.orderId}?"
          contentText = "This will permanently remove this distribution order."
        confirm.showAndWait() match
          case Some(ButtonType.OK) =>
            runSafely {
              DistributionOrderRepository.delete(selected.orderId)
              loadAll()
              clearForm()
              showStatus(s"Deleted order ${selected.orderId}.", error = false)
            }
          case _ => ()

  private def populateForm(order: DistributionOrder): Unit =
    editingOrder = Some(order)
    orderIdLabel.text = order.orderId
    requestIdLabel.text = order.requestId
    beneficiaryLabel.text = s"${order.beneficiaryId} — ${beneficiaryNameById.getOrElse(order.beneficiaryId, "unknown")}"
    editingItemsBuffer.clear()
    editingItemsBuffer ++= order.items
    saveButton.text = "Update Order"

  private def clearForm(): Unit =
    editingOrder = None
    table.selectionModel().clearSelection()
    populateReferenceData()
    orderIdLabel.text = "(select an order, or generate a plan)"
    requestIdLabel.text = ""
    beneficiaryLabel.text = ""
    itemCombo.value = null
    quantityField.text = ""
    editingItemsBuffer.clear()
    saveButton.text = "Update Order"
    if planDatePicker.value() == null then planDatePicker.value = LocalDate.now()

  private def runSafely(block: => Unit): Unit =
    Try(block) match
      case Success(_) => ()
      case Failure(ex) =>
        showStatus(s"Something went wrong: ${Option(ex.getMessage).getOrElse(ex.toString)}", error = true)

  private def showStatus(message: String, error: Boolean): Unit =
    statusLabel.text = message
    statusLabel.style = if error then "-fx-text-fill: #b00020;" else "-fx-text-fill: #1a7f37;"

  def refreshLookups(): Unit =
    populateReferenceData()