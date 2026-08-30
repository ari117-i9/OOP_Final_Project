package model

sealed abstract class Beneficiary(val beneficiaryId:String, val name:String, val address:String, val phoneNo:String):
  def headCount:Int
  def description:String = s"Beneficiary $name ($beneficiaryId) - $headCount person(s) at $address"

class Individual(_beneficiaryId:String,_name:String, _address:String, _phoneNo:String) extends Beneficiary(_beneficiaryId,_name,_address,_phoneNo):
  override def headCount: Int = 1

class Family(_beneficiaryId:String,_name:String, _address:String, _phoneNo:String, val noAdults:Int, val noChildren:Int) extends Beneficiary(_beneficiaryId,_name, _address, _phoneNo):
  require(noAdults >= 1, "A family must have at least one adult")
  override def headCount: Int = noAdults + noChildren