package controller

import scala.util.{Try, Success, Failure}
import javafx.fxml.FXML
import javafx.scene.control.{TableView, TableColumn, TextField, Button, Label, RadioButton, ToggleGroup}
import scalafx.Includes.*
import scalafx.collections.ObservableBuffer
import scalafx.beans.property.StringProperty
import scalafx.scene.control.Alert
import scalafx.scene.control.Alert.AlertType
import scalafx.scene.control.ButtonType
import scala.annotation.nowarn

import model.*

//ai-assisted: entry 10
@nowarn("msg=unset private variable")
class BeneficiariesController:
  
  @FXML private var table: TableView[Beneficiary] = _
  @FXML private var colBeneficiaryId: TableColumn[Beneficiary, String] = _
  @FXML private var colType: TableColumn[Beneficiary, String] = _
  @FXML private var colName: TableColumn[Beneficiary, String] = _
  @FXML private var colAddress: TableColumn[Beneficiary, String] = _
  @FXML private var colPhoneNo: TableColumn[Beneficiary, String] = _
  @FXML private var colHeadCount: TableColumn[Beneficiary, String] = _

  @FXML private var searchField: TextField = _
  @FXML private var searchButton: Button = _
  @FXML private var viewAllButton: Button = _

  @FXML private var beneficiaryIdLabel: Label = _
  @FXML private var nameField: TextField = _
  @FXML private var addressField: TextField = _
  @FXML private var phoneField: TextField = _

  @FXML private var beneficiaryTypeGroup: ToggleGroup = _
  @FXML private var individualRadio: RadioButton = _
  @FXML private var familyRadio: RadioButton = _

  @FXML private var noAdultsField: TextField = _
  @FXML private var noChildrenField: TextField = _

  @FXML private var saveButton: Button = _
  @FXML private var clearButton: Button = _
  @FXML private var deleteButton: Button = _

  @FXML private var statusLabel: Label = _

  private val MaxHouseholdMembers = 30

  private var editingBeneficiaryId: Option[String] = None

  @FXML
  def initialize(): Unit =
    wireTableColumns()
    wireButtonActions()
    wireSelectionListener()
    wireTypeToggleListener()
    loadAll()
    clearForm()

  private def wireTableColumns(): Unit =
    colBeneficiaryId.cellValueFactory = data => StringProperty(data.value.beneficiaryId)
    colType.cellValueFactory = data => StringProperty(data.value.getClass.getSimpleName)
    colName.cellValueFactory = data => StringProperty(data.value.name)
    colAddress.cellValueFactory = data => StringProperty(data.value.address)
    colPhoneNo.cellValueFactory = data => StringProperty(data.value.phoneNo)
    colHeadCount.cellValueFactory = data => StringProperty(data.value.headCount.toString)

  private def wireButtonActions(): Unit =
    searchButton.onAction = _ => onSearch()
    viewAllButton.onAction = _ => onViewAll()
    saveButton.onAction = _ => onSave()
    clearButton.onAction = _ => clearForm()
    deleteButton.onAction = _ => onDelete()

  private def wireSelectionListener(): Unit =
    table.selectionModel().selectedItemProperty().onChange { (_, _, selected) =>
      Option(selected).foreach(populateForm)
    }

  private def wireTypeToggleListener(): Unit =
    beneficiaryTypeGroup.selectedToggleProperty().onChange { (_, _, newToggle) =>
      val isFamily = newToggle == familyRadio
      noAdultsField.disable = !isFamily
      noChildrenField.disable = !isFamily
      if !isFamily then
        noAdultsField.text = ""
        noChildrenField.text = ""
    }

  private def loadAll(): Unit =
    refreshTable(BeneficiaryRepository.findAll())

  private def refreshTable(beneficiaries: Seq[Beneficiary]): Unit =
    table.items = ObservableBuffer(beneficiaries*)

  private def onSearch(): Unit =
    runSafely {
      refreshTable(BeneficiaryRepository.search(searchField.text().trim))
      showStatus(s"Found ${table.items().size()} beneficiary(ies).", error = false)
    }

  private def onViewAll(): Unit =
    runSafely {
      searchField.text = ""
      loadAll()
      showStatus(s"Showing all ${table.items().size()} beneficiary(ies).", error = false)
    }

  private def onSave(): Unit =
    buildBeneficiary() match
      case Left(errors) =>
        showStatus(errors.mkString(" "), error = true)
      case Right(beneficiary) =>
        runSafely {
          val saved = BeneficiaryRepository.save(beneficiary)
          loadAll()
          clearForm()
          showStatus(s"Saved beneficiary ${saved.beneficiaryId}.", error = false)
        }

  private def onDelete(): Unit =
    Option(table.selectionModel().getSelectedItem) match
      case None =>
        showStatus("Select a beneficiary in the table to delete.", error = true)
      case Some(selected) =>
        val confirm = new Alert(AlertType.Confirmation):
          title = "Confirm delete"
          headerText = s"Delete beneficiary ${selected.beneficiaryId}?"
          contentText = s"This will permanently remove '${selected.name}' from beneficiary list and will also permanently remove any requests and distribution orders associated with '${selected.name}'. This cannot be undone."
        confirm.showAndWait() match
          case Some(ButtonType.OK) =>
            runSafely {
              BeneficiaryRepository.delete(selected.beneficiaryId)
              loadAll()
              clearForm()
              showStatus(s"Deleted beneficiary ${selected.beneficiaryId}.", error = false)
            }
          case _ => ()

  private def populateForm(beneficiary: Beneficiary): Unit =
    editingBeneficiaryId = Some(beneficiary.beneficiaryId)
    beneficiaryIdLabel.text = beneficiary.beneficiaryId
    nameField.text = beneficiary.name
    addressField.text = beneficiary.address
    phoneField.text = beneficiary.phoneNo

    beneficiary match
      case f: Family =>
        beneficiaryTypeGroup.selectToggle(familyRadio)
        noAdultsField.disable = false
        noChildrenField.disable = false
        noAdultsField.text = f.noAdults.toString
        noChildrenField.text = f.noChildren.toString
      case _: Individual =>
        beneficiaryTypeGroup.selectToggle(individualRadio)
        noAdultsField.disable = true
        noChildrenField.disable = true
        noAdultsField.text = ""
        noChildrenField.text = ""

    saveButton.text = "Update Beneficiary"

  private def clearForm(): Unit =
    editingBeneficiaryId = None
    table.selectionModel().clearSelection()
    beneficiaryIdLabel.text = "(auto-generated)"
    nameField.text = ""
    addressField.text = ""
    phoneField.text = ""
    beneficiaryTypeGroup.selectToggle(null)
    noAdultsField.disable = true
    noChildrenField.disable = true
    noAdultsField.text = ""
    noChildrenField.text = ""
    saveButton.text = "Add Beneficiary"
    nameField.requestFocus()

  private def buildBeneficiary(): Either[List[String], Beneficiary] =
    val name = nameField.text().trim
    val nameErrors = if name.isEmpty then List("Name is required.") else Nil

    val address = addressField.text().trim
    val addressErrors = if address.isEmpty then List("Address is required.") else Nil

    val phoneNo = phoneField.text().trim
    val phoneErrors =
      if phoneNo.isEmpty then List("Phone No is required.")
      else if !phoneNo.matches("[0-9+()\\-\\s]{7,20}") then
        List("Phone No must be 7-20 digits (may include +, -, spaces, parentheses).")
      else Nil

    val selectedToggle = Option(beneficiaryTypeGroup.selectedToggle())
    val isFamily = selectedToggle.contains(familyRadio: javafx.scene.control.Toggle)
    val toggleErrors = if selectedToggle.isEmpty then List("Choose a beneficiary type: Individual or Family.") else Nil

    def parseHouseholdField(field: TextField, label: String, minValue: Int): (Option[Int], List[String]) =
      val raw = field.text().trim
      if raw.isEmpty then
        (None, List(s"$label is required for a Family beneficiary."))
      else
        Try(raw.toInt) match
          case Success(v) if v < minValue =>
            (None, List(s"$label can't be less than $minValue."))
          case Success(v) if v > MaxHouseholdMembers =>
            (None, List(s"$label can't exceed $MaxHouseholdMembers."))
          case Success(v) => (Some(v), Nil)
          case Failure(_) =>
            (None, List(s"$label must be a whole number."))

    val (familyCounts, familyErrors) =
      if isFamily then
        val (noAdultsOpt, adultErrors) = parseHouseholdField(noAdultsField, "No. of adults", minValue = 1)
        val (noChildrenOpt, childErrors) = parseHouseholdField(noChildrenField, "No. of children", minValue = 0)
        val counts = for a <- noAdultsOpt; c <- noChildrenOpt yield (a, c)
        (counts, adultErrors ++ childErrors)
      else
        (None, Nil)

    val allErrors = nameErrors ++ addressErrors ++ phoneErrors ++ toggleErrors ++ familyErrors

    if allErrors.nonEmpty then
      Left(allErrors)
    else
      val id = editingBeneficiaryId.getOrElse("")
      Try {
        if isFamily then
          val (noAdults, noChildren) = familyCounts.get
          new Family(id, name, address, phoneNo, noAdults, noChildren)
        else
          new Individual(id, name, address, phoneNo)
      } match
        case Success(beneficiary) => Right(beneficiary)
        case Failure(ex) => Left(List(Option(ex.getMessage).getOrElse("Invalid beneficiary data.")))

  private def runSafely(block: => Unit): Unit =
    Try(block) match
      case Success(_) => ()
      case Failure(ex) =>
        showStatus(s"Something went wrong: ${Option(ex.getMessage).getOrElse(ex.toString)}", error = true)

  private def showStatus(message: String, error: Boolean): Unit =
    statusLabel.text = message
    statusLabel.style = if error then "-fx-text-fill: #b00020;" else "-fx-text-fill: #1a7f37;"
