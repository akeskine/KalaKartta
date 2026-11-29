package fi.anssi.kalakartta.data

import android.database.Cursor
import androidx.room.RoomDatabase
import androidx.room.util.TableInfo
import androidx.sqlite.db.SupportSQLiteDatabase
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import java.io.File
import java.lang.reflect.Proxy
import java.sql.Connection
import java.sql.DriverManager
import java.sql.SQLException

/** Runs the production migrations and Room's table reader against real SQLite on the host. */
@RunWith(Parameterized::class)
class HistoricalDatabaseMigrationTest(private val fromVersion: Int) {
    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "Room {0} -> 26")
        fun versions(): List<Array<Int>> = (2..26).map { arrayOf(it) }

        private val fixtures by lazy {
            JSONObject(File("src/androidTest/assets/room-history.json").readText())
        }
    }

    @Test
    fun upgradePreservesAllRemainingColumnsAndMatchesCurrentSchema() {
        checkUpgrade(withData = true)
    }

    @Test
    fun emptyDatabaseCanBeUpgraded() {
        checkUpgrade(withData = false)
    }

    private fun reproduceAndRollbackFailedUpgrade(connection: Connection, db: SupportSQLiteDatabase) {
        connection.autoCommit = false
        try {
            val broken = File("src/androidTest/assets/room-broken-19-20.sql")
            broken.readLines().filter { it.isNotBlank() && !it.startsWith("--") }
                .forEach { db.execSQL(it) }
            fail("The original 0.20 migration must fail against schema 19")
        } catch (expected: IllegalStateException) {
            assertTrue(expected.message.orEmpty().contains("no such column: seaLevel"))
        } finally {
            connection.rollback()
            connection.autoCommit = true
        }
        db.query("PRAGMA user_version").use {
            assertTrue(it.moveToFirst())
            assertEquals(19, it.getInt(0))
        }
        assertFalse(tableNames(db).contains("FishCatch_new"))
    }

    private fun checkUpgrade(withData: Boolean) {
        DriverManager.getConnection("jdbc:sqlite::memory:").use { connection ->
            val db = adapter(connection)
            db.execSQL("PRAGMA foreign_keys = ON")
            createSchema(db, fromVersion)
            val saved = if (withData) seed(db) else emptyMap()
            if (fromVersion == 19 && withData) reproduceAndRollbackFailedUpgrade(connection, db)
            connection.autoCommit = false
            try {
                migrate(db)
                assertCurrentSchema(db)
                assertSavedRows(db, saved)
                db.query("PRAGMA foreign_key_check").use { assertFalse(it.moveToFirst()) }
                db.query("PRAGMA integrity_check").use {
                    assertTrue(it.moveToFirst())
                    assertEquals("ok", it.getString(0))
                }
                connection.commit()
            } finally {
                connection.rollback()
            }
        }
    }

    private fun migrate(db: SupportSQLiteDatabase) {
        val container = RoomDatabase.MigrationContainer()
        container.addMigrations(*AppDatabase.ALL_MIGRATIONS)
        val path = requireNotNull(container.findMigrationPath(fromVersion, 26))
        path.forEach { it.migrate(db) }
        db.execSQL("PRAGMA user_version = 26")
    }

    private fun createSchema(db: SupportSQLiteDatabase, version: Int) {
        val sql = fixtures.getJSONObject(version.toString()).getJSONArray("createSql")
        for (index in 0 until sql.length()) db.execSQL(sql.getString(index))
        db.execSQL("PRAGMA user_version = $version")
    }

    private fun tableNames(db: SupportSQLiteDatabase): List<String> =
        db.query("SELECT name FROM sqlite_master WHERE type = 'table' AND name NOT LIKE 'sqlite_%' ORDER BY name").use {
            buildList { while (it.moveToNext()) add(it.getString(0)) }
        }

    private fun seed(db: SupportSQLiteDatabase): Map<String, Map<String, Any>> =
        tableNames(db).associateWith { table ->
            val row = linkedMapOf<String, Any>()
            db.query("PRAGMA table_info(`$table`)").use {
                while (it.moveToNext()) {
                    val name = it.getString(it.getColumnIndex("name"))
                    val type = it.getString(it.getColumnIndex("type"))
                    row[name] = when {
                        name.endsWith("Samples") -> "[]"
                        name == "pressure" -> 1013.25
                        name == "seaLevel" -> 17L
                        type == "TEXT" -> "saved_$name"
                        type == "REAL" -> 1.5
                        else -> 1L
                    }
                }
            }
            val columns = row.keys.joinToString(",") { "`$it`" }
            val values = row.values.joinToString(",") {
                if (it is String) "'${it.replace("'", "''")}'" else it.toString()
            }
            db.execSQL("INSERT INTO `$table` ($columns) VALUES ($values)")
            row
        }

    private fun assertSavedRows(db: SupportSQLiteDatabase, saved: Map<String, Map<String, Any>>) {
        saved.forEach { (table, row) ->
            db.query("SELECT * FROM `$table`").use { cursor ->
                assertTrue("Lost $table row from version $fromVersion", cursor.moveToFirst())
                row.filterKeys { it != "tripNotes" }.forEach { (column, value) ->
                    val index = cursor.getColumnIndexOrThrow(column)
                    val label = "$table.$column from version $fromVersion"
                    when (value) {
                        is String -> assertEquals(label, value, cursor.getString(index))
                        is Double -> assertEquals(label, value, cursor.getDouble(index), 0.0)
                        is Long -> assertEquals(label, value, cursor.getLong(index))
                    }
                }
                assertFalse("Duplicate $table row", cursor.moveToNext())
            }
        }
        db.query("SELECT pressure, seaLevel FROM FishCatch").use {
            if (it.moveToFirst()) {
                if (saved["FishCatch"]?.containsKey("pressure") == true) {
                    assertEquals(1013.25, it.getDouble(0), 0.0)
                } else assertTrue(it.isNull(0))
                if (fromVersion < 25) assertTrue(it.isNull(1))
                else assertEquals(17L, it.getLong(1))
            }
        }
    }

    private fun assertCurrentSchema(db: SupportSQLiteDatabase) {
        DriverManager.getConnection("jdbc:sqlite::memory:").use { connection ->
            val expectedDb = adapter(connection)
            createSchema(expectedDb, 26)
            assertEquals(tableNames(expectedDb), tableNames(db))
            tableNames(expectedDb).forEach { table ->
                val expected = TableInfo.read(expectedDb, table)
                // Kotlin constructor defaults are not SQL defaults in the Room entities.
                val columns = expected.columns.mapValues { (_, column) ->
                    TableInfo.Column(column.name, column.type, column.notNull,
                        column.primaryKeyPosition, null, TableInfo.CREATED_FROM_ENTITY)
                }
                assertEquals("Schema of $table from version $fromVersion",
                    TableInfo(table, columns, expected.foreignKeys, expected.indices),
                    TableInfo.read(db, table))
            }
        }
    }

    /** Only adapts SQL and cursors; all migration and schema inspection code is production code. */
    private fun adapter(connection: Connection): SupportSQLiteDatabase =
        Proxy.newProxyInstance(SupportSQLiteDatabase::class.java.classLoader,
            arrayOf(SupportSQLiteDatabase::class.java)) { _, method, args ->
            when (method.name) {
                "execSQL" -> {
                    try {
                        connection.createStatement().use { it.execute(args!![0] as String) }
                    } catch (error: SQLException) {
                        throw IllegalStateException(error.message, error)
                    }
                    null
                }
                "query" -> {
                    val names = mutableListOf<String>()
                    val rows = mutableListOf<List<Any?>>()
                    connection.createStatement().use { statement ->
                        statement.executeQuery(args!![0] as String).use { result ->
                            val count = result.metaData.columnCount
                            (1..count).forEach { names.add(result.metaData.getColumnLabel(it)) }
                            while (result.next()) rows.add((1..count).map { result.getObject(it) })
                        }
                    }
                    cursor(names, rows)
                }
                else -> error("Unexpected SQLite call: ${method.name}")
            }
        } as SupportSQLiteDatabase

    private fun cursor(names: List<String>, rows: List<List<Any?>>): Cursor {
        var position = -1
        return Proxy.newProxyInstance(Cursor::class.java.classLoader, arrayOf(Cursor::class.java)) { _, method, args ->
            fun value(): Any? = rows[position][args!![0] as Int]
            when (method.name) {
                "getColumnIndex" -> names.indexOf(args!![0] as String)
                "getColumnIndexOrThrow" -> names.indexOf(args!![0] as String).also { require(it >= 0) }
                "getColumnCount" -> names.size
                "getColumnNames" -> names.toTypedArray()
                "getCount" -> rows.size
                "moveToFirst" -> { position = 0; rows.isNotEmpty() }
                "moveToNext" -> { position++; position < rows.size }
                "moveToPosition" -> { position = args!![0] as Int; position in rows.indices }
                "getString" -> value()?.toString()
                "getInt" -> (value() as? Number)?.toInt() ?: 0
                "getLong" -> (value() as? Number)?.toLong() ?: 0L
                "getDouble" -> (value() as? Number)?.toDouble() ?: 0.0
                "isNull" -> value() == null
                "close" -> null
                else -> error("Unexpected cursor call: ${method.name}")
            }
        } as Cursor
    }
}
