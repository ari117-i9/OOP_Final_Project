package model

import com.github.tototoshi.csv.CSVReader
import java.io.InputStreamReader
import java.time.LocalDate
import scala.util.{Try, Using}


object SampleLoader:

  def loadAll(): Unit =
    if BeneficiaryRepository.findAll().isEmpty then
      val loadErrors = List(
        loadBeneficiaries().map(_.foreach(BeneficiaryRepository.save)),
        loadItems().map(_.foreach(ItemRepository.save)),
        loadRequests().map(_.foreach(RequestRepository.save))
      ).collect { case Left(error) => error }

      loadErrors.foreach(err => println(s"CSV load failed: $err"))

  private def readCsv[T](fileName: String)(mapper: Map[String, String] => T): Either[String, List[T]] =
    val inputStream = Option(getClass.getClassLoader.getResourceAsStream(fileName))

    inputStream match
      case None => Left(s"File not found: $fileName")
      case Some(is) =>
        Using(CSVReader.open(new InputStreamReader(is))) { reader =>
          val rows = reader.allWithHeaders()
          rows.map(rowMap => Try(mapper(rowMap)).toEither)
        }.toEither.left.map(_.getMessage).flatMap { results =>
          val (errors, data) = results.partitionMap(identity)
          if errors.nonEmpty then Left(s"Errors parsing rows: ${errors.mkString(", ")}")
          else Right(data)
        }

  private def blankToNone(v: String): Option[String] =
    Option(v).map(_.trim).filter(_.nonEmpty)

  private def loadBeneficiaries(): Either[String, List[Beneficiary]] =
    readCsv("data/beneficiaries.csv") { row =>
      (blankToNone(row("no_adults")), blankToNone(row("no_children"))) match
        case (Some(adults), Some(children)) =>
          Family("", row("name"), row("address"), row("phone_no"), adults.toInt, children.toInt)
        case _ =>
          Individual("", row("name"), row("address"), row("phone_no"))
    }

  private def loadItems(): Either[String, List[Item]] =
    readCsv("data/inventory.csv") { row =>
      new Item(
        itemCode = "",
        name = row("name"),
        brand = row("brand"),
        category = Category.valueOf(row("category")),
        measurementUnit = MeasurementUnit.valueOf(row("measurement_unit")),
        location = Location.valueOf(row("location")),
        temperature = Temperature.valueOf(row("temperature")),
        quantity = row("quantity").trim.toInt,
        unitCostCents = row("unit_cost_cents").trim.toLong,
        dateReceived = LocalDate.parse(row("date_received")),
        expirationDate = blankToNone(row("expiration_date")).map(LocalDate.parse)
      )
    }

  private def loadRequests(): Either[String, List[Request]] =
    readCsv("data/requests.csv") { row =>
      Request(
        requestId = "",
        beneficiaryId = row("beneficiary_id"),
        requestedItemCodes = row("requested_item_codes").split(";").map(_.trim).filter(_.nonEmpty).toList,
        urgency = Urgency.valueOf(row("urgency")),
        date = LocalDate.parse(row("request_date"))
      )
    }