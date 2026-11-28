package com.gymapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gymapp.data.AppLanguage
import com.gymapp.domain.WorkoutMath

private enum class GymTab(val labelEs: String, val labelEn: String, val icon: ImageVector) {
    WORKOUT("Entreno", "Workout", Icons.Default.FitnessCenter),
    HISTORY("Historial", "History", Icons.Default.History),
    EXERCISES("Ejercicios", "Exercises", Icons.AutoMirrored.Filled.List);

    fun label(lang: AppLanguage): String = if (lang == AppLanguage.ES) labelEs else labelEn
}

@Composable
fun GymApp(viewModel: GymViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val elapsedSeconds by viewModel.elapsedSeconds.collectAsStateWithLifecycle()
    var selectedTab by rememberSaveable { mutableStateOf(GymTab.WORKOUT) }
    val lang = state.language

    Scaffold(
        containerColor = GymColors.Background,
        bottomBar = {
            Column {
                val active = state.activeWorkout
                if (active != null && selectedTab != GymTab.WORKOUT) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(GymColors.Primary.copy(alpha = 0.2f))
                            .clickable { selectedTab = GymTab.WORKOUT }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (lang == AppLanguage.ES) "Retomar: ${active.title}" else "Resume: ${active.title}",
                            color = GymColors.TextPrimary,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = WorkoutMath.formatDuration(elapsedSeconds),
                            color = GymColors.Primary,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                NavigationBar(containerColor = GymColors.Surface) {
                    GymTab.entries.forEach { tab ->
                        val title = tab.label(lang)
                        NavigationBarItem(
                            selected = selectedTab == tab,
                            onClick = { selectedTab = tab },
                            icon = { Icon(tab.icon, contentDescription = title) },
                            label = { Text(title) }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (selectedTab) {
                GymTab.WORKOUT -> WorkoutScreen(
                    state = state,
                    elapsedSeconds = elapsedSeconds,
                    viewModel = viewModel
                )
                GymTab.HISTORY -> HistoryScreen(state = state)
                GymTab.EXERCISES -> ExercisesScreen(state = state, viewModel = viewModel)
            }
        }
    }
}
