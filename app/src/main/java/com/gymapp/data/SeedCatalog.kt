package com.gymapp.data

import androidx.room.withTransaction
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.text.Normalizer

object SeedCatalog {

    const val DEFAULT_GROUP_NAME = "Push / Pull / Legs (3 días)"

    private val seedMutex = Mutex()

    fun builtInExercises(): List<ExerciseEntity> = listOf(
        // Chest / Pecho (5)
        ex(
            "bench_press", "Bench Press (Barbell)", "Press de Banca (Barra)",
            "Chest", "Pecho", "Barbell", "Barra",
            "Retract scapulae, lower bar to mid-chest with 45° elbows, press up smoothly.",
            "Retraé escápulas, bajá la barra al pecho medio con codos a 45° y empujá controlado.",
            primaryMuscles = "CHEST",
            secondaryMuscles = "TRICEPS,SHOULDERS",
            movementPattern = "COMPOUND",
            alternativeSlugs = "incline_db_press,push_up,chest_dips"
        ),
        ex(
            "incline_db_press", "Incline Dumbbell Press", "Press Inclinado con Mancuernas",
            "Chest", "Pecho", "Dumbbell", "Mancuernas",
            "Bench at 30–45°, lower dumbbells beside upper chest, press without locking out.",
            "Banco a 30–45°, bajá las mancuernas al pecho alto y empujá sin bloquear codos.",
            primaryMuscles = "CHEST",
            secondaryMuscles = "SHOULDERS,TRICEPS",
            movementPattern = "COMPOUND",
            alternativeSlugs = "bench_press,push_up,cable_fly"
        ),
        ex(
            "cable_fly", "Cable Fly", "Cruces en Polea",
            "Chest", "Pecho", "Cable", "Polea",
            "Step forward with slight elbow bend, bring handles together at chest height.",
            "Dá un paso al frente con codos semiflexionados y juntá las manos al frente del pecho.",
            primaryMuscles = "CHEST",
            secondaryMuscles = "SHOULDERS",
            movementPattern = "ISOLATION",
            alternativeSlugs = "incline_db_press,push_up,chest_dips"
        ),
        ex(
            "push_up", "Push Up", "Flexiones de Brazos",
            "Chest", "Pecho", "Bodyweight", "Peso corporal",
            "Keep body in a straight plank line, lower chest near floor, push back up.",
            "Mantené el cuerpo en plancha recta, bajá el pecho cerca del suelo y empujá firme.",
            primaryMuscles = "CHEST",
            secondaryMuscles = "TRICEPS,SHOULDERS,CORE",
            movementPattern = "COMPOUND",
            alternativeSlugs = "bench_press,incline_db_press,chest_dips"
        ),
        ex(
            "chest_dips", "Chest Dips", "Fondos en Paralelas",
            "Chest", "Pecho", "Bodyweight", "Peso corporal",
            "Lean torso slightly forward, lower until elbows reach 90°, press up.",
            "Incliná el torso levemente adelante, bajá hasta 90° de codo y subí controlado.",
            primaryMuscles = "CHEST",
            secondaryMuscles = "TRICEPS,SHOULDERS",
            movementPattern = "COMPOUND",
            alternativeSlugs = "bench_press,push_up,tricep_pushdown"
        ),

        // Back / Espalda (6)
        ex(
            "deadlift", "Deadlift (Barbell)", "Peso Muerto (Barra)",
            "Back", "Espalda", "Barbell", "Barra",
            "Brace core, keep bar close to shins, drive floor away and lock hips at top.",
            "Activá el core, barra pegada a las tibias, empujá el piso y extendé caderas arriba.",
            primaryMuscles = "BACK,HAMSTRINGS",
            secondaryMuscles = "GLUTES,CORE",
            movementPattern = "COMPOUND",
            alternativeSlugs = "romanian_deadlift,barbell_row,hip_thrust"
        ),
        ex(
            "barbell_row", "Barbell Row", "Remo con Barra",
            "Back", "Espalda", "Barbell", "Barra",
            "Hinge hips ~45°, pull bar toward lower ribs, squeeze shoulder blades.",
            "Incliná el torso ~45°, llevá la barra hacia el ombligo/costillas y juntá escápulas.",
            primaryMuscles = "BACK",
            secondaryMuscles = "BICEPS,SHOULDERS",
            movementPattern = "COMPOUND",
            alternativeSlugs = "db_row,seated_cable_row,lat_pulldown"
        ),
        ex(
            "lat_pulldown", "Lat Pulldown", "Jalón al Pecho",
            "Back", "Espalda", "Cable", "Polea",
            "Wide grip, pull bar to upper chest driving elbows down and back.",
            "Agarre ancho, tirá la barra hacia el pecho alto llevando codos abajo y atrás.",
            primaryMuscles = "BACK",
            secondaryMuscles = "BICEPS",
            movementPattern = "COMPOUND",
            alternativeSlugs = "pull_up,seated_cable_row,db_row"
        ),
        ex(
            "pull_up", "Pull Up", "Dominadas",
            "Back", "Espalda", "Bodyweight", "Peso corporal",
            "Start from dead hang, pull chest toward bar without swinging.",
            "Arrancá colgado con brazos extendidos y subí el pecho hacia la barra sin balanceo.",
            primaryMuscles = "BACK",
            secondaryMuscles = "BICEPS,CORE",
            movementPattern = "COMPOUND",
            alternativeSlugs = "lat_pulldown,barbell_row,seated_cable_row"
        ),
        ex(
            "seated_cable_row", "Seated Cable Row", "Remo Sentado en Polea",
            "Back", "Espalda", "Cable", "Polea",
            "Keep spine tall, pull handle to waist and pause briefly at peak contraction.",
            "Espalda recta, tirá el agarre hacia la cintura y sostené un segundo atrás.",
            primaryMuscles = "BACK",
            secondaryMuscles = "BICEPS,SHOULDERS",
            movementPattern = "COMPOUND",
            alternativeSlugs = "barbell_row,db_row,lat_pulldown"
        ),
        ex(
            "db_row", "One-Arm Dumbbell Row", "Remo a Un Brazo (Mancuerna)",
            "Back", "Espalda", "Dumbbell", "Mancuerna",
            "Support one hand on bench, row dumbbell toward hip keeping torso flat.",
            "Apoyá una mano en el banco y llevá la mancuerna hacia la cadera con espalda firme.",
            primaryMuscles = "BACK",
            secondaryMuscles = "BICEPS,SHOULDERS",
            movementPattern = "COMPOUND",
            alternativeSlugs = "barbell_row,seated_cable_row,pull_up"
        ),

        // Legs / Piernas (7)
        ex(
            "back_squat", "Squat (Barbell)", "Sentadilla (Barra)",
            "Legs", "Piernas", "Barbell", "Barra",
            "Brace core, break at hips and knees to parallel or below, drive up through mid-foot.",
            "Activá el core, bajá rompiendo el paralelo y subí empujando fuerte con todo el pie.",
            primaryMuscles = "QUADS,GLUTES",
            secondaryMuscles = "HAMSTRINGS,CORE",
            movementPattern = "COMPOUND",
            alternativeSlugs = "leg_press,bulgarian_split_squat,walking_lunge"
        ),
        ex(
            "romanian_deadlift", "Romanian Deadlift", "Peso Muerto Rumano",
            "Legs", "Piernas", "Barbell", "Barra",
            "Soft knees, push hips straight back until hamstrings stretch, snap hips forward.",
            "Rodillas semiflexionadas, llevá la cadera atrás sintiendo isquios y volvé arriba.",
            primaryMuscles = "HAMSTRINGS,GLUTES",
            secondaryMuscles = "BACK",
            movementPattern = "COMPOUND",
            alternativeSlugs = "leg_curl,deadlift,hip_thrust"
        ),
        ex(
            "leg_press", "Leg Press", "Prensa de Piernas",
            "Legs", "Piernas", "Machine", "Máquina",
            "Lower sled with control without lifting lower back off pad, press smoothly.",
            "Bajá la plataforma controlado sin despegar la zona lumbar del respaldo y empujá.",
            primaryMuscles = "QUADS",
            secondaryMuscles = "GLUTES,HAMSTRINGS",
            movementPattern = "COMPOUND",
            alternativeSlugs = "back_squat,bulgarian_split_squat,leg_extension"
        ),
        ex(
            "bulgarian_split_squat", "Bulgarian Split Squat", "Sentadilla Búlgara",
            "Legs", "Piernas", "Dumbbell", "Mancuernas",
            "Rear foot elevated on bench, drop back knee down while keeping front shin stable.",
            "Pie trasero en el banco, bajá la rodilla de atrás manteniendo estable la pierna delantera.",
            primaryMuscles = "QUADS,GLUTES",
            secondaryMuscles = "HAMSTRINGS,CORE",
            movementPattern = "COMPOUND",
            alternativeSlugs = "walking_lunge,leg_press,back_squat"
        ),
        ex(
            "leg_extension", "Leg Extension", "Extensión de Cuádriceps",
            "Legs", "Piernas", "Machine", "Máquina",
            "Extend knees smoothly to full contraction, lower slowly without letting stack slam.",
            "Extendé las rodillas hasta contraer cuádriceps y bajá lento sin soltar la carga.",
            primaryMuscles = "QUADS",
            secondaryMuscles = "",
            movementPattern = "ISOLATION",
            alternativeSlugs = "bulgarian_split_squat,leg_press,walking_lunge"
        ),
        ex(
            "leg_curl", "Leg Curl", "Curl Femoral Tumbado",
            "Legs", "Piernas", "Machine", "Máquina",
            "Keep hips pressed into bench, curl pad toward glutes and control the return.",
            "Mantené la cadera pegada al banco, flexioná hacia glúteos y bajá controlado.",
            primaryMuscles = "HAMSTRINGS",
            secondaryMuscles = "CALVES",
            movementPattern = "ISOLATION",
            alternativeSlugs = "romanian_deadlift,deadlift,hip_thrust"
        ),
        ex(
            "calf_raise", "Standing Calf Raise", "Elevación de Gemelos",
            "Legs", "Piernas", "Dumbbell", "Mancuernas",
            "Pause at full stretch at bottom, rise high onto balls of feet and squeeze.",
            "Pausá abajo estirando el talón, subí bien alto en punta de pie y contraé.",
            primaryMuscles = "CALVES",
            secondaryMuscles = "",
            movementPattern = "ISOLATION",
            alternativeSlugs = "leg_press,walking_lunge,back_squat"
        ),

        // Glutes / Glúteos (2)
        ex(
            "hip_thrust", "Barbell Hip Thrust", "Empuje de Cadera (Hip Thrust)",
            "Glutes", "Glúteos", "Barbell", "Barra",
            "Upper back on bench, drive through heels until torso is horizontal, squeeze glutes.",
            "Escápulas apoyadas en el banco, empujá desde los talones y contraé glúteos arriba.",
            primaryMuscles = "GLUTES",
            secondaryMuscles = "HAMSTRINGS,CORE",
            movementPattern = "COMPOUND",
            alternativeSlugs = "romanian_deadlift,bulgarian_split_squat,walking_lunge"
        ),
        ex(
            "walking_lunge", "Dumbbell Lunges", "Zancadas con Mancuernas",
            "Glutes", "Glúteos", "Dumbbell", "Mancuernas",
            "Step forward with upright torso, lower both knees to ~90°, push back up.",
            "Paso largo al frente con torso erguido, bajá a ~90° y empujá con la pierna delantera.",
            primaryMuscles = "GLUTES,QUADS",
            secondaryMuscles = "HAMSTRINGS,CALVES,CORE",
            movementPattern = "COMPOUND",
            alternativeSlugs = "bulgarian_split_squat,leg_press,hip_thrust"
        ),

        // Shoulders / Hombros (4)
        ex(
            "overhead_press", "Overhead Press (Barbell)", "Press Militar (Barra)",
            "Shoulders", "Hombros", "Barbell", "Barra",
            "Squeeze glutes and core, press bar overhead in a straight line past your face.",
            "Apretá glúteos y abdomen, empujá la barra vertical sobre la cabeza.",
            primaryMuscles = "SHOULDERS",
            secondaryMuscles = "TRICEPS,CORE",
            movementPattern = "COMPOUND",
            alternativeSlugs = "db_shoulder_press,lateral_raise,incline_db_press"
        ),
        ex(
            "db_shoulder_press", "Seated Dumbbell Shoulder Press", "Press de Hombros (Mancuernas)",
            "Shoulders", "Hombros", "Dumbbell", "Mancuernas",
            "Press dumbbells overhead from ear level, lower under control.",
            "Empujá las mancuernas desde la altura de las orejas hacia arriba con control.",
            primaryMuscles = "SHOULDERS",
            secondaryMuscles = "TRICEPS",
            movementPattern = "COMPOUND",
            alternativeSlugs = "overhead_press,lateral_raise,incline_db_press"
        ),
        ex(
            "lateral_raise", "Lateral Raise (Dumbbell)", "Vuelos Laterales (Mancuernas)",
            "Shoulders", "Hombros", "Dumbbell", "Mancuernas",
            "Lead with elbows out to shoulder height with soft bend, avoid shrugging.",
            "Elevá los brazos hacia los costados hasta la altura del hombro sin encoger trapecios.",
            primaryMuscles = "SHOULDERS",
            secondaryMuscles = "",
            movementPattern = "ISOLATION",
            alternativeSlugs = "db_shoulder_press,face_pull,overhead_press"
        ),
        ex(
            "face_pull", "Face Pull", "Face Pull en Polea",
            "Shoulders", "Hombros", "Cable", "Polea",
            "Pull rope toward forehead separating hands and rotating thumbs back.",
            "Tirá la soga hacia la frente abriendo las manos y rotando pulgares hacia atrás.",
            primaryMuscles = "SHOULDERS",
            secondaryMuscles = "BACK",
            movementPattern = "ISOLATION",
            alternativeSlugs = "lateral_raise,seated_cable_row,db_shoulder_press"
        ),

        // Arms / Brazos (5)
        ex(
            "db_bicep_curl", "Bicep Curl (Dumbbell)", "Curl de Bíceps (Mancuernas)",
            "Arms", "Brazos", "Dumbbell", "Mancuernas",
            "Keep elbows pinned at sides, curl dumbbells up without swinging torso.",
            "Codos pegados al torso, subí las mancuernas sin balancear la espalda.",
            primaryMuscles = "BICEPS",
            secondaryMuscles = "",
            movementPattern = "ISOLATION",
            alternativeSlugs = "barbell_curl,hammer_curl,pull_up"
        ),
        ex(
            "barbell_curl", "Barbell Curl", "Curl de Bíceps (Barra)",
            "Arms", "Brazos", "Barbell", "Barra",
            "Shoulder-width underhand grip, curl bar smoothly and lower slowly.",
            "Agarre supino al ancho de hombros, subí la barra firme y bajá controlado.",
            primaryMuscles = "BICEPS",
            secondaryMuscles = "",
            movementPattern = "ISOLATION",
            alternativeSlugs = "db_bicep_curl,hammer_curl,lat_pulldown"
        ),
        ex(
            "hammer_curl", "Hammer Curl", "Curl Martillo",
            "Arms", "Brazos", "Dumbbell", "Mancuernas",
            "Neutral palms facing each other, curl dumbbells keeping wrists straight.",
            "Palmas enfrentadas (agarre neutro), subí manteniendo las muñecas firmes.",
            primaryMuscles = "BICEPS",
            secondaryMuscles = "",
            movementPattern = "ISOLATION",
            alternativeSlugs = "db_bicep_curl,barbell_curl,db_row"
        ),
        ex(
            "tricep_pushdown", "Tricep Rope Pushdown", "Extensión de Tríceps en Polea",
            "Arms", "Brazos", "Cable", "Polea",
            "Keep upper arms locked to ribs, extend elbows down and spread rope at bottom.",
            "Codos fijos junto al cuerpo, extendé hacia abajo abriendo la soga al final.",
            primaryMuscles = "TRICEPS",
            secondaryMuscles = "",
            movementPattern = "ISOLATION",
            alternativeSlugs = "skullcrusher,chest_dips,bench_press"
        ),
        ex(
            "skullcrusher", "Skullcrusher (EZ/Barbell)", "Press Francés (Barra)",
            "Arms", "Brazos", "Barbell", "Barra",
            "Lower bar behind forehead by bending elbows only, extend triceps back up.",
            "Bajá la barra detrás de la frente flexionando solo los codos y extendé arriba.",
            primaryMuscles = "TRICEPS",
            secondaryMuscles = "",
            movementPattern = "ISOLATION",
            alternativeSlugs = "tricep_pushdown,chest_dips,incline_db_press"
        ),

        // Core / Abdomen (3)
        ex(
            "plank", "Plank", "Plancha Abdominal",
            "Core", "Abdomen", "Bodyweight", "Peso corporal",
            "Elbows under shoulders, brace abs and glutes keeping hips level.",
            "Codos bajo los hombros, contraé abdomen y glúteos manteniendo la cadera alineada.",
            primaryMuscles = "CORE",
            secondaryMuscles = "SHOULDERS,GLUTES",
            movementPattern = "ISOLATION",
            alternativeSlugs = "hanging_leg_raise,cable_crunch,push_up"
        ),
        ex(
            "hanging_leg_raise", "Hanging Leg Raise", "Elevación de Piernas Colgado",
            "Core", "Abdomen", "Bodyweight", "Peso corporal",
            "Curl pelvis upward lifting legs above hip height without momentum.",
            "Subí las piernas enrollando la pelvis hacia arriba sin balancearte.",
            primaryMuscles = "CORE",
            secondaryMuscles = "",
            movementPattern = "ISOLATION",
            alternativeSlugs = "cable_crunch,plank"
        ),
        ex(
            "cable_crunch", "Kneeling Cable Crunch", "Crunch Abdominal en Polea",
            "Core", "Abdomen", "Cable", "Polea",
            "Hold rope by forehead, flex spine downward crunching ribs toward pelvis.",
            "Sosteniendo la soga junto a la frente, flexioná el torso llevando costillas a la pelvis.",
            primaryMuscles = "CORE",
            secondaryMuscles = "",
            movementPattern = "ISOLATION",
            alternativeSlugs = "hanging_leg_raise,plank"
        ),
        // Ejercicios agregados para las rutinas del usuario (2026-11-29)
        ex(
            "pec_deck", "Pec Deck Machine", "Aperturas en Máquina (Pec Deck)",
            "Chest", "Pecho", "Machine", "Máquina",
            "Sit tall with elbows slightly bent, bring pads together squeezing the chest.",
            "Sentado con codos semiflexionados, juntá las almohadillas apretando el pecho.",
            primaryMuscles = "CHEST",
            secondaryMuscles = "SHOULDERS",
            movementPattern = "ISOLATION",
            alternativeSlugs = "cable_fly,incline_db_press"
        ),
        ex(
            "machine_chest_press", "Machine Chest Press", "Press de Pecho en Máquina",
            "Chest", "Pecho", "Machine", "Máquina",
            "Press handles forward without locking elbows, keep shoulder blades retracted.",
            "Empujá las manijas sin bloquear los codos, manteniendo las escápulas retraídas.",
            primaryMuscles = "CHEST",
            secondaryMuscles = "TRICEPS,SHOULDERS",
            movementPattern = "COMPOUND",
            alternativeSlugs = "bench_press,push_up,pec_deck"
        ),
        ex(
            "cable_lateral_raise", "Cable Lateral Raise", "Elevaciones Laterales en Polea",
            "Shoulders", "Hombros", "Cable", "Polea",
            "Raise the handle to shoulder height leading with the elbow, no swinging.",
            "Subí la manija hasta la altura del hombro guiando con el codo, sin balancearte.",
            primaryMuscles = "SHOULDERS",
            secondaryMuscles = "",
            movementPattern = "ISOLATION",
            alternativeSlugs = "lateral_raise,face_pull"
        ),
        ex(
            "overhead_rope_triceps", "Overhead Rope Triceps Extension", "Extensión de Tríceps sobre la Cabeza (Soga)",
            "Triceps", "Tríceps", "Cable", "Polea",
            "Face away from the stack, extend the rope overhead keeping elbows close to the head.",
            "De espaldas a la polea, extendé la soga sobre la cabeza con codos cerca de la cabeza.",
            primaryMuscles = "TRICEPS",
            secondaryMuscles = "SHOULDERS",
            movementPattern = "ISOLATION",
            alternativeSlugs = "skullcrusher,tricep_pushdown"
        ),
        ex(
            "cable_curl", "Cable Biceps Curl", "Curl de Bíceps en Polea",
            "Biceps", "Bíceps", "Cable", "Polea",
            "Curl the bar up with elbows pinned to the sides, lower under control.",
            "Flexioná la barra con codos pegados al torso y bajá controlado.",
            primaryMuscles = "BICEPS",
            secondaryMuscles = "",
            movementPattern = "ISOLATION",
            alternativeSlugs = "db_bicep_curl,hammer_curl"
        ),
        ex(
            "adductor_machine", "Adductor Machine", "Aductor en Máquina",
            "Adductors", "Aductores", "Machine", "Máquina",
            "Sit with pads on inner thighs, squeeze legs together then open slowly.",
            "Sentate con las almohadillas en la cara interna de los muslos, cerrá las piernas y abrí lento.",
            primaryMuscles = "ADDUCTORS",
            secondaryMuscles = "GLUTES",
            movementPattern = "ISOLATION",
            alternativeSlugs = "leg_press,walking_lunge"
        ),
        ex(
            "incline_barbell_press", "Incline Barbell Press", "Press Inclinado (Barra)",
            "Chest", "Pecho", "Barbell", "Barra",
            "Bench at 30–45°, lower bar to upper chest with controlled elbows, press up.",
            "Banco a 30–45°, bajá la barra al pecho alto con codos controlados y empujá.",
            primaryMuscles = "CHEST",
            secondaryMuscles = "SHOULDERS,TRICEPS",
            movementPattern = "COMPOUND",
            alternativeSlugs = "incline_db_press,bench_press,machine_chest_press"
        ),
        ex(
            "t_bar_row", "T-Bar Row", "Remo T",
            "Back", "Espalda", "Machine", "Máquina",
            "Brace chest or hinge hips, pull handles toward lower chest squeezing shoulder blades.",
            "Afirmá el pecho o incliná el torso, tirá los agarres al pecho bajo y juntá escápulas.",
            primaryMuscles = "BACK",
            secondaryMuscles = "BICEPS,SHOULDERS",
            movementPattern = "COMPOUND",
            alternativeSlugs = "barbell_row,seated_cable_row,chest_supported_db_row"
        ),
        ex(
            "chest_supported_db_row", "Chest-Supported Dumbbell Row", "Remo Pecho Apoyado (Mancuernas)",
            "Back", "Espalda", "Dumbbell", "Mancuernas",
            "Lie prone on an incline bench, row dumbbells toward hips keeping chest planted.",
            "Apoyá el pecho en banco inclinado y llevá las mancuernas hacia la cadera sin despegar el torso.",
            primaryMuscles = "BACK",
            secondaryMuscles = "BICEPS,SHOULDERS",
            movementPattern = "COMPOUND",
            alternativeSlugs = "db_row,t_bar_row,seated_cable_row"
        ),
        ex(
            "cable_pullover", "Straight-Arm Cable Pullover", "Pullover en Polea",
            "Back", "Espalda", "Cable", "Polea",
            "Hinge slightly at hips with soft elbows, sweep bar down to thighs using lats.",
            "Incliná apenas el torso con codos semiflexionados y bajá la barra hasta los muslos con dorsales.",
            primaryMuscles = "BACK",
            secondaryMuscles = "CORE",
            movementPattern = "ISOLATION",
            alternativeSlugs = "lat_pulldown,pull_up,seated_cable_row"
        ),
        ex(
            "ab_wheel_rollout", "Ab Wheel Rollout", "Rueda Abdominal",
            "Core", "Abdomen", "Bodyweight", "Peso corporal",
            "Kneel bracing core, roll wheel forward without arching lower back, pull back with abs.",
            "Arrodillado con core firme, rodá adelante sin quebrar la cintura y volvé contrayendo el abdomen.",
            primaryMuscles = "CORE",
            secondaryMuscles = "SHOULDERS,BACK",
            movementPattern = "COMPOUND",
            alternativeSlugs = "plank,hanging_leg_raise,cable_crunch"
        )
    )

