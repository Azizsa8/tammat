package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ai.configureAppCheck
import com.example.app.TammatApp
import com.example.ui.TammatViewModel
import com.example.ui.theme.TammatAppTheme
import com.example.ui.theme.ThemeMode

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    configureAppCheck(this, intent)
    openNajmFrom(intent)
    enableEdgeToEdge()
    setContent {
      val vm: TammatViewModel = viewModel()
      val prefs by vm.preferences.collectAsStateWithLifecycle()
      val systemDark = isSystemInDarkTheme()
      val isDark =
        when (prefs.themeMode) {
          ThemeMode.SYSTEM -> systemDark
          ThemeMode.LIGHT -> false
          ThemeMode.DARK -> true
        }

      LaunchedEffect(isDark) {
        enableEdgeToEdge(
          statusBarStyle =
            if (isDark) SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
            else SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
          navigationBarStyle =
            if (isDark) SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
            else SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
        )
      }

      TammatAppTheme(themeMode = prefs.themeMode, language = prefs.language) {
        TammatApp(viewModel = vm)
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    openNajmFrom(intent)
  }

  // A tap on a Najm notification carries the accident id; the shared ViewModel opens that report.
  private fun openNajmFrom(intent: Intent?) {
    val id = intent?.getStringExtra(com.example.features.najm.NajmNotifier.EXTRA_ACCIDENT) ?: return
    ViewModelProvider(this)[TammatViewModel::class.java].openNajmFromNotification(id)
    intent?.removeExtra(com.example.features.najm.NajmNotifier.EXTRA_ACCIDENT)
  }
}
