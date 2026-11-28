package com.gymapp.data

import androidx.sqlite.db.SupportSQLiteDatabase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy

class Migration6To7Test {

    @Test
    fun migration6To7_addsMetadataSubstitutionsAndPrefs() {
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

        val migration = GymDatabase.MIGRATION_6_7
        assertEquals(6, migration.startVersion)
        assertEquals(7, migration.endVersion)

        migration.migrate(proxyDb)
        val joined = executedSql.joinToString("\n")

        assertTrue(joined.contains("ALTER TABLE `exercises` ADD COLUMN `plane` TEXT NOT NULL DEFAULT ''"))
        assertTrue(joined.contains("ADD COLUMN `length` TEXT NOT NULL DEFAULT 'MEDIUM'"))
        assertTrue(joined.contains("ADD COLUMN `unilateral` INTEGER NOT NULL DEFAULT 0"))
        assertTrue(joined.contains("ADD COLUMN `resistanceProfile` TEXT NOT NULL DEFAULT 'BELL'"))
        assertTrue(joined.contains("ADD COLUMN `technicalLevel` INTEGER NOT NULL DEFAULT 1"))
        assertTrue(joined.contains("ADD COLUMN `contraindications` TEXT NOT NULL DEFAULT ''"))
        assertTrue(joined.contains("ALTER TABLE `routines` ADD COLUMN `orderSuggestionDismissedAt`"))
        assertTrue(joined.contains("`celebrationsEnabled` INTEGER NOT NULL DEFAULT 1"))
        assertTrue(joined.contains("`deloadPending` INTEGER NOT NULL DEFAULT 0"))
        assertTrue(joined.contains("`missedPromptDismissedEpochDay` INTEGER NOT NULL DEFAULT -1"))
        assertTrue(joined.contains("CREATE TABLE IF NOT EXISTS `exercise_substitutions`"))
    }
}