    suspend fun ensureMetadataAndDefaults(database: GymDatabase) {
        ensureMetadataAndDefaults(database.gymDao()) { block ->
            database.withTransaction { block() }
        }
    }

    suspend fun ensureMetadataAndDefaults(
        dao: GymDao,
        runInTransaction: suspend (suspend () -> Unit) -> Unit = { it() }
    ) {
        seedMutex.withLock {
            runInTransaction {
                val builtIn = builtInExercises()
                val existingExercises = dao.getAllExercisesOnce()

                if (existingExercises.isEmpty()) {
                    val ids = dao.insertExercises(builtIn)
                    val idBySlug = builtIn.mapIndexed { idx, item -> item.slug to ids[idx] }.toMap()
                    if (dao.getAllRoutinesOnce().isEmpty()) {
                        seedUserRoutines(dao, idBySlug)
                    }
                } else {
                    val existingBySlug = existingExercises.associateBy { it.slug }
                    val customPool = existingExercises.filter { it.isCustom }.toMutableList()
                    val missingBuiltIns = mutableListOf<ExerciseEntity>()
                    for (spec in builtIn) {
                        val current = existingBySlug[spec.slug]
                        if (current == null) {
                            val customMatch = findMatchingCustom(spec, customPool)
                            if (customMatch != null) {
                                customPool.remove(customMatch)
                                dao.updateExercise(spec.copy(id = customMatch.id))
                            } else {
                                missingBuiltIns.add(spec)
                            }
                        } else if (!current.isCustom && (
                                current.primaryMuscles != spec.primaryMuscles ||
                                    current.secondaryMuscles != spec.secondaryMuscles ||
                                    current.movementPattern != spec.movementPattern ||
                                    current.alternativeSlugs != spec.alternativeSlugs ||
                                    current.slot != spec.slot ||
                                    current.plane != spec.plane ||
                                    current.length != spec.length ||
                                    current.unilateral != spec.unilateral ||
                                    current.resistanceProfile != spec.resistanceProfile ||
                                    current.technicalLevel != spec.technicalLevel ||
                                    current.contraindications != spec.contraindications
                                )
                        ) {
                            dao.updateExerciseMetadataBySlug(
                                slug = spec.slug,
                                primaryMuscles = spec.primaryMuscles,
                                secondaryMuscles = spec.secondaryMuscles,
                                movementPattern = spec.movementPattern,
                                alternativeSlugs = spec.alternativeSlugs,
                                slot = spec.slot,
                                plane = spec.plane,
                                length = spec.length,
                                unilateral = spec.unilateral,
                                resistanceProfile = spec.resistanceProfile,
                                technicalLevel = spec.technicalLevel,
                                contraindications = spec.contraindications
                            )
                        }
                    }
                    if (missingBuiltIns.isNotEmpty()) {
                        dao.insertExercises(missingBuiltIns)
                    }
                    if (dao.getAllRoutinesOnce().isEmpty()) {
                        val refreshedBySlug = dao.getAllExercisesOnce().associate { it.slug to it.id }
                        seedUserRoutines(dao, refreshedBySlug)
                    }
                }

                val defaultGroupId = seedGroupsIfEmpty(dao)

                val existingPrefs = dao.getPreferencesOnce()
                if (existingPrefs == null) {
                    dao.upsertPreferences(
                        UserPreferencesEntity(
                            id = 1,
                            language = defaultAppLanguage(),
                            onboardingCompleted = false,
                            openDaysMask = UserPreferencesEntity.DEFAULT_OPEN_DAYS_MASK,
                            activeRoutineGroupId = defaultGroupId,
                            debugDayOffsetDays = 0
                        )
                    )
                } else if (existingPrefs.activeRoutineGroupId == null && defaultGroupId != null) {
                    dao.updateActiveRoutineGroupId(defaultGroupId)
                }
            }
        }
    }

