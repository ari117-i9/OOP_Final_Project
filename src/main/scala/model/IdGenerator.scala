package model

import scalikejdbc.*
object IdGenerator:

// ai-assisted: entry 2
// Used AI because didn't know how to create a solution to generate unique PK sequence when
// Derby has no CREATE TABLE IF NOT EXISTS and, more subtly, that it disallows NEXT VALUE FOR inside a column DEFAULT clause at all unlike Postgres and Oracle
  def next(prefix: String, sequenceName: String)(using session: DBSession): String =
    val sequenceRef = SQLSyntax.createUnsafely(sequenceName)
    val nextValue = sql"VALUES (NEXT VALUE FOR $sequenceRef)"
      .map(_.long(1))
      .single
      .apply()
      .getOrElse(throw new IllegalStateException(s"Sequence $sequenceName returned no value"))
    f"$prefix-$nextValue%06d"