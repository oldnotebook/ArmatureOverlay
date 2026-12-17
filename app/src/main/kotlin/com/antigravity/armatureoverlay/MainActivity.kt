package com.antigravity.armatureoverlay

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.antigravity.armatureoverlay.ui.camera.CameraScreen
import com.antigravity.armatureoverlay.ui.theme.ArmatureOverlayTheme

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)

    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
      navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
    )
    setContent {
      ArmatureOverlayTheme(darkTheme = true) {
        CameraScreen()
      }
    }
  }
}
