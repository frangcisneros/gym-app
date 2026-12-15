package com.gymapp.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gymapp.data.AppLanguage
import com.gymapp.data.ExerciseEntity
import com.gymapp.data.SessionContextTag
import com.gymapp.data.SessionNoteEntity
import com.gymapp.data.TagPolarity
import com.gymapp.data.WorkoutWithSets
import com.gymapp.domain.SessionComparison
import com.gymapp.domain.WorkoutMath
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/** Un punto por sesión finalizada: peso máximo, 1RM, RIR, orden y contexto. */
data class ProgressPoint(
    val label: String,
    val maxWeightKg: Double,
    val e1rmKg: Double,
    val avgRir: Double? = null,
    val rirAdjustedRmKg: Double = e1rmKg,
    val orderIndex: Int = 1,
    val orderChanged: Boolean = false,
    val contextTags: List<SessionContextTag> = emptyList(),
    val isOutlier: Boolean = false,
    val outlierExplained: Boolean = false,
    val inSuperset: Boolean = false
)

fun exerciseIdsWithWeightData(workouts: List<WorkoutWithSets>): List<Long> =
    workouts
        .flatMap { it.sets }
        .filter { it.isCompleted && it.isWorkingSet() && it.weightKg > 0.0 && it.reps > 0 }
        .map { it.exerciseId }
        .distinct()

fun progressPointsFor(
    workouts: List<WorkoutWithSets>,
    exerciseId: Long,
    dateFormat: SimpleDateFormat,
    sessionNotes: List<SessionNoteEntity> = emptyList()
): List<ProgressPoint> {
    var prevOrder: Int? = null
    val raw = workouts
        .asReversed()
        .mapNotNull { workoutWithSets ->
            val logged = workoutWithSets.sets.filter {
                it.exerciseId == exerciseId && it.isCompleted && it.isWorkingSet() && it.weightKg > 0.0
            }
            // Los drops no son un punto propio: el gráfico usa la serie padre (o el drop si no hay padre).
            val valid = logged.filterNot { it.isDropSet() }.ifEmpty { logged }
            if (valid.isEmpty()) {
                null
            } else {
                val order = SessionComparison.sessionOrder(workoutWithSets.sets)
                    .indexOf(exerciseId)
                    .let { if (it >= 0) it + 1 else 1 }
                val orderChanged = prevOrder != null && prevOrder != order
                prevOrder = order
                val rirs = valid.mapNotNull { WorkoutMath.effectiveRir(it) }
                val avgRir = if (rirs.isNotEmpty()) rirs.average() else null
                val rirAdj = valid.maxOf {
                    WorkoutMath.rirAdjustedOneRepMax(it.weightKg, it.reps, WorkoutMath.effectiveRir(it))
                }
                val tags = sessionNotes
                    .filter { it.workoutId == workoutWithSets.workout.id || it.logicalEpochDay == workoutWithSets.workout.logicalEpochDay }
                    .flatMap { SessionContextTag.parseCsv(it.tagsCsv) }
                    .distinct()
                ProgressPoint(
                    label = dateFormat.format(
                        Date(workoutWithSets.workout.finishedAt ?: workoutWithSets.workout.startedAt)
                    ),
                    maxWeightKg = valid.maxOf { it.weightKg },
                    e1rmKg = valid.maxOf { WorkoutMath.effectiveRmKg(it) },
                    avgRir = avgRir,
                    rirAdjustedRmKg = rirAdj,
                    orderIndex = order,
                    orderChanged = orderChanged,
                    contextTags = tags,
                    inSuperset = valid.any { !it.supersetGroupId.isNullOrBlank() }
                )
            }
        }
    val outlierFlags = WorkoutMath.detectOutliers(raw.map { it.rirAdjustedRmKg })
    return raw.mapIndexed { idx, pt ->
        val isOutlier = outlierFlags.getOrElse(idx) { false }
        val explained = isOutlier && (pt.orderChanged || pt.contextTags.any { it.polarity != TagPolarity.NEUTRAL })
        pt.copy(isOutlier = isOutlier, outlierExplained = explained)
    }
}

