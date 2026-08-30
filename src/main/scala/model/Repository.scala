package model

trait Repository[T, A]:
  def findAll(): List[T]
  def findById(id: A): Option[T]
  def save(entity: T): T
  def delete(id: A): Boolean
  def search(query: A): Seq[T]
  def findMatching(predicate: T => Boolean): List[T] = findAll().filter(predicate)