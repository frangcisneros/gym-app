package com.gymapp.data

import android.content.ContentValues
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Export/import de toda la base en un JSON versionado (WP9).
 *
 * Usa SQL crudo para no duplicar la lista de columnas de cada entidad: el backup sigue al esquema.
 * Import: valida la versión, borra hijos antes que padres (FK) y reinserta todo en una transacción.
 * Los triggers de Room disparan igual con SQL crudo, así que los Flow se refrescan solos.
 */
class BackupRepository(private val database: GymDatabase) {

    private val tablesInOrder = listOf(
        "exercises",
        "routines",
        "routine_exercises",
        "exercise_prescriptions",
        "workouts",
        "workout_sets",
        "routine_groups",
        "routine_group_slots",
        "day_overrides",
        "session_notes",
        "goals",
        "user_preferences"
    )

    suspend fun exportJson(): String = withContext(Dispatchers.IO) {
        val db = database.openHelper.readableDatabase
        val tables = LinkedHashMap<String, List<Map<String, Any?>>>()
        for (table in tablesInOrder) {
            db.query("SELECT * FROM `$table`").use { cursor ->
                val names = cursor.columnNames
                val rows = ArrayList<Map<String, Any?>>(cursor.count)
                while (cursor.moveToNext()) {
                    val row = LinkedHashMap<String, Any?>(names.size)
                    for (i in names.indices) {
                        row[names[i]] = when (cursor.getType(i)) {
                            Cursor.FIELD_TYPE_NULL -> null
                            Cursor.FIELD_TYPE_INTEGER -> cursor.getLong(i)
                            Cursor.FIELD_TYPE_FLOAT -> cursor.getDouble(i)
                            Cursor.FIELD_TYPE_STRING -> cursor.getString(i)
                            else -> null // la app no guarda blobs
                        }
                    }
                    rows.add(row)
                }
                tables[table] = rows
            }
        }
        BackupCodec.encode(GymDatabase.SCHEMA_VERSION, System.currentTimeMillis(), tables)
    }

    suspend fun importJson(json: String): Unit = withContext(Dispatchers.IO) {
        val data = BackupCodec.decode(json)
        require(data.schemaVersion <= GymDatabase.SCHEMA_VERSION) {
            "El backup es de una versión más nueva (v${data.schemaVersion}); actualizá la app antes de importar."
        }
        val db = database.openHelper.writableDatabase
        val validColumns = tablesInOrder.associateWith { table -> columnNames(db, table) }
        val wantedTables = data.tables.keys
        require(wantedTables.any { it in tablesInOrder }) {
            "El archivo no parece un backup de GymApp."
        }
        db.beginTransaction()
        try {
            for (table in tablesInOrder.asReversed()) db.execSQL("DELETE FROM `$table`")
            for (table in tablesInOrder) {
                val columns = validColumns.getValue(table)
                for (row in data.tables[table].orEmpty()) {
                    val values = ContentValues()
                    for ((column, value) in row) {
                        if (column !in columns) continue
                        when (value) {
                            null -> values.putNull(column)
                            is Long -> values.put(column, value)
                            is Int -> values.put(column, value)
                            is Double -> values.put(column, value)
                            is Boolean -> values.put(column, if (value) 1L else 0L)
                            else -> values.put(column, value.toString())
                        }
                    }
                    db.insert(table, SQLiteDatabase.CONFLICT_REPLACE, values)
                }
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    private fun columnNames(db: SupportSQLiteDatabase, table: String): Set<String> =
        db.query("PRAGMA table_info(`$table`)").use { cursor ->
            val nameIndex = cursor.getColumnIndex("name")
            val names = linkedSetOf<String>()
            while (cursor.moveToNext()) names.add(cursor.getString(nameIndex))
            names
        }
}