fun buildChartExerciseSummaries(
    exercises: List<ExerciseEntity>,
    workouts: List<WorkoutWithSets>,
    dateFormat: SimpleDateFormat,
    sessionNotes: List<SessionNoteEntity> = emptyList()
): List<ChartExerciseSummary> =
    exercises.map { ex ->
        val pts = progressPointsFor(workouts, ex.id, dateFormat, sessionNotes)
        ChartExerciseSummary(
            exercise = ex,
            sessionCount = pts.size,
            latestWeightKg = pts.lastOrNull()?.maxWeightKg,
            trendDeltaKg = chartTrendDeltaKg(pts)
        )
    }

data class ChartStyleSelection(
    val style: ChartStyle,
    val onSelect: (ChartStyle) -> Unit
)

@Composable
fun rememberChartStyleSelection(): ChartStyleSelection {
    val context = LocalContext.current.applicationContext
    var style by remember { mutableStateOf(ChartStyleStore.load(context)) }
    return ChartStyleSelection(style) { next ->
        style = next
        ChartStyleStore.save(context, next)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ChartStyleSelector(selection: ChartStyleSelection, isEs: Boolean) {
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        ChartStyle.entries.forEachIndexed { index, option ->
            SegmentedButton(
                selected = selection.style == option,
                onClick = { selection.onSelect(option) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = ChartStyle.entries.size),
                label = {
                    Text(
                        text = option.label(isEs),
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            )
        }
    }
}

@Composable
internal fun ChartExerciseSelectorCard(
    summary: ChartExerciseSummary,
    language: AppLanguage,
    canChange: Boolean,
    onClick: () -> Unit
) {
    val isEs = language == AppLanguage.ES
    val sessionsTxt = if (summary.sessionCount == 1) {
        if (isEs) "1 sesión" else "1 session"
    } else {
        if (isEs) "${summary.sessionCount} sesiones" else "${summary.sessionCount} sessions"
    }
    val weightTxt = summary.latestWeightKg?.let { " • ${WorkoutMath.formatWeight(it)} kg" }.orEmpty()
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = GymColors.SurfaceVariant.copy(alpha = 0.5f),
        border = BorderStroke(1.dp, GymColors.Border),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = canChange, onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = summary.exercise.displayName(language),
                    style = MaterialTheme.typography.titleSmall,
                    color = GymColors.TextPrimary,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${summary.exercise.displayMuscle(language)} • $sessionsTxt$weightTxt",
                    style = MaterialTheme.typography.labelSmall,
                    color = GymColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (summary.sessionCount >= 2 && summary.trendDeltaKg != 0.0) {
                val sign = if (summary.trendDeltaKg > 0.0) "+" else ""
                Text(
                    text = "$sign${WorkoutMath.formatWeight(summary.trendDeltaKg)} kg",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (summary.trendDeltaKg > 0.0) GymColors.CompletedGreen else GymColors.WarmupAmber
                )
            }
            if (canChange) {
                Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = if (isEs) "Cambiar ejercicio" else "Change exercise",
                    tint = GymColors.TextSecondary
                )
            }
        }
    }
}

