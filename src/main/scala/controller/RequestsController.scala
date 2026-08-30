package controller

import java.time.LocalDate
import scala.util.{Failure, Success, Try}
import scala.jdk.CollectionConverters.*
import javafx.fxml.FXML
import javafx.scene.control.{Button, ComboBox, DatePicker, Label, ListCell, ListView, SelectionMode, TableColumn, TableView, TextField}
import scalafx.Includes.*
import scalafx.collections.ObservableBuffer
import scalafx.beans.property.StringProperty
import scalafx.scene.control.Alert
import scalafx.scene.control.Alert.AlertType
import scalafx.scene.control.ButtonType
import model.*

import scala.annotation.nowarn

//ai-assisted: entry 11, 15
@nowarn("msg=unset private variable")
class RequestsController:

  @FXML private var table: TableView[Request] = _
  @FXML private var colRequestId: TableColumn[Request, String] = _
  @FXML private var colBeneficiary: TableColumn[Request, String] = _
  @FXML private var colUrgency: TableColumn[Request, String] = _
  @FXML private var colDate: TableColumn[Request, String] = _
  @FXML private var colItems: TableColumn[Request, String] = _

  @FXML private var searchField: TextField = _
  @FXML private var searchButton: Button = _
  @FXML private var viewAllButton: Button = _

  @FXML private var requestIdLabel: Label = _
  @FXML private var beneficiaryCombo: ComboBox[Beneficiary] = _
  @FXML private var urgencyCombo: ComboBox[Urgency] = _
  @FXML private var requestDatePicker: DatePicker = _

  @FXML private var itemFilterField: TextField = _
  @FXML private var availableItemsList: ListView[Item] = _
  @FXML private var selectedItemsList: ListView[Item] = _
  @FXML private var addItemsButton: Button = _
  @FXML private var removeItemsButton: Button = _

  @FXML private var saveButton: Button = _
  @FXML private var clearButton: Button = _
  @FXML private var deleteButton: Button = _

  @FXML private var statusLabel: Label = _

  private var editingRequestId: Option[String] = None
  private var allBeneficiaries: List[Beneficiary] = Nil
  private var allItems: List[Item] = Nil
  private var beneficiaryNameById: Map[String, String] = Map.empty
  private val selectedItemsBuffer = ObservableBuffer.empty[Item]

  @FXML
  def initialize(): Unit =
    wireTableColumns()
    configureItemLists()
    wireButtonActions()
    wireSelectionListener()
    loadAll()
    clearForm()

  private def wireTableColumns(): Unit =
    colRequestId.cellValueFactory = data => StringProperty(data.value.requestId)
    colBeneficiary.cellValueFactory = data =>
      val id = data.value.beneficiaryId
      StringProperty(s"$id — ${beneficiaryNameById.getOrElse(id, "unknown")}")
    colUrgency.cellValueFactory = data => StringProperty(data.value.urgency.toString)
    colDate.cellValueFactory = data => StringProperty(data.value.date.toString)
    colItems.cellValueFactory = data => StringProperty(data.value.requestedItemCodes.mkString(", "))

  private def listCellShowing[A](render: A => String): javafx.util.Callback[ListView[A], ListCell[A]] =
    _ => new ListCell[A]:
      override def updateItem(value: A, empty: Boolean): Unit =
        super.updateItem(value, empty)
        setText(if empty || value == null then null else render(value))

  private def configureItemLists(): Unit =
    val cellFactory = listCellShowing[Item](i => s"${i.itemCode} — ${i.name}")
    availableItemsList.cellFactory = cellFactory
    selectedItemsList.cellFactory = cellFactory
    availableItemsList.selectionModel().selectionMode = SelectionMode.MULTIPLE
    selectedItemsList.selectionModel().selectionMode = SelectionMode.MULTIPLE
    selectedItemsList.items = selectedItemsBuffer
    itemFilterField.text.onChange { (_, _, _) => refreshAvailableItems() }

  private def populateBeneficiaryCombo(): Unit =
    allBeneficiaries = BeneficiaryRepository.findAll()
    beneficiaryNameById = allBeneficiaries.map(b => b.beneficiaryId -> b.name).toMap
    val cellFactory = listCellShowing[Beneficiary](b => s"${b.beneficiaryId} — ${b.name}")
    beneficiaryCombo.items = ObservableBuffer(allBeneficiaries*)
    beneficiaryCombo.cellFactory = cellFactory
    beneficiaryCombo.buttonCell = cellFactory.call(null)

  private def populateUrgencyCombo(): Unit =
    urgencyCombo.items = ObservableBuffer(Urgency.values*)

  private def wireButtonActions(): Unit =
    searchButton.onAction = _ => onSearch()
    viewAllButton.onAction = _ => onViewAll()
    addItemsButton.onAction = _ => onAddItems()
    removeItemsButton.onAction = _ => onRemoveItems()
    saveButton.onAction = _ => onSave()
    clearButton.onAction = _ => clearForm()
    deleteButton.onAction = _ => onDelete()

  private def wireSelectionListener(): Unit =
    table.selectionModel().selectedItemProperty().onChange { (_, _, selected) =>
      Option(selected).foreach(populateForm)
    }

  private def loadAll(): Unit =
    refreshTable(RequestRepository.findAll())

  private def refreshTable(requests: Seq[Request]): Unit =
    table.items = ObservableBuffer(requests*)

  private def onSearch(): Unit =
    runSafely {
      refreshTable(RequestRepository.search(searchField.text().trim))
      showStatus(s"Found ${table.items().size()} request(s).", error = false)
    }

  private def onViewAll(): Unit =
    runSafely {
      searchField.text = ""
      loadAll()
      showStatus(s"Showing all ${table.items().size()} request(s).", error = false)
    }

  private def refreshAvailableItems(): Unit =
    val filterText = itemFilterField.text().trim.toLowerCase
    val selectedCodes = selectedItemsBuffer.map(_.itemCode).toSet
    val visible = allItems
      .filterNot(i => selectedCodes.contains(i.itemCode))
      .filter(i => filterText.isEmpty || i.itemCode.toLowerCase.contains(filterText) || i.name.toLowerCase.contains(filterText))
    availableItemsList.items = ObservableBuffer(visible*)

  private def onAddItems(): Unit =
    val chosen = availableItemsList.selectionModel().getSelectedItems.asScala.toList
    if chosen.isEmpty then
      showStatus("Select one or more items from Available to add.", error = true)
    else
      selectedItemsBuffer ++= chosen
      availableItemsList.selectionModel().clearSelection()
      refreshAvailableItems()

  private def onRemoveItems(): Unit =
    val chosen = selectedItemsList.selectionModel().getSelectedItems.asScala.toList
    if chosen.isEmpty then
      showStatus("Select one or more items in the request to remove.", error = true)
    else
      selectedItemsBuffer --= chosen
      selectedItemsList.selectionModel().clearSelection()
      refreshAvailableItems()

  private def onSave(): Unit =
    buildRequest() match
      case Left(errors) =>
        showStatus(errors.mkString(" "), error = true)
      case Right(request) =>
        runSafely {
          val saved = RequestRepository.save(request)
          loadAll()
          clearForm()
          showStatus(s"Saved request ${saved.requestId}.", error = false)
        }

  private def onDelete(): Unit =
    Option(table.selectionModel().getSelectedItem) match
      case None =>
        showStatus("Select a request in the table to delete.", error = true)
      case Some(selected) =>
        val confirm = new Alert(AlertType.Confirmation):
          title = "Confirm delete"
          headerText = s"Delete request ${selected.requestId}?"
          contentText = s"This will permanently remove this request and will also permanently remove any distribution orders associated with this request. This cannot be undone."
        confirm.showAndWait() match
          case Some(ButtonType.OK) =>
            runSafely {
              RequestRepository.delete(selected.requestId)
              loadAll()
              clearForm()
              showStatus(s"Deleted request ${selected.requestId}.", error = false)
            }
          case _ => ()

  private def populateForm(request: Request): Unit =
    editingRequestId = Some(request.requestId)
    requestIdLabel.text = request.requestId
    beneficiaryCombo.value = allBeneficiaries.find(_.beneficiaryId == request.beneficiaryId).orNull
    urgencyCombo.value = request.urgency
    requestDatePicker.value = request.date
    selectedItemsBuffer.clear()
    selectedItemsBuffer ++= allItems.filter(i => request.requestedItemCodes.contains(i.itemCode))
    refreshAvailableItems()
    saveButton.text = "Update Request"

  private def clearForm(): Unit =
    editingRequestId = None
    table.selectionModel().clearSelection()
    populateBeneficiaryCombo()
    populateUrgencyCombo()
    allItems = ItemRepository.findAll()
    requestIdLabel.text = "(auto-generated)"
    beneficiaryCombo.value = null
    urgencyCombo.value = null
    requestDatePicker.value = LocalDate.now()
    itemFilterField.text = ""
    selectedItemsBuffer.clear()
    refreshAvailableItems()
    saveButton.text = "Add Request"
    beneficiaryCombo.requestFocus()

  private def buildRequest(): Either[List[String], Request] =
    val beneficiaryRes = Option(beneficiaryCombo.value()).toRight("Beneficiary is required.")
    val urgencyRes = Option(urgencyCombo.value()).toRight("Urgency is required.")

    val requestDateRes = Option(requestDatePicker.value()) match
      case None => Left("Request date is required.")
      case Some(date) if date.isAfter(LocalDate.now()) => Left("Request date can't be in the future.")
      case Some(date) => Right(date)

    val itemCodes = selectedItemsBuffer.map(_.itemCode).toList
    val itemCodesRes = if itemCodes.isEmpty then Left("Select at least one item for this request.") else Right(itemCodes)

    val allResults = List(beneficiaryRes, urgencyRes, requestDateRes, itemCodesRes)
    val errors = allResults.collect { case Left(err) => err }

    if errors.nonEmpty then
      Left(errors)
    else
      Try(
        Request(
          editingRequestId.getOrElse(""),
          beneficiaryRes.toOption.get.beneficiaryId,
          itemCodesRes.toOption.get,
          urgencyRes.toOption.get,
          requestDateRes.toOption.get
        )
      ) match
        case Success(request) => Right(request)
        case Failure(ex) => Left(List(Option(ex.getMessage).getOrElse("Invalid request data.")))  

  private def runSafely(block: => Unit): Unit =
    Try(block) match
      case Success(_) => ()
      case Failure(ex) =>
        showStatus(s"Something went wrong: ${Option(ex.getMessage).getOrElse(ex.toString)}", error = true)

  private def showStatus(message: String, error: Boolean): Unit =
    statusLabel.text = message
    statusLabel.style = if error then "-fx-text-fill: #b00020;" else "-fx-text-fill: #1a7f37;"

  def refreshLookups(): Unit =
    populateBeneficiaryCombo()
    populateUrgencyCombo()
    allItems = ItemRepository.findAll()
    refreshAvailableItems()