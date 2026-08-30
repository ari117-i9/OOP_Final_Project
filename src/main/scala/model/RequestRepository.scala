package model

import scalikejdbc.*
import java.time.LocalDate

object RequestRepository extends Repository[Request, String]:

  private def fromRow(rs: WrappedResultSet): Request =
    val rawItemCodes = rs.string("requested_item_codes")
    val itemCodesList = if rawItemCodes != null && rawItemCodes.nonEmpty then
      rawItemCodes.split(",").map(_.trim).filter(_.nonEmpty).toList
    else
      List.empty[String]

    Request(
      requestId = rs.string("request_id"),
      beneficiaryId = rs.string("beneficiary_id"),
      requestedItemCodes = itemCodesList,
      urgency = Urgency.valueOf(rs.string("urgency")),
      date = rs.localDate("request_date")
    )

  private def findByIdInSession(id: String)(using session: DBSession): Option[Request] =
    sql"SELECT * FROM request WHERE request_id = $id".map(fromRow).single.apply()

  override def findAll(): List[Request] =
    DB.readOnly { session =>
      given DBSession = session
      sql"SELECT * FROM request".map(fromRow).list.apply()
  }

  override def findById(id: String): Option[Request] =
    DB.readOnly { session =>
      given DBSession = session
      findByIdInSession(id)
    }

  override def save(entity: Request): Request =
    DB.localTx { session =>
      given DBSession = session
      val exists = entity.requestId != null &&
        entity.requestId.nonEmpty && findByIdInSession(entity.requestId).isDefined

      val itemCodesCsv = entity.requestedItemCodes.mkString(",")

      if exists then
        sql"""
          UPDATE request SET
            beneficiary_id = ${entity.beneficiaryId},
            requested_item_codes = $itemCodesCsv,
            urgency = ${entity.urgency.toString},
            request_date = ${entity.date}
          WHERE request_id = ${entity.requestId}
        """.update.apply()

        entity
      else
        val idToUse =
          if entity.requestId != null && entity.requestId.nonEmpty then entity.requestId
          else IdGenerator.next("REQ", "request_id_seq")

        sql"""
          INSERT INTO request (
            request_id, beneficiary_id, requested_item_codes, urgency, request_date
          ) VALUES (
            $idToUse, ${entity.beneficiaryId}, $itemCodesCsv, ${entity.urgency.toString}, ${entity.date}
          )
        """.update.apply()

        if idToUse == entity.requestId then entity
        else entity.copy(requestId = idToUse)
  }

  override def delete(id: String): Boolean =
    DB.localTx { session =>
      given DBSession = session
      val orderIds = sql"SELECT order_id FROM distribution_order WHERE request_id = $id"
        .map(_.string("order_id")).list.apply()

      if orderIds.nonEmpty then
        sql"DELETE FROM distribution_order_item WHERE order_id IN ($orderIds)".update.apply()
        sql"DELETE FROM distribution_order WHERE order_id IN ($orderIds)".update.apply()

      val rowsAffected = sql"DELETE FROM request WHERE request_id = $id".update.apply()
      rowsAffected > 0
    }

  def search(query: String): Seq[Request] =
    DB.readOnly { session =>
      given DBSession = session
      if (query.trim.isEmpty)
        sql"SELECT * FROM request ORDER BY request_id DESC"
          .map(fromRow).list.apply()
      else
        val wild = s"%${query.toLowerCase}%"
        sql"""
              SELECT * FROM request
              WHERE LOWER(beneficiary_id) LIKE ${wild}
                 OR LOWER(urgency) LIKE ${wild}
              ORDER BY request_id DESC
            """.map(fromRow).list.apply()
    }

  def findOpenOn(date: LocalDate): List[Request] = findMatching(_.date == date)