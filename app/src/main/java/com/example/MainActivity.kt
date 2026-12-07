package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.ime.SonicInputMethodService
import com.example.ui.SonicApp
import com.example.ui.screens.SonicRoutes

class MainActivity : ComponentActivity() {
  private var requestedRoute by mutableStateOf(SonicRoutes.DASHBOARD)

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    handleRouteIntent(intent)
    setContent {
      SonicApp(initialRoute = requestedRoute)
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    handleRouteIntent(intent)
  }

  private fun handleRouteIntent(intent: Intent?) {
    val route = intent?.getStringExtra(SonicInputMethodService.EXTRA_START_ROUTE)
    if (!route.isNullOrBlank()) {
      requestedRoute = route
    }
  }
}