@Composable
internal fun ChartExercisePickerContent(
    summaries: List<ChartExerciseSummary>,
    selectedId: Long?,
    language: AppLanguage,
    onSelect: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val isEs = language == AppLanguage.ES
    var query by remember(summaries) { mutableStateOf("") }
    val activeQuery = if (summaries.size > 4) query else ""
    val filtered = remember(summaries, activeQuery, language) {
        filterChartSummaries(summaries, activeQuery, language)
    }
    val grouped = remember(filtered, language) {
        groupChartSummariesByMuscle(filtered, language)
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (isEs) "Elegir ejercicio" else "Choose exercise",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = GymColors.TextPrimary
            )
            Text(
                text = if (isEs) "${summaries.size} ejercicios" else "${summaries.size} exercises",
                style = MaterialTheme.typography.labelSmall,
                color = GymColors.TextSecondary
            )
        }
        if (summaries.size > 4) {
            ChartExerciseSearchField(query, { query = it }, isEs)
        }
        if (grouped.isEmpty()) {
            Text(
                text = if (isEs) "Sin resultados para esa búsqueda." else "No exercises match that search.",
                color = GymColors.TextSecondary,
                fontSize = 12.sp,
                modifier = Modifier.padding(vertical = 8.dp)
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                grouped.forEach { (muscle, itemsInGroup) ->
                    item(key = "hdr_$muscle") {
                        Text(
                            text = muscle,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = GymColors.Primary,
                            modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
                        )
                    }
                    items(itemsInGroup, key = { it.exercise.id }) { summary ->
                        val isSelected = summary.exercise.id == selectedId
                        val sessionsTxt = if (summary.sessionCount == 1) {
                            if (isEs) "1 sesión" else "1 session"
                        } else {
                            if (isEs) "${summary.sessionCount} sesiones" else "${summary.sessionCount} sessions"
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSelected) GymColors.Primary.copy(alpha = 0.14f) else GymColors.SurfaceVariant.copy(alpha = 0.4f),
                            border = BorderStroke(1.dp, if (isSelected) GymColors.Primary else GymColors.Border),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(summary.exercise.id) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = summary.exercise.displayName(language),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                        color = GymColors.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${summary.exercise.displayEquipment(language)} • $sessionsTxt",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = GymColors.TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    summary.latestWeightKg?.let { w ->
                                        Text(
                                            text = "${WorkoutMath.formatWeight(w)} kg",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = GymColors.TextPrimary
                                        )
                                    }
                                    if (summary.sessionCount >= 2 && summary.trendDeltaKg != 0.0) {
                                        val sign = if (summary.trendDeltaKg > 0.0) "+" else ""
                                        Text(
                                            text = "$sign${WorkoutMath.formatWeight(summary.trendDeltaKg)} kg",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (summary.trendDeltaKg > 0.0) GymColors.CompletedGreen else GymColors.WarmupAmber
                                        )
                                    }
                                }
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = GymColors.Primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ChartExercisePickerSheet(
    summaries: List<ChartExerciseSummary>,
    selectedId: Long?,
    language: AppLanguage,
    onSelect: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = GymColors.Surface
    ) {
        ChartExercisePickerContent(
            summaries = summaries,
            selectedId = selectedId,
            language = language,
            onSelect = onSelect,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp)
        )
    }
}

@Composable
internal fun ChartExerciseSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    isEs: Boolean
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        placeholder = {
            Text(
                if (isEs) "Buscar ejercicio..." else "Search exercises...",
                fontSize = 13.sp
            )
        },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = if (isEs) "Limpiar búsqueda" else "Clear search"
                    )
                }
            }
        }
    )
}

