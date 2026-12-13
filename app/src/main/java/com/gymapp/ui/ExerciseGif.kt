package com.gymapp.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.gymapp.data.AppLanguage
import com.gymapp.data.ExerciseEntity
import com.gymapp.domain.WorkoutMath
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private object ExerciseThumbCache {
    val bitmaps = ConcurrentHashMap<String, ImageBitmap>()
}

@Composable
fun ExerciseGifThumb(
    gifAsset: String,
    size: Dp,
    modifier: Modifier = Modifier,
    animate: Boolean = false
) {
    val context = LocalContext.current

    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(10.dp))
            .background(GymColors.Background),
        contentAlignment = Alignment.Center
    ) {
        if (gifAsset.isBlank()) {
            Icon(
                imageVector = Icons.Default.FitnessCenter,
                contentDescription = null,
                tint = GymColors.Primary,
                modifier = Modifier.size(size * 0.45f)
            )
        } else if (animate) {
            AsyncImage(
                model = "file:///android_asset/exercises/$gifAsset",
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            val bitmap by produceState<ImageBitmap?>(
                initialValue = ExerciseThumbCache.bitmaps[gifAsset],
                key1 = gifAsset
            ) {
                value = ExerciseThumbCache.bitmaps[gifAsset]
                if (value == null) {
                    value = withContext(Dispatchers.IO) {
                        runCatching {
                            context.assets.open("exercises/$gifAsset").use { stream ->
                                BitmapFactory.decodeStream(stream)?.asImageBitmap()
                            }
                        }.getOrNull()?.also { ExerciseThumbCache.bitmaps[gifAsset] = it }
                    }
                }
            }
            val bmp = bitmap
            if (bmp != null) {
                Image(
                    bitmap = bmp,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

@Composable
fun ExerciseDetailDialog(
    exercise: ExerciseEntity,
    language: AppLanguage,
    bestPr: Double?,
    progress: List<ProgressPoint> = emptyList(),
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GymColors.Surface,
        title = {
            Column {
                Text(
                    text = exercise.displayName(language),
                    color = GymColors.TextPrimary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = exercise.secondaryName(language),
                    color = GymColors.TextSecondary,
                    fontSize = 13.sp
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                ExerciseGifThumb(gifAsset = exercise.gifAsset, size = 210.dp, animate = true)
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${exercise.displayMuscle(language)} • ${exercise.displayEquipment(language)}",
                        color = GymColors.Primary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    )
                    if (bestPr != null && bestPr > 0.0) {
                        Text(
                            text = "PR ${WorkoutMath.formatWeight(bestPr)} kg",
                            color = GymColors.CompletedGreen,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }
                }
                exercise.movementSlot()?.let { slot ->
                    Text(
                        text = (if (language == AppLanguage.ES) "Cubre: " else "Covers: ") + slot.label(language),
                        color = GymColors.TextSecondary,
                        fontSize = 12.sp
                    )
                }
                if (progress.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    ExerciseProgressChart(
                        points = progress,
                        isEs = language == AppLanguage.ES,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                val instr = exercise.displayInstructions(language)
                if (instr.isNotBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = instr,
                        color = GymColors.TextPrimary,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(GymColors.SurfaceVariant)
                            .padding(10.dp)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(if (language == AppLanguage.ES) "Cerrar" else "Close")
            }
        }
    )
}
