package model

import scalikejdbc.*

//ai-assisted: entry 7, 13
object DistributionOrderRepository extends Repository[DistributionOrder, String]:
  
  private def fromOrderRow(rs: WrappedResultSet): DistributionOrder =
    DistributionOrder(
      orderId = rs.string("order_id"),
      requestId = rs.string("request_id"),
      beneficiaryId = rs.string("beneficiary_id"),
      items = List.empty
    )
    
  private def fromItemRow(rs: WrappedResultSet): AllocatedItem =
    AllocatedItem(
      itemCode = rs.string("item_code"),
      quantity = rs.int("quantity")
    )
    
  private def attachItems(orders: List[DistributionOrder])(using session: DBSession): List[DistributionOrder] =
    if orders.isEmpty then orders
    else
      val allItems = sql"SELECT order_id, item_code, quantity FROM distribution_order_item"
        .map(rs => (rs.string("order_id"), fromItemRow(rs))).list.apply()

      val itemsByOrderId = allItems.groupBy(_._1).view.mapValues(_.map(_._2)).toMap

      orders.map(order =>
        order.copy(items = itemsByOrderId.getOrElse(order.orderId, List.empty))
      )

  override def findAll(): List[DistributionOrder] =
    DB.readOnly { session =>
      given DBSession = session
      val orders = sql"SELECT * FROM distribution_order"
        .map(fromOrderRow).list.apply()

      attachItems(orders)
    }

  override def findById(id: String): Option[DistributionOrder] =
    DB.readOnly { session =>
      given DBSession = session
      val orderOpt = sql"SELECT * FROM distribution_order WHERE order_id = $id"
        .map(fromOrderRow).single.apply()

      orderOpt.map { order =>
        val items = sql"SELECT item_code, quantity FROM distribution_order_item WHERE order_id = $id"
          .map(fromItemRow)
          .list
          .apply()
        order.copy(items = items)
      }
    }

  override def save(entity: DistributionOrder): DistributionOrder =
    DB.localTx { session =>
      given DBSession = session
      val exists = entity.orderId != null &&
        entity.orderId.nonEmpty &&
        sql"SELECT 1 FROM distribution_order WHERE order_id = ${entity.orderId}".map(_.int(1)).single.apply().isDefined
      
      val idToUse =
        if exists || (entity.orderId != null && entity.orderId.nonEmpty) then entity.orderId
        else IdGenerator.next("ORD", "distribution_order_id_seq")

      if exists then
        sql"""
        UPDATE distribution_order SET
          request_id = ${entity.requestId},
          beneficiary_id = ${entity.beneficiaryId}
        WHERE order_id = $idToUse
      """.update.apply()

        sql"DELETE FROM distribution_order_item WHERE order_id = $idToUse".update.apply()
      else

        sql"""
        INSERT INTO distribution_order (order_id, request_id, beneficiary_id)
        VALUES ($idToUse, ${entity.requestId}, ${entity.beneficiaryId})
      """.update.apply()

      entity.items.foreach { item =>
        sql"""
        INSERT INTO distribution_order_item (order_id, item_code, quantity)
        VALUES ($idToUse, ${item.itemCode}, ${item.quantity})
      """.update.apply()
      }

      if idToUse == entity.orderId then entity
      else entity.copy(orderId = idToUse)
    }

  override def delete(id: String): Boolean =
    DB.localTx { session =>
      given DBSession = session
      sql"DELETE FROM distribution_order_item WHERE order_id = $id".update.apply()

      val rowsAffected = sql"DELETE FROM distribution_order WHERE order_id = $id".update.apply()
      rowsAffected > 0
    }

  def existsForRequestId(requestId: String): Boolean =
    DB.readOnly { session =>
      given DBSession = session
      sql"SELECT 1 FROM distribution_order WHERE request_id = $requestId".map(_.int(1)).single.apply().isDefined
    }

  override def search(query: String): Seq[DistributionOrder] =
    DB.readOnly { session =>
      given DBSession = session
      val orders =
        if query.trim.isEmpty then
          sql"SELECT * FROM distribution_order ORDER BY order_id DESC"
            .map(fromOrderRow).list.apply()
        else
          val wild = s"%${query.toLowerCase}%"
          sql"""
                SELECT * FROM distribution_order
                WHERE LOWER(beneficiary_id) LIKE ${wild}
                   OR LOWER(request_id) LIKE ${wild}
                ORDER BY order_id DESC
              """.map(fromOrderRow).list.apply()

      attachItems(orders)
    }