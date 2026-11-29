package com.gymapp.data

import java.time.LocalDate
import kotlin.math.roundToInt

/**
 * Datos demo del flavor `dev`: 6 semanas de historial falso sobre las rutinas sembradas.
 * La app principal no lo usa; desde Ajustes (sólo dev) se puede regenerar o vaciar.
 */
object DevDemoSeeder {

    private const val DAY_MILLIS = 86_400_000L
    private const val HOUR_MILLIS = 3_600_000L

    /** Deja la app dev como recién instalada: sin historial, rutinas ni grupos (sólo catálogo). */
    suspend fun wipeAll(dao: GymDao) {
        clearTrainingData(dao)
        dao.deleteAllRoutineGroups()
        dao.deleteAllRoutines()
    }

    suspend fun clearTrainingData(dao: GymDao) {
        dao.deleteAllSets()
        dao.deleteAllWorkouts()
        dao.deleteAllSessionNotes()
        dao.deleteAllDayOverrides()
        dao.deleteAllGoals()
        dao.deleteAllPrescriptions()
        dao.deleteAllSubstitutions()
    }

    suspend fun reseed(dao: GymDao) {
        SeedCatalog.seedUserContentIfEmpty(dao)
        clearTrainingData(dao)
        val exercises = dao.getAllExercisesOnce().associateBy { it.slug }
        val routines = dao.getAllRoutinesOnce()
        val itemsByRoutine = dao.getAllRoutineExercisesOnce().groupBy { it.routineId }
        val exercisesById = exercises.values.associateBy { it.id }
        val plan = listOf(1 to "Push", 2 to "Pull", 4 to "Piernas", 5 to "Full Body")
        val baseWeight = mapOf(
            "bench_press" to 60.0, "incline_db_press" to 22.0, "pec_deck" to 50.0,
            "machine_chest_press" to 50.0, "cable_fly" to 15.0,
            "tricep_pushdown" to 25.0, "overhead_rope_triceps" to 20.0, "skullcrusher" to 25.0,
            "cable_lateral_raise" to 10.0, "lateral_raise" to 10.0,
            "barbell_row" to 60.0, "lat_pulldown" to 50.0, "seated_cable_row" to 50.0,
            "db_row" to 30.0, "pull_up" to 0.0, "face_pull" to 20.0,
            "db_bicep_curl" to 14.0, "hammer_curl" to 14.0, "cable_curl" to 20.0,
            "back_squat" to 80.0, "leg_curl" to 40.0, "leg_extension" to 40.0,
            "adductor_machine" to 40.0, "calf_raise" to 60.0
        )
        val today = LocalDate.now()
        for (week in 5 downTo 0) {
            for ((dow, name) in plan) {
                val routine = routines.firstOrNull { it.name == name } ?: continue
                val daysAgo = ((today.dayOfWeek.value - dow + 7) % 7) + week * 7
                if (daysAgo == 0) continue
                val date = today.minusDays(daysAgo.toLong())
                val epochDay = date.toEpochDay()
                val startedAt = epochDay * DAY_MILLIS + 12 * HOUR_MILLIS
                val workoutId = dao.insertWorkout(
                    WorkoutEntity(
                        routineId = routine.id,
                        title = routine.name,
                        startedAt = startedAt,
                        finishedAt = startedAt + 55 * 60_000L,
                        logicalEpochDay = epochDay
                    )
                )
                var setNumber = 0
                val routineItems = itemsByRoutine[routine.id].orEmpty().sortedBy { it.sortOrder }
                routineItems.forEachIndexed { order, item ->
                    val exercise = exercisesById[item.exerciseId] ?: return@forEachIndexed
                    val base = baseWeight[exercise.slug] ?: 20.0
                    val weekBump = when (week) {
                        5 -> 10.0
                        4 -> 7.5
                        3 -> 5.0
                        2 -> 2.5
                        else -> 0.0
                    }
                    val weight = if (base > 0.0) ((base + weekBump) / 2.5).roundToInt() * 2.5 else 0.0
                    var orderMinute = order * 4L
                    val warmup = weight > 0.0 && exercise.slug in setOf("bench_press", "back_squat", "barbell_row")
                    if (warmup) {
                        setNumber++
                        dao.insertSet(
                            WorkoutSetEntity(
                                workoutId = workoutId,
                                exerciseId = exercise.id,
                                setNumber = setNumber,
                                weightKg = ((weight * 0.5) / 2.5).roundToInt() * 2.5,
                                reps = 8,
                                isWarmup = true,
                                setType = SetType.WARMUP.name,
                                isCompleted = true,
                                completedAt = startedAt + orderMinute * 60_000L
                            )
                        )
                        orderMinute++
                    }
                    for (i in 1..3) {
                        setNumber++
                        val reps = 8 + ((week + i) % 4)
                        val rir = if (i == 3 && week % 2 == 0) 0 else 1 + i % 2
                        dao.insertSet(
                            WorkoutSetEntity(
                                workoutId = workoutId,
                                exerciseId = exercise.id,
                                setNumber = setNumber,
                                weightKg = weight,
                                reps = reps,
                                setType = SetType.WORKING.name,
                                isCompleted = true,
                                reachedFailure = rir == 0,
                                rir = rir,
                                completedAt = startedAt + orderMinute * 60_000L
                            )
                        )
                        orderMinute++
                    }
                }
                if (week == 1 && name == "Push") {
                    dao.upsertSessionNote(
                        SessionNoteEntity(
                            workoutId = workoutId,
                            logicalEpochDay = epochDay,
                            tagsCsv = "energia_alta",
                            customText = "Buen día: subí 2.5 kg en banca."
                        )
                    )
                }
            }
        }
        exercises["bench_press"]?.let { bench ->
            dao.upsertGoal(
                GoalEntity(
                    title = "Banca 100 kg",
                    targetScope = GoalTargetScope.EXERCISE,
                    exerciseId = bench.id,
                    goalType = GoalType.RIR_BASED,
                    targetSets = 3,
                    targetRepsMin = 6,
                    targetRepsMax = 8,
                    targetRir = 1,
                    targetWeightKg = 100.0
                )
            )
        }
    }
}