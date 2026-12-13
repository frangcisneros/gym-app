package com.gymapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Feedback
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.gymapp.data.AppLanguage
import com.gymapp.data.ExerciseEntity
import com.gymapp.data.MuscleGroup
import com.gymapp.data.OverrideType
import com.gymapp.data.UserPreferencesEntity
import com.gymapp.data.WorkoutWithSets
import com.gymapp.domain.RecoveryOption
import com.gymapp.domain.ScheduleStatus
import com.gymapp.domain.VolumeCalculator
import com.gymapp.domain.VolumeStatus
import com.gymapp.domain.WorkoutMath
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    initialLanguage: AppLanguage,
    initialOpenDaysMask: Int,
    onFinish: (AppLanguage, Int) -> Unit
) {
    var selectedLang by remember { mutableStateOf(initialLanguage) }
    var openMask by remember { mutableStateOf(initialOpenDaysMask) }
    val isEs = selectedLang == AppLanguage.ES
    val dayLabelsEs = listOf("Lun", "Mar", "Mié", "Jue", "Vie", "Sáb", "Dom")
    val dayLabelsEn = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = if (isEs) "Bienvenido a Gym App" else "Welcome to Gym App",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = if (isEs) "100% offline, rápida y sin recopilación de datos." else "100% offline, fast, and zero data collection.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(24.dp))

        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = if (isEs) "Idioma" else "Language",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilterChip(
                        selected = selectedLang == AppLanguage.ES,
                        onClick = { selectedLang = AppLanguage.ES },
                        label = { Text("Español") }
                    )
                    FilterChip(
                        selected = selectedLang == AppLanguage.EN,
                        onClick = { selectedLang = AppLanguage.EN },
                        label = { Text("English") }
                    )
                }

                Text(
                    text = if (isEs) "¿Qué días abre tu gimnasio?" else "Which days is your gym open?",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    (1..7).forEach { day ->
                        val bit = 1 shl (day - 1)
                        val isOpen = (openMask and bit) != 0
                        FilterChip(
                            selected = isOpen,
                            onClick = {
                                openMask = if (isOpen) (openMask and bit.inv()) else (openMask or bit)
                            },
                            label = { Text(if (isEs) dayLabelsEs[day - 1] else dayLabelsEn[day - 1]) }
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(24.dp))
        Button(
            onClick = {
                val safeMask = if (openMask == 0) UserPreferencesEntity.DEFAULT_OPEN_DAYS_MASK else openMask
                onFinish(selectedLang, safeMask)
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
        ) {
            Text(if (isEs) "Comenzar" else "Get Started", fontWeight = FontWeight.SemiBold)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MainPanelScreen(
    state: GymUiState,
    elapsedSeconds: Long,
    viewModel: GymViewModel,
    onNavigate: (AppDestination) -> Unit
) {
    val lang = state.language
    val isEs = lang == AppLanguage.ES
    val eval = state.scheduleEvaluation
    val todayEpoch = state.logicalToday.toEpochDay()
    val routinesById = remember(state.routines) { state.routines.associateBy { it.routine.id } }
    val suggestedRoutine = eval?.suggestedRoutineId?.let { routinesById[it] }
        ?: state.routines.firstOrNull()
    val dateFormatter = remember(lang) {
        DateTimeFormatter.ofPattern("EEEE d MMM", if (isEs) Locale("es", "AR") else Locale.ENGLISH)
    }
    var showFeedback by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Primary Hero Card: Today's Routine & Adaptive Schedule
        item {
            ElevatedCard(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                )
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = state.logicalToday.format(dateFormatter).replaceFirstChar { it.uppercase() },
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = if (isEs) "Rutina de Hoy" else "Today's Routine",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { showFeedback = true }) {
                                Icon(
                                    imageVector = Icons.Default.Feedback,
                                    contentDescription = if (isEs) "Enviar comentarios" else "Send feedback",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            if (eval != null) {
                                val statusLabel = when (eval.status) {
                                    ScheduleStatus.ON_TRACK -> if (isEs) "Al día" else "On track"
                                    ScheduleStatus.RECOVERABLE_WITHOUT_REST -> if (isEs) "Recuperable" else "Recoverable"
                                    ScheduleStatus.IMPOSSIBLE_NO_OPEN_DAYS -> if (isEs) "Sin días" else "No open days"
                                    ScheduleStatus.REST_DAY -> if (isEs) "Descanso" else "Rest day"
                                    ScheduleStatus.GYM_CLOSED_TODAY -> if (isEs) "Gym cerrado" else "Gym closed"
                                    ScheduleStatus.NO_ACTIVE_GROUP -> if (isEs) "Sin grupo" else "No group"
                                }
                                AssistChip(onClick = { onNavigate(AppDestination.ROUTINES) }, label = { Text(statusLabel) })
                            }
                        }
                    }

                    if (eval != null) {
                        Text(
                            text = eval.summary(lang),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (state.activeWorkout != null) {
                        Button(
                            onClick = { onNavigate(AppDestination.ACTIVE_WORKOUT) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                if (isEs) {
                                    "Continuar (${WorkoutMath.formatDuration(elapsedSeconds)})"
                                } else {
                                    "Resume (${WorkoutMath.formatDuration(elapsedSeconds)})"
                                }
                            )
                        }
                    } else if (suggestedRoutine != null) {
                        Text(
                            text = "${suggestedRoutine.routine.name} • ${suggestedRoutine.exercises.size} " +
                                (if (isEs) "ejercicios" else "exercises"),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    viewModel.startRoutine(suggestedRoutine.routine.id)
                                    onNavigate(AppDestination.ACTIVE_WORKOUT)
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text(if (isEs) "Iniciar" else "Start")
                            }
                            OutlinedButton(
                                onClick = {
                                    viewModel.startEmptyWorkout()
                                    onNavigate(AppDestination.ACTIVE_WORKOUT)
                                }
                            ) {
                                Text(if (isEs) "Libre" else "Quick")
                            }
                        }
                    } else {
                        Button(
                            onClick = {
                                viewModel.startEmptyWorkout()
                                onNavigate(AppDestination.ACTIVE_WORKOUT)
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(if (isEs) "Iniciar Entreno Libre" else "Start Quick Workout")
                        }
                    }

                    // Manual schedule controls
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        TextButton(
                            onClick = {
                                if (eval?.todayOverride?.overrideType == OverrideType.REST_MANUAL) {
                                    viewModel.clearDayOverride(todayEpoch)
                                } else {
                                    viewModel.setDayOverride(todayEpoch, OverrideType.REST_MANUAL)
                                }
                            }
                        ) {
                            Text(
                                if (eval?.todayOverride?.overrideType == OverrideType.REST_MANUAL) {
                                    if (isEs) "Quitar descanso" else "Clear rest"
                                } else {
                                    if (isEs) "Marcar descanso" else "Mark rest day"
                                }
                            )
                        }
                        if (eval?.suggestedFallbackGroupId != null) {
                            TextButton(
                                onClick = { viewModel.setActiveRoutineGroup(eval.suggestedFallbackGroupId) }
                            ) {
                                Text(if (isEs) "Cambiar a grupo sugerido" else "Switch to fallback group")
                            }
                        } else {
                            TextButton(onClick = { onNavigate(AppDestination.ROUTINE_BUILDER) }) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (isEs) "Crear rutina" else "New routine")
                            }
                        }
                    }
                }
            }
        }

        // Card 1.5: Rutinas y Agenda (grupos, semana y rutinas en una sola pantalla)
        item {
            val activeGroup = state.routineGroups.firstOrNull {
                it.group.id == state.preferences.activeRoutineGroupId
            } ?: state.routineGroups.firstOrNull()
            val dayInitials = if (isEs) listOf("L", "M", "X", "J", "V", "S", "D") else listOf("M", "T", "W", "T", "F", "S", "S")

            ElevatedCard(
                onClick = { onNavigate(AppDestination.ROUTINES) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.CalendarMonth, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (isEs) "Rutinas y Agenda" else "Routines & Schedule",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = "${state.routines.size} " + (if (isEs) "rutinas" else "routines"),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = if (activeGroup != null) {
                            val c = eval?.completedWorkoutsThisWeekCount ?: 0
                            val p = eval?.plannedSessionsThisWeekCount ?: activeGroup.slots.count { it.routineId != null }
                            if (isEs) "Grupo activo: ${activeGroup.group.name} ($c/$p esta semana)" else "Active: ${activeGroup.group.name} ($c/$p this week)"
                        } else {
                            if (isEs) "Configurá grupos semanales y días que abre tu gym" else "Set up weekly splits and gym open days"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        (1..7).forEach { day ->
                            val isOpen = state.preferences.isGymOpenOn(day)
                            val isToday = state.logicalToday.dayOfWeek.value == day
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            isToday -> MaterialTheme.colorScheme.primary
                                            isOpen -> MaterialTheme.colorScheme.secondaryContainer
                                            else -> MaterialTheme.colorScheme.surfaceVariant
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = dayInitials[day - 1],
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isToday) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                    if (state.routineGroups.size > 1) {
                        Text(
                            text = if (isEs) "Semana / grupo activo" else "Week / active group",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            state.routineGroups.forEach { group ->
                                FilterChip(
                                    selected = group.group.id == activeGroup?.group?.id,
                                    onClick = { viewModel.setActiveRoutineGroup(group.group.id) },
                                    label = { Text(group.group.name) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Card 3: History, Volume & Weight Charts
        item {
            val totalSessions = state.completedWorkouts.size
            val lastWorkout = state.completedWorkouts.firstOrNull()
            ElevatedCard(
                onClick = { onNavigate(AppDestination.HISTORY) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.ShowChart, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (isEs) "Historial, Volumen y Gráficos" else "History, Volume & Charts",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = if (lastWorkout != null) {
                            val vol = WorkoutMath.totalVolumeKg(lastWorkout.sets)
                            if (isEs) {
                                "$totalSessions sesiones • Última: ${lastWorkout.workout.title} (${WorkoutMath.formatWeight(vol)} kg)"
                            } else {
                                "$totalSessions sessions • Last: ${lastWorkout.workout.title} (${WorkoutMath.formatWeight(vol)} kg)"
                            }
                        } else {
                            if (isEs) "Mirá tu evolución de pesos, PRs y volumen por músculo" else "Track weight charts, PRs and muscle volume"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Card 3.5: Monthly Report
        item {
            MonthlyReportCard(
                completedWorkouts = state.completedWorkouts,
                exerciseMap = state.exerciseMap,
                logicalToday = state.logicalToday,
                lang = lang
            )
        }

        // Card 4: Goals & Rich Notes
        item {
            val activeGoalsCount = state.goals.count { it.isActive }
            val todayNotesCount = state.sessionNotes.count { it.logicalEpochDay == todayEpoch }
            ElevatedCard(
                onClick = { onNavigate(AppDestination.GOALS_NOTES) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Flag, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (isEs) "Objetivos y Notas del Día" else "Goals & Daily Notes",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = if (isEs) {
                            "$activeGoalsCount objetivos activos • $todayNotesCount notas de hoy"
                        } else {
                            "$activeGoalsCount active goals • $todayNotesCount notes today"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Card 5: Volumen semanal por músculo (WP8)
        if (state.weeklyVolumeAdvice.isNotEmpty()) {
            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = if (isEs) "Volumen semanal" else "Weekly volume",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (isEs) {
                                "Series por músculo en los últimos 7 días (directas y sinergistas)"
                            } else {
                                "Sets per muscle in the last 7 days (direct and synergist)"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        state.weeklyVolumeAdvice.take(6).forEach { advice ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(advice.muscle, style = MaterialTheme.typography.bodySmall)
                                Text(
                                    text = WorkoutMath.formatWeight(advice.directSets) + " dir · " +
                                        WorkoutMath.formatWeight(advice.fractionalSets) + " sin",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (advice.status == VolumeStatus.HIGH) {
                                        GymColors.DangerRed
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }
                        state.weeklyVolumeAdvice.firstOrNull { it.status != VolumeStatus.OK }?.let { advice ->
                            Text(
                                text = advice.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Card 6: sugerencia de descarga (WP8)
        if (state.deloadSuggested && !state.preferences.deloadPending) {
            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = if (isEs) "¿Semana de descarga?" else "Deload week?",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (isEs) {
                                "Venís de sesiones estancadas o con volumen acumulado. Podés hacer la próxima sesión con la mitad de las series manteniendo la carga."
                            } else {
                                "Stalled sessions or accumulated volume. You can run the next session with half the sets keeping the load."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(onClick = { viewModel.setDeloadPending(true) }) {
                            Text(if (isEs) "Aplicar a la próxima sesión" else "Apply to next session")
                        }
                    }
                }
            }
        }
    }

    if (showFeedback) {
        val usageStats = "workouts=${state.completedWorkouts.size},routines=${state.routines.size},goals=${state.goals.size}"
        FeedbackDialog(isEs = isEs, usageStats = usageStats, onDismiss = { showFeedback = false })
    }

    var showMissedOptions by remember { mutableStateOf(false) }
    if (state.missedPromptVisible) {
        if (!showMissedOptions) {
            AlertDialog(
                onDismissRequest = { viewModel.dismissMissedPrompt() },
                title = { Text(if (isEs) "Sesión salteada" else "Missed session") },
                text = {
                    val names = state.missedRoutineInfos.joinToString(", ") { it.name }
                    Text(
                        if (isEs) {
                            "Te quedó pendiente: $names. ¿No fuiste o te olvidaste de cargarla?"
                        } else {
                            "Pending: $names. Didn't go or forgot to log it?"
                        }
                    )
                },
                confirmButton = {
                    Button(onClick = { showMissedOptions = true }) {
                        Text(if (isEs) "No fui" else "Didn't go")
                    }
                },
                dismissButton = {
                    Row {
                        TextButton(onClick = { viewModel.startMissedRoutine() }) {
                            Text(if (isEs) "Me olvidé" else "Forgot")
                        }
                        TextButton(onClick = { viewModel.markMissedDayAsDone() }) {
                            Text(if (isEs) "Ya lo hice" else "Did it")
                        }
                    }
                }
            )
        } else {
            AlertDialog(
                onDismissRequest = { showMissedOptions = false },
                title = { Text(if (isEs) "¿Cómo recuperamos la semana?" else "How do we recover the week?") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        state.missedDayPlans.forEach { plan ->
                            val label = when (plan.option) {
                                RecoveryOption.A_FREQUENCY_2 ->
                                    if (isEs) "A · Frecuencia 2 (full body de recuperación)" else "A · Frequency 2 (recovery full body)"
                                RecoveryOption.B_SHORT_FULL_BODY ->
                                    if (isEs) "B · Full body corto" else "B · Short full body"
                                RecoveryOption.C_FREQUENCY_1 ->
                                    if (isEs) "C · Frecuencia 1 con más volumen" else "C · Frequency 1 with more volume"
                            }
                            ElevatedCard(
                                onClick = {
                                    viewModel.applyRecoveryPlan(plan)
                                    showMissedOptions = false
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = label + if (plan.recommended) " ★" else "",
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = plan.costNote,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        TextButton(onClick = {
                            viewModel.dismissMissedPrompt()
                            showMissedOptions = false
                        }) {
                            Text(if (isEs) "Dejarlo así" else "Leave it")
                        }
                    }
                },
                confirmButton = {}
            )
        }
    }
}

@Composable
private fun MonthlyReportCard(
    completedWorkouts: List<WorkoutWithSets>,
    exerciseMap: Map<Long, ExerciseEntity>,
    logicalToday: LocalDate,
    lang: AppLanguage
) {
    val isEs = lang == AppLanguage.ES
    val currentMonth = remember(logicalToday) { YearMonth.from(logicalToday) }
    var selectedMonth by remember(currentMonth) { mutableStateOf(currentMonth) }
    val monthFormatter = remember(lang) {
        DateTimeFormatter.ofPattern("MMM yyyy", if (isEs) Locale("es", "AR") else Locale.ENGLISH)
    }

    val byMonth = remember(completedWorkouts) {
        completedWorkouts.groupBy { w ->
            val date = if (w.workout.logicalEpochDay > 0L) {
                LocalDate.ofEpochDay(w.workout.logicalEpochDay)
            } else {
                Instant.ofEpochMilli(w.workout.startedAt).atZone(ZoneId.systemDefault()).toLocalDate()
            }
            YearMonth.from(date)
        }
    }

    val monthWorkouts = byMonth[selectedMonth].orEmpty()
    val prevWorkouts = byMonth[selectedMonth.minusMonths(1)].orEmpty()

    val summaries = remember(monthWorkouts, exerciseMap) {
        monthWorkouts.map { it to VolumeCalculator.computeSessionVolume(it.sets, exerciseMap) }
    }
    val totalSessions = monthWorkouts.size
    val totalWorkingSets = summaries.sumOf { it.second.workingSetsCount }
    val totalVolumeKg = summaries.sumOf { it.second.totalVolumeKg }
    val maxSession = summaries.maxByOrNull { it.second.totalVolumeKg }
    val topMuscles = remember(summaries) {
        val acc = linkedMapOf<MuscleGroup, Double>()
        for ((_, s) in summaries) {
            for ((muscle, b) in s.byMuscle) {
                acc[muscle] = (acc[muscle] ?: 0.0) + b.effectiveSets
            }
        }
        acc.entries.sortedByDescending { it.value }.take(4)
    }

    val prevSessions = prevWorkouts.size
    val prevVolumeKg = remember(prevWorkouts) { prevWorkouts.sumOf { WorkoutMath.totalVolumeKg(it.sets) } }
    val sessionsDelta = totalSessions - prevSessions
    val volumeDelta = totalVolumeKg - prevVolumeKg

    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isEs) "Informe mensual" else "Monthly report",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { selectedMonth = selectedMonth.minusMonths(1) },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            Icons.Default.ChevronLeft,
                            contentDescription = if (isEs) "Mes anterior" else "Previous month"
                        )
                    }
                    Text(
                        text = selectedMonth.atDay(1).format(monthFormatter).replaceFirstChar { it.uppercase() },
                        style = MaterialTheme.typography.labelLarge
                    )
                    IconButton(
                        onClick = { if (selectedMonth < currentMonth) selectedMonth = selectedMonth.plusMonths(1) },
                        enabled = selectedMonth < currentMonth,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            Icons.Default.ChevronRight,
                            contentDescription = if (isEs) "Mes siguiente" else "Next month"
                        )
                    }
                }
            }

            if (totalSessions == 0) {
                Text(
                    text = if (isEs) "Sin sesiones en este mes" else "No sessions this month",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Text(
                    text = if (isEs) {
                        "$totalSessions sesiones · $totalWorkingSets series · ${WorkoutMath.formatWeight(totalVolumeKg)} kg"
                    } else {
                        "$totalSessions sessions · $totalWorkingSets sets · ${WorkoutMath.formatWeight(totalVolumeKg)} kg"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )

                val sesSign = if (sessionsDelta >= 0) "+" else ""
                val volSign = if (volumeDelta >= 0) "+" else "-"
                Text(
                    text = if (isEs) {
                        "Vs mes anterior: $sesSign$sessionsDelta ses · $volSign${WorkoutMath.formatWeight(kotlin.math.abs(volumeDelta))} kg"
                    } else {
                        "Vs prev month: $sesSign$sessionsDelta sess · $volSign${WorkoutMath.formatWeight(kotlin.math.abs(volumeDelta))} kg"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                maxSession?.let { (w, s) ->
                    Text(
                        text = if (isEs) {
                            "Mayor volumen: ${w.workout.title} (${WorkoutMath.formatWeight(s.totalVolumeKg)} kg)"
                        } else {
                            "Top session: ${w.workout.title} (${WorkoutMath.formatWeight(s.totalVolumeKg)} kg)"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                if (topMuscles.isNotEmpty()) {
                    topMuscles.forEach { (muscle, effSets) ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(muscle.label(lang), style = MaterialTheme.typography.bodySmall)
                            Text(
                                text = WorkoutMath.formatWeight(effSets) + if (isEs) " series ef." else " eff. sets",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
