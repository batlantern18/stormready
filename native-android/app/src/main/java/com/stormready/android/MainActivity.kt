package com.stormready.android

import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.stormready.android.ui.StormReadyApp
import com.stormready.android.ui.StormReadyViewModel

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    val launchedAt = SystemClock.elapsedRealtime()
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      val model: StormReadyViewModel = viewModel(factory = StormReadyViewModel.factory(applicationContext))
      StormReadyApp(model) {
        reportFullyDrawn()
        Log.i("StormReadyStartup", "First usable frame submitted in ${SystemClock.elapsedRealtime() - launchedAt} ms")
      }
    }
  }
}
