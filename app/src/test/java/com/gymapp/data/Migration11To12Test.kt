package com.gymapp.data

import androidx.sqlite.db.SupportSQLiteDatabase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy

class Migration11To12Test {

    @Test
    fun migration11To12_addsDropColumns() {
        val executedSql = mutableListOf<String>()
        val proxyDb = Proxy.newProxyInstance(
            SupportSQLiteDatabase::class.java.classLoader,
            arrayOf(SupportSQLiteDatabase::class.java)
        ) { _, method, args ->
            if (method.name == "execSQL" && args != null && args.isNotEmpty() && args[0] is String) {
                executedSql.add(args[0] as String)
                null
            } else {
                when (method.returnType) {
                    Boolean::class.javaPrimitiveType -> false
                    Int::class.javaPrimitiveType -> 0
                    Long::class.javaPrimitiveType -> 0L
                    else -> null
                }
            }
        } as SupportSQLiteDatabase

        val migration = GymDatabase.MIGRATION_11_12
        assertEquals(11, migration.startVersion)
        assertEquals(12, migration.endVersion)

        migration.migrate(proxyDb)
        val joined = executedSql.joinToString("\n")

        assertTrue(joined.contains("ALTER TABLE `workout_sets` ADD COLUMN `dropGroupId` TEXT DEFAULT NULL"))
        assertTrue(joined.contains("ALTER TABLE `workout_sets` ADD COLUMN `dropIndex` INTEGER NOT NULL DEFAULT 0"))
    }

    @Test
    fun workoutSet_defaultsAreNotDrops() {
        val set = WorkoutSetEntity(workoutId = 1, exerciseId = 1, setNumber = 1)
        assertEquals(null, set.dropGroupId)
        assertEquals(0, set.dropIndex)
        assertFalse(set.isDropSet())
        assertTrue(set.isWorkingSet())

        val drop = set.copy(dropGroupId = "g1", dropIndex = 1)
        assertTrue(drop.isDropSet())
        // Un drop sigue siendo una serie efectiva para volumen/1RM.
        assertTrue(drop.isWorkingSet())
    }
}