    private suspend fun seedGroupsIfEmpty(dao: GymDao): Long? {
        if (dao.countRoutineGroups() != 0) return null
        val routines = dao.getAllRoutinesOnce()
        val byName = routines.associateBy { it.name }
        val fourDay = listOf("Push", "Pull", "Piernas", "Full Body").mapNotNull { byName[it] }
        val fiveDay = listOf("Push", "Pull", "Piernas", "Push B", "Pull B").mapNotNull { byName[it] }
        if (fourDay.size >= 3) {
            val fourId = seedGroup(
                dao, "Semana 4 días",
                "Lunes Push · Martes Pull · Jueves Piernas · Viernes Full Body",
                listOf(1, 2, 4, 5), fourDay
            )
            if (fiveDay.size >= 5) {
                seedGroup(
                    dao, "Semana 5 días",
                    "Push · Pull · Piernas · Push B · Pull B",
                    listOf(1, 2, 3, 4, 5), fiveDay
                )
            }
            return fourId
        }
        // Compatibilidad con instalaciones viejas (Push Day / Pull Day / Leg Day).
        val push = byName["Push Day"]
        val pull = byName["Pull Day"]
        val leg = byName["Leg Day"]
        val hasAnyStarter = push != null || pull != null || leg != null
        val assigned = if (hasAnyStarter) {
            listOfNotNull(push?.let { 1 to it }, pull?.let { 3 to it }, leg?.let { 5 to it })
        } else {
            listOf(1, 3, 5).zip(routines.take(3))
        }
        if (assigned.isEmpty()) return null
        val groupName = if (hasAnyStarter) DEFAULT_GROUP_NAME else {
            val days = assigned.size
            "Plan semanal ($days ${if (days == 1) "día" else "días"})"
        }
        val description = if (hasAnyStarter) {
            "Lunes Push, Miércoles Pull, Viernes Leg"
        } else {
            assigned.joinToString(", ") { (dayIso, routine) -> "Día $dayIso ${routine.name}" }
        }
        return seedGroup(dao, groupName, description, assigned.map { it.first }, assigned.map { it.second })
    }

