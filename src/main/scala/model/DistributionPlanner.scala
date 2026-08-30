package model

import java.time.LocalDate

//ai-assisted: entry 12
class DistributionPlanner(
                           itemRepository: Repository[Item, String],
                           requestRepository: Repository[Request, String],
                           beneficiaryRepository: Repository[Beneficiary, String],
                           distributionOrderRepository: Repository[DistributionOrder, String]
                         ):

  def generateDailyPlan(planDate: LocalDate = LocalDate.now()): List[DistributionOrder] =
    val dailyRequests = requestRepository.findMatching(_.date == planDate)

    val headcounts: Map[String, Int] = dailyRequests.map { req =>
      req.beneficiaryId -> beneficiaryRepository.findById(req.beneficiaryId).map(_.headCount).getOrElse(1)
    }.toMap

    val validItems = itemRepository.findMatching(item => !item.isExpired(planDate))
      .sortBy(_.expirationDate.getOrElse(LocalDate.MAX))

    def appendAllocation(
                          allocations: Map[String, List[AllocatedItem]],
                          reqId: String,
                          allocatedItem: AllocatedItem
                        ): Map[String, List[AllocatedItem]] =
      val existing = allocations.getOrElse(reqId, List.empty)
      allocations.updated(reqId, existing :+ allocatedItem)

    val finalAllocations = validItems.foldLeft(Map.empty[String, List[AllocatedItem]]) { (accAllocations, item) =>

      val interestedRequests = dailyRequests
        .filter(_.requestedItemCodes.contains(item.itemCode))

      val requestsByUrgency = interestedRequests
        .groupBy(_.urgency.rank)
        .toList
        .sortBy((rank, _) => -rank)

      val (updatedAllocationsForItem, _) = requestsByUrgency.foldLeft((accAllocations, item.quantity)) {
        case ((currentAllocations, remainingQty), (_, reqs)) =>
          if remainingQty <= 0 then
            (currentAllocations, 0)
          else
            val reqsWithHc = reqs.map(req => (req, headcounts(req.beneficiaryId)))
            val totalHc = reqsWithHc.map(_._2).sum

            if totalHc <= 0 then
              (currentAllocations, remainingQty)
            else if remainingQty >= totalHc then
              val newAllocations = reqsWithHc.foldLeft(currentAllocations) { case (allocations, (req, hc)) =>
                appendAllocation(allocations, req.requestId, AllocatedItem(item.itemCode, hc))
              }
              (newAllocations, remainingQty - totalHc)
            else
              val sortedReqsWithHc = reqsWithHc.sortBy { case (_, hc) => -hc }

              val (newAllocations, finalUnallocatedQty, _) = sortedReqsWithHc.foldLeft((currentAllocations, remainingQty, totalHc)) {
                case ((allocations, unallocatedQty, unallocatedHc), (req, hc)) =>
                  if unallocatedQty > 0 && unallocatedHc > 0 then
                    val exactShare = (unallocatedQty.toDouble * hc) / unallocatedHc

                    val shareQty = math.round(exactShare).toInt
                      .min(unallocatedQty)
                      .max(if unallocatedQty > 0 then 1 else 0)

                    val actualAllocation = shareQty.min(hc)

                    val updatedAllocations = if actualAllocation > 0 then
                      appendAllocation(allocations, req.requestId, AllocatedItem(item.itemCode, actualAllocation))
                    else
                      allocations

                    (updatedAllocations, unallocatedQty - actualAllocation, unallocatedHc - hc)
                  else
                    (allocations, unallocatedQty, unallocatedHc - hc)
              }
              (newAllocations, finalUnallocatedQty)
      }
      updatedAllocationsForItem
    }

    val generatedOrders = finalAllocations.map { case (reqId, allocatedItems) =>
      val req = dailyRequests.find(_.requestId == reqId).get
      DistributionOrder(
        orderId = "",
        requestId = req.requestId,
        beneficiaryId = req.beneficiaryId,
        items = allocatedItems
      )
    }.toList

    generatedOrders.map(distributionOrderRepository.save)