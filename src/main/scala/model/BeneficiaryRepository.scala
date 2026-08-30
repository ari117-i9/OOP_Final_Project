package model

import scalikejdbc.*

// ai-assisted: entry 6, 10, 16
// Used AI because not familiar with ScalikeJDBC API surface
object BeneficiaryRepository extends Repository[Beneficiary, String]:

  private def fromRow(rs: WrappedResultSet): Beneficiary =
    val id = rs.string("beneficiary_id")
    val beneficiaryType = rs.string("beneficiary_type")
    val name = rs.string("name")
    val address = rs.string("address")
    val phoneNo = rs.string("phone_no")

    beneficiaryType match
      case "FAMILY" =>
        new Family(
          _beneficiaryId = id,
          _name = name,
          _address = address,
          _phoneNo = phoneNo,
          noAdults = rs.int("no_adults"),
          noChildren = rs.int("no_children")
        )
      case _ =>
        new Individual(
          _beneficiaryId = id,
          _name = name,
          _address = address,
          _phoneNo = phoneNo
        )

  private def findByIdInSession(id: String)(using session: DBSession): Option[Beneficiary] =
    sql"SELECT * FROM beneficiary WHERE beneficiary_id = $id".map(fromRow).single.apply()

  override def findAll(): List[Beneficiary] =
    DB.readOnly { session =>
      given DBSession = session
      sql"SELECT * FROM beneficiary"
        .map(fromRow).list.apply()
  }

  override def findById(id: String): Option[Beneficiary] =
    DB.readOnly { session =>
      given DBSession = session
      findByIdInSession(id)}

  override def save(entity: Beneficiary): Beneficiary =
    DB.localTx { session =>
      given DBSession = session
      val exists = entity.beneficiaryId != null &&
        entity.beneficiaryId.nonEmpty &&
        findByIdInSession(entity.beneficiaryId).isDefined

      val (beneficiaryType, noAdults, noChildren) = entity match
        case f: Family     => ("FAMILY", f.noAdults, f.noChildren)
        case _: Individual => ("INDIVIDUAL", null, null)

      if exists then
        sql"""
          UPDATE beneficiary SET
            beneficiary_type = $beneficiaryType,
            name = ${entity.name},
            address = ${entity.address},
            phone_no = ${entity.phoneNo},
            no_adults = $noAdults,
            no_children = $noChildren
          WHERE beneficiary_id = ${entity.beneficiaryId}
        """.update.apply()
        entity

      else
        val idToUse =
          if entity.beneficiaryId != null && entity.beneficiaryId.nonEmpty then entity.beneficiaryId
          else IdGenerator.next("BEN", "beneficiary_id_seq")

        sql"""
          INSERT INTO beneficiary (
            beneficiary_id, beneficiary_type, name, address, phone_no, no_adults, no_children
          ) VALUES (
            $idToUse, $beneficiaryType, ${entity.name}, ${entity.address}, ${entity.phoneNo}, $noAdults, $noChildren
          )
        """.update.apply()

        if idToUse == entity.beneficiaryId then entity
        else entity match
          case f: Family =>
            Family(idToUse, entity.name, entity.address, entity.phoneNo, f.noAdults, f.noChildren)
          case _: Individual =>
            Individual(idToUse, entity.name, entity.address, entity.phoneNo)
  }

  override def delete(id: String): Boolean =
    DB.localTx { session =>
      given DBSession = session
      val requestIds = sql"SELECT request_id FROM request WHERE beneficiary_id = $id"
        .map(_.string("request_id")).list.apply()

      val orderIdsForBeneficiary = sql"SELECT order_id FROM distribution_order WHERE beneficiary_id = $id"
        .map(_.string("order_id")).list.apply()

      val orderIdsForRequests =
        if requestIds.isEmpty then List.empty[String]
        else sql"SELECT order_id FROM distribution_order WHERE request_id IN ($requestIds)"
          .map(_.string("order_id")).list.apply()

      val allOrderIds = (orderIdsForBeneficiary ++ orderIdsForRequests).distinct

      if allOrderIds.nonEmpty then
        sql"DELETE FROM distribution_order_item WHERE order_id IN ($allOrderIds)".update.apply()
        sql"DELETE FROM distribution_order WHERE order_id IN ($allOrderIds)".update.apply()

      if requestIds.nonEmpty then
        sql"DELETE FROM request WHERE request_id IN ($requestIds)".update.apply()

      val rowsAffected = sql"DELETE FROM beneficiary WHERE beneficiary_id = $id".update.apply()
      rowsAffected > 0
    }

  override def search(query: String): Seq[Beneficiary] =
    DB.readOnly { session =>
      given DBSession = session
      if (query.trim.isEmpty)
        sql"SELECT * FROM beneficiary ORDER BY beneficiary_id DESC"
          .map(fromRow).list.apply()
      else
        val wild = s"%${query.toLowerCase}%"
        sql"""
              SELECT * FROM beneficiary
              WHERE LOWER(beneficiary_type) LIKE ${wild}
                 OR LOWER(name) LIKE ${wild}
                 OR LOWER(address) LIKE ${wild}
                 OR LOWER(phone_no) LIKE ${wild}
              ORDER BY beneficiary_id DESC
            """.map(fromRow).list.apply()
    }