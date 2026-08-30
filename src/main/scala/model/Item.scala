package model

import java.time.LocalDate

//Encapsulation: money kept as integer cents (unitCostCents) internally so summing many donations never
//drifts from floating-point rounding and callers only ever see the derived Double below. Restrict privacy to model package so
//ItemRepository can still persist it but invisible to controllers and viewers.
class Item(
            val itemCode: String,
            val name: String,
            val brand: String,
            val category: Category,
            val measurementUnit: MeasurementUnit,
            val location: Location,
            val temperature: Temperature,
            val quantity: Int,
            private[model] val unitCostCents: Long,
            val dateReceived: LocalDate,
            val expirationDate: Option[LocalDate]
          ):
  require(quantity >= 0, "quantity cannot be negative")
  require(unitCostCents >= 0, "unit cost cannot be negative")

  def unitCost: Double = unitCostCents / 100.0
  def totalValue: Double = unitCost * quantity

  def isExpired(today: LocalDate = LocalDate.now()): Boolean =
    expirationDate.exists(_.isBefore(today))

  def isExpiringWithin(days: Int, today: LocalDate = LocalDate.now()): Boolean =
    expirationDate.exists(exp => !exp.isBefore(today) && !exp.isAfter(today.plusDays(days)))

  def receiveStock(amount: Int): Item =
    require(amount > 0, "received amount must be positive")
    new Item(itemCode, name, brand, category, measurementUnit, location, temperature,
      quantity + amount, unitCostCents, dateReceived, expirationDate)

  def issueStock(amount: Int): Item =
    require(amount > 0 && amount <= quantity, "issued amount must be positive and not exceed stock")
    new Item(itemCode, name, brand, category, measurementUnit, location, temperature,
      quantity - amount, unitCostCents, dateReceived, expirationDate)