package com.gymapp.data

import androidx.sqlite.db.SupportSQLiteDatabase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy

class Migration5To6Test {

    @Test
    fun migration5To6_addsSlotPreferencesAndPrescriptionsTable() {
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

        val migration = GymDatabase.MIGRATION_5_6
        assertEquals(5, migration.startVersion)
        assertEquals(6, migration.endVersion)

        migration.migrate(proxyDb)

        val joined = executedSql.joinToString("\n")
        assertTrue(joined.contains("ALTER TABLE `exercises` ADD COLUMN `slot` TEXT NOT NULL DEFAULT ''"))
        assertTrue(joined.contains("`progressionSuggestionsEnabled` INTEGER NOT NULL DEFAULT 1"))
        assertTrue(joined.contains("`autoWarmupPercent` INTEGER NOT NULL DEFAULT 1"))
        assertTrue(joined.contains("`barWeightKg` REAL NOT NULL DEFAULT 20.0"))
        assertTrue(joined.contains("`incrementBarKg` REAL NOT NULL DEFAULT 2.5"))
        assertTrue(joined.contains("`incrementDumbbellKg` REAL NOT NULL DEFAULT 2.0"))
        assertTrue(joined.contains("`incrementMachineKg` REAL NOT NULL DEFAULT 5.0"))
        assertTrue(joined.contains("CREATE TABLE IF NOT EXISTS `exercise_prescriptions`"))
        assertEquals(6, GymDatabase.SCHEMA_VERSION)
    }
}