    private suspend fun seedGroup(
        dao: GymDao,
        name: String,
        description: String,
        days: List<Int>,
        routines: List<RoutineEntity>
    ): Long {
        val groupId = dao.insertRoutineGroup(
            RoutineGroupEntity(name = name, description = description, targetDaysPerWeek = days.size)
        )
        val byDay = days.zip(routines).toMap()
        dao.insertRoutineGroupSlots(
            (1..7).map { day ->
                RoutineGroupSlotEntity(groupId = groupId, dayOfWeekIso = day, routineId = byDay[day]?.id)
            }
        )
        return groupId
    }

    /**
     * Rutinas del usuario (pedido 2026-11-29): Push/Pull/Piernas/Full Body y variantes B para la
     * semana de 5 días. El orden de los slugs es el orden de la sesión.
     */
    private suspend fun seedUserRoutines(dao: GymDao, idBySlug: Map<String, Long>) {
        val definitions = listOf(
            "Push" to listOf(
                "bench_press", "tricep_pushdown", "cable_lateral_raise",
                "incline_db_press", "overhead_rope_triceps", "pec_deck"
            ),
            "Pull" to listOf(
                "barbell_row", "lat_pulldown", "seated_cable_row", "db_bicep_curl", "hammer_curl"
            ),
            "Piernas" to listOf(
                "back_squat", "leg_curl", "leg_extension", "adductor_machine", "calf_raise"
            ),
            "Full Body" to listOf(
                "incline_db_press", "lat_pulldown", "tricep_pushdown", "db_bicep_curl",
                "machine_chest_press", "seated_cable_row", "hammer_curl",
                "overhead_rope_triceps", "lateral_raise"
            ),
            "Push B" to listOf(
                "machine_chest_press", "bench_press", "cable_fly",
                "overhead_rope_triceps", "skullcrusher", "lateral_raise"
            ),
            "Pull B" to listOf(
                "db_row", "pull_up", "seated_cable_row", "cable_curl", "hammer_curl", "face_pull"
            )
        )
        for ((name, slugs) in definitions) {
            val routineId = dao.insertRoutine(RoutineEntity(name = name))
            dao.insertRoutineExercises(
                slugs.mapIndexedNotNull { idx, slug ->
                    idBySlug[slug]?.let {
                        RoutineExerciseEntity(
                            routineId = routineId,
                            exerciseId = it,
                            sortOrder = idx,
                            defaultSets = 3,
                            restSeconds = 90,
                            targetRir = 1
                        )
                    }
                }
            )
        }
    }

