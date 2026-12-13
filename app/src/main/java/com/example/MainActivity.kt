package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.nishant.cleanerpro.CleanerProApplication
import com.nishant.cleanerpro.engine.configureAppCheck
import com.nishant.cleanerpro.ui.CleanerProApp

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    configureAppCheck(this, intent)
    enableEdgeToEdge()
    val container = (application as CleanerProApplication).container
    setContent {
      CleanerProApp(container = container)
    }
  }
}
