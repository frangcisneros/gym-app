package com.gymapp.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SeedCatalogTest {

    @Test
    fun builtInCatalog_has32ValidExercisesDisjointMusclesAllMuscleGroupsAndValidAlternatives() {
        val exercises = SeedCatalog.builtInExercises()
        assertEquals(43, exercises.size)

        val slugs = exercises.map { it.slug }
        assertEquals(43, slugs.distinct().size)
        val slugSet = slugs.toSet()

        val coveredPrimaryMuscles = mutableSetOf<MuscleGroup>()
        for (ex in exercises) {
            assertTrue("Slug blank for $ex", ex.slug.isNotBlank())
            assertTrue("nameEn blank for ${ex.slug}", ex.nameEn.isNotBlank())
            assertTrue("nameEs blank for ${ex.slug}", ex.nameEs.isNotBlank())
            assertTrue("muscleGroupEn blank for ${ex.slug}", ex.muscleGroupEn.isNotBlank())
            assertTrue("muscleGroupEs blank for ${ex.slug}", ex.muscleGroupEs.isNotBlank())
            assertTrue("equipmentEn blank for ${ex.slug}", ex.equipmentEn.isNotBlank())
            assertTrue("equipmentEs blank for ${ex.slug}", ex.equipmentEs.isNotBlank())
            assertTrue("instructionsEn blank for ${ex.slug}", ex.instructionsEn.isNotBlank())
            assertTrue("instructionsEs blank for ${ex.slug}", ex.instructionsEs.isNotBlank())
            assertEquals("${ex.slug}.gif", ex.gifAsset)

            val primary = ex.primaryMuscleList()
            val secondary = ex.secondaryMuscleList()
            assertTrue("No primary muscles for ${ex.slug}", primary.isNotEmpty())
            assertTrue(
                "Primary/secondary overlap for ${ex.slug}",
                primary.intersect(secondary.toSet()).isEmpty()
            )
            coveredPrimaryMuscles.addAll(primary)

            assertTrue(
                "Invalid movementPattern for ${ex.slug}: ${ex.movementPattern}",
                ex.movementPattern in setOf("COMPOUND", "ISOLATION")
            )

            val alternatives = ex.alternativeSlugList()
            assertTrue("No alternatives for ${ex.slug}", alternatives.isNotEmpty())
            for (alt in alternatives) {
                assertTrue("Alternative $alt not in catalog (from ${ex.slug})", alt in slugSet)
                assertTrue("Self-referential alternative on ${ex.slug}", alt != ex.slug)
            }
        }

        assertEquals(MuscleGroup.entries.toSet(), coveredPrimaryMuscles)
    }

    @Test
    fun all32GifAssets_existOnDiskAndAreNonEmpty() {
        val assetsDir = listOf(
            File("src/main/assets/exercises"),
            File("app/src/main/assets/exercises")
        ).firstOrNull { it.isDirectory }
        assertNotNull("Could not locate assets/exercises directory", assetsDir)

        val gifFiles = assetsDir!!.listFiles { f -> f.isFile && f.extension.equals("gif", ignoreCase = true) }
            ?.associateBy { it.name }
            .orEmpty()
        assertEquals(43, gifFiles.size)

        for (ex in SeedCatalog.builtInExercises()) {
            val file = gifFiles[ex.gifAsset]
            assertNotNull("Missing GIF asset ${ex.gifAsset}", file)
            assertTrue("Empty GIF asset ${ex.gifAsset}", file!!.length() > 0L)
        }
    }

    @Test
    fun ensureMetadataAndDefaults_freshInstallAndRepeatedRunsAreIdempotent() = runTest {
        val dao = FakeGymDao()

        SeedCatalog.ensureMetadataAndDefaults(dao)
        SeedCatalog.ensureMetadataAndDefaults(dao)

        assertEquals(43, dao.exercises.size)
        assertEquals(6, dao.routines.size)
        assertEquals(37, dao.routineExercises.size)
        assertEquals(2, dao.routineGroups.size)
        assertEquals(14, dao.routineGroupSlots.size)

        val routineByName = dao.routines.associateBy { it.name }
        val groupByName = dao.routineGroups.associateBy { it.name }
        val fourDay = groupByName["Semana 4 días"]!!
        val fiveDay = groupByName["Semana 5 días"]!!
        assertEquals(4, fourDay.targetDaysPerWeek)
        assertEquals(5, fiveDay.targetDaysPerWeek)

        fun slotsFor(groupId: Long) =
            dao.routineGroupSlots.filter { it.groupId == groupId }.associateBy { it.dayOfWeekIso }
        val fourSlots = slotsFor(fourDay.id)
        assertEquals(routineByName["Push"]!!.id, fourSlots[1]?.routineId)
        assertEquals(routineByName["Pull"]!!.id, fourSlots[2]?.routineId)
        assertEquals(null, fourSlots[3]?.routineId)
        assertEquals(routineByName["Piernas"]!!.id, fourSlots[4]?.routineId)
        assertEquals(routineByName["Full Body"]!!.id, fourSlots[5]?.routineId)
        assertEquals(null, fourSlots[6]?.routineId)
        val fiveSlots = slotsFor(fiveDay.id)
        assertEquals(routineByName["Push B"]!!.id, fiveSlots[4]?.routineId)
        assertEquals(routineByName["Pull B"]!!.id, fiveSlots[5]?.routineId)

        val prefs = dao.preferences
        assertNotNull(prefs)
        assertEquals(defaultAppLanguage(), prefs!!.language)
        assertEquals(false, prefs.onboardingCompleted)
        assertEquals(UserPreferencesEntity.DEFAULT_OPEN_DAYS_MASK, prefs.openDaysMask)
        assertEquals(fourDay.id, prefs.activeRoutineGroupId)
        assertEquals(0, prefs.debugDayOffsetDays)
    }

    @Test
    fun ensureMetadataAndDefaults_v2UpgradeEnrichesBuiltInsPreservesIdsCustomExercisesAndUserPrefs() = runTest {
        val dao = FakeGymDao()

        // Seed v2 built-in exercises with empty M1 metadata + 1 custom exercise + existing user preferences.
        val v2BuiltIns = SeedCatalog.builtInExercises().map {
            it.copy(
                primaryMuscles = "",
                secondaryMuscles = "",
                movementPattern = "COMPOUND",
                alternativeSlugs = ""
            )
        }
        val ids = dao.insertExercises(v2BuiltIns)
        val pushId = dao.insertRoutine(RoutineEntity(name = "Push Day"))
        val pullId = dao.insertRoutine(RoutineEntity(name = "Pull Day"))
        val legId = dao.insertRoutine(RoutineEntity(name = "Leg Day"))

        val customId = dao.insertExercise(
            ExerciseEntity(
                slug = "custom_cable_curl",
                nameEn = "Custom Cable Curl",
                nameEs = "Curl Polea Custom",
                muscleGroupEn = "Arms",
                muscleGroupEs = "Brazos",
                equipmentEn = "Cable",
                equipmentEs = "Polea",
                isCustom = true,
                primaryMuscles = "BICEPS"
            )
        )
        dao.upsertPreferences(
            UserPreferencesEntity(
                id = 1,
                language = AppLanguage.EN,
                onboardingCompleted = true,
                openDaysMask = 0b0011111,
                activeRoutineGroupId = null,
                debugDayOffsetDays = 2
            )
        )

        SeedCatalog.ensureMetadataAndDefaults(dao)
        SeedCatalog.ensureMetadataAndDefaults(dao)

        assertEquals(44, dao.exercises.size)
        val benchAfter = dao.exercises.first { it.slug == "bench_press" }
        assertEquals(ids.first(), benchAfter.id)
        assertEquals("CHEST", benchAfter.primaryMuscles)
        assertEquals("TRICEPS,SHOULDERS", benchAfter.secondaryMuscles)

        val customAfter = dao.exercises.first { it.id == customId }
        assertEquals("BICEPS", customAfter.primaryMuscles)
        assertTrue(customAfter.isCustom)

        assertEquals(1, dao.routineGroups.size)
        val slotsByDay = dao.routineGroupSlots.associateBy { it.dayOfWeekIso }
        assertEquals(pushId, slotsByDay[1]?.routineId)
        assertEquals(pullId, slotsByDay[3]?.routineId)
        assertEquals(legId, slotsByDay[5]?.routineId)

        val prefsAfter = dao.preferences!!
        assertEquals(AppLanguage.EN, prefsAfter.language)
        assertEquals(true, prefsAfter.onboardingCompleted)
        assertEquals(0b0011111, prefsAfter.openDaysMask)
        assertEquals(dao.routineGroups.single().id, prefsAfter.activeRoutineGroupId)
        assertEquals(2, prefsAfter.debugDayOffsetDays)
    }

    @Test
    fun ensureMetadataAndDefaults_mergesMatchingCustomExerciseIntoNewBuiltInPreservingId() = runTest {
        val dao = FakeGymDao()
        val existingBuiltIns = SeedCatalog.builtInExercises().filterNot {
            it.slug in setOf("chest_supported_db_row", "cable_pullover")
        }
        dao.insertExercises(existingBuiltIns)
        val customRowId = dao.insertExercise(
            ExerciseEntity(
                slug = "custom_remo_pecho",
                nameEn = "Remo Pecho Apoyado",
                nameEs = "Remo Pecho Apoyado",
                muscleGroupEn = "Back",
                muscleGroupEs = "Espalda",
                equipmentEn = "Mancuernas",
                equipmentEs = "Mancuernas",
                isCustom = true,
                primaryMuscles = "BACK"
            )
        )
        val customPulloverId = dao.insertExercise(
            ExerciseEntity(
                slug = "custom_pullover",
                nameEn = "Pullover",
                nameEs = "Pullover",
                muscleGroupEn = "Back",
                muscleGroupEs = "Espalda",
                equipmentEn = "Polea",
                equipmentEs = "Polea",
                isCustom = true,
                primaryMuscles = "BACK"
            )
        )

        SeedCatalog.ensureMetadataAndDefaults(dao)

        assertEquals(43, dao.exercises.size)
        val mergedRow = dao.exercises.single { it.slug == "chest_supported_db_row" }
        assertEquals(customRowId, mergedRow.id)
        assertEquals(false, mergedRow.isCustom)
        assertEquals("chest_supported_db_row.gif", mergedRow.gifAsset)

        val mergedPullover = dao.exercises.single { it.slug == "cable_pullover" }
        assertEquals(customPulloverId, mergedPullover.id)
        assertEquals(false, mergedPullover.isCustom)
        assertEquals("cable_pullover.gif", mergedPullover.gifAsset)
    }

    @Test
    fun ensureMetadataAndDefaults_v2UpgradeWithDeletedStartersAndCustomRoutinesOnlyLinksActiveGroup() = runTest {
        val dao = FakeGymDao()
        dao.insertExercises(SeedCatalog.builtInExercises())
        val upperId = dao.insertRoutine(RoutineEntity(name = "Torso Custom"))
        val lowerId = dao.insertRoutine(RoutineEntity(name = "Pierna Custom"))
        dao.upsertPreferences(
            UserPreferencesEntity(
                id = 1,
                language = AppLanguage.ES,
                onboardingCompleted = true,
                openDaysMask = 0b0111111,
                activeRoutineGroupId = null,
                debugDayOffsetDays = 0
            )
        )

        SeedCatalog.ensureMetadataAndDefaults(dao)

        assertEquals(1, dao.routineGroups.size)
        val group = dao.routineGroups.single()
        assertEquals(2, group.targetDaysPerWeek)
        assertEquals(7, dao.routineGroupSlots.size)

        val nonNullSlots = dao.routineGroupSlots.filter { it.routineId != null }
        assertEquals(2, nonNullSlots.size)
        val slotsByDay = dao.routineGroupSlots.associateBy { it.dayOfWeekIso }
        assertEquals(upperId, slotsByDay[1]?.routineId)
        assertEquals(lowerId, slotsByDay[3]?.routineId)
        assertEquals(null, slotsByDay[5]?.routineId)

        assertEquals(group.id, dao.preferences?.activeRoutineGroupId)
    }

    @Test
    fun defaultLanguageForLocale_returnsEnForEnglishAndEsForSpanish() {
        assertEquals(AppLanguage.EN, defaultAppLanguage(java.util.Locale.ENGLISH))
        assertEquals(AppLanguage.ES, defaultAppLanguage(java.util.Locale("es", "AR")))
        assertEquals(AppLanguage.EN, defaultAppLanguage(java.util.Locale("est")))
    }

    private class FakeGymDao : GymDao {
        private var nextExerciseId = 1L
        private var nextRoutineId = 1L
        private var nextRoutineExerciseId = 1L
        private var nextGroupId = 1L
        private var nextSlotId = 1L

        val exercises = mutableListOf<ExerciseEntity>()
        val routines = mutableListOf<RoutineEntity>()
        val routineExercises = mutableListOf<RoutineExerciseEntity>()
        val routineGroups = mutableListOf<RoutineGroupEntity>()
        val routineGroupSlots = mutableListOf<RoutineGroupSlotEntity>()
        var preferences: UserPreferencesEntity? = null

        private val exercisesFlow = MutableStateFlow<List<ExerciseEntity>>(emptyList())
        private val routinesFlow = MutableStateFlow<List<RoutineEntity>>(emptyList())
        private val prefsFlow = MutableStateFlow<UserPreferencesEntity?>(null)

        override fun observeExercises(): Flow<List<ExerciseEntity>> = exercisesFlow
        override fun observeRoutines(): Flow<List<RoutineEntity>> = routinesFlow
        override fun observeRoutineExercises(): Flow<List<RoutineExerciseEntity>> = MutableStateFlow(routineExercises)
        override fun observeCompletedWorkouts(): Flow<List<WorkoutEntity>> = MutableStateFlow(emptyList())
        override fun observeAllSets(): Flow<List<WorkoutSetEntity>> = MutableStateFlow(emptyList())
        override fun observeActiveWorkout(): Flow<WorkoutEntity?> = MutableStateFlow(null)
        override fun observeSetsForWorkout(workoutId: Long): Flow<List<WorkoutSetEntity>> = MutableStateFlow(emptyList())
        override suspend fun countExercises(): Int = exercises.size

        override suspend fun insertExercises(exercises: List<ExerciseEntity>): List<Long> =
            exercises.map { insertExercise(it) }

        override suspend fun insertExercise(exercise: ExerciseEntity): Long {
            val assigned = if (exercise.id == 0L) exercise.copy(id = nextExerciseId++) else exercise
            exercises.removeAll { it.id == assigned.id }
            exercises.add(assigned)
            exercisesFlow.value = exercises.toList()
            return assigned.id
        }

        override suspend fun updateExercise(exercise: ExerciseEntity) {
            val idx = exercises.indexOfFirst { it.id == exercise.id }
            if (idx >= 0) exercises[idx] = exercise
            exercisesFlow.value = exercises.toList()
        }

        override suspend fun updateExerciseLoadMode(exerciseId: Long, loadMode: String) {}
        override suspend fun updateSets(sets: List<WorkoutSetEntity>) {}

        override suspend fun insertRoutine(routine: RoutineEntity): Long {
            val assigned = if (routine.id == 0L) routine.copy(id = nextRoutineId++) else routine
            routines.removeAll { it.id == assigned.id }
            routines.add(assigned)
            routinesFlow.value = routines.toList()
            return assigned.id
        }

        override suspend fun insertRoutineExercises(items: List<RoutineExerciseEntity>) {
            for (item in items) {
                val assigned = if (item.id == 0L) item.copy(id = nextRoutineExerciseId++) else item
                routineExercises.add(assigned)
            }
        }

        override suspend fun deleteRoutine(routineId: Long) {
            routines.removeAll { it.id == routineId }
            routineExercises.removeAll { it.routineId == routineId }
        }

        override suspend fun insertWorkout(workout: WorkoutEntity): Long = 1L
        override suspend fun finishWorkout(workoutId: Long, finishedAt: Long, notes: String) {}
        override suspend fun updateWorkoutExerciseOrder(workoutId: Long, csv: String) {}
        override suspend fun deleteWorkout(workoutId: Long) {}
        override suspend fun insertSet(set: WorkoutSetEntity): Long = 1L
        override suspend fun insertSets(sets: List<WorkoutSetEntity>) {}
        override suspend fun updateSet(set: WorkoutSetEntity) {}
        override suspend fun deleteSet(setId: Long) {}
        override suspend fun deletePendingWarmupSets(workoutId: Long) {}
        override suspend fun getPreviousWorkoutSets(exerciseId: Long, excludeWorkoutId: Long): List<WorkoutSetEntity> = emptyList()

        private val prescriptionsFlow = MutableStateFlow<List<ExercisePrescriptionEntity>>(emptyList())

        override fun observePrescriptions(): Flow<List<ExercisePrescriptionEntity>> = prescriptionsFlow

        override suspend fun upsertPrescription(prescription: ExercisePrescriptionEntity) {
            prescriptionsFlow.value =
                prescriptionsFlow.value.filterNot { it.exerciseId == prescription.exerciseId } + prescription
        }

        override suspend fun deletePrescription(exerciseId: Long) {
            prescriptionsFlow.value = prescriptionsFlow.value.filterNot { it.exerciseId == exerciseId }
        }

        override suspend fun getAllExercisesOnce(): List<ExerciseEntity> = exercises.toList()

        override suspend fun updateExerciseMetadataBySlug(
            slug: String,
            primaryMuscles: String,
            secondaryMuscles: String,
            movementPattern: String,
            alternativeSlugs: String,
            slot: String,
            plane: String,
            length: String,
            unilateral: Boolean,
            resistanceProfile: String,
            technicalLevel: Int,
            contraindications: String
        ) {
            for (i in exercises.indices) {
                val cur = exercises[i]
                if (cur.slug == slug && !cur.isCustom) {
                    exercises[i] = cur.copy(
                        primaryMuscles = primaryMuscles,
                        secondaryMuscles = secondaryMuscles,
                        movementPattern = movementPattern,
                        alternativeSlugs = alternativeSlugs,
                        slot = slot,
                        plane = plane,
                        length = length,
                        unilateral = unilateral,
                        resistanceProfile = resistanceProfile,
                        technicalLevel = technicalLevel,
                        contraindications = contraindications
                    )
                }
            }
        }

        private val substitutionsFlow = MutableStateFlow<List<ExerciseSubstitutionEntity>>(emptyList())

        override fun observeSubstitutions(): Flow<List<ExerciseSubstitutionEntity>> = substitutionsFlow

        override suspend fun insertSubstitution(substitution: ExerciseSubstitutionEntity) {
            substitutionsFlow.value = substitutionsFlow.value + substitution
        }

        override suspend fun setOrderSuggestionDismissedAt(routineId: Long, dismissedAt: Long?) {}

        override suspend fun updateRoutineExerciseSortOrder(routineId: Long, exerciseId: Long, sortOrder: Int) {}

        override suspend fun replaceRoutineExercise(routineId: Long, oldExerciseId: Long, newExerciseId: Long) {}

        override suspend fun getAllRoutinesOnce(): List<RoutineEntity> = routines.toList()
        override suspend fun updateRoutineName(routineId: Long, name: String) {}
        override suspend fun deleteRoutineExercisesForRoutine(routineId: Long) {
            routineExercises.removeAll { it.routineId == routineId }
        }

        override fun observePreferences(): Flow<UserPreferencesEntity?> = prefsFlow
        override suspend fun getPreferencesOnce(): UserPreferencesEntity? = preferences
        override suspend fun upsertPreferences(prefs: UserPreferencesEntity) {
            preferences = prefs
            prefsFlow.value = prefs
        }

        override suspend fun updateLanguage(language: AppLanguage) {
            preferences = preferences?.copy(language = language)
        }

        override suspend fun updateOnboardingCompleted(completed: Boolean) {
            preferences = preferences?.copy(onboardingCompleted = completed)
        }

        override suspend fun updateOpenDaysMask(openDaysMask: Int) {
            preferences = preferences?.copy(openDaysMask = openDaysMask)
        }

        override suspend fun updateActiveRoutineGroupId(groupId: Long?) {
            preferences = preferences?.copy(activeRoutineGroupId = groupId)
        }

        override suspend fun updateDebugDayOffsetDays(offsetDays: Int) {
            preferences = preferences?.copy(debugDayOffsetDays = offsetDays)
        }

        override fun observeRoutineGroupsWithSlots(): Flow<List<RoutineGroupWithSlots>> =
            MutableStateFlow(routineGroups).map { groups ->
                groups.map { g -> RoutineGroupWithSlots(g, routineGroupSlots.filter { it.groupId == g.id }) }
            }

        override suspend fun countRoutineGroups(): Int = routineGroups.size

        override suspend fun insertRoutineGroup(group: RoutineGroupEntity): Long {
            val assigned = if (group.id == 0L) group.copy(id = nextGroupId++) else group
            routineGroups.removeAll { it.id == assigned.id }
            routineGroups.add(assigned)
            return assigned.id
        }

        override suspend fun updateRoutineGroup(group: RoutineGroupEntity) {
            insertRoutineGroup(group)
        }

        override suspend fun insertRoutineGroupSlots(slots: List<RoutineGroupSlotEntity>) {
            for (slot in slots) {
                val assigned = if (slot.id == 0L) slot.copy(id = nextSlotId++) else slot
                routineGroupSlots.add(assigned)
            }
        }

        override suspend fun deleteSlotsForGroup(groupId: Long) {
            routineGroupSlots.removeAll { it.groupId == groupId }
        }

        override suspend fun deleteRoutineGroup(groupId: Long) {
            routineGroups.removeAll { it.id == groupId }
            deleteSlotsForGroup(groupId)
        }

        override fun observeDayOverrides(): Flow<List<DayOverrideEntity>> = MutableStateFlow(emptyList())
        override fun observeDayOverridesInRange(startEpochDay: Long, endEpochDay: Long): Flow<List<DayOverrideEntity>> = MutableStateFlow(emptyList())
        override suspend fun upsertDayOverride(override: DayOverrideEntity) {}
        override suspend fun deleteDayOverride(epochDay: Long) {}
        override fun observeSessionNotes(): Flow<List<SessionNoteEntity>> = MutableStateFlow(emptyList())
        override fun observeNotesForWorkout(workoutId: Long): Flow<List<SessionNoteEntity>> = MutableStateFlow(emptyList())
        override fun observeNotesForDay(epochDay: Long): Flow<List<SessionNoteEntity>> = MutableStateFlow(emptyList())
        override suspend fun upsertSessionNote(note: SessionNoteEntity): Long = 1L
        override suspend fun deleteSessionNote(noteId: Long) {}
        override fun observeGoals(): Flow<List<GoalEntity>> = MutableStateFlow(emptyList())
        override fun observeActiveGoals(): Flow<List<GoalEntity>> = MutableStateFlow(emptyList())
        override suspend fun upsertGoal(goal: GoalEntity): Long = 1L
        override suspend fun setGoalActive(goalId: Long, isActive: Boolean) {}
        override suspend fun deleteGoal(goalId: Long) {}
        override suspend fun getCompletedWorkoutsInRange(startEpochDay: Long, endEpochDay: Long): List<WorkoutEntity> = emptyList()
    }
}
