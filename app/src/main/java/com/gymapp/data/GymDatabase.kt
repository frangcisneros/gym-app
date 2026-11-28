package com.gymapp.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

// shortcut: exportSchema disabled and destructive migration enabled for MVP iteration; enable schema export and explicit Migration before production release.
@Database(
    entities = [
        ExerciseEntity::class,
        RoutineEntity::class,
        RoutineExerciseEntity::class,
        WorkoutEntity::class,
        WorkoutSetEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class GymDatabase : RoomDatabase() {
    abstract fun gymDao(): GymDao

    suspend fun seedIfEmpty() {
        val dao = gymDao()
        if (dao.countExercises() > 0) return

        val exercises = listOf(
            // Chest / Pecho (5)
            ex(
                "bench_press", "Bench Press (Barbell)", "Press de Banca (Barra)",
                "Chest", "Pecho", "Barbell", "Barra",
                "Retract scapulae, lower bar to mid-chest with 45° elbows, press up smoothly.",
                "Retraé escápulas, bajá la barra al pecho medio con codos a 45° y empujá controlado."
            ),
            ex(
                "incline_db_press", "Incline Dumbbell Press", "Press Inclinado con Mancuernas",
                "Chest", "Pecho", "Dumbbell", "Mancuernas",
                "Bench at 30–45°, lower dumbbells beside upper chest, press without locking out.",
                "Banco a 30–45°, bajá las mancuernas al pecho alto y empujá sin bloquear codos."
            ),
            ex(
                "cable_fly", "Cable Fly", "Cruces en Polea",
                "Chest", "Pecho", "Cable", "Polea",
                "Step forward with slight elbow bend, bring handles together at chest height.",
                "Dá un paso al frente con codos semiflexionados y juntá las manos al frente del pecho."
            ),
            ex(
                "push_up", "Push Up", "Flexiones de Brazos",
                "Chest", "Pecho", "Bodyweight", "Peso corporal",
                "Keep body in a straight plank line, lower chest near floor, push back up.",
                "Mantené el cuerpo en plancha recta, bajá el pecho cerca del suelo y empujá firme."
            ),
            ex(
                "chest_dips", "Chest Dips", "Fondos en Paralelas",
                "Chest", "Pecho", "Bodyweight", "Peso corporal",
                "Lean torso slightly forward, lower until elbows reach 90°, press up.",
                "Incliná el torso levemente adelante, bajá hasta 90° de codo y subí controlado."
            ),

            // Back / Espalda (6)
            ex(
                "deadlift", "Deadlift (Barbell)", "Peso Muerto (Barra)",
                "Back", "Espalda", "Barbell", "Barra",
                "Brace core, keep bar close to shins, drive floor away and lock hips at top.",
                "Activá el core, barra pegada a las tibias, empujá el piso y extendé caderas arriba."
            ),
            ex(
                "barbell_row", "Barbell Row", "Remo con Barra",
                "Back", "Espalda", "Barbell", "Barra",
                "Hinge hips ~45°, pull bar toward lower ribs, squeeze shoulder blades.",
                "Incliná el torso ~45°, llevá la barra hacia el ombligo/costillas y juntá escápulas."
            ),
            ex(
                "lat_pulldown", "Lat Pulldown", "Jalón al Pecho",
                "Back", "Espalda", "Cable", "Polea",
                "Wide grip, pull bar to upper chest driving elbows down and back.",
                "Agarre ancho, tirá la barra hacia el pecho alto llevando codos abajo y atrás."
            ),
            ex(
                "pull_up", "Pull Up", "Dominadas",
                "Back", "Espalda", "Bodyweight", "Peso corporal",
                "Start from dead hang, pull chest toward bar without swinging.",
                "Arrancá colgado con brazos extendidos y subí el pecho hacia la barra sin balanceo."
            ),
            ex(
                "seated_cable_row", "Seated Cable Row", "Remo Sentado en Polea",
                "Back", "Espalda", "Cable", "Polea",
                "Keep spine tall, pull handle to waist and pause briefly at peak contraction.",
                "Espalda recta, tirá el agarre hacia la cintura y sostené un segundo atrás."
            ),
            ex(
                "db_row", "One-Arm Dumbbell Row", "Remo a Un Brazo (Mancuerna)",
                "Back", "Espalda", "Dumbbell", "Mancuerna",
                "Support one hand on bench, row dumbbell toward hip keeping torso flat.",
                "Apoyá una mano en el banco y llevá la mancuerna hacia la cadera con espalda firme."
            ),

            // Legs / Piernas (6) + Calf Raise
            ex(
                "back_squat", "Squat (Barbell)", "Sentadilla (Barra)",
                "Legs", "Piernas", "Barbell", "Barra",
                "Brace core, break at hips and knees to parallel or below, drive up through mid-foot.",
                "Activá el core, bajá rompiendo el paralelo y subí empujando fuerte con todo el pie."
            ),
            ex(
                "romanian_deadlift", "Romanian Deadlift", "Peso Muerto Rumano",
                "Legs", "Piernas", "Barbell", "Barra",
                "Soft knees, push hips straight back until hamstrings stretch, snap hips forward.",
                "Rodillas semiflexionadas, llevá la cadera atrás sintiendo isquios y volvé arriba."
            ),
            ex(
                "leg_press", "Leg Press", "Prensa de Piernas",
                "Legs", "Piernas", "Machine", "Máquina",
                "Lower sled with control without lifting lower back off pad, press smoothly.",
                "Bajá la plataforma controlado sin despegar la zona lumbar del respaldo y empujá."
            ),
            ex(
                "bulgarian_split_squat", "Bulgarian Split Squat", "Sentadilla Búlgara",
                "Legs", "Piernas", "Dumbbell", "Mancuernas",
                "Rear foot elevated on bench, drop back knee down while keeping front shin stable.",
                "Pie trasero en el banco, bajá la rodilla de atrás manteniendo estable la pierna delantera."
            ),
            ex(
                "leg_extension", "Leg Extension", "Extensión de Cuádriceps",
                "Legs", "Piernas", "Machine", "Máquina",
                "Extend knees smoothly to full contraction, lower slowly without letting stack slam.",
                "Extendé las rodillas hasta contraer cuádriceps y bajá lento sin soltar la carga."
            ),
            ex(
                "leg_curl", "Leg Curl", "Curl Femoral Tumbado",
                "Legs", "Piernas", "Machine", "Máquina",
                "Keep hips pressed into bench, curl pad toward glutes and control the return.",
                "Mantené la cadera pegada al banco, flexioná hacia glúteos y bajá controlado."
            ),
            ex(
                "calf_raise", "Standing Calf Raise", "Elevación de Gemelos",
                "Legs", "Piernas", "Dumbbell", "Mancuernas",
                "Pause at full stretch at bottom, rise high onto balls of feet and squeeze.",
                "Pausá abajo estirando el talón, subí bien alto en punta de pie y contraé."
            ),

            // Glutes / Glúteos (2)
            ex(
                "hip_thrust", "Barbell Hip Thrust", "Empuje de Cadera (Hip Thrust)",
                "Glutes", "Glúteos", "Barbell", "Barra",
                "Upper back on bench, drive through heels until torso is horizontal, squeeze glutes.",
                "Escápulas apoyadas en el banco, empujá desde los talones y contraé glúteos arriba."
            ),
            ex(
                "walking_lunge", "Dumbbell Lunges", "Zancadas con Mancuernas",
                "Glutes", "Glúteos", "Dumbbell", "Mancuernas",
                "Step forward with upright torso, lower both knees to ~90°, push back up.",
                "Paso largo al frente con torso erguido, bajá a ~90° y empujá con la pierna delantera."
            ),

            // Shoulders / Hombros (4)
            ex(
                "overhead_press", "Overhead Press (Barbell)", "Press Militar (Barra)",
                "Shoulders", "Hombros", "Barbell", "Barra",
                "Squeeze glutes and core, press bar overhead in a straight line past your face.",
                "Apretá glúteos y abdomen, empujá la barra vertical sobre la cabeza."
            ),
            ex(
                "db_shoulder_press", "Seated Dumbbell Shoulder Press", "Press de Hombros (Mancuernas)",
                "Shoulders", "Hombros", "Dumbbell", "Mancuernas",
                "Press dumbbells overhead from ear level, lower under control.",
                "Empujá las mancuernas desde la altura de las orejas hacia arriba con control."
            ),
            ex(
                "lateral_raise", "Lateral Raise (Dumbbell)", "Vuelos Laterales (Mancuernas)",
                "Shoulders", "Hombros", "Dumbbell", "Mancuernas",
                "Lead with elbows out to shoulder height with soft bend, avoid shrugging.",
                "Elevá los brazos hacia los costados hasta la altura del hombro sin encoger trapecios."
            ),
            ex(
                "face_pull", "Face Pull", "Face Pull en Polea",
                "Shoulders", "Hombros", "Cable", "Polea",
                "Pull rope toward forehead separating hands and rotating thumbs back.",
                "Tirá la soga hacia la frente abriendo las manos y rotando pulgares hacia atrás."
            ),

            // Arms / Brazos (5)
            ex(
                "db_bicep_curl", "Bicep Curl (Dumbbell)", "Curl de Bíceps (Mancuernas)",
                "Arms", "Brazos", "Dumbbell", "Mancuernas",
                "Keep elbows pinned at sides, curl dumbbells up without swinging torso.",
                "Codos pegados al torso, subí las mancuernas sin balancear la espalda."
            ),
            ex(
                "barbell_curl", "Barbell Curl", "Curl de Bíceps (Barra)",
                "Arms", "Brazos", "Barbell", "Barra",
                "Shoulder-width underhand grip, curl bar smoothly and lower slowly.",
                "Agarre supino al ancho de hombros, subí la barra firme y bajá controlado."
            ),
            ex(
                "hammer_curl", "Hammer Curl", "Curl Martillo",
                "Arms", "Brazos", "Dumbbell", "Mancuernas",
                "Neutral palms facing each other, curl dumbbells keeping wrists straight.",
                "Palmas enfrentadas (agarre neutro), subí manteniendo las muñecas firmes."
            ),
            ex(
                "tricep_pushdown", "Tricep Rope Pushdown", "Extensión de Tríceps en Polea",
                "Arms", "Brazos", "Cable", "Polea",
                "Keep upper arms locked to ribs, extend elbows down and spread rope at bottom.",
                "Codos fijos junto al cuerpo, extendé hacia abajo abriendo la soga al final."
            ),
            ex(
                "skullcrusher", "Skullcrusher (EZ/Barbell)", "Press Francés (Barra)",
                "Arms", "Brazos", "Barbell", "Barra",
                "Lower bar behind forehead by bending elbows only, extend triceps back up.",
                "Bajá la barra detrás de la frente flexionando solo los codos y extendé arriba."
            ),

            // Core / Abdomen (3)
            ex(
                "plank", "Plank", "Plancha Abdominal",
                "Core", "Abdomen", "Bodyweight", "Peso corporal",
                "Elbows under shoulders, brace abs and glutes keeping hips level.",
                "Codos bajo los hombros, contraé abdomen y glúteos manteniendo la cadera alineada."
            ),
            ex(
                "hanging_leg_raise", "Hanging Leg Raise", "Elevación de Piernas Colgado",
                "Core", "Abdomen", "Bodyweight", "Peso corporal",
                "Curl pelvis upward lifting legs above hip height without momentum.",
                "Subí las piernas enrollando la pelvis hacia arriba sin balancearte."
            ),
            ex(
                "cable_crunch", "Kneeling Cable Crunch", "Crunch Abdominal en Polea",
                "Core", "Abdomen", "Cable", "Polea",
                "Hold rope by forehead, flex spine downward crunching ribs toward pelvis.",
                "Sosteniendo la soga junto a la frente, flexioná el torso llevando costillas a la pelvis."
            )
        )

        val ids = dao.insertExercises(exercises)
        val idBySlug = exercises.mapIndexed { idx, item -> item.slug to ids[idx] }.toMap()

        val pushId = dao.insertRoutine(RoutineEntity(name = "Push Day"))
        dao.insertRoutineExercises(
            listOf("bench_press", "overhead_press", "incline_db_press", "lateral_raise", "tricep_pushdown")
                .mapIndexedNotNull { idx, slug ->
                    idBySlug[slug]?.let { RoutineExerciseEntity(routineId = pushId, exerciseId = it, sortOrder = idx, defaultSets = 3) }
                }
        )

        val pullId = dao.insertRoutine(RoutineEntity(name = "Pull Day"))
        dao.insertRoutineExercises(
            listOf("barbell_row", "lat_pulldown", "seated_cable_row", "face_pull", "db_bicep_curl")
                .mapIndexedNotNull { idx, slug ->
                    idBySlug[slug]?.let { RoutineExerciseEntity(routineId = pullId, exerciseId = it, sortOrder = idx, defaultSets = 3) }
                }
        )

        val legId = dao.insertRoutine(RoutineEntity(name = "Leg Day"))
        dao.insertRoutineExercises(
            listOf("back_squat", "romanian_deadlift", "leg_press", "hip_thrust", "calf_raise")
                .mapIndexedNotNull { idx, slug ->
                    idBySlug[slug]?.let { RoutineExerciseEntity(routineId = legId, exerciseId = it, sortOrder = idx, defaultSets = 3) }
                }
        )
    }

    private fun ex(
        slug: String,
        nameEn: String,
        nameEs: String,
        muscleEn: String,
        muscleEs: String,
        equipEn: String,
        equipEs: String,
        instrEn: String,
        instrEs: String
    ) = ExerciseEntity(
        slug = slug,
        nameEn = nameEn,
        nameEs = nameEs,
        muscleGroupEn = muscleEn,
        muscleGroupEs = muscleEs,
        equipmentEn = equipEn,
        equipmentEs = equipEs,
        instructionsEn = instrEn,
        instructionsEs = instrEs,
        gifAsset = "$slug.gif"
    )

    companion object {
        @Volatile
        private var instance: GymDatabase? = null

        fun getInstance(context: Context): GymDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    GymDatabase::class.java,
                    "gymapp.db"
                )
                    .fallbackToDestructiveMigration(true)
                    .build()
                    .also { instance = it }
            }
    }
}