    /** Slot de patrón/ángulo por slug (WP11a). Un ejercicio custom puede no tener slot. */
    private val SLOT_BY_SLUG = mapOf(
        "bench_press" to MovementSlot.PUSH_H,
        "incline_db_press" to MovementSlot.PUSH_H_INC,
        "cable_fly" to MovementSlot.PUSH_H,
        "push_up" to MovementSlot.PUSH_H,
        "chest_dips" to MovementSlot.PUSH_V,
        "deadlift" to MovementSlot.HIP_HINGE,
        "barbell_row" to MovementSlot.PULL_H,
        "lat_pulldown" to MovementSlot.PULL_V,
        "pull_up" to MovementSlot.PULL_V,
        "seated_cable_row" to MovementSlot.PULL_H,
        "db_row" to MovementSlot.PULL_H,
        "back_squat" to MovementSlot.KNEE_PUSH,
        "romanian_deadlift" to MovementSlot.HIP_HINGE,
        "leg_press" to MovementSlot.KNEE_PUSH,
        "bulgarian_split_squat" to MovementSlot.KNEE_PUSH,
        "leg_extension" to MovementSlot.KNEE_EXT,
        "leg_curl" to MovementSlot.KNEE_FLEX,
        "calf_raise" to MovementSlot.PLANTARFLEX,
        "hip_thrust" to MovementSlot.HIP_EXT,
        "walking_lunge" to MovementSlot.KNEE_PUSH,
        "overhead_press" to MovementSlot.PUSH_V,
        "db_shoulder_press" to MovementSlot.PUSH_V,
        "lateral_raise" to MovementSlot.SH_ABD,
        "face_pull" to MovementSlot.SH_HABD,
        "db_bicep_curl" to MovementSlot.ELBOW_FLEX_SUP,
        "barbell_curl" to MovementSlot.ELBOW_FLEX_SUP,
        "hammer_curl" to MovementSlot.ELBOW_FLEX_NEU,
        "tricep_pushdown" to MovementSlot.ELBOW_EXT_PUSH,
        "skullcrusher" to MovementSlot.ELBOW_EXT_OVER,
        "plank" to MovementSlot.CORE_EXT,
        "hanging_leg_raise" to MovementSlot.CORE_FLEX,
        "cable_crunch" to MovementSlot.CORE_FLEX,
        "pec_deck" to MovementSlot.PUSH_H,
        "machine_chest_press" to MovementSlot.PUSH_H,
        "cable_lateral_raise" to MovementSlot.SH_ABD,
        "overhead_rope_triceps" to MovementSlot.ELBOW_EXT_OVER,
        "cable_curl" to MovementSlot.ELBOW_FLEX_SUP,
        "adductor_machine" to MovementSlot.HIP_ADD,
        "incline_barbell_press" to MovementSlot.PUSH_H_INC,
        "t_bar_row" to MovementSlot.PULL_H,
        "chest_supported_db_row" to MovementSlot.PULL_H,
        "cable_pullover" to MovementSlot.SH_EXT,
        "ab_wheel_rollout" to MovementSlot.CORE_EXT
    )

