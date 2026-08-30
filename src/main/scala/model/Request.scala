package model

import java.time.LocalDate

case class Request(requestId: String,beneficiaryId: String, requestedItemCodes: List[String], urgency: Urgency, date: LocalDate):
  require(requestedItemCodes.nonEmpty, "A request must include at least one item")
  def isUrgent: Boolean = urgency == Urgency.High