@Composable
fun ExerciseProgressChart(
    points: List<ProgressPoint>,
    isEs: Boolean,
    modifier: Modifier = Modifier,
    chartHeight: androidx.compose.ui.unit.Dp = 132.dp,
    style: ChartStyle? = null
) {
    if (points.isEmpty()) {
        Text(
            text = if (isEs) "Sin series con peso registradas." else "No weighted sets logged yet.",
            color = GymColors.TextSecondary,
            fontSize = 12.sp,
            modifier = modifier
        )
        return
    }

    val chartStyle = if (style != null) {
        style
    } else {
        val context = LocalContext.current
        remember { ChartStyleStore.load(context) }
    }

    var excludeOutliers by remember { mutableStateOf(false) }
    var hideSupersets by remember { mutableStateOf(false) }
    var selectedIdx by remember(points) { mutableStateOf<Int?>(null) }
    val hasOutliers = points.any { it.isOutlier || it.contextTags.isNotEmpty() || it.orderChanged }
    val hasSupersets = points.any { it.inSuperset }
    val visiblePoints = remember(points, excludeOutliers, hideSupersets) {
        points
            .filter { (!excludeOutliers || !it.isOutlier) && (!hideSupersets || !it.inSuperset) }
            .ifEmpty { points }
    }
    val scale = remember(visiblePoints) { chartScaleFor(visiblePoints) }
    val dataMinKg = remember(visiblePoints) { visiblePoints.minOf { minOf(it.maxWeightKg, it.rirAdjustedRmKg) } }
    val dataMaxKg = remember(visiblePoints) { visiblePoints.maxOf { maxOf(it.maxWeightKg, it.rirAdjustedRmKg) } }
    val normalized = remember(visiblePoints) { normalizeChartPoints(visiblePoints) }
    val weightedAvgRm = remember(visiblePoints) { weightedAvgAdjustedRm(visiblePoints) }
    val trendDeltaKg = remember(visiblePoints) { chartTrendDeltaKg(visiblePoints) }
    val weightColor = MaterialTheme.colorScheme.primary
    val rmColor = GymColors.CompletedGreen
    val outlierColor = GymColors.WarmupAmber
    val gridColor = GymColors.Border
    val latest = visiblePoints.last()
    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f) }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                text = if (isEs) "Peso: ${WorkoutMath.formatWeight(latest.maxWeightKg)} kg" else "Weight: ${WorkoutMath.formatWeight(latest.maxWeightKg)} kg",
                style = MaterialTheme.typography.bodySmall,
                color = weightColor,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = (if (isEs) "1RM prom: " else "Avg 1RM: ") + "${WorkoutMath.formatWeight(weightedAvgRm)} kg",
                style = MaterialTheme.typography.bodySmall,
                color = rmColor,
                fontWeight = FontWeight.SemiBold
            )
        }
        if (chartStyle == ChartStyle.TECHNICAL) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    text = (if (isEs) "Máx " else "Max ") + "${WorkoutMath.formatWeight(dataMaxKg)} kg • " +
                        (if (isEs) "Mín " else "Min ") + "${WorkoutMath.formatWeight(dataMinKg)} kg",
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = GymColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val sign = if (trendDeltaKg > 0.0) "+" else ""
                Text(
                    text = (if (isEs) "Tendencia " else "Trend ") + "$sign${WorkoutMath.formatWeight(trendDeltaKg)} kg",
                    style = MaterialTheme.typography.labelSmall,
                    color = when {
                        trendDeltaKg > 0.0 -> GymColors.CompletedGreen
                        trendDeltaKg < 0.0 -> GymColors.WarmupAmber
                        else -> GymColors.TextSecondary
                    },
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
        }
        if (hasOutliers || hasSupersets) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (hasOutliers) {
                    item {
                        FilterChip(
                            selected = excludeOutliers,
                            onClick = {
                                excludeOutliers = !excludeOutliers
                                selectedIdx = null
                            },
                            label = {
                                Text(
                                    if (isEs) "Excluir casos borde / outliers" else "Exclude edge cases / outliers",
                                    fontSize = 11.sp
                                )
                            }
                        )
                    }
                }
                if (hasSupersets) {
                    item {
                        FilterChip(
                            selected = hideSupersets,
                            onClick = {
                                hideSupersets = !hideSupersets
                                selectedIdx = null
                            },
                            label = {
                                Text(
                                    if (isEs) "Ocultar superseries" else "Hide supersets",
                                    fontSize = 11.sp
                                )
                            }
                        )
                    }
                }
            }
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(chartHeight)
                .pointerInput(visiblePoints, chartStyle) {
                    detectTapGestures { offset ->
                        if (visiblePoints.isEmpty()) return@detectTapGestures
                        val insetX = 8.dp.toPx()
                        val chartW = (size.width - insetX * 2).coerceAtLeast(1f)
                        val nearest = visiblePoints.indices.minByOrNull { idx ->
                            val x = when {
                                visiblePoints.size == 1 -> size.width / 2f
                                chartStyle == ChartStyle.COMPACT -> insetX + (chartW / visiblePoints.size) * (idx + 0.5f)
                                else -> insetX + chartW * idx / (visiblePoints.size - 1).toFloat()
                            }
                            abs(x - offset.x)
                        }
                        selectedIdx = nearest
                    }
                }
        ) {
            val insetX = 8.dp.toPx()
            val insetY = 8.dp.toPx()
            val chartW = (size.width - insetX * 2).coerceAtLeast(1f)
            val chartH = (size.height - insetY * 2).coerceAtLeast(1f)
            val baseY = size.height - insetY

            fun xAt(fraction: Float): Float =
                if (normalized.size == 1) size.width / 2f else insetX + chartW * fraction

            fun yAt(fraction: Float): Float =
                insetY + chartH * (1f - fraction.coerceIn(0f, 1f))

            fun dotColorFor(point: ProgressPoint, normal: androidx.compose.ui.graphics.Color): androidx.compose.ui.graphics.Color =
                when {
                    point.inSuperset -> GymColors.SupersetViolet
                    point.isOutlier || point.outlierExplained -> outlierColor
                    else -> normal
                }

            when (chartStyle) {
                ChartStyle.MINIMAL -> {
                    drawLine(
                        color = gridColor.copy(alpha = 0.45f),
                        start = Offset(insetX, baseY),
                        end = Offset(size.width - insetX, baseY),
                        strokeWidth = 1.dp.toPx()
                    )
                    if (normalized.size > 1) {
                        val areaPath = Path().apply {
                            moveTo(xAt(normalized.first().xFraction), baseY)
                            normalized.forEach { p -> lineTo(xAt(p.xFraction), yAt(p.rmFraction)) }
                            lineTo(xAt(normalized.last().xFraction), baseY)
                            close()
                        }
                        drawPath(
                            path = areaPath,
                            brush = Brush.verticalGradient(
                                colors = listOf(rmColor.copy(alpha = 0.30f), rmColor.copy(alpha = 0.02f)),
                                startY = insetY,
                                endY = baseY
                            )
                        )
                        for (i in 1 until visiblePoints.size) {
                            val prev = visiblePoints[i - 1]
                            val curr = visiblePoints[i]
                            val p = normalized[i - 1]
                            val c = normalized[i]
                            val conditioned = prev.isOutlier || curr.isOutlier || curr.outlierExplained
                            drawLine(
                                color = if (conditioned) outlierColor else weightColor.copy(alpha = 0.65f),
                                start = Offset(xAt(p.xFraction), yAt(p.weightFraction)),
                                end = Offset(xAt(c.xFraction), yAt(c.weightFraction)),
                                strokeWidth = 1.5.dp.toPx(),
                                cap = StrokeCap.Round,
                                pathEffect = if (conditioned) dashEffect else null
                            )
                            drawLine(
                                color = if (conditioned) outlierColor else rmColor,
                                start = Offset(xAt(p.xFraction), yAt(p.rmFraction)),
                                end = Offset(xAt(c.xFraction), yAt(c.rmFraction)),
                                strokeWidth = 2.5.dp.toPx(),
                                cap = StrokeCap.Round,
                                pathEffect = if (conditioned) dashEffect else null
                            )
                        }
                    }
                    visiblePoints.forEachIndexed { idx, point ->
                        val p = normalized[idx]
                        val x = xAt(p.xFraction)
                        drawCircle(GymColors.Surface, 3.dp.toPx(), Offset(x, yAt(p.weightFraction)))
                        drawCircle(
                            dotColorFor(point, weightColor),
                            1.8.dp.toPx(),
                            Offset(x, yAt(p.weightFraction))
                        )
                        val radius = if (idx == visiblePoints.lastIndex) 4.2.dp.toPx() else 3.dp.toPx()
                        drawCircle(GymColors.Surface, radius + 1.5.dp.toPx(), Offset(x, yAt(p.rmFraction)))
                        drawCircle(dotColorFor(point, rmColor), radius, Offset(x, yAt(p.rmFraction)))
                    }
                }

                ChartStyle.TECHNICAL -> {
                    repeat(4) { line ->
                        val y = insetY + chartH * line / 3f
                        drawLine(
                            color = gridColor,
                            start = Offset(insetX, y),
                            end = Offset(size.width - insetX, y),
                            strokeWidth = 1.dp.toPx()
                        )
                    }
                    if (visiblePoints.size <= 12) {
                        normalized.forEach { p ->
                            val x = xAt(p.xFraction)
                            drawLine(
                                color = gridColor.copy(alpha = 0.35f),
                                start = Offset(x, insetY),
                                end = Offset(x, baseY),
                                strokeWidth = 1.dp.toPx()
                            )
                        }
                    }
                    selectedIdx?.let { idx ->
                        normalized.getOrNull(idx)?.let { p ->
                            val x = xAt(p.xFraction)
                            drawLine(
                                color = weightColor.copy(alpha = 0.45f),
                                start = Offset(x, insetY),
                                end = Offset(x, baseY),
                                strokeWidth = 1.dp.toPx()
                            )
                        }
                    }
                    for (i in 1 until visiblePoints.size) {
                        val prev = visiblePoints[i - 1]
                        val curr = visiblePoints[i]
                        val p = normalized[i - 1]
                        val c = normalized[i]
                        val conditioned = prev.isOutlier || curr.isOutlier || curr.outlierExplained
                        drawLine(
                            color = if (conditioned) outlierColor else weightColor,
                            start = Offset(xAt(p.xFraction), yAt(p.weightFraction)),
                            end = Offset(xAt(c.xFraction), yAt(c.weightFraction)),
                            strokeWidth = 2.dp.toPx(),
                            cap = StrokeCap.Round,
                            pathEffect = if (conditioned) dashEffect else null
                        )
                        drawLine(
                            color = if (conditioned) outlierColor else rmColor,
                            start = Offset(xAt(p.xFraction), yAt(p.rmFraction)),
                            end = Offset(xAt(c.xFraction), yAt(c.rmFraction)),
                            strokeWidth = 2.5.dp.toPx(),
                            cap = StrokeCap.Round,
                            pathEffect = if (conditioned) dashEffect else null
                        )
                    }
                    visiblePoints.forEachIndexed { idx, point ->
                        val p = normalized[idx]
                        val x = xAt(p.xFraction)
                        drawCircle(
                            GymColors.Surface,
                            4.5.dp.toPx(),
                            Offset(x, yAt(p.weightFraction))
                        )
                        drawCircle(
                            dotColorFor(point, weightColor),
                            2.8.dp.toPx(),
                            Offset(x, yAt(p.weightFraction))
                        )
                        drawCircle(
                            GymColors.Surface,
                            5.dp.toPx(),
                            Offset(x, yAt(p.rmFraction))
                        )
                        drawCircle(
                            dotColorFor(point, rmColor),
                            3.2.dp.toPx(),
                            Offset(x, yAt(p.rmFraction))
                        )
                    }
                }

                ChartStyle.COMPACT -> {
                    drawLine(
                        color = gridColor,
                        start = Offset(insetX, baseY),
                        end = Offset(size.width - insetX, baseY),
                        strokeWidth = 1.dp.toPx()
                    )
                    val slotW = chartW / normalized.size
                    val barW = (slotW * 0.26f).coerceIn(2.dp.toPx(), 10.dp.toPx())
                    val gap = (barW * 0.35f).coerceAtLeast(1.dp.toPx())
                    normalized.forEachIndexed { idx, p ->
                        val point = visiblePoints[idx]
                        val centerX = if (normalized.size == 1) size.width / 2f else insetX + slotW * (idx + 0.5f)
                        val conditioned = point.isOutlier || point.outlierExplained
                        val wColor = when {
                            point.inSuperset -> GymColors.SupersetViolet
                            conditioned -> outlierColor
                            else -> weightColor
                        }
                        val rColor = when {
                            point.inSuperset -> GymColors.SupersetViolet
                            conditioned -> outlierColor
                            else -> rmColor
                        }
                        if (idx == selectedIdx) {
                            drawLine(
                                color = weightColor.copy(alpha = 0.4f),
                                start = Offset(centerX, insetY),
                                end = Offset(centerX, baseY),
                                strokeWidth = 1.5.dp.toPx()
                            )
                        }
                        val wHeight = (baseY - yAt(p.weightFraction)).coerceAtLeast(2.dp.toPx())
                        drawRoundRect(
                            color = wColor.copy(alpha = 0.85f),
                            topLeft = Offset(centerX - gap / 2f - barW, baseY - wHeight),
                            size = Size(barW, wHeight),
                            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                        )
                        val rHeight = (baseY - yAt(p.rmFraction)).coerceAtLeast(2.dp.toPx())
                        drawRoundRect(
                            color = rColor,
                            topLeft = Offset(centerX + gap / 2f, baseY - rHeight),
                            size = Size(barW, rHeight),
                            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                        )
                    }
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(visiblePoints.first().label, style = MaterialTheme.typography.labelSmall, color = GymColors.TextSecondary)
            Text(visiblePoints.last().label, style = MaterialTheme.typography.labelSmall, color = GymColors.TextSecondary)
        }
        selectedIdx?.let { idx ->
            visiblePoints.getOrNull(idx)?.let { pt ->
                Surface(color = GymColors.SurfaceVariant, shape = MaterialTheme.shapes.small) {
                    Column(modifier = Modifier.fillMaxWidth().padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        val rirTxt = pt.avgRir?.let { String.format(Locale.US, "RIR %.1f", it) } ?: "RIR -"
                        Text(
                            "${pt.label} • ${WorkoutMath.formatWeight(pt.maxWeightKg)} kg • 1RM adj ${WorkoutMath.formatWeight(pt.rirAdjustedRmKg)} kg",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = GymColors.TextPrimary
                        )
                        val orderTxt = if (pt.orderChanged) (if (isEs) "Orden #${pt.orderIndex} (cambió)" else "Order #${pt.orderIndex} (changed)") else (if (isEs) "Orden #${pt.orderIndex}" else "Order #${pt.orderIndex}")
                        val ssTxt = if (pt.inSuperset) (if (isEs) "Superserie" else "Superset") else null
                        val tagsTxt = pt.contextTags.joinToString(", ") { it.label(if (isEs) AppLanguage.ES else AppLanguage.EN) }
                        Text(
                            listOfNotNull(rirTxt, orderTxt, ssTxt, tagsTxt.takeIf { it.isNotBlank() }).joinToString(" • "),
                            fontSize = 11.sp,
                            color = when {
                                pt.inSuperset -> GymColors.SupersetViolet
                                pt.isOutlier -> outlierColor
                                else -> GymColors.TextSecondary
                            }
                        )
                    }
                }
            }
        }
    }
}

