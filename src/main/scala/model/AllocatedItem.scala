package model

case class AllocatedItem (itemCode: String, quantity: Int):
  require(quantity > 0, "Allocated quantity must be positive")