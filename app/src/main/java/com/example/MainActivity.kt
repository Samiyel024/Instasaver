package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.example.ui.InstaSaveApp
import com.example.ui.theme.InstaSaveTheme
import com.example.viewmodel.InstaSaveViewModel

class MainActivity : ComponentActivity() {

  private val viewModel: InstaSaveViewModel by viewModels()

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    extractAndForwardIntent(intent)

    setContent {
      InstaSaveTheme {
        InstaSaveApp(viewModel = viewModel)
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    extractAndForwardIntent(intent)
  }

  private fun extractAndForwardIntent(intent: Intent?) {
    if (intent == null) return
    when (intent.action) {
      Intent.ACTION_SEND -> {
        val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
        if (!sharedText.isNullOrBlank()) {
          viewModel.handleSharedIntentText(sharedText)
        }
      }
      Intent.ACTION_VIEW -> {
        val uriData = intent.dataString
        if (!uriData.isNullOrBlank()) {
          viewModel.handleSharedIntentText(uriData)
        }
      }
    }
  }
}