/** Selector vertical + gráficos de los ejercicios de una rutina. */
@Composable
fun ExerciseChartsDialog(
    title: String,
    exercises: List<ExerciseEntity>,
    workouts: List<WorkoutWithSets>,
    language: AppLanguage,
    onDismiss: () -> Unit
) {
    val isEs = language == AppLanguage.ES
    val dateFormat = remember { SimpleDateFormat("d/M", Locale.getDefault()) }
    val styleSelection = rememberChartStyleSelection()
    val withData = remember(exercises, workouts) {
        val ids = exerciseIdsWithWeightData(workouts).toSet()
        exercises.filter { it.id in ids }
    }
    val selectable = withData.ifEmpty { exercises }
    val summaries = remember(selectable, workouts) {
        buildChartExerciseSummaries(selectable, workouts, dateFormat)
    }
    var selectedId by remember(summaries) { mutableStateOf(summaries.firstOrNull()?.exercise?.id) }
    var pickingExercise by remember(summaries) { mutableStateOf(false) }
    val activeSummary = summaries.firstOrNull { it.exercise.id == selectedId } ?: summaries.firstOrNull()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GymColors.Surface,
        title = { Text(title, color = GymColors.TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 460.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (activeSummary == null) {
                    Text(
                        text = if (isEs) "Esta rutina no tiene ejercicios." else "This routine has no exercises.",
                        color = GymColors.TextSecondary
                    )
                } else if (pickingExercise) {
                    ChartExercisePickerContent(
                        summaries = summaries,
                        selectedId = activeSummary.exercise.id,
                        language = language,
                        onSelect = {
                            selectedId = it
                            pickingExercise = false
                        }
                    )
                } else {
                    ChartExerciseSelectorCard(
                        summary = activeSummary,
                        language = language,
                        canChange = summaries.size > 1,
                        onClick = { if (summaries.size > 1) pickingExercise = true }
                    )
                    ChartStyleSelector(styleSelection, isEs)
                    ExerciseProgressChart(
                        points = progressPointsFor(workouts, activeSummary.exercise.id, dateFormat),
                        isEs = isEs,
                        chartHeight = 128.dp,
                        style = styleSelection.style
                    )
                }
            }
        },
        dismissButton = if (pickingExercise) {
            {
                TextButton(onClick = { pickingExercise = false }) {
                    Text(if (isEs) "Volver" else "Back")
                }
            }
        } else null,
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(if (isEs) "Cerrar" else "Close") }
        }
    )
}
