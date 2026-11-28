package com.gymapp

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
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
        setContent {
            val vm: GymViewModel = viewModel(factory = GymViewModel.factory(app.database))
            GymTheme {
                GymApp(viewModel = vm)
            }
        }
    }
}
