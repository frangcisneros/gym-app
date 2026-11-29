package com.gymapp.data

import androidx.sqlite.db.SupportSQLiteDatabase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy

class Migration2To3Test {

    @Test
    fun migration2To3_emitsAllExpectedAltersBackfillsTablesForeignKeysAndIndices() {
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

        val migration = GymDatabase.MIGRATION_2_3
        assertEquals(2, migration.startVersion)
        assertEquals(3, migration.endVersion)

        migration.migrate(proxyDb)

        val joined = executedSql.joinToString("\n")

        // Existing table alterations
        for (col in listOf("primaryMuscles", "secondaryMuscles", "movementPattern", "alternativeSlugs")) {
            assertTrue("Missing ALTER exercises $col", joined.contains("ALTER TABLE `exercises` ADD COLUMN `$col`"))
        }
        for (col in listOf("targetRir", "muscleBlockOrder")) {
            assertTrue("Missing ALTER routine_exercises $col", joined.contains("ALTER TABLE `routine_exercises` ADD COLUMN `$col`"))
        }
        for (col in listOf("routineGroupId", "logicalEpochDay")) {
            assertTrue("Missing ALTER workouts $col", joined.contains("ALTER TABLE `workouts` ADD COLUMN `$col`"))
        }
        for (col in listOf("setType", "reachedFailure", "rir", "manualRmKg", "replacedFromExerciseId")) {
            assertTrue("Missing ALTER workout_sets $col", joined.contains("ALTER TABLE `workout_sets` ADD COLUMN `$col`"))
        }

        // Backfills
        assertTrue(
            "Missing setType warmup backfill",
            executedSql.any { it.contains("UPDATE `workout_sets`") && it.contains("WARMUP") && it.contains("isWarmup") }
        )
        assertTrue(
            "Missing logicalEpochDay backfill",
            executedSql.any { it.contains("UPDATE `workouts`") && it.contains("logicalEpochDay") && it.contains("startedAt") }
        )

        // New tables & indices
        for (table in listOf(
            "user_preferences",
            "routine_groups",
            "routine_group_slots",
            "day_overrides",
            "session_notes",
            "goals"
        )) {
            assertTrue("Missing CREATE TABLE $table", joined.contains("CREATE TABLE IF NOT EXISTS `$table`"))
        }
        for (idx in listOf(
            "index_workouts_logicalEpochDay",
            "index_routine_group_slots_groupId",
            "index_routine_group_slots_routineId",
            "index_routine_group_slots_groupId_dayOfWeekIso",
            "index_day_overrides_routineId",
            "index_session_notes_workoutId",
            "index_session_notes_logicalEpochDay",
            "index_goals_exerciseId",
            "index_goals_routineId"
        )) {
            assertTrue("Missing index $idx", joined.contains(idx))
        }
    }

    @Test
    fun userPreferences_openDaysBitmaskHandlesAllWeekdaysAndBoundaries() {
        val defaultPrefs = UserPreferencesEntity()
        for (day in 1..5) {
            assertTrue("Expected day $day open by default", defaultPrefs.isGymOpenOn(day))
        }
        assertFalse("Expected Saturday (6) closed by default", defaultPrefs.isGymOpenOn(6))
        assertFalse("Expected Sunday (7) closed by default", defaultPrefs.isGymOpenOn(7))
        assertFalse(defaultPrefs.isGymOpenOn(0))
        assertFalse(defaultPrefs.isGymOpenOn(8))

        val withSunday = defaultPrefs.withGymOpenOn(7, open = true)
        assertTrue(withSunday.isGymOpenOn(7))
        assertEquals(0b1011111, withSunday.openDaysMask)

        val withoutWed = withSunday.withGymOpenOn(3, open = false)
        assertFalse(withoutWed.isGymOpenOn(3))
        assertEquals(defaultPrefs, defaultPrefs.withGymOpenOn(0, true).withGymOpenOn(8, true))
    }

    @Test
    fun typeConverters_roundTripAllEnumsAndFallbackSafely() {
        val converters = GymTypeConverters()

        for (lang in AppLanguage.entries) {
            assertEquals(lang, converters.toAppLanguage(converters.fromAppLanguage(lang)))
        }
        for (type in SetType.entries) {
            assertEquals(type, converters.toSetType(converters.fromSetType(type)))
        }
        for (override in OverrideType.entries) {
            assertEquals(override, converters.toOverrideType(converters.fromOverrideType(override)))
        }
        for (scope in GoalTargetScope.entries) {
            assertEquals(scope, converters.toGoalTargetScope(converters.fromGoalTargetScope(scope)))
        }
        for (goalType in GoalType.entries) {
            assertEquals(goalType, converters.toGoalType(converters.fromGoalType(goalType)))
        }
        assertEquals(AppLanguage.ES, converters.toAppLanguage("UNKNOWN"))
        assertEquals(SetType.WORKING, converters.toSetType("UNKNOWN"))
    }
}
