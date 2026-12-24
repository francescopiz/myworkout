package com.myworkout.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.myworkout.app.ui.navigation.MyWorkoutNavHost
import com.myworkout.app.ui.theme.MyWorkoutTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as MyWorkoutApplication).container
        setContent {
            MyWorkoutTheme {
                MyWorkoutNavHost(container = container)
            }
        }
    }
}