    private data class ExtraMeta(
        val length: String = "MEDIUM",
        val unilateral: Boolean = false,
        val profile: String = "BELL",
        val level: Int = 1,
        val contraindications: String = ""
    )

    /** Plano por slot (WP11b). */
    private val PLANE_BY_SLOT = mapOf(
        MovementSlot.PUSH_H to "HORIZONTAL",
        MovementSlot.PUSH_H_INC to "HORIZONTAL",
        MovementSlot.PUSH_V to "VERTICAL",
        MovementSlot.PULL_V to "VERTICAL",
        MovementSlot.PULL_H to "HORIZONTAL",
        MovementSlot.SH_EXT to "SAGITTAL",
        MovementSlot.SH_ABD to "FRONTAL",
        MovementSlot.SH_HABD to "TRANSVERSE",
        MovementSlot.ELBOW_FLEX_SUP to "SAGITTAL",
        MovementSlot.ELBOW_FLEX_NEU to "SAGITTAL",
        MovementSlot.ELBOW_EXT_OVER to "SAGITTAL",
        MovementSlot.ELBOW_EXT_PUSH to "SAGITTAL",
        MovementSlot.KNEE_PUSH to "SAGITTAL",
        MovementSlot.KNEE_EXT to "SAGITTAL",
        MovementSlot.HIP_HINGE to "SAGITTAL",
        MovementSlot.HIP_EXT to "SAGITTAL",
        MovementSlot.KNEE_FLEX to "SAGITTAL",
        MovementSlot.HIP_ADD to "FRONTAL",
        MovementSlot.PLANTARFLEX to "SAGITTAL",
        MovementSlot.CORE_EXT to "SAGITTAL",
        MovementSlot.CORE_FLEX to "SAGITTAL",
        MovementSlot.CORE_ROT to "TRANSVERSE"
    )

