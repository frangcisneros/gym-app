package com.gymapp.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Versión de esquema única. Fuente de verdad para Room y para [GymDatabase.SCHEMA_VERSION].
 * Al agregar una migración, subir este valor y actualizar SchemaVersionGuardTest.
 */
const val GYM_DB_VERSION = 12

@Database(
    entities = [
        ExerciseEntity::class,
        RoutineEntity::class,
        RoutineExerciseEntity::class,
        WorkoutEntity::class,
        WorkoutSetEntity::class,
        ExercisePrescriptionEntity::class,
        ExerciseSubstitutionEntity::class,
        UserPreferencesEntity::class,
        RoutineGroupEntity::class,
        RoutineGroupSlotEntity::class,
        DayOverrideEntity::class,
        SessionNoteEntity::class,
        GoalEntity::class
    ],
    version = GYM_DB_VERSION,
    exportSchema = false
)
@TypeConverters(GymTypeConverters::class)
abstract class GymDatabase : RoomDatabase() {
    abstract fun gymDao(): GymDao

    suspend fun seedIfEmpty() {
        SeedCatalog.ensureMetadataAndDefaults(this)
    }

    companion object {
        /** Versión de esquema para los backups; siempre igual a [GYM_DB_VERSION]. */
        const val SCHEMA_VERSION = GYM_DB_VERSION

        @Volatile
        private var instance: GymDatabase? = null

        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // 1. exercises enrichment columns
                db.execSQL("ALTER TABLE `exercises` ADD COLUMN `primaryMuscles` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `exercises` ADD COLUMN `secondaryMuscles` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `exercises` ADD COLUMN `movementPattern` TEXT NOT NULL DEFAULT 'COMPOUND'")
                db.execSQL("ALTER TABLE `exercises` ADD COLUMN `alternativeSlugs` TEXT NOT NULL DEFAULT ''")

                // 2. routine_exercises guided-builder & target RIR columns
                db.execSQL("ALTER TABLE `routine_exercises` ADD COLUMN `targetRir` INTEGER DEFAULT NULL")
                db.execSQL("ALTER TABLE `routine_exercises` ADD COLUMN `muscleBlockOrder` INTEGER NOT NULL DEFAULT 0")

                // 3. workouts routineGroupId & logicalEpochDay + backfill + index
                db.execSQL("ALTER TABLE `workouts` ADD COLUMN `routineGroupId` INTEGER DEFAULT NULL")
                db.execSQL("ALTER TABLE `workouts` ADD COLUMN `logicalEpochDay` INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    """
                    UPDATE `workouts`
                    SET `logicalEpochDay` = CASE
                        WHEN `startedAt` > 0 THEN CAST(julianday(date(`startedAt` / 1000, 'unixepoch', 'localtime')) - 2440587.5 AS INTEGER)
                        ELSE 0
                    END
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_workouts_logicalEpochDay` ON `workouts` (`logicalEpochDay`)")

                // 4. workout_sets setType, failure, RIR, manual RM, alternative tracking + backfill
                db.execSQL("ALTER TABLE `workout_sets` ADD COLUMN `setType` TEXT NOT NULL DEFAULT 'WORKING'")
                db.execSQL("ALTER TABLE `workout_sets` ADD COLUMN `reachedFailure` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `workout_sets` ADD COLUMN `rir` INTEGER DEFAULT NULL")
                db.execSQL("ALTER TABLE `workout_sets` ADD COLUMN `manualRmKg` REAL DEFAULT NULL")
                db.execSQL("ALTER TABLE `workout_sets` ADD COLUMN `replacedFromExerciseId` INTEGER DEFAULT NULL")
                db.execSQL("UPDATE `workout_sets` SET `setType` = CASE WHEN `isWarmup` = 1 THEN 'WARMUP' ELSE 'WORKING' END")

                // 5. user_preferences
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `user_preferences` (
                        `id` INTEGER NOT NULL,
                        `language` TEXT NOT NULL,
                        `onboardingCompleted` INTEGER NOT NULL,
                        `openDaysMask` INTEGER NOT NULL,
                        `activeRoutineGroupId` INTEGER,
                        `debugDayOffsetDays` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )

                // 6. routine_groups
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `routine_groups` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `targetDaysPerWeek` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )

                // 7. routine_group_slots + indices
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `routine_group_slots` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `groupId` INTEGER NOT NULL,
                        `dayOfWeekIso` INTEGER NOT NULL,
                        `routineId` INTEGER,
                        FOREIGN KEY(`groupId`) REFERENCES `routine_groups`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`routineId`) REFERENCES `routines`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_routine_group_slots_groupId` ON `routine_group_slots` (`groupId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_routine_group_slots_routineId` ON `routine_group_slots` (`routineId`)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_routine_group_slots_groupId_dayOfWeekIso` ON `routine_group_slots` (`groupId`, `dayOfWeekIso`)")

                // 8. day_overrides + index
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `day_overrides` (
                        `epochDay` INTEGER NOT NULL,
                        `overrideType` TEXT NOT NULL,
                        `routineId` INTEGER,
                        PRIMARY KEY(`epochDay`),
                        FOREIGN KEY(`routineId`) REFERENCES `routines`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_day_overrides_routineId` ON `day_overrides` (`routineId`)")

                // 9. session_notes + indices
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `session_notes` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `workoutId` INTEGER,
                        `logicalEpochDay` INTEGER NOT NULL,
                        `tagsCsv` TEXT NOT NULL,
                        `customText` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        FOREIGN KEY(`workoutId`) REFERENCES `workouts`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_session_notes_workoutId` ON `session_notes` (`workoutId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_session_notes_logicalEpochDay` ON `session_notes` (`logicalEpochDay`)")

                // 10. goals + indices
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `goals` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `targetScope` TEXT NOT NULL,
                        `exerciseId` INTEGER,
                        `routineId` INTEGER,
                        `goalType` TEXT NOT NULL,
                        `targetSets` INTEGER NOT NULL,
                        `targetRepsMin` INTEGER NOT NULL,
                        `targetRepsMax` INTEGER NOT NULL,
                        `targetRir` INTEGER,
                        `targetWeightKg` REAL,
                        `isActive` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        FOREIGN KEY(`exerciseId`) REFERENCES `exercises`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`routineId`) REFERENCES `routines`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_goals_exerciseId` ON `goals` (`exerciseId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_goals_routineId` ON `goals` (`routineId`)")
            }
        }

        val MIGRATION_3_4: Migration = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `workout_sets` ADD COLUMN `completedAt` INTEGER DEFAULT NULL")
            }
        }

