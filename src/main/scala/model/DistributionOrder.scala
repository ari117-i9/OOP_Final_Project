package model

case class DistributionOrder(orderId:String, requestId: String, beneficiaryId: String, items: List[AllocatedItem]):
  def totalUnitsAllocated: Int = items.map(_.quantity).sum