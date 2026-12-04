package com.gymapp

import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gymapp.data.UsageLogger
import com.gymapp.ui.GymApp
import com.gymapp.ui.GymTheme
import com.gymapp.ui.GymViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        val app = application as GymApplication
        UsageLogger.log(app.applicationContext, "app_open")
        val prevHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            UsageLogger.log(
                app.applicationContext,
                "uncaught_exception",
                "${throwable.javaClass.simpleName}: ${throwable.message.orEmpty().take(180)}"
            )
            prevHandler?.uncaughtException(thread, throwable)
        }
        setContent {
            val vm: GymViewModel = viewModel(factory = GymViewModel.factory(app.database, app.applicationContext))
            val uiState by vm.uiState.collectAsState()
            val hasActiveWorkout = uiState.activeWorkout != null
            LaunchedEffect(hasActiveWorkout) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                    setShowWhenLocked(hasActiveWorkout)
                    setTurnScreenOn(hasActiveWorkout)
                } else {
                    val flags = WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                        WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
                    @Suppress("DEPRECATION")
                    if (hasActiveWorkout) window.addFlags(flags) else window.clearFlags(flags)
                }
            }
            GymTheme {
                GymApp(viewModel = vm)
            }
        }
    }
}
