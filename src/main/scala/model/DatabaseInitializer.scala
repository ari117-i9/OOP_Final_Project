package model

import scalikejdbc.*
import java.sql.SQLException

// ai-assisted: entry 1-3
// Used AI because not familiar with ScalikeJDBC API surface, and Derby-specific SQL quirks
// and couldn't personally troubleshoot the implicit-lambda vs. colon-syntax conflict.
object DatabaseInitializer:

  private val jdbcDriver = "org.apache.derby.jdbc.EmbeddedDriver"
  private val jdbcUrl = "jdbc:derby:pantrydb;create=true"

  private val ObjectAlreadyExistsPrefix = "X0Y"

  def initialize(): Unit =
    Class.forName(jdbcDriver)
    ConnectionPool.singleton(jdbcUrl, "", "")
    createSequencesIfNotExist()
    createTablesIfNotExist()

  private def createSequencesIfNotExist(): Unit =
    createSequence(ItemIdSequence)
    createSequence(BeneficiaryIdSequence)
    createSequence(RequestIdSequence)
    createSequence(DistributionOrderIdSequence)

  private def createSequence(ddl: String): Unit =
    try
      DB.autoCommit { session =>
        given DBSession = session
        SQL(ddl).execute.apply()
      }
    catch
      case e: SQLException
        if e.getSQLState != null && e.getSQLState.startsWith(ObjectAlreadyExistsPrefix) => ()

  private def createTablesIfNotExist(): Unit =
    createTable("ITEM", Item)
    createTable("BENEFICIARY", Beneficiary)
    createTable("REQUEST", Request)
    createTable("DISTRIBUTION_ORDER", DistributionOrder)
    createTable("DISTRIBUTION_ORDER_ITEM", DistributionOrderItem)

  private def createTable(tableName: String, ddl: String): Unit =
    DB.autoCommit { session =>
      given DBSession = session
      if !tableExists(tableName) then SQL(ddl).execute.apply()
    }

  private def tableExists(tableName: String)(using session: DBSession): Boolean =
    try
      val table = SQLSyntax.createUnsafely(tableName)
      sql"SELECT * FROM ${table} WHERE 1=0".execute.apply()
      true
    catch
      case _: SQLException => false
      case _: Exception => false

  private val ItemIdSequence =
    "CREATE SEQUENCE item_id_seq AS BIGINT START WITH 1 INCREMENT BY 1 NO CYCLE"

  private val BeneficiaryIdSequence =
    "CREATE SEQUENCE beneficiary_id_seq AS BIGINT START WITH 1 INCREMENT BY 1 NO CYCLE"

  private val RequestIdSequence =
    "CREATE SEQUENCE request_id_seq AS BIGINT START WITH 1 INCREMENT BY 1 NO CYCLE"

  private val DistributionOrderIdSequence =
    "CREATE SEQUENCE distribution_order_id_seq AS BIGINT START WITH 1 INCREMENT BY 1 NO CYCLE"

  private val Item =
    """
    CREATE TABLE item (
      item_code         VARCHAR(20)   PRIMARY KEY,
      name              VARCHAR(100)  NOT NULL,
      brand             VARCHAR(100)  NOT NULL,
      category          VARCHAR(20)   NOT NULL,
      measurement_unit  VARCHAR(20)   NOT NULL,
      location          VARCHAR(20)   NOT NULL,
      temperature       VARCHAR(20)   NOT NULL,
      quantity          INT           NOT NULL,
      unit_cost_cents   BIGINT        NOT NULL,
      date_received     DATE          NOT NULL,
      expiration_date   DATE
    )
    """

  private val Beneficiary =
    """
    CREATE TABLE beneficiary (
      beneficiary_id    VARCHAR(20)   PRIMARY KEY,
      beneficiary_type  VARCHAR(10)   NOT NULL,
      name              VARCHAR(100)  NOT NULL,
      address           VARCHAR(200)  NOT NULL,
      phone_no          VARCHAR(20)   NOT NULL,
      no_adults         INT,
      no_children       INT
    )
    """

  private val Request =
    """
    CREATE TABLE request (
      request_id            VARCHAR(20)   PRIMARY KEY,
      beneficiary_id        VARCHAR(20)   NOT NULL,
      requested_item_codes  VARCHAR(500)  NOT NULL,
      urgency               VARCHAR(10)   NOT NULL,
      request_date          DATE          NOT NULL,
      FOREIGN KEY (beneficiary_id) REFERENCES beneficiary(beneficiary_id)
    )
    """

  private val DistributionOrder =
    """
    CREATE TABLE distribution_order (
      order_id        VARCHAR(20)  PRIMARY KEY,
      request_id      VARCHAR(20)  NOT NULL,
      beneficiary_id  VARCHAR(20)  NOT NULL,
      FOREIGN KEY (request_id) REFERENCES request(request_id),
      FOREIGN KEY (beneficiary_id) REFERENCES beneficiary(beneficiary_id)
    )
    """

  private val DistributionOrderItem =
    """
    CREATE TABLE distribution_order_item (
      order_id   VARCHAR(20)  NOT NULL,
      item_code  VARCHAR(20)  NOT NULL,
      quantity   INT          NOT NULL,
      PRIMARY KEY (order_id, item_code),
      FOREIGN KEY (order_id) REFERENCES distribution_order(order_id),
      FOREIGN KEY (item_code) REFERENCES item(item_code)
    )
    """