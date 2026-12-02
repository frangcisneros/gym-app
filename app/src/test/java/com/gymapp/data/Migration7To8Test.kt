package com.gymapp.data

import androidx.sqlite.db.SupportSQLiteDatabase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy

class Migration7To8Test {

    @Test
    fun migration7To8_addsLoadModeAndNewPreferences() {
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

        val migration = GymDatabase.MIGRATION_7_8
        assertEquals(7, migration.startVersion)
        assertEquals(8, migration.endVersion)

        migration.migrate(proxyDb)
        val joined = executedSql.joinToString("\n")

        assertTrue(joined.contains("ALTER TABLE `exercises` ADD COLUMN `lastLoadMode` TEXT NOT NULL DEFAULT ''"))
        assertTrue(joined.contains("`defaultRestSeconds` INTEGER NOT NULL DEFAULT 90"))
        assertTrue(joined.contains("`defaultCablePlateKg` REAL NOT NULL DEFAULT 5.0"))
        assertTrue(joined.contains("`autoRirFailure` INTEGER NOT NULL DEFAULT 1"))
        assertTrue(joined.contains("`recommendRirToFailure` INTEGER NOT NULL DEFAULT 1"))
        assertTrue(joined.contains("`recommendSmallMuscleDropWeight` INTEGER NOT NULL DEFAULT 1"))
        assertTrue(joined.contains("`weightModeMigrationPrompted` INTEGER NOT NULL DEFAULT 0"))
        assertTrue(joined.contains("`trackingStartEpochDay` INTEGER NOT NULL DEFAULT 0"))
    }
}