    /** Longitud del estímulo, unilateralidad, perfil, nivel y contraindicaciones [X] del doc 03. */
    private val EXTRA_BY_SLUG = mapOf(
        "deadlift" to ExtraMeta(length = "LONG", level = 3, contraindications = "lower_back"),
        "romanian_deadlift" to ExtraMeta(length = "LONG", level = 2, contraindications = "lower_back"),
        "back_squat" to ExtraMeta(length = "LONG", profile = "ASCENDING", level = 3, contraindications = "knee,lower_back"),
        "bulgarian_split_squat" to ExtraMeta(unilateral = true, level = 3, contraindications = "knee"),
        "walking_lunge" to ExtraMeta(length = "LONG", unilateral = true, level = 2, contraindications = "knee"),
        "leg_press" to ExtraMeta(length = "LONG", profile = "ASCENDING"),
        "lat_pulldown" to ExtraMeta(length = "LONG"),
        "pull_up" to ExtraMeta(length = "LONG", level = 3, contraindications = "shoulder"),
        "db_row" to ExtraMeta(unilateral = true),
        "cable_fly" to ExtraMeta(length = "SHORT", profile = "DESCENDING"),
        "lateral_raise" to ExtraMeta(length = "SHORT", profile = "DESCENDING"),
        "face_pull" to ExtraMeta(length = "SHORT", profile = "DESCENDING"),
        "leg_extension" to ExtraMeta(length = "SHORT", profile = "DESCENDING", contraindications = "knee"),
        "leg_curl" to ExtraMeta(length = "SHORT", profile = "DESCENDING"),
        "calf_raise" to ExtraMeta(length = "SHORT"),
        "skullcrusher" to ExtraMeta(length = "SHORT", level = 2, contraindications = "elbow"),
        "tricep_pushdown" to ExtraMeta(length = "SHORT"),
        "cable_crunch" to ExtraMeta(length = "SHORT"),
        "hanging_leg_raise" to ExtraMeta(length = "SHORT", level = 2, contraindications = "shoulder"),
        "bench_press" to ExtraMeta(level = 2),
        "incline_db_press" to ExtraMeta(level = 2),
        "overhead_press" to ExtraMeta(level = 3, contraindications = "shoulder"),
        "db_shoulder_press" to ExtraMeta(level = 2, contraindications = "shoulder"),
        "barbell_row" to ExtraMeta(level = 2, contraindications = "lower_back"),
        "hip_thrust" to ExtraMeta(level = 2),
        "chest_dips" to ExtraMeta(level = 2, contraindications = "shoulder"),
        "hammer_curl" to ExtraMeta(length = "SHORT"),
        "db_bicep_curl" to ExtraMeta(length = "SHORT"),
        "barbell_curl" to ExtraMeta(length = "SHORT"),
        "pec_deck" to ExtraMeta(length = "SHORT", profile = "DESCENDING"),
        "machine_chest_press" to ExtraMeta(),
        "cable_lateral_raise" to ExtraMeta(length = "SHORT", profile = "DESCENDING"),
        "overhead_rope_triceps" to ExtraMeta(length = "SHORT", level = 2, contraindications = "elbow"),
        "cable_curl" to ExtraMeta(length = "SHORT"),
        "adductor_machine" to ExtraMeta(length = "SHORT"),
        "incline_barbell_press" to ExtraMeta(level = 2),
        "cable_pullover" to ExtraMeta(length = "LONG"),
        "ab_wheel_rollout" to ExtraMeta(length = "LONG", level = 2, contraindications = "lower_back")
    )

