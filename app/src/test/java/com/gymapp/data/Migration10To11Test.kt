package com.gymapp.data

import androidx.sqlite.db.SupportSQLiteDatabase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy

class Migration10To11Test {

    @Test
    fun migration10To11_addsLogWarmupSets() {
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

        val migration = GymDatabase.MIGRATION_10_11
        assertEquals(10, migration.startVersion)
        assertEquals(11, migration.endVersion)

        migration.migrate(proxyDb)
        val joined = executedSql.joinToString("\n")

        assertTrue(joined.contains("ALTER TABLE `user_preferences` ADD COLUMN `logWarmupSets` INTEGER NOT NULL DEFAULT 1"))
    }

    @Test
    fun userPreferences_defaultLogWarmupSetsIsTrue() {
        assertEquals(true, UserPreferencesEntity().logWarmupSets)
    }
}
