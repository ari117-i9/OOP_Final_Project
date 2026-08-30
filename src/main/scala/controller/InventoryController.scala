package controller

import java.time.LocalDate
import scala.util.{Failure, Success, Try}
import scala.math.BigDecimal.RoundingMode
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

//ai-assisted: entry 8, 9
@nowarn("msg=unset private variable")
class InventoryController:

  @FXML private var table: TableView[Item] = _
  @FXML private var colItemCode: TableColumn[Item, String] = _
  @FXML private var colName: TableColumn[Item, String] = _
  @FXML private var colBrand: TableColumn[Item, String] = _
  @FXML private var colCategory: TableColumn[Item, String] = _
  @FXML private var colMeasurementUnit: TableColumn[Item, String] = _
  @FXML private var colLocation: TableColumn[Item, String] = _
  @FXML private var colTemperature: TableColumn[Item, String] = _
  @FXML private var colQuantity: TableColumn[Item, String] = _
  @FXML private var colUnitCost: TableColumn[Item, String] = _
  @FXML private var colDateReceived: TableColumn[Item, String] = _
  @FXML private var colExpirationDate: TableColumn[Item, String] = _

  @FXML private var searchField: TextField = _
  @FXML private var searchButton: Button = _
  @FXML private var viewAllButton: Button = _

  @FXML private var expiringDaysField: TextField = _
  @FXML private var findExpiringButton: Button = _

  @FXML private var itemCodeLabel: Label = _
  @FXML private var nameField: TextField = _
  @FXML private var brandField: TextField = _
  @FXML private var categoryCombo: ComboBox[Category] = _
  @FXML private var measurementUnitCombo: ComboBox[MeasurementUnit] = _
  @FXML private var locationCombo: ComboBox[Location] = _
  @FXML private var temperatureCombo: ComboBox[Temperature] = _
  @FXML private var quantityField: TextField = _
  @FXML private var unitCostField: TextField = _
  @FXML private var dateReceivedPicker: DatePicker = _
  @FXML private var expirationDatePicker: DatePicker = _

  @FXML private var saveButton: Button = _
  @FXML private var clearButton: Button = _
  @FXML private var deleteButton: Button = _

  @FXML private var statusLabel: Label = _

  private var editingItemCode: Option[String] = None

  @FXML
  def initialize(): Unit =
    wireTableColumns()
    populateComboBoxes()
    wireButtonActions()
    wireSelectionListener()
    loadAll()
    clearForm()

  private def wireTableColumns(): Unit =
    colItemCode.cellValueFactory = data => StringProperty(data.value.itemCode)
    colName.cellValueFactory = data => StringProperty(data.value.name)
    colBrand.cellValueFactory = data => StringProperty(data.value.brand)
    colCategory.cellValueFactory = data => StringProperty(data.value.category.toString)
    colMeasurementUnit.cellValueFactory = data => StringProperty(data.value.measurementUnit.toString)
    colLocation.cellValueFactory = data => StringProperty(data.value.location.toString)
    colTemperature.cellValueFactory = data => StringProperty(data.value.temperature.toString)
    colQuantity.cellValueFactory = data => StringProperty(data.value.quantity.toString)
    colUnitCost.cellValueFactory = data => StringProperty(formatCurrency(data.value.unitCost))
    colDateReceived.cellValueFactory = data => StringProperty(data.value.dateReceived.toString)
    colExpirationDate.cellValueFactory = data =>
      StringProperty(data.value.expirationDate.map(_.toString).getOrElse(""))

  private def populateComboBoxes(): Unit =
    categoryCombo.items = ObservableBuffer(Category.values*)
    measurementUnitCombo.items = ObservableBuffer(MeasurementUnit.values*)
    locationCombo.items = ObservableBuffer(Location.values*)
    temperatureCombo.items = ObservableBuffer(Temperature.values*)

  private def wireButtonActions(): Unit =
    searchButton.onAction = _ => onSearch()
    viewAllButton.onAction = _ => onViewAll()
    findExpiringButton.onAction = _ => onFindExpiring()
    saveButton.onAction = _ => onSave()
    clearButton.onAction = _ => clearForm()
    deleteButton.onAction = _ => onDelete()

  private def wireSelectionListener(): Unit =
    table.selectionModel().selectedItemProperty().onChange { (_, _, selected) =>
      Option(selected).foreach(populateForm)
    }

  private def loadAll(): Unit =
    refreshTable(ItemRepository.findAll())

  private def refreshTable(items: Seq[Item]): Unit =
    table.items = ObservableBuffer(items*)

  private def onSearch(): Unit =
    runSafely {
      refreshTable(ItemRepository.search(searchField.text().trim))
      showStatus(s"Found ${table.items().size()} item(s).", error = false)
    }

  private def onViewAll(): Unit =
    runSafely {
      searchField.text = ""
      loadAll()
      showStatus(s"Showing all ${table.items().size()} item(s).", error = false)
    }

  private def onFindExpiring(): Unit =
    val raw = expiringDaysField.text().trim
    if raw.isEmpty then
      showStatus("Enter a number of days to check for expiring items.", error = true)
    else
      Try(raw.toInt) match
        case Success(days) if days < 0 =>
          showStatus("Number of days can't be negative.", error = true)
        case Success(days) =>
          runSafely {
            refreshTable(ItemRepository.findExpiringWithin(days))
            showStatus(s"Found ${table.items().size()} item(s) expiring within $days day(s).", error = false)
          }
        case Failure(_) =>
          showStatus("Days must be a whole number, e.g. 7.", error = true)

  private def onSave(): Unit =
    buildItem() match
      case Left(errors) =>
        showStatus(errors.mkString(" "), error = true)
      case Right(item) =>
        runSafely {
          val saved = ItemRepository.save(item)
          loadAll()
          clearForm()
          showStatus(s"Saved item ${saved.itemCode}.", error = false)
        }

  private def onDelete(): Unit =
    Option(table.selectionModel().getSelectedItem) match
      case None =>
        showStatus("Select an item in the table to delete.", error = true)
      case Some(selected) =>
        val confirm = new Alert(AlertType.Confirmation):
          title = "Confirm delete"
          headerText = s"Delete item ${selected.itemCode}?"
          contentText = s"This will permanently remove '${selected.name}' from inventory and will also permanently remove any requests and distribution orders associated with '${selected.name}'. This cannot be undone."
        confirm.showAndWait() match
          case Some(ButtonType.OK) =>
            runSafely {
              ItemRepository.delete(selected.itemCode)
              loadAll()
              clearForm()
              showStatus(s"Deleted item ${selected.itemCode}.", error = false)
            }
          case _ => ()

  private def populateForm(item: Item): Unit =
    editingItemCode = Some(item.itemCode)
    itemCodeLabel.text = item.itemCode
    nameField.text = item.name
    brandField.text = item.brand
    categoryCombo.value = item.category
    measurementUnitCombo.value = item.measurementUnit
    locationCombo.value = item.location
    temperatureCombo.value = item.temperature
    quantityField.text = item.quantity.toString
    unitCostField.text = formatForField(item.unitCost)
    dateReceivedPicker.value = item.dateReceived
    expirationDatePicker.value = item.expirationDate.orNull
    saveButton.text = "Update Item"

  private def clearForm(): Unit =
    editingItemCode = None
    table.selectionModel().clearSelection()
    itemCodeLabel.text = "(auto-generated)"
    nameField.text = ""
    brandField.text = ""
    categoryCombo.value = null
    measurementUnitCombo.value = null
    locationCombo.value = null
    temperatureCombo.value = null
    quantityField.text = ""
    unitCostField.text = ""
    dateReceivedPicker.value = LocalDate.now()
    expirationDatePicker.value = null
    saveButton.text = "Add Item"
    nameField.requestFocus()


  private def buildItem(): Either[List[String], Item] =
    val nameRes = validateNonEmpty(nameField.text().trim, "Name is required.")
    val brandRes = validateNonEmpty(brandField.text().trim, "Brand is required.")
    val categoryRes = Option(categoryCombo.value()).toRight("Category is required.")
    val measurementUnitRes = Option(measurementUnitCombo.value()).toRight("Measurement unit is required.")
    val locationRes = Option(locationCombo.value()).toRight("Location is required.")
    val temperatureRes = Option(temperatureCombo.value()).toRight("Temperature is required.")
    val quantityRes = parseQuantity(quantityField.text().trim)
    val unitCostRes = parseUnitCost(unitCostField.text().trim)
    val dateReceivedRes = Option(dateReceivedPicker.value()).toRight("Date received is required.")
    val expirationDate = Option(expirationDatePicker.value())

    val expiryErrors = (dateReceivedRes.toOption, expirationDate) match
      case (Some(received), Some(expiry)) if expiry.isBefore(received) =>
        List("Expiration date can't be before the date received.")
      case _ => Nil

    val allResults = List(
      nameRes, brandRes, categoryRes, measurementUnitRes,
      locationRes, temperatureRes, quantityRes, unitCostRes, dateReceivedRes
    )

    val errors = allResults.collect { case Left(err) => err } ++ expiryErrors

    if errors.nonEmpty then
      Left(errors)
    else
      Try(
        new Item(
          editingItemCode.getOrElse(""),
          nameRes.toOption.get,
          brandRes.toOption.get,
          categoryRes.toOption.get,
          measurementUnitRes.toOption.get,
          locationRes.toOption.get,
          temperatureRes.toOption.get,
          quantityRes.toOption.get,
          unitCostRes.toOption.get,
          dateReceivedRes.toOption.get,
          expirationDate
        )
      ) match
        case Success(item) => Right(item)
        case Failure(ex) => Left(List(Option(ex.getMessage).getOrElse("Invalid item data.")))

  private def validateNonEmpty(text: String, errorMsg: String): Either[String, String] =
    if text.isEmpty then Left(errorMsg) else Right(text)

  private def parseQuantity(text: String): Either[String, Int] =
    if text.isEmpty then
      Left("Quantity is required.")
    else
      Try(text.toInt) match
        case Success(q) if q < 0 => Left("Quantity can't be negative.")
        case Success(q) => Right(q)
        case Failure(_) => Left("Quantity must be a whole number.")

  private def parseUnitCost(text: String): Either[String, Long] =
    if text.isEmpty then
      Left("Unit cost is required.")
    else
      Try(BigDecimal(text)) match
        case Success(d) if d < 0 => Left("Unit cost can't be negative.")
        case Success(d) => Right((d * 100).setScale(0, RoundingMode.HALF_UP).toLong)
        case Failure(_) => Left("Unit cost must be a number, e.g. 12.50.")  

  private def runSafely(block: => Unit): Unit =
    Try(block) match
      case Success(_) => ()
      case Failure(ex) =>
        showStatus(s"Something went wrong: ${Option(ex.getMessage).getOrElse(ex.toString)}", error = true)

  private def showStatus(message: String, error: Boolean): Unit =
    statusLabel.text = message
    statusLabel.style = if error then "-fx-text-fill: #b00020;" else "-fx-text-fill: #1a7f37;"

  private def formatCurrency(amount: Double): String =
    f"$$$amount%.2f"

  private def formatForField(amount: Double): String =
    f"$amount%.2f"