    private fun findMatchingCustom(spec: ExerciseEntity, customPool: List<ExerciseEntity>): ExerciseEntity? {
        val specNames = setOf(normalizeName(spec.nameEs), normalizeName(spec.nameEn)).filter { it.isNotEmpty() }
        val candidates = customPool.filter { custom ->
            normalizeName(custom.nameEs) in specNames || normalizeName(custom.nameEn) in specNames
        }
        if (candidates.size <= 1) return candidates.firstOrNull()
        val specEquips = setOf(normalizeName(spec.equipmentEs), normalizeName(spec.equipmentEn))
        return candidates.firstOrNull {
            normalizeName(it.equipmentEs) in specEquips || normalizeName(it.equipmentEn) in specEquips
        } ?: candidates.first()
    }

    private fun normalizeName(raw: String): String {
        val noAccents = Normalizer.normalize(raw, Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")
        return noAccents.lowercase()
            .replace(Regex("\\([^)]*\\)"), " ")
            .replace(Regex("\\b(en|con)\\s+(polea|maquina|barra|mancuernas?)\\b"), " ")
            .replace(Regex("[^a-z0-9]+"), " ")
            .trim()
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
        instrEs: String,
        primaryMuscles: String,
        secondaryMuscles: String,
        movementPattern: String,
        alternativeSlugs: String
    ): ExerciseEntity {
        val slotEnum = SLOT_BY_SLUG[slug]
        val extra = EXTRA_BY_SLUG[slug] ?: ExtraMeta()
        return ExerciseEntity(
        slug = slug,
        nameEn = nameEn,
        nameEs = nameEs,
        muscleGroupEn = muscleEn,
        muscleGroupEs = muscleEs,
        equipmentEn = equipEn,
        equipmentEs = equipEs,
        instructionsEn = instrEn,
        instructionsEs = instrEs,
        gifAsset = "$slug.gif",
        primaryMuscles = primaryMuscles,
        secondaryMuscles = secondaryMuscles,
        movementPattern = movementPattern,
        alternativeSlugs = alternativeSlugs,
        slot = slotEnum?.name.orEmpty(),
        plane = slotEnum?.let { PLANE_BY_SLOT[it] }.orEmpty(),
        length = extra.length,
        unilateral = extra.unilateral,
        resistanceProfile = extra.profile,
        technicalLevel = extra.level,
        contraindications = extra.contraindications
        )
    }
}
