package com.gymapp.data

import androidx.sqlite.db.SupportSQLiteDatabase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy

class Migration8To9Test {

    @Test
    fun migration8To9_addsSupersetColumns() {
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

        val migration = GymDatabase.MIGRATION_8_9
        assertEquals(8, migration.startVersion)
        assertEquals(9, migration.endVersion)

        migration.migrate(proxyDb)
        val joined = executedSql.joinToString("\n")

        assertTrue(joined.contains("ALTER TABLE `routine_exercises` ADD COLUMN `supersetGroupId` TEXT DEFAULT NULL"))
        assertTrue(joined.contains("ALTER TABLE `workout_sets` ADD COLUMN `supersetGroupId` TEXT DEFAULT NULL"))
        assertTrue(joined.contains("ALTER TABLE `user_preferences` ADD COLUMN `supersetRestSeconds` INTEGER DEFAULT NULL"))
    }
}
