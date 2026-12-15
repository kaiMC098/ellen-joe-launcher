package com.ellenjoe.launcher

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.ellenjoe.launcher.ui.AppController
import com.ellenjoe.launcher.ui.EllenApp
import com.ellenjoe.launcher.ui.theme.EllenJoeTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val controller = AppController(applicationContext)
        setContent {
            EllenJoeTheme(accent = controller.settings.accent) {
                EllenApp(controller)
            }
        }
    }
}
