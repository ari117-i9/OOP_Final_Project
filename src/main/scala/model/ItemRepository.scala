package model

import scalikejdbc.*

// ai-assisted: entry 4, 5, 16
// Used AI because not familiar with ScalikeJDBC API surface
object ItemRepository extends Repository[Item, String]:

  private def fromRow(rs: WrappedResultSet): Item =
    new Item(
      itemCode = rs.string("item_code"),
      name = rs.string("name"),
      brand = rs.string("brand"),
      category = Category.valueOf(rs.string("category")),
      measurementUnit = MeasurementUnit.valueOf(rs.string("measurement_unit")),
      location = Location.valueOf(rs.string("location")),
      temperature = Temperature.valueOf(rs.string("temperature")),
      quantity = rs.int("quantity"),
      unitCostCents = rs.long("unit_cost_cents"),
      dateReceived = rs.localDate("date_received"),
      expirationDate = rs.localDateOpt("expiration_date")
    )

  private def findByIdInSession(id: String)(using session: DBSession): Option[Item] =
    sql"SELECT * FROM item WHERE item_code = $id".map(fromRow).single.apply()

  override def findAll(): List[Item] =
    DB.readOnly { session =>
      given DBSession = session
      sql"SELECT * FROM item".map(fromRow).list.apply()
  }

  override def findById(id: String): Option[Item] =
    DB.readOnly { session =>
      given DBSession = session 
      findByIdInSession(id) 
    }

  override def save(entity: Item): Item =
    DB.localTx { session =>
      given DBSession = session
      val exists = entity.itemCode != null && entity.itemCode.nonEmpty && findByIdInSession(entity.itemCode).isDefined

      if exists then
        sql"""
        UPDATE item SET
          name = ${entity.name},
          brand = ${entity.brand},
          category = ${entity.category.toString},
          measurement_unit = ${entity.measurementUnit.toString},
          location = ${entity.location.toString},
          temperature = ${entity.temperature.toString},
          quantity = ${entity.quantity},
          unit_cost_cents = ${entity.unitCostCents},
          date_received = ${entity.dateReceived},
          expiration_date = ${entity.expirationDate}
        WHERE item_code = ${entity.itemCode}
      """.update.apply()
        entity
      else
        val codeToUse =
          if entity.itemCode != null && entity.itemCode.nonEmpty then entity.itemCode
          else IdGenerator.next("ITM", "item_id_seq")

        sql"""
        INSERT INTO item (
          item_code, name, brand, category, measurement_unit,
          location, temperature, quantity, unit_cost_cents,
          date_received, expiration_date
        ) VALUES (
          $codeToUse,
          ${entity.name},
          ${entity.brand},
          ${entity.category.toString},
          ${entity.measurementUnit.toString},
          ${entity.location.toString},
          ${entity.temperature.toString},
          ${entity.quantity},
          ${entity.unitCostCents},
          ${entity.dateReceived},
          ${entity.expirationDate}
        )
      """.update.apply()

        if codeToUse == entity.itemCode then entity
        else
          Item(
            itemCode = codeToUse,
            name = entity.name,
            brand = entity.brand,
            category = entity.category,
            measurementUnit = entity.measurementUnit,
            location = entity.location,
            temperature = entity.temperature,
            quantity = entity.quantity,
            unitCostCents = entity.unitCostCents,
            dateReceived = entity.dateReceived,
            expirationDate = entity.expirationDate
          )

    }
  override def delete(id: String): Boolean =
    DB.localTx { session =>
      given DBSession = session
      val requestIds =
        sql"SELECT request_id, requested_item_codes FROM request"
          .map(rs => (rs.string("request_id"), rs.string("requested_item_codes")))
          .list.apply()
          .collect {
            case (reqId, csv) if csv != null && csv.split(",").map(_.trim).contains(id) => reqId
          }

      val orderIdsForItem = sql"SELECT DISTINCT order_id FROM distribution_order_item WHERE item_code = $id"
        .map(_.string("order_id")).list.apply()

      val orderIdsForRequests =
        if requestIds.isEmpty then List.empty[String]
        else sql"SELECT order_id FROM distribution_order WHERE request_id IN ($requestIds)"
          .map(_.string("order_id")).list.apply()

      val allOrderIds = (orderIdsForItem ++ orderIdsForRequests).distinct

      if allOrderIds.nonEmpty then
        sql"DELETE FROM distribution_order_item WHERE order_id IN ($allOrderIds)".update.apply()
        sql"DELETE FROM distribution_order WHERE order_id IN ($allOrderIds)".update.apply()

      if requestIds.nonEmpty then
        sql"DELETE FROM request WHERE request_id IN ($requestIds)".update.apply()

      val rowsAffected = sql"DELETE FROM item WHERE item_code = $id".update.apply()
      rowsAffected > 0
    }

  def search(query: String): Seq[Item] =
    DB.readOnly { session =>
      given DBSession = session
      if (query.trim.isEmpty)
        sql"SELECT * FROM item ORDER BY item_code DESC"
          .map(fromRow).list.apply()
      else
        val wild = s"%${query.toLowerCase}%"
        sql"""
            SELECT * FROM item
            WHERE LOWER(name) LIKE ${wild}
               OR LOWER(brand) LIKE ${wild}
               OR LOWER(category) LIKE ${wild}
               OR LOWER(measurement_unit) LIKE ${wild}
               OR LOWER(location) LIKE ${wild}
               OR LOWER(temperature) LIKE ${wild}
            ORDER BY item_code DESC
          """.map(fromRow).list.apply()
    }

  def findExpiringWithin(days: Int): List[Item] = findMatching(_.isExpiringWithin(days))
