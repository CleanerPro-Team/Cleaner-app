package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.nishant.cleanerpro.CleanerProApplication
import com.nishant.cleanerpro.ui.CleanerProApp
import com.nishant.cleanerpro.ui.theme.CleanerProTheme

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    val container = (application as CleanerProApplication).container
    setContent {
      CleanerProTheme {
        CleanerProApp(container = container)
      }
    }
  }
}