        val MIGRATION_4_5: Migration = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `routine_exercises` ADD COLUMN `warmupSets` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `user_preferences` ADD COLUMN `autoAdvanceOnComplete` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `user_preferences` ADD COLUMN `rememberWarmupSets` INTEGER NOT NULL DEFAULT 1")
            }
        }

        val MIGRATION_5_6: Migration = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `exercises` ADD COLUMN `slot` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `user_preferences` ADD COLUMN `progressionSuggestionsEnabled` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `user_preferences` ADD COLUMN `autoWarmupPercent` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `user_preferences` ADD COLUMN `barWeightKg` REAL NOT NULL DEFAULT 20.0")
                db.execSQL("ALTER TABLE `user_preferences` ADD COLUMN `incrementBarKg` REAL NOT NULL DEFAULT 2.5")
                db.execSQL("ALTER TABLE `user_preferences` ADD COLUMN `incrementDumbbellKg` REAL NOT NULL DEFAULT 2.0")
                db.execSQL("ALTER TABLE `user_preferences` ADD COLUMN `incrementMachineKg` REAL NOT NULL DEFAULT 5.0")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `exercise_prescriptions` (
                        `exerciseId` INTEGER NOT NULL,
                        `weightKg` REAL NOT NULL,
                        `repsMin` INTEGER NOT NULL,
                        `repsMax` INTEGER NOT NULL,
                        `rirTarget` INTEGER NOT NULL,
                        `failedFloorLastSession` INTEGER NOT NULL DEFAULT 0,
                        `updatedAt` INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY(`exerciseId`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_6_7: Migration = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `exercises` ADD COLUMN `plane` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `exercises` ADD COLUMN `length` TEXT NOT NULL DEFAULT 'MEDIUM'")
                db.execSQL("ALTER TABLE `exercises` ADD COLUMN `unilateral` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `exercises` ADD COLUMN `resistanceProfile` TEXT NOT NULL DEFAULT 'BELL'")
                db.execSQL("ALTER TABLE `exercises` ADD COLUMN `technicalLevel` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `exercises` ADD COLUMN `contraindications` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `exercise_prescriptions` ADD COLUMN `stagnantSessions` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `routines` ADD COLUMN `orderSuggestionDismissedAt` INTEGER DEFAULT NULL")
                db.execSQL("ALTER TABLE `user_preferences` ADD COLUMN `celebrationsEnabled` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `user_preferences` ADD COLUMN `deloadPending` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `user_preferences` ADD COLUMN `missedPromptDismissedEpochDay` INTEGER NOT NULL DEFAULT -1")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `exercise_substitutions` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `fromExerciseId` INTEGER NOT NULL,
                        `toExerciseId` INTEGER NOT NULL,
                        `atMillis` INTEGER NOT NULL,
                        `completedSets` INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_7_8: Migration = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `exercises` ADD COLUMN `lastLoadMode` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `user_preferences` ADD COLUMN `defaultRestSeconds` INTEGER NOT NULL DEFAULT 90")
                db.execSQL("ALTER TABLE `user_preferences` ADD COLUMN `defaultCablePlateKg` REAL NOT NULL DEFAULT 5.0")
                db.execSQL("ALTER TABLE `user_preferences` ADD COLUMN `autoRirFailure` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `user_preferences` ADD COLUMN `recommendRirToFailure` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `user_preferences` ADD COLUMN `recommendSmallMuscleDropWeight` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `user_preferences` ADD COLUMN `weightModeMigrationPrompted` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `user_preferences` ADD COLUMN `trackingStartEpochDay` INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_8_9: Migration = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `routine_exercises` ADD COLUMN `supersetGroupId` TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE `workout_sets` ADD COLUMN `supersetGroupId` TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE `user_preferences` ADD COLUMN `supersetRestSeconds` INTEGER DEFAULT NULL")
            }
        }

        val MIGRATION_9_10: Migration = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `workouts` ADD COLUMN `exerciseOrderCsv` TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_10_11: Migration = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `user_preferences` ADD COLUMN `logWarmupSets` INTEGER NOT NULL DEFAULT 1")
            }
        }

        val MIGRATION_11_12: Migration = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `workout_sets` ADD COLUMN `dropGroupId` TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE `workout_sets` ADD COLUMN `dropIndex` INTEGER NOT NULL DEFAULT 0")
            }
        }

        fun getInstance(context: Context): GymDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    GymDatabase::class.java,
                    "gymapp.db"
                )
                    .addMigrations(MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11, MIGRATION_11_12)
                    .addCallback(
                        object : Callback() {
                            override fun onOpen(db: SupportSQLiteDatabase) {
                                super.onOpen(db)
                                val database = instance ?: return
                                CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                                    database.seedIfEmpty()
                                }
                            }
                        }
                    )
                    .build()
                    .also { instance = it }
            }
    }
}
