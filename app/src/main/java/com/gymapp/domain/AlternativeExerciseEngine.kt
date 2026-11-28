package com.gymapp.domain

import com.gymapp.data.ExerciseEntity
import com.gymapp.data.MuscleGroup

data class AlternativeCandidate(
    val exercise: ExerciseEntity,
    val score: Int,
    val isExplicitAlternative: Boolean,
    val sharesPrimaryMuscle: Boolean,
    val sameMovementPattern: Boolean,
    val differentEquipment: Boolean,
    val sharedSecondaryMuscles: List<MuscleGroup>,
    val reasonEs: String,
    val reasonEn: String
)

data class AlternativeOptions(
    val autoSuggestions: List<AlternativeCandidate>,
    val manualCatalog: List<ExerciseEntity>
)

object AlternativeExerciseEngine {

    fun rankAlternatives(
        occupiedExercise: ExerciseEntity,
        allExercises: List<ExerciseEntity>,
        alreadyInWorkoutExerciseIds: Set<Long>,
        query: String = "",
        muscleFilter: MuscleGroup? = null,
        maxAutoSuggestions: Int = 6
    ): AlternativeOptions {
        val occupiedPrimary = VolumeCalculator.resolvePrimaryMuscles(occupiedExercise).toSet()
        val occupiedSecondary = occupiedExercise.secondaryMuscleList().toSet()
        val occupiedAltSlugs = occupiedExercise.alternativeSlugList()
        val occupiedEquip = occupiedExercise.equipmentEn.trim().lowercase()

        val autoCandidates = mutableListOf<AlternativeCandidate>()
        for (candidate in allExercises) {
            if (isSameExercise(candidate, occupiedExercise)) continue
            if (candidate.id != 0L && candidate.id in alreadyInWorkoutExerciseIds) continue

            val explicitIdx = if (candidate.slug.isNotBlank()) occupiedAltSlugs.indexOf(candidate.slug) else -1
            val isExplicit = explicitIdx >= 0
            val candidatePrimary = VolumeCalculator.resolvePrimaryMuscles(candidate).toSet()
            val candidateSecondary = candidate.secondaryMuscleList().toSet()

            val primaryOverlap = occupiedPrimary.intersect(candidatePrimary)
            val secondaryOverlap = occupiedSecondary.intersect(candidateSecondary)

            // Relevance gate: avoid unrelated exercises unless explicitly linked or sharing worked muscles.
            if (!isExplicit && primaryOverlap.isEmpty() && secondaryOverlap.isEmpty()) continue

            val samePattern = occupiedExercise.movementPattern.isNotBlank() &&
                occupiedExercise.movementPattern.equals(candidate.movementPattern, ignoreCase = true)
            val candidateEquip = candidate.equipmentEn.trim().lowercase()
            val differentEquip = occupiedEquip.isNotEmpty() &&
                candidateEquip.isNotEmpty() &&
                occupiedEquip != candidateEquip

            var score = 0
            if (isExplicit) score += 50 + (occupiedAltSlugs.size - explicitIdx).coerceAtLeast(0)
            score += 30 * primaryOverlap.size
            if (samePattern) score += 15
            if (differentEquip) score += 10
            score += 5 * secondaryOverlap.size

            val reasonsEs = mutableListOf<String>()
            val reasonsEn = mutableListOf<String>()
            if (isExplicit) {
                reasonsEs.add("Alternativa recomendada")
                reasonsEn.add("Recommended alternative")
            }
            if (primaryOverlap.isNotEmpty()) {
                reasonsEs.add("Mismo músculo principal")
                reasonsEn.add("Same primary muscle")
            } else if (secondaryOverlap.isNotEmpty()) {
                reasonsEs.add("Trabaja músculo secundario")
                reasonsEn.add("Shares secondary muscle")
            }
            if (differentEquip) {
                reasonsEs.add("Otro equipo")
                reasonsEn.add("Different equipment")
            }

            autoCandidates.add(
                AlternativeCandidate(
                    exercise = candidate,
                    score = score,
                    isExplicitAlternative = isExplicit,
                    sharesPrimaryMuscle = primaryOverlap.isNotEmpty(),
                    sameMovementPattern = samePattern,
                    differentEquipment = differentEquip,
                    sharedSecondaryMuscles = secondaryOverlap.toList(),
                    reasonEs = reasonsEs.joinToString(" • "),
                    reasonEn = reasonsEn.joinToString(" • ")
                )
            )
        }

        val autoSuggestions = autoCandidates
            .sortedWith(
                compareByDescending<AlternativeCandidate> { it.score }
                    .thenByDescending { it.isExplicitAlternative }
                    .thenByDescending { it.sharesPrimaryMuscle }
                    .thenBy { it.exercise.id }
                    .thenBy { it.exercise.slug }
            )
            .take(maxAutoSuggestions.coerceAtLeast(0))

        val manualCatalog = allExercises
            .asSequence()
            .filter { !isSameExercise(it, occupiedExercise) }
            .filter { ex ->
                muscleFilter == null ||
                    muscleFilter in VolumeCalculator.resolvePrimaryMuscles(ex) ||
                    muscleFilter in ex.secondaryMuscleList()
            }
            .filter { it.matchesQuery(query) }
            .sortedWith(
                compareBy<ExerciseEntity>(
                    { if (it.id != 0L && it.id in alreadyInWorkoutExerciseIds) 1 else 0 },
                    { it.nameEs.lowercase() },
                    { it.id }
                )
            )
            .toList()

        return AlternativeOptions(
            autoSuggestions = autoSuggestions,
            manualCatalog = manualCatalog
        )
    }

    private fun isSameExercise(a: ExerciseEntity, b: ExerciseEntity): Boolean =
        a === b || (a.id != 0L && a.id == b.id) || (a.slug.isNotBlank() && a.slug == b.slug)
}
